"""Require actual paid passenger journeys, native frames and same-world ownership.

This gate builds on verify_modern_smoke; neither a native flat-world test nor a
manually populated JSON document substitutes for the decoded client captures.
Private pilotable aircraft must retain their own paid native registrations,
actual control/flight/fuel samples and exact common-world reload receipts.
This gate never grants Phase 4 release.
"""
from __future__ import annotations

import argparse
import json
import math
import os
from pathlib import Path
import re
from uuid import UUID

import verify_modern_smoke as foundation
import verify_native_timetable
import verify_air_timetable
import verify_municipal_commissioning
import verify_native_boarding_rejection
from verify_city_smoke import _capture, _invalid_constant, _read_file, _unique_object, digest, finite_vector, integer, mapping, require

MODELS = {
    "city_car": (1200, 4), "city_taxi": (1600, 4), "delivery_van": (2400, 2),
    "freight_truck": (4800, 2), "city_bus": (6400, 11), "ambulance": (5200, 4),
}
NATIVE = {
    "international_train": ("INTERNATIONAL_RAIL", 1), "return_train": ("INTERNATIONAL_RAIL", 1),
    "metro_transfer": ("METRO", 2), "passenger_flight": ("FLIGHT", 1),
    "private_charter": ("FLIGHT", 1),
}
FACILITY = re.compile(r"f/([01])/([01])/[a-z_]{1,40}/[0-9]{1,2}")
PRIVATE = {
    "HANGAR": ("simpleplanes:large_plane", 12800, 60000, "private_hangar_plane"),
    "HELIPAD": ("simpleplanes:helicopter", 18000, 35000, "private_helicopter_parked"),
    "AIRPORT": ("simpleplanes:large_plane", 12800, 0, "private_plane_parked"),
}
ENGINE = "xyz.przemyk.simpleplanes.upgrades.engines.furnace.FurnaceEngineUpgrade"


def private_renderer(value, aircraft):
    value = mapping(value, "Actual private aircraft renderer")
    for key in ("model", "registration", "native_entity"):
        require(value.get(key) == aircraft[key], "Private renderer changed the purchased native identity.")
    stem = "Helicopter" if aircraft["model"] == "simpleplanes:helicopter" else "LargePlane"
    prefix = "xyz.przemyk.simpleplanes.client.render."
    require(value.get("native_model_class") == prefix + "models." + stem + "Model"
            and value.get("native_metal_model_class") == prefix + "models." + stem + "MetalModel"
            and value.get("native_renderer_class") == prefix + "PlaneRenderer", "The actual native aircraft meshes and renderer are required.")
    texture = "helicopter" if stem == "Helicopter" else "large_plane"
    require(value.get("metal_texture") == "simpleplanes:textures/plane_upgrades/" + texture + "_metal.png"
            and value.get("material_texture") == "minecraft:textures/block/white_concrete.png", "Native aircraft texture evidence is missing or substituted.")


