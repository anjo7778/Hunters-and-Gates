"""Inventory pinned native equipment and ammunition lifecycle symbols, not proprietary bytecode."""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import zipfile

from audit_society_bootstrap import pinned_jar, class_names, PROJECTS

REQUIRED = {
    1686831: (
        "com.nexshey.huntersociety.equipment.HunterEquipmentManager",
        "com.nexshey.huntersociety.presence.HunterPresenceManager",
        "com.nexshey.huntersociety.data.SocietyHunterProfile",
    ),
    1003429: ("net.solocraft.entity.HunterEntity",),
}
MAX_CLASSES = 64
MAX_CLASS_BYTES = 16 * 1024 * 1024
MAX_REFS_PER_METHOD = 100
MAX_METHODS_PER_CLASS = 80
NAME_HINT = re.compile(r"equipment|armor|presence|hunterentity|huntercombat|hunterai|ranged|arrow|projectile|transform|vessel", re.I)
MARKERS = (
    b"EquipmentSlot", b"getItemBySlot", b"setItemSlot", b"equipIfDifferent", b"clearHands",
    b"TemporaryArmorSessionManager", b"performRangedAttack", b"CrossbowItem", b"BowItem",
    b"AbstractArrow", b"getProjectile", b"hurtAndBreak", b"savePhysicalState", b"discardManaged",
)
REFERENCE = re.compile(
    r"EquipmentSlot|ArmorItem|TemporaryArmorSession|HunterEquipmentManager|HunterPresenceManager|"
    r"getItemBySlot|setItemSlot|getMainHandItem|getOffhandItem|setDropChance|dropEquipment|dropAllDeathLoot|"
    r"clearHands|equipIfDifferent|savePhysicalState|discardManaged|addAdditionalSaveData|readAdditionalSaveData|"
    r"getPersistentData|HunterEntity|SocietyHunterProfile|[Aa]rrow|[Aa]mmo|[Pp]rojectile|[Cc]rossbow|[Bb]owItem|"
    r"performRangedAttack|shoot|releaseUsing|hurtAndBreak|ItemStack\.(?:copy|save|parse|shrink|setDamageValue)|"
    r"LivingEntity\.(?:die|remove|discard)|Entity\.(?:remove|discard)"
)
METHOD_HINT = re.compile(r"equip|armor|hands|weapon|ranged|arrow|projectile|ammo|shoot|save|load|read|discard|drop|death|die|remove|transform|vessel|presence", re.I)
INSTRUCTION = re.compile(r"^\s+\d+:\s+([a-z][a-z0-9_]*)\b")
SYMBOL = re.compile(r"// (?:Method|InterfaceMethod|Field) (.+)$")


def candidates(path: Path, project: int) -> tuple[list[str], list[str]]:
    names = set(class_names(path))
    missing = set(REQUIRED[project]) - names
    if missing:
        raise ValueError("Missing locked native classes: " + ", ".join(sorted(missing)))
    ranked = []
    with zipfile.ZipFile(path) as jar:
        for name in sorted(names - set(REQUIRED[project])):
            if not name.startswith(("com.nexshey.", "net.solocraft.")):
                continue
            info = jar.getinfo(name.replace(".", "/") + ".class")
            if info.file_size > MAX_CLASS_BYTES:
                raise ValueError("Unexpectedly large native class: " + name)
            data = jar.read(info)
            count = sum(marker in data for marker in MARKERS)
            named = bool(NAME_HINT.search(name.rsplit(".", 1)[-1]))
            if count or named:
                # Explicit required classes first, then likely lifecycle owners.
                ranked.append((-(10 if named else 0) - count, name))
    ranked.sort()
    room = MAX_CLASSES - len(REQUIRED[project])
    return [*REQUIRED[project], *(name for _, name in ranked[:room])], [name for _, name in ranked[room:]]


def extract(output: str) -> list[str]:
    """Only declarations, descriptors, ordered symbolic references and aggregate counts.

    Do not emit instruction text, offsets, local variables, string literals or raw disassembly.
    Counts and symbol order indicate review candidates, not proven control flow.
    """
    methods: list[tuple[str, str, list[str], int, int]] = []
    declaration = descriptor = ""
    references: list[str] = []
    branches = exits = 0

    def finish() -> None:
        if declaration and (METHOD_HINT.search(declaration) or references):
            methods.append((declaration, descriptor, list(references), branches, exits))

    for line in output.splitlines():
        stripped = line.strip()
        if line.startswith("  ") and not line.startswith("   ") and stripped.endswith(";"):
            finish()
            declaration = stripped if "(" in stripped else ""
            descriptor = ""
            references = []
            branches = exits = 0
        elif declaration and stripped.startswith("descriptor:"):
            descriptor = stripped.removeprefix("descriptor:").strip()
        elif declaration and (instruction := INSTRUCTION.match(line)):
            opcode = instruction[1]
            branches += int(opcode.startswith(("if", "goto")) or opcode.endswith("switch"))
            exits += int(opcode.endswith("return") or opcode == "athrow")
            symbol = SYMBOL.search(line)
            if symbol and REFERENCE.search(symbol[1]):
                references.append(symbol[1])
    finish()
    # Prefer methods with observed equipment references over name-only candidates.
    methods.sort(key=lambda m: not bool(m[2]))
    result: list[str] = []
    for name, desc, refs, branches, exits in methods[:MAX_METHODS_PER_CLASS]:
        result.extend((f"  {name}", f"    descriptor: {desc}", f"    control summary: {branches} branch instructions; {exits} exits"))
        result.extend(f"    ref: {ref}" for ref in refs[:MAX_REFS_PER_METHOD])
        if len(refs) > MAX_REFS_PER_METHOD:
            result.append(f"    [omitted {len(refs) - MAX_REFS_PER_METHOD} matching references]")
    if len(methods) > MAX_METHODS_PER_CLASS:
        result.append(f"  [omitted {len(methods) - MAX_METHODS_PER_CLASS} candidate methods]")
    return result


def audit(root: Path) -> str:
    lock = json.loads((root / "pack.lock.json").read_text(encoding="utf-8"))
    entries = {entry["projectID"]: entry for entry in lock["mods"]}
    paths = {project: pinned_jar(root, entries[project]) for project in PROJECTS}
    classpath = os.pathsep.join(map(str, paths.values()))
    report = ["Pinned native equipment lifecycle symbol audit; review candidates, not proven control flow."]
    for project, path in paths.items():
        selected, omitted = candidates(path, project)
        report.append(f"\n## {path.name} SHA-256 {entries[project]['sha256']}")
        report.append(f"Selected {len(selected)} classes; {len(omitted)} outside the bounded inspection budget.")
        if omitted:
            report.append("Uninspected candidates: " + ", ".join(omitted))
        for name in selected:
            output = subprocess.run(["javap", "-classpath", classpath, "-p", "-s", "-c", name],
                                    check=True, capture_output=True, text=True, timeout=30).stdout
            report.append("\n### " + name)
            report.extend(extract(output))
    return "\n".join(report) + "\n"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    result = audit(args.root.resolve())
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(result, encoding="utf-8")
    print(f"Wrote equipment lifecycle symbols: {args.output}")
