#!/usr/bin/env python3
"""Validate bounded original-entrant detour receipts; this is not NPC acceptance."""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
import re
import uuid

LIMIT = 16_384
EPS = 1e-6
SCOPE = "original_native_entrant_supported_detour"
CAPS = {"bytes": LIMIT, "nodes": 1024, "edges": 8192, "waypoints": 128,
        "replan_ticks": 20, "fall_windows": 16, "fall_segments": 16,
        "fall_step": 1, "samples_per_kind": 2}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, name, maximum=4000):
    require(type(value) is int and 0 <= value <= maximum, name + " is outside its bound")
    return value


def number(value, name):
    require(type(value) in (int, float) and math.isfinite(value), name + " is not finite")
    return float(value)


def point(value, name, size=3):
    require(isinstance(value, list) and len(value) == size, name + " has the wrong dimensions")
    return [number(x, name) for x in value]


def box(value, name):
    result = point(value, name, 6)
    require(all(result[i] < result[i + 3] for i in range(3)), name + " is empty")
    return result


def same(a, b):
    return all(abs(x-y) <= EPS for x, y in zip(a, b))


def canonical_uuid(value, name):
    require(isinstance(value, str) and str(uuid.UUID(value)) == value, name + " is not a canonical UUID")
    return value


def distance_to_box(p, bounds):
    return sum(max(bounds[i]-p[i], 0, p[i]-bounds[i+3])**2 for i in range(3))


def within_room(bounds, lo, hi):
    require(all(bounds[i] >= lo[i]-EPS and bounds[i+3] <= hi[i]+1+EPS for i in range(3)),
            "a player body or sweep leaves the original lair")


def translated(bounds, delta):
    return [bounds[i]+delta[i % 3] for i in range(6)]


def sweep(bounds, delta):
    return [bounds[i]+min(0, delta[i]) for i in range(3)] + [
        bounds[i+3]+max(0, delta[i]) for i in range(3)]


def core_clear(bounds, core):
    # Exact original horizontal pickup exclusion: inflate(1,.5,1) plus one
    # additional horizontal block; vertical separation never makes a safe path.
    return (bounds[3]+2 <= core[0] or bounds[0]-2 >= core[3]
            or bounds[5]+2 <= core[2] or bounds[2]-2 >= core[5])


def support_at(at, support, body, lo, hi):
    require(abs(support[4]-at[1]) <= EPS, "standing point does not match actual support top")
    require(support[0] < body[3]-EPS and support[3] > body[0]+EPS
            and support[2] < body[5]-EPS and support[5] > body[2]+EPS,
            "support does not overlap the actual player footprint")
    require(lo[1]-EPS <= support[4] <= hi[1]+1+EPS, "support top leaves original room")


def cadence(count, value, minimum, name):
    integer(value, name, 10_000)
    require(value == 0 if count < 2 else value >= minimum, name + " violates original cadence")


def samples(data, kind, count):
    first, last = data["first_"+kind], data["last_"+kind]
    require(isinstance(first, dict) and isinstance(last, dict), kind + " samples must be objects")
    if not count:
        require(not first and not last, "unused " + kind + " has invented samples")
        return []
    require(first and last, "missing actual " + kind + " samples")
    key = {"plan": "plan", "move": "sequence", "fall_search": "search"}[kind]
    require(first[key] == 1 and last[key] == count, kind + " first/last accounting is inconsistent")
    if count == 1:
        require(first == last, "single " + kind + " has inconsistent duplicate samples")
    for row in (first, last):
        integer(row["game_time"], "sample native time", 2**53-1)
    require(last["game_time"] >= first["game_time"], "sample time went backwards")
    return [first] if count == 1 else [first, last]