def validate_private_aircraft(journeys, owner, road_registrations, road_entities):
    gallery = mapping(journeys.get("private_aircraft_gallery"), "Private aircraft gallery")
    require(gallery.get("owner_uuid") == owner and gallery.get("owned_count") == 3
            and gallery.get("route_preload_requests") == 0, "All three personally purchased native aircraft must share the actual owner.")
    integer(gallery.get("endpoint_chunk_requests"), 1, 512, "Private aircraft endpoint exploration")
    vehicles = gallery.get("vehicles")
    require(type(vehicles) is list and len(vehicles) == 3, "Private hangar, helicopter and airport purchases are required.")
    registrations, entities, by_kind = set(), set(), {}
    images = {}
    for aircraft in vehicles:
        aircraft = mapping(aircraft, "Purchased private aircraft")
        kind = aircraft.get("facility_kind")
        require(kind in PRIVATE and kind not in by_kind, "Private aircraft facility purchases are missing or duplicated.")
        model, price, property_price, image = PRIVATE[kind]
        by_kind[kind] = aircraft
        registration = uuid(aircraft.get("registration"), "Private aircraft registration")
        entity = uuid(aircraft.get("native_entity"), "Private aircraft body")
        require(registration not in registrations | road_registrations and entity not in entities | road_entities,
                "Private purchases reused an existing registration or native body.")
        registrations.add(registration); entities.add(entity)
        facility(aircraft.get("facility"))
        require("/" + kind.lower() + "/" in aircraft["facility"] and aircraft.get("owner_uuid") == owner
                and aircraft.get("model") == model and aircraft.get("purchase_price") == price
                and aircraft.get("property_price") == property_price and aircraft.get("native_engine") == ENGINE,
                "The actual private facility, ownership, price or native engine changed.")
        before = integer(aircraft.get("wallet_before"), price, 1_000_000, "Private purchase wallet")
        after = integer(aircraft.get("wallet_after"), 0, 1_000_000, "Private paid wallet")
        require(before - after == price, "Private aircraft purchase did not reconcile one exact native gold payment.")
        before = integer(aircraft.get("property_gold_before"), property_price, 1_000_000, "Air property original wallet")
        after = integer(aircraft.get("property_gold_after"), 0, 1_000_000, "Air property paid wallet")
        require(before - after == property_price, "Air property deed payment did not reconcile exactly.")
        integer(aircraft.get("fuel_items"), 1, 16, "Collected native aircraft fuel")
        digest(aircraft.get("native_data_sha256"), "Stored aircraft native components")
        private_renderer(aircraft.get("renderer"), aircraft)
        images[image] = "native gameplay"

    for kind, name, rise, minimum_distance in (("HELIPAD", "private_helicopter", 8, 8), ("AIRPORT", "private_plane", 5, 28)):
        aircraft = by_kind[kind]
        flight = mapping(journeys.get(name + "_flight"), "Actual " + name + " flight")
        require(all(flight.get(key) == aircraft[key] for key in ("owner_uuid", "registration", "native_entity", "model", "facility")),
                "Native private flight is not the purchased aircraft and pilot.")
        start = finite_vector(flight.get("start"), 3, "Native takeoff position")
        end = finite_vector(flight.get("end"), 3, "Native landing position")
        peak = number(flight.get("peak_altitude"), -64, 1024, "Actual private flight peak")
        distance = number(flight.get("observed_distance"), 0, 100_000, "Private flight distance")
        ticks = integer(flight.get("native_ticks"), 1, 12000, "Private flight native ticks")
        require(peak > start[1] + rise and distance > minimum_distance and math.dist(start, end) <= 12.5,
                "Private aircraft did not really take off, travel and return to its authorized apron.")
        health = integer(flight.get("health_before"), 1, 10000, "Private aircraft initial condition")
        require(flight.get("health_after") == health, "The demonstrated private flight damaged its aircraft.")
        fuel_before = integer(flight.get("fuel_before"), 0, 16, "Private initial fuel")
        fuel_after = integer(flight.get("fuel_after"), 0, fuel_before, "Private remaining fuel")
        burn_before = integer(flight.get("burn_ticks_before"), 0, 100000, "Initial native burn time")
        burn_after = integer(flight.get("burn_ticks_after"), 0, 100000, "Remaining native burn time")
        require(fuel_after < fuel_before or burn_after < burn_before, "The private native engine consumed no real fuel.")
        integer(flight.get("native_fuel_cost"), 1, 10000, "Native engine fuel rate")
        yaw = number(flight.get("maximum_yaw_change"), 0, 180, "Observed native steering")
        require(kind != "HELIPAD" or yaw >= 20, "The private helicopter did not actually steer.")
        number(flight.get("maximum_pitch"), 0, 180, "Observed native pitch")
        number(flight.get("maximum_observed_step"), 0, distance, "Observed private aircraft step")
        require(flight.get("body_teleports") == 0 and flight.get("route_preload_requests") == 0 and flight.get("native_engine") == ENGINE
                and flight.get("input_policy") == "Native Simple Planes key bindings, ordinary A/D and sneak; authenticated native client handlers send all controls",
                "Private flight bypassed native controls, moved the body directly or preloaded its route.")
        values = flight.get("samples")
        require(type(values) is list and 3 <= len(values) <= 512, "Private flight lacks bounded authoritative samples.")
        first_tick, previous, maximum, travelled, throttle = None, None, -math.inf, 0, False
        for sample in values:
            sample = mapping(sample, "Private flight sample")
            tick = integer(sample.get("tick"), 0, 2 ** 63 - 1, "Native flight sample tick")
            point = finite_vector(sample.get("position"), 3, "Native private position")
            finite_vector(sample.get("velocity"), 3, "Native private velocity")
            require(sample.get("native_entity") == aircraft["native_entity"] and sample.get("health") == health
                    and type(sample.get("ground")) is bool, "Private aircraft samples changed native identity or condition.")
            throttle |= integer(sample.get("throttle"), 0, 5, "Native throttle") > 0
            integer(sample.get("fuel_items"), 0, 16, "Sampled native fuel")
            integer(sample.get("burn_ticks"), 0, 100000, "Sampled native burn time")
            number(sample.get("pitch"), -360, 360, "Sampled native pitch")
            number(sample.get("yaw"), -1_000_000, 1_000_000, "Sampled native yaw")
            if first_tick is None:
                first_tick = tick
                require(sample["ground"] is True and math.dist(point, start) < 1e-6, "Private flight did not begin on its real apron.")
            require(tick <= first_tick + ticks, "Private samples extend past the actual landed flight.")
            if previous:
                require(tick >= previous[0], "Private flight reversed native time.")
                step = math.dist(point, previous[1])
                require(step <= 2 + 8 * (tick - previous[0]), "Private flight contains an unexplained body jump.")
                travelled += step
            previous = tick, point; maximum = max(maximum, point[1])
        require(throttle and travelled > 8 and travelled <= distance + 1e-6 and maximum > start[1] + 3
                and maximum <= peak + 1e-6, "Private native samples do not substantiate the reported powered flight.")
        images[name + "_airborne"] = "native gameplay"

    reload = mapping(journeys.get("private_aircraft_reload"), "Exact saved private aircraft")
    require(reload.get("owner_uuid") == owner and reload.get("exact_vehicle_records") == 3 and reload.get("duplicate_body_count") == 0,
            "Private aircraft ownership or duplicate-body proof changed on reopen.")
    for key in ("registrations", "native_entities", "native_data_sha256"):
        require(type(reload.get(key)) is list and len(reload[key]) == 3, "Exact saved private aircraft arrays are incomplete.")
    require(set(reload["registrations"]) == registrations and set(reload["native_entities"]) == entities,
            "Reopen replaced a private registration or native body.")
    by_id = {v["registration"]: v for v in vehicles}
    for registration, entity, saved in zip(reload["registrations"], reload["native_entities"], reload["native_data_sha256"]):
        require(by_id[registration]["native_entity"] == entity and by_id[registration]["native_data_sha256"] == saved,
                "Reopen changed the aircraft's saved native components or paired identities.")
    helicopter = by_kind["HELIPAD"]
    private_renderer(journeys.get("reopened_private_aircraft_renderer"), helicopter)
    stored = mapping(journeys.get("reopened_private_aircraft_storage"), "Recollected native aircraft storage")
    require(all(stored.get(k) == helicopter[k] for k in ("registration", "native_entity", "owner_uuid")) and stored.get("duplicate_body_count") == 0,
            "Recollection or second storage replaced an existing aircraft identity.")
    digest(stored.get("native_data_sha256"), "Recollected native aircraft components")
    images["reopened_private_helicopter"] = "native gameplay"
    return images


