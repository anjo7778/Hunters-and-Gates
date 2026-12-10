import json
from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[1]/"addon/src/main/resources/data"

class CuriosContractTests(unittest.TestCase):
    def read(self,path):
        return json.loads((ROOT/path).read_text())
    def test_merge_safe_slots_and_exact_artifact_tags(self):
        entity=self.read("huntersgates/curios/entities/player_artifacts.json")
        self.assertEqual(entity,{"replace":False,"entities":["minecraft:player"],"slots":["ring","necklace","back"]})
        catalog=self.read("huntersgates/equipment/catalog.json")
        for name,size,item in (("ring",2,"regeneration_ring"),("necklace",1,"guardian_pendant"),("back",1,"phantom_cloak")):
            self.assertEqual(self.read("huntersgates/curios/slots/"+name+".json"),{"replace":False,"size":size,"operation":"SET"})
            values=["huntersgates:"+item]+(["huntersgates:eternal_aegis","huntersgates:mana_heart"] if name=="necklace" else [])
            values.extend(row["id"] for row in catalog["catalog_artifact_contract"]["items"] if row["slot"]==name)
            self.assertEqual(self.read("curios/tags/item/"+name+".json"),{"replace":False,"values":values})
        entries={item["id"]:item for item in catalog["items"]}
        self.assertEqual(catalog["curios_contract"]["slots"],{"ring":2,"necklace":1,"back":1})
        self.assertTrue(catalog["curios_contract"]["hand_fallback"])
        for item,slot in (("guardian_pendant","necklace"),("regeneration_ring","ring"),("phantom_cloak","back"),("mana_heart","necklace")):
            entry=entries["huntersgates:"+item]
            self.assertEqual(entry["curios_slot"],slot)
            self.assertTrue(entry["effects"][0]["persistent_player_cooldown"])

    def test_official_curios_binary_is_locked_for_verification_and_activation(self):
        root=Path(__file__).resolve().parents[1]
        lock=json.loads((root/"pack.lock.json").read_text())
        manifest=json.loads((root/"manifest.json").read_text())
        self.assertEqual(lock["minecraft"],"1.21.1")
        self.assertEqual(lock["neoforge"],"21.1.259")
        development=json.loads((root/"addon/dependencies.lock.json").read_text())
        mods=[m for m in development["mods"] if m.get("projectID")==309927]
        self.assertEqual(len(mods),1)
        self.assertEqual(mods[0],{"name":"Curios API","projectID":309927,"fileID":6529130,"filename":"curios-neoforge-9.5.1+1.21.1.jar","url":"https://edge.forgecdn.net/files/6529/130/curios-neoforge-9.5.1%2B1.21.1.jar","sha256":"a45df2125c26219974aba7507ffc9afe7b83acc941a386af3faacb1cc0056fde","size":410690,"side":"both","source":"https://www.curseforge.com/minecraft/mc-mods/curios/files/6529130"})
        active=[m for m in lock["mods"] if m.get("projectID")==309927]
        source_version=next(line.split("=",1)[1] for line in
            (root/"addon/gradle.properties").read_text().splitlines()
            if line.startswith("mod_version="))
        # The source PR preserves the currently published pack. Once this Phase 6
        # addon is activated, the exact verified Curios pin is required with it.
        if any(item["version"]==source_version for item in lock.get("first_party",[])):
            self.assertEqual(active,mods)
        elif active:
            self.assertEqual(active,mods)
        self.assertEqual([m for m in manifest["files"] if m.get("projectID")==309927],
            [{"projectID":309927,"fileID":6529130,"required":True}] if active else [])
