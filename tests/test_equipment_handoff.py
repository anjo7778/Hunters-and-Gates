import json
import os
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

ROOT=Path(__file__).resolve().parents[1]
sys.path[:0]=[str(ROOT/"tools"),str(ROOT/"visuals")]
import prepare_equipment_handoff as handoff
import index_combat_visual_bundle as bundle
import test_combat_visual_bundle as fixture


class HandoffTests(unittest.TestCase):
    def test_missing_native_evidence_and_wrong_source_fail_closed(self):
        source="a"*40
        with tempfile.TemporaryDirectory() as t,patch.dict(os.environ,{"GITHUB_SHA":source}):
            root=Path(t);packs=root/"packs";packs.mkdir()
            fixture.SixPackTest().fixture(packs);bundle.write_index(packs)
            with self.assertRaises((ValueError,FileNotFoundError)):
                handoff.stage(packs,root/"evidence",source,"0.5.0-alpha.2",root/"out")
            with self.assertRaises(ValueError):
                handoff.stage(packs,root/"evidence","b"*40,"0.5.0-alpha.2",root/"out")
            self.assertFalse((root/"out"/handoff.OUTPUT).exists())

    def test_review_archive_never_contains_a_gameplay_jar(self):
        source="a"*40
        receipt={"checks":["test"],"screenshots":{"test":{}}}
        with tempfile.TemporaryDirectory() as t,patch.dict(os.environ,{"GITHUB_SHA":source}):
            root=Path(t);packs=root/"packs";packs.mkdir()
            fixture.SixPackTest().fixture(packs);bundle.write_index(packs)
            for mode in ("baseline",*handoff.MODES):
                p=root/"evidence"/mode;p.mkdir(parents=True);(p/"result.json").write_text(json.dumps(receipt))
            # Mock only independent native evidence checks; retain actual six
            # pack generation, index, source file and final ZIP validation.
            with patch.object(handoff,"verify_baseline",return_value=receipt),patch.object(handoff.gear,"verify",return_value=receipt):
                target=handoff.stage(packs,root/"evidence",source,"0.5.0-alpha.2",root/"out")
                with zipfile.ZipFile(target) as z:
                    r=json.loads(z.read("handoff-manifest.json"))
                    self.assertEqual(r["resources"],56)
                    self.assertFalse(r["contains_addon_jar"])
                    self.assertFalse(r["install_allowed"])
                    self.assertTrue(r["main_port_required"])
                    self.assertEqual(len([p for p in z.namelist() if p.startswith("resourcepacks/")]),6)
                    self.assertFalse(any(p.endswith(".jar") or p.endswith("options.txt") for p in z.namelist()))
                with self.assertRaises(ValueError):
                    handoff.stage(packs,root/"evidence",source,"0.5.0-alpha.2",root/"out")


if __name__=="__main__":unittest.main()