def uuid(value, label):
    require(type(value) is str, label + " must be a UUID string.")
    try:
        parsed = UUID(value)
    except (ValueError, AttributeError) as error:
        raise ValueError(label + " is not a UUID.") from error
    require(str(parsed) == value and parsed.int != 0, label + " must be a canonical nonzero UUID.")
    return value


def number(value, low, high, label):
    require(type(value) in (int, float) and math.isfinite(value) and low <= value <= high,
            label + " is absent, nonfinite or outside its physical bound.")
    return value


def facility(value):
    require(type(value) is str and FACILITY.fullmatch(value) is not None, "Invalid generated facility identity.")
    return int(FACILITY.fullmatch(value)[1])


def fare(receipt, key):
    paid = integer(receipt.get(key), 1, 1_000_000, "Paid native fare")
    before = integer(receipt.get("gold_before"), paid, 1_000_000, "Original native wallet")
    after = integer(receipt.get("gold_after"), 0, 1_000_000, "Paid native wallet")
    require(before - after == paid, "The actual native fare must reconcile exactly once.")


def samples(values, entity, key, speed, label, allow_alighting=False):
    require(type(values) is list and 2 <= len(values) <= 258, label + " lacks bounded actual position samples.")
    previous = None
    travelled = 0.0
    for index, sample in enumerate(values):
        sample = mapping(sample, label + " sample")
        tick = integer(sample.get("tick"), 0, 2 ** 63 - 1, label + " sample tick")
        position = finite_vector(sample.get("position"), 3, label + " native position")
        alighting = allow_alighting and index == len(values) - 1 and sample.get("event") == "native destination alighting"
        require(alighting or sample.get(key) == entity, label + " changed its native identity mid-journey.")
        if previous:
            require(tick >= previous[0], label + " has reversed native time.")
            displacement = math.dist(position, previous[1])
            require(displacement <= 8 + speed * (tick - previous[0]), label + " contains an unexplained position jump.")
            travelled += displacement
        previous = tick, position
    require(travelled > 8, label + " never actually moved.")
    return travelled


