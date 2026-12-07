from copy import deepcopy
import contextlib
import io
import json
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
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

    def test_municipal_rain_requires_each_actual_annotated_case(self):
        domain = "municipal_rain"
        original = Path(__file__).resolve().parents[1] / "addon/src/gameTest/java/com/huntersandgates/test" / (evidence.SOCIETY_TESTS[domain] + ".java")
        shutil.copyfile(original, self.sources / original.name)
        required = evidence.society_methods(self.root)[domain]
        self.assertEqual(len(required), 2)
        other = [name for name in self.native_names if name not in self.methods[domain]]
        for missing in required:
            with self.subTest(missing=missing):
                self.report(self.native, other + [name for name in required if name != missing] +
                            ["unrelated_native_" + str(i) for i in range(100)])
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"][domain]["missing"], [missing])
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)
        self.report(self.native, other + required)
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        self.result.write_text(json.dumps({"society_coverage": result}), encoding="utf-8")
        self.assertEqual(release.verified_society_results(self.root)[domain], len(required))

    def test_municipal_bucket_return_requires_each_actual_annotated_case(self):
        domain = "municipal_bucket_return"
        original = Path(__file__).resolve().parents[1] / "addon/src/gameTest/java/com/huntersandgates/test" / (evidence.SOCIETY_TESTS[domain] + ".java")
        shutil.copyfile(original, self.sources / original.name)
        required = evidence.society_methods(self.root)[domain]
        self.assertEqual(len(required), 4)
        other = [name for name in self.native_names if name not in self.methods[domain]]
        for missing in required:
            with self.subTest(missing=missing):
                self.report(self.native, other + [name for name in required if name != missing] +
                            ["unrelated_native_" + str(i) for i in range(100)])
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"][domain]["missing"], [missing])
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)
        self.report(self.native, other + required)
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        self.result.write_text(json.dumps({"society_coverage": result}), encoding="utf-8")
        self.assertEqual(release.verified_society_results(self.root)[domain], len(required))

    def test_municipal_reserve_requires_each_actual_annotated_case(self):
        domain = "municipal_reserve"
        original = Path(__file__).resolve().parents[1] / "addon/src/gameTest/java/com/huntersandgates/test" / (evidence.SOCIETY_TESTS[domain] + ".java")
        shutil.copyfile(original, self.sources / original.name)
        required = evidence.society_methods(self.root)[domain]
        self.assertEqual(len(required), 4)
        other = [name for name in self.native_names if name not in self.methods[domain]]
        for missing in required:
            with self.subTest(missing=missing):
                self.report(self.native, other + [name for name in required if name != missing] +
                            ["unrelated_native_" + str(i) for i in range(100)])
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"][domain]["missing"], [missing])
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)
        self.report(self.native, other + required)
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        self.result.write_text(json.dumps({"society_coverage": result}), encoding="utf-8")
        self.assertEqual(release.verified_society_results(self.root)[domain], len(required))

    def test_municipal_water_exchange_requires_each_actual_annotated_case(self):
        self.assert_actual_domain_required("municipal_water_exchange", 3)

    def test_municipal_furnace_custody_requires_each_actual_annotated_case(self):
        self.assert_actual_domain_required("municipal_furnace_custody", 5)

    def test_municipal_building_production_requires_each_actual_annotated_case(self):
        self.assert_actual_domain_required("municipal_building_production", 5)

    def test_municipal_mixed_building_production_requires_each_actual_annotated_case(self):
        self.assert_actual_domain_required("municipal_mixed_building_production", 8)

    def test_municipal_building_smelting_requires_each_actual_annotated_case(self):
        self.assert_actual_domain_required("municipal_building_smelting", 8)

    def test_municipal_development_raw_requires_each_actual_annotated_case(self):
        self.assert_actual_domain_required("municipal_development_raw", 10)

    def test_municipal_water_requires_each_actual_annotated_case(self):
        self.assert_actual_domain_required("municipal_water", 4)

    def test_city_development_journey_requires_original_full_shop_case(self):
        self.assert_actual_domain_required("city_development_journey", 1)

    def test_city_development_entry_requires_each_actual_native_case(self):
        self.assert_actual_domain_required("city_development_entry", 4)

    def test_city_development_supplier_return_requires_actual_native_case(self):
        self.assert_actual_domain_required("city_development_supplier_return", 1)

    def test_city_development_raised_origin_requires_actual_native_case(self):
        self.assert_actual_domain_required("city_development_raised_origin", 1)

    def test_city_development_occupied_cell_requires_actual_native_case(self):
        self.assert_actual_domain_required("city_development_occupied_cell", 1)

    def assert_actual_domain_required(self, domain, count):
        original = Path(__file__).resolve().parents[1] / "addon/src/gameTest/java/com/huntersandgates/test" / (evidence.SOCIETY_TESTS[domain] + ".java")
        shutil.copyfile(original, self.sources / original.name)
        required = evidence.society_methods(self.root)[domain]
        self.assertEqual(len(required), count)
        other = [name for name in self.native_names if name not in self.methods[domain]]
        for missing in required:
            with self.subTest(missing=missing):
                self.report(self.native, other + [name for name in required if name != missing] +
                            ["unrelated_native_" + str(i) for i in range(100)])
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"][domain]["missing"], [missing])
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)
        self.report(self.native, other + required)
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        self.result.write_text(json.dumps({"society_coverage": result}), encoding="utf-8")
        self.assertEqual(release.verified_society_results(self.root)[domain], len(required))

    def test_a_missing_domain_or_one_missing_regression_fails(self):
        for omitted in ([self.methods["civic"][0]], self.methods["civic"]):
            with self.subTest(omitted=omitted):
                self.report(self.native, [name for name in self.native_names if name not in omitted])
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"]["civic"]["missing"], omitted)
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_city_service_discovery_requires_each_actual_annotated_native_case(self):
        self.assert_actual_suite_required("city_service_discovery")

    def test_workshop_pickup_requires_each_actual_annotated_native_case(self):
        self.assert_actual_suite_required("workshop_pickup")

    def test_city_property_exit_requires_each_actual_annotated_native_case(self):
        self.assert_actual_suite_required("city_property_exit")

    def assert_actual_suite_required(self, domain):
        name = evidence.SOCIETY_TESTS[domain] + ".java"
        original = Path(__file__).resolve().parents[1] / "addon/src/gameTest/java/com/huntersandgates/test" / name
        shutil.copyfile(original, self.sources / name)
        required = evidence.society_methods(self.root)[domain]
        other = [name for name in self.native_names if name not in self.methods[domain]]
        unrelated = ["unrelated_native_case_" + str(i) for i in range(100)]
        for missing in required:
            with self.subTest(missing=missing):
                self.report(self.native, other + [name for name in required if name != missing] + unrelated)
                result = self.coverage()
                self.assertEqual(result["status"], "fail")
                self.assertEqual(result["domains"][domain]["missing"], [missing])
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)
        self.report(self.native, other + required)
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        self.result.write_text(json.dumps({"society_coverage": result}), encoding="utf-8")
        self.assertEqual(release.verified_society_results(self.root)[domain], len(required))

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


if __name__ == "__main__":
    unittest.main()
