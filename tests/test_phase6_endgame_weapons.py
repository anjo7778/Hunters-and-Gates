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
        for metal,name,grade,count,duration in (("voidsteel","voidsteel_saber","EX",3,1280),
            ("primordium","primordium_greatblade","X",2,1920)):
            item=items["huntersgates:"+name]
            self.assertEqual(item["grade"],grade)
            self.assertEqual(item["repair"],"huntersgates:"+metal+"_ingot")
            self.assertEqual(item["effects"],[])
            route=routes[item["id"]]
            self.assertEqual(Counter(route["raw_inputs"]),Counter([item["repair"]]*count+
                ["slrforge:handle_s","sololeveling:mana_crystal_s"]))
            self.assertEqual(expand_route(route,stages),(duration,duration))
            self.assertEqual(len(route["stages"]),3)
            self.assertEqual(load_recipe(route["stages"][0])["pattern"],{"item":"slrforge:sword_blade_pattern"})
        self.assertFalse((DATA/"recipe/divine_alloy.json").exists())
        self.assertTrue(catalog["unique_ownership_enabled"])
        self.assertEqual(catalog["unique_contract"]["items"],["huntersgates:eternal_aegis"])
        self.assertFalse(catalog["rank_enforcement_enabled"])
