import contextlib
import io
import json
import os
from pathlib import Path
import re
import sys
import tempfile
import unittest
from unittest import mock
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_modern_native import MULTIPLICITY_HOLDERS, PROFILES, begin_profile, marker_path, report_path, source_case_inventory, verify_reports
import verify_modern_native
from integration_acceptance import REQUIRED


IDENTITY = {"source_commit": "a" * 40, "run_id": "42", "attempt": "1"}
CASE = '<testcase classname="huntersgates:formation_arena" name="native_transport"/>'
REPOSITORY = Path(__file__).resolve().parents[1]


def report(case=CASE, attributes='tests="1" errors="0" failures="0" skipped="0"'):
    return '<testsuite ' + attributes + '>' + case + '</testsuite>'


class ModernNativeReportTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        for relative in MULTIPLICITY_HOLDERS:
            destination = self.root / relative
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes((REPOSITORY / relative).read_bytes())
        self.prepare_valid()

    def use_historical_declaration_fixture(self):
        # Only archived-format unit tests select this explicit historical source
        # projection. Real CLI verification still reads the checked-out current
        # source; old native XML cannot qualify a changed class build.
        import hashlib
        fixture=json.loads((REPOSITORY/'tests/fixtures/historical_native_multiplicity_declarations.json').read_text())
        self.assertIs(fixture['fixture_only'],True);self.assertIs(fixture['runtime_acceptance'],False)
        self.assertEqual(set(fixture['files']),{p.as_posix() for p in MULTIPLICITY_HOLDERS})
        for relative,entry in fixture['files'].items():
            raw=entry['declaration_only_source'].encode()
            self.assertEqual(hashlib.sha256(raw).hexdigest(),entry['declaration_sha256'])
            (self.root/relative).write_bytes(raw)

    def prepare_valid(self):
        for profile in PROFILES:
            begin_profile(self.root, profile, IDENTITY)
            report_path(self.root, profile).write_text(report(), encoding="utf-8")

    def assert_rejected(self):
        with self.assertRaises((OSError, ValueError, ET.ParseError)):
            verify_reports(self.root, IDENTITY)

    def test_both_fresh_profiles_pass_and_keep_distinct_report_hashes(self):
        alternate = report(CASE.replace('native_transport', 'native_absence'))
        report_path(self.root, "without-society").write_text(alternate, encoding="utf-8")
        result = verify_reports(self.root, IDENTITY)
        self.assertEqual(result["status"], "pass")
        self.assertEqual(set(result["profiles"]), set(PROFILES))
        self.assertEqual([row["tests"] for row in result["profiles"].values()], [1, 1])
        self.assertNotEqual(result["profiles"]["full"]["xml_sha256"],
                            result["profiles"]["without-society"]["xml_sha256"])

    def test_original_full_and_absence_xml_preserve_distinct_authored_holders(self):
        self.use_historical_declaration_fixture()
        # These retained reports are format fixtures, not new native execution or
        # a current-source acceptance receipt. Each has legitimate repeated names.
        original = REPOSITORY / "docs/verification/monarch-npc-20261206"
        counts = {}
        for profile, folder in (("full", "native-core"), ("without-society", "without-society")):
            raw = (original / folder / "gametest-results.xml").read_bytes()
            report_path(self.root, profile).write_bytes(raw)
            counts[profile] = len(list(ET.fromstring(raw).iter("testcase")))
        result = verify_reports(self.root, IDENTITY)
        self.assertEqual({key: value["tests"] for key, value in result["profiles"].items()}, counts)
        self.assertEqual(len(result["multiplicity_source_files"]), len(MULTIPLICITY_HOLDERS))
        repeated = result["public_case_multiplicities"]
        self.assertTrue(repeated)
        for entry in repeated:
            self.assertGreater(len(entry["authored_tests"]), 1)
            self.assertEqual(len(entry["authored_tests"]), len(set(entry["authored_tests"])))

    def test_public_case_repetitions_cannot_exceed_source_inventory_in_either_profile(self):
        inventory = source_case_inventory(self.root)
        for (namespace, name), authored in inventory["cases"].items():
            if len(authored) < 2:
                continue
            for profile in PROFILES:
                with self.subTest(identity=(namespace, name), profile=profile):
                    self.prepare_valid()
                    count = len(authored) + 1
                    case = '<testcase classname="' + namespace + '" name="' + name + '"/>'
                    report_path(self.root, profile).write_text(report(case * count, 'tests="' + str(count) + '"'))
                    self.assert_rejected()

    def test_retained_reports_reject_one_dropped_case_from_each_repeated_identity(self):
        self.use_historical_declaration_fixture()
        original = REPOSITORY / "docs/verification/monarch-npc-20261206"
        inventory = source_case_inventory(self.root)
        for profile, folder in (("full", "native-core"), ("without-society", "without-society")):
            raw = (original / folder / "gametest-results.xml").read_bytes()
            for public, authored in inventory["cases"].items():
                if len(authored) < 2:
                    continue
                with self.subTest(profile=profile, identity=public):
                    self.prepare_valid()
                    document = ET.fromstring(raw)
                    matching = [case for case in document.iter("testcase")
                                if (case.get("classname"), case.get("name")) == public]
                    self.assertEqual(len(matching), len(authored))
                    dropped = matching[0]
                    parent = next(element for element in document.iter() if dropped in list(element))
                    parent.remove(dropped)
                    # Keep declared totals coherent so only the lost authored
                    # case, rather than a summary mismatch, rejects this report.
                    for suite in document.iter("testsuite"):
                        if suite.get("tests") is not None:
                            suite.set("tests", str(len(list(suite.iter("testcase")))))
                    report_path(self.root, profile).write_bytes(ET.tostring(document))
                    with self.assertRaisesRegex(ValueError, "missing a distinct authored holder"):
                        verify_reports(self.root, IDENTITY)

    def test_current_class_sources_cannot_borrow_historical_native_multiplicities(self):
        original=REPOSITORY/'docs/verification/monarch-npc-20261206'
        for profile,folder in (('full','native-core'),('without-society','without-society')):
            report_path(self.root,profile).write_bytes((original/folder/'gametest-results.xml').read_bytes())
        with self.assertRaisesRegex(ValueError,'exceeds its distinct authored holders'):
            verify_reports(self.root,IDENTITY)

    def test_inventory_rejects_duplicate_authored_holder_and_method_identities(self):
        water = self.root / MULTIPLICITY_HOLDERS[1]
        original = water.read_text()
        water.write_text(original.replace("families.water.gametest", "families.nature.gametest")
                        .replace("public final class WaterMasteryGameTests", "public final class NatureMasteryGameTests"))
        with self.assertRaisesRegex(ValueError, "Duplicate authored native holder"):
            source_case_inventory(self.root)
        water.write_text(original)
        fire = next(self.root / relative for relative in MULTIPLICITY_HOLDERS if relative.name == "FireMasteryGameTests.java")
        fire.write_text(fire.read_text().replace("nativeMageCinderHitsPreserveArchivedFireWithoutIndependentProgression",
                                              "nativeMageCombatPreservesRetiredFireResearchAcrossOriginalEncounterWindows"))
        with self.assertRaisesRegex(ValueError, "Duplicate authored native test"):
            source_case_inventory(self.root)

    def test_source_inventory_is_required_and_cannot_be_invented_from_the_xml(self):
        (self.root / MULTIPLICITY_HOLDERS[0]).unlink()
        self.assert_rejected()

    def test_launch_removes_only_its_old_report_and_never_uses_the_other_profile(self):
        world = report_path(self.root, "full").parent
        sentinel = world / "world" / "level.dat"
        sentinel.parent.mkdir()
        sentinel.write_bytes(b"saved-world-must-remain")
        other = report_path(self.root, "without-society").read_bytes()
        begin_profile(self.root, "full", IDENTITY)
        self.assertFalse(report_path(self.root, "full").exists())
        self.assertEqual(sentinel.read_bytes(), b"saved-world-must-remain")
        self.assertEqual(report_path(self.root, "without-society").read_bytes(), other)
        self.assert_rejected()

    def test_missing_empty_zero_and_malformed_reports_block_each_profile(self):
        for profile in PROFILES:
            for invalid in (None, "", "<testsuites/>", '<testsuite tests="0"/>', "<testsuite>"):
                with self.subTest(profile=profile, invalid=invalid):
                    self.prepare_valid()
                    path = report_path(self.root, profile)
                    if invalid is None:
                        path.unlink()
                    else:
                        path.write_text(invalid, encoding="utf-8")
                    self.assert_rejected()

    def test_failures_errors_skips_and_disabled_summaries_cannot_hide_behind_zero_exit(self):
        for profile in PROFILES:
            for tag in ("failure", "error", "skipped"):
                with self.subTest(profile=profile, tag=tag):
                    self.prepare_valid()
                    case = CASE.replace('/>', '><' + tag + '/></testcase>')
                    report_path(self.root, profile).write_text(report(case), encoding="utf-8")
                    self.assert_rejected()
            for field in ("failures", "errors", "skipped", "disabled"):
                with self.subTest(profile=profile, summary=field):
                    self.prepare_valid()
                    report_path(self.root, profile).write_text(report(attributes=field + '="1"'), encoding="utf-8")
                    self.assert_rejected()

    def test_non_native_not_run_duplicate_and_inconsistent_cases_are_rejected(self):
        variants = (
            report(CASE.replace("huntersgates:", "wukong:")),
            report(CASE.replace('name="native_transport"', 'name=""')),
            report(CASE.replace('/>', ' status="notrun"/>')),
            report(CASE + CASE, 'tests="2"'),
            report(attributes='tests="2"'),
            '<!DOCTYPE testsuite [<!ENTITY substitute "ignored">]>' + report(),
        )
        for invalid in variants:
            with self.subTest(report=invalid):
                self.prepare_valid()
                report_path(self.root, "full").write_text(invalid, encoding="utf-8")
                self.assert_rejected()

    def test_stale_report_and_prior_source_run_attempt_or_profile_are_rejected(self):
        for profile in PROFILES:
            with self.subTest(profile=profile, defect="stale XML"):
                self.prepare_valid()
                marker = json.loads(marker_path(self.root, profile).read_text())
                before = marker["prepared_at_ns"] - 1
                os.utime(report_path(self.root, profile), ns=(before, before))
                self.assert_rejected()
            for field, value in (("source_commit", "b" * 40), ("run_id", "41"),
                                 ("attempt", "2"), ("profile", "another-profile"),
                                 ("prepared_at_ns", True), ("prepared_at_ns", 0)):
                with self.subTest(profile=profile, field=field):
                    self.prepare_valid()
                    marker = json.loads(marker_path(self.root, profile).read_text())
                    marker[field] = value
                    marker_path(self.root, profile).write_text(json.dumps(marker), encoding="utf-8")
                    self.assert_rejected()
            self.prepare_valid()
            marker_path(self.root, profile).unlink()
            self.assert_rejected()

    def test_command_returns_failure_and_replaces_previous_pass_when_native_xml_is_missing(self):
        arguments = ["verify_modern_native.py", "verify", "--source", IDENTITY["source_commit"]]
        with mock.patch.object(verify_modern_native, "ROOT", self.root), \
                mock.patch.object(verify_modern_native.subprocess, "check_output", return_value=IDENTITY["source_commit"]), \
                mock.patch.dict(os.environ, {"GITHUB_RUN_ID": "42", "GITHUB_RUN_ATTEMPT": "1"}), \
                mock.patch.object(sys, "argv", arguments), contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(verify_modern_native.main(), 0)
            receipt = self.root / verify_modern_native.OUTPUT / "native-report-results.json"
            self.assertEqual(json.loads(receipt.read_text())["status"], "pass")
            report_path(self.root, "full").unlink()
            self.assertEqual(verify_modern_native.main(), 1)
            self.assertEqual(json.loads(receipt.read_text())["status"], "fail")

    def test_modern_workflow_prepares_both_exact_root_tasks_and_requires_verifier(self):
        path = Path(__file__).resolve().parents[1] / ".github/workflows/modern-world.yml"
        workflow = path.read_text(encoding="utf-8")
        job = re.search(r"(?ms)^  native-modern:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)", workflow).group(1)
        self.assertIn("    timeout-minutes: 35", job)
        commands = (
            ("full", "./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true :test :runGameTestServer"),
            ("without-society", "./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true -PwithoutSociety=true :runGameTestServer"),
        )
        for profile, command in commands:
            prepare = 'python ../tools/verify_modern_native.py prepare --profile ' + profile + ' --source "$GITHUB_SHA"'
            self.assertIn(prepare + "\n          " + command, job)
        required_step = "Require complete fresh native reports for both transport profiles"
        self.assertIn(required_step, REQUIRED["modern-smoke / native-modern"])
        verifier = re.search(r"(?ms)^      - name: " + re.escape(required_step)
                             + r"\n(.*?)(?=^      - |\Z)", job).group(1)
        self.assertIn('run: python tools/verify_modern_native.py verify --source "$GITHUB_SHA"', verifier)
        self.assertNotIn("continue-on-error", verifier)
        self.assertNotIn("gameTestFilter", job)


if __name__ == "__main__":
    unittest.main()
