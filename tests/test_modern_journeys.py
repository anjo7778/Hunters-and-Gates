"""Synthetic negative controls only; these fixtures are never native evidence."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_modern_journeys as gate
from test_air_timetable import wait_for_leg


def identity(index):
    return str(UUID(int=index))


def rail_wait(boarding=200, elapsed=1000, origin="11", destination="12"):
    """Synthetic validator input only; never used as native runtime evidence."""
    entry_tick, entry = boarding - elapsed // 50, 1_000_000
    schedule = {"siding": "10", "vehicle": "123", "depot": "20", "circuit_millis": 400_000,
        "repeat_millis": 600_000, "departures": [0], "maximum_gap_millis": 600_000,
        "active_at_entry": True, "serves_itinerary": True, "manual": False, "max_vehicles": 1,
        "repeat_infinitely": False, "use_real_time": False, "path_sections": 12,
        "routes": [{"route": "71", "platforms": [origin, destination, origin]}]}
    final = deepcopy(schedule); final["active_at_capture"] = final.pop("active_at_entry")
    offsets = [*range(0, elapsed, 120_000), elapsed]
    return {"schema": 1, "policy": "finite_native_train_rotation_v1", "native_transport_mode": "TRAIN",
        "quantum_millis": 50, "stop_grace_millis": 10_000, "stall_wall_limit_millis": 240_000,
        "fixture_total_limit_millis": 7_200_000, "origin_platform": origin, "destination_platform": destination,
        "native_route": "71", "entry_server_tick": entry_tick, "entry_native_millis": entry,
        "component_section_count": 32, "schedules": [schedule], "final_schedules": [final],
        "rotation_millis": 1_010_050, "residual_millis": 410_050, "budget_millis": 1_420_100,
        "budget_ticks": 28_402, "deadline_native_millis": entry + 1_420_100,
        "entry_fleet": [{"vehicle": "123", "siding": "10", "on_route": True, "head": [10, 72, 20],
            "current_platform": origin, "next_platform": destination, "current_route": "71", "next_route": "71", "door_multiplier": -1}],
        "progress": [{"server_tick": entry_tick + offset // 50, "native_millis": entry + offset,
            "wall_elapsed_millis": offset, "riding_native_vehicle": "123" if offset == elapsed else ""}
            for offset in offsets], "schedule_revalidations": len(offsets), "boarded_native_vehicle": "123",
        "boarded_server_tick": boarding, "boarded_native_millis": entry + elapsed}


def air_arrival_observations(name, receipt, leg):
    """Synthetic terminal/body inputs only; never original native evidence."""
    boarding = next(body for body in leg["native_wait"]["final_fleet"] if body["vehicle"] == leg["native_vehicle"])
    body = {"vehicle": leg["native_vehicle"], "siding": boarding["siding"], "head": [100, 72, 0],
        "moving": False, "on_route": True, "current_platform": leg["destination_platform"],
        "next_platform": leg["origin_platform"], "current_route": leg["native_route"], "next_route": "0", "door_multiplier": 1}
    terminal = {"observation": 2, "journey": name, "leg": 1, "ticket": receipt["ticket"],
        "native_vehicle": leg["native_vehicle"], "server_tick": leg["arrival_tick"],
        "player_uuid": identity(999), "player_alive": True, "server_position": [100, 72, 0],
        "arrived_observed": True, "ticket_present": True, "ticket_status": "ARRIVED",
        "native_plan_present": True, "native_simulator_present": True, "native_admission_ready": True,
        "native_vehicle_present": True, "native_riding": name == "passenger_flight",
        "destination_platform": leg["destination_platform"], "destination_platform_present": True,
        "destination_platform_matches_stop": True, "fleet_snapshot_limit": 32, "native_fleet_size": 1,
        "native_fleet": [deepcopy(body)], "selected_native_state": deepcopy(body),
        "destination_exit": {"position": [100, 72, 0]}}
    initial = {"observation": 1, "server_tick": leg["start_tick"], "native_vehicle": leg["native_vehicle"], "ticket": receipt["ticket"]}
    return {"schema": 1, "kind": "native_passenger_movement_observation_v1", "interval_millis": 10_000,
        "retained_limit": 32, "observations_total": 2, "observations": [initial, terminal]}


def finite_final_stop(result, name):
    """Synthetic exact-path proof for the native finite final-stop branch."""
    leg = result["journeys"][name + "_journey"]["legs"][0]
    terminal = result["native_journey_observations"][name + "_leg1"]["observations"][-1]
    for body in (terminal["selected_native_state"], terminal["native_fleet"][0]):
        body.update(current_platform="0", next_platform="0", current_route="0", next_route="0")
    terminal["selected_native_state"].update(path_sections=4, stopping_point=200.0, stop_index=2)
    terminal["native_final_platform_witness"] = {"schema": 1, "native_vehicle": leg["native_vehicle"],
        "destination_platform": leg["destination_platform"], "matches_native_arrival": True,
        "previous_platform": leg["destination_platform"], "path_size": 4, "path_index": 2,
        "stopping_point": 200.0, "stop_index": 2, "completed": {"saved_rail": leg["destination_platform"],
            "dwell_millis": 1200, "end_distance": 200.0, "stop_index": 1,
            "first_endpoint_in_platform": True, "second_endpoint_in_platform": True},
        "outgoing": {"start_distance": 200.0, "stop_index": 2}}
    return terminal


def synthetic():
    journeys = {}
    for index, (name, mode) in enumerate((("bus", "BUS"), ("border_taxi", "TAXI")), 1):
        entity = identity(index + 10)
        journeys[name + "_journey"] = {
            "mode": mode, "ticket": identity(index), "native_vehicle": identity(index + 20), "native_entity": entity,
            "origin": "f/0/1/bus_terminal/0", "destination": f"f/{int(mode == 'TAXI')}/1/bus_terminal/1",
            "countries_observed": [0, 1] if mode == "TAXI" else [0], "gold_before": 900000, "gold_after": 899990, "fare": 10,
            "road_distance": 100, "observed_distance": 100, "native_ticks": 100, "maximum_observed_step": 2,
            "explicit_endpoint_chunk_requests": 8, "route_corridor_preload_requests": 0,
            "samples": [{"tick": 0, "position": [0, 72, 0], "entity": entity},
                        {"tick": 100, "position": [100, 72, 0], "entity": entity},
                        {"tick": 101, "position": [101, 72, 0], "event": "native destination alighting"}],
        }
    journeys["road_navigation"] = {"player_uuid": identity(999), "origin": journeys["bus_journey"]["origin"],
        "destination": journeys["bus_journey"]["destination"], "plan_fingerprint": "a" * 64,
        "route_fingerprint": "a" * 32 + "-" + identity(600), "road_distance": 100,
        "start_tick": 0, "observed_tick": 20, "stopped_tick": 25, "start_player_tick": 0, "observed_player_tick": 20,
        "position_before": [0, 72, 0], "position_after": [0, 72, 0], "gold_before": 900000, "gold_after": 900000,
        "same_native_player_and_session": True, "active_after_guidance_cycle": True, "inactive_after_stop": True,
        "explicit_chunk_requests": 0, "route_corridor_preload_requests": 0,
        "start_reply": "Directions started: 100 blocks to the actual destination.", "stop_reply": "Road directions ended."}
    models = []
    for index, (name, (price, seats)) in enumerate(gate.MODELS.items(), 100):
        model = {"model": "huntersgates:" + name, "registration": identity(index), "native_entity": identity(index + 100),
                 "owner": identity(999), "purchase_price": price, "seats": seats, "garage": "f/0/1/parking/0",
                 "native_saved_sha256": "a" * 64, "after_reload": False}
        models.append(model)
        journeys["renderer_" + name] = {"native_entity": model["native_entity"], "seats": seats, "after_reload": False,
            "model": "huntersgates:frame/" + name, "texture": "huntersgates:textures/entity/automobile/city_palette.png",
            "native_model_class": "io.github.foundationgames.automobility.automobile.render.BaseModel"}
    journeys["original_vehicle_gallery"] = {"owned_count": 6, "models": models, "route_corridor_preload_requests": 0,
        "exploration_requests_total": 30, "unique_requested_chunks": 30, "route_candidates_inspected": 10}
    journeys["road_vehicle_reload"] = {"exact_vehicle_records": 6, "registrations": [m["registration"] for m in models],
        "bus_ticket": identity(1), "border_taxi_ticket": identity(2)}
    bus = deepcopy(next(m for m in models if m["model"] == "huntersgates:city_bus")); bus["after_reload"] = True
    journeys["reopened_vehicle_recollection"] = bus
    journeys["renderer_reopened_city_bus"] = {"native_entity": bus["native_entity"], "after_reload": True}
    native_tickets = []
    for index, (name, (mode, count)) in enumerate(gate.NATIVE.items(), 300):
        origin = "f/0/1/rail_station/0"
        destination = "f/1/0/rail_station/0"
        if name in ("return_train", "private_charter"): origin, destination = destination, origin
        if name == "metro_transfer": origin, destination = "f/1/0/metro_station/0", "f/1/0/metro_station/1"
        ticket = identity(index); native_tickets.append(ticket)
        legs = []
        native = "124" if name == "passenger_flight" else "125" if name == "private_charter" else "123"
        native_model = "mtr:a320" if mode == "FLIGHT" else "native_model"
        for leg_index in range(count):
            start, end = 200 + leg_index * 200, 300 + leg_index * 200
            a = origin if leg_index == 0 else "f/1/0/rail_station/0"
            b = destination if leg_index == count - 1 else "f/1/0/rail_station/0"
            legs.append({"mode": mode, "origin": a, "destination": b, "native_vehicle": native, "native_model": native_model,
                "start_tick": start, "arrival_tick": end, "travelled_metres": 100, "maximum_observed_step": 1,
                "maximum_altitude": 384 if mode == "FLIGHT" else 72, "countries": [1] if mode == "METRO" else [0, 1],
                "door": {"native_platform_validation": True, "native_model": native_model, "car": 0,
                         "native_door_box": [0, 0, 0, 1, 2, 1], "world_target": [0, 72, 0]},
                "samples": [{"tick": start, "position": [0, 72, 0], "native_vehicle": native, "arrived": False},
                            {"tick": end, "position": [100, 72, 0], "native_vehicle": native, "arrived": True}]})
            if mode in ("INTERNATIONAL_RAIL", "METRO"):
                platforms = ("12", "11") if name == "return_train" else (str(21 + leg_index), str(22 + leg_index)) if mode == "METRO" else ("11", "12")
                legs[-1].update(origin_platform=platforms[0], destination_platform=platforms[1], native_route="71",
                    native_wait=rail_wait(start, origin=platforms[0], destination=platforms[1]),
                    alighting={"native_vehicle": "123", "destination_platform": platforms[1]})
            elif mode == "FLIGHT":
                platforms=("12","11") if name=="private_charter" else ("11","12")
                legs[-1].update(origin_platform=platforms[0],destination_platform=platforms[1],native_route="71",
                    alighting={"native_vehicle":native,"destination_platform":platforms[1], "journey": name, "leg": 1,
                        "server_tick": end + 4, "client_tick_after_exit": end + 1, "client_position_after_exit": [100, 72, 0],
                        "server_position": [100, 72, 0], "expected_platform_position": [100, 72, 0], "distance_squared": 0})
                legs[-1]["native_wait"]=wait_for_leg(legs[-1], 5000 if name == "private_charter" else 500)
        journeys[name + "_journey"] = {"ticket": ticket, "origin": origin, "destination": destination,
            "paid": 100, "gold_before": 800000, "gold_after": 799900, "start_tick": 100, "arrival_tick": 1000,
            "route_preload_requests": 0, "endpoint_chunk_requests": 10, "legs": legs,
            "chartered_native_aircraft": native if name == "private_charter" else "0"}
    journeys["native_passenger_reload"] = {"arrived_count": 5, "duplicate_ticket_count": 0, "route_preload_requests": 0, "tickets": native_tickets}
    aircraft = []
    for index, (kind, (model, price, property_price, _)) in enumerate(gate.PRIVATE.items(), 700):
        body = {"registration": identity(index), "native_entity": identity(index + 100), "owner_uuid": identity(999),
                "model": model, "facility": f"f/1/0/{kind.lower()}/0", "facility_kind": kind,
                "purchase_price": price, "wallet_before": 700000, "wallet_after": 700000-price,
                "property_price": property_price, "property_gold_before": 900000 if property_price else 0,
                "property_gold_after": 900000-property_price if property_price else 0,
                "native_engine": gate.ENGINE, "fuel_items": 16, "native_data_sha256": f"{index:064x}"}
        stem, texture = ("Helicopter", "helicopter") if kind == "HELIPAD" else ("LargePlane", "large_plane")
        body["renderer"] = {k: body[k] for k in ("registration", "native_entity", "model")}
        body["renderer"].update(native_model_class=f"xyz.przemyk.simpleplanes.client.render.models.{stem}Model",
            native_metal_model_class=f"xyz.przemyk.simpleplanes.client.render.models.{stem}MetalModel",
            native_renderer_class="xyz.przemyk.simpleplanes.client.render.PlaneRenderer",
            material_texture="minecraft:textures/block/white_concrete.png",
            metal_texture=f"simpleplanes:textures/plane_upgrades/{texture}_metal.png")
        aircraft.append(body)
        if kind != "HANGAR":
            name = "private_helicopter" if kind == "HELIPAD" else "private_plane"
            flight = {k: body[k] for k in ("registration", "native_entity", "model", "facility", "owner_uuid")}
            flight.update(start=[0, 72, 0], end=[0, 72, 0], peak_altitude=90, observed_distance=50, native_ticks=200,
                health_before=100, health_after=100, fuel_before=16, fuel_after=15, burn_ticks_before=100, burn_ticks_after=99,
                native_fuel_cost=1, maximum_yaw_change=30, maximum_pitch=15, maximum_observed_step=2,
                input_policy="Native Simple Planes key bindings, ordinary A/D and sneak; authenticated native client handlers send all controls",
                body_teleports=0, route_preload_requests=0, native_engine=gate.ENGINE)
            flight["samples"] = [{"native_entity": body["native_entity"], "tick": tick, "position": point,
                "velocity": [0, 0, 0], "throttle": 5 if tick == 100 else 0, "pitch": 0, "yaw": 30 if tick else 0,
                "fuel_items": 16 if tick == 0 else 15, "burn_ticks": 100-tick//4, "health": 100, "ground": tick != 100}
                for tick, point in ((0, [0, 72, 0]), (100, [10, 90, 0]), (200, [0, 72, 0]))]
            journeys[name+"_flight"] = flight
    journeys["private_aircraft_gallery"] = {"owner_uuid": identity(999), "owned_count": 3, "route_preload_requests": 0,
        "endpoint_chunk_requests": 100, "vehicles": aircraft}
    journeys["private_aircraft_reload"] = {"owner_uuid": identity(999), "exact_vehicle_records": 3, "duplicate_body_count": 0,
        "registrations": [a["registration"] for a in aircraft], "native_entities": [a["native_entity"] for a in aircraft],
        "native_data_sha256": [a["native_data_sha256"] for a in aircraft]}
    helicopter = next(a for a in aircraft if a["facility_kind"] == "HELIPAD")
    journeys["reopened_private_aircraft_renderer"] = deepcopy(helicopter["renderer"])
    journeys["reopened_private_aircraft_storage"] = {k: helicopter[k] for k in ("registration", "native_entity", "owner_uuid", "native_data_sha256")}
    journeys["reopened_private_aircraft_storage"]["duplicate_body_count"] = 0
    observations = {name + "_leg1": air_arrival_observations(name, journeys[name + "_journey"], journeys[name + "_journey"]["legs"][0])
        for name in ("passenger_flight", "private_charter")}
    return {"fixture_total_limit_millis": 7_200_000, "journeys": journeys,
        "services": {"native_fleet_saved": ["123", "124", "125"]}, "native_journey_observations": observations}


class ModernJourneyGateTests(unittest.TestCase):
    def test_completed_native_aircraft_may_retire_before_the_later_saved_fleet(self):
        result = synthetic()
        result["services"]["native_fleet_saved"] = ["123"]
        self.assertEqual(gate.validate_journeys(result)["native_legs"], 6)

    def test_air_retirement_cannot_replace_the_actual_boarding_fleet_or_alighting(self):
        for change in (lambda leg: leg["native_wait"].update(final_fleet=[]),
                       lambda leg: leg["alighting"].update(native_vehicle="999"),
                       lambda leg: leg["native_wait"]["final_fleet"][0].update(vehicle="999")):
            result = synthetic()
            change(result["journeys"]["passenger_flight_journey"]["legs"][0])
            with self.assertRaises(ValueError):
                gate.validate_journeys(result)

    def test_air_retirement_does_not_relax_original_train_identity_persistence(self):
        result = synthetic()
        result["services"]["native_fleet_saved"] = ["999"]
        with self.assertRaisesRegex(ValueError, "absent from the original saved fleet"):
            gate.validate_journeys(result)

    def test_completed_public_or_charter_body_may_be_absent_from_later_saved_fleet(self):
        for retired in (("124",), ("125",), ("124", "125")):
            with self.subTest(retired=retired):
                result = synthetic()
                result["services"]["native_fleet_saved"] = [x for x in result["services"]["native_fleet_saved"] if x not in retired]
                self.assertEqual(gate.validate_journeys(result)["native_legs"], 6)

    def test_air_retirement_does_not_relax_exact_saved_to_reopened_fleet(self):
        from test_modern_evidence import SOURCE, synthetic_report
        report = synthetic_report(); journeys = synthetic()
        report.update(fixture="modern_complete", fixture_total_limit_millis=7_200_000,
            journeys=journeys["journeys"], native_journey_observations=journeys["native_journey_observations"])
        report["services"]["native_fleet_saved"] = ["123"]
        report["reload"]["native_fleet"] = ["123"]
        gate.foundation.validate(report, SOURCE, 9); gate.validate_journeys(report)
        for changed in ([], ["124"], ["123", "124"], ["123", "123"]):
            with self.subTest(reopened=changed):
                invalid = deepcopy(report); invalid["reload"]["native_fleet"] = changed
                with self.assertRaises(ValueError): gate.foundation.validate(invalid, SOURCE, 9)

    def test_train_saved_identity_requirement_remains(self):
        result = synthetic(); result["services"]["native_fleet_saved"].remove("123")
        with self.assertRaisesRegex(ValueError, "original saved fleet"): gate.validate_journeys(result)

    def test_air_arrival_requires_the_contemporaneous_live_original_body(self):
        changes = [lambda row: row.update(native_vehicle_present=False),
            lambda row: row.pop("selected_native_state"),
            lambda row: row["selected_native_state"].update(vehicle="999"),
            lambda row: row["selected_native_state"].update(door_multiplier=True),
            lambda row: row["selected_native_state"]["head"].__setitem__(2, False),
            lambda row: row["native_fleet"][0].update(vehicle="999"),
            lambda row: row.update(native_fleet=[]),
            lambda row: row.update(native_fleet_size=33),
            lambda row: row["native_fleet"].append(deepcopy(row["native_fleet"][0])),
            lambda row: row.update(observation_error="native body unavailable")]
        for name in ("passenger_flight", "private_charter"):
            for change in changes:
                with self.subTest(journey=name, change=change):
                    result = synthetic(); change(result["native_journey_observations"][name + "_leg1"]["observations"][-1])
                    with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_air_terminal_body_must_be_stopped_at_the_paid_route_and_destination(self):
        for key, value in (("siding", "999"), ("current_platform", "999"),
                           ("on_route", False), ("moving", True), ("door_multiplier", 0)):
            for name in ("passenger_flight", "private_charter"):
                with self.subTest(journey=name, key=key):
                    result = synthetic(); row = result["native_journey_observations"][name + "_leg1"]["observations"][-1]
                    # A mutually consistent replacement still cannot borrow the original arrival.
                    row["selected_native_state"][key] = value; row["native_fleet"][0][key] = value
                    with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_ordinary_air_destination_may_have_advanced_display_route_metadata(self):
        for route in ("0", "999"):
            result = synthetic()
            for name in ("passenger_flight", "private_charter"):
                terminal = result["native_journey_observations"][name + "_leg1"]["observations"][-1]
                for body in (terminal["selected_native_state"], terminal["native_fleet"][0]): body["current_route"] = route
            gate.validate_journeys(result)
        # The actual paid boarding route is still immutable.
        result["journeys"]["passenger_flight_journey"]["legs"][0]["native_route"] = "999"
        with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_finite_air_final_stop_requires_positive_exact_native_path_proof(self):
        result = synthetic()
        for name in ("passenger_flight", "private_charter"): finite_final_stop(result, name)
        result["services"]["native_fleet_saved"] = ["123"]
        self.assertEqual(gate.validate_journeys(result)["native_legs"], 6)

    def test_zero_or_partial_metadata_alone_cannot_certify_air_arrival(self):
        for name in ("passenger_flight", "private_charter"):
            result = synthetic(); row = finite_final_stop(result, name); row.pop("native_final_platform_witness")
            with self.subTest(journey=name, witness="missing"), self.assertRaises(ValueError): gate.validate_journeys(result)
            for key in ("next_platform", "current_route", "next_route"):
                result = synthetic(); row = finite_final_stop(result, name)
                row["selected_native_state"][key] = "999"; row["native_fleet"][0][key] = "999"
                with self.subTest(journey=name, nonzero=key), self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_finite_final_stop_rejects_wrong_body_platform_boundary_index_or_native_match(self):
        changes = [lambda w: w.update(native_vehicle="999"), lambda w: w.update(destination_platform="999"),
            lambda w: w.update(previous_platform="999"), lambda w: w.update(matches_native_arrival=False),
            lambda w: w.update(matches_native_arrival=1), lambda w: w.update(path_size=5),
            lambda w: w.update(path_index=0), lambda w: w.update(path_index=4),
            lambda w: w.update(stopping_point=201.0), lambda w: w.update(stopping_point=True),
            lambda w: w.update(stop_index=3), lambda w: w["completed"].update(saved_rail="999"),
            lambda w: w["completed"].update(dwell_millis=0), lambda w: w["completed"].update(dwell_millis=1.5),
            lambda w: w["completed"].update(end_distance=199.0), lambda w: w["outgoing"].update(start_distance=201.0),
            lambda w: w["completed"].update(stop_index=0), lambda w: w["outgoing"].update(stop_index=3),
            lambda w: w["completed"].update(first_endpoint_in_platform=False),
            lambda w: w["completed"].update(second_endpoint_in_platform=False), lambda w: w.pop("completed"),
            lambda w: w["outgoing"].update(start_distance=float("nan"))]
        for name in ("passenger_flight", "private_charter"):
            for change in changes:
                with self.subTest(journey=name, change=change):
                    result = synthetic(); row = finite_final_stop(result, name); change(row["native_final_platform_witness"])
                    with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_air_terminal_arrival_cannot_borrow_another_ticket_owner_or_time(self):
        changes = [lambda row: row.update(ticket=identity(998)), lambda row: row.update(player_uuid=identity(998)),
            lambda row: row.update(journey="another"), lambda row: row.update(leg=2),
            lambda row: row.update(server_tick=299), lambda row: row.update(ticket_status="TRAVELLING"),
            lambda row: row.update(arrived_observed=False), lambda row: row.update(ticket_present=False),
            lambda row: row.update(destination_platform="999"), lambda row: row.update(destination_platform_matches_stop=False),
            lambda row: row.update(player_alive=False), lambda row: row.update(native_riding="false")]
        for name in ("passenger_flight", "private_charter"):
            for change in changes:
                with self.subTest(journey=name, change=change):
                    result = synthetic(); change(result["native_journey_observations"][name + "_leg1"]["observations"][-1])
                    with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_air_terminal_observation_must_be_the_complete_bounded_tail(self):
        changes = [lambda value: value.update(observations=[]), lambda value: value.update(observations_total=3),
            lambda value: value.update(retained_limit=33), lambda value: value["observations"][-1].update(observation=1)]
        for change in changes:
            result = synthetic(); change(result["native_journey_observations"]["passenger_flight_leg1"])
            with self.assertRaises(ValueError): gate.validate_journeys(result)
        result = synthetic(); result.pop("native_journey_observations")
        with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_air_movement_identity_payment_and_arrived_tickets_remain_mandatory(self):
        changes = [lambda trip: trip.update(gold_after=trip["gold_before"]), lambda trip: trip.update(paid=0),
            lambda trip: trip["legs"][0]["samples"].insert(1, {"tick": 250, "position": [50, 72, 0], "native_vehicle": "999"}),
            lambda trip: trip["legs"][0]["samples"][-1].update(native_vehicle="999"),
            lambda trip: trip["legs"][0]["samples"][-1].update(arrived=False),
            lambda trip: trip["legs"][0]["samples"][0].update(tick=199)]
        for name in ("passenger_flight", "private_charter"):
            for change in changes:
                with self.subTest(journey=name, change=change):
                    result = synthetic(); change(result["journeys"][name + "_journey"])
                    with self.assertRaises(ValueError): gate.validate_journeys(result)
        for key, value in (("arrived_count", 4), ("duplicate_ticket_count", 1), ("tickets", [identity(998)] * 5)):
            result = synthetic(); result["journeys"]["native_passenger_reload"][key] = value
            with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_air_live_arrival_does_not_replace_actual_client_and_platform_alighting(self):
        changes = [lambda row: row.update(native_vehicle="999"), lambda row: row.update(destination_platform="999"),
            lambda row: row.update(journey="another"), lambda row: row.update(leg=2),
            lambda row: row.update(server_tick=299), lambda row: row.update(server_tick=1001),
            lambda row: row.pop("client_position_after_exit"), lambda row: row.update(client_tick_after_exit=-1),
            lambda row: row.update(expected_platform_position=[101, 72, 0]),
            lambda row: row.update(server_position=[103, 72, 0], distance_squared=9),
            lambda row: row.update(server_position=[103, 72, 0], distance_squared=0)]
        for name in ("passenger_flight", "private_charter"):
            for change in changes:
                with self.subTest(journey=name, change=change):
                    result = synthetic(); change(result["journeys"][name + "_journey"]["legs"][0]["alighting"])
                    with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_air_terminal_native_rider_flag_may_precede_or_follow_async_exit(self):
        for riding in (True, False):
            result = synthetic()
            for name in ("passenger_flight", "private_charter"):
                result["native_journey_observations"][name + "_leg1"]["observations"][-1]["native_riding"] = riding
            gate.validate_journeys(result)

    def test_public_flight_and_charter_require_their_actual_bound_air_wait(self):
        changes=[lambda leg:leg.pop("native_wait"),lambda leg:leg["native_wait"].update(policy="finite_native_train_rotation_v1"),
            lambda leg:leg["native_wait"].update(deadline_native_millis=9_999_999),lambda leg:leg.update(origin_platform="99"),
            lambda leg:leg["native_wait"]["schedules"][0].update(max_vehicles=1)]
        for name in ("passenger_flight","private_charter"):
            for change in changes:
                with self.subTest(journey=name,change=change):
                    result=synthetic();change(result["journeys"][name+"_journey"]["legs"][0])
                    with self.assertRaises(ValueError):gate.validate_journeys(result)

    def test_every_paid_rail_leg_requires_its_bound_train_wait(self):
        changes = [lambda leg: leg.pop("native_wait"),
            lambda leg: leg["native_wait"].pop("native_transport_mode"),
            lambda leg: leg["native_wait"].update(native_transport_mode="BOAT"),
            lambda leg: leg["native_wait"].update(policy="finite_native_ferry_rotation_v1"),
            lambda leg: leg.update(origin_platform="99"),
            lambda leg: leg.update(destination_platform="99"),
            lambda leg: leg.update(native_route="99")]
        for name in ("international_train", "return_train", "metro_transfer"):
            for index in range(gate.NATIVE[name][1]):
                for change in changes:
                    with self.subTest(journey=name, leg=index, change=change):
                        result = synthetic(); change(result["journeys"][name + "_journey"]["legs"][index])
                        with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_synthetic_metadata_only_exercises_contract(self):
        result = gate.validate_journeys(synthetic())
        self.assertEqual(result["passenger_journeys"], 7)
        self.assertEqual(result["native_legs"], 6)
        self.assertEqual(result["owned_private_aircraft"], 3)
        self.assertEqual(result["piloted_private_flights"], 2)
        self.assertTrue(result["road_navigation_verified"])
        self.assertEqual(result["expected_images"]["road_directions_active"], "CityTerminalScreen")
        self.assertIn("metro_transfer_leg2_arrival", result["expected_images"])
        # Actual verify() additionally requires the full foundation report,
        # original source identity and decoded screenshot files.

    def test_neutral_airspace_preserves_both_actual_endpoint_countries(self):
        result = synthetic()
        result["journeys"]["passenger_flight_journey"]["legs"][0]["countries"] = [0, -1, 1]
        result["journeys"]["private_charter_journey"]["legs"][0]["countries"] = [1, -1, 0]
        self.assertEqual(gate.validate_journeys(result)["native_legs"], 6)

    def test_neutral_country_cannot_hide_invalid_or_missing_endpoint_observations(self):
        invalid = ([0, -1, 2, 1], [0, -2, 1], [0, False, 1], [0, True, -1],
                   [0, "-1", 1], [0, [-1], 1], [0, -1, -1, 1], [-1], [0, -1],
                   [-1, 1], [], None, "0,-1,1")
        for name in ("passenger_flight", "private_charter"):
            for countries in invalid:
                with self.subTest(journey=name, countries=countries):
                    result = synthetic()
                    result["journeys"][name + "_journey"]["legs"][0]["countries"] = countries
                    with self.assertRaises(ValueError):
                        gate.validate_journeys(result)

    def test_missing_cancelled_or_early_navigation_cannot_pass(self):
        changes = [lambda j: j.pop("road_navigation"),
            lambda j: j["road_navigation"].update(active_after_guidance_cycle=False),
            lambda j: j["road_navigation"].update(observed_tick=19),
            lambda j: j["road_navigation"].update(player_uuid=identity(998)),
            lambda j: j["road_navigation"].update(position_after=[0, 72, 5])]
        for change in changes:
            with self.subTest(change=change):
                result = synthetic(); change(result["journeys"])
                with self.assertRaises(ValueError): gate.validate_journeys(result)

    def test_missing_fare_vehicle_continuity_or_physical_movement_fails(self):
        changes = [lambda j: j.pop("bus_journey"),
            lambda j: j["bus_journey"].update(gold_after=900000),
            lambda j: j["border_taxi_journey"].update(countries_observed=[0]),
            lambda j: j["bus_journey"].update(route_corridor_preload_requests=1),
            lambda j: j["bus_journey"]["samples"][1].update(entity=identity(987)),
            lambda j: j["bus_journey"]["samples"][1].update(position=[10000, 72, 0]),
            lambda j: j["bus_journey"].update(observed_distance=0)]
        for change in changes:
            with self.subTest(change=change):
                result=synthetic();change(result["journeys"])
                with self.assertRaises(ValueError):gate.validate_journeys(result)

    def test_all_original_models_owner_and_reload_identity_are_required(self):
        changes = [lambda j: j["original_vehicle_gallery"]["models"].pop(),
            lambda j: j["original_vehicle_gallery"]["models"][0].update(native_entity=identity(201)),
            lambda j: j["original_vehicle_gallery"]["models"][0].update(owner=identity(998)),
            lambda j: j["renderer_city_bus"].update(texture="minecraft:stone"),
            lambda j: j["road_vehicle_reload"]["registrations"].pop(),
            lambda j: j["reopened_vehicle_recollection"].update(registration=identity(999)),
            lambda j: j["renderer_reopened_city_bus"].update(after_reload=False)]
        for change in changes:
            with self.subTest(change=change):
                result=synthetic();change(result["journeys"])
                with self.assertRaises(ValueError):gate.validate_journeys(result)

    def test_native_transfer_return_flight_and_charter_cannot_be_substituted(self):
        changes = [lambda j: j["metro_transfer_journey"]["legs"].pop(),
            lambda j: j["metro_transfer_journey"]["legs"][1].update(origin="f/0/1/rail_station/0"),
            lambda j: j["return_train_journey"].update(destination="f/0/1/rail_station/1"),
            lambda j: j["passenger_flight_journey"]["legs"][0].update(maximum_altitude=72),
            lambda j: j["private_charter_journey"].update(chartered_native_aircraft="124"),
            lambda j: j["international_train_journey"]["legs"][0]["door"].update(native_platform_validation=False),
            lambda j: j["international_train_journey"]["legs"][0].update(native_vehicle="124"),
            lambda j: j["native_passenger_reload"].update(duplicate_ticket_count=1)]
        for change in changes:
            with self.subTest(change=change):
                result=synthetic();change(result["journeys"])
                with self.assertRaises(ValueError):gate.validate_journeys(result)

    def test_cross_border_train_uses_actual_transport_mode_and_rejects_wrong_modes(self):
        self.assertEqual(gate.NATIVE["international_train"][0], "INTERNATIONAL_RAIL")
        gate.validate_journeys(synthetic())
        for mode in ("TRAIN", "REGIONAL_RAIL", "INTERCITY_RAIL", "METRO", "FLIGHT"):
            result=synthetic();result["journeys"]["international_train_journey"]["legs"][0]["mode"]=mode
            with self.subTest(mode=mode), self.assertRaises(ValueError):gate.validate_journeys(result)

    def test_private_purchases_flight_fuel_renderer_and_exact_reload_are_required(self):
        changes = [lambda j: j.pop("private_aircraft_gallery"),
            lambda j: j["private_aircraft_gallery"]["vehicles"].pop(),
            lambda j: j["private_aircraft_gallery"]["vehicles"][0].update(wallet_after=700000),
            lambda j: j["private_aircraft_gallery"]["vehicles"][1].update(property_gold_after=900000),
            lambda j: j["private_aircraft_gallery"]["vehicles"][0].update(native_entity=identity(800+1)),
            lambda j: j["private_aircraft_gallery"]["vehicles"][0]["renderer"].update(native_model_class="replacement.PlaneModel"),
            lambda j: j.pop("private_plane_flight"),
            lambda j: j["private_plane_flight"].update(peak_altitude=72),
            lambda j: j["private_helicopter_flight"].update(fuel_after=16,burn_ticks_after=100),
            lambda j: j["private_helicopter_flight"].update(maximum_yaw_change=0),
            lambda j: j["private_helicopter_flight"].update(body_teleports=1),
            lambda j: j["private_plane_flight"].update(route_preload_requests=1),
            lambda j: j["private_plane_flight"]["samples"][1].update(native_entity=identity(800)),
            lambda j: j["private_plane_flight"]["samples"][1].update(position=[10000,90,0]),
            lambda j: j["private_aircraft_reload"]["native_data_sha256"].__setitem__(0,"e"*64),
            lambda j: j["reopened_private_aircraft_storage"].update(duplicate_body_count=1)]
        for change in changes:
            with self.subTest(change=change):
                result=synthetic();change(result["journeys"])
                with self.assertRaises(ValueError):gate.validate_journeys(result)


class NativeTrainWaitContractTests(unittest.TestCase):
    """Synthetic negative controls only; the real rotation proof is separate."""

    @staticmethod
    def validate(wait, mode="INTERNATIONAL_RAIL", boarding=200):
        leg = {"mode": mode, "native_vehicle": "123", "start_tick": boarding,
            "origin_platform": "11", "destination_platform": "12", "native_route": "71",
            "alighting": {"native_vehicle": "123", "destination_platform": "12"}}
        return gate.verify_native_timetable.validate(wait, leg, 0, {"123"}, expected_mode="TRAIN")

    def test_train_and_metro_use_the_same_finite_mode_bound(self):
        for mode in ("INTERNATIONAL_RAIL", "METRO"):
            with self.subTest(mode=mode):
                self.assertEqual(self.validate(rail_wait(), mode)["budget_millis"], 1_420_100)

    def test_scheduled_wait_may_exceed_240_seconds_with_native_clock_progress(self):
        wait = rail_wait(boarding=9000, elapsed=418_800)
        self.assertEqual(self.validate(wait, boarding=9000)["progress_samples"], 5)
        self.assertGreater(wait["progress"][-1]["wall_elapsed_millis"], 240_000)

    def test_stalled_clock_and_late_clock_revival_are_rejected(self):
        for stalled in (False, True):
            with self.subTest(stalled=stalled):
                wait = rail_wait()
                wait["progress"][-1]["wall_elapsed_millis"] = 240_001
                if stalled:
                    wait["progress"][-1].update(server_tick=180, native_millis=1_000_000)
                    wait.update(boarded_server_tick=180, boarded_native_millis=1_000_000)
                with self.assertRaises(ValueError): self.validate(wait)

    def test_malformed_or_mutated_native_schedules_cannot_increase_wait(self):
        changes = [lambda w: w["schedules"][0].update(departures=[]),
            lambda w: w["schedules"][0].update(departures=[0, 0]),
            lambda w: w["schedules"][0].update(departures=[0, 600_000]),
            lambda w: w["schedules"][0].update(circuit_millis=0),
            lambda w: w["schedules"][0].update(repeat_millis=0),
            lambda w: w["schedules"][0].update(manual=True),
            lambda w: w["schedules"][0].update(use_real_time=True),
            lambda w: w["schedules"][0].update(repeat_infinitely=True),
            lambda w: w["schedules"][0].update(maximum_gap_millis=600_001),
            lambda w: w["final_schedules"][0].update(vehicle="456"),
            lambda w: w["final_schedules"][0].update(circuit_millis=400_001),
            lambda w: w["final_schedules"][0]["routes"][0].update(platforms=["11", "99", "11"]),
            lambda w: w.update(budget_millis=1_420_150),
            lambda w: w.update(deadline_native_millis=2_420_150)]
        for change in changes:
            with self.subTest(change=change):
                wait = rail_wait(); change(wait)
                with self.assertRaises(ValueError): self.validate(wait)

    def test_mode_identity_progress_and_approved_total_bounds_are_required(self):
        changes = [lambda w: w.update(native_transport_mode="BOAT"),
            lambda w: w.update(policy="finite_native_ferry_rotation_v1"),
            lambda w: w.pop("native_transport_mode"),
            lambda w: w.update(origin_platform="99"),
            lambda w: w.update(destination_platform="99"),
            lambda w: w.update(native_route="99"),
            lambda w: w.update(stall_wall_limit_millis=240_001),
            lambda w: w.update(fixture_total_limit_millis=2_700_000),
            lambda w: w.update(fixture_total_limit_millis=4_500_000),
            lambda w: w.update(fixture_total_limit_millis=4_500_001),
            lambda w: w.update(fixture_total_limit_millis=6_299_999),
            lambda w: w.update(fixture_total_limit_millis=6_300_000),
            lambda w: w.update(fixture_total_limit_millis=6_300_001),
            lambda w: w.update(fixture_total_limit_millis=7_199_999),
            lambda w: w.update(fixture_total_limit_millis=7_200_001),
            lambda w: w.update(schedule_revalidations=1),
            lambda w: w["progress"][-1].update(native_millis=999_950),
            lambda w: w["progress"][-1].update(native_millis=1_001_001),
            lambda w: w["progress"][-1].update(native_millis=2_420_150),
            lambda w: w["progress"][-1].update(wall_elapsed_millis=2_700_001),
            lambda w: w["progress"][-1].update(riding_native_vehicle="456"),
            lambda w: w["progress"][0].update(riding_native_vehicle="123")]
        for change in changes:
            with self.subTest(change=change):
                wait = rail_wait(); change(wait)
                with self.assertRaises(ValueError): self.validate(wait)
        with self.assertRaises(ValueError): self.validate(rail_wait(), mode="FERRY")




class CompleteTravelBudgetTests(unittest.TestCase):
    def test_full_budget_is_exact_and_cannot_borrow_ferry_or_unbounded_allowance(self):
        gate.validate_journeys(synthetic())
        for value in (None, True, 2_700_000, 4_500_000, 4_500_001, 6_299_999, 6_300_000, 6_300_001, 7_199_999, 7_200_001, 9_000_000):
            with self.subTest(value=value):
                result=synthetic()
                result["fixture_total_limit_millis"]=value
                with self.assertRaises(ValueError):
                    gate.validate_journeys(result)

if __name__ == "__main__":
    unittest.main()
