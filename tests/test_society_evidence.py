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
from unittest import mock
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


class NativeFixtureRetentionTests(unittest.TestCase):
    COMMIT = "1" * 40

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.output = self.root / "test-results/powers"

    def tearDown(self):
        self.temp.cleanup()

    def write(self, relative, data=b"{}", profile="gametest-world"):
        path = self.root / "addon/build" / profile / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return path

    def retain(self):
        return evidence.retain_native_fixtures(self.root, self.output, self.COMMIT)

    def originals(self, profile="full"):
        return self.output / "original-native-fixtures" / profile

    def entries(self, result, profile="full"):
        return {entry["path"]: entry for entry in result["profiles"][profile]["files"]}

    def test_housing_above_old_sixteen_mib_limit_keeps_exact_original_bytes_and_hash(self):
        data = b'{\r\n"body_uuid":"12345678-1234-1234-1234-123456789abc","padding":"' + b"x" * (16 * 1024 * 1024) + b'"}\r\n'
        relative = "housing-journey-evidence/full-house-occupancy.json"
        self.write(relative, data)
        self.write("logs/latest.log", b"outside the original JSON allowlist")
        self.write("world/region/r.0.0.mca", b"not a diagnostic JSON")
        result = self.retain()
        self.assertEqual((self.originals() / relative).read_bytes(), data)
        self.assertEqual(self.entries(result)[relative], {
            "path": relative, "size_bytes": len(data), "status": "retained",
            "sha256": hashlib.sha256(data).hexdigest(),
        })
        self.assertEqual(result["source_commit"], self.COMMIT)
        self.assertEqual(result["limits"], {"file_bytes": 64 * 1024 * 1024,
                         "profile_bytes": 128 * 1024 * 1024, "profile_files": 128,
                         "profile_scan_entries": 1024})
        self.assertEqual(result["profiles"]["full"]["retained_bytes"], len(data))
        self.assertEqual(json.loads((self.output / "original-native-fixtures/retention.json").read_text()), result)
        self.assertFalse((self.originals() / "logs").exists())
        self.assertFalse((self.originals() / "world/region").exists())

    def test_file_size_boundary_is_inclusive_and_oversized_files_are_explicit(self):
        for name, size in (("a", 64), ("b", 65), ("c", 31)):
            self.write(f"housing-journey-evidence/{name}.json", b"x" * size)
        with mock.patch.object(evidence, "NATIVE_FIXTURE_FILE_BYTES", 64):
            result = self.retain()
        statuses = {Path(path).name: entry["status"] for path, entry in self.entries(result).items()}
        self.assertEqual(statuses, {"a.json": "retained", "b.json": "oversized", "c.json": "retained"})
        self.assertEqual(result["profiles"]["full"]["retained_bytes"], 95)
        self.assertFalse((self.originals() / "housing-journey-evidence/b.json").exists())

    def test_total_budget_spans_groups_and_is_independent_for_each_profile(self):
        for profile in ("gametest-world", "gametest-without-society"):
            self.write("work-cargo-recovery-evidence/original/a.json", b"a" * 6, profile)
            self.write("housing-journey-evidence/b.json", b"b" * 5, profile)
            self.write("world/development-custody-evidence/c.json", b"c" * 4, profile)
        with mock.patch.object(evidence, "NATIVE_FIXTURE_FILE_BYTES", 8), \
                mock.patch.object(evidence, "NATIVE_FIXTURE_TOTAL_BYTES", 10):
            result = self.retain()
        for profile in ("full", "without-society"):
            self.assertEqual(result["profiles"][profile]["retained_bytes"], 10)
            self.assertEqual(result["profiles"][profile]["retained_files"], 2)
            self.assertEqual(self.entries(result, profile)["housing-journey-evidence/b.json"]["status"], "total_limit")
            self.assertFalse((self.originals(profile) / "housing-journey-evidence/b.json").exists())

    def test_actual_one_hundred_twenty_eight_file_cap_is_enforced(self):
        for index in range(129):
            self.write(f"housing-journey-evidence/{index:03}.json")
        result = self.retain()
        self.assertEqual(result["profiles"]["full"]["retained_files"], 128)
        self.assertEqual(len(list(self.originals().rglob("*.json"))), 128)
        self.assertEqual(self.entries(result)["housing-journey-evidence/128.json"]["status"], "file_count_limit")

    def test_discovery_and_omission_manifest_are_bounded_and_truncation_is_explicit(self):
        for index in range(20):
            self.write(f"housing-journey-evidence/{index:03}.json")
        self.write("development-journey-evidence/not-scanned.json")
        with mock.patch.object(evidence, "NATIVE_FIXTURE_SCAN_ENTRIES", 10), \
                mock.patch.object(evidence, "NATIVE_FIXTURE_FILES", 2):
            result = self.retain()
        full = result["profiles"]["full"]
        self.assertEqual(full["scanned_entries"], 10)
        self.assertTrue(full["discovery_truncated"])
        self.assertEqual(len(full["files"]), 10)
        self.assertEqual(full["retained_files"], 2)
        groups = {group["directory"]: group for group in full["groups"]}
        for directory in ("housing-journey-evidence", "development-journey-evidence"):
            self.assertEqual(groups[directory]["status"], "scan_limit")
            self.assertEqual(groups[directory]["omitted_paths"], "unknown")
        self.assertFalse((self.originals() / "development-journey-evidence/not-scanned.json").exists())

    def test_missing_groups_and_file_directory_and_ancestor_symlinks_are_reported(self):
        outside = self.root / "outside"
        outside.mkdir()
        (outside / "secret.json").write_bytes(b"must not be copied")
        normal = self.write("housing-journey-evidence/original.json")
        (normal.parent / "linked.json").symlink_to(outside / "secret.json")
        (normal.parent / "dangling.json").symlink_to(outside / "absent.json")
        source = normal.parent.parent
        (source / "development-journey-evidence").symlink_to(outside, target_is_directory=True)
        (source / "world").symlink_to(outside, target_is_directory=True)
        cargo = source / "work-cargo-recovery-evidence"
        cargo.mkdir()
        (cargo / "linked-run").symlink_to(outside, target_is_directory=True)
        result = self.retain()
        self.assertEqual(result["profiles"]["full"]["retained_files"], 1)
        for path in ("housing-journey-evidence/linked.json", "housing-journey-evidence/dangling.json",
                     "work-cargo-recovery-evidence/linked-run"):
            self.assertEqual(self.entries(result)[path]["status"], "symlink")
        groups = {group["directory"]: group["status"] for group in result["profiles"]["full"]["groups"]}
        self.assertEqual(groups["development-journey-evidence"], "symlink")
        self.assertEqual(groups["world/development-custody-evidence"], "symlink")
        self.assertEqual(groups["work-cargo-retry-evidence"], "missing")
        self.assertTrue(all(group["status"] == "missing" for group in result["profiles"]["without-society"]["groups"]))
        self.assertEqual([p.name for p in self.originals().rglob("*.json")], ["original.json"])

    def test_source_disappearing_after_discovery_is_an_explicit_missing_omission(self):
        path = self.write("development-journey-evidence/original.json")
        original_open = os.open

        def vanish(source, flags):
            Path(source).unlink()
            return original_open(source, flags)

        with mock.patch.object(evidence.os, "open", side_effect=vanish):
            result = self.retain()
        self.assertFalse(path.exists())
        self.assertEqual(self.entries(result)["development-journey-evidence/original.json"]["status"], "missing")
        self.assertEqual(result["profiles"]["full"]["retained_files"], 0)

    def test_rerun_removes_stale_originals_instead_of_exceeding_new_budget(self):
        path = self.write("housing-journey-evidence/old.json")
        self.retain()
        path.unlink()
        result = self.retain()
        self.assertFalse((self.originals() / "housing-journey-evidence/old.json").exists())
        self.assertEqual(result["profiles"]["full"]["retained_files"], 0)

    def test_collect_keeps_normal_scrubbed_xml_and_logs_beside_exact_json(self):
        xml = b'<testsuite><testcase name="native" classname="huntersgates:empty"/></testsuite>'
        self.write("gametest-results.xml", xml)
        self.write("logs/latest.log", b"password=private\n")
        relative = "housing-journey-evidence/original.json"
        data = b'{"body":"12345678-1234-1234-1234-123456789abc"}\r\n'
        self.write(relative, data)
        with mock.patch.dict(os.environ, {"GITHUB_SHA": self.COMMIT}), contextlib.redirect_stdout(io.StringIO()):
            result = evidence.collect(self.root)
        self.assertEqual(result["native_integration"], {"status": "pass", "tests": 1, "failed": 0, "skipped": 0})
        self.assertEqual((self.output / "gametest-world/gametest-results.xml").read_bytes(), xml)
        self.assertEqual((self.output / "gametest-world/logs/latest.log").read_text(), "password=[REDACTED]\n")
        self.assertEqual((self.output / "gametest-world" / relative).read_text(), '{"body":"[UUID]"}\n')
        self.assertEqual((self.originals() / relative).read_bytes(), data)
        self.assertEqual(result["original_native_fixtures"]["source_commit"], self.COMMIT)


if __name__ == "__main__":
    unittest.main()
