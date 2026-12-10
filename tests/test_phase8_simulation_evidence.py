from copy import deepcopy
import contextlib
import io
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import phase8_simulation_evidence as evidence
import collect_addon_results as collector


SOURCE = "1" * 40
RUN = "cabc31ec-3a6e-4b14-8635-e23a97476059"


def inputs():
    begin = {"schema": 1, "fixture": evidence.FIXTURE, "run_id": RUN,
             "source_commit": SOURCE, "started_epoch_ms": 1000}
    summary = {"samples": 256, "p50Nanos": 20, "p95Nanos": 40, "maxNanos": 60, "meanNanos": 30.0}
    regional = {"latest": {"gameTime": 9000, "mode": "NATIVE_SOCIETY", "status": "RUNNING",
                           "sweepStarted": False, "profilesProcessed": 16, "profilesRemaining": 10,
                           "citizensProcessed": 0, "citizensRemaining": 0, "citizenCount": 1073,
                           "observedCycle": 3, "completedCycle": 3, "workCycle": -1,
                           "sweepSetupNanos": 0, "reconciliationNanos": 20,
                           "countryAdvanceNanos": 10, "totalNanos": 50},
                "totalSamples": 1500, "reconciliationSoftOverruns": 2, "countryAdvanceSoftOverruns": 1,
                "reconciliationWorkSamples": 100, "countryAdvanceWorkSamples": 90,
                "sweepSetup": {**summary, "samples": 7}, "reconciliation": dict(summary),
                "countryAdvance": dict(summary), "total": dict(summary)}
    phase8 = {"schema": 1, "source_commit": SOURCE, "run_id": RUN,
              "started_epoch_ms": 1000, "measured_epoch_ms": 2000, "measured_game_time": 9000,
              "window_capacity": 256, "phase_soft_budget_nanos": 1_000_000,
              "regional_window_scope": "server_process_recent_executions",
              "independent_phase_windows": True,
              "regional_total_includes_native_daily_cycle": False,
              "regional_total_includes_player_registration": False,
              "country_advance_includes_opening_day_sort": True,
              "runtime": {"java_version": "21.0.1", "vm_name": "OpenJDK VM", "os_name": "Linux",
                          "os_arch": "amd64", "logical_processors": 4, "max_heap_bytes": 2**31},
              "regional": regional, "latest_cycle_lag": 0}
    benchmark = {"schema": 1, "fixture": evidence.FIXTURE, "loaded_hunters": 48,
                 "hostile_limit": 24, "offscreen_profiles": 1024, "warmup_ticks": 120,
                 "active_ticks": 1200, "sampled_active_ticks": 1199, "loaded_min": 48,
                 "loaded_max": 48, "country_profile_budget_per_tick": 16,
                 "max_country_registrations_per_tick": 16, "offscreen_country_citizens": 1024,
                 "loaded_country_citizens": 48, "loaded_uuid_and_country_location_proofs": 48,
                 "additional_forced_chunks": 0, "duplicate_presence_identities": 0,
                 "duplicate_country_identities": 0, "unearned_offscreen_outcomes": 0,
                 "npc_resource_refills": 0, "fabricated_guard_charge": False,
                 "native_daily_cycle_budgeted": False, "native_daily_cycle_ms": 10.0,
                 "warmup_ms": {"p50": 1.0, "p95": 2.0, "max": 3.0},
                 "active_ms": {"p50": 1.0, "p95": 2.0, "max": 3.0}, "phase8": phase8}
    xml = ET.Element("testsuite")
    ET.SubElement(xml, "testcase", name=evidence.CASE, classname="huntersgates:empty", time="70")
    return begin, benchmark, xml


def render(begin, benchmark):
    return "[INFO] " + evidence.BEGIN + json.dumps(begin) + "\n[INFO] " + evidence.MEASUREMENT + json.dumps(benchmark) + "\n"


