"""Read-only symbol inventory of pinned native wallet and rail movement donors.

Not gameplay evidence. Emit names and member references, never donor bytecode,
string literals or class contents. Bounds apply independently of acceptance.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time
import zipfile

MAX_CLASSES = 96
MAX_ROWS = 2048
MAX_CLASS_BYTES = 8 * 1024 * 1024
MAX_DONOR_SECONDS = 40
MEMBER = re.compile(r"\b(getfield|putfield|getstatic|putstatic|invokevirtual|invokestatic|invokespecial|invokeinterface)\s+#[0-9]+(?:,\s*[0-9]+)?\s*// (Field|Method|InterfaceMethod) (.+)$")
MOVEMENT = "org/mtr/client/VehicleRidingMovement"
MTR_CLIENT = "org/mtr/MTRClient"


def pins(root: Path) -> dict[str, dict]:
    files = (root / "pack.lock.json", root / "addon/dependencies.lock.json")
    result = {}
    for file in files:
        for entry in json.loads(file.read_text(encoding="utf-8"))["mods"]:
            if entry.get("projectID") in (1686831, 266707):
                name = entry["filename"]
                if name in result and result[name] != entry:
                    raise ValueError(f"Conflicting pin: {name}")
                result[name] = entry
    if {entry["projectID"] for entry in result.values()} != {1686831, 266707} or len(result) != 2:
        raise ValueError("Expected exactly one Society and one MTR pin")
    return result


def pinned_path(root: Path, entry: dict) -> Path:
    name = entry["filename"]
    if Path(name).name != name or not name.endswith(".jar"):
        raise ValueError("Invalid dependency filename")
    path = root / "addon/.runtime-libs" / name
    with path.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if path.stat().st_size != entry["size"] or digest != entry["sha256"]:
        raise ValueError(f"Dependency identity mismatch: {name}")
    return path


def candidates(path: Path, society: bool) -> list[str]:
    result = set()
    with zipfile.ZipFile(path) as archive:
        for info in archive.infolist():
            name = info.filename
            if not name.endswith(".class") or not name.startswith("com/nexshey/" if society else "org/mtr/"):
                continue
            if info.file_size > MAX_CLASS_BYTES:
                raise ValueError(f"Native class exceeds inspection bound: {name}")
            data = archive.read(info)
            if society:
                selected = b"marketGold" in data
            else:
                selected = name in (MOVEMENT + ".class", MTR_CLIENT + ".class") or (
                    MOVEMENT.encode("ascii") in data or b"scheduleMovePlayer" in data)
            if selected:
                result.add(name[:-6].replace("/", "."))
    return sorted(result)


def references(name: str, output: str, society: bool) -> list[dict]:
    method = "<class>"
    result = []
    for line in output.splitlines():
        stripped = line.strip()
        if line.startswith("  ") and not line.startswith("   ") and (stripped.endswith(";") or stripped == "static {};"):
            method = stripped
        match = MEMBER.search(line)
        if not match:
            continue
        opcode, kind, member = match.groups()
        write = opcode in ("putfield", "putstatic")
        if society:
            relevant = write and kind == "Field" and member.endswith("marketGold:J")
        else:
            direct = name == MOVEMENT.replace("/", ".") and write
            relevant = direct or MOVEMENT + "." in member or (
                "scheduleMovePlayer:" in member and kind in ("Method", "InterfaceMethod"))
        if relevant:
            result.append({"class": name, "method": method, "opcode": opcode, "member": member})
    return result


def inspect(root: Path, source: str) -> dict:
    report = {"schema": 1, "source_commit": source, "scope": "Pinned native symbol inventory only; no inferred writer execution or acceptance", "donors": []}
    for entry in sorted(pins(root).values(), key=lambda item: item["projectID"]):
        deadline = time.monotonic() + MAX_DONOR_SECONDS
        path = pinned_path(root, entry)
        society = entry["projectID"] == 1686831
        names = candidates(path, society)
        if not society:
            required = [MOVEMENT.replace("/", "."), MTR_CLIENT.replace("/", ".")]
            if not all(name in names for name in required):
                raise ValueError("Expected native rail classes absent")
            names = required + [name for name in names if name not in required]
        donor = {"filename": path.name, "size": entry["size"], "sha256": entry["sha256"],
                 "candidate_classes": names, "inspected_classes": [], "references": [], "uninspected_classes": []}
        report["donors"].append(donor)
        for index, name in enumerate(names):
            remaining = deadline - time.monotonic()
            if index >= MAX_CLASSES or remaining <= 0 or len(donor["references"]) >= MAX_ROWS:
                donor["uninspected_classes"] = names[index:]
                break
            try:
                output = subprocess.run(["javap", "-classpath", str(path), "-p", "-s", "-c", name],
                                        check=True, capture_output=True, text=True, timeout=min(15, remaining)).stdout
            except (subprocess.TimeoutExpired, subprocess.CalledProcessError) as exc:
                donor["inspection_error"] = type(exc).__name__
                donor["uninspected_classes"] = names[index:]
                break
            rows = references(name, output, society)
            room = MAX_ROWS - len(donor["references"])
            donor["references"].extend(rows[:room])
            if len(rows) > room:
                donor["truncated_class"] = name
                donor["uninspected_classes"] = names[index:]
                break
            donor["inspected_classes"].append(name)
        donor["complete"] = not donor["uninspected_classes"]
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    result = inspect(args.root.resolve(), args.source)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print("Native blocker symbol inventory:", [(row["filename"], len(row["references"]), row["complete"]) for row in result["donors"]])
