"""Verify one real city-food checkpoint/restart pair from its retained native files.

This is a commissioned scene, an explicit complete checkpoint, and two normal
dedicated JVMs. It does not qualify world generation, an interrupted save, power
loss, or the six separate workshop restart cuts.
"""
from __future__ import annotations

import argparse
from datetime import datetime
import hashlib
import json
import math
from pathlib import Path, PurePosixPath
import re
import xml.etree.ElementTree as ET

from verify_native_parking_commission import parse_json, read_nbt, tag
from verify_workshop_restart import (DISABLED_MODERN_POLICY, PROFILE, ROOT, SHA,
                                     bounded, digest, exact_uuid, integer, require,
                                     verify_manifest)

CUT = "receipt_saved_before_ack"
SCENARIO = "commissioned_local_checkpoint_restart"
CHECKPOINT = "explicit_full_native_checkpoint_before_abrupt_process_exit"
FORCED_CHUNK_CLEANUP = "native_gametest_batch_completion_clears_vanilla_forced_only"
MOVEMENT_OBSERVATION = "disk_join_each_server_post_and_helper_observation"
SCOPE = ("Commissioned city-food scene; one receiver receipt saved before source ACK; "
         "explicit full native checkpoint followed by abrupt exit and a separate normal-server JVM; "
         "same original world and driver, two paid deliveries and a 220-tick replay observation; "
         "preserve-baseline runtime, not world-generation, interrupted-save or power-loss qualification")
VM_RELATIVE = "addon/build/moddev/workshopRestartRunVmArgs.txt"
PROGRAM_RELATIVE = "addon/build/moddev/workshopRestartRunProgramArgs.txt"
NATIVE_CLASSES = ("CityFoodRestartServer", "NativeSocietyCityFoodRestartGameTests", "NativeSocietyCityFoodPilotGameTests")
REQUIRED_SOURCES = (
    *("addon/src/gameTest/java/com/huntersandgates/test/" + name + ".java" for name in NATIVE_CLASSES),
    "tools/run_city_food_restart.py", "tools/verify_city_food_restart.py", "tests/test_city_food_restart.py",
    ".github/workflows/food-economy.yml", "tools/run_workshop_restart.py", "tools/verify_workshop_restart.py",
    "tools/verify_native_parking_commission.py", "tools/native_parking_profiles.py",
    *("addon/src/main/java/com/huntersandgates/food/" + name + ".java" for name in
      ("FoodRuntime", "FoodSavedData", "NativeCitySupplyScheduler", "NativeCitySupplySettlement")),
)
FIXED_OWNERS = {"food": "data/huntersgates_food_economy.dat", "infrastructure": "data/huntersgates_infrastructure.dat",
                "modern_policy": "data/huntersgates_modern_world.dat", "forced_chunks": "data/chunks.dat"}


def read_json(path: Path, limit: int = 8 * 1024 * 1024) -> dict:
    result = parse_json(bounded(path, limit).decode("utf-8"))
    require(type(result) is dict, "Native evidence must be a JSON object")
    return result


def relative_path(value: object) -> str:
    require(type(value) is str and value and "\\" not in value and ":" not in value
            and not PurePosixPath(value).is_absolute() and PurePosixPath(value).as_posix() == value
            and all(part not in ("", ".", "..") for part in value.split("/")), "Invalid relative native evidence path")
    return value


def original_file(root: Path, relative: str) -> Path:
    relative_path(relative)
    target = root / relative
    require(not root.is_symlink() and target.resolve().is_relative_to(root.resolve()), "Evidence escaped its original directory")
    cursor = target
    while cursor != root:
        require(not cursor.is_symlink(), "Linked native evidence is not an original file")
        cursor = cursor.parent
    require(target.is_file(), "Missing original native file: " + relative)
    return target


def file_hashes(value: object, minimum: int = 1) -> dict:
    require(type(value) is dict and minimum <= len(value) <= 256, "Missing or unbounded native file hashes")
    for relative, checksum in value.items():
        relative_path(relative)
        require(type(checksum) is str and SHA.fullmatch(checksum) is not None, "Invalid native file hash")
    return value


def verify_prepared(path: Path, repository: Path | None = None) -> dict:
    result = verify_manifest(path, repository)
    value = read_json(path, 16 * 1024 * 1024)
    for relative in REQUIRED_SOURCES:
        require(relative in value["source_files"], "Prepared manifest omits city-food acceptance input: " + relative)
    for name in (*NATIVE_CLASSES, "FoodRuntime", "FoodSavedData", "NativeCitySupplyScheduler", "NativeCitySupplySettlement"):
        require(any(key.endswith("/" + name + ".class") for key in value["compiled_files"]),
                "City-food native input was not compiled: " + name)
    launch = value["launch"]
    for field, relative in (("vm_file", VM_RELATIVE), ("program_file", PROGRAM_RELATIVE)):
        declared = launch.get(field)
        require(type(declared) is str and declared.replace("\\", "/").endswith("/" + relative)
                and relative in launch["argument_files_sha256"], "Launch argument path is not bound to its prepared hash: " + field)
        if repository is not None:
            require(Path(declared).resolve() == (repository / relative).resolve(), "Prepared launcher points outside this checkout")
    return result


