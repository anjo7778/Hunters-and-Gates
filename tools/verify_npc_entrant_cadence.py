"""Verify native-charge cadence observations without inferring damage or custody success.

The original 20-tick fixture throttle is deliberately absent. Every admitted attempt
must instead carry actual full native charge and a strictly later native game tick.
The existing acquisition, target, equipment, damage and custody checks remain separate.
"""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
import re
import uuid

POLICY = "native_full_charge_once_per_server_tick"
CUSTODY_TICKS = 4000
STANCE_POLICY = "prefer_inward_native_impulse_with_original_fallback"
PROJECTION_EPSILON = 1e-9
DECISION_OUTCOMES = {
    "kept_inward", "kept_degenerate", "kept_no_inward_candidate", "approach_inward",
    "approach_nearest_fallback", "detour_fallback", "wait_one_step", "wait_navigation",
    "wait_geometry", "kept_move_budget", "kept_submillimetre", "kept_navigation_wait", "aborted",
}
MOTION_OUTCOMES = {
    "observed", "not_next_tick", "target_unavailable", "finder_target_changed",
    "core_unavailable", "core_moved", "closed_before_next_tick", "superseded_before_native_tick",
}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def integer(value: object) -> bool:
    return type(value) is int


def finite(value: object) -> bool:
    return type(value) in (int, float) and math.isfinite(value)


def _verify_native_cadence(data: dict) -> dict:
    require(type(data) is dict, "Missing entrant cadence object")
    require(data.get("attack_cadence_policy") == POLICY
            and "minimum_attack_cadence" not in data,
            "Entrant cadence must use actual native full charge, not the former fixture throttle")
    require(type(data.get("fixture_minimum_attack_interval_ticks")) is int
            and data["fixture_minimum_attack_interval_ticks"] == 1,
            "Entrant attempts require a strictly later native game tick")
    require(type(data.get("custody_tick_bound")) is int
            and data["custody_tick_bound"] == CUSTODY_TICKS, "Original custody bound changed")
    attempts = data.get("attempts")
    require(integer(attempts) and 0 <= attempts <= CUSTODY_TICKS, "Invalid bounded entrant attempt count")
    require(integer(data.get("fully_charged_attempts"))
            and data["fully_charged_attempts"] == attempts,
            "Every admitted attempt, including omitted rows, must be fully charged")
    for name in ("invalid_native_charge_attempts", "non_increasing_native_tick_attempts",
                 "admitted_tick_mismatches", "previous_interval_mismatches"):
        require(integer(data.get(name)) and data[name] == 0, "Invalid original cadence observation: " + name)

    first, last = data.get("first_attack_game_time"), data.get("last_attack_game_time")
    interval = data.get("minimum_observed_attack_interval")
    low, high = data.get("minimum_admitted_native_charge"), data.get("maximum_admitted_native_charge")
    require(integer(first) and integer(last) and integer(interval), "Invalid native game-tick observations")
    rows = data.get("rows")
    require(type(rows) is list and len(rows) <= min(attempts, 16), "Invalid bounded cadence rows")
    require(integer(data.get("rows_omitted_by_cap"))
            and data["rows_omitted_by_cap"] == attempts - len(rows), "Unaccounted omitted attempt rows")
    require(integer(data.get("file_rows_dropped")) and 0 <= data["file_rows_dropped"] <= data["rows_omitted_by_cap"],
            "Invalid bounded-file row count")
    if attempts == 0:
        require(first == last == interval == -1 and low is None and high is None and not rows,
                "Zero-attempt observation must not invent a charged attack")
    else:
        require(rows and first >= 0 and last >= first and finite(low) and finite(high)
                and 1 <= low <= high, "Missing actual fully charged attempt range")
        if attempts == 1:
            require(first == last and interval == -1, "Single attempt has an invented previous tick")
        else:
            require(interval >= 1 and last - first >= (attempts - 1) * interval,
                    "Native attempt ticks repeat, regress or exceed their observed span")

    previous = None
    for row in rows:
        require(type(row) is dict, "Invalid cadence row")
        attempt, tick = row.get("attempt"), row.get("game_time")
        admitted, charge = row.get("admitted_game_time"), row.get("admitted_native_attack_strength")
        since = row.get("ticks_since_previous_attempt")
        elapsed = row.get("custody_elapsed_ticks")
        before = row.get("player_before")
        require(integer(attempt) and 1 <= attempt <= attempts
                and integer(tick) and first <= tick <= last and integer(admitted) and admitted == tick,
                "Attempt is not bound to its actual native game tick")
        require(finite(charge) and low <= charge <= high and charge >= 1
                and type(before) is dict and finite(before.get("attack_strength"))
                and before["attack_strength"] >= 1, "Retained attempt was not actually fully charged")
        require(integer(elapsed) and 0 <= elapsed < CUSTODY_TICKS, "Attempt escaped the original custody phase")
        require(integer(since) and ((attempt == 1 and since == -1 and tick == first)
                                   or (attempt > 1 and since >= 1)),
                "Attempt has an invalid actual previous native tick")
        if attempt > 1:
            require(since >= interval and since <= tick - first, "Per-attempt interval contradicts native aggregate")
        if previous is not None:
            require(attempt > previous["attempt"] and tick - previous["game_time"] >= attempt - previous["attempt"],
                    "Retained attempts repeat or regress in native time")
            if attempt == previous["attempt"] + 1:
                require(since == tick - previous["game_time"], "Consecutive native interval differs")
        previous = row
    if rows:
        require(rows[-1]["attempt"] == attempts and rows[-1]["game_time"] == last,
                "Final actual attempt was lost or replaced")
    return {"status": "complete", "attack_cadence_policy": POLICY,
            "attempts": attempts, "fully_charged_attempts": data["fully_charged_attempts"],
            "minimum_observed_attack_interval": interval,
            "custody_tick_bound": CUSTODY_TICKS,
            "native_damage_success_inferred": False, "custody_success_inferred": False}


