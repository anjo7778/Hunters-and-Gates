"""Verify a real original Food retirement / native-entity-save process cut.

This qualifies the declared completed-primary boundary in two dedicated JVMs.
It does not qualify interrupted file writes, power loss, legacy migration,
native death loot, animal attendance, or a generated regional freight journey.
"""
from __future__ import annotations

import argparse
from copy import deepcopy
from datetime import datetime, timedelta
import gzip
import json
import math
from pathlib import Path, PurePosixPath, PureWindowsPath
import re
import struct
import tempfile
import uuid
import xml.etree.ElementTree as ET
import zlib

from verify_native_parking_commission import parse_json, read_nbt, tag
from verify_city_food_restart import read_json, original_file, file_hashes, verify_level
from verify_workshop_restart import (PROFILE, ROOT, SHA, bounded, digest, exact_uuid,
                                     integer, require, verify_manifest)

CUT = "retired_food_before_entity_save"
SCENARIO = "prospective_livestock_original_owner_restart"
SCOPE = "optional_food_absent_custody_component"
FOOD = "data/huntersgates_food_economy.dat"
RECIPE = "huntersgates:herd_harvest"
XML_CASE = "huntersgates:food_livestock_restart_resume"
VM_RELATIVE = "addon/build/moddev/workshopRestartRunVmArgs.txt"
PROGRAM_RELATIVE = "addon/build/moddev/workshopRestartRunProgramArgs.txt"
JAVA_CLASSES = ("NativeSocietyFoodLivestockRestartGameTests", "FoodLivestockRestartServer")
REQUIRED_SOURCES = (
    *("addon/src/gameTest/java/com/huntersandgates/test/" + name + ".java" for name in JAVA_CLASSES),
    "tools/run_food_livestock_restart.py", "tools/verify_food_livestock_restart.py",
    "tests/test_food_livestock_restart.py", "tools/run_workshop_restart.py",
    "tools/verify_workshop_restart.py", "tools/run_city_food_restart.py",
    "tools/verify_city_food_restart.py", "tools/verify_native_parking_commission.py",
    *("addon/src/main/java/com/huntersandgates/food/" + name + ".java" for name in
      ("FoodRuntime", "FoodSavedData", "FoodLivestockCustody")),
    "addon/src/main/java/com/huntersandgates/food/world/FoodProductionSites.java",
)
WITNESSES = ("livestock-fixture.nbt", "livestock-before-food.dat", "livestock-cut-food.dat", "livestock-before-level.dat")


def launch_repository(config: dict):
    """Keep archived launch paths in their original platform and checkout."""
    declared = config.get("vm_file")
    require(type(declared) is str and declared and not any(c in declared for c in "\r\n\0"),
            "Missing original prepared VM path")
    kind = PureWindowsPath if PureWindowsPath(declared).is_absolute() else PurePosixPath
    vm = kind(declared)
    require(vm.is_absolute() and len(vm.parents) >= 4 and str(vm) == declared,
            "Prepared VM path must be canonical and absolute")
    repository = vm.parents[3]
    require(vm == repository / VM_RELATIVE and config.get("program_file") == str(repository / PROGRAM_RELATIVE),
            "Prepared launch paths do not name the original argument files in one checkout")
    return repository


def verify_prepared(path: Path, repository: Path | None = None) -> dict:
    result = verify_manifest(path, repository)
    row = read_json(path, 16 * 1024 * 1024)
    require(set(REQUIRED_SOURCES) <= row["source_files"].keys(), "Prepared inputs omit the livestock acceptance source")
    for name in (*JAVA_CLASSES, "FoodSavedData", "FoodLivestockCustody", "FoodProductionSites"):
        require(any(key.endswith("/" + name + ".class") for key in row["compiled_files"]),
                "Missing compiled livestock acceptance class: " + name)
    require(set(row["launch"]["argument_files_sha256"]) == {VM_RELATIVE, PROGRAM_RELATIVE},
            "Wrong original normal dedicated-server argument files")
    launch_repository(row["launch"])
    if repository is not None:
        for field, relative in (("vm_file", VM_RELATIVE), ("program_file", PROGRAM_RELATIVE)):
            require(Path(row["launch"][field]).resolve() == (repository / relative).resolve(),
                    "Prepared launcher points outside this checked source")
    return result


