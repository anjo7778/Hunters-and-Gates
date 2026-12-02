import json
import unittest
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class BattleAxeTests(unittest.TestCase):
    def test_native_axe_family_has_exact_additive_tag_and_paid_routes(self):
        catalog,contract=load_contract()
        spec=catalog["battleaxe_contract"]
        entries=[i for i in catalog["items"] if i.get("weapon_family")=="battleaxe"]
        self.assertEqual(len(entries),9)
        self.assertEqual([i["grade"] for i in entries],["D","C","B","A","S","SS","SSS","EX","X"])
        self.assertEqual(spec["items"],[i["id"] for i in entries])
        self.assertEqual(spec["native_item_class"],"AxeItem")
        self.assertFalse(spec["epic_fight_verified"])
        self.assertFalse(spec["npc_weapon_selection_enabled"])
        self.assertFalse(spec["tournament_enabled"])
        tag=json.loads((DATA.parent/"minecraft/tags/item/axes.json").read_text())
        self.assertEqual(tag,{"replace":False,"values":spec["items"]})
        stages={s["recipe"]:s for s in contract["recipes"]}
        routes={r["output"]:r for r in contract["routes"]}
        for item in entries:
            self.assertEqual(item["kind"],"weapon")
            self.assertEqual(item["effects"],[])
            self.assertEqual(item["repair"],item["manufacturing"]["metal"])
            route=routes[item["id"]]
            self.assertEqual(expand_route(route,stages),(route["mana"],route["time_ticks"]))
            self.assertEqual(len(route["stages"]),3 if item["grade"] in ("SS","SSS","EX","X") else 2)
            self.assertEqual(load_recipe(route["recipe"])["result"],load_recipe(item["id"])["result"])
