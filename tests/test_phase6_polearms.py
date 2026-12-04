import json
import unittest
from pathlib import Path
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class PolearmTests(unittest.TestCase):
    def test_exact_native_polearms_and_epic_fight_capability_bindings(self):
        catalog,contract=load_contract()
        spec=catalog["polearm_contract"]
        entries=[i for i in catalog["items"] if i.get("weapon_family")=="polearm"]
        self.assertEqual(len(entries),9)
        self.assertEqual([i["grade"] for i in entries],["D","C","B","A","S","SS","SSS","EX","X"])
        self.assertEqual(spec["items"],[i["id"] for i in entries])
        self.assertEqual(spec["reach_bonus"],1.0)
        self.assertFalse(spec["epic_fight_verified"])
        self.assertFalse(spec["npc_weapon_selection_enabled"])
        self.assertFalse(spec["tournament_enabled"])
        caps=DATA/"capabilities/weapons"
        for family,preset in ((spec,"epicfight:spear"),(catalog["battleaxe_contract"],"epicfight:axe")):
            self.assertEqual(family["epic_fight_preset"],preset)
            for id in family["items"]:
                self.assertEqual(json.loads((caps/(id.split(":")[1]+".json")).read_text()),{"type":preset})
        self.assertEqual({p.stem for p in caps.glob("*.json")},
            {id.split(":")[1] for family in (spec,catalog["battleaxe_contract"],catalog["katana_contract"],catalog["blunt_contract"],catalog["ranged_contract"]) for id in family["items"]})
        stages={s["recipe"]:s for s in contract["recipes"]}
        routes={r["output"]:r for r in contract["routes"]}
        for item in entries:
            self.assertEqual(item["kind"],"weapon")
            self.assertEqual(item["effects"],[])
            self.assertEqual(item["repair"],item["manufacturing"]["metal"])
            self.assertEqual(item["reach_bonus"],1.0)
            self.assertEqual(item["moveset"],"epicfight:spear")
            self.assertFalse(item["moveset_runtime_verified"])
            route=routes[item["id"]]
            self.assertEqual(expand_route(route,stages),(route["mana"],route["time_ticks"]))
            self.assertEqual(len(route["stages"]),4 if item["grade"] in ("SS","SSS","EX","X") else 3)
            self.assertEqual(load_recipe(route["recipe"])["result"],load_recipe(item["id"])["result"])
            model=DATA.parent.parent/"assets/huntersgates/models/item"/(item["id"].split(":")[1]+".json")
            body=json.loads(model.read_text())
            self.assertGreaterEqual(len(body["elements"]),5)
            for element in body["elements"]:
                self.assertTrue(all(0<=a<b<=16 for a,b in zip(element["from"],element["to"])))
