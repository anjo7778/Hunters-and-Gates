"""Validate bounded observations of supported NPC-fixture altar navigation.

This diagnostic gate does not replace the original acquisition/custody verifier.
The unchanged native altar scan and actual attack determine gameplay success.
"""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
import re
import uuid

LIMIT = 32_768
POLICY = "supported_block_waypoints_then_original_altar_scan"
CAPS = dict(nodes=1024, edges=8192, waypoints=128, support_faces_per_probe=128,
            support_levels_per_probe=16, rows=16, player_segment=4, drop=1,
            replan_ticks=20, bytes=LIMIT)
EPS = 1.0e-6


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(row, key, low, high):
    value = row.get(key)
    require(type(value) is int and low <= value <= high, f"Invalid {key}")
    return value


def number(row, key, low, high):
    value = row.get(key)
    require(type(value) in (int, float) and math.isfinite(value) and low <= value <= high,
            f"Invalid {key}")
    return value


def vector(value, count=3):
    require(type(value) is list and len(value) == count
            and all(type(x) in (int, float) and math.isfinite(x) for x in value),
            "Invalid finite coordinates")
    return value


def close(a, b):
    return all(abs(x - y) <= EPS for x, y in zip(a, b))


def distance(a, b):
    return math.sqrt(sum((x - y) ** 2 for x, y in zip(a, b)))


def standing_column_edge(start, end):
    """Match the actual centered NpcGroundColumns.neighbors proposal.

    The first step may align a fractional start to the current cell center,
    or reach an adjacent center. Every endpoint must be a real center and
    every physical horizontal segment remains bounded by sqrt(2). Collision,
    native support and original actor/step guards are checked independently.
    """
    for i in (0, 2):
        if end[i] - math.floor(end[i]) != .5:
            return False
        if abs(math.floor(end[i]) - math.floor(start[i])) > 1:
            return False
    horizontal = math.hypot(end[0] - start[0], end[2] - start[2])
    return .001 + EPS <= horizontal <= math.sqrt(2) + EPS


def shifted_box(box, start, end):
    return [box[i] + end[i % 3] - start[i % 3] for i in range(6)]


def support(shape, point, box):
    vector(shape, 6)
    require(all(shape[i] < shape[i + 3] for i in range(3))
            and abs(shape[4] - point[1]) <= EPS
            and shape[3] > box[0] + EPS and shape[0] < box[3] - EPS
            and shape[5] > box[2] + EPS and shape[2] < box[5] - EPS,
            "Standing endpoint lacks a returned overlapping native collision top")



FALL_CAPS = dict(support_windows=16, segments_per_landing=16, downward_segment=1,
                 search_ticks=20, rows=2)


def actual_player_box(value, position):
    box = vector(value, 6)
    require(all(box[i] < box[i + 3] for i in range(3)) and abs(box[1] - position[1]) <= EPS
            and abs((box[0] + box[3]) / 2 - position[0]) <= EPS
            and abs((box[2] + box[5]) / 2 - position[2]) <= EPS, "Invalid recovery player body")
    return box


def in_original_room(point, box, before, low, high):
    translated = shifted_box(box, before, point)
    require(all(low[i] - EPS <= translated[i] and translated[i + 3] <= high[i] + 1 + EPS for i in range(3)),
            "Recovery falling leaves the original room")


