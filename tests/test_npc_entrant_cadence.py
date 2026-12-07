from __future__ import annotations

from copy import deepcopy
import json
import math
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_npc_entrant_cadence import POLICY, STANCE_POLICY, verify_cadence


SOURCE = "a" * 40


def identity(number):
    return f"00000000-0000-0000-0000-{number:012d}"


def bounds(position, width=.6, height=1.8):
    x, y, z = position
    return [x - width / 2, y, z - width / 2, x + width / 2, y + height, z + width / 2]


def decision(number, tick):
    return {
        "decision": number, "game_time": tick, "custody_elapsed_ticks": tick - 99,
        "target": identity(8), "original_drop": identity(6),
        "target_position": [10, 0, 0], "core_position": [0, 0, 0],
        "player_before": [12, 0, 0], "player_after": [12, 0, 0],
        "player_bounds_before": bounds([12, 0, 0]), "player_bounds_after": bounds([12, 0, 0]),
        "core_bounds": bounds([0, 0, 0], .25, .25), "navigation_tick_before": tick - 1,
        "geometry_ready_before": True, "projection_before": 1., "projection_after": 1.,
        "scan_performed": False, "eligible_candidates": 0, "inward_candidates": 0,
        "selected_position": [], "selected_projection": None, "outcome": "kept_inward", "actual_step": 0.,
    }


def target_guard():
    value = {key: True for key in (
        "eligible", "instance_matches", "origin_encounter_present", "origin_marker_unique",
        "post_boss", "nonboss", "current_finder_target", "alive", "exact_loaded", "entity_ticking",
        "same_lair", "native_hostile",
    )}
    value.update(reason="eligible", target=identity(8), tier="NORMAL", origin_instance=identity(7),
                 tracking_is_post_boss_origin_requirement=False, origin_marker_in_original_lair=False)
    return value


def valid_record():
    data = {
        "schema": 1, "scope": "original_native_entrant_post_boss_assistance", "source_commit": SOURCE,
        "fresh_world_run": identity(1), "player": identity(2), "finder": identity(3),
        "finder_body": identity(4), "original_boss": identity(5), "original_drop": identity(6), "instance": identity(7),
        "full_acceptance": False, "autonomous_npc_raid_claim": False, "byte_limit": 32768, "row_limit": 16,
        "observation_errors": 0, "stage": 5, "original_deaths": 1, "original_drops": 1,
        "attack_cadence_policy": POLICY, "fixture_minimum_attack_interval_ticks": 1,
        "custody_tick_bound": 4000, "attempts": 3, "fully_charged_attempts": 3,
        "invalid_native_charge_attempts": 0, "non_increasing_native_tick_attempts": 0,
        "admitted_tick_mismatches": 0, "previous_interval_mismatches": 0,
        "first_attack_game_time": 100, "last_attack_game_time": 111,
        "minimum_observed_attack_interval": 5,
        "minimum_admitted_native_charge": 1.0, "maximum_admitted_native_charge": 1.0,
        "native_player_attack_post_events": 0, "native_player_attack_damage": 0.0,
        "rows_omitted_by_cap": 0, "file_rows_dropped": 0,
        "rows": [
            {"attempt": number, "game_time": tick, "admitted_game_time": tick,
             "admitted_native_attack_strength": 1.0, "ticks_since_previous_attempt": interval,
             "custody_elapsed_ticks": tick - 99, "player_before": {"attack_strength": 1.0}}
            for number, tick, interval in ((1, 100, -1), (2, 105, 5), (3, 111, 6))
        ],
    }
    data["core_relative_stance"] = {
        "policy": STANCE_POLICY, "projection_epsilon": 1e-9, "candidate_limit": 24, "max_scans_per_tick": 1,
        "decisions": 3, "scans": 0, "scan_tick_violations": 0, "decision_tick_violations": 0,
        "outcomes": {"kept_inward": 3}, "inward_corrections": 0, "correlated_attack_attempts": 0,
        "motion_samples": 3, "motion_outcomes": {"observed": 3}, "mechanism_count": 0,
        "first_mechanism_attempt": -1, "last_mechanism_attempt": -1,
        "first_decision": decision(1, 100), "last_decision": decision(3, 111),
    }
    for row in data["rows"]:
        row["player_before"]["position"] = [12, 0, 0]
        row.update(
            player_after={"position": [12, 0, 0]}, target=identity(8), native_target_guard=target_guard(),
            target_position=[10, 0, 0], target_position_after=[10, 0, 0], core_position=[0, 0, 0], core_position_after=[0, 0, 0],
            player_bounds_before=bounds([12, 0, 0]), player_bounds_after=bounds([12, 0, 0]),
            core_bounds_before=bounds([0, 0, 0], .25, .25), core_bounds_after=bounds([0, 0, 0], .25, .25),
            target_motion_before=[0, 0, 0], target_motion_after=[0, 0, 0],
            native_reach=True, line_of_sight=True, core_horizontal_clear=True,
            target_health_before=100., target_health_after=100., native_player_attack_post_events=0,
            native_player_attack_damage=0., attack_inward_projection=1., inward_velocity_change=0.,
            stance_correction={}, policy_mechanism=False,
            next_native_tick={"status": "observed", "game_time": row["game_time"] + 1,
                              "target": identity(8), "original_drop": identity(6), "target_position": [10, 0, 0],
                              "core_position": [0, 0, 0], "finder_position": [11, 0, 1], "target_present": True,
                              "original_core_present": True, "finder_target_same": True, "same_native_level": True,
                              "horizontal_distance_reduction": 0.},
        )
        for phase in ("before", "after"):
            for stem in ("original_core_present", "target_present", "finder_target_same", "same_native_level"):
                row[stem + "_" + phase] = True
    return data