def timestamp(value: object) -> datetime:
    require(type(value) is str and "T" in value, "Missing original process timestamp")
    try:
        result = datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError as error:
        raise ValueError("Malformed original process timestamp") from error
    require(result.utcoffset() is not None, "Original process timestamp requires a timezone")
    return result


def verify_launch(root: Path, host: dict, row: dict, fault: dict, resume: dict, source: str) -> None:
    """Bind both recorded launches to the exact prepared inputs, even after retention."""
    config = read_json(root / "prepared-source.json", 16 * 1024 * 1024)["launch"]
    repository = launch_repository(config)
    windows = isinstance(repository, PureWindowsPath)
    for retained, relative in (("launch-vm-args.txt", VM_RELATIVE), ("launch-program-args.txt", PROGRAM_RELATIVE)):
        require(digest(original_file(root, retained)) == config["argument_files_sha256"][relative],
                "Retained launch arguments differ from their prepared manifest")
    classpath = (";" if windows else ":").join(config["classpath"])
    require(not any(c in classpath for c in "\r\n\0"), "Invalid prepared native classpath")
    expected_classpath = '-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n'
    if windows:
        expected_classpath = expected_classpath.replace("\n", "\r\n")
    require(bounded(original_file(root, "launch-classpath-args.txt")) == expected_classpath.encode("utf-8"),
            "Retained classpath differs from its complete prepared native dependency list")
    require(host.get("source") == source and host.get("source_mode") == "exact_committed",
            "Launch must use the exact committed source")
    java = host.get("java")
    require(type(java) is str and java and not any(c in java for c in "\r\n\0"), "Missing original Java executable")
    heap = integer(host, "heap_mib", 1024, 4096)
    integer(host, "timeout_seconds", 60, 600)
    run = exact_uuid(row.get("run"))
    require(run == fault.get("run") == resume.get("run"), "Host command uses a different native run")
    world_value = fault.get("world")
    require(type(world_value) is str and world_value == resume.get("world"), "Launch world changed across processes")
    world = type(repository)(world_value)
    require(world.is_absolute() and str(world) == world_value and world.name == "native-world"
            and world.parent.name == CUT, "Launch must reopen the original bounded case world")
    launch_root = world.parent.parent
    require(launch_root.parent == repository / "addon/build/workshop-restart/food-livestock-runs",
            "Original launch world is outside its prepared checkout")
    exact_uuid(launch_root.name)
    began, finished = timestamp(host.get("started")), timestamp(host.get("finished"))
    prior_finish = began
    for stage, native in (("fault", fault), ("resume", resume)):
        expected = [java, f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=256m",
                    "@" + str(launch_root / "launch-classpath-args.txt"), "@" + config["vm_file"],
                    *config["jvm_provider_arguments"], "-Dhuntersgates.workshopRestart=false",
                    "-Dhuntersgates.experimentalNativeWorkshops=false", "-Dhuntersgates.cityFoodRestart=false",
                    "-Dhuntersgates.cityFoodLocalPilot=false", "-Dhuntersgates.foodLivestockRestart=true",
                    "-Dhuntersgates.foodLivestockRestartStage=" + stage, "-Dhuntersgates.foodLivestockRestartCut=" + CUT,
                    "-Dhuntersgates.foodLivestockRestartRun=" + run, "-Dhuntersgates.roadHandlingSource=" + source,
                    config["main_class"], "@" + config["program_file"]]
        require(row.get(stage + "_command") == expected, "Recorded JVM command differs from its exact prepared launch")
        require(row.get(stage + "_jvm_environment_policy") == "canonical_argv_without_inherited_java_options",
                "Inherited Java options were not excluded from the canonical launch")
        removed = row.get(stage + "_removed_java_option_names")
        require(type(removed) is list and all(type(name) is str for name in removed)
                and len(set(removed)) == len(removed)
                and set(removed) <= {"JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS"},
                "Malformed inherited Java option removal receipt")
        start = timestamp(row.get(stage + "_host_started"))
        end = timestamp(row.get(stage + "_host_finished"))
        process_start = timestamp(native.get("process_started"))
        require(prior_finish <= start <= end <= finished, "Native process lifetimes overlap or escape the host run")
        # ProcessHandle start instants can be rounded down to the operating
        # system's process-clock granularity; host lifetimes themselves may not overlap.
        require(start - timedelta(seconds=1) <= process_start <= end,
                "Native process start is outside its recorded host launch")
        prior_finish = end


