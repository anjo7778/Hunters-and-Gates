import json
from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[1]
RES=ROOT/"addon/src/main/resources"
DATA=RES/"data/huntersgates"
ASSETS=RES/"assets/huntersgates"

class SpecialtyGearTests(unittest.TestCase):
    def test_specialty_sets_and_endgame_acquisition(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        items={i["id"]:i for i in catalog["items"]}
        metals={m["id"]:m for m in catalog["materials"]}
        for family,metal,defense,durability in (("adamantite_guardian","adamantite",20,2090),
                                                  ("orichalcum_arcanist","orichalcum",13,1650)):
            pieces=[]
            for slot in ("helmet","chestplate","leggings","boots"):
                id=family+"_"+slot
                entry=items["huntersgates:"+id];pieces.append(entry)
                recipe=json.loads((DATA/"recipe"/(id+".json")).read_text())
                self.assertEqual(recipe["key"]["M"]["item"],entry["repair"])
                self.assertEqual(entry["repair"],"huntersgates:"+metal+"_ingot")
                self.assertEqual(entry["effects"],[])
            self.assertEqual(sum(p["defense"] for p in pieces),defense)
            self.assertEqual(sum(p["durability"] for p in pieces),durability)
            for layer in (1,2):
                self.assertTrue((ASSETS/"textures/models/armor"/f"{family}_layer_{layer}.png").is_file())
        for metal in ("voidsteel","primordium","divine_alloy"):
            self.assertEqual(metals[metal]["status"],"prototype_registered")
            self.assertEqual(metals[metal]["acquisition"],"creative_or_command_only")
        self.assertFalse((DATA/"recipe/divine_alloy.json").exists())
        self.assertFalse(catalog["worldgen_enabled"])
        self.assertFalse(catalog["gate_rewards_enabled"])
        self.assertTrue(catalog["unique_ownership_enabled"])
        self.assertEqual(catalog["unique_contract"]["items"],["huntersgates:eternal_aegis"])
    def test_pendant_cost_and_declared_effect(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        effect=next(i for i in catalog["items"] if i["id"]=="huntersgates:guardian_pendant")["effects"][0]
        self.assertEqual((effect["absorption_points"],effect["duration_ticks"],effect["cooldown_ticks"],effect["charges"]),(4,200,900,8))
        self.assertTrue(effect["reject_existing_absorption"])
        recipe=json.loads((DATA/"recipe/guardian_pendant.json").read_text())
        self.assertEqual(recipe["key"]["N"]["item"],"sololeveling:mana_crystal_a")
        self.assertEqual(recipe["result"],{"id":"huntersgates:guardian_pendant","count":1})
