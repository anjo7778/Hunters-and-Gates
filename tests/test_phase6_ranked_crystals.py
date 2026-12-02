import json
from pathlib import Path
import unittest
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class RankedCrystalTests(unittest.TestCase):
    def test_native_crystals_remain_unchanged_and_all_six_upper_grades_are_registered(self):
        catalog,contract=load_contract()
        self.assertEqual(catalog["native_crystals"],["sololeveling:mana_crystal_"+g for g in "edcbas"])
        spec=catalog["ranked_crystal_contract"]
        self.assertTrue(spec["native_e_to_s_unchanged"])
        self.assertTrue(spec["upper_crystals_are_crafting_catalysts"])
        for key in ("native_wallet_conversion_enabled","mana_refill_enabled","native_gate_payout_override_enabled"):
            self.assertFalse(spec[key])
        self.assertEqual([r["grade"] for r in spec["grades"]],["SS","SSS","EX","X","OMEGA","GOD"])
        items={r["id"]:r for r in catalog["items"]}
        routes={r["output"]:r for r in contract["routes"]}
        stages={r["recipe"]:r for r in contract["recipes"]}
        costs={"SS":("abyssium",640),"SSS":("astralite",960),"EX":("voidsteel",1280),"X":("primordium",1920)}
        for row in spec["grades"]:
            grade=row["grade"]
            name="mana_crystal_"+grade.lower()
            id="huntersgates:"+name
            self.assertEqual(row["id"],id)
            self.assertEqual(items[id]["grade"],grade)
            self.assertEqual(items[id]["rarity"],row["rarity"])
            self.assertEqual(items[id]["effects"],[])
            self.assertEqual(items[id]["max_stack"],64 if grade in costs else 16)
            self.assertEqual(row["refinable"],grade in costs)
            if grade not in costs:
                self.assertTrue(row["survival_discovery_enabled"])
                self.assertFalse(row["discovery_verified"])
                self.assertNotIn(id,routes)
                self.assertFalse((DATA/"recipe"/(name+".json")).exists())
                self.assertFalse((DATA/"recipe/forgeworks"/(name+".json")).exists())
                continue
            metal,ticks=costs[grade]
            ingredients=["sololeveling:mana_crystal_s","huntersgates:"+metal+"_ingot","huntersgates:"+metal+"_ingot"]
            self.assertEqual(row["inputs"],ingredients)
            self.assertEqual(row["station_mana"],ticks)
            self.assertEqual(row["processing_ticks"],ticks)
            route=routes[id]
            self.assertEqual(route["raw_inputs"],ingredients)
            self.assertEqual(expand_route(route,stages),(ticks,ticks))
            native=load_recipe(route["recipe"])
            fallback=load_recipe(id)
            self.assertEqual(native["result"],fallback["result"])
            self.assertEqual(fallback["ingredients"],[{"item":i} for i in ingredients])
            self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
        # No additional ordinary recipe may produce the native crystals or the
        # exceptional grades, including a disguised second recipe at another path.
        forbidden=set(catalog["native_crystals"])|{"huntersgates:mana_crystal_omega","huntersgates:mana_crystal_god"}
        for file in (DATA/"recipe").rglob("*.json"):
            result=json.loads(file.read_text()).get("result")
            if isinstance(result,dict):result=result.get("id",result.get("item"))
            self.assertNotIn(result,forbidden,str(file))

    def test_exceptional_discovery_is_one_saved_roll_per_native_god_instance(self):
        catalog,_=load_contract()
        spec=catalog["ranked_crystal_contract"]
        self.assertTrue(spec["exceptional_loot_enabled"])
        discovery=spec["exceptional_discovery"]
        self.assertEqual((discovery["dungeon"],discovery["room"],discovery["native_threat"]),
            ("slrdungeons:the_absolute_being","slrdungeons:the_absolute_being_lair",9))
        self.assertTrue(discovery["requires_native_god_deposit_receipt"])
        self.assertTrue(discovery["requires_bound_surviving_player_and_tracked_native_encounter_death"])
        self.assertEqual((discovery["maximum_rolls_per_instance"],discovery["maximum_crystals_per_instance"]),(1,1))
        self.assertEqual((discovery["roll_basis"],discovery["omega_rolls"],discovery["god_rolls"],discovery["empty_rolls"]),
            (10000,500,100,9400))
        self.assertTrue(discovery["empty_outcome_persisted"])
        self.assertFalse(discovery["live_discovery_verified"])
        self.assertFalse(discovery["npc_discovery_enabled"])
        self.assertTrue(spec["weapon_use_enabled"])
        self.assertEqual(spec["weapon_consumers"],[
            {"weapon":"huntersgates:"+weapon,"crystal":"huntersgates:mana_crystal_"+grade}
            for weapon,grade in (("abyssium_reaver","ss"),("astralite_edge","sss"),("voidsteel_saber","ex"),("primordium_greatblade","x"),("abyssium_waraxe","ss"),("astralite_cleaver","sss"),("voidsteel_executioner","ex"),("primordium_worldsplitter","x"),("abyssium_lance","ss"),("astralite_halberd","sss"),("voidsteel_glaive","ex"),("primordium_skyspike","x"),("abyssium_nightfang","ss"),("astralite_starcleaver","sss"),("voidsteel_eclipse","ex"),("primordium_heavens_edge","x"),("abyssium_gravity_maul","ss"),("astralite_comet_mace","sss"),("voidsteel_dreadhammer","ex"),("primordium_earthshaker","x"),("abyssium_boltcaster","ss"),("astralite_starbow","sss"),("voidsteel_voidcaster","ex"),("primordium_horizonbow","x"))
        ])
