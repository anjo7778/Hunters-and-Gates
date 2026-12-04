"""Derive a source-specific diagnostic summary; this is not an acceptance verifier.

Usage: python derive_summary.py EVIDENCE_DIRECTORY OUTPUT_JSON
Requires inspect_stalls.py beside this script and the unchanged original text/report
members plus selected original flight job lines. No Minecraft or JVM is launched.
"""
from __future__ import annotations

import calendar
from collections import Counter
from datetime import datetime
import hashlib
import json
from pathlib import Path
import sys

from inspect_stalls import inspect


def nanos(stamp):
    whole, fraction = stamp.removesuffix("Z").split(".")
    return calendar.timegm(datetime.fromisoformat(whole).timetuple()) * 10**9 + int(fraction.ljust(9, "0"))


def identity(path):
    raw = path.read_bytes()
    return {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(raw)).encode() + b"\0" + raw).hexdigest()}


def producer_kind(thread):
    frames = "\n".join(thread["frames"])
    if "VillageUtilityStructureInjector.placementAt:" in frames:
        return "SLR utility placement native base-height query"
    if "VillageUtilityStructureInjector.inject:" in frames and "GenerationStub.getPiecesBuilder:" in frames:
        return "original Jigsaw assembly beneath SLR injection"
    if "LostCityTerrainFeature.generateHeightmap:" in frames:
        return "LostCities native base-height query"
    if "HierarchicalStreetPlanner.selectSecondaryPositions:" in frames:
        return "LostCities street planning during terrain feature"
    if "SurfaceSystem." in frames:
        return "native surface generation"
    if "OreFeature." in frames:
        return "native ore placement"
    if thread["name"] == "wgen_fill_noise":
        return "native noise filling"
    if any(token in frames for token in ("NoiseChunk.wrap:", "DensityFunctions$", "CubicSpline$")):
        return "native density graph or spline work; caller beyond retained depth"
    return "unclassified retained producer"


