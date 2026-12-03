"""Tamper regressions for the one reviewed Wukong runtime/source exception.

Small fixtures replace the external artwork, license, notice and rebuild-kit
trust anchors explicitly. All production inventory, bytecode, loader, mixin and
archive rules remain active. Separate assertions exercise rejection without
those fixture anchors; the real build is inspected by release packaging.
"""
from copy import deepcopy
import hashlib
import io
import json
from pathlib import Path
import stat
import struct
import sys
import unittest
from unittest.mock import patch
import warnings
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import wukong_provider as provider


METADATA = b'''modLoader="javafml"
loaderVersion="[4,)"
license="LGPL-2.1-only"
[[mods]]
modId="wukong"
version="1.0.0-neoforge-staff-port.1"
displayName="Wukong Compact Native Staff Port"
authors="P1nero, MoGlasses, Wukong Compact contributors; NeoForge staff port contributors"
displayURL="https://github.com/genkiproject/WukongCompact"
description="Original native staff moveset port. Independent Wukong spells are not registered."
[[mixins]]
config="wukong.mixins.json"
[[mixins]]
config="wukong.staff_input_guard.mixins.json"
[[dependencies.wukong]]
modId="neoforge"
type="required"
versionRange="[21.1.259]"
ordering="NONE"
side="BOTH"
[[dependencies.wukong]]
modId="minecraft"
type="required"
versionRange="[1.21.1]"
ordering="NONE"
side="BOTH"
[[dependencies.wukong]]
modId="epicfight"
type="required"
versionRange="[21.17.3.1]"
ordering="AFTER"
side="BOTH"
[[dependencies.wukong]]
modId="geckolib"
type="required"
versionRange="[4.9.5]"
ordering="AFTER"
side="BOTH"
'''
MAIN_MIXIN = {
    "required": True, "minVersion": "0.8", "compatibilityLevel": "JAVA_21",
    "package": "com.p1nero.wukong.mixin",
    "client": ["ItemRendererMixin", "LocalPlayerAccessor", "CameraAccessor"],
    "mixins": ["BasicAttackMixin", "EntityStateMixin", "TechnicianSkillMixin"],
    "injectors": {"defaultRequire": 1},
}
GUARD_MIXIN = {
    "required": True, "minVersion": "0.8", "compatibilityLevel": "JAVA_21",
    "package": "com.p1nero.wukong.mixin",
    "mixins": ["WukongNativeInputGateMixin"], "injectors": {"defaultRequire": 1},
}
ONE_CLASS = "com/p1nero/wukong/WukongMoveset.class"
ONE_ASSET = "assets/wukong/fixture/000.json"


def digest(data):
    return hashlib.sha256(data).hexdigest()


def json_bytes(value):
    return json.dumps(value, indent=2).encode("utf-8") + b"\n"


def bytecode(name):
    """Minimal valid Java 21 class with its own real constant-pool identity."""
    name = name.removesuffix(".class").encode("ascii")
    parent = b"java/lang/Object"
    pool = (b"\x01" + struct.pack(">H", len(name)) + name + b"\x07\x00\x01"
            + b"\x01" + struct.pack(">H", len(parent)) + parent + b"\x07\x00\x03")
    return b"\xca\xfe\xba\xbe\x00\x00\x00\x41\x00\x05" + pool + struct.pack(
        ">7H", 0x21, 2, 4, 0, 0, 0, 0)


def archive(files, extra=(), *, comments=b"", modes=None, compression=zipfile.ZIP_DEFLATED):
    stream = io.BytesIO()
    with warnings.catch_warnings(), zipfile.ZipFile(stream, "w") as jar:
        warnings.simplefilter("ignore", UserWarning)  # Intentional duplicate fixtures.
        jar.comment = comments
        for name, data in [*files.items(), *extra]:
            entry = zipfile.ZipInfo(name)
            # Preserve hostile spelling rather than letting ZipInfo normalize it.
            entry.filename = entry.orig_filename = name
            entry.compress_type = compression
            if modes and name in modes:
                entry.create_system = 3
                entry.external_attr = modes[name] << 16
            jar.writestr(entry, data)
    return stream.getvalue()


