import unittest
from collections import Counter
from phase6_manufacturing_contract import load_contract,load_recipe,expand_route

class ForgeworksRecipePilotTests(unittest.TestCase):
    def test_exclusive_native_and_fallback_routes(self):
        catalog,contract=load_contract()
        stages={r["recipe"]:r for r in contract["recipes"]}
        routes={r["output"]:r for r in contract["routes"]}
        weapons=[row for row in catalog["items"] if row["kind"]=="weapon" and not row.get("discovery_only")]
        self.assertEqual(len(weapons),10)
        for row in weapons:
            m=row["manufacturing"];route=routes[row["id"]]
            fallback=load_recipe(m["fallback"])
            self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
            expected_raw=Counter([m["metal"]]*m["metal_count"]+m["catalysts"]+[m["native_handle"]])
            if m.get("ranked_crystal"):
                catalyst=m["ranked_crystal"]
                self.assertEqual(catalyst,"huntersgates:mana_crystal_"+row["grade"].lower())
                crystal=routes[catalyst]
                self.assertTrue(m["crystal_refinement_included"])
                self.assertEqual(route["stages"][0],crystal["recipe"])
                expected_raw.subtract([catalyst])
                expected_raw.update(crystal["raw_inputs"])
                self.assertCountEqual(m["raw_inputs"],route["raw_inputs"])
            self.assertEqual(Counter(route["raw_inputs"]),+expected_raw)
            self.assertEqual(expand_route(route,stages),(m["mana"],m["time_ticks"]))
            self.assertEqual(stages[route["recipe"]]["inputs"],m["assembly_inputs"])
            self.assertEqual(load_recipe(route["recipe"])["result"],fallback["result"])
            old=[fallback["key"][c]["item"] for line in fallback["pattern"] for c in line if c!=" "]
            self.assertCountEqual(old,[m["metal"]]*m["metal_count"]+m["catalysts"]+["minecraft:stick"])
        self.assertFalse(catalog["worldgen_enabled"])
        self.assertFalse(catalog["gate_rewards_enabled"])
