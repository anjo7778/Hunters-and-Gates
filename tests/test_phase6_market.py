import json
import re
from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"addon/src/main/resources/data/huntersgates"
JAVA=ROOT/"addon/src/main/java/com/huntersandgates/equipment"

class Phase6MarketContractTests(unittest.TestCase):
    def test_exact_reviewed_price_profiles_match_registered_catalogue(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        text=(JAVA/"EquipmentMarketValue.java").read_text()
        rows=re.findall(r'Map\.entry\("([^"]+)",new Profile\(Grade\.([A-Z]+),Rarity\.([A-Z]+),Kind\.([A-Z]+)\)\)',text)
        expected=[]
        for metal in catalog["materials"]:
            if not all(k in metal for k in ("ore","raw","refined")):continue
            grade=metal["grades"][0]
            rarity="COMMON" if grade in ("E","D","C","B","A") else "RARE" if grade in ("S","SS","SSS") else "EPIC"
            expected.extend((metal[key],grade,rarity,kind) for key,kind in (("ore","ORE"),("raw","RAW"),("refined","INGOT")))
        expected.extend((item["id"],item["grade"],item["rarity"],"COMPONENT")
                        for item in catalog["items"] if item["kind"]=="component")
        expected.extend((rune["id"],rune["grade"],rune["rarity"],"RUNESTONE")
                        for rune in catalog["runestone_contract"]["items"])
        expected.extend((rune["id"],rune["grade"],rune["rarity"],"RUNESTONE")
                        for rune in catalog["skill_runestone_contract"]["items"])
        expected.extend((rune["id"],rune["grade"],rune["rarity"],"RUNESTONE")
                        for rune in catalog["exceptional_runestone_contract"]["items"])
        self.assertCountEqual(rows,expected)
        self.assertEqual(len(rows),len({row[0] for row in rows}))
        self.assertEqual(len(rows)+sum(i["kind"] in ("weapon","armor","artifact") for i in catalog["items"]),424)
        market=catalog["market_contract"]
        self.assertEqual(market["currency"],"native_hunter_society_gold")
        self.assertTrue(market["native_crystal_pricing_unchanged"])
        self.assertEqual(market["upper_grade_multipliers"],{"SS":3,"SSS":8,"EX":20,"X":50,"OMEGA":150,"GOD":500})
        self.assertEqual(market["maximum_gold"],10**12)
        self.assertFalse(market["unique_ordinary_auction_enabled"])
        self.assertFalse(market["regional_stock_pricing_enabled"])
        self.assertFalse(market["era_discovery_pricing_enabled"])
        self.assertFalse(market["native_direct_shop_override_enabled"])

    def test_no_authored_ordinary_recipe_manufactures_finished_omega_or_god_equipment(self):
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        policy=catalog["acquisition_policy"]
        self.assertEqual(policy["highest_craftable_finished_equipment_grade"],"X")
        self.assertEqual(policy["discovery_only_finished_equipment_grades"],["OMEGA","GOD"])
        exceptional={item["id"] for item in catalog["items"] if item["kind"] in ("weapon","armor","artifact")
                     and (item["grade"] in ("OMEGA","GOD") or item.get("unique"))}
        exceptional.add("huntersgates:aegis_core")
        exceptional.update(r["id"] for r in catalog["exceptional_runestone_contract"]["items"])
        for recipe in (DATA/"recipe").rglob("*.json"):
            body=json.loads(recipe.read_text())
            result=body.get("result")
            if isinstance(result,dict):
                self.assertNotIn(result.get("id",result.get("item")),exceptional,str(recipe))
            elif isinstance(result,str):
                self.assertNotIn(result,exceptional,str(recipe))
        frame=next(i for i in catalog["items"] if i["id"]=="huntersgates:aegis_frame")
        self.assertEqual(frame["grade"],"X")
        self.assertIn("huntersgates:eternal_aegis",exceptional)
        self.assertTrue(policy["eternal_aegis_discovery_core_enforced"])
        self.assertFalse(catalog["unique_contract"]["discovery_source"]["live_discovery_verified"])
        self.assertFalse(policy["unique_npc_auction_and_inheritance_enabled"])
        self.assertFalse(policy["era_availability_enabled"])
