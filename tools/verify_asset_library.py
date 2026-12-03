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
ART_SUFFIXES = {".json", ".png", ".ogg", ".obj", ".mtl"}
FAMILY_PATH = re.compile(r"(?:addon/src/main/resources/assets/huntersgates/families/|asset-library/families/)([a-z][a-z0-9_]*)/")

# Text-only Minecraft localization is not third-party art. Admit the exact
# reviewed control/item table, never arbitrary files under lang/.
OSTEOFORGE_LANG = PREFIX + "assets/huntersgates/lang/en_us.json"
OSTEOFORGE_KEYS = {
    'key.categories.huntersgates',
    'key.categories.huntersgates.osteoforge',
    'key.categories.huntersgates.sans',
    'key.categories.huntersgates.soul',
    'key.huntersgates.appearance',
    'key.huntersgates.osteoforge_cycle',
    'key.huntersgates.osteoforge_dismiss',
    'key.huntersgates.sans_reflex',
    'key.huntersgates.sans_menu',
    'key.huntersgates.sans_reversal',
    'key.huntersgates.soul_back',
    'key.huntersgates.soul_control',
    'key.huntersgates.soul_down',
    'key.huntersgates.soul_forward',
    'key.huntersgates.soul_left',
    'key.huntersgates.soul_release',
    'key.huntersgates.soul_right',
    'key.huntersgates.soul_up',
    'message.huntersgates.soul_control_inputs',
    'item.huntersgates.smartphone',
    'block.huntersgates.coffee_crop',
    'item.huntersgates.coffee',
    'item.huntersgates.coffee_beans',
    'item.huntersgates.dungeon_ration',
    'item.huntersgates.dungeon_ration.benefit',
    'item.huntersgates.edible_monster_cut',
    'item.huntersgates.food.refresh',
    'item.huntersgates.fries',
    'item.huntersgates.high_protein_meal',
    'item.huntersgates.high_protein_meal.benefit',
    'item.huntersgates.hunter_breakfast',
    'item.huntersgates.hunter_breakfast.benefit',
    'item.huntersgates.mana_infused_meal',
    'item.huntersgates.mana_infused_meal.benefit',
    'item.huntersgates.monster_steak',
    'item.huntersgates.monster_steak.benefit',
    'item.huntersgates.pre_raid_feast',
    'item.huntersgates.pre_raid_feast.benefit',
}


