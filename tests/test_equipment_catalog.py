import json
import re
import unittest
from pathlib import Path

RES = Path(__file__).resolve().parents[1] / "addon" / "src" / "main" / "resources"
DATA = RES / "data" / "huntersgates"

class EquipmentCatalogTests(unittest.TestCase):
    def test_stable_catalog_and_disabled_acquisition(self):
        catalog = json.loads((DATA / "equipment" / "catalog.json").read_text())
        self.assertEqual(len({m["id"] for m in catalog["materials"]}), len(catalog["materials"]))
        self.assertEqual(catalog["native_crystals"], ["sololeveling:mana_crystal_" + r for r in "edcbas"])
        for material in catalog["materials"]:
            self.assertTrue(set(material["grades"]).issubset(catalog["rank_order"]))
        for flag in ["worldgen_enabled", "gate_rewards_enabled", "rank_enforcement_enabled"]:
            self.assertFalse(catalog[flag])
        for item in catalog["items"]:
            self.assertIn(item["grade"], catalog["rank_order"])
            self.assertIn(item["rarity"], catalog["rarities"])
            if item["id"] == "huntersgates:guardian_pendant":
                self.assertEqual(item["effects"][0]["type"], "native_absorption")
            elif item["id"] == "huntersgates:eternal_aegis":
                self.assertEqual(item["effects"][0]["type"], "native_absorption")
                self.assertTrue(item["unique"])
            elif item["id"] == "huntersgates:regeneration_ring":
                self.assertEqual(item["effects"][0]["type"], "native_regeneration")
            elif item["id"] == "huntersgates:phantom_cloak":
                self.assertEqual(item["effects"][0]["type"], "native_invisibility")
                self.assertEqual(item["effects"][0]["charges"], 4)
            elif item["id"] == "huntersgates:mana_heart":
                self.assertEqual(item["effects"],[{"type":"native_mana_restore","fraction_of_maximum":0.15,"maximum_restore":80,"charges":5,"cooldown_ticks":2400,"activation":"hand_or_equipped","requires_native_awakening":True,"reject_full_mana":True,"persistent_player_cooldown":True,"repairable":False}])
            elif item["id"] in {d["id"] for d in catalog["catalog_artifact_contract"]["items"]}:
                self.assertEqual(len(item["effects"]),1)
                self.assertTrue(item["effects"][0]["persistent_player_cooldown"])
                self.assertTrue(item["effects"][0]["shared_family_cooldown"])
                self.assertFalse(item["effects"][0]["repairable"])
            elif item.get("set") in ("runefrost", "runeblaze"):
                self.assertEqual(item["effects"], [{"type":"native_elemental_health_damage_reduction",
                    "element":"freeze" if item["set"]=="runefrost" else "fire", "per_piece":0.075,
                    "max_matching_pieces":4, "tournament_enabled":False}])
            else:
                self.assertEqual(item["effects"], [])
            name = item["id"].split(":")[1]
            self.assertTrue((RES / "assets" / "huntersgates" / "models" / "item" / (name + ".json")).is_file())
    def test_repair_contract_covers_every_finished_weapon_and_armor(self):
        catalog = json.loads((DATA / "equipment" / "catalog.json").read_text())
        rows = [item for item in catalog["items"] if item["kind"] in ("weapon", "armor")]
        self.assertEqual(len(rows), 101)
        self.assertEqual(sum(row["kind"] == "weapon" for row in rows), 57)
        self.assertEqual(sum(row["kind"] == "armor" for row in rows), 44)
        expected = {row["id"]: row["repair"] for row in rows}
        self.assertEqual(len(expected), len(rows))
        source = RES.parent.parent
        profiles = (source / "main/java/com/huntersandgates/equipment/GearProfiles.java").read_text()
        fixture = (source / "gameTest/java/com/huntersandgates/test/NativeEquipmentRepairGameTests.java").read_text()
        runtime_pairs = re.findall(r'new Profile\("([^"]+)","(?:weapon|armor)","[^"]+","[^"]+","([^"]+)"\)', profiles)
        native_pairs = re.findall(r'new Gear\("([^"]+)","([^"]+)"\)', fixture)
        self.assertEqual(len(runtime_pairs), len(expected))
        self.assertEqual(len(native_pairs), len(expected))
        self.assertEqual(dict(runtime_pairs), expected)
        self.assertEqual(dict(native_pairs), expected)
        for row in rows:
            if row["grade"] in ("OMEGA", "GOD"):
                self.assertEqual(row["repair"], "huntersgates:mana_crystal_" + row["grade"].lower())
                self.assertTrue(row["discovery_only"])
            else:
                self.assertTrue(row["repair"].endswith("_ingot"))

    def test_crystal_recipe_consumes_native_input(self):
        recipe = json.loads((DATA / "recipe" / "resonance_crystal.json").read_text())
        self.assertIn({"item": "sololeveling:mana_crystal_c"}, recipe["ingredients"])
        self.assertEqual(recipe["result"], {"id": "huntersgates:resonance_crystal", "count": 1})

if __name__ == "__main__":
    unittest.main()
