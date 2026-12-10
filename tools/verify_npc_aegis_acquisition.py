"""Require one fresh native NPC first-discovery, custody, use and resale journey."""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_god_acquisition as shared
from verify_npc_altar_defense import verify_altar_defense
from verify_npc_core_pickup import verify_core_pickup

ROOT = Path(__file__).resolve().parents[1]
TEST = "huntersgates:npc_aegis_native_acquisition"
WORLD = "gametest-npc-aegis-acquisition"
CHECKPOINT_FILE_LIMIT = 8 * 1024 * 1024
CHECKPOINT_NBT_BUDGET = 64 * 1024 * 1024
CHECKPOINTS = ("npc-aegis-funded-escrow.nbt", "npc-aegis-restored-escrow.nbt")
ALTAR_GEOMETRY_POLICY = "original_native_body_pick_and_bounded_ordinary_navigation"
FLAGS = (
    "native_public_party_admission", "native_helper_spawn_observed", "controlled_entrant_and_helpers",
    "nonwinning_helpers_ai_paused", "boss_health_unmodified", "boss_ai_unmodified", "native_god_protection_unchanged",
    "core_collected_before_player", "copied_drop_denied", "missing_native_body_membership_denied", "native_return",
    "prerequisite_stock_preprovisioned", "original_core_and_frame_consumed", "npc_first_owner", "actual_npc_ward",
    "native_seven_day_resale", "stale_bearer_denied", "cooldown_preserved", "production_ledger_reloaded_from_disk",
    "inventory_reloaded_from_disk", "original_event_replay_denied", "sole_final_original", "controlled_native_simulation_cycles",
    "original_helper_preserved_during_navigation",
    "native_spawn_admission_witness", "original_gate_chunk_unloaded", "gate_unloaded_through_original_pickup",
    "loaded_gate_contradiction_denied", "missing_private_body_witness_denied", "copied_native_body_tags_denied",
    "discarded_body_uuid_replacement_denied", "dead_native_body_row_denied", "duplicate_native_body_row_denied",
    "missing_native_player_participant_denied", "stale_native_session_witness_denied", "retired_original_body_denied",
    "funded_npc_escrow_reloaded", "restored_npc_escrow_reloaded", "npc_ledger_reloaded_before_use",
    "conditional_native_return_recovery", "original_frame_held_until_recovery",
)


def verify_entrant_target_scope(guard: dict, *, instance: str, target: str) -> None:
    """Require the current native body in the lair, retaining its actual origin location."""
    require = shared.require
    require(type(guard) is dict, "Missing original entrant target scope")
    require(guard.get("eligible") is True and guard.get("reason") == "eligible"
            and guard.get("target") == target, "Entrant scope must bind the admitted current target")
    require(guard.get("tier") not in (None, "BOSS") and guard.get("origin_instance") == instance,
            "Entrant target must be an original same-instance nonboss")
    require(guard.get("tracking_is_post_boss_origin_requirement") is False,
            "Completed encounter tracking must remain separately observable")
    for key in ("instance_matches", "origin_encounter_present", "origin_marker_unique",
                "post_boss", "nonboss", "current_finder_target", "alive", "exact_loaded",
                "entity_ticking", "same_lair", "native_hostile"):
        require(guard.get(key) is True, "Missing original entrant target guard: " + key)
    # A hall-origin marker may be outside the boss room even when its exact native
    # body is currently inside. Preserve the boolean; never rewrite it to true.
    require(type(guard.get("origin_marker_in_original_lair")) is bool,
            "The actual original marker location must remain observable")


