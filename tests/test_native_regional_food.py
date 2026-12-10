"""Checker rejection controls only; these dictionaries are not native evidence."""
from copy import deepcopy
import json
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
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
           "destination": report["store"], "commodity": "minecraft:" + ("bread" if report.get("commodity_mode", "food") == "food" else report["commodity_mode"]),
           "intake_contract": "food" if report.get("commodity_mode", "food") == "food" else "finite_goods_v1", "quantity": 4, "invoice": 12,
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


def original_metadata_nomination():
    """Synthetic reader input only, never original native metadata evidence."""
    site={"center":[0,65,0],"level":64,"radius":160}
    return {"cached_city_selection_mode":"observed_cached_pair_hypothesis", "parking_query_count":1,"storefront_query_count":1,
        "original_bounded_find_pair_observed":True,"nearest_city_radius":4096,"lot_search_radius":512,
        "maximum_parking_lots":16,"maximum_storefront_lots":16,"maximum_candidate_cases":64,"maximum_additional_metadata_queries":1024,
        "complete_metadata_deadline_ms":120000,"additional_metadata_queries":800,"metadata_elapsed_ms":10000,
        "parking_query_budget_ms":60000,"storefront_query_budget_ms":50000,"parking_chunks":[[0,0],[2,0]],"storefront_chunks":[[3,0]],
        "selected_cached_site_rank":0,"ranked_cached_accepted_sites":[{"rank":0,"site":site}],"selected_cached_site":site,
        "cached_city_survey_hypotheses":[{"site_rank":0,"source":[0,0],"destination":[2,0],"store":[3,0]}]}


def reports(mode="food"):
    source = "a" * 40
    fresh = {"schema": 1, "phase": "fresh", "status": "passed", "failure": None, "source": source,
             "commodity_mode": mode,
             "restart_scope": "normal_stop", "renewable_input_harvest_qualified": False, "abrupt_crash_livestock_consumption_qualified": False,
             "run_id": uid(1), "session": uid(2), "process_id": 1001, "receiver": uid(3), "owner": uid(4),
             "observer": uid(5), "infrastructure": "b" * 64, "origin": "native-parking/" + "1" * 64,
             "destination_parking": "native-parking/" + "2" * 64, "store": "native-storefront/" + "3" * 64,
             "maximum_chunks": 144, "maximum_parking_observations": 64,
             "chunks": [[x, z] for x in range(12) for z in range(12)], "original_native_scenes": {"parking": "c" * 64},
             "checks": sorted(proof.REQUIRED["fresh"]), "observations": {"metadata_scene_selection":original_metadata_nomination(),
                 "storefront_attempts": [{"lot": "synthetic/native/shop", "chunk": [0, 0], "present": True, "retained": True}],
                 "storefront_accepted": 1, "storefront_retained": 1,
                 "full_food_plan": {"fingerprint": "d" * 64, "sites": 19, "placements": 10000},
                 "scene_allocation": {"probe_chunks": [[0, 0], [1, 0]], "required_chunks_before_padding": 105,
                     "final_chunks": 144, "maximum_chunks": 144, "measured_cases": 8,
                     "frozen_before_commission": True, "adaptive_loading_during_movement": False,
                     "body_search_radius": 40, "target_search_radius": 8, "query_observations": 400},
                 "original_pre_bootstrap_approval": {"approved": True, "commissioned": False, "bootstrap_absent": True,
                     "fingerprint": "d" * 64, "sites": 19, "placements": 10000, "queue_cursor": 10000},
                 "employee_scope": proof.EMPLOYEE_SCOPE,
                 "employee_paid_wages": 8}}
    fresh["home"] = "native-building/" + "4" * 64
    fresh["home_lot_attempts"] = fresh["home_observer_calls"] = 1
    fresh["observations"]["native_home_attempts"] = [{"chunk": [1, 0], "lot": "synthetic/native/home", "type": "HouseLot",
        "native_observed": True, "selected": fresh["home"]}]
    fresh["observations"]["declared_native_home_furniture"] = []
    fresh["observations"]["original_employee_qualification"] = {
        "schema": 1, "person": fresh["receiver"], "household": uid(6), "home": fresh["home"], "workplace": fresh["store"],
        "home_entrance": [0, 64, 0], "store_entrance": [8, 64, 0], "native_frames": 21, "observed_until": 120,
        "travelled": 8., "maximum_step": .5, "initial_gold": 200, "paid_gold": 208, "observed_wage": 8, "wage_cycle": 1,
        "samples": [{"tick": 100, "position": [0., 64., 0.], "location": fresh["home"], "destination": fresh["store"],
                     "routine": "COMMUTING", "gold": 200, "funded_current_cycle": False},
                    {"tick": 120, "position": [8., 64., 0.], "location": fresh["store"], "destination": "",
                     "routine": "WORKING", "gold": 208, "funded_current_cycle": True}]}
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


