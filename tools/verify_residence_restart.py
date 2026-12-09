"""Read actual stopped native owners for a two-JVM declared residence reopening.

This qualifies the original household/bed/container component at ordinary native
20 TPS, including automatic shutdown with the original bodies still asleep. It
does not qualify natural building generation, a walking journey or an unclean
crash. Synthetic unit inputs exercise this reader, never gameplay.
"""
from __future__ import annotations
import argparse
from datetime import datetime
import hashlib
import json
import math
import os
from pathlib import Path
import uuid
from verify_development_restart import (ROOT, SHA, bounded, digest, exact_uuid, hashes,
                                        integer, require, verify_manifest as original_manifest)
from verify_confirmed_cargo_restart import nbt, native_uuid, region_chunk

STAGES = ("checkpoint", "resume")
OBSERVER_PROPERTIES = ["-Dhuntersgates.developmentRestart=false", "-Dhuntersgates.workshopRestart=false",
                       "-Dhuntersgates.repairRestart=false", "-Dhuntersgates.confirmedCargoRestart=false",
                       "-Dhuntersgates.residenceRestart=true"]
PHASE_TICKS, STABLE_TICKS = 240, 20
TEMPLATE = "modern_furnished_v6_households"
FACILITY = "f/0/0/apartment/0"
OWNER_FILES = {"society_file": "data/hunter_society.dat", "infrastructure_file": "data/huntersgates_infrastructure.dat"}
OWNER_KEYS = ("infrastructure", "initialCapital", "externalInflow", "externalOutflow", "publicFunds",
              "properties", "households", "businesses", "density", "civilians")
LAYOUTS = ((4, 4, 11, 11, 5, 7, 10, 10), (19, 4, 23, 11, 19, 7, 23, 10),
           (4, 19, 11, 27, 5, 22, 10, 25), (19, 19, 27, 27, 20, 22, 26, 25))


def verify_manifest(path: Path, repository: Path | None = None) -> dict:
    result = original_manifest(path, repository)
    row = json.loads(bounded(path, 16 * 1024 * 1024))
    for suffix in ("NativeSocietyResidenceRestartGameTests.java", "ResidenceRestartServer.java",
                   "NativeSocietyResidenceGameTests.java", "ResidentialFixtures.java", "CityResidenceActivity.java",
                   "CityCivilianSleepMixin.java", "run_residence_restart.py", "verify_residence_restart.py",
                   "test_residence_restart_evidence.py"):
        require(any(key.endswith("/" + suffix) for key in row["source_files"]), "Source manifest omits " + suffix)
    for suffix in ("NativeSocietyResidenceRestartGameTests.class", "ResidenceRestartServer.class", "CityResidenceActivity.class"):
        require(any(key.endswith("/" + suffix) for key in row["compiled_files"]), "Residence acceptance was not compiled: " + suffix)
    return result


def identity(key: str) -> str:
    return str(uuid.UUID(bytes=hashlib.md5(("huntersgates:citylife:" + key).encode("utf-8")).digest(), version=3))


def vector(value: object, integral: bool = False) -> list:
    require(type(value) is list and len(value) == 3 and all(type(v) in ((int,) if integral else (int, float))
            and math.isfinite(v) for v in value), "Malformed original native position")
    require(-2_000_000 <= value[0] <= 2_000_000 and -64 <= value[1] < 4096 and -2_000_000 <= value[2] <= 2_000_000,
            "Original residence position is outside the declared component")
    return value


def native_owners(city: dict) -> dict:
    require(type(city) is dict and all(key in city for key in OWNER_KEYS), "Missing original CityLife owner fields")
    result = {key: city[key] for key in OWNER_KEYS if key != "civilians"}
    require(type(city["civilians"]) is list and all(type(row) is dict for row in city["civilians"]), "Malformed original population")
    result["civilians"] = [{key: value for key, value in row.items() if key not in ("position", "lastRoutineSlot")}
                           for row in city["civilians"]]
    return result