def verify_melee_geometry(row: dict) -> None:
    require = shared.require
    require(row.get("npc_melee_geometry_policy") == "recheck_native_geometry_within_original_combat_budget",
            "Unavailable native melee geometry must use ordinary rechecks inside the original combat budget")
    shared.integer(row, "native_combat_tick_limit", 10_000, 10_000)
    shared.integer(row, "native_npc_attack_limit", 400, 400)
    observations = shared.integer(row, "npc_melee_geometry_unavailable_observations", 0, 10_000)
    recoveries = shared.integer(row, "npc_melee_geometry_recoveries", 0, observations)
    first = row.get("first_unavailable_melee_geometry")
    require(type(first) is dict, "Missing first unavailable native melee geometry observation")
    if observations == 0:
        require(first == {} and recoveries == 0, "Unobserved native geometry waits must not be invented")
        shared.integer(row, "first_melee_geometry_recovery_elapsed_ticks", -1, -1)
        return
    first_tick = shared.integer(first, "elapsed_ticks", row["gate_unload_elapsed_ticks"], row["native_elapsed_ticks"])
    shared.integer(first, "combat_elapsed_ticks", 0, min(9_999, first_tick))
    require(first.get("npc_body") == row["npc_raid_body"] and first.get("boss") == row["boss"],
            "Native geometry waits must retain the exact original helper and boss bodies")
    require(first.get("boss_alive") is True and first.get("boss_no_ai") is False and first.get("npc_body_loaded") is True,
            "Unavailable geometry must not replace or immobilize the original live encounter")
    require(type(first.get("altar_open")) is bool and type(first.get("native_protected")) is bool,
            "The actual native protection state must be disclosed separately from geometry")
    for key in ("npc_position", "player_position", "boss_position", "boss_eye", "lair_min", "lair_max"):
        value = first.get(key)
        require(type(value) is list and len(value) == 3
                and all(type(component) in (int, float) and math.isfinite(component) for component in value),
                "Missing finite original native geometry: " + key)
    require(all(type(component) is int for key in ("lair_min", "lair_max") for component in first[key])
            and all(low <= high for low, high in zip(first["lair_min"], first["lair_max"])),
            "Original native boss-room bounds must retain their observed block coordinates")
    for key in ("npc_eye_height", "player_eye_height"):
        shared.positive(first, key)
    counts = first.get("candidates")
    require(type(counts) is dict, "Missing bounded candidate rejection counts")
    shared.integer(counts, "npc_positions", 24, 24)
    shared.integer(counts, "candidate_pairs", 0, 0)
    npc_counts = [shared.integer(counts, key, 0, 24) for key in
                  ("npc_outside_room", "npc_outside_reach", "npc_collision", "npc_eye_ray_blocked", "npc_positions_clear")]
    player_counts = [shared.integer(counts, key, 0, 192) for key in ("player_outside_room", "player_collision")]
    require(sum(npc_counts) == 24 and sum(player_counts) == 8 * npc_counts[-1],
            "An empty native search must account for the unchanged 24 by 8 candidate geometry")
    if recoveries:
        shared.integer(row, "first_melee_geometry_recovery_elapsed_ticks", first_tick + 1, row["native_elapsed_ticks"])
    else:
        # Native winning AI can finish an encounter during a wait. Passing the
        # full original death/drop/custody route does not invent a search recovery.
        shared.integer(row, "first_melee_geometry_recovery_elapsed_ticks", -1, -1)



