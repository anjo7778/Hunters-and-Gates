"""Accept current, genuinely UI-created original-era founding and save/reopen evidence.

This is a rendered fixed-seed production-creation gate, with a separate disposable world
per era. It observes native bootstrap and normal saves; it never accepts detached
codec fixtures or synthetic chronicle/roster seeding as fresh-world proof.
"""
from pathlib import Path
import argparse
from datetime import datetime, timezone
import hashlib
import json
import math
import os
import re

from verify_client_smoke import collect as collect_client_diagnostics
from verify_city_smoke import png_measurements

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/era-test-world"
EVIDENCE = CLIENT / "era-evidence"
ERAS = ("FIRST_AWAKENING", "DEVELOPING", "ESTABLISHED", "VETERAN")
LABELS = dict(zip(ERAS, ("First Awakening", "Developing", "Established", "Veteran")))
SHA256 = re.compile(r"[0-9a-f]{64}\Z")
DOMAINS = {"generation", "history", "life", "civic", "hunter_identity_and_resources",
           "society_guild_resources", "native_guilds"}
PLAN_DOMAINS = {"cities", "roads", "facilities", "construction", "rail"}
SHOTS = {
    "country_draft": ("CountryScreen", "creation"),
    "era_draft": ("SocietyCreationScreen", "creation"),
    "founding_draft": ("SocietyCreationScreen", "creation"),
    "era_reopened": ("SocietyCreationScreen", "creation"),
    "hospital_world": ("world", "minecraft:overworld"),
    "hospital_terminal": ("CityTerminalScreen", "minecraft:overworld"),
    "supermarket_world": ("world", "minecraft:overworld"),
    "supermarket_terminal": ("CityTerminalScreen", "minecraft:overworld"),
    "hospital_rejoined": ("world", "minecraft:overworld"),
}
CHECKS = (
    "configure actual disposable normal world",
    "apply the actual civilian creation draft",
    "verify selected era and visible controls",
    "verify other creation settings survived",
    "verify reconstructed selected enum",
    "create the real original modern world",
    "fresh original world joined",
    "confirm no command-authority fixture or Player grant",
    "actual native bootstrap Life ages and original history ready",
    "verify native generated hospital blocks",
    "hospital actual target facade sections drawn",
    "retain actual hospital private terminal response",
    "verify native generated supermarket blocks",
    "supermarket actual target facade sections drawn",
    "retain actual supermarket private terminal response",
    "save and close the real original world",
    "native original world completely closed",
    "inspect the actual closed world's native save files",
    "reopen the exact saved original world",
    "same actual original world rejoined",
    "verify real pre-tick loaded state and live civilian policy",
    "verify identical saved hospital blocks",
    "rejoined hospital actual target facade sections drawn",
    "actual hospital_rejoined framebuffer captured",
    "final native original server shutdown completed",
)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, low, high, context):
    require(type(value) is int and low <= value <= high, context + " must be a bounded integer.")
    return value


def mapping(value, context):
    require(type(value) is dict, context + " must be an object.")
    return value


def digest(value, context):
    require(type(value) is str and SHA256.fullmatch(value) is not None and value != "0" * 64,
            context + " requires a SHA-256 digest.")
    return value


def read_file(path, maximum):
    require(not path.is_symlink() and path.is_file(), "Missing regular evidence: " + path.name)
    require(1 <= path.stat().st_size <= maximum, "Evidence exceeds its bound: " + path.name)
    with path.open("rb") as stream:
        data = stream.read(maximum + 1)
    require(1 <= len(data) <= maximum, "Evidence changed outside its bound: " + path.name)
    return data


def unique_object(items):
    result = {}
    for key, value in items:
        require(key not in result, "Duplicate JSON key: " + key)
        result[key] = value
    return result


def invalid_constant(value):
    raise ValueError("Non-finite JSON number: " + value)


def hashes(value, keys, context):
    value = mapping(value, context)
    require(set(value) == keys, context + " must retain every actual native domain.")
    for name, value_hash in value.items():
        digest(value_hash, context + "." + name)
    return value


