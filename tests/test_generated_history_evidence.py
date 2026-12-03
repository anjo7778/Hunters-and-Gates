"""Synthetic contract controls for generated-city history; never gameplay evidence."""
import copy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_generated_history_repair as repair
import verify_generated_history_memorial as memorial
from verify_modern_smoke import IDENTITIES

SOURCE = "a" * 40
SEED = 24
PLAYER = "00000000-0000-0000-0000-000000000001"
JOB = "00000000-0000-0000-0000-000000000002"
INCIDENT = "00000000-0000-0000-0000-000000000003"
TRIP = "00000000-0000-0000-0000-000000000004"
CIVILIAN = "00000000-0000-0000-0000-000000000005"
OTHER = "00000000-0000-0000-0000-000000000006"
WORKSHOP = "f/0/1/workshop/0"
PARK = "f/0/1/park/0"
ORIGINAL = "Block{minecraft:light_blue_stained_glass}"
REGION = repair.named("huntersgates:history:country:v1:42:0")


def report(gate, kind):
    plans = {key: "b" * 64 for key in IDENTITIES}
    return {"schema": 1, "fixture": kind, "source_commit": SOURCE,
            "status": "passed", "error": None, "current_step": "startup",
            "screen": "net.minecraft.client.gui.screens.TitleScreen",
            "checks": list(gate.CHECKS), "explicit_chunk_requests": 40,
            "world": {"seed": SEED, "identities": dict(plans)},
            "reload": {"identities": dict(plans), "player": PLAYER}}


def repair_report(restored=4):
    result = report(repair, "generated_history_repair")
    kind = "CITY_REPAIR_COMPLETED" if restored == 4 else "CITY_REPAIR_PARTIAL"
    start = repair.named(f"huntersgates:history:city:v1:{JOB}:CITY_REPAIR_STARTED")
    final = repair.named(f"huntersgates:history:city:v1:{JOB}:{kind}")
    result["facilities"] = {WORKSHOP: {"kind": "WORKSHOP", "complete": True,
                                      "bounds": [100, 60, 200, 131, 100, 231]}}
    result["services"] = {"repair_job": JOB, "facility": WORKSHOP,
        "country": 0, "city": 1, "player": PLAYER, "position": [108, 70, 202],
        "original": ORIGINAL, "damaged": "minecraft:air", "restored_block": ORIGINAL,
        "original_blocks": 4, "restored": restored, "cursor": 4,
        "observed_cycle": 10, "started_cycle": 11, "final_cycle": 11,
        "repair_clock": {"interval": 24000, "initial_cycle": 10, "last_simulation_tick": 2000,
                         "entry_tick": 2100, "boundary_tick": 26000,
                         "checkpoints": [2000+x for x in [*range(1200,23400,1200),23400]]},
        "damage_game_tick": 25410, "repair_finish_tick": 26050,
        "repair_finish_cycle": 11, "repair_finish_last_simulation_tick": 26000,
        "history_seed": "42", "region": REGION, "started_id": start, "final_id": final,
        "final_kind": kind, "final_cause": start}
    result["reload"].update(repair_job=JOB, started_id=start, final_id=final,
                            restored_block=ORIGINAL)
    return result


def memorial_report():
    result = report(memorial, "generated_history_memorial")
    park_id = repair.named("huntersgates:" + PARK)
    root = repair.named(f"huntersgates:history:city:v1:{INCIDENT}:CITY_FIRE_REPORTED")
    closure = repair.named(f"huntersgates:history:city:v1:{INCIDENT}:CITY_CLOSED_OBSERVED")
    plaque = repair.named(f"huntersgates:history:city:v1:{park_id}:CITY_MEMORIAL_INSTALLED")
    ticket = {"trip": TRIP, "civilian": CIVILIAN, "actor_kind": "CIVILIAN",
              "purpose": "EMERGENCY", "status": "ARRIVED",
              "origin": "f/0/1/apartment/0", "destination": "f/0/1/school/0",
              "routes": ["rescue/road/fixture"], "paid": 0,
              "created_cycle": 101, "completed_cycle": 110}
    result["facilities"] = {PARK: {"kind": "PARK", "complete": True,
                                  "bounds": [100, 60, 200, 131, 100, 231]}}
    result["services"] = {"park": PARK, "park_identity": park_id, "country": 0,
        "city": 1, "player": PLAYER, "fire_position": [116, 70, 216],
        "memorial_position": [107, 70, 207], "actual_fire_placed": True,
        "geometry_preflight": {"base_loaded": True, "fire_loaded": True,
                               "base_position": [107,70,207], "fire_position": [116,70,216],
                               "base_state": "Block{minecraft:air}", "sign_state": "Block{minecraft:air}",
                               "fire_state": "Block{minecraft:air}",
                               "ground_state": "Block{minecraft:grass_block}[snowy=false]",
                               "template_ground": "Block{minecraft:grass_block}[snowy=false]",
                               "fire_ground": "Block{minecraft:smooth_stone}"},
        "native_incident_closed": True, "fire_absent": True, "waxed_both_faces": True,
        "stimulus_cycle": 10, "stimulus_game_tick": 2000, "root_cycle": 11,
        "closure_cycle": 12, "memorial_cycle": 13, "history_seed": "42",
        "region": REGION, "incident": INCIDENT, "root_id": root, "closure_id": closure,
        "memorial_id": plaque, "closure_cause": root, "memorial_cause": closure,
        "inscription": ["City remembrance", "City fire", "Response closed", "Cycle 12"],
        "evacuation": dict(ticket, health=20, affected_count=4, observed_game_tick=2210,
                           hospital="f/0/1/hospital/0", shelter="f/0/1/school/0")}
    result["reload"].update(incident=INCIDENT, trip=TRIP, root_id=root,
        closure_id=closure, memorial_id=plaque, waxed_both_faces=True,
        evacuation=copy.deepcopy(ticket))
    return result


