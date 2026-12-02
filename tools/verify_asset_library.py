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
NOTICES = {ORIGINAL_SOURCE: "Civic-Original.txt", "Cleannrooster Assets": "Cleannrooster-MIT.txt", "Quaternius Ultimate Monsters": "QuaterniusMonsters-CC0.txt", "Voxel Weapons and Loot": "ZaddyVoxel-CC0.txt", "Polyy Crystal and Ore Sprites": "Polyy-CC0.txt", "Medieval Items": "MedievalItems-CC0.txt", "FxUndertale": "FxUndertale-MIT.txt", "Kenney Particle Pack": "Kenney-CC0.txt", "Quaternius Medieval Weapons": "Quaternius-CC0.txt", "Wings": "Wings-MIT.txt"}


def verify(root=ROOT, jar=None):
    root = Path(root).resolve()
    manifest = json.loads((root / "asset-library/manifest.json").read_text(encoding="utf-8"))
    if manifest.get("schema") != 1 or not manifest.get("assets"):
        raise ValueError("Missing versioned asset manifest")
    phase6_path = root / "asset-library/phase6-art.json"
    phase6 = json.loads(phase6_path.read_text(encoding="utf-8")) if phase6_path.is_file() else {"schema": 1, "assets": [], "generated_definitions": []}
    if phase6.get("schema") != 1 or not isinstance(phase6.get("assets"), list) or not isinstance(phase6.get("generated_definitions"), list):
        raise ValueError("Invalid Phase 6 asset manifest")
    tracked = set()
    packaged = {}
    for item in manifest["assets"] + phase6["assets"]:
        path = item["path"]
        parts = PurePosixPath(path)
        if (parts.is_absolute() or "\\" in path or ":" in path or ".." in parts.parts
                or not path.startswith((PREFIX + "assets/huntersgates/", "asset-library/sources/"))
                or parts.suffix.lower() not in {".json", ".png", ".ogg", ".obj", ".mtl"} or path.lower() in tracked):
            raise ValueError("Unsafe, duplicate or non-art library path")
        tracked.add(path.lower())
        original = item.get("source") == ORIGINAL_SOURCE
        if (item.get("license_verified") is not True or item.get("source") not in NOTICES
                or (original and (path not in ORIGINAL_PATHS or item.get("license") != "PROJECT-ORIGINAL"))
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
        notice = NOTICES[item["source"]]
        source_notice = root / "asset-library/licenses" / notice
        packed_notice = root / PREFIX / "META-INF/licenses" / notice
        if not source_notice.is_file() or source_notice.read_bytes() != packed_notice.read_bytes():
            raise ValueError("License notice must be retained verbatim in the addon")
        packaged["META-INF/licenses/" + notice] = packed_notice.read_bytes()
    # Phase 6 first-party JSON resource definitions are individually hash-pinned.
    for item in phase6["generated_definitions"]:
        path = item["path"]
        relative = path.removeprefix(PREFIX + "assets/huntersgates/")
        if not path.startswith(PREFIX + "assets/huntersgates/") or not re.fullmatch(r"(?:blockstates/(?:argentite_ore|mithril_ore|adamantite_ore|orichalcum_ore|aetherium_ore|abyssium_ore|astralite_ore|voidsteel_ore|primordium_ore)|models/block/(?:argentite_ore|mithril_ore|adamantite_ore|orichalcum_ore|aetherium_ore|abyssium_ore|astralite_ore|voidsteel_ore|primordium_ore)|models/item/(?:argentite_ore|raw_argentite|argentite_ingot|argentite_sword|resonance_crystal|mithril_ore|raw_mithril|mithril_ingot|mithril_sword|flame_crystal|frost_crystal|corrupted_crystal|(?:raw_)?(?:adamantite|orichalcum)(?:_ore|_ingot)?|(?:raw_(?:aetherium|abyssium|astralite)|(?:aetherium|abyssium|astralite)_(?:ore|ingot)|aetherium_blade|abyssium_reaver|astralite_edge)|(?:runefrost|runeblaze|adamantite_guardian|orichalcum_arcanist)_(?:helmet|chestplate|leggings|boots)|(?:mithril|adamantite|orichalcum)_(?:helmet|chestplate|leggings|boots)_blank|raw_voidsteel|voidsteel_ore|voidsteel_ingot|raw_primordium|primordium_ore|primordium_ingot|divine_alloy|(?:precision|protection|swiftness|fury|impact|bulwark|vitality|tenacity|featherfall|leap)(?:_(?:b|a|s|x))?_runestone|skill_runestone_(?:fleet_step|steady_hand|battle_focus|brace|high_step|feather_descent|breath_control|heat_ward|night_sight|recovery|mana_ward|first_aid|field_medic|rally|phalanx|mana_dart|force_pulse|weakening_mark|revealing_mark|repulse)_(?:c|b|a|s|x)|(?:precision_omega|fury_omega|protection_omega|vitality_god|swiftness_god)_runestone|skill_runestone_(?:blink|sanctuary|cleansing_wave|shield_pulse|stasis_field)_(?:omega|god)|mana_crystal_(?:ss|sss|ex|x|omega|god)|guardian_pendant|regeneration_ring|phantom_cloak|sovereign_blade|origin_edge|(?:celestial_guard|origin_regalia)_(?:helmet|chestplate|leggings|boots)|(?:spatial_compass|astral_compass|dimensional_ring|voidstep_ring|suppression_bracelet|nullstrike_bracelet|kinetic_gauntlet|titan_gauntlet|ember_ward|inferno_ward|tidal_pendant|abyss_diver_pendant|windstep_ring|gale_strider_ring|feather_charm|skyfall_cloak|miners_seal|deepforge_seal|clarity_pendant|purifying_amulet|mercy_pendant|lifeweaver_pendant|frost_ward|winterheart_ward)(?:_focus)?|mana_heart|(?:aetherium_vanguard|abyssium_bastion|astralite_strider|voidsteel_aegis|primordium_warden)_(?:helmet|chestplate|leggings|boots)(?:_blank)?|aegis_frame|aegis_core|eternal_aegis|slime_residue|orc_war_sigil|young_dragon_scale|orichalcum_runeblade_core|aetherium_blade_focus|aetherium_blade_core|abyssium_reaver_focus|abyssium_reaver_core|astralite_edge_focus|astralite_edge_core|runefrost_lining|runeblaze_lining|adamantite_guardian_lining|orichalcum_arcanist_lining|resonant_a_core|dragon_scale_matrix|argentite_(?:sword|dagger)_blade|voidsteel_saber(?:_blade|_tempered_blade)?|primordium_greatblade(?:_blade|_tempered_blade)?)|lang/en_us)\.json", relative) or path.lower() in tracked:
            raise ValueError("Unsafe or duplicate Phase 6 definition")
        if any(not isinstance(item.get(k), str) or not item[k].strip() for k in ("provenance", "purpose")):
            raise ValueError("Incomplete Phase 6 definition provenance")
        file = root / path
        if file.is_symlink() or not file.is_file() or root not in file.resolve().parents or file.stat().st_size > 4_000_000:
            raise ValueError("Missing or unsafe Phase 6 definition")
        data = file.read_bytes()
        if hashlib.sha256(data).hexdigest() != item.get("sha256"):
            raise ValueError("Phase 6 definition integrity mismatch: " + path)
        json.loads(data)
        tracked.add(path.lower())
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
    return len(manifest["assets"]) + len(phase6["assets"]) + len(phase6["generated_definitions"])


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path)
    args = parser.parse_args()
    print(f"Verified {verify(jar=args.jar)} licensed asset records and all packaged notices.")
