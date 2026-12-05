#!/usr/bin/env python3
"""Read original ticket, wallet, country and calendar files after real native travel.

The road kernel and starting wallets are disclosed fixture prerequisites. Native
GameTest execution must use the city+transport+Society profile. File-factory
reopen is not a cold JVM restart, and this proof does not retime transit fleets.
"""
from __future__ import annotations

import argparse
from fractions import Fraction
import json
import math
from pathlib import Path
import re
import uuid
import xml.etree.ElementTree as ET

from verify_artifact_history import Node, decode_nbt, exact_json, identifier, integer, named
from verify_npc_mining_restart import safe_file
from verify_offline_calendar_restart import bounded, digest, require, sha

SERVICES = "huntersgates_society_services"
PREFERENCES = "data/huntersgates_calendar_preferences.dat"
CLOCK = "data/huntersgates_living_time.dat"
COUNTRIES = "data/huntersgates_countries.dat"
PHASES = {
    "physical-journey": ("closed-before-booking", "booked", "closed-with-ticket", "boarded-after-closing", "moving", "arrived", "arrival-replayed"),
    "closed-refund": ("closed-before-booking", "booked", "closed-with-ticket", "refunded", "refund-replayed"),
}
NATIVE_CASES = {
    "actualpublicticketsurvivescalendarclosingandnativereopenuntilphysicalarrival",
    "closedcalendarrejectsfreshpublicbookingsandpreservesexactnativerefunds",
}
SOLAR_PHASES = {"DAYLIGHT": (0, 12000, "daylight_minutes"), "SUNSET": (12000, 1000, "sunset_minutes"),
                "NIGHT": (13000, 10000, "night_minutes"), "SUNRISE": (23000, 1000, "sunrise_minutes")}


def strings(node: Node, maximum: int) -> list[str]:
    node.kind(9)
    require(type(node.value) is list and len(node.value) <= maximum, "Invalid bounded original text list")
    return [Node(value, node.types, (*node.path, str(index))).text(160) for index, value in enumerate(node.value)]


def vector(node: Node) -> tuple[float, float, float]:
    node.kind(9)
    require(type(node.value) is list and len(node.value) == 3, "Original position must have three coordinates")
    for index, value in enumerate(node.value):
        require(Node(value, node.types, (*node.path, str(index))).kind(6).value == value
                and type(value) is float and math.isfinite(value) and abs(value) <= 30_000_001,
                "Invalid original position coordinate or NBT type")
    return tuple(node.value)


def actor(node: Node) -> tuple[str, str]:
    node.keys({"kind", "id"})
    kind = node.child("kind").text(16)
    require(kind in {"PLAYER", "HUNTER", "CIVILIAN", "PUBLIC"}, "Unsupported original transport actor")
    return kind, node.child("id").identity()


def ticket(node: Node) -> dict:
    node.keys({"id", "actor", "purpose", "origin", "destination", "routes", "leg", "status", "created", "departure", "last",
               "elapsed", "paid", "refund", "cargo", "physical", "completed"}, {"vehicle"})
    result = {key: node.child(key).text(160) for key in ("purpose", "origin", "destination", "status", "cargo")}
    result.update({key: node.child(key).number(low=-1 if key == "completed" else 0) for key in
                   ("created", "departure", "last", "elapsed", "paid", "refund", "completed")})
    result.update(id=node.child("id").identity(), actor=actor(node.child("actor")), routes=strings(node.child("routes"), 8),
                  leg=node.child("leg").number(3, 0, 7), physical=node.child("physical").number(1, 0, 1),
                  vehicle=node.child("vehicle").identity() if "vehicle" in node.value else None)
    require(result["created"] <= result["last"] and result["created"] <= result["departure"]
            and result["refund"] <= result["paid"], "Contradictory original ticket time or custody")
    return result


def route(node: Node) -> dict:
    node.keys({"id", "origin", "destination", "mode", "country", "distance", "fare", "duration", "interval", "status", "proof", "roads"})
    result = {key: node.child(key).text(160) for key in ("id", "origin", "destination", "mode", "status", "proof")}
    result.update({key: node.child(key).number() for key in ("distance", "fare", "duration", "interval")})
    result["country"] = node.child("country").number(3, 0, 31)
    result["roads"] = strings(node.child("roads"), 512)
    return result


