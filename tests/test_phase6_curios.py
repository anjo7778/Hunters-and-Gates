import json
from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[1]/"addon/src/main/resources/data"

class CuriosContractTests(unittest.TestCase):
    def read(self,path):
        return json.loads((ROOT/path).read_text())
    def test_merge_safe_slots_and_exact_artifact_tags(self):
        entity=self.read("huntersgates/curios/entities/player_artifacts.json")
        self.assertEqual(entity,{"replace":False,"entities":["minecraft:player"],"slots":["ring","necklace"]})
        for name,size,item in (("ring",2,"regeneration_ring"),("necklace",1,"guardian_pendant")):
            self.assertEqual(self.read("huntersgates/curios/slots/"+name+".json"),{"replace":False,"size":size,"operation":"SET"})
            self.assertEqual(self.read("curios/tags/item/"+name+".json"),{"replace":False,"values":["huntersgates:"+item]})
        catalog=self.read("huntersgates/equipment/catalog.json")
        entries={item["id"]:item for item in catalog["items"]}
        self.assertEqual(catalog["curios_contract"]["slots"],{"ring":2,"necklace":1})
        self.assertTrue(catalog["curios_contract"]["hand_fallback"])
        for item,slot in (("guardian_pendant","necklace"),("regeneration_ring","ring")):
            entry=entries["huntersgates:"+item]
            self.assertEqual(entry["curios_slot"],slot)
            self.assertTrue(entry["effects"][0]["persistent_player_cooldown"])
