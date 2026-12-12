import tempfile
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET
import json
import re

from tools.verify_hunter_classes import EXPECTED, MAX_FILTER_LENGTH, diagnostic_filter, verify
from tools.verify_hunter_class_rendered import verify as verify_rendered
from tools.verify_hunter_class_rendered import ADVANCEMENT_CONTROLS, ROLES, verify_advancement_controls


class NativeClassSelectionTests(unittest.TestCase):
    def write_source(self, root, names, extra=''):
        path = Path(root) / 'addon/src/gameTest/java/SelectionFixture.java'
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('\n'.join('@GameTest(template="empty")\n'
                                  'public static void ' + name + '(GameTestHelper helper) {}'
                                  for name in names) + '\n' + extra, encoding='utf-8')
        return path

    def test_current_source_selects_all_170_without_the_old_prefix_collisions(self):
        expression = diagnostic_filter(Path(__file__).resolve().parents[1])
        self.assertLessEqual(len(expression), MAX_FILTER_LENGTH)
        self.assertEqual(len(EXPECTED), 170)
        pattern = re.compile(expression, re.I)
        for name in EXPECTED:
            self.assertIsNotNone(pattern.search(name))
            self.assertIsNotNone(pattern.search(name.upper()))
        # These unrelated cases collided with the older class workflow's fixed
        # short prefixes. The Alpha selection must not execute them accidentally.
        excluded = (
            'configuredStructureAdjacencyAndFlatteningKeepNativeRules',
            'nativeLongFrameFollowsTwoPhysicalRoadCornersAndPersistsParked',
            'transformedCityFactorFailsClosedAndPreservesForeignNativeGeneration',
            'crashedNativeFreightRetainsExactParcelUntilTimedRecoveryAndReturnsOnlyAtTheActualGarage',
            'configuredMansionAndOutpostUseActualListAndRejectChangedConfiguration',
            'naturalPlacementPreservesConstructionAndStillWritesOutsideItsVolume',
            'disabledHungerMakesRealMealsOptionalAndRationsHalveActivityCost',
            'selectedStreetMarkingsKeepTheOriginalPhysicalDenials',
            # The exact six accidental matches in c4 CI's 176-case report.
            'nativelevelbatchkeepswideawardacrosstwocommits',
            'nativelevelbatchpassesmillionandoverflowboundary',
            'nativelevelbatchpreservesexactrewards',
            'nativelevelbatchrejectsunrepresentablerewards',
            'nativelevelbatchretainsbankacrosscapchanges',
            'observedhostilesexcluderealnativesecretaryciviliansandunprovokedneutrals',
            'huntersgates:family_player_fire',
            'huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket',
        )
        for name in excluded:
            with self.subTest(name=name):
                self.assertIsNone(pattern.search(name))

    def test_added_neighbor_cannot_widen_a_required_name(self):
        chosen = min(EXPECTED)
        excluded = chosen + 'unrelated'
        with tempfile.TemporaryDirectory() as root:
            self.write_source(root, sorted(EXPECTED) + [excluded])
            expression = diagnostic_filter(Path(root))
            pattern = re.compile(expression)
            self.assertTrue(all(pattern.search(name) for name in EXPECTED))
            self.assertIsNone(pattern.search(excluded))

    def test_missing_duplicate_and_unsupported_source_methods_stop_before_launch(self):
        names = sorted(EXPECTED)
        scenarios = (
            (names[:-1], '', 'Missing required'),
            (names + [names[0]], '', 'Duplicate annotated'),
            (names, '@GameTest(template="empty") void unsupported(GameTestHelper helper) {}', 'Unsupported annotated'),
        )
        for selected, extra, reason in scenarios:
            with self.subTest(reason=reason), tempfile.TemporaryDirectory() as root:
                self.write_source(root, selected, extra)
                with self.assertRaisesRegex(ValueError, reason):
                    diagnostic_filter(Path(root))

    def test_comments_cannot_supply_a_missing_native_case(self):
        names = sorted(EXPECTED)
        with tempfile.TemporaryDirectory() as root:
            self.write_source(root, names[:-1], '/* @GameTest(template="empty")\n'
                              'public static void ' + names[-1] + '(GameTestHelper helper) {} */')
            with self.assertRaisesRegex(ValueError, 'Missing required'):
                diagnostic_filter(Path(root))

    def test_complete_literal_inventory_cannot_raise_the_native_filter_limit(self):
        # Making every required name a prefix of an excluded case forces exact
        # matching again. Fail explicitly instead of loosening the test-mod bound.
        with tempfile.TemporaryDirectory() as root:
            self.write_source(root, sorted(EXPECTED) + [name + 'unrelated' for name in sorted(EXPECTED)])
            with self.assertRaisesRegex(ValueError, 'unchanged test-mod filter limit'):
                diagnostic_filter(Path(root))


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

    def test_all_required_cases_plus_a_passing_unrelated_case_is_still_rejected(self):
        # Successful unrelated work cannot change the exact component scope.
        # This reproduces the c4 report's inventory problem without fabricating
        # or accepting a native execution receipt.
        with self.assertRaisesRegex(ValueError, 'every exact native class case once'):
            self.read(sorted(EXPECTED) + ['nativelevelbatchpreservesexactrewards'])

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
