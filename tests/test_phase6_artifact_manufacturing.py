import unittest
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class ArtifactManufacturingTests(unittest.TestCase):
    def test_artifact_and_trophy_crystal_use_exclusive_native_assembly(self):
        catalog,contract=load_contract()
        stages={r["recipe"]:r for r in contract["recipes"]}
        routes={r["output"]:r for r in contract["routes"]}
        expected={
            "guardian_pendant":["huntersgates:orichalcum_ingot"]*3+["huntersgates:resonance_crystal","sololeveling:mana_crystal_a"],
            "corrupted_crystal":["huntersgates:young_dragon_scale","huntersgates:orichalcum_ingot","huntersgates:resonance_crystal","sololeveling:mana_crystal_a"],
        }
        for name,ingredients in expected.items():
            route=routes["huntersgates:"+name];fallback=load_recipe("huntersgates:"+name)
            self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
            self.assertCountEqual(route["raw_inputs"],ingredients)
            self.assertEqual(expand_route(route,stages),(640,640))
            if fallback["type"]=="minecraft:crafting_shaped":
                legacy=[fallback["key"][c]["item"] for line in fallback["pattern"] for c in line if c!=" "]
            else: legacy=[i["item"] for i in fallback["ingredients"]]
            self.assertCountEqual(legacy,ingredients)
            self.assertEqual(load_recipe(route["recipe"])["result"],fallback["result"])
        ring=routes["huntersgates:regeneration_ring"]
        self.assertCountEqual(ring["raw_inputs"],["huntersgates:aetherium_ingot"]*2+["huntersgates:resonance_crystal","sololeveling:mana_crystal_a"])
        self.assertEqual(expand_route(ring,stages),(960,960))
        fallback=load_recipe(ring["output"])
        self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
        self.assertCountEqual([fallback["key"][c]["item"] for line in fallback["pattern"] for c in line if c!=" "],ring["raw_inputs"])
        self.assertEqual(load_recipe(ring["recipe"])["result"],fallback["result"])
        cloak=routes["huntersgates:phantom_cloak"]
        self.assertCountEqual(cloak["raw_inputs"],["huntersgates:abyssium_ingot"]*2+["huntersgates:resonance_crystal","sololeveling:mana_crystal_a"])
        self.assertEqual(expand_route(cloak,stages),(960,960))
        fallback=load_recipe(cloak["output"])
        self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
        self.assertCountEqual([fallback["key"][c]["item"] for line in fallback["pattern"] for c in line if c!=" "],cloak["raw_inputs"])
        self.assertEqual(load_recipe(cloak["recipe"])["result"],fallback["result"])
        heart=routes["huntersgates:mana_heart"]
        self.assertCountEqual(heart["raw_inputs"],["huntersgates:aetherium_ingot"]*2+
            ["huntersgates:abyssium_ingot"]*2+["sololeveling:mana_crystal_s"])
        self.assertEqual(expand_route(heart,stages),(1280,1280))
        self.assertEqual(heart["stages"],["huntersgates:forgeworks/mana_crystal_ss","huntersgates:forgeworks/mana_heart"])
        fallback=load_recipe(heart["output"])
        self.assertCountEqual([item["item"] for item in fallback["ingredients"]],
            ["huntersgates:aetherium_ingot"]*2+["huntersgates:mana_crystal_ss"])
        self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
        self.assertEqual(load_recipe(heart["recipe"])["result"],fallback["result"])
        self.assertFalse((DATA/"recipe/divine_alloy.json").exists())
        self.assertFalse(catalog["gate_rewards_enabled"])
        self.assertTrue(catalog["unique_ownership_enabled"])
        self.assertEqual(catalog["unique_contract"]["items"],["huntersgates:eternal_aegis"])
