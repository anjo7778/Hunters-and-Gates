"""Validate stationary native defense without certifying the whole NPC journey."""
from __future__ import annotations

import math
import re

from verify_god_acquisition import require, integer, exact_uuid


SCOPE = "original_native_stationary_altar_defense"


def verify_stationary_boundary(guard: dict, player_bounds: list) -> None:
    """Outside-centre admission is limited to actual overlap from this same lair."""
    require(type(guard.get("same_lair")) is bool, "Missing actual target-centre room result")
    if guard["same_lair"]:
        require(guard.get("outside_lair_stationary_defense", False) is False,
                "An inside-centre target cannot be relabelled as outside-centre defense")
        return
    for key in ("outside_lair_stationary_defense", "original_player_exact_loaded", "original_player_body_in_lair",
                "origin_marker_in_original_lair", "original_lair_encounter", "native_origin_body_bound"):
        require(guard.get(key) is True, "Missing exact original boundary-defense guard: " + key)
    for key in ("origin_encounter", "origin_marker"):
        require(type(guard.get(key)) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", guard[key]) is not None,
                "Boundary defense requires the exact original encounter and marker")
    boundary = guard.get("original_lair_boundary")
    require(type(boundary) is dict, "Missing original lair boundary for stationary defense")
    for key in ("min", "max", "origin_marker"):
        value = boundary.get(key)
        require(type(value) is list and len(value) == 3 and all(type(v) is int for v in value),
                "Boundary defense needs actual original room and marker block coordinates")
    low, high = boundary["min"], boundary["max"]
    require(all(low[i] <= high[i] for i in range(3)), "Invalid original lair boundary")
    require(all(low[i] <= player_bounds[i] and player_bounds[i + 3] <= high[i] + 1 for i in range(3)),
            "The whole original entrant body must remain in its lair")
    require(all(low[i] <= boundary["origin_marker"][i] <= high[i] for i in range(3)),
            "A hallway origin cannot authorize outside-centre altar defense")
    position = guard.get("position")
    require(type(position) is list and len(position) == 3
            and all(type(v) in (int, float) and math.isfinite(v) for v in position)
            and not all(low[i] <= position[i] < high[i] + 1 for i in range(3)),
            "Boundary defense must retain the actual outside target centre")
    if guard.get("origin_kind") == "native_runtime_spawn":
        require(guard.get("original_runtime_factory_body") is True
                and guard.get("tracked_original_uuid") is True and guard.get("encounter_present") is True
                and guard.get("origin_encounter") == guard.get("native_encounter")
                and guard.get("origin_marker") == guard.get("native_marker"),
                "An outside-centre runtime body must retain its exact native factory body, tracking and origin")


