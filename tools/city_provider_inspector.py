"""Bundled, closed inspector for the stock CityWorld parking provider.

Inspection contract copied from Hunters-and-Gates commit
6d28423e8158e6625126a1b5f1edae7b24890316, tools/city_provider_package.py.
The reviewed stock-provider inventory also includes its creation/planning
adapters, immutable facility reservations and architecture identity. This
consumer retains its own closed contract rather than importing pack code.
Expected provenance is independently pinned in the immutable managed definition,
not read from the candidate JAR. This module never fetches or executes pack code.
A valid package is not a native gameplay qualification or release authorization.
"""
from __future__ import annotations

import hashlib
import io
import json
import re
import stat
import struct
import tomllib
import zipfile
import zlib

MOD_ID = "huntersgates_city_provider"
VERSION = "0.1.0-parking-pilot.1"
FILENAME = f"huntersgates-city-provider-{VERSION}.jar"
PRESET_ID = f"{MOD_ID}:parking_pilot"
PROVENANCE = "META-INF/huntersgates-city-provider.json"
PACKAGE_ROOT = "addon/src/cityProviderPackage/resources/"
PROVIDER_ROOT = "addon/src/cityProvider/resources/"
SETTINGS = f"data/{MOD_ID}/cityworld/world_settings/parking_pilot.json"
PRESET = f"data/{MOD_ID}/worldgen/world_preset/parking_pilot.json"
WORLD_TAG = "data/minecraft/tags/worldgen/world_preset/normal.json"
LANG = f"assets/{MOD_ID}/lang/en_us.json"
PALETTE = "data/cityworld/tags/block/palette/modern/street/surface.json"
DESCRIPTOR = "META-INF/neoforge.mods.toml"
NOTICE = "NOTICE-CITY-PROVIDER.txt"
LOCK = "addon/modern-city-dependencies.lock.json"
LOCK_SHA256 = "20cce3ac4dcc5815e9f674c5ef8af667b301a1171ed53841cfca728a3bba3722"
PINS_SHA256 = "0cc469081c3d051a257377219a9cfb770954e1e5f70aeef0ad92945f4b30e9a7"
NOTICE_SHA256 = "c983c860868e19a63e0a4b76b0f971776029d548060acfbe7d6971cdb3d68303"
ACCEPTED_ROOT = "addon/src/cityParkingTest/resources/data/huntersgates_city_parking_test/"
ACCEPTED_SETTINGS = ACCEPTED_ROOT + "cityworld/world_settings/native_parking.json"
ACCEPTED_PRESET = ACCEPTED_ROOT + "worldgen/world_preset/native_parking.json"
CLASSES = frozenset("com/huntersandgates/cityprovider/" + name + ".class"
                    for name in ("CityWorldProvider", "CityWorldProvider$TellusOrigin",
                                 "CityWorldProvider$CreationAdapter", "CityWorldProvider$PlanningAdapter",
                                 "CityWorldFacilityReservations", "CityArchitectureIdentity"))
RESOURCES = {name: PACKAGE_ROOT + name for name in (DESCRIPTOR, NOTICE, SETTINGS, PRESET, WORLD_TAG, LANG)}
RESOURCES[PALETTE] = PROVIDER_ROOT + PALETTE
FILES = CLASSES | RESOURCES.keys() | {"META-INF/MANIFEST.MF", PROVENANCE}
SOURCE_INPUTS = frozenset(RESOURCES.values()) | {
    "addon/build.gradle", "addon/gradle.properties", LOCK, "tools/city_provider_package.py",
    "addon/src/cityProvider/java/com/huntersandgates/cityprovider/CityWorldProvider.java",
    "addon/src/cityProvider/java/com/huntersandgates/cityprovider/CityWorldFacilityReservations.java",
    "addon/src/cityProvider/java/com/huntersandgates/cityprovider/CityArchitectureIdentity.java",
    "docs/modern-city-overhaul/OPTIONAL_PARKING_PACKAGE.md", ACCEPTED_SETTINGS, ACCEPTED_PRESET,
}
# Both shapes are closed and must be selected by the independently pinned
# definition receipt, never by the candidate archive. The earlier published
# two-class parking contract remains exact; mixed/partial shapes are rejected.
LEGACY_CLASSES = frozenset("com/huntersandgates/cityprovider/" + name + ".class"
                           for name in ("CityWorldProvider", "CityWorldProvider$TellusOrigin"))
