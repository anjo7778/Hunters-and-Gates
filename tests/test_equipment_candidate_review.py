import json
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
sys.path[:0]=[str(ROOT/"tools"),str(ROOT/"visuals"),str(ROOT/"tests")]
import review_equipment_candidate as review
import test_combat_visual_bundle as fixture
import test_power_release as power
from generate_city_packs import write_zip

SOURCE="a"*40


class ReviewTests(unittest.TestCase):
    def fixture(self,root):
        packs=root/"packs";packs.mkdir()
        fixture.SixPackTest().fixture(packs)
        index=review.combat.index(packs);index["source_commit"]=SOURCE
        r=review.release
        metadata=power.METADATA.replace(power.VERSION,review.VERSION)+"\n[[mixins]]\nconfig=\""+r.EQUIPMENT_MIXIN_CONFIG+"\"\n"
        extra={name:power.CLASS for name in r.EQUIPMENT_CLASSES}
        extra[r.EQUIPMENT_MIXIN_CONFIG]=(ROOT/"addon/src/main/resources"/r.EQUIPMENT_MIXIN_CONFIG).read_bytes()
        jar=power.make_jar(extra,metadata)
        files={review.JAR:jar,review.combat.INDEX:json.dumps(index).encode(),
               "REVIEW-FIRST.txt":b"Test-only synthetic fixture",
               "addon-build-receipt.json":json.dumps({"schema":1,"source_sha":SOURCE,"version":review.VERSION,
                   "filename":Path(review.JAR).name,"size":len(jar),"sha256":review.digest(jar),
                   "tests":{"unit_tests":16,"native_integration":33,"society_coverage":{}}}).encode()}
        for name in review.combat.scopes():files["resourcepacks/"+name]=(packs/name).read_bytes()
        files[review.MANIFEST]=json.dumps({
            "schema":1,"source_sha":SOURCE,"version":review.VERSION,"resources":56,
            "scope":"verified disposable Test Studio review candidate; no managed delivery",
            "publication_performed":False,"automatic_install":False,"managed_profile_allowed":False,"default_enabled":False,
            "renderer_receipts":{mode:{"checks":140,"screenshots":19,"result_sha256":"b"*64} for mode in review.MODES},
            "gameplay_checks":10,"gameplay_result_sha256":"c"*64,
            "files":{n:review.receipt(v) for n,v in files.items()}}).encode()
        return files

    def archive(self,root,files):
        archive=root/"candidate.zip";write_zip(archive,files)
        return archive,review.digest(archive.read_bytes())

    def test_verify_and_exclusively_stage_review_folder(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp).resolve()
            original=self.fixture(root);archive,sha=self.archive(root,original)
            m,files=review.verify(archive,sha,SOURCE)
            self.assertEqual(m["resources"],56)
            self.assertEqual(files,original)
            target=root/"HG-Equipment-Review-fixture"
            self.assertEqual(review.stage_new(target,files),target)
            self.assertEqual((target/review.JAR).read_bytes(),original[review.JAR])
            with self.assertRaises(ValueError):review.stage_new(target,files)
            with self.assertRaises(ValueError):review.stage_new(root/"mods"/"HG-Equipment-Review-bad",files)

    def test_tampered_archive_and_nested_pack_fail_closed(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp).resolve()
            files=self.fixture(root);archive,sha=self.archive(root,files)
            with self.assertRaises(ValueError):review.verify(archive,"0"*64,SOURCE)
            with self.assertRaises(ValueError):review.verify(archive,sha,"b"*40)
            # Rehash the outer package to prove nested scope/hash checks
            # cannot be replaced by a self-consistent untrusted manifest.
            key="resourcepacks/"+next(iter(review.combat.scopes()))
            files[key]=b"tampered"
            m=json.loads(files[review.MANIFEST]);m["files"][key]=review.receipt(files[key])
            files[review.MANIFEST]=json.dumps(m).encode()
            archive,sha=self.archive(root,files)
            with self.assertRaises((ValueError,zipfile.BadZipFile)):review.verify(archive,sha,SOURCE)

    def test_extra_member_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp).resolve()
            files=self.fixture(root);files["options.txt"]=b"unapproved"
            archive,sha=self.archive(root,files)
            with self.assertRaises(ValueError):review.verify(archive,sha,SOURCE)


if __name__=="__main__":unittest.main()
