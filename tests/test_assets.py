import json
from pathlib import Path
import shutil
import sys
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"tools"))
import verify_asset_library as assets
from convert_spirit_mesh import convert


class AssetTests(unittest.TestCase):
    def test_real_library_permissions_hashes_and_notices(self):
        self.assertGreaterEqual(assets.verify(),23)

    def test_weapon_meshes_are_reproducible(self):
        for i,name in enumerate(("sword_golden","claymore","sword_2")):
            source=ROOT/"asset-library/sources/quaternius"
            actual=convert((source/(name+".obj")).read_text(),(source/(name+".mtl")).read_text())
            expected=ROOT/f"addon/src/main/resources/assets/huntersgates/meshes/spirit_blade_{i}.json"
            self.assertEqual(actual,expected.read_text())

    def test_permission_and_integrity_fail_closed(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            shutil.copytree(ROOT/"visuals/resourcepack",root/"visuals/resourcepack")
            manifest=root/"asset-library/manifest.json"
            original=manifest.read_text();data=json.loads(original)
            data["assets"][0]["license_verified"]=False;manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unverified"):assets.verify(root)
            manifest.write_text(original)
            target=root/json.loads(original)["assets"][0]["path"];target.write_text("tampered")
            with self.assertRaisesRegex(ValueError,"integrity"):assets.verify(root)

    def test_original_asset_provenance_and_hash_are_required(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            shutil.copytree(ROOT/"visuals/resourcepack",root/"visuals/resourcepack")
            self.assertGreaterEqual(assets.verify(root),32)
            manifest=root/"asset-library/manifest.json"
            original=json.loads(manifest.read_text())
            record=original["first_party_assets"][0]
            (root/record["source_path"]).write_text("tampered source")
            with self.assertRaisesRegex(ValueError,"First-party asset integrity"):
                assets.verify(root)
            shutil.copyfile(ROOT/record["source_path"],root/record["source_path"])
            record["source_path"]="asset-library/manifest.json"
            manifest.write_text(json.dumps(original))
            with self.assertRaisesRegex(ValueError,"first-party asset path"):
                assets.verify(root)
