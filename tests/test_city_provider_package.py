"""Synthetic package-policy controls; no compiled/native qualification is claimed."""
import copy
import importlib.util
import io
import json
from pathlib import Path
import stat
import struct
import subprocess
import tempfile
import unittest
import warnings
import zipfile

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("city_provider_package", ROOT / "tools/city_provider_package.py")
package = importlib.util.module_from_spec(spec); spec.loader.exec_module(package)

# This optional provider is still pinned to its original alpha.5 core. Alpha 1
# deliberately does not build or activate it. Synthetic package-policy fixtures
# use the original literal properties, never relax the production pin validator.
PINNED_PROPERTIES = ROOT / "tests/fixtures/native_city_alpha5_gradle.properties"


def class_fixture(path):
    """Small valid class-header fixture, never presented as javac/native evidence."""
    name = path[:-6].encode("ascii"); parent = b"java/lang/Object"
    return (b"\xca\xfe\xba\xbe\x00\x00\x00\x41\x00\x05"
            + b"\x01" + struct.pack(">H", len(name)) + name + b"\x07\x00\x01"
            + b"\x01" + struct.pack(">H", len(parent)) + parent + b"\x07\x00\x03"
            + b"\x00\x21\x00\x02\x00\x04" + b"\x00\x00" * 4)


