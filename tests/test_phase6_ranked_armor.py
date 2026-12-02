import unittest
from collections import Counter
from phase6_manufacturing_contract import load_contract,load_recipe,expand_route

class RankedArmorTests(unittest.TestCase):
    def test_five_upper_grade_sets_have_exact_paid_routes(self):
        catalog,contract=load_contract()
        spec=catalog["ranked_armor_contract"]
        self.assertEqual(spec["finished_pieces"],20)
        self.assertEqual(spec["maximum_craftable_grade"],"X")
        self.assertFalse(spec["tournament_enabled"])
        self.assertEqual([s["grade"] for s in spec["sets"]],["S","SS","SSS","EX","X"])
        stages={r["recipe"]:r for r in contract["recipes"]}
        routes={r["output"]:r for r in contract["routes"]}
        for family in spec["sets"]:
            pieces=[i for i in catalog["items"] if i.get("set")==family["id"]]
            self.assertEqual(len(pieces),4)
            self.assertEqual({i["slot"] for i in pieces},{"helmet","chestplate","leggings","boots"})
            self.assertEqual(sum(i["defense"] for i in pieces),family["total_defense"])
            for piece in pieces:
                m=piece["manufacturing"];route=routes[piece["id"]]
                self.assertEqual(piece["grade"],family["grade"])
                self.assertEqual(piece["rarity"],family["rarity"])
                self.assertEqual(piece["effects"],[])
                self.assertFalse(piece["tournament_enabled"])
                self.assertEqual(piece["repair"],m["metal"])
                self.assertEqual(m["catalyst"],family["crystal"])
                self.assertEqual(load_recipe(m["preferred"])["ingredients"],[{"item":m["blank"]},{"item":m["catalyst"]}])
                self.assertEqual(load_recipe(m["shaping"])["ingredients"],[{"item":m["metal"]}]*m["metal_count"])
                old=load_recipe(m["fallback"])
                self.assertEqual(Counter(old["key"][c]["item"] for line in old["pattern"] for c in line if c!=" "),
                    Counter([m["metal"]]*m["metal_count"]+[m["catalyst"]]))
                self.assertEqual(old["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
                self.assertEqual(expand_route(route,stages),(route["mana"],route["time_ticks"]))
                self.assertCountEqual(route["raw_inputs"],m["raw_inputs"])
                self.assertEqual(len(route["stages"]),2 if family["grade"]=="S" else 3)
