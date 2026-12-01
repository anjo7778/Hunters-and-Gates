import json
from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"

class ForgeworksRecipePilotTests(unittest.TestCase):
    def test_exclusive_native_and_fallback_routes(self):
        condition={"type":"neoforge:mod_loaded","modid":"slrforge"}
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        weapons=[row for row in catalog["items"] if row["kind"]=="weapon"]
        self.assertEqual(len(weapons),8)
        for row in weapons:
            id=row["id"].split(":")[1]
            m=row["manufacturing"]
            fallback=json.loads((DATA/"recipe"/(id+".json")).read_text())
            native=json.loads((DATA/"recipe/forgeworks"/(id+".json")).read_text())
            self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":condition}])
            self.assertEqual(native["neoforge:conditions"],[condition,{"type":"neoforge:item_exists","item":m["native_handle"]}])
            self.assertEqual(native["type"],"slrforge:assembly")
            ingredients=[{"item":m["metal"]}]*m["metal_count"]+[{"item":c} for c in m["catalysts"]]+[{"item":m["native_handle"]}]
            self.assertEqual(native["ingredients"],ingredients)
            self.assertLessEqual(len(ingredients),5)
            self.assertEqual((native["tier"],native["mana"],native["time"]),(m["tier"],m["mana"],m["time_ticks"]))
            self.assertTrue(2<=m["tier"]<=6)
            self.assertEqual(native["result"],fallback["result"])
            self.assertEqual(native["result"],{"id":"huntersgates:"+id,"count":1})
            self.assertEqual(m["preferred"],"huntersgates:forgeworks/"+id)
            old=[fallback["key"][c]["item"] for pattern in fallback["pattern"] for c in pattern if c!=" "]
            self.assertCountEqual(old,[m["metal"]]*m["metal_count"]+m["catalysts"]+["minecraft:stick"])
        self.assertFalse(catalog["worldgen_enabled"])
        self.assertFalse(catalog["gate_rewards_enabled"])
