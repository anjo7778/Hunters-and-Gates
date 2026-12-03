"""Strict exact-source verification of generated park history and native evacuation.

This is a controlled native fire stimulus with normal scheduling. It is not
proof of naturally occurring ignition, firefighter extinguishing, or a
continuously rendered physical passenger route.
"""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import re

from verify_city_smoke import (
    _capture, _invalid_constant, _read_file, _unique_object,
    integer, mapping, require,
)
from verify_modern_smoke import identities
from verify_generated_history_repair import canonical_uuid, named

ROOT = Path(__file__).resolve().parents[1]
EVIDENCE = ROOT / "addon/build/modern-test-world/modern-evidence"
SERVICES = ("APARTMENT", "SCHOOL", "GOVERNMENT", "HOTEL", "HOSPITAL",
            "CLINIC", "FIRE_STATION", "PARK")
CHECKS = (
    "create the real modern world",
    "fresh world joined",
    "verify the automatic full-world activation",
    "native society initialized for generated memorial",
    "enable history through real memorial owner command",
    *(step + kind for kind in SERVICES for step in (
        "select generated memorial service ",
        "explore generated memorial service ",
        "wait for registered generated service ")),
    "require generated living civilians and staffed fire service",
    "verify actual generated park before incident",
    "position native observer at the original generated park corner",
    "original generated park observer synchronized",
    "observe empty original park memorial corner",
    "history_memorial_before screenshot captured",
    "place actual fire stimulus and schedule native fire tick",
    "observe native incident and archived fire root",
    "observe autonomous emergency ticket and living civilian safe arrival",
    "observe native incident closure and automatic installed memorial",
    "history_memorial_installed screenshot captured",
    "save native evacuation closure and original memorial",
    "generated memorial integrated server stopped",
    "generated memorial closed-world interval",
    "reopen same generated memorial world",
    "generated memorial world rejoined",
    "retain original memorial observer",
    "reselect original generated park and world identities",
    "explore saved park through normal chunk requests",
    "verify same memorial closure and evacuation after actual reopen",
    "history_memorial_reopened screenshot captured",
    "generated memorial final native shutdown completed",
)
FRAMES = ("creation", "history_memorial_before",
          "history_memorial_installed", "history_memorial_reopened")


