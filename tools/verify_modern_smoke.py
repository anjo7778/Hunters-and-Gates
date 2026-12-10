"""Verify current rendered modern-world construction, civic services and reload evidence.

This is the fresh-world facilities gate. It does not replace the independent
native vehicle, generated passenger journey, generation-order or cost gates.
Images are decoded and bound to their real framebuffer hashes; a green field
or an existing PNG alone cannot satisfy this verifier.
"""
from __future__ import annotations

import argparse
from datetime import datetime
import json
import math
import os
from pathlib import Path
import re

from verify_city_smoke import (
    _capture, _invalid_constant, _read_file, _unique_object,
    digest, finite_vector, integer, mapping, require,
)
from verify_client_smoke import collect
from verify_modern_costs import validate as validate_runtime_cost

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/modern-test-world"
EVIDENCE = CLIENT / "modern-evidence"
KINDS = ("RAIL_STATION", "BUS_TERMINAL", "AIRPORT", "PENTHOUSE",
         "TRAINING_CENTER", "HOSPITAL", "SUPERMARKET", "PARKING")
IMAGES = ("creation", *(kind.lower() for kind in KINDS), "property_offer",
          "property_owned", "shop_purchase", "hospital_treatment",
          "training_systems", "reopened_property")
IDENTITIES = {"cities", "roads", "facilities", "construction", "rail"}
BLUEPRINTS = {asset["kind"]: asset for asset in json.loads(
    (ROOT / "asset-library/modern-infrastructure.json").read_text(encoding="utf-8"))["facilities"]}
CHECKS = (
    "create the real modern world", "fresh world joined",
    "verify the automatic full-world activation",
    "buy the generated furnished penthouse",
    "verify deed and exact shared-wallet debit", "verify real goods and debit",
    "verify physical healing and payment", "native session is active",
    "stop training through its production cleanup",
    "require complete generated native rail connections", "automatic native rail registration and depot paths ready",
    "record actual native rail operations",
    "checkpoint the original wallet deed and native fleet",
    "integrated server shut down normally", "closed-world interval",
    "reopen the same saved world", "saved modern world rejoined",
    "saved native operations restored without fleet regeneration",
    "verify frozen identities, wallet and deed after actual reload",
    "compare actual property blocks after reopen", "final native shutdown completed",
)


def fleet(value, context):
    require(type(value) is list and 0 < len(value) <= 4096, context + " is missing or unbounded.")
    require(all(type(item) is str and re.fullmatch(r"-?[0-9]{1,20}", item)
                and -(2 ** 63) <= int(item) < 2 ** 63 and int(item) != 0
                for item in value), context + " contains an invalid native vehicle ID.")
    require(len(set(value)) == len(value), context + " contains a duplicate native vehicle.")
    return set(value)


def identities(value, context):
    value = mapping(value, context)
    require(set(value) == IDENTITIES, context + " must bind all five physical plans.")
    return {key: digest(item, context + "." + key) for key, item in value.items()}


