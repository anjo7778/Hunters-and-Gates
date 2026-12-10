"""Validate bounded observations of the original NPC entrant approach.
This diagnostic never substitutes for the original acquisition/custody gate.
"""
from __future__ import annotations
import argparse
import json
import math
from pathlib import Path
import re
import uuid

LIMIT = 16_384
OUTCOMES = ("outside_native_reach", "endpoint_volume_refused", "full_sweep_refused", "native_clip_blocked", "eligible")
GUARDS = ("room_min", "room_max", "core_clear", "entities_loaded", "entity_ticking", "no_collision")
FALSE_KEYS = tuple(f"{scope}.{guard}" for scope in ("endpoint", "sweep") for guard in GUARDS)
CAPS = dict(bytes=LIMIT, positions_per_call=24, failed_call_samples=2,
            rejected_candidate_samples_per_call=2, blocked_clip_samples_per_failed_call=1, false_guard_keys=12)
EPS = 1.0e-6


def need(ok, message):
    if not ok:
        raise ValueError(message)


def integer(value, low, high):
    need(type(value) is int and low <= value <= high, "Invalid bounded count")
    return value


def finite(value, low=-math.inf, high=math.inf):
    need(type(value) in (int, float) and math.isfinite(value) and low <= value <= high,
         "Invalid finite observation")
    return value


def vector(value, n=3):
    need(type(value) is list and len(value) == n, "Invalid coordinate count")
    for item in value:
        finite(item)
    return value


def box(value):
    vector(value, 6)
    need(all(value[i] < value[i+3] for i in range(3)), "Invalid body volume")
    return value


def identity(value):
    need(type(value) is str and str(uuid.UUID(value)) == value, "Noncanonical original identity")
    return value


def close(a, b):
    return len(a) == len(b) and all(abs(x-y) <= EPS for x, y in zip(a, b))


def counts(row, total):
    need(type(row) is dict and set(row) == set(OUTCOMES), "Unknown candidate outcome")
    for value in row.values():
        integer(value, 0, total)
    need(sum(row.values()) == total, "Lost or duplicated candidate outcome")
    return row


def false_guards(row, outcomes, total):
    need(type(row) is dict and set(row) == set(FALSE_KEYS), "Unknown false-predicate key")
    for value in row.values():
        integer(value, 0, total)
    need(sum(row[f"endpoint.{g}"] for g in GUARDS) == outcomes["endpoint_volume_refused"]
         and sum(row[f"sweep.{g}"] for g in GUARDS) == outcomes["full_sweep_refused"],
         "False-predicate totals disagree with candidate refusals")


def volume(row, expected, scene):
    need(type(row) is dict and close(box(row.get("volume")), expected), "Recorded volume differs from the original endpoint/sweep")
    checks = row.get("checks")
    allowed = {f"{g}:{v}" for g in GUARDS for v in ("true", "false")}
    need(type(checks) is dict and set(checks) <= allowed, "Unknown evaluated volume predicate")
    for value in checks.values():
        integer(value, 1, 100)
    def count(guard, result):
        return checks.get(f"{guard}:{str(result).lower()}", 0)
    false = row.get("first_false_guard")
    need(type(false) is dict and type(row.get("original_return")) is bool, "Missing actual volume result")
    failures = [g for g in GUARDS if count(g, False)]
    need(len(failures) <= 1 and all(count(g, False) <= 1 for g in GUARDS), "Original short circuit was not preserved")
    expected_failure = failures[0] if failures else None
    need(bool(false) == bool(expected_failure), "Missing actual false guard")
    if false:
        need(false.get("guard") == expected_failure and false.get("original_return") is False, "False guard mismatch")
    stopped = False
    for guard in GUARDS[:3]:
        need(count(guard, True) + count(guard, False) == (0 if stopped else 1), "Early guard evaluation order changed")
        stopped = stopped or count(guard, False) == 1
    xmin, zmin = math.floor(expected[0]) >> 4, math.floor(expected[2]) >> 4
    xmax, zmax = math.floor(math.nextafter(expected[3], -math.inf)) >> 4, math.floor(math.nextafter(expected[5], -math.inf)) >> 4
    chunks = (xmax-xmin+1)*(zmax-zmin+1)
    loaded, ticking = count("entities_loaded", True), count("entity_ticking", True)
    if stopped:
        need(all(count(g, v) == 0 for g in GUARDS[3:] for v in (True, False)), "Query ran after a rejected room/core guard")
    elif count("entities_loaded", False):
        need(loaded == ticking < chunks and count("entity_ticking", False) == 0
             and count("no_collision", True) + count("no_collision", False) == 0, "Loaded short circuit changed")
    elif count("entity_ticking", False):
        need(loaded == ticking+1 <= chunks and count("no_collision", True) + count("no_collision", False) == 0,
             "Ticking short circuit changed")
    else:
        need(loaded == ticking == chunks and count("no_collision", True) + count("no_collision", False) == 1,
             "Native collision query lacks original readiness")
    need(row["original_return"] == (expected_failure is None), "Original volume return was rewritten")
    if expected_failure in ("entities_loaded", "entity_ticking"):
        integer(false.get("chunk"), -(2**63), 2**63-1)
    low, high = scene["lair_min"], scene["lair_max"]
    minimum = [math.floor(x) for x in expected[:3]]
    maximum = [math.floor(math.nextafter(x, -math.inf)) for x in expected[3:]]
    for guard, actual in (("room_min", all(a <= x <= b for a, x, b in zip(low, minimum, high))),
                          ("room_max", all(a <= x <= b for a, x, b in zip(low, maximum, high)))):
        if count(guard, True) + count(guard, False):
            need(count(guard, actual) == 1, "Recorded room predicate contradicts its actual volume")
    core = scene["core_bounds"]
    clear = expected[3]+2 <= core[0] or expected[0]-2 >= core[3] or expected[5]+2 <= core[2] or expected[2]-2 >= core[5]
    if count("core_clear", True) + count("core_clear", False):
        need(count("core_clear", clear) == 1, "Recorded original horizontal core guard contradicts its volume")
    return row["original_return"]


