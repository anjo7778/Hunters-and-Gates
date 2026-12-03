"""Inventory pinned raid/content linkage symbols; do not publish native bytecode or hidden dungeon data."""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import zipfile

from audit_raid_lifecycle import audit_lifecycle
from audit_society_bootstrap import pinned_jar
from fetch_addon_dependencies import dependencies

REQUIRED = {
    1686831: (
        "com.nexshey.huntersociety.compat.DungeonExpansionCompatibility",
        "com.nexshey.huntersociety.compat.DungeonExpansionCompatibility$GateInfo",
        "com.nexshey.huntersociety.compat.DungeonExpansionCompatibility$EntryProgress",
        "com.nexshey.huntersociety.gate.GateEntryManager",
        "com.nexshey.huntersociety.gate.GateWorldRuntime",
        "com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime",
    ),
    1003429: (
        "net.solocraft.guild.GuildGateHelper",
        "net.solocraft.dungeon.ProceduralGateRunSavedData",
        "net.solocraft.dungeon.ProceduralGateRunSavedData$RunView",
        "net.solocraft.dungeon.ProceduralGateRunSavedData$ExitDecision",
        "net.solocraft.dungeon.ProceduralGateRunSavedData$ReturnRequest",
        "net.solocraft.dungeon.runtime.DungeonInstanceSavedData",
        "net.solocraft.dungeon.runtime.DungeonInstanceSavedData$Instance",
        "net.solocraft.dungeon.runtime.DungeonInstanceSavedData$Bounds",
    ),
    1679201: (
        "fr.saruki.slrdungeons.entity.boss.DungeonBossEntity",
        "fr.saruki.slrdungeons.entity.ai.MobState",
        "fr.saruki.slrdungeons.combat.ability.AbilityController",
        "fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat",
    ),
}
NAME = re.compile(r"gate|portal|dungeon|instance|session|mobpool|encounter|room|boss|spawn|layout", re.I)
FOCUS = re.compile(r"definition|registry|manager|service|data|runtime|session|instance|pool|descriptor|compat", re.I)
EDGE = re.compile(r"gate|portal|dungeon|instance|session|mobpool|encounter|room|boss|spawn|layout|dimension|enemy|monster|participant|observ|raid|reservation|resourcekey|resourcelocation|phase|abilitycontroller|mobstate|isbusy|occupiedvolume|participant|createdgametime|playerstart|returnanchor|exitdecision|returnrequest|returnportal|cartenon|recordentrant", re.I)
METHOD = re.compile(r"^  \S.*\([^;]*\).*;\s*$")
REFERENCE = re.compile(r"// (?:Method|InterfaceMethod|Field) (\S+)$")
MAX_OPTIONAL_CLASSES = 24
MAX_METHODS = 180
MAX_REFS = 120


def selected(path: Path, required: tuple[str, ...]) -> tuple[list[str], int]:
    with zipfile.ZipFile(path) as jar:
        names = {n[:-6].replace("/", ".") for n in jar.namelist()
                 if n.endswith(".class") and not n.startswith("META-INF/")}
    if not set(required) <= names:
        raise ValueError(f"Missing pinned raid symbols in {path.name}: {sorted(set(required) - names)}")
    candidates = [n for n in names if n not in required and NAME.search(n.rsplit(".", 1)[-1])]
    candidates.sort(key=lambda n: (not bool(FOCUS.search(n.rsplit(".", 1)[-1])), "$" in n, n))
    return list(required) + candidates[:MAX_OPTIONAL_CLASSES], max(0, len(candidates) - MAX_OPTIONAL_CLASSES)


def symbols(output: str) -> list[str]:
    result = []
    methods = refs = 0
    active = False
    seen = set()
    for line in output.splitlines():
        if METHOD.fullmatch(line):
            active = methods < MAX_METHODS
            if active:
                methods += 1
                result.append("method: " + line.strip())
                seen.clear()
        elif line.startswith("  ") and not line.startswith("   ") and line.strip().endswith(";"):
            active = False  # A field is not a method, including constant strings.
        elif active and line.strip().startswith("descriptor:"):
            result.append(line.strip())
        elif active and refs < MAX_REFS:
            match = REFERENCE.search(line.strip())
            if match and EDGE.search(match[1]) and match[1] not in seen:
                seen.add(match[1]); refs += 1
                result.append("ref: " + match[1])
    if methods >= MAX_METHODS or refs >= MAX_REFS:
        result.append("[class symbol budget reached; further details not inspected]")
    return result


def audit(root: Path, lifecycle_only: bool = False) -> str:
    lock = json.loads((root / "pack.lock.json").read_text(encoding="utf-8"))
    entries = {entry["projectID"]: entry for entry in dependencies(root, lock)}
    paths = {project: pinned_jar(root, entries[project]) for project in REQUIRED}
    classpath = os.pathsep.join(str(path) for path in paths.values())
    report = ["Pinned raid-content inventory: symbols only; not a verified scouting, spawn, or settlement contract."]
    if lifecycle_only:
        for project, path in paths.items():
            report.append(f"\n## {path.name} SHA-256 {entries[project]['sha256']}")
        report.extend(audit_lifecycle(paths, classpath))
        return "\n".join(report) + "\n"
    for project, path in paths.items():
        report.append(f"\n## {path.name} SHA-256 {entries[project]['sha256']}")
        names, omitted = selected(path, REQUIRED[project])
        if not names:
            raise ValueError(f"No candidate raid-content classes found in {path.name}")
        report.append(f"Inspecting {len(names)} classes; {omitted} candidates outside the cap.")
        for name in names:
            output = subprocess.run(["javap", "-classpath", classpath, "-p", "-s", "-c", name],
                                    check=True, capture_output=True, text=True, timeout=30).stdout
            report.append("\n### " + name)
            report.extend(symbols(output))
    return "\n".join(report) + "\n"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--lifecycle-only", action="store_true", help="Inspect exact raid entry/return/settlement contract classes only")
    args = parser.parse_args()
    report = audit(args.root.resolve(), args.lifecycle_only)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(report, encoding="utf-8")
    print(f"Wrote bounded raid-content symbol inventory: {args.output}")
