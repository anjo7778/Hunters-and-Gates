import importlib.util
from pathlib import Path
import tempfile
import unittest

MODULE = Path(__file__).resolve().parents[1] / "tools" / "verify_infinite_evolution.py"
SPEC = importlib.util.spec_from_file_location("evolution_evidence", MODULE)
evidence = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(evidence)


class EvolutionEvidenceTest(unittest.TestCase):
    def report(self, text):
        root = tempfile.TemporaryDirectory()
        self.addCleanup(root.cleanup)
        path = Path(root.name) / "native.xml"
        path.write_text(text)
        return path

    def test_missing_case_is_not_a_pass(self):
        path = self.report('<testsuite><testcase name="prefix.executed"/></testsuite>')
        with self.assertRaises(ValueError):
            evidence.verify_native(path, frozenset({"executed", "missing"}))

    def test_duplicate_native_case_is_rejected(self):
        path = self.report('<testsuite><testcase name="prefix.one"/><testcase name="other.one"/></testsuite>')
        with self.assertRaises(ValueError):
            evidence.verify_native(path, frozenset({"one"}))

    def test_failed_skipped_and_empty_reports_are_rejected(self):
        for child in ('<failure/>', '<error/>', '<skipped/>'):
            with self.subTest(child=child), self.assertRaises(ValueError):
                evidence.verify_native(self.report(f'<testsuite><testcase name="one">{child}</testcase></testsuite>'), frozenset({"one"}))
        with self.assertRaises(ValueError):
            evidence.verify_native(self.report('<testsuite/>'), frozenset({"one"}))

    def test_real_native_name_prefixes_and_case_are_normalized(self):
        path = self.report('<testsuite><testcase name="huntersgates:Holder.One"/><testcase name="other.two"/></testsuite>')
        self.assertEqual(2, evidence.verify_native(path, frozenset({"one", "two"})))

    def test_full_provider_journeys_cannot_certify_the_absent_provider_runtime(self):
        path = self.report('<testsuite><testcase name="manualNativePracticeReopensCompletesAndReturnsWithoutPayingProgress"/>'
                           '<testcase name="actualNativeMiningDeploymentAndHelperContractsKeepPracticeOutsideTheirAdmissions"/></testsuite>')
        with self.assertRaises(ValueError):
            evidence.verify_native(path, evidence.REQUIRED_WITHOUT_SOCIETY)

    def test_absent_provider_journey_cannot_certify_the_full_checkpoint(self):
        path = self.report('<testsuite><testcase name="actualManualPracticeWithoutSocietyKeepsPaidCastCostsAndReturnsWithoutMastery"/></testsuite>')
        with self.assertRaises(ValueError):
            evidence.verify_native(path)
        self.assertEqual(1, evidence.verify_native(path, evidence.REQUIRED_WITHOUT_SOCIETY))

    def test_missing_process_recovery_suite_cannot_pass_the_checkpoint(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            for name in evidence.REQUIRED_UNIT - {"OfflineCalendarBatchProcessTest"}:
                (directory / ("TEST-" + name + ".xml")).write_text(
                    f'<testsuite><testcase classname="fixture.{name}" name="executed"/></testsuite>')
            with self.assertRaisesRegex(ValueError, "OfflineCalendarBatchProcessTest"):
                evidence.verify_unit(directory)
            (directory / "TEST-OfflineCalendarBatchProcessTest.xml").write_text(
                '<testsuite><testcase classname="fixture.OfflineCalendarBatchProcessTest" name="executed"/></testsuite>')
            self.assertEqual(len(evidence.REQUIRED_UNIT), evidence.verify_unit(directory))

    def test_all_four_artifact_components_are_required_after_earlier_cases_pass(self):
        required = frozenset(name.lower() for name in (
            "originalPaidCustodyAndNativeFileReopenRetainOnlyPrivateHistory",
            "pausedAndMalformedOptionalHistoryPreserveOriginalNativeCustody",
            "artifactCapacityAndObservedOwnerReplacementCannotMintCompletedHistory",
            "originalSoleAdultHeirSettlementHasExactPrivateArtifactHistory",
        ))
        self.assertTrue(required <= evidence.REQUIRED_NATIVE)
        for missing in required:
            with self.subTest(missing=missing):
                names = evidence.REQUIRED_NATIVE - {missing}
                path = self.report('<testsuite>' + ''.join(
                    f'<testcase name="{name}" classname="huntersgates:empty"/>' for name in sorted(names)) + '</testsuite>')
                with self.assertRaisesRegex(ValueError, missing):
                    evidence.verify_native(path)
        complete = self.report('<testsuite>' + ''.join(
            f'<testcase name="{name}" classname="huntersgates:empty"/>' for name in sorted(evidence.REQUIRED_NATIVE)) + '</testsuite>')
        self.assertEqual(len(evidence.REQUIRED_NATIVE), evidence.verify_native(complete))

    def test_artifact_model_and_chronicle_compatibility_suites_cannot_be_omitted(self):
        required = {"UniqueAegisHistoryTest", "ArtifactChronicleSourceTest", "WorldChronicleTest",
                    "ChronicleInboxTest", "DiplomaticChronicleSourceTest"}
        self.assertTrue(required <= evidence.REQUIRED_UNIT)
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            for name in evidence.REQUIRED_UNIT:
                (directory / ("TEST-" + name + ".xml")).write_text(
                    f'<testsuite><testcase classname="fixture.{name}" name="executed"/></testsuite>')
            for missing in required:
                path = directory / ("TEST-" + missing + ".xml")
                raw = path.read_bytes()
                path.unlink()
                with self.subTest(missing=missing), self.assertRaisesRegex(ValueError, missing):
                    evidence.verify_unit(directory)
                path.write_bytes(raw)
            self.assertEqual(len(evidence.REQUIRED_UNIT), evidence.verify_unit(directory))

    def test_local_scouting_requires_actual_execution_and_all_three_model_suites(self):
        missing = "actualLocalInspectorWorkRetainsDistinctPausedAndReloadedGateSurveys".lower()
        self.assertIn(missing, evidence.REQUIRED_NATIVE)
        self.assertTrue({"NativeGateSurveyTest", "NativeGateSurveyCodecTest", "NpcScoutingPolicyTest"}
                        <= evidence.REQUIRED_UNIT)
        names = evidence.REQUIRED_NATIVE - {missing}
        path = self.report('<testsuite>' + ''.join(f'<testcase name="{name}"/>' for name in names) + '</testsuite>')
        with self.assertRaisesRegex(ValueError, missing):
            evidence.verify_native(path)


if __name__ == "__main__":
    unittest.main()
