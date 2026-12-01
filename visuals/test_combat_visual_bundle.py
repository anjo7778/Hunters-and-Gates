import json
import tempfile
import unittest
from pathlib import Path
import index_combat_visual_bundle as bundle
import test_equipment_bundle as gear_test
import audit_wom_visuals as wom
import generate_wom_signature_trails as signature
from generate_city_packs import metadata, png, write_zip


class SixPackTest(unittest.TestCase):
    def fixture(self,root):
        gear_test.EquipmentBundleTest().fixture(root)
        source={"color":[255,255,255],"begin_pos":[0,.1,-.1],"end_pos":[0,-.05,-1.0],
                "lifetime":4,"interpolations":5,"particle_type":"epicfight:swing_trail",
                "texture_path":"epicfight:textures/particle/swing_trail.png"}
        files,_,_=wom.catalog({m:{"source":source,"sha256":"0"*64} for m in bundle.AXES})
        write_zip(root/wom.PACK,files)
        # The signature generator's own exact-donor tests cover original
        # metadata. This fixture exercises the index's archive scope only.
        art=png([[(255,255,255,255)]*32 for _ in range(16)])
        files={"pack.mcmeta":metadata("Signature index fixture","Optional test-only archive"),
               "pack.png":art}
        for m in bundle.SIGNATURE:
            files[signature.skin(m)]=b"{}"
            files[signature.texture(m)]=art
        write_zip(root/signature.PACK,files)

    def test_exact_six_pack_inventory(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);self.fixture(root)
            result=bundle.index(root)
            self.assertEqual(result["resource_count"],56)
            self.assertEqual(tuple(p["resource_count"] for p in result["packs"]),bundle.COUNTS)
            paths=[p for pack in result["packs"] for p in pack["resources"]]
            self.assertEqual(len(set(paths)),56)
            self.assertTrue(all(p["optional"] and not p["default_enabled"] for p in result["packs"]))
            first=bundle.write_index(root).read_bytes()
            self.assertEqual(first,bundle.write_index(root).read_bytes())
            self.assertEqual(json.loads(first),result)

    def test_missing_pack_and_unreviewed_scope_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);self.fixture(root)
            (root/signature.PACK).unlink()
            with self.assertRaises(ValueError):bundle.index(root)
            self.fixture(root)
            (root/"HG-Extra.zip").write_bytes(b"unreviewed")
            with self.assertRaises(ValueError):bundle.index(root)
            (root/"HG-Extra.zip").unlink()
            files={"pack.mcmeta":metadata("bad","Unreviewed archive"),"pack.png":b"x",
                   "assets/wom/item_skins/unreviewed.json":b"{}"}
            write_zip(root/signature.PACK,files)
            with self.assertRaises(ValueError):bundle.index(root)


if __name__=="__main__":unittest.main()
