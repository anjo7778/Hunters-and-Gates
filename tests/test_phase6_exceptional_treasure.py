import json
import unittest
from phase6_manufacturing_contract import DATA,load_contract

class ExceptionalTreasureTests(unittest.TestCase):
    def test_discovery_only_items_and_saved_rare_table(self):
        catalog,manufacturing=load_contract()
        spec=catalog["exceptional_treasure_contract"]
        runes=catalog["exceptional_runestone_contract"]
        self.assertEqual((spec["gear_count"],spec["runestone_count"]),(10,15))
        self.assertEqual((runes["count"],runes["skill_count"],runes["equipment_count"]),(15,10,5))
        self.assertEqual(spec["roll_basis"],10000)
        self.assertEqual(spec["maximum_items_per_instance"],1)
        self.assertTrue(spec["empty_outcome_persisted"])
        self.assertFalse(spec["live_discovery_verified"])
        self.assertFalse(spec["npc_discovery_enabled"])
        rows=spec["items"]
        self.assertEqual(len(rows),27)
        self.assertEqual(len({r["id"] for r in rows}),27)
        self.assertEqual(sum(r["weight"] for r in rows),980)
        for row in rows:
            self.assertIn(row["grade"],("OMEGA","GOD"))
        ids={r["id"] for r in rows}
        self.assertEqual({r["id"] for r in runes["items"]},{r["id"] for r in rows if r["kind"] in ("skill_runestone","equipment_runestone")})
        self.assertEqual(set(catalog["exceptional_gear_contract"]["items"]),{r["id"] for r in rows if r["kind"]=="gear"})
        self.assertEqual(spec["artifact_count"],2)
        self.assertEqual({r["id"] for r in rows if r["kind"]=="artifact"},{"huntersgates:monarchs_crown","huntersgates:nullstone_relic"})
        self.assertFalse(ids.intersection(r["output"] for r in manufacturing["routes"]))
        for file in (DATA/"recipe").rglob("*.json"):
            result=json.loads(file.read_text()).get("result")
            if isinstance(result,dict):result=result.get("id",result.get("item"))
            self.assertNotIn(result,ids,str(file))
