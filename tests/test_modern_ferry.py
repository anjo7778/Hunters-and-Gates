"""Contract tests only; these synthetic dictionaries are never runtime evidence."""
import copy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_modern_ferry as gate


def receipt(index, origin, destination, before):
    start = index * 200
    leg = {"mode": "FERRY", "origin": origin, "destination": destination, "native_vehicle": "42",
           "native_model": "oak_boat_medium_two_level", "start_tick": start + 1, "arrival_tick": start + 100,
           "travelled_metres": 20, "countries": [0],
           "door": {"native_platform_validation": True, "native_model": "oak_boat_medium_two_level", "car": 0,
                    "native_door_box": [0, 0, 0, 1, 2, 1], "world_target": [0, 64, 0]},
           "samples": [{"tick": start + 1, "position": [0, 64, 0], "native_vehicle": "42", "arrived": False},
                       {"tick": start + 100, "position": [20, 64, 0], "native_vehicle": "42", "arrived": True}]}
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
            "services": {"native_fleet_saved": ["42"], "gold_saved": 96},
            "reload": {"native_fleet": ["42"], "wallet": 96, "identities": identities,
                       "city_terrain_resampled": False, "game_tick_delta": 2, "native_millis_delta": 100},
            "journeys": {"coastal_ferry_journey": a, "return_ferry_journey": b,
                         "native_passenger_reload": {"tickets": [a["ticket"], b["ticket"]], "arrived_count": 2,
                                                     "duplicate_ticket_count": 0, "route_preload_requests": 0}}}


class FerryEvidenceContractTest(unittest.TestCase):
    def test_distinct_paid_return_tickets_require_native_door_movement_and_reload(self):
        self.assertEqual(2, gate.validate(fixture(), "a" * 40, 23)["ferry_journeys"])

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


if __name__ == "__main__":
    unittest.main()