def _vector(value: object, name: str) -> tuple[float, float, float]:
    require(type(value) is list and len(value) == 3 and all(finite(part) for part in value),
            "Missing finite original geometry: " + name)
    return tuple(float(part) for part in value)


def _uuid(value: object, name: str) -> str:
    try:
        require(type(value) is str and str(uuid.UUID(value)) == value,
                "Invalid original identity: " + name)
    except (AttributeError, TypeError, ValueError) as error:
        raise ValueError("Invalid original identity: " + name) from error
    return value


def _bounds(value: object, position, name: str):
    require(type(value) is list and len(value) == 6 and all(finite(part) for part in value)
            and all(value[index] < value[index + 3] for index in range(3)),
            "Missing actual positive native bounding box: " + name)
    require(math.isclose((value[0] + value[3]) / 2, position[0], rel_tol=0, abs_tol=1e-7)
            and math.isclose(value[1], position[1], rel_tol=0, abs_tol=1e-7)
            and math.isclose((value[2] + value[5]) / 2, position[2], rel_tol=0, abs_tol=1e-7),
            "Native bounding box does not bind its actual entity position: " + name)
    return tuple(value)


def _core_clear(player, core) -> bool:
    # Same original pickup prism: inflate horizontally by one, then keep one
    # additional block clear. Height never authorizes walking over the core.
    return (player[3] + 2 <= core[0] or player[0] - 2 >= core[3]
            or player[5] + 2 <= core[2] or player[2] - 2 >= core[5])


def _close(actual: object, expected: float | None, name: str) -> None:
    if expected is None:
        require(actual is None, "Undefined geometry was replaced: " + name)
    else:
        require(finite(actual) and math.isclose(actual, expected, rel_tol=1e-9, abs_tol=1e-8),
                "Original geometry disagrees with its raw observations: " + name)


def _projection(player, target, core) -> float | None:
    attack = (target[0] - player[0], target[2] - player[2])
    inward = (core[0] - target[0], core[2] - target[2])
    attack_length, inward_length = math.hypot(*attack), math.hypot(*inward)
    if min(attack_length, inward_length) <= PROJECTION_EPSILON:
        return None
    return sum(a / attack_length * b / inward_length for a, b in zip(attack, inward))


