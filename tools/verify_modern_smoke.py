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
AIRPORT_SUPPLEMENT = "airport_exterior_supplement"
IMAGES = ("creation", *(kind.lower() for kind in KINDS), AIRPORT_SUPPLEMENT, "property_offer",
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


def facility_readiness(capture, scan, *, airport_exterior=False):
    """Verify each frame's native readiness observation, not pixel visibility.

    Four compiled section anchors do not prove the whole building is visible;
    the retained original PNG still requires direct visual review.
    """
    observed = mapping(capture.get("facility_readiness"), "Facility capture readiness")
    require(observed.get("policy") == "native_facility_capture_readiness_v1"
            and observed.get("facility") == capture.get("facility")
            and observed.get("dimension") == "minecraft:overworld"
            and observed.get("ready") is True and observed.get("reason") == "ready",
            "Facility frame lacks its exact ready native observation.")
    camera = mapping(observed.get("camera"), "Facility camera")
    require(camera.get("initialized") is True and camera.get("same_player") is True
            and camera.get("detached") is False and camera.get("matches") is True
            and observed.get("camera_type") == "FIRST_PERSON",
            "Facility camera is not the original first-person observer.")
    bounds, entrance = scan["bounds"], scan["entrance"]
    feet = finite_vector(camera.get("requested_feet"), 3, "Requested facility viewpoint")
    expected_feet = [(bounds[0] + bounds[3]) / 2,
                     entrance[1] - 1 + max(24, BLUEPRINTS[scan["kind"]]["floors"] * 5 + 12),
                     bounds[2] - 26]
    if airport_exterior:
        require(scan["kind"] == "AIRPORT" and observed.get("camera_preset") == "airport_exterior_supplement_v1",
                "Supplemental airport frame lacks its declared airport preset.")
        expected_feet = [(bounds[0] + bounds[3]) / 2 - 8, bounds[4] - 4, bounds[2] + 4]
    require(feet == expected_feet, "Facility capture changed the original viewpoint.")
    player = finite_vector(observed.get("player_position"), 3, "Actual facility observer")
    require(sum((a - b) ** 2 for a, b in zip(feet, player)) < 4,
            "Facility observer did not reach the original viewpoint.")
    height = finite_vector([observed.get("player_eye_height")], 1, "Native observer eye height")[0]
    require(0 < height <= 3, "Native observer eye height is invalid.")
    eye = finite_vector(camera.get("requested_eye"), 3, "Requested facility eye")
    actual_eye = finite_vector(camera.get("actual_eye"), 3, "Actual facility eye")
    require(eye == [feet[0], feet[1] + height, feet[2]]
            and sum((a - b) ** 2 for a, b in zip(eye, actual_eye)) < 4,
            "Facility camera did not reach the original native viewpoint.")
    yaw, pitch, roll = finite_vector([camera.get(key) for key in ("yaw", "pitch", "roll")], 3, "Facility camera angles")
    expected_yaw, expected_pitch = 0, 28
    if airport_exterior:
        target = [(bounds[0] + bounds[3]) / 2 - 28, entrance[1] + 5, bounds[2] + 24]
        require(finite_vector(observed.get("camera_target"), 3, "Airport exterior target") == target,
                "Supplemental airport target changed.")
        expected_yaw = 45
        expected_pitch = math.degrees(math.atan2(eye[1] - target[1], math.hypot(target[0] - eye[0], target[2] - eye[2])))
        airport_camera_clearance(observed, bounds, player, actual_eye)
    require(abs((yaw - expected_yaw + 180) % 360 - 180) <= 0.5 and abs(pitch - expected_pitch) <= 0.5
            and abs((roll + 180) % 360 - 180) <= 0.5,
            "Facility camera did not reach the original native orientation.")
    terminal = list(entrance)
    terminal[2 if entrance[0] in (bounds[0], bounds[3]) else 0] += 3
    wanted = {"terminal": terminal, "entrance": entrance,
              "headroom": [entrance[0], entrance[1] + 1, entrance[2]],
              "foundation": [entrance[0], entrance[1] - 1, entrance[2]]}
    samples = observed.get("samples")
    require(type(samples) is list and len(samples) == 4, "Facility frame requires all four native scan samples.")
    origins, roles = set(), set()
    for sample in samples:
        sample = mapping(sample, "Facility cached sample")
        role = sample.get("role")
        require(role in wanted and role not in roles and sample.get("position") == wanted[role]
                and all(type(v) is int for v in sample["position"]), "Facility capture sample identity changed or repeated.")
        roles.add(role)
        require(sample.get("cached_full") is True and sample.get("matches") is True
                and type(sample.get("expected")) is str and 0 < len(sample["expected"]) <= 1024
                and sample.get("actual") == sample["expected"], "Facility sample lacks the matching cached native block.")
        if role == "terminal":
            require(sample["actual"].startswith("Block{minecraft:lectern}"), "Facility terminal sample is not the native lectern.")
        origins.add(tuple(v // 16 * 16 for v in sample["position"]))
    count = integer(observed.get("view_section_count"), 1, 4096, "Bounded native view sections")
    integer(observed.get("visible_section_count"), 1, count, "Bounded native visible sections")
    sections = observed.get("sections")
    require(type(sections) is list and len(sections) == len(origins), "Facility frame lacks an exact sampled render section.")
    seen = set()
    for section in sections:
        section = mapping(section, "Facility native render section")
        origin = tuple(finite_vector(section.get("requested_origin"), 3, "Facility section origin"))
        require(all(type(v) is int for v in origin) and origin in origins and origin not in seen
                and section.get("actual_origin") == list(origin), "Facility render section was missing, reused or duplicated.")
        seen.add(origin)
        require(section.get("exact_origin") is True and section.get("nonempty_compiled") is True
                and section.get("dirty") is False and section.get("visible") is True,
                "Facility section has not reached native compiled visible readiness.")
        require(section.get("original_completion_observed") is True and section.get("native_task_completed") is True
                and section.get("native_task_result") == "SUCCESSFUL" and section.get("same_latest_task") is True
                and section.get("same_compiled_mesh") is True,
                "Facility section's latest native rebuild and uploads have not completed successfully.")


def airport_camera_clearance(observed, bounds, player, actual_eye):
    """Require cached camera air and native body collision clearance, without claiming an unobstructed scene."""
    clearance = mapping(observed.get("camera_clearance"), "Airport camera clearance")
    require(clearance.get("policy") == "cached_camera_air_and_body_collision_v1",
            "Supplemental airport frame lacks its cached camera clearance.")
    body = finite_vector(clearance.get("body_bounds"), 6, "Airport observer body")
    require(0 < body[3] - body[0] <= 2 and 0 < body[4] - body[1] <= 3 and 0 < body[5] - body[2] <= 2
            and abs((body[0] + body[3]) / 2 - player[0]) <= 1e-6
            and abs(body[1] - player[1]) <= 1e-6
            and abs((body[2] + body[5]) / 2 - player[2]) <= 1e-6
            and bounds[0] <= body[0] < body[3] <= bounds[3] + 1
            and bounds[1] <= body[1] < body[4] <= bounds[4] + 1
            and bounds[2] <= body[2] < body[5] <= bounds[5] + 1,
            "Supplemental airport observer body is invalid or outside the footprint.")
    wanted = {(x, z)
              for x in range((math.floor(body[0]) - 1) // 16, (math.floor(body[3]) + 1) // 16 + 1)
              for z in range((math.floor(body[2]) - 1) // 16, (math.floor(body[5]) + 1) // 16 + 1)}
    chunks = clearance.get("cached_chunks")
    require(type(chunks) is list and len(chunks) == len(wanted) <= 4,
            "Supplemental airport collision chunks are missing or unbounded.")
    seen = set()
    for chunk in chunks:
        chunk = mapping(chunk, "Airport cached collision chunk")
        position = tuple(finite_vector(chunk.get("position"), 2, "Airport collision chunk position"))
        require(all(type(v) is int for v in position) and position in wanted and position not in seen
                and chunk.get("cached_full") is True, "Supplemental airport collision chunk is not cached.")
        seen.add(position)
    require(clearance.get("eye_block") == [math.floor(value) for value in actual_eye]
            and clearance.get("eye_cached_full") is True and clearance.get("eye_air") is True
            and clearance.get("eye_state") in {"Block{minecraft:air}", "Block{minecraft:cave_air}", "Block{minecraft:void_air}"}
            and clearance.get("no_collision") is True,
            "Supplemental airport camera lacks cached air or native collision clearance.")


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
    # 120-minute fixture; ordinary metadata and coastal checks keep their limits.
    complete = result.get("fixture") == "modern_complete"
    if complete:
        require(type(result.get("fixture_total_limit_millis")) is int
                and result["fixture_total_limit_millis"] == 7_200_000,
                "Complete modern evidence needs the 120-minute fixture budget.")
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
        if name in {kind.lower() for kind in KINDS} or name == AIRPORT_SUPPLEMENT:
            require(capture.get("view") == "unmodified generated facility"
                    and capture.get("facility") in result["facilities"], "Facility image is not bound to its actual scan.")
            require(result["facilities"][capture["facility"]]["kind"] == ("AIRPORT" if name == AIRPORT_SUPPLEMENT else name.upper()),
                    "Facility image label does not match its actual scanned kind.")
            if name == AIRPORT_SUPPLEMENT:
                require(capture.get("facility") == screenshots["airport"].get("facility")
                        and capture["world_frame"] > screenshots["airport"]["world_frame"],
                        "Supplemental airport frame must follow the same airport's original capture.")
            facility_readiness(capture, result["facilities"][capture["facility"]], airport_exterior=name == AIRPORT_SUPPLEMENT)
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
