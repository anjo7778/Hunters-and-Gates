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
        self.intelligence_names = [name for domain in evidence.INTELLIGENCE_DOMAINS for name in self.methods[domain]]
        self.absent_names = (self.methods["wire"] + self.methods["tournament_suppression"]
                             + self.intelligence_names)
        self.native = self.root / "test-results/powers/gametest-world/gametest-results.xml"
        self.absent = self.root / "test-results/powers/gametest-without-society/gametest-results.xml"
        self.report(self.native, self.native_names)
        self.report(self.absent, self.absent_names)
        self.benchmark(self.native, heap=123456)
        self.benchmark(self.absent, heap=234567)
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

    @staticmethod
    def measurement(heap=123456):
        return {"schema": 1, "fixture": "native_monster_intelligence", "active_bodies": 16,
                "stored_fixture_identities": 2048, "target_invulnerable": True,
                "stored_records_join_world": False,
                "samples": [{"sophistication": sophistication, "retention": retention,
                             "sample_ticks": 40, "decision_budget": 4, "max_decisions": 4,
                             "max_deferred": 12, "served_bodies": 16, "max_first_service_ticks": 3,
                             "server_tick_nanos": {"mean": 10000, "p95": 20000, "max": 30000},
                             "cognition_tick_nanos": {"mean": 100, "p95": 200, "max": 300},
                             "stored_identities": 2048, "encoded_mind_bytes": 500000,
                             "native_nbt_bytes": 510000, "serialization_nanos": 10000,
                             "process_heap_used_bytes": heap}
                            for sophistication in ("BASIC", "ADVANCED", "REALISTIC", "EXTREME")
                            for retention in ("ENCOUNTER", "SHORT_TERM", "LONG_TERM", "LIFETIME")]}

    def benchmark(self, report, *, value=None, heap=123456):
        log = report.parent / "logs/latest.log"
        log.parent.mkdir(parents=True, exist_ok=True)
        log.write_text("[native] " + evidence.INTELLIGENCE_BENCHMARK_MARKER
                       + json.dumps(self.measurement(heap) if value is None else value) + "\n", encoding="utf-8")
        return log

    def test_every_current_domain_and_absent_wire_passes_exactly_once(self):
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        self.assertEqual(result["native_expected"], len(self.native_names))
        self.assertEqual(result["native_passed"], len(self.native_names))
        self.assertEqual(set(result["domains"]), set(evidence.SOCIETY_TESTS))
        self.assertEqual(result["without_optional_society"]["passed"], 2)
        self.assertEqual(result["tournament_suppression_without_optional_society"]["passed"], 2)
        self.assertEqual(result["monster_intelligence_without_optional_society"]["passed"], 16)
        self.assertEqual(result["monster_intelligence_benchmarks"]["status"], "pass")
        self.assertEqual(release.verified_society_results(self.root)["civic"], 2)

    def test_phase5_scope_includes_each_actual_native_suite(self):
        self.assertEqual(evidence.SOCIETY_TESTS["tournament"], "NativeSocietyTournamentGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["tournament_sponsorship"], "NativeSocietyTournamentSponsorshipGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["tournament_suppression"], "TournamentSuppressionGameTests")

    def test_intelligence_scope_requires_each_actual_native_holder(self):
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence"], "NativeMonsterIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_adapters"], "NativeSlrIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_summons"], "NativeOwnedSummonIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_hunters"], "NativeSocietyHunterIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_dungeons"], "NativeDungeonIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_continuity"], "NativeSocietyContinuityIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_budget"], "NativeBudgetIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_dormant"], "NativeDormantIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_perception"], "NativePerceptionIntelligenceGameTests")
        self.assertEqual(evidence.SOCIETY_TESTS["monster_intelligence_lifecycle"], "NativeLifecycleIntelligenceGameTests")
        self.assertEqual(evidence.INTELLIGENCE_DOMAINS,
                         ("monster_intelligence", "monster_intelligence_adapters", "monster_intelligence_summons",
                          "monster_intelligence_dungeons", "monster_intelligence_budget", "monster_intelligence_dormant",
                          "monster_intelligence_perception", "monster_intelligence_lifecycle"))

    def test_missing_intelligence_case_fails_despite_unrelated_passing_cases(self):
        for domain in evidence.INTELLIGENCE_DOMAINS:
            with self.subTest(domain=domain):
                missing = self.methods[domain][0]
                unrelated = ["unrelated_monster_case_" + str(i) for i in range(100)]
                self.report(self.native, [name for name in self.native_names if name != missing] + unrelated)
                result = self.coverage()
                self.assertEqual(result["domains"][domain]["missing"], [missing])
                self.assertEqual(result["monster_intelligence_without_optional_society"]["status"], "pass")
                self.assertEqual(result["status"], "fail")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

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
                self.report(self.absent, names + self.methods["tournament_suppression"]
                            + self.intelligence_names, problem=problem)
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
                self.report(self.absent, names + self.methods["wire"]
                            + self.intelligence_names, problem=problem)
                result = self.coverage()
                self.assertEqual(result["native_passed"], len(self.native_names))
                self.assertEqual(result["without_optional_society"]["status"], "pass")
                self.assertEqual(result["without_optional_society"]["passed"], 2)
                self.assertEqual(result["tournament_suppression_without_optional_society"]["status"], "fail")
                self.assertEqual(result["status"], "fail")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_intelligence_requires_every_case_once_in_the_absence_profile(self):
        intelligence = self.intelligence_names
        controls = self.methods["wire"] + self.methods["tournament_suppression"]
        for names, problem in (([], None), (intelligence * 2, None),
                               (intelligence, "failure"), (intelligence, "error"), (intelligence, "skipped")):
            with self.subTest(names=names, problem=problem):
                self.report(self.absent, names + controls, problem=problem)
                result = self.coverage()
                self.assertEqual(result["domains"]["monster_intelligence"]["status"], "pass")
                self.assertEqual(result["without_optional_society"]["status"], "pass")
                self.assertEqual(result["tournament_suppression_without_optional_society"]["status"], "pass")
                self.assertEqual(result["monster_intelligence_without_optional_society"]["status"], "fail")
                self.assertEqual(result["status"], "fail")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_adapter_cases_cannot_disappear_from_absence_when_other_controls_pass(self):
        missing = self.methods["monster_intelligence_adapters"][0]
        self.report(self.absent, [name for name in self.absent_names if name != missing])
        result = self.coverage()
        self.assertEqual(result["domains"]["monster_intelligence_adapters"]["status"], "pass")
        self.assertEqual(result["without_optional_society"]["status"], "pass")
        self.assertEqual(result["tournament_suppression_without_optional_society"]["status"], "pass")
        self.assertEqual(result["monster_intelligence_without_optional_society"]["missing"], [missing])
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)

    def test_optional_hunter_owner_requires_full_native_evidence_but_not_absence_cases(self):
        result = self.coverage()
        self.assertEqual(result["status"], "pass")
        for domain in ("monster_intelligence_hunters", "monster_intelligence_continuity"):
            with self.subTest(domain=domain):
                self.assertFalse(set(self.methods[domain]).intersection(self.absent_names))
                missing = self.methods[domain][0]
                self.report(self.native, [name for name in self.native_names if name != missing])
                result = self.coverage()
                self.assertEqual(result["domains"][domain]["missing"], [missing])
                self.assertEqual(result["monster_intelligence_without_optional_society"]["status"], "pass")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_new_intelligence_regression_requires_fresh_native_and_absence_xml(self):
        path = self.sources / (evidence.SOCIETY_TESTS["monster_intelligence"] + ".java")
        path.write_text(path.read_text().removesuffix("}") +
                       "@GameTest(template=\"empty\") public static void newLearningRegression(GameTestHelper helper) {}\n}")
        self.report(self.native, self.native_names + ["newlearningregression"])
        result = self.coverage()
        self.assertEqual(result["domains"]["monster_intelligence"]["status"], "pass")
        self.assertEqual(result["monster_intelligence_without_optional_society"]["missing"], ["newlearningregression"])
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)
        self.report(self.absent, self.absent_names + ["newlearningregression"])
        self.result.write_text(json.dumps({"society_coverage": self.coverage()}), encoding="utf-8")
        self.assertEqual(release.verified_society_results(self.root)["monster_intelligence"], 3)
        self.assertEqual(self.coverage()["monster_intelligence_without_optional_society"]["passed"], 17)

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

    def test_benchmark_requires_both_profile_logs_despite_complete_passing_xml(self):
        for report, profile in ((self.native, "full"), (self.absent, "without_optional_society")):
            with self.subTest(profile=profile):
                log = report.parent / "logs/latest.log"
                original = log.read_text()
                log.unlink()
                result = self.coverage()
                self.assertEqual(result["native_passed"], len(self.native_names))
                self.assertEqual(result["monster_intelligence_without_optional_society"]["status"], "pass")
                self.assertEqual(result["monster_intelligence_benchmarks"]["profiles"][profile]["status"], "fail")
                self.assertEqual(result["status"], "fail")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)
                log.write_text(original)

    def test_benchmark_rejects_missing_or_duplicate_configuration_and_nonphysical_scope(self):
        mutations = [lambda value: value.update(schema=2),
                     lambda value: value.update(active_bodies=15),
                     lambda value: value.update(stored_fixture_identities=2047),
                     lambda value: value.update(target_invulnerable=False),
                     lambda value: value.update(stored_records_join_world=True),
                     lambda value: value["samples"].pop(),
                     lambda value: value["samples"].__setitem__(1, deepcopy(value["samples"][0])),
                     lambda value: value["samples"][0].update(sophistication="UNMEASURED"),
                     lambda value: value["samples"][0].update(retention=[])]
        for index, mutate in enumerate(mutations):
            with self.subTest(index=index):
                value = self.measurement()
                mutate(value)
                self.benchmark(self.native, value=value)
                self.assertEqual(self.coverage()["status"], "fail")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_benchmark_rejects_budget_starvation_empty_measurements_and_false_sizes(self):
        invalid = {"sample_ticks": 0, "decision_budget": 128, "max_decisions": 5,
                   "max_deferred": 0, "served_bodies": 15, "max_first_service_ticks": 41,
                   "stored_identities": 2047, "encoded_mind_bytes": 32_000_001,
                   "native_nbt_bytes": 499999, "serialization_nanos": 0,
                   "process_heap_used_bytes": -1,
                   "server_tick_nanos": {"mean": 0, "p95": 5, "max": 10},
                   "cognition_tick_nanos": {"mean": 1, "p95": 20, "max": 10}}
        for key, value in [*invalid.items(), ("max_decisions", True), ("serialization_nanos", float("nan"))]:
            with self.subTest(key=key, value=value):
                benchmark = self.measurement()
                benchmark["samples"][0][key] = value
                self.benchmark(self.absent, value=benchmark)
                self.assertEqual(self.coverage()["status"], "fail")
                with self.assertRaises(release.ReleaseError):
                    release.verified_society_results(self.root)

    def test_benchmark_rejects_malformed_duplicate_and_oversized_markers(self):
        valid = "[native] " + evidence.INTELLIGENCE_BENCHMARK_MARKER + json.dumps(self.measurement()) + "\n"
        for content in ("unrelated success\n", evidence.INTELLIGENCE_BENCHMARK_MARKER + "{invalid\n",
                        valid + valid, valid + evidence.INTELLIGENCE_BENCHMARK_MARKER + "{invalid\n",
                        evidence.INTELLIGENCE_BENCHMARK_MARKER + " " * 65537):
            with self.subTest(length=len(content)):
                (self.native.parent / "logs/latest.log").write_text(content)
                self.assertEqual(self.coverage()["status"], "fail")

    def test_benchmark_records_timing_without_inventing_machine_speed_limits(self):
        benchmark = self.measurement()
        for row in benchmark["samples"]:
            row["server_tick_nanos"] = {"mean": 10**12, "p95": 10**13, "max": 10**14}
            row["cognition_tick_nanos"] = {"mean": 10**11, "p95": 10**12, "max": 10**13}
            row["serialization_nanos"] = 10**14
        self.assertEqual(evidence.validate_intelligence_benchmark(benchmark), [])

    def test_collector_records_domain_counts_from_the_actual_native_reports(self):
        for source, directory in ((self.native, "gametest-world"), (self.absent, "gametest-without-society")):
            target = self.root / "addon/build" / directory / "gametest-results.xml"
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, target)
            shutil.copytree(source.parent / "logs", target.parent / "logs")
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
        self.assertEqual(verified["monster_intelligence"], 2)
        self.assertEqual(verified["monster_intelligence_adapters"], 2)
        self.assertEqual(verified["monster_intelligence_summons"], 2)
        self.assertEqual(verified["monster_intelligence_hunters"], 2)
        self.assertEqual(verified["monster_intelligence_dungeons"], 2)
        self.assertEqual(verified["monster_intelligence_continuity"], 2)
        self.assertEqual(verified["monster_intelligence_budget"], 2)
        self.assertEqual(verified["monster_intelligence_dormant"], 2)
        self.assertEqual(verified["monster_intelligence_perception"], 2)
        self.assertEqual(verified["monster_intelligence_lifecycle"], 2)
        self.assertEqual(collected["society_coverage"]["monster_intelligence_without_optional_society"]["passed"], 16)
        for profile, heap in (("full", 123456), ("without_optional_society", 234567)):
            artifact = json.loads((self.result.parent / ("intelligence-benchmark-" + profile + ".json")).read_text())
            self.assertEqual(artifact["profile"], profile)
            self.assertEqual(artifact["samples"][0]["process_heap_used_bytes"], heap)
        self.benchmark(self.absent, heap=345678)
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)
        (self.root / "addon/build/gametest-without-society/logs/latest.log").write_text("no measurement\n")
        with contextlib.redirect_stdout(io.StringIO()):
            failed = evidence.collect(self.root)
        self.assertEqual(failed["society_coverage"]["status"], "fail")
        self.assertTrue((self.result.parent / "intelligence-benchmark-full.json").is_file())
        self.assertFalse((self.result.parent / "intelligence-benchmark-without_optional_society.json").exists())



    def test_oversized_original_benchmark_is_retained_and_revalidated_without_full_log(self):
        for source, directory in ((self.native, "gametest-world"), (self.absent, "gametest-without-society")):
            target = self.root / "addon/build" / directory / "gametest-results.xml"
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, target)
            shutil.copytree(source.parent / "logs", target.parent / "logs")
        original = self.root / "addon/build/gametest-world/logs/latest.log"
        marker = original.read_bytes()
        with original.open("ab") as stream:
            for _ in range(17000):
                stream.write(b"x" * 1023 + b"\n")
        self.assertGreater(original.stat().st_size, evidence.WHOLE_LOG_BYTES)
        with contextlib.redirect_stdout(io.StringIO()):
            collected = evidence.collect(self.root)
        self.assertEqual(collected["society_coverage"]["status"], "pass")
        copied = self.native.parent / "logs/latest.log"
        extract = copied.with_name(evidence.BENCHMARK_EXTRACT)
        self.assertFalse(copied.exists())
        self.assertTrue(extract.is_file())
        saved = extract.read_bytes()
        receipt = json.loads(saved)
        self.assertEqual(receipt["original_log_bytes"], original.stat().st_size)
        self.assertEqual(receipt["marker_text"], marker.decode().split("[native] ", 1)[1])
        self.assertEqual(release.verified_society_results(self.root)["civic"], 2)
        extract.write_text(json.dumps({**receipt, "original_log_sha256": "0" * 64}))
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)
        extract.write_bytes(saved)
        extract.unlink()
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)
        extract.write_bytes(saved)
        with original.open("ab") as stream:
            stream.write(marker)
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)
        original.unlink()
        with self.assertRaises(release.ReleaseError):
            release.verified_society_results(self.root)
        with contextlib.redirect_stdout(io.StringIO()):
            failed = evidence.collect(self.root)
        self.assertEqual(failed["society_coverage"]["status"], "fail")
        self.assertFalse(extract.exists())

    def test_failure_summary_retains_scrubbed_bounded_assertions_without_changing_counts(self):
        root = ET.Element("testsuite")
        for index in range(18):
            case = ET.SubElement(root, "testcase", name="case_" + str(index),
                                 classname="huntersgates:empty")
            if index == 0:
                ET.SubElement(case, "failure", message="Expected last-seen navigation; secret=hidden-value")
            elif index == 1:
                ET.SubElement(case, "error").text = "Native path error " + "x" * 2000
            else:
                ET.SubElement(case, "failure", message="failure_" + str(index))
        ET.SubElement(root, "testcase", name="passed", classname="huntersgates:empty")
        ET.SubElement(ET.SubElement(root, "testcase", name="skipped"), "skipped")
        ET.ElementTree(root).write(self.native, encoding="utf-8")
        result = evidence.counts([self.native])
        self.assertEqual({key: result[key] for key in ("status", "tests", "failed", "skipped")},
                         {"status": "fail", "tests": 20, "failed": 18, "skipped": 1})
        details = result["failure_details"]
        self.assertEqual(len(details), 16)
        self.assertEqual(result["failure_details_omitted"], 2)
        self.assertEqual(details[0], {"test": "case_0", "classname": "huntersgates:empty",
                                     "kind": "failure",
                                     "message": "Expected last-seen navigation; secret=[REDACTED]"})
        self.assertEqual(details[1]["kind"], "error")
        self.assertTrue(details[1]["message"].startswith("Native path error "))
        self.assertEqual(len(details[1]["message"]), 1500)
        self.assertEqual(details[-1]["test"], "case_15")

    def test_failure_summary_preserves_pass_not_run_and_invalid_report_verdicts(self):
        self.assertEqual(evidence.counts([]), {"status": "not_run", "tests": 0, "failed": 0, "skipped": 0})
        self.report(self.native, ["passed"])
        self.assertEqual(evidence.counts([self.native]),
                         {"status": "pass", "tests": 1, "failed": 0, "skipped": 0})
        self.absent.write_text("<invalid", encoding="utf-8")
        self.report(self.native, ["failed"], problem="failure")
        result = evidence.counts([self.native, self.absent])
        self.assertEqual({key: result[key] for key in ("status", "tests", "failed", "skipped")},
                         {"status": "error", "tests": 1, "failed": 1, "skipped": 0})
        self.assertEqual(result["invalid_reports"], [self.absent.name])
        self.assertEqual(result["failure_details"][0]["message"], "")
        self.assertEqual(result["failure_details_omitted"], 0)


if __name__ == "__main__":
    unittest.main()