def road_proof(chosen: dict, saved_plan: Node) -> tuple[tuple[int, int], ...]:
    """Original Path fingerprint = plan SHA prefix + named UUID of Java's point list."""
    require(saved_plan.child("schema").number(3) == 1
            and saved_plan.child("dimension").text(64) == "minecraft:overworld", "Foreign original road construction owner")
    plan_hash = sha(saved_plan.child("fingerprint").text(64))
    vertices = saved_plan.child("vertices", 11).value
    require(type(vertices) is tuple and 6 <= len(vertices) <= 3 * 131072 and len(vertices) % 3 == 0,
            "Invalid bounded original road vertices")
    original_points = {(vertices[i], vertices[i + 1]) for i in range(0, len(vertices), 3)}
    points = []
    cell_refs = []
    for reference in chosen["roads"]:
        if reference.startswith("cell/") and not points:
            cell_refs.append(reference)
            continue
        fields = reference.split("/")
        require(len(fields) == 4 and fields[0] == "point"
                and fields[1] == str(len(points)), "Missing or noncanonical ordered original route point")
        require(all(re.fullmatch(r"0|-?[1-9][0-9]{0,6}", value) for value in fields[2:]),
                "Noncanonical original route coordinate")
        point = tuple(int(value) for value in fields[2:])
        require(all(abs(value) <= 2_000_000 for value in point) and point in original_points,
                "Route corner is outside its saved original road plan")
        points.append(point)
    require(2 <= len(points) <= 512 and len(points) == len(set(points)), "Invalid original compact route corners")
    distance = 0
    cells = set()
    for (ax, az), (bx, bz) in zip(points, points[1:]):
        require((ax == bx) != (az == bz), "Original route segment is not a nonzero native axis segment")
        distance += abs(bx - ax) + abs(bz - az)
        require(distance <= 512, "Native fixture route exceeds its disclosed physical bound")
        cells.update(f"cell/{x}/{z}" for z in range(min(az, bz) // 256, max(az, bz) // 256 + 1)
                     for x in range(min(ax, bx) // 256, max(ax, bx) // 256 + 1))
    require(cell_refs == sorted(cells), "Saved native route cell references differ from its actual ordered corners")
    java_points = "[" + ", ".join(f"Point[x={x}, z={z}]" for x, z in points) + "]"
    require(chosen["proof"] == plan_hash[:32] + "-" + named(java_points),
            "Original composite road proof differs from saved plan and ordered native points")
    require(chosen["distance"] == distance, "Original route distance differs from its native Manhattan segments")
    return tuple(points)


def clock(node: Node) -> dict:
    node.keys({"schema", "world_seed", "epoch", "settings_revision", "settings", "position", "last_game_time", "last_day_time", "pause_reason", "ecology", "native_baseline"})
    require(node.child("schema").number(3) == 1 and node.child("pause_reason").text(48) == "NONE", "Unavailable original clock")
    settings = node.child("settings").keys({"enabled", "daylight_minutes", "night_minutes", "sunrise_minutes", "sunset_minutes"})
    enabled = settings.child("enabled").number(1, 0, 1)
    durations = {key: settings.child(key).number(3, 1, 10080) * 1200 for _, _, key in SOLAR_PHASES.values()}
    position = node.child("position").keys({"solar_day", "phase", "numerator", "denominator"})
    phase = position.child("phase").text(16); require(phase in SOLAR_PHASES, "Unknown native solar phase")
    solar_day = position.child("solar_day").number(high=((1 << 63) - 1 - 24000) // 24000)
    texts = [position.child(key).text(160) for key in ("numerator", "denominator")]
    require(all(text.isascii() and text.isdecimal() and (text == "0" or not text.startswith("0")) for text in texts), "Invalid exact clock fraction")
    n, d = map(int, texts)
    require(d > 0 and 0 <= n < d and math.gcd(n, d) == 1 and max(n.bit_length(), d.bit_length()) <= 256,
            "Noncanonical original rational clock")
    fraction = Fraction(n, d); start, span, duration_key = SOLAR_PHASES[phase]
    solar = start + span * fraction
    civil_day = solar_day + (solar >= 18000)
    minute = int(((solar + 6000) % 24000) * Fraction(60, 1000))
    elapsed = solar_day * sum(durations.values()) + fraction * durations[duration_key]
    for name, (_, _, key) in SOLAR_PHASES.items():
        if name == phase: break
        elapsed += durations[key]
    return {"seed": node.child("world_seed").number(low=-(1 << 63)), "epoch": identifier(node.child("epoch").text(36)),
            "revision": node.child("settings_revision").number(), "enabled": bool(enabled), "durations": durations,
            "game_time": node.child("last_game_time").number(), "civil_day": civil_day, "minute": minute,
            "elapsed": elapsed, "raw": node.value}


def calendar(node: Node, country: int, point: dict) -> dict:
    node.keys({"schema", "calendar_version", "world_seed", "revision", "country_offsets", "annual_notices", "opening_windows"})
    require(node.child("schema").number(3) == 3 and node.child("calendar_version").number(3) == 1
            and node.child("world_seed").number(low=-(1 << 63)) == point["seed"], "Wrong adopted calendar version or world")
    offsets = {}
    for row in node.child("country_offsets").rows(32):
        row.keys({"country", "minutes"}); identity = row.child("country").number(3, 0, 31)
        amount = row.child("minutes").number(3, -840, 840)
        require(identity not in offsets and amount != 0, "Duplicate or noncanonical original local offset")
        offsets[identity] = amount
    require(offsets.get(country, 0) == 0, "This native journey requires the disclosed original zero local offset")
    windows = {}
    services = ("SHOPS", "RESTAURANTS", "ACADEMY", "WORKSHOPS", "PUBLIC_TRANSPORT")
    for row in node.child("opening_windows").rows(160):
        row.keys({"country", "service", "weekdays", "opens_minute", "closes_minute"})
        key = (row.child("country").number(3, 0, 31), row.child("service").text(16))
        require(key not in windows and key[1] in services, "Duplicate or unsupported original admission window")
        weekdays = row.child("weekdays").number(3, 1, 127)
        opening = row.child("opens_minute").number(3, 0, 1439); closing = row.child("closes_minute").number(3, 0, 1439)
        require(opening != closing, "Ambiguous original public opening")
        windows[key] = (weekdays, opening, closing)
    require((country, "PUBLIC_TRANSPORT") in windows, "No explicitly adopted departure-country public window")
    closure = False; notice_ids = set()
    lengths = (31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    for row in node.child("annual_notices").rows(64):
        row.keys({"id", "country", "month", "day", "title"}, {"closed_services"})
        owner = row.child("country").number(3, -1, 31); identity = row.child("id").text(32)
        require((owner, identity) not in notice_ids, "Duplicate original holiday")
        notice_ids.add((owner, identity)); row.child("title").text(80)
        month = row.child("month").number(3, 1, 12); day = row.child("day").number(3, 1, lengths[month - 1])
        mask = row.child("closed_services").number(3, 1, 31) if "closed_services" in row.value else 0
        require(owner >= 0 or mask == 0, "A global announcement cannot close a country's service")
        closure |= owner == country and bool(mask & 16) and sum(lengths[:month - 1]) + day - 1 == point["civil_day"] % 365
    weekday_mask, opening, closing = windows[(country, "PUBLIC_TRANSPORT")]
    day, minute = point["civil_day"], point["minute"]
    if opening < closing:
        within = opening <= minute < closing
    elif minute < closing:
        within = True; day -= 1
    else:
        within = minute >= opening
    admitted = point["enabled"] and not closure and within and day >= 0 and bool(weekday_mask & (1 << (day % 7)))
    return {"open": admitted, "revision": node.child("revision").number(), "window": windows[(country, "PUBLIC_TRANSPORT")], "raw": node.value}


def displayed_clock(point: dict, level: Node) -> dict:
    """Match status's two original sources without changing the saved checkpoint.

    LivingTimeServer.status uses the exact saved rational position while enabled,
    and CalendarPosition.fromNativeDayTime(level.getDayTime()) while disabled.
    The latter intentionally excludes the retained native fractional solar unit.
    """
    if point["enabled"]:
        return point
    maximum_day = ((1 << 63) - 1 - 24000) // 24000
    native = level.child("DayTime").number(4, 0, (maximum_day + 1) * 24000 - 1)
    day, unit = divmod(native, 24000)
    return {**point, "civil_day": day + (unit >= 18000), "minute": ((unit + 6000) % 24000) * 60 // 1000}


def wallet(node: Node, identity: str) -> dict:
    require(node.child("UUID").identity() == identity and node.child("Dimension").text(64) == "minecraft:overworld", "Foreign original player file")
    value = node.child("neoforge:attachments", 10).child("sololeveling:player_variables", 10).child("golds", 6).value
    require(type(value) is float and math.isfinite(value) and value.is_integer() and 0 <= value <= 1_000_000_000_000,
            "Invalid exact original native gold")
    return {"gold": int(value), "position": vector(node.child("Pos")), "node": node}


def read_phase(directory: Path, report: dict, name: str) -> dict:
    observation = report["native_phases"][name]
    require(type(observation) is dict and set(observation) == {"game_time", "native_cycle", "local_day", "local_minute", "calendar_open", "clock_enabled", "files"},
            "Unknown or missing phase observation")
    base_files = {"level.dat", "data/hunter_society.dat", PREFERENCES, CLOCK, COUNTRIES,
                  *(f"playerdata/{report[key]}.dat" for key in ("owner", "other"))}
    physical = report["case"] == "physical-journey" and name in PHASES["physical-journey"][3:]
    expected = base_files | ({"observed-native-body.nbt"} if physical else set())
    files = observation["files"]
    require(type(files) is dict and set(files) == expected, "Missing, extra or substituted original phase files")
    decoded = {}
    for relative, wanted in files.items():
        path = safe_file(directory, name + "/" + relative)
        require(digest(path) == sha(wanted), "Original phase file changed: " + relative)
        decoded[relative] = decode_nbt(bounded(path, 64 * 1024 * 1024))
    level = decoded["level.dat"].child("Data", 10)
    now = level.child("Time").number()
    require(now == integer(observation["game_time"]), "Reported native elapsed time differs from original level.dat")
    point = clock(decoded[CLOCK].child("data", 10))
    require(point["seed"] == level.child("WorldGenSettings", 10).child("seed").number(low=-(1 << 63))
            and 0 <= now - point["game_time"] <= 1, "Clock/world ownership or native observation order differs")
    displayed = displayed_clock(point, level)
    prefs = calendar(decoded[PREFERENCES].child("data", 10), report["country"], displayed)
    require(type(observation["calendar_open"]) is bool and observation["calendar_open"] is prefs["open"]
            and type(observation["clock_enabled"]) is bool and observation["clock_enabled"] is point["enabled"]
            and observation["local_day"] == displayed["civil_day"] and observation["local_minute"] == displayed["minute"],
            "Reported local admission disagrees with independently decoded saved time and policy")
    country_node = decoded[COUNTRIES].child("data", 10)
    require(country_node.child("schema").number(3) == 1, "Unknown original country envelope")
    geography = exact_json(country_node.child("state_json", 7).value)
    require(geography.get("seed") == point["seed"] and type(geography.get("countries")) is list
            and len(geography["countries"]) <= 32, "Calendar does not belong to original country owner")
    countries = [row for row in geography["countries"] if row.get("id") == report["country"]]
    require(len(countries) == 1, "Unknown or duplicated departure country")
    society = decoded["data/hunter_society.dat"].child("data", 10)
    require(society.child("simulationCycle").number() == integer(observation["native_cycle"]), "Foreign original Society cycle")
    services = society.child(SERVICES, 10)
    require(services.child("schema").number(3) == 3, "The controlled current original services owner is not readable")
    services.child("policy_revision").number()
    transport = services.child("transport", 10)
    require(transport.child("schema").number(3) == 2 and transport.child("clock").text(64) == "minecraft_game_seconds_v1",
            "The original elapsed travel clock or codec was replaced")
    routes = {}
    for row in transport.child("routes").rows(8192):
        value = route(row); require(value["id"] not in routes, "Duplicate original route"); routes[value["id"]] = value
    trips = {}
    for row in transport.child("trips").rows(4096):
        value = ticket(row); require(value["id"] not in trips, "Duplicate original ticket"); trips[value["id"]] = value
    vehicles = {}
    for row in transport.child("vehicles").rows(4096):
        identity = row.child("id").identity(); require(identity not in vehicles, "Duplicate original vehicle registration")
        vehicles[identity] = {"owner": actor(row.child("owner")), "entity": row.child("entity").identity(),
                              "trip": row.child("trip").identity() if "trip" in row.value else None,
                              "status": row.child("status").text(32), "model": row.child("model").text(128)}
    refunds = {}
    for row in transport.child("refunds").rows(4096):
        owner = actor(row.child("owner")); require(owner not in refunds, "Duplicate original refund")
        refunds[owner] = row.child("amount").number()
    revenues = {}
    for row in transport.child("revenue").rows(32):
        owner = row.child("country").number(3, 0, 31); require(owner not in revenues, "Duplicate original fare revenue")
        revenues[owner] = row.child("amount").number()
    players = {key: wallet(decoded[f"playerdata/{report[key]}.dat"], report[key]) for key in ("owner", "other")}
    return {"now": now, "clock": point, "calendar": prefs, "country": countries[0], "routes": routes, "trips": trips,
            "vehicles": vehicles, "refunds": refunds, "revenues": revenues, "players": players,
            "body": decoded.get("observed-native-body.nbt"), "files": files}


def body(node: Node, report: dict) -> tuple[float, float, float]:
    require(node.child("UUID").identity() == report["body"] and node.child("id").text(128) == "automobility:automobile",
            "A different native body supplied the journey")
    tags = node.child("NeoForgeData", 10)
    require(tags.child("huntersgates_vehicle").identity() == report["vehicle"]
            and tags.child("huntersgates_trip").identity() == report["ticket"], "Physical body and original ticket/vehicle custody disagree")
    tags.child("huntersgates_generation").number(low=1)
    return vector(node.child("Pos"))


def validate_states(report: dict, states: dict) -> dict:
    """Compare decoded native owners. Reported verdicts never replace these predicates."""
    names = PHASES[report["case"]]; first = states[names[0]]; booked = states["booked"]; closed = states["closed-with-ticket"]
    route_id, ticket_id = report["route"], report["ticket"]
    chosen = first["routes"].get(route_id)
    require(chosen is not None and chosen["mode"] == "TAXI" and chosen["status"] == "READY"
            and chosen["origin"] == report["origin"] and chosen["destination"] == report["destination"]
            and chosen["country"] == report["country"] and 80 <= chosen["distance"] <= 512,
            "No original completed direct taxi route owns the measured fixture")
    require(chosen["id"] == "road/" + named(chosen["origin"] + ">" + chosen["destination"] + ":TAXI:" + chosen["proof"])
            and chosen["fare"] == max(1, 1 + chosen["distance"] // 128) and chosen["duration"] == max(1, (chosen["distance"] + 7) // 8)
            and chosen["interval"] == 1 and report["fare"] == chosen["fare"] and report["route_distance"] == chosen["distance"],
            "Native route identity, elapsed duration or fare differs from the original source rules")
    fare = chosen["fare"]; original = booked["trips"].get(ticket_id)
    require(original is not None and original["actor"] == ("PLAYER", report["owner"]) and original["purpose"] == "PERSONAL"
            and original["origin"] == chosen["origin"] and original["destination"] == chosen["destination"]
            and original["routes"] == [route_id] and original["leg"] == 0 and original["paid"] == fare and original["cargo"] == ""
            and original["created"] == booked["now"] // 20 and original["departure"] == original["created"],
            "Wrong original funded passenger ticket")
    require(not first["trips"] and not first["calendar"]["open"] and booked["calendar"]["open"]
            and booked["now"] < closed["now"] and not closed["calendar"]["open"], "No measured native opening-to-closing boundary")
    require(booked["calendar"]["window"][0] == 127
            and booked["calendar"]["window"][2] == (booked["calendar"]["window"][1] + 1) % 1440,
            "The disclosed closing prerequisite is not exactly one actual civil minute")
    immutable = ("id", "actor", "purpose", "origin", "destination", "routes", "leg", "created", "departure", "paid", "cargo")
    previous_time = first["now"]
    for index, name in enumerate(names):
        saved = states[name]
        require(saved["now"] >= previous_time and saved["clock"]["seed"] == first["clock"]["seed"]
                and saved["clock"]["epoch"] == first["clock"]["epoch"] and saved["clock"]["durations"] == first["clock"]["durations"]
                and saved["routes"][route_id] == chosen, "Original route, epoch, clock durations or observation ordering changed")
        previous_time = saved["now"]
        if index >= 1:
            require(saved["calendar"]["raw"] == booked["calendar"]["raw"], "Admission closed through a policy rewrite instead of original native ticks")
        if name not in {"refunded", "refund-replayed"}:
            require(saved["clock"]["enabled"] and saved["clock"]["revision"] == first["clock"]["revision"]
                    and saved["clock"]["elapsed"] - first["clock"]["elapsed"] == saved["clock"]["game_time"] - first["clock"]["game_time"],
                    "Saved exact calendar progress did not follow the observed original native quanta")
        else:
            require(not saved["clock"]["enabled"] and saved["clock"]["revision"] == first["clock"]["revision"] + 1,
                    "Refund control did not use the actual single owner clock disable")
        require(saved["players"]["other"]["gold"] == 1000 and not saved["refunds"], "Denied observer gained/lost gold or native refund remained unclaimed")
        terminal_arrival = name in {"arrived", "arrival-replayed"}; terminal_refund = name in {"refunded", "refund-replayed"}
        expected_gold = 1000 if index == 0 or terminal_refund else 1000 - fare
        require(saved["players"]["owner"]["gold"] == expected_gold
                and sum(saved["revenues"].values()) == (fare if terminal_arrival else 0)
                and saved["revenues"].get(report["country"], 0) == (fare if terminal_arrival else 0),
                "Original wallet, unused fare or earned route revenue is not conserved")
        if index == 0:
            require(not saved["vehicles"], "Closed admission created a native vehicle"); continue
        require(set(saved["trips"]) == {ticket_id}, "Admission or replay created another original ticket")
        current = saved["trips"][ticket_id]
        require(all(current[key] == original[key] for key in immutable), "The same native ticket was replaced or its paid itinerary changed")
        require(current["last"] <= saved["now"] // 20 and current["completed"] <= saved["now"] // 20,
                "A ticket contains future original elapsed travel time")
        moving = name in {"boarded-after-closing", "moving"}
        if terminal_arrival or terminal_refund:
            require(current["status"] == ("ARRIVED" if terminal_arrival else "CANCELLED") and current["refund"] == 0
                    and current["physical"] == 0 and current["vehicle"] is None and current["completed"] >= current["created"]
                    and current["elapsed"] == (chosen["duration"] if terminal_arrival else 0) and not saved["vehicles"]
                    and "RootVehicle" not in saved["players"]["owner"]["node"].value, "Original terminal state retained duplicate travel or refund custody")
        elif moving:
            require(current["status"] == "TRAVELLING" and current["physical"] == 1 and current["vehicle"] == report["vehicle"]
                    and current["refund"] == fare and current["completed"] == -1 and set(saved["vehicles"]) == {report["vehicle"]},
                    "Physical travel lacks its one original unused-fare/vehicle owner")
            registration = saved["vehicles"][report["vehicle"]]
            require(registration["owner"] == ("PUBLIC", str(uuid.UUID(int=report["country"] + 1)))
                    and registration["entity"] == report["body"] and registration["trip"] == ticket_id
                    and registration["status"] == "TRAVELLING" and registration["model"] == "huntersgates:city_taxi",
                    "Original public registration belongs to another actor, body or ticket")
            actual = body(saved["body"], report)
            root_vehicle = saved["players"]["owner"]["node"].child("RootVehicle", 10)
            require(root_vehicle.child("Attach").identity() == report["body"] and body(root_vehicle.child("Entity", 10), report) == actual,
                    "The actual normal player save does not contain the same boarded native automobile")
        else:
            require(current["status"] == "WAITING" and current["elapsed"] == 0 and current["physical"] == 0
                    and current["vehicle"] is None and current["refund"] == fare and current["completed"] == -1 and not saved["vehicles"],
                    "Calendar closing advanced or canceled an accepted unused ticket")
    terminal, replay = states[names[-2]], states[names[-1]]
    require(terminal["trips"] == replay["trips"] and terminal["players"]["owner"]["gold"] == replay["players"]["owner"]["gold"]
            and terminal["revenues"] == replay["revenues"], "Native factory reopen/replay changed a completed fare outcome")
    require(report["booked_at"] == booked["now"] and report["closed_at"] == closed["now"]
            and report["finished_at"] == replay["now"] and report["final_wallet"] == replay["players"]["owner"]["gold"]
            and report["final_ticket_status"] == replay["trips"][ticket_id]["status"], "Reported outcome differs from native files")
    return {"fare": fare, "route_distance": chosen["distance"], "native_ticks_after_booking": replay["now"] - booked["now"],
            "final_status": replay["trips"][ticket_id]["status"], "saved_calendar_closing": True, "original_gold_conserved": True}


def verify_case(directory: Path) -> dict:
    report_path = safe_file(directory, "result.json"); report = exact_json(bounded(report_path, 2 * 1024 * 1024))
    require(report.get("schema") == 1 and report.get("status") == "pass" and report.get("case") in PHASES,
            "No completed scoped native transport result")
    for key in ("owner", "other", "ticket"): identifier(report.get(key))
    require(report["owner"] != report["other"] and integer(report.get("country"), 0, 31) == 0
            and report.get("initial_wallet") == 1000 and 1 <= integer(report.get("forced_chunk_prerequisite")) <= 96,
            "Wrong original fixture identity, geography or disclosed capacity")
    require(list(report.get("native_phases", {})) == list(PHASES[report["case"]]), "Missing or reordered native file phases")
    states = {name: read_phase(directory, report, name) for name in PHASES[report["case"]]}
    geometry_file = safe_file(directory, "controlled-native-geometry.nbt")
    require(digest(geometry_file) == sha(report.get("geometry_sha256")), "Controlled native geometry observation changed")
    geometry = decode_nbt(bounded(geometry_file, 16 * 1024 * 1024))
    require(report["route"] in states["booked"]["routes"], "Original selected route is absent")
    points = road_proof(states["booked"]["routes"][report["route"]], geometry.child("roads", 10))
    result = validate_states(report, states)
    infrastructure = geometry.child("infrastructure", 10)
    require(infrastructure.child("schema").number(3) == 2 and infrastructure.child("seed").number(low=-(1 << 63)) == states["booked"]["clock"]["seed"],
            "Controlled geometry does not belong to the original world")
    facilities = {}
    for row in infrastructure.child("facilities").rows(2):
        identity = row.child("id").text(96)
        require(identity not in facilities, "Duplicate controlled native facility identity")
        facilities[identity] = row
    require(set(facilities) == {report["origin"], report["destination"]}, "Original route endpoints do not match controlled native facilities")
    exits = {}
    for identity, row in facilities.items():
        require(row.child("country").number(3) == report["country"], "The route departure used a foreign calendar")
        min_x, max_x, min_z, max_z = [row.child(key).number(3, -30_000_000, 30_000_000) for key in ("min_x", "max_x", "min_z", "max_z")]
        x, z = math.trunc((min_x + max_x) / 2), math.trunc((min_z + max_z) / 2)
        facing = row.child("facing").text(8); require(facing in {"NORTH", "SOUTH", "WEST", "EAST"}, "Invalid original entrance")
        if facing in {"NORTH", "SOUTH"}: z = min_z if facing == "NORTH" else max_z
        else: x = min_x if facing == "WEST" else max_x
        bounds = states["booked"]["country"]["bounds"]
        require(bounds["minX"] <= x <= bounds["maxX"] and bounds["minZ"] <= z <= bounds["maxZ"], "Controlled facility escapes the actual original country")
        exits[identity] = (x + .5, row.child("y").number(3, 0, 255) + 1., z + .5)
    require(points[0] == (int(exits[report["origin"]][0] - .5), int(exits[report["origin"]][2] - .5))
            and points[-1] == (int(exits[report["destination"]][0] - .5), int(exits[report["destination"]][2] - .5)),
            "Ordered original road corners do not join the two saved facility entrances")
    if report["case"] == "physical-journey":
        for key in ("vehicle", "body"): identifier(report.get(key))
        require(report["vehicle"] == named("fleet:" + report["ticket"] + ":0")
                and report["body"] == named("native:" + report["vehicle"]), "Original native fleet identity derivation changed")
        at_board = body(states["boarded-after-closing"]["body"], report)
        at_move = body(states["moving"]["body"], report); at_end = body(states["arrived"]["body"], report)
        require(math.dist(at_board, at_move) > 8 and math.dist(at_board, at_end) > 32
                and math.dist(states["arrived"]["players"]["owner"]["position"], exits[report["destination"]]) < 3,
                "Saved original body did not physically move to the actual destination/local dismount")
        observations = report.get("motion"); require(type(observations) is list and 2 <= len(observations) <= 640, "Missing bounded real motion observations")
        previous, previous_time, covered = at_board, states["boarded-after-closing"]["now"], 0.
        for sample in observations:
            require(type(sample) is dict and set(sample) == {"game_time", "body", "position", "speed", "ticket_status", "calendar_open", "passenger"}
                    and sample["body"] == report["body"] and sample["calendar_open"] is False, "Foreign/unclosed physical observation")
            now = integer(sample["game_time"], previous_time + 1, states["arrived"]["now"])
            coordinates = sample["position"]
            require(type(coordinates) is list and len(coordinates) == 3 and all(type(v) in (int, float) and math.isfinite(v) for v in coordinates)
                    and type(sample["speed"]) in (int, float) and math.isfinite(sample["speed"]), "Nonfinite physical observation")
            step = math.dist(previous, coordinates); require(step <= 4 * (now - previous_time), "Physical observations contain a travel teleport")
            require(sample["ticket_status"] in {"TRAVELLING", "ARRIVED"} and sample["passenger"] is (sample["ticket_status"] == "TRAVELLING"),
                    "Recorded native passenger and ticket status disagree")
            covered += step; previous, previous_time = coordinates, now
        require(previous_time == states["arrived"]["now"] and tuple(previous) == at_end and covered > 32
                and report["boarded_at"] == states["boarded-after-closing"]["now"]
                and 0 < report["maximum_native_step"] <= 4 and report["physical_distance_moved"] >= covered,
                "Incomplete original movement/arrival observations")
        result["normal_player_save_contains_native_vehicle"] = True
    else:
        require(report.get("motion") == [] and report.get("boarded_at") == 0 and report.get("physical_distance_moved") == 0,
                "Refund-only control fabricated physical travel")
    result.update(case=report["case"], result_sha256=digest(report_path), original_phase_files=sum(len(state["files"]) for state in states.values()),
                  phases=len(states), process_restart_claimed=False, fleet_timetable_retiming_claimed=False)
    return result


def verify_xml(path: Path) -> str:
    root = ET.fromstring(bounded(path, 16 * 1024 * 1024)); found = {}
    for test in root.iter("testcase"):
        name = test.attrib.get("name", "").lower().removeprefix("huntersgates:")
        if name not in NATIVE_CASES: continue
        require(name not in found and not list(test), "Duplicated, failed or skipped native calendar transport case")
        found[name] = True
    require(set(found) == NATIVE_CASES, "Actual city+transport native cases are absent from the original XML")
    return digest(path)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--native-xml", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    xml_hash = verify_xml(args.native_xml)
    cases = [verify_case(args.evidence / name) for name in PHASES]
    result = {"schema": 1, "status": "passed", "scope": "original public ticket admission, physical travel and exact unused fare refund",
              "required_runtime_profile": "pack-cities-transport-society-no-tacz", "native_xml_sha256": xml_hash,
              "source_binding": "The enclosing native runner must independently bind frozen source/classes and pinned providers.", "cases": cases}
    args.output.write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result))


if __name__ == "__main__":
    main()
