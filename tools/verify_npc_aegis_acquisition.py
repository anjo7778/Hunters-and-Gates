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

ROOT = Path(__file__).resolve().parents[1]
TEST = "huntersgates:npc_aegis_native_acquisition"
WORLD = "gametest-npc-aegis-acquisition"
CHECKPOINT_FILE_LIMIT = 8 * 1024 * 1024
CHECKPOINT_NBT_BUDGET = 64 * 1024 * 1024
CHECKPOINTS = ("npc-aegis-funded-escrow.nbt", "npc-aegis-restored-escrow.nbt")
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


def verify_altar_geometry(row: dict) -> None:
    require = shared.require
    require(row.get("npc_altar_geometry_policy") == "recheck_native_geometry_within_original_combat_budget",
            "Unavailable native altar geometry must use ordinary rechecks inside the original combat budget")
    shared.integer(row, "native_combat_tick_limit", 10_000, 10_000)
    shared.integer(row, "native_npc_attack_limit", 400, 400)
    observations = shared.integer(row, "npc_altar_geometry_unavailable_observations", 0, 5_000)
    recoveries = shared.integer(row, "npc_altar_geometry_recoveries", 0, observations)
    first = row.get("first_unavailable_altar_geometry")
    require(type(first) is dict, "Missing first unavailable native altar geometry observation")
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
    counts = first.get("candidates")
    buckets = ("outside_room", "outside_eye_reach", "player_collision", "eye_ray_blocked", "clear")
    require(type(counts) is dict and set(counts) == {"positions", *buckets},
            "Missing exact mutually exclusive native altar candidate rejection counts")
    shared.integer(counts, "positions", 27, 27)
    require(sum(shared.integer(counts, key, 0, 27) for key in buckets) == 27,
            "An empty native altar search must account for all unchanged 27 positions")
    shared.integer(counts, "clear", 0, 0)
    if recoveries:
        recovery_tick = shared.integer(row, "first_altar_geometry_recovery_elapsed_ticks", first_tick + 2, last_tick)
        require((recovery_tick - first_tick) % 2 == 0 and combat_tick + recovery_tick - first_tick < 10_000,
                "Native altar recovery must be a later ordinary search inside the unchanged combat budget")
    else:
        # A native window/phase can progress while geometry is unavailable. The
        # complete death/drop/custody route does not invent a search recovery or
        # claim that one altar object persisted across native phase transitions.
        shared.integer(row, "first_altar_geometry_recovery_elapsed_ticks", -1, -1)


def verify_helper_ai_restoration(row: dict) -> None:
    require = shared.require
    observed = row.get("nonwinning_helper_ai")
    require(type(observed) is dict and observed.get("pause_scope") == "original_boss_combat"
            and observed.get("restoration_policy") == "captured_original_state_after_attributed_death_and_authority_controls",
            "Helper boss isolation and later captured-state restoration must have explicit separate scopes")
    captured = shared.integer(observed, "captured_elapsed_ticks", 0, row["gate_unload_elapsed_ticks"])
    death = shared.integer(observed, "verified_death_elapsed_ticks", max(captured + 1, row["gate_unload_elapsed_ticks"] + 1),
                           row["core_pickup_elapsed_ticks"] - 1)
    shared.integer(observed, "restored_elapsed_ticks", death + 1, min(death + 3_999, row["core_pickup_elapsed_ticks"]))
    party = shared.exact_uuid(observed.get("original_party"), "original helper party")
    require(party not in {row["instance"], row["native_player_participant"], row["original_source_gate"]},
            "The unchanged original helper party must not substitute a player, gate or dungeon identity")
    retired = shared.exact_uuid(observed.get("retired_control_body"), "retired original helper")
    records = observed.get("records")
    require(type(records) is list and len(records) == 7,
            "All seven original nonwinning bodies need their captured and final AI observations")
    bodies, profiles = set(), set()
    other_identities = {row[key] for key in ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body",
        "native_returning_presence", "instance", "boss", "original_source_gate", "original_core_drop", "original_frame_lot",
        "actual_replacement_original", "unique_identity")}
    restored = 0
    for item in records:
        require(type(item) is dict, "Invalid original helper AI observation")
        body = shared.exact_uuid(item.get("body"), "original helper body")
        profile = shared.exact_uuid(item.get("profile"), "original helper profile")
        require(body not in bodies and profile not in profiles and body not in other_identities
                and profile not in other_identities, "Restoration must exclude the finder, other original actors and duplicate identities")
        bodies.add(body)
        profiles.add(profile)
        for key in ("profile_created_by_fixture", "prior_no_ai", "before_restore_no_ai", "after_restore_no_ai", "alive", "same_loaded_original",
                    "canonical_profile", "original_party", "unique_original_roster_row"):
            require(type(item.get(key)) is bool, "Missing actual original helper predicate: " + key)
        expected = ("retired_original" if not item["alive"] else
                    "original_unavailable" if not item["same_loaded_original"] else
                    "canonical_identity_changed" if not all(item[key] for key in
                        ("canonical_profile", "original_party", "unique_original_roster_row")) else
                    "restored_original_state")
        require(item.get("result") == expected, "Original helper restoration must follow its observed identity/lifetime guards")
        require(not item["alive"] or item["before_restore_no_ai"],
                "Surviving original helpers must retain boss isolation until its declared restoration boundary")
        if expected == "restored_original_state":
            restored += 1
            require(item["after_restore_no_ai"] == item["prior_no_ai"],
                    "Restoration must preserve the exact captured AI value, including an originally disabled helper")
        else:
            require(item["after_restore_no_ai"] == item["before_restore_no_ai"],
                    "Removed, unloaded or identity-changed originals must receive no AI write")
        require(body != retired or expected == "retired_original",
                "The original lifetime-control body must remain retired, without restoration or replacement")
    require(retired in bodies and bodies.isdisjoint(profiles) and party not in bodies | profiles and restored > 0,
            "The seven-body observation must retain the discarded original and witness an actual surviving-state restoration")