def zero_attempts(data, *, retain_decisions=False):
    data.update(attempts=0, fully_charged_attempts=0, rows=[], rows_omitted_by_cap=0,
                first_attack_game_time=-1, last_attack_game_time=-1, minimum_observed_attack_interval=-1,
                minimum_admitted_native_charge=None, maximum_admitted_native_charge=None,
                native_player_attack_post_events=0, native_player_attack_damage=0.)
    policy = data["core_relative_stance"]
    policy.update(correlated_attack_attempts=0, motion_samples=0, motion_outcomes={}, mechanism_count=0,
                  first_mechanism_attempt=-1, last_mechanism_attempt=-1)
    if not retain_decisions:
        policy.update(decisions=0, scans=0, outcomes={}, inward_corrections=0, first_decision={}, last_decision={})
    return data


def corrected_record():
    data = valid_record()
    correction = decision(1, 100)
    correction.update(player_before=[8, 0, 0], player_bounds_before=bounds([8, 0, 0]),
                      projection_before=-1., scan_performed=True, eligible_candidates=2, inward_candidates=1,
                      selected_position=[12, 0, 0], selected_projection=1., outcome="approach_inward", actual_step=4.)
    policy = data["core_relative_stance"]
    policy.update(scans=1, outcomes={"approach_inward": 1, "kept_inward": 2}, inward_corrections=1,
                  correlated_attack_attempts=1, mechanism_count=1, first_mechanism_attempt=1, last_mechanism_attempt=1,
                  first_decision=deepcopy(correction))
    row = data["rows"][0]
    row.update(stance_correction=deepcopy(correction), target_motion_after=[-.4, .4, 0],
               inward_velocity_change=.4, native_player_attack_post_events=1, native_player_attack_damage=3.,
               target_health_after=97., policy_mechanism=True)
    row["next_native_tick"].update(target_position=[9.6, .4, 0], horizontal_distance_reduction=.4)
    data.update(native_player_attack_post_events=1, native_player_attack_damage=3.)
    return data