def members(values: object, count: int) -> set[str]:
    require(type(values) is list and len(values) == count, "Wrong bounded original animal identity count")
    result = {exact_uuid(value) for value in values}
    require(len(result) == count, "Duplicated original animal identity")
    return result


def chunk(value: object) -> tuple[int, int]:
    require(type(value) in (list, tuple) and len(value) == 2
            and all(type(n) is int and -1_875_000 <= n <= 1_875_000 for n in value), "Invalid original chunk identity")
    return tuple(value)


def nbt_uuid(value: object) -> str:
    require(type(value) is tuple and len(value) == 4 and all(type(n) is int for n in value), "Missing native UUID int array")
    return str(uuid.UUID(int=sum((n & 0xffffffff) << (96 - 32 * i) for i, n in enumerate(value))))


def read_entity_chunk(path: Path, coordinates: object) -> dict:
    """Read one original Anvil entry; never alter, restore or scan a world."""
    x, z = chunk(coordinates)
    require(path.name == f"r.{x // 32}.{z // 32}.mca", "Entity chunk belongs to a different native region")
    require(path.is_file() and not path.is_symlink(), "Missing original entity region")
    size = path.stat().st_size
    # RegionFile.write/flush can leave the last allocated sector partially
    # written. Padding is not the authority for a completed native entry;
    # require its declared payload bytes themselves to be present instead.
    require(8192 <= size <= 256 * 1024 * 1024, "Invalid bounded native region size")
    with path.open("rb") as stream:
        stream.seek(4 * ((x & 31) + (z & 31) * 32))
        location = stream.read(4); offset = int.from_bytes(location[:3], "big"); sectors = location[3]
        require(offset >= 2 and sectors > 0 and offset + sectors <= (size + 4095) // 4096
                and offset * 4096 + 5 <= size, "Missing or truncated native entity entry")
        stream.seek(offset * 4096)
        length = int.from_bytes(stream.read(4), "big")
        require(1 < length <= sectors * 4096 - 4 and offset * 4096 + 4 + length <= size,
                "Invalid or truncated native entity chunk length")
        compression = stream.read(1)[0]; encoded = stream.read(length - 1)
    require(compression in (1, 2, 3), "External or unsupported entity entry cannot qualify this bounded cut")
    limit = 8 * 1024 * 1024
    if compression == 3:
        raw = encoded
    else:
        inflater = zlib.decompressobj(31 if compression == 1 else zlib.MAX_WBITS)
        raw = inflater.decompress(encoded, limit + 1)
        require(inflater.eof and not inflater.unconsumed_tail and not inflater.unused_data,
                "Truncated, trailing or oversized compressed entity evidence")
    require(0 < len(raw) <= limit, "Unbounded native entity NBT")
    # Reuse the strict typed NBT reader on a temporary decompression product.
    # The original world and region are read-only; these bytes never enter it.
    with tempfile.TemporaryDirectory(prefix="hg-livestock-nbt-") as temporary:
        extracted = Path(temporary) / "entry.nbt"
        extracted.write_bytes(gzip.compress(raw, mtime=0))
        result = read_nbt(extracted, limit)
    require(tag(result, "Position", 11) == (x, z), "Native entity payload has a foreign chunk position")
    return result