LEGACY_SOURCE_INPUTS = SOURCE_INPUTS - {
    "addon/src/cityProvider/java/com/huntersandgates/cityprovider/CityWorldFacilityReservations.java",
    "addon/src/cityProvider/java/com/huntersandgates/cityprovider/CityArchitectureIdentity.java",
}
REVIEWED_INVENTORIES = frozenset(((SOURCE_INPUTS, CLASSES), (LEGACY_SOURCE_INPUTS, LEGACY_CLASSES)))
MAX_JAR, MAX_EXPANDED, MAX_ENTRY, MAX_ENTRIES = 256 * 1024, 512 * 1024, 128 * 1024, 64
FIXED_TIME = (1980, 2, 1, 0, 0, 0)  # Gradle's preserveFileTimestamps=false value.
SHA = re.compile(r"[0-9a-f]{64}\Z")
REVISION = re.compile(r"[0-9a-f]{40}\Z")
SCOPE = "optional_stock_cityworld_parking_package_only"
BUILD_PROPERTIES = {"mod_id": "huntersgates", "mod_version": "0.6.0-alpha.5",
                    "minecraft_version": "1.21.1", "neo_version": "21.1.259"}
SETTINGS_VALUE = {
    "features": {"includeSchematics": True}, "world": {"maxBuildingFloors": 32, "wildDecoration": "VANILLA"},
    "shops": {"enabled": False}, "spawns": {"spawnBeings": 0.0, "spawnBaddies": 0.0, "spawnVagrants": 0.0},
    "cities": {"vanillaTerrain": True, "spacing": 2048, "districts": 2, "districtsVariance": 0,
               "levelRange": 12, "maxWater": 0.25, "minNear": 0.6, "rivers": False},
}
PRESET_VALUE = {"dimensions": {
    "minecraft:overworld": {"type": "minecraft:overworld", "generator": {
        "type": "cityworld:city", "made_with": 73, "settings": PRESET_ID, "style": "modern",
        "biome_source": {"type": "cityworld:climate"}, "terrain": "vanilla"}},
    "minecraft:the_nether": {"type": "minecraft:the_nether", "generator": {"type": "minecraft:noise",
        "settings": "minecraft:nether", "biome_source": {"type": "minecraft:multi_noise", "preset": "minecraft:nether"}}},
    "minecraft:the_end": {"type": "minecraft:the_end", "generator": {"type": "minecraft:noise",
        "settings": "minecraft:end", "biome_source": {"type": "minecraft:the_end"}}},
}}
METADATA = {
    "modLoader": "javafml", "loaderVersion": "[4,)", "license": "All Rights Reserved",
    "mods": [{"modId": MOD_ID, "version": VERSION, "displayName": "Hunters & Gates CityWorld Parking Pilot",
              "description": "Optional CityWorld parking endpoints for Hunters and Gates. Select Parking Pilot when creating a new world; service commissioning remains explicit."}],
    "dependencies": {MOD_ID: [{"modId": name, "type": kind, "versionRange": version, "ordering": ordering, "side": "BOTH"}
        for name, kind, version, ordering in (
            ("huntersgates", "required", "[0.6.0-alpha.5]", "AFTER"),
            ("minecraft", "required", "[1.21.1]", "NONE"), ("neoforge", "required", "[21.1.259]", "NONE"),
            ("cityworld", "required", "[7.3.1]", "AFTER"), ("roads", "required", "[2.0.0]", "AFTER"),
            ("tellus", "optional", "[0.8.4]", "AFTER"))]},
}


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def canonical(value) -> bytes:
    return (json.dumps(value, sort_keys=True, separators=(",", ":"), allow_nan=False) + "\n").encode()


def _json(data: bytes):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError("Duplicate provider JSON key")
            result[key] = value
        return result
    def invalid(value):
        raise ValueError("Non-finite provider JSON value")
    return json.loads(data.decode("utf-8"), object_pairs_hook=unique, parse_constant=invalid)


