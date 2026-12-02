import json
from pathlib import Path
import unittest
from collections import Counter

RES=Path(__file__).resolve().parents[1]/"addon/src/main/resources"
DATA=RES/"data/huntersgates"
ASSETS=RES/"assets/huntersgates"

class EquipmentRunestoneContractTests(unittest.TestCase):
    def test_fifty_paid_ranked_runestones_have_distinct_native_recipes(self):
        contract=json.loads((DATA/"equipment/catalog.json").read_text())["runestone_contract"]
        self.assertEqual(contract["max_sockets_per_reviewed_item"],4)
        self.assertEqual(contract["base_xp_levels"],8)
        self.assertTrue(contract["permanent"])
        self.assertTrue(contract["legacy_single_socket_preserved"])
        self.assertFalse(contract["tournament_enabled"])
        self.assertFalse(contract["skill_learning_enabled"])
        self.assertEqual(contract["capacity_by_rarity"],{"COMMON":1,"UNCOMMON":1,"RARE":2,"EPIC":2,
            "LEGENDARY":3,"MYTHICAL":3,"UNIQUE":4,"DIVINE":4})
        self.assertEqual(contract["family_limit_per_item"],1)
        self.assertEqual(contract["ordinary_effect_families"],10)
        self.assertEqual(len(contract["items"]),50)
        expected={"precision","protection","swiftness","fury","impact","bulwark","vitality","tenacity","featherfall","leap"}
        self.assertEqual({i["family"] for i in contract["items"]},expected)
        grades=["C","B","A","S","X"]
        self.assertEqual(contract["ordinary_grades"],grades)
        recipes=set()
        for family in expected:
            rows=[i for i in contract["items"] if i["family"]==family]
            self.assertEqual([i["grade"] for i in rows],grades)
            self.assertEqual([i["base_xp_levels"] for i in rows],[8,10,14,18,24])
            self.assertEqual(sorted(i["amount"] for i in rows),[i["amount"] for i in rows])
            self.assertEqual(len({i["attribute"] for i in rows}),1)
            for item in rows:
                grade=item["grade"]
                name=family+("" if grade=="C" else "_"+grade.lower())+"_runestone"
                self.assertEqual(item["id"],"huntersgates:"+name)
                self.assertEqual(item["minimum_gear_grade"],"E" if grade=="C" else grade)
                self.assertEqual(item["slot_requirement"],"feet" if family in ("featherfall","leap") else None)
                self.assertEqual(item["crystal"],"huntersgates:mana_crystal_x" if grade=="X" else "sololeveling:mana_crystal_"+grade.lower())
                recipe=json.loads((DATA/"recipe"/(name+".json")).read_text())
                self.assertEqual(recipe["type"],"minecraft:crafting_shapeless")
                self.assertCountEqual(recipe["ingredients"],[{"item":i} for i in item["recipe_inputs"]])
                self.assertEqual(recipe["result"],{"id":item["id"],"count":1})
                key=tuple(sorted(Counter(item["recipe_inputs"]).items()))
                self.assertNotIn(key,recipes);recipes.add(key)
                self.assertTrue((ASSETS/"models/item"/(name+".json")).is_file())
        by_id={i["id"]:i for i in contract["items"]}
        self.assertEqual(by_id["huntersgates:precision_runestone"]["amount"],1)
        self.assertEqual(by_id["huntersgates:protection_runestone"]["amount"],0.5)
        self.assertEqual(by_id["huntersgates:swiftness_runestone"]["amount"],0.025)
