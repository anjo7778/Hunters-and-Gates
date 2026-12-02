import json
from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[1]
RES=ROOT/"addon/src/main/resources"
DATA=RES/"data/huntersgates"
ASSETS=RES/"assets/huntersgates"

class HighMetalTests(unittest.TestCase):
    def test_high_grade_prototypes_preserve_native_currency_and_gate_boundary(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        metals={m["id"]:m for m in catalog["materials"]}
        gear={i["id"]:i for i in catalog["items"]}
        for metal,weapon,grade in (("aetherium","aetherium_blade","S"),
                                   ("abyssium","abyssium_reaver","SS"),
                                   ("astralite","astralite_edge","SSS")):
            self.assertEqual(metals[metal]["acquisition"],"native_ranked_gallery_generation_verified" if metal=="aetherium" else "creative_or_command_only")
            self.assertEqual(metals[metal]["required_tool"],"diamond")
            recipe=json.loads((DATA/"recipe"/(weapon+".json")).read_text())
            self.assertEqual(recipe["key"]["N"]["item"],"sololeveling:mana_crystal_s" if grade=="S" else "huntersgates:mana_crystal_"+grade.lower())
            self.assertEqual(recipe["key"]["M"]["item"],"huntersgates:"+metal+"_ingot")
            self.assertEqual(recipe["result"],{"id":"huntersgates:"+weapon,"count":1})
            item=gear["huntersgates:"+weapon]
            self.assertEqual(item["grade"],grade)
            self.assertEqual(item["effects"],[])
            model=json.loads((ASSETS/"models/item"/(weapon+".json")).read_text())
            self.assertEqual(model["parent"],"huntersgates:item/"+item["model_reuse"])
            self.assertEqual(model["textures"]["palette"],"huntersgates:item/phase6/"+metal+"_palette")
            self.assertTrue((ASSETS/"textures/item/phase6"/(metal+"_palette.png")).is_file())
        self.assertFalse(catalog["worldgen_enabled"])
        self.assertFalse(catalog["gate_rewards_enabled"])
        self.assertFalse(catalog["rank_enforcement_enabled"])