def verify(data, expected_source, expected_run=None, require_complete=False):
    require(isinstance(data, dict), "receipt must be an object")
    require(re.fullmatch(r"[0-9a-f]{40}", expected_source) is not None or expected_source == "local",
            "expected source is not an exact source identity")
    require(type(data.get("schema")) is int and data.get("schema") == 1 and data.get("scope") == SCOPE and data.get("diagnostic_only") is True,
            "wrong detour diagnostic schema")
    require(data.get("source_commit") == expected_source, "wrong original source")
    run = canonical_uuid(data["fresh_world_run"], "fresh_world_run")
    if expected_run is not None:
        require(run == expected_run, "fresh-world marker does not match receipt")
    for key in ("instance", "player", "finder"):
        canonical_uuid(data[key], key)
    require(type(data["stage"]) is int and data["stage"] in (4, 5), "unexpected original acquisition stage")
    if data["original_drop"] != "none":
        canonical_uuid(data["original_drop"], "original_drop")
    require(data["caps"] == CAPS and all(type(x) is int for x in data["caps"].values()), "detour budgets changed")
    require(data["direct_scan_positions"] == 24 and data["prospective_pick_rays"] == 0,
            "original direct scan or fallback ray policy changed")
    lo, hi = point(data["lair_min"], "lair minimum"), point(data["lair_max"], "lair maximum")
    require(all(lo[i] <= hi[i] for i in range(3)), "invalid original lair")

    counts = {key: integer(data[key], key) for key in (
        "direct_scan_failures", "plans", "moves", "horizontal_moves", "fall_moves",
        "invalidations", "waits", "fall_searches", "falls_started", "falls_completed", "falls_invalidated")}
    require(counts["plans"] <= 200 and counts["fall_searches"] <= 200, "twenty-tick planning exceeds original custody budget")
    require(counts["plans"] <= counts["direct_scan_failures"] and counts["fall_searches"] <= counts["direct_scan_failures"],
            "detour ran without an actual failed original direct scan")
    require(counts["horizontal_moves"] + counts["fall_moves"] == counts["moves"], "movement kinds do not account for all moves")
    require(type(data["pending_fall"]) is bool, "pending fall is not boolean")
    require(counts["falls_started"] == counts["falls_completed"] + counts["falls_invalidated"] + int(data["pending_fall"]),
            "fall lifecycle does not account for every original recovery")
    require(counts["falls_started"] <= counts["fall_searches"] and counts["fall_moves"] <= counts["falls_started"]*16,
            "fall segments exceed actual finite searches")
    for key, limit in (("maximum_nodes", 1024), ("maximum_edges", 8192),
                       ("maximum_support_probes", 8192), ("maximum_waypoints", 128), ("maximum_fall_windows", 16)):
        integer(data[key], key, limit)
    windows = integer(data["fall_support_windows"], "fall_support_windows", 3200)
    require(windows <= counts["fall_searches"]*16, "support windows exceed the original one-metre finite search")
    require(data["maximum_fall_windows"] <= windows, "maximum windows exceeds total")
    maximum = number(data["maximum_segment"], "maximum_segment")
    require(0 <= maximum <= math.sqrt(2)+EPS and (maximum > 0) == (counts["moves"] > 0),
            "detour segment exceeds supported horizontal/downward policy")
    descent = number(data["maximum_fall_descent"], "maximum_fall_descent")
    require(0 <= descent <= 16+EPS and (descent > 0) == (counts["falls_started"] > 0), "unbounded or invented fall")
    require(number(data["maximum_finder_displacement"], "finder displacement") == 0, "detour moved original NPC")
    cadence(counts["plans"], data["minimum_replan_interval"], 20, "minimum_replan_interval")
    cadence(counts["fall_searches"], data["minimum_fall_search_interval"], 20, "minimum_fall_search_interval")
    cadence(counts["moves"], data["minimum_move_interval"], 1, "minimum_move_interval")
    if data["stage"] == 4:
        require(not any(counts.values()) and not data["pending_fall"], "entrant detour ran before original boss custody")
    if counts["moves"]:
        canonical_uuid(data["original_drop"], "original detour core")
    wait = data["last_wait"]
    require(isinstance(wait, dict), "last wait must be an object")
    if counts["waits"]:
        require(wait.get("reason") in ("original_start_volume_refused", "no_clear_supported_downward_start",
            "original_replan_cadence", "no_supported_core_clear_route", "actual_supported_edge_changed",
            "actual_fall_position_or_support_changed", "original_remaining_fall_sweep_refused"), "unknown detour wait")
        integer(wait["custody_elapsed_ticks"], "wait custody tick", 3999)
        point(wait["player"], "wait player")
        require(type(wait["pending_fall"]) is bool, "wait pending flag is invalid")
    else:
        require(not wait, "unused detour invents a wait")
    if require_complete:
        require(data["stage"] == 5, "original acquisition did not reach custody stage")
        require(not data["pending_fall"], "original acquisition retains unfinished entrant downward recovery")

    for row in samples(data, "plan", counts["plans"]):
        integer(row["custody_elapsed_ticks"], "plan custody tick", 3999)
        canonical_uuid(row["target"], "original current target")
        start = point(row["start"], "plan start")
        target = box(row["target_bounds"], "actual target bounds")
        reach = number(row["native_range"], "actual native range")
        eye_height = number(row["player_eye_height"], "actual eye height")
        require(reach > 0 and eye_height > 0 and row["goal_is_attack_authority"] is False, "route falsely grants attack authority")
        for key, limit in (("nodes", 1024), ("expanded_nodes", 1024), ("edge_candidates", 8192),
                           ("neighbor_support_probes", 8192), ("waypoints", 128), ("tried_goals", 128)):
            integer(row[key], key, limit)
        require(row["expanded_nodes"] <= row["nodes"] and row["waypoints"] <= max(0, row["nodes"]-1),
                "search counts are inconsistent")
        integer(row["support_faces_examined"], "support faces", 8192*128)
        integer(row["blocked_edges"], "blocked edges", 8192)
        require(row["blocked_edges"] <= row["edge_candidates"], "blocked edges exceed evaluated edges")
        result = row["result"]
        require(result in ("no_route", "unsupported_or_unclear_start", "goal_budget",
                           "found_supported_waypoint_route", "search_budget"), "unknown actual route outcome")
        if result == "found_supported_waypoint_route":
            goal = point(row["goal"], "standing goal")
            require(row["waypoints"] > 0 and abs(goal[1]-start[1]) <= EPS, "route is not a supported horizontal detour")
            require(distance_to_box([goal[0], goal[1]+eye_height, goal[2]], target) < reach*reach,
                    "prospective standing goal exceeds unchanged actual native reach")
        else:
            require(row["goal"] == [] and row["waypoints"] == 0, "failed route invented a goal")

    for row in samples(data, "fall_search", counts["fall_searches"]):
        integer(row["custody_elapsed_ticks"], "fall search custody tick", 3999)
        queries = integer(row["support_windows"], "actual support windows", 16)
        require(row["window_height"] == 1 and row["room_min_y"] == lo[1], "fall changed original support query band")
        start = point(row["from"], "fall search start")
        body = box(row["player_bounds"], "fall search body")
        require(same(start, [(body[0]+body[3])*.5, body[1], (body[2]+body[5])*.5]), "fall body differs from actual player feet")
        within_room(body, lo, hi)
        require(row["result"] in ("no_landing", "supported_landing_found",
                                 "original_core_or_segment_refused", "landing_outside_original_finite_descent"),
                "unknown actual fall search result")
        if "landing" in row:
            landing = point(row["landing"], "actual landing")
            support = box(row["landing_support"], "actual landing shape")
            delta = [landing[i]-start[i] for i in range(3)]
            require(delta[0] == 0 and delta[2] == 0 and 0 < -delta[1] <= 16+EPS, "fall is not finite downward-only recovery")
            require(queries > 0 and -delta[1] <= queries+EPS, "landing was not in the actual queried bands")
            support_at(landing, support, translated(body, delta), lo, hi)
            segments = integer(row["segments"], "finite fall segments", 16)
            require(segments >= 1 and segments-1-EPS < -delta[1] <= segments+EPS, "fall segments do not cover actual descent")
        if row["result"] == "supported_landing_found":
            require("landing" in row, "supported fall lacks actual landing")

    for row in samples(data, "move", counts["moves"]):
        integer(row["custody_elapsed_ticks"], "movement custody tick", 3999)
        before, after = point(row["from"], "actual before"), point(row["to"], "actual after")
        delta = [after[i]-before[i] for i in range(3)]
        body = box(row["player_bounds_before"], "actual player body")
        require(same(before, [(body[0]+body[3])*.5, body[1], (body[2]+body[5])*.5]), "movement body differs from actual player feet")
        core = box(row["core_bounds"], "original core body")
        end_body = translated(body, delta)
        whole = sweep(body, delta)
        for volume in (body, end_body, whole):
            within_room(volume, lo, hi)
            require(core_clear(volume, core), "an actual detour endpoint or swept body crossed original core exclusion")
        displacement = math.sqrt(sum(v*v for v in delta))
        require(abs(number(row["displacement"], "actual displacement")-displacement) <= EPS
                and EPS < displacement <= maximum+EPS, "actual displacement is inconsistent")
        require(row["original_endpoint_and_sweep_revalidated"] is True
                and row["npc_motion_target_ai_unchanged"] is True and row["npc_displacement"] == 0
                and row["attack_authorized"] is False, "detour changed native NPC or attack authority")
        integer(row["ticket_count"], "original ticket count", 16)
        for key in ("planned_target", "current_target"):
            if row[key] != "none":
                canonical_uuid(row[key], key)
        destination = point(row["destination"], "actual supported destination")
        support = box(row["destination_support"], "actual destination support")
        destination_body = translated(body, [destination[i]-before[i] for i in range(3)])
        support_at(destination, support, destination_body, lo, hi)
        require(type(row["complete"]) is bool and type(row["to_supported"]) is bool, "movement support flags are invalid")
        if row["to_supported"]:
            support_at(after, box(row["actual_support"], "actual final support"), end_body, lo, hi)
        else:
            require(row["actual_support"] == [], "unsupported point invents support")
        if row["kind"] == "supported_horizontal_waypoint":
            require(abs(delta[1]) <= EPS and displacement <= math.sqrt(2)+EPS
                    and row["complete"] and row["to_supported"] and same(after, destination) and row["fall"] == {}
                    and row["planned_target"] != "none" and row["planned_target"] == row["current_target"],
                    "horizontal waypoint changed original standing policy")
        elif row["kind"] == "supported_downward_recovery":
            require(delta[0] == 0 and delta[2] == 0 and -1-EPS <= delta[1] < 0, "downward segment exceeds original one-metre cap")
            fall = row["fall"]
            require(integer(fall["id"], "fall id", counts["falls_started"]) >= 1
                    and integer(fall["search"], "fall search", counts["fall_searches"]) >= 1, "fall identity is absent")
            segment = integer(fall["segment"], "fall segment", 16)
            segments = integer(fall["segments"], "fall segments", 16)
            start, landing = point(fall["start"], "fall start"), point(fall["landing"], "fall landing")
            require(1 <= segment <= segments and start[0] == landing[0] == before[0] == after[0]
                    and start[2] == landing[2] == before[2] == after[2], "fall changed column or sequence")
            require(0 < start[1]-landing[1] <= 16+EPS and same(destination, landing), "fall lost its finite supported landing")
            expected_before = max(landing[1], start[1]-(segment-1))
            expected_after = max(landing[1], start[1]-segment)
            require(abs(before[1]-expected_before) <= EPS and abs(after[1]-expected_after) <= EPS,
                    "fall skipped or invented an original downward segment")
            require(row["complete"] == (segment == segments), "fall completion sequence is inconsistent")
            if row["complete"]:
                require(row["to_supported"] and same(after, landing) and counts["falls_completed"] > 0,
                        "fall completed before actual support or without completion accounting")
        else:
            raise ValueError("unknown detour movement kind")
    return {"source": expected_source, "world": run, "stage": data["stage"], "moves": counts["moves"],
            "falls_completed": counts["falls_completed"], "native_acceptance": "separate original gate"}


