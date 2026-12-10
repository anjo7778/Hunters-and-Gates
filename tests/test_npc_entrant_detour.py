"""Negative controls for evidence authority, core clearance and bounded recovery."""
from __future__ import annotations

from copy import deepcopy
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

SPEC = importlib.util.spec_from_file_location(
    "verify_npc_entrant_detour", Path(__file__).resolve().parents[1] / "tools" / "verify_npc_entrant_detour.py")
V = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(V)
SOURCE = "a"*40
WORLD = "11111111-1111-4111-8111-111111111111"
IDENTITY = "22222222-2222-4222-8222-222222222222"


def unused():
    result = {"schema": 1, "scope": V.SCOPE, "diagnostic_only": True, "source_commit": SOURCE,
              "fresh_world_run": WORLD, "stage": 5, "instance": IDENTITY, "player": IDENTITY,
              "finder": IDENTITY, "original_drop": IDENTITY, "lair_min": [0, 0, 0], "lair_max": [30, 12, 30],
              "caps": deepcopy(V.CAPS), "direct_scan_positions": 24, "prospective_pick_rays": 0,
              "pending_fall": False, "last_wait": {}}
    for key in ("direct_scan_failures", "plans", "moves", "horizontal_moves", "fall_moves", "invalidations",
                "waits", "maximum_nodes", "maximum_edges", "maximum_support_probes", "maximum_waypoints",
                "maximum_segment", "maximum_finder_displacement", "minimum_replan_interval", "minimum_move_interval",
                "fall_searches", "fall_support_windows", "maximum_fall_windows", "falls_started", "falls_completed",
                "falls_invalidated", "maximum_fall_descent", "minimum_fall_search_interval"):
        result[key] = 0
    for kind in ("plan", "move", "fall_search"):
        result["first_"+kind] = {}
        result["last_"+kind] = {}
    return result


def horizontal():
    result = unused()
    result.update(direct_scan_failures=1, plans=1, moves=1, horizontal_moves=1, maximum_nodes=2,
                  maximum_edges=1, maximum_support_probes=1, maximum_waypoints=1, maximum_segment=1)
    plan = {"plan": 1, "game_time": 1000, "custody_elapsed_ticks": 20, "target": IDENTITY,
            "target_bounds": [17, 1, 7.4, 18.8, 3, 9.2], "start": [14, 1, 8], "native_range": 3,
            "player_eye_height": 1.62, "result": "found_supported_waypoint_route", "nodes": 2,
            "expanded_nodes": 2, "edge_candidates": 1, "neighbor_support_probes": 1, "support_faces_examined": 1,
            "blocked_edges": 0, "waypoints": 1, "tried_goals": 0, "goal": [15, 1, 8], "goal_is_attack_authority": False}
    move = {"sequence": 1, "game_time": 1000, "custody_elapsed_ticks": 20, "kind": "supported_horizontal_waypoint",
            "from": [14, 1, 8], "to": [15, 1, 8], "player_bounds_before": [13.7, 1, 7.7, 14.3, 2.8, 8.3],
            "core_bounds": [10, 1, 10, 10.25, 1.25, 10.25], "displacement": 1, "complete": True,
            "destination": [15, 1, 8], "destination_support": [15, 0, 8, 16, 1, 9], "to_supported": True,
            "actual_support": [15, 0, 8, 16, 1, 9], "original_endpoint_and_sweep_revalidated": True,
            "npc_displacement": 0, "npc_motion_target_ai_unchanged": True, "ticket_count": 10,
            "attack_authorized": False, "planned_target": IDENTITY, "current_target": IDENTITY, "fall": {}}
    result["first_plan"] = deepcopy(plan); result["last_plan"] = deepcopy(plan)
    result["first_move"] = deepcopy(move); result["last_move"] = deepcopy(move)
    return result


def falling():
    result = unused()
    result.update(direct_scan_failures=1, moves=2, fall_moves=2, maximum_segment=1, minimum_move_interval=1,
                  fall_searches=1, fall_support_windows=2, maximum_fall_windows=2, falls_started=1,
                  falls_completed=1, maximum_fall_descent=1.5)
    search = {"search": 1, "game_time": 1000, "custody_elapsed_ticks": 20, "from": [14, 2.5, 8],
              "player_bounds": [13.7, 2.5, 7.7, 14.3, 4.3, 8.3], "support_windows": 2, "window_height": 1,
              "room_min_y": 0, "result": "supported_landing_found", "landing": [14, 1, 8],
              "landing_support": [14, 0, 8, 15, 1, 9], "segments": 2}
    first = {"sequence": 1, "game_time": 1000, "custody_elapsed_ticks": 20, "kind": "supported_downward_recovery",
             "from": [14, 2.5, 8], "to": [14, 1.5, 8], "player_bounds_before": [13.7, 2.5, 7.7, 14.3, 4.3, 8.3],
             "core_bounds": [10, 1, 10, 10.25, 1.25, 10.25], "displacement": 1, "complete": False,
             "destination": [14, 1, 8], "destination_support": [14, 0, 8, 15, 1, 9],
             "to_supported": False, "actual_support": [], "original_endpoint_and_sweep_revalidated": True,
             "npc_displacement": 0, "npc_motion_target_ai_unchanged": True, "ticket_count": 10,
             "attack_authorized": False, "planned_target": IDENTITY, "current_target": IDENTITY,
             "fall": {"id": 1, "search": 1, "start": [14, 2.5, 8], "landing": [14, 1, 8], "segment": 1, "segments": 2}}
    last = deepcopy(first)
    last.update(sequence=2, game_time=1001, custody_elapsed_ticks=21, **{"from": [14, 1.5, 8]},
                to=[14, 1, 8], player_bounds_before=[13.7, 1.5, 7.7, 14.3, 3.3, 8.3], displacement=.5,
                complete=True, to_supported=True, actual_support=[14, 0, 8, 15, 1, 9])
    last["fall"]["segment"] = 2
    result["first_fall_search"] = deepcopy(search); result["last_fall_search"] = deepcopy(search)
    result["first_move"] = first; result["last_move"] = last
    return result