def clip(row, expected_from):
    need(type(row) is dict and close(vector(row.get("from")), expected_from), "Clip origin is not the candidate eye")
    vector(row.get("to")); vector(row.get("hit"))
    position = vector(row.get("block"))
    need(all(type(x) is int for x in position), "Invalid original block hit position")
    need(row.get("type") == "BLOCK" and row.get("face") in {"UP", "DOWN", "NORTH", "SOUTH", "EAST", "WEST"}
         and type(row.get("inside")) is bool, "Rejected candidate lacks an actual blocked clip")


def candidate(row, index, scene):
    need(type(row) is dict, "Missing rejected candidate")
    integer(row.get("index"), index, index)
    position, eye = vector(row.get("position")), vector(row.get("eye"))
    need(close(eye, [position[0], position[1]+scene["player_eye_height"], position[2]]), "Candidate eye was changed")
    distance = finite(row.get("range_distance_squared"), 0)
    bounds = scene["target_bounds"]
    actual_distance = sum(max(bounds[i]-eye[i], 0, eye[i]-bounds[i+3])**2 for i in range(3))
    need(abs(distance-actual_distance) <= EPS*max(1, actual_distance), "Recorded native AABB range distance differs")
    outside = distance >= scene["native_range"]**2
    need(type(row.get("range_rejected")) is bool and row["range_rejected"] == outside, "Native reach predicate changed")
    for flag in ("endpoint_evaluated", "sweep_evaluated", "clip_evaluated"):
        need(type(row.get(flag)) is bool, "Missing actual evaluation state")
    if outside:
        need(row.get("outcome") == "outside_native_reach"
             and not any(row[f"{s}_evaluated"] for s in ("endpoint", "sweep", "clip"))
             and not any(s in row for s in ("endpoint", "sweep", "clip")), "Queries ran after range refusal")
        return
    before, body = scene["player_position"], scene["player_bounds"]
    delta = [a-b for a, b in zip(position, before)]
    endpoint = [body[i]+delta[i % 3] for i in range(6)]
    sweep = [body[i]+(min(0, delta[i]) if i < 3 else max(0, delta[i-3])) for i in range(6)]
    need(row["endpoint_evaluated"], "Original endpoint query was skipped")
    if not volume(row.get("endpoint"), endpoint, scene):
        need(row.get("outcome") == "endpoint_volume_refused" and not row["sweep_evaluated"] and not row["clip_evaluated"]
             and "sweep" not in row and "clip" not in row, "Queries ran after endpoint refusal")
        return
    need(row["sweep_evaluated"], "Original full-sweep query was skipped")
    if not volume(row.get("sweep"), sweep, scene):
        need(row.get("outcome") == "full_sweep_refused" and not row["clip_evaluated"] and "clip" not in row,
             "Clip ran after sweep refusal")
        return
    need(row["clip_evaluated"] and row.get("outcome") == "native_clip_blocked", "Completed no-candidate call invented an eligible endpoint")
    clip(row.get("clip"), eye)


