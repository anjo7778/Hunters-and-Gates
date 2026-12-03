"""Inspect the one reviewed LGPL Wukong staff provider allowed inside our addon.

This is an exception for this exact port, not a general third-party JAR loader.
The release still records and verifies the complete JAR digest. Here we check its
closed file inventory, Java target, loader contract, notices, and pinned assets.
No code from the archive is loaded or executed.
"""
from __future__ import annotations

from contextlib import contextmanager
import hashlib
import io
import json
import re
import stat
import struct
import tomllib
import zipfile
import zlib


MOD_ID = "wukong"
GROUP = "com.p1nero.wukong"
ARTIFACT = "wukong-native-staff"
VERSION = "1.0.0-neoforge-staff-port.1"
FILENAME = f"{ARTIFACT}-{VERSION}.jar"
NESTED_PATH = f"META-INF/jarjar/{FILENAME}"
SOURCES_FILENAME = f"{ARTIFACT}-{VERSION}-sources.jar"
SOURCES_PATH = f"META-INF/sources/{SOURCES_FILENAME}"
SOURCE_REPOSITORY = "https://github.com/genkiproject/WukongCompact"
SOURCE_SHA = "8fabccd3e2753907cbb102a8c0d6e84aa150f65c"
LICENSE_SHA256 = "20c17d8b8c48a600800dfd14f95d5cb9ff47066a9641ddeab48dc54aec96e331"
# This independently reviewed digest pins every original asset path, hash and
# size, plus the single redundant backward-dodge pose repair. A self-authored
# manifest inside a modified JAR cannot authorize different assets.
PROVENANCE_SHA256 = "f859b6feef3bb8a51527c866406c12b8b1a7484bf6e47bb885197f5106e0c33c"
NOTICE_SHA256 = "37f9abb1ef53d9448d5dc1e6a2984b71b54622de36778277f6b4ca2a033fbcd4"
LICENSE_PATH = "LICENSE-WUKONG-LGPL-2.1.txt"
NOTICE_PATH = "NOTICE-WUKONG-PORT.txt"
PROVENANCE_PATH = "WUKONG-ASSET-PROVENANCE.json"
REPAIRED_ASSET = "assets/wukong/animmodels/animations/biped/dodge/dodge_b1.json"

MAX_JAR = 8 * 1024 * 1024
MAX_EXPANDED = 24 * 1024 * 1024
MAX_ENTRY = 1024 * 1024
MAX_ENTRIES = 512
MAX_METADATA = 64 * 1024
HEX = re.compile(r"[a-f0-9]{64}\Z")

