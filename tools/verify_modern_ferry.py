"""Validate separate naturally generated coastal-ferry operation and actual reopen evidence."""
from __future__ import annotations

import argparse
from datetime import datetime
import json
import os
from pathlib import Path
import re

import verify_modern_smoke as foundation
import verify_native_timetable
import verify_native_clock_pause
from verify_modern_journeys import fare, number, samples, uuid
from verify_city_smoke import _capture, _invalid_constant, _read_file, _unique_object, finite_vector, integer, mapping, require

CHECKS = (
    "create the real modern world", "fresh world joined", "verify the automatic full-world activation",
    "require naturally admitted connected ferry ports", "automatic native ferry registration and depot paths ready",
    "verify completed coastal_ferry itinerary", "verify completed return_ferry itinerary",
    "checkpoint the original ferry wallet and native fleet", "integrated ferry server shut down normally",
    "closed ferry world interval", "reopen the same saved ferry world", "saved ferry world rejoined",
    "saved ferry operations restored without fleet regeneration",
    "verify frozen ferry plans wallet and fleet after actual reload",
    "verify native passenger tickets after the real world reopen", "final native ferry shutdown completed",
)


def endpoint(value, countries, regionals):
    match = re.fullmatch(r"f/(\d{1,2})/(\d)/(port|island_estate)/0", value if type(value) is str else "")
    require(match is not None, "Ferry endpoints must be automatically planned harbors or surveyed island docks.")
    country, city = int(match[1]), int(match[2])
    require(country < countries and city <= regionals, "Ferry endpoint is outside the declared country plan.")
    return country


