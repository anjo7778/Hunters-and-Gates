import json
import unittest
from collections import Counter
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class RangedWeaponTests(unittest.TestCase):
    def test_native_ranged_family_and_exact_paid_routes(self):
        catalog,contract=load_contract()
        spec=catalog["ranged_contract"]
        rows=[i for i in catalog["items"] if i.get("weapon_family")=="ranged"]
        self.assertEqual(len(rows),9)
        self.assertEqual([i["grade"] for i in rows],["D","C","B","A","S","SS","SSS","EX","X"])
        self.assertEqual((len(spec["bows"]),len(spec["crossbows"])),(5,4))
        self.assertEqual(spec["supported_socket_families"],["precision"])
        self.assertTrue(spec["native_ammunition"] and spec["native_draw_and_loading"])
        self.assertTrue(spec["firework_damage_unchanged"])
        self.assertFalse(spec["epic_fight_verified"] or spec["npc_weapon_selection_enabled"] or spec["tournament_enabled"])
        routes={r["output"]:r for r in contract["routes"]}
        stages={s["recipe"]:s for s in contract["recipes"]}
        models=DATA.parent.parent/"assets/huntersgates/models/item"
        for row in rows:
            name=row["id"].split(":")[1]
            form=row["weapon_form"]
            self.assertEqual(row["moveset"],"epicfight:"+form)
            self.assertEqual(json.loads((DATA/"capabilities/weapons"/(name+".json")).read_text()),{"type":row["moveset"]})
            self.assertTrue(0<row["arrow_base_damage_bonus"]<=spec["arrow_base_damage_bonus_max"])
            self.assertEqual(expand_route(routes[row["id"]],stages),(routes[row["id"]]["mana"],routes[row["id"]]["time_ticks"]))
            fallback=load_recipe(row["id"])
            self.assertEqual({len(line) for line in fallback["pattern"]},{3})
            self.assertEqual(Counter(fallback["key"][x]["item"] for line in fallback["pattern"] for x in line if x!=" "),
                Counter([row["manufacturing"]["metal"]]*row["manufacturing"]["metal_count"]
                    +row["manufacturing"]["catalysts"]+["minecraft:stick"]))
            model=json.loads((models/(name+".json")).read_text())
            self.assertEqual(model["parent"],"minecraft:item/"+form)
            self.assertEqual(len(model["overrides"]),3 if form=="bow" else 5)