# Exact javac output from the 61 reviewed production sources. Namespace-only
# checks would also admit an unrelated class hidden under com/p1nero/wukong.
CLASS_FILES = frozenset("com/p1nero/wukong/" + name + ".class" for name in """
Config
WukongMoveset
capability/WKCapabilityProvider
capability/WKPlayer
client/AnimationJudge
client/WuKongSounds
client/event/CameraAnim
client/event/PillarFovController
client/keymapping/MyKeyMapping
client/keymapping/WukongKeyMappings$HandleClientTick
client/keymapping/WukongKeyMappings
epicfight/WukongSkillCategories
epicfight/WukongSkillSlots
epicfight/WukongStyles
epicfight/animation/WukongAnimations$1
epicfight/animation/WukongAnimations$ScaleTime
epicfight/animation/WukongAnimations
epicfight/animation/WukongGreatSageAnimations
epicfight/animation/custom/BasicMultipleAttackAnimation
epicfight/animation/custom/SpecialActionAnimation
epicfight/animation/custom/StaffSpinAttackAnimation
epicfight/animation/custom/WukongBasicMultipleAttackAnimation
epicfight/animation/custom/WukongChargedAttackAnimation
epicfight/animation/custom/WukongDodgeAnimation
epicfight/animation/custom/WukongJumpAttackAnimation
epicfight/animation/custom/WukongMoveCoordFunctions
epicfight/animation/custom/WukongScaleStaffAttackAnimation
epicfight/compat/EpicFightDamageType
epicfight/compat/StaticAnimationProvider
epicfight/skill/WukongSkillDataKeys
epicfight/skill/WukongSkills
epicfight/skill/custom/BattleUnit
epicfight/skill/custom/avatar/HeavyAttack
epicfight/skill/custom/wukong/GreatSageHeavyAttack$Builder
epicfight/skill/custom/wukong/GreatSageHeavyAttack
epicfight/skill/custom/wukong/PillarHeavyAttack$Builder
epicfight/skill/custom/wukong/PillarHeavyAttack$NativeMovement
epicfight/skill/custom/wukong/PillarHeavyAttack
epicfight/skill/custom/wukong/SmashHeavyAttack$Builder
epicfight/skill/custom/wukong/SmashHeavyAttack$NativeMovement
epicfight/skill/custom/wukong/SmashHeavyAttack
epicfight/skill/custom/wukong/StaffPassive$StaffMovement
epicfight/skill/custom/wukong/StaffPassive
epicfight/skill/custom/wukong/StaffStance$Builder
epicfight/skill/custom/wukong/StaffStance
epicfight/skill/custom/wukong/ThrustHeavyAttack$Builder
epicfight/skill/custom/wukong/ThrustHeavyAttack
epicfight/skill/custom/wukong/UpdateWeaponInnatePacket
epicfight/skill/custom/wukong/WukongDodgeSkill$Builder
epicfight/skill/custom/wukong/WukongDodgeSkill
epicfight/weapon/WukongColliders
epicfight/weapon/WukongWeaponCapabilityPresets
epicfight/weapon/WukongWeaponCategories
item/JinGuBang$1
item/JinGuBang
item/StaffItemState$Visual
item/StaffItemState
item/WukongItems
item/client/JinGuBangRenderer
listener/CommonForgeEvent
mixin/BasicAttackMixin
mixin/CameraAccessor
mixin/EntityStateMixin
mixin/ItemRendererMixin
mixin/LocalPlayerAccessor
mixin/TechnicianSkillMixin
mixin/WukongNativeInputGateMixin
network/PacketHandler$Feedback
network/PacketHandler$Request
network/PacketHandler
network/PacketRelay
network/packet/BasePacket
network/packet/client/AddEntityAfterImageParticle
network/packet/client/ClientSyncPlayerCapabilityPacket
network/packet/client/PillarFovPacket
network/packet/server/PlayStaffFlowerPacket
network/packet/server/ServerSyncPlayerCapabilityPacket
""".split())
SOURCE_FILES = frozenset(name.split("$", 1)[0].removesuffix(".class") + ".java"
                         for name in CLASS_FILES)
# Only this exact source-only rebuild kit is allowed beside the Java sources.
# The Gradle wrapper is deliberately not a runtime provider dependency.
REBUILD_FILES = {
    "rebuild/tools/prepare_wukong_staff_registry.mjs": "93f7df658de0e38aa5e1620e0e5e86eae9f1f471196925109d73645520e6e5ff",
    "rebuild/tools/prepare_wukong_staff_neoforge.mjs": "d6d8c35df201f0266c41c135b8d3db61148b6fa267d8de7ad8f4aa573117c226",
    "rebuild/tools/migrate_wukong_staff_runtime.mjs": "dae5253fc041746abb8af2621fc8a65830bd7738c0a94256b8f7256ab262ecca",
    "rebuild/tools/prepare_wukong_staff_resources.mjs": "5a8b4e0b18a22feb21db97aa48af2635905d43e69cd89904ba0952983d0454bc",
    "rebuild/wukong-port-compile/build.gradle": "11ecf5b5a38de0f2836fba4350be5003b399b8d4b9c8ed9405fb2f443a8b3120",
    "rebuild/wukong-port-compile/settings.gradle": "d1cde0acc389339a81df885de05658ac546da8f3fc40ce10e74a56aeefe9536d",
    "rebuild/addon/gradlew": "b187b4c52e749f5760afdd6fadc31b2a98ad35fb249bf0dff03b72650f320409",
    "rebuild/addon/gradlew.bat": "94102713eb8fb22d032397924c0f38ab2da783ba60d07054339f1190a0c4e2cd",
    "rebuild/addon/gradle/wrapper/gradle-wrapper.jar": "423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9",
    "rebuild/addon/gradle/wrapper/gradle-wrapper.properties": "61f69a60b804d70a6bc27b454d28cd5248b00f3be2e3dd7355cd10df5a884329",
    "rebuild/wukong-port-compile/dependencies.lock.json": "5864e2af481e705136b906d8cfd03f5c570ec82076f1da6a6ce15dd51cec12be",
}