def validate_air_destination(terminal, selected, leg):
    """Mirror native ordinary and finite-final-stop arrival evidence."""
    if selected["current_platform"] == leg["destination_platform"]:
        # Native display-route metadata may already describe the outgoing path.
        # The boarded route/destination remains fixed by the AIR wait verifier.
        return
    require(all(selected[key] == "0" for key in ("current_platform", "next_platform", "current_route", "next_route")),
            "The live original AIR body is not at its paid destination platform.")
    witness = mapping(terminal.get("native_final_platform_witness"), "Native finite final-platform witness")
    require(set(witness) == {"schema", "native_vehicle", "destination_platform", "matches_native_arrival", "previous_platform",
                            "path_size", "path_index", "stopping_point", "stop_index", "completed", "outgoing"},
            "Native finite final-platform witness is incomplete or has unknown fields.")
    integer(witness.get("schema"), 1, 1, "Native finite final-platform schema")
    require(witness.get("native_vehicle") == leg["native_vehicle"] and witness.get("destination_platform") == leg["destination_platform"]
            and witness.get("previous_platform") == leg["destination_platform"] and witness.get("matches_native_arrival") is True,
            "Native finite final-platform witness lacks the original body and positive destination match.")
    size = integer(witness.get("path_size"), 2, 131072, "Native finite path size")
    integer(selected.get("path_sections"), size, size, "Observed original native path size")
    integer(witness.get("path_index"), 1, size - 1, "Native completed/outgoing path boundary")
    stop = number(witness.get("stopping_point"), -math.inf, math.inf, "Native finite stopping point")
    require(number(selected.get("stopping_point"), -math.inf, math.inf, "Observed original native stopping point") == stop,
            "Native finite stopping point differs from the selected live body.")
    stop_index = integer(witness.get("stop_index"), 1, 2 ** 31 - 1, "Native outgoing stop index")
    integer(selected.get("stop_index"), stop_index, stop_index, "Observed original native stop index")
    completed = mapping(witness.get("completed"), "Native completed platform path")
    outgoing = mapping(witness.get("outgoing"), "Native outgoing siding path")
    require(set(completed) == {"saved_rail", "dwell_millis", "end_distance", "stop_index", "first_endpoint_in_platform", "second_endpoint_in_platform"}
            and set(outgoing) == {"start_distance", "stop_index"}, "Native final-platform path entries are incomplete or unbounded.")
    require(completed.get("saved_rail") == leg["destination_platform"] and completed.get("first_endpoint_in_platform") is True
            and completed.get("second_endpoint_in_platform") is True, "Native completed path does not lie inside the paid destination platform.")
    integer(completed.get("dwell_millis"), 1, 2 ** 63 - 1, "Native completed platform dwell")
    require(number(completed.get("end_distance"), -math.inf, math.inf, "Native completed platform end") == stop
            and number(outgoing.get("start_distance"), -math.inf, math.inf, "Native outgoing siding start") == stop,
            "Native final-platform path does not share its exact observed stopping boundary.")
    integer(completed.get("stop_index"), stop_index - 1, stop_index - 1, "Native completed platform stop index")
    integer(outgoing.get("stop_index"), stop_index, stop_index, "Native outgoing path stop index")