def verify_old_native_body(directory: Path, row: dict) -> None:
    result = read_entity_chunk(original_file(directory, row["old_entity_region"]), row["old_chunk"])
    entities = tag(result, "Entities", 9)
    require(len(entities) <= 4096 and all(entry.kind == 10 for entry in entities), "Unbounded native entity list")
    matches = [entry.value for entry in entities
               if "UUID" in entry.value and nbt_uuid(tag(entry.value, "UUID", 11)) == row["retired_uuid"]]
    require(len(matches) == 1 and tag(matches[0], "id", 8) == "minecraft:cow",
            "The actual old native entity file does not contain exactly the retired cow")
    position = tag(matches[0], "Pos", 9)
    require(len(position) == 3 and all(value.kind == 6 and math.isfinite(value.value) for value in position)
            and [math.floor(position[0].value) // 16, math.floor(position[2].value) // 16] == row["old_chunk"],
            "The actual saved cow position differs from the old native chunk")
    persistent = tag(matches[0], "NeoForgeData", 10)
    require(tag(persistent, "huntersgates_food_livestock", 1) == 1
            and tag(persistent, "huntersgates_food_site", 8) == row["livestock_site"],
            "The actual saved cow lacks its original Food stock and site authority")


def food_payload(path: Path) -> tuple[dict, dict]:
    root = tag(read_nbt(path, 16 * 1024 * 1024), "data", 10)
    require(tag(root, "schema", 3) == 3, "Original Food primary lacks explicit livestock authority")
    ledger = parse_json(tag(root, "economy", 7).decode("utf-8"))
    require(type(ledger) is dict and ledger.get("schema") in (1, 2), "Unknown original embedded Food ledger")
    return root, ledger


def verify_food(path: Path, row: dict, before: bool = False) -> dict:
    root, ledger = food_payload(path)
    roster_rows = tag(root, "livestock_rosters", 9)
    require(len(roster_rows) == 2 and all(value.kind == 10 for value in roster_rows), "Original single district must retain exactly two initialized rosters")
    by_site = {}; all_members = set()
    for value in roster_rows:
        native = value.value; site = tag(native, "site", 8)
        require(site not in by_site and tag(native, "dimension", 8) == "minecraft:overworld", "Duplicate or foreign original roster")
        owned = {}
        for member in tag(native, "members", 9):
            require(member.kind == 10, "Malformed native livestock member")
            identity = nbt_uuid(tag(member.value, "uuid", 11)); species = tag(member.value, "species", 8)
            require(identity not in all_members, "A saved animal belongs to two rosters")
            all_members.add(identity); owned[identity] = species
        require(len(owned) <= 32, "Original livestock roster exceeded its bound")
        by_site[site] = (tag(native, "kind", 8), owned)
    land = members(row["initial_land_members" if before else "active_land_members"], 8 if before else 7)
    fish = members(row["initial_fish_members" if before else "active_fish_members"], 16)
    require(set(by_site) == {row["livestock_site"], row["fishery_site"]}, "Original livestock site identities changed")
    land_kind, actual_land = by_site[row["livestock_site"]]; fish_kind, actual_fish = by_site[row["fishery_site"]]
    require(land_kind == "LIVESTOCK" and fish_kind == "FISHERY" and set(actual_land) == land and set(actual_fish) == fish,
            "Actual original Food UUID rosters differ from their declared native observations")
    require(list(actual_land.values()).count("minecraft:cow") == (3 if before else 2)
            and list(actual_land.values()).count("minecraft:chicken") == 3
            and list(actual_land.values()).count("minecraft:pig") == 2
            and set(actual_fish.values()) <= {"minecraft:cod", "minecraft:salmon"}, "Original species or breeding floor changed")
    founded = tag(root, "livestock_founded", 9)
    require(all(value.kind == 8 for value in founded) and {value.value for value in founded} == set(by_site),
            "Original finite founding grants are missing or duplicated")
    districts = tag(root, "districts", 9)
    require(len(districts) == 1 and tag(districts[0].value, "id", 8) == row["district"]
            and tag(districts[0].value, "commissioned", 1) == 1, "Missing original normally commissioned district")
    business = ledger.get("businesses", {}).get(row["livestock_site"])
    require(type(business) is dict and business.get("kind") == "LIVESTOCK", "Original paid producer is missing")
    job = business.get("jobs", {}).get(RECIPE)
    require(type(job) is dict and job.get("recipe") == RECIPE and job.get("readyAt") == row["ready_at"]
            and job.get("outputs") == {"minecraft:beef": 3, "minecraft:leather": 1} and job.get("populationDelta") == -1,
            "The exact original pending meat reservation changed or disappeared")
    require(business.get("stock", {}).get("minecraft:beef", 0) == 0
            and business.get("stock", {}).get("minecraft:leather", 0) == 0, "Retirement cut already credited meat or leather")
    expected_now = row["before_economy_now"] if before else row["economy_now"]
    require(ledger.get("now") == expected_now and ledger["now"] >= row["ready_at"], "Original paid-job deadline changed")
    total = 0
    for owner, field in (("businesses", "balance"), ("citizens", "balance"), ("shipments", "escrow"), ("orders", "escrow")):
        values = ledger.get(owner)
        require(type(values) is dict, "Missing original economic owner: " + owner)
        for value in values.values():
            amount = value.get(field)
            require(type(amount) is int and 0 <= amount <= 2**63 - 1, "Invalid original monetary balance")
            total += amount
    require(total == row["total_money"], "Original Food money differs from the actual saved accounts")
    require(any(worker.get("role") == "RANCHER" and type(worker.get("paidUntil")) is int
                and worker["paidUntil"] >= expected_now for worker in business.get("workers", [])),
            "Original ready reservation lacks its paid rancher")
    return ledger


def verify_scheduler_only(before: dict, after: dict, retry: bool) -> None:
    """Predict the exact bounded routine visits; preserve every economic asset.

    This component starts with no deliveries or orders and well-fed citizens.
    Its held native job creates no output. A visit may change only the original
    scheduler deadlines and the precisely derived citizen hunger/work routine.
    Anything outside that narrow scene, including a wage payment or shopping
    transition, must fail rather than be hidden behind a field whitelist.
    """
    old_now, now = before.get("now"), after.get("now")
    require(type(old_now) is int and type(now) is int and 0 <= old_now < 2**63 - 6100
            and now == old_now + 100, "Wrong original scheduler visit time")
    kinds = ("businesses", "citizens", "shipments", "orders")
    for kind in kinds:
        require(type(before.get(kind)) is dict and type(after.get(kind)) is dict
                and list(before[kind]) == list(after[kind]), "Original work identities or their visit order changed")
    require(not before["shipments"] and not before["orders"], "This held-job component has no delivery or order routine")
    work = [(kind, identity) for kind in kinds for identity in before[kind]]
    count = len(work)
    require(count > 0, "Original scheduler has no work")
    old_cursor, cursor = before.get("cursor"), after.get("cursor")
    require(type(old_cursor) is int and type(cursor) is int and 0 <= old_cursor <= count and 0 <= cursor <= count,
            "Unbounded original scheduler cursor")
    meal_interval = before.get("mealInterval")
    require(type(meal_interval) is int and 0 < meal_interval < 2**63 - now,
            "Invalid original citizen meal interval")
    held = [identity for identity, value in before["businesses"].items() if RECIPE in value.get("jobs", {})]
    require(len(held) == 1, "The component requires its one original herd reservation")
    expected = deepcopy(before); expected["now"] = now
    stopped_at_cut = False

    def paid(worker: dict) -> bool:
        employee = expected["citizens"].get(worker.get("id"))
        start, end, until = (worker.get(field) for field in ("start", "end", "paidUntil"))
        require(type(start) is int and type(end) is int and 0 <= start <= 23 and 0 <= end <= 23
                and type(until) is int and until >= 0, "Invalid original employee shift")
        hour = ((now + 6000) % 24000) // 1000
        on_shift = start == end or start < end and start <= hour < end or start > end and (hour >= start or hour < end)
        return employee is not None and employee.get("available") is True and on_shift and now < until

    for _ in range(4 * min(128, count)):
        index = expected["cursor"] % count
        kind, identity = work[index]; expected["cursor"] = index + 1
        value = expected[kind][identity]
        if kind == "businesses":
            deadline = value.get("nextWork")
            require(type(deadline) is int and deadline >= 0 and type(value.get("open")) is bool,
                    "Invalid original business schedule")
            if not value["open"] or now < deadline:
                continue
            value["nextWork"] = now + 100
            if not retry and identity == held[0]:
                job = value["jobs"][RECIPE]
                require(type(job.get("readyAt")) is int and now >= job["readyAt"]
                        and any(worker.get("role") == "RANCHER" and paid(worker) for worker in value["workers"]),
                        "The declared cut did not reach its original paid ready herd reservation")
                stopped_at_cut = True
                break
        elif kind == "citizens":
            deadline = value.get("nextRoutine")
            require(type(deadline) is int and deadline >= 0 and type(value.get("available")) is bool,
                    "Invalid original citizen schedule")
            if value.get("kind") == "PLAYER" or not value["available"] or now < deadline:
                continue
            value["nextRoutine"] = now + 100
            hunger, next_hunger, ration = (value.get(field) for field in ("hunger", "nextHunger", "rationUntil"))
            require(type(hunger) is int and 0 <= hunger <= 20 and type(next_hunger) is int and next_hunger >= 0
                    and type(ration) is int and ration >= 0, "Invalid original citizen hunger schedule")
            if now >= next_hunger:
                value["hunger"] = max(0, hunger - (1 if ration > now else 2))
                value["nextHunger"] = now + meal_interval
            require(value.get("activity") != "DELIVERING" and value["hunger"] > 16,
                    "The held-job routine left the declared well-fed, non-delivery component")
            employer = expected["businesses"].get(value.get("employer"))
            working = employer is not None and any(worker.get("id") == identity and paid(worker)
                                                   for worker in employer["workers"])
            value["activity"] = "WORKING" if working else "IDLE"
            value.pop("targetBusiness", None)
    require(retry or stopped_at_cut, "The bounded scheduler did not reach the declared retirement cut")
    require(expected == after,
            "The exact original routine differs, or a job, stock, account, population or receipt changed during the held job")


def checkpoint_hashes(value: object, row: dict) -> dict:
    result = file_hashes(value)
    require({FOOD, "level.dat", row["old_entity_region"]} <= result.keys()
            and any(re.fullmatch(r"region/r\.-?\d+\.-?\d+\.mca", name) for name in result),
            "Checkpoint omits original Food, world, entity region or constructed footprint")
    for name in result:
        require(name in (FOOD, "level.dat", "data/chunks.dat")
                or re.fullmatch(r"(?:entities|region)/r\.-?\d+\.-?\d+\.mca", name), "Unexpected checkpoint owner path")
    return result


def verify_xml(path: Path) -> str:
    raw = bounded(path, 2 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected XML declarations")
    root = ET.fromstring(raw); cases = list(root.iter("testcase"))
    require(len(cases) == 1 and cases[0].get("name") == XML_CASE
            and cases[0].get("classname") == "huntersgates:empty", "Wrong or missing actual native restart case")
    require(not any(list(root.iter(kind)) for kind in ("failure", "error", "skipped")), "Native restart case failed or skipped")
    for suite in root.iter("testsuite"):
        require(all(suite.get(key, "0") == "0" for key in ("failures", "errors", "skipped", "disabled")), "Native restart suite did not pass")
    return digest(path)


def verify_pair(fault: dict, resume: dict, host: dict, source: str) -> dict:
    require(re.fullmatch(r"[0-9a-f]{40}", source) is not None, "Missing immutable execution source")
    run = exact_uuid(fault.get("run")); starts = []; identities = []
    for stage, row in (("fault", fault), ("resume", resume)):
        require(row.get("schema") == 1 and row.get("scenario") == SCENARIO and row.get("cut") == CUT
                and row.get("scope") == SCOPE and row.get("stage") == stage and row.get("run") == run
                and row.get("source_sha") == source and row.get("food_path") == FOOD and row.get("recipe") == RECIPE,
                "Foreign or incomplete livestock process receipt")
        pid = integer(row, "pid", 1, 2**63 - 1); require(host.get(stage + "_pid") == pid, "Host/native process identity mismatch")
        require(host.get(stage + "_timed_out") is False, "Timed-out process cannot qualify")
        started = datetime.fromisoformat(row["process_started"].replace("Z", "+00:00"))
        require(started.utcoffset() is not None, "Missing native process timezone")
        starts.append(started); identities.append(pid)
        requested = row.get("requested_chunks")
        require(type(requested) is list and len(requested) == 56 and len({chunk(value) for value in requested}) == 56
                and row.get("explicit_chunk_count") == 56, "Declared native chunk set changed")
        old, moved = chunk(row.get("old_chunk")), chunk(row.get("moved_chunk"))
        require(old != moved and old in map(chunk, requested) and moved in map(chunk, requested), "Original cow did not cross inside declared loaded chunks")
        require(row.get("old_entity_region") == f"entities/r.{old[0] // 32}.{old[1] // 32}.mca", "Wrong original saved cow region")
        retired = exact_uuid(row.get("retired_uuid"))
        initial = members(row.get("initial_land_members"), 8); active = members(row.get("active_land_members"), 7)
        fish = members(row.get("initial_fish_members"), 16)
        require(active == initial - {retired} and retired in initial and not initial.intersection(fish)
                and members(row.get("active_fish_members"), 16) == fish, "Retirement replaced or duplicated original founder identities")
        integer(row, "ready_at", 0, 2**63 - 1); integer(row, "economy_now", row["ready_at"], 2**63 - 1)
        integer(row, "total_money", 1, 2**63 - 1)
        for field, expected in (("beef", 0), ("leather", 0), ("native_land_count", 7), ("native_fish_count", 16), ("native_seed", 606)):
            integer(row, field, expected, expected)
        for field in ("fixture_sha256", "before_food_sha256", "cut_food_sha256", "before_level_sha256"):
            require(type(row.get(field)) is str and SHA.fullmatch(row[field]), "Missing exact original witness digest")
    require(identities[0] != identities[1] and starts[1] > starts[0], "Restart must use a distinct later native process")
    stable = ("world", "origin", "district", "livestock_site", "fishery_site", "retired_uuid", "old_chunk", "moved_chunk",
              "requested_chunks", "initial_land_members", "initial_fish_members", "active_land_members", "active_fish_members",
              "ready_at", "before_economy_now", "total_money", "fixture_sha256", "before_food_sha256", "cut_food_sha256", "before_level_sha256")
    require(all(fault.get(key) == resume.get(key) for key in stable), "Original native world, authority or witness changed across processes")
    before_now = integer(fault, "before_economy_now", fault["ready_at"], 2**63 - 1)
    require(fault["economy_now"] == before_now + 100
            and resume.get("pre_ticket_economy_now") == fault["economy_now"]
            and resume.get("retry_economy_now") == resume["economy_now"] == fault["economy_now"] + 100
            and resume.get("retry_visits") == 4 and resume.get("retry_visit_budget") == 128,
            "Original pending-job clocks changed outside the declared scheduler visits")
    require(host.get("fault_exit") == 73 and fault.get("intended_exit") == 73 and fault.get("status") == "cut_ready"
            and fault.get("passed") is False, "Fault did not reach its explicit original save boundary")
    require(all(fault.get(key) is True for key in ("original_pending_job", "retired_before_output", "native_region_unchanged")),
            "Original retirement boundary is incomplete")
    full = checkpoint_hashes(fault.get("full_checkpoint_hashes"), fault); cut = checkpoint_hashes(fault.get("cut_hashes"), fault)
    require(set(full) == set(cut) and full[FOOD] != cut[FOOD]
            and all(full[key] == cut[key] for key in full if key != FOOD), "A non-Food native owner changed before the declared cut")
    require(fault["before_food_sha256"] == full[FOOD] and fault["cut_food_sha256"] == cut[FOOD]
            and host.get("before_resume_hashes") == cut, "Original cut bytes changed before reopening")
    require(host.get("resume_exit") == 0 and resume.get("status") == "passed" and resume.get("passed") is True,
            "Resume did not finish its native case")
    for key in ("original_owner_loaded", "food_paused_before_tickets", "grant_refused", "runner_completed"):
        require(resume.get(key) is True, "Missing native restart control: " + key)
    require(resume.get("stale_registered") is False and resume.get("harvest_attempts") == 1
            and resume.get("harvest_successes") == 0, "Reopened original job duplicated a retired animal/output")
    denied = resume.get("retired_disk_join")
    require(type(denied) is dict and denied.get("uuid") == fault["retired_uuid"] and denied.get("site") == fault["livestock_site"]
            and denied.get("species") == "minecraft:cow" and denied.get("loaded_from_disk") is True
            and denied.get("canceled") is True and denied.get("events") == 1 and denied.get("chunk") == fault["old_chunk"],
            "Missing genuine canceled disk join of the original retired cow")
    joined = resume.get("active_disk_joins")
    expected = members(fault["active_land_members"], 7) | members(fault["active_fish_members"], 16)
    require(type(joined) is list and len(joined) == 23 and {value.get("uuid") for value in joined} == expected,
            "Original active bodies were missing, replaced or joined twice")
    for value in joined:
        require(value.get("loaded_from_disk") is True and value.get("canceled") is False and value.get("events") == 1,
                "An active founder was respawned or denied instead of reloaded")
        require(value.get("site") == (fault["livestock_site"] if value["uuid"] in fault["active_land_members"] else fault["fishery_site"]),
                "An active disk-loaded founder changed site")
    return {"native_processes": 2, "retired_uuid": fault["retired_uuid"], "active_founders_loaded": 23,
            "paid_job_output": 0, "scope": SCOPE, "cut": CUT}


def verify_run(path: Path, expected_source: str | None = None) -> dict:
    root = path.resolve().parent; host = read_json(path)
    require(host.get("schema") == 1 and host.get("status") == "passed" and host.get("runtime_profile") == PROFILE
            and host.get("scope") == SCOPE and host.get("cut") == CUT, "Incomplete original livestock restart host")
    source = host.get("source")
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source), "Missing exact execution source")
    if expected_source is not None:
        require(source == expected_source and host.get("source_mode") == "exact_committed", "Wrong committed source qualification")
    prepared = verify_prepared(root / "prepared-source.json")
    require(host.get("prepared_manifest_sha256") == prepared["sha256"], "Prepared source manifest changed")
    launch_files = file_hashes(host.get("launch_files_sha256"))
    require(set(launch_files) == {"launch-vm-args.txt", "launch-program-args.txt", "launch-classpath-args.txt"}, "Missing canonical launch evidence")
    for name, checksum in launch_files.items():
        require(digest(original_file(root, name)) == checksum, "Original launch input changed")
    case = root / CUT; row = host.get("case")
    require(type(row) is dict and row.get("status") == "passed", "Missing completed native process pair")
    fault = read_json(case / "livestock-fault-result.json"); resume = read_json(case / "livestock-resume-result.json")
    result = verify_pair(fault, resume, row, source)
    verify_launch(root, host, row, fault, resume, source)
    require(bounded(case / "food-livestock-restart-run.marker", 128) == (fault["run"] + "\n").encode("ascii"), "Wrong original run marker")
    for stage in ("fault", "resume"):
        require(row.get(stage + "_prepared_manifest_sha256") == prepared["sha256"], "Processes used different compiled source")
        require(digest(case / ("livestock-" + stage + "-result.json")) == row.get(stage + "_report_sha256"), "Original stage receipt changed")
        require(digest(case / (stage + "-console.log")) == row.get(stage + "_log_sha256"), "Original process log changed")
    require(verify_xml(case / "gametest-results.xml") == row.get("xml_sha256"), "Actual native XML differs from host receipt")
    for name, field in zip(WITNESSES, ("fixture_sha256", "before_food_sha256", "cut_food_sha256", "before_level_sha256")):
        require(digest(case / name) == fault[field] == row.get("witness_hashes", {}).get(name), "Original read-only witness changed")
    cut_files = checkpoint_hashes(fault["cut_hashes"], fault)
    for name, checksum in cut_files.items():
        require(digest(original_file(case / "interrupted-native-files", name)) == checksum, "Retained original cut bytes changed")
    before = verify_food(case / "livestock-before-food.dat", fault, before=True)
    cut = verify_food(original_file(case / "interrupted-native-files", FOOD), fault)
    verify_scheduler_only(before, cut, retry=False)
    verify_old_native_body(case / "interrupted-native-files", fault)
    level = tag(read_nbt(original_file(case / "interrupted-native-files", "level.dat")), "Data", 10)
    require(tag(level, "Time", 4) == resume.get("boot_time") and tag(tag(level, "WorldGenSettings", 10), "seed", 4) == 606,
            "Second process did not load the original saved native clock and seed")
    require(fault["before_level_sha256"] == cut_files["level.dat"]
            and resume.get("pre_ticket_food_sha256") == cut_files[FOOD]
            and resume.get("startup_level_sha256") == digest(case / "livestock-startup-level.nbt"),
            "Actual pre-ticket native owner/startup bytes are not bound to the cut")
    verify_level(case / "livestock-before-level.dat", case / "livestock-startup-level.nbt",
                 {**fault, "saved_world_tick": resume["boot_time"]}, resume)
    stopped = read_json(case / "livestock-resume-stopped.json")
    require(stopped.get("schema") == 1 and stopped.get("status") == "stopped" and stopped.get("passed") is True
            and stopped.get("stage") == "resume" and stopped.get("run") == resume["run"]
            and stopped.get("source_sha") == source and stopped.get("pid") == resume["pid"]
            and stopped.get("process_started") == resume["process_started"] and stopped.get("original_owner_healthy") is True
            and stopped.get("resume_report_sha256") == row["resume_report_sha256"], "Missing matching normal native stop receipt")
    final_files = checkpoint_hashes(stopped.get("stopped_hashes"), resume)
    require(row.get("after_resume_hashes") == final_files and row.get("stopped_report_sha256") == digest(case / "livestock-resume-stopped.json"),
            "Normal stop is not bound to the actual original saved files")
    for name, checksum in final_files.items():
        require(digest(original_file(case / "final-native-files", name)) == checksum, "Final original native bytes changed")
    final = verify_food(original_file(case / "final-native-files", FOOD), resume)
    verify_scheduler_only(cut, final, retry=True)
    return {"qualified": True, "source": source, "runtime_profile": PROFILE, **result}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path); parser.add_argument("--source")
    args = parser.parse_args()
    print(json.dumps(verify_run(args.report, args.source), indent=2))


if __name__ == "__main__":
    main()
