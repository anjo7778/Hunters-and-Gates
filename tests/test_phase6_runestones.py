import json
from pathlib import Path
import unittest

RES=Path(__file__).resolve().parents[1]/"addon/src/main/resources"
DATA=RES/"data/huntersgates"
ASSETS=RES/"assets/huntersgates"

class EquipmentRunestoneContractTests(unittest.TestCase):
    def test_three_paid_runestones_have_distinct_native_recipes(self):
        contract=json.loads((DATA/"equipment/catalog.json").read_text())["runestone_contract"]
        self.assertEqual(contract["max_sockets_per_reviewed_item"],1)
        self.assertEqual(contract["base_xp_levels"],8)
        self.assertTrue(contract["permanent"])
        self.assertFalse(contract["tournament_enabled"])
        self.assertFalse(contract["skill_learning_enabled"])
        expected={"precision_runestone":("weapon","minecraft:generic.attack_damage","add_value",1,"minecraft:arrow"),
                  "protection_runestone":("armor","minecraft:generic.armor_toughness","add_value",0.5,"huntersgates:mithril_ingot"),
                  "swiftness_runestone":("armor","minecraft:generic.movement_speed","add_multiplied_base",0.025,"minecraft:feather")}
        shared=["huntersgates:resonance_crystal","sololeveling:mana_crystal_c"]
        self.assertEqual(contract["shared_inputs"],shared)
        self.assertEqual(len(contract["items"]),3)
        self.assertEqual({i["id"] for i in contract["items"]},{"huntersgates:"+name for name in expected})
        for item in contract["items"]:
            name=item["id"].split(":")[1]
            kind,attribute,op,amount,catalyst=expected[name]
            self.assertEqual((item["eligible_kind"],item["attribute"],item["operation"],item["amount"],item["catalyst"]),(kind,attribute,op,amount,catalyst))
            recipe=json.loads((DATA/"recipe"/(name+".json")).read_text())
            self.assertEqual(recipe["type"],"minecraft:crafting_shapeless")
            self.assertCountEqual(recipe["ingredients"],[{"item":i} for i in shared+[catalyst]])
            self.assertEqual(recipe["result"],{"id":item["id"],"count":1})
            self.assertTrue((ASSETS/"models/item"/(name+".json")).is_file())