def verify_altar_search(first: dict, row: dict) -> None:
    """Validate the complete failed native-body scan, not a per-altar wait."""
    require = shared.require
    require(first.get("selection_policy") == ALTAR_GEOMETRY_POLICY,
            "Native altar observations must identify the actual body-pick policy")
    native_range = shared.positive(first, "native_player_range")
    reach = shared.positive(first, "original_capped_range")
    require(reach > 0.05 and reach <= 3 and reach == min(native_range, 3),
            "Native altar selection must retain the actual player reach capped at the original three metres")
    live = shared.integer(first, "live_altar_count", 1, first["altar_count"])
    ready = shared.integer(first, "ready_altar_count", 0, live)
    buckets = ("outside_native_reach", "unclear_candidate", "unclear_swept_path", "native_pick_blocked")
    per_keys = {"positions", "ray_pairs", "selectable", *buckets}
    counts = first.get("candidates")
    require(type(counts) is dict and set(counts) == per_keys | {
                "positions_per_altar_max", "unready_altars", "ray_pairs_max"},
            "Missing exact whole-scan native altar candidate accounting")
    shared.integer(counts, "positions_per_altar_max", 49, 49)
    shared.integer(counts, "ray_pairs_max", 392, 392)
    shared.integer(counts, "positions", 49 * ready, 49 * ready)
    shared.integer(counts, "unready_altars", live - ready, live - ready)
    shared.integer(counts, "selectable", 0, 0)
    shared.integer(counts, "ray_pairs", 0, 392)
    require(sum(shared.integer(counts, key, 0, 196) for key in buckets) == counts["positions"]
            and counts["ray_pairs"] == 2 * counts["native_pick_blocked"],
            "Every generated position needs one exclusive rejection, with exactly two original picks for a ray-rejected position")
    scans = first.get("altar_scans")
    require(type(scans) is list and len(scans) == live,
            "The failed search must account for every original live altar once")
    by_index, identities = {}, set()
    totals = {key: 0 for key in per_keys}
    ready_count = 0
    for scan in scans:
        require(type(scan) is dict and set(scan) == {"altar", "altar_index", "ready", "candidates"},
                "Malformed original altar scan")
        index = shared.integer(scan, "altar_index", 0, first["altar_count"] - 1)
        identity = shared.exact_uuid(scan.get("altar"), "scanned original native altar")
        require(index not in by_index and identity not in identities
                and identity not in {row[key] for key in ("instance", "npc_profile", "npc_raid_body", "native_player_participant", "boss")},
                "Original altar scans cannot duplicate an index/body or substitute a participant")
        require(type(scan.get("ready")) is bool, "Native altar readiness must be an actual Boolean")
        local = scan.get("candidates")
        require(type(local) is dict and set(local) == per_keys,
                "Missing exact per-altar native candidate accounting")
        expected = 49 if scan["ready"] else 0
        shared.integer(local, "positions", expected, expected)
        shared.integer(local, "selectable", 0, 0)
        shared.integer(local, "ray_pairs", 0, 98 if scan["ready"] else 0)
        require(sum(shared.integer(local, key, 0, expected) for key in buckets) == expected
                and local["ray_pairs"] == 2 * local["native_pick_blocked"],
                "Per-altar positions must close independently without inventing or borrowing another altar's rays")
        for key in per_keys:
            totals[key] += local[key]
        ready_count += int(scan["ready"])
        by_index[index], identities = scan, identities | {identity}
    require(ready_count == ready and all(totals[key] == counts[key] for key in per_keys),
            "Per-altar observations disagree with the actual complete scan")
    require(first["altar_index"] in by_index and by_index[first["altar_index"]]["altar"] == first["altar"],
            "The retained first original altar must belong to this exact scan")

    def vector(value, size=3):
        require(type(value) is list and len(value) == size
                and all(type(component) in (int, float) and math.isfinite(component) for component in value),
                "Native pick return coordinates must be finite original observations")
        return value

    samples = first.get("first_blocked_native_returns")
    require(type(samples) is list and len(samples) <= 8,
            "Original block/entity return samples exceed two per original altar")
    sample_keys = {"altar_index", "altar", "candidate", "aim_mode", "eye", "end", "range",
                   "block_type", "block_hit", "block_position", "block_face", "block_inside",
                   "native_entity_hit", "selected_original_altar"}
    hit_keys = {"hit_entity", "hit_entity_type", "entity_hit_position", "hit_entity_bounds"}
    observed = {index: [] for index in by_index}
    for sample in samples:
        require(type(sample) is dict and type(sample.get("native_entity_hit")) is bool,
                "Missing actual native entity-pick return state")
        require(set(sample) == sample_keys | (hit_keys if sample["native_entity_hit"] else set()),
                "Native blocker facts cannot add invented hit fields or omit an actual result")
        index = shared.integer(sample, "altar_index", 0, first["altar_count"] - 1)
        require(index in by_index and sample["altar"] == by_index[index]["altar"],
                "Native blocker return belongs to another altar or search")
        require(sample.get("selected_original_altar") is False
                and type(sample.get("aim_mode")) is str
                and sample["aim_mode"] in {"nearest_inset_body_point", "body_center"},
                "A failed complete search cannot contain a successful or invented native pick")
        candidate, eye, end, block_hit = (vector(sample[key]) for key in ("candidate", "eye", "end", "block_hit"))
        require(type(sample["range"]) in (int, float) and sample["range"] == reach,
                "Retained original picks cannot widen the actual capped native range")
        # A candidate eye already inside the selected body's inset bounds can
        # produce a zero normalized prospective aim. That original native return
        # is blocked, never an available approach or an authorization to attack.
        zero_length = eye == end
        require(all(math.isclose(actual, expected, rel_tol=0, abs_tol=1e-6) for actual, expected in
                    zip(eye, [candidate[0], candidate[1] + first["player_eye_height"], candidate[2]]))
                and (zero_length or math.isclose(math.dist(eye, end), reach, rel_tol=0, abs_tol=1e-6)),
                "The returned native pick must retain its original candidate eye and actual capped or coincident endpoint")
        delta = [finish - start for start, finish in zip(eye, end)]
        length_squared = sum(value * value for value in delta)

        def on_original_segment(point):
            if zero_length:
                return point == eye
            fraction = sum((value - start) * direction for value, start, direction in zip(point, eye, delta)) / length_squared
            projected = [start + fraction * direction for start, direction in zip(eye, delta)]
            return -1e-6 <= fraction <= 1 + 1e-6 and math.dist(point, projected) <= 1e-6

        require(type(sample["block_type"]) is str and sample["block_type"] in {"BLOCK", "MISS"}
                and type(sample["block_inside"]) is bool and type(sample["block_face"]) is str
                and sample["block_face"] in {"DOWN", "UP", "NORTH", "SOUTH", "WEST", "EAST"}
                and all(type(value) is int for value in vector(sample["block_position"]))
                and on_original_segment(block_hit),
                "Invalid bounded facts from the original native block-pick return")
        if zero_length:
            require(sample["block_type"] == "MISS",
                    "A coincident original native block ray must retain its actual miss at the eye")
        if sample["block_type"] == "MISS":
            require(math.dist(block_hit, end) <= 1e-6 and sample["block_inside"] is False,
                    "A native block miss must retain its actual unobstructed endpoint")
        if sample["native_entity_hit"]:
            hit_identity = shared.exact_uuid(sample["hit_entity"], "original native pick hit")
            require(type(sample["hit_entity_type"]) is str and 0 < len(sample["hit_entity_type"]) <= 200,
                    "Missing original native pick entity type")
            hit = vector(sample["entity_hit_position"])
            bounds = vector(sample["hit_entity_bounds"], 6)
            require(all(low < high for low, high in zip(bounds[:3], bounds[3:]))
                    and on_original_segment(hit) and math.dist(eye, hit) <= math.dist(eye, block_hit) + 1e-6,
                    "The original entity pick cannot lie beyond its original block cutoff or ray")
            require(hit_identity != sample["altar"]
                    or math.dist(eye, hit) >= min(math.dist(eye, block_hit), reach) - 1e-6,
                    "A selected original altar before the block cannot be forged as an unavailable return")
        observed[index].append(sample)
    for index, scan in by_index.items():
        returned = observed[index]
        expected = min(2, scan["candidates"]["ray_pairs"])
        require(len(returned) == expected,
                "Each scanned altar must retain its actual first two blocked native ray returns")
        if returned:
            require([sample["aim_mode"] for sample in returned] == ["nearest_inset_body_point", "body_center"]
                    and returned[0]["candidate"] == returned[1]["candidate"],
                    "Bounded native returns must preserve the two original aims from the first ray-tested position")