def validate_resources(resources: dict[str, bytes]) -> None:
    expected_json = {SETTINGS: SETTINGS_VALUE, PRESET: PRESET_VALUE,
        WORLD_TAG: {"replace": False, "values": [PRESET_ID]},
        LANG: {f"generator.{MOD_ID}.parking_pilot": "Hunters & Gates: Parking Pilot"},
        PALETTE: {"replace": True, "values": ["roads:asphalt"]}}
    for name, expected in expected_json.items():
        if canonical(_json(resources[name])) != canonical(expected):
            raise ValueError("Unreviewed provider resource: " + name)
    if canonical(tomllib.loads(resources[DESCRIPTOR].decode())) != canonical(METADATA):
        raise ValueError("Unreviewed provider loader/dependency contract")
    if digest(resources[NOTICE]) != NOTICE_SHA256:
        raise ValueError("Provider notices changed")


def _class_identity(data: bytes, path: str) -> None:
    if len(data) < 24 or data[:8] != b"\xca\xfe\xba\xbe\x00\x00\x00\x41":
        raise ValueError("Provider class must be non-preview Java 21")
    count, offset, index, pool = int.from_bytes(data[8:10], "big"), 10, 1, {}
    def take(length):
        nonlocal offset
        if offset + length > len(data):
            raise ValueError("Truncated provider class")
        value = data[offset:offset + length]; offset += length
        return value
    while index < count:
        tag = take(1)[0]
        if tag == 1: pool[index] = (tag, take(int.from_bytes(take(2), "big")))
        elif tag == 7: pool[index] = (tag, int.from_bytes(take(2), "big"))
        elif tag in {3, 4, 9, 10, 11, 12, 17, 18}: take(4)
        elif tag in {5, 6}:
            take(8); index += 1
            if index >= count: raise ValueError("Invalid wide provider constant")
        elif tag in {8, 16, 19, 20}: take(2)
        elif tag == 15: take(3)
        else: raise ValueError("Invalid provider constant pool")
        index += 1
    header = take(6); actual = pool.get(int.from_bytes(header[2:4], "big"))
    name = pool.get(actual[1]) if actual and actual[0] == 7 else None
    if (int.from_bytes(header[:2], "big") & 0x8000 or not name or name[0] != 1
            or name[1] != path[:-6].encode("ascii") or len(data) - offset < 8):
        raise ValueError("Provider class identity does not match its closed inventory")


def _provenance_contract(value: dict) -> None:
    if (not isinstance(value, dict) or set(value) != {"schema", "scope", "artifact", "source", "minecraft", "neoforge", "java", "preset",
                       "dependency_lock_sha256", "native_dependencies", "classes_sha256"}
            or type(value["schema"]) is not int or value["schema"] != 1 or value["scope"] != SCOPE
            or value["artifact"] != {"modId": MOD_ID, "version": VERSION, "filename": FILENAME}
            or value["minecraft"] != "1.21.1" or value["neoforge"] != "21.1.259"
            or type(value["java"]) is not int or value["java"] != 21 or value["preset"] != PRESET_ID
            or value["dependency_lock_sha256"] != LOCK_SHA256):
        raise ValueError("Unreviewed provider provenance policy")
    source = value["source"]
    if (not isinstance(source, dict) or set(source) != {"repository", "revision", "tree", "inputs_sha256"}
            or source["repository"] != "https://github.com/anjo7778/Hunters-and-Gates"
            or not isinstance(source["revision"], str) or not REVISION.fullmatch(source["revision"])
            or not isinstance(source["tree"], str) or not REVISION.fullmatch(source["tree"])
            or not isinstance(source["inputs_sha256"], dict) or not isinstance(value["classes_sha256"], dict)
            or (frozenset(source["inputs_sha256"]), frozenset(value["classes_sha256"])) not in REVIEWED_INVENTORIES
            or any(not isinstance(v, str) or not SHA.fullmatch(v)
                   for v in [*source["inputs_sha256"].values(), *value["classes_sha256"].values()])):
        raise ValueError("Incomplete provider source/class provenance")
    pins = value["native_dependencies"]
    if (not isinstance(pins, list) or digest(canonical(pins)) != PINS_SHA256
            or source["inputs_sha256"][LOCK] != LOCK_SHA256):
        raise ValueError("Provider dependency inventory changed")