def verify_core_observer_retreat(row: dict) -> None:
    """Check every observer-only move without treating an unneeded move as evidence."""
    require = shared.require
    observed = row.get("core_observer_retreat")
    fields = {"policy", "columns", "floor_levels", "candidate_limit", "original_npc_pickup_slots", "custody_tick_limit",
              "horizontal_margin", "searches", "unavailable", "deferred", "max_candidates_checked", "observer_only_steps",
              "lair_min", "lair_max", "moves"}
    require(type(observed) is dict and set(observed) == fields,
            "Missing complete bounded original-core observer retreat receipt")
    require(observed["policy"] == "independent_supported_observer_retreat_from_original_core_column",
            "The observer must retreat independently of the unchanged NPC pickup search")
    for key, value in (("columns", 8), ("floor_levels", 14), ("candidate_limit", 112),
                       ("original_npc_pickup_slots", 39), ("custody_tick_limit", 4000)):
        shared.integer(observed, key, value, value)
    require(type(observed["horizontal_margin"]) in (int, float) and observed["horizontal_margin"] == .5,
            "The observer must retain the declared half-block horizontal pickup margin")

    def numbers(parent: dict, key: str, length: int) -> list:
        value = parent.get(key)
        require(type(value) is list and len(value) == length
                and all(type(part) in (int, float) and math.isfinite(part) for part in value),
                "Missing finite original observer geometry: " + key)
        return value

    def bounds(parent: dict, key: str) -> list:
        value = numbers(parent, key, 6)
        require(all(low < high for low, high in zip(value[:3], value[3:])),
                "Original observer geometry has an empty or reversed body box: " + key)
        return value

    def close(a: list, b: list) -> bool:
        # Native bounding boxes use floating-point translation; this tolerance
        # covers representation rounding, not a larger navigation/pickup limit.
        return all(math.isclose(x, y, rel_tol=0, abs_tol=1.0e-7) for x, y in zip(a, b))

    def body_at(position: list, box: list) -> bool:
        return close(position, [(box[0] + box[3]) / 2, box[1], (box[2] + box[5]) / 2])

    def state(value: object, npc: bool, elapsed: int) -> None:
        keys = {"position", "velocity", "bounds"} | (
            {"target", "target_alive", "no_ai", "health", "path_node_count", "path_next_node", "path_target"} if npc else
            {"age", "ticks", "pickup_delay", "count", "stack_matches_original"})
        require(type(value) is dict and set(value) == keys, "Missing exact unchanged native NPC/item state")
        position = numbers(value, "position", 3)
        numbers(value, "velocity", 3)
        require(body_at(position, bounds(value, "bounds")), "Native NPC/item position and body bounds disagree")
        if npc:
            for key in ("target_alive", "no_ai"):
                require(type(value[key]) is bool, "Missing actual native NPC state: " + key)
            if value["target"] == "none":
                require(not value["target_alive"], "An absent native target cannot be alive")
            else:
                shared.exact_uuid(value["target"], "unchanged original NPC target")
            shared.positive(value, "health")
            count = shared.integer(value, "path_node_count", -1, 2**31 - 1)
            # Native Path.isDone permits an index beyond the current node count,
            # including after truncation. Observe it unchanged without repairing it.
            shared.integer(value, "path_next_node", -1 if count == -1 else 0, -1 if count == -1 else 2**31 - 1)
            if count == -1:
                require(value["path_target"] == [], "An absent original path cannot invent a target")
            else:
                target = numbers(value, "path_target", 3)
                require(all(type(part) is int and -(2**31) <= part < 2**31 for part in target),
                        "The unchanged native path target must retain its actual block coordinates")
        else:
            for key in ("age", "ticks"):
                shared.integer(value, key, 0, elapsed)
            shared.integer(value, "pickup_delay", 0, 32767)
            shared.integer(value, "count", 1, 1)
            require(value["stack_matches_original"] is True, "Observer movement must preserve the exact original core stack")

    low, high = numbers(observed, "lair_min", 3), numbers(observed, "lair_max", 3)
    require(all(type(part) is int and -(2**31) <= part < 2**31 for part in low + high)
            and all(a <= b for a, b in zip(low, high)), "Missing original native observer room block bounds")
    for key in ("first_unavailable_melee_geometry", "first_unavailable_altar_geometry"):
        if row[key]:
            require(low == row[key]["lair_min"] and high == row[key]["lair_max"],
                    "Observer retreat must preserve the same original lair bounds observed during native combat")
    death = row["nonwinning_helper_ai"]["verified_death_elapsed_ticks"]
    restored = row["nonwinning_helper_ai"]["restored_elapsed_ticks"]
    pickup = shared.integer(row, "core_pickup_elapsed_ticks", death + 1, min(death + 3999, row["native_elapsed_ticks"]))
    last_tick = pickup - 1
    searches = shared.integer(observed, "searches", 0, max(0, last_tick - restored + 1))
    unavailable = shared.integer(observed, "unavailable", 0, searches)
    deferred = shared.integer(observed, "deferred", 0, searches)
    moves = observed["moves"]
    require(type(moves) is list and len(moves) <= searches, "Every actual observer move needs its complete bounded record")
    shared.integer(observed, "observer_only_steps", len(moves), len(moves))
    require(searches == unavailable + deferred + len(moves),
            "Every observer search must be accounted for exactly once as unavailable, deferred or moved")
    expected_checked = 112 if searches else 0
    shared.integer(observed, "max_candidates_checked", expected_checked, expected_checked)

    move_fields = {"elapsed_ticks", "custody_elapsed_ticks", "search_ordinal", "navigation_step", "player", "npc_body",
                   "core", "instance", "player_before", "player_after", "player_box_before", "player_box_after", "core_box",
                   "column", "floor_depth", "candidates_checked", "npc_before", "npc_after", "core_before", "core_after",
                   "same_loaded_originals", "npc_path_reference_unchanged", "core_metadata_unchanged", "supported",
                   "collision_free", "loaded_footprint", "column_clear", "separate_from_npc"}
    columns = ((3, 0), (-3, 0), (0, 3), (0, -3), (3, 3), (-3, 3), (3, -3), (-3, -3))
    previous_tick, previous_search, previous_navigation = restored - 1, 0, 0
    for move in moves:
        require(type(move) is dict and set(move) == move_fields, "Missing complete original observer move record")
        tick = shared.integer(move, "elapsed_ticks", previous_tick + 1, last_tick)
        custody = shared.integer(move, "custody_elapsed_ticks", 1, 3999)
        ordinal = shared.integer(move, "search_ordinal", previous_search + 1, searches)
        navigation = shared.integer(move, "navigation_step", previous_navigation + 1, row["controlled_navigation_steps"])
        require(tick == death + custody and ordinal - previous_search <= tick - previous_tick
                and searches - ordinal <= last_tick - tick,
                "Observer movement must use distinct original custody ticks and honest per-tick search ordinals")
        previous_tick, previous_search, previous_navigation = tick, ordinal, navigation
        for key, original in (("player", "native_player_participant"), ("npc_body", "npc_raid_body"),
                              ("core", "original_core_drop"), ("instance", "instance")):
            require(move[key] == row[original], "Observer retreat substituted an original native identity: " + key)
        for key in ("same_loaded_originals", "npc_path_reference_unchanged", "core_metadata_unchanged", "supported",
                    "collision_free", "loaded_footprint", "column_clear", "separate_from_npc"):
            require(move[key] is True, "Missing actual observer-only movement precondition/postcondition: " + key)
        column = shared.integer(move, "column", 0, 7)
        depth = shared.integer(move, "floor_depth", 0, 13)
        shared.integer(move, "candidates_checked", 112, 112)
        for key in ("npc_before", "npc_after", "core_before", "core_after"):
            state(move[key], key.startswith("npc_"), tick)
        require(move["npc_before"] == move["npc_after"] and move["core_before"] == move["core_after"],
                "Observer movement changed the original NPC, target/path observations or original item physics/delay")
        before, after = numbers(move, "player_before", 3), numbers(move, "player_after", 3)
        before_box, after_box = bounds(move, "player_box_before"), bounds(move, "player_box_after")
        core_box = bounds(move, "core_box")
        require(core_box == move["core_before"]["bounds"], "The pickup-column calculation must use the exact original item box")
        delta = [end - start for start, end in zip(before, after)]
        distance_squared = sum(part * part for part in delta)
        require(distance_squared <= 16 and .001 <= math.sqrt(distance_squared) <= row["maximum_player_navigation_step"] + 1.0e-7,
                "An actual observer move must stay within the original four-block step and reported maximum")
        require(body_at(before, before_box) and body_at(after, after_box)
                and close(after_box, [part + delta[index % 3] for index, part in enumerate(before_box)]),
                "Observer body bounds must translate with the actual player without reshaping it")
        core_position = move["core_before"]["position"]
        offset = columns[column]
        require(after == [core_position[0] + offset[0], math.floor(core_position[1]) - depth, core_position[2] + offset[1]]
                and all(a <= math.floor(part) <= b for part, a, b in zip(after, low, high)),
                "The destination must be one of the fixed 8 by 14 observer positions inside the original lair")
        require(all((math.floor(after_box[axis + 3]) >> 4) - (math.floor(after_box[axis]) >> 4) <= 1 for axis in (0, 2)),
                "The observer destination exceeds the unchanged loaded-footprint bound")
        # Recompute the ordinary player's horizontal +/-1 pickup query and the
        # original item's extra .5 margin; vertical separation is insufficient.
        require(any(after_box[axis + 3] + 1 <= core_box[axis] - .5
                    or after_box[axis] - 1 >= core_box[axis + 3] + .5 for axis in (0, 2)),
                "The observer remains in the falling original core's horizontal vanilla pickup column")
        npc_box = move["npc_after"]["bounds"]
        require(any(after_box[axis + 3] <= npc_box[axis] or after_box[axis] >= npc_box[axis + 3] for axis in range(3)),
                "The observer destination overlaps the unchanged original NPC body")