class CityProviderPackageTests(unittest.TestCase):
    def setUp(self):
        self.files = {name: (ROOT / source).read_bytes() for name, source in package.RESOURCES.items()}
        self.files.update({name: class_fixture(name) for name in package.CLASSES})
        self.files["META-INF/MANIFEST.MF"] = b"Manifest-Version: 1.0\r\n\r\n"
        inputs = {name: package.digest((ROOT / name).read_bytes()) for name in package.SOURCE_INPUTS}
        self.expected = {
            "schema": 1, "scope": package.SCOPE,
            "artifact": {"modId": package.MOD_ID, "version": package.VERSION, "filename": package.FILENAME},
            "source": {"repository": "https://github.com/anjo7778/Hunters-and-Gates", "revision": "a" * 40,
                       "tree": "b" * 40, "inputs_sha256": inputs},
            "minecraft": "1.21.1", "neoforge": "21.1.259", "java": 21, "preset": package.PRESET_ID,
            "dependency_lock_sha256": package.LOCK_SHA256,
            "native_dependencies": json.loads((ROOT / package.LOCK).read_bytes())["mods"],
            "classes_sha256": {name: package.digest(self.files[name]) for name in package.CLASSES},
        }
        self.files[package.PROVENANCE] = package.canonical(self.expected)

    def archive(self, files=None, extra=None, change_info=None):
        buffer = io.BytesIO()
        with zipfile.ZipFile(buffer, "w", compression=zipfile.ZIP_DEFLATED) as jar:
            for name, raw in (self.files if files is None else files).items():
                info = zipfile.ZipInfo(name, package.FIXED_TIME); info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = (stat.S_IFREG | 0o644) << 16
                if change_info: change_info(info)
                jar.writestr(info, raw)
            if extra:
                for name, raw in extra:
                    info = zipfile.ZipInfo(name, package.FIXED_TIME); info.compress_type = zipfile.ZIP_DEFLATED
                    with warnings.catch_warnings():
                        warnings.simplefilter("ignore", UserWarning); jar.writestr(info, raw)
        return buffer.getvalue()

    def reject(self, files=None, **kwargs):
        with self.assertRaises(ValueError): package.inspect_provider(self.archive(files, **kwargs), self.expected)

    def test_exact_inventory_is_structural_package_evidence_only(self):
        data = self.archive(); result = package.inspect_provider(data, self.expected)
        self.assertEqual(result["status"], "package_verified")
        self.assertEqual(result["sha256"], package.digest(data)); self.assertEqual(result["files"], sorted(package.FILES))
        self.assertFalse(result["native_qualified"]); self.assertFalse(result["release_authorized"])

    def test_preset_preserves_every_accepted_parameter_and_vanilla_dimensions(self):
        self.assertEqual(package.canonical(json.loads((ROOT / package.ACCEPTED_SETTINGS).read_bytes())),
                         package.canonical(json.loads(self.files[package.SETTINGS])))
        original = json.loads((ROOT / package.ACCEPTED_PRESET).read_bytes())
        self.assertEqual(original["dimensions"]["minecraft:overworld"]["generator"]["settings"],
                         "huntersgates_city_parking_test:native_parking")
        original["dimensions"]["minecraft:overworld"]["generator"]["settings"] = package.PRESET_ID
        self.assertEqual(original, json.loads(self.files[package.PRESET]))

    def test_test_controllers_mixins_dependencies_and_other_own_classes_are_rejected(self):
        for name in ("com/huntersandgates/test/city/NativeParkingTransportProof.class", "huntersgates.test.mixins.json",
                     "META-INF/jarjar/cityworld.jar", "com/huntersandgates/cityprovider/Extra.class",
                     "data/huntersgates_city_parking_test/worldgen/world_preset/native_parking.json"):
            with self.subTest(name=name): self.reject(extra=[(name, b"unreviewed")])

    def test_missing_classes_resources_or_provenance_never_pass(self):
        for name in package.FILES:
            with self.subTest(name=name): self.reject({key: raw for key, raw in self.files.items() if key != name})

    def test_archive_aliases_duplicates_traversal_and_links_are_rejected(self):
        for name in (package.SETTINGS, package.SETTINGS.upper(), "../escape", "/escape", "data\\escape"):
            with self.subTest(name=name): self.reject(extra=[(name, b"unreviewed")])
        self.reject(change_info=lambda info: setattr(info, "external_attr", (stat.S_IFLNK | 0o777) << 16))

    def test_prefix_suffix_comments_and_nonreproducible_timestamps_are_rejected(self):
        data = self.archive()
        for modified in (b"launcher" + data, data + b"trailing"):
            with self.assertRaises(ValueError): package.inspect_provider(modified, self.expected)
        self.reject(change_info=lambda info: setattr(info, "comment", b"opaque"))
        self.reject(change_info=lambda info: setattr(info, "date_time", (2026, 1, 1, 0, 0, 0)))

    def test_independent_archive_and_expansion_bounds_remain_strict(self):
        with self.assertRaises(ValueError): package.inspect_provider(b"x" * (package.MAX_JAR + 1), self.expected)
        changed = self.files.copy(); changed[package.NOTICE] = b"0" * (package.MAX_ENTRY + 1)
        self.reject(changed)

    def test_loader_cannot_admit_fork_missing_owner_new_dependency_or_mixin(self):
        original = self.files[package.DESCRIPTOR]
        for modified in (original.replace(b'[7.3.1]', b'[7.3.1],[7.3.1+hg.terrain.1]'),
                         original.replace(b'modId="huntersgates"', b'modId="other_owner"'),
                         original.replace(b'[2.0.0]', b'[2.0.0,)'),
                         original + b'\n[[mixins]]\nconfig="test.mixins.json"\n'):
            changed = self.files.copy(); changed[package.DESCRIPTOR] = modified; self.reject(changed)

    def test_no_stock_default_settings_terrain_fork_or_extra_dimension_can_substitute(self):
        for change in ("default_settings", "terrain_fork", "nether", "extra_dimension"):
            value = copy.deepcopy(package.PRESET_VALUE); generator = value["dimensions"]["minecraft:overworld"]["generator"]
            if change == "default_settings": generator["settings"] = "cityworld:default"
            elif change == "terrain_fork": generator["type"] = "cityworld:hg_terrain"
            elif change == "nether": value["dimensions"]["minecraft:the_nether"]["generator"]["settings"] = "minecraft:overworld"
            else: value["dimensions"]["other:test"] = value["dimensions"]["minecraft:the_end"]
            changed = self.files.copy(); changed[package.PRESET] = package.canonical(value)
            with self.subTest(change=change): self.reject(changed)

    def test_changed_shops_spawns_city_parameters_or_numeric_types_are_rejected(self):
        for section, field, value in (("shops", "enabled", True), ("spawns", "spawnBeings", 1.0),
                ("cities", "spacing", 4096), ("cities", "districts", True), ("spawns", "spawnBaddies", 0)):
            changed = self.files.copy(); settings = copy.deepcopy(package.SETTINGS_VALUE); settings[section][field] = value
            changed[package.SETTINGS] = package.canonical(settings)
            with self.subTest(field=field): self.reject(changed)

    def test_duplicate_json_and_overriding_the_vanilla_preset_selector_fail(self):
        changed = self.files.copy(); changed[package.WORLD_TAG] = b'{"replace":false,"replace":true,"values":[]}'
        self.reject(changed)
        changed[package.WORLD_TAG] = package.canonical({"replace": True, "values": [package.PRESET_ID]}); self.reject(changed)

    def test_jar_cannot_authorize_its_own_changed_source_tree_or_compiled_class(self):
        for field in ("revision", "tree"):
            changed = self.files.copy(); value = copy.deepcopy(self.expected); value["source"][field] = "c" * 40
            changed[package.PROVENANCE] = package.canonical(value); self.reject(changed)
        name = sorted(package.CLASSES)[0]; changed = self.files.copy(); changed[name] += b"different_compiled_input"
        self.reject(changed)
        value = copy.deepcopy(self.expected); value["classes_sha256"][name] = package.digest(changed[name])
        changed[package.PROVENANCE] = package.canonical(value); self.reject(changed)

    def test_native_dependency_identity_is_closed_even_in_expected_context(self):
        value = copy.deepcopy(self.expected); value["native_dependencies"][0]["sha256"] = "0" * 64
        changed = self.files.copy(); changed[package.PROVENANCE] = package.canonical(value)
        with self.assertRaises(ValueError): package.inspect_provider(self.archive(changed), value)

    def test_renamed_classes_and_preview_or_old_java_bytecode_fail(self):
        name = sorted(package.CLASSES)[0]
        for raw in (class_fixture("wrong/Identity.class"), self.files[name][:4] + b"\xff\xff" + self.files[name][6:],
                    self.files[name][:6] + b"\x00\x3d" + self.files[name][8:]):
            changed = self.files.copy(); changed[name] = raw; context = copy.deepcopy(self.expected)
            context["classes_sha256"][name] = package.digest(raw); changed[package.PROVENANCE] = package.canonical(context)
            with self.assertRaises(ValueError): package.inspect_provider(self.archive(changed), context)

    def test_literal_build_properties_reject_hidden_duplicate_or_alternate_pins(self):
        original = PINNED_PROPERTIES.read_bytes()
        package.validate_build_properties(original)
        for extra in (b"mod_version=0.6.0-alpha.5\n", b"mod_version:0.7.0\n",
                      b"mod\\u005fversion=0.7.0\n", b"other=value\\\nmod_version=0.7.0\n"):
            with self.subTest(extra=extra), self.assertRaises(ValueError):
                package.validate_build_properties(original + b"\n" + extra)

    def test_awakening_core_is_not_silently_accepted_as_the_legacy_city_provider(self):
        with self.assertRaisesRegex(ValueError, "differ from the declared pins"):
            package.validate_build_properties(PINNED_PROPERTIES.read_bytes().replace(
                b"mod_version=0.6.0-alpha.5", b"mod_version=0.7.0-alpha.1"))


