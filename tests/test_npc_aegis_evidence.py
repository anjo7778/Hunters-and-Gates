"""Fail-closed receipts for the real NPC first-discovery acceptance path."""
import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import uuid

from tools.verify_npc_aegis_acquisition import CHECKPOINTS, CHECKPOINT_FILE_LIMIT, CHECKPOINT_NBT_BUDGET, FLAGS, TEST, WORLD, verify_evidence, verify_run, shared


def original_evidence():
    row = {flag: True for flag in FLAGS}
    row.update(schema=1, test=TEST, world_directory=WORLD, scope="native_npc_first_aegis_acquisition", status="pass",
               npc_system_or_god_access_granted=False, npc_rank="S", seven_elapsed_gameplay_days=False,
               native_resale_cycle_threshold=7, native_cycle_before=1, native_cycle_after=19, fixture_loaded_chunks=12,
               native_return_injured=False, native_return_injury_days=0, native_return_recovery_cycles=0,
               native_return_recovery_owner="IndependentHunterPopulation.advanceDay",
               native_recovery_cycle_before=1, native_recovery_cycle_after=1, native_frame_listing_cycle=1,
               native_checkpoint_file_limit=CHECKPOINT_FILE_LIMIT, native_checkpoint_nbt_budget=CHECKPOINT_NBT_BUDGET,
               native_checkpoint_reads={name: {"compressed_bytes":1_000_000, "nbt_accounted_bytes":37_000_000,
                                              "native_hunter_profiles":2819} for name in CHECKPOINTS},
               peak_fixture_loaded_chunks=15, original_helper_entry_chunks=2, navigation_tickets_released=8,
               controlled_navigation_steps=70, maximum_player_navigation_step=4.0,
               helper_survival_control="exact_native_body_incoming_damage_cancellation",
               helper_survival_interventions=20, helper_survival_damage_types=["mob"],
               gate_unload_elapsed_ticks=120, core_pickup_elapsed_ticks=800,
               cycle_control="HunterSocietySavedData.nextSimulationCycle + existing CommerceService.advance", actual_death_events=1, actual_drop_events=1,
               native_npc_refusals=1, npc_power=100_000, actual_player_altar_strikes=12, native_npc_attacks=30,
               native_npc_damage_hits=30, actual_funded_frame_price=20, final_revision=4, native_elapsed_ticks=1600,
               npc_melee_geometry_policy="recheck_native_geometry_within_original_combat_budget",
               npc_melee_geometry_unavailable_observations=0, npc_melee_geometry_recoveries=0,
               first_unavailable_melee_geometry={}, first_melee_geometry_recovery_elapsed_ticks=-1,
               npc_altar_geometry_policy="recheck_native_geometry_within_original_combat_budget",
               npc_altar_geometry_unavailable_observations=0, npc_altar_geometry_recoveries=0,
               first_unavailable_altar_geometry={}, first_altar_geometry_recovery_elapsed_ticks=-1,
               native_combat_tick_limit=10_000, native_npc_attack_limit=400,
               boss_initial_health=4000.0, native_npc_damage=4000.0, encounter="boss_0", marker="lair/boss",
               inventory_sha256="a" * 64, unique_ledger_sha256="b" * 64,
               funded_escrow_sha256="c" * 64, restored_escrow_sha256="d" * 64, npc_ledger_checkpoint_sha256="e" * 64)
    names = ("fresh_world_run", "native_player_participant", "npc_profile", "npc_raid_body", "native_returning_presence",
             "instance", "boss", "original_source_gate", "original_core_drop", "original_frame_lot", "actual_replacement_original", "unique_identity")
    row.update({name: str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/" + name)) for name in names})
    row.update(discovery_finder=row["npc_profile"], final_owner=row["native_player_participant"])
    row["native_party_class_preparation"] = {
        "policy": "eight_native_s_profiles_with_diverse_class_inputs", "count": 8,
        "classes": ["Fighter"] * 3 + ["Mage", "Ranger", "Assassin", "Healer", "Tanker"], "finder_class": "Fighter",
    }
    helpers = [{"body": str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/helper-body/" + str(index))),
                "profile": str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/helper-profile/" + str(index))),
                "profile_created_by_fixture": True,
                "prior_no_ai": False, "before_restore_no_ai": index != 6, "after_restore_no_ai": False,
                "alive": index != 6, "same_loaded_original": index != 6, "canonical_profile": True,
                "original_party": True, "unique_original_roster_row": True,
                "result": "retired_original" if index == 6 else "restored_original_state"} for index in range(7)]
    row["nonwinning_helper_ai"] = {
        "pause_scope": "original_boss_combat",
        "restoration_policy": "captured_original_state_after_attributed_death_and_authority_controls",
        "captured_elapsed_ticks": 100, "verified_death_elapsed_ticks": 700, "restored_elapsed_ticks": 701,
        "original_party": str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/original-party")),
        "retired_control_body": helpers[-1]["body"], "records": helpers,
    }
    row["core_observer_retreat"] = {
        "policy": "independent_supported_observer_retreat_from_original_core_column",
        "columns": 8, "floor_levels": 14, "candidate_limit": 112, "original_npc_pickup_slots": 39,
        "custody_tick_limit": 4000, "horizontal_margin": .5,
        "searches": 0, "unavailable": 0, "deferred": 0, "max_candidates_checked": 0, "observer_only_steps": 0,
        "lair_min": [4240, 96, 4080], "lair_max": [4270, 109, 4110], "moves": [],
    }
    row["core_player_assistance"] = {
        "policy": "stationary_original_player_melee_current_rooted_native_nonboss",
        "attack_limit": 200, "minimum_interval_ticks": 20, "custody_tick_limit": 4000,
        "attempts": 0, "attack_events": 0, "canceled_inputs": 0, "damage_events": 0,
        "attributed_damage": 0.0, "target_deaths": 0, "records": [],
        "native_ability_origins": {
            "policy": "exact_successful_native_spawn_parent_lineage", "root_limit": 64, "edge_limit": 128,
            "depth_limit": 32, "call_limit": 256, "rooted_calls": 0, "completed_calls": 0, "successful_calls": 0,
            "failed_calls": 0, "pending_calls": 0, "overflow": False, "fault": "none", "roots": [], "calls": [], "edges": [],
        },
        "committed_origin": {
            "policy": "original_boss_death_before_native_completion", "witness_limit": 64,
            "encounter_scan_limit": 64, "tracked_scan_limit": 256, "captures": 1, "captured_elapsed_ticks": 699,
            "original_boss": row["boss"], "npc_body": row["npc_raid_body"], "event_source": row["npc_raid_body"],
            "event_direct_source": row["npc_raid_body"], "event_damage_type": "minecraft:mob_attack", "instance": row["instance"],
            "same_final_death_event": True, "instance_incomplete_at_capture": True, "keep_floor_at_capture": True,
            "encounters_checked": 1, "tracked_bodies_checked": 0, "overflow": False, "witnesses": [],
        },
    }
    row["core_player_approach"] = {
        "policy": "bounded_player_approach_to_exact_current_rooted_target", "directions": 8, "radii": [1.5, 3.0],
        "floor_levels": 14, "candidate_limit": 224, "move_limit": 256, "search_limit": 4000, "custody_tick_limit": 4000,
        "searches": 0, "unavailable": 0, "deferred": 0, "max_candidates_checked": 0, "observer_only_steps": 0, "moves": [],
    }
    return row


def observed_core_observer_retreat():
    """Synthetic parser controls, including real-time changes between moves; not native run evidence."""
    row = original_evidence()

    def box(position, radius, height):
        x, y, z = position
        return [x - radius, y, z - radius, x + radius, y + height, z + radius]

    def move(tick, ordinal, navigation, observer_step, before, after, core_position, column, depth, age):
        npc = {"position": [4249.0, 98.0, 4090.0], "velocity": [.05, -.08, .01],
               "bounds": box([4249.0, 98.0, 4090.0], .3, 1.8),
               "target": str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/live-custody-target")),
               "target_alive": True, "no_ai": False, "health": 200.0,
               "path_node_count": 4, "path_next_node": 2, "path_target": [4254, 98, 4090]}
        core = {"position": core_position, "velocity": [-.01, -.08, .02], "bounds": box(core_position, .125, .25),
                "age": age, "ticks": age, "pickup_delay": 10 - age, "count": 1, "stack_matches_original": True}
        return {"elapsed_ticks": tick, "custody_elapsed_ticks": tick - 700, "search_ordinal": ordinal,
                "navigation_step": navigation, "observer_step": observer_step,
                "player": row["native_player_participant"], "npc_body": row["npc_raid_body"],
                "core": row["original_core_drop"], "instance": row["instance"],
                "player_before": before, "player_after": after,
                "player_box_before": box(before, .3, 1.8), "player_box_after": box(after, .3, 1.8),
                "core_box": copy.deepcopy(core["bounds"]), "column": column, "floor_depth": depth, "candidates_checked": 112,
                "npc_before": copy.deepcopy(npc), "npc_after": copy.deepcopy(npc),
                "core_before": copy.deepcopy(core), "core_after": copy.deepcopy(core),
                "same_loaded_originals": True, "npc_path_reference_unchanged": True, "core_metadata_unchanged": True,
                "supported": True, "collision_free": True, "loaded_footprint": True, "column_clear": True,
                "separate_from_npc": True}

    row["core_observer_retreat"].update(
        searches=5, unavailable=1, deferred=2, max_candidates_checked=112, observer_only_steps=2,
        moves=[move(702, 2, 20, 1, [4250.0, 98.0, 4092.0], [4253.0, 98.0, 4092.3], [4250.0, 99.2, 4092.3], 0, 1, 5),
               move(705, 5, 21, 2, [4253.0, 98.0, 4092.6], [4250.2, 98.0, 4095.4], [4250.2, 98.8, 4092.4], 2, 0, 8)])
    return row


def observed_core_player_assistance():
    """Synthetic parser controls for native input outcomes; never native-run evidence."""
    row = original_evidence()
    target = str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/stationary-assistance-target"))
    stats = {key: 350.0 if key == "level" else 3000.0
             for key in ("level", "strength", "vitality", "intelligence", "speed", "perception")}

    def body(position, radius, height):
        x, y, z = position
        return {"position": position, "bounds": [x-radius, y, z-radius, x+radius, y+height, z+radius],
                "velocity": [0.0, -.08, 0.0]}

    records = []
    # Real invocations can be canceled, have no Post, have a zero-damage Post,
    # or overkill. Count actual inputs/events independently of net HP changes.
    for index, (canceled, amounts, hp_before, hp_after) in enumerate((
            (False, [50.0], 1000.0, 950.0), (True, [], 950.0, 950.0),
            (False, [], 950.0, 950.0), (False, [0.0], 950.0, 950.0),
            (False, [1500.0], 950.0, 0.0))):
        tick = 702 + 20 * index
        player = body([4253.0, 98.0, 4092.0], .3, 1.8)
        player.update(eye=[4253.0, 99.62, 4092.0], attack_damage=232.78, attack_speed=4.0,
                      entity_range=3.0, attack_scale=1.0, attack_delay=5.0, primary_stats=copy.deepcopy(stats))
        player_after = copy.deepcopy(player)
        player_after["attack_scale"] = 1.0 if canceled else .1
        npc = body([4249.0, 98.0, 4090.0], .3, 1.8)
        npc.update(target=target, target_alive=True, no_ai=False, health=200.0,
                   path_node_count=4, path_next_node=2, path_target=[4254, 98, 4092])
        npc_after = copy.deepcopy(npc)
        npc_after["target_alive"] = hp_after > 0
        core = body([4250.0, 99.2, 4092.0], .125, .25)
        core.update(age=tick-700, ticks=tick-700, pickup_delay=max(0, 10-(tick-700)),
                    count=1, stack_matches_original=True)
        hostile = body([4254.4, 98.0, 4092.0], .9, 2.5)
        hostile.update(health=hp_before, max_health=1000.0, alive=True, removed=False, ticks=tick-200)
        hostile_after = copy.deepcopy(hostile)
        hostile_after.update(health=hp_after, alive=hp_after > 0, velocity=[.4, .1, -.2])
        guards = {key: True for key in (
            "boss_death_and_drops_verified", "helper_ai_restored", "original_live_core_and_party",
            "committed_nonboss_target", "matching_marker", "exact_current_target", "inside_original_lair", "supported",
            "collision_free", "loaded_sight", "line_of_sight", "column_clear", "separate_from_npc",
            "held_originals_before", "held_originals_after", "original_core_preserved", "eligible_native_target")}
        guards.update(pending_track=False, ability_add=False, allied=False)
        records.append({
            "ordinal": index+1, "elapsed_ticks": tick, "custody_elapsed_ticks": tick-700,
            "player": row["native_player_participant"], "npc_body": row["npc_raid_body"], "finder": row["npc_profile"],
            "original_boss": row["boss"], "core": row["original_core_drop"], "instance": row["instance"],
            "target": target, "target_type": "slrdungeons:first_draft", "encounter": "r10:lair_adds:lair_adds_wave",
            "marker": "lair_1_1", "guards": guards, "original_player_stats": copy.deepcopy(stats),
            "provenance_kind": "committed", "ability_witness": {},
            "player_before": player, "player_after": player_after, "npc_before": npc, "npc_after": npc_after,
            "core_before": core, "core_after": copy.deepcopy(core), "target_before": hostile, "target_after": hostile_after,
            "navigation_steps_before": 20, "navigation_steps_after": 20, "eye_to_target_box_distance_squared": .25,
            "attack_event": {"count": 1, "actor": row["native_player_participant"], "target": target,
                             "canceled": canceled, "native_player_attack_frame": True},
            "damage_records": [{"target": target, "source": row["native_player_participant"],
                                "direct_source": row["native_player_participant"], "damage_type": "minecraft:player_attack",
                                "amount": amount, "native_player_attack_frame": True} for amount in amounts],
            "origin_witness": {"ordinal": 1, "same_death_event": True, "same_body_object": True, "same_instance_object": True,
                               "same_encounter_object": True, "same_marker_object": True, "origin_tags_unchanged": True,
                               "keep_floor_enabled": True, "instance_completed": True, "encounter_completed": True,
                               "currently_tracked": False},
        })
    row["core_player_assistance"].update(attempts=5, attack_events=5, canceled_inputs=1, damage_events=3,
                                         attributed_damage=1550.0, target_deaths=1, records=records)
    row["core_player_assistance"]["committed_origin"].update(encounters_checked=2, tracked_bodies_checked=2, witnesses=[{
        "ordinal": 1, "target": target, "target_type": "slrdungeons:first_draft", "instance": row["instance"],
        "encounter": "r10:lair_adds:lair_adds_wave", "marker": "lair_1_1", "tracked_at_capture": True,
        "encounter_activated_at_capture": True, "encounter_completed_at_capture": False, "unique_marker_at_capture": True,
        "same_loaded_body_at_capture": True, "native_spawned_at_capture": True, "pending_track_at_capture": False,
        "ability_add_at_capture": False, "inside_original_lair_at_capture": True,
    }])
    return row


def observed_native_ability_assistance():
    """Synthetic parser controls for early, recursive and refused native spawns."""
    row = observed_core_player_assistance()
    assistance = row["core_player_assistance"]
    floor = assistance["committed_origin"]["witnesses"][0]
    roots = []
    for ordinal, boss in enumerate((True, False), 1):
        roots.append({
            "ordinal": ordinal, "target": row["boss"] if boss else floor["target"],
            "target_type": "slrdungeons:absolute_being" if boss else floor["target_type"], "instance": row["instance"],
            "encounter": row["encounter"] if boss else floor["encounter"], "marker": row["marker"] if boss else floor["marker"],
            "captured_elapsed_ticks": 200 if boss else 701, "authority": "live_tracked" if boss else "completed_keep_floor",
            "committed_witness": 0 if boss else 1, "boss": boss, "registered_before": True, "alive_before": True,
            "instance_incomplete": boss, "encounter_activated": True, "encounter_completed": not boss,
            "tracked_before": boss, "unique_marker": True, "native_spawned": True, "pending_track": False,
            "ability_add": False, "inside_original_lair": True, "keep_floor": True, "same_original_boss": boss,
        })
    child_ids = [str(uuid.uuid5(uuid.NAMESPACE_URL, f"huntersgates:npc-evidence/native-child/{index}")) for index in range(3)]
    calls, edges = [], []
    for index, success in enumerate((True, True, False)):
        root = roots[1 if index == 2 else 0]
        call = {
            "ordinal": index + 1, "elapsed_ticks": root["captured_elapsed_ticks"], "root": root["ordinal"],
            "parent_edge": 1 if index == 1 else 0, "depth": 2 if index == 1 else 1,
            "owner": child_ids[0] if index == 1 else root["target"],
            "owner_type": "slrdungeons:first_draft" if index == 1 else root["target_type"],
            "child": child_ids[index], "child_type": "slrdungeons:first_draft",
            "callsite": "RallyAbility.onExecute" if index == 2 else "SummonAbility.onExecute",
            "ability_id": ("world_devourer", "spawn_split", "last_stand")[index],
            "owner_authority": "native_child" if index == 1 else root["authority"],
            "committed_witness": root["committed_witness"], "owner_registered_before": True, "owner_alive_before": True,
            "owner_tags_unchanged": True, "same_level": True, "child_registered_before": False, "paired": True,
            "native_result": success, "registered_after": success, "child_identity_unchanged": True,
            "child_tags_unchanged": True, "child_ability_add": True, "child_pending_track": False,
            "edge": index + 1 if success else 0,
        }
        calls.append(call)
        if success:
            edges.append({"ordinal": index + 1, "call": index + 1, **{key: call[key] for key in
                ("root", "parent_edge", "depth", "owner", "child", "child_type", "elapsed_ticks")}})
    assistance["native_ability_origins"].update(rooted_calls=3, completed_calls=3, successful_calls=2, failed_calls=1,
                                                roots=roots, calls=calls, edges=edges)
    target = child_ids[1]
    for record in assistance["records"]:
        record.update(target=target, provenance_kind="ability", encounter="", marker="", origin_witness={},
                      ability_witness={"edge": 2, "root": 1, "same_body_object": True, "origin_tags_unchanged": True,
                                       "root_authority_preserved": True, "same_loaded_body": True})
        record["guards"].update(committed_nonboss_target=False, matching_marker=False, ability_add=True)
        record["npc_before"]["target"] = record["npc_after"]["target"] = target
        record["attack_event"]["target"] = target
        for damage in record["damage_records"]:
            damage["target"] = target
    return row


def observed_core_player_approach():
    """Synthetic full movement records, followed on later ticks by native inputs."""
    row = observed_core_player_assistance()
    template = row["core_player_assistance"]["records"][0]

    def translated(state, delta):
        result = copy.deepcopy(state)
        for key in ("position", "eye"):
            if key in result:
                result[key] = [value + change for value, change in zip(result[key], delta)]
        result["bounds"] = [value + delta[index % 3] for index, value in enumerate(result["bounds"])]
        return result

    target = translated(template["target_before"], [7.0, 0.0, 0.0])
    moves = []
    for index, tick in enumerate((701, 703)):
        before = {key: copy.deepcopy(template["player_before"][key]) for key in ("position", "eye", "bounds")}
        before = translated(before, [3.0 * index, 0.0, 0.0])
        after = translated(before, [3.0, 0.0, 0.0])
        core = copy.deepcopy(template["core_before"])
        core.update(age=tick-700, ticks=tick-700, pickup_delay=10-(tick-700))
        distances = [sum(max(target["bounds"][axis] - player["eye"][axis], 0,
                             player["eye"][axis] - target["bounds"][axis + 3]) ** 2 for axis in range(3))
                     for player in (before, after)]
        moves.append({
            "ordinal": index + 1, "elapsed_ticks": tick, "custody_elapsed_ticks": tick-700, "search_ordinal": tick-700,
            "navigation_step": 21+index, "observer_step": index+1,
            **{key: copy.deepcopy(template[key]) for key in ("player", "npc_body", "core", "instance", "target", "target_type",
               "provenance_kind", "origin_witness", "ability_witness", "encounter", "marker")},
            "direction": 0, "radius_index": 1, "floor_depth": 2, "candidates_checked": 224,
            "reachable_candidate_found": index == 1, "selected_reachable": index == 1,
            "player_before": before, "player_after": after, "native_range": 3.0,
            "npc_before": copy.deepcopy(template["npc_before"]), "npc_after": copy.deepcopy(template["npc_before"]),
            "core_before": core, "core_after": copy.deepcopy(core),
            "target_before": copy.deepcopy(target), "target_after": copy.deepcopy(target),
            "before_eye_to_box_distance_squared": distances[0], "after_eye_to_box_distance_squared": distances[1],
            **{key: True for key in ("same_loaded_originals", "npc_path_reference_unchanged", "core_metadata_unchanged",
                "target_metadata_unchanged", "exact_current_target", "supported", "collision_free", "loaded_footprint",
                "loaded_sight", "line_of_sight", "column_clear", "separate_from_npc", "inside_original_lair")},
        })
    row["core_player_approach"].update(searches=3, unavailable=1, max_candidates_checked=224, observer_only_steps=2, moves=moves)
    row["core_observer_retreat"]["observer_only_steps"] = 2
    for record in row["core_player_assistance"]["records"]:
        record["elapsed_ticks"] += 2
        record["custody_elapsed_ticks"] += 2
        record.update(navigation_steps_before=22, navigation_steps_after=22, eye_to_target_box_distance_squared=2.25)
        for key in ("player_before", "player_after"):
            record[key] = translated(record[key], [6.0, 0.0, 0.0])
        for key in ("target_before", "target_after"):
            record[key] = translated(record[key], [7.0, 0.0, 0.0])
    return row


def observed_geometry_wait():
    row = original_evidence()
    row.update(npc_melee_geometry_unavailable_observations=3, npc_melee_geometry_recoveries=1,
               first_melee_geometry_recovery_elapsed_ticks=303,
               first_unavailable_melee_geometry={
                   "elapsed_ticks":300, "combat_elapsed_ticks":100,
                   "npc_body":row["npc_raid_body"], "boss":row["boss"],
                   "npc_position":[4312.7,99.0,4104.5], "player_position":[4313.7,99.0,4104.5],
                   "boss_position":[4310.5,99.0,4104.5], "boss_eye":[4310.5,100.65,4104.5],
                   "npc_eye_height":1.62, "player_eye_height":1.62,
                   "lair_min":[4280,90,4080], "lair_max":[4340,110,4140],
                   "boss_alive":True, "boss_no_ai":False, "npc_body_loaded":True,
                   "altar_open":True, "native_protected":False,
                   "candidates":{"npc_positions":24, "npc_outside_room":0, "npc_outside_reach":4,
                                 "npc_collision":8, "npc_eye_ray_blocked":10, "npc_positions_clear":2,
                                 "player_outside_room":3, "player_collision":13, "candidate_pairs":0},
               })
    row["core_observer_retreat"].update(
        lair_min=copy.deepcopy(row["first_unavailable_melee_geometry"]["lair_min"]),
        lair_max=copy.deepcopy(row["first_unavailable_melee_geometry"]["lair_max"]))
    return row


def observed_altar_geometry_wait():
    """Synthetic parser control; these coordinates do not claim a native run."""
    row = original_evidence()
    row.update(npc_altar_geometry_unavailable_observations=3, npc_altar_geometry_recoveries=1,
               first_altar_geometry_recovery_elapsed_ticks=306,
               first_unavailable_altar_geometry={
                   "elapsed_ticks":300, "combat_elapsed_ticks":100,
                   "instance":row["instance"], "npc_body":row["npc_raid_body"],
                   "player":row["native_player_participant"], "boss":row["boss"],
                   "altar":str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:npc-evidence/original-altar")),
                   "altar_index":1, "altar_count":4, "original_altar":True, "altar_loaded":True, "altar_removed":False,
                   "npc_position":[4100.0,98.0,4260.0], "player_position":[4099.0,98.0,4260.0],
                   "boss_position":[4102.0,97.0,4261.0], "altar_position":[4102.5,98.0,4261.5],
                   "npc_eye":[4100.0,99.62,4260.0], "player_eye":[4099.0,99.62,4260.0],
                   "boss_eye":[4102.0,103.0,4261.0], "altar_eye":[4102.5,99.0,4261.5],
                   "npc_bounds":[4099.7,98.0,4259.7,4100.3,99.8,4260.3],
                   "player_bounds":[4098.7,98.0,4259.7,4099.3,99.8,4260.3],
                   "boss_bounds":[4100.0,97.0,4259.0,4104.0,105.0,4263.0],
                   "altar_bounds":[4102.0,98.0,4261.0,4103.0,100.0,4262.0],
                   "player_pose":"STANDING", "npc_eye_height":1.62, "player_eye_height":1.62,
                   "lair_min":[4072,96,4246], "lair_max":[4102,109,4276],
                   "boss_alive":True, "boss_no_ai":False, "npc_body_loaded":True,
                   "altar_open":False, "native_window_ticks_left":0,
                   "candidates":{"positions":27, "outside_room":9, "outside_eye_reach":0,
                                 "player_collision":7, "eye_ray_blocked":11, "clear":0},
               })
    row["core_observer_retreat"].update(
        lair_min=copy.deepcopy(row["first_unavailable_altar_geometry"]["lair_min"]),
        lair_max=copy.deepcopy(row["first_unavailable_altar_geometry"]["lair_max"]))
    return row


class NpcAegisEvidenceTests(unittest.TestCase):
    def complete_receipt(self, directory):
        directory.mkdir()
        row=original_evidence()
        (directory/'gametest-results.xml').write_text(
            f'<testsuite><testcase name="{TEST}" classname="huntersgates:empty"/></testsuite>')
        (directory/'fresh-world.marker').write_text(row['fresh_world_run']+'\n')
        for name, key in (
            ('npc-aegis-acquired-inventory.nbt','inventory_sha256'),
            ('world/data/huntersgates_unique_aegis.dat','unique_ledger_sha256'),
            ('npc-aegis-funded-escrow.nbt','funded_escrow_sha256'),
            ('npc-aegis-restored-escrow.nbt','restored_escrow_sha256'),
            ('npc-aegis-restored-ledger.dat','npc_ledger_checkpoint_sha256'),
        ):
            path=directory/name;path.parent.mkdir(parents=True,exist_ok=True)
            raw=('original verifier-test receipt bytes '+name).encode();path.write_bytes(raw)
            row[key]=hashlib.sha256(raw).hexdigest()
            if path.name in CHECKPOINTS:row['native_checkpoint_reads'][path.name]['compressed_bytes']=len(raw)
        profile='pack-no-cities-no-transport-society-legacy-city-provider-no-tacz'
        prefix='addon/src/main/java/com/huntersandgates/'
        sources=set(shared.MANIFEST_SOURCES)|{
            'addon/gradle.properties',prefix+'equipment/UniqueAegisService.java',
            prefix+'society/commerce/NpcAegisEscrow.java',prefix+'society/commerce/CommerceService.java',
            prefix+'society/mixin/AegisNativePartyWitnessMixin.java',
            'addon/src/main/resources/huntersgates.society.mixins.json',
            'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/NativeNpcAbilitySpawnObservation.java',
            'addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeNpcSummonSpawnObservationMixin.java',
            'addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeNpcRallySpawnObservationMixin.java',
            'addon/src/gameTest/resources/huntersgates.game_test.npc_spawn.mixins.json',
            'addon/src/gameTest/resources/META-INF/neoforge.mods.toml',
        }
        compiled_prefix='addon/build/classes/java/gameTest-'+profile+'/com/huntersandgates/test/'
        compiled={
            'addon/build/classes/java/main/com/huntersandgates/equipment/NativeAegisDiscovery.class',
            'addon/build/classes/java/main/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.class',
            compiled_prefix+'NativeSocietyGodAcquisitionGameTests.class',
            compiled_prefix+'NativeSocietyNpcAegisAcquisitionGameTests.class',
            compiled_prefix+'NativeNpcAbilitySpawnObservation.class',
            compiled_prefix+'NativeNpcAbilitySpawnObservation$Listener.class',
            compiled_prefix+'NativeNpcAbilitySpawnObservation$Scope.class',
            compiled_prefix+'NativeNpcAbilitySpawnObservation$Call.class',
            compiled_prefix+'mixin/NativeNpcSummonSpawnObservationMixin.class',
            compiled_prefix+'mixin/NativeNpcRallySpawnObservationMixin.class',
            compiled_prefix+'mixin/DiagnosticGameTestFilterMixin.class',
        }
        manifest={'schema':1,'fresh_world_run':row['fresh_world_run'],'runtime_profile':profile,
                  'source_files':{path:hashlib.sha256(path.encode()).hexdigest() for path in sources},
                  'compiled_files':{path:hashlib.sha256(path.encode()).hexdigest() for path in compiled}}
        (directory/'npc-aegis-acquisition-evidence.json').write_text(json.dumps(row))
        (directory/'npc-aegis-acquisition-source.json').write_text(json.dumps(manifest))
        return manifest

    def test_complete_native_journey_accepts(self):
        row = original_evidence()
        self.assertEqual(verify_evidence(row), row)

    def test_native_party_preparation_requires_complete_closed_receipt(self):
        row = original_evidence(); del row["native_party_class_preparation"]
        with self.assertRaises(ValueError): verify_evidence(row)
        for invalid in (None, [], "eight native profiles"):
            with self.subTest(invalid=invalid):
                row = original_evidence(); row["native_party_class_preparation"] = invalid
                with self.assertRaises(ValueError): verify_evidence(row)
        for key in original_evidence()["native_party_class_preparation"]:
            with self.subTest(missing=key):
                row = original_evidence(); del row["native_party_class_preparation"][key]
                with self.assertRaises(ValueError): verify_evidence(row)
        row = original_evidence(); row["native_party_class_preparation"]["selected_party_classes"] = ["Fighter"] * 8
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_party_preparation_keeps_exact_eight_class_inputs_and_order(self):
        expected = ["Fighter"] * 3 + ["Mage", "Ranger", "Assassin", "Healer", "Tanker"]
        for invalid in (7, 9, 8.0, "8", True):
            with self.subTest(count=invalid):
                row = original_evidence(); row["native_party_class_preparation"]["count"] = invalid
                with self.assertRaises(ValueError): verify_evidence(row)
        for invalid in (None, "Fighter", expected[:-1], expected + ["Fighter"], ["Fighter"] * 8,
                        ["Fighter"] * 6 + ["Mage", "Ranger"], ["Fighter"] * 5 + ["Ranger", "Mage", "Assassin"],
                        ["Fighter"] * 5 + ["mage", "Ranger", "Assassin"], ["Fighter"] * 5 + [None, "Ranger", "Assassin"],
                        ["Fighter"] * 5 + ["Mage", "Ranger", "Assassin"],
                        ["Fighter"] * 3 + ["Mage", "Ranger", "Assassin", "Tanker", "Healer"],
                        ["Fighter"] * 3 + ["Mage", "Ranger", "Assassin", "Healer", "Healer"],
                        ["Fighter"] * 3 + ["mage", "Ranger", "Assassin", "Healer", "Tanker"],
                        ["Fighter"] * 3 + [None, "Ranger", "Assassin", "Healer", "Tanker"]):
            with self.subTest(classes=invalid):
                row = original_evidence(); row["native_party_class_preparation"]["classes"] = invalid
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_party_preparation_requires_declared_policy_and_actual_fighter_finder(self):
        for invalid in (None, "eight_native_s_profiles", "all_fighter_inputs", True):
            with self.subTest(policy=invalid):
                row = original_evidence(); row["native_party_class_preparation"]["policy"] = invalid
                with self.assertRaises(ValueError): verify_evidence(row)
        for invalid in (None, "Mage", "Ranger", "Assassin", "fighter", ["Fighter"], True):
            with self.subTest(finder_class=invalid):
                row = original_evidence(); row["native_party_class_preparation"]["finder_class"] = invalid
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_party_preparation_does_not_invent_native_selected_classes(self):
        row = original_evidence()
        row["nonwinning_helper_ai"]["records"][0]["profile_created_by_fixture"] = False
        self.assertEqual(verify_evidence(row), row)
        self.assertEqual(row["native_party_class_preparation"]["classes"],
                         ["Fighter"] * 3 + ["Mage", "Ranger", "Assassin", "Healer", "Tanker"])

    def test_native_ability_lineage_accepts_early_recursive_and_refused_calls(self):
        row = observed_native_ability_assistance(); verify_evidence(row)
        graph = row["core_player_assistance"]["native_ability_origins"]
        self.assertEqual((graph["rooted_calls"], graph["successful_calls"], graph["failed_calls"]), (3, 2, 1))
        graph["roots"][0]["captured_elapsed_ticks"] = 50
        for record in graph["calls"][:2] + graph["edges"]: record["elapsed_ticks"] = 50
        # Earlier live native ownership does not depend on the later death
        # capture, and actual parent/child calls can share a native tick.
        verify_evidence(row)
        graph["calls"][-1].update(registered_after=True, child_identity_unchanged=False, child_tags_unchanged=False,
                                  child_ability_add=False, child_pending_track=True)
        verify_evidence(row)  # False native returns never create authority.

    def test_native_ability_zero_case_requires_explicit_healthy_complete_observation(self):
        for key in original_evidence()["core_player_assistance"]["native_ability_origins"]:
            row = original_evidence(); del row["core_player_assistance"]["native_ability_origins"][key]
            with self.subTest(missing=key), self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"overflow": True}, {"fault": "scope_missing"}, {"pending_calls": 1}, {"rooted_calls": 1},
                       {"completed_calls": 1}, {"successful_calls": 1}, {"failed_calls": 1}, {"fault": None}):
            row = original_evidence(); row["core_player_assistance"]["native_ability_origins"].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)

    def test_native_ability_limits_and_all_call_edge_accounting_are_mandatory(self):
        for change in ({"root_limit": 65}, {"edge_limit": 129}, {"depth_limit": 33}, {"call_limit": 257},
                       {"rooted_calls": 2}, {"completed_calls": 2}, {"successful_calls": 1}, {"failed_calls": 0},
                       {"pending_calls": 1}, {"overflow": True}, {"fault": "unproved_successful_native_child"},
                       {"policy": "ability_tag_is_authority"}):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["native_ability_origins"].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for group in ("roots", "calls", "edges"):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["native_ability_origins"][group].pop()
            with self.subTest(group=group), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_native_ability_assistance()
        row["core_player_assistance"]["native_ability_origins"]["calls"][2]["edge"] = 2
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_roots_preserve_exact_live_and_completed_authority(self):
        for key in ("registered_before", "alive_before", "instance_incomplete", "encounter_activated", "tracked_before",
                    "unique_marker", "native_spawned", "inside_original_lair", "keep_floor", "same_original_boss"):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["native_ability_origins"]["roots"][0][key] = False
            with self.subTest(key=key), self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"pending_track": True}, {"ability_add": True}, {"encounter_completed": True}, {"committed_witness": 1},
                       {"boss": False}, {"authority": "tags"}, {"captured_elapsed_ticks": 201}, {"marker": "different_marker"}):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["native_ability_origins"]["roots"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"committed_witness": 0}, {"instance_incomplete": True}, {"encounter_completed": False},
                       {"target": str(uuid.uuid4())}, {"marker": "copied_marker"}, {"captured_elapsed_ticks": 698}):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["native_ability_origins"]["roots"][1].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_native_ability_assistance()
        row["core_player_assistance"]["native_ability_origins"]["roots"][1].update(tracked_before=True, encounter_activated=False)
        verify_evidence(row)  # Historical active tracking is already captured.

    def test_native_calls_need_new_registered_children_and_exact_caster_pairing(self):
        for key in ("owner_registered_before", "owner_alive_before", "owner_tags_unchanged", "same_level", "paired",
                    "registered_after", "child_identity_unchanged", "child_tags_unchanged", "child_ability_add"):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["native_ability_origins"]["calls"][0][key] = False
            with self.subTest(key=key), self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"child_registered_before": True}, {"child_pending_track": True}, {"native_result": False},
                       {"owner": str(uuid.uuid4())}, {"owner_type": "slrdungeons:wrong_caster"}, {"callsite": "Fixture.spawn"},
                       {"ability_id": ""}, {"ability_id": "x" * 161}, {"owner_authority": "native_child"}, {"depth": 2}):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["native_ability_origins"]["calls"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for group in ("roots", "calls", "edges"):
            for key in observed_native_ability_assistance()["core_player_assistance"]["native_ability_origins"][group][0]:
                row = observed_native_ability_assistance(); del row["core_player_assistance"]["native_ability_origins"][group][0][key]
                with self.subTest(group=group, missing=key), self.assertRaises(ValueError): verify_evidence(row)

    def test_native_recursive_edges_reject_cycles_wrong_parents_and_identity_reuse(self):
        for change in ({"parent_edge": 2}, {"parent_edge": 0}, {"root": 2}, {"depth": 1}, {"depth": 33},
                       {"owner": str(uuid.uuid4())}, {"owner_authority": "live_tracked"}, {"elapsed_ticks": 199},
                       {"committed_witness": 1}):
            row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
            graph["calls"][1].update(change)
            for key in change.keys() & graph["edges"][1].keys(): graph["edges"][1][key] = change[key]
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for replacement in ("boss", "npc_raid_body", "original_core_drop", "root", "previous_child"):
            row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
            value = (graph["roots"][1]["target"] if replacement == "root" else graph["edges"][0]["child"]
                     if replacement == "previous_child" else row[replacement])
            graph["calls"][1]["child"] = graph["edges"][1]["child"] = value
            with self.subTest(replacement=replacement), self.assertRaises(ValueError): verify_evidence(row)

    def test_native_ability_inputs_cannot_replace_exact_children_with_tags_or_other_edges(self):
        for change in ({"edge": 1}, {"root": 2}, {"same_body_object": False}, {"origin_tags_unchanged": False},
                       {"root_authority_preserved": False}, {"same_loaded_body": False}):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["records"][0]["ability_witness"].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"provenance_kind": "ability_tag"}, {"ability_witness": {}},
                       {"origin_witness": observed_core_player_assistance()["core_player_assistance"]["records"][0]["origin_witness"]}):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["records"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for key, value in (("committed_nonboss_target", True), ("matching_marker", True), ("ability_add", False),
                           ("eligible_native_target", False)):
            row = observed_native_ability_assistance(); row["core_player_assistance"]["records"][0]["guards"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
        graph["roots"][1]["captured_elapsed_ticks"] = 704
        graph["calls"][1]["elapsed_ticks"] = graph["edges"][1]["elapsed_ticks"] = 703
        graph["calls"][2]["elapsed_ticks"] = 704
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_graph_clocks_preserve_original_completion_and_pickup_boundaries(self):
        row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
        capture = row["core_player_assistance"]["committed_origin"]["captured_elapsed_ticks"]
        graph["roots"][0]["captured_elapsed_ticks"] = capture
        for record in graph["calls"][:2] + graph["edges"]: record["elapsed_ticks"] = capture
        graph["roots"][1]["captured_elapsed_ticks"] = graph["calls"][2]["elapsed_ticks"] = row["core_pickup_elapsed_ticks"]
        verify_evidence(row)  # Both original boundaries legitimately share a tick.
        for boundary in ("live_after_completion", "completed_before_capture", "after_pickup"):
            bad = copy.deepcopy(row); g = bad["core_player_assistance"]["native_ability_origins"]
            if boundary == "live_after_completion":
                g["roots"][0]["captured_elapsed_ticks"] = capture + 1
                for record in g["calls"][:2] + g["edges"]: record["elapsed_ticks"] = capture + 1
            else:
                tick = capture - 1 if boundary == "completed_before_capture" else row["core_pickup_elapsed_ticks"] + 1
                g["roots"][1]["captured_elapsed_ticks"] = g["calls"][2]["elapsed_ticks"] = tick
            with self.subTest(boundary=boundary), self.assertRaises(ValueError): verify_evidence(bad)
        row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
        call = copy.deepcopy(graph["calls"][0]); call.update(ordinal=4, elapsed_ticks=702, child=str(uuid.uuid4()),
            native_result=False, registered_after=False, edge=0)
        graph["calls"].append(call); graph.update(rooted_calls=4, completed_calls=4, failed_calls=2)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_roots_are_created_by_their_first_observed_call_without_orphans(self):
        row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
        orphan = copy.deepcopy(graph["roots"][0]); orphan.update(ordinal=3, target=str(uuid.uuid4()), boss=False,
            same_original_boss=False, encounter="r11:lair_adds:lair_adds_wave", marker="lair_2_2")
        graph["roots"].append(orphan)
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
        graph["roots"][1].update(captured_elapsed_ticks=600, authority="live_tracked", committed_witness=0,
                                  instance_incomplete=True, encounter_completed=False, tracked_before=True)
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
        graph["roots"].reverse()
        for index, root in enumerate(graph["roots"], 1): root["ordinal"] = index
        for record in graph["calls"] + graph["edges"]: record["root"] = 3 - record["root"]
        for record in row["core_player_assistance"]["records"]: record["ability_witness"]["root"] = 2
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_lineage_accepts_exact_depth_edge_and_call_limits_without_expansion(self):
        for edge_count, recursive in ((32, True), (128, False)):
            row = observed_native_ability_assistance(); graph = row["core_player_assistance"]["native_ability_origins"]
            first, refused = copy.deepcopy(graph["calls"][0]), copy.deepcopy(graph["calls"][-1])
            calls, edges = [], []
            for index in range(edge_count):
                call = copy.deepcopy(first)
                call.update(ordinal=index+1, edge=index+1, child=str(uuid.uuid5(uuid.NAMESPACE_URL, f"native-bound/{index}")),
                            parent_edge=index if recursive else 0, depth=index+1 if recursive else 1)
                if recursive and index:
                    call.update(owner=calls[-1]["child"], owner_type="slrdungeons:first_draft", owner_authority="native_child")
                calls.append(call)
                edges.append({"ordinal": index+1, "call": index+1, **{key: call[key] for key in
                    ("root", "parent_edge", "depth", "owner", "child", "child_type", "elapsed_ticks")}})
            while len(calls) < 256:
                failed = copy.deepcopy(refused)
                failed.update(ordinal=len(calls)+1, child=str(uuid.uuid5(uuid.NAMESPACE_URL, f"native-failed/{len(calls)}")))
                calls.append(failed)
            graph.update(rooted_calls=256, completed_calls=256, successful_calls=edge_count, failed_calls=256-edge_count,
                         calls=calls, edges=edges)
            for record in row["core_player_assistance"]["records"]:
                record["target"] = calls[edge_count-1]["child"]
                record["ability_witness"]["edge"] = edge_count
                record["npc_before"]["target"] = record["npc_after"]["target"] = record["target"]
                record["attack_event"]["target"] = record["target"]
                for event in record["damage_records"]: event["target"] = record["target"]
            with self.subTest(edge_count=edge_count, recursive=recursive): verify_evidence(row)
            extra = copy.deepcopy(calls[-1]); extra["ordinal"] = 257
            graph["calls"].append(extra); graph.update(rooted_calls=257, completed_calls=257, failed_calls=257-edge_count)
            with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_lineage_accepts_sixty_four_real_roots_but_rejects_a_sixty_fifth(self):
        row = original_evidence(); example = observed_native_ability_assistance()["core_player_assistance"]["native_ability_origins"]
        roots, calls = [], []
        for index in range(64):
            root = copy.deepcopy(example["roots"][0]); root["ordinal"] = index+1
            if index:
                root.update(target=str(uuid.uuid5(uuid.NAMESPACE_URL, f"native-root/{index}")), boss=False, same_original_boss=False,
                            encounter=f"r{index}:lair_adds:lair_adds_wave", marker=f"lair_{index}")
            roots.append(root)
            call = copy.deepcopy(example["calls"][0])
            call.update(ordinal=index+1, root=index+1, owner=root["target"], child=str(uuid.uuid5(uuid.NAMESPACE_URL, f"root-child/{index}")),
                        native_result=False, registered_after=False, edge=0)
            calls.append(call)
        graph = row["core_player_assistance"]["native_ability_origins"]
        graph.update(rooted_calls=64, completed_calls=64, failed_calls=64, roots=roots, calls=calls)
        verify_evidence(row)
        extra = copy.deepcopy(roots[-1]); extra.update(ordinal=65, target=str(uuid.uuid4()))
        graph["roots"].append(extra)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_player_approach_accepts_fallback_and_reachable_moves_then_later_inputs(self):
        row = observed_core_player_approach(); verify_evidence(row)
        first, second = row["core_player_approach"]["moves"]
        self.assertFalse(first["selected_reachable"]); self.assertTrue(second["selected_reachable"])
        self.assertLess(second["elapsed_ticks"], row["core_player_assistance"]["records"][0]["elapsed_ticks"])
        first["line_of_sight"] = False
        verify_evidence(row)
        first["native_range"] = 0.0
        verify_evidence(row)

    def test_player_approach_zero_receipt_and_all_fixed_limits_are_mandatory(self):
        for key in original_evidence()["core_player_approach"]:
            row = original_evidence(); del row["core_player_approach"][key]
            with self.subTest(missing=key), self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"policy": "teleport_to_core"}, {"directions": 9}, {"radii": [1.5, 4.0]}, {"floor_levels": 15},
                       {"candidate_limit": 225}, {"move_limit": 257}, {"search_limit": 4001}, {"custody_tick_limit": 4001},
                       {"searches": 1}, {"unavailable": 1}, {"deferred": 1}, {"max_candidates_checked": 224},
                       {"observer_only_steps": 1}):
            row = original_evidence(); row["core_player_approach"].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        row = original_evidence(); row["core_player_approach"].update(searches=3, unavailable=1, deferred=2, max_candidates_checked=224)
        verify_evidence(row)

    def test_player_approach_searches_and_moves_cannot_escape_original_custody(self):
        for change in ({"searches": 2}, {"unavailable": 2}, {"deferred": 1}, {"observer_only_steps": 1},
                       {"max_candidates_checked": 223}):
            row = observed_core_player_approach(); row["core_player_approach"].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"ordinal": 2}, {"elapsed_ticks": 700, "custody_elapsed_ticks": 0},
                       {"elapsed_ticks": 800, "custody_elapsed_ticks": 100}, {"custody_elapsed_ticks": 2},
                       {"search_ordinal": 2}, {"navigation_step": 0}, {"observer_step": 2}):
            row = observed_core_player_approach(); row["core_player_approach"]["moves"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_approach()
        row["core_player_approach"].update(searches=99, unavailable=97)
        row["core_observer_retreat"].update(searches=1, unavailable=1, max_candidates_checked=112)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_player_approach_geometry_and_search_selection_are_recomputed(self):
        for change in ({"direction": 1}, {"direction": 8}, {"radius_index": 0}, {"floor_depth": 3},
                       {"candidates_checked": 223}, {"before_eye_to_box_distance_squared": 0},
                       {"after_eye_to_box_distance_squared": 0}, {"selected_reachable": True},
                       {"reachable_candidate_found": True}, {"native_range": 64.01}, {"loaded_sight": False}):
            row = observed_core_player_approach(); row["core_player_approach"]["moves"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for key in ("player_before", "player_after"):
            row = observed_core_player_approach(); row["core_player_approach"]["moves"][0][key]["bounds"][3] += .1
            with self.subTest(key=key), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_approach(); row["maximum_player_navigation_step"] = 2.9
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_approach(); row["core_player_approach"]["moves"][1]["line_of_sight"] = False
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_player_approach_preserves_original_native_bodies_and_delayed_core(self):
        for key in ("player", "npc_body", "core", "instance", "target"):
            row = observed_core_player_approach(); row["core_player_approach"]["moves"][0][key] = str(uuid.uuid4())
            with self.subTest(key=key), self.assertRaises(ValueError): verify_evidence(row)
        for state, key, value in (("npc_after", "health", 201), ("npc_after", "path_next_node", 3),
                                  ("npc_after", "no_ai", True), ("core_after", "age", 2),
                                  ("core_after", "pickup_delay", 0), ("target_after", "health", 999)):
            row = observed_core_player_approach(); row["core_player_approach"]["moves"][0][state][key] = value
            with self.subTest(state=state, key=key), self.assertRaises(ValueError): verify_evidence(row)
        for key in ("same_loaded_originals", "npc_path_reference_unchanged", "core_metadata_unchanged", "target_metadata_unchanged",
                    "exact_current_target", "supported", "collision_free", "loaded_footprint", "column_clear",
                    "separate_from_npc", "inside_original_lair"):
            row = observed_core_player_approach(); row["core_player_approach"]["moves"][0][key] = False
            with self.subTest(key=key), self.assertRaises(ValueError): verify_evidence(row)

    def test_player_approach_and_attack_cannot_share_ticks_hide_steps_or_reuse_dead_targets(self):
        for change in ({"navigation_steps_before": 21, "navigation_steps_after": 21},
                       {"elapsed_ticks": 703, "custody_elapsed_ticks": 3}):
            row = observed_core_player_approach(); row["core_player_assistance"]["records"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_approach(); row["core_observer_retreat"]["observer_only_steps"] = 0
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_approach(); first = row["core_player_assistance"]["records"][0]
        first.update(elapsed_ticks=702, custody_elapsed_ticks=2, navigation_steps_before=21, navigation_steps_after=21)
        first["target_after"].update(alive=False, health=0)
        row["core_player_assistance"].update(attempts=1, attack_events=1, canceled_inputs=0, damage_events=1,
                                             attributed_damage=50.0, target_deaths=1, records=[first])
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_retreat_approach_and_inputs_share_contiguous_observer_steps_and_exclusive_ticks(self):
        row = observed_core_player_approach()
        retreat = copy.deepcopy(observed_core_observer_retreat()["core_observer_retreat"]["moves"][1])
        retreat.update(search_ordinal=1, navigation_step=23, observer_step=3)
        row["core_observer_retreat"].update(searches=1, unavailable=0, deferred=0, max_candidates_checked=112,
                                             observer_only_steps=3, moves=[retreat])
        for record in row["core_player_assistance"]["records"][1:]:
            record.update(navigation_steps_before=23, navigation_steps_after=23)
        verify_evidence(row)
        for counter in ("observer_step", "navigation_step"):
            bad = copy.deepcopy(row); bad["core_observer_retreat"]["moves"][0][counter] = 1
            with self.subTest(counter=counter), self.assertRaises(ValueError): verify_evidence(bad)
        # Each individual search sequence fits five ticks, but claiming both
        # sequences before the same deadline would require extra native ticks.
        row["core_observer_retreat"].update(searches=5, unavailable=4)
        row["core_observer_retreat"]["moves"][0]["search_ordinal"] = 5
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_approach()
        row["core_player_approach"].update(searches=95, unavailable=93)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_accepts_actual_canceled_zero_and_overkill_outcomes(self):
        row = observed_core_player_assistance()
        self.assertEqual(verify_evidence(row), row)
        receipt = row["core_player_assistance"]
        self.assertEqual((receipt["attempts"], receipt["attack_events"], receipt["damage_events"]), (5, 5, 3))
        self.assertEqual(receipt["records"][1]["damage_records"], [])
        self.assertEqual(receipt["records"][2]["damage_records"], [])
        self.assertEqual(receipt["records"][3]["damage_records"][0]["amount"], 0)
        last = receipt["records"][-1]
        self.assertGreater(last["damage_records"][0]["amount"], last["target_before"]["health"])
        row = observed_core_player_assistance(); first = row["core_player_assistance"]["records"][0]
        first["player_before"]["attack_damage"] = first["player_after"]["attack_damage"] = 0.0
        first["damage_records"] = []
        first["target_after"]["health"] = first["target_before"]["health"]
        row["core_player_assistance"].update(damage_events=2, attributed_damage=1500.0)
        self.assertEqual(verify_evidence(row), row)

    def test_stationary_assistance_observes_native_callbacks_without_snapshot_restoration(self):
        row = observed_core_player_assistance()
        first, canceled, _, _, last = row["core_player_assistance"]["records"]
        first["player_after"].update(velocity=[.25, .01, -.3], attack_damage=240.0, attack_speed=8.0, attack_delay=2.5)
        first["player_after"]["primary_stats"]["strength"] = 3015
        for record in row["core_player_assistance"]["records"][1:]:
            for side in ("player_before", "player_after"):
                record[side]["primary_stats"]["strength"] = 3015
        first["npc_after"].update(health=190.0, target="none", target_alive=False,
                                   path_next_node=7, path_target=[4257, 98, 4090], velocity=[.3, -.08, .1])
        first["target_after"]["health"] = 975.0  # Native healing need not equal the damage-container amount.
        callback_damage = copy.deepcopy(first["damage_records"][0]); callback_damage["amount"] = 3.0
        canceled["damage_records"] = [callback_damage]
        row["core_player_assistance"].update(damage_events=4, attributed_damage=1553.0)
        last["npc_after"].update(target="none", target_alive=False, path_node_count=-1, path_next_node=-1, path_target=[])
        last["player_after"].update(attack_damage=0.0, entity_range=0.0)
        self.assertEqual(verify_evidence(row), row)

    def test_stationary_assistance_distinguishes_positive_health_removal_from_death(self):
        row = observed_core_player_assistance()
        last = row["core_player_assistance"]["records"][-1]
        last["target_after"].update(health=125.0, alive=False, removed=True)
        row["core_player_assistance"]["target_deaths"] = 0
        self.assertEqual(verify_evidence(row), row)
        row["core_player_assistance"]["target_deaths"] = 1
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_zero_stationary_inputs_require_explicit_honest_zero_receipt(self):
        row = original_evidence()
        self.assertEqual(verify_evidence(row), row)
        del row["core_player_assistance"]
        with self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"attempts": 1}, {"attack_events": 1}, {"canceled_inputs": 1}, {"damage_events": 1},
                       {"attributed_damage": 1.0e-20}, {"target_deaths": 1}, {"records": [{}]}, {"records": None}):
            with self.subTest(change=change):
                row = original_evidence(); row["core_player_assistance"].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_policy_limits_and_complete_accounting_are_mandatory(self):
        for change in ({"policy": "autonomous_npc_clearing"}, {"attack_limit": 201}, {"minimum_interval_ticks": 19},
                       {"custody_tick_limit": 4001}, {"attempts": True}, {"attempts": 4}, {"attack_events": 4},
                       {"canceled_inputs": 0}, {"damage_events": 4}, {"attributed_damage": 1500.0},
                       {"target_deaths": 0}, {"omitted_attempts": 1}):
            with self.subTest(change=change):
                row = observed_core_player_assistance(); row["core_player_assistance"].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)
        for key in original_evidence()["core_player_assistance"]:
            with self.subTest(missing=key):
                row = original_evidence(); del row["core_player_assistance"][key]
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_uses_original_death_pickup_and_twenty_tick_clocks(self):
        for index, change in ((0, {"ordinal": 0}), (0, {"elapsed_ticks": 700, "custody_elapsed_ticks": 0}),
                              (0, {"elapsed_ticks": 700, "custody_elapsed_ticks": 2}),
                              (0, {"custody_elapsed_ticks": 3}), (0, {"elapsed_ticks": True}),
                              (1, {"ordinal": 1}), (1, {"elapsed_ticks": 721, "custody_elapsed_ticks": 21}),
                              (4, {"elapsed_ticks": 800, "custody_elapsed_ticks": 100}),
                              (4, {"elapsed_ticks": 4700, "custody_elapsed_ticks": 4000})):
            with self.subTest(index=index, change=change):
                row = observed_core_player_assistance(); row["core_player_assistance"]["records"][index].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance()
        row["core_pickup_elapsed_ticks"] = 780
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance()
        row["nonwinning_helper_ai"]["restored_elapsed_ticks"] = 703
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_accepts_two_hundred_inputs_but_never_a_larger_budget(self):
        row = observed_core_player_assistance()
        template = row["core_player_assistance"]["records"][0]
        records = []
        for index in range(200):
            record = copy.deepcopy(template)
            record.update(ordinal=index+1, elapsed_ticks=701+20*index, custody_elapsed_ticks=1+20*index)
            for side in ("core_before", "core_after"):
                record[side].update(age=1+20*index, ticks=1+20*index, pickup_delay=max(0, 9-20*index))
            records.append(record)
        row.update(core_pickup_elapsed_ticks=4699, native_elapsed_ticks=5000)
        row["core_player_assistance"].update(attempts=200, attack_events=200, canceled_inputs=0, damage_events=200,
                                             attributed_damage=10000.0, target_deaths=0, records=records)
        self.assertEqual(verify_evidence(row), row)
        self.assertLess(len(json.dumps(row).encode()), 2 * 1024 * 1024)
        row["core_player_assistance"]["attempts"] = 201
        row["core_player_assistance"]["records"].append(copy.deepcopy(records[-1]))
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_preserves_original_identities_and_nonboss_target_provenance(self):
        for key in ("player", "npc_body", "finder", "original_boss", "core", "instance"):
            with self.subTest(identity=key):
                row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0][key] = str(uuid.uuid4())
                with self.assertRaises(ValueError): verify_evidence(row)
        for target_key in ("boss", "native_player_participant", "npc_raid_body", "npc_profile", "original_core_drop"):
            with self.subTest(target=target_key):
                row = observed_core_player_assistance(); record = row["core_player_assistance"]["records"][0]
                target = row[target_key]
                record["target"] = record["npc_before"]["target"] = record["npc_after"]["target"] = target
                record["attack_event"]["target"] = record["damage_records"][0]["target"] = target
                with self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"encounter": "boss_0"}, {"encounter": ""}, {"marker": ""},
                       {"target_type": "minecraft:player"}, {"target_type": "slrdungeons:"},
                       {"target": "00000000-0000-0000-0000-000000000000"}):
            with self.subTest(provenance=change):
                row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance()
        row["core_player_assistance"]["records"][1]["marker"] = "different_committed_marker"
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance()
        row["core_player_assistance"]["records"][0]["npc_before"]["target"] = "none"
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_requires_each_native_tracked_and_safety_guard(self):
        first = observed_core_player_assistance()["core_player_assistance"]["records"][0]
        for key, value in first["guards"].items():
            for invalid in (not value, int(value), None):
                with self.subTest(guard=key, invalid=invalid):
                    row = observed_core_player_assistance()
                    row["core_player_assistance"]["records"][0]["guards"][key] = invalid
                    with self.assertRaises(ValueError): verify_evidence(row)
        for key in first:
            with self.subTest(missing=key):
                row = observed_core_player_assistance(); del row["core_player_assistance"]["records"][0][key]
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_uses_strict_native_eye_to_box_reach_and_full_cooldown(self):
        for change in ({"attack_scale": .999}, {"attack_scale": True}, {"attack_delay": 0.0},
                       {"attack_delay": 4.0}, {"attack_speed": 0.0}, {"entity_range": 0.0}, {"entity_range": 65.0},
                       {"eye": [4253.0, 105.0, 4092.0]}, {"eye": [4254.0, 99.62, 4092.0]}):
            with self.subTest(change=change):
                row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0]["player_before"].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)
        for distance in (-1, .26, float("nan"), True):
            row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0]["eye_to_target_box_distance_squared"] = distance
            with self.subTest(distance=distance), self.assertRaises(ValueError): verify_evidence(row)
        for edge, accepted in ((2.9, True), (3.0, False)):
            row = observed_core_player_assistance(); record = row["core_player_assistance"]["records"][0]
            record["target_before"]["position"][0] = 4253.0 + edge + .9
            record["target_before"]["bounds"][0] = 4253.0 + edge
            record["target_before"]["bounds"][3] = 4253.0 + edge + 1.8
            record["eye_to_target_box_distance_squared"] = edge * edge
            if accepted:
                # The target's center is beyond three blocks, but its real box is in reach.
                self.assertEqual(verify_evidence(row), row)
            else:
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_cannot_move_or_hide_original_observer_steps(self):
        for change in ({"navigation_steps_after": 21}, {"navigation_steps_before": 71, "navigation_steps_after": 71}):
            row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance(); after = row["core_player_assistance"]["records"][0]["player_after"]
        after["position"][0] += .01; after["eye"][0] += .01
        after["bounds"][0] += .01; after["bounds"][3] += .01
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance()
        row["core_observer_retreat"] = observed_core_observer_retreat()["core_observer_retreat"]
        with self.assertRaises(ValueError): verify_evidence(row)  # Same-tick retreat and attack are forbidden.
        for record in row["core_player_assistance"]["records"]:
            record["elapsed_ticks"] += 4; record["custody_elapsed_ticks"] += 4
        with self.assertRaises(ValueError): verify_evidence(row)  # Both earlier real moves must be in the counter.
        for record in row["core_player_assistance"]["records"]:
            record.update(navigation_steps_before=21, navigation_steps_after=21)
        self.assertEqual(verify_evidence(row), row)
        row["core_player_assistance"]["records"][1].update(navigation_steps_before=20, navigation_steps_after=20)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_recomputes_core_column_body_separation_and_room(self):
        row = observed_core_player_assistance(); record = row["core_player_assistance"]["records"][0]
        for side in ("npc_before", "npc_after"):
            record[side]["position"] = copy.deepcopy(record["player_before"]["position"])
            record[side]["bounds"] = copy.deepcopy(record["player_before"]["bounds"])
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance(); record = row["core_player_assistance"]["records"][0]
        for side in ("core_before", "core_after"):
            record[side]["position"] = [4253.0, 105.0, 4092.0]
            record[side]["bounds"] = [4252.875, 105.0, 4091.875, 4253.125, 105.25, 4092.125]
        with self.assertRaises(ValueError): verify_evidence(row)  # Vertical separation cannot protect a falling core.
        row = observed_core_player_assistance()
        row["core_observer_retreat"]["lair_max"][0] = 4253
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance(); record = row["core_player_assistance"]["records"][0]
        for side in ("player_before", "player_after"):
            record[side]["bounds"][0] = 4220; record[side]["bounds"][3] = 4286
        with self.assertRaises(ValueError): verify_evidence(row)
        for side in ("npc_before", "core_before"):
            row = observed_core_player_assistance(); record = row["core_player_assistance"]["records"][0]
            record[side]["position"][0] -= 100
            record[side]["bounds"][0] -= 100; record[side]["bounds"][3] -= 100
            if side == "core_before":
                record["core_after"] = copy.deepcopy(record["core_before"])
            with self.subTest(outside_original_lair=side), self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_keeps_original_core_state_and_initial_primary_setup(self):
        for change in ({"age": 3}, {"ticks": 3}, {"pickup_delay": 0}, {"count": 2},
                       {"stack_matches_original": False}, {"velocity": [0, 0, 0]}):
            row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0]["core_after"].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for key in ("level", "strength", "vitality", "intelligence", "speed", "perception"):
            row = observed_core_player_assistance(); record = row["core_player_assistance"]["records"][0]
            record["player_before"]["primary_stats"][key] += 1
            with self.subTest(stat=key), self.assertRaises(ValueError): verify_evidence(row)
            record["original_player_stats"][key] += 1
            with self.subTest(configured_stat=key), self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_requires_authentic_complete_attack_events(self):
        for change in ({"count": 0}, {"count": 2}, {"count": True}, {"actor": str(uuid.uuid4())},
                       {"target": str(uuid.uuid4())}, {"native_player_attack_frame": False}, {"canceled": 0},
                       {"health_delta_proof": True}):
            row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0]["attack_event"].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance(); del row["core_player_assistance"]["records"][0]["attack_event"]["canceled"]
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_counts_only_complete_direct_player_damage_events(self):
        for change in ({"source": str(uuid.uuid4())}, {"direct_source": "none"}, {"direct_source": str(uuid.uuid4())},
                       {"target": str(uuid.uuid4())}, {"damage_type": "minecraft:mob_attack"}, {"damage_type": "arbitrary"},
                       {"native_player_attack_frame": False}, {"amount": -1}, {"amount": True},
                       {"amount": float("nan")}, {"amount": float("inf")}, {"amount": 1e300}, {"invented": True}):
            row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0]["damage_records"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance(); record = row["core_player_assistance"]["records"][0]
        record["damage_records"] *= 9
        row["core_player_assistance"].update(damage_events=11, attributed_damage=1950.0)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_stationary_assistance_rejects_malformed_state_and_reused_dead_targets(self):
        for side, change in (("player_before", {"position": [4253, 98]}),
                             ("player_after", {"bounds": [0, 0, 0, 0, 0, 0]}),
                             ("npc_before", {"target_alive": False}), ("npc_after", {"target_alive": 1}),
                             ("npc_before", {"no_ai": True}), ("npc_after", {"no_ai": True}),
                             ("npc_after", {"path_node_count": -1}), ("target_before", {"health": 0}),
                             ("target_before", {"removed": True}), ("target_after", {"health": -1}),
                             ("target_after", {"alive": 1}), ("core_before", {"ticks": 703}),
                             ("player_after", {"velocity": [float("nan"), 0, 0]})):
            row = observed_core_player_assistance(); row["core_player_assistance"]["records"][0][side].update(change)
            with self.subTest(side=side, change=change), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance()
        row["core_player_assistance"]["records"][0]["target_after"].update(health=0, alive=False)
        row["core_player_assistance"]["target_deaths"] = 2
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_committed_origin_preserves_truthful_completed_tracking_and_empty_capture(self):
        row = original_evidence()
        self.assertEqual(row["core_player_assistance"]["committed_origin"]["witnesses"], [])
        self.assertEqual(verify_evidence(row), row)
        row = observed_core_player_assistance()
        row["core_player_assistance"]["committed_origin"]["captured_elapsed_ticks"] = 700
        self.assertEqual(verify_evidence(row), row)
        # Current tracker membership is observed honestly. The immutable exact
        # native body witness supplies authority after KEEP_FLOOR completion.
        for record in row["core_player_assistance"]["records"]:
            record["origin_witness"]["currently_tracked"] = True
        self.assertEqual(verify_evidence(row), row)
        row["core_player_assistance"]["committed_origin"]["witnesses"] = []
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_committed_origin_requires_exact_final_death_identity_timing_and_scan_bounds(self):
        for change in ({"policy": "native_tags_after_completion"}, {"witness_limit": 65}, {"encounter_scan_limit": 65},
                       {"tracked_scan_limit": 257}, {"captures": 0}, {"captures": 2}, {"captures": True},
                       {"captured_elapsed_ticks": 120}, {"captured_elapsed_ticks": 701}, {"captured_elapsed_ticks": True},
                       {"event_damage_type": "minecraft:player_attack"}, {"same_final_death_event": False},
                       {"instance_incomplete_at_capture": False}, {"keep_floor_at_capture": False}, {"overflow": True},
                       {"encounters_checked": 65}, {"encounters_checked": 0}, {"tracked_bodies_checked": 257},
                       {"tracked_bodies_checked": 0}, {"witnesses": None}, {"omitted_witnesses": 1}):
            with self.subTest(change=change):
                row = observed_core_player_assistance(); row["core_player_assistance"]["committed_origin"].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)
        for key in ("original_boss", "npc_body", "event_source", "event_direct_source", "instance"):
            row = observed_core_player_assistance()
            row["core_player_assistance"]["committed_origin"][key] = str(uuid.uuid4())
            with self.subTest(identity=key), self.assertRaises(ValueError): verify_evidence(row)
        for key in original_evidence()["core_player_assistance"]["committed_origin"]:
            row = original_evidence(); del row["core_player_assistance"]["committed_origin"][key]
            with self.subTest(missing=key), self.assertRaises(ValueError): verify_evidence(row)
        row = original_evidence(); row["core_player_assistance"]["committed_origin"]["overflow"] = True
        with self.assertRaises(ValueError): verify_evidence(row)  # No-input routes cannot hide truncated capture work.

    def test_committed_origin_requires_actual_unique_loaded_tracked_nonboss_body_witnesses(self):
        witness = observed_core_player_assistance()["core_player_assistance"]["committed_origin"]["witnesses"][0]
        for key, value in witness.items():
            if type(value) is bool:
                for invalid in (not value, int(value), None):
                    row = observed_core_player_assistance()
                    row["core_player_assistance"]["committed_origin"]["witnesses"][0][key] = invalid
                    with self.subTest(flag=key, invalid=invalid), self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"ordinal": 0}, {"ordinal": 2}, {"ordinal": True}, {"instance": str(uuid.uuid4())},
                       {"target": original_evidence()["boss"]}, {"target": original_evidence()["npc_raid_body"]},
                       {"target_type": "minecraft:player"}, {"encounter": "boss_0"}, {"marker": ""}):
            row = observed_core_player_assistance(); row["core_player_assistance"]["committed_origin"]["witnesses"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)
        for key in witness:
            row = observed_core_player_assistance(); del row["core_player_assistance"]["committed_origin"]["witnesses"][0][key]
            with self.subTest(missing=key), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance(); origin = row["core_player_assistance"]["committed_origin"]
        duplicate = copy.deepcopy(origin["witnesses"][0]); duplicate["ordinal"] = 2
        origin["witnesses"].append(duplicate)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_committed_origin_binding_rejects_tag_only_body_owner_and_event_substitution(self):
        binding = observed_core_player_assistance()["core_player_assistance"]["records"][0]["origin_witness"]
        for key, value in binding.items():
            invalids = (0, 2, True) if key == "ordinal" else (0, "false", None) if key == "currently_tracked" else (False, 1, None)
            for invalid in invalids:
                row = observed_core_player_assistance()
                row["core_player_assistance"]["records"][0]["origin_witness"][key] = invalid
                with self.subTest(key=key, invalid=invalid), self.assertRaises(ValueError): verify_evidence(row)
        for key in ("target", "target_type", "instance", "encounter", "marker"):
            row = observed_core_player_assistance(); origin = row["core_player_assistance"]["committed_origin"]
            replacement = {"target": str(uuid.uuid4()), "target_type": "slrdungeons:unnamed_thing",
                           "instance": str(uuid.uuid4()), "encounter": "r11:lair_adds:lair_adds_wave", "marker": "lair_0_0"}[key]
            origin["witnesses"][0][key] = replacement
            with self.subTest(binding=key), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance()
        row["core_player_assistance"]["records"][0]["origin_witness"].update(same_body_object=False, currently_tracked=True)
        with self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_player_assistance()
        row["core_player_assistance"]["policy"] = "stationary_original_player_melee_current_tracked_nonboss"
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_committed_origin_accepts_complete_sixty_four_body_bound_and_rejects_overflow(self):
        template = observed_core_player_assistance()["core_player_assistance"]["committed_origin"]["witnesses"][0]
        row = original_evidence(); origin = row["core_player_assistance"]["committed_origin"]
        for index in range(64):
            witness = copy.deepcopy(template)
            witness.update(ordinal=index+1, target=str(uuid.uuid5(uuid.NAMESPACE_URL, "huntersgates:committed-witness/"+str(index))))
            origin["witnesses"].append(witness)
        origin.update(encounters_checked=2, tracked_bodies_checked=64)
        self.assertEqual(verify_evidence(row), row)
        extra = copy.deepcopy(template)
        extra.update(ordinal=65, target=str(uuid.uuid4()))
        origin["witnesses"].append(extra); origin["tracked_bodies_checked"] = 65
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_complete_observer_moves_accept_without_freezing_time_between_them(self):
        row = observed_core_observer_retreat()
        first, second = row["core_observer_retreat"]["moves"]
        self.assertNotEqual(first["core_after"], second["core_before"])
        second["npc_before"]["path_next_node"] = second["npc_after"]["path_next_node"] = 3
        second["npc_before"]["target_alive"] = second["npc_after"]["target_alive"] = False
        self.assertEqual(verify_evidence(row), row)
        # A completed/truncated native Path may already be beyond its node list;
        # the receipt proves it unchanged rather than demanding a path repair.
        second["npc_before"]["path_next_node"] = second["npc_after"]["path_next_node"] = 5
        self.assertEqual(verify_evidence(row), row)

    def test_zero_observer_moves_require_no_invented_witness(self):
        row = original_evidence()
        self.assertEqual(verify_evidence(row), row)
        # Native collection can finish after failed/deferred geometry searches,
        # without any successful observer movement to invent or require.
        row["core_observer_retreat"].update(searches=3, unavailable=1, deferred=2, max_candidates_checked=112)
        self.assertEqual(verify_evidence(row), row)
        for change in ({"observer_only_steps": 1}, {"moves": [{}]}, {"max_candidates_checked": 0}):
            with self.subTest(change=change):
                bad = copy.deepcopy(row); bad["core_observer_retreat"].update(change)
                with self.assertRaises(ValueError): verify_evidence(bad)

    def test_observer_receipt_is_mandatory_and_search_contract_cannot_expand(self):
        row = original_evidence(); del row["core_observer_retreat"]
        with self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"policy": "move_core_or_helper"}, {"columns": 9}, {"floor_levels": 15}, {"candidate_limit": 113},
                       {"original_npc_pickup_slots": 40}, {"custody_tick_limit": 4001}, {"horizontal_margin": .49},
                       {"columns": True}, {"horizontal_margin": True}, {"moves": None}, {"extra_budget": 1}):
            with self.subTest(change=change):
                row = original_evidence(); row["core_observer_retreat"].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_observer_search_accounting_cannot_omit_duplicate_or_invent_moves(self):
        for change in ({"searches": 4}, {"searches": 6}, {"searches": 100}, {"searches": True},
                       {"unavailable": -1}, {"unavailable": 2}, {"deferred": 3}, {"deferred": False},
                       {"observer_only_steps": 1}, {"observer_only_steps": 3}, {"max_candidates_checked": 111}):
            with self.subTest(change=change):
                row = observed_core_observer_retreat(); row["core_observer_retreat"].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)
        for remove in (False, True):
            row = observed_core_observer_retreat(); observed = row["core_observer_retreat"]
            if remove: observed["moves"].pop()
            else: observed["moves"].append(copy.deepcopy(observed["moves"][-1]))
            with self.subTest(remove=remove), self.assertRaises(ValueError): verify_evidence(row)
        row = original_evidence(); row["core_observer_retreat"]["max_candidates_checked"] = 112
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_observer_move_requires_original_ids_and_observed_guards(self):
        for key in ("player", "npc_body", "core", "instance"):
            row = observed_core_observer_retreat()
            row["core_observer_retreat"]["moves"][0][key] = str(uuid.uuid4())
            with self.subTest(identity=key), self.assertRaises(ValueError): verify_evidence(row)
        for key in ("same_loaded_originals", "npc_path_reference_unchanged", "core_metadata_unchanged", "supported",
                    "collision_free", "loaded_footprint", "column_clear", "separate_from_npc"):
            for value in (False, 1, None):
                row = observed_core_observer_retreat(); row["core_observer_retreat"]["moves"][0][key] = value
                with self.subTest(guard=key, value=value), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_observer_retreat()
        move = row["core_observer_retreat"]["moves"][0]
        move["npc_path_unchanged"] = move.pop("npc_path_reference_unchanged")
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_observer_clock_and_ordinals_cannot_escape_original_custody(self):
        for change in ({"elapsed_ticks": 700}, {"elapsed_ticks": 800}, {"elapsed_ticks": 1601},
                       {"custody_elapsed_ticks": 1}, {"custody_elapsed_ticks": 4000}, {"elapsed_ticks": True},
                       {"search_ordinal": 0}, {"search_ordinal": 3}, {"search_ordinal": 6},
                       {"navigation_step": 0}, {"navigation_step": 71}, {"navigation_step": True}):
            with self.subTest(change=change):
                row = observed_core_observer_retreat(); row["core_observer_retreat"]["moves"][0].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)
        for key in ("elapsed_ticks", "search_ordinal", "navigation_step"):
            row = observed_core_observer_retreat(); first, second = row["core_observer_retreat"]["moves"]
            second[key] = first[key]
            with self.subTest(repeated=key), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_observer_retreat()
        row["core_observer_retreat"]["moves"][1].update(elapsed_ticks=799, custody_elapsed_ticks=99, search_ordinal=4)
        with self.assertRaises(ValueError): verify_evidence(row)  # No later tick for the fifth declared search.
        row = original_evidence(); row["core_pickup_elapsed_ticks"] = 1601
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_observer_candidates_and_original_room_are_recomputed(self):
        for change in ({"column": -1}, {"column": 8}, {"column": 1}, {"floor_depth": -1},
                       {"floor_depth": 14}, {"floor_depth": 0}, {"candidates_checked": 111},
                       {"candidates_checked": 113}, {"floor_depth": True}):
            with self.subTest(change=change):
                row = observed_core_observer_retreat(); row["core_observer_retreat"]["moves"][0].update(change)
                with self.assertRaises(ValueError): verify_evidence(row)
        for change in ({"lair_min": [4254, 96, 4080]}, {"lair_min": [4271, 96, 4080]},
                       {"lair_min": [4240.0, 96, 4080]}, {"lair_max": [4270, 97, 4110]}):
            row = observed_core_observer_retreat(); row["core_observer_retreat"].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError): verify_evidence(row)

    def test_observer_room_cannot_contradict_the_same_lair_seen_in_combat(self):
        for factory in (observed_geometry_wait, observed_altar_geometry_wait):
            row = factory()
            self.assertEqual(verify_evidence(row), row)
            for key in ("lair_min", "lair_max"):
                bad = copy.deepcopy(row); bad["core_observer_retreat"][key][0] += 1
                with self.subTest(factory=factory.__name__, bound=key):
                    with self.assertRaisesRegex(ValueError, "same original lair bounds"):
                        verify_evidence(bad)

    def test_observer_movement_limit_and_player_box_cannot_be_forged(self):
        for before in ([4248.0, 98.0, 4092.3], [4253.0, 98.0, 4092.3]):
            row = observed_core_observer_retreat(); move = row["core_observer_retreat"]["moves"][0]
            move["player_before"] = before
            x, y, z = before; move["player_box_before"] = [x-.3, y, z-.3, x+.3, y+1.8, z+.3]
            with self.subTest(before=before), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_observer_retreat(); row["maximum_player_navigation_step"] = 2
        with self.assertRaises(ValueError): verify_evidence(row)
        for key in ("player_box_before", "player_box_after"):
            row = observed_core_observer_retreat(); row["core_observer_retreat"]["moves"][0][key][3] += .1
            with self.subTest(box=key), self.assertRaises(ValueError): verify_evidence(row)

    def test_observer_subthreshold_arrival_cannot_claim_an_actual_move(self):
        for displacement, accepted in ((.0001, False), (.001, True)):
            row = observed_core_observer_retreat(); move = row["core_observer_retreat"]["moves"][0]
            x, y, z = move["player_after"]
            move["player_before"] = [x-displacement, y, z]
            move["player_box_before"] = [x-displacement-.3, y, z-.3, x-displacement+.3, y+1.8, z+.3]
            with self.subTest(displacement=displacement):
                if accepted:
                    self.assertEqual(verify_evidence(row), row)
                else:
                    with self.assertRaises(ValueError): verify_evidence(row)

    def test_observer_column_checks_horizontal_geometry_even_if_vertical_gap_is_safe(self):
        row = observed_core_observer_retreat(); move = row["core_observer_retreat"]["moves"][0]
        # A broad but internally consistent player box intersects the original
        # pickup column; the core is still above the player's actual body.
        for key, position_key in (("player_box_before", "player_before"), ("player_box_after", "player_after")):
            x, y, z = move[position_key]; move[key] = [x-2, y, z-2, x+2, y+.5, z+2]
        with self.assertRaisesRegex(ValueError, "horizontal vanilla pickup column"): verify_evidence(row)
        row = observed_core_observer_retreat(); move = row["core_observer_retreat"]["moves"][0]
        move["core_box"][0] += .01
        with self.assertRaisesRegex(ValueError, "exact original item box"): verify_evidence(row)

    def test_observer_cannot_claim_separation_while_overlapping_original_npc(self):
        row = observed_core_observer_retreat(); move = row["core_observer_retreat"]["moves"][0]
        for key in ("npc_before", "npc_after"):
            move[key]["position"] = copy.deepcopy(move["player_after"])
            move[key]["bounds"] = copy.deepcopy(move["player_box_after"])
        with self.assertRaisesRegex(ValueError, "overlaps the unchanged original NPC"): verify_evidence(row)

    def test_observer_move_cannot_change_native_npc_or_original_core_state(self):
        changes = {
            "npc_after": {"position": [4249.1, 98.0, 4090.0], "velocity": [0, 0, 0], "bounds": [4248.8,98,4089.7,4249.4,99.8,4090.3],
                          "target": str(uuid.uuid4()), "target_alive": False, "no_ai": True, "health": 201.0,
                          "path_node_count": 5, "path_next_node": 3, "path_target": [4255,98,4090]},
            "core_after": {"position": [4250.1, 99.2, 4092.3], "velocity": [0, 0, 0], "bounds": [4250,99.2,4092.175,4250.25,99.45,4092.425],
                           "age": 6, "ticks": 6, "pickup_delay": 0, "count": 2, "stack_matches_original": False},
        }
        for snapshot, fields in changes.items():
            for key, value in fields.items():
                with self.subTest(snapshot=snapshot, field=key):
                    row = observed_core_observer_retreat(); row["core_observer_retreat"]["moves"][0][snapshot][key] = value
                    with self.assertRaises(ValueError): verify_evidence(row)

    def test_observer_snapshots_need_typed_finite_complete_native_values(self):
        for key in ("player_before", "player_after", "player_box_before", "player_box_after", "core_box"):
            for value in ([], [True] * (6 if "box" in key else 3), [float("nan")] * (6 if "box" in key else 3)):
                row = observed_core_observer_retreat(); row["core_observer_retreat"]["moves"][0][key] = value
                with self.subTest(key=key, value=value), self.assertRaises(ValueError): verify_evidence(row)
        for snapshot, changes in (("npc", {"target_alive": 1, "no_ai": 0, "health": float("inf"),
                                          "path_node_count": True, "path_next_node": -1, "path_target": [1.0,2,3],
                                          "target": "replacement"}),
                                  ("core", {"age": -1, "ticks": 703, "pickup_delay": -1, "count": True,
                                           "stack_matches_original": 1, "velocity": [0, float("nan"), 0]})):
            for key, value in changes.items():
                row = observed_core_observer_retreat(); move = row["core_observer_retreat"]["moves"][0]
                for suffix in ("before", "after"): move[snapshot + "_" + suffix][key] = value
                with self.subTest(snapshot=snapshot, key=key), self.assertRaises(ValueError): verify_evidence(row)
        row = observed_core_observer_retreat()
        for key in ("npc_before", "npc_after"):
            row["core_observer_retreat"]["moves"][0][key].update(target="none", target_alive=False,
                path_node_count=-1, path_next_node=-1, path_target=[])
        self.assertEqual(verify_evidence(row), row)
        row["core_observer_retreat"]["moves"][0]["npc_before"]["path_target"] = [1, 2, 3]
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_originally_disabled_helper_restores_true_instead_of_enabling_ai(self):
        row = original_evidence()
        helper = row["nonwinning_helper_ai"]["records"][0]
        helper.update(prior_no_ai=True, after_restore_no_ai=True)
        self.assertEqual(verify_evidence(row), row)
        helper["after_restore_no_ai"] = False
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_native_selected_canonical_population_helper_is_disclosed_without_replacement(self):
        row = original_evidence()
        helper = row["nonwinning_helper_ai"]["records"][0]
        helper["profile_created_by_fixture"] = False
        self.assertEqual(verify_evidence(row), row)
        for invalid in (None, 0, "false"):
            helper["profile_created_by_fixture"] = invalid
            with self.subTest(invalid=invalid), self.assertRaises(ValueError): verify_evidence(row)

    def test_unavailable_or_changed_originals_are_observed_without_an_ai_write(self):
        for key, result in (("same_loaded_original", "original_unavailable"),
                            ("canonical_profile", "canonical_identity_changed"),
                            ("original_party", "canonical_identity_changed"),
                            ("unique_original_roster_row", "canonical_identity_changed")):
            with self.subTest(key=key):
                row = original_evidence()
                helper = row["nonwinning_helper_ai"]["records"][0]
                helper.update({key: False, "result": result, "after_restore_no_ai": True})
                self.assertEqual(verify_evidence(row), row)
                helper["after_restore_no_ai"] = False
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_restoration_requires_declared_boss_scope_and_the_original_death_boundary(self):
        for changed in ({"pause_scope": "always_paused"}, {"restoration_policy": "enable_all_helpers"},
                        {"captured_elapsed_ticks": 121}, {"captured_elapsed_ticks": True},
                        {"verified_death_elapsed_ticks": 120}, {"verified_death_elapsed_ticks": 800},
                        {"restored_elapsed_ticks": 700}, {"restored_elapsed_ticks": 801},
                        {"original_party": original_evidence()["instance"]}):
            with self.subTest(changed=changed):
                row = original_evidence()
                row["nonwinning_helper_ai"].update(changed)
                with self.assertRaises(ValueError): verify_evidence(row)
        row = original_evidence()
        del row["nonwinning_helper_ai"]
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_seven_original_identity_records_cannot_omit_duplicate_or_substitute_actors(self):
        for size in (0, 6, 8):
            row = original_evidence()
            records = row["nonwinning_helper_ai"]["records"]
            row["nonwinning_helper_ai"]["records"] = (records + [copy.deepcopy(records[0])])[:size]
            with self.subTest(size=size), self.assertRaises(ValueError): verify_evidence(row)
        for key in ("body", "profile"):
            for substitute in ("npc_raid_body", "npc_profile", "native_player_participant", "boss", "original_core_drop"):
                row = original_evidence()
                row["nonwinning_helper_ai"]["records"][0][key] = row[substitute]
                with self.subTest(key=key, substitute=substitute), self.assertRaises(ValueError): verify_evidence(row)
            row = original_evidence()
            records = row["nonwinning_helper_ai"]["records"]
            records[1][key] = records[0][key]
            with self.subTest(duplicate=key), self.assertRaises(ValueError): verify_evidence(row)

    def test_restoration_rejects_unproved_identity_and_prior_state_changes(self):
        for changed in ({"alive": False}, {"same_loaded_original": False}, {"canonical_profile": False},
                        {"original_party": False}, {"unique_original_roster_row": False},
                        {"prior_no_ai": True}, {"before_restore_no_ai": False}, {"after_restore_no_ai": True},
                        {"same_loaded_original": 1}, {"prior_no_ai": 0}, {"result": "recreated_original"}):
            with self.subTest(changed=changed):
                row = original_evidence()
                row["nonwinning_helper_ai"]["records"][0].update(changed)
                with self.assertRaises(ValueError): verify_evidence(row)

    def test_retired_control_body_cannot_be_restored_replaced_or_omitted(self):
        row = original_evidence()
        retired = row["nonwinning_helper_ai"]["records"][-1]
        retired.update(alive=True, same_loaded_original=True, before_restore_no_ai=True, result="restored_original_state")
        with self.assertRaises(ValueError): verify_evidence(row)
        row = original_evidence()
        row["nonwinning_helper_ai"]["retired_control_body"] = str(uuid.uuid4())
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_an_all_skipped_receipt_cannot_claim_actual_state_restoration(self):
        row = original_evidence()
        for helper in row["nonwinning_helper_ai"]["records"][:-1]:
            helper.update(same_loaded_original=False, result="original_unavailable", after_restore_no_ai=True)
        with self.assertRaises(ValueError): verify_evidence(row)

    def test_bounded_geometry_waits_disclose_only_observed_native_recoveries(self):
        row = observed_geometry_wait()
        self.assertEqual(verify_evidence(row), row)
        row.update(npc_melee_geometry_recoveries=0, first_melee_geometry_recovery_elapsed_ticks=-1)
        self.assertEqual(verify_evidence(row), row)
        # An encounter with no missing geometry keeps an explicitly empty receipt.
        self.assertEqual(verify_evidence(original_evidence()), original_evidence())

    def test_geometry_waits_cannot_widen_bounds_or_substitute_original_observations(self):
        for changed in ({"npc_melee_geometry_policy":"force boss movement"},
                        {"native_combat_tick_limit":10_001}, {"native_npc_attack_limit":401},
                        {"npc_melee_geometry_unavailable_observations":True},
                        {"npc_melee_geometry_unavailable_observations":10_001},
                        {"npc_melee_geometry_recoveries":4}, {"first_unavailable_melee_geometry":{}},
                        {"first_melee_geometry_recovery_elapsed_ticks":300},
                        {"first_melee_geometry_recovery_elapsed_ticks":1601}):
            with self.subTest(changed=changed):
                row=observed_geometry_wait();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"npc_body":original_evidence()["npc_profile"]},
                        {"boss":original_evidence()["original_source_gate"]}, {"boss_alive":False},
                        {"boss_no_ai":True}, {"npc_body_loaded":False}, {"native_protected":1},
                        {"altar_open":None}, {"elapsed_ticks":119}, {"combat_elapsed_ticks":10_000},
                        {"boss_position":[0.0,float("nan"),0.0]}, {"boss_eye":[1.0,2.0]},
                        {"lair_min":[4341,90,4080]}, {"npc_eye_height":0}, {"candidates":{}}):
            with self.subTest(snapshot=changed):
                row=observed_geometry_wait();row["first_unavailable_melee_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for key,value in (("npc_positions",25),("candidate_pairs",1),("npc_eye_ray_blocked",9),
                          ("player_collision",12),("npc_outside_room",-1)):
            with self.subTest(counter=key,value=value):
                row=observed_geometry_wait();row["first_unavailable_melee_geometry"]["candidates"][key]=value
                with self.assertRaises(ValueError):verify_evidence(row)
        for row in (original_evidence(), observed_geometry_wait()):
            row["npc_melee_geometry_recoveries"]=0
            row["first_melee_geometry_recovery_elapsed_ticks"]=303
            with self.assertRaises(ValueError):verify_evidence(row)
        row=original_evidence();row["first_unavailable_melee_geometry"]=observed_geometry_wait()["first_unavailable_melee_geometry"]
        with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_waits_accept_only_observed_search_recoveries(self):
        row = observed_altar_geometry_wait()
        self.assertEqual(verify_evidence(row), row)
        # Real native phase/window progress can finish the journey without
        # another successful search; no same-altar continuation is fabricated.
        row.update(npc_altar_geometry_recoveries=0, first_altar_geometry_recovery_elapsed_ticks=-1)
        self.assertEqual(verify_evidence(row), row)
        self.assertEqual(verify_evidence(original_evidence()), original_evidence())
        row=observed_altar_geometry_wait()
        row.update(npc_altar_geometry_unavailable_observations=1, npc_altar_geometry_recoveries=0,
                   first_altar_geometry_recovery_elapsed_ticks=-1)
        row["first_unavailable_altar_geometry"]["combat_elapsed_ticks"]=9_999
        row["first_unavailable_altar_geometry"]["elapsed_ticks"]=10_100
        row.update(core_pickup_elapsed_ticks=10_101, native_elapsed_ticks=10_200)
        # Keep this original last-combat-tick control's synthetic death/custody
        # boundary consistent with its later pickup; it needs no retreat move.
        row["nonwinning_helper_ai"].update(verified_death_elapsed_ticks=10_100, restored_elapsed_ticks=10_101)
        self.assertEqual(verify_evidence(row), row)

    def test_altar_receipt_fields_are_mandatory_even_without_a_wait(self):
        fields=("npc_altar_geometry_policy", "npc_altar_geometry_unavailable_observations",
                "npc_altar_geometry_recoveries", "first_unavailable_altar_geometry",
                "first_altar_geometry_recovery_elapsed_ticks")
        for factory in (original_evidence, observed_altar_geometry_wait):
            for key in fields:
                with self.subTest(factory=factory.__name__, missing=key):
                    row=factory();row.pop(key)
                    with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"npc_altar_geometry_recoveries":1},
                        {"first_altar_geometry_recovery_elapsed_ticks":306},
                        {"first_unavailable_altar_geometry":observed_altar_geometry_wait()["first_unavailable_altar_geometry"]}):
            with self.subTest(changed=changed):
                row=original_evidence();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_waits_cannot_expand_original_budget_or_invent_recovery_time(self):
        for changed in ({"npc_altar_geometry_policy":"move original altar"},
                        {"native_combat_tick_limit":10_001}, {"native_npc_attack_limit":401},
                        {"npc_altar_geometry_unavailable_observations":True},
                        {"npc_altar_geometry_unavailable_observations":5_001},
                        {"npc_altar_geometry_unavailable_observations":251},
                        {"npc_altar_geometry_recoveries":4}, {"first_unavailable_altar_geometry":{}},
                        {"first_altar_geometry_recovery_elapsed_ticks":300},
                        {"first_altar_geometry_recovery_elapsed_ticks":301},
                        {"first_altar_geometry_recovery_elapsed_ticks":800},
                        {"first_altar_geometry_recovery_elapsed_ticks":1601},
                        {"npc_altar_geometry_recoveries":0, "first_altar_geometry_recovery_elapsed_ticks":306}):
            with self.subTest(changed=changed):
                row=observed_altar_geometry_wait();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"elapsed_ticks":119}, {"elapsed_ticks":800},
                        {"combat_elapsed_ticks":10_000}, {"combat_elapsed_ticks":301}):
            with self.subTest(snapshot=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        row=observed_altar_geometry_wait()
        row.update(core_pickup_elapsed_ticks=10_101, native_elapsed_ticks=10_200,
                   first_altar_geometry_recovery_elapsed_ticks=10_100)
        row["first_unavailable_altar_geometry"].update(elapsed_ticks=10_098, combat_elapsed_ticks=9_998)
        with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_snapshot_keeps_original_live_native_identities_and_window(self):
        first=observed_altar_geometry_wait()["first_unavailable_altar_geometry"]
        for key in first:
            with self.subTest(missing=key):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].pop(key)
                with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"instance":original_evidence()["original_source_gate"]},
                        {"npc_body":original_evidence()["npc_profile"]},
                        {"player":original_evidence()["native_returning_presence"]},
                        {"boss":original_evidence()["original_source_gate"]},
                        {"altar":original_evidence()["boss"]}, {"altar":"replacement"},
                        {"altar_count":0}, {"altar_count":5}, {"altar_index":-1}, {"altar_index":4},
                        {"original_altar":False}, {"altar_loaded":False}, {"altar_removed":True},
                        {"boss_alive":False}, {"boss_no_ai":True}, {"npc_body_loaded":False},
                        {"altar_open":True}, {"native_window_ticks_left":1},
                        {"player_pose":""}, {"npc_eye_height":0}, {"player_eye_height":float("inf")}):
            with self.subTest(snapshot=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)

    def test_altar_candidate_geometry_is_finite_and_all_27_buckets_close(self):
        first=observed_altar_geometry_wait()["first_unavailable_altar_geometry"]
        for key in ("npc_position", "player_position", "boss_position", "altar_position",
                    "npc_eye", "player_eye", "boss_eye", "altar_eye", "lair_min", "lair_max",
                    "npc_bounds", "player_bounds", "boss_bounds", "altar_bounds"):
            for value in ([], [0, 1], [float("nan")] * len(first[key]), [True] * len(first[key])):
                with self.subTest(key=key,value=value):
                    row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"][key]=value
                    with self.assertRaises(ValueError):verify_evidence(row)
        for changed in ({"player_bounds":[1,2,3,1,2,3]}, {"altar_bounds":[2,2,2,1,1,1]},
                        {"lair_min":[4103,96,4246]}, {"lair_min":[4072.0,96,4246]}):
            with self.subTest(snapshot=changed):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"].update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for key,value in (("positions",28), ("outside_room",-1), ("outside_eye_reach",True),
                          ("player_collision",8), ("eye_ray_blocked",10), ("clear",1), ("invented_bucket",0)):
            with self.subTest(counter=key,value=value):
                row=observed_altar_geometry_wait();row["first_unavailable_altar_geometry"]["candidates"][key]=value
                with self.assertRaises(ValueError):verify_evidence(row)
        row=observed_altar_geometry_wait()
        row["first_unavailable_altar_geometry"]["candidates"].update(eye_ray_blocked=10, clear=1)
        with self.assertRaises(ValueError):verify_evidence(row)

    def test_every_native_and_negative_observation_is_required(self):
        for flag in FLAGS:
            with self.subTest(flag=flag):
                row = original_evidence()
                row[flag] = False
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_reward_and_custody_identity_cannot_be_substituted(self):
        for changed in (
            {"npc_system_or_god_access_granted": True}, {"seven_elapsed_gameplay_days": True},
            {"native_resale_cycle_threshold": 1}, {"native_cycle_after": 3}, {"npc_rank": "God"},
            {"fixture_loaded_chunks": 0}, {"fixture_loaded_chunks": 17},
            {"peak_fixture_loaded_chunks": 17}, {"peak_fixture_loaded_chunks": 11},
            {"original_helper_entry_chunks": 5}, {"navigation_tickets_released": -1},
            {"controlled_navigation_steps": 0}, {"maximum_player_navigation_step": 10.0},
            {"helper_survival_control": ""}, {"helper_survival_interventions": 0}, {"helper_survival_damage_types": []},
            {"helper_survival_damage_types": ["mob", "mob"]},
            {"gate_unload_elapsed_ticks": 0}, {"core_pickup_elapsed_ticks": 120},
            {"actual_death_events": 0}, {"actual_drop_events": 2}, {"actual_death_events": True},
            {"native_npc_refusals": 0}, {"actual_player_altar_strikes": 0}, {"native_npc_damage_hits": 0},
            {"native_npc_damage": 0.0}, {"native_npc_damage": float("nan")},
            {"actual_funded_frame_price": 0}, {"final_revision": 2}, {"native_elapsed_ticks": 16_001},
            {"scope": "native_god_acquisition"}, {"world_directory": "gametest-world"}, {"encounter": ""},
            {"inventory_sha256": ""}, {"unique_ledger_sha256": "old-original"},
            {"funded_escrow_sha256": ""}, {"restored_escrow_sha256": ""}, {"npc_ledger_checkpoint_sha256": ""},
        ):
            with self.subTest(changed=changed):
                row = original_evidence()
                row.update(changed)
                with self.assertRaises(ValueError):
                    verify_evidence(row)

        for target, source in (("discovery_finder", "native_player_participant"), ("final_owner", "npc_profile"),
                               ("npc_raid_body", "npc_profile"), ("native_returning_presence", "npc_raid_body"),
                               ("original_core_drop", "original_frame_lot")):
            with self.subTest(target=target):
                row = copy.deepcopy(original_evidence())
                row[target] = row[source]
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_each_intermediate_native_file_must_retain_its_original_bytes(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;self.complete_receipt(directory)
            result,files=verify_run(directory)
            self.assertEqual((result['expected'],result['passed'],len(files)),(1,1,9))
            for name in ('npc-aegis-funded-escrow.nbt','npc-aegis-restored-escrow.nbt','npc-aegis-restored-ledger.dat'):
                with self.subTest(name=name):
                    path=directory/name;original=path.read_bytes();path.unlink()
                    with self.assertRaises(ValueError):verify_run(directory)
                    path.write_bytes(b'substituted checkpoint bytes')
                    with self.assertRaises(ValueError):verify_run(directory)
                    path.write_bytes(original)
            self.assertEqual(verify_run(directory)[0]['passed'],1)

    def test_observer_receipt_keeps_the_original_two_mib_file_limit(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary) / WORLD; self.complete_receipt(directory)
            path = directory / "npc-aegis-acquisition-evidence.json"
            original = path.read_bytes()
            exact_limit = original + b" " * (2 * 1024 * 1024 - len(original))
            path.write_bytes(exact_limit)
            self.assertEqual(verify_run(directory)[0]["passed"], 1)
            path.write_bytes(exact_limit + b" ")
            with self.assertRaisesRegex(ValueError, "oversized original evidence"):
                verify_run(directory)

    def test_controlled_recovery_requires_actual_injury_and_native_finite_duration(self):
        for injury_days in (0,1,7):
            row=original_evidence()
            row.update(native_return_injured=True,native_return_injury_days=injury_days,
                       native_return_recovery_cycles=max(1,injury_days),native_recovery_cycle_after=1+max(1,injury_days),
                       native_frame_listing_cycle=1+max(1,injury_days))
            self.assertEqual(verify_evidence(row),row)
        for changed in ({"native_return_injured":1},{"native_return_injury_days":1},
                        {"native_return_recovery_cycles":1},{"native_return_recovery_owner":"direct injury reset"},
                        {"native_return_injured":True,"native_return_injury_days":8,"native_return_recovery_cycles":8},
                        {"native_recovery_cycle_after":2},{"native_frame_listing_cycle":0},
                        {"native_recovery_cycle_before":0}):
            with self.subTest(changed=changed):
                row=original_evidence();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)

    def test_full_native_checkpoint_read_limits_and_original_size_are_mandatory(self):
        for changed in ({"native_checkpoint_file_limit":CHECKPOINT_FILE_LIMIT+1},
                        {"native_checkpoint_nbt_budget":2**63-1},{"native_checkpoint_reads":{}}):
            with self.subTest(changed=changed):
                row=original_evidence();row.update(changed)
                with self.assertRaises(ValueError):verify_evidence(row)
        for name in CHECKPOINTS:
            for key,value in (("compressed_bytes",0),("compressed_bytes",CHECKPOINT_FILE_LIMIT+1),
                              ("nbt_accounted_bytes",CHECKPOINT_NBT_BUDGET+1),("native_hunter_profiles",7)):
                with self.subTest(name=name,key=key,value=value):
                    row=original_evidence();row['native_checkpoint_reads'][name][key]=value
                    with self.assertRaises(ValueError):verify_evidence(row)
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;self.complete_receipt(directory)
            path=directory/'npc-aegis-acquisition-evidence.json';original=json.loads(path.read_text())
            for name in CHECKPOINTS:
                row=copy.deepcopy(original);row['native_checkpoint_reads'][name]['compressed_bytes']+=1
                path.write_text(json.dumps(row))
                with self.assertRaises(ValueError):verify_run(directory)
            path.write_text(json.dumps(original));self.assertEqual(verify_run(directory)[0]['passed'],1)

    def test_native_admission_source_config_and_compiled_witness_cannot_be_omitted(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;manifest=self.complete_receipt(directory)
            target=directory/'npc-aegis-acquisition-source.json'
            for group,path in (
                ('source_files','addon/gradle.properties'),
                ('source_files','addon/src/main/java/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.java'),
                ('source_files','addon/src/main/resources/huntersgates.society.mixins.json'),
                ('compiled_files','addon/build/classes/java/main/com/huntersandgates/society/mixin/AegisNativePartyWitnessMixin.class'),
            ):
                with self.subTest(group=group,path=path):
                    incomplete=copy.deepcopy(manifest);incomplete[group].pop(path)
                    target.write_text(json.dumps(incomplete))
                    with self.assertRaises(ValueError):verify_run(directory)
            target.write_text(json.dumps(manifest))
            self.assertEqual(verify_run(directory)[0]['passed'],1)

    def test_native_ability_observation_sources_config_and_compiled_wrappers_are_required(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary) / WORLD
            manifest = self.complete_receipt(directory)
            target = directory / 'npc-aegis-acquisition-source.json'
            source_paths = (
                'addon/src/gameTest/java/com/huntersandgates/test/NativeNpcAbilitySpawnObservation.java',
                'addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeNpcSummonSpawnObservationMixin.java',
                'addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeNpcRallySpawnObservationMixin.java',
                'addon/src/gameTest/resources/huntersgates.game_test.npc_spawn.mixins.json',
                'addon/src/gameTest/resources/META-INF/neoforge.mods.toml',
            )
            compiled_prefix = ('addon/build/classes/java/gameTest-' + manifest['runtime_profile']
                               + '/com/huntersandgates/test/')
            compiled_paths = tuple(compiled_prefix + name for name in (
                'NativeNpcAbilitySpawnObservation.class',
                'NativeNpcAbilitySpawnObservation$Listener.class',
                'NativeNpcAbilitySpawnObservation$Scope.class',
                'NativeNpcAbilitySpawnObservation$Call.class',
                'mixin/NativeNpcSummonSpawnObservationMixin.class',
                'mixin/NativeNpcRallySpawnObservationMixin.class',
            ))
            for group, paths in (('source_files', source_paths), ('compiled_files', compiled_paths)):
                for path in paths:
                    with self.subTest(group=group, path=path):
                        missing = copy.deepcopy(manifest)
                        missing[group].pop(path)
                        target.write_text(json.dumps(missing))
                        with self.assertRaises(ValueError):
                            verify_run(directory)
            target.write_text(json.dumps(manifest))
            self.assertEqual(verify_run(directory)[0]['passed'], 1)

    def test_npc_source_gate_rejects_old_and_other_runtime_profiles(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)/WORLD;manifest=self.complete_receipt(directory)
            target=directory/'npc-aegis-acquisition-source.json'
            self.assertEqual(verify_run(directory)[0]['passed'],1)
            original=manifest['runtime_profile']
            for profile in (
                'pack-no-cities-no-transport-society-no-tacz',
                'pack-no-cities-no-transport-society-city-provider-preview-no-tacz',
                'pack-no-cities-no-transport-society-city-provider-preview-tellus-terrain-no-tacz',
                'pack-no-cities-no-transport-society-legacy-city-provider-currency-candidate-no-tacz',
                'pack-no-cities-no-transport-society-legacy-city-provider-tacz',
                'pack-no-cities-no-transport-no-society-legacy-city-provider-no-tacz',
            ):
                with self.subTest(profile=profile):
                    changed=copy.deepcopy(manifest);changed['runtime_profile']=profile
                    changed['compiled_files']={path.replace('gameTest-'+original+'/', 'gameTest-'+profile+'/'):digest
                                               for path,digest in manifest['compiled_files'].items()}
                    target.write_text(json.dumps(changed))
                    with self.assertRaisesRegex(ValueError,'wrong pinned runtime profile'):
                        verify_run(directory)
            target.write_text(json.dumps(manifest))
            self.assertEqual(verify_run(directory)[0]['passed'],1)


if __name__ == "__main__":
    unittest.main()
