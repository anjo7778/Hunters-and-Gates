"""Verify one orderly same-world native locker reopen pair; never crash/food integration proof."""
from __future__ import annotations

import argparse
from copy import deepcopy
import json
from pathlib import Path
import re
import struct
import uuid

from verify_native_parking_commission import NbtTag, read_nbt, tag, verify_startup_level
from verify_workshop_restart import PROFILE, ROOT, SHA, bounded, digest, exact_uuid, integer, require, verify_manifest

STAGES = ("create", "reopen")
TIMEOUT = 240
POSITION = [-1_699_992, 80, -1_699_992]
REGION = f"region/r.{POSITION[0] >> 9}.{POSITION[2] >> 9}.mca"
NATIVE_CLASS = "NativeSocietyRegionalLockerRestartGameTests"
KEY = "hg_regional_leather_release"
SCOPE = "Orderly second-JVM readback of an already successful native locker marker checkpoint; no enrollment, delivery, crash or power-loss qualification"


def verify_prepared(path, repository=None):
    result = verify_manifest(path, repository)
    record = json.loads(bounded(path, 16 * 1024 * 1024))
    for name in ("addon/src/gameTest/java/com/huntersandgates/test/" + NATIVE_CLASS + ".java",
                 "tools/run_regional_locker_reopen.py", "tools/verify_regional_locker_reopen.py",
                 "tools/verify_native_parking_commission.py", "tests/test_regional_locker_reopen.py"):
        require(name in record["source_files"], "Prepared manifest omits locker input: " + name)
    require(any(name.endswith("/" + NATIVE_CLASS + ".class") for name in record["compiled_files"]),
            "Opt-in normal-server component was not compiled")
    return result


def validate_reports(host, reports, required_os=None):
    """Small negative-testable gate; synthetic controls are never native evidence."""
    require(host.get("schema") == 1 and host.get("status") == "passed"
            and host.get("source_mode") == "exact_committed" and host.get("scope") == SCOPE
            and re.fullmatch(r"[0-9a-f]{40}", str(host.get("source", ""))), "Incomplete exact-source component run")
    run = exact_uuid(host.get("run"))
    require(host.get("runtime_profile") == PROFILE and host.get("timeout_seconds") == TIMEOUT
            and SHA.fullmatch(str(host.get("prepared_manifest_sha256", ""))), "Wrong prepared runtime or process bound")
    require(set(reports) == set(STAGES), "Both original native stage receipts are required")
    processes = host.get("processes")
    require(type(processes) is list and [p.get("stage") for p in processes] == list(STAGES), "Missing, repeated or reordered JVM")
    pids, starts = set(), set()
    reference = reports["create"]
    for process, stage in zip(processes, STAGES):
        row = reports[stage]
        require(row.get("schema") == 1 and row.get("stage") == stage and row.get("status") == "passed"
                and row.get("run") == run and row.get("source") == host["source"]
                and row.get("prepared_manifest_sha256") == host["prepared_manifest_sha256"], "Failed, stale or wrong-source native stage")
        pid = integer(row, "pid", 1, 2**63 - 1); pids.add(pid)
        require(process.get("pid") == pid and process.get("exit_code") == 0 and process.get("timed_out") is False
                and process.get("normal_shutdown") is True, "Actual JVM did not finish normal native saving")
        require(type(process.get("wall_seconds")) in (int, float) and 0 < process["wall_seconds"] <= TIMEOUT + 1,
                "Native process exceeded its bounded run")
        started = row.get("process_started")
        require(type(started) is str and "T" in started and started.endswith("Z"), "Missing JVM start identity")
        starts.add(started)
        for field in ("world", "provider", "file_store", "os", "java", "native_seed", "loaded_mods", "position"):
            require(row.get(field) == reference.get(field), "Original native identity changed: " + field)
        require(row.get("world") == host.get("world") and row["world"] and row.get("position") == POSITION
                and row.get("native_seed") == 606 and row.get("normal_dedicated_server") is True,
                "Normal native world/fixture identity is missing")
        require(str(row.get("java", "")).startswith("21.") and "FileSystemProvider" in str(row.get("provider", ""))
                and row.get("file_store"), "Original Java 21/native filesystem is required")
        if required_os:
            require(row.get("os") == required_os or required_os == "Windows" and str(row.get("os", "")).startswith("Windows"),
                    "Wrong observed native operating system")
        mods = row.get("loaded_mods")
        require(type(mods) is dict and {"huntersgates", "huntersgates_test", "hunter_society", "slrforge"}.issubset(mods),
                "Pinned native owners were not loaded")
        exact_uuid(row.get("locker")); integer(row, "boot_time", 0, 2**63 - 1)
        integer(row, "finished_tick", row["boot_time"], 2**63 - 1)
    require(len(pids) == len(starts) == 2, "The readback must occur in a distinct real JVM")
    create, reopen = reports["create"], reports["reopen"]
    require(create["boot_time"] == 0 and integer(create, "saved_tick", 5, 2**63 - 1) == create["finished_tick"]
            and create.get("checkpoint_failures") == 1, "Creation must retry its single declared callback failure before stopping")
    require(reopen["boot_time"] >= create["saved_tick"] and reopen["finished_tick"] == reopen["boot_time"]
            and reopen.get("checkpoint_failures") == 0 and reopen["locker"] == create["locker"],
            "Reopen must inspect the saved identity before its first tick or new checkpoint")