def _velocity_projection(before, after, target, core) -> float | None:
    inward = (core[0] - target[0], core[2] - target[2])
    length = math.hypot(*inward)
    if length <= PROJECTION_EPSILON:
        return None
    return ((after[0] - before[0]) * inward[0] + (after[2] - before[2]) * inward[1]) / length


def _clock(record: dict, clocks: set[int], name: str) -> int:
    tick, elapsed = record.get("game_time"), record.get("custody_elapsed_ticks")
    require(integer(tick) and tick >= 0 and integer(elapsed) and 0 <= elapsed < CUSTODY_TICKS
            and tick >= elapsed, "Invalid original custody clock: " + name)
    clocks.add(tick - elapsed)
    require(len(clocks) == 1, "Decisions and attacks do not share the original custody clock")
    return tick


def _decision(record: dict, data: dict, policy: dict, clocks: set[int], seen: dict) -> bool:
    require(type(record) is dict, "Missing actual ordinary stance decision")
    require(all(key in record for key in ("projection_before", "projection_after", "selected_projection")),
            "Missing explicitly observed nullable stance geometry")
    number = record.get("decision")
    require(integer(number) and 1 <= number <= policy["decisions"], "Invalid stance decision identity")
    if number in seen:
        require(seen[number] == record, "One original stance decision was rewritten between observations")
    else:
        seen[number] = record
    _clock(record, clocks, "stance decision")
    _uuid(record.get("target"), "stance target")
    require(record.get("original_drop") == data["original_drop"], "Stance substituted the original core")
    before = _vector(record.get("player_before"), "stance player before")
    after = _vector(record.get("player_after"), "stance player after")
    target = _vector(record.get("target_position"), "stance target")
    core = _vector(record.get("core_position"), "stance original core")
    before_box = _bounds(record.get("player_bounds_before"), before, "stance player before")
    after_box = _bounds(record.get("player_bounds_after"), after, "stance player after")
    core_box = _bounds(record.get("core_bounds"), core, "stance original core")
    require(all(math.isclose(before_box[i + 3] - before_box[i], after_box[i + 3] - after_box[i],
                             rel_tol=0, abs_tol=1e-7) for i in range(3)),
            "An ordinary stance step resized its native player bounds")
    projection_before, projection_after = _projection(before, target, core), _projection(after, target, core)
    _close(record.get("projection_before"), projection_before, "stance projection before")
    _close(record.get("projection_after"), projection_after, "stance projection after")
    step = math.dist(before, after)
    _close(record.get("actual_step"), step, "ordinary player step")
    require(step <= 4.000001, "Ordinary stance exceeded the original four-metre player step")
    require(type(record.get("geometry_ready_before")) is bool
            and type(record.get("scan_performed")) is bool, "Missing original stance admission observations")
    ready, scanned = record["geometry_ready_before"], record["scan_performed"]
    navigation_tick = record.get("navigation_tick_before")
    require(integer(navigation_tick) and (navigation_tick == -(1 << 63) or 0 <= navigation_tick <= record["game_time"]),
            "Missing original native navigation budget clock")
    if ready:
        require(_core_clear(before_box, core_box), "Ready native stance overlaps the original horizontal core guard")
    if step > 0:
        sweep = tuple(min(before_box[i], after_box[i]) for i in range(3)) + tuple(
            max(before_box[i], after_box[i]) for i in range(3, 6))
        require(_core_clear(after_box, core_box) and _core_clear(sweep, core_box),
                "Actual ordinary stance movement crosses the original horizontal core guard")
    eligible, inward = record.get("eligible_candidates"), record.get("inward_candidates")
    require(integer(eligible) and integer(inward) and 0 <= inward <= eligible <= 24,
            "Stance escaped the original bounded candidate scan")
    selected = record.get("selected_position")
    selected_projection = None
    if selected == []:
        require(record.get("selected_projection") is None, "Unselected stance invented a projection")
    else:
        selected = _vector(selected, "selected ordinary stance")
        require(eligible > 0 and scanned, "Selected stance has no original eligible candidate")
        selected_projection = _projection(selected, target, core)
        _close(record.get("selected_projection"), selected_projection, "selected stance projection")
    outcome = record.get("outcome")
    require(outcome in DECISION_OUTCOMES - {"aborted"}, "An aborted or unknown stance cannot establish its policy")
    if not scanned:
        require(eligible == inward == 0 and selected == []
                and outcome in {"kept_inward", "kept_degenerate"}, "An unobserved scan invented policy candidates")
    if outcome in {"kept_inward", "kept_degenerate", "kept_no_inward_candidate"}:
        require(ready and before == after and step == 0 and selected == [],
                "Keeping an already valid native stance must not move or replace it")
        if outcome == "kept_inward":
            require(not scanned and projection_before is not None and projection_before > PROJECTION_EPSILON,
                    "Kept inward stance does not point toward the original core")
        elif outcome == "kept_degenerate":
            require(not scanned and projection_before is None, "A finite ordinary stance was called degenerate")
        else:
            require(scanned and inward == 0 and projection_before is not None
                    and projection_before <= PROJECTION_EPSILON,
                    "The no-inward fallback must retain its existing valid native attack")
    if outcome in {"approach_inward", "approach_nearest_fallback"}:
        require(scanned and selected != [] and step > 0,
                "An approach needs an actual original candidate and player movement")
        require(navigation_tick != record["game_time"], "A second ordinary player step reused the native tick")
        delta = tuple(a - b for a, b in zip(selected, before))
        distance = math.sqrt(sum(component * component for component in delta))
        require(distance > 0, "An approach cannot move toward its starting point")
        expected = tuple(b + d * min(4, distance) / distance for b, d in zip(before, delta))
        require(all(math.isclose(a, b, rel_tol=0, abs_tol=1e-6) for a, b in zip(after, expected)),
                "Actual player stance does not follow its bounded selected step")
        if outcome == "approach_inward":
            require(inward > 0 and selected_projection is not None and selected_projection > PROJECTION_EPSILON,
                    "Preferred candidate does not have an inward native impulse direction")
        else:
            require(not ready and inward == 0, "Nearest fallback replaced a valid attack or ignored an inward candidate")
    if outcome == "detour_fallback":
        require(not ready and scanned and eligible == inward == 0 and selected == [],
                "Ordinary detour requires the original invalid geometry and empty direct scan")
    if outcome in {"wait_one_step", "wait_navigation", "wait_geometry"}:
        require(not ready and scanned and selected != [] and before == after and step == 0,
                "A geometry wait suppressed an already valid attack or invented native movement")
    if outcome in {"kept_move_budget", "kept_submillimetre", "kept_navigation_wait"}:
        require(ready and scanned and selected != [] and before == after and step == 0
                and inward > 0 and selected_projection is not None and selected_projection > PROJECTION_EPSILON
                and projection_before is not None and projection_before <= PROJECTION_EPSILON,
                "A valid no-move fallback must preserve its original attack and merely optional inward preference")
    if outcome in {"kept_move_budget", "wait_one_step"}:
        require(navigation_tick == record["game_time"], "The original native movement budget was not already used")
    if outcome in {"kept_submillimetre", "wait_geometry"}:
        require(navigation_tick != record["game_time"] and math.dist(before, selected) < .001,
                "The selected native stance is not an original submillimetre no-op")
    if outcome in {"kept_navigation_wait", "wait_navigation"}:
        require(navigation_tick != record["game_time"] and math.dist(before, selected) >= .001,
                "A native navigation no-op bypassed an earlier original movement guard")
    return (outcome == "approach_inward" and projection_before is not None
            and projection_before <= PROJECTION_EPSILON and projection_after is not None
            and projection_after > PROJECTION_EPSILON)