class Phase8SimulationEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.begin, self.benchmark, self.xml = inputs()

    def validate(self, *, source=SOURCE, modified=3000, log=None):
        return evidence.validate(render(self.begin, self.benchmark) if log is None else log,
                                 ET.tostring(self.xml), source, xml_modified_ms=modified)

    def test_specific_native_baseline_stays_distinct_from_world_and_render_acceptance(self):
        result = self.validate()
        self.assertEqual(result["status"], "measured")
        self.assertEqual(result["source_commit"], SOURCE)
        self.assertFalse(result["whole_world_acceptance"])
        self.assertFalse(result["full_native_suite_acceptance"])
        self.assertFalse(result["rendered_client_measured"])
        self.assertIn("1,024", result["scope"])
        self.assertIn("can precede", result["regional_window_scope"])

    def test_missing_or_duplicate_marker_cannot_be_replaced_by_a_later_pass(self):
        log = render(self.begin, self.benchmark)
        for altered in (log.splitlines()[1], log.splitlines()[0], log + log,
                        log + evidence.MEASUREMENT + json.dumps(self.benchmark)):
            with self.subTest(altered=altered[:35]), self.assertRaises(ValueError):
                self.validate(log=altered)

    def test_exact_source_and_run_identity_are_required(self):
        for field, value in (("source_commit", "2" * 40), ("run_id", "other-run"), ("started_epoch_ms", 900)):
            with self.subTest(field=field):
                begin = dict(self.begin); begin[field] = value
                with self.assertRaises(ValueError):
                    self.validate(log=render(begin, self.benchmark))
        for source in (None, "local", "2" * 40, "1" * 39):
            with self.subTest(source=source), self.assertRaises(ValueError):
                self.validate(source=source)

    def test_stale_xml_and_reversed_markers_fail(self):
        with self.assertRaisesRegex(ValueError, "predates"):
            self.validate(modified=1999)
        with self.assertRaisesRegex(ValueError, "precedes"):
            self.validate(log="\n".join(reversed(render(self.begin, self.benchmark).splitlines())))

    def test_passing_log_cannot_override_missing_duplicate_failed_or_non_native_xml(self):
        for problem in ("missing", "duplicate", "failure", "error", "skipped", "class", "status"):
            self.xml = inputs()[2]
            case = self.xml[0]
            if problem == "missing": self.xml.remove(case)
            elif problem == "duplicate": self.xml.append(deepcopy(case))
            elif problem == "class": case.set("classname", "unit.Test")
            elif problem == "status": case.set("status", "pending")
            else: ET.SubElement(case, problem)
            with self.subTest(problem=problem), self.assertRaises(ValueError):
                self.validate()

    def test_wrong_cohort_and_silently_skipped_work_are_rejected(self):
        for field, value in (("loaded_hunters", 5000), ("offscreen_profiles", 0),
                             ("sampled_active_ticks", 30), ("max_country_registrations_per_tick", 17),
                             ("duplicate_presence_identities", 1), ("additional_forced_chunks", 1),
                             ("npc_resource_refills", 1), ("fabricated_guard_charge", True),
                             ("native_daily_cycle_budgeted", True)):
            self.benchmark = inputs()[1]; self.benchmark[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError): self.validate()

    def test_nonfinite_negative_bool_and_oversized_numbers_are_rejected(self):
        for value in (float("nan"), float("inf"), -1, True, 10**400):
            self.benchmark = inputs()[1]; self.benchmark["active_ms"]["max"] = value
            with self.subTest(value=str(value)[:20]), self.assertRaises(ValueError): self.validate()

    def test_duplicate_json_keys_are_rejected(self):
        log = render(self.begin, self.benchmark).replace('"source_commit": "' + SOURCE + '"',
                    '"source_commit": "' + SOURCE + '", "source_commit": "' + SOURCE + '"', 1)
        with self.assertRaisesRegex(ValueError, "Duplicate JSON"):
            self.validate(log=log)

    def test_nonfinite_unknown_diagnostics_cannot_bypass_validation(self):
        self.benchmark["extra_diagnostic"] = 1.0
        log = render(self.begin, self.benchmark).replace('"extra_diagnostic": 1.0',
                                                       '"extra_diagnostic": 1e309')
        with self.assertRaisesRegex(ValueError, "numeric observation"):
            self.validate(log=log)

    def test_phase_windows_cannot_claim_whole_world_or_native_day_timings(self):
        for key, value in (("regional_window_scope", "all_active_ticks"),
                           ("independent_phase_windows", False),
                           ("regional_total_includes_native_daily_cycle", True),
                           ("regional_total_includes_player_registration", True),
                           ("country_advance_includes_opening_day_sort", False)):
            self.benchmark = inputs()[1]; self.benchmark["phase8"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): self.validate()

    def test_invalid_window_percentiles_counts_and_bounds_fail(self):
        for key, value in (("samples", 257), ("samples", 0), ("p95Nanos", 100),
                           ("meanNanos", 61), ("p50Nanos", True)):
            self.benchmark = inputs()[1]
            self.benchmark["phase8"]["regional"]["total"][key] = value
            with self.subTest(key=key, value=value), self.assertRaises(ValueError): self.validate()

    def test_latest_native_readiness_budgets_duration_and_backlog_must_agree(self):
        for key, value in (("status", "WAITING_FOR_NATIVE"), ("profilesProcessed", 17),
                           ("citizensRemaining", -1), ("totalNanos", 29),
                           ("mode", "WORLD_TIME"), ("observedCycle", 10)):
            self.benchmark = inputs()[1]; self.benchmark["phase8"]["regional"]["latest"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): self.validate()

    def test_latest_tick_must_be_current_or_previous_despite_lifetime_sample_count(self):
        for game_time in (9000, 8999):
            self.benchmark = inputs()[1]
            self.benchmark["phase8"]["regional"]["latest"]["gameTime"] = game_time
            with self.subTest(accepted=game_time):
                self.assertEqual(self.validate()["status"], "measured")
        for game_time in (8998, 0, 9001, None, True):
            self.benchmark = inputs()[1]
            self.benchmark["phase8"]["regional"]["latest"]["gameTime"] = game_time
            with self.subTest(rejected=game_time), self.assertRaises(ValueError):
                self.validate()
        self.benchmark = inputs()[1]
        del self.benchmark["phase8"]["measured_game_time"]
        with self.assertRaises(ValueError):
            self.validate()

    def test_runtime_information_is_required_but_does_not_contain_host_identifiers(self):
        for key, value in (("logical_processors", 0), ("max_heap_bytes", -1),
                           ("java_version", ""), ("os_arch", "bad\nvalue")):
            self.benchmark = inputs()[1]; self.benchmark["phase8"]["runtime"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): self.validate()

    def test_original_file_hashes_are_retained_and_stale_xml_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory); log = root / "latest.log"; xml = root / "gametest-results.xml"
            log.write_text(render(self.begin, self.benchmark), encoding="utf-8")
            xml.write_bytes(ET.tostring(self.xml))
            os.utime(xml, ns=(3_000_000_000, 3_000_000_000))
            result = evidence.from_files(log, xml, SOURCE)
            self.assertEqual(len(result["original_log_sha256"]), 64)
            self.assertEqual(len(result["original_xml_sha256"]), 64)
            os.utime(xml, ns=(1_999_000_000, 1_999_000_000))
            with self.assertRaisesRegex(ValueError, "predates"):
                evidence.from_files(log, xml, SOURCE)

    def test_large_original_log_keeps_marker_order_and_hash_without_whole_log_read(self):
        import hashlib
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory); log = root / "latest.log"; xml = root / "gametest-results.xml"
            lines = render(self.begin, self.benchmark).encode("utf-8").splitlines(keepends=True)
            raw = lines[0] + (b"x" * 1023 + b"\n") * 17000 + b"".join(lines[1:])
            self.assertGreater(len(raw), evidence.MAX_BYTES)
            log.write_bytes(raw)
            xml.write_bytes(ET.tostring(self.xml))
            os.utime(xml, ns=(3_000_000_000, 3_000_000_000))
            result = evidence.from_files(log, xml, SOURCE)
            self.assertEqual(result["original_log_sha256"], hashlib.sha256(raw).hexdigest())
            with log.open("ab") as stream:
                stream.write(raw[:len(lines[0])])
            with self.assertRaisesRegex(ValueError, "exactly one"):
                evidence.from_files(log, xml, SOURCE)

    def test_collector_replaces_stale_measurement_when_benchmark_json_is_malformed_or_not_an_object(self):
        for payload in ("[]", "null", "true", '"not an object"', "{broken"):
            with self.subTest(payload=payload), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                native = root / "addon/build/gametest-world"
                (native / "logs").mkdir(parents=True)
                (native / "gametest-results.xml").write_bytes(ET.tostring(self.xml))
                (native / "logs/latest.log").write_text(
                    evidence.BEGIN + json.dumps(self.begin) + "\n" + evidence.MEASUREMENT + payload + "\n",
                    encoding="utf-8")
                report = root / "test-results/powers/phase8-simulation-baseline.json"
                report.parent.mkdir(parents=True)
                report.write_text(json.dumps({"status": "measured", "stale": True}), encoding="utf-8")
                with patch.dict(os.environ, {"GITHUB_SHA": SOURCE, "GITHUB_STEP_SUMMARY": ""}), \
                        contextlib.redirect_stdout(io.StringIO()):
                    result = collector.collect(root)
                rewritten = json.loads(report.read_text(encoding="utf-8"))
                self.assertEqual(rewritten, result["phase8_simulation"])
                self.assertEqual(rewritten["status"], "unverified")
                self.assertFalse(rewritten["whole_world_acceptance"])
                self.assertNotIn("stale", rewritten)
                self.assertNotIn("population_benchmark", result)


if __name__ == "__main__":
    unittest.main()