def validate(result, source, seed, countries=2, size=1024, regionals=1, *, require_clock_pause=False):
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source), "Exact source commit required.")
    require(result.get("schema") == 1 and result.get("fixture") == "coastal_ferry"
            and result.get("source_commit") == source and result.get("status") == "passed"
            and result.get("error") is None, "The exact coastal-ferry run did not pass.")
    require(result.get("current_step") == "startup" and result.get("screen") == "net.minecraft.client.gui.screens.TitleScreen",
            "The ferry world did not complete its normal shutdown.")
    require(datetime.fromisoformat(result.get("recorded_at", "").replace("Z", "+00:00")).tzinfo is not None,
            "Ferry evidence needs a timestamp with timezone.")
    checks = result.get("checks")
    require(type(checks) is list and len(checks) <= 1000 and all(type(c) is str for c in checks), "Invalid ferry checks.")
    require(all(checks.count(c) == 1 for c in CHECKS)
            and all(checks.index(a) < checks.index(b) for a, b in zip(CHECKS, CHECKS[1:])),
            "Required actual ferry operation/reopen checks are missing, duplicated or out of order.")
    world = mapping(result.get("world"), "Ferry world")
    require(all(type(world.get(k)) is int and world[k] == v for k, v in
                {"seed": seed, "countries": countries, "country_size": size, "regional_sites_per_country": regionals}.items()),
            "The ferry evidence uses a different normal-terrain world.")
    integer(world.get("coastal_sites"), 1, 288, "Naturally admitted coastal sites")
    frozen = foundation.identities(world.get("identities"), "Frozen ferry geography")
    services = mapping(result.get("services"), "Ferry service checkpoint")
    fleet = foundation.fleet(services.get("native_fleet_saved"), "Saved native ferry fleet")
    reload = mapping(result.get("reload"), "Ferry reopen")
    require(foundation.identities(reload.get("identities"), "Reopened ferry geography") == frozen
            and foundation.fleet(reload.get("native_fleet"), "Reopened ferry fleet") == fleet
            and reload.get("wallet") == services.get("gold_saved")
            and reload.get("city_terrain_resampled") is False, "Reopen changed ferry identity, money or frozen terrain.")
    ticks = integer(reload.get("game_tick_delta"), 0, 72_000, "Reopen game ticks")
    millis = integer(reload.get("native_millis_delta"), 0, 3_600_000, "Reopen native time")
    require(abs(millis - ticks * 50) <= 500, "Native ferry time advanced while the game was closed.")
    journeys = mapping(result.get("journeys"), "Ferry journey receipts")
    require(set(journeys) == {"coastal_ferry_journey", "return_ferry_journey", "native_passenger_reload"},
            "The ferry gate requires exactly the two actual native journeys and their reload.")
    tickets, images, receipts = set(), {"creation": "CountryScreen"}, []
    for name in ("coastal_ferry", "return_ferry"):
        receipt = mapping(journeys.get(name + "_journey"), name); receipts.append(receipt)
        ticket = uuid(receipt.get("ticket"), "Ferry ticket")
        require(ticket not in tickets, "Outbound and return trips cannot reuse a paid ticket."); tickets.add(ticket)
        fare(receipt, "paid")
        origin = endpoint(receipt.get("origin"), countries, regionals)
        destination = endpoint(receipt.get("destination"), countries, regionals)
        require(receipt["origin"] != receipt["destination"], "A ferry needs distinct physical endpoints.")
        require(receipt.get("route_preload_requests") == 0 and receipt.get("chartered_native_aircraft") == "0",
                "The coastal ferry was substituted or its corridor explicitly preloaded.")
        integer(receipt.get("endpoint_chunk_requests"), 1, 1024, "Ferry endpoint exploration")
        start = integer(receipt.get("start_tick"), 0, 2**63 - 1, "Ferry departure")
        finish = integer(receipt.get("arrival_tick"), start + 1, start + 72_000, "Ferry arrival")
        legs = receipt.get("legs")
        require(type(legs) is list and len(legs) == 1, "Each ferry direction requires one actual native leg.")
        leg = mapping(legs[0], "Actual native ferry leg")
        require(leg.get("mode") == "FERRY" and leg.get("origin") == receipt["origin"]
                and leg.get("destination") == receipt["destination"], "Ferry itinerary differs from its paid ticket.")
        native = leg.get("native_vehicle")
        require(native in fleet and leg.get("native_model") == "oak_boat_medium_two_level", "The selected actual native ferry model/fleet was not observed.")
        boarding = integer(leg.get("start_tick"), start, finish, "Native ferry boarding")
        verify_native_timetable.validate(leg.get("native_wait"), leg, start, fleet)
        integer(leg.get("arrival_tick"), boarding + 1, finish, "Native ferry alighting")
        if name == "return_ferry" and require_clock_pause:
            require("native_clock_pause_probe" in leg,
                    "The required native clock pause was not observed on the actual return ferry.")
        if "native_clock_pause_probe" in leg:
            require(name == "return_ferry", "The native clock pause belongs to the return ferry.")
            verify_native_clock_pause.validate(leg["native_clock_pause_probe"], leg, ticket)
        number(leg.get("travelled_metres"), 8, 32768, "Observed ferry movement")
        door = mapping(leg.get("door"), "Native open ferry door")
        require(door.get("native_platform_validation") is True and door.get("native_model") == leg["native_model"],
                "Boarding must enter the real open native door on its generated platform.")
        integer(door.get("car"), 0, 128, "Native ferry car index")
        bounds = finite_vector(door.get("native_door_box"), 6, "Native ferry door bounds")
        require(all(bounds[i] <= bounds[i + 3] for i in range(3)), "Inverted native ferry doorway.")
        finite_vector(door.get("world_target"), 3, "World ferry doorway")
        values = leg.get("samples"); samples(values, native, "native_vehicle", 4, name)
        require(values[-1].get("arrived") is True, "Ferry samples never reached native destination alighting.")
        observed = leg.get("countries")
        require(type(observed) is list and len(observed) == len(set(observed)) and origin in observed and destination in observed
                and all(type(c) is int and 0 <= c < countries for c in observed), "Ferry never reached its endpoint countries.")
        images[name + "_ticket"] = "CityTerminalScreen"
        for suffix in ("boarded", "moving", "arrival"): images[name + "_leg1_" + suffix] = "native gameplay"
    a, b = receipts
    require(a["origin"] == b["destination"] and a["destination"] == b["origin"] and b["gold_before"] == a["gold_after"],
            "The real return ferry or its conserved native wallet is missing.")
    outbound_wait, return_wait = a["legs"][0]["native_wait"], b["legs"][0]["native_wait"]
    require(outbound_wait["origin_platform"] == return_wait["destination_platform"]
            and outbound_wait["destination_platform"] == return_wait["origin_platform"],
            "The paid return ferry does not reverse the original actual native boarding platforms.")
    saved = mapping(journeys.get("native_passenger_reload"), "Reopened ferry tickets")
    require(saved.get("arrived_count") == 2 and saved.get("duplicate_ticket_count") == 0 and saved.get("route_preload_requests") == 0
            and type(saved.get("tickets")) is list and len(saved["tickets"]) == 2 and set(saved["tickets"]) == tickets,
            "The two original arrived ferry tickets were not preserved by native reopen.")
    require(reload["wallet"] == b["gold_after"], "Reopen does not preserve the final ferry wallet.")
    return {"ferry_journeys": 2, "source": source, "seed": seed, "expected_images": images}


def verify(directory, source, seed, countries=2, size=1024, regionals=1, *, require_clock_pause=False):
    directory = Path(directory)
    result = json.loads(_read_file(directory / "result.json", 64, 2_000_000), object_pairs_hook=_unique_object, parse_constant=_invalid_constant)
    facts = validate(result, source, seed, countries, size, regionals, require_clock_pause=require_clock_pause)
    captures = mapping(result.get("screenshots"), "Actual ferry client captures")
    for name, view in facts.pop("expected_images").items():
        capture = _capture(directory, captures.get(name), name)
        require(capture.get("view") == view and capture["width"] >= 960 and capture["height"] >= 540,
                "Required real ferry rendering is missing: " + name)
        require(result["checks"].count(name + " screenshot captured") == 1, "Missing ferry screenshot step: " + name)
    return facts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    parser.add_argument("--expected-seed", type=int, required=True)
    parser.add_argument("--countries", type=int, default=2)
    parser.add_argument("--country-size", type=int, default=1024)
    parser.add_argument("--regionals", type=int, default=1)
    parser.add_argument("--require-clock-pause", action="store_true",
                        help="Require the actual 24-second server pause with ongoing native rendering on the return ferry.")
    args = parser.parse_args()
    print(json.dumps(verify(args.evidence, args.expected_source, args.expected_seed, args.countries, args.country_size,
                           args.regionals, require_clock_pause=args.require_clock_pause), sort_keys=True))


if __name__ == "__main__":
    main()
