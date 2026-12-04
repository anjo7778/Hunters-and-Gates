"""Contract tests only; these synthetic dictionaries are never runtime evidence."""
import copy
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_modern_ferry as gate


def native_wait(start=0, origin="11", destination="12"):
    """Synthetic contract fixture; no native observation is manufactured by this test."""
    schedules = [
        {"siding": "-100", "vehicle": "42", "depot": "-200", "circuit_millis": 100_000,
         "repeat_millis": 600_000, "departures": [100, 200_100, 400_100], "maximum_gap_millis": 200_000,
         "active_at_entry": False, "serves_itinerary": True, "manual": False, "max_vehicles": 1,
         "repeat_infinitely": False, "use_real_time": False, "path_sections": 12,
         "routes": [{"route": "71", "platforms": ["11", "12", "11"]}]},
        {"siding": "100", "vehicle": "43", "depot": "200", "circuit_millis": 150_000,
         "repeat_millis": 600_000, "departures": [200, 300_200], "maximum_gap_millis": 300_000,
         "active_at_entry": True, "serves_itinerary": False, "manual": False, "max_vehicles": 1,
         "repeat_infinitely": False, "use_real_time": False, "path_sections": 16,
         "routes": [{"route": "72", "platforms": ["21", "22", "21"]}]},
    ]
    final = copy.deepcopy(schedules)
    for row in final:
        del row["active_at_entry"]
        row["active_at_capture"] = row["vehicle"] == "42"
    entry = 1_000_000 + start * 50
    # A:100000+200000+10000+50; B:150000+300000+10000+50.
    # Rotation770100 plus the already active B's residual160050 =930150.
    return {
        "schema": 1, "policy": "finite_native_ferry_rotation_v1", "quantum_millis": 50,
        "stop_grace_millis": 10_000, "stall_wall_limit_millis": 240_000,
        "fixture_total_limit_millis": 2_700_000, "origin_platform": origin,
        "destination_platform": destination, "native_route": "71", "entry_server_tick": start,
        "entry_native_millis": entry, "component_section_count": 32, "schedules": schedules,
        "final_schedules": final, "rotation_millis": 770_100, "residual_millis": 160_050,
        "budget_millis": 930_150, "budget_ticks": 18_603, "deadline_native_millis": entry + 930_150,
        "entry_fleet": [
            {"vehicle": row["vehicle"], "siding": row["siding"], "on_route": row["active_at_entry"],
             "head": [10 + index, 63, 20], "current_platform": "0", "next_platform": "0",
             "current_route": "0", "next_route": "0", "door_multiplier": -1}
            for index, row in enumerate(schedules)
        ],
        "progress": [
            {"server_tick": start, "native_millis": entry, "wall_elapsed_millis": 0, "riding_native_vehicle": ""},
            {"server_tick": start + 1, "native_millis": entry + 50,
             "wall_elapsed_millis": 100, "riding_native_vehicle": "42"},
        ],
        "schedule_revalidations": 2, "boarded_native_vehicle": "42",
        "boarded_server_tick": start + 1, "boarded_native_millis": entry + 50,
    }


def receipt(index, origin, destination, before):
    start = index * 200
    leg = {"mode": "FERRY", "origin": origin, "destination": destination, "native_vehicle": "42",
           "native_model": "oak_boat_medium_two_level", "start_tick": start + 1, "arrival_tick": start + 100,
           "travelled_metres": 20, "countries": [0],
           "door": {"native_platform_validation": True, "native_model": "oak_boat_medium_two_level", "car": 0,
                    "native_door_box": [0, 0, 0, 1, 2, 1], "world_target": [0, 64, 0]},
           "samples": [{"tick": start + 1, "position": [0, 64, 0], "native_vehicle": "42", "arrived": False},
                       {"tick": start + 100, "position": [20, 64, 0], "native_vehicle": "42", "arrived": True}]}
    leg["native_wait"] = native_wait(start, "11" if index == 0 else "12", "12" if index == 0 else "11")
    leg["alighting"] = {"native_vehicle": "42", "destination_platform": "12" if index == 0 else "11"}
    return {"ticket": f"00000000-0000-0000-0000-{index + 1:012d}", "origin": origin, "destination": destination,
            "paid": 2, "gold_before": before, "gold_after": before - 2, "start_tick": start, "arrival_tick": start + 101,
            "route_preload_requests": 0, "endpoint_chunk_requests": 2, "chartered_native_aircraft": "0", "legs": [leg]}