def read_bytes(path, limit):
    require(not path.is_symlink() and path.is_file(), "evidence must be a regular nonsymlink file")
    require(path.stat().st_size <= limit, "evidence exceeds newline-inclusive byte bound")
    with path.open("rb") as stream:
        raw = stream.read(limit+1)
    require(len(raw) <= limit, "evidence exceeds newline-inclusive byte bound")
    return raw


def verify_file(path, expected_source, require_complete=False):
    path = Path(path)
    marker = read_bytes(path.with_name("fresh-world.marker"), 128).decode("utf-8").strip()
    canonical_uuid(marker, "original fresh-world marker")
    data = json.loads(read_bytes(path, LIMIT).decode("utf-8"))
    result = verify(data, expected_source, marker, require_complete)
    # This is the original diagnostic's actual null-return count, not a new
    # inferred permission to bypass its native range/sight or swept-volume guard.
    original = json.loads(read_bytes(path.with_name("npc-entrant-approach-observation.json"), LIMIT).decode("utf-8"))
    for key in ("source_commit", "fresh_world_run", "instance", "player", "finder"):
        require(original.get(key) == data[key], "original direct-scan evidence binding differs")
    require(original.get("scope") == "original_native_entrant_approach"
            and original.get("no_candidate_calls") == data["direct_scan_failures"], "direct-scan null-return binding differs")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("receipt", type=Path)
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--require-complete", action="store_true")
    args = parser.parse_args()
    try:
        result = verify_file(args.receipt, args.expected_source, args.require_complete)
    except (ValueError, KeyError, TypeError, OSError) as error:
        raise SystemExit("Entrant detour evidence rejected: " + str(error))
    print(json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    main()