def failure_sample(row, failure_index, calls, parent):
    need(type(row) is dict, "Missing first/last failed approach")
    integer(row.get("failed_call"), failure_index, failure_index)
    integer(row.get("call"), 1, calls)
    integer(row.get("game_time"), 0, 2**63-1)
    integer(row.get("custody_elapsed_ticks"), 0, 3999)
    need(identity(row.get("player")) == parent["player"], "Approach changed the original player")
    identity(row.get("target")); identity(row.get("original_drop"))
    for key in ("player_position", "target_position", "core_position"):
        vector(row.get(key))
    for key in ("player_bounds", "target_bounds", "core_bounds"):
        box(row.get(key))
    finite(row.get("player_eye_height"), 0)
    finite(row.get("native_range"), .000001)
    finite(row.get("radius"), .5)
    outcomes = counts(row.get("candidate_counts"), 24)
    need(outcomes["eligible"] == 0, "Failed approach has an eligible candidate")
    false_guards(row.get("false_guards"), outcomes, 24)
    scene = dict(row, lair_min=parent["lair_min"], lair_max=parent["lair_max"])
    candidate(row.get("first_rejected"), 1, scene)
    candidate(row.get("last_rejected"), 24, scene)
    blocked = row.get("first_blocked_clip")
    need(type(blocked) is dict and bool(blocked) == (outcomes["native_clip_blocked"] > 0), "First actual blocked clip is missing or invented")
    if blocked:
        integer(blocked.get("index"), 1, 24)
        position = vector(blocked.get("position"))
        clip(blocked.get("clip"), [position[0], position[1]+row["player_eye_height"], position[2]])


def verify_receipt(row, source_sha):
    need(type(row) is dict and row.get("schema") == 1 and type(row.get("schema")) is int
         and row.get("scope") == "original_native_entrant_approach" and row.get("diagnostic_only") is True, "Unknown entrant approach evidence")
    need(re.fullmatch(r"[0-9a-f]{40}", source_sha) is not None and row.get("source_commit") == source_sha, "Entrant approach source mismatch")
    need(row.get("caps") == CAPS and all(type(v) is int for v in row["caps"].values()), "Entrant approach bounds changed")
    for key in ("fresh_world_run", "instance", "player", "finder"):
        identity(row.get(key))
    need(row["player"] != row["finder"], "Player and original finder are distinct")
    for key in ("lair_min", "lair_max"):
        need(all(type(x) is int for x in vector(row.get(key))), "Invalid original lair")
    need(all(a <= b for a, b in zip(row["lair_min"], row["lair_max"])), "Reversed original lair")
    stage = integer(row.get("stage"), 4, 5)
    calls = integer(row.get("calls"), 0, 4000)
    completed = integer(row.get("completed_calls"), 0, calls)
    aborted = integer(row.get("aborted_calls"), 0, calls)
    failed = integer(row.get("no_candidate_calls"), 0, completed)
    selected = integer(row.get("selected_calls"), 0, completed)
    need(calls == completed+aborted and completed == failed+selected, "Lost or invented approach calls")
    need(stage == 5 or calls == 0, "Pre-boss evidence invented post-boss approaches")
    need(integer(row.get("observation_errors"), 0, 0) == 0, "Observation failed")
    outcomes = counts(row.get("candidate_counts"), completed*24)
    need(selected <= outcomes["eligible"] <= selected*24, "Selected-call candidate count is inconsistent")
    false_guards(row.get("false_guards"), outcomes, completed*24)
    first, last = row.get("first_no_candidate"), row.get("last_no_candidate")
    if failed == 0:
        need(first == last == {}, "Invented rejected approach sample")
    else:
        failure_sample(first, 1, calls, row); failure_sample(last, failed, calls, row)
        need(first == last if failed == 1 else first["call"] < last["call"]
             and first["game_time"] <= last["game_time"], "First/last rejected call ordering differs")


def verify_file(path, source_sha):
    need(path.is_file() and not path.is_symlink(), "Original entrant approach receipt is missing or linked")
    with path.open("rb") as stream:
        raw = stream.read(LIMIT+1)
    need(len(raw) <= LIMIT and raw.endswith(b"\n"), "Entrant approach cap includes its final newline")
    row = json.loads(raw.decode("utf-8"))
    marker = path.with_name("fresh-world.marker")
    need(marker.is_file() and not marker.is_symlink(), "Original world marker is missing or linked")
    with marker.open("rb") as stream:
        marker_raw = stream.read(129)
    need(0 < len(marker_raw) <= 128, "Original world marker exceeds its bound")
    marker_id = marker_raw.decode("utf-8").strip()
    need(identity(marker_id) == row.get("fresh_world_run"), "Entrant approach belongs to a different native world")
    verify_receipt(row, source_sha)
    return row


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("receipt", type=Path)
    parser.add_argument("--source-sha", required=True)
    args = parser.parse_args()
    verify_file(args.receipt, args.source_sha)
    print("NPC entrant approach: bounded original diagnostics verified; acquisition remains separately required")


if __name__ == "__main__":
    main()