def validate(result, source, seed):
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source),
            "Expected full source commit is required.")
    require(type(result.get("schema")) is int and result["schema"] == 1
            and result.get("fixture") == "generated_history_memorial"
            and result.get("status") == "passed" and result.get("error") is None
            and result.get("source_commit") == source
            and result.get("current_step") == "startup"
            and result.get("screen") == "net.minecraft.client.gui.screens.TitleScreen",
            "The exact-source generated memorial diagnostic did not finish normally.")
    checks = result.get("checks")
    require(type(checks) is list and len(checks) <= 1000
            and all(type(c) is str and len(c) <= 256 for c in checks),
            "Missing or unbounded checks.")
    require(all(checks.count(c) == 1 for c in CHECKS)
            and all(checks.index(a) < checks.index(b) for a, b in zip(CHECKS, CHECKS[1:])),
            "Required generation, evacuation, closure, installation and reopen order is missing.")
    integer(result.get("explicit_chunk_requests"), 1, 2048, "Explicit exploration")
    world = mapping(result.get("world"), "World")
    require(type(world.get("seed")) is int and world["seed"] == seed, "Incorrect world seed.")
    frozen = identities(world.get("identities"), "Generated world plans")
    service = mapping(result.get("services"), "Native memorial")
    reload = mapping(result.get("reload"), "Native reopen")
    park = service.get("park")
    require(type(park) is str and 0 < len(park) <= 256, "Missing generated park identity.")
    park_id = canonical_uuid(service.get("park_identity"), "Generated park UUID")
    require(park_id == named("huntersgates:" + park), "Park UUID does not match its native facility.")
    facilities = mapping(result.get("facilities"), "Generated facilities")
    facility = mapping(facilities.get(park), "Generated park")
    require(facility.get("kind") == "PARK" and facility.get("complete") is True,
            "Memorial must belong to a completed generated park.")
    bounds = facility.get("bounds")
    fire = service.get("fire_position")
    monument = service.get("memorial_position")
    require(type(bounds) is list and len(bounds) == 6 and all(type(v) is int for v in bounds)
            and all(type(p) is list and len(p) == 3 and all(type(v) is int for v in p)
                    and all(bounds[i] <= p[i] <= bounds[i+3] for i in range(3))
                    for p in (fire, monument))
            and monument[0] == bounds[0]+7 and monument[2] == bounds[2]+7
            and fire[0] == bounds[0]+16 and fire[2] == bounds[2]+16
            and fire[1] == monument[1] and monument[1]+1 <= bounds[4],
            "Fire or memorial does not occupy the original designated park geometry.")
    geometry = mapping(service.get("geometry_preflight"), "Loaded original park geometry")
    require(geometry.get("base_loaded") is True and geometry.get("fire_loaded") is True
            and geometry.get("base_position") == monument and geometry.get("fire_position") == fire
            and all(geometry.get(key) == "Block{minecraft:air}" for key in ("base_state", "sign_state", "fire_state"))
            and type(geometry.get("ground_state")) is str and geometry["ground_state"].startswith("Block{minecraft:grass_block}")
            and geometry.get("ground_state") == geometry.get("template_ground")
            and geometry.get("fire_ground") == "Block{minecraft:smooth_stone}",
            "Original park cells must be loaded, empty and match their authored ground before ignition.")
    require(all(service.get(k) is True for k in (
        "actual_fire_placed", "native_incident_closed", "fire_absent", "waxed_both_faces")),
        "Native fire, closure or actual plaque readback is missing.")
    stimulus = integer(service.get("stimulus_cycle"), 0, 2**63-1, "Fire stimulus cycle")
    root_cycle = integer(service.get("root_cycle"), 0, 2**63-1, "Root cycle")
    closure_cycle = integer(service.get("closure_cycle"), 0, 2**63-1, "Closure cycle")
    memorial_cycle = integer(service.get("memorial_cycle"), 0, 2**63-1, "Memorial cycle")
    require(stimulus <= root_cycle <= closure_cycle <= memorial_cycle,
            "Historical memorial was credited before the observed native incident.")
    country = integer(service.get("country"), 0, 31, "Native country")
    city = integer(service.get("city"), 0, 255, "Native city")
    require(re.fullmatch(rf"f/{country}/{city}/park/[0-9]+", park) is not None,
            "Memorial country and city must match the original park identity.")
    player = canonical_uuid(service.get("player"), "Original observer")
    stimulus_tick = integer(service.get("stimulus_game_tick"), 0, 2**63-1, "Fire stimulus game tick")
    history_seed = service.get("history_seed")
    require(type(history_seed) is str and re.fullmatch(r"-?(0|[1-9][0-9]{0,18})", history_seed)
            and -(2**63) <= int(history_seed) < 2**63, "Invalid native history seed.")
    require(service.get("region") == named(f"huntersgates:history:country:v1:{history_seed}:{country}"),
            "The public memorial must retain the native incident country.")
    incident = canonical_uuid(service.get("incident"), "Native fire incident")
    root_id = named(f"huntersgates:history:city:v1:{incident}:CITY_FIRE_REPORTED")
    closure_id = named(f"huntersgates:history:city:v1:{incident}:CITY_CLOSED_OBSERVED")
    memorial_id = named(f"huntersgates:history:city:v1:{park_id}:CITY_MEMORIAL_INSTALLED")
    require(service.get("root_id") == root_id and service.get("closure_id") == closure_id
            and service.get("memorial_id") == memorial_id
            and service.get("closure_cause") == root_id and service.get("memorial_cause") == closure_id,
            "The archive does not bind the exact incident, closure and generated park.")
    require(service.get("inscription") == ["City remembrance", "City fire", "Response closed",
                                          f"Cycle {closure_cycle}"],
            "Plaque text does not match the actual archived closure cycle.")
    evacuation = mapping(service.get("evacuation"), "Native emergency arrival")
    trip = canonical_uuid(evacuation.get("trip"), "Native emergency ticket")
    canonical_uuid(evacuation.get("civilian"), "Native civilian identity")
    origin, destination = evacuation.get("origin"), evacuation.get("destination")
    require(all(type(x) is str and 0 < len(x) <= 256 for x in (
        origin, destination, evacuation.get("hospital"), evacuation.get("shelter")))
        and origin != destination and destination in (evacuation["hospital"], evacuation["shelter"]),
        "Original civilian did not reach the incident's actual safe destination.")
    integer(evacuation.get("health"), 1, 20, "Living civilian health")
    integer(evacuation.get("affected_count"), 1, 64, "Incident population")
    require(type(evacuation.get("paid")) is int and evacuation["paid"] == 0,
            "Emergency ticket must not charge the civilian.")
    booked = integer(evacuation.get("created_cycle"), 0, 2**63-1, "Native ticket creation")
    arrived = integer(evacuation.get("completed_cycle"), 0, 2**63-1, "Native ticket arrival")
    observed_tick = integer(evacuation.get("observed_game_tick"), 0, 2**63-1, "Native arrival observation tick")
    require(stimulus_tick <= observed_tick and stimulus_tick // 20 <= booked <= arrived <= observed_tick // 20,
            "Native emergency journey does not belong to the observed incident interval.")
    require(evacuation.get("actor_kind") == "CIVILIAN" and evacuation.get("purpose") == "EMERGENCY"
            and evacuation.get("status") == "ARRIVED", "Native evacuation requires an arrived emergency civilian ticket.")
    routes = evacuation.get("routes")
    require(type(routes) is list and 0 < len(routes) <= 16
            and all(type(r) is str and 0 < len(r) <= 256 for r in routes),
            "Emergency ticket lacks its actual native route identities.")
    require(identities(reload.get("identities"), "Reopened world plans") == frozen
            and reload.get("incident") == incident and reload.get("trip") == trip
            and reload.get("root_id") == root_id and reload.get("closure_id") == closure_id
            and reload.get("memorial_id") == memorial_id and reload.get("waxed_both_faces") is True,
            "Actual reopen did not retain native world, incident, ticket and monument identities.")
    require(canonical_uuid(reload.get("player"), "Reopened observer") == player,
            "Reopen changed the original observer identity.")
    persisted = mapping(reload.get("evacuation"), "Reopened native emergency ticket")
    ticket_fields = {"trip", "civilian", "actor_kind", "purpose", "status", "origin", "destination",
                     "routes", "paid", "created_cycle", "completed_cycle"}
    require(set(persisted) == ticket_fields
            and all(type(persisted[key]) is type(evacuation[key]) and persisted[key] == evacuation[key]
                    for key in ticket_fields), "Reopened native emergency ticket changed its owner, route, fare or clock.")
    return {"source_commit": source, "seed": seed, "incident": incident, "trip": trip,
            "memorial": memorial_id, "same_world_reopen": True, "checks": len(checks)}


def verify(evidence, source, seed):
    evidence = Path(evidence)
    result = mapping(json.loads(_read_file(evidence / "result.json", 64, 2_000_000),
                                object_pairs_hook=_unique_object,
                                parse_constant=_invalid_constant), "Native memorial report")
    facts = validate(result, source, seed)
    screenshots = mapping(result.get("screenshots"), "Original framebuffer captures")
    require(set(screenshots) == set(FRAMES), "Expected four exact original screenshots.")
    captures = [_capture(evidence, screenshots[name], name) for name in FRAMES]
    require(all(c["width"] >= 960 and c["height"] >= 540 for c in captures),
            "Native framebuffer resolution is insufficient.")
    require(all(c.get("view") == "native gameplay" for c in captures[1:]),
            "Memorial images must be real gameplay frames.")
    require(captures[1]["sha256"] != captures[2]["sha256"],
            "Installed memorial cannot reuse its before framebuffer.")
    facts["screenshots"] = len(captures)
    return facts


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=EVIDENCE)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    parser.add_argument("--expected-seed", type=int, default=24)
    args = parser.parse_args()
    print(json.dumps(verify(args.evidence, args.expected_source, args.expected_seed), indent=2))