def no_move_record(outcome):
    data = valid_record()
    row = data["rows"][0]
    data.update(attempts=1, fully_charged_attempts=1, last_attack_game_time=100,
                minimum_observed_attack_interval=-1, rows=[row])
    position, selected = [8, 0, 0], [12, 0, 0]
    before_projection, selected_projection = -1., 1.
    if outcome == "kept_submillimetre":
        position, selected = [10, 0, 1], [10.0005, 0, 1]
        before_projection, selected_projection = 0., .0005 / math.hypot(.0005, 1)
    choice = decision(1, 100)
    choice.update(player_before=position, player_after=position, player_bounds_before=bounds(position),
                  player_bounds_after=bounds(position), projection_before=before_projection,
                  projection_after=before_projection, scan_performed=True, eligible_candidates=2,
                  inward_candidates=1, selected_position=selected, selected_projection=selected_projection,
                  navigation_tick_before=100 if outcome == "kept_move_budget" else 99, outcome=outcome)
    data["core_relative_stance"].update(decisions=1, scans=1, outcomes={outcome: 1}, motion_samples=1,
                                       motion_outcomes={"observed": 1}, first_decision=choice, last_decision=deepcopy(choice))
    row["player_before"]["position"] = list(position)
    row["player_after"]["position"] = list(position)
    row.update(player_bounds_before=bounds(position), player_bounds_after=bounds(position),
               attack_inward_projection=before_projection)
    return data