class EntrantDetourEvidenceTest(unittest.TestCase):
    def test_unused_and_actual_supported_detours_are_diagnostic_only(self):
        for receipt in (unused(), horizontal(), falling()):
            with self.subTest(moves=receipt["moves"]):
                verified = V.verify(receipt, SOURCE, WORLD, True)
                self.assertEqual("separate original gate", verified["native_acceptance"])

    def test_core_exclusion_cannot_be_bypassed_by_a_valid_destination(self):
        receipt = horizontal(); receipt["maximum_segment"] = 2**.5
        for key in ("first_plan", "last_plan"):
            receipt[key]["goal"] = [15, 1, 9]
        for key in ("first_move", "last_move"):
            receipt[key].update(to=[15, 1, 9], destination=[15, 1, 9], displacement=2**.5,
                core_bounds=[12.2, 1, 10.6, 12.45, 1.25, 10.85],
                destination_support=[15, 0, 9, 16, 1, 10], actual_support=[15, 0, 9, 16, 1, 10])
        core = receipt["first_move"]["core_bounds"]
        self.assertTrue(V.core_clear([13.7, 1, 7.7, 14.3, 2.8, 8.3], core))
        self.assertTrue(V.core_clear([14.7, 1, 8.7, 15.3, 2.8, 9.3], core))
        with self.assertRaisesRegex(ValueError, "core exclusion"):
            V.verify(receipt, SOURCE, WORLD)

    def test_forged_native_attack_or_changed_current_target_is_rejected(self):
        for field, value in (("attack_authorized", True), ("npc_displacement", 1), ("current_target", WORLD)):
            receipt = horizontal()
            for key in ("first_move", "last_move"):
                receipt[key][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                V.verify(receipt, SOURCE, WORLD)

    def test_supported_endpoints_and_finite_fall_sequence_are_required(self):
        for change in ("unsupported_end", "changed_landing", "skipped_segment", "upward"):
            receipt = falling()
            if change == "unsupported_end":
                receipt["last_move"].update(to_supported=False, actual_support=[])
            elif change == "changed_landing":
                receipt["last_move"]["destination_support"][4] = 1.25
            elif change == "skipped_segment":
                receipt["last_move"]["fall"]["segment"] = 1
            else:
                receipt["first_move"]["to"] = [14, 3.5, 8]
            with self.subTest(change=change), self.assertRaises(ValueError):
                V.verify(receipt, SOURCE, WORLD)

    def test_search_ray_and_cadence_limits_cannot_be_relaxed(self):
        for field, value in (("maximum_nodes", 1025), ("maximum_support_probes", 8193),
                             ("maximum_waypoints", 129), ("prospective_pick_rays", 1),
                             ("maximum_fall_windows", 17), ("direct_scan_failures", 0)):
            receipt = horizontal(); receipt[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                V.verify(receipt, SOURCE, WORLD)
        receipt = horizontal()
        receipt.update(plans=2, direct_scan_failures=2, minimum_replan_interval=19)
        receipt["last_plan"]["plan"] = 2
        with self.assertRaisesRegex(ValueError, "cadence"):
            V.verify(receipt, SOURCE, WORLD)

    def test_pending_fall_is_not_complete_native_custody(self):
        receipt = falling()
        receipt.update(falls_completed=0, pending_fall=True, moves=1, fall_moves=1, minimum_move_interval=0)
        receipt["last_move"] = deepcopy(receipt["first_move"])
        V.verify(receipt, SOURCE, WORLD)
        with self.assertRaisesRegex(ValueError, "unfinished entrant"):
            V.verify(receipt, SOURCE, WORLD, True)

    def test_source_marker_and_original_null_return_are_bound(self):
        receipt = horizontal()
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "npc-entrant-detour-observation.json"
            marker = path.with_name("fresh-world.marker")
            original_path = path.with_name("npc-entrant-approach-observation.json")
            original = {key: receipt[key] for key in ("source_commit", "fresh_world_run", "instance", "player", "finder")}
            original.update(scope="original_native_entrant_approach", no_candidate_calls=1)
            path.write_text(json.dumps(receipt)+"\n", encoding="utf-8"); marker.write_text(WORLD+"\n", encoding="utf-8")
            original_path.write_text(json.dumps(original)+"\n", encoding="utf-8")
            V.verify_file(path, SOURCE, True)
            marker.write_text(IDENTITY+"\n", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "marker"):
                V.verify_file(path, SOURCE)
            marker.write_text(WORLD+"\n", encoding="utf-8"); original["no_candidate_calls"] = 0
            original_path.write_text(json.dumps(original)+"\n", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "null-return"):
                V.verify_file(path, SOURCE)
            with self.assertRaisesRegex(ValueError, "source"):
                V.verify(receipt, "b"*40, WORLD)

    def test_newline_inclusive_byte_bound_and_regular_files(self):
        receipt = unused()
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "npc-entrant-detour-observation.json"
            path.write_bytes(b" " * (V.LIMIT+1))
            with self.assertRaisesRegex(ValueError, "byte bound"):
                V.read_bytes(path, V.LIMIT)
            path.unlink(); path.mkdir()
            with self.assertRaisesRegex(ValueError, "regular"):
                V.read_bytes(path, V.LIMIT)


if __name__ == "__main__":
    unittest.main()
