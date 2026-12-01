import json
from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"
ASSETS=ROOT/"addon/src/main/resources/assets/huntersgates"

class ForgeworksArmorTests(unittest.TestCase):
    def test_all_four_armor_sets_preserve_materials_in_exclusive_two_stage_routes(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        gear=[i for i in catalog["items"] if i["kind"]=="armor"]
        self.assertEqual(len(gear),16)
        mod={"type":"neoforge:mod_loaded","modid":"slrforge"}
        blanks=set()
        for item in gear:
            name=item["id"].split(":")[1]
            m=item["manufacturing"]
            old=json.loads((DATA/"recipe"/(name+".json")).read_text())
            assembly=json.loads((DATA/"recipe/forgeworks"/(name+".json")).read_text())
            blank=m["blank"].split(":")[1]
            shaping=json.loads((DATA/"recipe/forgeworks/shaping"/(blank+".json")).read_text())
            blanks.add(blank)
            self.assertEqual(old["neoforge:conditions"],[{"type":"neoforge:not","value":mod}])
            for recipe,typ,native in ((assembly,"assembly",m["lining"]),(shaping,"shaping",m["pattern"])):
                self.assertEqual(recipe["neoforge:conditions"],[mod,{"type":"neoforge:item_exists","item":native}])
                self.assertEqual(recipe["type"],"slrforge:"+typ)
                self.assertEqual((recipe["tier"],recipe["mana"],recipe["time"]),(m["tier"],m["mana_per_stage"],m["time_ticks_per_stage"]))
            self.assertEqual(sum(row.count("M") for row in old["pattern"]),m["metal_count"])
            self.assertEqual(old["key"]["M"]["item"],m["metal"])
            self.assertEqual(old["key"]["C"]["item"],m["catalyst"])
            self.assertEqual(shaping["ingredients"],[{"item":m["metal"]}]*m["metal_count"])
            self.assertLessEqual(m["metal_count"],8)
            self.assertEqual(shaping["pattern"],{"item":m["pattern"]})
            self.assertEqual(shaping["result"],{"id":m["blank"],"count":1})
            self.assertEqual(assembly["ingredients"],[{"item":m["blank"]},{"item":m["catalyst"]},{"item":m["lining"]}])
            self.assertEqual(assembly["result"],old["result"])
            self.assertTrue((ASSETS/"models/item"/(blank+".json")).is_file())
        self.assertEqual(len(blanks),12)
        self.assertEqual(len(list((DATA/"recipe/forgeworks/shaping").glob("*_blank.json"))),12)
