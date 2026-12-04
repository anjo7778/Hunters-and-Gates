import json
from pathlib import Path
import unittest
from collections import Counter
from phase6_manufacturing_contract import DATA,load_contract,expand_route,load_recipe

class EndgameWeaponTests(unittest.TestCase):
    def test_exact_native_rare_material_budget_and_model_provenance(self):
        catalog,contract=load_contract()
        items={item["id"]:item for item in catalog["items"]}
        stages={stage["recipe"]:stage for stage in contract["recipes"]}
        routes={route["output"]:route for route in contract["routes"]}
        for metal,name,grade,count,duration in (("voidsteel","voidsteel_saber","EX",5,2560),
            ("primordium","primordium_greatblade","X",4,3840)):
            item=items["huntersgates:"+name]
            self.assertEqual(item["grade"],grade)
            self.assertEqual(item["repair"],"huntersgates:"+metal+"_ingot")
            self.assertEqual(item["effects"],[])
            route=routes[item["id"]]
            self.assertEqual(Counter(route["raw_inputs"]),Counter([item["repair"]]*count+
                ["slrforge:handle_s","sololeveling:mana_crystal_s"]))
            self.assertEqual(expand_route(route,stages),(duration,duration))
            self.assertEqual(len(route["stages"]),4)
            self.assertEqual(route["stages"][0],"huntersgates:forgeworks/mana_crystal_"+grade.lower())
            self.assertEqual(item["manufacturing"]["ranked_crystal"],"huntersgates:mana_crystal_"+grade.lower())
            self.assertEqual(load_recipe(route["stages"][1])["pattern"],{"item":"slrforge:sword_blade_pattern"})
        self.assertFalse((DATA/"recipe/divine_alloy.json").exists())
        self.assertTrue(catalog["unique_ownership_enabled"])
        self.assertEqual(catalog["unique_contract"]["items"],["huntersgates:eternal_aegis"])
        self.assertFalse(catalog["rank_enforcement_enabled"])