def verify_core_player_assistance(row: dict) -> None:
    """Verify disclosed stationary native inputs, separately from NPC boss attribution."""
    require = shared.require
    observed = row.get("core_player_assistance")
    fields = {"policy", "attack_limit", "minimum_interval_ticks", "custody_tick_limit", "attempts",
              "attack_events", "canceled_inputs", "damage_events", "attributed_damage", "target_deaths", "records", "committed_origin"}
    require(type(observed) is dict and set(observed) == fields,
            "Missing complete stationary original-player custody assistance receipt")
    require(observed["policy"] == "stationary_original_player_melee_current_committed_nonboss",
            "Post-boss player assistance must disclose stationary native inputs against the current witnessed committed nonboss")
    for key, value in (("attack_limit", 200), ("minimum_interval_ticks", 20), ("custody_tick_limit", 4000)):
        shared.integer(observed, key, value, value)
    attempts = shared.integer(observed, "attempts", 0, 200)
    records = observed["records"]
    require(type(records) is list and len(records) == attempts,
            "Every attempted native Player.attack needs its complete input record, including canceled and zero-damage inputs")

    def number(parent: dict, key: str, minimum: float = 0) -> float:
        value = parent.get(key)
        require(type(value) in (int, float) and math.isfinite(value) and value >= minimum,
                "Invalid finite native player-assistance observation: " + key)
        return value

    def numbers(parent: dict, key: str, length: int) -> list:
        value = parent.get(key)
        require(type(value) is list and len(value) == length
                and all(type(part) in (int, float) and math.isfinite(part) for part in value),
                "Missing finite native player-assistance geometry: " + key)
        return value

    def bounds(parent: dict, key: str) -> list:
        value = numbers(parent, key, 6)
        require(all(low < high for low, high in zip(value[:3], value[3:])),
                "Native player-assistance body bounds are empty or reversed: " + key)
        return value

    def close(a: list, b: list) -> bool:
        return all(math.isclose(x, y, rel_tol=0, abs_tol=1.0e-7) for x, y in zip(a, b))

    def body(value: dict) -> tuple[list, list]:
        position, box = numbers(value, "position", 3), bounds(value, "bounds")
        numbers(value, "velocity", 3)
        require(close(position, [(box[0] + box[3]) / 2, box[1], (box[2] + box[5]) / 2]),
                "Native player-assistance position and actual body bounds disagree")
        return position, box

    stats_fields = {"level", "strength", "vitality", "intelligence", "speed", "perception"}

    def primary(value: object) -> None:
        require(type(value) is dict and set(value) == stats_fields,
                "Missing the six actual original-player primary stat observations")
        for key in stats_fields:
            shared.positive(value, key)

    def player(value: object) -> None:
        keys = {"position", "eye", "bounds", "velocity", "attack_damage", "attack_speed", "entity_range",
                "attack_scale", "attack_delay", "primary_stats"}
        require(type(value) is dict and set(value) == keys, "Missing complete actual player state around the native input")
        position, box = body(value)
        eye = numbers(value, "eye", 3)
        require(close([eye[0], eye[2]], [position[0], position[2]]) and box[1] <= eye[1] <= box[4],
                "Native assistance reach must use the actual player's eye within its body")
        number(value, "attack_damage")
        # The pinned native ENTITY_INTERACTION_RANGE is a [0, 64]
        # RangedAttribute. A zero after-state can be a real callback outcome.
        require(number(value, "entity_range") <= 64, "Native entity interaction range exceeds its actual attribute bound")
        for key in ("attack_speed", "attack_delay"):
            shared.positive(value, key)
        require(number(value, "attack_scale") <= 1, "Native attack strength must retain its actual clamped scale")
        require(math.isclose(value["attack_delay"], 20 / value["attack_speed"], rel_tol=1.0e-6, abs_tol=1.0e-6),
                "Actual native attack delay disagrees with the recorded native attack-speed attribute")
        primary(value["primary_stats"])

    def npc(value: object) -> None:
        keys = {"position", "velocity", "bounds", "target", "target_alive", "no_ai", "health",
                "path_node_count", "path_next_node", "path_target"}
        require(type(value) is dict and set(value) == keys, "Missing complete original NPC observations around player assistance")
        body(value)
        for key in ("target_alive", "no_ai"):
            require(type(value[key]) is bool, "Missing actual NPC observation around player assistance: " + key)
        if value["target"] == "none":
            require(not value["target_alive"], "An absent original NPC target cannot be alive")
        else:
            shared.exact_uuid(value["target"], "actual original NPC target around player assistance")
        shared.positive(value, "health")
        count = shared.integer(value, "path_node_count", -1, 2**31 - 1)
        shared.integer(value, "path_next_node", -1 if count == -1 else 0, -1 if count == -1 else 2**31 - 1)
        if count == -1:
            require(value["path_target"] == [], "An absent native NPC path cannot invent a target")
        else:
            destination = numbers(value, "path_target", 3)
            require(all(type(part) is int and -(2**31) <= part < 2**31 for part in destination),
                    "Native NPC path targets must retain their observed integer coordinates")

    def core(value: object, tick: int) -> None:
        keys = {"position", "velocity", "bounds", "age", "ticks", "pickup_delay", "count", "stack_matches_original"}
        require(type(value) is dict and set(value) == keys, "Missing exact original-core state around player assistance")
        body(value)
        for key in ("age", "ticks"):
            shared.integer(value, key, 0, tick)
        shared.integer(value, "pickup_delay", 0, 32767)
        shared.integer(value, "count", 1, 1)
        require(value["stack_matches_original"] is True, "Player assistance substituted the original core stack")

    def target_state(value: object, tick: int) -> None:
        keys = {"position", "bounds", "velocity", "health", "max_health", "alive", "removed", "ticks"}
        require(type(value) is dict and set(value) == keys, "Missing complete actual native assistance-target state")
        body(value)
        number(value, "health")
        shared.positive(value, "max_health")
        for key in ("alive", "removed"):
            require(type(value[key]) is bool, "Missing actual assistance-target lifetime observation: " + key)
        require(not value["alive"] or (value["health"] > 0 and not value["removed"]),
                "A removed or zero-health native target cannot remain alive")
        shared.integer(value, "ticks", 0, tick)

    record_fields = {"ordinal", "elapsed_ticks", "custody_elapsed_ticks", "player", "npc_body", "finder", "original_boss",
                     "core", "instance", "target", "target_type", "encounter", "marker", "guards", "original_player_stats",
                     "player_before", "player_after", "npc_before", "npc_after", "core_before", "core_after",
                     "target_before", "target_after", "navigation_steps_before", "navigation_steps_after",
                     "eye_to_target_box_distance_squared", "attack_event", "damage_records", "origin_witness"}
    guard_fields = {"boss_death_and_drops_verified", "helper_ai_restored", "original_live_core_and_party",
                    "committed_nonboss_target", "matching_marker", "exact_current_target", "pending_track", "ability_add",
                    "allied", "inside_original_lair", "supported", "collision_free", "loaded_sight", "line_of_sight",
                    "column_clear", "separate_from_npc", "held_originals_before", "held_originals_after", "original_core_preserved"}
    false_guards = {"pending_track", "ability_add", "allied"}
    death = row["nonwinning_helper_ai"]["verified_death_elapsed_ticks"]
    restored = row["nonwinning_helper_ai"]["restored_elapsed_ticks"]
    last_tick = row["core_pickup_elapsed_ticks"] - 1
    available = max(0, (last_tick - restored) // 20 + 1)
    require(attempts <= available, "Player-assistance inputs exceed the original remaining custody window")
    low, high = row["core_observer_retreat"]["lair_min"], row["core_observer_retreat"]["lair_max"]
    known_ids = {row[key] for key in ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body",
                 "native_returning_presence", "instance", "boss", "original_source_gate", "original_core_drop",
                 "original_frame_lot", "actual_replacement_original", "unique_identity")}
    known_ids.add(row["nonwinning_helper_ai"]["original_party"])
    for helper in row["nonwinning_helper_ai"]["records"]:
        known_ids.update((helper["body"], helper["profile"]))
    origin = observed["committed_origin"]
    origin_fields = {"policy", "witness_limit", "encounter_scan_limit", "tracked_scan_limit", "captures",
                     "captured_elapsed_ticks", "original_boss", "npc_body", "event_source", "event_direct_source",
                     "event_damage_type", "instance", "same_final_death_event", "instance_incomplete_at_capture",
                     "keep_floor_at_capture", "encounters_checked", "tracked_bodies_checked", "overflow", "witnesses"}
    require(type(origin) is dict and set(origin) == origin_fields
            and origin["policy"] == "original_boss_death_before_native_completion",
            "Missing the complete original-boss-death committed-body witness capture")
    for key, value in (("witness_limit", 64), ("encounter_scan_limit", 64), ("tracked_scan_limit", 256), ("captures", 1)):
        shared.integer(origin, key, value, value)
    shared.integer(origin, "captured_elapsed_ticks", row["gate_unload_elapsed_ticks"] + 1, death)
    for key, original in (("original_boss", "boss"), ("npc_body", "npc_raid_body"), ("event_source", "npc_raid_body"),
                          ("event_direct_source", "npc_raid_body"), ("instance", "instance")):
        require(origin[key] == row[original], "Committed-origin capture substituted an original death identity: " + key)
    require(origin["event_damage_type"] == "minecraft:mob_attack"
            and origin["same_final_death_event"] is True and origin["instance_incomplete_at_capture"] is True
            and origin["keep_floor_at_capture"] is True and origin["overflow"] is False,
            "Committed origins require the exact final NPC death event before native KEEP_FLOOR completion, without overflow")
    encounters_checked = shared.integer(origin, "encounters_checked", 0, 64)
    tracked_checked = shared.integer(origin, "tracked_bodies_checked", 0, 256)
    witnesses = origin["witnesses"]
    require(type(witnesses) is list and len(witnesses) <= min(64, tracked_checked)
            and (encounters_checked > 0 or tracked_checked == 0),
            "Every committed-body witness must fit the complete bounded native encounter/tracker scan")
    witness_fields = {"ordinal", "target", "target_type", "instance", "encounter", "marker", "tracked_at_capture",
                      "encounter_activated_at_capture", "encounter_completed_at_capture", "unique_marker_at_capture",
                      "same_loaded_body_at_capture", "native_spawned_at_capture", "pending_track_at_capture",
                      "ability_add_at_capture", "inside_original_lair_at_capture"}
    witness_false = {"encounter_completed_at_capture", "pending_track_at_capture", "ability_add_at_capture"}
    witness_flags = witness_fields - {"ordinal", "target", "target_type", "instance", "encounter", "marker"}
    witnessed_bodies, witnessed_encounters = set(), set()
    for ordinal, witness in enumerate(witnesses, 1):
        require(type(witness) is dict and set(witness) == witness_fields,
                "Missing a complete original committed-body witness")
        shared.integer(witness, "ordinal", ordinal, ordinal)
        target = shared.exact_uuid(witness["target"], "captured original committed native body")
        require(target not in known_ids and target not in witnessed_bodies and witness["instance"] == row["instance"],
                "Committed-origin witnesses cannot duplicate or substitute original actors or native instances")
        witnessed_bodies.add(target)
        require(type(witness["target_type"]) is str
                and re.fullmatch(r"slrdungeons:[a-z0-9_./-]{1,160}", witness["target_type"]) is not None,
                "The committed witness must retain its actual native dungeon-mob type")
        for key in ("encounter", "marker"):
            require(type(witness[key]) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", witness[key]) is not None,
                    "Missing exact captured native encounter/marker identity: " + key)
        require(witness["encounter"] != row["encounter"]
                and all(witness[key] is (key not in witness_false) for key in witness_flags),
                "A witness must be an actually tracked, loaded, spawned nonboss original in an active incomplete lair encounter")
        witnessed_encounters.add(witness["encounter"])
    require(len(witnessed_encounters) <= encounters_checked,
            "Committed witnesses claim more native encounter owners than the capture actually examined")
    input_origin_fields = {"ordinal", "same_death_event", "same_body_object", "same_instance_object", "same_encounter_object",
                           "same_marker_object", "origin_tags_unchanged", "keep_floor_enabled", "instance_completed",
                           "encounter_completed", "currently_tracked"}
    previous_tick, previous_navigation = restored - 20, 0
    canceled_inputs = damage_events = target_deaths = 0
    damages, target_provenance, dead_targets = [], {}, set()
    for ordinal, record in enumerate(records, 1):
        require(type(record) is dict and set(record) == record_fields, "Missing complete attempted native player input")
        shared.integer(record, "ordinal", ordinal, ordinal)
        tick = shared.integer(record, "elapsed_ticks", previous_tick + 20, last_tick)
        custody = shared.integer(record, "custody_elapsed_ticks", 1, 3999)
        require(tick == death + custody, "Player assistance must use the exact original post-death custody clock")
        previous_tick = tick
        for key, original in (("player", "native_player_participant"), ("npc_body", "npc_raid_body"),
                              ("finder", "npc_profile"), ("original_boss", "boss"), ("core", "original_core_drop"),
                              ("instance", "instance")):
            require(record[key] == row[original], "Player assistance substituted an original native identity: " + key)
        target = shared.exact_uuid(record["target"], "exact current native nonboss target with committed-origin witness")
        require(target not in known_ids and target not in dead_targets,
                "Player assistance cannot target an original actor, helper, core or previously dead body")
        binding = record["origin_witness"]
        require(type(binding) is dict and set(binding) == input_origin_fields,
                "Player assistance requires its exact immutable native committed-body witness")
        witness_ordinal = shared.integer(binding, "ordinal", 1, len(witnesses))
        require(type(binding["currently_tracked"]) is bool
                and all(binding[key] is True for key in input_origin_fields - {"ordinal", "currently_tracked"}),
                "A cleared live tracker cannot replace exact original event/body/owner/tag identity after native KEEP_FLOOR completion")
        witness = witnesses[witness_ordinal - 1]
        require(all(record[key] == witness[key] for key in ("target", "target_type", "instance", "encounter", "marker")),
                "The current native target does not match its original committed-body witness")
        require(type(record["target_type"]) is str
                and re.fullmatch(r"slrdungeons:[a-z0-9_./-]{1,160}", record["target_type"]) is not None,
                "Player assistance must retain its actual native dungeon-mob type")
        for key in ("encounter", "marker"):
            require(type(record[key]) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", record[key]) is not None,
                    "Missing exact committed native assistance-target provenance: " + key)
        require(record["encounter"] != row["encounter"],
                "Player assistance cannot substitute another body from the original boss encounter")
        provenance = (record["target_type"], record["encounter"], record["marker"])
        require(target_provenance.setdefault(target, provenance) == provenance,
                "An unchanged native target cannot substitute its committed type, encounter or marker")
        guards = record["guards"]
        require(type(guards) is dict and set(guards) == guard_fields
                and all(guards[key] is (key not in false_guards) for key in guard_fields),
                "Missing actual stationary native player-assistance preconditions and committed-origin authority")
        primary(record["original_player_stats"])
        require(all(record["original_player_stats"][key] == (350 if key == "level" else 3000) for key in stats_fields),
                "Player assistance must retain the originally disclosed level and primary stat setup")
        for key in ("player_before", "player_after"):
            player(record[key])
        before, after = record["player_before"], record["player_after"]
        require(ordinal != 1 or before["primary_stats"] == record["original_player_stats"],
                "The first player-assistance input must retain the originally configured primary stats")
        require(before["attack_scale"] == 1, "Every actual player input must wait for full native attack strength")
        require(before["position"] == after["position"], "Stationary player assistance cannot move the original player")
        navigation = shared.integer(record, "navigation_steps_before", previous_navigation, row["controlled_navigation_steps"])
        shared.integer(record, "navigation_steps_after", navigation, navigation)
        previous_navigation = navigation
        for move in row["core_observer_retreat"]["moves"]:
            require(move["elapsed_ticks"] != tick and
                    (navigation >= move["navigation_step"] if move["elapsed_ticks"] < tick else navigation < move["navigation_step"]),
                    "A stationary assistance input cannot hide, share or reorder an original observer movement tick")
        for key in ("npc_before", "npc_after"):
            npc(record[key])
            require(record[key]["no_ai"] is False,
                    "The preserved original native party witness requires the actual finder AI to remain enabled")
        require(record["npc_before"]["target"] == target and record["npc_before"]["target_alive"] is True,
                "Player assistance must address the original finder's exact current live native target")
        for key in ("core_before", "core_after"):
            core(record[key], tick)
        require(record["core_before"] == record["core_after"],
                "Player assistance changed the original core's physics, age, stack, or native pickup delay")
        for key in ("target_before", "target_after"):
            target_state(record[key], tick)
        target_before, target_after = record["target_before"], record["target_after"]
        require(target_before["alive"] is True and target_before["removed"] is False,
                "A native player input needs its actual live original target")
        for position in (before["position"], target_before["position"], record["npc_before"]["position"],
                         record["core_before"]["position"]):
            require(all(a <= math.floor(part) <= b for part, a, b in zip(position, low, high)),
                    "Stationary player assistance must stay in the same original native lair")
        core_box = record["core_before"]["bounds"]
        # These are input preconditions. Native callbacks own subsequent NPC
        # motion and player pose changes; only the player's actual position,
        # navigation counter and complete original core are held invariant.
        box, npc_box = before["bounds"], record["npc_before"]["bounds"]
        require(all((math.floor(box[axis + 3]) >> 4) - (math.floor(box[axis]) >> 4) <= 1 for axis in (0, 2)),
                "Stationary player assistance exceeds the original loaded body-footprint bound")
        require(any(box[axis + 3] + 1 <= core_box[axis] - .5
                    or box[axis] - 1 >= core_box[axis + 3] + .5 for axis in (0, 2)),
                "The assisting player occupies the original core's horizontal vanilla pickup column")
        require(any(box[axis + 3] <= npc_box[axis] or box[axis] >= npc_box[axis + 3] for axis in range(3)),
                "The assisting player overlaps the original NPC body")
        eye, target_box = before["eye"], target_before["bounds"]
        require(all(abs((math.floor(eye[axis]) >> 4) - (math.floor(target_before["position"][axis]) >> 4)) <= 1
                    for axis in (0, 2)),
                "Native assistance sight exceeds the unchanged loaded ray-footprint bound")
        distance = sum(max(target_box[axis] - eye[axis], 0, eye[axis] - target_box[axis + 3]) ** 2 for axis in range(3))
        recorded_distance = number(record, "eye_to_target_box_distance_squared")
        require(math.isclose(distance, recorded_distance, rel_tol=1.0e-12, abs_tol=1.0e-7)
                and distance < before["entity_range"] ** 2,
                "Native player reach must use strict actual eye-to-target-AABB distance, without extra range")
        event = record["attack_event"]
        require(type(event) is dict and set(event) == {"count", "actor", "target", "canceled", "native_player_attack_frame"},
                "Missing the actual native AttackEntityEvent for this input")
        shared.integer(event, "count", 1, 1)
        require(event["actor"] == record["player"] and event["target"] == target
                and type(event["canceled"]) is bool and event["native_player_attack_frame"] is True,
                "Player assistance requires its exact native attack event and final cancellation observation")
        canceled_inputs += event["canceled"]
        damage_records = record["damage_records"]
        require(type(damage_records) is list and len(damage_records) <= 8,
                "Every actual player damage event must fit the complete per-input eight-record bound")
        for damage in damage_records:
            require(type(damage) is dict and set(damage) ==
                    {"target", "source", "direct_source", "damage_type", "amount", "native_player_attack_frame"},
                    "Missing complete actual native player damage-event attribution")
            require(damage["target"] == target and damage["source"] == record["player"]
                    and damage["direct_source"] == record["player"] and damage["native_player_attack_frame"] is True,
                    "Attributed assistance damage must come from the exact player's actual native direct attack")
            require(damage["damage_type"] == "minecraft:player_attack",
                    "Attributed assistance damage must retain its actual native PLAYER_ATTACK damage type")
            amount = number(damage, "amount")
            require(amount <= float.fromhex("0x1.fffffep+127"),
                    "A native float damage event cannot report a larger invented amount")
            damages.append(amount)
        damage_events += len(damage_records)
        if not target_after["alive"]:
            # A positive-health native discard/transformation is a lifetime
            # observation, not a death or a claim about this attack's damage.
            target_deaths += target_after["health"] == 0
            dead_targets.add(target)
        # Native callbacks may change target health/velocity, NPC observations,
        # or player attack state. Do not equate a health delta with attributable
        # damage, restore a snapshot, or claim independent autonomous clearing.
    for key, value in (("attack_events", attempts), ("canceled_inputs", canceled_inputs),
                       ("damage_events", damage_events), ("target_deaths", target_deaths)):
        shared.integer(observed, key, value, value)
    require(math.isclose(number(observed, "attributed_damage"), math.fsum(damages), rel_tol=1.0e-12, abs_tol=0),
            "Player assistance damage totals must come from complete actual native damage records, not health deltas")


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
    verify_helper_ai_restoration(row)
    verify_melee_geometry(row)
    verify_altar_geometry(row)
    verify_core_observer_retreat(row)
    verify_core_player_assistance(row)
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


def verify_run(directory: Path, source_root: Path | None = None) -> tuple[dict, dict[str, Path]]:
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
            "original_use_and_resale": True, "artifact_sha256": hashes, **source}, files


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run-dir", type=Path, default=ROOT / "addon/build" / WORLD)
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    commit = shared.assert_clean_source(ROOT, args.source)
    result, files = verify_run(args.run_dir, ROOT)
    result.update(source_commit=commit, committed_source_clean=True)
    for name, path in files.items():
        destination = args.output / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, destination)
    (args.output / "result.json").write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