def verify_vertical_recovery(row, low, high, require_complete):
    falling = row.get("vertical_recovery")
    require(type(falling) is dict and falling.get("caps") == FALL_CAPS
            and all(type(x) is int for x in falling["caps"].values()), "Missing or changed recovery-fall caps")
    searches = integer(falling, "searches", 0, 500)
    queries = integer(falling, "support_windows", searches, searches * 16)
    maximum_queries = integer(falling, "maximum_support_windows", 0, 16)
    started = integer(falling, "started", 0, searches)
    moves = integer(falling, "moves", 0, 9_999)
    completed = integer(falling, "completed", 0, min(started, moves))
    invalidations = integer(falling, "invalidations", 0, started)
    pending = falling.get("pending")
    require(type(pending) is bool and started == completed + invalidations + int(pending),
            "Lost or invented pending recovery fall")
    require(moves <= 16 * started and moves + row["moves"] <= 9_999,
            "Recovery-fall segments exceed the unchanged native clock")
    require(not pending or (row["recovery_required"] and not row["pending_transition"]),
            "Pending recovery fall bypasses the original recovery gate")
    if require_complete:
        require(not pending, "Acquisition leaves a pending recovery fall")
    search_interval = integer(falling, "minimum_search_interval", 0, 9_999)
    move_interval = integer(falling, "minimum_move_interval", 0, 9_999)
    require((search_interval == 0 if searches < 2 else search_interval >= 20)
            and (move_interval == 0 if moves < 2 else move_interval >= 1),
            "Recovery search/movement cadence changed")
    maximum_segment = number(falling, "maximum_segment", 0, 1 + EPS)
    maximum_descent = number(falling, "maximum_descent", 0, 16 + EPS)
    require((maximum_queries == queries == 0 if searches == 0 else 1 <= maximum_queries <= queries)
            and (maximum_descent == 0 if started == 0 else maximum_descent > 1 + EPS),
            "Invented recovery search or landing")
    first, last = falling.get("first_search"), falling.get("last_search")
    require(type(first) is dict and type(last) is dict, "Missing bounded recovery searches")
    if searches == 0:
        require(first == last == {}, "Invented recovery search samples")
    else:
        for item, index in ((first, 1), (last, searches)):
            integer(item, "search", index, index)
            integer(item, "game_time", 0, 2**63 - 1)
            integer(item, "combat_elapsed_ticks", 0, 9_999)
            windows = integer(item, "support_windows", 1, maximum_queries)
            require(item.get("window_height") == 1 and item.get("room_min_y") == low[1],
                    "Support query window or original floor changed")
            start = vector(item.get("from"))
            box = actual_player_box(item.get("player_bounds"), start)
            in_original_room(start, box, start, low, high)
            result = item.get("result")
            require(result in {"no_landing", "landing_found", "landing_outside_finite_segments"},
                    "Unknown actual recovery search result")
            if result == "landing_found":
                landing = vector(item.get("landing"))
                descent = start[1] - landing[1]
                require(close([start[0], start[2]], [landing[0], landing[2]])
                        and 1 + EPS < descent <= maximum_descent + EPS,
                        "Recovery landing is not an actual deeper vertical floor")
                count = integer(item, "segments", 2, 16)
                require(count == math.ceil(descent - EPS) and windows == count,
                        "Recovery support windows or finite downward segments are inconsistent")
                in_original_room(landing, box, start, low, high)
                support(item.get("landing_support"), landing, shifted_box(box, start, landing))
            else:
                require("landing" not in item and "landing_support" not in item and "segments" not in item,
                        "Failed recovery search invented a landing")
        require(first == last if searches == 1 else last["game_time"] - first["game_time"] >= 20 * (searches - 1),
                "Bounded recovery search times contradict cadence")
    search_samples = {item["search"]: item for item in (first, last)} if searches else {}
    first, last = falling.get("first_segment"), falling.get("last_segment")
    require(type(first) is dict and type(last) is dict, "Missing bounded recovery segments")
    if moves == 0:
        require(first == last == {} and maximum_segment == 0, "Invented recovery movement")
        return
    require(first.get("sequence") == 1 and last.get("sequence") == moves, "Recovery first/latest segment lost")
    for item in (first, last):
        integer(item, "sequence", 1, moves)
        integer(item, "fall", 1, started)
        integer(item, "search", 1, searches)
        integer(item, "game_time", 0, 2**63 - 1)
        integer(item, "combat_elapsed_ticks", 0, 9_999)
        start, landing = vector(item.get("start")), vector(item.get("landing"))
        before, after = vector(item.get("from")), vector(item.get("to"))
        box = actual_player_box(item.get("player_bounds_before"), before)
        descent = start[1] - landing[1]
        require(close([start[0], start[2]], [landing[0], landing[2]])
                and 1 + EPS < descent <= maximum_descent + EPS, "Recovery landing changed")
        total = integer(item, "segments", 2, 16)
        ordinal = integer(item, "segment", 1, total)
        require(total == math.ceil(descent - EPS), "Recovery segment count exceeds its finite landing")
        original_search = search_samples.get(item["search"])
        if original_search is not None:
            require(original_search.get("result") == "landing_found"
                    and close(start, original_search["from"]) and close(landing, original_search["landing"])
                    and total == original_search["segments"], "Recovery move changed its retained actual landing search")
        expected_before = start if ordinal == 1 else [start[0], start[1] - ordinal + 1, start[2]]
        expected_after = landing if ordinal == total else [start[0], start[1] - ordinal, start[2]]
        require(close(before, expected_before) and close(after, expected_after),
                "Recovery segment skipped, rose or moved horizontally")
        complete = item.get("complete")
        require(type(complete) is bool and complete == (ordinal == total)
                and item.get("from_supported") is False and type(item.get("to_supported")) is bool
                and item["to_supported"] == complete, "Recovery completed without its actual supported landing")
        support(item.get("landing_support"), landing, shifted_box(box, before, landing))
        require(item.get("remaining_original_sweeps_revalidated") is True
                and item.get("actual_landing_revalidated") is True,
                "Recovery bypassed actual collision/readiness/landing revalidation")
        require(item.get("npc_displacement") == 0 and item.get("npc_motion_target_ai_unchanged") is True,
                "Recovery falling altered the original NPC")
        integer(item, "ticket_count", 1, 16)
        actual = distance(before, after)
        require(EPS < actual <= 1 + EPS and actual <= maximum_segment + EPS
                and abs(number(item, "displacement", 0, 1 + EPS) - actual) <= EPS,
                "Recovery displacement exceeds the original one-metre down step")
        for point in (start, landing, before, after):
            in_original_room(point, box, before, low, high)
    require(first == last if moves == 1 else last["game_time"] - first["game_time"] >= moves - 1,
            "Recovery movement time/order is inconsistent")
    samples = {item["sequence"]: item for item in (first, last)}
    require(sum(int(item["complete"]) for item in samples.values()) <= completed
            and not (pending and last["fall"] == started and last["complete"]),
            "Recovery completion accounting contradicts actual retained segments")
    if first["fall"] == last["fall"]:
        require(close(first["start"], last["start"]) and close(first["landing"], last["landing"])
                and first["segments"] == last["segments"]
                and last["segment"] - first["segment"] == moves - 1,
                "Pending recovery landing/sequence was silently replaced")
    else:
        require(last["fall"] > first["fall"] and last["search"] >= first["search"],
                "Recovery falls are out of order")