def owners(value: object, plan: str) -> dict:
    require(type(value) is dict and set(value) == set(OWNER_KEYS) and value["infrastructure"] == plan,
            "Original household/account owner envelope is incomplete")
    integer(value, "initialCapital", 1_000_000, 1_000_000); integer(value, "externalInflow", 0, 0); integer(value, "externalOutflow", 0, 0)
    integer(value, "density", 24, 24)
    funds = value["publicFunds"]
    require(type(funds) is list and len(funds) == 1 and type(funds[0]) is dict and set(funds[0]) == {"country", "amount"}
            and value["businesses"] == [], "Original public/provider account changed")
    integer(funds[0], "country", 0, 0); integer(funds[0], "amount", 995_200, 995_200)
    families, people, properties = value["households"], value["civilians"], value["properties"]
    require(type(families) is list and len(families) == 12 and type(people) is list and len(people) == 24
            and type(properties) is list and len(properties) == 1, "Original twelve-household cohort is missing or duplicated")
    require(all(type(row) is dict for row in [*families, *people, *properties]), "Malformed original household, person or property record")
    expected = {identity(f"civilian:{FACILITY}:{unit}:{member}") for unit in range(12) for member in range(2)}
    require({p.get("id") for p in people} == expected, "Canonical original person UUIDs changed")
    expected_families = [{"id": identity(f"household:{FACILITY}:{unit}"), "home": FACILITY,
                          "members": [identity(f"civilian:{FACILITY}:{unit}:{member}") for member in range(2)]} for unit in range(12)]
    require(families == expected_families, "Original household order, membership or home changed")
    membership = {p: h["id"] for h in families for p in h["members"]}
    for person in people:
        require(person.get("household") == membership[person["id"]] and person.get("home") == person.get("location") == FACILITY
                and person.get("destination") == person.get("workplace") == "" and person.get("routine") == "HOME"
                and "trip" not in person, "Resident is not at its actual original household home")
        integer(person, "gold", 200, 200); integer(person, "health", 20, 20)
        integer(person, "country", 0, 0); integer(person, "city", 0, 0)
    property = properties[0]
    require(property.get("id") == FACILITY and property.get("kind") == "APARTMENT" and property.get("locked") is True
            and property.get("listed") is False and property.get("owner") == {"kind": "CIVILIAN", "id": expected_families[0]["members"][0]}
            and type(property.get("guests")) is list and len(property["guests"]) == 24 and set(property["guests"]) == expected,
            "Original deed, lock or native household access changed")
    return value


def baseline(value: object) -> dict:
    require(type(value) is dict and set(value) == {"facility", "plan", "template", "money", "owners", "assignments", "initial_day"},
            "Missing original residence baseline")
    require(value["facility"] == FACILITY and value["template"] == TEMPLATE and SHA.fullmatch(str(value["plan"])), "Wrong frozen v6 residence policy")
    integer(value, "money", 1_000_000, 1_000_000); integer(value, "initial_day", 18_000, 18_000); owners(value["owners"], value["plan"])
    rows = value["assignments"]; require(type(rows) is list and len(rows) == 24 and all(type(row) is dict for row in rows), "Each original adult needs exactly one real native bed")
    people = {p["id"] for p in value["owners"]["civilians"]}
    require({r.get("person") for r in rows} == people and len({tuple(vector(r.get("bed"), True)) for r in rows}) == 24,
            "Duplicate or foreign bed/person assignment")
    units = {}
    for row in rows:
        require(type(row) is dict and set(row) == {"person", "household", "unit", "bed", "storage", "room"}, "Malformed native household assignment")
        unit = integer(row, "unit", 0, 11); require(row["household"] == identity(f"household:{FACILITY}:{unit}"), "Assignment household identity changed")
        members = [identity(f"civilian:{FACILITY}:{unit}:{member}") for member in range(2)]
        require(row["person"] in members, "Bed does not belong to the original household member")
        room = row["room"]; require(type(room) is list and len(room) == 6 and all(type(n) is int for n in room), "Missing original unit room bounds")
        require(type(row["storage"]) is list and len(row["storage"]) == 1, "One original shared native barrel per household is required")
        vector(row["storage"][0], True)
        bounds = LAYOUTS[unit % 4]; x = room[0] - bounds[0]; z = room[2] - bounds[1]; y = 81 + unit // 4 * 5
        require(room == [x + bounds[0], y, z + bounds[1], x + bounds[2], y + 3, z + bounds[3]]
                and row["bed"] == [x + bounds[4] + members.index(row["person"]) * 3, y, z + bounds[5]]
                and row["storage"] == [[x + bounds[6], y, z + bounds[7]]], "Saved assignment does not match the declared v6 native fixtures")
        units.setdefault(unit, set()).add((x, z))
    require(set(units) == set(range(12)) and len(set().union(*units.values())) == 1, "Residence units no longer share their original footprint")
    return value


