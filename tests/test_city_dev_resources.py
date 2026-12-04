import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile

spec = importlib.util.spec_from_file_location("city_resources", Path(__file__).resolve().parents[1] / "tools/package_city_dev_resources.py")
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)

class CityPlayerResourcesTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.resources = self.root / "resources"
        self.classes = self.root / "classes"
        meta = self.resources / "META-INF/neoforge.mods.toml"
        meta.parent.mkdir(parents=True)
        meta.write_text('modLoader="javafml"\nloaderVersion="[4,)"\n[[mods]]\nmodId="huntersgates_city_preview"\nversion="0.1.0"\n')
        settings = self.resources / module.REQUIRED
        settings.parent.mkdir(parents=True)
        settings.write_text('{"cities":{"spacing":2048}}')
        marker = self.classes / module.CLASS
        marker.parent.mkdir(parents=True)
        marker.write_bytes(bytes.fromhex("cafebabe00000041"))
        self.out = self.root / "city.jar"

    def test_ordinary_jar_retains_native_registry_paths(self):
        receipt = module.build(self.resources, self.classes, self.out)
        with zipfile.ZipFile(self.out) as jar:
            self.assertIn(module.REQUIRED, jar.namelist())
            self.assertIn(module.CLASS, jar.namelist())
            self.assertNotIn("huntersgates.city-preview-test.mixins.json", jar.namelist())
        self.assertIn(module.REQUIRED, receipt["entries"])

    def test_test_controller_is_never_packaged(self):
        (self.classes / "CityProviderPreview.class").write_bytes(b"test")
        with self.assertRaisesRegex(ValueError, "inert marker"):
            module.build(self.resources, self.classes, self.out)
        self.assertFalse(self.out.exists())

    def test_missing_saved_settings_fail_before_packaging(self):
        (self.resources / module.REQUIRED).unlink()
        with self.assertRaisesRegex(ValueError, "settings"):
            module.build(self.resources, self.classes, self.out)

    def test_test_mixins_are_rejected(self):
        meta = self.resources / "META-INF/neoforge.mods.toml"
        meta.write_text(meta.read_text() + '[[mixins]]\nconfig="test.json"\n')
        with self.assertRaisesRegex(ValueError, "without test mixins"):
            module.build(self.resources, self.classes, self.out)

    def test_existing_package_is_preserved(self):
        self.out.write_bytes(b"existing")
        with self.assertRaisesRegex(ValueError, "Preserve"):
            module.build(self.resources, self.classes, self.out)
        self.assertEqual(self.out.read_bytes(), b"existing")

if __name__ == "__main__":
    unittest.main()
