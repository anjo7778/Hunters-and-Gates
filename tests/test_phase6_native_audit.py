import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import audit_phase6_native_resources as audit

class Phase6NativeAuditTests(unittest.TestCase):
    def test_recipe_metadata_without_running_donor_code(self):
        with tempfile.TemporaryDirectory() as work:
            p = Path(work) / "fixture.jar"
            with zipfile.ZipFile(p, "w") as z:
                z.writestr("META-INF/neoforge.mods.toml", '[[mods]]\nmodId="fixture"\nversion="1"\n')
                z.writestr("data/fixture/recipe/metal.json", json.dumps({
                    "type": "fixture:alloy", "ingredients": [{"item": "fixture:raw"}],
                    "result": {"id": "fixture:ingot", "count": 1}}))
            pin = {"projectID": 1673957, "size": p.stat().st_size,
                   "sha256": hashlib.sha256(p.read_bytes()).hexdigest()}
            result = audit.inspect(p, pin)
            self.assertEqual(result["recipe_types"], {"fixture:alloy": 1})
            self.assertEqual(result["forgeworks_recipes"][0]["resource_ids"], ["fixture:ingot", "fixture:raw"])
            self.assertEqual(result["mods"][0]["mod_id"], "fixture")
            self.assertEqual(result["public_api_candidates"], {})
            with self.assertRaisesRegex(ValueError, "hash mismatch"):
                audit.inspect(p, {**pin, "sha256": "0" * 64})

    def test_lifecycle_classes_and_codec_shapes(self):
        classes = [
            "net/solocraft/dungeon/runtime/DungeonInstanceSavedData.class",
            "net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.class",
            "net/solocraft/dungeon/runtime/DungeonInstanceSavedData$1.class",
            "net/solocraft/dungeon/runtime/DungeonRuntimeGenerator.class",
            "net/solocraft/dungeon/runtime/Unrelated.class",
        ]
        found = audit.detailed_classes(classes, 1003429)
        self.assertEqual(len(found), 3)
        self.assertIn("net.solocraft.dungeon.runtime.DungeonInstanceSavedData$Instance", found)
        self.assertNotIn("net.solocraft.dungeon.runtime.DungeonInstanceSavedData$1", found)
        shape = audit.summarize_shape({"ingredients": [{"item": "fixture:raw"}], "tier": 2})
        self.assertEqual(shape["ingredients"]["length"], 1)
        self.assertEqual(shape["ingredients"]["element_shapes"], [{"item": "resource_id"}])
        self.assertEqual(shape["tier"], "integer")
