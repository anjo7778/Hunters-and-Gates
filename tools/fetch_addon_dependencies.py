"""Fetch only hash-pinned external mods for the addon's isolated development runs."""
from __future__ import annotations

import argparse
from pathlib import Path

import packlib


REQUIRED_PROJECTS = frozenset({1003429, 388172, 405076, 1686831, 269024, 658286, 266707, 388908, 482378})  # Native gameplay and optional city/transport/traversal compile APIs.


def dependencies(root: Path, lock: dict) -> list[dict]:
    extra = packlib.read_json(root / "addon" / "dependencies.lock.json")
    if type(extra.get("schema")) is not int or extra["schema"] != 1 or extra.get("minecraft") != lock["minecraft"]:
        raise packlib.PackError("Unsupported addon dependency lock.")
    combined = {m["projectID"]: m for m in lock["mods"] + lock.get("external_runtime", [])}
    additions = extra.get("mods")
    if not isinstance(additions, list) or len(additions) > 150:
        raise packlib.PackError("Invalid addon dependency list.")
    seen = set()
    for mod in additions:
        if isinstance(mod, dict) and "fileID" in mod:
            packlib._curseforge(mod)
        else:
            packlib._external_runtime(mod)
        if mod["projectID"] in seen:
            raise packlib.PackError("Duplicate addon dependency project.")
        seen.add(mod["projectID"])
        existing = combined.get(mod["projectID"])
        identity = ("filename", "url", "sha256", "size", "side", "fileID", "runtimeGroup", "sourceArtifact", "compatibilityPatch")
        if existing is not None and any(existing.get(key) != mod.get(key) for key in identity):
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
        raise packlib.PackError("Pinned native gameplay and optional city/transport/traversal compile dependencies are required for development.")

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
    root = Path(__file__).resolve().parents[1]
    prepare(root, args.full_pack)
    # The exact native ABI is compile-only unless automotiveRuntime is selected.
    # Keep the existing workflow entrypoint complete without changing runtime locks.
    from fetch_automotive_dependencies import prepare as prepare_automotive
    prepare_automotive(root, "engine")