def validate_air_arrival(result, receipt, leg, name, index, owner):
    """Bind the completed leg to the live original body at actual arrival.

    ARRIVED samples carry the cached boarded ID. The forced server observation
    supplies the separate live-body lookup and fleet witness before later native
    circuit retirement; it does not claim to observe that retirement callback.
    """
    container = mapping(mapping(result.get("native_journey_observations"), "Native movement observations")
                        .get(f"{name}_leg{index + 1}"), "Original AIR movement observation")
    for key, expected in (("schema", 1), ("interval_millis", 10_000), ("retained_limit", 32)):
        integer(container.get(key), expected, expected, "AIR observation " + key)
    require(container.get("kind") == "native_passenger_movement_observation_v1", "AIR arrival observation kind changed.")
    total = integer(container.get("observations_total"), 1, 2 ** 63 - 1, "AIR movement observation count")
    observations = container.get("observations")
    require(type(observations) is list and len(observations) == min(total, 32), "AIR movement observation tail is missing or unbounded.")
    previous_tick = leg["start_tick"]
    for offset, supplied in enumerate(observations):
        terminal = mapping(supplied, "Original AIR movement observation row")
        ordinal = total - len(observations) + offset + 1
        integer(terminal.get("observation"), ordinal, ordinal, "AIR movement observation ordinal")
        previous_tick = integer(terminal.get("server_tick"), previous_tick, leg["arrival_tick"], "AIR movement observation tick")
        require(terminal.get("native_vehicle") == leg["native_vehicle"] and terminal.get("ticket") == receipt["ticket"],
                "AIR movement observation changed the original body or paid ticket.")
    require(previous_tick == leg["arrival_tick"] and leg["samples"][0]["tick"] == leg["start_tick"]
            and leg["samples"][-1]["tick"] == leg["arrival_tick"], "AIR arrival is not bound to the actual leg sample times.")
    require(terminal.get("journey") == name and type(terminal.get("leg")) is int and terminal["leg"] == index + 1
            and terminal.get("player_uuid") == owner and "observation_error" not in terminal,
            "AIR terminal observation belongs to another journey, leg or passenger, or is incomplete.")
    for key in ("arrived_observed", "ticket_present", "player_alive", "native_plan_present", "native_simulator_present",
                "native_admission_ready", "native_vehicle_present", "destination_platform_present", "destination_platform_matches_stop"):
        require(terminal.get(key) is True, "AIR terminal observation lacks " + key + ".")
    require(terminal.get("ticket_status") == "ARRIVED" and terminal.get("destination_platform") == leg["destination_platform"],
            "AIR terminal observation does not confirm the paid destination arrival.")
    # Native removal from the rider list and the later client exit are asynchronous.
    # Both true and false occur in genuine terminal observations of successful trips.
    require(type(terminal.get("native_riding")) is bool, "AIR terminal native rider state is missing.")
    position = finite_vector(terminal.get("server_position"), 3, "AIR terminal passenger position")
    require(position == leg["samples"][-1]["position"], "AIR arrival sample differs from its contemporaneous passenger position.")
    integer(terminal.get("fleet_snapshot_limit"), 32, 32, "AIR terminal native fleet limit")
    size = integer(terminal.get("native_fleet_size"), 1, 32, "AIR terminal complete native fleet size")
    fleet = terminal.get("native_fleet")
    require(type(fleet) is list and len(fleet) == size, "AIR terminal fleet is missing or truncated.")
    rows = {}; previous_id = None
    body_fields = {"vehicle", "siding", "head", "moving", "on_route", "current_platform", "next_platform", "current_route", "next_route", "door_multiplier"}
    for supplied in fleet:
        body = mapping(supplied, "AIR terminal native body")
        require(set(body) == body_fields, "AIR terminal native body is incomplete or has unknown fields.")
        native = verify_native_timetable.identity(body.get("vehicle"), "AIR terminal native vehicle")
        require(previous_id is None or int(native) > previous_id, "AIR terminal native fleet is duplicated or reordered.")
        previous_id = int(native); rows[native] = body
        verify_native_timetable.identity(body.get("siding"), "AIR terminal native siding")
        for key in ("current_platform", "next_platform", "current_route", "next_route"):
            verify_native_timetable.identity(body.get(key), "AIR terminal " + key, zero=True)
        finite_vector(body.get("head"), 3, "AIR terminal native head")
        require(type(body.get("moving")) is bool and type(body.get("on_route")) is bool, "AIR terminal native motion state is missing.")
        number(body.get("door_multiplier"), -1, 1, "AIR terminal native doors")
    native = leg["native_vehicle"]
    selected = mapping(terminal.get("selected_native_state"), "Live original AIR arrival body")
    finite_vector(selected.get("head"), 3, "Live original AIR arrival head")
    number(selected.get("door_multiplier"), -1, 1, "Live original AIR arrival doors")
    require(native in rows and {key: selected.get(key) for key in body_fields} == rows[native],
            "AIR arrival lacks one matching live original body in the complete native fleet.")
    boarded = next(body for body in leg["native_wait"]["final_fleet"] if body["vehicle"] == native)
    require(selected.get("siding") == boarded["siding"] and selected.get("on_route") is True
            and selected.get("moving") is False and selected["door_multiplier"] > 0,
            "The live original AIR body is not stopped with open doors on its original siding's route.")
    validate_air_destination(terminal, selected, leg)
    alighting = mapping(leg.get("alighting"), "Actual AIR alighting")
    require(alighting.get("journey") == name and type(alighting.get("leg")) is int and alighting["leg"] == index + 1,
            "AIR alighting belongs to another journey or leg.")
    integer(alighting.get("server_tick"), leg["arrival_tick"], receipt["arrival_tick"], "Actual AIR alighting server tick")
    integer(alighting.get("client_tick_after_exit"), 0, 2 ** 63 - 1, "Actual AIR client exit tick")
    finite_vector(alighting.get("client_position_after_exit"), 3, "Actual AIR client exit position")
    server = finite_vector(alighting.get("server_position"), 3, "Actual AIR alighting server position")
    target = finite_vector(alighting.get("expected_platform_position"), 3, "Actual AIR alighting platform position")
    destination = mapping(terminal.get("destination_exit"), "AIR terminal destination exit")
    require(target == finite_vector(destination.get("position"), 3, "AIR observed destination exit position"),
            "AIR alighting changed its observed destination exit.")
    distance = number(alighting.get("distance_squared"), 0, 9, "Actual AIR alighting distance")
    require(distance < 9 and math.isclose(distance, math.dist(server, target) ** 2, rel_tol=1e-9, abs_tol=1e-8),
            "Actual AIR alighting is outside the generated destination platform.")


def validate_navigation(value, bus, owner):
    value = mapping(value, "Native terminal road directions")
    require(uuid(value.get("player_uuid"), "Road direction player") == owner
            and value.get("origin") == bus["origin"] and value.get("destination") == bus["destination"],
            "Road directions must belong to the same native player and selected bus endpoints.")
    plan = digest(value.get("plan_fingerprint"), "Road direction physical plan")
    route = value.get("route_fingerprint")
    require(type(route) is str and route.startswith(plan[:32] + "-"), "Road directions lost their exact physical-plan binding.")
    uuid(route[33:], "Road direction path identity")
    number(value.get("road_distance"), 32, 16384, "Road direction distance")
    start = integer(value.get("start_tick"), 0, 2 ** 63 - 1, "Road direction start")
    observed = integer(value.get("observed_tick"), start + 20, start + 4800, "Road direction observation")
    integer(value.get("stopped_tick"), observed, start + 4800, "Road direction stop")
    player_tick = integer(value.get("start_player_tick"), 0, 2 ** 31 - 1, "Original native player tick")
    integer(value.get("observed_player_tick"), player_tick + 20, player_tick + 4800, "Observed native player tick")
    require(value.get("same_native_player_and_session") is True and value.get("active_after_guidance_cycle") is True
            and value.get("inactive_after_stop") is True, "Native road guidance did not survive a full tick cycle or its actual stop action.")
    before = finite_vector(value.get("position_before"), 3, "Native player before directions")
    after = finite_vector(value.get("position_after"), 3, "Native player after directions")
    require(math.dist(before, after) < 1e-6, "Road directions moved the native player.")
    gold = integer(value.get("gold_before"), 0, 1_000_000, "Native wallet before directions")
    require(value.get("gold_after") == gold == bus["gold_before"], "Road directions changed native gold before the first bus purchase.")
    integer(value.get("explicit_chunk_requests"), 0, 0, "Road direction chunk requests")
    integer(value.get("route_corridor_preload_requests"), 0, 0, "Road direction corridor preloads")
    message = value.get("start_reply")
    require(type(message) is str and message.startswith("Directions started:") and len(message) <= 512
            and value.get("stop_reply") == "Road directions ended.", "Actual authenticated navigation/stop replies are missing.")