def verify_altar_navigation(row: dict) -> None:
    """Keep ordinary stand-off observations inside the original movement/clock contract."""
    require = shared.require
    moves = shared.integer(row, "npc_altar_stand_off_moves", 0, 500)
    require(moves <= row["npc_altar_geometry_unavailable_observations"],
            "Ordinary stand-off movement requires an actual complete unavailable altar scan")
    largest_player = row.get("maximum_altar_player_stand_off_step")
    largest_finder = row.get("maximum_altar_finder_stand_off_step")
    require(type(largest_player) in (int, float) and math.isfinite(largest_player) and 0 <= largest_player <= 4 + 1e-9
            and type(largest_finder) in (int, float) and math.isfinite(largest_finder) and largest_finder >= 0,
            "Both actual stand-off displacements must be disclosed; only the original player step has the four-metre cap")
    first, last = row.get("first_altar_stand_off"), row.get("last_altar_stand_off")
    require(type(first) is dict and type(last) is dict, "Missing bounded ordinary stand-off observations")
    if moves == 0:
        require(first == last == {} and largest_player == largest_finder == 0,
                "Unobserved stand-off movement cannot be invented")
        return
    require(largest_player > 0 and (moves != 1 or first == last),
            "Ordinary movement observations must retain their actual first/last step")
    wait = row["first_unavailable_altar_geometry"]
    shared.integer(wait, "elapsed_ticks", row["gate_unload_elapsed_ticks"], row["core_pickup_elapsed_ticks"] - 1)
    shared.integer(wait, "combat_elapsed_ticks", 0, 9_999)
    times = []
    for sample, index in ((first, 1), (last, moves)):
        shared.integer(sample, "move", index, index)
        shared.integer(sample, "game_time", 0, 2**63 - 1)
        elapsed = shared.integer(sample, "elapsed_ticks", wait["elapsed_ticks"], row["core_pickup_elapsed_ticks"] - 1)
        combat = shared.integer(sample, "combat_elapsed_ticks", wait["combat_elapsed_ticks"], 9_999)
        require(elapsed - wait["elapsed_ticks"] == combat - wait["combat_elapsed_ticks"]
                and (elapsed - wait["elapsed_ticks"]) % 2 == 0,
                "Stand-off movement must occur on an original even-tick search inside the original combat window")
        for observed, original in (("instance", "instance"), ("player", "native_player_participant"),
                                   ("npc_body", "npc_raid_body"), ("boss", "boss")):
            require(sample.get(observed) == row[original], "Stand-off movement substituted an original participant")
        for key in ("player_before", "player_after", "finder_before", "finder_after", "boss_position"):
            value = sample.get(key)
            require(type(value) is list and len(value) == 3
                    and all(type(part) in (int, float) and math.isfinite(part) for part in value),
                    "Missing actual stand-off positions")
        for actor, maximum in (("player", largest_player), ("finder", largest_finder)):
            actual = sample.get(actor + "_displacement")
            require(type(actual) in (int, float) and math.isfinite(actual) and 0 <= actual <= maximum
                    and math.isclose(actual, math.dist(sample[actor + "_before"], sample[actor + "_after"]),
                                     rel_tol=0, abs_tol=1e-8),
                    "Stand-off displacement disagrees with the original before/after body positions")
        require(sample["player_displacement"] > 0 and sample.get("player_step_cap") == 4
                and sample.get("finder_step_claimed_to_obey_player_cap") is False
                and sample.get("native_window_open") is False and sample.get("boss_alive") is True,
                "Stand-off navigation must preserve the original closed live encounter and explicit movement limits")
        shared.integer(sample, "ticket_count", 1, 16)
        before = sample.get("altar_distance_score_before")
        after = sample.get("altar_distance_score_after")
        require(type(before) in (int, float) and math.isfinite(before) and before >= 0
                and type(after) in (int, float) and math.isfinite(after) and after > before,
                "A stand-off observation must be an actual move away from the original altar bodies")
        times.append((sample["game_time"], elapsed))
    require(times[1][0] - times[0][0] == times[1][1] - times[0][1]
            and times[1][1] - times[0][1] >= 20 * (moves - 1),
            "Ordinary stand-off steps cannot exceed the original twenty-tick cadence")