def fixture():
    a = receipt(0, "f/0/0/port/0", "f/0/0/island_estate/0", 100)
    b = receipt(1, a["destination"], a["origin"], 98)
    identities = {key: "a" * 64 for key in gate.foundation.IDENTITIES}
    return {"schema": 1, "fixture": "coastal_ferry", "source_commit": "a" * 40, "status": "passed", "error": None,
            "current_step": "startup", "screen": "net.minecraft.client.gui.screens.TitleScreen",
            "recorded_at": "2026-12-01T00:00:00Z", "checks": list(gate.CHECKS),
            "world": {"seed": 23, "countries": 2, "country_size": 1024, "regional_sites_per_country": 1,
                      "coastal_sites": 1, "identities": identities},
            "services": {"native_fleet_saved": ["42", "43"], "gold_saved": 96},
            "reload": {"native_fleet": ["42", "43"], "wallet": 96, "identities": identities,
                       "city_terrain_resampled": False, "game_tick_delta": 2, "native_millis_delta": 100},
            "journeys": {"coastal_ferry_journey": a, "return_ferry_journey": b,
                         "native_passenger_reload": {"tickets": [a["ticket"], b["ticket"]], "arrived_count": 2,
                                                     "duplicate_ticket_count": 0, "route_preload_requests": 0}}}


class FerryEvidenceContractTest(unittest.TestCase):
    def test_distinct_paid_return_tickets_require_native_door_movement_and_reload(self):
        self.assertEqual(2, gate.validate(fixture(), "a" * 40, 23)["ferry_journeys"])

    def test_geometry_diagnostics_are_separate_from_actual_journey_receipts(self):
        value = fixture()
        geometry = {"cases": 54, "points_per_case": 3, "maximum_error": 0,
                    "scope": "Geometry equivalence only; no native journey or movement acceptance"}
        value["journeys"]["air_pose_math"] = geometry
        with self.assertRaisesRegex(ValueError, "exactly the two actual native journeys"):
            gate.validate(value, "a" * 40, 23)
        del value["journeys"]["air_pose_math"]
        value["native_journey_observations"] = {"air_pose_math": geometry}
        self.assertEqual(2, gate.validate(value, "a" * 40, 23)["ferry_journeys"])

    def test_semantically_false_success_records_are_rejected(self):
        changes = (
            lambda r: r.update(fixture="modern_complete"),
            lambda r: r.update(source_commit="b" * 40),
            lambda r: r["world"].update(coastal_sites=0),
            lambda r: r["reload"].update(native_fleet=["43"]),
            lambda r: r["reload"].update(native_millis_delta=100_000),
            lambda r: r["journeys"]["coastal_ferry_journey"].update(route_preload_requests=1),
            lambda r: r["journeys"]["coastal_ferry_journey"]["legs"][0].update(mode="FLIGHT"),
            lambda r: r["journeys"]["coastal_ferry_journey"]["legs"][0]["door"].update(native_platform_validation=False),
            lambda r: r["journeys"]["coastal_ferry_journey"]["legs"][0]["samples"][-1].update(native_vehicle="43"),
            lambda r: r["journeys"]["return_ferry_journey"].update(ticket=r["journeys"]["coastal_ferry_journey"]["ticket"]),
            lambda r: r["journeys"]["return_ferry_journey"].update(gold_before=101),
            lambda r: r["journeys"]["native_passenger_reload"].update(arrived_count=1),
        )
        for change in changes:
            with self.subTest(change=change):
                value = copy.deepcopy(fixture()); change(value)
                with self.assertRaises((ValueError, AssertionError)): gate.validate(value, "a" * 40, 23)

    def test_new_gate_requires_the_actual_frozen_wait_receipt(self):
        value = fixture()
        del value["journeys"]["coastal_ferry_journey"]["legs"][0]["native_wait"]
        with self.assertRaisesRegex(ValueError, "Frozen native ferry wait"):
            gate.validate(value, "a" * 40, 23)

    def test_unrelated_air_geometry_receipt_cannot_expand_the_exact_ferry_profile(self):
        value = fixture()
        value["journeys"]["air_pose_math"] = {"cases": 54, "points_per_case": 3,
                                             "maximum_error": 0.0, "tolerance": 1e-5}
        with self.assertRaisesRegex(ValueError, "exactly the two actual native journeys"):
            gate.validate(value, "a" * 40, 23)

    def test_ci_cli_rejects_missing_clock_pause_before_inspecting_images(self):
        # All ordinary journey/reopen metadata passes, but this run never
        # performed the pause. Exercise the real CLI flag through both layers.
        with tempfile.TemporaryDirectory() as directory:
            (Path(directory) / "result.json").write_text(json.dumps(fixture()))
            result = subprocess.run(
                [sys.executable, gate.__file__, "--evidence", directory,
                 "--expected-source", "a" * 40, "--expected-seed", "23", "--require-clock-pause"],
                capture_output=True, text=True, check=False)
        self.assertNotEqual(0, result.returncode)
        self.assertIn("The required native clock pause was not observed", result.stderr)

    def test_native_origin_binds_to_the_actual_return_alighting_platform(self):
        value = fixture()
        wait = value["journeys"]["coastal_ferry_journey"]["legs"][0]["native_wait"]
        wait["origin_platform"] = "99"
        for key in ("schedules", "final_schedules"):
            wait[key][0]["routes"][0]["platforms"] = ["99", "12", "99"]
        # The changed schedule is internally consistent and still reaches12,
        # but the actual return trip alights at11, not the claimed origin99.
        with self.assertRaisesRegex(ValueError, "reverse the original actual"):
            gate.validate(value, "a" * 40, 23)