def expected_policy(era):
    # Explicit versioned acceptance expectations, independent of the runtime factory.
    values = {
        "FIRST_AWAKENING": (0, 0, 0, 0, 0, 0, 0, 35, False, False, False, 0),
        "DEVELOPING": (40, 40, 20, 25, 25, 20, 20, 45, True, True, False, 1),
        "ESTABLISHED": (100, 100, 65, 65, 65, 65, 65, 65, True, True, True, 8),
        "VETERAN": (100, 100, 100, 100, 100, 100, 100, 85, True, True, True, 30),
    }[era]
    fields = ("guildPresencePercent", "guildRosterPercent", "guildExperiencePercent",
              "guildTreasuryPercent", "guildReputationPercent", "hunterExperiencePercent",
              "hunterReputationPercent", "founderMaximumAge", "licensingAvailable",
              "academyAvailable", "advancedServicesAvailable", "backstoryYears")
    return {"version": 1, "era": era, "founderMinimumAge": 18, **dict(zip(fields, values))}


def availability(value, policy, context, *, initial=False):
    value = mapping(value, context)
    fields = {"governed", "licensing", "academy", "advancedServices", "associationObserved", "fieldObserved", "industryObserved"}
    require(set(value) == fields and all(type(v) is bool for v in value.values()) and value["governed"],
            context + " lacks actual governed regional availability.")
    organized = value["associationObserved"] and value["fieldObserved"]
    licensing = policy["licensingAvailable"] or organized
    require(value["licensing"] == licensing and value["academy"] == (policy["academyAvailable"] or organized)
            and value["advancedServices"] == (policy["advancedServicesAvailable"] or licensing and value["industryObserved"]),
            context + " does not follow the frozen policy and actual committed receipts.")
    if initial:
        require(not any(value[k] for k in ("associationObserved", "fieldObserved", "industryObserved")),
                "Native founding supplied live institution achievements before service work.")
    return value


def vector(value, size, context, *, integral=False):
    require(type(value) is list and len(value) == size
            and all(type(v) is int if integral else type(v) in (int, float) and math.isfinite(v) for v in value),
            context + " requires finite coordinates.")
    require(all(abs(v) <= 30_000_000 for v in value), context + " is outside the bounded world.")
    return tuple(value)


