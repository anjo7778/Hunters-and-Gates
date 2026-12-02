"""Synthetic negative controls only; these fixtures are never native evidence."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_modern_journeys as gate


def identity(index):
    return str(UUID(int=index))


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
        for leg_index in range(count):
            start, end = 200 + leg_index * 200, 300 + leg_index * 200
            a = origin if leg_index == 0 else "f/1/0/rail_station/0"
            b = destination if leg_index == count - 1 else "f/1/0/rail_station/0"
            legs.append({"mode": mode, "origin": a, "destination": b, "native_vehicle": "123", "native_model": "native_model",
                "start_tick": start, "arrival_tick": end, "travelled_metres": 100, "maximum_observed_step": 1,
                "maximum_altitude": 384 if mode == "FLIGHT" else 72, "countries": [1] if mode == "METRO" else [0, 1],
                "door": {"native_platform_validation": True, "native_model": "native_model", "car": 0,
                         "native_door_box": [0, 0, 0, 1, 2, 1], "world_target": [0, 72, 0]},
                "samples": [{"tick": start, "position": [0, 72, 0], "native_vehicle": "123", "arrived": False},
                            {"tick": end, "position": [100, 72, 0], "native_vehicle": "123", "arrived": True}]})
        journeys[name + "_journey"] = {"ticket": ticket, "origin": origin, "destination": destination,
            "paid": 100, "gold_before": 800000, "gold_after": 799900, "start_tick": 100, "arrival_tick": 1000,
            "route_preload_requests": 0, "endpoint_chunk_requests": 10, "legs": legs,
            "chartered_native_aircraft": "123" if name == "private_charter" else "0"}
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
    return {"journeys": journeys, "services": {"native_fleet_saved": ["123"]}}


class ModernJourneyGateTests(unittest.TestCase):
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


if __name__ == "__main__":unittest.main()
