import unittest
from collections import Counter
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class CatalogArtifactTests(unittest.TestCase):
    def test_all_52_reviewed_accessories_have_real_effects_and_exact_routes(self):
        cat,manufacturing=load_contract()
        contract=cat["catalog_artifact_contract"]
        rows=contract["items"]
        self.assertEqual((contract["count"],contract["distinct_effect_families"]),(52,26))
        self.assertEqual(len(rows),52)
        self.assertEqual(len({r["id"] for r in rows}),52)
        self.assertTrue(contract["shared_family_cooldowns"])
        self.assertFalse(contract["npc_activation_enabled"])
        self.assertEqual(set(Counter(r["family"] for r in rows).values()),{2})
        stages={s["recipe"]:s for s in manufacturing["recipes"]}
        routes={r["output"]:r for r in manufacturing["routes"]}
        entries={i["id"]:i for i in cat["items"]}
        for row in rows:
            self.assertIn(row["slot"],("ring","necklace","back"))
            self.assertIn(row["grade"],("C","B","A","S","SS","SSS","EX","X"))
            self.assertGreater(row["charges"],0)
            self.assertLessEqual(row["cooldown"],3600)
            self.assertGreater(row["cooldown"],row["ticks"])
            entry=entries[row["id"]];effect=entry["effects"][0]
            self.assertEqual(effect["type"],"catalog_"+row["mode"].lower())
            self.assertEqual(effect["amount"],row["amount"])
            self.assertEqual(effect["charges"],row["charges"])
            self.assertEqual(effect["cooldown_ticks"],row["cooldown"])
            self.assertEqual(entry["curios_slot"],row["slot"])
            route=routes[row["id"]]
            direct=[row["metal"],row["metal"],row["crystal"],row["catalyst"]]
            fallback=load_recipe(row["id"])
            self.assertCountEqual(fallback["ingredients"],[{"item":v} for v in direct])
            self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":{"type":"neoforge:mod_loaded","modid":"slrforge"}}])
            self.assertEqual(stages[route["stages"][-2]]["inputs"],[row["crystal"],row["catalyst"]])
            self.assertEqual(stages[route["stages"][-1]]["inputs"],[row["metal"],row["metal"],row["focus"]])
            self.assertEqual(expand_route(route,stages),(route["mana"],route["time_ticks"]))
            self.assertEqual(load_recipe(route["recipe"])["result"],fallback["result"])