MIXINS = {
    "wukong.mixins.json": {
        "required": True, "minVersion": "0.8", "compatibilityLevel": "JAVA_21",
        "package": "com.p1nero.wukong.mixin",
        "client": ["ItemRendererMixin", "LocalPlayerAccessor", "CameraAccessor"],
        "mixins": ["BasicAttackMixin", "EntityStateMixin", "TechnicianSkillMixin"],
        "injectors": {"defaultRequire": 1},
    },
    "wukong.staff_input_guard.mixins.json": {
        "required": True, "minVersion": "0.8", "compatibilityLevel": "JAVA_21",
        "package": "com.p1nero.wukong.mixin",
        "mixins": ["WukongNativeInputGateMixin"], "injectors": {"defaultRequire": 1},
    },
}
MOD_METADATA = {
    "modLoader": "javafml", "loaderVersion": "[4,)", "license": "LGPL-2.1-only",
    "mods": [{
        "modId": MOD_ID, "version": VERSION,
        "displayName": "Wukong Compact Native Staff Port",
        "authors": "P1nero, MoGlasses, Wukong Compact contributors; NeoForge staff port contributors",
        "displayURL": SOURCE_REPOSITORY,
        "description": "Original native staff moveset port. Independent Wukong spells are not registered.",
    }],
    "mixins": [{"config": name} for name in MIXINS],
    "dependencies": {MOD_ID: [
        {"modId": name, "type": "required", "versionRange": version,
         "ordering": ordering, "side": "BOTH"}
        for name, version, ordering in (
            ("neoforge", "[21.1.259]", "NONE"),
            ("minecraft", "[1.21.1]", "NONE"),
            ("epicfight", "[21.17.3.1]", "AFTER"),
            ("geckolib", "[4.9.5]", "AFTER"),
        )
    ]},
}
PACK_METADATA = {"pack": {
    "description": "Original Wukong staff assets for the native NeoForge port",
    "pack_format": 34,
}}
FIXED_FILES = frozenset({
    "META-INF/MANIFEST.MF", "META-INF/neoforge.mods.toml", "pack.mcmeta",
    LICENSE_PATH, NOTICE_PATH, PROVENANCE_PATH, *MIXINS,
})


def _digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def _path(name: str, directory: bool = False) -> str:
    path = name[:-1] if directory and name.endswith("/") else name
    parts = path.split("/")
    if (not path or len(name) > 255 or "\\" in path or ":" in path
            or any(ord(char) < 32 or ord(char) > 126 for char in path)
            or any(part in {"", ".", ".."} or part.endswith((".", " "))
                   or re.fullmatch(r"(?i)(?:con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\..*)?", part)
                   for part in parts)):
        raise ValueError("Unsafe Wukong provider archive path.")
    return path


def _unique_object(pairs: list) -> dict:
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate Wukong provider JSON key.")
        result[key] = value
    return result