def verify_receipt(row, source_sha, require_complete=False):
    require(type(row) is dict and type(row.get("schema")) is int and row["schema"] == 1 and row.get("policy") == POLICY,
            "Unknown ground-route evidence schema/policy")
    require(re.fullmatch(r"[0-9a-f]{40}", source_sha) is not None
            and row.get("source_commit") == source_sha, "Ground-route source mismatch")
    require(row.get("scope") == "original_native_altar_ground_route" and row.get("diagnostic_only") is True,
            "Route creation cannot assert acquisition success")
    require(row.get("caps") == CAPS and all(type(x) is int for x in row["caps"].values()),
            "Ground-route budgets changed")
    for key in ("fresh_world_run", "instance", "player", "finder"):
        value = row.get(key)
        require(type(value) is str and str(uuid.UUID(value)) == value, f"Invalid {key}")
    require(row["player"] != row["finder"], "Original player and finder are distinct")
    low, high = vector(row.get("lair_min")), vector(row.get("lair_max"))
    require(all(type(x) is int for x in low + high) and all(a <= b for a, b in zip(low, high)),
            "Invalid original room bounds")
    stage = integer(row, "stage", 4, 5)
    integer(row, "original_scan_positions_per_altar", 49, 49)
    integer(row, "original_scan_ray_pairs", 392, 392)
    integer(row, "route_prospective_pick_rays", 0, 0)
    plans = integer(row, "plans", 0, 500)
    moves = integer(row, "moves", 0, 9_999)
    invalidations = integer(row, "invalidations", 0, 9_999)
    started = integer(row, "transitions_started", 0, 9_999)
    completed = integer(row, "completed_transitions", 0, moves)
    projections = integer(row, "downward_projections", 0, completed)
    integer(row, "waits", 0, 10_000)
    pending, recovery = row.get("pending_transition"), row.get("recovery_required")
    require(type(pending) is bool and type(recovery) is bool, "Missing pending-transition state")
    require(started == completed + invalidations + int(pending), "Lost or invented pending transition")
    require(moves <= 2 * (completed + invalidations + int(pending)), "Unbounded transition segments")
    if require_complete:
        require(stage == 5, "Original post-boss custody stage was not reached")
    verify_vertical_recovery(row, low, high, require_complete)
    if require_complete:
        require(not pending and not recovery, "Acquisition leaves an unfinished navigation transition")
    replan = integer(row, "minimum_replan_interval", 0, 9_999)
    interval = integer(row, "minimum_move_interval", 0, 9_999)
    require((replan == 0 if plans < 2 else replan >= 20)
            and (interval == 0 if moves < 2 else interval >= 1), "Replan/movement cadence changed")
    maxima = {
        "maximum_nodes": integer(row, "maximum_nodes", 0, 1024),
        "maximum_edges": integer(row, "maximum_edges", 0, 8192),
        "maximum_neighbor_support_probes": integer(row, "maximum_neighbor_support_probes", 0, 8192),
        "maximum_waypoints": integer(row, "maximum_waypoints", 0, 128),
    }
    max_segment = number(row, "maximum_segment", 0, 4 + EPS)
    max_rise = number(row, "maximum_rise", 0, 4 + EPS)
    max_drop = number(row, "maximum_drop", 0, 1 + EPS)
    require(number(row, "maximum_finder_displacement", 0, 0) == 0, "Fallback moved the original finder")
    first, last = row.get("first_plan"), row.get("last_plan")
    require(type(first) is dict and type(last) is dict, "Missing first/last planning evidence")
    if plans == 0:
        require(first == last == {} and all(value == 0 for value in maxima.values()), "Invented route planning")
    else:
        for item, index in ((first, 1), (last, plans)):
            integer(item, "plan", index, index)
            integer(item, "game_time", 0, 2**63 - 1)
            integer(item, "combat_elapsed_ticks", 0, 9_999)
            vector(item.get("start"))
            number(item, "native_max_up_step", 0, 2**31)
            number(item, "reach", .05, 3)
            integer(item, "ready_altars", 0, 4)
            require(item.get("prospective_pick_rays") == 0, "Planner performed altar picks")
            nodes = integer(item, "nodes", 0, maxima["maximum_nodes"])
            integer(item, "expanded_nodes", 0, nodes)
            edges = integer(item, "edge_candidates", 0, maxima["maximum_edges"])
            probes = integer(item, "neighbor_support_probes", 0, maxima["maximum_neighbor_support_probes"])
            integer(item, "support_faces_examined", 0, probes * 128)
            integer(item, "blocked_edges", 0, edges)
            count = integer(item, "waypoints", 0, maxima["maximum_waypoints"])
            integer(item, "tried_goals", 0, 128)
            result = item.get("result")
            require(result in {"found", "no_route", "search_budget", "goal_budget", "no_ready_altars", "unsupported_start"},
                    "Unknown planner outcome")
            if result == "found":
                require(nodes >= 2 and 1 <= count < nodes, "Found route lacks bounded standing waypoints")
                vector(item.get("goal"))
            else:
                require(count == 0 and "goal" not in item, "Failed search invented a route")
        require(first == last if plans == 1 else
                last["game_time"] - first["game_time"] >= 20 * (plans - 1),
                "First/last plan times contradict the replan cadence")
    wait = row.get("last_wait")
    require(type(wait) is dict and (bool(wait) == (row["waits"] > 0)), "Missing actual last wait")
    if wait:
        require(type(wait.get("reason")) is str and 0 < len(wait["reason"]) <= 128, "Invalid wait reason")
        integer(wait, "game_time", 0, 2**63 - 1)
        integer(wait, "combat_elapsed_ticks", 0, 9_999)
        vector(wait.get("player"))
        require(type(wait.get("pending_transition")) is bool and type(wait.get("recovery_required")) is bool,
                "Invalid wait transition state")
    rows = row.get("segments")
    require(type(rows) is list and len(rows) <= min(moves, CAPS["rows"])
            and integer(row, "omitted_segments", 0, moves) == moves - len(rows), "Invalid bounded segment accounting")
    if moves == 0:
        require(rows == [] and max_segment == max_rise == max_drop == 0 and projections == 0,
                "Invented navigation without any original move")
        return
    require(len(rows) >= min(moves, 5), "Bounded evidence lost the first four/latest segment")
    require([item.get("sequence") for item in rows[:4]] == list(range(1, min(4, moves) + 1)),
            "First original movement segments were lost")
    require(rows[-1].get("sequence") == moves, "Latest original movement segment was lost")
    require([item.get("sequence") for item in rows[4:]] == list(range(moves - max(0, len(rows) - 4) + 1, moves + 1)),
            "Retained tail is not the latest consecutive movement segments")
    previous = None
    for item in rows:
        sequence = integer(item, "sequence", 1, moves)
        integer(item, "plan", 0, plans)
        transition = integer(item, "transition", 1, started)
        integer(item, "invalidations_before", 0, invalidations)
        tick = integer(item, "game_time", 0, 2**63 - 1)
        integer(item, "combat_elapsed_ticks", 0, 9_999)
        start, end = vector(item.get("transition_start")), vector(item.get("transition_end"))
        before, after = vector(item.get("from")), vector(item.get("to"))
        box = vector(item.get("player_bounds_before"), 6)
        require(all(box[i] < box[i + 3] for i in range(3)) and abs(box[1] - before[1]) <= EPS
                and abs((box[0] + box[3]) / 2 - before[0]) <= EPS
                and abs((box[2] + box[5]) / 2 - before[2]) <= EPS, "Invalid actual player body")
        actual_step = number(item, "native_max_up_step", 0, 2**31)
        captured_step = number(item, "captured_max_up_step", 0, 2**31)
        rise = end[1] - start[1]
        kind = item.get("kind")
        if kind in {"start_projection", "recovery_projection"}:
            require(abs(end[0] - start[0]) <= EPS and abs(end[2] - start[2]) <= EPS
                    and -1 - EPS <= rise < -EPS and item.get("start_support") == [],
                    "Start/recovery projection grants an upward or horizontal move")
            points = [end]
        else:
            require(kind == "standing_edge", "Unknown segment kind")
            require(standing_column_edge(start, end)
                    and -1 - EPS <= rise <= min(actual_step, captured_step) + EPS,
                    "Standing transition exceeds native step/drop or centered eight-neighbour bounds")
            support(item.get("start_support"), start, shifted_box(box, before, start))
            if rise > EPS:
                points = [[start[0], end[1], start[2]], end]
            elif rise < -EPS:
                points = [[end[0], start[1], end[2]], end]
            else:
                points = [end]
        ordinal = integer(item, "segment", 1, len(points))
        require(item.get("segments") == len(points) and type(item.get("complete")) is bool
                and item["complete"] == (ordinal == len(points)), "Pending step segment accounting changed")
        expected_before = start if ordinal == 1 else points[ordinal - 2]
        require(close(before, expected_before) and close(after, points[ordinal - 1]),
                "Movement skipped or invented part of the fixed pending transition")
        support(item.get("end_support"), end, shifted_box(box, before, end))
        require(type(item.get("from_supported")) is bool and type(item.get("to_supported")) is bool
                and (kind != "standing_edge" or ordinal != 1 or item["from_supported"])
                and (not item["complete"] or item["to_supported"]), "Ground support missing at a standing endpoint")
        require(item.get("remaining_sweeps_revalidated") is True and item.get("standing_endpoints_revalidated") is True,
                "Move lacks full remaining collision/readiness revalidation")
        require(item.get("npc_displacement") == 0 and item.get("npc_motion_target_ai_unchanged") is True,
                "Ground route altered the original NPC")
        integer(item, "ticket_count", 1, 16)
        actual = distance(before, after)
        require(EPS < actual <= 4 + EPS and abs(number(item, "displacement", 0, 4 + EPS) - actual) <= EPS
                and actual <= max_segment + EPS and max(0, rise) <= max_rise + EPS
                and max(0, -rise) <= max_drop + EPS, "Movement maxima or actual displacement are inconsistent")
        for point in (before, after, start, end):
            translated = shifted_box(box, before, point)
            require(all(low[i] - EPS <= translated[i] and translated[i + 3] <= high[i] + 1 + EPS for i in range(3)),
                    "Segment leaves the original room")
        if previous:
            gap = sequence - previous["sequence"]
            require(gap > 0 and tick - previous["game_time"] >= gap
                    and transition >= previous["transition"]
                    and item["invalidations_before"] >= previous["invalidations_before"],
                    "Movement order/cadence is inconsistent")
            if transition == previous["transition"]:
                require(gap == 1 and not previous["complete"] and ordinal == previous["segment"] + 1
                        and close(start, previous["transition_start"]) and close(end, previous["transition_end"])
                        and kind == previous["kind"] and captured_step == previous["captured_max_up_step"],
                        "A completed or changed transition was resumed")
            if gap == 1 and not previous["complete"] and item["invalidations_before"] == previous["invalidations_before"]:
                require(transition == previous["transition"] and ordinal == previous["segment"] + 1
                        and close(before, previous["to"]), "Unfinished rise/drop was silently replaced or undone")
        previous = item


