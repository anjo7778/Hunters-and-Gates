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

    def test_original_art_cannot_authorize_an_unrelated_donor_asset(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            manifest=root/"asset-library/manifest.json"
            data=json.loads(manifest.read_text())
            data["assets"][0]["source"]=assets.ORIGINAL_SOURCE
            data["assets"][0]["license"]="PROJECT-ORIGINAL"
            manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unverified"):assets.verify(root)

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
            manifest=root/"asset-library/manifest.json"
            original=manifest.read_text();data=json.loads(original)
            data["assets"][0]["license_verified"]=False;manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unverified"):assets.verify(root)
            manifest.write_text(original)
            target=root/json.loads(original)["assets"][0]["path"];target.write_text("tampered")
            with self.assertRaisesRegex(ValueError,"integrity"):assets.verify(root)

    def test_phase6_manifest_cannot_authorize_unreviewed_item_model(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            manifest=root/"asset-library/phase6-art.json"
            data=json.loads(manifest.read_text())
            existing=next(row for row in data["generated_definitions"]
                          if row["path"].endswith("/models/item/nightglass_charm.json"))
            target=dict(existing,path=existing["path"].replace("nightglass_charm.json",
                                                               "nightglass_charm_unreviewed.json"))
            shutil.copyfile(root/existing["path"],root/target["path"])
            data["generated_definitions"].append(target)
            manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unsafe or duplicate Phase 6 definition"):
                assets.verify(root)
