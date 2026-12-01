#!/usr/bin/env python3
"""Build a deterministic, opt-in inventory of the generated visual ZIPs.

This is an integrity/conflict index, not a release signature or installer.
It does not change the pack lock, a launcher profile or options.txt.
"""
import argparse
import hashlib
import io
import json
import os
import re
import stat
import tempfile
import zipfile
from pathlib import Path

CORE = {
    "HG-Visual-Starter.zip": ("huntersgates",),
    "HG-City-Architecture.zip": ("minecraft",),
    "HG-City-Roads.zip": ("minecraft", "huntersgates_city"),
    "HG-Dungeon-Environments.zip": ("minecraft",),
}
COMPAT = {
    "HG-SLR-Skill-Art.zip": ("sololeveling",),
    "HG-Forgeworks-Materials.zip": ("slrforge",),
    "HG-EpicFight-Skill-Art.zip": ("epicfight",),
    "HG-WoM-Skill-Art.zip": ("wom",),
    "HG-HunterSociety-Office-Materials.zip": ("hunter_society",),
}
PROFILES = {"core": CORE, "full": {**CORE, **COMPAT}}
INDEX_NAME = "visual-pack-index.json"
ROOT_FILES = {"pack.mcmeta", "pack.png"}
MAX_ZIP = 32 * 1024 * 1024
MAX_ENTRY = 8 * 1024 * 1024
MAX_TOTAL = 64 * 1024 * 1024
MAX_FILES = 4096
ASSET_PATH = re.compile(r"assets/([a-z0-9_.-]+)/[a-z0-9_./-]+")


def digest(data):
    return hashlib.sha256(data).hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError(message)


def inspect_pack(path, namespaces):
    path = Path(path)
    require(not path.is_symlink() and path.is_file(),
            "Missing or symlinked pack: " + path.name)
    require(0 < path.stat().st_size <= MAX_ZIP, "Unexpected ZIP size: " + path.name)
    with path.open("rb") as stream:
        raw = stream.read(MAX_ZIP + 1)
    require(0 < len(raw) <= MAX_ZIP, "Unexpected ZIP size: " + path.name)
    files, seen = {}, set()
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= MAX_FILES, "Unexpected ZIP entry count: " + path.name)
        total = 0
        for entry in entries:
            name = entry.filename
            # Check the original name as ZipInfo may trim embedded NULs.
            require(name == entry.orig_filename and not entry.is_dir(),
                    "Invalid ZIP member: " + repr(name))
            parts = name.split("/")
            require(all(part not in ("", ".", "..") for part in parts),
                    "Unsafe ZIP member: " + repr(name))
            mode = (entry.external_attr >> 16) & 0o170000
            require(mode in (0, stat.S_IFREG) and not (entry.flag_bits & 1),
                    "Non-regular or encrypted ZIP member: " + name)
            require(name.casefold() not in seen, "Duplicate ZIP member: " + name)
            seen.add(name.casefold())
            if name not in ROOT_FILES:
                match = ASSET_PATH.fullmatch(name)
                require(match is not None and match.group(1) in namespaces
                        and len(parts) >= 4, "Unapproved resource path: " + name)
            require(0 < entry.file_size <= MAX_ENTRY, "Invalid resource size: " + name)
            total += entry.file_size
            require(total <= MAX_TOTAL, "Uncompressed pack exceeds limit: " + path.name)
            with archive.open(entry) as stream:
                data = stream.read(entry.file_size + 1)
            require(len(data) == entry.file_size, "Incorrect resource size: " + name)
            files[name] = data
    require(ROOT_FILES.issubset(files), "Missing root pack metadata/icon: " + path.name)
    metadata = json.loads(files["pack.mcmeta"])
    require(isinstance(metadata, dict) and isinstance(metadata.get("pack"), dict)
            and type(metadata["pack"].get("pack_format")) is int
            and metadata["pack"]["pack_format"] == 34,
            "Unexpected pack format: " + path.name)
    # Overlays and filters can change effective resource ownership without
    # an explicit matching asset path; no generated pack needs them.
    require(set(metadata) == {"pack"} and set(metadata["pack"]) == {"pack_format", "description"},
            "Unexpected pack metadata fields: " + path.name)
    require(isinstance(metadata["pack"]["description"], str),
            "Unexpected pack description: " + path.name)
    resources = {
        name: {"size": len(data), "sha256": digest(data)}
        for name, data in sorted(files.items()) if name not in ROOT_FILES
    }
    require(bool(resources), "Empty asset inventory: " + path.name)
    for name in resources:
        if name.endswith(".mcmeta"):
            require(name.removesuffix(".mcmeta") in resources,
                    "Metadata has no local base resource: " + name)
    return {"filename": path.name, "size": len(raw), "sha256": digest(raw),
            "optional": True, "default_enabled": False,
            "namespaces": sorted({name.split("/")[1] for name in resources}),
            "resource_count": len(resources), "resources": resources}


def index(directory, profile):
    directory = Path(directory)
    require(directory.is_dir(), "Missing generated pack directory")
    require(profile in PROFILES, "Unknown visual bundle profile")
    expected = PROFILES[profile]
    # Only explicitly reviewed HG ZIPs belong to this index. Do not silently
    # include stale releases or omit a required pack for the selected profile.
    actual = {p.name for p in directory.iterdir()
              if p.name.lower().startswith("hg-") and p.suffix.lower() == ".zip"}
    require(actual == set(expected),
            "Unexpected bundle membership: missing=" + str(sorted(set(expected)-actual))
            + " extra=" + str(sorted(actual-set(expected))))
    packs, owners = [], {}
    for name, namespaces in expected.items():
        pack = inspect_pack(directory / name, namespaces)
        for resource in pack["resources"]:
            logical = resource.removesuffix(".mcmeta")
            previous = owners.get(logical)
            require(previous is None or previous == name,
                    "Resource collision: " + logical + " (" + str(previous) + ", " + name + ")")
            owners[logical] = name
        packs.append(pack)
    return {"schema": 1, "minecraft": "1.21.1", "pack_format": 34,
            "scope": "generated optional visual ZIPs; no install or activation",
            "profile": profile, "resource_count": sum(p["resource_count"] for p in packs),
            "packs": packs}


def write_index(directory, profile):
    directory = Path(directory)
    result = index(directory, profile)
    target = directory / INDEX_NAME
    require(not target.is_symlink(), "Index output cannot be a symlink")
    data = (json.dumps(result, indent=2, sort_keys=True) + "\n").encode("utf-8")
    # The index is replaced only after every archive and conflict check passes.
    with tempfile.NamedTemporaryFile(dir=directory, delete=False) as stream:
        temporary = Path(stream.name)
        stream.write(data)
    try:
        os.replace(temporary, target)
    finally:
        temporary.unlink(missing_ok=True)
    return target


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="Directory of generated visual ZIPs")
    parser.add_argument("--profile", required=True, choices=tuple(PROFILES))
    args = parser.parse_args()
    print(write_index(args.directory, args.profile))


if __name__ == "__main__":
    main()
