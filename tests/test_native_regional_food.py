"""Checker rejection controls only; these dictionaries are not native evidence."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_regional_food as proof


def uid(n):
    return str(uuid.UUID(int=n))


def motion(entity, travelled):
    return {"entity": entity, "observations": 1000, "maximum_step": .5,
            "travelled": travelled, "start": [0., 64., 0.], "end": [0., 64., 0.]}


def journey(sequence, report, complete=True):
    start = sequence * 1000
    ticks = {name: start + index * 20 for index, name in enumerate((
        "admitted", "origin_terminal", "truck_started", "driver_returned", "truck_arrived",
        "receiver_terminal", "receiver_store", "ready_primary_observed", "receiver_primary_observed",
        "source_ack_primary_observed", "ticket_retirement_primary_observed"))}
    if not complete:
        for name in ("truck_arrived", "receiver_terminal", "receiver_store", "ready_primary_observed",
                     "receiver_primary_observed", "source_ack_primary_observed", "ticket_retirement_primary_observed"):
            ticks[name] = -1
    row = {"sequence": sequence, "shipment": f"shipment:{sequence}", "source": "food/regional_native/warehouse",
           "destination": report["store"], "commodity": "minecraft:bread", "quantity": 4, "invoice": 12,
           "position": {"dimension": "minecraft:overworld", "x": 64, "y": 65, "z": 8},
           "courier": uid(100 + sequence), "receiver": report["receiver"], "vehicle": uid(200 + sequence),
           "entity": uid(300 + sequence), "fare": 5, "road_distance": 64., "complete": complete, "ticks": ticks,
           "observed_ticks": 1000, "walk_search_guard": {"observations": 1000, "body_search_radius": 40,
               "target_search_radius": 8, "scene_chunks": 144, "adaptive_loading": False},
           "road_search_guard": {"observations": 800, "loaded_ahead_radius": 4, "scene_chunks": 144, "adaptive_loading": False}}
    cargo, row["ticket"] = proof.freight(row, report["origin"], report["destination_parking"])
    row["driver_motion"] = motion(row["courier"], 60.)
    row["receiver_motion"] = motion(row["receiver"], 20. if complete else 0.)
    row["truck_motion"] = motion(row["entity"], 64. if complete else 10.)
    def handoff(leg, terminal, tick):
        return {"leg": leg, "terminal": terminal, "tick": tick, "ticket": row["ticket"], "cargo": cargo,
                "vehicle": row["vehicle"], "entity": row["entity"], "generation": 1, "native_registered_generation": 1,
                "h_speed": 0., "horizontal_velocity": 0., "berth_distance": 2., "position": [2., 64., 0.], "berth": [0., 64., 0.]}
    row["handoffs"] = {"loading": handoff("loading", report["origin"], ticks["origin_terminal"]),
                       "arrival": handoff("arrival", report["destination_parking"], ticks["truck_arrived"]) if complete else None}
    return row


def reports():
    source = "a" * 40
    fresh = {"schema": 1, "phase": "fresh", "status": "passed", "failure": None, "source": source,
             "run_id": uid(1), "session": uid(2), "process_id": 1001, "receiver": uid(3), "owner": uid(4),
             "observer": uid(5), "infrastructure": "b" * 64, "origin": "native-parking/" + "1" * 64,
             "destination_parking": "native-parking/" + "2" * 64, "store": "native-storefront/" + "3" * 64,
             "maximum_chunks": 144, "maximum_parking_observations": 64,
             "chunks": [[x, z] for x in range(12) for z in range(12)], "original_native_scenes": {"parking": "c" * 64},
             "checks": sorted(proof.REQUIRED["fresh"]), "observations": {
                 "full_food_plan": {"fingerprint": "d" * 64, "sites": 19, "placements": 10000},
                 "scene_allocation": {"probe_chunks": [[0, 0], [1, 0]], "required_chunks_before_padding": 105,
                     "final_chunks": 144, "maximum_chunks": 144, "measured_cases": 8,
                     "frozen_before_commission": True, "adaptive_loading_during_movement": False,
                     "body_search_radius": 40, "target_search_radius": 8, "query_observations": 400},
                 "original_pre_bootstrap_approval": {"approved": True, "commissioned": False, "bootstrap_absent": True,
                     "fingerprint": "d" * 64, "sites": 19, "placements": 10000, "queue_cursor": 10000},
                 "employee_scope": "declared_original_citylife_household_and_employment; native_population_generation_not_qualified",
                 "employee_paid_wages": 8}}
    fresh["deliveries"] = [journey(1, fresh), journey(2, fresh)]
    unfinished = fresh["unfinished_journey"] = journey(3, fresh, False)
    cargo, _ = proof.freight(unfinished, fresh["origin"], fresh["destination_parking"])
    fresh["closure"] = {"original": "minecraft:air", "closed": "minecraft:chest", "fresh_hold_ticks": 40,
                        "held": {k: unfinished[k] for k in ("ticket", "entity", "vehicle", "fare")}}
    fresh["closure"]["held"]["cargo"] = cargo
    fresh["closure"]["receiver"] = {"entity": fresh["receiver"], "saved_cell": [0, 64, 0],
                                      "observed_position": [0., 64., 0.], "loaded_bodies": 1}
    reopen = deepcopy(fresh)
    reopen.update(phase="reopen", process_id=1002, session=uid(6), checks=sorted(proof.REQUIRED["reopen"]))
    reopen["closure"]["reopen_hold_ticks"] = 40
    reopen["observations"]["original_receiver_publication"] = {
        "entity": fresh["receiver"], "saved_cell": [0, 64, 0], "spawn_cell": [0, 64, 0],
        "first": [.5, 64., .5], "end": [.5, 64., .5], "loaded_bodies": 1, "reserved": True,
        "observations_after_publication": 20, "travelled_after_publication": 0., "maximum_step_after_publication": 0.}
    reopen["deliveries"].append(journey(3, reopen))
    return fresh, reopen, source


class RegionalFoodVerifierTest(unittest.TestCase):
    def test_checker_shape_can_be_consistent_without_claiming_native_execution(self):
        proof.verify_reports(*reports())

    def test_every_real_observation_is_required(self):
        for phase, required in proof.REQUIRED.items():
            for missing in required:
                with self.subTest(phase=phase, missing=missing):
                    fresh, reopen, source = reports()
                    (fresh if phase == "fresh" else reopen)["checks"].remove(missing)
                    with self.assertRaises(ValueError):
                        proof.verify_reports(fresh, reopen, source)

    def test_fake_commission_and_reconstruction_do_not_qualify(self):
        for defect in ("single_site", "few_blocks", "after_bootstrap", "unfinished_queue", "failed_approval", "same_pid", "same_session", "no_wages", "renamed_employee_scope", "extra_chunks"):
            with self.subTest(defect=defect):
                fresh, reopen, source = reports()
                if defect == "single_site": fresh["observations"]["full_food_plan"]["sites"] = 1
                elif defect == "few_blocks": fresh["observations"]["full_food_plan"]["placements"] = 10
                elif defect == "after_bootstrap": fresh["observations"]["original_pre_bootstrap_approval"]["bootstrap_absent"] = False
                elif defect == "unfinished_queue": fresh["observations"]["original_pre_bootstrap_approval"]["queue_cursor"] -= 1
                elif defect == "failed_approval": fresh["observations"]["original_pre_bootstrap_approval"]["approved"] = False
                elif defect == "same_pid": reopen["process_id"] = fresh["process_id"]
                elif defect == "same_session": reopen["session"] = fresh["session"]
                elif defect == "no_wages": fresh["observations"]["employee_paid_wages"] = 0
                elif defect == "renamed_employee_scope": fresh["observations"]["employee_scope"] = "generated population"
                else: fresh["chunks"].append([12, 12])
                with self.assertRaises(ValueError): proof.verify_reports(fresh, reopen, source)

    def test_physical_probes_cannot_be_recycled_or_scene_expanded_after_freeze(self):
        for defect in ("lost_probe", "duplicate_probe", "excess_union", "missing_cases", "not_frozen", "adaptive_load", "body_radius", "target_radius", "unobserved_queries"):
            with self.subTest(defect=defect):
                fresh, reopen, source = reports(); allocation = fresh["observations"]["scene_allocation"]
                if defect == "lost_probe": allocation["probe_chunks"].append([99, 99])
                elif defect == "duplicate_probe": allocation["probe_chunks"].append([0, 0])
                elif defect == "excess_union": allocation["required_chunks_before_padding"] = 145
                elif defect == "missing_cases": allocation["measured_cases"] = 0
                elif defect == "not_frozen": allocation["frozen_before_commission"] = False
                elif defect == "adaptive_load": allocation["adaptive_loading_during_movement"] = True
                elif defect == "body_radius": allocation["body_search_radius"] = 39
                elif defect == "target_radius": allocation["target_search_radius"] = 7
                else: allocation["query_observations"] = 0
                with self.assertRaises(ValueError): proof.verify_reports(fresh, reopen, source)

    def test_actual_walk_guards_keep_original_radii_and_no_adaptive_loading(self):
        for defect in ("absent", "body_radius", "target_radius", "extra_chunks", "adaptive_load", "no_ticks", "invented_ticks"):
            with self.subTest(defect=defect):
                fresh, _, _ = reports(); row = fresh["deliveries"][0]; guard = row["walk_search_guard"]
                if defect == "absent": del row["walk_search_guard"]
                elif defect == "body_radius": guard["body_search_radius"] = 39
                elif defect == "target_radius": guard["target_search_radius"] = 7
                elif defect == "extra_chunks": guard["scene_chunks"] = 145
                elif defect == "adaptive_load": guard["adaptive_loading"] = True
                elif defect == "no_ticks": guard["observations"] = 0
                else: guard["observations"] = 1001
                with self.assertRaises(ValueError): proof.verify_journey(row, fresh, True)

    def test_actual_carrier_loaded_ahead_guard_cannot_use_undeclared_chunks(self):
        for field, value in (("loaded_ahead_radius", 3), ("scene_chunks", 145), ("adaptive_loading", True), ("observations", 0)):
            with self.subTest(field=field):
                fresh, _, _ = reports(); row = fresh["deliveries"][0]; row["road_search_guard"][field] = value
                with self.assertRaises(ValueError): proof.verify_journey(row, fresh, True)

    def test_arrival_and_retirement_cannot_precede_actual_physical_custody(self):
        for defect in ("early_truck", "early_receiver", "early_invoice", "early_retirement", "teleported_driver", "unmoved_truck", "same_body"):
            with self.subTest(defect=defect):
                fresh, _, _ = reports(); row = fresh["deliveries"][0]
                if defect == "early_truck": row["ticks"]["truck_started"] = row["ticks"]["origin_terminal"] - 1
                elif defect == "early_receiver": row["ticks"]["receiver_terminal"] = row["ticks"]["truck_arrived"] - 1
                elif defect == "early_invoice": row["ticks"]["receiver_primary_observed"] = row["ticks"]["receiver_store"] - 1
                elif defect == "early_retirement": row["ticks"]["ticket_retirement_primary_observed"] = row["ticks"]["source_ack_primary_observed"] - 1
                elif defect == "teleported_driver": row["driver_motion"]["maximum_step"] = 4
                elif defect == "unmoved_truck": row["truck_motion"]["travelled"] = 0
                else: row["courier"] = row["receiver"]
                with self.assertRaises(ValueError): proof.verify_journey(row, fresh, True)

    def test_original_closed_cargo_cannot_arrive_be_replaced_or_paid_twice(self):
        for defect in ("closed_arrival", "changed_fare", "changed_vehicle", "changed_entity", "changed_ticket", "changed_quantity"):
            with self.subTest(defect=defect):
                fresh, reopen, source = reports()
                if defect == "closed_arrival": fresh["unfinished_journey"]["ticks"]["truck_arrived"] = 3100
                elif defect == "changed_fare": reopen["deliveries"][2]["fare"] += 5
                elif defect == "changed_quantity": reopen["deliveries"][2]["quantity"] += 1
                else: reopen["deliveries"][2][defect.removeprefix("changed_")] = uid(999)
                with self.assertRaises(ValueError): proof.verify_reports(fresh, reopen, source)

    def test_actual_handoff_requires_the_stopped_exact_body_and_registered_generation(self):
        for defect in ("moving", "outside_berth", "false_distance", "foreign_generation", "missing_callback", "foreign_body"):
            with self.subTest(defect=defect):
                fresh, _, _ = reports(); row = fresh["deliveries"][0]; arrival = row["handoffs"]["arrival"]
                if defect == "moving": arrival["h_speed"] = .08
                elif defect == "outside_berth": arrival["berth_distance"] = 6
                elif defect == "false_distance": arrival["position"] = [30., 64., 0.]
                elif defect == "foreign_generation": arrival["native_registered_generation"] = 2
                elif defect == "missing_callback": row["handoffs"]["arrival"] = None
                else: arrival["entity"] = uid(999)
                with self.assertRaises(ValueError): proof.verify_journey(row, fresh, True)

    def test_receiver_republication_uses_saved_cell_and_keeps_normal_movement_bound(self):
        for defect in ("foreign_body", "fallback_cell", "wrong_saved_cell", "not_reserved", "duplicate", "relocated_after_publication"):
            with self.subTest(defect=defect):
                fresh, reopen, source = reports()
                publication = reopen["observations"]["original_receiver_publication"]
                if defect == "foreign_body": publication["entity"] = uid(999)
                elif defect == "fallback_cell": publication["first"] = [10.5, 64., .5]
                elif defect == "wrong_saved_cell": publication["saved_cell"] = [10, 64, 0]
                elif defect == "not_reserved": publication["reserved"] = False
                elif defect == "duplicate": publication["loaded_bodies"] = 2
                else: publication["maximum_step_after_publication"] = 1.
                with self.assertRaises(ValueError): proof.verify_reports(fresh, reopen, source)
        # Original integer-cell publication is not physical travel. Its native
        # quantization may exceed one metre; subsequent motion still may not.
        fresh, reopen, source = reports()
        previous = [.01, 64.99, .01]
        fresh["closure"]["receiver"]["observed_position"] = previous
        fresh["unfinished_journey"]["receiver_motion"].update(start=previous, end=previous)
        proof.verify_reports(fresh, reopen, source)

    def test_canonical_original_manifest_binds_every_material_field(self):
        fresh, _, _ = reports(); row = fresh["deliveries"][0]
        cargo, ticket = proof.freight(row, fresh["origin"], fresh["destination_parking"])
        for key, value in (("sequence", 9), ("source", "other"), ("destination", "other"), ("commodity", "minecraft:apple"),
                           ("quantity", 5), ("invoice", 13), ("position", {"dimension": "minecraft:overworld", "x": 65, "y": 65, "z": 8})):
            with self.subTest(field=key):
                changed = deepcopy(row); changed[key] = value
                if key == "sequence": changed["shipment"] = "shipment:9"
                other = proof.freight(changed, fresh["origin"], fresh["destination_parking"])
                self.assertNotEqual((cargo, ticket), other)
        self.assertNotEqual((cargo, ticket), proof.freight(row, fresh["destination_parking"], fresh["origin"]))


if __name__ == "__main__":
    unittest.main()
