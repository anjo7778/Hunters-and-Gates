"""Fail closed on unrecorded art, changed hashes, missing notices or unverified permissions."""
from pathlib import Path, PurePosixPath
import hashlib
import json
import re
import urllib.parse
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PREFIX = "addon/src/main/resources/"
ORIGINAL_SOURCE = "Hunters & Gates original civic concept"
ORIGINAL_PATH = PREFIX + "assets/huntersgates/textures/gui/civic_theme.png"
ORIGINAL_PATHS = {ORIGINAL_PATH, PREFIX + "assets/huntersgates/textures/gui/civic_detail.png",
                  PREFIX + "assets/huntersgates/textures/gui/civic_panorama.png"}
MODERN_SOURCE = "Hunters & Gates original modern transport"
MODERN_PATHS = {PREFIX + "assets/huntersgates/automobile_models/frame/" + name + ".json"
                for name in ("city_car", "city_taxi", "city_bus", "ambulance", "delivery_van", "freight_truck")}
MODERN_PATHS.add(PREFIX + "assets/huntersgates/textures/entity/automobile/city_palette.png")
IMMERSION_SOURCE = "Hunters & Gates original immersion props"
IMMERSION_PATHS = {PREFIX + "assets/huntersgates/models/item/hunter_license.json",
                   PREFIX + "assets/huntersgates/lang/en_us.json",
                   PREFIX + "assets/huntersgates/textures/item/hunter_license.png",
                   PREFIX + "assets/huntersgates/models/item/gate_scanner.json",
                   PREFIX + "assets/huntersgates/textures/item/gate_scanner.png",
                   PREFIX + "assets/huntersgates/models/item/slumber_elixir.json",
                   PREFIX + "assets/huntersgates/textures/item/slumber_elixir.png",
                   PREFIX + "assets/huntersgates/models/item/advanced_gate_scanner.json",
                   PREFIX + "assets/huntersgates/textures/item/advanced_gate_scanner.png",
                   PREFIX + "assets/huntersgates/sounds/emergency/gate_warning.ogg"}
PROJECT_ORIGINALS = {ORIGINAL_SOURCE: ORIGINAL_PATHS, MODERN_SOURCE: MODERN_PATHS, IMMERSION_SOURCE: IMMERSION_PATHS}
NOTICES = {IMMERSION_SOURCE: "Immersion-Original.txt", ORIGINAL_SOURCE: "Civic-Original.txt", MODERN_SOURCE: "Modern-Original.txt", "FxUndertale": "FxUndertale-MIT.txt", "Kenney Particle Pack": "Kenney-CC0.txt", "Quaternius Medieval Weapons": "Quaternius-CC0.txt", "Wings": "Wings-MIT.txt"}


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
        original = item.get("source") in PROJECT_ORIGINALS
        if (item.get("license_verified") is not True or item.get("source") not in NOTICES
                or (original and (path not in PROJECT_ORIGINALS[item["source"]] or item.get("license") != "PROJECT-ORIGINAL"))
                or (not original and item.get("license") not in {"MIT", "CC0-1.0"})):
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
        notices = [NOTICES[item["source"]]]
        if path == PREFIX + "assets/huntersgates/lang/en_us.json":
            notices.append("Appearance-Original.txt")
        for notice in notices:
            source_notice = root / "asset-library/licenses" / notice
            packed_notice = root / PREFIX / "META-INF/licenses" / notice
            if not source_notice.is_file() or not packed_notice.is_file() or source_notice.read_bytes() != packed_notice.read_bytes():
                raise ValueError("License notice must be retained verbatim in the addon")
            packaged["META-INF/licenses/" + notice] = packed_notice.read_bytes()
    for folder in (root / PREFIX / "assets/huntersgates", root / "asset-library/sources"):
        for file in folder.rglob("*"):
            if file.is_file() and file.name != "sounds.json" and file.relative_to(root).as_posix().lower() not in tracked:
                raise ValueError("Unrecorded asset: " + file.relative_to(root).as_posix())
    if jar is not None:
        with zipfile.ZipFile(jar) as archive:
            for name, expected in packaged.items():
                if archive.read(name) != expected:
                    raise ValueError("Packaged asset/notice differs from verified source: " + name)
    return len(manifest["assets"])


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path)
    args = parser.parse_args()
    print(f"Verified {verify(jar=args.jar)} licensed asset records and all packaged notices.")