def _motion(row: dict, data: dict, policy: dict, clocks: set[int], seen: dict) -> tuple[bool, bool]:
    from verify_npc_aegis_acquisition import verify_entrant_target_scope

    _clock(row, clocks, "actual attack")
    require("attack_inward_projection" in row and "inward_velocity_change" in row,
            "Missing explicitly observed attack/motion projection")
    target_id = _uuid(row.get("target"), "actual attack target")
    require(target_id not in {data[key] for key in ("player", "finder_body", "original_boss", "original_drop")},
            "Ordinary post-boss assistance substituted an original participant, boss or core")
    verify_entrant_target_scope(row.get("native_target_guard"), instance=data["instance"], target=target_id)
    for key in ("native_reach", "line_of_sight", "core_horizontal_clear"):
        require(row.get(key) is True, "Actual ordinary attack lost its original geometry guard: " + key)
    require(type(row.get("player_after")) is dict, "Missing actual player state after the native attack")
    player = _vector(row["player_before"].get("position"), "attacking player")
    player_after = _vector(row["player_after"].get("position"), "player after actual attack")
    target = _vector(row.get("target_position"), "target before actual attack")
    target_after = _vector(row.get("target_position_after"), "target after actual attack")
    core = _vector(row.get("core_position"), "original core before actual attack")
    core_after = _vector(row.get("core_position_after"), "original core after actual attack")
    player_box = _bounds(row.get("player_bounds_before"), player, "attacking player")
    player_after_box = _bounds(row.get("player_bounds_after"), player_after, "player after actual attack")
    core_box = _bounds(row.get("core_bounds_before"), core, "original core before actual attack")
    core_after_box = _bounds(row.get("core_bounds_after"), core_after, "original core after actual attack")
    require(_core_clear(player_box, core_box) and _core_clear(player_after_box, core_after_box),
            "Actual attack violates the original horizontal core-clearance guard")
    velocity = _vector(row.get("target_motion_before"), "target native velocity before")
    velocity_after = _vector(row.get("target_motion_after"), "target native velocity after")
    projection = _projection(player, target, core)
    velocity_change = _velocity_projection(velocity, velocity_after, target, core)
    _close(row.get("attack_inward_projection"), projection, "actual attack inward projection")
    _close(row.get("inward_velocity_change"), velocity_change, "actual native inward velocity change")
    immediate = []
    for phase in ("before", "after"):
        for stem in ("original_core_present", "target_present", "finder_target_same", "same_native_level"):
            key = stem + "_" + phase
            require(type(row.get(key)) is bool, "Missing exact native identity observation: " + key)
            if phase == "before":
                require(row[key], "An attack was admitted without its original live current target and core")
            immediate.append(row[key])
    hits, damage = row.get("native_player_attack_post_events"), row.get("native_player_attack_damage")
    require(integer(hits) and hits >= 0 and finite(damage) and damage >= 0
            and (hits > 0 or damage == 0), "Invalid direct native player damage observation")
    for key in ("target_health_before", "target_health_after"):
        require(finite(row.get(key)) and row[key] >= 0, "Missing actual native target health: " + key)

    correction = row.get("stance_correction")
    require(type(correction) is dict, "Missing declared stance correlation, including an explicit empty case")
    if correction:
        require(_decision(correction, data, policy, clocks, seen),
                "Attack correlation did not actually change a non-inward stance into an inward stance")
        require(correction["target"] == target_id and correction["original_drop"] == data["original_drop"]
                and correction["game_time"] <= row["game_time"]
                and _vector(correction["core_position"], "correction core anchor") == core
                and projection is not None and projection > PROJECTION_EPSILON,
                "Attack borrowed a foreign, future, moved-core or no-longer-inward stance correction")

    later = row.get("next_native_tick")
    require(type(later) is dict and later.get("status") in MOTION_OUTCOMES,
            "Missing original bounded next-native-tick observation")
    require("horizontal_distance_reduction" in later, "Missing explicitly observed later-motion availability")
    status = later["status"]
    tick = later.get("game_time")
    require(integer(tick) and tick >= row["game_time"], "Later native motion regressed before its actual attack")
    require(later.get("target") == target_id and later.get("original_drop") == data["original_drop"],
            "Later native motion substituted the original target or core identity")
    later_target = _vector(later.get("target_position"), "later original target")
    later_core = _vector(later.get("core_position"), "later original core")
    _vector(later.get("finder_position"), "later original finder")
    later_flags = []
    for key in ("target_present", "original_core_present", "finder_target_same", "same_native_level"):
        require(type(later.get(key)) is bool, "Missing later exact native target observation: " + key)
        later_flags.append(later[key])
    eligible = (tick == row["game_time"] + 1 and all(immediate) and all(later_flags)
                and core == core_after == later_core)
    reduction = (math.hypot(target_after[0] - core[0], target_after[2] - core[2])
                 - math.hypot(later_target[0] - core[0], later_target[2] - core[2]))
    if status == "observed":
        require(eligible, "Later motion is stale, removed, switched, foreign-level or from a moving core")
        _close(later.get("horizontal_distance_reduction"), reduction, "actual later horizontal distance reduction")
    else:
        require(later.get("horizontal_distance_reduction") is None,
                "Unavailable later native motion invented a distance reduction")
        if status not in {"closed_before_next_tick", "superseded_before_native_tick"}:
            require(not eligible, "An eligible original next-tick sample was silently discarded")
        if status == "not_next_tick":
            require(tick != row["game_time"] + 1, "The actual next native tick was called unavailable")
        elif status == "target_unavailable":
            require(not all(row[key] for key in ("target_present_before", "target_present_after",
                                                "same_native_level_before", "same_native_level_after"))
                    or not later["target_present"] or not later["same_native_level"],
                    "Target-unavailable status has no original target/level failure")
        elif status == "finder_target_changed":
            require(not row["finder_target_same_after"] or not later["finder_target_same"],
                    "Switched-target status has no observed current-target change")
        elif status == "core_unavailable":
            require(not row["original_core_present_after"] or not later["original_core_present"],
                    "Core-unavailable status has no observed original-core loss")
        elif status == "core_moved":
            require(not (core == core_after == later_core), "Moved-core status has no actual core movement")

    mechanism = (bool(correction) and projection is not None and projection > PROJECTION_EPSILON
                 and all(immediate) and core == core_after and hits > 0 and damage > 0
                 and velocity_change is not None and velocity_change > PROJECTION_EPSILON
                 and status == "observed" and reduction > PROJECTION_EPSILON)
    require(type(row.get("policy_mechanism")) is bool and row["policy_mechanism"] == mechanism,
            "Claimed stance mechanism disagrees with actual geometry, damage, velocity or later displacement")
    return bool(correction), mechanism