class ProviderTests(unittest.TestCase):
    def setUp(self):
        self.files = {name: bytecode(name) for name in provider.CLASS_FILES}
        self.files.update({
            "META-INF/MANIFEST.MF": b"Manifest-Version: 1.0\r\n\r\n",
            "META-INF/neoforge.mods.toml": METADATA,
            "wukong.mixins.json": json_bytes(MAIN_MIXIN),
            "wukong.staff_input_guard.mixins.json": json_bytes(GUARD_MIXIN),
            "pack.mcmeta": json_bytes({"pack": {
                "description": "Original Wukong staff assets for the native NeoForge port", "pack_format": 34}}),
            provider.LICENSE_PATH: b"Small license fixture; not the production LGPL text.\n",
            provider.NOTICE_PATH: b"Small attribution fixture; not the production notice.\n",
        })
        records = []
        for number in range(283):
            name = f"assets/wukong/fixture/{number:03d}.json"
            raw = json_bytes({"fixture": number})
            self.files[name] = raw
            records.append({"path": name, "sha256": digest(raw), "bytes": len(raw)})
        repair = b'{"fixture": "repaired backward dodge"}\n'
        self.files[provider.REPAIRED_ASSET] = repair
        self.manifest = {
            "upstream": "8fabccd3e2753907cbb102a8c0d6e84aa150f65c", "license": "LGPL-2.1",
            "licenseSha256": digest(self.files[provider.LICENSE_PATH]), "bytePreserved": records,
            "repairs": [{"path": provider.REPAIRED_ASSET, "sha256": digest(repair), "bytes": len(repair),
                         "upstreamSha256": digest(b"upstream fixture"), "reason": "Fixture pose repair"}],
        }
        self.files[provider.PROVENANCE_PATH] = json_bytes(self.manifest)
        self.rebuild = {name: ("Rebuild fixture for " + name + "\n").encode()
                        for name in provider.REBUILD_FILES}
        self.pins = {
            "PROVENANCE_SHA256": digest(self.files[provider.PROVENANCE_PATH]),
            "LICENSE_SHA256": digest(self.files[provider.LICENSE_PATH]),
            "NOTICE_SHA256": digest(self.files[provider.NOTICE_PATH]),
            "REBUILD_FILES": {name: digest(raw) for name, raw in self.rebuild.items()},
        }

    def inspect(self, files=None, **options):
        raw = archive(self.files if files is None else files, **options)
        with patch.multiple(provider, **self.pins):
            return provider.inspect_provider(raw)

    def source_files(self):
        files = {name: raw for name, raw in self.files.items() if not name.endswith(".class")}
        for name in provider.SOURCE_FILES:
            package, _, filename = name.rpartition("/")
            files[name] = ("package " + package.replace("/", ".") + ";\npublic class " + filename[:-5] + " {}\n").encode()
        return files | self.rebuild

    def inspect_sources(self, files=None, **options):
        with patch.multiple(provider, **self.pins):
            return provider.inspect_sources(archive(self.source_files() if files is None else files, **options),
                                            archive(self.files))

    def test_closed_runtime_and_sources_return_bound_release_identity(self):
        result = self.inspect(extra=[("META-INF/", b"")])
        self.assertEqual(result["path"], "META-INF/jarjar/wukong-native-staff-1.0.0-neoforge-staff-port.1.jar")
        self.assertEqual((result["classes"], result["assets"], result["repaired_assets"]), (77, 284, 1))
        self.assertEqual(result["license"], "LGPL-2.1-only")
        self.assertEqual(result["source_sha"], self.manifest["upstream"])
        source = self.inspect_sources()
        self.assertEqual(source["path"], "META-INF/sources/wukong-native-staff-1.0.0-neoforge-staff-port.1-sources.jar")
        self.assertEqual((source["java_sources"], source["rebuild_files"]), (61, 11))
        self.assertEqual(source["provider_sha256"], digest(archive(self.files)))
        self.assertEqual(source["sha256"], digest(archive(self.source_files())))

    def test_unreviewed_self_supplied_manifest_is_not_a_trust_anchor(self):
        # No mocked anchors here: plausible metadata cannot bless different art.
        with self.assertRaisesRegex(ValueError, "reviewed source manifest"):
            provider.inspect_provider(archive(self.files))
        self.assertEqual(provider.LICENSE_SHA256, "20c17d8b8c48a600800dfd14f95d5cb9ff47066a9641ddeab48dc54aec96e331")
        self.assertEqual(provider.PROVENANCE_SHA256, "f859b6feef3bb8a51527c866406c12b8b1a7484bf6e47bb885197f5106e0c33c")

    def test_runtime_cannot_smuggle_code_or_unmanifested_resources(self):
        for name in ("org/foreign/Dependency.class", "com/p1nero/wukong/test/Fixture.class",
                     "com/p1nero/wukong/Extra.class", "META-INF/jarjar/other.jar",
                     "assets/wukong/other.jar", "assets/wukong/extra.json", "foreign.mixins.json",
                     "META-INF/services/foreign.Service", "fabric.mod.json", "rebuild/addon/gradle/wrapper/gradle-wrapper.jar"):
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "unreviewed files"):
                self.inspect(extra=[(name, b"unreviewed")])

    def test_missing_runtime_class_asset_license_and_mixin_are_rejected(self):
        for name in (ONE_CLASS, ONE_ASSET, provider.REPAIRED_ASSET, provider.LICENSE_PATH,
                     "wukong.staff_input_guard.mixins.json"):
            files = dict(self.files)
            del files[name]
            with self.subTest(name=name), self.assertRaises(ValueError):
                self.inspect(files)

    def test_archive_paths_duplicates_and_file_directory_aliases_are_rejected(self):
        for name in ("../outside", "/absolute", "C:/outside", "a\\outside", "a//b", "a/./b",
                     "a/../b", "a/hidden.", "a/hidden ", "a/CON", "a/\x01hidden", "a/\x00hidden",
                     "a/\u00e9", "META-INF/neoforge.mods.toml", "meta-inf/neoforge.mods.toml",
                     "META-INF/neoforge.mods.toml/", "unknown/"):
            with self.subTest(name=name), self.assertRaises(ValueError):
                self.inspect(extra=[(name, b"" if name.endswith("/") else b"unexpected")])

    def test_archive_symlinks_devices_and_mismatched_directory_modes_are_rejected(self):
        for mode in (stat.S_IFLNK | 0o777, stat.S_IFCHR | 0o600, stat.S_IFDIR | 0o755):
            with self.subTest(mode=mode), self.assertRaisesRegex(ValueError, "Unsafe"):
                self.inspect(modes={ONE_ASSET: mode})
        with self.assertRaises(ValueError):
            self.inspect(extra=[("META-INF/", b"not empty")])

    def test_java_target_preview_spoofed_identity_and_malformed_pool_are_rejected(self):
        original = self.files[ONE_CLASS]
        changed = (original[:6] + b"\x00\x3d" + original[8:],
                   original[:4] + b"\xff\xff" + original[6:],
                   bytecode("com/p1nero/wukong/Config.class"), original[:12],
                   original[:10] + b"\xff" + original[11:])
        for raw in changed:
            with self.subTest(raw=raw[:12]), self.assertRaises(ValueError):
                self.inspect(self.files | {ONE_CLASS: raw})

    def test_asset_changes_cannot_be_authorized_by_rewriting_the_embedded_manifest(self):
        changed = self.files | {ONE_ASSET: b"different art"}
        with self.assertRaisesRegex(ValueError, "asset differs"):
            self.inspect(changed)
        forged = deepcopy(self.manifest)
        forged["bytePreserved"][0].update(sha256=digest(changed[ONE_ASSET]), bytes=len(changed[ONE_ASSET]))
        changed[provider.PROVENANCE_PATH] = json_bytes(forged)
        with self.assertRaisesRegex(ValueError, "reviewed source manifest"):
            self.inspect(changed)

    def test_repaired_asset_and_original_license_notice_must_match_their_pins(self):
        for name in (provider.REPAIRED_ASSET, provider.LICENSE_PATH, provider.NOTICE_PATH):
            with self.subTest(name=name), self.assertRaises(ValueError):
                self.inspect(self.files | {name: self.files[name] + b"changed"})

    def test_loader_identity_dependencies_and_required_mixin_declarations_are_exact(self):
        alterations = (
            (b'modId="wukong"', b'modId="other"'),
            (b'1.0.0-neoforge-staff-port.1', b'1.0.0-neoforge-staff-port.2'),
            (b'license="LGPL-2.1-only"', b'license="All Rights Reserved"'),
            (b'type="required"', b'type="optional"'),
            (b'[21.17.3.1]', b'[21.17.3.1,)'),
            (b'[4.9.5]', b'[4.9.6]'),
            (b'ordering="AFTER"', b'ordering="NONE"'),
            (b'side="BOTH"', b'side="CLIENT"'),
            (b'config="wukong.staff_input_guard.mixins.json"', b'config="optional.mixins.json"'),
        )
        for before, after in alterations:
            with self.subTest(after=after), self.assertRaisesRegex(ValueError, "loader metadata"):
                self.inspect(self.files | {"META-INF/neoforge.mods.toml": METADATA.replace(before, after)})
        with self.assertRaises(ValueError):
            self.inspect(self.files | {"META-INF/neoforge.mods.toml": METADATA + b'modId="duplicate"\n'})

    def test_mixin_guard_is_mandatory_and_client_renderer_is_registered_once(self):
        for name, changed in (
            ("wukong.mixins.json", dict(MAIN_MIXIN, required=False)),
            ("wukong.mixins.json", dict(MAIN_MIXIN, required=1)),
            ("wukong.mixins.json", dict(MAIN_MIXIN, injectors={"defaultRequire": 0})),
            ("wukong.mixins.json", dict(MAIN_MIXIN, plugin="foreign.Plugin")),
            ("wukong.staff_input_guard.mixins.json", dict(GUARD_MIXIN, mixins=[])),
            ("wukong.staff_input_guard.mixins.json", dict(GUARD_MIXIN, client=["ItemRendererMixin"])),
        ):
            with self.subTest(name=name, changed=changed), self.assertRaisesRegex(ValueError, "configuration"):
                self.inspect(self.files | {name: json_bytes(changed)})
        duplicate = json_bytes(MAIN_MIXIN).replace(b'"required": true', b'"required": false, "required": true')
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            self.inspect(self.files | {"wukong.mixins.json": duplicate})

    def test_manifest_cannot_add_an_entrypoint_agent_classpath_or_mixin(self):
        for line in (b"Main-Class: foreign.Main", b"Premain-Class: foreign.Agent",
                     b"Class-Path: dependency.jar", b"MixinConfigs: extra.mixins.json"):
            raw = b"Manifest-Version: 1.0\r\n" + line + b"\r\n\r\n"
            with self.subTest(line=line), self.assertRaisesRegex(ValueError, "JAR manifest"):
                self.inspect(self.files | {"META-INF/MANIFEST.MF": raw})

    def test_plain_zip_bounds_reject_prefix_trailer_comments_and_oversized_entries(self):
        valid = archive(self.files)
        for raw in (b"", b"not a zip", b"prefix" + valid, valid + b"trailer",
                    archive(self.files, comments=b"opaque payload"), b"x" * (provider.MAX_JAR + 1)):
            with self.subTest(size=len(raw)), patch.multiple(provider, **self.pins), self.assertRaises(ValueError):
                provider.inspect_provider(raw)
        with self.assertRaisesRegex(ValueError, "entry count"):
            self.inspect(extra=[(f"extra/{index}", b"") for index in range(provider.MAX_ENTRIES)])
        with self.assertRaisesRegex(ValueError, "Unsafe"):
            self.inspect(self.files | {ONE_ASSET: b"\x00" * (provider.MAX_ENTRY + 1)})
        huge = dict(self.files)
        for number in range(25):
            huge[f"assets/wukong/fixture/{number:03d}.json"] = b"\x00" * provider.MAX_ENTRY
        with self.assertRaisesRegex(ValueError, "expands"):
            self.inspect(huge)

    def test_nonfinite_duplicate_deep_or_badly_encoded_json_raises_value_error(self):
        for raw in (b'{"required": NaN}', b'{"x": 1, "x": 2}', b'\xff', b'[' * 2000 + b']' * 2000):
            with self.subTest(raw=raw[:32]), self.assertRaises(ValueError):
                self.inspect(self.files | {"wukong.mixins.json": raw})

    def test_source_companion_requires_every_source_and_no_compiled_or_foreign_payload(self):
        sources = self.source_files()
        for name in ("foreign/Source.java", "com/p1nero/wukong/Extra.java", ONE_CLASS,
                     "dependency.jar", "rebuild/addon/other.jar", "rebuild/tools/extra.mjs"):
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "unreviewed files"):
                self.inspect_sources(sources | {name: b"unexpected"})
        for name in ("com/p1nero/wukong/WukongMoveset.java", "rebuild/wukong-port-compile/dependencies.lock.json", provider.NOTICE_PATH):
            missing = dict(sources)
            del missing[name]
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "unreviewed files"):
                self.inspect_sources(missing)

    def test_source_resources_must_match_binary_even_if_individually_plausible(self):
        for name in (ONE_ASSET, provider.NOTICE_PATH, provider.PROVENANCE_PATH, "META-INF/neoforge.mods.toml"):
            sources = self.source_files()
            sources[name] += b"\n"
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "resources differ"):
                self.inspect_sources(sources)

    def test_source_package_identity_and_rebuild_bytes_are_checked(self):
        name = "com/p1nero/wukong/WukongMoveset.java"
        for raw in (b"package wrong; public class WukongMoveset {}",
                    b"package com.p1nero.wukong; public class Other {}", b"\xff"):
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                self.inspect_sources(self.source_files() | {name: raw})
        for name in ("rebuild/tools/prepare_wukong_staff_neoforge.mjs",
                     "rebuild/addon/gradle/wrapper/gradle-wrapper.jar", "rebuild/wukong-port-compile/dependencies.lock.json"):
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "rebuild file differs"):
                self.inspect_sources(self.source_files() | {name: b"changed rebuild file"})

    def test_source_archive_uses_the_same_path_and_symlink_protections(self):
        with self.assertRaises(ValueError):
            self.inspect_sources(extra=[("../Source.java", b"source")])
        with self.assertRaises(ValueError):
            self.inspect_sources(modes={"com/p1nero/wukong/WukongMoveset.java": stat.S_IFLNK | 0o777})
        with self.assertRaises(ValueError):
            self.inspect_sources(extra=[("com/p1nero/wukong/WukongMoveset.java", b"duplicate")])


if __name__ == "__main__":
    unittest.main()
