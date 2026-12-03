"""Exercise the outer release boundary with real nested-provider validators."""
from copy import deepcopy
import io
import json
from pathlib import Path
import sys
import unittest
from unittest.mock import patch
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import publish_power_release as release
import wukong_provider as provider
import test_power_release as addon_fixture
import test_wukong_provider as provider_fixture


DECLARATION_PATH = "META-INF/jarjar/metadata.json"
DECLARATION = {"jars": [{
    "identifier": {"group": "com.p1nero.wukong", "artifact": "wukong-native-staff"},
    "version": {"range": "[1.0.0-neoforge-staff-port.1]", "artifactVersion": "1.0.0-neoforge-staff-port.1"},
    "path": "META-INF/jarjar/wukong-native-staff-1.0.0-neoforge-staff-port.1.jar",
    "isObfuscated": False,
}]}


class BundledProviderTests(unittest.TestCase):
    def setUp(self):
        # Reuse small independently pinned fixture resources; neither validator
        # is mocked, and every nested archive is parsed and checked normally.
        self.fixture = provider_fixture.ProviderTests()
        self.fixture.setUp()
        self.runtime = provider_fixture.archive(self.fixture.files)
        self.sources = provider_fixture.archive(self.fixture.source_files())
        self.files = {
            provider.NESTED_PATH: self.runtime,
            provider.SOURCES_PATH: self.sources,
            DECLARATION_PATH: provider_fixture.json_bytes(DECLARATION),
        }

    def inspect_component(self, files=None, *, required=False):
        raw = provider_fixture.archive(self.files if files is None else files)
        with patch.multiple(provider, **self.fixture.pins), zipfile.ZipFile(io.BytesIO(raw)) as jar:
            return release.inspect_bundled_provider(jar, required=required)

    def inspect_addon(self, files=None, *, required=False, extra=()):
        outer = {"META-INF/neoforge.mods.toml": addon_fixture.METADATA,
                 "com/huntersandgates/HuntersGates.class": addon_fixture.CLASS}
        outer.update(self.files if files is None else files)
        raw = provider_fixture.archive(outer, extra=extra)
        with patch.multiple(provider, **self.fixture.pins):
            return release.inspect_jar(raw, addon_fixture.VERSION, require_provider=required)

    def test_complete_bundle_binds_runtime_and_source_hashes(self):
        result = self.inspect_component(required=True)
        self.assertEqual(set(result), {"runtime", "sources"})
        self.assertEqual(result["runtime"]["sha256"], release.digest(self.runtime))
        self.assertEqual(result["sources"]["sha256"], release.digest(self.sources))
        self.assertEqual(result["sources"]["provider_sha256"], result["runtime"]["sha256"])
        self.assertEqual(result, self.inspect_addon(required=True))

    def test_optional_absence_remains_valid_and_required_absence_is_rejected(self):
        self.assertIsNone(self.inspect_component({}))
        self.assertIsNone(self.inspect_addon({}))
        with self.assertRaises(release.ReleaseError):
            self.inspect_component({}, required=True)
        with self.assertRaises(release.ReleaseError):
            self.inspect_addon({}, required=True)

    def test_each_missing_companion_is_rejected_even_when_provider_is_optional(self):
        for name in self.files:
            missing = dict(self.files)
            del missing[name]
            with self.subTest(name=name), self.assertRaises(release.ReleaseError):
                self.inspect_component(missing)
            with self.subTest(outer=name), self.assertRaises(release.ReleaseError):
                self.inspect_addon(missing)

    def test_coordinates_path_versions_and_obfuscation_cannot_be_changed(self):
        alterations = (
            (("identifier", "group"), "foreign.group"),
            (("identifier", "artifact"), "other-provider"),
            (("version", "range"), "[1.0.0-neoforge-staff-port.1,)"),
            (("version", "artifactVersion"), "1.0.0-neoforge-staff-port.2"),
            (("path",), provider.SOURCES_PATH),
            (("path",), "META-INF/jarjar/other.jar"),
            (("isObfuscated",), True),
            (("isObfuscated",), 0),
        )
        for path, value in alterations:
            declaration = deepcopy(DECLARATION)
            target = declaration["jars"][0]
            for key in path[:-1]:
                target = target[key]
            target[path[-1]] = value
            with self.subTest(path=path, value=value), self.assertRaises(release.ReleaseError):
                self.inspect_component(self.files | {DECLARATION_PATH: provider_fixture.json_bytes(declaration)})

    def test_metadata_is_one_exact_record_without_unknown_fields_or_duplicates(self):
        changed = []
        for path in ((), ("jars", 0), ("jars", 0, "identifier"), ("jars", 0, "version")):
            value = deepcopy(DECLARATION)
            target = value
            for key in path:
                target = target[key]
            target["unknown"] = True
            changed.append(provider_fixture.json_bytes(value))
        changed.extend(provider_fixture.json_bytes(value) for value in (
            {"jars": []}, {"jars": DECLARATION["jars"] * 2}, {"jars": "invalid"}))
        missing = deepcopy(DECLARATION)
        del missing["jars"][0]["isObfuscated"]
        changed.append(provider_fixture.json_bytes(missing))
        changed.append(self.files[DECLARATION_PATH].replace(
            b'"isObfuscated": false', b'"isObfuscated": true, "isObfuscated": false'))
        changed.append(b'{"jars": [], "jars": ' + json.dumps(DECLARATION["jars"]).encode() + b'}')
        changed.extend((b"\xff", b"[" * 5000 + b"]" * 5000))
        for raw in changed:
            with self.subTest(raw=raw[:80]), self.assertRaises(release.ReleaseError):
                self.inspect_component(self.files | {DECLARATION_PATH: raw})

    def test_forged_runtime_and_source_contents_reach_the_real_validators(self):
        forged_runtime = provider_fixture.archive(self.fixture.files | {
            "com/p1nero/wukong/Foreign.class": provider_fixture.bytecode("com/p1nero/wukong/Foreign.class")})
        forged_asset = provider_fixture.archive(self.fixture.files | {provider_fixture.ONE_ASSET: b"forged art"})
        forged_source = provider_fixture.archive(self.fixture.source_files() | {
            provider.NOTICE_PATH: b"missing original attribution"})
        forged_rebuild = provider_fixture.archive(self.fixture.source_files() | {
            "rebuild/addon/gradle/wrapper/gradle-wrapper.jar": b"foreign executable"})
        for path, raw in ((provider.NESTED_PATH, forged_runtime), (provider.NESTED_PATH, forged_asset),
                          (provider.SOURCES_PATH, forged_source), (provider.SOURCES_PATH, forged_rebuild)):
            with self.subTest(path=path), self.assertRaises(release.ReleaseError):
                self.inspect_component(self.files | {path: raw})

    def test_runtime_and_source_archives_cannot_be_swapped(self):
        swapped = self.files | {provider.NESTED_PATH: self.sources, provider.SOURCES_PATH: self.runtime}
        with self.assertRaises(release.ReleaseError):
            self.inspect_component(swapped)

    def test_outer_release_still_rejects_every_other_bundled_jar_or_vendor_class(self):
        for name in ("META-INF/jarjar/extra.jar", "META-INF/sources/extra-sources.jar",
                     "assets/huntersgates/extra.jar", "other.jar", "com/p1nero/wukong/WukongMoveset.class",
                     "META-INF/jarjar/unreviewed.json"):
            with self.subTest(name=name), self.assertRaises(release.ReleaseError):
                self.inspect_addon(extra=[(name, b"foreign payload")])

    def test_outer_duplicate_and_case_alias_entries_are_rejected(self):
        for name in (provider.NESTED_PATH, provider.NESTED_PATH.lower(), provider.SOURCES_PATH,
                     DECLARATION_PATH, DECLARATION_PATH.lower()):
            with self.subTest(name=name), self.assertRaises(release.ReleaseError):
                self.inspect_addon(extra=[(name, b"ambiguous payload")])


if __name__ == "__main__":
    unittest.main()
