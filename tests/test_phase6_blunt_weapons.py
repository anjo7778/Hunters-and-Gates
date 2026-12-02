import json
import unittest
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class BluntWeaponTests(unittest.TestCase):
    def test_blunt_weapon_family_has_real_native_impact_and_preset_contract(self):
        catalog,contract=load_contract()
        spec=catalog["blunt_contract"]
        entries=[i for i in catalog["items"] if i.get("weapon_family")=="blunt"]
        self.assertEqual(len(entries),9)
        self.assertEqual([i["grade"] for i in entries],["D","C","B","A","S","SS","SSS","EX","X"])
        self.assertEqual(spec["items"],[i["id"] for i in entries])
        self.assertEqual((len(spec["maces"]),len(spec["warhammers"])),(3,6))
        self.assertFalse(spec["vanilla_mace_smash_enabled"])
        self.assertFalse(spec["epic_fight_verified"])
        self.assertFalse(spec["npc_weapon_selection_enabled"])
        self.assertFalse(spec["tournament_enabled"])
        stages={s["recipe"]:s for s in contract["recipes"]}
        routes={r["output"]:r for r in contract["routes"]}
        model_root=DATA.parent.parent/"assets/huntersgates/models/item"
        for item in entries:
            self.assertEqual(item["kind"],"weapon")
            preset=spec["epic_fight_presets"][item["weapon_form"]]
            self.assertEqual(item["moveset"],preset)
            self.assertFalse(item["moveset_runtime_verified"])
            self.assertEqual(item["effects"],[])
            self.assertTrue(0<item["knockback_bonus"]<=spec["knockback_mainhand_max"])
            self.assertEqual(item["repair"],item["manufacturing"]["metal"])
            name=item["id"].split(":")[1]
            self.assertEqual(json.loads((DATA/"capabilities/weapons"/(name+".json")).read_text()),
                {"type":preset,"hit_sound":"minecraft:entity.player.attack.strong","custom_tags":["huntersgates:blunt"]})
            route=routes[item["id"]]
            self.assertEqual(expand_route(route,stages),(route["mana"],route["time_ticks"]))
            self.assertEqual(len(route["stages"]),4 if item["grade"] in ("SS","SSS","EX","X") else 3)
            self.assertEqual(load_recipe(route["recipe"])["result"],load_recipe(item["id"])["result"])
            body=json.loads((model_root/(name+".json")).read_text())
            self.assertGreaterEqual(len(body["elements"]),8)
            for element in body["elements"]:
                self.assertTrue(all(0<=a<b<=16 for a,b in zip(element["from"],element["to"])))
