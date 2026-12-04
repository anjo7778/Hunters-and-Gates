import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

class ContentCatalogTests(unittest.TestCase):
    def test_catalog_and_source_records(self):
        roster = json.loads((ROOT / "addon/src/main/resources/data/huntersgates/bestiary/design_catalog.json").read_text())
        assets = json.loads((ROOT / "asset-library/phase6-upload-inventory.json").read_text())
        pilot = json.loads((ROOT / "asset-library/phase6-monster-pilot.json").read_text())
        entries = roster["entries"]
        self.assertEqual(len(entries), len({e["id"] for e in entries}))
        self.assertEqual(roster["target_combined_total"], sum(roster["target_combined_roster_by_class"].values()))
        self.assertEqual(len(assets["sources"]), 9)
        self.assertEqual(sum(s["license"] is None for s in assets["sources"]), 1)
        for s in assets["sources"]:
            self.assertRegex(s["sha256"], r"^[0-9a-f]{64}$")
            self.assertFalse(s["runtime_imported"])
        by_id = {e["id"]: e for e in entries}
        for e in entries:
            self.assertEqual(e["encounter_enabled"], e["id"] in {"green_slime", "orc_warrior", "young_dragon"})
            if e["encounter_enabled"]:
                pilots=e["encounter_pilots"]
                self.assertEqual(e["encounter_pilot"],pilots[0])
                self.assertTrue(all(p["native_threat"] in (2,5) and p["dungeon"] in
                    {"huntersgates:ore_gallery_trial","huntersgates:orichalcum_den_trial"} for p in pilots))
            self.assertIn(e["threat_class"], roster["target_combined_roster_by_class"])
            if e["threat_class"] in ("OMEGA", "GOD"):
                self.assertFalse(e["repeatable"])
        for p in pilot["entries"]:
            self.assertEqual(by_id[p["id"]]["source_candidate"], p)
            self.assertEqual(set(p["clips"]), {"idle", "movement", "attack", "hit", "death"})
            self.assertTrue(p["path"].endswith(".gltf"))

if __name__ == "__main__":
    unittest.main()