def source_marker(host: dict, expected_source: str | None = None) -> str:
    source = host.get("source")
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source) is not None, "Missing source commit context")
    require(host.get("source_mode") in ("exact_committed", "working_tree_diagnostic"), "Unknown source attribution mode")
    if expected_source is not None:
        require(host.get("source_mode") == "exact_committed" and source == expected_source,
                "Local diagnostic evidence cannot qualify a clean exact committed source")
    return source if host["source_mode"] == "exact_committed" else "local"


def manifest(row: object) -> dict:
    require(type(row) is dict, "Missing original shipment manifest")
    sequence = integer(row, "sequence", 1, 2**63 - 2)
    require(row.get("shipment_id") == "shipment:" + str(sequence), "Shipment identity differs from its production sequence")
    require(row.get("commodity") == "minecraft:bread", "Wrong finite commodity")
    integer(row, "quantity", 8, 8); integer(row, "payment", 32, 32)
    for key in ("source", "destination"):
        require(type(row.get(key)) is str and 0 < len(row[key]) <= 128, "Missing original shipment endpoint")
    require(row["source"] != row["destination"], "Source and receiver must be distinct original owners")
    return {key: row[key] for key in ("shipment_id", "sequence", "source", "destination", "commodity", "quantity", "payment")}


def owner_paths(row: dict) -> dict:
    paths = row.get("owner_paths")
    require(type(paths) is dict and set(paths) == {*FIXED_OWNERS, "society"}, "Missing actual native owner identities")
    for key, relative in paths.items():
        relative_path(relative)
        require(relative.startswith("data/") and relative.endswith(".dat"), "Wrong native SavedData owner path")
        if key in FIXED_OWNERS:
            require(relative == FIXED_OWNERS[key], "Substituted original native owner: " + key)
    require(len(set(paths.values())) == len(paths), "Native owners must have distinct primary files")
    return paths


def checkpoint_hashes(row: object, owners: dict) -> dict:
    values = file_hashes(row, 8)
    require({"level.dat", *owners.values()}.issubset(values)
            and any(re.fullmatch(r"region/r\.-?\d+\.-?\d+\.mca", key) for key in values)
            and any(re.fullmatch(r"entities/r\.-?\d+\.-?\d+\.mca", key) for key in values),
            "Checkpoint omits original owners, world, forced chunks, physical scene or native entity region")
    return values


def position(value: object) -> tuple:
    require(type(value) is dict and set(value) == {"x", "y", "z"}
            and all(type(number) in (int, float) and math.isfinite(number) and abs(number) <= 30_000_000 for number in value.values()),
            "Missing bounded original body position")
    return tuple(value[key] for key in ("x", "y", "z"))


