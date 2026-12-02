import json
from pathlib import Path
import re
import unittest

ROOT=Path(__file__).resolve().parents[1]
CATALOG=ROOT/"addon/src/main/resources/data/huntersgates/equipment/catalog.json"
PROFILES=ROOT/"addon/src/main/java/com/huntersandgates/equipment/GearProfiles.java"

class ReinforcementContractTests(unittest.TestCase):
    def test_explicit_runtime_profiles_match_catalogue_without_rank_reinterpretation(self):
        catalog=json.loads(CATALOG.read_text())
        actual=re.findall(r'new Profile\("([^"]+)","([^"]+)","([^"]+)","([^"]+)",(?:"([^"]+)"|null)\)',PROFILES.read_text())
        expected=[(r["id"],r["kind"],r["grade"],r["rarity"],(r.get("repair") or r.get("manufacturing",{}).get("metal") or "") if r["kind"]!="artifact" else "")
                  for r in catalog["items"] if r["kind"] in ("weapon","armor","artifact")]
        self.assertEqual(len(actual),125)
        self.assertCountEqual(actual,expected)
        self.assertFalse(catalog["rank_enforcement_enabled"])
        self.assertTrue(catalog["unique_ownership_enabled"])
        self.assertEqual(catalog["unique_contract"]["items"],["huntersgates:eternal_aegis"])
        c=catalog["reinforcement_contract"]
        self.assertEqual(c["max_level"],3)
        self.assertEqual(c["crystals_per_step"],[1,2,3])
        self.assertEqual(c["base_xp_levels_per_step"],[6,12,18])
        self.assertEqual(c["reagent"],"huntersgates:resonance_crystal")
        self.assertEqual(c["eligible_kinds"],["weapon","armor"])
        self.assertFalse(c["changes_durability"])

    def test_separate_evolution_contract_preserves_reinforcement_and_rank(self):
        c=json.loads(CATALOG.read_text())["evolution_contract"]
        self.assertEqual(c["required_reinforcement"],3)
        self.assertEqual(c["eligible_kinds"],["weapon","armor"])
        self.assertEqual(c["stages"],["DORMANT","AWAKENED","RESONANT","ASCENDED","TRANSCENDENT"])
        self.assertEqual(c["reagent"],"huntersgates:corrupted_crystal")
        self.assertEqual(c["crystals_per_step"],[2,4,6,8])
        self.assertEqual(c["base_xp_levels_per_step"],[12,18,24,30])
        self.assertEqual(c["weapon_bonus_per_stage"],0.5)
        self.assertEqual(c["armor_toughness_per_stage"],0.25)
        for flag in ("changes_durability","changes_hunter_rank","changes_equipment_grade","tournament_enabled"):
            self.assertFalse(c[flag])
