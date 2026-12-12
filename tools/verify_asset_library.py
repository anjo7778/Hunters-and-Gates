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

# First-party destruction geometry references vanilla textures by identifier.
# These exact JSONs still require source copies, commit provenance and hashes.
DESTRUCTION_MODELS = frozenset({
    "blockstates/disaster_rubble.json", "blockstates/scorched_masonry.json",
    "models/block/disaster_rubble.json", "models/block/scorched_masonry.json",
})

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
}

PHASE6_LANGUAGE_KEYS = "asset-library/phase6-localization-keys.json"
PHASE6_LANGUAGE_KEYS_SHA256 = "e4ad271b551a521802715e12530667608f84086df5425f7c22063ffe4eeb1ff2"
SANS_RANGED_LANGUAGE_KEYS = "asset-library/sans-ranged-localization-keys.json"
SANS_RANGED_LANGUAGE_KEYS_SHA256 = "96c959544a1962591673324a597e70500fbd900d37b01004ef22ff541b9272cc"
SANS_PRESENTATION_LANGUAGE_KEYS = "asset-library/sans-presentation-localization-keys.json"
SANS_PRESENTATION_LANGUAGE_KEYS_SHA256 = "4354c5b2a13dbb2f8e9e89909d609da5c8298cc466c3b045f632cca54967e984"
AUTHORITY_LANGUAGE_KEYS = "asset-library/authority-localization-keys.json"
AUTHORITY_LANGUAGE_KEYS_SHA256 = "1ff9edaf6923ad9c86d03a35fa3b0516cfbc6cbbbb1331c1091d4be9e57999f1"
FOOD_LANGUAGE_KEYS = "asset-library/food-localization-keys.json"
FOOD_LANGUAGE_KEYS_SHA256 = "b9db9f97f0ab36639b4934e0f7a56172e306530b3826860855cb2f6c4bb3ec14"


def verify_osteoforge_language(root):
    data = art_bytes(root, OSTEOFORGE_LANG)
    expected = set(OSTEOFORGE_KEYS)
    phase6_path = root / PHASE6_LANGUAGE_KEYS
    has_phase6 = phase6_path.exists() or phase6_path.is_symlink()
    if has_phase6:
        declared = art_bytes(root, PHASE6_LANGUAGE_KEYS)
        checked_hash(declared, PHASE6_LANGUAGE_KEYS_SHA256,
                     "Phase 6 localization key catalog integrity mismatch")
        expected.update(json.loads(declared)["keys"])
    food_path = root / FOOD_LANGUAGE_KEYS
    food_model = root / PREFIX / "assets/huntersgates/models/item/hunter_breakfast.json"
    # Bundled first-party food requires its independent catalog; deleting the
    # catalog cannot silently downgrade the combined resource to native-only.
    has_food = (food_path.exists() or food_path.is_symlink()
                or food_model.exists() or food_model.is_symlink())
    food_keys = set()
    if has_food:
        declared = art_bytes(root, FOOD_LANGUAGE_KEYS)
        checked_hash(declared, FOOD_LANGUAGE_KEYS_SHA256,
                     "Food localization key catalog integrity mismatch")
        food_keys.update(json.loads(declared)["keys"])
        expected.update(food_keys)
    ranged_path = root / SANS_RANGED_LANGUAGE_KEYS
    ranged_host = root / "addon/src/main/java/com/huntersandgates/monarch/input/MonarchInputHost.java"
    # Removing the catalog cannot silently remove the operational host's labels.
    has_ranged = ranged_path.exists() or ranged_path.is_symlink() or ranged_host.exists()
    if has_ranged:
        declared = art_bytes(root, SANS_RANGED_LANGUAGE_KEYS)
        checked_hash(declared, SANS_RANGED_LANGUAGE_KEYS_SHA256,
                     "Sans ranged localization key catalog integrity mismatch")
        expected.update(json.loads(declared)["keys"])
    authority_path = root / AUTHORITY_LANGUAGE_KEYS
    authority_host = root / "addon/src/main/java/com/huntersandgates/equipment/AuthorityFragmentItem.java"
    # Operational content cannot silently downgrade its closed localization contract.
    has_authority = authority_path.exists() or authority_path.is_symlink() or authority_host.exists()
    if has_authority:
        declared = art_bytes(root, AUTHORITY_LANGUAGE_KEYS)
        checked_hash(declared, AUTHORITY_LANGUAGE_KEYS_SHA256,
                     "Authority localization key catalog integrity mismatch")
        expected.update(json.loads(declared)["keys"])
    presentation_path = root / SANS_PRESENTATION_LANGUAGE_KEYS
    presentation_hosts = [root / "addon/src/main/java/com/huntersandgates/families/sans/client/ranged" / name
                          for name in ("RangedHudClient.java", "RangedPresentationSettingsScreen.java")]
    # Either operational UI owner requires the exact authored catalog. Removing
    # it and its translations cannot silently downgrade a still-present HUD/UI.
    has_presentation = (presentation_path.exists() or presentation_path.is_symlink()
                        or any(host.exists() or host.is_symlink() for host in presentation_hosts))
    if has_presentation:
        declared = art_bytes(root, SANS_PRESENTATION_LANGUAGE_KEYS)
        checked_hash(declared, SANS_PRESENTATION_LANGUAGE_KEYS_SHA256,
                     "Sans presentation localization key catalog integrity mismatch")
        expected.update(json.loads(declared)["keys"])
    if len(data) > (65536 if has_phase6 else 4096 if has_food else 2048):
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
    if (not isinstance(values, dict) or set(values) != expected
            or any(not isinstance(value, str) or not value.strip()
                   or len(value) > (128 if key in OSTEOFORGE_KEYS or key in food_keys else 256) or not value.isprintable()
                   for key, value in values.items())):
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
ORIGINAL_PATHS = {ORIGINAL_PATH, PREFIX + "assets/huntersgates/textures/gui/civic_detail.png",
                  PREFIX + "assets/huntersgates/textures/gui/civic_panorama.png",
                  *(PREFIX + "assets/huntersgates/font/" + name + ".json" for name in ("inter", "rajdhani", "orbitron"))}
