"""Validate the fixed native population baseline; never infer world-scale acceptance.

Inputs are the original current-run native log and XML, before evidence copying.
The fixture declares its source through GITHUB_SHA, as do the existing native
evidence producers. This checks that declaration against an expected commit; it
does not authenticate the checkout or replace CI's independent source receipt.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
import os
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from native_benchmark_log import read_markers


CASE = "sustainednativecohortkeepsidentityresourcesworkandcleanupbounded"
FIXTURE = "native_phase3_population"
BEGIN = "HG_PHASE8_POPULATION_BEGIN "
MEASUREMENT = "HG_POPULATION_BENCH "
MAX_BYTES = 16 * 1024 * 1024
MAX_LONG = (1 << 63) - 1


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def integer(value, name: str, low: int = 0, high: int = MAX_LONG) -> int:
    require(type(value) is int and low <= value <= high, "Invalid " + name)
    return value


def number(value, name: str) -> float:
    require(type(value) in (int, float) and 0 <= value <= MAX_LONG and math.isfinite(value),
            "Invalid " + name)
    return value


def _object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON key: " + key)
        result[key] = value
    return result


def _constant(value):
    raise ValueError("Nonfinite JSON number: " + value)


def _finite_values(value) -> None:
    if type(value) in (int, float):
        require(-MAX_LONG <= value <= MAX_LONG and math.isfinite(value), "Invalid numeric observation")
    elif isinstance(value, dict):
        for child in value.values():
            _finite_values(child)
    elif isinstance(value, list):
        for child in value:
            _finite_values(child)


def _records(log: str, marker: str) -> list[dict]:
    records = []
    for line in log.splitlines():
        if marker in line:
            value = json.loads(line.split(marker, 1)[1], object_pairs_hook=_object,
                               parse_constant=_constant)
            require(type(value) is dict, "Evidence marker must contain an object")
            _finite_values(value)
            records.append(value)
    return records


def _timings(value: dict, name: str, *, nanos: bool = False) -> None:
    require(type(value) is dict, "Missing " + name)
    keys = ("p50Nanos", "p95Nanos", "maxNanos") if nanos else ("p50", "p95", "max")
    values = [(integer(value.get(key), name + "." + key) if nanos
               else number(value.get(key), name + "." + key)) for key in keys]
    require(values == sorted(values), "Unordered percentiles: " + name)
    if nanos:
        samples = integer(value.get("samples"), name + ".samples", high=256)
        mean = number(value.get("meanNanos"), name + ".meanNanos")
        require(mean <= values[-1], "Mean exceeds maximum: " + name)
        if samples == 0:
            require(values == [0, 0, 0] and mean == 0, "Empty timing window has observations")


def validate(log: str, xml: bytes, expected_source: str, *, xml_modified_ms: int) -> dict:
    require(type(expected_source) is str and re.fullmatch(r"[0-9a-f]{40}", expected_source) is not None,
            "An exact expected 40-character commit is required")
    begins = _records(log, BEGIN)
    measurements = _records(log, MEASUREMENT)
    require(len(begins) == 1 and len(measurements) == 1,
            "Require exactly one population start and one measurement in the original log")
    begin, benchmark = begins[0], measurements[0]
    require(type(benchmark.get("schema")) is int and benchmark["schema"] == 1 and benchmark.get("fixture") == FIXTURE,
            "Wrong population fixture or schema")
    phase8 = benchmark.get("phase8")
    require(type(phase8) is dict and type(phase8.get("schema")) is int and phase8["schema"] == 1, "Missing Phase 8 measurement")
    require(type(begin.get("schema")) is int and begin["schema"] == 1 and begin.get("fixture") == FIXTURE,
            "Wrong population start marker")
    run_id = phase8.get("run_id")
    require(type(run_id) is str and re.fullmatch(r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", run_id),
            "Invalid population run identity")
    require(begin.get("run_id") == run_id and begin.get("source_commit") == expected_source
            and phase8.get("source_commit") == expected_source, "Population source/run identity mismatch")
    started = integer(phase8.get("started_epoch_ms"), "started_epoch_ms", 1)
    measured = integer(phase8.get("measured_epoch_ms"), "measured_epoch_ms", started)
    require(begin.get("started_epoch_ms") == started, "Population start time mismatch")
    # Raw XML is written by GameTest after the fixture completes. Copied XML can
    # have new mtimes, so callers must supply the original runtime file here.
    require(integer(xml_modified_ms, "XML modification time", 1) >= measured,
            "Native XML predates the measured fixture; stale report cannot certify this run")
    require(log.index(BEGIN) < log.index(MEASUREMENT), "Population measurement precedes its start")

    document = ET.fromstring(xml)
    cases = [case for case in document.iter("testcase") if case.get("name") == CASE]
    require(len(cases) == 1, "Require the unique original native population GameTest case")
    case = cases[0]
    require(case.get("classname") == "huntersgates:empty"
            and case.get("status", "run") in {"run", "pass", "passed"}
            and all(case.find(tag) is None for tag in ("failure", "error", "skipped")),
            "Original native population GameTest did not pass")

    constants = {"loaded_hunters": 48, "hostile_limit": 24, "offscreen_profiles": 1024,
                 "warmup_ticks": 120, "active_ticks": 1200, "loaded_min": 48, "loaded_max": 48,
                 "country_profile_budget_per_tick": 16, "offscreen_country_citizens": 1024,
                 "loaded_country_citizens": 48, "loaded_uuid_and_country_location_proofs": 48,
                 "additional_forced_chunks": 0, "duplicate_presence_identities": 0,
                 "duplicate_country_identities": 0, "unearned_offscreen_outcomes": 0,
                 "npc_resource_refills": 0}
    for key, expected in constants.items():
        require(type(benchmark.get(key)) is int and benchmark[key] == expected, "Unexpected " + key)
    integer(benchmark.get("sampled_active_ticks"), "sampled_active_ticks", 1198, 1200)
    integer(benchmark.get("max_country_registrations_per_tick"), "regional registrations", high=16)
    require(benchmark.get("fabricated_guard_charge") is False
            and benchmark.get("native_daily_cycle_budgeted") is False,
            "Fixture cannot fabricate resources or claim a bounded upstream day")
    _timings(benchmark.get("warmup_ms"), "warmup_ms")
    _timings(benchmark.get("active_ms"), "active_ms")
    number(benchmark.get("native_daily_cycle_ms"), "native_daily_cycle_ms")

    require(phase8.get("window_capacity") == 256 and phase8.get("phase_soft_budget_nanos") == 1_000_000,
            "Unexpected regional observation capacity or phase budget")
    require(phase8.get("regional_window_scope") == "server_process_recent_executions"
            and phase8.get("independent_phase_windows") is True
            and phase8.get("regional_total_includes_native_daily_cycle") is False
            and phase8.get("regional_total_includes_player_registration") is False
            and phase8.get("country_advance_includes_opening_day_sort") is True,
            "Regional timing boundaries are missing or misleading")
    runtime = phase8.get("runtime")
    require(type(runtime) is dict, "Missing runtime environment")
    for key in ("java_version", "vm_name", "os_name", "os_arch"):
        value = runtime.get(key)
        require(type(value) is str and 0 < len(value) <= 160 and all(ord(c) >= 32 for c in value),
                "Invalid runtime " + key)
    integer(runtime.get("logical_processors"), "logical_processors", 1, 65536)
    integer(runtime.get("max_heap_bytes"), "max_heap_bytes", 1)
    regional = phase8.get("regional")
    require(type(regional) is dict, "Missing regional snapshot")
    total = integer(regional.get("totalSamples"), "totalSamples", 1198)
    for key in ("reconciliationSoftOverruns", "countryAdvanceSoftOverruns"):
        integer(regional.get(key), key, high=total)
    for key in ("reconciliationWorkSamples", "countryAdvanceWorkSamples"):
        integer(regional.get(key), key, high=total)
    for key in ("sweepSetup", "reconciliation", "countryAdvance", "total"):
        _timings(regional.get(key), "regional." + key, nanos=True)
    require(regional["reconciliation"]["samples"] == 256
            and regional["countryAdvance"]["samples"] == 256
            and regional["total"]["samples"] == 256,
            "Sustained baseline did not fill its bounded regular phase windows")
    require(regional["sweepSetup"]["samples"] > 0, "No real regional sweep was observed")
    latest = regional.get("latest")
    require(type(latest) is dict and latest.get("mode") == "NATIVE_SOCIETY"
            and latest.get("status") == "RUNNING", "Native worker was not running at measurement")
    measured_game_time = integer(phase8.get("measured_game_time"), "measured_game_time")
    latest_game_time = integer(latest.get("gameTime"), "latest.gameTime")
    require(measured_game_time - 1 <= latest_game_time <= measured_game_time,
            "Regional sample must come from the current or previous measured game tick")
    for key in ("profilesProcessed", "citizensProcessed"):
        integer(latest.get(key), key, high=16)
    for key in ("profilesRemaining", "citizensRemaining", "citizenCount"):
        integer(latest.get(key), key)
    for key in ("observedCycle", "completedCycle", "workCycle"):
        integer(latest.get(key), key, -1)
    durations = [integer(latest.get(key), key) for key in
                 ("sweepSetupNanos", "reconciliationNanos", "countryAdvanceNanos")]
    require(sum(durations) <= integer(latest.get("totalNanos"), "totalNanos"),
            "Individual phases exceed their containing invocation")
    lag = (-1 if min(latest["observedCycle"], latest["completedCycle"]) < 0
           else max(0, latest["observedCycle"] - latest["completedCycle"]))
    require(type(phase8.get("latest_cycle_lag")) is int and phase8["latest_cycle_lag"] == lag,
            "Incorrect observed cycle backlog")
    return {"schema": 1, "status": "measured", "source_commit": expected_source,
            "run_id": run_id, "native_case": CASE, "whole_world_acceptance": False,
            "full_native_suite_acceptance": False, "rendered_client_measured": False,
            "scope": "Fixed 48 loaded Hunters, at most 24 hostiles, and 1,024 offscreen profiles",
            "regional_window_scope": "Recent server-process phase executions; rare sweeps can precede this fixture",
            "source_binding": "Fixture-declared commit matched to expected source; independent checkout receipt still required",
            "benchmark": benchmark}


def from_files(log_path: Path, xml_path: Path, expected_source: str) -> dict:
    require(xml_path.is_file() and xml_path.stat().st_size <= MAX_BYTES, "Missing or oversized " + xml_path.name)
    # Validate the original start/measurement ordering from a complete bounded
    # scan, not an arbitrary tail or an independently reconstructed benchmark.
    captured = read_markers(log_path, (BEGIN, MEASUREMENT))
    xml = xml_path.read_bytes()
    result = validate(captured.text, xml, expected_source,
                      xml_modified_ms=xml_path.stat().st_mtime_ns // 1_000_000)
    result["original_log_sha256"] = captured.source_sha256
    result["original_xml_sha256"] = hashlib.sha256(xml).hexdigest()
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--log", type=Path, required=True)
    parser.add_argument("--xml", type=Path, required=True)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    try:
        result = from_files(args.log, args.xml, args.expected_source)
    except (OSError, ValueError, TypeError, ET.ParseError) as error:
        result = {"schema": 1, "status": "unverified", "error": str(error), "whole_world_acceptance": False}
    rendered = json.dumps(result, indent=2, allow_nan=False) + "\n"
    if args.output:
        args.output.write_text(rendered, encoding="utf-8")
    print(rendered, end="")
    return 0 if result["status"] == "measured" else 1


if __name__ == "__main__":
    raise SystemExit(main())
