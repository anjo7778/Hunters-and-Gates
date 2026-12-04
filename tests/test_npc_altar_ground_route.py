"""Independent rejection controls for bounded actual ground-route evidence."""
import copy
import json
from pathlib import Path
import tempfile
import unittest

from tools.verify_npc_altar_ground_route import CAPS, FALL_CAPS, LIMIT, POLICY, standing_column_edge, verify_file, verify_receipt

SOURCE = "a" * 40



def empty_vertical_recovery():
    return dict(caps=copy.deepcopy(FALL_CAPS), searches=0, support_windows=0,
        maximum_support_windows=0, started=0, completed=0, invalidations=0, pending=False,
        moves=0, minimum_search_interval=0, minimum_move_interval=0,
        maximum_segment=0, maximum_descent=0, first_search={}, last_search={},
        first_segment={}, last_segment={})


def empty_receipt():
    return dict(schema=1, policy=POLICY, source_commit=SOURCE,
        fresh_world_run="00000000-0000-0000-0000-000000000001",
        instance="00000000-0000-0000-0000-000000000002",
        player="00000000-0000-0000-0000-000000000003",
        finder="00000000-0000-0000-0000-000000000004",
        scope="original_native_altar_ground_route", diagnostic_only=True, stage=4,
        lair_min=[-10, 0, -10], lair_max=[10, 10, 10], caps=copy.deepcopy(CAPS),
        original_scan_positions_per_altar=49, original_scan_ray_pairs=392, route_prospective_pick_rays=0,
        plans=0, moves=0, invalidations=0, transitions_started=0, completed_transitions=0,
        downward_projections=0, waits=0, minimum_replan_interval=0, minimum_move_interval=0,
        maximum_nodes=0, maximum_edges=0, maximum_neighbor_support_probes=0, maximum_waypoints=0,
        maximum_segment=0, maximum_rise=0, maximum_drop=0, maximum_finder_displacement=0,
        first_plan={}, last_plan={}, last_wait={}, pending_transition=False, recovery_required=False,
        segments=[], omitted_segments=0, vertical_recovery=empty_vertical_recovery())


def risen_receipt():
    row = empty_receipt()
    plan = dict(plan=1, game_time=100, combat_elapsed_ticks=100, start=[.5, 1, .5],
                native_max_up_step=.6, reach=3, ready_altars=2, prospective_pick_rays=0,
                nodes=2, expanded_nodes=2, edge_candidates=1, neighbor_support_probes=1,
                support_faces_examined=1, blocked_edges=0, waypoints=1, tried_goals=0,
                result="found", goal=[1.5, 1.5, .5])
    first = dict(sequence=1, plan=1, transition=1, kind="standing_edge", invalidations_before=0,
        segment=1, segments=2, complete=False, game_time=100, combat_elapsed_ticks=100,
        transition_start=[.5, 1, .5], transition_end=[1.5, 1.5, .5],
        **{"from": [.5, 1, .5], "to": [.5, 1.5, .5]},
        from_supported=True, to_supported=False,
        start_support=[0, 0, 0, 1, 1, 1], end_support=[1, 0, 0, 2, 1.5, 1],
        player_bounds_before=[.2, 1, .2, .8, 2.8, .8], displacement=.5,
        native_max_up_step=.6, captured_max_up_step=.6, remaining_sweeps_revalidated=True,
        standing_endpoints_revalidated=True, npc_displacement=0, npc_motion_target_ai_unchanged=True, ticket_count=12)
    second = copy.deepcopy(first)
    second.update(sequence=2, segment=2, complete=True, game_time=101, combat_elapsed_ticks=101,
                  from_supported=False, to_supported=True, player_bounds_before=[.2, 1.5, .2, .8, 3.3, .8],
                  displacement=1, **{"from": [.5, 1.5, .5], "to": [1.5, 1.5, .5]})
    row.update(plans=1, moves=2, transitions_started=1, completed_transitions=1,
               minimum_move_interval=1, maximum_nodes=2, maximum_edges=1,
               maximum_neighbor_support_probes=1, maximum_waypoints=1, maximum_segment=1,
               maximum_rise=.5, first_plan=plan, last_plan=copy.deepcopy(plan), segments=[first, second])
    return row