def scene_admission_controls(report):
    """Synthetic failed/accepted scene shapes; not native preflight evidence."""
    observation = report["observations"]
    observation["district_origin_policy"] = {
        "translations": ["east_legacy", "west", "south"],
        "maximum_distinct_origins": 64, "normal_plan_rotated": False,
        "transfer_authority": "original FoodRegionalTransfer selection; legacy point retained when legal",
        "protected_native_volumes_unchanged": True,
    }
    observation["distinct_district_origins_considered"] = 6
    observation["scene_admission_attempts"] = [
        {"origin": [20, 65, 20], "retained_chunks_before": 2,
         "declared_chunks": deepcopy(report["chunks"][:100]), "required_total": 100,
         "status": "original_physical_admission_rejected"},
        {"origin": [21, 65, 20], "retained_chunks_before": 100,
         "declared_chunks": deepcopy(report["chunks"][:105]), "required_total": 105,
         "status": "original_physical_admission_accepted"},
    ]
    observation["full_food_plan"]["origin"] = [21, 65, 20]
    # Three further original query coordinates were retained at preflight.
    # Deterministic padding follows that actual union, not every hypothesis.
    observation["scene_allocation"]["probe_chunks"] = deepcopy(report["chunks"][:108])
    observation["scene_allocation"]["required_chunks_before_padding"] = 108


def original_owner_shapes(report):
    """Synthetic original-owner JSON shapes; never a saved native checkpoint."""
    row = report["deliveries"][-1]
    manifest = {"sequence": row["sequence"], "source": row["source"], "destination": row["destination"],
                "commodity": row["commodity"], "quantity": row["quantity"], "payment": row["invoice"], "position": row["position"]}
    business = {"facility": report["store"], "employees": [report["receiver"]]}
    if report["commodity_mode"] == "food":
        business["lastFoodIntake"] = {"shipmentSequence": row["sequence"], "source": row["source"],
            "destination": row["destination"], "good": "BREAD", "quantity": row["quantity"], "payment": row["invoice"]}
        food = {"citySupplyAcknowledgements": {report["store"]: manifest}}
    else:
        good = "PRESS_PAPER" if report["commodity_mode"] == "paper" else "PRESS_BOOK"
        business["finiteGoodsIntakes"] = {good: {"version": 1, "sequence": row["sequence"],
            "supplier": {"version": 1, "owner": "FOOD_ECONOMY", "source": row["source"]},
            "destination": row["destination"], "good": good, "commodity": row["commodity"],
            "quantity": row["quantity"], "payment": row["invoice"]}}
        food = {"cityGoodsAcknowledgements": {row["source"]: manifest}}
    return food, {"businesses": [business]}