def state(value: object, base: dict, sleeping: bool) -> dict:
    require(type(value) is dict, "Missing observed native residence state")
    for key, count in (("people", 24), ("households", 12), ("money", 1_000_000),
                       ("occupied_beds", 24 if sleeping else 0), ("reserved_beds", 24 if sleeping else 0)):
        integer(value, key, count, count)
    integer(value, "tick", 0, 2**63 - 1); integer(value, "day", 18_000, 23_999)
    bodies = value.get("bodies"); require(type(bodies) is list and len(bodies) == (24 if sleeping else 0), "Actual native body count differs from its original cohort")
    if sleeping:
        assignments = {r["person"]: r for r in base["assignments"]}
        require({b.get("id") for b in bodies} == set(assignments), "Native bodies do not retain the canonical Society UUIDs")
        for body in bodies:
            integer(body, "tick_count", 1, PHASE_TICKS)
            require(body.get("sleeping") is True and body.get("bed") == assignments[body["id"]]["bed"]
                    and type(body.get("health")) in (int, float) and body["health"] == 20, "Resident is not physically sleeping in its own native bed")
            pos = vector(body.get("position")); bed = body["bed"]
            # Pinned 1.21.1 BedBlock's native top is 9/16; LivingEntity starts
            # sleeping at 11/16, then ordinary gravity/collision can settle it.
            # Keep the body over its exact assigned head, allowing native drift
            # inside that block rather than requiring its one-time start pose.
            epsilon = 1e-6
            require(bed[0] - epsilon <= pos[0] <= bed[0] + 1 + epsilon
                    and bed[2] - epsilon <= pos[2] <= bed[2] + 1 + epsilon
                    and bed[1] + 9 / 16 - epsilon <= pos[1] <= bed[1] + 11 / 16 + epsilon,
                    "Native sleeping body is outside its assigned head or native bed height envelope")
    return value


def moment(value: object) -> datetime:
    require(type(value) is str, "Missing actual process chronology")
    result = datetime.fromisoformat(value.replace("Z", "+00:00")); require(result.tzinfo is not None, "Process time lacks a timezone"); return result