def verify_osteoforge_language(root):
    data = art_bytes(root, OSTEOFORGE_LANG)
    if len(data) > 4096:  # Bounded combined Sans, phone and food localization; exact keys below.
        raise ValueError("Oversized Osteoforge localization")

    def unique_keys(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError("Duplicate Osteoforge localization key")
            result[key] = value
        return result

    try:
        values = json.loads(data.decode("utf-8"), object_pairs_hook=unique_keys)
    except (UnicodeError, json.JSONDecodeError) as error:
        raise ValueError("Invalid Osteoforge localization") from error
    if (not isinstance(values, dict) or set(values) != OSTEOFORGE_KEYS
            or any(not isinstance(value, str) or not value.strip()
                   or len(value) > 128 or not value.isprintable()
                   for value in values.values())):
        raise ValueError("Invalid Osteoforge localization keys or values")
    return data



def safe_relative(path):
    if not isinstance(path, str) or not path:
        raise ValueError("Unsafe asset path")
    parts = PurePosixPath(path)
    if (parts.is_absolute() or "\\" in path or ":" in path or ".." in parts.parts
            or parts.as_posix() != path):
        raise ValueError("Unsafe asset path")
    return parts


def art_bytes(root, path):
    parts = safe_relative(path)
    file = root.joinpath(*parts.parts)
    # Check every component, including a linked directory inside the checkout.
    if (not file.is_file() or root not in file.resolve().parents
            or any(parent.is_symlink() for parent in (file, *file.parents) if parent != root)
            or file.stat().st_size > 4_000_000):
        raise ValueError("Missing, linked or oversized art")
    return file.read_bytes()


def checked_hash(data, expected, label):
    if not isinstance(expected, str) or not re.fullmatch(r"[a-f0-9]{64}", expected) or hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(label)


def family_owner(root, section, item):
    match = FAMILY_PATH.match(item["path"])
    if match is None:
        if item["path"].startswith((PREFIX + "assets/huntersgates/families/", "asset-library/families/")):
            raise ValueError("Unsafe family asset namespace")
        return None
    family = match[1]
    authoring = root / "powers/families" / family / "assets.json"
    if not authoring.is_file() or authoring.is_symlink():
        raise ValueError("Missing canonical family asset provenance")
    document = json.loads(authoring.read_text(encoding="utf-8"))
    records = document.get("records", {}).get(section, [])
    if (document.get("schema") != 1 or document.get("family") != family
            or not isinstance(records, list) or sum(record == item for record in records) != 1):
        raise ValueError("Family asset must match its canonical owner record")
    return family


def family_evidence(root, family, item, tracked):
    evidence = item.get("evidence_files", [])
    if not isinstance(evidence, list):
        raise ValueError("Invalid family evidence files")
    seen = set()
    for record in evidence:
        if not isinstance(record, dict) or set(record) != {"path", "sha256"}:
            raise ValueError("Invalid family evidence record")
        path = record["path"]
        parts = safe_relative(path)
        if (not path.startswith("asset-library/families/" + family + "/")
                or parts.suffix.lower() not in {".txt", ".md", ".json"} or path.lower() in seen):
            raise ValueError("Family evidence must stay in its owning source namespace")
        seen.add(path.lower())
        checked_hash(art_bytes(root, path), record["sha256"], "Family evidence integrity mismatch")
        tracked.add(path.lower())
ORIGINAL_SOURCE = "Hunters & Gates original civic concept"
ORIGINAL_PATH = PREFIX + "assets/huntersgates/textures/gui/civic_theme.png"
ORIGINAL_TEXT_SOURCE = "Hunters & Gates original appearance localization"
ORIGINAL_TEXT_PATH = PREFIX + "assets/huntersgates/lang/en_us.json"
ORIGINAL_PATHS = {ORIGINAL_PATH, PREFIX + "assets/huntersgates/textures/gui/civic_detail.png",
                  PREFIX + "assets/huntersgates/textures/gui/civic_panorama.png",
                  *(PREFIX + "assets/huntersgates/font/" + name + ".json" for name in ("inter", "rajdhani", "orbitron"))}
MODERN_SOURCE = "Hunters & Gates original modern transport"
MODERN_PATHS = {PREFIX + "assets/huntersgates/automobile_models/frame/" + name + ".json"
                for name in ("city_car", "city_taxi", "city_bus", "ambulance", "delivery_van", "freight_truck")}
MODERN_PATHS.add(PREFIX + "assets/huntersgates/textures/entity/automobile/city_palette.png")
PROJECT_ORIGINALS = {ORIGINAL_SOURCE: ORIGINAL_PATHS, MODERN_SOURCE: MODERN_PATHS, ORIGINAL_TEXT_SOURCE: {ORIGINAL_TEXT_PATH}}
NOTICES = {ORIGINAL_SOURCE: "Civic-Original.txt", MODERN_SOURCE: "Modern-Original.txt", ORIGINAL_TEXT_SOURCE: "Appearance-Original.txt", "FxUndertale": "FxUndertale-MIT.txt", "Kenney Particle Pack": "Kenney-CC0.txt", "Quaternius Medieval Weapons": "Quaternius-CC0.txt", "Wings": "Wings-MIT.txt"}
PHONE_SOURCE = "Hunters & Gates original smartphone resources"
PHONE_PATHS = {PREFIX + "assets/huntersgates/models/item/smartphone.json"}
FOOD_SOURCE = "Hunters & Gates original food resources"
FOOD_PATHS = {PREFIX + "assets/huntersgates/models/item/" + name + ".json" for name in
              ("edible_monster_cut", "hunter_breakfast", "high_protein_meal", "mana_infused_meal",
               "dungeon_ration", "monster_steak", "pre_raid_feast", "coffee_beans", "coffee", "fries")}
FOOD_PATHS.add(PREFIX + "assets/huntersgates/blockstates/coffee_crop.json")
FOOD_PATHS.update(PREFIX + "assets/huntersgates/models/block/coffee_crop_age" + str(age) + ".json" for age in range(8))
FONT_PATHS = {family: PREFIX + "assets/huntersgates/font/" + family.lower() + ".ttf"
              for family in ("Inter", "Rajdhani", "Orbitron")}
PROJECT_ORIGINALS[PHONE_SOURCE] = PHONE_PATHS
PROJECT_ORIGINALS[FOOD_SOURCE] = FOOD_PATHS
NOTICES[FOOD_SOURCE] = "Food-Original.txt"
NOTICES["Quaternius Animated Animals"] = "Quaternius-Animated-Animals-CC0.txt"
NOTICES.update({PHONE_SOURCE: "Smartphone-Original.txt", ORIGINAL_SOURCE: "Civic-Original.txt",
                ORIGINAL_TEXT_SOURCE: "Appearance-Original.txt", "Inter": "Inter-OFL.txt",
                "Rajdhani": "Rajdhani-OFL.txt", "Orbitron": "Orbitron-OFL.txt"})


def original_asset_allowed(record, path):
    source=record.get('source')
    allowed=PROJECT_ORIGINALS.get(source,set()) if isinstance(source,str) else set()
    return path in allowed and record.get('license')=='PROJECT-ORIGINAL' and record.get('license_verified') is True


def font_asset_allowed(record, path):
    source=record.get('source')
    return (isinstance(source,str) and source in FONT_PATHS and path==FONT_PATHS[source]
            and record.get('license')=='OFL-1.1' and record.get('license_verified') is True)


def verify(root=ROOT, jar=None):
    root = Path(root).resolve()
    manifest = json.loads((root / "asset-library/manifest.json").read_text(encoding="utf-8"))
    if manifest.get("schema") != 1 or not manifest.get("assets"):
        raise ValueError("Missing versioned asset manifest")
    tracked = set()
    packaged = {}
    for item in manifest["assets"]:
        path = item["path"]
        parts = safe_relative(path)
        family = family_owner(root, "assets", item)
        if (not path.startswith((PREFIX + "assets/huntersgates/", "asset-library/sources/")) and family is None
                or parts.suffix.lower() not in ART_SUFFIXES | {".ttf"} or path.lower() in tracked):
            raise ValueError("Unsafe, duplicate or non-art library path")
        tracked.add(path.lower())
        source = item.get("source")
        original = isinstance(source,str) and source in PROJECT_ORIGINALS
        font_source = isinstance(source,str) and source in FONT_PATHS
        if (item.get("license_verified") is not True or not isinstance(source,str) or not source.strip()
                or family is None and source not in NOTICES
                or original and not original_asset_allowed(item,path)
                or (font_source and not font_asset_allowed(item,path))
                or (not original and not font_source and item.get("license") not in {"MIT", "CC0-1.0"})
                or (parts.suffix.lower() == ".ttf" and not font_source)):
            raise ValueError("Unverified redistribution permission")
        for field in ("author", "source_path", "attribution", "purpose"):
            if not isinstance(item.get(field), str) or not item[field].strip():
                raise ValueError("Incomplete provenance: " + field)
        for field in ("source_url", "license_evidence", "download_file_url"):
            if field not in item:
                if family is not None and field != "download_file_url":
                    raise ValueError("Family art needs permanent source and license evidence")
                continue
            if not isinstance(item[field], str):
                raise ValueError("Invalid provenance URL")
            url = urllib.parse.urlsplit(item[field])
            if url.scheme != "https" or not url.hostname or url.username or url.password or url.query:
                raise ValueError("Provenance must use permanent HTTPS URLs without credentials or signed queries")
        data = art_bytes(root, path)
        checked_hash(data, item.get("sha256"), "Asset integrity mismatch: " + path)
        if family is not None:
            family_evidence(root, family, item, tracked)
        if path.startswith(PREFIX):
            packaged[path.removeprefix(PREFIX)] = data
        if family is not None:
            notice_path = item.get("notice_path")
            safe_relative(notice_path)
            if not re.fullmatch(re.escape(PREFIX + "assets/huntersgates/families/" + family + "/licenses/") + r"[A-Za-z0-9_.-]+\.txt", notice_path):
                raise ValueError("Family license notice must stay in its owning runtime namespace")
            notice_data = art_bytes(root, notice_path)
            if not notice_data.strip():
                raise ValueError("Empty family license notice")
            checked_hash(notice_data, item.get("notice_sha256"), "Family license notice integrity mismatch")
            tracked.add(notice_path.lower())
            packaged[notice_path.removeprefix(PREFIX)] = notice_data
            continue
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
        parts = safe_relative(path)
        family = family_owner(root, "first_party_assets", item)
        relative = path.removeprefix(original_prefix)
        source_path = item.get("source_path")
        if family is not None:
            safe_relative(source_path)
            permitted = (parts.suffix.lower() in ART_SUFFIXES
                         and source_path.startswith("asset-library/families/" + family + "/")
                         and PurePosixPath(source_path).suffix.lower() in ART_SUFFIXES)
        else:
            permitted = (path.startswith(original_prefix)
                and re.fullmatch(r"(?:appearance/[a-z0-9_]+\.json|textures/appearance/[a-z0-9_]+/[a-z0-9_]+\.png)", relative)
                and source_path == "visuals/resourcepack/assets/huntersgates/" + relative)
        if (not permitted or path.lower() in tracked
                or not isinstance(item.get("source_commit"), str)
                or not re.fullmatch(r"[a-f0-9]{40}", item["source_commit"])):
            raise ValueError("Unsafe or unrecorded first-party asset path")
        if any(not isinstance(item.get(k), str) or not item[k].strip() for k in ("provenance", "purpose")):
            raise ValueError("Incomplete first-party provenance")
        tracked.add(path.lower())
        data = art_bytes(root, path)
        checked_hash(data, item.get("sha256"), "First-party asset integrity mismatch: " + path)
        if art_bytes(root, source_path) != data:
            raise ValueError("First-party asset integrity mismatch: " + path)
        if family is not None:
            family_evidence(root, family, item, tracked)
            tracked.add(source_path.lower())
        if path.startswith(PREFIX):
            packaged[path.removeprefix(PREFIX)] = data
    # Verify the exact first-party translation table, and compare its bytes
    # in the packaged JAR alongside the tracked artwork. Do not count it as art.
    lang = root / OSTEOFORGE_LANG
    if lang.exists() or lang.is_symlink():
        data = verify_osteoforge_language(root)
        tracked.add(OSTEOFORGE_LANG.lower())
        packaged[OSTEOFORGE_LANG.removeprefix(PREFIX)] = data
    for folder in (root / PREFIX / "assets/huntersgates", root / "asset-library/sources", root / "asset-library/families"):
        for file in folder.rglob("*"):
            if (file.is_file() and file.relative_to(root).as_posix() != PREFIX + "assets/huntersgates/sounds.json"
                    and file.relative_to(root).as_posix().lower() not in tracked):
                raise ValueError("Unrecorded asset: " + file.relative_to(root).as_posix())
    if jar is not None:
        with zipfile.ZipFile(jar) as archive:
            for name, expected in packaged.items():
                if name not in archive.namelist() or archive.read(name) != expected:
                    raise ValueError("Packaged asset/notice differs from verified source: " + name)
    if (root / "powers/baseline.json").is_file():
        from family_research import assemble, encode
        research=root / "asset-library/research.json"
        expected=encode(assemble(root,manifest))
        if not research.is_file() or research.read_bytes()!=expected:
            raise ValueError("Family research aggregate is missing or stale; regenerate the authored fragments")
    return len(manifest["assets"]) + len(first_party)


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path)
    args = parser.parse_args()
    print(f"Verified {verify(jar=args.jar)} licensed asset records and all packaged notices.")