def _json(data: bytes):
    if len(data) > MAX_METADATA:
        raise ValueError("Wukong provider metadata exceeds its size limit.")
    def reject_constant(value):
        raise ValueError("Non-finite Wukong provider JSON value.")
    return json.loads(data.decode("utf-8"), object_pairs_hook=_unique_object, parse_constant=reject_constant)


def _same_json(actual, expected) -> bool:
    # Python considers True == 1; the loader configuration must not do so.
    return json.dumps(actual, sort_keys=True, allow_nan=False) == json.dumps(
        expected, sort_keys=True, allow_nan=False)


def _class_identity(data: bytes, name: str) -> None:
    if len(data) < 24 or data[:8] != b"\xca\xfe\xba\xbe\x00\x00\x00\x41":
        raise ValueError("Wukong provider classes must be non-preview Java 21 bytecode.")
    count = int.from_bytes(data[8:10], "big")
    pool: dict[int, tuple[int, bytes | int]] = {}
    offset, index = 10, 1

    def take(size: int) -> bytes:
        nonlocal offset
        if offset + size > len(data):
            raise ValueError("Truncated Wukong provider class.")
        value = data[offset:offset + size]
        offset += size
        return value

    while index < count:
        tag = take(1)[0]
        if tag == 1:
            pool[index] = (tag, take(int.from_bytes(take(2), "big")))
        elif tag == 7:
            pool[index] = (tag, int.from_bytes(take(2), "big"))
        elif tag in {3, 4, 9, 10, 11, 12, 17, 18}:
            take(4)
        elif tag in {5, 6}:
            take(8)
            index += 1
            if index >= count:
                raise ValueError("Invalid Wukong provider wide constant.")
        elif tag in {8, 16, 19, 20}:
            take(2)
        elif tag == 15:
            take(3)
        else:
            raise ValueError("Invalid Wukong provider constant pool.")
        index += 1
    header = take(6)
    this_class = pool.get(int.from_bytes(header[2:4], "big"))
    class_name = pool.get(this_class[1]) if this_class and this_class[0] == 7 else None
    if (int.from_bytes(header[:2], "big") & 0x8000 or not class_name
            or class_name[0] != 1 or class_name[1] != name[:-6].encode("ascii")
            or len(data) - offset < 8):
        raise ValueError("Wukong provider class identity does not match its archive path.")


def _assets(raw: bytes) -> dict[str, tuple[str, int]]:
    if _digest(raw) != PROVENANCE_SHA256:
        raise ValueError("Wukong asset provenance is not the reviewed source manifest.")
    manifest = _json(raw)
    if (not isinstance(manifest, dict)
            or set(manifest) != {"upstream", "license", "licenseSha256", "bytePreserved", "repairs"}
            or manifest["upstream"] != SOURCE_SHA or manifest["license"] != "LGPL-2.1"
            or manifest["licenseSha256"] != LICENSE_SHA256
            or not isinstance(manifest["bytePreserved"], list) or len(manifest["bytePreserved"]) != 283
            or not isinstance(manifest["repairs"], list) or len(manifest["repairs"]) != 1):
        raise ValueError("Unexpected Wukong asset provenance contract.")
    result = {}
    for repaired, records in ((False, manifest["bytePreserved"]), (True, manifest["repairs"])):
        for record in records:
            keys = {"path", "sha256", "bytes"} | ({"upstreamSha256", "reason"} if repaired else set())
            if not isinstance(record, dict) or set(record) != keys:
                raise ValueError("Unexpected Wukong asset provenance entry.")
            name, sha, size = record["path"], record["sha256"], record["bytes"]
            if (not isinstance(name, str) or _path(name) != name or name in result
                    or not (name.startswith(("assets/wukong/", "data/wukong/skill_parameters/"))
                            or name in {"data/wukong/capabilities/weapons/jingubang.json", "cover.png"})
                    or name.lower().endswith((".class", ".jar"))
                    or not isinstance(sha, str) or not HEX.fullmatch(sha)
                    or type(size) is not int or not 0 < size <= MAX_ENTRY):
                raise ValueError("Invalid Wukong asset provenance entry.")
            if repaired and (name != REPAIRED_ASSET
                             or not isinstance(record["upstreamSha256"], str)
                             or not HEX.fullmatch(record["upstreamSha256"])
                             or not isinstance(record["reason"], str) or not record["reason"]):
                raise ValueError("Unexpected Wukong asset repair.")
            result[name] = (sha, size)
    return result


