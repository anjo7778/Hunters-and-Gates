import json
from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"

class MonsterMaterialTests(unittest.TestCase):
    def test_distinct_species_materials_no_new_native_rewards_or_spawn_rules(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        bestiary=json.loads((DATA/"bestiary/design_catalog.json").read_text())
        entries={i["id"]:i for i in catalog["items"]}
        mobs={i["id"]:i for i in bestiary["entries"]}
        for mob,item in (("green_slime","slime_residue"),("orc_warrior","orc_war_sigil"),("young_dragon","young_dragon_scale")):
            resource="huntersgates:"+item
            self.assertEqual(entries[resource]["source_monster"],"huntersgates:"+mob)
            self.assertEqual(mobs[mob]["material_drop"]["item"],resource)
            self.assertEqual(mobs[mob]["material_drop"]["count"],1)
            self.assertTrue(mobs[mob]["material_drop"]["requires_survival_participant"])
            self.assertTrue(mobs[mob]["encounter_enabled"])
            self.assertTrue(mobs[mob]["encounter_pilots"])
            self.assertEqual(json.loads((DATA/"loot_table/entities"/(mob+".json")).read_text())["pools"],[])
        for name in ("resonance_crystal_from_orc","flame_crystal_from_dragon","resonance_crystal_from_slime"):
            recipe=json.loads((DATA/"recipe"/(name+".json")).read_text())
            self.assertIn({"item":"sololeveling:mana_crystal_c"},recipe["ingredients"])
            self.assertEqual(recipe["result"]["count"],1)
        self.assertFalse(catalog["gate_rewards_enabled"])