def native_shutdown(row: dict, base: dict) -> None:
    """Require actual native leave/unload entry, never fixture wake/discard."""
    stop = row["saved_time"]; assignments = {a["person"]: a for a in base["assignments"]}
    require(row.get("retirement_owner") == "native_shutdown_drain" and row.get("stop_requested_while_all_sleeping") is True,
            "Only automatic native shutdown of the original sleeping cohort qualifies")
    integer(row, "explicit_view_discards", 0, 0); integer(row, "stop_requested_tick", stop, stop)
    leaves = row.get("native_leaves")
    require(type(leaves) is dict and set(leaves) == set(assignments), "Missing or duplicate original native sleeper leave observations")
    for person, value in leaves.items():
        require(type(value) is dict and set(value) == {"tick", "sleeping", "bed", "registered", "removed", "head_occupied", "foot_occupied", "home", "health"},
                "Malformed original native visibility-loss observation")
        integer(value, "tick", stop, stop)
        require(value["sleeping"] is True and value["registered"] is True and value["removed"] is False
                and value["head_occupied"] is True and value["foot_occupied"] is True
                and value["bed"] == value["home"] == assignments[person]["bed"]
                and type(value["health"]) in (int, float) and value["health"] == 20,
                "Resident was woken, discarded or detached before the actual native shutdown leave callback")
    removed = row.get("native_removals")
    require(type(removed) is dict and set(removed) == set(assignments) and set(removed.values()) == {"UNLOADED_TO_CHUNK"},
            "The original native section owner did not retire every original body")
    unloads = row.get("native_chunk_unloads")
    require(type(unloads) is list and len(unloads) == 16 and all(type(value) is dict for value in unloads),
            "Each original native terrain chunk requires its actual pre-save unload observation")
    expected_chunks = {tuple(p) for p in row["chunks"]}; seen = set()
    for value in unloads:
        require(set(value) == {"chunk", "tick", "original_chunk", "beds"}, "Malformed native terrain unload observation")
        position = value["chunk"]
        require(type(position) is list and len(position) == 2 and all(type(v) is int for v in position)
                and tuple(position) in expected_chunks and tuple(position) not in seen and value["original_chunk"] is True,
                "A native unload replaced or duplicated the original resident chunk")
        seen.add(tuple(position)); integer(value, "tick", stop, stop)
        expected = {tuple(a["bed"]) for a in assignments.values() if [a["bed"][0] // 16, a["bed"][2] // 16] == position}
        beds = value["beds"]
        require(type(beds) is list and len(beds) == len(expected) and all(type(bed) is dict for bed in beds),
                "Missing actual bed release before the original native terrain save")
        found = set()
        for bed in beds:
            require(set(bed) == {"head", "head_occupied", "foot_occupied", "free_tickets"}, "Malformed original pre-save bed release")
            head = tuple(vector(bed["head"], True))
            require(head in expected and head not in found and bed["head_occupied"] is False and bed["foot_occupied"] is False,
                    "Native shutdown did not release both original bed halves before terrain saving")
            integer(bed, "free_tickets", 1, 1); found.add(head)
        require(found == expected, "Original native bed release coverage changed")
    require(seen == expected_chunks, "Some original native terrain was not observed unloading")


def verify_pair(checkpoint: dict, resume: dict, host: dict) -> dict:
    require(type(checkpoint) is dict and type(resume) is dict and type(host) is dict, "Both actual native JVM receipts are required")
    run = exact_uuid(host.get("run")); base = baseline(checkpoint.get("baseline")); require(resume.get("baseline") == base, "Original residence owners changed on reopen")
    require(host.get("schema") == 1 and host.get("source_mode") == "exact_committed" and type(host.get("source")) is str
            and len(host["source"]) == 40 and all(c in "0123456789abcdef" for c in host["source"]), "Missing exact frozen source")
    require(host.get("observer_properties") == OBSERVER_PROPERTIES and host.get("phase_tick_limit") == PHASE_TICKS
            and host.get("stable_tick_limit") == STABLE_TICKS, "Observer selection or original tick bounds changed")
    people = {r["person"] for r in base["assignments"]}
    for stage, row, status in (("checkpoint", checkpoint, "checkpoint_saved"), ("resume", resume, "passed")):
        require(row.get("schema") == 1 and row.get("stage") == stage and row.get("run") == run and row.get("status") == status
                and row.get("native_stop_returned") is True, "Only a successful normal native stop qualifies: " + stage)
        for key, expected in (("tick_rate", 20), ("native_seed", 606), ("phase_tick_limit", PHASE_TICKS),
                              ("stable_tick_limit", STABLE_TICKS), ("native_views_retired", 24)):
            integer(row, key, expected, expected)
        pid = integer(row, "pid", 1, 2**63 - 1)
        require(host.get(stage + "_pid") == pid and type(host.get(stage + "_exit")) is int and host[stage + "_exit"] == 0
                and host.get(stage + "_timed_out") is False, "Actual native JVM did not exit normally")
        require(moment(row.get("process_started")) <= moment(row.get("finished")), "Reversed native process chronology")
        require(type(row.get("world")) is str and Path(row["world"]).is_absolute() and Path(row["world"]).name == "native-world", "Wrong isolated native world")
        exact_uuid(row.get("observer")); require(SHA.fullmatch(str(row.get("witness_sha256", ""))), "Missing immutable stopped witness")
        start = integer(row, "prepared_tick", 0, 2**63 - 1); integer(row, "boot_time", 0, start)
        stop = integer(row, "saved_time", start, start + PHASE_TICKS - 1)
        settled = integer(row, "all_sleeping_tick", start, stop - STABLE_TICKS)
        integer(row, "stable_sleep_ticks", STABLE_TICKS, STABLE_TICKS)
        require(stop - settled == STABLE_TICKS, "Missing unchanged twenty-tick native occupation interval")
        asleep = state(row.get("sleeping_observation"), base, True); before = state(row.get("before_retirement"), base, True)
        after = state(row.get("after_retirement"), base, False)
        require(asleep["tick"] == settled and before["tick"] == after["tick"] == stop and before["day"] == after["day"] == row.get("saved_day")
                and before["day"] - asleep["day"] == STABLE_TICKS, "Native body/bed retirement or observation clock is inconsistent")
        for key in ("native_bed_occupation_released", "native_poi_tickets_released"): require(row.get(key) is True, "Missing original native release: " + key)
        publications = row.get("publications"); require(type(publications) is dict and set(publications) == people, "Each original person requires one actual native publication")
        require(all(type(tick) is int and start <= tick <= settled for tick in publications.values()), "Publication lies outside its original observation")
        for body in before["bodies"]:
            first = next(b for b in asleep["bodies"] if b["id"] == body["id"])
            require(body["tick_count"] - first["tick_count"] == STABLE_TICKS, "Resident body did not remain in ordinary native ticking")
        files = hashes(row.get("owner_sha256"), 6)
        require(len(files) <= 256 and "level.dat" in files and "data/chunks.dat" in files
                and "playerdata/" + row["observer"] + ".dat" in files, "Original native level/tickets/playerdata files are missing")
        for key, path in OWNER_FILES.items(): require(row.get(key) == path and path in files, "Wrong original SavedData owner: " + key)
        chunks = row.get("chunks"); require(type(chunks) is list and len(chunks) == 16
                and all(type(p) is list and len(p) == 2 and all(type(v) is int for v in p) for p in chunks)
                and len({tuple(p) for p in chunks}) == 16, "Exactly sixteen original retained native chunks are required")
        xs, zs = {p[0] for p in chunks}, {p[1] for p in chunks}
        require(len(xs) == len(zs) == 4 and max(xs) - min(xs) == max(zs) - min(zs) == 3, "Native residence neighborhood changed")
        for x, z in chunks:
            require(f"region/r.{x // 32}.{z // 32}.mca" in files and f"poi/r.{x // 32}.{z // 32}.mca" in files,
                    "Original residence region and bed-POI bytes must be bound")
        native_shutdown(row, base)
    require(checkpoint["world"] == resume["world"] and checkpoint["pid"] != resume["pid"]
            and checkpoint["process_started"] != resume["process_started"], "Same-process memory reload is not a native restart")
    require(moment(resume["process_started"]) >= moment(checkpoint["finished"]), "Resume began before the previous native stop returned")
    require(resume["boot_time"] == checkpoint["saved_time"] and resume["prepared_tick"] == resume["boot_time"]
            and resume["saved_day"] - checkpoint["saved_day"] == resume["saved_time"] - resume["boot_time"]
            and checkpoint["saved_day"] - base["initial_day"] == checkpoint["saved_time"] - checkpoint["prepared_tick"],
            "An observed native clock changed after the one explicit fresh fixture night")
    require(resume.get("previous_witness_sha256") == checkpoint["witness_sha256"] and host.get("before_resume_owner_sha256") == checkpoint["owner_sha256"],
            "Resume did not retain the original stopped native bytes")
    require(resume["chunks"] == checkpoint["chunks"] and resume["observer"] == checkpoint["observer"], "Saved native observer or neighborhood changed")
    for key in ("exact_saved_citylife_loaded", "exact_saved_infrastructure_loaded", "original_forced_chunks_loaded", "native_playerdata_loaded",
                "original_bodies_absent", "exact_native_barrels_loaded", "native_bed_occupation_loaded_free", "native_poi_tickets_loaded_free", "native_entity_chunks_ready"):
        require(resume.get(key) is True, "Missing actual native reopen observation: " + key)
    integer(checkpoint, "fresh_fixture_constructions", 1, 1); integer(checkpoint, "fresh_night_changes", 1, 1)
    for key in ("resume_fixture_constructions", "resume_chunk_tickets_added", "resume_item_assignments", "resume_population_assignments", "resume_night_changes"):
        integer(resume, key, 0, 0)
    bound = integer(resume, "component_bound_tick", resume["boot_time"], resume["all_sleeping_tick"])
    require(all(tick > bound for tick in resume["publications"].values()), "Native view existed before the original saved component was admitted")
    return {"run": run, "source": host["source"], "new_jvm": True, "same_world": True, "normal_saved_stop": True,
            "automatic_shutdown_of_sleepers": True,
            "households": 12, "canonical_people": 24, "native_beds": 24, "native_barrels": 12, "money": 1_000_000,
            "transient_views_retired_each_phase": 24, "stable_native_sleep_ticks_each_phase": STABLE_TICKS,
            "natural_generation": False, "walking_journey": False, "crash_atomicity": False}


def chunk_key(x: int, z: int) -> int:
    result = (x & 0xFFFFFFFF) | ((z & 0xFFFFFFFF) << 32)
    return result if result < 2**63 else result - 2**64


def block_state(chunk: dict, pos: list) -> dict:
    """Decode the native 1.21 fixed-width, nonstraddling section palette."""
    x, y, z = vector(pos, True)
    sections = chunk.get("sections"); require(type(sections) is list and len(sections) <= 256
                                             and all(type(section) is dict for section in sections), "Missing native section palette")
    selected = [s for s in sections if s.get("Y") == y // 16]; require(len(selected) == 1, "Missing or duplicate native bed section")
    states = selected[0].get("block_states", {}); palette = states.get("palette")
    require(type(palette) is list and 1 <= len(palette) <= 4096 and all(type(p) is dict and type(p.get("Name")) is str for p in palette), "Invalid native block palette")
    if len(palette) == 1:
        require(not states.get("data"), "Singleton native palette contains unexpected packed data"); return palette[0]
    bits = max(4, (len(palette) - 1).bit_length()); per_word = 64 // bits; data = states.get("data")
    require(type(data) is list and len(data) == (4096 + per_word - 1) // per_word
            and all(type(word) is int and -(2**63) <= word < 2**63 for word in data), "Truncated or malformed native palette words")
    index = (y & 15) * 256 + (z & 15) * 16 + (x & 15)
    entry = ((data[index // per_word] & ((1 << 64) - 1)) >> ((index % per_word) * bits)) & ((1 << bits) - 1)
    require(entry < len(palette), "Native palette index exceeds its original section"); return palette[entry]


def infrastructure(value: object, base: dict) -> dict:
    require(type(value) is dict and value.get("schema") == 2 and value.get("seed") == 7 and value.get("geometry") == "a" * 64
            and value.get("roads") == "b" * 64 and value.get("fingerprint") == base["plan"]
            and value.get("omissions") == value.get("coasts") == value.get("islands") == [], "Original declared infrastructure envelope changed")
    facilities = value.get("facilities"); require(type(facilities) is list and len(facilities) == 1, "Exactly the original declared apartment is required")
    f = facilities[0]; require(f.get("id") == FACILITY and f.get("kind") == "APARTMENT" and f.get("template") == TEMPLATE
                            and f.get("country") == f.get("city") == 0 and f.get("y") == 80 and f.get("facing") == "NORTH", "Original native residence identity/policy changed")
    x, z = f.get("min_x"), f.get("min_z"); require(type(x) is int and type(z) is int and x % 16 == z % 16 == 0
                                               and f.get("max_x") == x + 31 and f.get("max_z") == z + 31, "Original native apartment footprint changed")
    rooms = [{"kind": "reception", "min_x": x + 3, "min_y": 81, "min_z": z + 3, "max_x": x + 10, "max_y": 84, "max_z": z + 10}]
    rooms += [{"kind": "residence", "min_x": x + 3, "min_y": 81 + floor * 5, "min_z": z + 3,
               "max_x": x + 28, "max_y": 84 + floor * 5, "max_z": z + 28} for floor in range(3)]
    require(f.get("rooms") == rooms, "Native saved residence/reception room bounds changed")
    require(type(value.get("completed")) is list and len(value["completed"]) == 4
            and set(value["completed"]) == {chunk_key(cx, cz) for cx in range(x // 16, x // 16 + 2) for cz in range(z // 16, z // 16 + 2)},
            "Original component completion receipts changed")
    for row in base["assignments"]:
        layout = LAYOUTS[row["unit"] % 4]; require(row["room"][0] == x + layout[0] and row["room"][2] == z + layout[1], "Saved native rooms disagree with the declared assignments")
    return f


def verify_native(case: Path, row: dict, prior: bool) -> dict:
    root = case / ("checkpoint-native-files" if prior else "native-world"); base = baseline(row["baseline"])
    witness = nbt(case / (row["stage"] + ".nbt"))
    require(witness.get("run") == row["run"] and witness.get("stage") == row["stage"] and witness.get("seed") == 606
            and witness.get("saved_time") == row["saved_time"] and witness.get("saved_day") == row["saved_day"]
            and json.loads(witness["baseline_json"]) == base, "Stopped compressed witness does not match its actual process receipt")
    files = hashes(row["owner_sha256"], 6)
    for relative, checksum in files.items():
        path = root / relative; require(path.resolve().is_relative_to(root.resolve()) and digest(path) == checksum, "Actual native owner bytes changed: " + relative)
    level = nbt(root / "level.dat").get("Data", {})
    require(level.get("Time") == row["saved_time"] and level.get("DayTime") == row["saved_day"]
            and level.get("WorldGenSettings", {}).get("seed") == 606, "Actual native level seed or clocks changed")
    forced = nbt(root / "data/chunks.dat")["data"]["Forced"]
    require(type(forced) is list and len(forced) == len(set(forced)) and set(forced) == set(witness["all_forced_chunks"]), "Original saved forced-ticket owner changed")
    required = {chunk_key(x, z) for x, z in row["chunks"]}
    require(len(witness["chunks"]) == len(required) == 16 and set(witness["chunks"]) == required and required <= set(forced), "Original sixteen retained chunk tickets changed")
    for key, path in OWNER_FILES.items(): require(row.get(key) == path and path in files, "Wrong original SavedData file")
    services = nbt(root / row["society_file"])["data"]["huntersgates_society_services"]
    saved_infrastructure = nbt(root / row["infrastructure_file"])["data"]
    require(services == witness["services"] and saved_infrastructure == witness["infrastructure"], "Witness does not contain the actual native saved owners")
    city = json.loads(services["citylife"]); require(native_owners(city) == base["owners"], "Actual saved native population, homes or accounts changed")
    facility = infrastructure(saved_infrastructure, base)
    required_neighborhood = {chunk_key(x, z) for x in range(facility["min_x"] // 16 - 1, facility["min_x"] // 16 + 3)
                             for z in range(facility["min_z"] // 16 - 1, facility["min_z"] // 16 + 3)}
    require(required == required_neighborhood, "Native residence tickets do not describe its own exact neighborhood")
    cache = {}
    def chunk_at(pos):
        x, _, z = vector(pos, True); cx, cz = x // 16, z // 16; name = f"region/r.{cx // 32}.{cz // 32}.mca"
        require(name in files and chunk_key(cx, cz) in required, "Native residence block lies outside bound native files")
        if (cx, cz) not in cache: cache[cx, cz] = region_chunk(root / name, cx, cz)
        chunk = cache[cx, cz]; require(type(chunk) is dict and chunk.get("xPos") == cx and chunk.get("zPos") == cz, "Wrong actual native residence chunk")
        return chunk
    barrel_witness = witness.get("barrels"); require(type(barrel_witness) is dict and set(barrel_witness) == {str(i) for i in range(12)}, "Twelve original native barrels are required")
    paper_count = 0
    for unit in range(12):
        assignment = next(r for r in base["assignments"] if r["unit"] == unit); pos = assignment["storage"][0]
        records = [b for b in chunk_at(pos).get("block_entities", []) if [b.get(k) for k in ("x", "y", "z")] == pos]
        require(len(records) == 1 and type(records[0].get("keepPacked")) is int and records[0]["keepPacked"] == 0, "Original household native block entity is missing or packed")
        actual = {key: value for key, value in records[0].items() if key != "keepPacked"}
        require(actual == barrel_witness[str(unit)] and actual.get("id") == "minecraft:barrel", "Native barrel/components differ from the stopped original")
        require(block_state(chunk_at(pos), pos).get("Name") == "minecraft:barrel", "Block entity has no actual native barrel block")
        items = actual.get("Items", []); require(type(items) is list and len(items) == (1 if unit == 0 else 0), "Native storage gained or lost its original exact items")
        if items:
            item = items[0]; require(item.get("Slot") == 0 and item.get("id") == "minecraft:paper" and type(item.get("count")) is int and item["count"] == 3, "Original finite household item count changed")
            components = item.get("components"); require(type(components) is dict and set(components) == {"minecraft:custom_name", "minecraft:custom_data"}, "Original native item components changed")
            name = json.loads(components["minecraft:custom_name"]); expected = "Residence restart " + row["run"]
            require(name == expected or name == {"text": expected}, "Original native custom item name changed")
            data = components["minecraft:custom_data"]
            require(type(data) is dict and set(data) == {"run", "household"} and data["run"] == row["run"]
                    and native_uuid(data["household"]) == identity(f"household:{FACILITY}:0"), "Original item component household/run provenance changed")
            paper_count += item["count"]
    beds = witness.get("beds"); require(type(beds) is dict and len(beds) == 48, "Both native halves of all twenty-four original beds are required")
    expected_beds = {(r["bed"][0], r["bed"][1], r["bed"][2] - offset): "head" if offset == 0 else "foot" for r in base["assignments"] for offset in (0, 1)}
    found = set()
    for key, bed in beds.items():
        pos = [bed.get(k) for k in ("x", "y", "z")]; vector(pos, True); coordinate = tuple(pos)
        require(key == ", ".join(map(str, pos)) and coordinate in expected_beds and coordinate not in found, "Foreign or duplicate stopped bed half")
        found.add(coordinate); expected = {"Name": "minecraft:light_blue_bed", "Properties": {"facing": "south", "occupied": "false", "part": expected_beds[coordinate]}}
        require(bed.get("state") == expected and block_state(chunk_at(pos), pos) == expected, "Actual native bed state was not released and saved")
    require(found == set(expected_beds), "Original native bed geometry changed")
    poi_chunks = {}
    for assignment in base["assignments"]:
        head = assignment["bed"]; x, y, z = head; cx, cz = x // 16, z // 16
        name = f"poi/r.{cx // 32}.{cz // 32}.mca"; require(name in files, "Actual native bed POI owner is missing")
        if (cx, cz) not in poi_chunks: poi_chunks[cx, cz] = region_chunk(root / name, cx, cz)
        chunk = poi_chunks[cx, cz]; require(type(chunk) is dict and type(chunk.get("Sections")) is dict, "Missing actual native bed POI section")
        section = chunk["Sections"].get(str(y // 16)); require(type(section) is dict and type(section.get("Valid")) is int
                and section["Valid"] == 1 and type(section.get("Records")) is list, "Native bed POI section is missing or invalid")
        records = [record for record in section["Records"] if record.get("pos") == head]
        require(len(records) == 1 and records[0].get("type") == "minecraft:home" and type(records[0].get("free_tickets")) is int
                and records[0]["free_tickets"] == 1, "Actual saved original bed POI ticket was not released")
    observer = witness["observer"]; player = nbt(root / ("playerdata/" + row["observer"] + ".dat"))
    require(native_uuid(observer["id"]) == native_uuid(player["UUID"]) == row["observer"] and player["playerGameType"] == observer["mode"] == 1
            and player["Pos"] == [observer[k] for k in ("x", "y", "z")], "Original native observer playerdata changed")
    require(not any(item.get("id") == "minecraft:paper" for item in player.get("Inventory", [])), "Observer collected the original household contents")
    people = {r["person"] for r in base["assignments"]}; native_entities = []
    for x, z in row["chunks"]:
        name = f"entities/r.{x // 32}.{z // 32}.mca"
        if name not in files:
            require(not (root / name).exists(), "Unbound original native entity region"); continue
        chunk = region_chunk(root / name, x, z)
        if chunk is not None:
            require(chunk.get("Position") == [x, z] and type(chunk.get("Entities")) is list, "Wrong actual native entity chunk")
            native_entities.extend(chunk["Entities"])
    seen = 0
    while native_entities:
        entity = native_entities.pop(); seen += 1; require(seen <= 100_000 and type(entity) is dict, "Unbounded or malformed native entity evidence")
        if "UUID" in entity: require(native_uuid(entity["UUID"]) not in people, "Transient original civilian body was persisted or duplicated")
        passengers = entity.get("Passengers", []); require(type(passengers) is list, "Malformed saved native passengers"); native_entities.extend(passengers)
    return {"native_owner_files": len(files), "native_barrels": 12, "native_component_papers": paper_count,
            "native_released_bed_halves": 48, "native_released_home_tickets": 24, "native_saved_civilian_bodies": 0,
            "native_playerdata": True, "native_v6_rooms": True}


def verify_run(path: Path, source: str | None = None) -> dict:
    host = json.loads(bounded(path)); require(host.get("status") == "passed", "Both actual normal native processes did not finish")
    if source is not None: require(host.get("source") == source, "Wrong exact committed source")
    root = path.parent; case = root / "native-case"
    checkpoint, resume = [json.loads(bounded(case / (stage + "-result.json"))) for stage in STAGES]
    require((case / "native-world").resolve() == Path(checkpoint.get("world", "")).resolve(), "Receipt belongs to another actual world")
    require(bounded(case / "residence-restart-run.marker").decode("ascii").strip() == host.get("run"), "Original residence run marker changed")
    manifest = verify_manifest(root / "prepared-source.json"); require(manifest["sha256"] == host.get("prepared_manifest_sha256"), "Prepared source/class evidence changed")
    config = json.loads(bounded(root / "prepared-source.json", 16 * 1024 * 1024))["launch"]
    for key, name in (("vm_file", "launch-vm-args.txt"), ("program_file", "launch-program-args.txt")):
        candidates = [v for k, v in config["argument_files_sha256"].items() if Path(k).name == Path(config[key]).name]
        require(len(candidates) == 1 and digest(root / name) == candidates[0], "Canonical original launch arguments changed")
    classpath = os.pathsep.join(config["classpath"])
    require(bounded(root / "launch-classpath-args.txt").decode() == '-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n', "Prepared native classpath changed")
    for row in (checkpoint, resume): require(digest(case / (row["stage"] + ".nbt")) == row.get("witness_sha256"), "Actual stopped witness bytes changed")
    result = verify_pair(checkpoint, resume, host)
    result["checkpoint"] = verify_native(case, checkpoint, True); result["resume"] = verify_native(case, resume, False); result["prepared"] = manifest
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__); parser.add_argument("host", type=Path); parser.add_argument("--source")
    args = parser.parse_args(); print(json.dumps(verify_run(args.host, args.source), indent=2))


if __name__ == "__main__": main()