def validate_journeys(result):
    require(type(result.get("fixture_total_limit_millis")) is int and result["fixture_total_limit_millis"] == 4_500_000,
            "Full travel evidence must declare the approved 75-minute fixture budget.")
    journeys = mapping(result.get("journeys"), "Native journey receipts")
    require(len(journeys) <= 64, "Journey receipts are unbounded.")
    tickets = set()
    expected_images = {}
    road = {}
    for name, mode in (("bus", "BUS"), ("border_taxi", "TAXI")):
        receipt = mapping(journeys.get(name + "_journey"), name)
        road[name] = receipt
        require(receipt.get("mode") == mode, "Required road service mode changed.")
        ticket = uuid(receipt.get("ticket"), name + " ticket")
        require(ticket not in tickets, "A paid ticket was reused for another journey.")
        tickets.add(ticket)
        uuid(receipt.get("native_vehicle"), name + " registration")
        entity = uuid(receipt.get("native_entity"), name + " body")
        origin, destination = facility(receipt.get("origin")), facility(receipt.get("destination"))
        require(receipt["origin"] != receipt["destination"], "Road endpoints are identical.")
        countries = receipt.get("countries_observed")
        require(type(countries) is list and len(countries) == len(set(countries)) and set(countries) <= {0, 1}, "Invalid observed road countries.")
        require(origin in countries and destination in countries, "Road movement did not reach its endpoint countries.")
        require((origin != destination) == (mode == "TAXI"), "The required local bus or cross-border taxi changed scope.")
        fare(receipt, "fare")
        distance = number(receipt.get("road_distance"), 32, 16384, "Surveyed road distance")
        observed = number(receipt.get("observed_distance"), max(32, distance * .70), distance * 4 + 1024, "Actual native road distance")
        integer(receipt.get("native_ticks"), 1, 72_000, "Road journey ticks")
        number(receipt.get("maximum_observed_step"), 0, observed, "Maximum observed road step")
        integer(receipt.get("explicit_endpoint_chunk_requests"), 0, 1024, "Road endpoint exploration")
        require(receipt.get("route_corridor_preload_requests") == 0, "Road travel explicitly preloaded its route.")
        samples(receipt.get("samples"), entity, "entity", 2, name, True)
        expected_images.update({name + "_paid_ticket": "CityTerminalScreen", name + "_boarded": "native gameplay", name + "_moving": "native gameplay"})

    gallery = mapping(journeys.get("original_vehicle_gallery"), "Original vehicle gallery")
    require(gallery.get("owned_count") == 6 and gallery.get("route_corridor_preload_requests") == 0, "The original six-model owned gallery is incomplete.")
    integer(gallery.get("exploration_requests_total"), 1, 1024, "Gallery exploration")
    require(gallery.get("unique_requested_chunks") == gallery["exploration_requests_total"], "Gallery exploration repeated chunks.")
    integer(gallery.get("route_candidates_inspected"), 2, 256, "Road route-selection work")
    models = gallery.get("models")
    require(type(models) is list and len(models) == 6, "Six actual model records are required.")
    registrations, entities, owners, seen = set(), set(), set(), set()
    for model in models:
        model = mapping(model, "Original native model")
        name = model.get("model", "").removeprefix("huntersgates:")
        require(name in MODELS and name not in seen and model.get("model") == "huntersgates:" + name, "Original model set is missing or duplicated.")
        seen.add(name)
        registration = uuid(model.get("registration"), name + " ownership")
        entity = uuid(model.get("native_entity"), name + " native entity")
        require(registration not in registrations and entity not in entities, "Original vehicles share a registration or entity UUID.")
        registrations.add(registration); entities.add(entity)
        owners.add(uuid(model.get("owner"), name + " owner"))
        require((model.get("purchase_price"), model.get("seats")) == MODELS[name] and model.get("after_reload") is False, "Native model price, capacity or checkpoint differs.")
        facility(model.get("garage")); digest(model.get("native_saved_sha256"), "Saved native components")
        renderer = mapping(journeys.get("renderer_" + name), name + " renderer")
        require(renderer.get("native_entity") == entity and renderer.get("seats") == model["seats"] and renderer.get("after_reload") is False,
                "Rendered body is not the actual purchased vehicle.")
        require(renderer.get("model") == "huntersgates:frame/" + name and renderer.get("texture") == "huntersgates:textures/entity/automobile/city_palette.png",
                "The native renderer did not use the original model and texture.")
        require(type(renderer.get("native_model_class")) is str and renderer["native_model_class"].startswith("io.github.foundationgames.automobility.automobile.render."), "The pinned native frame renderer is missing.")
        expected_images["vehicle_" + name] = "native gameplay"
    require(len(owners) == 1, "The original gallery belongs to more than one player.")
    validate_navigation(journeys.get("road_navigation"), road["bus"], next(iter(owners)))
    expected_images["road_directions_active"] = "CityTerminalScreen"
    reload = mapping(journeys.get("road_vehicle_reload"), "Saved road identities")
    require(reload.get("exact_vehicle_records") == 6 and type(reload.get("registrations")) is list
            and len(reload["registrations"]) == 6 and set(reload["registrations"]) == registrations, "Native vehicle registrations changed at reopen.")
    require(reload.get("bus_ticket") == road["bus"]["ticket"] and reload.get("border_taxi_ticket") == road["border_taxi"]["ticket"], "Road tickets changed at reopen.")
    recollected = mapping(journeys.get("reopened_vehicle_recollection"), "Recollected native bus")
    original_bus = next(model for model in models if model["model"] == "huntersgates:city_bus")
    require(recollected.get("after_reload") is True and all(recollected.get(key) == original_bus[key] for key in ("model", "registration", "native_entity", "owner", "purchase_price", "seats", "garage")), "Recollection replaced the original bus identity or ownership.")
    digest(recollected.get("native_saved_sha256"), "Recollected native components")
    renderer = mapping(journeys.get("renderer_reopened_city_bus"), "Reopened bus renderer")
    require(renderer.get("native_entity") == original_bus["native_entity"] and renderer.get("after_reload") is True, "The reopened native body was not rendered.")
    expected_images["vehicle_reopened_city_bus"] = "native gameplay"

    native_receipts = {}
    saved_fleet = foundation.fleet(result["services"].get("native_fleet_saved"), "Saved managed native fleet")
    native_tickets = []
    for name, (mode, count) in NATIVE.items():
        receipt = mapping(journeys.get(name + "_journey"), name)
        native_receipts[name] = receipt
        ticket = uuid(receipt.get("ticket"), name + " ticket")
        require(ticket not in tickets, "Native passenger tickets were reused.")
        tickets.add(ticket); native_tickets.append(ticket)
        fare(receipt, "paid")
        start = integer(receipt.get("start_tick"), 0, 2 ** 63 - 1, "Native trip start")
        end = integer(receipt.get("arrival_tick"), start + 1, start + 72_000, "Native trip arrival")
        origin, destination = facility(receipt.get("origin")), facility(receipt.get("destination"))
        require(receipt["origin"] != receipt["destination"], "Native journey has no distinct destination.")
        require((origin == destination) == (mode == "METRO"), "Native journey country scope changed.")
        require(receipt.get("route_preload_requests") == 0, "Native journey explicitly preloaded its route.")
        integer(receipt.get("endpoint_chunk_requests"), 0, 1024, "Native endpoint exploration")
        legs = receipt.get("legs")
        require(type(legs) is list and len(legs) == count, "Native itinerary lacks its required legs or transfer.")
        previous = receipt["origin"]
        expected_images[name + "_ticket"] = "CityTerminalScreen"
        for index, leg in enumerate(legs):
            leg = mapping(leg, name + " leg")
            require(leg.get("mode") == mode and leg.get("origin") == previous, "Native transfer itinerary is disconnected.")
            facility(leg.get("destination")); previous = leg["destination"]
            native = leg.get("native_vehicle")
            # Finite native AIR pools retire idle bodies between separate trips.
            # Authenticate aircraft against their immutable boarding observation;
            # the foundation independently checks the final fleet across reopen.
            if mode != "FLIGHT":
                require(native in saved_fleet, "The passenger native vehicle is absent from the original saved fleet.")
            begin = integer(leg.get("start_tick"), start, end, "Native boarding tick")
            if mode in ("INTERNATIONAL_RAIL", "METRO"):
                verify_native_timetable.validate(leg.get("native_wait"), leg, start, saved_fleet, expected_mode="TRAIN")
                if index:
                    require(legs[index - 1]["destination_platform"] == leg["origin_platform"],
                            "The paid native rail transfer changes its actual connecting platform.")
            elif mode == "FLIGHT":
                verify_air_timetable.validate(leg.get("native_wait"), leg, start,
                                              offer_before_purchase=name == "private_charter")
            integer(leg.get("arrival_tick"), begin + 1, end, "Native alighting tick")
            distance = number(leg.get("travelled_metres"), 8, 32768, "Actual native travel distance")
            number(leg.get("maximum_observed_step"), 0, distance, "Native maximum step")
            altitude = number(leg.get("maximum_altitude"), -64, 1024, "Actual aircraft altitude")
            if mode == "FLIGHT": require(altitude > 320, "The actual aircraft never reached cruise altitude.")
            door = mapping(leg.get("door"), "Native open door")
            require(door.get("native_platform_validation") is True and door.get("native_model") == leg.get("native_model") and bool(leg.get("native_model")), "Real native model/platform boarding was not observed.")
            integer(door.get("car"), 0, 128, "Native car index")
            bounds = finite_vector(door.get("native_door_box"), 6, "Native model door box")
            require(all(bounds[i] <= bounds[i + 3] for i in range(3)), "Native door bounds are inverted.")
            finite_vector(door.get("world_target"), 3, "Physical native doorway")
            values = leg.get("samples")
            samples(values, native, "native_vehicle", 12, name)
            require(values[-1].get("arrived") is True, "Native samples lack actual arrival.")
            if mode == "FLIGHT": validate_air_arrival(result, receipt, leg, name, index, next(iter(owners)))
            countries = leg.get("countries")
            # CountryState.countryAt returns -1 outside any configured country.
            # The controlled fixture has countries 0 and 1; neutral flight space
            # must not replace either actual endpoint-country observation below.
            require(type(countries) is list and 1 <= len(countries) <= 3
                    and all(type(country) is int and country in (-1, 0, 1) for country in countries)
                    and len(countries) == len(set(countries)), "Native country observations are invalid.")
            require(facility(leg["origin"]) in countries and facility(leg["destination"]) in countries, "Native passenger never reached both endpoint countries.")
            for suffix in ("boarded", "moving", "arrival"):
                expected_images[f"{name}_leg{index + 1}_{suffix}"] = "native gameplay"
        require(previous == receipt["destination"], "Native itinerary did not end at its purchased destination.")
        require(receipt.get("chartered_native_aircraft") == (legs[0]["native_vehicle"] if name == "private_charter" else "0"), "Private charter does not bind the exact boarded native aircraft.")
    for forward, reverse in (("international_train", "return_train"), ("passenger_flight", "private_charter")):
        a, b = native_receipts[forward], native_receipts[reverse]
        require(a["origin"] == b["destination"] and a["destination"] == b["origin"], "The required return journey was replaced by another route.")
        if forward == "international_train":
            outbound, returning = a["legs"][0], b["legs"][0]
            require(outbound["origin_platform"] == returning["destination_platform"]
                    and outbound["destination_platform"] == returning["origin_platform"],
                    "The paid return train does not reverse the original actual native platforms.")
    reload = mapping(journeys.get("native_passenger_reload"), "Native passenger reload")
    require(reload.get("arrived_count") == 5 and reload.get("duplicate_ticket_count") == 0 and reload.get("route_preload_requests") == 0
            and type(reload.get("tickets")) is list and len(reload["tickets"]) == 5 and set(reload["tickets"]) == set(native_tickets), "Native arrived tickets changed at reopen.")
    expected_images.update(validate_private_aircraft(journeys, next(iter(owners)), registrations, entities))
    return {"passenger_journeys": 7, "native_legs": 6, "owned_original_frames": 6, "owned_private_aircraft": 3, "piloted_private_flights": 2, "road_navigation_verified": True, "expected_images": expected_images}


