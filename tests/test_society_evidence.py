from copy import deepcopy
import contextlib
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import collect_addon_results as evidence
import publish_power_release as release


class SocietyEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        production = self.root / evidence.SOCIETY_SOURCE
        production.parent.mkdir(parents=True)
        production.write_text("class SocietyServices {}", encoding="utf-8")
        self.sources = self.root / "addon/src/gameTest/java/com/huntersandgates/test"
        self.sources.mkdir(parents=True)
        for domain, name in evidence.SOCIETY_TESTS.items():
            (self.sources / (name + ".java")).write_text(
                "// @GameTest(template=\"empty\") public static void commented(GameTestHelper helper) {}\n"
                f"public class {name} {{\n"
                f"@GameTest(template=\"empty\", timeoutTicks=40) public static void {domain}First(GameTestHelper helper) {{}}\n"
                f"@GameTest(template=\"empty\") public static void {domain}Second(GameTestHelper helper) {{}}\n}}", encoding="utf-8")
        self.methods = evidence.society_methods(self.root)
        self.native_names = [name for methods in self.methods.values() for name in methods]
        self.absent_names = self.methods["wire"] + self.methods["tournament_suppression"]
        self.native = self.root / "test-results/powers/gametest-world/gametest-results.xml"
        self.absent = self.root / "test-results/powers/gametest-without-society/gametest-results.xml"
        self.report(self.native, self.native_names)
        self.report(self.absent, self.absent_names)
        self.result = self.root / "test-results/powers/result.json"
        self.result.write_text(json.dumps({"society_coverage": self.coverage()}), encoding="utf-8")

    def tearDown(self):
        self.temp.cleanup()

    def report(self, path, names, *, problem=None, classname="huntersgates:empty"):
        root = ET.Element("testsuite")
        for index, name in enumerate(names):
            case = ET.SubElement(root, "testcase", name=name, classname=classname)
            if index == 0 and problem:
                ET.SubElement(case, problem)
        path.parent.mkdir(parents=True, exist_ok=True)
        ET.ElementTree(root).write(path, encoding="utf-8")

    def coverage(self):
        return evidence.society_coverage(self.root, [self.native], [self.absent])

    def test_every_current_domain_and_absent_wire_passes_exactly_once(self):
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        self.assertEqual(result["native_expected"], len(self.native_names))
        self.assertEqual(result["native_passed"], len(self.native_names))
        self.assertEqual(set(result["domains"]), set(evidence.SOCIETY_TESTS))
        self.assertEqual(result["without_optional_society"]["passed"], 2)
        self.assertEqual(result["tournament_suppression_without_optional_society"]["passed"], 2)
        self.assertEqual(release.verified_society_results(self.root)["civic"], 2)

    def test_phase5_scope_includes_each_actual_native_suite(self):
        self.assertEqual(evidence.SOCIETY_TESTS["tournament"], "NativeSocietyTournamentGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["tournament_sponsorship"], "NativeSocietyTournamentSponsorshipGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["tournament_suppression"], "TournamentSuppressionGameTests")

    def test_missing_tournament_regression_fails_even_with_many_unrelated_passing_cases(self):
        for domain in ("tournament", "tournament_sponsorship", "tournament_suppression"):
            missing = self.methods[domain][0]
            unrelated = ["unrelated_native_case_" + str(i) for i in range(100)]
            self.report(self.native, [name for name in self.native_names if name != missing] + unrelated)
            with self.subTest(domain=domain):
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"][domain]["missing"], [missing])
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_a_missing_domain_or_one_missing_regression_fails(self):
        for omitted in ([self.methods["civic"][0]], self.methods["civic"]):
            with self.subTest(omitted=omitted):
                self.report(self.native, [name for name in self.native_names if name not in omitted])
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"]["civic"]["missing"], omitted)
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_duplicate_passing_case_cannot_substitute_for_exact_coverage(self):
        name = self.methods["commerce"][0]
        self.report(self.native, self.native_names + [name])
        result = self.coverage()
        self.assertEqual(result["status"], "fail")
        self.assertEqual(result["domains"]["commerce"]["duplicate"], [name])

    def test_failed_errored_skipped_and_non_native_cases_are_rejected(self):
        for problem in ("failure", "error", "skipped"):
            with self.subTest(problem=problem):
                self.report(self.native, self.native_names, problem=problem)
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"]["services"]["nonpassing"], [self.native_names[0]])
        self.report(self.native, self.native_names, classname="synthetic.UnitTest")
        self.assertEqual(self.coverage()["native_passed"], 0)

    def test_wire_is_required_in_the_actual_absence_run_too(self):
        for names, problem in (([], None), (self.methods["wire"] * 2, None), (self.methods["wire"], "failure")):
            with self.subTest(names=names, problem=problem):
                self.report(self.absent, names + self.methods["tournament_suppression"], problem=problem)
                result = self.coverage()
                self.assertEqual(result["native_passed"], len(self.native_names))
                self.assertEqual(result["tournament_suppression_without_optional_society"]["status"], "pass")
                self.assertEqual(result["status"], "fail")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_suppression_is_required_in_the_actual_absence_run_without_changing_wire_counts(self):
        suppression = self.methods["tournament_suppression"]
        for names, problem in (([], None), (suppression * 2, None),
                               (suppression, "failure"), (suppression, "error"), (suppression, "skipped")):
            with self.subTest(names=names, problem=problem):
                self.report(self.absent, names + self.methods["wire"], problem=problem)
                result = self.coverage()
                self.assertEqual(result["native_passed"], len(self.native_names))
                self.assertEqual(result["without_optional_society"]["status"], "pass")
                self.assertEqual(result["without_optional_society"]["passed"], 2)
                self.assertEqual(result["tournament_suppression_without_optional_society"]["status"], "fail")
                self.assertEqual(result["status"], "fail")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_new_annotated_regression_makes_older_xml_insufficient(self):
        path = self.sources / (evidence.SOCIETY_TESTS["civic"] + ".java")
        path.write_text(path.read_text().removesuffix("}") +
                        "@GameTest(template=\"empty\") public static void newCriticalRegression(GameTestHelper helper) {}\n}")
        result = self.coverage()
        self.assertEqual(result["native_expected"], len(self.native_names) + 1)
        self.assertEqual(result["domains"]["civic"]["missing"], ["newcriticalregression"])
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)

    def test_new_suppression_regression_requires_new_native_and_absent_reports(self):
        path = self.sources / (evidence.SOCIETY_TESTS["tournament_suppression"] + ".java")
        path.write_text(path.read_text().removesuffix("}") +
                        "@GameTest(template=\"empty\") public static void newSuppressionRegression(GameTestHelper helper) {}\n}")
        self.report(self.native, self.native_names + ["newsuppressionregression"])
        result = self.coverage()
        self.assertEqual(result["domains"]["tournament_suppression"]["status"], "pass")
        self.assertEqual(result["tournament_suppression_without_optional_society"]["missing"], ["newsuppressionregression"])
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)
        self.report(self.absent, self.absent_names + ["newsuppressionregression"])
        self.result.write_text(json.dumps({"society_coverage": self.coverage()}), encoding="utf-8")
        self.assertEqual(release.verified_society_results(self.root)["tournament_suppression_without_optional_society"], 3)

    def test_combined_city_workshop_requires_exact_native_furnishing_evidence(self):
        city = self.root / "addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructureServer.java"
        workshop = self.root / "addon/src/main/java/com/huntersandgates/society/commerce/WorkshopCityFurnishing.java"
        for path in (city, workshop):
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text("class Production {}", encoding="utf-8")
        self.assertEqual(self.coverage()["status"], "fail", "Combined production requires the fixture source")
        (self.sources / "NativeSocietyWorkshopCityGameTests.java").write_text(
            '@GameTest(template="empty") public static void actualCityWorkshop(GameTestHelper helper) {}',
            encoding="utf-8")
        result = self.coverage()
        self.assertEqual(result["status"], "fail")
        self.assertEqual(result["domains"]["workshop_city"]["missing"], ["actualcityworkshop"])
        self.report(self.native, self.native_names + ["actualcityworkshop"])
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        self.assertEqual(result["domains"]["workshop_city"]["passed"], 1)
        self.result.write_text(json.dumps({"society_coverage": result}), encoding="utf-8")
        self.assertEqual(release.verified_society_results(self.root)["workshop_city"], 1)
        self.report(self.native, self.native_names + ["actualcityworkshop"] * 2)
        self.assertEqual(self.coverage()["status"], "fail")

    def test_missing_sources_and_invalid_xml_fail_closed(self):
        self.native.write_text("<broken")
        self.assertEqual(self.coverage()["status"], "fail")
        (self.sources / (evidence.SOCIETY_TESTS["guild"] + ".java")).unlink()
        self.assertEqual(self.coverage()["status"], "fail")

    def test_packaging_rechecks_actual_xml_and_exact_recorded_summary(self):
        for value in (None, {"status": "pass"}, deepcopy(self.coverage())):
            if isinstance(value, dict) and "domains" in value:
                value["domains"]["civic"]["passed"] = 999
            self.result.write_text(json.dumps({"society_coverage": value}))
            with self.subTest(value=value), self.assertRaises(release.ReleaseError):
                release.verified_society_results(self.root)
        (self.root / evidence.SOCIETY_SOURCE).unlink()
        self.assertIsNone(release.verified_society_results(self.root), "Older synthetic release fixtures remain applicable without production services")

    def test_collector_records_domain_counts_from_the_actual_native_reports(self):
        for source, directory in ((self.native, "gametest-world"), (self.absent, "gametest-without-society")):
            target = self.root / "addon/build" / directory / "gametest-results.xml"
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, target)
        with contextlib.redirect_stdout(io.StringIO()):
            collected = evidence.collect(self.root)
        self.assertEqual(collected["society_coverage"]["status"], "pass")
        self.assertEqual(collected["society_coverage"]["domains"]["guild"]["passed"], 2)
        verified = release.verified_society_results(self.root)
        self.assertEqual(verified["wire_without_optional_society"], 2)
        self.assertEqual(verified["tournament"], 2)
        self.assertEqual(verified["tournament_sponsorship"], 2)
        self.assertEqual(verified["tournament_suppression"], 2)
        self.assertEqual(verified["tournament_suppression_without_optional_society"], 2)


class NativeObservationRetentionTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.build = self.root / "addon/build"
        self.source = self.build / "gametest-world/logs/latest.log"
        self.source.parent.mkdir(parents=True)
        self.target = self.root / "observations.log"
        self.source_commit = "a" * 40

    def test_original_weapon_bytes_and_counters_survive_complete_wallet_capture(self):
        weapons = [b'[native] HG_NATIVE_WEAPON_FUNDS {"id":"original-uuid","gold":17}\r\n',
                   b'[native] HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE stage=buy type=RuntimeException\n']
        snapshots = [b'[native] HG_NATIVE_ARTIFACT_WALLET {"sample":' + str(index).encode()
                     + b',"id":"original-uuid","gold":17}\n' for index in range(192)]
        faults = [b'[native] HG_NATIVE_ARTIFACT_WALLET_OBSERVER_FAILURE fault-' + str(index).encode()
                  + b'\n' for index in range(16)]
        controls = [b'[native] HG_NATIVE_ARTIFACT_WALLET_CONTROL {"stage":"begin"}\n',
                    b'[native] HG_NATIVE_ARTIFACT_WALLET_CONTROL {"stage":"end"}\n']
        summary = b'[native] HG_NATIVE_ARTIFACT_WALLET_SUMMARY {"snapshots":192,"observer_failure_count":16}\n'
        wallet = controls[:1] + snapshots + faults + controls[1:] + [summary]
        raw = b'unrelated\n' + weapons[0] + b''.join(wallet[:100]) + weapons[1] + b''.join(wallet[100:])
        self.source.write_bytes(raw)
        weapon_report = evidence.retain_weapon_funds(self.source, self.target)
        self.assertEqual(self.target.read_bytes(), b''.join(weapons))
        self.assertEqual(weapon_report, {
            "source": str(self.source), "source_present": True,
            "limits": {"scan_bytes": 128 * 1024 * 1024, "line_bytes": 32768,
                       "retained_bytes": 256 * 1024, "retained_lines": 64},
            "source_bytes": len(raw), "scanned_bytes": len(raw), "matched_lines": 2,
            "retained_lines": 2, "retained_bytes": sum(map(len, weapons)),
            "oversized_matches_dropped": 0, "capacity_matches_dropped": 0,
            "partial_line_dropped": False, "scan_limit_reached": False,
        })
        destination = self.root / "wallet-evidence"
        result = evidence.retain_artifact_wallet_observations(self.build, destination, self.source_commit)
        retained = destination / 'full-artifact-wallet-observations.log'
        self.assertEqual(retained.read_bytes(), b''.join(wallet))
        self.assertEqual(result["source_commit"], self.source_commit)
        self.assertEqual(result["profiles"]["full"]["matched_lines"], 211)
        self.assertEqual(result["profiles"]["full"]["retained_lines"], 211)
        self.assertEqual(result["profiles"]["full"]["retained_sha256"], hashlib.sha256(b''.join(wallet)).hexdigest())
        self.assertEqual(result["markers"], [marker.decode("ascii") for marker in evidence.ARTIFACT_WALLET_MARKERS])
        self.assertFalse(result["profiles"]["without-society"]["source_present"])
        self.assertEqual(json.loads((destination / 'artifact-wallet-retention.json').read_text()), result)
        self.assertFalse((destination / 'result.json').exists())
        self.assertEqual(self.target.read_bytes(), b''.join(weapons))

    def test_bounded_reader_reports_oversize_and_both_capacity_limits(self):
        lines = [b'HG_NATIVE_ARTIFACT_WALLET ' + label + b'\n' for label in (b'A', b'B', b'C')]
        oversized = b'HG_NATIVE_ARTIFACT_WALLET ' + b'x' * 129 + b'\n'
        raw = lines[0] + oversized + lines[1] + lines[2]
        self.source.write_bytes(raw)
        for capacity, kept, dropped in (({"retained_bytes": 4096, "retained_lines": 2}, 2, 1),
                                        ({"retained_bytes": 2 * len(lines[0]) - 1, "retained_lines": 10}, 1, 2)):
            with self.subTest(capacity=capacity):
                limits = {"scan_bytes": 4096, "line_bytes": 128, **capacity}
                report = evidence.retain_native_observations(self.source, self.target,
                    markers=evidence.ARTIFACT_WALLET_MARKERS, limits=limits)
                self.assertEqual(self.target.read_bytes(), b''.join(lines[:kept]))
                self.assertEqual(report["source_bytes"], len(raw))
                self.assertEqual(report["scanned_bytes"], len(raw))
                self.assertEqual(report["matched_lines"], 4)
                self.assertEqual(report["retained_lines"], kept)
                self.assertEqual(report["retained_bytes"], sum(map(len, lines[:kept])))
                self.assertEqual(report["oversized_matches_dropped"], 1)
                self.assertEqual(report["capacity_matches_dropped"], dropped)
                self.assertFalse(report["partial_line_dropped"])
                self.assertFalse(report["scan_limit_reached"])

    def test_scan_cut_partial_record_is_not_an_unterminated_complete_eof_record(self):
        first = b'HG_NATIVE_ARTIFACT_WALLET {"sample":1}\n'
        second = b'HG_NATIVE_ARTIFACT_WALLET_SUMMARY {"note":"\xf0\x9f\x9a\x82"}\n'
        raw = first + second + b'unscanned suffix\n'
        self.source.write_bytes(raw)
        limit = len(first) + second.index(b'\xf0') + 1
        limits = {"scan_bytes": limit, "line_bytes": 128, "retained_bytes": 1024, "retained_lines": 10}
        report = evidence.retain_native_observations(self.source, self.target,
            markers=evidence.ARTIFACT_WALLET_MARKERS, limits=limits)
        self.assertEqual(self.target.read_bytes(), first)
        self.assertEqual(report["scanned_bytes"], limit)
        self.assertEqual(report["source_bytes"], len(raw))
        self.assertEqual(report["matched_lines"], 1)
        self.assertTrue(report["partial_line_dropped"])
        self.assertTrue(report["scan_limit_reached"])
        original_eof = first + second.rstrip(b'\n')
        self.source.write_bytes(original_eof)
        report = evidence.retain_native_observations(self.source, self.target,
            markers=evidence.ARTIFACT_WALLET_MARKERS, limits={**limits, "scan_bytes": 1024})
        self.assertEqual(self.target.read_bytes(), original_eof)
        self.assertEqual(report["matched_lines"], 2)
        self.assertFalse(report["partial_line_dropped"])
        self.assertFalse(report["scan_limit_reached"])

    def test_missing_capture_removes_stale_records_without_manufacturing_summary(self):
        original = b'HG_NATIVE_ARTIFACT_WALLET_CONTROL {"mode":"original-control"}\n'
        self.source.write_bytes(original + b'HG_NATIVE_ARTIFACT_WALLET_FAKE ignored\n')
        destination = self.root / 'wallet-evidence'
        result = evidence.retain_artifact_wallet_observations(self.build, destination, self.source_commit)
        target = destination / 'full-artifact-wallet-observations.log'
        self.assertEqual(target.read_bytes(), original)
        self.assertEqual(result["profiles"]["full"]["retained_lines"], 1)
        self.assertNotIn(b'HG_NATIVE_ARTIFACT_WALLET_SUMMARY ', target.read_bytes())
        self.source.unlink()
        result = evidence.retain_artifact_wallet_observations(self.build, destination, None)
        self.assertFalse(target.exists())
        self.assertIsNone(result["source_commit"])
        self.assertFalse(result["profiles"]["full"]["source_present"])
        self.assertEqual(result["profiles"]["full"]["scanned_bytes"], 0)
        self.assertEqual(result["profiles"]["full"]["retained_lines"], 0)
        self.assertIsNone(result["profiles"]["full"]["retained_file"])
        self.assertIsNone(result["profiles"]["full"]["retained_sha256"])
        self.assertNotIn("status", result)
        self.assertFalse((destination / 'result.json').exists())

    def test_main_collector_retains_original_wallet_bytes_past_whole_log_limit(self):
        original = (b'HG_NATIVE_ARTIFACT_WALLET_CONTROL {"mode":"recorded"}\n'
                    b'HG_NATIVE_ARTIFACT_WALLET_SUMMARY {"snapshots":0,"logging_unavailable":false}\n')
        with self.source.open('wb') as stream:
            stream.seek(16 * 1024 * 1024)
            stream.write(b'\n' + original)
        with patch.dict(os.environ, {"GITHUB_SHA": self.source_commit}), contextlib.redirect_stdout(io.StringIO()):
            result = evidence.collect(self.root)
        output = self.root / 'test-results/powers'
        self.assertFalse((output / 'gametest-world/logs/latest.log').exists())
        retained = output / 'native-observations/full-artifact-wallet-observations.log'
        self.assertEqual(retained.read_bytes(), original)
        metadata = json.loads((output / 'native-observations/artifact-wallet-retention.json').read_text())
        self.assertEqual(metadata["source_commit"], self.source_commit)
        self.assertEqual(metadata["profiles"]["full"]["source_bytes"], self.source.stat().st_size)
        self.assertEqual(metadata["profiles"]["full"]["scanned_bytes"], self.source.stat().st_size)
        self.assertEqual(metadata["profiles"]["full"]["retained_sha256"], hashlib.sha256(original).hexdigest())
        self.assertEqual(result["native_integration"]["status"], "not_run")
        self.assertEqual(result["without_optional_society"]["status"], "not_run")
        self.assertNotIn("artifact_wallet", result)


if __name__ == "__main__":
    unittest.main()