def validate_scene(capture, scan):
    """Require native scene readiness from the same unmodified framebuffer frame."""
    scene = mapping(capture.get("scene_readiness"), "Native gallery scene readiness")
    require(scene.get("ready") is True and scene.get("facility") == capture.get("facility")
            and scene.get("scan_sha256") == scan.get("sha256"),
            "Gallery scene is not ready or belongs to another actual facility scan.")
    frame = integer(capture.get("world_frame"), 1, 1_000_000_000, "Gallery framebuffer frame")
    require(type(scene.get("world_frame")) is int and scene["world_frame"] == frame,
            "Gallery readiness does not belong to its actual framebuffer frame.")
    require(scene.get("camera_type") == "FIRST_PERSON"
            and type(scene.get("render_distance")) is int and scene["render_distance"] == 5,
            "Gallery camera or native view distance changed from the fixture.")
    integer(scene.get("observer_raise_requests"), 0, 3, "Bounded gallery observer adjustments")
    camera = finite_vector(scene.get("camera_position"), 3, "Actual gallery camera")
    look = finite_vector(scene.get("camera_look"), 3, "Actual gallery camera direction")
    require(abs(sum(v * v for v in look) - 1) < .0001, "Gallery camera direction is not a native unit vector.")
    target = mapping(scene.get("target"), "Actual gallery target")
    require(target == mapping(scan.get("scene_target"), "Scanned architectural target"),
            "Gallery target differs from the original complete facility scan.")
    position = finite_vector(target.get("position"), 3, "Scanned architectural block")
    bounds = scan["bounds"]
    require(all(type(v) is int for v in position)
            and all(bounds[i] <= position[i] <= bounds[i + 3] for i in range(3))
            and bounds[0] + 2 <= position[0] <= bounds[3] - 2
            and bounds[2] + 2 <= position[2] <= bounds[5] - 2
            and position[1] >= scan["entrance"][1] - (1 if scan["kind"] == "PARKING" else 0),
            "Gallery target is not an above-ground architectural block in its scanned facility.")
    block, state = target.get("block"), target.get("state")
    require(type(block) is str and scan["palette"].get(block, 0) > 0
            and type(state) is str and 1 <= len(state) <= 512 and state.startswith("Block{" + block + "}"),
            "Gallery target lacks its actual scanned native block state.")
    aim = finite_vector(target.get("aim"), 3, "Actual native target shape centre")
    require(all(position[i] <= aim[i] <= position[i] + 1 for i in range(3)),
            "Gallery aim is outside its actual target block.")
    delta = [aim[i] - camera[i] for i in range(3)]
    length = math.sqrt(sum(v * v for v in delta))
    require(1 <= length <= 256, "Gallery target is outside the bounded native sightline.")
    dot = sum(look[i] * delta[i] for i in range(3)) / length
    require(type(scene.get("aim_dot")) in (int, float) and math.isfinite(scene["aim_dot"])
            and abs(scene["aim_dot"] - dot) < .00001 and .98 < dot <= 1.00001,
            "Gallery camera does not actually face its architectural target.")
    require(all(scene.get(key) is True for key in ("target_matches", "target_compiled", "target_in_frustum")),
            "Gallery architectural target is absent, uncompiled or outside the native frustum.")
    sightline = mapping(scene.get("line_of_sight"), "Native gallery sightline")
    require(sightline.get("type") == "BLOCK" and sightline.get("position") == position,
            "Actual native geometry occludes the gallery architectural target.")

    camera_x, camera_z = math.floor(camera[0] / 16), math.floor(camera[2] / 16)
    target_x, target_z = position[0] // 16, position[2] // 16
    expected_columns = {(x, z) for z in range(min(camera_z, target_z), max(camera_z, target_z) + 1)
                        for x in range(min(camera_x, target_x), max(camera_x, target_x) + 1)}
    columns = scene.get("ray_chunks")
    require(type(columns) is list and 1 <= len(columns) <= 64 and len(columns) == len(expected_columns),
            "Gallery sightline FULL chunk observations are missing or unbounded.")
    seen = set()
    for column in columns:
        column = mapping(column, "Gallery sightline chunk")
        chunk = finite_vector(column.get("chunk"), 2, "Gallery chunk coordinates")
        require(all(type(v) is int for v in chunk) and tuple(chunk) in expected_columns
                and tuple(chunk) not in seen and column.get("full") is True,
                "Gallery sightline has an unloaded, duplicated or unrelated client FULL chunk.")
        seen.add(tuple(chunk))

    expected_sections = {(x, y, z) for y in range(bounds[1] // 16, bounds[4] // 16 + 1)
                         for z in range(bounds[2] // 16, bounds[5] // 16 + 1)
                         for x in range(bounds[0] // 16, bounds[3] // 16 + 1)}
    sections = scene.get("sections")
    require(type(sections) is list and 1 <= len(sections) <= 512 and len(sections) == len(expected_sections),
            "Gallery does not account for every bounded facility section.")
    seen = set()
    target_section = tuple(v // 16 for v in position)
    for section in sections:
        section = mapping(section, "Native gallery section")
        coordinate = finite_vector(section.get("section"), 3, "Gallery section coordinates")
        require(all(type(v) is int for v in coordinate) and tuple(coordinate) in expected_sections
                and tuple(coordinate) not in seen, "Gallery section inventory is incomplete or duplicated.")
        seen.add(tuple(coordinate))
        require(all(type(section.get(key)) is bool for key in
                    ("in_view_distance", "in_frustum", "full", "empty", "compiled")),
                "Gallery section observations require actual native boolean operands.")
        # Exact ChunkTrackingView.isInViewDistance predicate in the pinned native runtime.
        in_range = (max(abs(coordinate[0] - camera_x) - 1, 0) ** 2
                    + max(abs(coordinate[2] - camera_z) - 1, 0) ** 2 < 5 ** 2)
        require(section["in_view_distance"] == in_range,
                "Gallery section was excluded from its actual native view distance.")
        require(not (section["empty"] or section["compiled"]) or section["full"],
                "Gallery section data was read without actual client FULL residency.")
        if in_range and section["in_frustum"]:
            require(section["full"] and (section["empty"] or section["compiled"]),
                    "A visible native gallery section is unloaded or uncompiled.")
        if tuple(coordinate) == target_section:
            require(in_range and section["in_frustum"] and section["full"]
                    and not section["empty"] and section["compiled"],
                    "The architectural target has no visible compiled native section.")


def validate(result, expected_source, expected_seed, expected_country_size=1024):
    require(type(expected_source) is str and re.fullmatch(r"[0-9a-f]{40}", expected_source),
            "A full expected source commit is required.")
    require(result.get("schema") == 1 and type(result.get("schema")) is int
            and result.get("status") == "passed" and result.get("error") is None,
            "The modern-world run did not finish successfully.")
    require(result.get("source_commit") == expected_source, "Modern-world evidence belongs to another source.")
    require(result.get("current_step") == "startup" and result.get("screen") == "net.minecraft.client.gui.screens.TitleScreen",
            "The run did not reach normal final shutdown.")
    recorded = datetime.fromisoformat(result.get("recorded_at", "").replace("Z", "+00:00"))
    require(recorded.tzinfo is not None, "The evidence timestamp must include its timezone.")
    checks = result.get("checks")
    # The complete paid/public/private/reopen fixture contains 1,376 finite
    # action receipts. Keep a separate bounded envelope for that declared
    # 75-minute fixture; ordinary metadata and coastal checks keep their limits.
    complete = result.get("fixture") == "modern_complete"
    if complete:
        require(type(result.get("fixture_total_limit_millis")) is int
                and result["fixture_total_limit_millis"] == 4_500_000,
                "Complete modern evidence needs the approved 75-minute fixture budget.")
    check_limit = 1536 if complete else 1000
    require(type(checks) is list and len(checks) <= check_limit
            and all(type(check) is str and len(check) <= 256 for check in checks), "Completed checks must be bounded.")
    required = (*CHECKS, *("verify actual completed " + kind for kind in KINDS),
                *(name + " screenshot captured" for name in IMAGES))
    require(all(checks.count(check) == 1 for check in required), "Required real construction, civic or reload checks are missing or duplicated.")
    require(all(checks.index(a) < checks.index(b) for a, b in zip(CHECKS, CHECKS[1:])),
            "The native creation, purchase and save/reopen evidence is out of order.")
    integer(result.get("explicit_chunk_requests"), 1, 2048, "Explicit fixture exploration")
    world = mapping(result.get("world"), "World")
    require(type(world.get("seed")) is int and world["seed"] == expected_seed,
            "Rendered modern-world seed differs from the selected fixture.")
    require(all(type(world.get(key)) is int and world[key] == value
                for key, value in {"countries": 2, "country_size": expected_country_size, "regional_sites_per_country": 1}.items()),
            "Unexpected fixture country configuration.")
    showcase = integer(world.get("showcase_country"), 0, 1, "Representative capital country")
    admitted = world.get("admitted_sites")
    require(type(admitted) is list and 2 <= len(admitted) <= 4, "Actual admitted sites are missing.")
    sites = set()
    for site in admitted:
        site = mapping(site, "Admitted site")
        country = integer(site.get("country"), 0, 1, "Admitted country")
        city = integer(site.get("city"), 0, 1, "Admitted city")
        require(type(site.get("capital")) is bool and site["capital"] == (city == 0), "Capital identity is inconsistent.")
        require((country, city) not in sites, "Duplicate admitted site.")
        sites.add((country, city))
    require({country for country, _ in sites} == {0, 1} and (showcase, 0) in sites
            and any(city > 0 for _, city in sites), "The fixture needs a natural capital, regional city and cross-border endpoints.")
    frozen = identities(world.get("identities"), "World identities")
    integer(world.get("facilities"), 50, 13824, "Planned facilities")
    integer(world.get("coastal_sites"), 0, 4, "Accepted coastal sites")
    integer(world.get("road_vertices"), 1, 131072, "Physical road vertices")
    integer(world.get("native_rail_segments"), 1, 131072, "Native rail segments")
    require(world.get("rail_omissions") == [], "Generated native rail connections are incomplete.")
    exclusions = world.get("coastal_exclusions")
    require(type(exclusions) is list and len(exclusions) <= 6, "Coastal admission exclusions must be bounded.")
    excluded_sites = set()
    for exclusion in exclusions:
        exclusion = mapping(exclusion, "Coastal exclusion")
        country = integer(exclusion.get("country"), 0, 1, "Excluded country")
        city = integer(exclusion.get("city"), 0, 1, "Excluded city")
        kind = exclusion.get("kind")
        require((kind == "PORT" and exclusion.get("reason") in {"no_coastal_water", "no_safe_access"})
                or (kind == "ISLAND_ESTATE" and exclusion.get("reason") == "no_coastal_water"),
                "Required facilities cannot be waived as coastal exclusions.")
        require((country, city, kind) not in excluded_sites, "Duplicate coastal admission exclusion.")
        excluded_sites.add((country, city, kind))

    facilities = mapping(result.get("facilities"), "Actual facility scans")
    require(len(facilities) == len(KINDS), "Every representative generated facility requires an actual scan.")
    found = set()
    for identity, scan in facilities.items():
        require(re.fullmatch(rf"f/{showcase}/0/[a-z_]{{1,32}}/[0-9]{{1,2}}", identity) is not None,
                "Facility scans must come from the actual generated capital.")
        scan = mapping(scan, identity)
        kind = scan.get("kind")
        require(kind in KINDS and kind not in found, "Missing or duplicate generated facility kind.")
        found.add(kind)
        require(scan.get("complete") is True and scan.get("entrance_clear") is True,
                "A facility or its real entrance is incomplete.")
        bounds = finite_vector(scan.get("bounds"), 6, "Facility bounds")
        require(all(type(v) is int for v in bounds) and all(bounds[i] <= bounds[i + 3] for i in range(3)),
                "Facility bounds must be ordered integer coordinates.")
        volume = (bounds[3] - bounds[0] + 1) * (bounds[4] - bounds[1] + 1) * (bounds[5] - bounds[2] + 1)
        require(integer(scan.get("block_count"), 1, 4_000_000, "Facility block count") == volume,
                "The actual scan does not cover its complete reserved volume.")
        digest(scan.get("sha256"), "Actual facility block hash")
        entrance = finite_vector(scan.get("entrance"), 3, "Physical entrance")
        require(all(type(v) is int for v in entrance) and all(bounds[i] <= entrance[i] <= bounds[i + 3] for i in range(3)), "Entrance is outside its facility.")
        blueprint = BLUEPRINTS[kind]
        width, depth = blueprint["footprint_blocks"]
        require([bounds[3] - bounds[0] + 1, bounds[5] - bounds[2] + 1] == [width, depth]
                and [bounds[1] - entrance[1] + 1, bounds[4] - entrance[1] + 1] == blueprint["reserved_y_relative_to_ground"],
                "Actual scan bounds do not cover the complete registered building blueprint.")
        expected_chunks = (bounds[3] // 16 - bounds[0] // 16 + 1) * (bounds[5] // 16 - bounds[2] // 16 + 1)
        require(integer(scan.get("chunks"), 1, 256, "Facility chunks") == expected_chunks, "Facility chunk accounting is incomplete.")
        palette = mapping(scan.get("palette"), "Actual native block palette")
        require(4 <= len(palette) <= 512 and palette.get("minecraft:lectern", 0) > 0,
                "The generated asset lacks its actual terminal or native palette.")
        for block, count in palette.items():
            require(re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", block) is not None, "Invalid native block ID.")
            integer(count, 1, volume, "Native block count")
        require(width * depth <= sum(palette.values()) <= volume, "Palette counts do not cover a real physical facility.")
        if kind == "PENTHOUSE":
            require({"minecraft:light_blue_bed", "minecraft:barrel", "minecraft:furnace"} <= set(palette),
                    "The purchased residence lacks real furnishings.")
        if kind == "TRAINING_CENTER":
            require({"minecraft:reinforced_deepslate", "minecraft:lodestone"} <= set(palette),
                    "Training has no actual containment or installed equipment.")

    services = mapping(result.get("services"), "Actual civic and native services")
    require(services.get("purchased_property") in facilities
            and facilities[services["purchased_property"]]["kind"] == "PENTHOUSE", "Purchase is not bound to the generated residence.")
    integer(services.get("price"), 1, 1_000_000, "Property price")
    require(integer(services.get("gold_after_purchase"), 0, 1_000_000, "Purchase balance")
            == 1_000_000 - services["price"], "Property purchase does not reconcile to the actual initial wallet.")
    saved_gold = integer(services.get("gold_saved"), 0, services["gold_after_purchase"] - 40, "Saved wallet")
    for key in ("native_stations", "native_platforms", "native_routes", "native_depots", "native_sidings"):
        integer(services.get(key), 1, 131072, key)
    saved_fleet = fleet(services.get("native_fleet_saved"), "Original native fleet")
    integer(services.get("game_time_saved"), 0, 2 ** 63 - 1, "Saved game clock")
    integer(services.get("native_clock_saved"), 0, 2 ** 63 - 1, "Saved native clock")
    reload = mapping(result.get("reload"), "Actual same-world reopening")
    require(identities(reload.get("identities"), "Reopened identities") == frozen,
            "Physical plans changed on actual reopen.")
    require(reload.get("wallet") == saved_gold and type(reload.get("wallet")) is int
            and reload.get("deed_preserved") is True and reload.get("city_terrain_resampled") is False,
            "Reopening changed the actual wallet/deed or resampled terrain.")
    require(fleet(reload.get("native_fleet"), "Reopened native fleet") == saved_fleet,
            "Reopening changed or duplicated the native fleet identities.")
    ticks = integer(reload.get("game_tick_delta"), 0, 100_000, "Elapsed game ticks")
    millis = integer(reload.get("native_millis_delta"), 0, 5_000_500, "Elapsed native simulation time")
    require(abs(millis - 50 * ticks) <= 500, "Native simulation caught up with closed-world wall time.")
    costs = validate_runtime_cost(result.get("runtime_cost"))
    return {"source_commit": expected_source, "seed": expected_seed, "facilities": len(facilities),
            "identities": frozen, "native_vehicles": len(saved_fleet), "checks": len(checks), "runtime_cost": costs}


def verify(evidence=EVIDENCE, expected_source=None, expected_seed=24, expected_country_size=1024):
    evidence = Path(evidence)
    result = json.loads(_read_file(evidence / "result.json", 64, 2_000_000),
                        object_pairs_hook=_unique_object, parse_constant=_invalid_constant)
    facts = validate(mapping(result, "Modern-world report"), expected_source or os.environ.get("GITHUB_SHA"), expected_seed, expected_country_size)
    screenshots = mapping(result.get("screenshots"), "Rendered captures")
    require(set(IMAGES) <= set(screenshots) and len(screenshots) <= 128, "Required framebuffer captures are missing.")
    for name in IMAGES:
        capture = _capture(evidence, screenshots.get(name), name)
        require(capture["width"] >= 960 and capture["height"] >= 540, "Modern capture is below the fixture resolution.")
        if name in {kind.lower() for kind in KINDS}:
            require(capture.get("view") == "unmodified generated facility"
                    and capture.get("facility") in result["facilities"], "Facility image is not bound to its actual scan.")
            require(result["facilities"][capture["facility"]]["kind"] == name.upper(),
                    "Facility image label does not match its actual scanned kind.")
            validate_scene(capture, result["facilities"][capture["facility"]])
        elif name != "creation":
            require(capture.get("view") == "CityTerminalScreen", "Service capture does not show the real terminal UI.")
    facts["screenshots"] = len(screenshots)
    return facts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=EVIDENCE)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    parser.add_argument("--expected-seed", type=int, default=24)
    parser.add_argument("--expected-country-size", type=int, default=1024)
    parser.add_argument("--collect-only", action="store_true")
    args = parser.parse_args()
    if args.collect_only:
        collect(args.evidence.parent, args.evidence)
    else:
        print(json.dumps(verify(args.evidence, args.expected_source, args.expected_seed, args.expected_country_size), indent=2))


if __name__ == "__main__":
    main()
