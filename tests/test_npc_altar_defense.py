"""Receipt controls for an ordinary attack that resolves existing body overlap."""
from __future__ import annotations

import copy
import unittest
import uuid

from tests.test_npc_aegis_evidence import original_evidence
from tools.verify_npc_aegis_acquisition import verify_evidence


def defense_record():
    row = original_evidence()
    guard = {
        "eligible": True, "reason": "eligible", "target": str(uuid.uuid4()), "tier": "NORMAL",
        "origin_instance": row["instance"], "native_instance": row["instance"],
        "origin_kind": "native_runtime_spawn", "native_runtime_spawn": True,
        "post_boss": False, "current_finder_target": False,
        "native_spawn_witness": {"scope_healthy": True, "overflowed": False, "observer_errors": 0},
        **{key: True for key in ("pre_boss_altar_defense", "overlaps_original_player", "instance_matches",
                                 "origin_encounter_present", "origin_marker_unique", "nonboss", "alive",
                                 "exact_loaded", "entity_ticking", "same_lair", "native_hostile")},
    }
    attack = {
        "attempt": 1, "game_time": 200, "combat_elapsed_ticks": 100, "ticks_since_previous_attempt": -1,
        "native_attack_strength": 1.0, "native_target_guard": guard,
        "player_bounds": [0, 0, 0, .6, 1.8, .6], "target_bounds": [.5, 0, 0, 1.5, 2, 1],
        "native_reach": True, "native_selected_original_target": True, "line_of_sight": True,
        "stationary_player_and_unchanged_finder": True, "original_boss_health_and_attribution_unchanged": True,
        "reward_ledgers_unchanged": True,
        "boss_no_ai": False, "boss_health_before": 4_000.0, "boss_health_after": 4_000.0,
        "target_health_before": 300.0, "target_health_after": 250.0, "native_damage_hits": 1, "native_damage": 50.0,
    }
    data = row["native_altar_defense"]
    data.update(attempts=1, completed_invariant_checks=1, reward_ledger_checks=1, native_damage_hits=1, native_damage=50.0,
                first_attack=attack, last_attack=copy.deepcopy(attack), native_cinematic_wait_ticks=60)
    return row


def boundary_defense_record():
    """Actual c4 overlap geometry; synthetic provenance is only a validator control."""
    row = defense_record()
    for name in ("first_attack", "last_attack"):
        attack = row["native_altar_defense"][name]
        attack["player_bounds"] = [4050, 97, 3984.403056471632, 4050.600000023842, 98.79999995231628, 3985.003056495474]
        attack["target_bounds"] = [4050.17591547966, 97, 3984.88748057285, 4053, 100.13787174224854, 3987.71156509319]
        attack["native_target_guard"].update(
            same_lair=False, position=[4051.58795773983, 97, 3986.29952283302],
            outside_lair_stationary_defense=True, original_player_exact_loaded=True, original_player_body_in_lair=True,
            origin_marker_in_original_lair=True, original_lair_encounter=True, native_origin_body_bound=True,
            original_runtime_factory_body=True,
            origin_encounter="r10:lair_adds:lair_adds_wave", native_encounter="r10:lair_adds:lair_adds_wave",
            origin_marker="lair_0_0", native_marker="lair_0_0", tracked_original_uuid=True, encounter_present=True,
            original_lair_boundary={"min": [4036, 96, 3955], "max": [4066, 109, 3985], "origin_marker": [4051, 97, 3970]})
    return row


