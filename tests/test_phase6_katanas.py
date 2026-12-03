import json
import re
import unittest
from pathlib import Path
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class KatanaTests(unittest.TestCase):
    def test_exact_katana_family_and_native_uchigatana_capabilities(self):
        catalog,contract=load_contract()
        spec=catalog["katana_contract"]
        entries=[i for i in catalog["items"] if i.get("weapon_family")=="katana"]
        self.assertEqual(len(entries),9)
        self.assertEqual([i["grade"] for i in entries],["D","C","B","A","S","SS","SSS","EX","X"])
        self.assertEqual(spec["items"],[i["id"] for i in entries])
        self.assertEqual(spec["epic_fight_preset"],"epicfight:uchigatana")
        self.assertFalse(spec["epic_fight_verified"])
        self.assertTrue(spec["npc_weapon_selection_enabled"])
        self.assertTrue(spec["tournament_enabled"])
        stages={s["recipe"]:s for s in contract["recipes"]}
        routes={r["output"]:r for r in contract["routes"]}
        model_root=DATA.parent.parent/"assets/huntersgates/models/item"
        for item in entries:
            self.assertEqual(item["kind"],"weapon")
            self.assertEqual(item["moveset"],spec["epic_fight_preset"])
            self.assertFalse(item["moveset_runtime_verified"])
            self.assertEqual(item["effects"],[])
            self.assertEqual(item["repair"],item["manufacturing"]["metal"])
            name=item["id"].split(":")[1]
            self.assertEqual(json.loads((DATA/"capabilities/weapons"/(name+".json")).read_text()),
                {"type":spec["epic_fight_preset"]})
            route=routes[item["id"]]
            self.assertEqual(expand_route(route,stages),(route["mana"],route["time_ticks"]))
            self.assertEqual(len(route["stages"]),4 if item["grade"] in ("SS","SSS","EX","X") else 3)
            self.assertEqual(load_recipe(route["recipe"])["result"],load_recipe(item["id"])["result"])
            body=json.loads((model_root/(name+".json")).read_text())
            self.assertGreaterEqual(len(body["elements"]),10)
            for element in body["elements"]:
                self.assertTrue(all(0<=a<b<=16 for a,b in zip(element["from"],element["to"])))

    def test_reviewed_melee_uses_exact_native_roles_while_ranged_stays_pending(self):
        root=Path(__file__).resolve().parents[1]
        source=(root/"addon/src/main/java/com/huntersandgates/society/commerce/CommerceService.java").read_text()
        block=source.split("private static boolean roleCompatible(",1)[1].split("private static boolean weapon(",1)[0]
        for check in ("NativeMeleeLoadouts.expandedMelee(stack)","NativeMeleeLoadouts.allows(hunter, stack)","RangedWeaponContent.isRangedWeapon(stack))return false"):
            self.assertIn(check,block)
        policy=(root/"addon/src/main/java/com/huntersandgates/society/commerce/NativeMeleeLoadouts.java").read_text()
        catalog,_=load_contract()
        expected={item for family in ("battleaxe","polearm","katana","blunt")
                  for item in catalog[family+"_contract"]["items"]}
        self.assertEqual(len(expected),36)
        self.assertEqual(set(re.findall(r'"(huntersgates:[a-z0-9_]+)"',policy)),expected)
        for constraint in ("hunter.canonical","hunter.weaponLoadoutAssigned","hunter.offWeaponId",
                           '"Fighter"','"MELEE"','"Tanker"','"HEAVY"'):
            self.assertIn(constraint,policy)
        for disallowed in ("hunter.rank","hunter.level","RangedWeaponContent","GOD","OMEGA"):
            self.assertNotIn(disallowed,policy)
