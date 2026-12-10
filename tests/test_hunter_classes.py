import tempfile
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET
import json

from tools.verify_hunter_classes import EXPECTED, verify
from tools.verify_hunter_class_rendered import verify as verify_rendered
from tools.verify_hunter_class_rendered import ADVANCEMENT_CONTROLS, ROLES, verify_advancement_controls


class NativeClassReceiptTests(unittest.TestCase):
    def test_actual_world_reload_requires_every_archive_and_native_restoration(self):
        source='a'*40
        flags=('same_world_rejoined','original_native_state_restored','advancement_creation_rules_applied',
               'advancement_world_rules_applied','all_saved_class_archives_preserved')
        proof={key:True for key in (*flags,*ADVANCEMENT_CONTROLS)}
        proof.update(original_class='sololeveling:none',saved_class=ROLES['HEALER'],
                     original_player='00000000-0000-0000-0000-000000000001',
                     roles={role:{'native_class':native,'no_independent_family':True,'preview_preserved_native_class':True}
                            for role,native in ROLES.items()})
        # Metadata only. No PNG is supplied or claimed as actual rendered proof.
        report={'schema':1,'status':'passed','verification_scope':'focused_hunter_classes',
                'source_commit':source,'native_hunter_classes':proof,'screenshots':{}}
        with tempfile.TemporaryDirectory() as directory:
            path=Path(directory)/'result.json';path.write_text(json.dumps(report))
            with self.assertRaisesRegex(ValueError,'Every exact class frame'):verify_rendered(directory,source)
            for key in flags:
                proof[key]=False;path.write_text(json.dumps(report))
                with self.subTest(key=key),self.assertRaisesRegex(ValueError,'Actual class save/rejoin'):verify_rendered(directory,source)
                proof[key]=True

    def test_class_owner_controls_require_all_real_observations(self):
        proof={key:True for key in ADVANCEMENT_CONTROLS}
        verify_advancement_controls(proof)
        for key in ADVANCEMENT_CONTROLS:
            for invalid in (False, 1, 'true', None):
                with self.subTest(key=key,invalid=invalid), self.assertRaises(ValueError):
                    verify_advancement_controls(dict(proof,**{key:invalid}))
            missing=dict(proof);missing.pop(key)
            with self.subTest(missing=key), self.assertRaises(ValueError):
                verify_advancement_controls(missing)

    def read(self, names, failure=None, summary=None):
        root = ET.Element('testsuite', summary or {})
        for i, name in enumerate(names):
            case = ET.SubElement(root, 'testcase', name=name)
            if i == 0 and failure:
                ET.SubElement(case, failure)
        with tempfile.TemporaryDirectory() as directory:
            report = Path(directory) / 'raw.xml'
            report.write_bytes(ET.tostring(root))
            return verify(report)

    def test_requires_every_raw_case_once(self):
        names = sorted(EXPECTED)
        self.assertEqual(self.read(names)['native_cases'], names)
        for invalid in ([], names[:-1], names + [names[0]], names[:-1] + ['another_case']):
            with self.subTest(names=invalid), self.assertRaises(ValueError):
                self.read(invalid)

    def test_rejects_failed_errored_and_skipped_cases(self):
        for kind in ('failure', 'error', 'skipped'):
            with self.subTest(kind=kind), self.assertRaises(ValueError):
                self.read(sorted(EXPECTED), failure=kind)

    def test_rejects_nonzero_native_summary_even_without_a_child(self):
        for kind in ('failures', 'errors', 'skipped'):
            with self.subTest(kind=kind), self.assertRaises(ValueError):
                self.read(sorted(EXPECTED), summary={kind: '1'})

    def test_rendered_result_rejects_wrong_source_failure_and_partial_scope(self):
        source = 'a' * 40
        for report in (
            {'status': 'failed', 'verification_scope': 'focused_hunter_classes', 'source_commit': source},
            {'status': 'passed', 'verification_scope': 'full', 'source_commit': source},
            {'status': 'passed', 'verification_scope': 'focused_hunter_classes', 'source_commit': 'b' * 40},
            {'status': 'passed', 'verification_scope': 'focused_hunter_classes', 'source_commit': source},
        ):
            with self.subTest(report=report), tempfile.TemporaryDirectory() as directory:
                (Path(directory) / 'result.json').write_text(json.dumps(report))
                with self.assertRaises(ValueError):
                    verify_rendered(directory, source)


if __name__ == '__main__':
    unittest.main()