def verify_facility_view(shot, facility, context):
    geometry = mapping(facility.get("view_geometry"), context + " actual saved geometry")
    min_x, min_z, max_x, max_z = vector(geometry.get("footprint"), 4, context + " footprint", integral=True)
    require(1 <= max_x - min_x + 1 <= 192 and 1 <= max_z - min_z + 1 <= 192, "Invalid bounded facility footprint.")
    ground = integer(geometry.get("ground_y"), 0, 255, context + " ground")
    floors = integer(geometry.get("floors"), 1, 3, context + " floors")
    require((facility.get("kind"), floors) in (("HOSPITAL", 3), ("SUPERMARKET", 1)), "Unexpected observed civilian facility.")
    facing = geometry.get("facing")
    require(facing in ("NORTH", "SOUTH", "WEST", "EAST"), "Missing actual entrance side.")
    dx, dz = {"NORTH": (0, -1), "SOUTH": (0, 1), "WEST": (-1, 0), "EAST": (1, 0)}[facing]
    width, depth, height = max_x - min_x + 1, max_z - min_z + 1, floors * 5
    front_x = min_x + 2 if dx < 0 else max_x - 2 if dx > 0 else min_x + width // 2
    front_z = min_z + 2 if dz < 0 else max_z - 2 if dz > 0 else min_z + depth // 2
    target = (front_x + .5, ground + (height // 2 + 2 if height > 5 else 4) + .5, front_z + .5)
    facade_min = (front_x if dx else min_x + 2, ground + 1, front_z if dz else min_z + 2)
    facade_max = (front_x + 1 if dx else max_x - 1, ground + height + 1, front_z + 1 if dz else max_z - 1)
    expected_sections = {(x * 16, y * 16, z * 16)
                         for x in range(facade_min[0] // 16, (facade_max[0] - 1) // 16 + 1)
                         for y in range(facade_min[1] // 16, (facade_max[1] - 1) // 16 + 1)
                         for z in range(facade_min[2] // 16, (facade_max[2] - 1) // 16 + 1)}
    view = mapping(shot.get("world_view"), context + " actual rendered facade")
    require(view.get("source") == "actual_client_facade_after_solid_blocks" and view.get("facility") == shot.get("facility"),
            "Facility image lacks the actual native solid-render observation.")
    for flag in ("player_camera", "first_person", "native_director_idle", "camera_clear", "facade_in_frustum"):
        require(view.get(flag) is True, "Actual civilian camera is not ready: " + flag)
    require(type(view.get("solid_render_frame")) is int and view["solid_render_frame"] == shot.get("frame")
            and type(view.get("solid_world_frame")) is int and view["solid_world_frame"] == shot.get("world_frame"),
            "Facility render receipt does not belong to the captured frame.")
    require(type(view.get("previous_completed_solid_frame")) is int
            and 0 < view["previous_completed_solid_frame"] == shot["frame"] - 1,
            "Facility receipt lacks the preceding actual completed-mesh solid pass.")
    eye = vector(view.get("camera_position"), 3, context + " actual camera")
    expected_eye = vector(view.get("expected_eye"), 3, context + " observer eye")
    feet = vector(view.get("observer_feet"), 3, context + " observer feet")
    require(vector(view.get("target"), 3, context + " actual facade target") == target,
            "Camera does not target the selected building's actual entrance facade.")
    entrance_x = min_x if dx < 0 else max_x if dx > 0 else math.trunc((min_x + max_x) / 2)
    entrance_z = min_z if dz < 0 else max_z if dz > 0 else math.trunc((min_z + max_z) / 2)
    distance = max(24, (width if dz else depth) * .9)
    candidates = [(entrance_x + .5 + dx * offset, ground + height + rise, entrance_z + .5 + dz * offset)
                  for rise in (6, 14, 22) for offset in (distance, distance - 8)]
    span = width if dz else depth
    candidates += [(entrance_x + .5 + dx * offset + (lateral if dz else 0),
                    ground + max(2, height // 2),
                    entrance_z + .5 + dz * offset + (lateral if dx else 0))
                   for lateral in (-span / 4, 0, span / 4) for offset in (distance, distance - 8)]
    require(any(sum((a - b) ** 2 for a, b in zip(feet, candidate)) < .0001 for candidate in candidates)
            and abs(expected_eye[0] - feet[0]) < .001 and abs(expected_eye[2] - feet[2]) < .001
            and 1 <= expected_eye[1] - feet[1] <= 2
            and sum((a - b) ** 2 for a, b in zip(eye, expected_eye)) <= .04,
            "Captured camera differs from its bounded safe entrance-side observer.")
    look = vector(view.get("camera_look"), 3, context + " actual look")
    length = math.sqrt(sum(v * v for v in look))
    direction = tuple(t - e for t, e in zip(target, eye))
    target_distance = math.sqrt(sum(v * v for v in direction))
    require(.999 <= length <= 1.001 and target_distance > 1
            and sum(a * b for a, b in zip(look, direction)) / target_distance >= .999,
            "Actual camera does not face the building.")
    yaw, pitch = vector([view.get("camera_yaw"), view.get("camera_pitch")], 2, context + " actual angles")
    yaw, pitch = math.radians(yaw), math.radians(pitch)
    forward = (-math.sin(yaw) * math.cos(pitch), -math.sin(pitch), math.cos(yaw) * math.cos(pitch))
    require(sum(a * b for a, b in zip(look, forward)) >= .999, "Actual camera angles and look vector differ.")
    chunks = view.get("client_chunks")
    require(type(chunks) is list and 1 <= len(chunks) <= 32, "Missing bounded actual client chunk-cache observations.")
    chunks = [vector(v, 2, context + " client chunk", integral=True) for v in chunks]
    expected_chunks = {(x, z)
                       for x in range(math.floor(min(feet[0] - .4, min_x)) // 16,
                                      (math.ceil(max(feet[0] + .4, max_x + 1)) - 1) // 16 + 1)
                       for z in range(math.floor(min(feet[2] - .4, min_z)) // 16,
                                      (math.ceil(max(feet[2] + .4, max_z + 1)) - 1) // 16 + 1)}
    require(len(chunks) == len(set(chunks)) and set(chunks) == expected_chunks,
            "Actual client chunks do not cover the selected building and camera corridor.")
    samples = view.get("facade_samples")
    expected_samples = {(min_x + width * fraction // 4 if dz else front_x, ground + h,
                         min_z + depth * fraction // 4 if dx else front_z)
                        for fraction in (1, 3) for h in (1 if height == 5 else 4, height - 1)}
    require(type(samples) is list and len(samples) == 4, "Missing the four spread-out actual facade witnesses.")
    positions = []
    for sample in samples:
        sample = mapping(sample, context + " facade witness")
        position = vector(sample.get("position"), 3, context + " facade block", integral=True)
        positions.append(position)
        require(sample.get("block") == "minecraft:white_concrete" and all(sample.get(k) is True
                for k in ("client_matches", "unobstructed", "in_frustum")), "Actual facade block is missing, obscured or offscreen.")
        # The native ray must reach the exposed face of this exact wall block.
        # A block-center endpoint can falsely hit an upper neighbor at steep angles.
        endpoint = vector(sample.get("ray_target"), 3, context + " exposed-face ray target")
        expected_endpoint = (position[0] + .5 + dx * .499, position[1] + .5, position[2] + .5 + dz * .499)
        require(sum((a - b) ** 2 for a, b in zip(endpoint, expected_endpoint)) <= 1e-12,
                "Facade visibility ray does not target the actual outward face.")
        hit = vector(sample.get("hit_point"), 3, context + " actual native face hit")
        axis, normal = (0, dx) if dx else (2, dz)
        plane = position[axis] + (1 if normal > 0 else 0)
        fraction = (plane - eye[axis]) / (endpoint[axis] - eye[axis])
        intersection = tuple(a + fraction * (b - a) for a, b in zip(eye, endpoint))
        require(sample.get("hit_face") == facing and 0 < fraction < 1
                and sum((a - b) ** 2 for a, b in zip(hit, intersection)) <= 1e-6
                and all(p - 1e-6 <= v <= p + 1 + 1e-6 for p, v in zip(position, hit)),
                "Native visibility ray did not hit this exact outward facade face.")
    require(len(set(positions)) == 4 and set(positions) == expected_samples, "Facade witness positions differ from the actual building.")
    sections = view.get("target_sections")
    require(type(sections) is list and 1 <= len(sections) <= 16, "Missing actual target-section draw observations.")
    origins, completions = [], []
    for section in sections:
        section = mapping(section, context + " drawn target section")
        origins.append(vector(section.get("origin"), 3, context + " target section origin", integral=True))
        require(all(section.get(k) is True for k in ("compiled", "solid", "visible", "current_task_complete"))
                and section.get("dirty") is False, "The actual target section did not have its current completed visible solid mesh.")
        completions.append(integer(section.get("completion_id"), 1, 2**63 - 1, context + " actual current-task completion"))
    require(len(completions) == len(set(completions)), "Distinct target sections reused a single native completion receipt.")
    require(len(origins) == len(set(origins)) and set(origins) == expected_sections,
            "The actual render-list receipt does not cover every target facade section.")


def verify(evidence=EVIDENCE, expected=None, era="FIRST_AWAKENING"):
    require(era in ERAS, "Select one authoritative starting era.")
    evidence = Path(evidence)
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    report = mapping(json.loads(read_file(evidence / "result.json", 2_000_000),
                                object_pairs_hook=unique_object, parse_constant=invalid_constant), "Era report")
    require(type(report.get("schema")) is int and report["schema"] == 1 and report.get("status") == "passed"
            and report.get("error") is None and report.get("source_commit") == expected
            and report.get("current_step") == "complete" and report.get("era") == era,
            "Rendered fresh-world era acceptance did not pass for the current source and selected era.")
    require(report.get("watchdog_limit_ms") == 900_000, "The isolated 15-minute era deadline changed.")
    integer(report.get("elapsed_ms"), 1, 900_000, "elapsed_ms")
    try:
        stamp = datetime.fromisoformat(report.get("recorded_at", "").replace("Z", "+00:00"))
        require(stamp.tzinfo is not None, "Era evidence timestamp lacks a timezone.")
        require(-300 <= (datetime.now(timezone.utc) - stamp).total_seconds() <= 86_400,
                "Fresh-world evidence is stale or from the future.")
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing current era evidence timestamp.") from error
    require(report.get("world_seed") == 24 and report.get("society_seed") == 718,
            "Rendered era acceptance changed its explicit fixed seeds.")
    folder = report.get("world_folder")
    require(type(folder) is str and 0 < len(folder) <= 128 and folder not in (".", "..")
            and not any(c in folder for c in "/\\\x00") and all(ord(c) >= 32 for c in folder),
            "Missing safe actual native save folder.")
    require(report.get("scope") == "Actual UI-selected original world, native1000 population, real civilian generated facilities and packet menus, ordinary disk save/reopen. Production creation path and observer relocation/exploration; no synthetic era/history/roster/resources.",
            "The acceptance receipt must disclose its production creation path and observation-only fixture.")
    checks = report.get("checks")
    require(type(checks) is list and len(checks) <= 250 and all(type(v) is str for v in checks)
            and set(CHECKS).issubset(checks), "Missing actual creation, native bootstrap, civilian interaction or save/reopen.")
    require([checks.index(v) for v in CHECKS] == sorted(checks.index(v) for v in CHECKS),
            "Fresh-world checkpoints are not in actual creation/save/reopen order.")

    fresh = mapping(report.get("fresh_load"), "fresh_load")
    initial = mapping(report.get("initial_native"), "initial_native")
    ready = mapping(report.get("ready_native"), "ready_native")
    disk = mapping(report.get("actual_disk"), "actual_disk")
    loaded = mapping(report.get("loaded_before_ticks"), "loaded_before_ticks")
    live = mapping(report.get("live_reload"), "live_reload")
    require(fresh.get("metadata_before_population") is True and fresh.get("hunter_count") == 0
            and fresh.get("migrated_history") is False and fresh.get("era") == era,
            "Founding metadata was not observed before actual native fresh-world population.")
    settings_hash = digest(fresh.get("settings_sha256"), "selected settings")
    require(initial.get("era") == era and initial.get("population") == 1000
            and initial.get("all_saved_founders") is True and initial.get("canonical_count") == 0,
            "Native founding must contain exactly the 1000 reserved original people.")
    for field in ("training", "raids", "wins"):
        require(type(initial.get(field)) is int and initial[field] == 0,
                "Native starting conditions invented played-out " + field + ".")
    for field in ("native_bootstrap_complete", "native_world_age_initialized",
                  "native_guild_resources_match_policy", "native_innate_level_floors_preserved"):
        require(initial.get(field) is True, "Missing real native founding invariant: " + field)
    integer(initial.get("native_cycle"), 1, 10_000, "native_cycle")
    guilds = integer(initial.get("guilds"), 0, 1000, "actual guilds")
    independents = integer(initial.get("independents"), 0, 1000, "actual independents")
    members = integer(initial.get("guild_members"), 0, 1000, "actual nonleader members")
    require(guilds + independents + members == 1000, "Actual reserved native population does not balance.")
    require((guilds == 0) == (era == "FIRST_AWAKENING"), "Actual institutions do not match the selected starting era.")
    policy = mapping(initial.get("frozen_policy"), "actual frozen starting policy")
    expected_values = expected_policy(era)
    require(set(policy) == set(expected_values) and all(type(policy[key]) is type(value) and policy[key] == value
            for key, value in expected_values.items()),
            "Actual native founding did not retain the selected versioned conditions.")
    for field in ("native_hunter_xp", "native_hunter_reputation", "native_guild_xp", "native_guild_levels",
                  "native_guild_treasury", "native_guild_reputation"):
        integer(initial.get(field), 0, 2**63 - 1, field)
    if era == "FIRST_AWAKENING":
        require(initial["native_hunter_xp"] == initial["native_hunter_reputation"] == 0,
                "First Awakening invented mastery or public reputation.")
    identity_hash = digest(initial.get("identity_sha256"), "founding identity")
    require(initial.get("settings_sha256") == settings_hash, "Native bootstrap altered selected starting conditions.")
    require(ready.get("age_policy_matches") is True and ready.get("story_era") == era
            and ready.get("system") is False and ready.get("country_config") ==
            {"countryCount": 2, "countrySize": 1024, "regionalCities": 1},
            "Actual Life enrollment, Story adapter or ordinary civilian creation settings are inconsistent.")
    integer(ready.get("life_people"), 1000, 16384, "actual Life people")
    age_min = integer(ready.get("age_min"), 18, policy["founderMaximumAge"], "actual minimum founder age")
    integer(ready.get("age_max"), age_min, policy["founderMaximumAge"], "actual maximum founder age")
    backstory = integer(ready.get("linked_backstory"), 0, 32768, "actual linked founding context")
    require((backstory == 0) == (era == "FIRST_AWAKENING"),
            "Starting backstory is absent or was fabricated before the First Awakening.")
    plans = hashes(ready.get("modern_plans"), PLAN_DOMAINS, "ordinary civilian plans")
    initial_institutions = initial.get("initial_institution_availability")
    require(type(initial_institutions) is list and len(initial_institutions) == 2,
            "Missing actual initial regional Hunter service conditions.")
    for country, value in enumerate(initial_institutions):
        value = mapping(value, "initial institution region")
        require(value.get("country") == country, "Initial institution region identity differs.")
        availability(value.get("availability"), policy, "initial regional availability", initial=True)
    institutions = mapping(report.get("native_institutions"), "actual staffed native institutions")
    require(institutions.get("life_pass_complete") is True and institutions.get("civic_pass_complete") is True,
            "Actual first Life/Civic enrollment pass was not complete.")
    integer(institutions.get("civic_completed_cycle"), 0, 10000, "actual completed Civic cycle")
    regions = institutions.get("countries")
    require(type(regions) is list and len(regions) == 2, "Actual country institution coverage is missing.")
    teacher_total = staff_total = 0
    for country, region in enumerate(regions):
        region = mapping(region, "actual institution country")
        require(region.get("country") == country, "Actual institution country identity differs.")
        current = availability(region.get("availability"), policy, "live institution availability")
        integer(region.get("office_records"), 0, 64, "actual regional office rows")
        integer(region.get("academy_records"), 0, 1, "actual regional academy rows")
        actual_teachers = integer(region.get("actual_instructors"), 0, 1000, "actual academy instructors")
        teachers = integer(region.get("available_instructors"), 0, actual_teachers, "actually available academy instructors")
        staff = integer(region.get("qualified_association_staff"), 0, 1000, "actual qualified Association staff")
        integer(region.get("active_registrations"), 1, 1001, "actual active regional registrations")
        digest(region.get("association_staff_sha256"), "actual regional Association identities")
        digest(region.get("instructor_sha256"), "actual regional instructor identities")
        require(current["academy"] or actual_teachers == 0, "Closed Hunter academy acquired a hidden instructor roster.")
        teacher_total += teachers
        staff_total += staff
    require(institutions.get("available_instructors") == teacher_total
            and institutions.get("qualified_association_staff") == staff_total,
            "Native institution totals do not match their real regional rows.")
    require(not policy["academyAvailable"] or teacher_total > 0,
            "Later-era academy policy has no actual available instructor in this founding world.")
    require(not policy["licensingAvailable"] or staff_total > 0,
            "Later-era institutional policy has no actual qualified Association staff.")
    integer(report.get("explicit_chunk_requests"), 1, 128, "bounded facility-observation exploration")
    require(disk.get("ordinary_shutdown") is True and disk.get("level_dat_present") is True and disk.get("era") == era,
            "Missing actual native files after ordinary integrated-server shutdown.")
    integer(disk.get("society_file_bytes"), 1, 64 * 1024 * 1024 - 1, "actual native society file")
    digest(disk.get("society_file_sha256"), "actual native society file")
    domains = hashes(disk.get("domains"), DOMAINS, "actual disk native domains")
    require(loaded.get("new_native_owner") is True and loaded.get("before_server_ticks") is True
            and loaded.get("hunter_count") == 1000 and loaded.get("era") == era
            and hashes(loaded.get("domains"), DOMAINS, "actual pre-tick loaded domains") == domains,
            "Actual loaded native resources, civic/Life or history did not survive disk save/reopen exactly.")
    require(live.get("ordinary_native_reopen") is True and live.get("population") == 1000
            and live.get("identity_sha256") == identity_hash and live.get("settings_sha256") == settings_hash
            and live.get("system") is False and hashes(live.get("modern_plans"), PLAN_DOMAINS, "reopened civilian plans") == plans,
            "Live reopened policy, original identities or civilian plans changed.")

    clicks = report.get("clicks")
    require(type(clicks) is list and 10 <= len(clicks) <= 100, "Missing actual creation and service UI input.")
    for click in clicks:
        click = mapping(click, "actual click")
        width = integer(click.get("width"), 320, 4096, "click screen width")
        height = integer(click.get("height"), 180, 2160, "click screen height")
        require(all(type(click.get(k)) in (int, float) and math.isfinite(click[k]) for k in ("x", "y"))
                and 0 <= click["x"] < width and 0 <= click["y"] < height, "Click is outside its actual native screen.")
        integer(click.get("frame"), 1, 1_000_000, "click frame")
    labels = [click.get("label") for click in clicks]
    for label in ("Hunters & Gates", "Physical cities: Off", "Use for this world", "Era and progression",
                  "Founding settings", "Create New World", "Close"):
        require(label in labels, "Missing actual creation/service input: " + label)
    require(labels.count("Society and era settings") == 2 and labels.count("Use society settings") == 2,
            "Original era selection must survive actual apply/reopen before world creation.")

    shots = mapping(report.get("screenshots"), "screenshots")
    require(set(shots) == set(SHOTS), "Missing actual creation, generated facilities, private menus or reopened framebuffer.")
    last_frame = 0
    for name, (screen, dimension) in SHOTS.items():
        shot = mapping(shots[name], "screenshot " + name)
        require(shot.get("filename") == name + ".png" and shot.get("screen") == screen
                and shot.get("dimension") == dimension and shot.get("era") == era and shot.get("gui_scale") == 2,
                "Framebuffer context does not match the real selected era: " + name)
        data = read_file(evidence / (name + ".png"), 16_000_000)
        require(hashlib.sha256(data).hexdigest() == digest(shot.get("sha256"), name),
                "Actual framebuffer hash differs: " + name)
        country_draft = name == "country_draft"
        if country_draft:
            require(shot.get("creation_draft") is True and shot.get("physical_cities") is True
                    and shot.get("result_status") == "draft_applied" and shot.get("dashboard_contrast") is True,
                    "Country framebuffer must be the actual applied opaque creation dashboard.")
        width, height, colors = png_measurements(data, dashboard=country_draft)
        require((width, height) == (1280, 720) and (shot.get("width"), shot.get("height")) == (width, height)
                and shot.get("sampled_colors") == colors, "Actual measured framebuffer differs: " + name)
        frame = integer(shot.get("frame"), last_frame + 1, 1_000_000, name + " actual frame")
        last_frame = frame
        if dimension != "creation":
            integer(shot.get("world_frame"), 1, 1_000_000, name + " world frame")
        if name in ("era_draft", "era_reopened"):
            require("Starting era: " + LABELS[era] in shot.get("visible_controls", []),
                    "Visible original-era control did not retain the selected enum.")
        if name == "founding_draft":
            require("Population: 1000" in shot.get("visible_controls", []),
                    "Changing era discarded the original supported population.")

    facilities = mapping(report.get("civilian_facilities"), "actual generated civilian facilities")
    replies = mapping(report.get("civilian_terminal_replies"), "actual private civilian menus")
    require(len(facilities) == 2, "Expected the two bounded civilian facility observations.")
    for name in ("hospital", "supermarket"):
        reply = mapping(replies.get(name), name + " private native response")
        facility_id = reply.get("facility")
        require(type(facility_id) is str and facility_id in facilities and reply.get("actual_use_item_packet") is True,
                "Missing authenticated native civilian lectern interaction: " + name)
        integer(reply.get("rows"), 1, 128, name + " native menu rows")
        facility = mapping(facilities[facility_id], name + " generated blocks")
        require(facility.get("kind") == name.upper() and facility.get("generated") is True,
                "Selected ordinary civilian building is missing.")
        digest(facility.get("sha256"), name + " actual blocks")
        integer(facility.get("blocks"), 1, 262144, name + " bounded block scan")
        palette = mapping(facility.get("palette"), name + " actual block palette")
        require(4 <= len(palette) <= 1024 and palette.get("minecraft:lectern", 0) > 0,
                "Civilian building lacks real construction and its native counter.")
        require(shots[name + "_world"].get("facility") == facility_id
                and shots[name + "_terminal"].get("facility") == facility_id,
                "Native service response and actual rendered facility differ.")
        verify_facility_view(shots[name + "_world"], facility, name + " world")
        if name == "hospital":
            verify_facility_view(shots["hospital_rejoined"], facility, "rejoined hospital")
            require(facility.get("reopened_verified") is True and shots["hospital_rejoined"].get("facility") == facility_id,
                    "Actual civilian blocks were not checked after native save/reopen.")
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--collect-only", action="store_true")
    parser.add_argument("--evidence", type=Path, default=EVIDENCE)
    parser.add_argument("--expected-source")
    parser.add_argument("--era", choices=ERAS, default="FIRST_AWAKENING")
    args = parser.parse_args()
    if args.collect_only:
        collect_client_diagnostics(CLIENT, args.evidence)
        return
    report = verify(args.evidence, args.expected_source, args.era)
    print("Accepted actual fresh-world " + args.era + " creation, 1000 native founders, civilian services and save/reopen at " + report["source_commit"])


if __name__ == "__main__":
    main()
