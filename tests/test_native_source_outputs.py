"""Synthetic output binding controls; these do not qualify native gameplay."""
import hashlib
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from native_source_outputs import compiled_inventory


class NativeSourceOutputTests(unittest.TestCase):
    sets = ("main", "cityProvider", "cityStorefrontTest")

    def fixture(self, build, schema):
        outputs = {name: ["classes/java/" + ("cityProvider-metadata" if schema == 2 and name == "cityProvider" else name),
                          "resources/" + ("cityProvider-metadata" if schema == 2 and name == "cityProvider" else name)]
                   for name in self.sets}
        expected = {}
        for name, roots in outputs.items():
            for index, root in enumerate(roots):
                path = build / root / ("Synthetic.class" if index == 0 else "synthetic.json")
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes((name + root).encode())
                expected[name + "/" + path.name] = hashlib.sha256(path.read_bytes()).hexdigest()
        manifest = {"schema": schema}
        if schema == 2:
            manifest["output_directories"] = outputs
        return manifest, expected

    def test_legacy_and_isolated_profiles_bind_their_actual_complete_outputs(self):
        for schema in (1, 2):
            with self.subTest(schema=schema), TemporaryDirectory() as temp:
                build = Path(temp)
                manifest, expected = self.fixture(build, schema)
                self.assertEqual(expected, compiled_inventory(build, manifest, self.sets))

    def test_stale_legacy_alias_cannot_replace_isolated_provider_classes(self):
        with TemporaryDirectory() as temp:
            build = Path(temp)
            manifest, expected = self.fixture(build, 2)
            stale = build / "classes/java/cityProvider/Synthetic.class"
            stale.parent.mkdir(parents=True)
            stale.write_bytes(b"stale unrelated compile")
            self.assertEqual(expected, compiled_inventory(build, manifest, self.sets))
            actual = build / "classes/java/cityProvider-metadata/Synthetic.class"
            actual.write_bytes(b"changed active compile")
            self.assertNotEqual(expected, compiled_inventory(build, manifest, self.sets))
            actual.unlink()
            self.assertNotIn("cityProvider/Synthetic.class", compiled_inventory(build, manifest, self.sets))

    def test_profile_root_omission_redirection_and_unknown_sets_fail(self):
        for defect in ("legacy", "construction", "escape", "missing", "extra", "reordered"):
            with self.subTest(defect=defect), TemporaryDirectory() as temp:
                build = Path(temp)
                manifest, _ = self.fixture(build, 2)
                outputs = manifest["output_directories"]
                if defect == "legacy": outputs["cityProvider"][0] = "classes/java/cityProvider"
                elif defect == "construction": outputs["cityProvider"][0] = "classes/java/cityProvider-construction"
                elif defect == "escape": outputs["main"][0] = "../outside"
                elif defect == "missing": outputs.pop("main")
                elif defect == "extra": outputs["unrecorded"] = ["classes/java/unrecorded", "resources/unrecorded"]
                else: outputs["main"].reverse()
                with self.assertRaises(ValueError): compiled_inventory(build, manifest, self.sets)

    def test_legacy_redirect_and_unknown_or_boolean_schema_fail(self):
        for manifest in ({"schema": 1, "output_directories": {}}, {"schema": True}, {"schema": 3}, {}):
            with self.subTest(manifest=manifest), TemporaryDirectory() as temp:
                with self.assertRaises(ValueError): compiled_inventory(Path(temp), manifest, self.sets)

    def test_extra_files_and_missing_resources_change_the_inventory(self):
        with TemporaryDirectory() as temp:
            build = Path(temp)
            manifest, expected = self.fixture(build, 2)
            extra = build / "classes/java/main/Unexpected.class"
            extra.write_bytes(b"extra")
            self.assertNotEqual(expected, compiled_inventory(build, manifest, self.sets))
            extra.unlink()
            (build / "resources/main/synthetic.json").unlink()
            self.assertNotEqual(expected, compiled_inventory(build, manifest, self.sets))

    def test_duplicate_class_and_resource_identity_fails(self):
        with TemporaryDirectory() as temp:
            build = Path(temp)
            manifest, _ = self.fixture(build, 2)
            (build / "resources/main/Synthetic.class").write_bytes(b"substitute")
            with self.assertRaisesRegex(ValueError, "Duplicate"):
                compiled_inventory(build, manifest, self.sets)


if __name__ == "__main__":
    unittest.main()