def verify_cadence(data: dict, *, require_policy_mechanism: bool = False) -> dict:
    result = _verify_native_cadence(data)
    require(type(require_policy_mechanism) is bool, "Policy mechanism requirement must be explicit")
    require(data.get("schema") == 1 and type(data.get("schema")) is int
            and data.get("scope") == "original_native_entrant_post_boss_assistance",
            "Missing original entrant observation schema")
    require(type(data.get("source_commit")) is str and re.fullmatch(r"[0-9a-f]{40}", data["source_commit"]),
            "Missing original exact source identity")
    for key in ("fresh_world_run", "player", "finder", "finder_body", "original_boss", "original_drop", "instance"):
        _uuid(data.get(key), key)
    require(len({data[key] for key in ("player", "finder", "finder_body", "original_boss", "original_drop", "instance")}) == 6,
            "Original native identities were substituted or conflated")
    require(data.get("full_acceptance") is False and data.get("autonomous_npc_raid_claim") is False,
            "Entrant policy observation cannot replace original acquisition or claim an autonomous NPC raid")
    for key, expected in (("byte_limit", 32768), ("row_limit", 16), ("observation_errors", 0),
                          ("stage", 5), ("original_deaths", 1), ("original_drops", 1)):
        require(integer(data.get(key)) and data[key] == expected, "Original observation contract changed: " + key)

    policy = data.get("core_relative_stance")
    require(type(policy) is dict and policy.get("policy") == STANCE_POLICY
            and finite(policy.get("projection_epsilon")) and policy["projection_epsilon"] == PROJECTION_EPSILON,
            "Missing exact declared core-relative ordinary stance policy")
    policy = dict(policy)
    for key, expected in (("candidate_limit", 24), ("max_scans_per_tick", 1),
                          ("scan_tick_violations", 0), ("decision_tick_violations", 0)):
        require(integer(policy.get(key)) and policy[key] == expected, "Original bounded stance scan changed: " + key)
    for key in ("decisions", "scans", "inward_corrections", "correlated_attack_attempts", "motion_samples", "mechanism_count"):
        require(integer(policy.get(key)) and 0 <= policy[key] <= CUSTODY_TICKS, "Invalid bounded policy counter: " + key)
    for key, vocabulary, expected in (("outcomes", DECISION_OUTCOMES, policy["decisions"]),
                                      ("motion_outcomes", MOTION_OUTCOMES, data["attempts"])):
        counts = policy.get(key)
        require(type(counts) is dict and set(counts) <= vocabulary
                and all(integer(count) and count >= 0 for count in counts.values())
                and sum(counts.values()) == expected, "Unaccounted original stance/motion observations: " + key)
        policy[key] = {name: counts.get(name, 0) for name in vocabulary}
    require(policy["outcomes"]["aborted"] == 0, "An aborted ordinary stance decision lost required evidence")
    require(data["attempts"] <= policy["decisions"] and policy["scans"] <= policy["decisions"]
            and policy["inward_corrections"] <= policy["outcomes"]["approach_inward"]
            and policy["correlated_attack_attempts"] <= data["attempts"]
            and policy["motion_samples"] == data["attempts"]
            and policy["mechanism_count"] <= min(policy["correlated_attack_attempts"], policy["motion_outcomes"]["observed"]),
            "Native stance, attack and later-motion counters do not close")
    expected_scans = policy["decisions"] - policy["outcomes"]["kept_inward"] - policy["outcomes"]["kept_degenerate"]
    require(policy["scans"] == expected_scans, "Each original stance outcome must account for its sole scan")
    require(policy["correlated_attack_attempts"] == 0 or policy["inward_corrections"] > 0,
            "Correlated attacks have no actual preceding inward correction")
    clocks, seen = set(), {}
    first, last = policy.get("first_decision"), policy.get("last_decision")
    if policy["decisions"] == 0:
        require(first == last == {}, "Zero decisions invented an ordinary stance")
    else:
        _decision(first, data, policy, clocks, seen)
        _decision(last, data, policy, clocks, seen)
        require(first["decision"] == 1 and last["decision"] == policy["decisions"]
                and last["game_time"] - first["game_time"] >= policy["decisions"] - 1,
                "First/final stance decisions were lost, repeated or reordered in native time")
    correlated, proved = [], []
    row_outcomes = {key: 0 for key in MOTION_OUTCOMES}
    total_hits, total_damage = data.get("native_player_attack_post_events"), data.get("native_player_attack_damage")
    require(integer(total_hits) and total_hits >= 0 and finite(total_damage) and total_damage >= 0
            and (total_hits > 0 or total_damage == 0), "Invalid aggregate original player damage observations")
    for row in data["rows"]:
        bound, mechanism = _motion(row, data, policy, clocks, seen)
        if bound:
            correlated.append(row["attempt"])
        if mechanism:
            proved.append(row["attempt"])
        row_outcomes[row["next_native_tick"]["status"]] += 1
    require(len(correlated) <= policy["correlated_attack_attempts"] and len(proved) <= policy["mechanism_count"]
            and all(count <= policy["motion_outcomes"][key] for key, count in row_outcomes.items()),
            "Retained native rows contradict aggregate stance/motion counts")
    retained_hits = sum(row["native_player_attack_post_events"] for row in data["rows"])
    retained_damage = sum(row["native_player_attack_damage"] for row in data["rows"])
    require(retained_hits <= total_hits and retained_damage <= total_damage + 1e-8,
            "Retained native damage rows exceed their actual full observation")
    if not data["rows_omitted_by_cap"]:
        require(len(correlated) == policy["correlated_attack_attempts"] and len(proved) == policy["mechanism_count"]
                and row_outcomes == policy["motion_outcomes"], "Complete native rows do not close their policy counters")
        require(retained_hits == total_hits and math.isclose(retained_damage, total_damage, rel_tol=1e-9, abs_tol=1e-8),
                "Complete native damage rows do not close their actual full observation")
    retained_corrections = sum(_decision(record, data, policy, clocks, seen) for record in tuple(seen.values()))
    require(retained_corrections <= policy["inward_corrections"], "Retained original inward corrections were undercounted")
    ordered_decisions = sorted(seen.values(), key=lambda record: record["decision"])
    require(all(after["game_time"] - before["game_time"] >= after["decision"] - before["decision"]
                for before, after in zip(ordered_decisions, ordered_decisions[1:])),
            "Retained stance decisions repeat or regress in their original native time")
    decisions_by_tick = {record["game_time"]: record for record in ordered_decisions}
    for row in data["rows"]:
        current = decisions_by_tick.get(row["game_time"])
        if current is not None:
            require(current["outcome"] not in {"wait_one_step", "wait_navigation", "wait_geometry", "detour_fallback"}
                    and current["target"] == row["target"] and current["player_after"] == row["player_before"]["position"]
                    and current["target_position"] == row["target_position"] and current["core_position"] == row["core_position"],
                    "Actual attack contradicts its same-tick original stance decision or geometry wait")
    first_attempt, last_attempt = policy.get("first_mechanism_attempt"), policy.get("last_mechanism_attempt")
    require(integer(first_attempt) and integer(last_attempt), "Missing first/final mechanism attempt identities")
    if policy["mechanism_count"] == 0:
        require(first_attempt == last_attempt == -1 and not proved, "Absent mechanism invented retained proof")
    else:
        require(proved and first_attempt == proved[0] and last_attempt == proved[-1]
                and 1 <= first_attempt <= last_attempt <= data["attempts"]
                and last_attempt - first_attempt >= policy["mechanism_count"] - 1
                and ((policy["mechanism_count"] == 1) == (first_attempt == last_attempt)),
                "First or final qualifying native mechanism row was lost, replaced or invented")
    require(not require_policy_mechanism or policy["mechanism_count"] > 0,
            "The declared policy experiment has no actual corrected-stance native motion mechanism")
    result.update(core_relative_stance_policy=STANCE_POLICY,
                  policy_mechanism_proved=policy["mechanism_count"] > 0,
                  policy_mechanism_count=policy["mechanism_count"],
                  exclusive_player_causation_of_later_motion_inferred=False)
    return result