@contextmanager
def _archive(data: bytes):
    if not isinstance(data, bytes) or not 0 < len(data) <= MAX_JAR:
        raise ValueError("Unexpected Wukong provider JAR size.")
    try:
        # This bounded provider needs neither ZIP64, a launcher prefix, nor an
        # archive comment. Reject opaque bytes outside the ordinary ZIP layout.
        if len(data) < 22 or data[:4] != b"PK\x03\x04" or data[-22:-18] != b"PK\x05\x06":
            raise ValueError("Wukong provider is not a plain bounded JAR.")
        _, disk, directory_disk, disk_count, count, directory_size, directory_offset, comment = struct.unpack(
            "<4s4H2IH", data[-22:])
        if (disk or directory_disk or disk_count != count or comment
                or directory_offset + directory_size != len(data) - 22):
            raise ValueError("Unexpected Wukong provider ZIP directory.")
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            entries = jar.infolist()
            if len(entries) != count or not 0 < count <= MAX_ENTRIES:
                raise ValueError("Unexpected Wukong provider archive entry count.")
            files, directories, seen = {}, set(), set()
            expanded = 0
            for entry in entries:
                directory = entry.is_dir()
                name = _path(entry.filename, directory)
                key = name.casefold()
                mode = stat.S_IFMT(entry.external_attr >> 16)
                if (entry.orig_filename != entry.filename or key in seen
                        or mode not in {0, stat.S_IFDIR if directory else stat.S_IFREG}
                        or entry.flag_bits & 0x41 or entry.comment or entry.extra
                        or entry.compress_type not in {zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED}
                        or not 0 <= entry.header_offset < directory_offset
                        or not 0 <= entry.file_size <= MAX_ENTRY
                        or directory and entry.file_size):
                    raise ValueError("Unsafe or duplicate Wukong provider archive entry.")
                seen.add(key)
                expanded += entry.file_size
                if expanded > MAX_EXPANDED:
                    raise ValueError("Wukong provider expands beyond its size limit.")
                if directory:
                    directories.add(name)
                else:
                    files[name] = entry
            parents = {name[:index] for name in files for index, char in enumerate(name) if char == "/"}
            if not directories <= parents:
                raise ValueError("Wukong provider contains an unreviewed directory.")
            yield jar, files
    except ValueError:
        raise
    except (KeyError, TypeError, OverflowError, OSError, RuntimeError, struct.error,
            zipfile.BadZipFile, zlib.error, EOFError, NotImplementedError) as error:
        raise ValueError("Invalid Wukong provider JAR.") from error


def _read(jar: zipfile.ZipFile, files: dict, name: str) -> bytes:
    with jar.open(files[name]) as stream:
        value = stream.read(MAX_ENTRY + 1)
    if len(value) != files[name].file_size or len(value) > MAX_ENTRY:
        raise ValueError("Wukong provider file exceeds its declared size.")
    return value