def verify_file(path, source_sha, require_complete=False):
    require(path.is_file() and not path.is_symlink(), "Route receipt must be an original regular file")
    with path.open("rb") as stream:
        raw = stream.read(LIMIT + 1)
    require(len(raw) <= LIMIT and raw.endswith(b"\n"), "Route byte cap includes its final newline")
    row = json.loads(raw)
    marker = path.with_name("fresh-world.marker")
    require(marker.is_file() and not marker.is_symlink(), "Original fresh-world marker is missing or linked")
    with marker.open("rb") as stream:
        marker_raw = stream.read(129)
    require(0 < len(marker_raw) <= 128, "Original fresh-world marker exceeds its bounded read")
    marker_id = marker_raw.decode("utf-8").strip()
    require(str(uuid.UUID(marker_id)) == marker_id and row.get("fresh_world_run") == marker_id,
            "Route receipt does not belong to the original fresh native world")
    verify_receipt(row, source_sha, require_complete)
    return row


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("receipt", type=Path)
    parser.add_argument("--source-sha", required=True)
    parser.add_argument("--require-complete", action="store_true")
    args = parser.parse_args()
    verify_file(args.receipt, args.source_sha, args.require_complete)
    print("NPC ground-route evidence: valid bounded diagnostics; original acquisition remains separately required")


if __name__ == "__main__":
    main()