def _unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate original observation key: " + key)
        result[key] = value
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("observation", type=Path)
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--require-policy-mechanism", action="store_true")
    args = parser.parse_args()
    require(re.fullmatch(r"[0-9a-f]{40}", args.expected_source) is not None, "Expected source must be an exact commit")
    require(args.observation.is_file() and not args.observation.is_symlink(), "Original observation is missing or linked")
    with args.observation.open("rb") as stream:
        raw = stream.read(32769)
    require(0 < len(raw) <= 32768, "Original entrant observation exceeds its unchanged 32 KiB bound")
    data = json.loads(raw, object_pairs_hook=_unique_object)
    require(type(data) is dict and data.get("source_commit") == args.expected_source,
            "Original entrant observation belongs to another source")
    marker_path = args.observation.parent / "fresh-world.marker"
    require(marker_path.is_file() and not marker_path.is_symlink(), "Original fresh-world marker is missing or linked")
    with marker_path.open("rb") as stream:
        marker_raw = stream.read(129)
    require(0 < len(marker_raw) <= 128, "Original fresh-world marker exceeds its unchanged bound")
    marker = _uuid(marker_raw.decode("utf-8").strip(), "original fresh-world marker")
    require(data.get("fresh_world_run") == marker, "Original entrant observation belongs to another fresh native world")
    result = verify_cadence(data, require_policy_mechanism=args.require_policy_mechanism)
    result.update(source_commit=args.expected_source, bytes=len(raw))
    print(json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    main()