FONT_PATHS = {family: PREFIX + "assets/huntersgates/font/" + family.lower() + ".ttf"
              for family in ("Inter", "Rajdhani", "Orbitron")}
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
MODERN_PATHS.add(PREFIX + "assets/huntersgates/sounds/medical/ambulance_siren.ogg")
PHONE_SOURCE = "Hunters & Gates original smartphone resources"
PHONE_PATHS = {PREFIX + "assets/huntersgates/lang/en_us.json",
               PREFIX + "assets/huntersgates/models/item/smartphone.json",
               PREFIX + "assets/huntersgates/textures/item/device_palette.png"}
PHONE_PATHS.update(PREFIX + "assets/huntersgates/models/item/" + name + ".json"
                   for name in ("hunter_license", "passport", "bank_card", "vehicle_key", "smartwatch", "hunter_scanner", "gate_detector"))
PROJECT_ORIGINALS = {ORIGINAL_SOURCE: ORIGINAL_PATHS, MODERN_SOURCE: MODERN_PATHS, PHONE_SOURCE: PHONE_PATHS, IMMERSION_SOURCE: IMMERSION_PATHS}
ORIGINAL_TEXT_SOURCE = "Hunters & Gates original appearance localization"
ORIGINAL_TEXT_PATH = PREFIX + "assets/huntersgates/lang/en_us.json"
PROJECT_ORIGINALS[ORIGINAL_TEXT_SOURCE] = {ORIGINAL_TEXT_PATH}
NOTICES.update({IMMERSION_SOURCE: "Immersion-Original.txt", PHONE_SOURCE: "Smartphone-Original.txt", ORIGINAL_SOURCE: "Civic-Original.txt", MODERN_SOURCE: "Modern-Original.txt", "FxUndertale": "FxUndertale-MIT.txt", "Kenney Particle Pack": "Kenney-CC0.txt", "Quaternius Medieval Weapons": "Quaternius-CC0.txt", "Wings": "Wings-MIT.txt", "Cleannrooster Assets": "Cleannrooster-MIT.txt", "Quaternius Ultimate Monsters": "QuaterniusMonsters-CC0.txt", "Voxel Weapons and Loot": "ZaddyVoxel-CC0.txt", "Polyy Crystal and Ore Sprites": "Polyy-CC0.txt", "Medieval Items": "MedievalItems-CC0.txt",
           "Inter": "Inter-OFL.txt", "Rajdhani": "Rajdhani-OFL.txt", "Orbitron": "Orbitron-OFL.txt"})
