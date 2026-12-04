import unittest
from collections import Counter
from phase6_manufacturing_contract import load_contract,load_recipe,expand_route

class ForgeworksArmorTests(unittest.TestCase):
    def test_all_four_armor_sets_preserve_materials_in_exclusive_two_stage_routes(self):
        catalog,contract=load_contract()
        stages={r["recipe"]:r for r in contract["recipes"]}
        routes={r["output"]:r for r in contract["routes"]}
        gear=[i for i in catalog["items"] if i["kind"]=="armor" and not i.get("discovery_only") and not i.get("manufacturing",{}).get("upper_rank_crystal_armor")]
        self.assertEqual(len(gear),16)
        blanks=set();linings=set()
        for item in gear:
            m=item["manufacturing"];route=routes[item["id"]]
            old=load_recipe(m["fallback"]);shaping=load_recipe(m["shaping"])
            self.assertEqual(old["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
            self.assertEqual(sum(row.count("M") for row in old["pattern"]),m["metal_count"])
            self.assertEqual(old["key"]["M"]["item"],m["metal"])
            self.assertEqual(old["key"]["C"]["item"],m["catalyst"])
            self.assertEqual(shaping["ingredients"],[{"item":m["metal"]}]*m["metal_count"])
            self.assertEqual(shaping["pattern"],{"item":m["pattern"]})
            self.assertEqual(shaping["result"],{"id":m["blank"],"count":1})
            self.assertEqual(Counter(route["raw_inputs"]),Counter([m["metal"]]*m["metal_count"]+[m["lining"],m["catalyst"]]))
            self.assertEqual(expand_route(route,stages),(2*m["mana_per_stage"],2*m["time_ticks_per_stage"]))
            self.assertEqual(len(route["stages"]),3)
            self.assertEqual(stages[route["recipe"]]["inputs"],m["assembly_inputs"])
            self.assertEqual(load_recipe(route["recipe"])["result"],old["result"])
            blanks.add(m["blank"]);linings.add(m["assembly_inputs"][1])
        self.assertEqual(len(blanks),12);self.assertEqual(len(linings),4)