def inspect_provider(data: bytes) -> dict:
    """Return verified nested-provider metadata, or raise ``ValueError``.

    The caller must allow only ``NESTED_PATH`` and must bind the containing
    addon, this returned digest, and corresponding source JAR to its release.
    """
    with _archive(data) as (jar, files):
        if not FIXED_FILES <= files.keys():
            raise ValueError("Wukong provider is missing required metadata or notices.")
        assets = _assets(_read(jar, files, PROVENANCE_PATH))
        if files.keys() != CLASS_FILES | FIXED_FILES | assets.keys():
            raise ValueError("Wukong provider contains missing or unreviewed files.")
        if _read(jar, files, "META-INF/MANIFEST.MF") != b"Manifest-Version: 1.0\r\n\r\n":
            raise ValueError("Unexpected Wukong provider JAR manifest.")
        if (_digest(_read(jar, files, LICENSE_PATH)) != LICENSE_SHA256
                or _digest(_read(jar, files, NOTICE_PATH)) != NOTICE_SHA256):
            raise ValueError("Wukong provider license or attribution does not match the reviewed port.")
        descriptor = _read(jar, files, "META-INF/neoforge.mods.toml")
        if len(descriptor) > MAX_METADATA or tomllib.loads(descriptor.decode("utf-8")) != MOD_METADATA:
            raise ValueError("Wukong provider loader metadata or exact dependency pins changed.")
        for name, expected in {**MIXINS, "pack.mcmeta": PACK_METADATA}.items():
            if not _same_json(_json(_read(jar, files, name)), expected):
                raise ValueError("Wukong provider mixin or resource-pack configuration changed.")
        for name, (sha, size) in assets.items():
            if files[name].file_size != size or _digest(_read(jar, files, name)) != sha:
                raise ValueError("Wukong provider asset differs from its reviewed provenance: " + name)
        for name in CLASS_FILES:
            _class_identity(_read(jar, files, name), name)
    return {
        "path": NESTED_PATH, "filename": FILENAME, "mod_id": MOD_ID,
        "group": GROUP, "artifact": ARTIFACT, "version": VERSION,
        "source_repository": SOURCE_REPOSITORY, "source_sha": SOURCE_SHA,
        "sha256": _digest(data), "size": len(data), "classes": len(CLASS_FILES),
        "assets": len(assets), "repaired_assets": 1, "license": "LGPL-2.1-only",
        "license_sha256": LICENSE_SHA256, "asset_provenance_sha256": PROVENANCE_SHA256,
    }


def inspect_sources(data: bytes, provider_data: bytes) -> dict:
    """Check the complete, unloaded source companion against its native JAR.

    Release construction compiles these sources and binds both archive hashes;
    this inspection verifies the closed source inventory and byte-identical
    original resources, notices and metadata. It does not claim to recompile
    Java or prove arbitrary source/bytecode equivalence.
    """
    provider = inspect_provider(provider_data)
    with _archive(provider_data) as (binary, binary_files), _archive(data) as (source, files):
        resources = binary_files.keys() - CLASS_FILES
        if files.keys() != SOURCE_FILES | resources | REBUILD_FILES.keys():
            raise ValueError("Wukong source companion contains missing or unreviewed files.")
        for name in resources:
            if _read(source, files, name) != _read(binary, binary_files, name):
                raise ValueError("Wukong source companion resources differ from the native provider: " + name)
        for name in SOURCE_FILES:
            java = _read(source, files, name).decode("utf-8")
            package, _, filename = name.rpartition("/")
            declarations = re.findall(r"(?m)^\s*package\s+([\w.]+)\s*;", java)
            if ("\x00" in java or declarations != [package.replace("/", ".")]
                    or not re.search(r"\b(?:class|interface|enum|record)\s+" + re.escape(filename[:-5]) + r"\b", java)):
                raise ValueError("Wukong source companion Java identity differs from its archive path.")
        for name, sha in REBUILD_FILES.items():
            if _digest(_read(source, files, name)) != sha:
                raise ValueError("Wukong source companion rebuild file differs from the reviewed kit: " + name)
    return {
        "path": SOURCES_PATH, "filename": SOURCES_FILENAME, "version": VERSION,
        "source_sha": SOURCE_SHA, "sha256": _digest(data), "size": len(data),
        "java_sources": len(SOURCE_FILES), "rebuild_files": len(REBUILD_FILES),
        "provider_sha256": provider["sha256"],
        "license_sha256": LICENSE_SHA256, "asset_provenance_sha256": PROVENANCE_SHA256,
    }