def inspect_provider(data: bytes, expected: dict) -> dict:
    """Inspect bytes against independent clean-source/compiled-output provenance."""
    _provenance_contract(expected)
    classes = frozenset(expected["classes_sha256"])
    files = classes | RESOURCES.keys() | {"META-INF/MANIFEST.MF", PROVENANCE}
    if not isinstance(data, bytes) or not 0 < len(data) <= MAX_JAR:
        raise ValueError("Provider archive exceeds its independent 256-KiB bound")
    try:
        if data[:4] != b"PK\x03\x04" or data[-22:-18] != b"PK\x05\x06":
            raise ValueError("Provider must be a plain ZIP without prefix or trailing data")
        _, disk, cd_disk, disk_count, count, cd_size, cd_offset, comment = struct.unpack("<4s4H2IH", data[-22:])
        if disk or cd_disk or disk_count != count or comment or cd_offset + cd_size != len(data) - 22:
            raise ValueError("Unreviewed provider ZIP directory")
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            entries = jar.infolist(); seen = set(); resources = {}; expanded = 0
            if len(entries) != count or not 0 < count <= MAX_ENTRIES:
                raise ValueError("Provider ZIP inventory exceeds its bound")
            parents = {p[:i] for p in files for i, c in enumerate(p) if c == "/"}
            for entry in entries:
                directory = entry.is_dir(); name = entry.filename[:-1] if directory else entry.filename
                mode = stat.S_IFMT(entry.external_attr >> 16)
                if (entry.orig_filename != entry.filename or name.casefold() in seen
                        or name not in (parents if directory else files)
                        or mode not in {0, stat.S_IFDIR if directory else stat.S_IFREG}
                        or entry.flag_bits & ~0x808 or entry.comment or entry.extra or entry.date_time != FIXED_TIME
                        or entry.compress_type not in {zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED}
                        or not 0 <= entry.header_offset < cd_offset or not 0 <= entry.file_size <= MAX_ENTRY
                        or directory and entry.file_size):
                    raise ValueError("Unreviewed, duplicate or unsafe provider ZIP entry: " + name)
                seen.add(name.casefold()); expanded += entry.file_size
                if expanded > MAX_EXPANDED: raise ValueError("Provider ZIP expands beyond its bound")
                if not directory:
                    with jar.open(entry) as stream: raw = stream.read(MAX_ENTRY + 1)
                    if len(raw) != entry.file_size: raise ValueError("Provider ZIP entry size mismatch")
                    resources[name] = raw
            if resources.keys() != files: raise ValueError("Provider package has missing files")
            if resources["META-INF/MANIFEST.MF"] != b"Manifest-Version: 1.0\r\n\r\n":
                raise ValueError("Unreviewed provider JAR manifest")
            actual = _json(resources[PROVENANCE]); _provenance_contract(actual)
            if canonical(actual) != canonical(expected): raise ValueError("Provider source, runtime or compiled bytes changed")
            validate_resources(resources)
            for name in classes:
                _class_identity(resources[name], name)
                if digest(resources[name]) != expected["classes_sha256"][name]:
                    raise ValueError("Provider class differs from independently compiled output")
            for name, source in RESOURCES.items():
                if digest(resources[name]) != expected["source"]["inputs_sha256"][source]:
                    raise ValueError("Provider resource differs from its exact source")
    except (KeyError, TypeError, UnicodeError, struct.error, zipfile.BadZipFile, OSError, EOFError,
            RuntimeError, NotImplementedError, zlib.error) as error:
        raise ValueError("Invalid provider package") from error
    return {"schema": 1, "status": "package_verified", "scope": SCOPE, "sha256": digest(data), "size": len(data),
            "source": expected["source"]["revision"], "tree": expected["source"]["tree"], "files": sorted(files),
            "native_qualified": False, "release_authorized": False}

