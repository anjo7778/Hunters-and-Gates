import json
from pathlib import Path
from collections import Counter
import unittest

RES=Path(__file__).resolve().parents[1]/"addon/src/main/resources"
DATA=RES/"data/huntersgates"

class NativeTechniqueRunestoneTests(unittest.TestCase):
    def test_one_hundred_actual_ranked_technique_recipes_and_distinct_ids(self):
        spec=json.loads((DATA/"equipment/catalog.json").read_text())["skill_runestone_contract"]
        self.assertEqual((spec["count"],spec["technique_families"]),(100,20))
        self.assertEqual(spec["grades"],["C","B","A","S","X"])
        self.assertEqual(len(spec["items"]),100)
        for k in ("native_learning","native_mana","native_family_cooldown","learn_requires_awakened","learn_requires_prior_grades","consumed_on_native_learning"):
            self.assertTrue(spec[k])
        for k in ("grants_family","grants_system","tournament_enabled","npc_learning_enabled","era_recipe_gating_enabled"):
            self.assertFalse(spec[k])
        self.assertEqual(len({i["id"] for i in spec["items"]}),100)
        self.assertEqual(len({i["ability_id"] for i in spec["items"]}),100)
        self.assertEqual(len({i["name"] for i in spec["items"]}),100)
        self.assertEqual(len({i["family"] for i in spec["items"]}),20)
        signatures=set()
        for family in {i["family"] for i in spec["items"]}:
            rows=[i for i in spec["items"] if i["family"]==family]
            self.assertEqual([i["grade"] for i in rows],spec["grades"])
            for index,row in enumerate(rows):
                self.assertEqual(row["prior_ability"],None if index==0 else rows[index-1]["ability_id"])
                self.assertLessEqual(row["target_limit"],5)
                self.assertLessEqual(row["duration_ticks"],600)
                self.assertLessEqual(row["amount"],10)
                self.assertLessEqual(row["amplifier"],1)
                self.assertTrue(row["cooldown_ticks"]>=row["duration_ticks"]+80 if row["duration_ticks"] else row["cooldown_ticks"]>=120)
                name=row["id"].split(":")[1]
                recipe=json.loads((DATA/"recipe"/(name+".json")).read_text())
                self.assertEqual(recipe["type"],"minecraft:crafting_shapeless")
                self.assertCountEqual(recipe["ingredients"],[{"item":i} for i in row["recipe_inputs"]])
                self.assertEqual(recipe["result"],{"id":row["id"],"count":1})
                signature=tuple(sorted(Counter(row["recipe_inputs"]).items()))
                self.assertNotIn(signature,signatures);signatures.add(signature)
                self.assertTrue((RES/"assets/huntersgates/models/item"/(name+".json")).is_file())