class NativeEntrantCadenceTests(unittest.TestCase):
    def reject_changes(self, changes, factory=corrected_record):
        for name, change in changes:
            with self.subTest(case=name):
                data = factory()
                change(data)
                with self.assertRaises(ValueError):
                    verify_cadence(data, require_policy_mechanism=True)

    def test_native_full_charge_under_twenty_ticks_does_not_require_damage(self):
        result = verify_cadence(valid_record())
        self.assertEqual(result["attempts"], 3)
        self.assertFalse(result["native_damage_success_inferred"])
        self.assertFalse(result["custody_success_inferred"])

    def test_no_admitted_attempts_remain_valid(self):
        data = zero_attempts(valid_record())
        self.assertEqual(verify_cadence(data)["attempts"], 0)
        self.assertFalse(verify_cadence(data)["policy_mechanism_proved"])
        # The cadence subset intentionally still accepts the formerly omitted
        # zero-attempt charge extrema. New policy geometry uses explicit nulls.
        del data["minimum_admitted_native_charge"]
        del data["maximum_admitted_native_charge"]
        self.assertEqual(verify_cadence(data)["attempts"], 0)

    def test_partial_charge_cannot_hide_in_omitted_rows(self):
        for updates in ({"fully_charged_attempts": 2}, {"minimum_admitted_native_charge": .99},
                        {"invalid_native_charge_attempts": 1}):
            with self.subTest(updates=updates):
                data = valid_record()
                data["rows"] = [data["rows"][-1]]
                data["rows_omitted_by_cap"] = 2
                data.update(updates)
                with self.assertRaises(ValueError):
                    verify_cadence(data)

    def test_duplicate_regressed_or_mismatched_native_tick_is_rejected(self):
        for key in ("non_increasing_native_tick_attempts", "admitted_tick_mismatches", "previous_interval_mismatches"):
            with self.subTest(key=key):
                data = valid_record()
                data[key] = 1
                with self.assertRaises(ValueError):
                    verify_cadence(data)
        data = valid_record()
        data["last_attack_game_time"] = 101
        with self.assertRaises(ValueError):
            verify_cadence(data)

    def test_retained_partial_nonfinite_or_foreign_tick_is_rejected(self):
        for key, value in (("admitted_native_attack_strength", .99),
                           ("admitted_native_attack_strength", float("nan")),
                           ("admitted_game_time", 112),
                           ("custody_elapsed_ticks", 4000),
                           ("ticks_since_previous_attempt", 0)):
            with self.subTest(key=key, value=value):
                data = valid_record()
                data["rows"][-1][key] = value
                with self.assertRaises(ValueError):
                    verify_cadence(data)

    def test_more_than_one_attempt_per_custody_tick_is_rejected(self):
        data = valid_record()
        data.update(attempts=4001, fully_charged_attempts=4001, rows_omitted_by_cap=3998)
        with self.assertRaises(ValueError):
            verify_cadence(data)

    def test_former_fixture_policy_cannot_certify_native_cadence(self):
        data = valid_record()
        data["minimum_attack_cadence"] = 20
        with self.assertRaises(ValueError):
            verify_cadence(data)

    def test_missing_final_or_inconsistent_interval_is_rejected(self):
        data = valid_record()
        data["rows"] = data["rows"][:-1]
        data["rows_omitted_by_cap"] = 1
        with self.assertRaises(ValueError):
            verify_cadence(data)
        data = valid_record()
        data["rows"][-1]["ticks_since_previous_attempt"] = 5
        with self.assertRaises(ValueError):
            verify_cadence(data)

    def test_actual_corrected_stance_damage_impulse_and_later_motion_prove_only_the_mechanism(self):
        result = verify_cadence(corrected_record(), require_policy_mechanism=True)
        self.assertTrue(result["policy_mechanism_proved"])
        self.assertEqual(result["policy_mechanism_count"], 1)
        self.assertFalse(result["exclusive_player_causation_of_later_motion_inferred"])
        self.assertFalse(result["custody_success_inferred"])

    def test_natural_pickup_before_any_attack_may_follow_a_real_stance_correction(self):
        for data in (zero_attempts(valid_record()), zero_attempts(corrected_record(), retain_decisions=True)):
            with self.subTest(decisions=data["core_relative_stance"]["decisions"]):
                self.assertFalse(verify_cadence(data)["policy_mechanism_proved"])
                with self.assertRaisesRegex(ValueError, "no actual corrected-stance"):
                    verify_cadence(data, require_policy_mechanism=True)

    def test_missing_policy_or_malformed_source_and_original_identity_fail_closed(self):
        self.reject_changes([
            ("missing policy", lambda d: d.pop("core_relative_stance")),
            ("foreign policy", lambda d: d["core_relative_stance"].update(policy="position_label_only")),
            ("source absent", lambda d: d.pop("source_commit")),
            ("source not commit", lambda d: d.update(source_commit="local")),
            ("identity collision", lambda d: d.update(original_drop=d["finder_body"])),
            ("bad UUID", lambda d: d.update(player="not-an-original-body")),
            ("observer error", lambda d: d.update(observation_errors=1)),
            ("changed cap", lambda d: d.update(row_limit=17)),
            ("autonomous claim", lambda d: d.update(autonomous_npc_raid_claim=True)),
        ])

    def test_policy_counters_scans_and_retained_decisions_must_close(self):
        self.reject_changes([
            ("extra scan", lambda d: d["core_relative_stance"].update(scans=2)),
            ("repeated scan tick", lambda d: d["core_relative_stance"].update(scan_tick_violations=1)),
            ("repeated decision tick", lambda d: d["core_relative_stance"].update(decision_tick_violations=1)),
            ("missing motion", lambda d: d["core_relative_stance"].update(motion_samples=2)),
            ("boolean counter", lambda d: d["core_relative_stance"].update(mechanism_count=True)),
            ("unaccounted outcome", lambda d: d["core_relative_stance"]["outcomes"].update(kept_inward=1)),
            ("unknown outcome", lambda d: d["core_relative_stance"]["outcomes"].update(forced_success=0)),
            ("hidden correction", lambda d: d["core_relative_stance"].update(inward_corrections=0)),
            ("lost first decision", lambda d: d["core_relative_stance"].update(first_decision={})),
            ("changed clock", lambda d: d["core_relative_stance"]["last_decision"].update(custody_elapsed_ticks=11)),
            ("double counted dropped rows", lambda d: d.update(file_rows_dropped=1)),
        ])

    def test_direction_labels_cannot_replace_raw_geometry_or_actual_stance_movement(self):
        self.reject_changes([
            ("fabricated pre direction", lambda d: d["rows"][0]["stance_correction"].update(projection_before=1.)),
            ("fabricated selected direction", lambda d: d["rows"][0]["stance_correction"].update(selected_projection=-1.)),
            ("fabricated actual direction", lambda d: d["rows"][0].update(attack_inward_projection=-1.)),
            ("no actual correction", lambda d: d["rows"][0].update(stance_correction={})),
            ("missing nullable geometry", lambda d: d["core_relative_stance"]["first_decision"].pop("selected_projection")),
            ("nonfinite actual velocity", lambda d: d["rows"][0].update(target_motion_after=[float("nan"), 0, 0])),
            ("false step", lambda d: d["rows"][0]["stance_correction"].update(actual_step=3.)),
            ("oversized candidate scan", lambda d: d["rows"][0]["stance_correction"].update(eligible_candidates=25)),
            ("foreign correction target", lambda d: d["rows"][0]["stance_correction"].update(target=identity(9))),
        ])

    def test_inward_velocity_alone_does_not_prove_an_inward_attack_reaction(self):
        data = corrected_record()
        # Both velocities point inward, but the actual native change points
        # outward. This must not be relabelled as the proposed attack reaction.
        data["rows"][0].update(target_motion_before=[-1., 0, 0], target_motion_after=[-.9, .4, 0],
                               inward_velocity_change=-.1, policy_mechanism=False)
        data["core_relative_stance"].update(mechanism_count=0, first_mechanism_attempt=-1, last_mechanism_attempt=-1)
        self.assertFalse(verify_cadence(data)["policy_mechanism_proved"])
        with self.assertRaisesRegex(ValueError, "no actual corrected-stance"):
            verify_cadence(data, require_policy_mechanism=True)
        data["rows"][0]["policy_mechanism"] = True
        with self.assertRaisesRegex(ValueError, "Claimed stance mechanism"):
            verify_cadence(data)

    def test_damage_velocity_and_actual_later_displacement_are_independent_requirements(self):
        self.reject_changes([
            ("no player damage", lambda d: d["rows"][0].update(native_player_attack_post_events=0, native_player_attack_damage=0.)),
            ("velocity label only", lambda d: d["rows"][0].update(target_motion_after=[0, 0, 0], inward_velocity_change=0.)),
            ("unchanged later position", lambda d: d["rows"][0]["next_native_tick"].update(target_position=[10, 0, 0], horizontal_distance_reduction=0.)),
            ("outward later movement", lambda d: d["rows"][0]["next_native_tick"].update(target_position=[10.4, 0, 0], horizontal_distance_reduction=-.4)),
            ("invented displacement scalar", lambda d: d["rows"][0]["next_native_tick"].update(horizontal_distance_reduction=2.)),
            ("borrowed aggregate damage", lambda d: d.update(native_player_attack_damage=0.)),
        ])

    def test_exact_next_native_tick_and_original_target_core_continuity_are_required(self):
        self.reject_changes([
            ("same tick", lambda d: d["rows"][0]["next_native_tick"].update(game_time=100)),
            ("late native tick", lambda d: d["rows"][0]["next_native_tick"].update(game_time=102)),
            ("foreign target", lambda d: d["rows"][0]["next_native_tick"].update(target=identity(9))),
            ("foreign core", lambda d: d["rows"][0]["next_native_tick"].update(original_drop=identity(9))),
            ("dead or unloaded target", lambda d: d["rows"][0]["next_native_tick"].update(target_present=False)),
            ("switched finder target", lambda d: d["rows"][0]["next_native_tick"].update(finder_target_same=False)),
            ("foreign native level", lambda d: d["rows"][0]["next_native_tick"].update(same_native_level=False)),
            ("core removed", lambda d: d["rows"][0]["next_native_tick"].update(original_core_present=False)),
            ("core moved", lambda d: d["rows"][0]["next_native_tick"].update(core_position=[0, .1, 0])),
            ("target died during attack", lambda d: d["rows"][0].update(target_present_after=False)),
        ])

    def test_truthful_unavailable_or_closed_motion_cannot_claim_mechanism(self):
        for status, update in (
            ("not_next_tick", {"game_time": 102}),
            ("target_unavailable", {"target_present": False}),
            ("finder_target_changed", {"finder_target_same": False}),
            ("core_unavailable", {"original_core_present": False}),
            ("core_moved", {"core_position": [0, .1, 0]}),
            ("closed_before_next_tick", {"game_time": 100}),
        ):
            with self.subTest(status=status):
                data = corrected_record()
                data["rows"][0]["next_native_tick"].update(status=status, horizontal_distance_reduction=None, **update)
                data["rows"][0]["policy_mechanism"] = False
                data["core_relative_stance"].update(mechanism_count=0, first_mechanism_attempt=-1,
                                                    last_mechanism_attempt=-1, motion_outcomes={"observed": 2, status: 1})
                self.assertFalse(verify_cadence(data)["policy_mechanism_proved"])
                with self.assertRaisesRegex(ValueError, "no actual corrected-stance"):
                    verify_cadence(data, require_policy_mechanism=True)

    def test_original_target_native_geometry_and_horizontal_core_guards_remain_mandatory(self):
        self.reject_changes([
            ("native reach", lambda d: d["rows"][0].update(native_reach=False)),
            ("native sight", lambda d: d["rows"][0].update(line_of_sight=False)),
            ("native core guard", lambda d: d["rows"][0].update(core_horizontal_clear=False)),
            ("foreign origin", lambda d: d["rows"][0]["native_target_guard"].update(origin_instance=identity(9))),
            ("boss substitution", lambda d: d["rows"][0]["native_target_guard"].update(tier="BOSS")),
            ("lost current target", lambda d: d["rows"][0]["native_target_guard"].update(current_finder_target=False)),
            ("fabricated native bounds", lambda d: d["rows"][0].update(player_bounds_before=bounds([1, 0, 0]))),
        ])
        data = valid_record()
        row = data["rows"][0]
        row["player_before"]["position"] = [1, 20, 0]
        row["player_after"]["position"] = [1, 20, 0]
        row.update(player_bounds_before=bounds([1, 20, 0]), player_bounds_after=bounds([1, 20, 0]),
                   attack_inward_projection=-1.)
        with self.assertRaisesRegex(ValueError, "horizontal core-clearance"):
            verify_cadence(data)

    def test_capped_rows_must_retain_both_first_and_last_actual_mechanisms(self):
        data = corrected_record()
        row = data["rows"][-1]
        row.update(stance_correction=deepcopy(data["rows"][0]["stance_correction"]), target_motion_after=[-.4, .4, 0],
                   inward_velocity_change=.4, native_player_attack_post_events=1, native_player_attack_damage=3.,
                   target_health_after=97., policy_mechanism=True)
        row["next_native_tick"].update(target_position=[9.6, .4, 0], horizontal_distance_reduction=.4)
        data.update(rows=[data["rows"][0], row], rows_omitted_by_cap=1,
                    native_player_attack_post_events=2, native_player_attack_damage=6.)
        data["core_relative_stance"].update(correlated_attack_attempts=2, mechanism_count=2, last_mechanism_attempt=3)
        self.assertTrue(verify_cadence(data, require_policy_mechanism=True)["policy_mechanism_proved"])
        data["rows"] = [row]
        data["rows_omitted_by_cap"] = 2
        with self.assertRaisesRegex(ValueError, "First or final qualifying"):
            verify_cadence(data, require_policy_mechanism=True)

    def test_all_optional_no_move_fallbacks_preserve_an_already_valid_native_attack(self):
        for outcome in ("kept_move_budget", "kept_submillimetre", "kept_navigation_wait"):
            with self.subTest(outcome=outcome):
                data = no_move_record(outcome)
                self.assertEqual(verify_cadence(data)["attempts"], 1)
                self.assertFalse(verify_cadence(data)["policy_mechanism_proved"])
                for mutate in (
                    lambda r: r.update(geometry_ready_before=False),
                    lambda r: r.update(actual_step=.1),
                    lambda r: r.update(inward_candidates=0),
                    lambda r: r.update(navigation_tick_before=99 if outcome == "kept_move_budget" else 100),
                ):
                    changed = deepcopy(data)
                    mutate(changed["core_relative_stance"]["first_decision"])
                    changed["core_relative_stance"]["last_decision"] = deepcopy(changed["core_relative_stance"]["first_decision"])
                    with self.assertRaises(ValueError):
                        verify_cadence(changed)

    def test_valid_no_inward_candidate_uses_the_original_stance_and_not_a_detour(self):
        data = no_move_record("kept_navigation_wait")
        policy = data["core_relative_stance"]
        choice = policy["first_decision"]
        choice.update(outcome="kept_no_inward_candidate", inward_candidates=0,
                      selected_position=[], selected_projection=None)
        policy.update(outcomes={"kept_no_inward_candidate": 1}, last_decision=deepcopy(choice))
        self.assertEqual(verify_cadence(data)["attempts"], 1)
        choice.update(geometry_ready_before=False)
        policy["last_decision"] = deepcopy(choice)
        with self.assertRaises(ValueError):
            verify_cadence(data)

    def test_invalid_geometry_wait_cannot_be_relabelled_as_an_admitted_same_tick_attack(self):
        data = no_move_record("kept_move_budget")
        policy = data["core_relative_stance"]
        policy["first_decision"].update(outcome="wait_one_step", geometry_ready_before=False)
        policy.update(outcomes={"wait_one_step": 1}, last_decision=deepcopy(policy["first_decision"]))
        with self.assertRaisesRegex(ValueError, "same-tick original stance"):
            verify_cadence(data)

    def test_unused_original_navigation_sentinel_is_preserved_without_an_invented_clock(self):
        data = valid_record()
        data["core_relative_stance"]["first_decision"]["navigation_tick_before"] = -(1 << 63)
        self.assertFalse(verify_cadence(data)["policy_mechanism_proved"])
        data["core_relative_stance"]["first_decision"]["navigation_tick_before"] = -1
        with self.assertRaisesRegex(ValueError, "navigation budget clock"):
            verify_cadence(data)

    def test_cli_requires_explicit_source_and_keeps_default_and_experiment_modes_distinct(self):
        script = Path(__file__).resolve().parents[1] / "tools" / "verify_npc_entrant_cadence.py"
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "original-observation.json"
            marker = Path(directory) / "fresh-world.marker"
            marker.write_text(identity(1) + "\n", encoding="utf-8")
            command = [sys.executable, "-B", str(script), str(path), "--expected-source", SOURCE]
            path.write_text(json.dumps(zero_attempts(valid_record())), encoding="utf-8")
            result = subprocess.run(command, capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertFalse(json.loads(result.stdout)["policy_mechanism_proved"])
            self.assertNotEqual(subprocess.run(command + ["--require-policy-mechanism"], capture_output=True).returncode, 0)
            path.write_text(json.dumps(corrected_record()), encoding="utf-8")
            result = subprocess.run(command + ["--require-policy-mechanism"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertTrue(json.loads(result.stdout)["policy_mechanism_proved"])
            self.assertNotEqual(subprocess.run(command[:-1] + ["b" * 40], capture_output=True).returncode, 0)
            marker.write_text(identity(9), encoding="utf-8")
            self.assertNotEqual(subprocess.run(command, capture_output=True).returncode, 0)
            marker.write_bytes(b" " * 129)
            self.assertNotEqual(subprocess.run(command, capture_output=True).returncode, 0)
            marker.unlink()
            self.assertNotEqual(subprocess.run(command, capture_output=True).returncode, 0)
            actual_marker = Path(directory) / "linked-marker.txt"
            actual_marker.write_text(identity(1), encoding="utf-8")
            marker.symlink_to(actual_marker)
            self.assertNotEqual(subprocess.run(command, capture_output=True).returncode, 0)
            marker.unlink()
            marker.write_text(identity(1), encoding="utf-8")
            path.write_text('{"source_commit": "' + SOURCE + '","source_commit":"' + SOURCE + '"}', encoding="utf-8")
            self.assertNotEqual(subprocess.run(command, capture_output=True).returncode, 0)
            path.write_bytes(b" " * 32769)
            self.assertNotEqual(subprocess.run(command, capture_output=True).returncode, 0)


if __name__ == "__main__":
    unittest.main()
