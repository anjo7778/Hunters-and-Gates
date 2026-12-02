import unittest
from collections import Counter
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class NativeTwoSlotTests(unittest.TestCase):
    def test_all_native_recipes_fit_two_stacks_and_preserve_costs(self):
        catalog,contract=load_contract()
        self.assertEqual(contract["physical_input_slots"],2)
        self.assertTrue(contract["pattern_is_separate"])
        stages={r["recipe"]:r for r in contract["recipes"]}
        self.assertEqual(len(stages),285)
        self.assertEqual(len(contract["routes"]),136)
        self.assertEqual({r["recipe"] for r in contract["recipes"]},
            {"huntersgates:"+str(p.relative_to(DATA/"recipe")).replace("\\","/").removesuffix(".json")
             for p in (DATA/"recipe/forgeworks").rglob("*.json")})
        outputs=set()
        for stage in stages.values():
            recipe=load_recipe(stage["recipe"])
            self.assertLessEqual(len(set(stage["inputs"])),2)
            self.assertTrue(1<=len(stage["inputs"])<=8)
            self.assertEqual(recipe["ingredients"],[{"item":i} for i in stage["inputs"]])
            self.assertEqual(recipe["type"],"slrforge:"+("shaping" if stage["pattern"] else "assembly"))
            self.assertEqual(recipe.get("pattern"),{"item":stage["pattern"]} if stage["pattern"] else None)
            self.assertEqual((recipe["tier"],recipe["mana"],recipe["time"]),(stage["tier"],stage["mana"],stage["time_ticks"]))
            self.assertEqual(recipe["result"],{"id":stage["output"],"count":1})
            self.assertIn({"type":"neoforge:mod_loaded","modid":"slrforge"},recipe["neoforge:conditions"])
            self.assertNotIn(stage["output"],outputs);outputs.add(stage["output"])
        for route in contract["routes"]:
            self.assertEqual(expand_route(route,stages),(route["mana"],route["time_ticks"]))
        self.assertFalse(catalog["gate_rewards_enabled"])

    def test_native_input_multisets_are_unambiguous(self):
        _,contract=load_contract()
        stages=contract["recipes"]
        for a in stages:
            for b in stages:
                if a["recipe"]==b["recipe"] or a["pattern"]!=b["pattern"]:
                    continue
                self.assertTrue(Counter(a["inputs"])-Counter(b["inputs"]),
                    f"Native subset recipe {a['recipe']} competes with {b['recipe']}")
        routes={r["output"]:r for r in contract["routes"]}
        for name,count,time in (("sword",2,100),("dagger",1,70)):
            route=routes["huntersgates:argentite_"+name]
            self.assertCountEqual(route["raw_inputs"],["huntersgates:argentite_ingot"]*count+["slrforge:handle_d"])
            self.assertEqual(len(route["stages"]),2)
            self.assertEqual(route["mana"],time)
            self.assertEqual(route["time_ticks"],time)
            self.assertEqual(load_recipe(route["stages"][0])["pattern"],{"item":"slrforge:"+name+"_blade_pattern"})