class RegionalFoodVerifierTest(unittest.TestCase):
    def test_declared_scene_keeps_legacy_anchor_and_rejects_malformed_coordinates(self):
        self.assertEqual([4096, 0, 0], proof.prepared_discovery_anchor({}))
        self.assertEqual([8192, 0, -4096], proof.prepared_discovery_anchor({"discovery_anchor": [8192, 0, -4096]}))
        for anchor in (None, [8192, 1, 0], [True, 0, 0], [8192.0, 0, 0], [1_000_001, 0, 0], [0, 0], [0, 0, 0, 0]):
            with self.subTest(anchor=anchor), self.assertRaises(ValueError):
                proof.prepared_discovery_anchor({"discovery_anchor": anchor})

    def test_prepared_anchor_cannot_be_relabelled_as_another_observed_scene(self):
        manifest = {"discovery_anchor": [8192, 0, 0]}
        report = {"observations": {"metadata_scene_selection": {"discovery_anchor": [8192, 0, 0]}}}
        proof.verify_scene_anchor(manifest, report)
        for changed in ({}, {"observations": {}}, {"observations": {"metadata_scene_selection": {"discovery_anchor": [4096, 0, 0]}}}):
            with self.subTest(report=changed), self.assertRaises(ValueError):
                proof.verify_scene_anchor(manifest, changed)


    def test_checker_shape_can_be_consistent_without_claiming_native_execution(self):
        proof.verify_reports(*reports())

    def test_metadata_diagnostic_cannot_impersonate_either_acceptance_phase(self):
        for phase in ("fresh", "reopen"):
            for value in (True, "false", None, 0):
                with self.subTest(phase=phase, value=value):
                    fresh, reopen, source = reports()
                    (fresh if phase == "fresh" else reopen)["metadata_only"] = value
                    with self.assertRaisesRegex(ValueError, "Metadata-only diagnostics cannot qualify"):
                        proof.verify_reports(fresh, reopen, source)
        fresh, reopen, source = reports()
        fresh["metadata_only"] = reopen["metadata_only"] = False
        proof.verify_reports(fresh, reopen, source)

    def test_separate_metadata_phase_and_status_cannot_qualify(self):
        for field, value in (("phase", "metadata"), ("status", "diagnostic_complete")):
            with self.subTest(field=field):
                fresh, reopen, source = reports()
                fresh[field] = value
                with self.assertRaisesRegex(ValueError, "Missing successful exact native regional process"):
                    proof.verify_reports(fresh, reopen, source)

    def test_prepared_metadata_manifest_cannot_qualify_even_if_reports_are_relabelled(self):
        source = "a" * 40
        for value in (True, "false", None, 0):
            with self.subTest(value=value), TemporaryDirectory() as temporary:
                directory = Path(temporary)
                (directory / "regional-food-source.json").write_text(json.dumps({
                    "schema": 1, "source": source, "metadata_only": value}), encoding="utf-8")
                with patch.object(proof.parking, "exact_source", return_value="b" * 40):
                    with self.assertRaisesRegex(ValueError, "Metadata-only diagnostics cannot qualify"):
                        proof.verify_inputs(directory, source)

    def test_distinct_typed_modes_use_original_owner_receipt_shapes(self):
        for mode in ("food", "paper", "book"):
            with self.subTest(mode=mode):
                fresh, reopen, source = reports(mode)
                proof.verify_reports(fresh, reopen, source)
                for report in (fresh, reopen):
                    proof.verify_intake_owners(*original_owner_shapes(report), report)

    def test_mode_and_receipt_contract_cannot_change_or_impersonate_food(self):
        for defect in ("phase_mode", "unknown_mode", "food_contract", "other_good", "book_as_paper", "food_as_paper"):
            with self.subTest(defect=defect):
                fresh, reopen, source = reports("paper")
                if defect == "phase_mode": reopen["commodity_mode"] = "book"
                elif defect == "unknown_mode": fresh["commodity_mode"] = "stick"
                elif defect == "food_contract": fresh["deliveries"][0]["intake_contract"] = "food"
                elif defect == "other_good": fresh["deliveries"][0]["commodity"] = "minecraft:iron_ingot"
                elif defect == "book_as_paper": fresh["deliveries"][0]["commodity"] = "minecraft:book"
                elif defect == "food_as_paper": fresh["deliveries"][0]["commodity"] = "minecraft:bread"
                with self.assertRaises(ValueError): proof.verify_reports(fresh, reopen, source)

    def test_mode_receipts_do_not_claim_unobserved_production_or_crash_safety(self):
        for mode in ("food", "paper", "book"):
            for field, value in (("restart_scope", "abrupt_crash"), ("renewable_input_harvest_qualified", True),
                                 ("abrupt_crash_livestock_consumption_qualified", True), ("renewable_input_harvest_qualified", 0)):
                with self.subTest(mode=mode, field=field, value=value):
                    fresh, reopen, source = reports(mode)
                    fresh[field] = value
                    with self.assertRaises(ValueError): proof.verify_reports(fresh, reopen, source)

    def test_finite_goods_primary_requires_exact_namespace_good_and_source_wide_ack(self):
        for mode in ("paper", "book"):
            for defect in ("owner", "version", "boolean_version", "supplier_version", "boolean_supplier_version", "supplier_source", "sequence", "commodity", "good", "destination",
                           "quantity", "payment", "food_receipt", "destination_ack", "ack_commodity", "ack_position", "future_watermark", "duplicate_watermark"):
                with self.subTest(mode=mode, defect=defect):
                    report = reports(mode)[0];food, city = original_owner_shapes(report)
                    business = city["businesses"][0];receipts = business["finiteGoodsIntakes"]
                    receipt = next(iter(receipts.values()));ack = next(iter(food["cityGoodsAcknowledgements"].values()))
                    if defect == "owner": receipt["supplier"]["owner"] = "MUNICIPAL_RECOVERY"
                    elif defect == "version": receipt["version"] = 2
                    elif defect == "boolean_version": receipt["version"] = True
                    elif defect == "supplier_version": receipt["supplier"]["version"] = 2
                    elif defect == "boolean_supplier_version": receipt["supplier"]["version"] = True
                    elif defect == "supplier_source": receipt["supplier"]["source"] += "/other"
                    elif defect == "sequence": receipt["sequence"] += 1
                    elif defect == "commodity": receipt["commodity"] = "minecraft:stick"
                    elif defect == "good": receipt["good"] = "STICK"
                    elif defect == "destination": receipt["destination"] += "/other"
                    elif defect == "quantity": receipt["quantity"] += 1
                    elif defect == "payment": receipt["payment"] += 1
                    elif defect == "food_receipt": business["lastFoodIntake"] = receipts.pop(next(iter(receipts)))
                    elif defect == "destination_ack": food["cityGoodsAcknowledgements"] = {report["store"]: ack}
                    elif defect == "ack_commodity": ack["commodity"] = "minecraft:bread"
                    elif defect == "ack_position": ack["position"] = {**ack["position"], "x": ack["position"]["x"] + 1}
                    elif defect in ("future_watermark", "duplicate_watermark"):
                        other = deepcopy(receipt);other["sequence"] += defect == "future_watermark"
                        city["businesses"].append({"facility": "other", "employees": [], "finiteGoodsIntakes": {"PRESS_PAPER": other}})
                    with self.assertRaises(ValueError): proof.verify_intake_owners(food, city, report)

    def test_food_primary_ack_also_binds_every_original_manifest_field(self):
        for field in ("source", "destination", "commodity", "quantity", "payment", "position"):
            with self.subTest(field=field):
                report = reports()[0];food, city = original_owner_shapes(report)
                ack = food["citySupplyAcknowledgements"][report["store"]]
                if field == "position": ack[field] = {**ack[field], "z": ack[field]["z"] + 1}
                elif field in ("quantity", "payment"): ack[field] += 1
                else: ack[field] += "/changed"
                with self.assertRaises(ValueError): proof.verify_intake_owners(food, city, report)

    def test_storefront_call_count_remains_distinct_from_retained_door_cap(self):
        fresh, reopen, source = reports()
        attempts = [{"lot": "synthetic/" + str(n), "chunk": [n // 12, n % 12], "present": True, "retained": n < 16} for n in range(20)]
        fresh["observations"].update(storefront_attempts=attempts, storefront_accepted=20, storefront_retained=16)
        proof.verify_reports(fresh, reopen, source)
        for defect in ("early_drop", "seventeenth_retained", "false_present", "wrong_total", "duplicate_chunk"):
            altered = deepcopy(fresh)
            rows = altered["observations"]["storefront_attempts"]
            if defect == "early_drop": rows[0]["retained"] = False
            elif defect == "seventeenth_retained": rows[16]["retained"] = True
            elif defect == "false_present": rows[0]["present"] = False
            elif defect == "wrong_total": altered["observations"]["storefront_accepted"] = 16
            elif defect == "duplicate_chunk": rows[1]["chunk"] = rows[0]["chunk"]
            with self.subTest(defect=defect), self.assertRaises(ValueError): proof.verify_reports(altered, reopen, source)
        fresh, reopen, source = reports()
        fresh["observations"]["storefront_accepted"] = True
        with self.assertRaises(ValueError): proof.verify_reports(fresh, reopen, source)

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

    def test_sequential_scene_shape_retains_failed_areas_without_charging_unvisited_plans(self):
        fresh, reopen, source = reports(); scene_admission_controls(fresh)
        proof.verify_reports(fresh, reopen, source)
        # A repeated endpoint pair may revisit the same layout without using
        # another distinct origin or losing any already charged coordinates.
        observation = fresh["observations"]
        first, last = observation["scene_admission_attempts"]
        first["origin"] = last["origin"][:]
        observation["distinct_district_origins_considered"] = 1
        proof.verify_reports(fresh, reopen, source)
        # Do not mistake the64-distinct-origin cap for a64-pair-attempt cap.
        repeated = [deepcopy(first) for _ in range(65)]
        for attempt in repeated[1:]: attempt["retained_chunks_before"] = 100
        observation["scene_admission_attempts"] = repeated + [last]
        observation["scene_allocation"]["measured_cases"] = 66
        proof.verify_reports(fresh, reopen, source)

    def test_scene_policy_and_distinct_origin_limits_cannot_be_substituted(self):
        for defect in ("missing_policy", "missing_history", "missing_count", "translations", "rotation", "protected",
                       "cap", "boolean_cap", "authority", "count_zero", "count_large", "count_boolean", "count_small"):
            with self.subTest(defect=defect):
                fresh, reopen, source = reports(); scene_admission_controls(fresh)
                observation = fresh["observations"]; policy = observation["district_origin_policy"]
                if defect == "missing_policy": del observation["district_origin_policy"]
                elif defect == "missing_history": del observation["scene_admission_attempts"]
                elif defect == "missing_count": del observation["distinct_district_origins_considered"]
                elif defect == "translations": policy["translations"].append("north")
                elif defect == "rotation": policy["normal_plan_rotated"] = True
                elif defect == "protected": policy["protected_native_volumes_unchanged"] = False
                elif defect == "cap": policy["maximum_distinct_origins"] = 65
                elif defect == "boolean_cap": policy["maximum_distinct_origins"] = True
                elif defect == "authority": policy["transfer_authority"] = "synthetic arrival"
                else:
                    observation["distinct_district_origins_considered"] = {
                        "count_zero": 0, "count_large": 65, "count_boolean": True, "count_small": 1}[defect]
                with self.assertRaises(ValueError): proof.verify_reports(fresh, reopen, source)

    def test_scene_admission_rejects_recycled_chunks_unfinished_preflight_and_changed_layout(self):
        for defect in ("empty", "invented_attempt", "lost_chunk", "duplicate_chunk", "outside_final", "outside_probes",
                       "boolean_chunk", "malformed_chunk", "wrong_total", "boolean_total", "wrong_retained", "zero_retained",
                       "boolean_retained", "awaiting", "early_acceptance", "last_rejection", "changed_origin", "fractional_origin",
                       "missing_origin", "missing_field", "padding_hides_retained_union"):
            with self.subTest(defect=defect):
                fresh, reopen, source = reports(); scene_admission_controls(fresh)
                observation = fresh["observations"]; attempts = observation["scene_admission_attempts"]
                first, last = attempts; allocation = observation["scene_allocation"]
                if defect == "empty": attempts.clear()
                elif defect == "invented_attempt": allocation["measured_cases"] = 1
                elif defect == "lost_chunk": last["declared_chunks"][0] = fresh["chunks"][106][:]
                elif defect == "duplicate_chunk": last["declared_chunks"][1] = last["declared_chunks"][0][:]
                elif defect == "outside_final": last["declared_chunks"][0] = [99, 99]
                elif defect == "outside_probes": last["declared_chunks"][0] = fresh["chunks"][120][:]
                elif defect == "boolean_chunk": last["declared_chunks"][0][0] = False
                elif defect == "malformed_chunk": last["declared_chunks"][0] = [0, 0, 0]
                elif defect == "wrong_total": last["required_total"] -= 1
                elif defect == "boolean_total": last["required_total"] = True
                elif defect == "wrong_retained": last["retained_chunks_before"] -= 1
                elif defect == "zero_retained": first["retained_chunks_before"] = 0
                elif defect == "boolean_retained": first["retained_chunks_before"] = True
                elif defect == "awaiting": first["status"] = "awaiting_original_preflight"
                elif defect == "early_acceptance": first["status"] = "original_physical_admission_accepted"
                elif defect == "last_rejection": last["status"] = "original_physical_admission_rejected"
                elif defect == "changed_origin": last["origin"][0] += 1
                elif defect == "fractional_origin": last["origin"][1] += .5
                elif defect == "missing_origin": del observation["full_food_plan"]["origin"]
                elif defect == "missing_field": del first["required_total"]
                else: allocation["required_chunks_before_padding"] += 1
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