class ProviderCommittedSourceTests(unittest.TestCase):
    """Exercise actual local Git source binding, with explicitly synthetic class headers."""
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(); self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name); self.classes = self.root / "compiled"
        for name in package.SOURCE_INPUTS:
            target = self.root / name; target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(PINNED_PROPERTIES.read_bytes() if name == "addon/gradle.properties" else (ROOT / name).read_bytes())
        for name in package.CLASSES:
            target = self.classes / name; target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(class_fixture(name))
        self.git("init", "--quiet")
        self.git("add", "--", *sorted(package.SOURCE_INPUTS)); self.commit()

    def git(self, *args):
        return subprocess.check_output(["git", "-C", str(self.root),
            "-c", "user.name=Provider package policy test", "-c", "user.email=package-test@example.invalid",
            "-c", "commit.gpgsign=false", "-c", "core.hooksPath=" + str(self.root / "empty-hooks"),
            *args], stderr=subprocess.PIPE)

    def commit(self): self.git("commit", "--quiet", "-m", "Disposable source-binding fixture")

    def snapshot(self): return package.source_provenance(self.root, self.classes, verify_dependencies=False)

    def test_clean_committed_source_is_bound_and_clean_version_drift_is_rejected(self):
        value = self.snapshot()
        self.assertEqual(value["source"]["revision"], self.git("rev-parse", "HEAD").decode().strip())
        properties = self.root / "addon/gradle.properties"
        properties.write_bytes(properties.read_bytes().replace(b"mod_version=0.6.0-alpha.5", b"mod_version=0.7.0"))
        self.git("add", "addon/gradle.properties"); self.commit()
        self.assertEqual(self.git("status", "--porcelain", "--untracked-files=no"), b"")
        with self.assertRaisesRegex(ValueError, "source properties"): self.snapshot()

    def test_dirty_source_is_not_mislabeled_as_the_committed_source(self):
        properties = self.root / "addon/gradle.properties"
        properties.write_bytes(properties.read_bytes() + b"\n# Uncommitted input\n")
        with self.assertRaisesRegex(ValueError, "clean committed"): self.snapshot()

    def test_an_uncommitted_required_input_is_rejected_even_when_tracked_status_is_clean(self):
        name = package.RESOURCES[package.NOTICE]
        self.git("rm", "--cached", "--quiet", "--", name); self.commit()
        self.assertTrue((self.root / name).is_file())
        self.assertEqual(self.git("status", "--porcelain", "--untracked-files=no"), b"")
        with self.assertRaisesRegex(ValueError, "required committed"): self.snapshot()


if __name__ == "__main__": unittest.main()