class NativeTimetableEvidenceContractTest(unittest.TestCase):
    """These dictionaries test validation rules; they are not rendered game evidence."""

    @staticmethod
    def validate(wait, boarding=1):
        return gate.verify_native_timetable.validate(
            wait, {"native_vehicle": "42", "start_tick": boarding,
                   "alighting": {"native_vehicle": "42", "destination_platform": "12"}}, 0, {"42", "43"})

    def test_complete_rotation_includes_active_nonserving_siding(self):
        self.assertEqual(
            {"budget_millis": 930_150, "progress_samples": 2, "sidings": 2},
            self.validate(native_wait()))

    def test_rounds_the_complete_native_budget_up_to_one_real_quantum(self):
        wait = native_wait()
        for key in ("schedules", "final_schedules"):
            wait[key][0]["circuit_millis"] = 100_001
        wait.update(rotation_millis=770_101, budget_millis=930_200, budget_ticks=18_604,
                    deadline_native_millis=1_930_200)
        self.assertEqual(930_200, self.validate(wait)["budget_millis"])

    def test_real_native_progress_can_span_multiple_wall_step_intervals(self):
        wait = native_wait()
        wait["progress"] = [
            {"server_tick": tick, "native_millis": 1_000_000 + tick * 50,
             "wall_elapsed_millis": wall, "riding_native_vehicle": "42" if tick == 6000 else ""}
            for tick, wall in ((0, 0), (2000, 200_000), (4000, 400_000), (6000, 600_000))
        ]
        wait.update(schedule_revalidations=4, boarded_server_tick=6000, boarded_native_millis=1_300_000)
        self.assertEqual(4, self.validate(wait, 6001)["progress_samples"])

    def test_changed_or_shrinking_native_schedules_are_rejected(self):
        changes = (
            lambda w: w["final_schedules"].pop(),
            lambda w: w["final_schedules"][0]["departures"].__setitem__(1, 200_101),
            lambda w: w["final_schedules"][0].update(circuit_millis=100_001),
            lambda w: w["final_schedules"][0].update(vehicle="43"),
            lambda w: w["final_schedules"][0]["routes"][0].update(platforms=["11", "12", "13"]),
            lambda w: w["schedules"][0].update(manual=True),
            lambda w: w["schedules"][0].update(repeat_infinitely=True),
            lambda w: w["schedules"][0].update(use_real_time=True),
            lambda w: w["schedules"][0].update(max_vehicles=2),
            lambda w: w["schedules"][0].update(active_at_entry=True),
            lambda w: w["schedules"][0].update(siding="0100"),
            lambda w: w["schedules"][0].update(serves_itinerary=False),
            lambda w: w["schedules"][1].update(serves_itinerary=True),
            lambda w: w["entry_fleet"].pop(),
            lambda w: w["entry_fleet"][1].update(on_route=False),
            lambda w: w.update(schedule_revalidations=1),
        )
        for change in changes:
            with self.subTest(change=change):
                wait = native_wait(); change(wait)
                with self.assertRaises(ValueError): self.validate(wait)

    def test_cyclic_wrap_missing_slots_and_component_caps_are_checked(self):
        changes = (
            lambda w: w["schedules"][0].update(departures=[]),
            lambda w: w["schedules"][0].update(departures=[100, 100]),
            lambda w: w["schedules"][0].update(departures=[100, 0]),
            lambda w: w["schedules"][0].update(departures=[100, 600_100]),
            lambda w: w["schedules"][0].update(departures=[-1, 100]),
            lambda w: w["schedules"][0].update(departures=[True, 100]),
            lambda w: w["schedules"][0].update(maximum_gap_millis=199_999),
            lambda w: w["schedules"][1].update(maximum_gap_millis=1),
            lambda w: w["schedules"][0].update(departures=list(range(4097))),
            lambda w: w.update(schedules=w["schedules"] * 33),
            lambda w: w["schedules"][0]["routes"][0].update(platforms=["11"] * 4097),
            lambda w: w["schedules"][0].update(routes=w["schedules"][0]["routes"] * 257),
            lambda w: w["schedules"][0].update(repeat_millis=2**63 - 1),
        )
        for change in changes:
            with self.subTest(change=change):
                wait = native_wait(); change(wait)
                with self.assertRaises(ValueError): self.validate(wait)

    def test_reported_allowances_cannot_be_raised_lowered_or_rebased(self):
        for key in ("rotation_millis", "residual_millis", "budget_millis", "budget_ticks", "deadline_native_millis"):
            for delta in (-50, 50):
                with self.subTest(key=key, delta=delta):
                    wait = native_wait(); wait[key] += delta
                    with self.assertRaises(ValueError): self.validate(wait)
        for key, value in (
            ("policy", "another_policy"), ("quantum_millis", 100), ("stop_grace_millis", 20_000),
            ("stall_wall_limit_millis", 600_000), ("fixture_total_limit_millis", 3_600_000), ("fixture_total_limit_millis", 4_500_000), ("fixture_total_limit_millis", 6_300_000), ("fixture_total_limit_millis", 7_200_000),
            ("schema", True), ("entry_native_millis", 2**63 - 1),
        ):
            with self.subTest(key=key):
                wait = native_wait(); wait[key] = value
                with self.assertRaises(ValueError): self.validate(wait)

    def test_regressing_or_fabricated_native_clock_is_rejected(self):
        changes = (
            lambda w: w["progress"][0].update(wall_elapsed_millis=1),
            lambda w: w["progress"][0].update(native_millis=1_000_050),
            lambda w: w["progress"][1].update(server_tick=-1),
            lambda w: w["progress"][1].update(native_millis=999_950),
            lambda w: w["progress"][1].update(native_millis=1_000_051),
            lambda w: w["progress"][1].update(native_millis=1_000_150),
            lambda w: w["progress"][1].update(wall_elapsed_millis=-1),
            lambda w: w["progress"][1].update(wall_elapsed_millis=240_001),
            lambda w: w["progress"][1].update(native_millis=w["deadline_native_millis"] + 50),
            lambda w: w["progress"][1].update(server_tick=True),
            lambda w: w["progress"][1].update(wall_elapsed_millis=2_700_001),
        )
        for change in changes:
            with self.subTest(change=change):
                wait = native_wait(); change(wait)
                with self.assertRaises(ValueError): self.validate(wait)

    def test_equal_clock_heartbeats_do_not_extend_the_stall_guard(self):
        wait = native_wait()
        wait["progress"] = [
            {"server_tick": tick, "native_millis": 1_000_000 + tick * 50,
             "wall_elapsed_millis": wall, "riding_native_vehicle": "42" if tick == 1 else ""}
            for tick, wall in ((0, 0), (0, 200_000), (1, 240_001))
        ]
        wait["schedule_revalidations"] = 3
        with self.assertRaisesRegex(ValueError, "stall guard"):
            self.validate(wait)

    def test_final_server_boarding_binds_the_paid_original_vessel_and_clock(self):
        changes = (
            lambda w: w.update(boarded_native_vehicle="43"),
            lambda w: w.update(boarded_server_tick=0),
            lambda w: w.update(boarded_native_millis=1_000_000),
            lambda w: w["progress"][-1].update(riding_native_vehicle=""),
            lambda w: w["progress"][-1].update(riding_native_vehicle="43"),
            lambda w: w["progress"][0].update(riding_native_vehicle="42"),
            lambda w: w["final_schedules"][0].update(active_at_capture=False),
            lambda w: w["final_schedules"][1].update(active_at_capture=True),
        )
        for change in changes:
            with self.subTest(change=change):
                wait = native_wait(); change(wait)
                with self.assertRaises(ValueError): self.validate(wait)

    def test_internally_consistent_wrong_itinerary_cannot_replace_actual_alighting(self):
        wait = native_wait()
        wait["destination_platform"] = "99"
        for key in ("schedules", "final_schedules"):
            wait[key][0]["routes"][0]["platforms"] = ["11", "99", "11"]
        with self.assertRaisesRegex(ValueError, "actual native destination"):
            self.validate(wait)


if __name__ == "__main__":
    unittest.main()