def mutate(result, path, value):
    target = result
    for key in path[:-1]:
        target = target[key]
    target[path[-1]] = value
    return result


class GeneratedHistoryContractTests(unittest.TestCase):
    def test_completed_and_partial_repairs_are_distinct(self):
        self.assertEqual(repair.validate(repair_report(), SOURCE, SEED)["final_kind"],
                         "CITY_REPAIR_COMPLETED")
        self.assertEqual(repair.validate(repair_report(3), SOURCE, SEED)["final_kind"],
                         "CITY_REPAIR_PARTIAL")
        self.assertTrue(memorial.validate(memorial_report(), SOURCE, SEED)["same_world_reopen"])

    def test_repair_rejects_false_causality_and_reopen(self):
        changes = [
            (("source_commit",), "c" * 40), (("status",), "failed"),
            (("explicit_chunk_requests",), 2049), (("services", "restored"), 0),
            (("services", "restored"), True), (("services", "cursor"), 3),
            (("services", "restored"), 3), (("services", "started_cycle"), 10),
            (("services", "final_cycle"), 9), (("services", "position"), [109, 70, 202]),
            (("services", "damaged"), ORIGINAL), (("services", "restored_block"), "minecraft:air"),
            (("services", "region"), OTHER), (("services", "final_cause"), OTHER),
            (("services", "final_id"), OTHER), (("services", "city"), 2),
            (("facilities", WORKSHOP, "complete"), False), (("reload", "player"), OTHER),
            (("reload", "repair_job"), OTHER), (("reload", "restored_block"), "minecraft:air"),
            (("reload", "final_id"), OTHER), (("reload", "identities"), {}),
            (("services", "repair_clock", "interval"), 1200),
            (("services", "repair_clock", "boundary_tick"), 25999),
            (("services", "repair_clock", "initial_cycle"), 9),
            (("services", "repair_clock", "checkpoints"), [25400]),
            (("services", "repair_clock", "checkpoints"), [25400]+[25000]*19),
            (("services", "damage_game_tick"), 26000),
            (("services", "damage_game_tick"), 25399),
            (("services", "repair_finish_last_simulation_tick"), 25999),
            (("services", "repair_finish_tick"), 25999),
            (("services", "repair_finish_cycle"), 10),
        ]
        for path, value in changes:
            with self.subTest(path=path, value=value), self.assertRaises(ValueError):
                repair.validate(mutate(repair_report(), path, value), SOURCE, SEED)

    def test_memorial_rejects_unrelated_or_unfinished_emergency(self):
        changes = [
            (("services", "park_identity"), OTHER), (("services", "city"), 2),
            (("services", "memorial_position"), [108, 70, 207]),
            (("services", "geometry_preflight", "base_loaded"), False),
            (("services", "geometry_preflight", "fire_loaded"), False),
            (("services", "geometry_preflight", "base_position"), [108,70,207]),
            (("services", "geometry_preflight", "base_state"), "Block{minecraft:stone}"),
            (("services", "geometry_preflight", "ground_state"), "Block{minecraft:dirt}"),
            (("services", "geometry_preflight", "fire_ground"), "Block{minecraft:grass_block}"),
            (("services", "native_incident_closed"), False), (("services", "fire_absent"), False),
            (("services", "waxed_both_faces"), 1), (("services", "closure_cycle"), 9),
            (("services", "memorial_cycle"), 11), (("services", "closure_cause"), OTHER),
            (("services", "memorial_cause"), OTHER), (("services", "region"), OTHER),
            (("services", "inscription"), ["Invented closure"]),
            (("services", "evacuation", "health"), 0),
            (("services", "evacuation", "affected_count"), 65),
            (("services", "evacuation", "paid"), 1),
            (("services", "evacuation", "destination"), "f/0/1/workshop/0"),
            (("services", "evacuation", "created_cycle"), 99),
            (("services", "evacuation", "completed_cycle"), 112),
            (("services", "evacuation", "actor_kind"), "PLAYER"),
            (("services", "evacuation", "purpose"), "COMMUTE"),
            (("services", "evacuation", "status"), "TRAVELLING"),
            (("services", "evacuation", "routes"), []),
            (("reload", "incident"), OTHER), (("reload", "trip"), OTHER),
            (("reload", "memorial_id"), OTHER), (("reload", "player"), OTHER),
            (("reload", "evacuation", "civilian"), OTHER),
            (("reload", "evacuation", "routes"), ["unrelated"]),
            (("reload", "evacuation", "paid"), False),
            (("reload", "evacuation", "completed_cycle"), 111),
        ]
        for path, value in changes:
            with self.subTest(path=path, value=value), self.assertRaises(ValueError):
                memorial.validate(mutate(memorial_report(), path, value), SOURCE, SEED)

    def test_missing_duplicate_and_out_of_order_checks_fail_closed(self):
        for gate, factory in [(repair, repair_report), (memorial, memorial_report)]:
            for mode in ("missing", "duplicate", "reorder"):
                result = factory()
                checks = result["checks"]
                if mode == "missing":
                    checks.pop(5)
                elif mode == "duplicate":
                    checks.append(checks[5])
                else:
                    checks[5], checks[6] = checks[6], checks[5]
                with self.subTest(gate=gate.__name__, mode=mode), self.assertRaises(ValueError):
                    gate.validate(result, SOURCE, SEED)


if __name__ == "__main__":
    unittest.main()
