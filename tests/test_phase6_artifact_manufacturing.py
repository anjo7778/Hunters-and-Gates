import json
from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"

class ArtifactManufacturingTests(unittest.TestCase):
    def test_artifact_and_trophy_crystal_use_exclusive_native_assembly(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        gear={row["id"]:row for row in catalog["items"]}
        expected={
            "guardian_pendant":["huntersgates:orichalcum_ingot"]*3+["huntersgates:resonance_crystal","sololeveling:mana_crystal_a"],
            "corrupted_crystal":["huntersgates:young_dragon_scale","huntersgates:orichalcum_ingot",
                                 "huntersgates:resonance_crystal","sololeveling:mana_crystal_a"],
        }
        forge={"type":"neoforge:mod_loaded","modid":"slrforge"}
        for name,ingredients in expected.items():
            fallback=json.loads((DATA/"recipe"/(name+".json")).read_text())
            native=json.loads((DATA/"recipe/forgeworks"/(name+".json")).read_text())
            self.assertEqual(fallback["neoforge:conditions"],[{"type":"neoforge:not","value":forge}])
            self.assertEqual(native["neoforge:conditions"],[forge])
            self.assertEqual(native["type"],"slrforge:assembly")
            self.assertEqual((native["tier"],native["mana"],native["time"]),(5,640,640))
            self.assertEqual(native["result"],fallback["result"])
            self.assertEqual(native["result"],{"id":"huntersgates:"+name,"count":1})
            self.assertCountEqual([i["item"] for i in native["ingredients"]],ingredients)
            if fallback["type"]=="minecraft:crafting_shaped":
                legacy=[fallback["key"][c]["item"] for line in fallback["pattern"] for c in line if c!=" "]
            else:
                legacy=[i["item"] for i in fallback["ingredients"]]
            self.assertCountEqual(legacy,ingredients)
            self.assertEqual(gear["huntersgates:"+name]["manufacturing"]["station"],"slrforge:mana_anvil")
            self.assertCountEqual(gear["huntersgates:"+name]["manufacturing"]["ingredients"],ingredients)
        self.assertFalse((DATA/"recipe/divine_alloy.json").exists())
        self.assertFalse(catalog["gate_rewards_enabled"])
        self.assertFalse(catalog["unique_ownership_enabled"])
