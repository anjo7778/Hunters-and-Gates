"""Package a tested first-party addon and publish a new immutable version via CI."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import sys
import tomllib
import urllib.error
import urllib.parse
import urllib.request
import zipfile

import wukong_provider


REPOSITORY = "anjo7778/Hunters-and-Gates"
MOD_ID = "huntersgates"
CHECKSUMS = "SHA256SUMS"
SLS_MIXIN_CONFIG = "huntersgates.sls_icons.mixins.json"
SLS_MIXIN_CLASS = "com/huntersandgates/mixin/client/SlsSkillIconsMixin.class"
SLS_MIXIN_DEFINITION = {"required": False, "minVersion": "0.8",
                        "package": "com.huntersandgates.mixin",
                        "compatibilityLevel": "JAVA_21",
                        "client": ["client.SlsSkillIconsMixin"],
                        "injectors": {"defaultRequire": 0}}
LOST_CITIES_MIXIN_CONFIG = "huntersgates.lostcities.mixins.json"
LOST_CITIES_MIXIN_DEFINITION = {
    "required": True, "minVersion": "0.8",
    "package": "com.huntersandgates.worldgen.lostcities.mixin",
    "plugin": "com.huntersandgates.worldgen.lostcities.mixin.LostCitiesMixinPlugin",
    "compatibilityLevel": "JAVA_21",
    "mixins": ["CityFactorMixin", "ModernRoadCityGradeMixin", "ModernRoadCityReservationMixin",
               "StructureAvoidanceMixin", "DisabledPlannedBridgeMixin",
               "ChunkMapCityGenerationMixin", "ServerChunkCacheCityGenerationMixin",
               "GenerationChunkHolderCityGenerationMixin", "CityConstructionVolumeMixin",
               "CityPlacedFeatureMixin", "CityFeatureWriteProtectionMixin", "LostCitiesConfigAccessor",
               "LostCitiesServerStoppingMixin", "MinecraftServerCityCleanupMixin"],
    "injectors": {"defaultRequire": 1},
}
KOREAN_PRESSER_CONFIG = "huntersgates.korean_presser.mixins.json"
KOREAN_PRESSER_MIXIN = "com/huntersandgates/food/presser/mixin/KoreanPresserRecipeMixin.class"
KOREAN_PRESSER_TABLE = "com/huntersandgates/food/compat/PresserRecipeTable.class"
KOREAN_PRESSER_BRIDGE = "com/huntersandgates/food/compat/NativeKoreanPresser.class"
KOREAN_PRESSER_DEFINITION = {
    "required": True, "minVersion": "0.8", "package": "com.huntersandgates.food.presser.mixin",
    "compatibilityLevel": "JAVA_21", "mixins": ["KoreanPresserRecipeMixin"],
    "injectors": {"defaultRequire": 1},
}
SLR_COMPAT_MIXIN_DEFINITIONS = {
    "huntersgates.mca_revive.mixins.json": {
        "required": True, "minVersion": "0.8",
        "package": "com.huntersandgates.integration.revive.mixin",
        "plugin": "com.huntersandgates.integration.revive.mixin.McaCrimeReviveMixinPlugin",
        "compatibilityLevel": "JAVA_21", "mixins": ["McaCrimePlayerReviveMixin"],
        "injectors": {"defaultRequire": 1},
    },
    "huntersgates.mca_population.mixins.json": {
        "required": True, "minVersion": "0.8",
        "package": "com.huntersandgates.integration.mca.mixin",
        "plugin": "com.huntersandgates.integration.mca.mixin.McaPopulationMixinPlugin",
        "compatibilityLevel": "JAVA_21", "mixins": ["McaOwnedPopulationMixin"],
        "injectors": {"defaultRequire": 1},
    },
    "huntersgates.hunterlife.mixins.json": {
        "required": True, "minVersion": "0.8",
        "package": "com.huntersandgates.integration.hunterlife.mixin",
        "plugin": "com.huntersandgates.integration.hunterlife.mixin.HunterLifeMixinPlugin",
        "compatibilityLevel": "JAVA_21",
        "mixins": ["HunterLifePresenceMixin", "HunterLifeMemoryMixin", "HunterLifePhoneMixin",
                   "HunterLifeActionMixin", "HunterLifeOrderGoalMixin", "HunterLifeTeleportMixin",
                   "HunterLifeSquadMixin"],
        "injectors": {"defaultRequire": 1},
    },
    "huntersgates.slr_aura.mixins.json": {
        "required": True, "minVersion": "0.8",
        "package": "com.huntersandgates.integration.auras.mixin",
        "plugin": "com.huntersandgates.integration.auras.mixin.SlrAuraMixinPlugin",
        "compatibilityLevel": "JAVA_21", "mixins": ["SlrAuraPaletteMixin"],
        "injectors": {"defaultRequire": 1},
    },
}
SLR_COMPAT_MIXIN_DECLARATIONS = {
    "huntersgates.mca_revive.mixins.json": {
        "config": "huntersgates.mca_revive.mixins.json", "requiredMods": ["mcacrime", "playerrevive"]},
    "huntersgates.mca_population.mixins.json": {
        "config": "huntersgates.mca_population.mixins.json", "requiredMods": ["mca", "hunter_society"]},
    "huntersgates.hunterlife.mixins.json": {
        "config": "huntersgates.hunterlife.mixins.json", "requiredMods": ["hunterbond", "hunter_society"]},
    "huntersgates.slr_aura.mixins.json": {
        "config": "huntersgates.slr_aura.mixins.json", "requiredMods": ["slr_aura", "sololeveling"]},
}
REVIEWED_MIXIN_DECLARATIONS = {
    **SLR_COMPAT_MIXIN_DECLARATIONS,
    KOREAN_PRESSER_CONFIG: {"config": KOREAN_PRESSER_CONFIG, "requiredMods": ["korean_food"]},
    "huntersgates.food.mixins.json": {"config": "huntersgates.food.mixins.json"},
    "huntersgates.mixins.json": {"config": "huntersgates.mixins.json"},
    "huntersgates.society.mixins.json": {
        "config": "huntersgates.society.mixins.json", "requiredMods": ["hunter_society"]},
    "huntersgates.npc-locomotion.mixins.json": {
        "config": "huntersgates.npc-locomotion.mixins.json", "requiredMods": ["epicfight"]},
    "huntersgates.client.mixins.json": {"config": "huntersgates.client.mixins.json"},
    "huntersgates.modern.mixins.json": {"config": "huntersgates.modern.mixins.json"},
    "huntersgates.transport.mixins.json": {"config": "huntersgates.transport.mixins.json"},
    "huntersgates.aircraft.mixins.json": {"config": "huntersgates.aircraft.mixins.json"},
    "huntersgates.workshop.mixins.json": {
        "config": "huntersgates.workshop.mixins.json", "requiredMods": ["hunter_society", "slrforge"]},
    "huntersgates.dungeons.mixins.json": {
        "config": "huntersgates.dungeons.mixins.json", "requiredMods": ["slrdungeons"]},
    LOST_CITIES_MIXIN_CONFIG: {"config": LOST_CITIES_MIXIN_CONFIG},
    SLS_MIXIN_CONFIG: {"config": SLS_MIXIN_CONFIG},
}
RECEIPT = "release.json"
# The Phase 6 + food production archive exceeds 20 MiB; retain a bounded 21 MiB
# limit and the independent expanded-size/content checks below.
MAX_JAR = 21 * 1024 * 1024
SHA = re.compile(r"[a-f0-9]{40}")
DIGEST = re.compile(r"[a-f0-9]{64}")
VERSION = re.compile(r"(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?")
PROVIDER_MANIFEST = "META-INF/jarjar/metadata.json"
PROVIDER_FILES = {PROVIDER_MANIFEST, wukong_provider.NESTED_PATH, wukong_provider.SOURCES_PATH}
PROVIDER_DECLARATION = {"jars": [{
    "identifier": {"group": wukong_provider.GROUP, "artifact": wukong_provider.ARTIFACT},
    "version": {"range": "[" + wukong_provider.VERSION + "]", "artifactVersion": wukong_provider.VERSION},
    "path": wukong_provider.NESTED_PATH, "isObfuscated": False,
}]}


class ReleaseError(RuntimeError):
    pass


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def version_at(root: Path) -> str:
    values = re.findall(r"^mod_version=(\S+)\s*$", (root / "addon/gradle.properties").read_text(), re.M)
    if len(values) != 1 or not VERSION.fullmatch(values[0]):
        raise ReleaseError("Expected one safe addon mod_version.")
    return values[0]


def release_ref(version: str, ref: str) -> str:
    tag = "huntersgates-v" + version
    if ref != "refs/heads/release/" + tag:
        raise ReleaseError("Release branch must be release/huntersgates-v<addon mod_version>.")
    return tag


def publish_context(version: str, source_sha: str, environment: dict[str, str]) -> None:
    if (environment.get("GITHUB_ACTIONS") != "true"
            or environment.get("GITHUB_EVENT_NAME") != "push"
            or environment.get("GITHUB_REPOSITORY") != REPOSITORY
            or environment.get("GITHUB_SHA") != source_sha
            or not SHA.fullmatch(source_sha)):
        raise ReleaseError("Publishing requires this repository's exact release-branch push context.")
    release_ref(version, environment.get("GITHUB_REF", ""))


def mixin_configuration(jar: zipfile.ZipFile, name: str) -> dict:
    info = jar.getinfo(name)
    if not 0 < info.file_size <= 4096:
        raise ReleaseError("Unexpected addon mixin configuration size.")
    def unique_object(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ReleaseError("Duplicate addon mixin configuration key.")
            result[key] = value
        return result
    return json.loads(jar.read(info).decode("utf-8"), object_pairs_hook=unique_object)


def inspect_bundled_provider(jar: zipfile.ZipFile, required: bool = False) -> dict | None:
    """Admit only the exact native component and its complete source companion."""
    present = PROVIDER_FILES.intersection(jar.namelist())
    if not present and not required:
        return None
    if present != PROVIDER_FILES:
        raise ReleaseError("The native staff needs its runtime, sources and exact Jar-in-Jar declaration.")
    try:
        # Reuse the bounded, duplicate-key rejecting JSON reader. JSON's false
        # must remain a boolean; integers are not equivalent metadata values.
        declaration = mixin_configuration(jar, PROVIDER_MANIFEST)
        if (json.dumps(declaration, sort_keys=True) != json.dumps(PROVIDER_DECLARATION, sort_keys=True)):
            raise ReleaseError("Unexpected native staff Jar-in-Jar declaration.")
        runtime = jar.read(wukong_provider.NESTED_PATH)
        sources = jar.read(wukong_provider.SOURCES_PATH)
        return {"runtime": wukong_provider.inspect_provider(runtime),
                "sources": wukong_provider.inspect_sources(sources, runtime)}
    except (ValueError, KeyError, UnicodeError, zipfile.BadZipFile) as error:
        raise ReleaseError("Invalid native staff runtime or corresponding source companion.") from error


def inspect_jar(data: bytes, version: str, *, require_provider: bool = False) -> dict | None:
    """Check owned classes and the one separately attributed native component."""
    if not 0 < len(data) <= MAX_JAR:
        raise ReleaseError("Unexpected addon JAR size.")
    try:
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            entries = jar.infolist()
            if len(entries) > 10000 or sum(entry.file_size for entry in entries) > 100 * 1024 * 1024:
                raise ReleaseError("Oversized addon archive.")
            seen = set()
            for entry in entries:
                name = entry.filename
                path = PurePosixPath(name.rstrip("/"))
                if (not name or "\\" in entry.orig_filename or ":" in name or path.is_absolute()
                        or any(part in {"", ".", ".."} for part in name.rstrip("/").split("/"))
                        or name.lower() in seen or ((entry.external_attr >> 16) & 0o170000) == 0o120000):
                    raise ReleaseError("Unsafe or duplicate addon archive entry.")
                seen.add(name.lower())
                if entry.is_dir():
                    continue
                if name.endswith(".class"):
                    if (not name.startswith("com/huntersandgates/") or name.startswith("com/huntersandgates/test/")
                            or re.search(r"(?:GameTests|ClientProbe|Test)(?:\$[^/]*)?\.class$", name)):
                        raise ReleaseError("Production JAR contains test or third-party classes.")
                    header = jar.read(name)[:8]
                    if len(header) != 8 or header[:4] != b"\xca\xfe\xba\xbe" or int.from_bytes(header[6:8], "big") != 65:
                        raise ReleaseError("Expected Java 21 addon bytecode.")
                elif name not in PROVIDER_FILES | SLR_COMPAT_MIXIN_DEFINITIONS.keys() | {SLS_MIXIN_CONFIG, "META-INF/MANIFEST.MF", "META-INF/neoforge.mods.toml", "pack.mcmeta",
                                 "huntersgates.mixins.json",
                                 "huntersgates.food.mixins.json", KOREAN_PRESSER_CONFIG,
                                 "META-INF/licenses/Food-Original.txt",
                                 "huntersgates.society.mixins.json",
                                 "huntersgates.client.mixins.json",
                                 "huntersgates.npc-locomotion.mixins.json",
                                 "huntersgates.lostcities.mixins.json",
                                 "META-INF/licenses/FxUndertale-MIT.txt",
                                 "META-INF/licenses/Kenney-CC0.txt",
                                 "META-INF/licenses/Quaternius-CC0.txt",
                                 "META-INF/licenses/Quaternius-Animated-Animals-CC0.txt",
                                 "META-INF/licenses/Wings-MIT.txt",
                                 "META-INF/licenses/Civic-Original.txt",
                                 "META-INF/licenses/Inter-OFL.txt",
                                 "META-INF/licenses/Rajdhani-OFL.txt",
                                 "META-INF/licenses/Orbitron-OFL.txt",
                                 "META-INF/licenses/Polyy-CC0.txt",
                                 "META-INF/licenses/MedievalItems-CC0.txt",
                                 "META-INF/licenses/ZaddyVoxel-CC0.txt",
                                 "META-INF/licenses/QuaterniusMonsters-CC0.txt",
                                 "META-INF/licenses/Cleannrooster-MIT.txt",
                                 "data/minecraft/tags/block/mineable/pickaxe.json",
                                 "data/minecraft/tags/block/needs_iron_tool.json",
                                 "data/minecraft/tags/block/needs_diamond_tool.json",
                                 "data/minecraft/tags/item/axes.json",
                                 "data/curios/tags/item/ring.json",
                                 "data/curios/tags/item/necklace.json",
                                 "data/curios/tags/item/back.json",
                                 "huntersgates.transport.mixins.json",
                                 "huntersgates.aircraft.mixins.json",
                                 "huntersgates.modern.mixins.json",
                                 "huntersgates.dungeons.mixins.json",
                                 "META-INF/licenses/Smartphone-Original.txt",
                                 "META-INF/licenses/Modern-Original.txt",
                                 "huntersgates.workshop.mixins.json", "META-INF/licenses/Immersion-Original.txt", "META-INF/licenses/Appearance-Original.txt"}:
                    if not name.startswith(("assets/huntersgates/", "data/huntersgates/")) or name.lower().endswith(".jar"):
                        raise ReleaseError("Production JAR contains an unexpected bundled file.")
            # Curios is an external dependency. Permit only our three exact,
            # additive compatibility tags, never its implementation or overrides.
            allowed_curios = {
                "data/curios/tags/item/ring.json": {"huntersgates:regeneration_ring", "huntersgates:dimensional_ring", "huntersgates:voidstep_ring", "huntersgates:suppression_bracelet", "huntersgates:nullstrike_bracelet", "huntersgates:kinetic_gauntlet", "huntersgates:titan_gauntlet", "huntersgates:windstep_ring", "huntersgates:gale_strider_ring", "huntersgates:miners_seal", "huntersgates:deepforge_seal", "huntersgates:bastion_ring", "huntersgates:citadel_ring", "huntersgates:springheel_ring", "huntersgates:skyrunner_band", "huntersgates:valor_band", "huntersgates:warheart_band", "huntersgates:hunters_mark", "huntersgates:truthseeker_eye", "huntersgates:snare_seal", "huntersgates:gravitic_binding", "huntersgates:frostbind_sigil", "huntersgates:winters_grasp", "huntersgates:emberfang_seal", "huntersgates:dragonfire_signet", "huntersgates:nullstone_relic"},
                "data/curios/tags/item/necklace.json": {"huntersgates:guardian_pendant", "huntersgates:eternal_aegis", "huntersgates:mana_heart", "huntersgates:spatial_compass", "huntersgates:astral_compass", "huntersgates:ember_ward", "huntersgates:inferno_ward", "huntersgates:tidal_pendant", "huntersgates:abyss_diver_pendant", "huntersgates:clarity_pendant", "huntersgates:purifying_amulet", "huntersgates:mercy_pendant", "huntersgates:lifeweaver_pendant", "huntersgates:frost_ward", "huntersgates:winterheart_ward", "huntersgates:nightglass_charm", "huntersgates:eclipse_lens", "huntersgates:cinderbreak_seal", "huntersgates:ashen_refuge", "huntersgates:breathstone", "huntersgates:abyssal_lung", "huntersgates:field_medic_charm", "huntersgates:lifebond_pendant", "huntersgates:purity_seal", "huntersgates:sanctum_relic", "huntersgates:scouts_beacon", "huntersgates:pathfinder_standard", "huntersgates:iron_covenant", "huntersgates:bulwark_emblem", "huntersgates:soul_anchor", "huntersgates:monarchs_crown"},
                "data/curios/tags/item/back.json": {"huntersgates:phantom_cloak", "huntersgates:feather_charm", "huntersgates:skyfall_cloak"},
            }
            for name, allowed in allowed_curios.items():
                if name not in seen:
                    continue
                try:
                    raw = jar.read(name)
                    if len(raw) > 4096:
                        raise ValueError("oversized accessory tag")
                    tag = json.loads(raw)
                    if (type(tag) is not dict or set(tag) != {"replace", "values"}
                            or tag["replace"] is not False or not isinstance(tag["values"], list)
                            or any(type(v) is not str for v in tag["values"])
                            or set(tag["values"]) != allowed or len(tag["values"]) != len(allowed)):
                        raise ValueError("non-additive or foreign accessory tag")
                except (ValueError, KeyError, TypeError) as error:
                    raise ReleaseError("Invalid Curios artifact compatibility tag: " + name) from error
            # Only this exact additive vanilla axe tag is authorized.
            axe_tag = "data/minecraft/tags/item/axes.json"
            if axe_tag in seen:
                try:
                    raw = jar.read(axe_tag)
                    allowed_axes = {"huntersgates:argentite_battleaxe", "huntersgates:mithril_waraxe", "huntersgates:adamantite_cleaver", "huntersgates:orichalcum_executioner", "huntersgates:aetherium_battleaxe", "huntersgates:abyssium_waraxe", "huntersgates:astralite_cleaver", "huntersgates:voidsteel_executioner", "huntersgates:primordium_worldsplitter"}
                    tag = json.loads(raw)
                    if (len(raw) > 2048 or type(tag) is not dict or set(tag) != {"replace", "values"}
                            or tag["replace"] is not False or not isinstance(tag["values"], list)
                            or any(type(v) is not str for v in tag["values"])
                            or set(tag["values"]) != allowed_axes or len(tag["values"]) != len(allowed_axes)):
                        raise ValueError("non-additive or foreign axe tag")
                except (ValueError, KeyError, TypeError) as error:
                    raise ReleaseError("Invalid native battleaxe compatibility tag.") from error
            if "com/huntersandgates/huntersgates.class" not in seen:
                raise ReleaseError("Production addon entrypoint is missing.")
            metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
            provider = inspect_bundled_provider(jar, required=require_provider)
            # Match the platform's exact reviewed declarations, including the
            # optional Society dependency gate and the Lost Cities adapter.
            # Unknown fields or conditional dependencies are not interchangeable.
            mixins = metadata.get("mixins", [])
            if (not isinstance(mixins,list) or any(not isinstance(entry,dict)
                    or not isinstance(entry.get("config"),str)
                    or entry != REVIEWED_MIXIN_DECLARATIONS.get(entry["config"])
                    for entry in mixins) or len({entry["config"] for entry in mixins})!=len(mixins)):
                raise ReleaseError("Unexpected or duplicate addon mixin declaration.")
            # Every bundled native configuration must be unambiguous, including
            # the common/server files that do not need a specialized whitelist.
            for config_name in sorted(REVIEWED_MIXIN_DECLARATIONS):
                if config_name.lower() not in seen:
                    continue
                config = mixin_configuration(jar, config_name)
                if type(config) is not dict:
                    raise ReleaseError("Invalid addon mixin configuration object.")
                classes = []
                for side in ("mixins", "client", "server"):
                    names = config.get(side, [])
                    if not isinstance(names, list) or any(type(item) is not str or not item for item in names):
                        raise ReleaseError("Invalid addon mixin class declarations.")
                    classes.extend(names)
                if len(classes) != len(set(classes)):
                    raise ReleaseError("Duplicate addon mixin class declaration.")
            sls_mixins=[entry for entry in mixins if entry["config"]==SLS_MIXIN_CONFIG]
            config_present = SLS_MIXIN_CONFIG.lower() in seen
            class_present = SLS_MIXIN_CLASS.lower() in seen
            if config_present or class_present or sls_mixins:
                if (not config_present or not class_present
                        or sls_mixins != [{"config": SLS_MIXIN_CONFIG}]):
                    raise ReleaseError("Addon mixin configuration, class and metadata must agree.")
                config = mixin_configuration(jar, SLS_MIXIN_CONFIG)
                if (config != SLS_MIXIN_DEFINITION or config.get("required") is not False
                        or type(config["injectors"]["defaultRequire"]) is not int):
                    raise ReleaseError("Unexpected client mixin configuration.")
            lost_mixins = [entry for entry in mixins if entry["config"] == LOST_CITIES_MIXIN_CONFIG]
            lost_classes = [LOST_CITIES_MIXIN_DEFINITION["plugin"]] + [
                LOST_CITIES_MIXIN_DEFINITION["package"] + "." + name
                for name in LOST_CITIES_MIXIN_DEFINITION["mixins"]]
            lost_paths = [name.replace(".", "/") + ".class" for name in lost_classes]
            archive_paths = set(jar.namelist())
            if (lost_mixins or LOST_CITIES_MIXIN_CONFIG.lower() in seen
                    or any(name.lower() in seen for name in lost_paths)):
                if (lost_mixins != [{"config": LOST_CITIES_MIXIN_CONFIG}]
                        or LOST_CITIES_MIXIN_CONFIG.lower() not in seen
                        or any(name not in archive_paths for name in lost_paths)):
                    raise ReleaseError("Lost Cities mixin configuration, owned classes and metadata must agree.")
                config = mixin_configuration(jar, LOST_CITIES_MIXIN_CONFIG)
                if (config != LOST_CITIES_MIXIN_DEFINITION or config.get("required") is not True
                        or type(config["injectors"]["defaultRequire"]) is not int):
                    raise ReleaseError("Unexpected Lost Cities mixin configuration.")
            presser_paths = (KOREAN_PRESSER_CONFIG, KOREAN_PRESSER_MIXIN, KOREAN_PRESSER_TABLE, KOREAN_PRESSER_BRIDGE)
            presser_mixins = [entry for entry in mixins if entry["config"] == KOREAN_PRESSER_CONFIG]
            if presser_mixins or any(name.lower() in seen for name in presser_paths):
                if (presser_mixins != [REVIEWED_MIXIN_DECLARATIONS[KOREAN_PRESSER_CONFIG]]
                        or any(name not in archive_paths for name in presser_paths)):
                    raise ReleaseError("Korean presser mixin, snapshot table, bridge and exact optional metadata must agree.")
                config = mixin_configuration(jar, KOREAN_PRESSER_CONFIG)
                if (config != KOREAN_PRESSER_DEFINITION or config.get("required") is not True
                        or type(config["injectors"]["defaultRequire"]) is not int):
                    raise ReleaseError("Unexpected Korean presser mixin configuration.")
            for name, expected in SLR_COMPAT_MIXIN_DEFINITIONS.items():
                declarations = [entry for entry in mixins if entry["config"] == name]
                classes = [expected["plugin"]] + [expected["package"] + "." + item for item in expected["mixins"]]
                paths = [item.replace(".", "/") + ".class" for item in classes]
                if declarations or name in archive_paths or any(path in archive_paths for path in paths):
                    if (declarations != [SLR_COMPAT_MIXIN_DECLARATIONS[name]]
                            or name not in archive_paths or any(path not in archive_paths for path in paths)):
                        raise ReleaseError("SLR compatibility configuration, provider conditions and owned classes must agree: " + name)
                    config = mixin_configuration(jar, name)
                    # JSON identity keeps booleans distinct from integer values.
                    if json.dumps(config, sort_keys=True) != json.dumps(expected, sort_keys=True):
                        raise ReleaseError("Unexpected SLR compatibility mixin configuration: " + name)
            if "huntersgates.food.mixins.json" in seen:
                config = json.loads(jar.read("huntersgates.food.mixins.json"))
                if config != {"required": True, "minVersion": "0.8", "package": "com.huntersandgates.food.mixin",
                              "compatibilityLevel": "JAVA_21", "mixins": ["FoodExhaustionMixin"],
                              "injectors": {"defaultRequire": 1}}:
                    raise ReleaseError("Food mixin configuration does not match the bounded native hunger hook.")
                if ("com/huntersandgates/food/mixin/foodexhaustionmixin.class" not in seen
                        or sum(item.get("config") == "huntersgates.food.mixins.json"
                               for item in metadata.get("mixins", [])) != 1):
                    raise ReleaseError("Food mixin class and sole metadata declaration must accompany its configuration.")
    except (zipfile.BadZipFile, KeyError, UnicodeError, tomllib.TOMLDecodeError, json.JSONDecodeError) as error:
        raise ReleaseError("Invalid NeoForge addon archive or metadata.") from error
    mods = metadata.get("mods", [])
    if (metadata.get("modLoader") != "javafml" or len(mods) != 1
            or mods[0].get("modId") != MOD_ID or mods[0].get("version") != version):
        raise ReleaseError("Addon metadata does not match the sole expected mod and version.")
    dependencies = {item.get("modId"): item for item in metadata.get("dependencies", {}).get(MOD_ID, [])}
    for mod, expected in {"minecraft": "[1.21.1]", "neoforge": "[21.1.259,21.2)", "sololeveling": "[1.3.3]"}.items():
        if dependencies.get(mod, {}).get("type") != "required" or dependencies[mod].get("versionRange") != expected:
            raise ReleaseError("Addon metadata does not match the tested native dependency versions.")
    return provider


def verified_results(path: Path, source_sha: str) -> dict:
    result = json.loads(path.read_text())
    if result.get("commit") != source_sha:
        raise ReleaseError("Test evidence must belong to the exact source commit being packaged.")
    for name, minimum in (("unit_tests", 16), ("native_integration", 33)):
        suite = result.get(name, {})
        if (suite.get("status") != "pass" or type(suite.get("tests")) is not int
                or suite["tests"] < minimum or suite.get("failed") != 0 or suite.get("skipped") != 0):
            raise ReleaseError("Both complete unit and native test suites must pass before packaging.")
    return {name: result[name]["tests"] for name in ("unit_tests", "native_integration")}


def verified_society_results(root: Path) -> dict | None:
    from collect_addon_results import SOCIETY_SOURCE, benchmark_log_captures, society_coverage
    if not (root / SOCIETY_SOURCE).is_file():
        return None
    evidence = root / "test-results/powers"
    recorded_result = json.loads((evidence / "result.json").read_text())
    try:
        captures = benchmark_log_captures(root, recorded_result.get("commit"))
    except (OSError, ValueError, TypeError) as error:
        raise ReleaseError("Native intelligence benchmark original-log verification failed.") from error
    actual = society_coverage(root, [evidence / "gametest-world/gametest-results.xml"],
                              [evidence / "gametest-without-society/gametest-results.xml"], captures=captures)
    recorded = recorded_result.get("society_coverage")
    if actual.get("status") != "pass" or recorded != actual:
        raise ReleaseError("Every current expanded society GameTest must pass exactly once; wire and tournament suppression tests must also pass without Hunter Society.")
    return {domain: result["passed"] for domain, result in actual["domains"].items()} | {
        "wire_without_optional_society": actual["without_optional_society"]["passed"],
        "tournament_suppression_without_optional_society": actual["tournament_suppression_without_optional_society"]["passed"]}


def verified_progression_results(root: Path) -> dict | None:
    from uncapped_native_evidence import MARKER, verify
    if not (root / MARKER).is_file():
        return None
    evidence = root / "test-results/powers"
    try:
        recorded = json.loads((evidence / "result.json").read_text())["shared_progression_coverage"]
        actual = verify(root, evidence / "gametest-world/gametest-results.xml",
                        evidence / "gametest-without-society/gametest-results.xml")
    except (OSError, ValueError, KeyError, TypeError) as error:
        raise ReleaseError("Missing current shared progression native coverage.") from error
    if actual is None or actual.get("status") != "pass" or actual != recorded:
        raise ReleaseError("Every shared progression native regression must pass exactly once in both original runtime profiles.")
    return {name: data["passed"] for name, data in actual["profiles"].items()}

def package(root: Path, output: Path, source_sha: str) -> dict:
    if not SHA.fullmatch(source_sha):
        raise ReleaseError("A full source commit SHA is required.")
    version = version_at(root)
    filename = f"{MOD_ID}-{version}.jar"
    data = (root / "addon/build/libs" / filename).read_bytes()
    provider = inspect_jar(data, version, require_provider=(
        root / "addon/src/main/resources" / PROVIDER_MANIFEST).is_file())
    if (root / "asset-library/manifest.json").is_file():
        from verify_asset_library import verify
        verify(root, io.BytesIO(data))
    if (root / "addon/src/main/resources/data/huntersgates/powers/catalog.json").is_file():
        from family_evidence import catalog_at, catalog_hash_at, verify_gameplay
        try:
            verify_gameplay(catalog_at(root),json.loads((root / "test-results/powers/family-evidence.json").read_text()),source_sha,catalog_hash_at(root))
            verify_gameplay(catalog_at(root),json.loads((root / "test-results/powers/family-evidence-without-society.json").read_text()),source_sha,catalog_hash_at(root),with_npcs=False)
        except (OSError,ValueError,KeyError,TypeError) as error:
            raise ReleaseError("Every current family kit must pass native player/NPC and absent-Society player coverage before packaging.") from error
    record = {"schema": 1, "repository": REPOSITORY, "source_sha": source_sha,
              "version": version, "tag": "huntersgates-v" + version, "filename": filename,
              "size": len(data), "sha256": digest(data),
              "tests": verified_results(root / "test-results/powers/result.json", source_sha)}
    if provider is not None:
        record["bundled_providers"] = {"wukong": provider}
    if society := verified_society_results(root):
        record["tests"]["society_coverage"] = society
    if progression := verified_progression_results(root):
        record["tests"]["shared_progression_coverage"] = progression
    if output.exists() and any(output.iterdir()):
        raise ReleaseError("Packaging destination must be empty; stale artifacts are not reused.")
    output.mkdir(parents=True, exist_ok=True)
    (output / filename).write_bytes(data)
    (output / CHECKSUMS).write_text(f"{record['sha256']}  {filename}\n", encoding="ascii", newline="\n")
    (output / RECEIPT).write_text(json.dumps(record, indent=2) + "\n", encoding="utf-8")
    return record


def verify_bundle(root: Path, folder: Path, source_sha: str, expected_sha256: str, expected_size: int) -> tuple[dict, bytes, bytes]:
    """Recheck against independent build-job outputs, not just bundled checksums."""
    version = version_at(root)
    record = json.loads((folder / RECEIPT).read_text())
    filename = f"{MOD_ID}-{version}.jar"
    if {p.name for p in folder.iterdir()} != {filename, CHECKSUMS, RECEIPT} or any(p.is_symlink() or not p.is_file() for p in folder.iterdir()):
        raise ReleaseError("Only the verified addon, checksum and build receipt may be published.")
    if (not SHA.fullmatch(source_sha) or not DIGEST.fullmatch(expected_sha256)
            or record.get("schema") != 1 or record.get("repository") != REPOSITORY
            or record.get("source_sha") != source_sha or record.get("version") != version
            or record.get("tag") != "huntersgates-v" + version or record.get("filename") != filename
            or record.get("sha256") != expected_sha256 or record.get("size") != expected_size):
        raise ReleaseError("Downloaded artifact does not match the tested source and build outputs.")
    data = (folder / filename).read_bytes()
    checksums = (folder / CHECKSUMS).read_bytes()
    if (len(data) != expected_size or digest(data) != expected_sha256
            or checksums != f"{expected_sha256}  {filename}\n".encode("ascii")):
        raise ReleaseError("Downloaded addon checksum or size mismatch.")
    provider = inspect_jar(data, version, require_provider=(
        root / "addon/src/main/resources" / PROVIDER_MANIFEST).is_file())
    expected_providers = {"wukong": provider} if provider is not None else None
    if record.get("bundled_providers") != expected_providers:
        raise ReleaseError("Release receipt does not bind the exact native provider and source companion.")
    return record, data, checksums


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


class GitHub:
    def __init__(self, token: str):
        if not token:
            raise ReleaseError("The publication job token is missing.")
        self.token = token
        self.opener = urllib.request.build_opener(_NoRedirect())

    def request(self, method: str, path: str, *, payload=None, data=None, upload=False, missing=False):
        host = "uploads.github.com" if upload else "api.github.com"
        if not path.startswith("/repos/" + REPOSITORY + "/"):
            raise ReleaseError("Release API request is outside the fixed project.")
        headers = {"Accept": "application/vnd.github+json", "Authorization": "Bearer " + self.token,
                   "X-GitHub-Api-Version": "2026-03-10", "User-Agent": "huntersgates-release"}
        if payload is not None:
            data = json.dumps(payload).encode()
            headers["Content-Type"] = "application/json"
        elif data is not None:
            headers["Content-Type"] = "application/octet-stream"
        request = urllib.request.Request("https://" + host + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=60) as response:
                body = response.read(2 * 1024 * 1024 + 1)
                if len(body) > 2 * 1024 * 1024:
                    raise ReleaseError("Unexpectedly large release API response.")
                return json.loads(body)
        except urllib.error.HTTPError as error:
            if missing and error.code == 404:
                return None
            raise ReleaseError(f"GitHub release request failed with HTTP {error.code}; no published version is overwritten.") from error
        except urllib.error.URLError as error:
            raise ReleaseError("GitHub release service could not be reached.") from error


def release_body(record: dict) -> str:
    distribution = "This download contains only the Hunters & Gates addon. Its third-party dependencies are separate downloads."
    if provider := record.get("bundled_providers", {}).get("wukong"):
        runtime, sources = provider["runtime"], provider["sources"]
        distribution = (
            "This download contains the Hunters & Gates addon with the separately licensed native Wukong staff runtime "
            f"`{runtime['version']}` at `{runtime['path']}`. "
            f"Its complete corresponding-source archive is included at `{sources['path']}` and is not loaded as a mod. "
            "Both component archives include their license, attribution and asset provenance. "
            "Other required mods remain separate downloads.")
    return (f"Hunter powers {record['version']} for Minecraft 1.21.1, NeoForge 21.1.259 and SLR 1.3.3.\n\n"
            f"Source commit: `{record['source_sha']}`\n\n"
            f"SHA-256: `{record['sha256']}`\n\nSize: {record['size']} bytes.\n\n"
            f"Passed {record['tests']['unit_tests']} unit tests and {record['tests']['native_integration']} native Minecraft GameTests. "
            "Publication also requires ordinary rendered singleplayer, city native/rendered checks, "
            "complete modern paid passenger and private-aircraft journeys, the coastal ferry with its native clock-pause check, "
            "and independent city/modern generation-order jobs on this source. "
            "Their separate artifacts retain native identities, actual save/reopen records and original framebuffer captures. "
            "Physical combat input and visual polish remain separate playtests.\n\n"
            f"[Phase 4 player guide](https://github.com/{REPOSITORY}/blob/{record['source_sha']}/docs/PHASE4_PLAYER_GUIDE.md) "
            f"and [Phase 6 source acceptance record](https://github.com/{REPOSITORY}/blob/{record['source_sha']}/docs/PHASE6_NATIVE_COMPLETION_STATUS.md). "
            f"The [current Phase 6 acceptance and activation record](https://github.com/{REPOSITORY}/blob/main/docs/PHASE6_NATIVE_COMPLETION_STATUS.md) "
            "tracks the separately verified released-pack activation. "
            "Managed installation uses the separately accepted pack manifest and lock on main.\n\n"
            "Licensed visual asset notices are included in META-INF/licenses; the repository asset library records provenance.\n\n"
            + distribution)


def publish_verified(client: GitHub, record: dict, jar: bytes, checksums: bytes) -> dict:
    """Create or finish our matching draft; never edit a published release or tag."""
    base = "/repos/" + REPOSITORY
    tag = record["tag"]
    main_ref = client.request("GET", base + "/git/ref/heads/main")
    main_sha = main_ref.get("object", {}).get("sha", "")
    if main_ref.get("object", {}).get("type") != "commit" or not SHA.fullmatch(main_sha):
        raise ReleaseError("Cannot verify the reviewed main branch.")
    source = client.request("GET", base + "/git/commits/" + record["source_sha"])
    main = client.request("GET", base + "/git/commits/" + main_sha)
    source_tree = source.get("tree", {}).get("sha", "")
    if not SHA.fullmatch(source_tree) or source_tree != main.get("tree", {}).get("sha"):
        raise ReleaseError("Release source tree must match current main before publication.")
    release = client.request("GET", base + "/releases/tags/" + tag, missing=True)
    # Include drafts even on API installations where lookup-by-tag only finds published releases.
    if release is None:
        for page in range(1, 101):
            releases = client.request("GET", base + f"/releases?per_page=100&page={page}")
            release = next((item for item in releases if item.get("tag_name") == tag), None)
            if release is not None or len(releases) < 100:
                break
        else:
            raise ReleaseError("Release history exceeds the bounded lookup limit.")
    expected_body = release_body(record)
    if release is not None and (release.get("draft") is not True
                                or release.get("prerelease") is not True
                                or release.get("target_commitish") != record["source_sha"]
                                or release.get("body") != expected_body):
        raise ReleaseError("This version already exists or its draft differs; published versions cannot be overwritten.")
    ref = client.request("GET", base + "/git/ref/tags/" + tag, missing=True)
    if ref is not None and (ref.get("object", {}).get("type") != "commit"
                            or ref.get("object", {}).get("sha") != record["source_sha"]):
        # Annotated or differently targeted tags are deliberately not repointed.
        raise ReleaseError("Existing release tag does not point directly at the tested source commit.")
    if ref is None:
        client.request("POST", base + "/git/refs", payload={"ref": "refs/tags/" + tag, "sha": record["source_sha"]})
    if release is None:
        release = client.request("POST", base + "/releases", payload={
            "tag_name": tag, "target_commitish": record["source_sha"],
            "name": "Hunters & Gates " + record["version"], "body": expected_body,
            "draft": True, "prerelease": True, "make_latest": "false"})
    release_id = release.get("id")
    if type(release_id) is not int or release_id <= 0:
        raise ReleaseError("Invalid draft release identifier.")
    assets_path = base + f"/releases/{release_id}/assets"
    expected = {record["filename"]: jar, CHECKSUMS: checksums}
    assets = client.request("GET", assets_path)
    if len({asset.get("name") for asset in assets}) != len(assets) or any(asset.get("name") not in expected for asset in assets):
        raise ReleaseError("Draft contains unexpected assets; nothing will be overwritten.")
    existing = {asset["name"]: asset for asset in assets}
    for name, data in expected.items():
        asset = existing.get(name)
        if asset is None:
            asset = client.request("POST", assets_path + "?name=" + urllib.parse.quote(name, safe=""), data=data, upload=True)
        if (asset.get("name") != name or asset.get("state") != "uploaded"
                or asset.get("size") != len(data) or asset.get("digest") != "sha256:" + digest(data)):
            raise ReleaseError("Release asset hash/size verification failed; draft remains unpublished.")
    published = client.request("PATCH", base + f"/releases/{release_id}", payload={"draft": False, "prerelease": True, "make_latest": "false"})
    if published.get("draft") is not False or published.get("tag_name") != tag or published.get("prerelease") is not True:
        raise ReleaseError("Release publication response did not match the requested prerelease.")
    return {"name": "Hunters & Gates powers", "repository": REPOSITORY, "modId": MOD_ID,
            "version": record["version"], "tag": tag, "filename": record["filename"],
            "url": f"https://github.com/{REPOSITORY}/releases/download/{tag}/{record['filename']}",
            "size": record["size"], "sha256": record["sha256"], "side": "both"}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("validate-ref", "package", "publish"))
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--artifact-dir", type=Path)
    parser.add_argument("--source-sha", default=os.environ.get("GITHUB_SHA", ""))
    parser.add_argument("--expected-sha256")
    parser.add_argument("--expected-size", type=int)
    args = parser.parse_args()
    root = args.root.resolve()
    version = version_at(root)
    if args.command == "validate-ref":
        print(release_ref(version, os.environ.get("GITHUB_REF", "")))
        return
    folder = args.artifact_dir or root / "addon/build/release"
    if args.command == "package":
        record = package(root, folder, args.source_sha)
        if output := os.environ.get("GITHUB_OUTPUT"):
            with open(output, "a", encoding="utf-8") as stream:
                for name in ("version", "filename", "size", "sha256"):
                    stream.write(f"{name}={record[name]}\n")
        print(json.dumps(record, indent=2))
    else:
        publish_context(version, args.source_sha, dict(os.environ))
        record, jar, checksums = verify_bundle(root, folder, args.source_sha, args.expected_sha256 or "", args.expected_size)
        pin = publish_verified(GitHub(os.environ.get("GH_TOKEN", "")), record, jar, checksums)
        text = json.dumps({"first_party": [pin]}, indent=2)
        print(text)
        if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
            with open(summary, "a", encoding="utf-8") as stream:
                stream.write("### Published first-party prerelease\n\n```json\n" + text + "\n```\n")


if __name__ == "__main__":
    try:
        main()
    except (ReleaseError, OSError, ValueError) as error:
        print("Release stopped: " + str(error), file=sys.stderr)
        sys.exit(1)