def verify_altar_defense(data: dict, *, instance: str, world: str, boss: str, encounter: str) -> None:
    require(type(data) is dict and data.get("schema") == 1 and data.get("scope") == SCOPE
            and data.get("fresh_world_run") == world and data.get("full_acceptance") is False,
            "Missing original stationary altar-defense scope")
    source = data.get("source_commit")
    require(type(source) is str and (source == "local" or re.fullmatch(r"[0-9a-f]{40}", source) is not None),
            "Stationary defense must identify its actual source")
    integer(data, "native_combat_tick_limit", 10_000, 10_000)
    integer(data, "native_cinematic_wait_ticks", 0, 9_999)
    attempts = integer(data, "attempts", 0, 9_999)
    integer(data, "completed_invariant_checks", attempts, attempts)
    integer(data, "reward_ledger_checks", attempts, attempts)
    hits = integer(data, "native_damage_hits", 0, attempts)
    damage = data.get("native_damage")
    require(type(damage) in (int, float) and math.isfinite(damage) and damage >= 0
            and (hits > 0) == (damage > 0), "Stationary defense damage must be actually observed")
    controls = data.get("discovery_encounter_controls")
    require(type(controls) is dict and controls.get("scope") == "read_only_original_native_authorization"
            and controls.get("instance") == instance and controls.get("boss") == boss
            and controls.get("boss_encounter") == encounter,
            "Missing real native boss/normal discovery authorization controls")
    require(exact_uuid(controls.get("normal"), "normal") != boss,
            "The native normal-wave control cannot substitute the original boss")
    for key in ("boss_encounter", "normal_encounter", "normal_marker"):
        require(type(controls.get(key)) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", controls[key]) is not None,
                "Native discovery controls require their original encounter and marker")
    require(controls["boss_encounter"] != controls["normal_encounter"],
            "Normal and boss discovery controls must use distinct original native waves")
    for key in ("boss_native_role", "boss_player_authorized", "boss_npc_authorized", "reward_ledgers_unchanged"):
        require(controls.get(key) is True, "Missing real native discovery positive or invariant: " + key)
    for key in ("normal_native_role", "normal_player_authorized", "normal_npc_authorized"):
        require(controls.get(key) is False, "A normal native wave cannot reserve exceptional rewards: " + key)
    deaths = integer(data, "native_normal_deaths", 0, hits)
    first_death, last_death = data.get("first_native_normal_death"), data.get("last_native_normal_death")
    require(type(first_death) is dict and type(last_death) is dict, "Missing bounded actual normal-wave death records")
    if deaths == 0:
        require(first_death == last_death == {}, "A native normal death cannot be invented")
    else:
        if deaths == 1:
            require(first_death == last_death, "One actual native normal death requires one consistent retained record")
        for entry, number in ((first_death, 1), (last_death, deaths)):
            integer(entry, "number", number, number)
            integer(entry, "attempt", 1, attempts)
            integer(entry, "game_time", 0, 2**63 - 1)
            integer(entry, "native_damage_hits", 1, 1)
            require(exact_uuid(entry.get("target"), "target") != boss and entry.get("instance") == instance
                    and entry.get("native_encounter_boss") is False and entry.get("encounter") != encounter,
                    "Actual normal death must remain bound to an original nonboss wave")
            for key in ("encounter", "marker"):
                require(type(entry.get(key)) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", entry[key]) is not None,
                        "Actual normal death requires original tracked encounter and marker")
            for key in ("tracked_before_attack", "reward_ledgers_unchanged", "original_boss_alive"):
                require(entry.get(key) is True, "Missing actual normal-death invariant: " + key)
            before, after = entry.get("boss_health_before"), entry.get("boss_health_after")
            require(type(before) in (int, float) and math.isfinite(before) and before > 0 and after == before,
                    "Actual normal death cannot replace or damage the original boss")
        require(last_death["attempt"] - first_death["attempt"] >= deaths - 1
                and last_death["game_time"] - first_death["game_time"] >= deaths - 1,
                "Actual normal-death records must retain their native attack order")
    first, last = data.get("first_attack"), data.get("last_attack")
    require(type(first) is dict and type(last) is dict, "Missing bounded stationary-defense records")
    if attempts == 0:
        require(first == last == {} and hits == damage == 0, "No unobserved stationary attacks may be invented")
        return
    if attempts == 1:
        require(first == last, "One stationary attack cannot have two inconsistent retained records")
    for entry, number in ((first, 1), (last, attempts)):
        integer(entry, "attempt", number, number)
        integer(entry, "game_time", 0, 2**63 - 1)
        integer(entry, "combat_elapsed_ticks", 0, 9_999)
        interval = integer(entry, "ticks_since_previous_attempt", -1, 9_999)
        require(interval == -1 if number == 1 else interval >= 1,
                "Stationary attacks require distinct real native ticks")
        charge = entry.get("native_attack_strength")
        require(type(charge) in (int, float) and math.isfinite(charge) and charge == 1,
                "Stationary attacks require full native charge")
        for key in ("native_reach", "native_selected_original_target", "line_of_sight",
                    "stationary_player_and_unchanged_finder", "original_boss_health_and_attribution_unchanged",
                    "reward_ledgers_unchanged"):
            require(entry.get(key) is True, "Missing actual stationary native guard: " + key)
        require(entry.get("boss_no_ai") is False, "The native cinematic must release before stationary defense")
        before, after = entry.get("boss_health_before"), entry.get("boss_health_after")
        require(type(before) in (int, float) and math.isfinite(before) and before > 0 and after == before,
                "Stationary defense must leave the original boss health untouched")
        entry_hits = integer(entry, "native_damage_hits", 0, 1)
        entry_damage = entry.get("native_damage")
        require(type(entry_damage) in (int, float) and math.isfinite(entry_damage) and entry_damage >= 0
                and (entry_hits > 0) == (entry_damage > 0) and entry_hits <= hits and entry_damage <= damage,
                "Retained native defense damage must agree with the aggregate observations")
        for key in ("target_health_before", "target_health_after"):
            health = entry.get(key)
            require(type(health) in (int, float) and math.isfinite(health) and health >= 0,
                    "Retained defense target health must be an actual finite observation")
        require(entry["target_health_before"] > 0, "Stationary defense cannot attack an already dead body")
        bounds = []
        for key in ("player_bounds", "target_bounds"):
            box = entry.get(key)
            require(type(box) is list and len(box) == 6
                    and all(type(v) in (int, float) and math.isfinite(v) for v in box)
                    and all(box[i] < box[i + 3] for i in range(3)), "Missing original physical defense bounds")
            bounds.append(box)
        require(all(bounds[0][i] < bounds[1][i + 3] and bounds[0][i + 3] > bounds[1][i] for i in range(3)),
                "Stationary defense cannot authorize a merely nearby hostile")
        guard = entry.get("native_target_guard")
        require(type(guard) is dict and guard.get("eligible") is True and guard.get("reason") == "eligible",
                "Missing original stationary-defense target admission")
        require(exact_uuid(guard.get("target"), "target") != boss and guard.get("tier") not in (None, "BOSS")
                and guard.get("origin_instance") == instance and guard.get("post_boss") is False,
                "Stationary defense must bind a native same-instance nonboss before discovery")
        for key in ("pre_boss_altar_defense", "overlaps_original_player", "instance_matches", "origin_encounter_present",
                    "origin_marker_unique", "nonboss", "alive", "exact_loaded", "entity_ticking", "native_hostile"):
            require(guard.get(key) is True, "Missing original stationary-defense target guard: " + key)
        verify_stationary_boundary(guard, bounds[0])
        witness = guard.get("native_spawn_witness")
        require(type(witness) is dict and witness.get("scope_healthy") is True
                and witness.get("overflowed") is False and witness.get("observer_errors") == 0,
                "Stationary defense requires a healthy native insertion scope")
        kind = guard.get("origin_kind")
        if kind == "native_runtime_spawn":
            require(guard.get("native_runtime_spawn") is True and guard.get("native_instance") == instance,
                    "Native stationary targets need their original instance tags")
        elif kind == "observed_original_native_add":
            require(guard.get("native_runtime_spawn") is False and guard.get("native_ability_add") is True
                    and witness.get("observed") is True and witness.get("successful_original_insertion_observed") is True
                    and witness.get("exact_child_reference") is True and witness.get("original_insertion_outcome") == "returned_true",
                    "Native summoned blockers need actual original successful insertion provenance")
        else:
            require(False, "A proximity-only hostile cannot authorize stationary defense")
    require(last["game_time"] - first["game_time"] >= attempts - 1
            and last["combat_elapsed_ticks"] - first["combat_elapsed_ticks"] >= attempts - 1,
            "Stationary defenses cannot reset or exceed the unchanged native combat clock")
    retained = [first] if attempts == 1 else [first, last]
    require(sum(value["native_damage_hits"] for value in retained) <= hits
            and sum(value["native_damage"] for value in retained) <= damage,
            "Distinct retained stationary attacks cannot exceed their aggregate damage")
    for death in (() if deaths == 0 else (first_death, last_death)):
        require(first["game_time"] <= death["game_time"] <= last["game_time"],
                "An actual normal death must occur within the original native attack interval")
        for attack in retained:
            if attack["attempt"] == death["attempt"]:
                require(attack["native_target_guard"]["target"] == death["target"]
                        and attack["game_time"] == death["game_time"] and attack["target_health_after"] == 0
                        and attack["native_damage_hits"] == death["native_damage_hits"]
                        and attack["boss_health_after"] == death["boss_health_after"],
                        "A retained actual normal death must agree with its original native attack")
