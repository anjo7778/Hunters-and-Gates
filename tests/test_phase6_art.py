import hashlib
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]

class Phase6ArtTests(unittest.TestCase):
    def test_actual_imports_and_resource_models(self):
        manifest = json.loads((ROOT / "asset-library/phase6-art.json").read_text())
        self.assertEqual(len(manifest["assets"]), 4)
        for item in manifest["assets"]:
            p = ROOT / item["path"]
            raw = p.read_bytes()
            self.assertEqual(hashlib.sha256(raw).hexdigest(), item["sha256"])
            self.assertEqual(raw[:8], b"\x89PNG\r\n\x1a\n")
            self.assertEqual(int.from_bytes(raw[16:20], "big"), 32)
            self.assertEqual(int.from_bytes(raw[20:24], "big"), 32)
            self.assertTrue(item["license_verified"])
            self.assertEqual(item["license"], "CC0-1.0")
            model = ROOT / "addon/src/main/resources/assets/huntersgates/models/item" / (p.stem + ".json")
            self.assertEqual(json.loads(model.read_text())["textures"]["layer0"], "huntersgates:item/phase6/" + p.stem)
        for item in manifest["generated_definitions"]:
            self.assertEqual(hashlib.sha256((ROOT / item["path"]).read_bytes()).hexdigest(), item["sha256"])