def derive(folder):
    result = json.loads((folder / "result.json").read_text())
    artifact = json.loads((folder / "original-member-manifest.json").read_text())
    run = json.loads((folder / "run-receipt.json").read_text())
    jobs = json.loads((folder / "final-jobs.json").read_text())["jobs"]
    trace = inspect(folder / "diagnostic-native-flight-stalls.txt")
    rows = trace["records"]
    flight_lines = (folder / "flight-original-job-lines.log").read_text().splitlines()
    moves = [json.loads(line.split("HG_NATIVE_PASSENGER_MOVEMENT ", 1)[1]) for line in flight_lines]
    assert all(row["journey"] == "passenger_flight" for row in moves)
    source = result["source_commit"]
    assert source == artifact["source_commit"] == run["commit"] == trace["header"]["source_commit"]

    producer_counts = Counter()
    compact = []
    for row in rows:
        meta = row["metadata"]
        server = row["exact_server_thread"]
        frames = "\n".join(server["frames"]) if server else ""
        consumer = ("ordinary player movement FULL wait" if "handleMovePlayer:" in frames
                    else "Society ambient dry-spawn FULL wait" if "findDryHunterSpawn:" in frames
                    else "unclassified server stack")
        producers = []
        for thread in row["threads"]:
            if thread["name"] in ("worldgen", "wgen_fill_noise"):
                kind = producer_kind(thread)
                producer_counts[kind] += 1
                producers.append({"thread_id": thread["thread_id"], "name": thread["name"],
                                  "state": thread["state"], "category": kind,
                                  "thread_lifetime_cpu_nanos": thread["thread_lifetime_cpu_nanos"],
                                  "frame_count": len(thread["frames"]),
                                  "top_frame": thread["frames"][0]})
        compact.append({"sample": meta["sample"], "original_first_line": row["first_line"],
                        "original_last_line": row["last_line"],
                        "capture_started_at": meta["capture_started_at"],
                        "server_tick": meta["trigger_heartbeat_tick"],
                        "phase": meta["trigger_heartbeat_phase"],
                        "heartbeat_age_millis": meta["trigger_heartbeat_age_millis"],
                        "capture_millis": meta["stack_capture_elapsed_millis"],
                        "active_unchanged_boundaries": row["active_unchanged_heartbeat_at_sample_boundaries"],
                        "consumer": consumer, "producers": producers})

    first, eighth = rows[0], rows[7]
    cpu_first = next(t for t in first["threads"] if t["thread_id"] == 57)["thread_lifetime_cpu_nanos"]
    cpu_eighth = next(t for t in eighth["threads"] if t["thread_id"] == 57)["thread_lifetime_cpu_nanos"]
    cpu_wall = nanos(eighth["metadata"]["capture_started_at"]) - nanos(first["metadata"]["capture_started_at"])
    cpu_delta = cpu_eighth - cpu_first
    gaps = []
    for left, right in zip(moves, moves[1:]):
        gaps.append({"from_observation": left["observation"], "to_observation": right["observation"],
                     "from_recorded_at": left["recorded_at"], "to_recorded_at": right["recorded_at"],
                     "wall_nanos": nanos(right["recorded_at"]) - nanos(left["recorded_at"]),
                     "from_server_tick": left["server_tick"], "to_server_tick": right["server_tick"],
                     "server_tick_delta": right["server_tick"] - left["server_tick"],
                     "native_millis_delta": right["native_millis"] - left["native_millis"]})

    journeys = {}
    for key, journey in result["journeys"].items():
        if not key.endswith("_journey"):
            continue
        selected = {name: journey[name] for name in (
            "start_tick", "arrival_tick", "native_ticks", "paid", "fare", "gold_before", "gold_after",
            "route_preload_requests", "route_corridor_preload_requests", "ticket") if name in journey}
        selected["legs"] = [{name: leg[name] for name in (
            "mode", "start_tick", "arrival_tick", "native_vehicle", "native_model", "travelled_metres")}
                            for leg in journey.get("legs", [])]
        journeys[key] = selected
    wait = result["native_waits"]["private_charter"]
    progress = wait["progress"]
    totals = result["runtime_cost"]["totals"]
    final_job = next(job for job in jobs if job["id"] == run["journey_job"])
    verifier = next(step for step in final_job["steps"] if step["name"].startswith("Independently verify"))
    begin, end = trace["sessions"]
    return {
        "schema": 1,
        "scope": "Derived original diagnostic evidence, not full-journey or current-candidate acceptance",
        "source": run,
        "artifact": {"id": artifact["artifact_id"], "archive": artifact["archive"],
                     "member_count": len(artifact["members"]), "crc_checked": True,
                     "hash_scope": "Member/ZIP Git hashes are calculated identities; only the bundle manifest identifies uploaded/preserved blobs."},
        "outcome": {"job_conclusion": final_job["conclusion"], "strict_verifier_conclusion": verifier["conclusion"],
                    "status": result["status"], "error": result["error"], "current_step": result["current_step"],
                    "checks": len(result["checks"]), "screenshots": len(result["screenshots"]),
                    "reload": result["reload"], "watchdog": result["watchdog"],
                    "no_charter_or_reopen_acceptance": True,
                    "known_source_limit": "This observer-only source predates the independently qualified PROVISIONED public-service/charter correction in the current integrated candidate."},
        "reported_journey_receipts": journeys,
        "private_charter_wait": {
            "boarding_wall_elapsed_millis": wait["boarding_wall_elapsed_millis"],
            "first_progress_server_tick": progress[0]["server_tick"],
            "last_progress_server_tick": progress[-1]["server_tick"],
            "last_progress_wall_millis": progress[-1]["wall_elapsed_millis"],
            "observed_native_elapsed_millis": progress[-1]["native_millis"] - progress[0]["native_millis"],
            "schedule_revalidations": wait["schedule_revalidations"],
            "budget_millis": wait["budget_millis"], "rotation_millis": wait["rotation_millis"],
            "residual_millis": wait["residual_millis"], "stall_wall_limit_millis": wait["stall_wall_limit_millis"],
            "boarding_wall_limit_millis": wait["boarding_wall_limit_millis"],
            "terminal_snapshot": result["terminal_snapshot"],
            "limit_scope": "The report stopped on the whole-fixture 75-minute limit, before this wait's unchanged native or 45-minute boarding budget."},
        "flight_stacks": {
            "original": trace["original"], "session_begin": begin, "session_end": end,
            "record_count": trace["record_count"], "complete_records": trace["complete_records"],
            "active_unchanged_boundary_records": trace["active_unchanged_boundary_records"],
            "phase_counts": trace["trigger_phase_counts"],
            "consumer_counts": dict(Counter(row["consumer"] for row in compact)),
            "producer_observation_counts": dict(producer_counts),
            "producer_count_scope": "Counts classify 30 selected producer-thread observations in 25 records, not time percentages or distinct generation tasks.",
            "capture_first_at": rows[0]["metadata"]["capture_started_at"],
            "capture_last_at": rows[-1]["metadata"]["capture_started_at"],
            "capture_span_nanos": nanos(rows[-1]["metadata"]["capture_started_at"]) - nanos(rows[0]["metadata"]["capture_started_at"]),
            "max_selected_threads": max(len(row["threads"]) for row in rows),
            "max_retained_frames": max(len(t["frames"]) for row in rows for t in row["threads"]),
            "metadata_ranges": {name: [min(row["metadata"][name] for row in rows), max(row["metadata"][name] for row in rows)]
                                for name in ("observed_thread_count", "candidate_count", "relevant_candidate_count", "stack_capture_elapsed_millis", "trigger_heartbeat_age_millis")},
            "sample1_to8_worker57": {
                "cpu_delta_nanos": cpu_delta, "capture_start_wall_delta_nanos": cpu_wall,
                "cpu_to_wall_ratio": cpu_delta / cpu_wall,
                "same_server_heartbeat_tick": 43317,
                "scope": "Difference of cumulative thread-lifetime CPU counters. The interval includes sampled utility height queries, original Jigsaw assembly and depth-limited density graph work; it is not all attributed to one method, invocation, awaited chunk or future."},
            "sample_classification": compact,
            "limits": trace["interpretation_limits"] + [
                "The selected producer and consumer are concurrent observations; exact awaited holder/status/future and generator task IDs were not recorded.",
                "The payload bound stopped stack captures after 25 retained records; 165 later opportunities were dropped. The 143-second retained sample window cannot explain the entire 1,316-second AIR session.",
                "A depth 32 stack can omit the outer caller. Native density/spline-only stacks are not assigned to SLR merely because adjacent samples show that caller.",
                "The metadata inventory covered 31–37 threads, below 128; at most 4 additional threads were retained, so unselected worker activity is not excluded.",
                "No retained producer frame substantiates an expensive ModernTerrainBaseline encode/recount correction; absence from this bounded trace does not prove absence during the run."]},
        "original_flight_movement_lines": {"identity": identity(folder / "flight-original-job-lines.log"),
            "count": len(moves), "first_recorded_at": moves[0]["recorded_at"], "last_recorded_at": moves[-1]["recorded_at"],
            "first_server_tick": moves[0]["server_tick"], "last_server_tick": moves[-1]["server_tick"],
            "last_status": moves[-1]["ticket_status"], "last_arrived_observed": moves[-1]["arrived_observed"],
            "all_consecutive_native_deltas_equal_50_millis_per_tick": all(gap["native_millis_delta"] == 50*gap["server_tick_delta"] for gap in gaps),
            "largest_recorded_intervals": sorted(gaps, key=lambda row: row["wall_nanos"], reverse=True)[:8],
            "scope": "Intervals between retained observations, not continuous movement samples. Whole-line selection/provenance is preserved separately; no bound was relaxed."},
        "runtime_cost_observations": {
            "tick_count": totals["server_ticks"]["count"], "tick_call_sum_nanos": totals["server_ticks"]["sum_nanos"],
            "tick_call_max_nanos": totals["server_ticks"]["max_nanos"],
            "transport_pass_sum_nanos": totals["transport_passes"]["sum_nanos"],
            "transport_pass_max_nanos": totals["transport_passes"]["max_nanos"],
            "transport_max_work_items": totals["transport_max_work_items"],
            "transport_budget_violations": totals["transport_budget_violations"],
            "loaded_chunk_holders_high_water": totals["loaded_chunk_holders_high_water"],
            "last_gc_millis": result["memory"][-1]["gc_millis"],
            "scope": result["runtime_cost"]["scope"], "resource_scope": result["runtime_cost"]["resource_scope"]},
        "interpretation": "The trace establishes productive native generation concurrent with real FULL admission waits, and identifies SLR base-height queries among that work. It does not measure repeated identical height-query keys, attempts per injection, exact awaited dependency ownership or whole-flight attribution. No production performance change or current-source acceptance follows from this evidence."
    }


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    summary = derive(Path(sys.argv[1]))
    Path(sys.argv[2]).write_text(json.dumps(summary, indent=2) + "\n")
    print(json.dumps({"source": summary["source"]["commit"], "status": summary["outcome"]["status"],
                      "samples": summary["flight_stacks"]["record_count"], "output": sys.argv[2]}))