def verify_altar_geometry(row: dict) -> None:
    require = shared.require
    require(row.get("npc_altar_geometry_policy") == ALTAR_GEOMETRY_POLICY,
            "Native altar geometry must use original body selection and bounded ordinary navigation")
    shared.integer(row, "native_combat_tick_limit", 10_000, 10_000)
    shared.integer(row, "native_npc_attack_limit", 400, 400)
    observations = shared.integer(row, "npc_altar_geometry_unavailable_observations", 0, 5_000)
    recoveries = shared.integer(row, "npc_altar_geometry_recoveries", 0, observations)
    first = row.get("first_unavailable_altar_geometry")
    require(type(first) is dict, "Missing first unavailable native altar geometry observation")
    verify_altar_navigation(row)
    if observations == 0:
        require(first == {} and recoveries == 0, "Unobserved native altar waits must not be invented")
        shared.integer(row, "first_altar_geometry_recovery_elapsed_ticks", -1, -1)
        return
    last_tick = min(row["native_elapsed_ticks"], row["core_pickup_elapsed_ticks"] - 1)
    first_tick = shared.integer(first, "elapsed_ticks", row["gate_unload_elapsed_ticks"], last_tick)
    combat_tick = shared.integer(first, "combat_elapsed_ticks", 0, min(9_999, first_tick))
    # The original fight searches at most once on each even native tick. A
    # recovery requires its own later successful search, in the same budget.
    remaining_searches = min((10_000 - combat_tick + 1) // 2, (last_tick - first_tick + 2) // 2)
    require(observations + recoveries <= remaining_searches,
            "Native altar search counts exceed their actual remaining combat/runtime window")
    for observed, original in (("instance", "instance"), ("npc_body", "npc_raid_body"),
                               ("player", "native_player_participant"), ("boss", "boss")):
        require(first.get(observed) == row[original],
                "Native altar waits must retain the exact original instance and participant: " + observed)
    altar = shared.exact_uuid(first.get("altar"), "first unavailable native altar")
    require(altar not in {row[key] for key in ("instance", "npc_profile", "npc_raid_body", "native_player_participant", "boss")},
            "The original native altar cannot be substituted with another participant")
    # The pinned native altar owner attempts exactly four authored offsets.
    altar_count = shared.integer(first, "altar_count", 1, 4)
    shared.integer(first, "altar_index", 0, altar_count - 1)
    require(first.get("original_altar") is True and first.get("altar_loaded") is True
            and first.get("altar_removed") is False,
            "The observed altar must be the original live body returned by the native altar owner")
    require(first.get("boss_alive") is True and first.get("boss_no_ai") is False
            and first.get("npc_body_loaded") is True,
            "An altar wait cannot replace or immobilize the original native encounter")
    require(first.get("altar_open") is False,
            "An altar approach wait must disclose the actual closed native window")
    shared.integer(first, "native_window_ticks_left", 0, 0)
    for key in ("npc_position", "player_position", "boss_position", "altar_position",
                "npc_eye", "player_eye", "boss_eye", "altar_eye", "lair_min", "lair_max"):
        value = first.get(key)
        require(type(value) is list and len(value) == 3
                and all(type(component) in (int, float) and math.isfinite(component) for component in value),
                "Missing finite original native altar geometry: " + key)
    require(all(type(component) is int for key in ("lair_min", "lair_max") for component in first[key])
            and all(low <= high for low, high in zip(first["lair_min"], first["lair_max"])),
            "The original native altar room must retain its observed block coordinates")
    for key in ("npc_bounds", "player_bounds", "boss_bounds", "altar_bounds"):
        value = first.get(key)
        require(type(value) is list and len(value) == 6
                and all(type(component) in (int, float) and math.isfinite(component) for component in value)
                and all(low < high for low, high in zip(value[:3], value[3:])),
                "Missing finite nonempty original native body bounds: " + key)
    require(type(first.get("player_pose")) is str and re.fullmatch(r"[A-Z_]{1,32}", first["player_pose"]) is not None,
            "The original player pose must be recorded separately from candidate geometry")
    for key in ("npc_eye_height", "player_eye_height"):
        shared.positive(first, key)
    verify_altar_search(first, row)
    if recoveries:
        recovery_tick = shared.integer(row, "first_altar_geometry_recovery_elapsed_ticks", first_tick + 2, last_tick)
        require((recovery_tick - first_tick) % 2 == 0 and combat_tick + recovery_tick - first_tick < 10_000,
                "Native altar recovery must be a later ordinary search inside the unchanged combat budget")
    else:
        # A native window/phase can progress while geometry is unavailable. The
        # complete death/drop/custody route does not invent a search recovery or
        # claim that one altar object persisted across native phase transitions.
        shared.integer(row, "first_altar_geometry_recovery_elapsed_ticks", -1, -1)


def verify_evidence(row: dict) -> dict:
    require = shared.require
    require(type(row) is dict and type(row.get("schema")) is int and row["schema"] == 1
            and row.get("test") == TEST and row.get("world_directory") == WORLD
            and row.get("scope") == "native_npc_first_aegis_acquisition" and row.get("status") == "pass",
            "Wrong native NPC acquisition evidence identity")
    for flag in FLAGS:
        require(row.get(flag) is True, "Missing actual NPC acquisition observation: " + flag)
    require(row.get("npc_system_or_god_access_granted") is False,
            "The native helper must not receive invented System or God entry privileges")
    require(row.get("seven_elapsed_gameplay_days") is False
            and row.get("cycle_control") == "HunterSocietySavedData.nextSimulationCycle + existing CommerceService.advance",
            "The fixture must disclose its controlled native simulation clock and actual work processing")
    shared.integer(row, "native_resale_cycle_threshold", 7, 7)
    require(row.get("helper_survival_control") == "exact_native_body_incoming_damage_cancellation",
            "The native NPC fixture must disclose its exact helper survival control")
    shared.integer(row, "helper_survival_interventions", 1, 1_000_000)
    damage_types = row.get("helper_survival_damage_types")
    require(type(damage_types) is list and 1 <= len(damage_types) <= 64
            and all(type(value) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", value) for value in damage_types)
            and len(set(damage_types)) == len(damage_types), "Missing actual controlled helper damage observations")
    current_chunks = shared.integer(row, "fixture_loaded_chunks", 1, 16)
    shared.integer(row, "peak_fixture_loaded_chunks", current_chunks, 16)
    shared.integer(row, "original_helper_entry_chunks", 1, 4)
    shared.integer(row, "navigation_tickets_released", 0, 16_000)
    shared.integer(row, "controlled_navigation_steps", 1, 16_000)
    require(shared.positive(row, "maximum_player_navigation_step") <= 4,
            "Controlled navigation must preserve the original native party through bounded per-tick movement")
    unloaded = shared.integer(row, "gate_unload_elapsed_ticks", 1, 16_000)
    shared.integer(row, "core_pickup_elapsed_ticks", unloaded + 1, 16_000)
    before = shared.integer(row, "native_cycle_before", 0, 2**63 - 1)
    after = shared.integer(row, "native_cycle_after", before + 7, 2**63 - 1)
    injured = row.get("native_return_injured")
    require(type(injured) is bool and row.get("native_return_recovery_owner") == "IndependentHunterPopulation.advanceDay",
            "Conditional return recovery must use the actual independent native population owner")
    injury_days = shared.integer(row, "native_return_injury_days", 0, 7)
    recovery_cycles = shared.integer(row, "native_return_recovery_cycles", 0, 7)
    require(recovery_cycles == (max(1, injury_days) if injured else 0) and (injured or injury_days == 0),
            "Only the actually injured native return may receive its bounded original recovery cycles")
    recovery_before = shared.integer(row, "native_recovery_cycle_before", before, after)
    shared.integer(row, "native_recovery_cycle_after", recovery_before + recovery_cycles, recovery_before + recovery_cycles)
    shared.integer(row, "native_frame_listing_cycle", recovery_before + recovery_cycles, after)
    shared.integer(row, "native_checkpoint_file_limit", CHECKPOINT_FILE_LIMIT, CHECKPOINT_FILE_LIMIT)
    shared.integer(row, "native_checkpoint_nbt_budget", CHECKPOINT_NBT_BUDGET, CHECKPOINT_NBT_BUDGET)
    checkpoint_reads = row.get("native_checkpoint_reads")
    require(type(checkpoint_reads) is dict and set(checkpoint_reads) == set(CHECKPOINTS),
            "Both complete native Society checkpoint read observations are required")
    for name in CHECKPOINTS:
        observed = checkpoint_reads[name]
        require(type(observed) is dict, "Missing native checkpoint reader observation: " + name)
        shared.integer(observed, "compressed_bytes", 1, CHECKPOINT_FILE_LIMIT)
        shared.integer(observed, "nbt_accounted_bytes", 1, CHECKPOINT_NBT_BUDGET)
        shared.integer(observed, "native_hunter_profiles", 8, 1_000_000)
    require(row.get("npc_rank") == "S", "The controlled native helper must retain its human S licence")
    for key in ("actual_death_events", "actual_drop_events", "native_npc_refusals"):
        shared.integer(row, key, 1, 1)
    for key in ("npc_power", "actual_player_altar_strikes", "native_npc_attacks", "native_npc_damage_hits",
                "actual_funded_frame_price", "final_revision", "native_elapsed_ticks"):
        shared.integer(row, key, 1, 2**63 - 1)
    require(row["native_npc_attacks"] <= 400 and row["native_elapsed_ticks"] <= 16_000,
            "Native NPC journey exceeds its finite combat/runtime bounds")
    require(row["actual_funded_frame_price"] >= 20 and row["final_revision"] >= 4,
            "Native paid precursor and use/list/settle/claim transitions are incomplete")
    require(shared.positive(row, "boss_initial_health") > 20, "The original boss must begin at genuine native health")
    shared.positive(row, "native_npc_damage")
    identities = ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body", "native_returning_presence",
                  "instance", "boss", "original_source_gate", "original_core_drop", "original_frame_lot", "actual_replacement_original", "unique_identity")
    values = [shared.exact_uuid(row.get(key), key) for key in identities]
    require(len(set(values)) == len(values), "Distinct native actors, originals and world identity were conflated")
    verify_melee_geometry(row)
    verify_altar_geometry(row)
    verify_altar_defense(row.get("native_altar_defense"), instance=row["instance"],
                        world=row["fresh_world_run"], boss=row["boss"], encounter=row.get("encounter"))
    require(row.get("discovery_finder") == row["npc_profile"]
            and row.get("final_owner") == row["native_player_participant"],
            "The original NPC discoverer and final funded owner lineage do not agree")
    for key in ("encounter", "marker"):
        require(type(row.get(key)) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", row[key]) is not None,
                "Missing exact native encounter provenance: " + key)
    for key in ("inventory_sha256", "unique_ledger_sha256", "funded_escrow_sha256", "restored_escrow_sha256", "npc_ledger_checkpoint_sha256"):
        require(type(row.get(key)) is str and re.fullmatch(r"[0-9a-f]{64}", row[key]) is not None,
                "Missing actual native original file hash: " + key)
    return row


def verify_run(directory: Path, source_root: Path | None = None, *, require_combat: bool = False,
               expected_source: str | None = None) -> tuple[dict, dict[str, Path]]:
    require = shared.require
    require(directory.name == WORLD and directory.is_dir() and not directory.is_symlink(),
            "Use the dedicated fresh native NPC acquisition world")
    raw = shared.bounded_bytes(directory / "gametest-results.xml")
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected native XML declaration")
    document = ET.fromstring(raw)
    cases = list(document.iter("testcase"))
    require(len(cases) == 1 and cases[0].get("name") == TEST and cases[0].get("classname") == "huntersgates:empty",
            "Exactly one native NPC acquisition case must run")
    require(cases[0].get("status", "run") in {"run", "pass", "passed"}
            and not any(list(document.iter(tag)) for tag in ("failure", "error", "skipped")),
            "Native NPC acquisition did not pass")
    for suite in document.iter("testsuite"):
        require(all(suite.get(key, "0") == "0" for key in ("errors", "failures", "skipped", "disabled")),
                "Native NPC acquisition suite contains a rejected case")
    evidence_raw = shared.bounded_bytes(directory / "npc-aegis-acquisition-evidence.json")
    row = verify_evidence(json.loads(evidence_raw))
    if expected_source is not None:
        require(row["native_altar_defense"]["source_commit"] == expected_source,
                "Stationary altar defense belongs to another source commit")
    pickup_path = directory / "npc-core-collection-observation.json"
    combat_pickup = verify_core_pickup(json.loads(shared.bounded_bytes(pickup_path, 65_536)), row,
                                     require_combat=require_combat, source_commit=expected_source)
    marker = shared.bounded_bytes(directory / "fresh-world.marker", 128).decode().strip()
    require(marker == row["fresh_world_run"], "NPC evidence belongs to another fresh world")
    manifest_path = directory / "npc-aegis-acquisition-source.json"
    source = shared.verify_source_manifest(manifest_path, marker, source_root, additional_sources=("addon/gradle.properties",))
    manifest = json.loads(shared.bounded_bytes(manifest_path, 8 * 1024 * 1024))
    prefix = "addon/src/main/java/com/huntersandgates/"
    required_sources = {
        prefix + "equipment/UniqueAegisService.java", prefix + "society/commerce/NpcAegisEscrow.java",
        prefix + "society/commerce/CommerceService.java",
        prefix + "equipment/NativeAegisDiscovery.java", prefix + "society/mixin/AegisNativePartyWitnessMixin.java",
        "addon/src/main/resources/huntersgates.society.mixins.json",
        "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java",
        "addon/src/gameTest/java/com/huntersandgates/test/NpcCorePickupCheck.java",
        "addon/src/gameTest/java/com/huntersandgates/test/NpcCoreCollectionObservation.java",
        "addon/src/gameTest/java/com/huntersandgates/test/mixin/NpcCoreEscrowObservationMixin.java",
    }
    require(required_sources.issubset(manifest["source_files"]), "NPC production/acceptance source hashes are absent")
    test_class = ("addon/build/classes/java/gameTest-" + source["runtime_profile"]
                  + "/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.class")
    require({test_class,
             "addon/build/classes/java/main/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.class"}
            .issubset(manifest["compiled_files"]), "Actual compiled NPC acceptance/admission classes are absent")
    files = {
        "native.xml": directory / "gametest-results.xml",
        "evidence.json": directory / "npc-aegis-acquisition-evidence.json",
        "fresh-world.marker": directory / "fresh-world.marker",
        "source-manifest.json": manifest_path,
        "native-data/npc-aegis-acquired-inventory.nbt": directory / "npc-aegis-acquired-inventory.nbt",
        "native-data/huntersgates_unique_aegis.dat": directory / "world/data/huntersgates_unique_aegis.dat",
        "native-data/npc-aegis-funded-escrow.nbt": directory / "npc-aegis-funded-escrow.nbt",
        "native-data/npc-aegis-restored-escrow.nbt": directory / "npc-aegis-restored-escrow.nbt",
        "native-data/npc-aegis-restored-ledger.dat": directory / "npc-aegis-restored-ledger.dat",
        "npc-core-collection-observation.json": pickup_path,
    }
    hashes, sizes = {}, {}
    for name, path in files.items():
        raw = shared.bounded_bytes(path, CHECKPOINT_FILE_LIMIT) if path.name in CHECKPOINTS else shared.bounded_bytes(path)
        hashes[name], sizes[name] = hashlib.sha256(raw).hexdigest(), len(raw)
    require(hashes["native-data/npc-aegis-acquired-inventory.nbt"] == row["inventory_sha256"]
            and hashes["native-data/huntersgates_unique_aegis.dat"] == row["unique_ledger_sha256"],
            "Retained original native inventory/ledger bytes changed after the actual observation")
    for name, key in (("npc-aegis-funded-escrow.nbt", "funded_escrow_sha256"),
                      ("npc-aegis-restored-escrow.nbt", "restored_escrow_sha256"),
                      ("npc-aegis-restored-ledger.dat", "npc_ledger_checkpoint_sha256")):
        require(hashes["native-data/" + name] == row[key], "Retained original NPC checkpoint bytes changed: " + name)
    for name in CHECKPOINTS:
        require(sizes["native-data/" + name] == row["native_checkpoint_reads"][name]["compressed_bytes"],
                "Native checkpoint input size disagrees with the actual original file: " + name)
    return {"schema": 1, "scope": "native_npc_first_aegis_acquisition", "status": "pass", "test": TEST,
            "expected": 1, "passed": 1, "fresh_world_run": marker, "npc_first_owner": True,
            "original_use_and_resale": True, "combat_core_pickup": combat_pickup, "artifact_sha256": hashes, **source}, files


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run-dir", type=Path, default=ROOT / "addon/build" / WORLD)
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--require-combat", action="store_true",
                        help="Additionally require an actual live-target core pickup in this native run")
    args = parser.parse_args()
    commit = shared.assert_clean_source(ROOT, args.source)
    result, files = verify_run(args.run_dir, ROOT, require_combat=args.require_combat, expected_source=commit)
    result.update(source_commit=commit, committed_source_clean=True)
    for name, path in files.items():
        destination = args.output / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, destination)
    (args.output / "result.json").write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
