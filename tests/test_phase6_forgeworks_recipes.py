import json
from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"

class ForgeworksRecipePilotTests(unittest.TestCase):
    def test_exclusive_native_and_fallback_routes(self):
        condition={"type":"neoforge:mod_loaded","modid":"slrforge"}
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        by_id={row["id"]:row for row in catalog["items"]}
        for id,count,mana,time in (("argentite_sword",2,20,100),("argentite_dagger",1,12,70)):
            fallback=json.loads((DATA/"recipe"/(id+".json")).read_text())
            native=json.loads((DATA/"recipe/forgeworks"/(id+".json")).read_text())
            self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":condition}])
            self.assertEqual(native["neoforge:conditions"][0],condition)
            self.assertIn({"type":"neoforge:item_exists","item":"slrforge:handle_d"},native["neoforge:conditions"])
            self.assertEqual(native["type"],"slrforge:assembly")
            self.assertEqual(native["ingredients"],[{"item":"huntersgates:argentite_ingot"}]*count+[{"item":"slrforge:handle_d"}])
            self.assertEqual((native["tier"],native["mana"],native["time"]),(2,mana,time))
            self.assertEqual(native["result"],fallback["result"])
            self.assertEqual(native["result"],{"id":"huntersgates:"+id,"count":1})
            self.assertEqual(by_id["huntersgates:"+id]["manufacturing"]["preferred"],"huntersgates:forgeworks/"+id)
        self.assertFalse(catalog["worldgen_enabled"])
        self.assertFalse(catalog["gate_rewards_enabled"])