def verify_journeys(fault: dict, resume: dict, first: dict, second: dict, cut_tick: int) -> None:
    for row in (fault, resume): integer(row, "scheduler_interval_ticks", 200, 200)
    for key in ("arrival_observed", "full_checkpoint_verified", "original_driver_preserved"):
        require(fault.get(key) is True, "Missing actual original arrival/checkpoint proof: " + key)
    for key in ("original_body_loaded", "saved_materialization_marker_loaded"):
        require(resume.get(key) is True, "Missing original persisted body reload proof: " + key)
    require(resume.get("checkpoint_tick_semantics") == "first_observed_world_ticks_not_write_timestamps",
            "Journey timestamps must retain their actual observer semantics")
    walked = resume.get("walked_distance_after_restart")
    require(type(walked) in (int, float) and math.isfinite(walked) and 24 < walked < 10000,
            "The resumed original driver must actually walk its delivery and return legs")
    require(math.dist(position(fault.get("original_body_checkpoint_position")), position(resume.get("original_body_position_loaded"))) < .25,
            "Loaded original body did not retain its saved city-side position")
    loaded_tick = integer(resume, "original_body_loaded_tick", cut_tick, 2**63 - 1)
    require(resume.get("original_body_loaded_from_disk") is True
            and integer(resume, "original_body_load_event_count", 1, 1) == 1,
            "Original body must come from exactly one genuine disk-load event")
    require(resume.get("movement_observation_policy") == MOVEMENT_OBSERVATION
            and resume.get("motion_observation_started_tick") == loaded_tick
            and resume.get("motion_observation_finished_tick") == resume["finished_tick"],
            "Native motion observation must cover disk load through final verification")
    span = resume["finished_tick"] - loaded_tick
    integer(resume, "motion_observed_ticks", span + 1, span + 1)
    integer(resume, "motion_server_post_samples", max(0, span - 1), span + 1)
    helper_tick = integer(resume, "helper_attachment_tick", loaded_tick, resume["finished_tick"])
    step = resume.get("max_observed_tick_displacement")
    require(type(step) in (int, float) and math.isfinite(step) and 0 <= step < 1,
            "Original body has an unobserved or non-walking movement step")
    before_helper = resume.get("walked_before_helper")
    require(type(before_helper) in (int, float) and math.isfinite(before_helper) and 0 <= before_helper <= walked,
            "Pre-helper walking must be part of the continuous original motion observation")
    displacement = math.dist(position(resume["original_body_position_loaded"]), position(resume.get("original_body_position_at_helper")))
    # Small arithmetic tolerance covers floating point sums, not a relaxed
    # native load-position or per-tick movement tolerance.
    require(displacement <= before_helper + 1e-6
            and before_helper <= step * (helper_tick - loaded_tick + 1) + 1e-6
            and walked <= step * (span + 1) + 1e-6,
            "Original motion contains an unexplained jump before or after GameTest attachment")
    journeys = resume.get("journeys")
    require(type(journeys) is list and len(journeys) == 2, "Exactly two observed physical journeys are required")
    observations = []
    for journey, original in zip(journeys, (first, second)):
        require(type(journey) is dict, "Missing native journey observation")
        for key in ("sequence", "quantity", "payment"): integer(journey, key, original[key], original[key])
        ticks = [integer(journey, key, 1, 2**63 - 1) for key in
                 ("admitted_tick", "arrival_tick", "source_ready_saved_tick", "receiver_saved_tick", "source_paid_saved_tick", "return_to_dock_tick")]
        admitted, arrived, ready, received, paid, returned = ticks
        require(admitted < arrived <= ready <= received < paid < returned,
                "Physical arrival, saved receipt, exact ACK and actual return must retain causal order")
        observations.append(ticks)
    original, subsequent = observations
    require(original[1] == fault.get("arrival_tick") and original[3] == fault.get("receiver_saved_observed_tick")
            and original[3] <= cut_tick <= loaded_tick < original[4], "The original loaded body must precede the recovered first ACK")
    # These are first-observed ticks. Return and admission can become visible
    # in one observer invocation; production itself checks the dock before admission.
    require(original[5] <= subsequent[0] and subsequent[0] > original[4], "Second admission preceded the original paid courier's actual return")
    require(resume["finished_tick"] >= subsequent[5]
            and resume["finished_tick"] - subsequent[4] == resume["no_replay_ticks"], "Replay window is not the observed interval after the second saved ACK")


