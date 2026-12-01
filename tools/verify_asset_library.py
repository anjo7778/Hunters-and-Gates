"""Fail closed on unrecorded art, changed hashes, missing notices or unverified permissions."""
from pathlib import Path, PurePosixPath
import hashlib
import json
import re
import urllib.parse
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PREFIX = "addon/src/main/resources/"
NOTICES = {"FxUndertale": "FxUndertale-MIT.txt", "Kenney Particle Pack": "Kenney-CC0.txt", "Quaternius Medieval Weapons": "Quaternius-CC0.txt", "Wings": "Wings-MIT.txt", "Quaternius Animated Animals":"Quaternius-Animated-Animals-CC0.txt"}


def verify(root=ROOT, jar=None):
    root = Path(root).resolve()
    manifest = json.loads((root / "asset-library/manifest.json").read_text(encoding="utf-8"))
    if manifest.get("schema") != 1 or not manifest.get("assets"):
        raise ValueError("Missing versioned asset manifest")
    tracked = set()
    packaged = {}
    for item in manifest["assets"]:
        path = item["path"]
        parts = PurePosixPath(path)
        if (parts.is_absolute() or "\\" in path or ":" in path or ".." in parts.parts
                or not path.startswith((PREFIX + "assets/huntersgates/", "asset-library/sources/"))
                or parts.suffix.lower() not in {".json", ".png", ".ogg", ".obj", ".mtl"} or path.lower() in tracked):
            raise ValueError("Unsafe, duplicate or non-art library path")
        tracked.add(path.lower())
        if item.get("license_verified") is not True or item.get("license") not in {"MIT", "CC0-1.0"} or item.get("source") not in NOTICES:
            raise ValueError("Unverified redistribution permission")
        for field in ("author", "source_path", "attribution", "purpose"):
            if not isinstance(item.get(field), str) or not item[field].strip():
                raise ValueError("Incomplete provenance: " + field)
        for field in ("source_url", "license_evidence", "download_file_url"):
            if field not in item:
                continue
            url = urllib.parse.urlsplit(item[field])
            if url.scheme != "https" or not url.hostname or url.username or url.password or url.query:
                raise ValueError("Provenance must use permanent HTTPS URLs without credentials or signed queries")
        file = root.joinpath(*parts.parts)
        if file.is_symlink() or not file.is_file() or root not in file.resolve().parents or file.stat().st_size > 4_000_000:
            raise ValueError("Missing, linked or oversized art")
        data = file.read_bytes()
        if not re.fullmatch(r"[a-f0-9]{64}", item.get("sha256", "")) or hashlib.sha256(data).hexdigest() != item["sha256"]:
            raise ValueError("Asset integrity mismatch: " + path)
        if path.startswith(PREFIX):
            packaged[path.removeprefix(PREFIX)] = data
        notice = NOTICES[item["source"]]
        source_notice = root / "asset-library/licenses" / notice
        packed_notice = root / PREFIX / "META-INF/licenses" / notice
        if not source_notice.is_file() or source_notice.read_bytes() != packed_notice.read_bytes():
            raise ValueError("License notice must be retained verbatim in the addon")
        packaged["META-INF/licenses/" + notice] = packed_notice.read_bytes()
    # Original visual-track assets use a separate, restricted provenance record.
    # No external license is assigned or assumed for the project's own work.
    first_party = manifest.get("first_party_assets", [])
    if not isinstance(first_party, list):
        raise ValueError("Invalid first-party asset catalog")
    original_prefix = PREFIX + "assets/huntersgates/"
    for item in first_party:
        path = item["path"]
        relative = path.removeprefix(original_prefix)
        if (not path.startswith(original_prefix) or
                not re.fullmatch(r"(?:appearance/[a-z0-9_]+\.json|textures/appearance/[a-z0-9_]+/[a-z0-9_]+\.png)", relative)
                or path.lower() in tracked
                or item.get("source_path") != "visuals/resourcepack/assets/huntersgates/" + relative
                or not re.fullmatch(r"[a-f0-9]{40}", item.get("source_commit", ""))):
            raise ValueError("Unsafe or unrecorded first-party asset path")
        if any(not isinstance(item.get(k), str) or not item[k].strip() for k in ("provenance", "purpose")):
            raise ValueError("Incomplete first-party provenance")
        tracked.add(path.lower())
        file = root / path
        source = root / item["source_path"]
        if (file.is_symlink() or source.is_symlink() or not file.is_file() or not source.is_file()
                or root not in file.resolve().parents or root not in source.resolve().parents
                or file.stat().st_size > 4_000_000 or source.stat().st_size > 4_000_000):
            raise ValueError("Missing, linked or oversized original art")
        data = file.read_bytes()
        if (not re.fullmatch(r"[a-f0-9]{64}", item.get("sha256", ""))
                or hashlib.sha256(data).hexdigest() != item["sha256"] or source.read_bytes() != data):
            raise ValueError("First-party asset integrity mismatch: " + path)
        packaged[path.removeprefix(PREFIX)] = data
    for folder in (root / PREFIX / "assets/huntersgates", root / "asset-library/sources"):
        for file in folder.rglob("*"):
            if file.is_file() and file.name != "sounds.json" and file.relative_to(root).as_posix().lower() not in tracked:
                raise ValueError("Unrecorded asset: " + file.relative_to(root).as_posix())
    if jar is not None:
        with zipfile.ZipFile(jar) as archive:
            for name, expected in packaged.items():
                if archive.read(name) != expected:
                    raise ValueError("Packaged asset/notice differs from verified source: " + name)
    return len(manifest["assets"]) + len(first_party)


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path)
    args = parser.parse_args()
    print(f"Verified {verify(jar=args.jar)} licensed asset records and all packaged notices.")