NOTICES[ORIGINAL_TEXT_SOURCE] = "Appearance-Original.txt"
FOOD_SOURCE = "Hunters & Gates original food resources"
FOOD_PATHS = {PREFIX + "assets/huntersgates/models/item/" + name + ".json" for name in
              ("edible_monster_cut", "hunter_breakfast", "high_protein_meal", "mana_infused_meal",
               "dungeon_ration", "monster_steak", "pre_raid_feast", "coffee_beans", "coffee", "fries")}
FOOD_PATHS.add(PREFIX + "assets/huntersgates/blockstates/coffee_crop.json")
FOOD_PATHS.update(PREFIX + "assets/huntersgates/models/block/coffee_crop_age" + str(age) + ".json" for age in range(8))
PROJECT_ORIGINALS[FOOD_SOURCE] = FOOD_PATHS
NOTICES[FOOD_SOURCE] = "Food-Original.txt"
MONARCH_SOURCE = "Hunters & Gates original Monarch resources"
MONARCH_FRAGMENT_MODEL = PREFIX + "assets/huntersgates/models/item/authority_fragment.json"
PROJECT_ORIGINALS[MONARCH_SOURCE] = {MONARCH_FRAGMENT_MODEL}
NOTICES[MONARCH_SOURCE] = "Monarch-Original.txt"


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
    phase6_path = root / "asset-library/phase6-art.json"
    phase6 = json.loads(phase6_path.read_text(encoding="utf-8")) if phase6_path.is_file() else {"schema": 1, "assets": [], "generated_definitions": []}
    if phase6.get("schema") != 1 or not isinstance(phase6.get("assets"), list) or not isinstance(phase6.get("generated_definitions"), list):
        raise ValueError("Invalid Phase 6 asset manifest")
    tracked = set()
    packaged = {}
    for item in manifest["assets"] + phase6["assets"]:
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
        notices = [NOTICES[item["source"]]]
        if path == PREFIX + "assets/huntersgates/lang/en_us.json":
            notices.extend(["Appearance-Original.txt", "Immersion-Original.txt", "Smartphone-Original.txt", "Civic-Original.txt"])
        for notice in dict.fromkeys(notices):
            source_notice = root / "asset-library/licenses" / notice
            packed_notice = root / PREFIX / "META-INF/licenses" / notice
            if not source_notice.is_file() or not packed_notice.is_file() or source_notice.read_bytes() != packed_notice.read_bytes():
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
                and (relative in DESTRUCTION_MODELS or re.fullmatch(r"(?:appearance/[a-z0-9_]+\.json|textures/appearance/[a-z0-9_]+/[a-z0-9_]+\.png)", relative))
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
    # Explicitly reviewed Phase 6 accessory and weapon-family definitions.
    # Do not derive this allowlist from the manifest being validated.
    additional_phase6_models = {
        'models/item/' + name + '.json' for name in '''
        nightglass_charm
        nightglass_charm_focus
        eclipse_lens
        eclipse_lens_focus
        bastion_ring
        bastion_ring_focus
        citadel_ring
        citadel_ring_focus
        springheel_ring
        springheel_ring_focus
        skyrunner_band
        skyrunner_band_focus
        valor_band
        valor_band_focus
        warheart_band
        warheart_band_focus
        cinderbreak_seal
        cinderbreak_seal_focus
        ashen_refuge
        ashen_refuge_focus
        breathstone
        breathstone_focus
        abyssal_lung
        abyssal_lung_focus
        hunters_mark
        hunters_mark_focus
        truthseeker_eye
        truthseeker_eye_focus
        snare_seal
        snare_seal_focus
        gravitic_binding
        gravitic_binding_focus
        field_medic_charm
        field_medic_charm_focus
        lifebond_pendant
        lifebond_pendant_focus
        purity_seal
        purity_seal_focus
        sanctum_relic
        sanctum_relic_focus
        scouts_beacon
        scouts_beacon_focus
        pathfinder_standard
        pathfinder_standard_focus
        iron_covenant
        iron_covenant_focus
        bulwark_emblem
        bulwark_emblem_focus
        frostbind_sigil
        frostbind_sigil_focus
        winters_grasp
        winters_grasp_focus
        emberfang_seal
        emberfang_seal_focus
        dragonfire_signet
        dragonfire_signet_focus
        soul_anchor
        soul_anchor_focus
        monarchs_crown
        nullstone_relic
        argentite_battleaxe
        argentite_battleaxe_haft
        mithril_waraxe
        mithril_waraxe_haft
        adamantite_cleaver
        adamantite_cleaver_haft
        orichalcum_executioner
        orichalcum_executioner_haft
        aetherium_battleaxe
        aetherium_battleaxe_haft
        abyssium_waraxe
        abyssium_waraxe_haft
        astralite_cleaver
        astralite_cleaver_haft
        voidsteel_executioner
        voidsteel_executioner_haft
        primordium_worldsplitter
        primordium_worldsplitter_haft
        argentite_spear
        argentite_spear_tip_focus
        argentite_spear_shaft
        mithril_lance
        mithril_lance_tip_focus
        mithril_lance_shaft
        adamantite_halberd
        adamantite_halberd_tip_focus
        adamantite_halberd_shaft
        orichalcum_glaive
        orichalcum_glaive_tip_focus
        orichalcum_glaive_shaft
        aetherium_spear
        aetherium_spear_tip_focus
        aetherium_spear_shaft
        abyssium_lance
        abyssium_lance_tip_focus
        abyssium_lance_shaft
        astralite_halberd
        astralite_halberd_tip_focus
        astralite_halberd_shaft
        voidsteel_glaive
        voidsteel_glaive_tip_focus
        voidsteel_glaive_shaft
        primordium_skyspike
        primordium_skyspike_tip_focus
        primordium_skyspike_shaft
        argentite_katana
        argentite_katana_wrap_focus
        argentite_katana_wrapped_grip
        mithril_moonblade
        mithril_moonblade_wrap_focus
        mithril_moonblade_wrapped_grip
        adamantite_crimson_edge
        adamantite_crimson_edge_wrap_focus
        adamantite_crimson_edge_wrapped_grip
        orichalcum_sunblade
        orichalcum_sunblade_wrap_focus
        orichalcum_sunblade_wrapped_grip
        aetherium_storm_katana
        aetherium_storm_katana_wrap_focus
        aetherium_storm_katana_wrapped_grip
        abyssium_nightfang
        abyssium_nightfang_wrap_focus
        abyssium_nightfang_wrapped_grip
        astralite_starcleaver
        astralite_starcleaver_wrap_focus
        astralite_starcleaver_wrapped_grip
        voidsteel_eclipse
        voidsteel_eclipse_wrap_focus
        voidsteel_eclipse_wrapped_grip
        primordium_heavens_edge
        primordium_heavens_edge_wrap_focus
        primordium_heavens_edge_wrapped_grip
        argentite_mace
        argentite_mace_impact_core
        argentite_mace_balanced_haft
        mithril_warhammer
        mithril_warhammer_impact_core
        mithril_warhammer_balanced_haft
        adamantite_maul
        adamantite_maul_impact_core
        adamantite_maul_balanced_haft
        orichalcum_sun_mace
        orichalcum_sun_mace_impact_core
        orichalcum_sun_mace_balanced_haft
        aetherium_thunderhammer
        aetherium_thunderhammer_impact_core
        aetherium_thunderhammer_balanced_haft
        abyssium_gravity_maul
        abyssium_gravity_maul_impact_core
        abyssium_gravity_maul_balanced_haft
        astralite_comet_mace
        astralite_comet_mace_impact_core
        astralite_comet_mace_balanced_haft
        voidsteel_dreadhammer
        voidsteel_dreadhammer_impact_core
        voidsteel_dreadhammer_balanced_haft
        primordium_earthshaker
        primordium_earthshaker_impact_core
        primordium_earthshaker_balanced_haft
        argentite_shortbow
        argentite_shortbow_tension_core
        argentite_shortbow_tension_frame
        mithril_repeater
        mithril_repeater_tension_core
        mithril_repeater_tension_frame
        adamantite_longbow
        adamantite_longbow_tension_core
        adamantite_longbow_tension_frame
        orichalcum_arbalest
        orichalcum_arbalest_tension_core
        orichalcum_arbalest_tension_frame
        aetherium_windbow
        aetherium_windbow_tension_core
        aetherium_windbow_tension_frame
        abyssium_boltcaster
        abyssium_boltcaster_tension_core
        abyssium_boltcaster_tension_frame
        astralite_starbow
        astralite_starbow_tension_core
        astralite_starbow_tension_frame
        voidsteel_voidcaster
        voidsteel_voidcaster_tension_core
        voidsteel_voidcaster_tension_frame
        primordium_horizonbow
        primordium_horizonbow_tension_core
        primordium_horizonbow_tension_frame
        '''.split()
    }
    # Phase 6 first-party JSON resource definitions are individually hash-pinned.
    for item in phase6["generated_definitions"]:
        path = item["path"]
        relative = path.removeprefix(PREFIX + "assets/huntersgates/")
        if not path.startswith(PREFIX + "assets/huntersgates/") or (relative not in additional_phase6_models and not re.fullmatch(r"(?:blockstates/(?:argentite_ore|mithril_ore|adamantite_ore|orichalcum_ore|aetherium_ore|abyssium_ore|astralite_ore|voidsteel_ore|primordium_ore)|models/block/(?:argentite_ore|mithril_ore|adamantite_ore|orichalcum_ore|aetherium_ore|abyssium_ore|astralite_ore|voidsteel_ore|primordium_ore)|models/item/(?:argentite_ore|raw_argentite|argentite_ingot|argentite_sword|resonance_crystal|mithril_ore|raw_mithril|mithril_ingot|mithril_sword|flame_crystal|frost_crystal|corrupted_crystal|(?:raw_)?(?:adamantite|orichalcum)(?:_ore|_ingot)?|(?:raw_(?:aetherium|abyssium|astralite)|(?:aetherium|abyssium|astralite)_(?:ore|ingot)|aetherium_blade|abyssium_reaver|astralite_edge)|(?:runefrost|runeblaze|adamantite_guardian|orichalcum_arcanist)_(?:helmet|chestplate|leggings|boots)|(?:mithril|adamantite|orichalcum)_(?:helmet|chestplate|leggings|boots)_blank|raw_voidsteel|voidsteel_ore|voidsteel_ingot|raw_primordium|primordium_ore|primordium_ingot|divine_alloy|(?:precision|protection|swiftness|fury|impact|bulwark|vitality|tenacity|featherfall|leap)(?:_(?:b|a|s|x))?_runestone|skill_runestone_(?:fleet_step|steady_hand|battle_focus|brace|high_step|feather_descent|breath_control|heat_ward|night_sight|recovery|mana_ward|first_aid|field_medic|rally|phalanx|mana_dart|force_pulse|weakening_mark|revealing_mark|repulse)_(?:c|b|a|s|x)|(?:precision_omega|fury_omega|protection_omega|vitality_god|swiftness_god)_runestone|skill_runestone_(?:blink|sanctuary|cleansing_wave|shield_pulse|stasis_field)_(?:omega|god)|mana_crystal_(?:ss|sss|ex|x|omega|god)|guardian_pendant|regeneration_ring|phantom_cloak|sovereign_blade|origin_edge|(?:celestial_guard|origin_regalia)_(?:helmet|chestplate|leggings|boots)|(?:spatial_compass|astral_compass|dimensional_ring|voidstep_ring|suppression_bracelet|nullstrike_bracelet|kinetic_gauntlet|titan_gauntlet|ember_ward|inferno_ward|tidal_pendant|abyss_diver_pendant|windstep_ring|gale_strider_ring|feather_charm|skyfall_cloak|miners_seal|deepforge_seal|clarity_pendant|purifying_amulet|mercy_pendant|lifeweaver_pendant|frost_ward|winterheart_ward)(?:_focus)?|mana_heart|(?:aetherium_vanguard|abyssium_bastion|astralite_strider|voidsteel_aegis|primordium_warden)_(?:helmet|chestplate|leggings|boots)(?:_blank)?|aegis_frame|aegis_core|eternal_aegis|slime_residue|orc_war_sigil|young_dragon_scale|orichalcum_runeblade_core|aetherium_blade_focus|aetherium_blade_core|abyssium_reaver_focus|abyssium_reaver_core|astralite_edge_focus|astralite_edge_core|runefrost_lining|runeblaze_lining|adamantite_guardian_lining|orichalcum_arcanist_lining|resonant_a_core|dragon_scale_matrix|argentite_(?:sword|dagger)_blade|voidsteel_saber(?:_blade|_tempered_blade)?|primordium_greatblade(?:_blade|_tempered_blade)?)|lang/en_us)\.json", relative)) or path.lower() in tracked:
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
    return len(manifest["assets"]) + len(phase6["assets"]) + len(phase6["generated_definitions"]) + len(first_party)


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path)
    args = parser.parse_args()
    print(f"Verified {verify(jar=args.jar)} licensed asset records and all packaged notices.")