def verify_pair(fault: dict, resume: dict, host: dict, native_source: str, required_os: str | None = None) -> dict:
    """A pure policy check; synthetic inputs in unit tests never create native proof."""
    require(type(fault) is dict and type(resume) is dict and type(host) is dict, "Missing native process evidence")
    run = exact_uuid(fault.get("run"))
    require(resume.get("run") == host.get("run") == run, "Different runs cannot form a native recovery pair")
    require(fault.get("cut") == resume.get("cut") == host.get("cut") == CUT, "Wrong single checkpoint boundary")
    require(fault.get("stage") == "fault" and resume.get("stage") == "resume", "Wrong native process stages")
    require(fault.get("status") == "interrupted_at_verified_barrier" and resume.get("status") == "passed",
            "Partial or failed native processes do not qualify recovery")
    require(host.get("fault_exit") == fault.get("halt_code") == 73 and fault.get("graceful_shutdown") is False,
            "The first JVM must abruptly halt at the verified checkpoint")
    require(host.get("resume_exit") == 0 and host.get("fault_timed_out") is False and host.get("resume_timed_out") is False,
            "Both native processes must finish their intended bounded outcomes")
    identities, starts = [], []
    for stage, row in (("fault", fault), ("resume", resume)):
        require(type(row.get("schema")) is int and row["schema"] == 1 and row.get("source_sha") == native_source,
                "Wrong native evidence schema or source marker")
        require(row.get("scenario") == SCENARIO and row.get("checkpoint_kind") == CHECKPOINT and row.get("pilot_enabled") is True,
                "Actual pilot opt-in and explicit commissioned full-checkpoint scope are required")
        pid = integer(row, "pid", 1, 2**63 - 1)
        require(host.get(stage + "_pid") == pid, "Host did not launch the reported native process")
        began = row.get("process_started")
        require(type(began) is str and "T" in began and began.endswith("Z"), "Missing JVM start identity")
        starts.append(datetime.fromisoformat(began.replace("Z", "+00:00")))
        identities.append((pid, began))
        require(type(row.get("provider")) is str and "FileSystemProvider" in row["provider"]
                and type(row.get("file_store")) is str and row["file_store"], "Missing actual filesystem provider")
        require(str(row.get("java", "")).startswith("21."), "Java 21 is required")
        require(type(row.get("world")) is str and row["world"].replace("\\", "/").endswith("/native-world")
                and row["world"] == fault.get("world"), "The second JVM must reopen the same native world path")
        if required_os == "Linux": require(row.get("os") == "Linux", "A real Linux provider is required")
        if required_os == "Windows": require(str(row.get("os", "")).startswith("Windows"), "A real Windows provider is required")
        require(row.get("modern_generation_policy") == DISABLED_MODERN_POLICY
                and type(row["modern_generation_policy"].get("schema")) is int
                and row["modern_generation_policy"].get("enabled") is False
                and row["modern_generation_policy"].get("healthy") is True,
                "The original healthy disabled generation policy must remain explicit")
        integer(row, "source_initial", 16, 16); integer(row, "receiver_initial", 16, 16)
        integer(row, "food_initial", 1100, 1100); integer(row, "city_initial", 1_000_000, 1_000_000)
        # The shared setup performs one real tick, paying the original 2-credit
        # wage before these baseline account observations are captured.
        integer(row, "source_balance_initial", 998, 998); integer(row, "driver_balance_initial", 102, 102)
        require(integer(row, "source_balance_final", 0, 2**63 - 1) + integer(row, "driver_balance_final", 102, 2**63 - 1)
                == row.get("food_final"), "Supplier and original driver's wage accounts do not match the paid source total")
        integer(row, "money_initial", 1_001_100, 1_001_100); integer(row, "money_final", 1_001_100, 1_001_100)
        require(row.get("money_final") == integer(row, "food_final", 0, 2**63 - 1)
                + integer(row, "city_final", 0, 2**63 - 1) + integer(row, "in_flight_payment", 0, 32),
                "Native accounts and in-flight payment must conserve the original money")
    require(identities[0] != identities[1] and starts[1] > starts[0], "Recovery must occur in a later separate JVM")
    for key in ("provider", "file_store", "os", "java", "native_seed"):
        require(fault.get(key) == resume.get(key), "Native runtime changed across restart: " + key)
    integer(fault, "native_seed", 606, 606)
    integer(fault, "boot_time", 0, 0)
    cut_tick = integer(fault, "interruption_time", 1, 2**63 - 1)
    require(fault.get("saved_world_tick") == resume.get("boot_time") == resume.get("interruption_time")
            == resume.get("saved_world_tick") == cut_tick, "Resume did not load the complete checkpoint's exact native clock")
    replay = integer(resume, "no_replay_ticks", 220, 6000)
    require(integer(resume, "finished_tick", cut_tick, 2**63 - 1) - replay >= cut_tick,
            "Replay observation must follow the original checkpoint clock")
    first = manifest(fault.get("manifest"))
    require(manifest(resume.get("manifest")) == first, "Original manifest was replaced across restart")
    second = manifest(resume.get("second_manifest"))
    require(second["sequence"] == first["sequence"] + 1
            and all(second[key] == first[key] for key in ("source", "destination", "commodity", "quantity", "payment")),
            "The second delivery must use the next exact finite manifest")
    verify_journeys(fault, resume, first, second, cut_tick)
    require(exact_uuid(fault.get("original_driver_uuid")) == exact_uuid(resume.get("original_driver_uuid")),
            "Original native driver was replaced")
    for flag in ("same_native_world", "exact_native_owners_loaded", "original_driver_preserved", "actual_return_observed",
                 "second_delivery_observed", "original_ack_observed", "modern_policy_loaded_exactly"):
        require(resume.get(flag) is True, "Missing actual native recovery proof: " + flag)
    require(fault.get("modern_policy_saved_before_work") is True, "Original disabled policy must precede scene work")
    require(fault.get("source_state") == "READY" and fault.get("receiver_state") == "APPLIED"
            and fault.get("source_ack_present") is False, "Fault must retain a saved receiver receipt before any source ACK")
    for key, value in {"completed_deliveries": 0, "source_final": 8, "receiver_final": 24,
                       "food_final": 1100, "city_final": 999_968, "in_flight_payment": 32, "receiver_external_outflow": 32}.items():
        integer(fault, key, value, value)
    for key, value in {"completed_deliveries": 2, "source_final": 0, "receiver_final": 32,
                       "food_final": 1164, "city_final": 999_936, "in_flight_payment": 0,
                       "original_ack_count": 1, "second_ack_count": 1, "receiver_external_outflow": 64}.items():
        integer(resume, key, value, value)
    receiver_initial = integer(fault, "receiver_balance_initial", 5000, 5000)
    require(resume.get("receiver_balance_initial") == receiver_initial
            and integer(fault, "receiver_balance_final", 0, receiver_initial) <= receiver_initial - 32
            and integer(resume, "receiver_balance_final", 0, receiver_initial) <= receiver_initial - 64,
            "The actual receiver account must fund both original invoices and retain its original baseline")
    owners = owner_paths(fault)
    require(owner_paths(resume) == owners, "Actual primary owner identities changed")
    original = checkpoint_hashes(fault.get("fault_owner_sha256"), owners)
    require(original == checkpoint_hashes(host.get("before_resume_owner_sha256"), owners),
            "Original files changed before the second JVM opened them")
    loaded = checkpoint_hashes(resume.get("resume_owner_sha256"), owners)
    require(original.keys() == loaded.keys() and all(loaded[key] == checksum for key, checksum in original.items() if key != "level.dat"),
            "Actual startup replaced original owner, forced-chunk, scene or entity files")
    startup = resume.get("level_dat_startup")
    require(type(startup) is dict and startup.get("native_data_unchanged") is True
            and startup.get("original_sha256") == original["level.dat"] and startup.get("loaded_sha256") == loaded["level.dat"],
            "Missing original level.dat comparison across normal startup")
    old_time = integer(startup, "original_last_played", 1, 2**63 - 1)
    integer(startup, "loaded_last_played", old_time, 2**63 - 1)
    verified = checkpoint_hashes(resume.get("verified_pre_shutdown_owner_sha256"), owners)
    final = checkpoint_hashes(host.get("after_resume_owner_sha256"), owners)
    require(original.keys() == verified.keys() == final.keys(), "Native checkpoint file set changed")
    for key, relative in owners.items():
        if key != "forced_chunks":
            require(verified[relative] == final[relative], "Verified primary owner changed during final shutdown: " + relative)
    for key in ("infrastructure", "modern_policy"):
        require(final[owners[key]] == original[owners[key]], "Original scene authority changed during recovery: " + key)
    require(verified[owners["forced_chunks"]] == original[owners["forced_chunks"]],
            "Original forced chunks changed or were lost during native recovery work")
    require(resume.get("runner_forced_chunks_cleared") is True and resume.get("forced_chunk_cleanup_policy") == FORCED_CHUNK_CLEANUP,
            "Successful recovery must observe the normal GameTest runner's precise forced-chunk cleanup")
    for row, key in ((fault, "fault_nbt_sha256"), (resume, "result_nbt_sha256")):
        require(SHA.fullmatch(str(row.get(key, ""))) is not None, "Missing native custody NBT identity")
    return {"cut": CUT, "run": run, "provider": resume["provider"], "file_store": resume["file_store"], "os": resume["os"],
            "native_processes": 2, "completed_deliveries": 2, "original_driver_uuid": resume["original_driver_uuid"],
            "original_manifest": first, "second_manifest": second, "no_replay_ticks": replay,
            "forced_chunk_cleanup_policy": FORCED_CHUNK_CLEANUP}