def projection_receipt():
    row = empty_receipt()
    sample = copy.deepcopy(risen_receipt()["segments"][0])
    sample.update(plan=0, kind="start_projection", segment=1, segments=1, complete=True,
                  transition_start=[.5, 1.75, .5], transition_end=[.5, 1, .5],
                  from_supported=False, to_supported=True, start_support=[], end_support=[0, 0, 0, 1, 1, 1],
                  player_bounds_before=[.2, 1.75, .2, .8, 3.55, .8], displacement=.75,
                  **{"from": [.5, 1.75, .5], "to": [.5, 1, .5]})
    row.update(moves=1, transitions_started=1, completed_transitions=1, downward_projections=1,
               maximum_segment=.75, maximum_drop=.75, segments=[sample])
    return row



def falling_receipt():
    row = empty_receipt()
    search = dict(search=1, game_time=100, combat_elapsed_ticks=100,
        **{"from": [.5, 2.5, .5]}, player_bounds=[.2, 2.5, .2, .8, 4.3, .8],
        support_windows=2, window_height=1, room_min_y=0, result="landing_found",
        landing=[.5, 1, .5], landing_support=[0, 0, 0, 1, 1, 1], segments=2)
    first = dict(sequence=1, fall=1, search=1, segment=1, segments=2, complete=False,
        game_time=100, combat_elapsed_ticks=100, start=[.5, 2.5, .5], landing=[.5, 1, .5],
        landing_support=[0, 0, 0, 1, 1, 1], **{"from": [.5, 2.5, .5], "to": [.5, 1.5, .5]},
        player_bounds_before=[.2, 2.5, .2, .8, 4.3, .8], from_supported=False, to_supported=False,
        displacement=1, remaining_original_sweeps_revalidated=True, actual_landing_revalidated=True,
        npc_displacement=0, npc_motion_target_ai_unchanged=True, ticket_count=10)
    last = copy.deepcopy(first)
    last.update(sequence=2, segment=2, complete=True, game_time=101, combat_elapsed_ticks=101,
        **{"from": [.5, 1.5, .5], "to": [.5, 1, .5]}, player_bounds_before=[.2, 1.5, .2, .8, 3.3, .8],
        to_supported=True, displacement=.5)
    row["vertical_recovery"].update(searches=1, support_windows=2, maximum_support_windows=2,
        started=1, completed=1, moves=2, minimum_move_interval=1, maximum_segment=1, maximum_descent=1.5,
        first_search=search, last_search=copy.deepcopy(search), first_segment=first, last_segment=last)
    return row


