import json
from pathlib import Path
import unittest
from phase6_manufacturing_contract import DATA,load_contract,load_recipe,expand_route

class UniqueAegisTests(unittest.TestCase):
    def test_only_precursor_has_repeatable_native_manufacturing(self):
        catalog,contract=load_contract()
        items={i["id"]:i for i in catalog["items"]}
        definition=catalog["unique_contract"]
        self.assertTrue(catalog["unique_ownership_enabled"])
        self.assertEqual(definition["max_per_world"],1)
        self.assertEqual(definition["items"],["huntersgates:eternal_aegis"])
        self.assertFalse(definition["ordinary_auction_enabled"])
        self.assertFalse(definition["npc_transfer_enabled"])
        self.assertFalse(definition["loss_allows_reissue"])
        self.assertEqual([i["id"] for i in catalog["items"] if i.get("unique")],definition["items"])
        item=items[definition["items"][0]]
        self.assertEqual((item["grade"],item["rarity"],item["curios_slot"]),("OMEGA","UNIQUE","necklace"))
        effect=item["effects"][0]
        self.assertEqual((effect["absorption_points"],effect["duration_ticks"],effect["cooldown_ticks"]),(8,200,3600))
        self.assertTrue(effect["persistent_world_cooldown"])
        routes={r["output"]:r for r in contract["routes"]}
        stages={s["recipe"]:s for s in contract["recipes"]}
        self.assertNotIn(item["id"],routes)
        self.assertFalse((DATA/"recipe/eternal_aegis.json").exists())
        self.assertFalse((DATA/"recipe/forgeworks/eternal_aegis.json").exists())
        route=routes[definition["precursor"]]
        self.assertCountEqual(route["raw_inputs"],["huntersgates:primordium_ingot"]*2+["huntersgates:resonance_crystal","sololeveling:mana_crystal_a"])
        self.assertEqual(expand_route(route,stages),(960,960))
        self.assertEqual(load_recipe(route["recipe"])["result"],{"id":definition["precursor"],"count":1})

    def test_authentic_core_is_discovery_only(self):
        catalog,_=load_contract()
        definition=catalog["unique_contract"]
        self.assertEqual(definition["discovery_core"],"huntersgates:aegis_core")
        source=definition["discovery_source"]
        self.assertEqual((source["dungeon"],source["room"],source["native_threat"]),
            ("slrdungeons:the_absolute_being","slrdungeons:the_absolute_being_lair",9))
        self.assertTrue(source["one_core_per_world"])
        self.assertTrue(source["original_finder_bound"])
        self.assertFalse(source["live_discovery_verified"])
        for path in (DATA/"recipe").rglob("*.json"):
            recipe=json.loads(path.read_text())
            output=recipe.get("result")
            if isinstance(output,dict):output=output.get("id",output.get("item"))
            self.assertNotIn(output,(definition["discovery_core"],"huntersgates:eternal_aegis"))
        core=next(i for i in catalog["items"] if i["id"]==definition["discovery_core"])
        self.assertEqual((core["grade"],core["rarity"]),("OMEGA","UNIQUE"))
        self.assertFalse(core["ordinary_trade_enabled"])
