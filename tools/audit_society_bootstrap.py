"""Audit locked native bootstrap symbols without publishing third-party JARs or bytecode."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zipfile

PROJECTS = (1686831, 1003429)
REQUIRED = {
    1686831: ("com.nexshey.huntersociety.guild.NpcGuildBootstrap",
              "com.nexshey.huntersociety.hunter.IndependentHunterPopulation",
              "com.nexshey.huntersociety.data.HunterSocietySavedData"),
    1003429: ("net.solocraft.guild.GuildHunter", "net.solocraft.guild.GuildSavedData"),
}
CLASS_HINT = re.compile(r"bootstrap|canon|roster|population|replacement|recruit|awakening|vessel|history|worldage|guildhunter|guildsaveddata|societyhunterprofile|huntersocietysaveddata", re.I)
EDGE_HINT = re.compile(r"bootstrap|canon|roster|population|replacement|recruit|awakening|vessel|history|worldage|createProfile|putHunterProfile|hunterId|staffRole|canonical|GuildHunter|GuildSavedData|SocietyHunterProfile|HunterSocietySavedData", re.I)
MAX_CLASSES = 80
MAX_EDGES_PER_CLASS = 100


def pinned_jar(root: Path, entry: dict) -> Path:
    name = entry["filename"]
    if not isinstance(name, str) or Path(name).name != name or not name.endswith(".jar"):
        raise ValueError("Unsafe dependency filename")
    path = root / "addon" / ".runtime-libs" / name
    with path.open("rb") as handle:
        sha = hashlib.file_digest(handle, "sha256").hexdigest()
    if path.stat().st_size != entry["size"] or sha != entry["sha256"]:
        raise ValueError(f"Dependency integrity mismatch: {name}")
    return path


def class_names(path: Path) -> list[str]:
    with zipfile.ZipFile(path) as jar:
        return sorted({n[:-6].replace("/", ".") for n in jar.namelist()
                       if n.endswith(".class") and not n.startswith("META-INF/")
                       and "$" not in n and not n.endswith(("module-info.class", "package-info.class"))})


def selected_classes(path: Path, project: int) -> tuple[list[str], list[str]]:
    names = class_names(path)
    missing = sorted(set(REQUIRED[project]) - set(names))
    if missing:
        raise ValueError(f"Expected pinned classes absent: {', '.join(missing)}")
    hints = [name for name in names if CLASS_HINT.search(name.rsplit(".", 1)[-1]) and name not in REQUIRED[project]]
    return [*REQUIRED[project], *hints[:MAX_CLASSES - len(REQUIRED[project])]], hints[MAX_CLASSES - len(REQUIRED[project]):]


def extract_symbols(output: str) -> list[str]:
    """Only declarations, descriptors and relevant symbolic member references, no instructions or literals."""
    result: list[str] = []
    method = "<class>"
    edges: set[tuple[str, str]] = set()
    for line in output.splitlines():
        stripped = line.strip()
        if line.startswith("  ") and not line.startswith("   ") and stripped.endswith(";"):
            method = stripped
            result.append(stripped)
        elif stripped.startswith("descriptor:"):
            result.append("  " + stripped)
        elif "// " in line:
            reference = line.split("// ", 1)[1]
            if reference.startswith(("Method ", "InterfaceMethod ", "Field ")) and EDGE_HINT.search(reference):
                edge = (method, reference)
                if edge not in edges:
                    edges.add(edge)
                    if len(edges) <= MAX_EDGES_PER_CLASS:
                        result.append("  ref: " + reference)
    if len(edges) > MAX_EDGES_PER_CLASS:
        result.append(f"  [omitted {len(edges) - MAX_EDGES_PER_CLASS} additional matching references]")
    return result


def audit(root: Path) -> str:
    lock = json.loads((root / "pack.lock.json").read_text(encoding="utf-8"))
    entries = {entry["projectID"]: entry for entry in lock["mods"]}
    paths = {project: pinned_jar(root, entries[project]) for project in PROJECTS}
    classpath = __import__("os").pathsep.join(map(str, paths.values()))
    report = ["Native bootstrap symbol audit (candidate inventory; not a completed behavior audit)"]
    for project, path in paths.items():
        report.append(f"\n## {path.name} SHA-256 {entries[project]['sha256']}")
        selected, omitted = selected_classes(path, project)
        report.append(f"Selected {len(selected)} classes; {len(omitted)} name-matched classes outside cap.")
        if omitted:
            report.append("Uninspected candidates: " + ", ".join(omitted))
        for name in selected:
            output = subprocess.run(["javap", "-classpath", classpath, "-p", "-s", "-c", name],
                                    check=True, capture_output=True, text=True, timeout=30).stdout
            report.append("\n### " + name)
            report.extend(extract_symbols(output))
    return "\n".join(report) + "\n"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    report = audit(args.root.resolve())
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(report, encoding="utf-8")
    print(f"Wrote native symbol inventory: {args.output}")
