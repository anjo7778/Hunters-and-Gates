import hashlib
import importlib.util
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("voxel", ROOT/"tools/convert_phase6_voxel_weapons.py")
voxel=importlib.util.module_from_spec(spec)
spec.loader.exec_module(voxel)

class Phase6ArtTests(unittest.TestCase):
    def test_actual_imports_and_resource_models(self):
        manifest=json.loads((ROOT/"asset-library/phase6-art.json").read_text())
        self.assertEqual(len(manifest["assets"]),48)
        for item in manifest["assets"]:
            p=ROOT/item["path"]
            raw=p.read_bytes()
            self.assertEqual(hashlib.sha256(raw).hexdigest(),item["sha256"])
            self.assertTrue(item["license_verified"])
            self.assertEqual(item["license"],"MIT" if item["source"]=="Cleannrooster Assets" else "CC0-1.0")
            if p.suffix==".png":
                self.assertEqual(raw[:8],b"\x89PNG\r\n\x1a\n")
                size=128 if p.stem=="voxel_palette" else 32
                self.assertEqual(int.from_bytes(raw[16:20],"big"),item.get("width",size))
                self.assertEqual(int.from_bytes(raw[20:24],"big"),item.get("height",size))
        for item in manifest["generated_definitions"]:
            self.assertEqual(hashlib.sha256((ROOT/item["path"]).read_bytes()).hexdigest(),item["sha256"])

    def test_baked_weapon_geometry_reproduces_source_face_records(self):
        catalog=json.loads((ROOT/"asset-library/phase6-weapon-faces.json").read_text())
        self.assertEqual({e["id"]:e["face_count"] for e in catalog["entries"]},
                         {"argentite_sword":127,"argentite_dagger":84,"adamantite_greatsword":174,"orichalcum_runeblade":157})
        for e in catalog["entries"]:
            path=ROOT/"addon/src/main/resources/assets/huntersgates/models/item"/(e["id"]+".json")
            model=json.loads(path.read_text())
            self.assertEqual(model["elements"],voxel.elements(e))
            for part in model["elements"]:
                self.assertEqual(len(part["faces"]),1)
                self.assertTrue(all(-16<=a<b<=32 for a,b in zip(part["from"],part["to"])))