class GroundRouteEvidenceTest(unittest.TestCase):

    def test_bounded_falling_preserves_actual_landing_and_pending_state(self):
        row = falling_receipt()
        verify_receipt(row, SOURCE)
        row["stage"] = 5
        verify_receipt(row, SOURCE, require_complete=True)
        pending = copy.deepcopy(row)
        pending["recovery_required"] = True
        falling = pending["vertical_recovery"]
        falling.update(completed=0, pending=True, moves=1, minimum_move_interval=0,
                       last_segment=copy.deepcopy(falling["first_segment"]))
        verify_receipt(pending, SOURCE)
        with self.assertRaisesRegex(ValueError, "pending recovery fall"):
            verify_receipt(pending, SOURCE, require_complete=True)

    def test_falling_cannot_rise_move_sideways_skip_or_exceed_one_metre(self):
        for axis, value in ((0, 1.0), (1, 3.0), (1, 1.0), (2, 1.0)):
            row = falling_receipt()
            row["vertical_recovery"]["first_segment"]["to"][axis] = value
            with self.subTest(axis=axis, value=value), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)
        row = falling_receipt()
        row["vertical_recovery"]["first_segment"]["displacement"] = 1.01
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_falling_requires_actual_landing_and_unchanged_native_guards(self):
        for key, value in (("to_supported", False), ("remaining_original_sweeps_revalidated", False),
                           ("actual_landing_revalidated", False), ("npc_displacement", .01),
                           ("npc_motion_target_ai_unchanged", False), ("ticket_count", 17)):
            row = falling_receipt()
            row["vertical_recovery"]["last_segment"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)
        row = falling_receipt()
        row["vertical_recovery"]["last_segment"]["landing_support"][4] = .75
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_falling_window_and_pending_counters_cannot_widen_original_limits(self):
        for key, value in (("maximum_support_windows", 17), ("support_windows", 1),
                           ("moves", 3), ("completed", 0), ("pending", True),
                           ("minimum_move_interval", 0)):
            row = falling_receipt()
            row["vertical_recovery"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)
        for section, key, value in (("caps", "downward_segment", 2),
                                    ("first_search", "window_height", 2),
                                    ("last_segment", "combat_elapsed_ticks", 10_000)):
            row = falling_receipt()
            row["vertical_recovery"][section][key] = value
            with self.subTest(section=section, key=key), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)

    def test_falling_cannot_replace_the_original_captured_landing(self):
        row = falling_receipt()
        row["vertical_recovery"]["maximum_descent"] = 1.75
        row["vertical_recovery"]["first_segment"]["landing"][1] = .75
        row["vertical_recovery"]["first_segment"]["landing_support"][4] = .75
        with self.assertRaisesRegex(ValueError, "retained actual landing search"):
            verify_receipt(row, SOURCE)

    def test_valid_zero_activity_and_pending_native_step(self):
        verify_receipt(empty_receipt(), SOURCE)
        row = risen_receipt()
        verify_receipt(row, SOURCE)
        with self.assertRaisesRegex(ValueError, "post-boss custody stage"):
            verify_receipt(row, SOURCE, require_complete=True)
        pending = copy.deepcopy(row)
        pending.update(moves=1, completed_transitions=0, pending_transition=True,
                       minimum_move_interval=0, segments=[pending["segments"][0]])
        verify_receipt(pending, SOURCE)
        pending["stage"] = 5  # Isolate the pending guard; stage alone must not reject this control.
        with self.assertRaisesRegex(ValueError, "unfinished navigation transition"):
            verify_receipt(pending, SOURCE, require_complete=True)
        row["stage"] = 5
        verify_receipt(row, SOURCE, require_complete=True)

    def test_explicit_downward_projection_is_valid_but_not_upward_or_horizontal(self):
        row = projection_receipt()
        verify_receipt(row, SOURCE)
        for axis, value in ((0, 1.5), (1, 2.0)):
            bad = copy.deepcopy(row)
            bad["segments"][0]["transition_end"][axis] = value
            with self.subTest(axis=axis), self.assertRaises(ValueError):
                verify_receipt(bad, SOURCE)

    def test_centered_columns_preserve_native_movement_limits(self):
        for start, end in (
            ([.25, 1, .5], [.5, 1, .5]),
            ([.75, 1, .5], [1.5, 1, .5]),
            ([-.75, 1, -.75], [-.5, 1, -.5]),
            ([.5, 1, .5], [1.5, 1, 1.5]),
        ):
            with self.subTest(start=start, end=end):
                self.assertTrue(standing_column_edge(start, end))
        for start, end in (
            ([.5, 1, .5], [.5, 1, .5]),  # Zero movement
            ([.5005, 1, .5], [.5, 1, .5]),  # Below the real mover dead zone
            ([.5, 1, .5], [1.25, 1, .5]),  # Not a block center
            ([.99, 1, .99], [-.5, 1, -.5]),  # Exceeds the physical diagonal bound
            ([.99, 1, .5], [2.5, 1, .5]),  # Skips an adjacent column
        ):
            with self.subTest(start=start, end=end):
                self.assertFalse(standing_column_edge(start, end))

    def test_fractional_start_retains_full_original_support_and_step_guards(self):
        row = risen_receipt()
        row["first_plan"]["start"][0] = .75
        row["last_plan"]["start"][0] = .75
        for segment in row["segments"]:
            segment["transition_start"][0] = .75
            segment["from"][0] = .75
            segment["player_bounds_before"][0] += .25
            segment["player_bounds_before"][3] += .25
        row["segments"][0]["to"][0] = .75
        row["segments"][1]["displacement"] = .75
        row["maximum_segment"] = .75
        verify_receipt(row, SOURCE)
        for key, value in (("remaining_sweeps_revalidated", False),
                           ("npc_displacement", .01), ("to_supported", False)):
            broken = copy.deepcopy(row)
            broken["segments"][-1][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_receipt(broken, SOURCE)

    def test_rise_requires_actual_native_step_height(self):
        row = risen_receipt()
        row["segments"][1]["native_max_up_step"] = .25
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_intermediate_rise_cannot_be_silently_undone(self):
        row = risen_receipt()
        recovery = projection_receipt()["segments"][0]
        recovery.update(sequence=2, plan=1, transition=2, kind="recovery_projection",
                        game_time=101, combat_elapsed_ticks=101,
                        transition_start=[.5, 1.5, .5], player_bounds_before=[.2, 1.5, .2, .8, 3.3, .8],
                        displacement=.5, **{"from": [.5, 1.5, .5]})
        row.update(transitions_started=2, pending_transition=True, maximum_drop=.5)
        row["segments"][1] = recovery
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_diagonal_teleport_cannot_replace_vertical_then_horizontal_segments(self):
        row = risen_receipt()
        row["segments"][0]["to"] = row["segments"][0]["transition_end"].copy()
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_missing_support_collision_or_original_npc_state_fails(self):
        mutations = [
            ("to_supported", False), ("remaining_sweeps_revalidated", False),
            ("standing_endpoints_revalidated", False), ("npc_displacement", .01),
            ("npc_motion_target_ai_unchanged", False), ("ticket_count", 17),
        ]
        for key, value in mutations:
            row = risen_receipt()
            row["segments"][-1][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)
        row = risen_receipt()
        row["segments"][-1]["end_support"][4] = 1.25
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_source_policy_pick_rays_and_search_caps_are_strict(self):
        for key, value in (("source_commit", "b" * 40), ("policy", "direct_teleport"),
                           ("route_prospective_pick_rays", 1), ("maximum_nodes", 1025),
                           ("maximum_edges", 8193), ("maximum_waypoints", 129)):
            row = risen_receipt()
            row[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)
        row = risen_receipt()
        row["caps"]["drop"] = 2
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_step_cadence_and_finite_clock_are_not_extended(self):
        for key, value in (("game_time", 100), ("combat_elapsed_ticks", 10_000)):
            row = risen_receipt()
            row["segments"][1][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)
        row = risen_receipt()
        row.update(plans=2, minimum_replan_interval=19)
        row["last_plan"].update(plan=2, game_time=119, combat_elapsed_ticks=119)
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_pending_and_retained_sequence_accounting_are_exact(self):
        row = risen_receipt()
        row["pending_transition"] = True
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)
        row = risen_receipt()
        row["segments"][1]["sequence"] = 3
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)
        row = risen_receipt()
        row["omitted_segments"] = 1
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_room_body_and_displacement_cannot_be_forged(self):
        row = risen_receipt()
        row["lair_max"][0] = 0
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)
        row = risen_receipt()
        row["segments"][1]["displacement"] = .1
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_original_fresh_world_marker_is_required_and_exact(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "route.json"
            path.write_text(json.dumps(empty_receipt()) + "\n", encoding="utf-8")
            marker = path.with_name("fresh-world.marker")
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)
            marker.write_text("00000000-0000-0000-0000-000000000099\n", encoding="utf-8")
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)
            marker.write_text(empty_receipt()["fresh_world_run"] + "\n", encoding="utf-8")
            verify_file(path, SOURCE)
            marker.write_bytes(marker.read_bytes() + b" " * 128)
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)

    def test_byte_cap_includes_the_final_newline(self):
        raw = json.dumps(empty_receipt()).encode("utf-8")
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "route.json"
            path.with_name("fresh-world.marker").write_text(empty_receipt()["fresh_world_run"] + "\n", encoding="utf-8")
            path.write_bytes(raw + b" " * (LIMIT - len(raw) - 1) + b"\n")
            verify_file(path, SOURCE)
            path.write_bytes(path.read_bytes() + b"\n")
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)
            path.write_bytes(raw)
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)


if __name__ == "__main__":
    unittest.main()
