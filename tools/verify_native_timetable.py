"""Independently verify a frozen, finite native surface boarding wait.

This validates recorded native inputs and observations. Synthetic test inputs
exercise this contract; they are never accepted as a substitute for the rendered
journey gates, their paid tickets, original PNGs, movement, and native world reopen.
"""
from __future__ import annotations

import math
import re

from verify_city_smoke import finite_vector, integer, mapping, require

POLICY = "finite_native_ferry_rotation_v1"
TRAIN_POLICY = "finite_native_train_rotation_v1"
LONG_MAX = 2**63 - 1
QUANTUM = 50
STOP_GRACE = 10_000
STALL_LIMIT = 240_000
TOTAL_LIMIT = 2_700_000
MAX_SIDINGS = 64
MAX_SLOTS = 4096
MAX_ROUTES = 256
MAX_PLATFORMS = 4096
MAX_PROGRESS = 4096
IDENTITY = re.compile(r"-?[1-9][0-9]{0,18}\Z")
SCHEDULE_FIELDS = {
    "siding", "vehicle", "depot", "circuit_millis", "repeat_millis",
    "departures", "maximum_gap_millis", "serves_itinerary", "manual",
    "max_vehicles", "repeat_infinitely", "use_real_time", "path_sections", "routes",
}


def identity(value, context, *, zero=False):
    require(type(value) is str and ((zero and value == "0") or IDENTITY.fullmatch(value)),
            context + " must be a canonical signed native ID.")
    require(-(2**63) <= int(value) <= LONG_MAX, context + " exceeds a native signed long.")
    return value


def _long_sum(*values, context):
    result = sum(values)
    require(0 <= result <= LONG_MAX, context + " overflows the native clock.")
    return result


def _schedules(value, active_key, origin, destination, route, fleet):
    require(type(value) is list and 1 <= len(value) <= MAX_SIDINGS,
            "The complete native component needs a bounded siding list.")
    previous_siding = None
    vehicles, route_definitions, frozen, active = set(), {}, [], []
    slot_count = route_count = platform_count = 0
    rotation = 0
    serves_any = False
    for supplied in value:
        row = mapping(supplied, "Native siding schedule")
        require(set(row) == SCHEDULE_FIELDS | {active_key}, "Unknown or missing native schedule fields.")
        siding = int(identity(row.get("siding"), "Native siding"))
        require(previous_siding is None or siding > previous_siding,
                "Native siding membership must be unique and sorted by its signed ID.")
        previous_siding = siding
        vehicle = identity(row.get("vehicle"), "Original siding vehicle")
        identity(row.get("depot"), "Native depot")
        require(vehicle in fleet and vehicle not in vehicles, "Siding fleet is missing, replaced or duplicated.")
        vehicles.add(vehicle)
        require(row.get("manual") is False and row.get("repeat_infinitely") is False
                and row.get("use_real_time") is False, "The wait needs finite automatic game-clock service.")
        integer(row.get("max_vehicles"), 1, 1, "Finite siding capacity")
        integer(row.get("path_sections"), 2, 131_072, "Actual native circuit path")
        require(type(row.get(active_key)) is bool and type(row.get("serves_itinerary")) is bool,
                "Native active and itinerary states must be actual booleans.")
        circuit = integer(row.get("circuit_millis"), 1, LONG_MAX, "Native full circuit duration")
        repeat = integer(row.get("repeat_millis"), 1, LONG_MAX, "Native finite repeat interval")
        departures = row.get("departures")
        require(type(departures) is list and 1 <= len(departures) <= MAX_SLOTS,
                "The original native departure table is missing or unbounded.")
        slot_count += len(departures)
        require(slot_count <= MAX_SLOTS, "The component departure table exceeds the rendered evidence bound.")
        slots = [integer(item, 0, LONG_MAX, "Native departure slot") for item in departures]
        require(all(a < b for a, b in zip(slots, slots[1:])), "Native departure slots are not strictly ordered.")
        wrap = _long_sum(slots[0], repeat, context="Native cyclic timetable") - slots[-1]
        require(wrap > 0, "Native departures do not fit one finite repeat cycle.")
        maximum_gap = max([wrap, *(b - a for a, b in zip(slots, slots[1:]))])
        require(integer(row.get("maximum_gap_millis"), 1, LONG_MAX, "Reported native slot gap") == maximum_gap,
                "Reported gap omits or alters an actual native departure interval.")
        circuit_with_grace = _long_sum(circuit, STOP_GRACE, QUANTUM, context="Native circuit allowance")
        rotation = _long_sum(rotation, maximum_gap, circuit_with_grace, context="Native siding rotation")
        if row[active_key]:
            active.append((vehicle, circuit_with_grace))

        routes = row.get("routes")
        require(type(routes) is list and 1 <= len(routes) <= MAX_ROUTES,
                "Native siding routes are missing or unbounded.")
        serves = False
        seen_routes = set()
        for supplied_route in routes:
            actual = mapping(supplied_route, "Native service route")
            require(set(actual) == {"route", "platforms"}, "Native route metadata is incomplete or unknown.")
            route_id = identity(actual.get("route"), "Native service route")
            require(route_id not in seen_routes, "Native siding route membership is duplicated.")
            seen_routes.add(route_id)
            platforms = actual.get("platforms")
            require(type(platforms) is list and 2 <= len(platforms) <= MAX_PLATFORMS,
                    "Native service needs its bounded original platform sequence.")
            for platform in platforms:
                identity(platform, "Native route platform")
            route_count += 1
            platform_count += len(platforms)
            require(route_count <= MAX_ROUTES and platform_count <= MAX_PLATFORMS,
                    "Native route/platform observations exceed the component bounds.")
            require(route_id not in route_definitions or route_definitions[route_id] == platforms,
                    "The same native route has inconsistent platform sequences.")
            route_definitions[route_id] = platforms
            serves |= route_id == route and any(
                a == origin and b == destination for a, b in zip(platforms, platforms[1:]))
        require(row["serves_itinerary"] == serves, "Native itinerary eligibility differs from its actual route platforms.")
        serves_any |= serves
        frozen.append({key: item for key, item in row.items() if key != active_key})
    require(len(active) <= 1 and serves_any,
            "Opposing vehicles occupy the component, or no finite siding serves the paid itinerary.")
    return frozen, active, rotation


