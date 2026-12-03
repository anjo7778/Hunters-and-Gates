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

    def test_combined_localization_requires_both_original_notices(self):
        import hashlib
        relative = "addon/src/main/resources/assets/huntersgates/lang/en_us.json"
        language = json.loads((ROOT / relative).read_text(encoding="utf-8"))
        self.assertEqual(language["key.huntersgates.appearance"], "Open Appearance")
        self.assertEqual(language["item.huntersgates.hunter_license"], "Hunter License")
        self.assertIn("subtitles.huntersgates.gate_warning", language)
        manifest = json.loads((ROOT / "asset-library/manifest.json").read_text(encoding="utf-8"))
        entries = [item for item in manifest["assets"] if item["path"] == relative]
        self.assertEqual(len(entries), 1)
        self.assertEqual(entries[0]["sha256"], hashlib.sha256((ROOT / relative).read_bytes()).hexdigest())
        for name in ("Appearance-Original.txt", "Immersion-Original.txt"):
            with self.subTest(notice=name), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                shutil.copytree(ROOT / "asset-library", root / "asset-library")
                shutil.copytree(ROOT / "addon/src/main/resources", root / "addon/src/main/resources")
                packed = root / "addon/src/main/resources/META-INF/licenses" / name
                original = packed.read_bytes()
                packed.unlink()
                with self.assertRaisesRegex(ValueError, "License notice"):
                    assets.verify(root)
                packed.write_bytes(original + b"tampered")
                with self.assertRaisesRegex(ValueError, "License notice"):
                    assets.verify(root)
                packed.write_bytes(original)
                self.assertGreaterEqual(assets.verify(root), 23)

    def test_weapon_meshes_are_reproducible(self):
        for i,name in enumerate(("sword_golden","claymore","sword_2")):
            source=ROOT/"asset-library/sources/quaternius"
            actual=convert((source/(name+".obj")).read_text(),(source/(name+".mtl")).read_text())
            expected=ROOT/f"addon/src/main/resources/assets/huntersgates/meshes/spirit_blade_{i}.json"
            self.assertEqual(actual,expected.read_text())

    def test_modern_original_notice_cannot_authorize_a_donor_file(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            manifest=root/"asset-library/manifest.json"
            data=json.loads(manifest.read_text())
            data["assets"][0]["source"]=assets.MODERN_SOURCE
            data["assets"][0]["license"]="PROJECT-ORIGINAL"
            manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unverified"):assets.verify(root)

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