def validate_barrels(original, expected, disk, live, run, locker):
    require(expected == disk == live and original[0] == expected[0] == "", "Every typed original barrel NBT field must survive native reload")
    unmarked, marked = original[1], expected[1]
    require(tag(unmarked, "id", 8) == "minecraft:barrel"
            and [tag(unmarked, name, 3) for name in ("x", "y", "z")] == POSITION, "Wrong original native barrel position")
    item_kind, items = tag(unmarked, "Items", 9)
    require(item_kind == 10 and len(items) == 2, "Only the two original inventory stacks are permitted")
    inventory = {tag(item.value, "Slot", 1): (tag(item.value, "id", 8), tag(item.value, "count", 3)) for item in items}
    require(inventory == {0: ("minecraft:stick", 7), 4: ("minecraft:leather", 2)}, "Original inventory quantities changed")
    envelopes = [name for name, value in marked.items() if value.kind == 10 and KEY in value.value]
    require(len(envelopes) == 1, "Exactly one native marker envelope is required")
    envelope = envelopes[0]; data = tag(marked, envelope, 10); marker = tag(data, KEY, 10)
    require(set(marker) == {"schema", "locker", "infrastructure", "destination", "pending"}
            and tag(marker, "schema", 3) == 1 and tag(marker, "pending", 1) == 0
            and tag(marker, "infrastructure", 8) == "a" * 64
            and tag(marker, "destination", 8) == "f/0/0/government/0", "Only the exact unapplied fixture identity may be saved")
    identity = tag(marker, "locker", 11)
    require(len(identity) == 4 and str(uuid.UUID(bytes=b"".join(struct.pack(">i", part) for part in identity))) == locker,
            "Original native UUID changed")
    require(tag(data, "fixture_unrelated_owner", 8) == run, "Unrelated original metadata did not survive")
    stripped = deepcopy(marked); stripped[envelope].value.pop(KEY)
    if not stripped[envelope].value and envelope not in unmarked:
        del stripped[envelope]
    require(stripped == unmarked, "Marker enrollment changed original inventory or unrelated metadata")


def verify_run(path, expected_source=None, required_os=None):
    root = path.resolve().parent; host = json.loads(bounded(path)); case = root / "case"
    reports = {stage: json.loads(bounded(case / (stage + "-result.json"))) for stage in STAGES}
    validate_reports(host, reports, required_os)
    if expected_source is not None:
        require(host["source"] == expected_source, "Wrong exact committed source")
    prepared = verify_prepared(root / "prepared-source.json")
    require(prepared["sha256"] == host["prepared_manifest_sha256"], "Prepared class/runtime manifest changed")
    require(host.get("after_create_owner_sha256") == host.get("before_reopen_owner_sha256")
            and set(host.get("before_reopen_owner_sha256", {})) == {"level.dat", REGION}, "The same stopped native files must enter the second JVM")
    for relative, checksum in host["before_reopen_owner_sha256"].items():
        require(digest(case / "before-reopen" / relative) == checksum, "Original stopped native file changed: " + relative)
    for process, stage in zip(host["processes"], STAGES):
        log = bounded(case / (stage + "-console.log"), 32 * 1024 * 1024)
        require(digest(case / (stage + "-console.log")) == process.get("log_sha256")
                and b"All dimensions are saved" in log and b"Stopping server" in log, "Original normal-shutdown log is missing")
        require(digest(case / (stage + "-result.json")) == process.get("report_sha256"), "Native receipt changed after JVM exit")
    create, reopen = reports["create"], reports["reopen"]
    for name, row, field in (("unmarked-barrel.nbt", create, "unmarked_sha256"),
                             ("expected-barrel.nbt", create, "expected_sha256"),
                             ("reopen-disk.nbt", reopen, "disk_sha256"),
                             ("reopen-live.nbt", reopen, "live_sha256"),
                             ("startup-level.nbt", reopen, "startup_level_sha256")):
        require(digest(case / name) == row.get(field), "Original native NBT snapshot changed: " + name)
    require(reopen.get("expected_sha256") == create["expected_sha256"]
            and reopen.get("original_level_sha256") == host["before_reopen_owner_sha256"]["level.dat"]
            and reopen.get("original_region_sha256") == host["before_reopen_owner_sha256"][REGION], "Second JVM used different original bytes")
    decoded = [read_nbt(case / name, 2 * 1024 * 1024, exact_types=True)
               for name in ("unmarked-barrel.nbt", "expected-barrel.nbt", "reopen-disk.nbt", "reopen-live.nbt")]
    validate_barrels(*decoded, host["run"], create["locker"])
    original_level = read_nbt(case / "before-reopen/level.dat", exact_types=True)[1]
    data = tag(original_level, "Data", 10)
    require(tag(data, "Time", 4) == reopen["boot_time"]
            and tag(tag(data, "WorldGenSettings", 10), "seed", 4) == reopen["native_seed"], "Native loader did not retain original level.dat time/seed")
    verify_startup_level(case / "before-reopen/level.dat", case / "startup-level.nbt",
                         host["processes"][1]["launched_utc"], reopen["startup_observed"])
    return {"schema": 1, "status": "passed", "source": host["source"], "run": host["run"],
            "processes": 2, "locker": create["locker"], "prepared": prepared, "scope": SCOPE}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, required=True); parser.add_argument("--source", required=True)
    parser.add_argument("--require-os", choices=("Linux", "Windows"))
    options = parser.parse_args()
    print(json.dumps(verify_run(options.report, options.source, options.require_os), indent=2))