class StationaryAltarDefenseTests(unittest.TestCase):
    def test_recorded_overlap_can_defend_without_relabelling_outside_centre(self):
        row = boundary_defense_record()
        self.assertEqual(verify_evidence(row), row)
        self.assertFalse(row["native_altar_defense"]["last_attack"]["native_target_guard"]["same_lair"])

    def test_boundary_exception_requires_each_original_actor_and_lair_guard(self):
        for key, value in (("outside_lair_stationary_defense", False), ("original_player_exact_loaded", False),
                           ("original_player_body_in_lair", False), ("origin_marker_in_original_lair", False),
                           ("original_lair_encounter", False), ("native_origin_body_bound", False),
                           ("original_runtime_factory_body", False),
                           ("tracked_original_uuid", False), ("encounter_present", False),
                           ("native_encounter", "r9:hallway"), ("native_marker", "borrowed_marker"),
                           ("position", [4051.5, 97, 3985.5])):
            row = boundary_defense_record()
            for name in ("first_attack", "last_attack"):
                row["native_altar_defense"][name]["native_target_guard"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(row)

    def test_boundary_exception_recomputes_room_overlap_and_origin_geometry(self):
        for kind in ("player_outside", "hallway_marker", "merely_adjacent"):
            row = boundary_defense_record()
            for name in ("first_attack", "last_attack"):
                attack = row["native_altar_defense"][name]
                if kind == "player_outside":
                    attack["player_bounds"][5] = 3986.001
                elif kind == "hallway_marker":
                    attack["native_target_guard"]["original_lair_boundary"]["origin_marker"][2] = 3986
                else:
                    attack["target_bounds"][0] = attack["player_bounds"][3]
            with self.subTest(kind=kind), self.assertRaises(ValueError):
                verify_evidence(row)

    def test_boundary_defense_still_requires_original_native_attack_guards(self):
        for key, value in (("native_reach", False), ("line_of_sight", False),
                           ("native_selected_original_target", False), ("native_attack_strength", .9),
                           ("stationary_player_and_unchanged_finder", False), ("reward_ledgers_unchanged", False)):
            row = boundary_defense_record()
            for name in ("first_attack", "last_attack"):
                row["native_altar_defense"][name][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(row)

    def test_boundary_add_needs_exact_original_successful_insertion_chain(self):
        row = boundary_defense_record()
        for name in ("first_attack", "last_attack"):
            guard = row["native_altar_defense"][name]["native_target_guard"]
            guard.update(origin_kind="observed_original_native_add", native_runtime_spawn=False, native_ability_add=True,
                         native_instance="", native_encounter="", native_marker="", tracked_original_uuid=False,
                         original_runtime_factory_body=False)
            guard["native_spawn_witness"].update(observed=True, successful_original_insertion_observed=True,
                                                exact_child_reference=True, original_insertion_outcome="returned_true")
        self.assertEqual(verify_evidence(row), row)
        for key in ("observed", "successful_original_insertion_observed", "exact_child_reference"):
            changed = copy.deepcopy(row)
            for name in ("first_attack", "last_attack"):
                changed["native_altar_defense"][name]["native_target_guard"]["native_spawn_witness"][key] = False
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(changed)

    def test_native_encounter_role_is_required_for_both_real_actor_kinds(self):
        for key, value in (("boss_native_role", False), ("boss_player_authorized", False),
                           ("boss_npc_authorized", False), ("normal_native_role", True),
                           ("normal_player_authorized", True), ("normal_npc_authorized", True),
                           ("reward_ledgers_unchanged", False), ("normal_encounter", "boss_0"),
                           ("boss_encounter", "another_boss")):
            row = defense_record()
            row["native_altar_defense"]["discovery_encounter_controls"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(row)

    def test_actual_normal_death_retains_original_role_damage_and_reward_refusal(self):
        row = defense_record()
        data = row["native_altar_defense"]
        data["native_normal_deaths"] = 1
        death = {"number": 1, "attempt": 1, "game_time": 200,
                 "target": data["first_attack"]["native_target_guard"]["target"], "instance": row["instance"],
                 "encounter": "lair_adds", "marker": "lair_0_0", "native_encounter_boss": False,
                 "tracked_before_attack": True, "native_damage_hits": 1, "reward_ledgers_unchanged": True,
                 "original_boss_alive": True, "boss_health_before": 4_000.0, "boss_health_after": 4_000.0}
        data.update(first_native_normal_death=death, last_native_normal_death=copy.deepcopy(death))
        for name in ("first_attack", "last_attack"):
            data[name]["target_health_after"] = 0
        self.assertEqual(verify_evidence(row), row)
        for key, value in (("target", row["boss"]), ("native_encounter_boss", True),
                           ("tracked_before_attack", False), ("native_damage_hits", 0),
                           ("reward_ledgers_unchanged", False), ("original_boss_alive", False),
                           ("boss_health_after", 3_999.0), ("encounter", "boss_0"), ("game_time", 201)):
            changed = copy.deepcopy(row)
            for name in ("first_native_normal_death", "last_native_normal_death"):
                changed["native_altar_defense"][name][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(changed)

    def test_every_native_defense_preserves_all_three_reward_ledgers(self):
        row = defense_record()
        row["native_altar_defense"]["reward_ledger_checks"] = 0
        with self.assertRaises(ValueError):
            verify_evidence(row)
        row = defense_record()
        for name in ("first_attack", "last_attack"):
            row["native_altar_defense"][name]["reward_ledgers_unchanged"] = False
        with self.assertRaises(ValueError):
            verify_evidence(row)

    def test_new_native_discovery_controls_cannot_be_omitted(self):
        for key in ("discovery_encounter_controls", "reward_ledger_checks", "native_normal_deaths",
                    "first_native_normal_death", "last_native_normal_death"):
            row = defense_record()
            del row["native_altar_defense"][key]
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(row)
    def test_exact_overlapping_native_hostile_does_not_need_to_be_finder_target(self):
        row = defense_record()
        self.assertEqual(verify_evidence(row), row)

    def test_zero_defense_remains_valid_without_inventing_attacks(self):
        self.assertEqual(verify_evidence(original_evidence()), original_evidence())
        row = original_evidence()
        row["native_altar_defense"]["native_damage"] = 1
        with self.assertRaises(ValueError):
            verify_evidence(row)

    def test_nearby_but_nonoverlapping_hostile_is_refused(self):
        for offset in (.6, .6001, 10):
            row = defense_record()
            for name in ("first_attack", "last_attack"):
                row["native_altar_defense"][name]["target_bounds"] = [offset, 0, 0, offset + 1, 2, 1]
            with self.assertRaises(ValueError):
                verify_evidence(row)

    def test_boss_damage_ai_and_motion_guards_cannot_be_dropped(self):
        for key, value in (("boss_no_ai", True), ("boss_health_after", 3999),
                           ("stationary_player_and_unchanged_finder", False),
                           ("original_boss_health_and_attribution_unchanged", False),
                           ("native_selected_original_target", False), ("line_of_sight", False),
                           ("native_reach", False), ("native_attack_strength", .9)):
            with self.subTest(key=key):
                row = defense_record()
                row["native_altar_defense"]["last_attack"][key] = value
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_foreign_boss_unloaded_or_post_boss_target_is_refused(self):
        for key, value in (("target", original_evidence()["boss"]), ("tier", "BOSS"),
                           ("origin_instance", str(uuid.uuid4())), ("post_boss", True),
                           ("pre_boss_altar_defense", False), ("exact_loaded", False),
                           ("entity_ticking", False), ("origin_marker_unique", False),
                           ("same_lair", False), ("native_hostile", False)):
            with self.subTest(key=key):
                row = defense_record()
                row["native_altar_defense"]["last_attack"]["native_target_guard"][key] = value
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_summon_requires_actual_successful_insertion_witness(self):
        row = defense_record()
        for name in ("first_attack", "last_attack"):
            guard = row["native_altar_defense"][name]["native_target_guard"]
            guard.update(origin_kind="observed_original_native_add", native_runtime_spawn=False, native_ability_add=True)
            guard["native_spawn_witness"].update(observed=True, successful_original_insertion_observed=True,
                                                 exact_child_reference=True, original_insertion_outcome="returned_true")
        self.assertEqual(verify_evidence(row), row)
        for key, value in (("observed", False), ("successful_original_insertion_observed", False),
                           ("exact_child_reference", False), ("original_insertion_outcome", "returned_false"),
                           ("overflowed", True), ("observer_errors", 1)):
            changed = copy.deepcopy(row)
            changed["native_altar_defense"]["last_attack"]["native_target_guard"]["native_spawn_witness"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(changed)

    def test_original_combat_clock_and_per_attack_invariants_are_required(self):
        for key, value in (("native_combat_tick_limit", 10_001), ("native_cinematic_wait_ticks", 10_000),
                           ("completed_invariant_checks", 0), ("native_damage_hits", 2)):
            row = defense_record()
            row["native_altar_defense"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(row)
        row = defense_record()
        row["native_altar_defense"]["last_attack"]["combat_elapsed_ticks"] = 10_000
        with self.assertRaises(ValueError):
            verify_evidence(row)

    def test_retained_damage_and_single_attack_records_must_agree(self):
        for key, value in (("native_damage", 51), ("native_damage", float("nan")),
                           ("native_damage_hits", 0), ("target_health_before", -1),
                           ("target_health_after", float("inf"))):
            row = defense_record()
            for name in ("first_attack", "last_attack"):
                row["native_altar_defense"][name][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_evidence(row)
        row = defense_record()
        row["native_altar_defense"]["last_attack"]["game_time"] += 1
        with self.assertRaises(ValueError):
            verify_evidence(row)


if __name__ == "__main__":
    unittest.main()
