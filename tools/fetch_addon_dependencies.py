"""Fetch only hash-pinned external mods for the addon's isolated development runs."""
from __future__ import annotations

import argparse
from pathlib import Path

import packlib


REQUIRED_PROJECTS = frozenset({1003429, 388172, 405076, 1686831, 269024, 482378})  # Native gameplay and optional Lost Cities/ParCool compile APIs.


def dependencies(root: Path, lock: dict) -> list[dict]:
    extra = packlib.read_json(root / "addon" / "dependencies.lock.json")
    if extra.get("schema") != 1 or extra.get("minecraft") != lock["minecraft"]:
        raise packlib.PackError("Unsupported addon dependency lock.")
    combined = {m["projectID"]: m for m in lock["mods"]}
    for mod in extra.get("mods", []):
        name = packlib.relative(mod["filename"])
        if len(name.parts) != 1 or name.suffix != ".jar":
            raise packlib.PackError("Invalid addon dependency filename.")
        if (not packlib.HEX.fullmatch(mod["sha256"]) or type(mod["size"]) is not int
                or not 0 < mod["size"] <= packlib.MAX_FILE):
            raise packlib.PackError("Invalid addon dependency hash or size.")
        packlib.checked_url(mod["url"])
        existing = combined.get(mod["projectID"])
        if existing is not None and any(existing[key] != mod[key] for key in ("filename", "sha256", "size")):
            raise packlib.PackError("Pack and addon dependency locks disagree: " + mod["name"])
        combined[mod["projectID"]] = mod
    result = list(combined.values())
    if len({m["filename"].lower() for m in result}) != len(result):
        raise packlib.PackError("Duplicate addon dependency filename.")
    return result


def prepare(root: Path, full_pack: bool = False) -> list[Path]:
    root = Path(root).resolve()
    _, lock = packlib.validate(root)
    selected = [m for m in dependencies(root, lock) if full_pack or m["projectID"] in REQUIRED_PROJECTS]
    if not REQUIRED_PROJECTS.issubset({m["projectID"] for m in selected}):
        raise packlib.PackError("Pinned native gameplay and optional city/traversal compile dependencies are required for development.")

    destination = packlib.inside(root, root / "addon" / ".runtime-libs")
    cache = packlib.inside(root, root / "addon" / ".runtime-cache")
    destination.mkdir(parents=True, exist_ok=True)
    prepared = []
    for mod in selected:
        path = packlib.inside(root, destination / mod["filename"])
        if (not path.is_file() or path.stat().st_size != mod["size"]
                or packlib.file_hash(path) != mod["sha256"]):
            packlib.atomic(path, packlib.mod_bytes(mod, cache))
        prepared.append(path)
        print(f"Verified {mod['filename']} ({mod['sha256']})")
    return prepared


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--full-pack", action="store_true", help="Include all locked mods in development runs.")
    args = parser.parse_args()
    prepare(Path(__file__).resolve().parents[1], args.full_pack)