def verify_xml(path: Path) -> str:
    raw = bounded(path, 2 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected XML declarations")
    try:
        document = ET.fromstring(raw)
    except ET.ParseError as error:
        raise ValueError("Malformed original native recovery XML") from error
    cases = list(document.iter("testcase"))
    require(len(cases) == 1 and cases[0].get("name") == "huntersgates:city_food_restart_resume"
            and cases[0].get("classname") == "huntersgates:empty", "Exactly one genuine city-food restart GameTest is required")
    require(not any(list(document.iter(key)) for key in ("failure", "error", "skipped")), "Native restart XML failed or skipped")
    for suite in document.iter("testsuite"):
        require(all(suite.get(key, "0") == "0" for key in ("failures", "errors", "skipped", "disabled")), "Native suite records non-passing recovery")
    return hashlib.sha256(raw).hexdigest()


def verify_level(original: Path, startup: Path, fault: dict, resume: dict) -> None:
    old_name, before = read_nbt(original, exact_types=True)
    new_name, after = read_nbt(startup, exact_types=True)
    old_data, new_data = tag(before, "Data", 10), tag(after, "Data", 10)
    observation = resume["level_dat_startup"]
    require(tag(old_data, "LastPlayed", 4) == observation["original_last_played"]
            and tag(new_data, "LastPlayed", 4) == observation["loaded_last_played"], "Actual startup timestamps differ from reports")
    require(tag(old_data, "Time", 4) == fault["saved_world_tick"]
            and tag(new_data, "Time", 4) == resume["boot_time"], "Actual level.dat did not preserve the checkpoint clock")
    require(tag(tag(old_data, "WorldGenSettings", 10), "seed", 4) == fault["native_seed"], "Actual level.dat has a different seed")
    # Compare complete typed roots, including float bits and empty-list types,
    # with only Main's expected startup LastPlayed write removed.
    del old_data["LastPlayed"]; del new_data["LastPlayed"]
    require(old_name == new_name and before == after, "Native startup changed a level.dat field besides LastPlayed")


def verify_forced_chunk_cleanup(original: Path, final: Path) -> None:
    """Permit only vanilla's observed successful-batch clear of data.Forced.

    The complete original owner is already hash-bound through pre-shutdown
    verification. NeoForge ticket metadata, root name, version, and every other
    typed field must survive normal batch cleanup and final native saving.
    """
    old_name, before = read_nbt(original, limit=4 * 1024 * 1024, exact_types=True)
    new_name, after = read_nbt(final, limit=4 * 1024 * 1024, exact_types=True)
    old_data, new_data = tag(before, "data", 10), tag(after, "data", 10)
    forced = tag(old_data, "Forced", 12)
    require(0 < len(forced) <= 4096 and len(set(forced)) == len(forced), "Original checkpoint must retain actual distinct forced chunks")
    require(tag(new_data, "Forced", 12) == (), "Normal GameTest completion must leave the final vanilla Forced array empty")
    del old_data["Forced"]; del new_data["Forced"]
    require(old_name == new_name and before == after, "Final forced-chunk owner changed a typed field besides data.Forced")


def saved_manifest(value: object, expected: dict, receiver: bool = False) -> bool:
    if type(value) is not dict: return False
    mapping = {"shipmentSequence" if receiver else "sequence": "sequence", "source": "source", "destination": "destination",
               "quantity": "quantity", "payment": "payment"}
    return all(type(value.get(key)) is type(expected[name]) and value.get(key) == expected[name] for key, name in mapping.items()) \
        and value.get("good" if receiver else "commodity") == ("BREAD" if receiver else expected["commodity"])


def verify_saved_economies(directory: Path, row: dict, final: bool) -> None:
    """Read actual original Food and Society payloads, not just report booleans."""
    owners = owner_paths(row)
    food_data = tag(read_nbt(original_file(directory, owners["food"]), limit=8 * 1024 * 1024), "data", 10)
    require(tag(food_data, "schema", 3) == 1 and tag(food_data, "enabled", 1) == 1, "Actual Food owner is not the enabled native ledger")
    food = parse_json(tag(food_data, "economy", 7).decode("utf-8"))
    society = tag(read_nbt(original_file(directory, owners["society"]), limit=64 * 1024 * 1024), "data", 10)
    city = parse_json(tag(tag(society, "huntersgates_society_services", 10), "citylife", 7).decode("utf-8"))
    current = manifest(row["second_manifest"] if final else row["manifest"])
    source = food["businesses"].get(current["source"])
    receivers = [value for value in city["businesses"] if value.get("facility") == current["destination"]]
    require(type(source) is dict and len(receivers) == 1, "Actual primary lacks the original source or receiver")
    receiver = receivers[0]
    require(source["stock"].get("minecraft:bread", 0) == row["source_final"]
            and receiver["stock"].get("BREAD", 0) == row["receiver_final"], "Actual primary stock differs from the native observation")
    require(receiver.get("finiteFoodSupplier") == current["source"]
            and saved_manifest(receiver.get("lastFoodIntake"), current, receiver=True), "Original receiver payment/receipt is missing or changed")
    require(food.get("deliveryCount") == row["completed_deliveries"] and food.get("shipmentSequence") == current["sequence"],
            "Actual primary count or sequence contains lost or additional deliveries")
    driver = row["original_driver_uuid"]
    require([entry.value for entry in tag(food_data, "materialized", 9)] == [driver]
            and tag(food_data, "native_hunters", 9) == [], "The original civilian driver must retain its sole materialization and cannot become an adopted hunter")
    require(set(food["citizens"]) == {driver} and food["citizens"][driver].get("kind") == "CIVILIAN"
            and sum(worker.get("id") == driver and worker.get("role") == "DRIVER"
            for worker in source["workers"]) == 1, "Original driver is not the source's persisted native employee")
    require(source.get("balance") == row["source_balance_final"] and food["citizens"][driver].get("balance") == row["driver_balance_final"]
            and receiver.get("cash") == row["receiver_balance_final"] and city.get("externalOutflow") == row["receiver_external_outflow"],
            "Original supplier, wage or receiver account differs from its actual primary")
    # This scene has one public shop and no city civilians. Ordinary non-food
    # replenishment remains active and transfers shop cash to public funds;
    # requiring cash == baseline - invoice would reject legitimate native work.
    # Account for that transfer exactly without allowing any new external money.
    require(city.get("initialCapital") == 1_000_000 and city.get("externalInflow") == 0
            and len(city["businesses"]) == 1 and city["civilians"] == [] and receiver.get("employees") == []
            and receiver.get("totalSales") == receiver.get("totalWages") == 0,
            "Original single public-shop accounting context changed")
    internal_transfer = row["receiver_balance_initial"] - row["receiver_balance_final"] - row["receiver_external_outflow"]
    require(internal_transfer >= 0 and city["publicFunds"] == [{"country": 0, "amount": 995_000 + internal_transfer}],
            "Receiver's ordinary internal transfer is not matched exactly by original public funds")
    acks = food.get("citySupplyAcknowledgements", {})
    if final:
        require(food["shipments"] == {} and len(acks) == 1 and saved_manifest(acks.get(current["destination"]), current),
                "Actual final primary must contain the second exact ACK and no replayed pending shipment")
    else:
        shipments = food["shipments"]
        shipment = shipments.get(current["shipment_id"])
        require(acks == {} and len(shipments) == 1 and type(shipment) is dict
                and shipment.get("id") == current["shipment_id"] and shipment.get("courier") == driver
                and shipment.get("status") == "WAITING_FOR_CITY_RECEIPT" and shipment.get("quantity") == 8
                and shipment.get("escrow") == 0 and shipment.get("from") == current["source"]
                and shipment.get("to") == current["destination"] and shipment.get("item") == "minecraft:bread"
                and saved_manifest(shipment.get("citySupply"), current), "Actual fault primary is not READY with its original unacknowledged shipment")
    food_total = sum(integer(value, "balance", 0, 2**63 - 1) for value in food["businesses"].values()) \
        + sum(integer(value, "balance", 0, 2**63 - 1) for value in food["citizens"].values()) \
        + sum(integer(value, "escrow", 0, 2**63 - 1) for name in ("shipments", "orders") for value in food[name].values())
    city_total = sum(integer(value, "cash", 0, 2**63 - 1) for value in city["businesses"]) \
        + sum(integer(value, "gold", 0, 2**63 - 1) for value in city["civilians"]) \
        + sum(integer(value, "amount", 0, 2**63 - 1) for value in city["publicFunds"])
    require(food_total == row["food_final"] and city_total == row["city_final"], "Actual native accounts differ from the conserved payment observation")


def verify_launch(root: Path, host: dict, row: dict, native_source: str, native_os: str) -> None:
    prepared = read_json(root / "prepared-source.json", 16 * 1024 * 1024)
    config = prepared["launch"]
    for retained, relative in (("launch-vm-args.txt", VM_RELATIVE), ("launch-program-args.txt", PROGRAM_RELATIVE)):
        require(digest(original_file(root, retained)) == config["argument_files_sha256"][relative],
                "Retained launch arguments differ from their compiled manifest")
    separator = ";" if native_os.startswith("Windows") else ":"
    classpath = separator.join(config["classpath"])
    expected_classpath = '-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n'
    if native_os.startswith("Windows"):
        expected_classpath = expected_classpath.replace("\n", "\r\n")
    require(bounded(original_file(root, "launch-classpath-args.txt")).decode("utf-8") == expected_classpath,
            "Retained launch classpath differs from its prepared native dependencies")
    for stage in ("fault", "resume"):
        command = row.get(stage + "_command")
        require(type(command) is list and all(type(value) is str for value in command) and len(command) >= 8,
                "Missing original host JVM command")
        require(command[:5] == [host["java"], f"-Xmx{host['heap_mib']}m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=256m"]
                and command[5].replace("\\", "/").endswith("/launch-classpath-args.txt") and command[5].startswith("@"),
                "Wrong bounded original JVM launch")
        expected_tail = ["@" + config["vm_file"], *config["jvm_provider_arguments"],
                         "-Dhuntersgates.workshopRestart=false", "-Dhuntersgates.experimentalNativeWorkshops=false",
                         "-Dhuntersgates.cityFoodRestart=true", "-Dhuntersgates.cityFoodLocalPilot=true",
                         "-Dhuntersgates.cityFoodRestartStage=" + stage, "-Dhuntersgates.cityFoodRestartCut=" + CUT,
                         "-Dhuntersgates.cityFoodRestartRun=" + row["run"], "-Dhuntersgates.roadHandlingSource=" + native_source,
                         config["main_class"], "@" + config["program_file"]]
        require(command[6:] == expected_tail, "Native launch must override the inherited workshop fixture after its prepared VM arguments")


def verify_run(path: Path, expected_source: str | None = None, required_os: str | None = None) -> dict:
    root = path.resolve().parent; host = read_json(path)
    require(host.get("schema") == 1 and host.get("status") == "passed" and host.get("runtime_profile") == PROFILE,
            "Incomplete single-cut native city-food host run")
    marker = source_marker(host, expected_source)
    require(host.get("scope") == SCOPE and host.get("selected_cuts") == [CUT], "Evidence must retain its single controlled checkpoint scope")
    integer(host, "timeout_seconds", 60, 600); integer(host, "heap_mib", 1024, 4096)
    prepared = verify_prepared(root / "prepared-source.json")
    require(host.get("prepared_manifest_sha256") == prepared["sha256"], "Prepared source/compiled identity differs from host")
    cases = host.get("cases")
    require(type(cases) is list and len(cases) == 1 and cases[0].get("cut") == CUT and cases[0].get("status") == "passed",
            "Exactly the intended single native checkpoint pair is required")
    row = cases[0]; directory = root / CUT
    require(not directory.is_symlink(), "Native case directory must be original")
    fault = read_json(original_file(directory, "fault-result.json")); resume = read_json(original_file(directory, "resume-result.json"))
    result = verify_pair(fault, resume, row, marker, required_os)
    verify_launch(root, host, row, marker, fault["os"])
    require(bounded(original_file(directory, "city-food-restart-run.marker"), 128).decode("ascii") == row["run"] + "\n", "Original host run marker changed")
    for stage in ("fault", "resume"):
        require(digest(original_file(directory, stage + "-console.log")) == row.get(stage + "_log_sha256")
                and digest(original_file(directory, stage + "-result.json")) == row.get(stage + "_report_sha256"), "Original native console/report was replaced")
        wall = row.get(stage + "_wall_seconds")
        require(type(wall) in (int, float) and 0 < wall <= host["timeout_seconds"] + 5, "Wrong original native process deadline")
        require(row.get(stage + "_prepared_manifest_sha256") == prepared["sha256"], "Prepared source was not rechecked before each native process")
    for name, checksum in file_hashes(host.get("launch_files_sha256"), 3).items():
        require(name in ("launch-vm-args.txt", "launch-program-args.txt", "launch-classpath-args.txt")
                and digest(original_file(root, name)) == checksum, "Retained native launch inputs were replaced")
    require(digest(original_file(directory, "fixture.nbt")) == row.get("fixture_nbt_sha256")
            and digest(original_file(directory, "fault.nbt")) == fault["fault_nbt_sha256"]
            and digest(original_file(directory, "result.nbt")) == resume["result_nbt_sha256"], "Original custody NBT was replaced")
    require(digest(original_file(directory, "startup-level.nbt")) == resume["level_dat_startup"]["loaded_sha256"], "Original startup level.dat bytes were not retained")
    for folder, values in (("interrupted-native-files", fault["fault_owner_sha256"]), ("final-native-files", row["after_resume_owner_sha256"])):
        for relative, checksum in values.items():
            require(digest(original_file(directory / folder, relative)) == checksum, "Retained original native file changed: " + folder + "/" + relative)
    require(verify_xml(original_file(directory, "gametest-results.xml")) == row.get("xml_sha256"), "Original recovery XML was replaced")
    verify_level(directory / "interrupted-native-files/level.dat", directory / "startup-level.nbt", fault, resume)
    chunks = fault["owner_paths"]["forced_chunks"]
    verify_forced_chunk_cleanup(directory / "interrupted-native-files" / chunks, directory / "final-native-files" / chunks)
    verify_saved_economies(directory / "interrupted-native-files", fault, False)
    verify_saved_economies(directory / "final-native-files", resume, True)
    return {"schema": 1, "status": "passed", "source": host["source"], "source_mode": host["source_mode"],
            "native_source_marker": marker, "runtime_profile": PROFILE, "scope": SCOPE,
            "prepared_manifest_sha256": prepared["sha256"], **result}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--source", help="Require this exact clean committed source; local diagnostics cannot satisfy it")
    parser.add_argument("--require-os", choices=("Linux", "Windows"))
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = verify_run(args.report, args.source, args.require_os)
    rendered = json.dumps(result, indent=2) + "\n"
    if args.output:
        require(not args.output.exists(), "Verifier output must be new; existing evidence is never overwritten")
        args.output.parent.mkdir(parents=True, exist_ok=True); args.output.write_text(rendered, encoding="utf-8")
    print(rendered, end="")


if __name__ == "__main__":
    main()