def verify(evidence=foundation.EVIDENCE, expected_source=None, expected_seed=24, expected_country_size=1024):
    evidence = Path(evidence)
    facts = foundation.verify(evidence, expected_source, expected_seed, expected_country_size)
    result = json.loads(_read_file(evidence / "result.json", 64, 2_000_000), object_pairs_hook=_unique_object, parse_constant=_invalid_constant)
    facts.update(verify_municipal_commissioning.validate(result))
    journey_facts = validate_journeys(result)
    screenshots = mapping(result.get("screenshots"), "Actual passenger captures")
    for name, view in journey_facts.pop("expected_images").items():
        capture = _capture(evidence, screenshots.get(name), name)
        require(capture.get("view") == view and capture["width"] >= 960 and capture["height"] >= 540,
                "A required native journey capture is absent or shows the wrong surface: " + name)
        require(result["checks"].count(name + " screenshot captured") == 1, "Required native capture is missing from completed steps: " + name)
    facts.update(journey_facts)
    facts.update(verify_native_boarding_rejection.validate(result))
    return facts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=foundation.EVIDENCE)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    parser.add_argument("--expected-seed", type=int, default=24)
    parser.add_argument("--expected-country-size", type=int, default=1024)
    args = parser.parse_args()
    print(json.dumps(verify(args.evidence, args.expected_source, args.expected_seed, args.expected_country_size), indent=2))


if __name__ == "__main__":
    main()
