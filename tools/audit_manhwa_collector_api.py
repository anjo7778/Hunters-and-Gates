"""Read-only ABI and call-reference audit of the three locked dungeon dependencies.

This diagnostic does not run Minecraft, modify donor code, upload donor JARs,
publish a dependency, or certify that an NPC admission path exists.
"""
from __future__ import annotations

import json
import os
from pathlib import Path
import re
import subprocess
import sys
import zipfile

import packlib

PROJECTS = {1003429, 1686831, 1679201}
CLASSES = (
    "net.solocraft.dungeon.DatapackDungeonGateHandler",
    "net.solocraft.dungeon.runtime.DungeonRuntimeGenerator",
    "net.solocraft.dungeon.runtime.DungeonInstanceSavedData",
    "net.solocraft.dungeon.runtime.DungeonInstanceSavedData$Instance",
    "net.solocraft.dungeon.runtime.DungeonEncounterRuntime",
    "net.solocraft.dungeon.runtime.DungeonReturnPortalSpawner",
    "com.nexshey.huntersociety.compat.DungeonExpansionCompatibility",
    "com.nexshey.huntersociety.gate.GateEntryManager",
    "com.nexshey.huntersociety.gate.GateWorldRuntime",
    "com.nexshey.huntersociety.presence.HunterPresenceManager",
)
RELEVANT = re.compile(
    r"enter|exit|return|participant|teleport|dimension|instance|generate|"
    r"raid|deploy|complete|materialize|clear|player|hunter|discard|"
    r"remove|presence|occup|release|restore|resolve|admi|stage|dungeon",
    re.IGNORECASE,
)
METHOD_HEADER = re.compile(r"^  (?!\s)(.*\(.*\).*[;])$")
CALL = re.compile(r"// (?:InterfaceMethod|Method) (.+)$")


def run(*args: str) -> str:
    return subprocess.run(args, check=True, capture_output=True, text=True,
                          encoding="utf-8", errors="strict", timeout=60).stdout


def summarize(classpath: str, name: str) -> dict:
    signatures = run("javap", "-p", "-s", "-classpath", classpath, name)
    code = run("javap", "-p", "-c", "-classpath", classpath, name)
    methods: dict[str, set[str]] = {}
    method = None
    for line in code.splitlines():
        header = METHOD_HEADER.match(line)
        if header:
            method = header.group(1)
            continue
        target = CALL.search(line)
        if method and RELEVANT.search(method) and target:
            reference = target.group(1)
            if RELEVANT.search(reference):
                methods.setdefault(method, set()).add(reference)
    return {
        "signatures": signatures.splitlines(),
        "relevant_call_references": [
            {"method": method, "references": sorted(references)}
            for method, references in sorted(methods.items())
        ],
    }


def main(directory: Path) -> None:
    root = Path(__file__).resolve().parents[1]
    _, lock = packlib.validate(root)
    pins = [row for row in lock["mods"] if row["projectID"] in PROJECTS]
    if len(pins) != len(PROJECTS) or {row["projectID"] for row in pins} != PROJECTS:
        raise RuntimeError("Missing or duplicate native lifecycle project pins")
    directory.mkdir(parents=True, exist_ok=True)
    jars, inventory = [], {}
    receipt = []
    for pin in pins:
        jar = directory / pin["filename"]
        packlib.atomic(jar, packlib.mod_bytes(pin, directory / "cache"))
        if jar.stat().st_size != pin["size"] or packlib.file_hash(jar) != pin["sha256"]:
            raise RuntimeError("Native diagnostic pin verification failed")
        jars.append(jar)
        receipt.append({k: pin[k] for k in ("projectID", "filename", "sha256", "size")})
        with zipfile.ZipFile(jar) as archive:
            for entry in archive.namelist():
                if entry.endswith(".class"):
                    name = entry[:-6].replace("/", ".")
                    inventory.setdefault(name, []).append(pin["filename"])
    cp = os.pathsep.join(str(jar) for jar in jars)
    report = {
        "source_commit": run("git", "-C", str(root), "rev-parse", "HEAD").strip(),
        "source_tree": run("git", "-C", str(root), "rev-parse", "HEAD^{tree}").strip(),
        "pins": receipt,
        "status": "abi_only_not_gameplay",
        "classes": {},
        "missing_or_ambiguous": {},
        "candidate_classes": sorted(name for name in inventory
            if "$" not in name and RELEVANT.search(name.rsplit(".", 1)[-1])
            and ("dungeon" in name.lower() or "gate" in name.lower())),
    }
    for name in CLASSES:
        owners = inventory.get(name, [])
        if len(owners) != 1:
            report["missing_or_ambiguous"][name] = owners
            continue
        report["classes"][name] = {"jar": owners[0], **summarize(cp, name)}
    out = root / "test-results" / "manhwa-collector-audit.json"
    packlib.write_json(out, report)
    # No instructions, raw bytecode, donor resources, or donor binaries are retained.
    print(json.dumps({"status": report["status"], "pins": receipt,
                      "missing_or_ambiguous": report["missing_or_ambiguous"],
                      "classes": {
                          name: value["relevant_call_references"]
                          for name, value in report["classes"].items()
                      }}, indent=2))
    if report["missing_or_ambiguous"]:
        raise RuntimeError("A required lifecycle ABI class was unavailable; inspect the exact receipt")


if __name__ == "__main__":
    main(Path(sys.argv[1]).resolve())
