"""Contract tests only; no generated fixture is native gameplay proof."""
import importlib.util
from pathlib import Path
import sys
import unittest
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_city_provider_preview as verifier

class TerrainPreviewContractTest(unittest.TestCase):
    def evidence(self):
        return {"terrain_mode": "tellus", "checks": [
            {"step": "validated native geographic city origin", "codec": "cityworld:hg_terrain",
             "terrain_delegate": "tellus:earth", "provider_version": "7.3.1+hg.terrain.1/adapter-2",
             "origin": [471170, -150613], "spawn": [471170, 67, -150613]},
            {"step": "observed native geographic ground", "supported_columns": 16,
             "samples": [{"x": i, "y": 67, "z": 1, "block": "minecraft:grass_block", "dry_support": True} for i in range(16)]}]}

    def test_combined_preview_requires_an_extra_actual_landscape(self):
        self.assertEqual(3, len(verifier.required_frame_names({})))
        self.assertEqual(4, len(verifier.required_frame_names(self.evidence())))
        self.assertIn("rural-terrain", verifier.required_frame_names(self.evidence()))

    def test_unknown_mode_cannot_reduce_required_proof(self):
        with self.assertRaisesRegex(ValueError, "Unknown"):
            verifier.required_frame_names({"terrain_mode": "unsupported"})

    def test_matching_actual_codec_spawn_and_ground_are_admitted(self):
        verifier.verify_terrain(self.evidence())

    def test_wrong_origin_or_delegate_are_rejected(self):
        for key, value in (("origin", [0, 0]), ("terrain_delegate", "minecraft:noise"), ("provider_version", "7.3.1")):
            data = self.evidence()
            data["checks"][0][key] = value
            with self.assertRaisesRegex(ValueError, "do not agree"):
                verifier.verify_terrain(data)

    def test_missing_or_duplicate_native_witness_is_rejected(self):
        data = self.evidence()
        data["checks"].append(data["checks"][0])
        with self.assertRaisesRegex(ValueError, "Missing/duplicate"):
            verifier.verify_terrain(data)

    def test_invalid_or_insufficient_actual_ground_is_rejected(self):
        data = self.evidence()
        data["checks"][1]["supported_columns"] = 0
        with self.assertRaisesRegex(ValueError, "supported"):
            verifier.verify_terrain(data)
        data = self.evidence()
        data["checks"][1]["samples"][0]["y"] = 2000
        with self.assertRaisesRegex(ValueError, "column"):
            verifier.verify_terrain(data)

    def test_column_count_cannot_disagree_with_individual_observations(self):
        data = self.evidence()
        data["checks"][1]["samples"][0]["dry_support"] = False
        with self.assertRaisesRegex(ValueError, "disagree"):
            verifier.verify_terrain(data)

if __name__ == "__main__":
    unittest.main()