def _entry_fleet(value, schedules):
    require(type(value) is list and len(value) == len(schedules), "The initial component fleet is incomplete.")
    rows = {row["vehicle"]: row for row in schedules}
    seen = set()
    for supplied in value:
        body = mapping(supplied, "Observed native component vehicle")
        vehicle = identity(body.get("vehicle"), "Observed native vehicle")
        require(vehicle in rows and vehicle not in seen, "The initial fleet changed or duplicated a native identity.")
        seen.add(vehicle)
        row = rows[vehicle]
        require(body.get("siding") == row["siding"] and type(body.get("on_route")) is bool
                and body["on_route"] == row["active_at_entry"], "Initial native occupancy differs from the frozen schedule.")
        finite_vector(body.get("head"), 3, "Actual native vehicle head")
        for key in ("current_platform", "next_platform", "current_route", "next_route"):
            identity(body.get(key), "Observed native " + key, zero=True)
        doors = body.get("door_multiplier")
        require(type(doors) in (int, float) and math.isfinite(doors) and -1 <= doors <= 1,
                "Native door state is invalid.")


def validate(value, leg, ticket_start, fleet, *, expected_mode="BOAT"):
    wait = mapping(value, "Frozen native train wait" if expected_mode == "TRAIN" else "Frozen native ferry wait")
    for key, expected in {
        "schema": 1, "quantum_millis": QUANTUM, "stop_grace_millis": STOP_GRACE,
        "stall_wall_limit_millis": STALL_LIMIT, "fixture_total_limit_millis": 7_200_000 if expected_mode == "TRAIN" else TOTAL_LIMIT,
    }.items():
        require(type(wait.get(key)) is int and wait[key] == expected, "Native wait changed its " + key + " contract.")
    require(expected_mode in ("BOAT", "TRAIN"), "Unsupported native surface wait mode.")
    require(wait.get("policy") == (TRAIN_POLICY if expected_mode == "TRAIN" else POLICY),
            "Missing or mismatched finite native timetable policy.")
    if expected_mode == "TRAIN":
        require(wait.get("native_transport_mode") == "TRAIN"
                and leg.get("mode") in ("INTERNATIONAL_RAIL", "INTERCITY_RAIL", "REGIONAL_RAIL", "METRO"),
                "The paid rail leg requires an explicitly bound native TRAIN wait.")
        require(all(wait.get(key) == identity(leg.get(key), "Paid rail " + key)
                    for key in ("origin_platform", "destination_platform", "native_route")),
                "The native TRAIN wait differs from the paid leg's platform or route identity.")
    else:
        # Preserve original v1 ferry receipts, which predate the explicit mode
        # field. A supplied mode can never substitute a TRAIN receipt for BOAT.
        require(wait.get("native_transport_mode", "BOAT") == "BOAT"
                and leg.get("mode", "FERRY") == "FERRY", "The paid ferry leg requires a native BOAT wait.")
    origin = identity(wait.get("origin_platform"), "Native wait origin")
    destination = identity(wait.get("destination_platform"), "Native wait destination")
    route = identity(wait.get("native_route"), "Native wait route")
    require(origin != destination, "Native wait platforms must be distinct.")
    vehicle = identity(leg.get("native_vehicle"), "Boarded original native vehicle")
    alighting = mapping(leg.get("alighting"), "Actual native destination alighting")
    require(alighting.get("destination_platform") == destination and alighting.get("native_vehicle") == vehicle,
            "The frozen wait itinerary differs from the actual native destination or vehicle.")
    leg_start = integer(leg.get("start_tick"), ticket_start, LONG_MAX, "Authenticated native boarding tick")
    entry_tick = integer(wait.get("entry_server_tick"), ticket_start, leg_start, "Native wait entry server tick")
    entry = integer(wait.get("entry_native_millis"), 0, LONG_MAX, "Native wait entry clock")
    integer(wait.get("component_section_count"), 1, 131_072, "Actual single-track component")
    frozen, active, rotation = _schedules(
        wait.get("schedules"), "active_at_entry", origin, destination, route, fleet)
    final, final_active, _ = _schedules(
        wait.get("final_schedules"), "active_at_capture", origin, destination, route, fleet)
    require(final == frozen, "Native schedules, routes, vehicles or component membership changed during the wait.")
    require(len(final_active) == 1 and final_active[0][0] == vehicle
            and any(row["vehicle"] == vehicle and row["serves_itinerary"] for row in frozen),
            "The boarded vehicle is not the actual active vehicle serving this itinerary.")
    _entry_fleet(wait.get("entry_fleet"), wait["schedules"])
    residual = active[0][1] if active else 0
    total = _long_sum(rotation, residual, context="Native wait allowance")
    budget = _long_sum(total, QUANTUM - 1, context="Native wait quantization") // QUANTUM * QUANTUM
    require(0 < budget <= TOTAL_LIMIT, "The finite timetable exceeds the unchanged whole-client bound.")
    deadline = _long_sum(entry, budget, context="Frozen native deadline")
    for key, expected in {
        "rotation_millis": rotation, "residual_millis": residual, "budget_millis": budget,
        "budget_ticks": budget // QUANTUM, "deadline_native_millis": deadline,
    }.items():
        require(type(wait.get(key)) is int and wait[key] == expected,
                "Native wait " + key + " does not follow its frozen finite timetable.")

    progress = wait.get("progress")
    require(type(progress) is list and 1 <= len(progress) <= MAX_PROGRESS,
            "Native boarding needs bounded actual server-clock observations.")
    require(integer(wait.get("schedule_revalidations"), 1, MAX_PROGRESS, "Native schedule revalidations") == len(progress),
            "Each recorded native clock observation must independently revalidate the frozen component.")
    previous_tick, previous_native, previous_wall = entry_tick, entry, 0
    last_advance_wall = 0
    for index, supplied in enumerate(progress):
        sample = mapping(supplied, "Native wait progress")
        require(set(sample) == {"server_tick", "native_millis", "wall_elapsed_millis", "riding_native_vehicle"},
                "Native wait progress contains missing or unknown fields.")
        tick = integer(sample.get("server_tick"), previous_tick, leg_start, "Observed native server tick")
        native = integer(sample.get("native_millis"), previous_native, deadline, "Observed native clock")
        wall = integer(sample.get("wall_elapsed_millis"), previous_wall, TOTAL_LIMIT, "Observed wait wall duration")
        require((native - entry) % QUANTUM == 0 and abs(native - entry - (tick - entry_tick) * QUANTUM) <= QUANTUM,
                "Native time is not the actual 50ms server-tick simulation.")
        if index == 0:
            require((tick, native, wall) == (entry_tick, entry, 0), "Native progress did not retain its exact frozen entry.")
        require(wall - last_advance_wall <= STALL_LIMIT, "A late observation revived the unchanged native-clock stall guard.")
        if native > previous_native:
            last_advance_wall = wall
        riding = sample.get("riding_native_vehicle")
        require(riding == (vehicle if index == len(progress) - 1 else ""),
                "Final boarding lacks the actual server-confirmed vehicle, or an earlier observation was already boarded.")
        previous_tick, previous_native, previous_wall = tick, native, wall
    require(wait.get("boarded_native_vehicle") == vehicle
            and type(wait.get("boarded_server_tick")) is int and wait["boarded_server_tick"] == previous_tick
            and type(wait.get("boarded_native_millis")) is int and wait["boarded_native_millis"] == previous_native,
            "Authenticated native boarding differs from the final bounded server observation.")
    return {"budget_millis": budget, "progress_samples": len(progress), "sidings": len(frozen)}
