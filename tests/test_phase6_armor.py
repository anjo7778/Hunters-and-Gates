import hashlib
import json
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "addon/src/main/resources"
ASSETS = RES / "assets/huntersgates"
DATA = RES / "data/huntersgates"

class Phase6ArmorTests(unittest.TestCase):
    def test_wearable_layers_recipes_and_license(self):
        notice=(ROOT/"asset-library/licenses/Cleannrooster-MIT.txt").read_bytes()
        self.assertEqual(hashlib.sha256(notice).hexdigest(),"9fd79dfe42f7eb23259081c0b8366b91a24b1d505c3690c878a72634f08af732")
        self.assertEqual(notice,(RES/"META-INF/licenses/Cleannrooster-MIT.txt").read_bytes())
        catalog=json.loads((DATA/"equipment/catalog.json").read_text())
        entries={e["id"]:e for e in catalog["items"]}
        manifest=json.loads((ROOT/"asset-library/phase6-art.json").read_text())
        donor=[x for x in manifest["assets"] if x["source"]=="Cleannrooster Assets" and x["id"].startswith(("phase6/armor/runefrost_","phase6/armor/runeblaze_"))]
        self.assertEqual(len(donor),12)
        self.assertTrue(all(x["sha256"]==x["original_sha256"] for x in donor))
        for family,crystal in (("runefrost","frost_crystal"),("runeblaze","flame_crystal")):
            for layer in (1,2):
                self.assertTrue((ASSETS/"textures/models/armor"/f"{family}_layer_{layer}.png").is_file())
            pieces=[]
            for slot in ("helmet","chestplate","leggings","boots"):
                name=family+"_"+slot
                recipe=json.loads((DATA/"recipe"/(name+".json")).read_text())
                self.assertEqual(recipe["key"]["M"]["item"],"huntersgates:mithril_ingot")
                self.assertEqual(recipe["key"]["C"]["item"],"huntersgates:"+crystal)
                self.assertEqual(sum(row.count("C") for row in recipe["pattern"]),1)
                self.assertEqual(recipe["result"],{"id":"huntersgates:"+name,"count":1})
                item=entries["huntersgates:"+name]
                self.assertEqual(item["effects"],[{"type":"native_elemental_health_damage_reduction",
                    "element":"freeze" if family=="runefrost" else "fire", "per_piece":0.075,
                    "max_matching_pieces":4, "tournament_enabled":False}])
                self.assertEqual(item["set"],family)
                pieces.append(item)
            self.assertEqual(sum(x["defense"] for x in pieces),15)
