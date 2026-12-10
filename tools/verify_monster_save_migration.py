"""Read-only qualification of genuine legacy ecology payloads in native fixture worlds.

These test-only owner aliases exercise Minecraft's real disk adapter. They do
not assert that an older Minecraft executable created the surrounding world,
or that a player's unrelated world schemas have been migrated.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import struct

import world_backup
from verify_native_parking_commission import read_nbt, tag
from verify_workshop_restart import (PROFILE, ROOT, SHA, bounded, digest, exact_uuid,
                                     hashes, integer, require, verify_manifest)

GOLDENS = {
    "schema10-objectives": ("813821775f0caa7454902f1ba117dab43a4938629a1deb36c33b8386a103cff9", 789, 10, True, False),
    "schema10-intelligence": ("924a962d978f80f85d7c0bd5078a2e3c10cb0fdbb58af9756706925f7c1269b0", 790, 10, False, True),
    "schema11-both": ("864136625ec28672d786bdf6a0c03d33ddfbca571a05666bd534af0c6cf36cb5", 941, 11, True, True),
}
CASES = (*GOLDENS, "future-inner-schema", "truncated-inner-state")
STAGES = ("seed", "migrate", "reopen")
GOLDEN_DIRECTORY = "addon/src/test/resources/com/huntersandgates/monster/legacy-intelligence"
NATIVE_CLASS = "MonsterSaveMigrationServer"
TIMEOUT = 240
COLONY = "4c2224dd-2622-3554-8fc2-daca438e01df"
INDIVIDUAL = "1304f9da-d7c1-313c-8647-35be4023190f"
LEASE = "c319bff3-0a8b-3e9b-a03f-02525cc34a7a"
MISSION = "8436a284-5011-31e5-b30d-fca399763a22"
EVENT = "00000000-0000-004c-0000-000000000002"
INVENTORIES = ("original-stopped", "backup-created", "copy-before-migrate", "copy-after-migrate",
               "original-after-migrate", "copy-before-reopen", "copy-after-reopen", "original-after-reopen",
               "backup-after-reopen")
SCOPE = "native fixture-only SavedData aliases; genuine old-code payloads, verified stopped-world copy, separate-process schema12 reopen"


def alias(name):
    require(name in CASES, "Unknown migration owner")
    return "huntersgates_migration_" + name.replace("-", "_")


def owner_path(name):
    return "data/" + alias(name) + ".dat"


def canonical_sha(value):
    return hashlib.sha256(json.dumps(value, sort_keys=True, separators=(",", ":")).encode()).hexdigest()


def verify_prepared(path, repository=None):
    result = verify_manifest(path, repository)
    record = json.loads(bounded(path, 16 * 1024 * 1024))
    source = record["source_files"]
    for relative in ("addon/src/gameTest/java/com/huntersandgates/test/" + NATIVE_CLASS + ".java",
                     "tools/run_monster_save_migration.py", "tools/verify_monster_save_migration.py",
                     "tools/world_backup.py", "tools/verify_native_parking_commission.py",
                     "tools/native_parking_profiles.py", "tests/test_monster_save_migration.py",
                     ".github/workflows/legacy-save-migration.yml"):
        require(relative in source, "Prepared exact-source manifest omits migration input: " + relative)
    for name, (checksum, *_rest) in GOLDENS.items():
        require(source.get(f"{GOLDEN_DIRECTORY}/{name}.bin") == checksum, "Prepared manifest lost genuine historical bytes")
    require(any(key.endswith("/" + NATIVE_CLASS + ".class") for key in record["compiled_files"]),
            "Native migration fixture was not compiled")
    return result


def validate_reports(host, reports, ready, required_os=None):
    """Negative-testable policy, never a native result producer."""
    require(type(host) is dict and host.get("schema") == 1 and host.get("status") == "passed", "Incomplete native migration run")
    require(host.get("source_mode") == "exact_committed" and re.fullmatch(r"[0-9a-f]{40}", str(host.get("source", ""))),
            "Clean exact committed source is mandatory")
    run = exact_uuid(host.get("run"))
    require(host.get("runtime_profile") == PROFILE and host.get("timeout_seconds") == TIMEOUT, "Original runtime and 240-second bounds required")
    require(type(reports) is dict and set(reports) == set(STAGES), "All three original native processes are required")
    processes = host.get("processes")
    require(type(processes) is list and [item.get("stage") for item in processes] == list(STAGES), "Missing, repeated or reordered native process")
    identities = set()
    reference = reports["seed"]
    for process, stage in zip(processes, STAGES):
        row = reports[stage]
        require(type(row) is dict and row.get("schema") == 1 and row.get("status") == "passed"
                and row.get("stage") == stage and row.get("run") == run and row.get("source") == host["source"],
                "Failed, stale or wrong-stage native evidence")
        require(process.get("exit_code") == 0 and process.get("timed_out") is False, "Native process did not finish cleanly")
        pid = integer(row, "pid", 1, 2**63 - 1)
        require(process.get("pid") == pid and type(process.get("wall_seconds")) in (int, float)
                and 0 < process["wall_seconds"] <= TIMEOUT + 1, "Wrong native launch identity or deadline")
        began = row.get("process_started")
        require(type(began) is str and "T" in began and began.endswith("Z"), "Missing original JVM start identity")
        identities.add((pid, began))
        for field in ("source", "run", "provider", "file_store", "os", "java", "native_seed", "loaded_mods", "golden_sha256"):
            require(row.get(field) == reference.get(field), "Native runtime or original fixture changed across processes: " + field)
        require(row.get("native_seed") == 107 and str(row.get("java", "")).startswith("21."), "Actual pinned native seed/Java required")
        require("FileSystemProvider" in str(row.get("provider", "")) and row.get("file_store"), "Actual native file provider required")
        if required_os == "Windows":
            require(str(row.get("os", "")).startswith("Windows"), "Actual Minecraft on Windows is required")
        elif required_os == "Linux":
            require(row.get("os") == "Linux", "Actual Minecraft on Linux is required")
        mods = row.get("loaded_mods")
        require(type(mods) is dict and {"huntersgates", "huntersgates_test", "slrforge", "hunter_society"}.issubset(mods),
                "Original full native owners must actually be loaded")
        require(row.get("golden_sha256") == {name: value[0] for name, value in GOLDENS.items()}, "Original golden identities changed")
        integer(row, "boot_time", 0, 2**63 - 1)
        integer(row, "finished_tick", row["boot_time"], 2**63 - 1)
        owners = row.get("owners")
        require(type(owners) is dict and set(owners) == set(CASES), "Every exact native owner alias must be retained")
        for name, owner in owners.items():
            require(owner.get("alias") == alias(name) and owner.get("file") == owner_path(name)
                    and owner.get("outer_schema") == 1 and SHA.fullmatch(str(owner.get("file_sha256", "")))
                    and SHA.fullmatch(str(owner.get("payload_sha256", ""))), "Malformed or substituted native owner")
            integer(owner, "payload_size", 4, 8_000_000)
            expected_schema = (GOLDENS[name][2] if stage == "seed" else 12) if name in GOLDENS else (13 if name == "future-inner-schema" else 11)
            require(owner.get("inner_schema") == expected_schema, "Actual persisted payload has wrong schema")
        if stage != "seed":
            checks = row.get("checks")
            require(type(checks) is dict and set(checks) == set(CASES), "Every migrated/quarantined owner must be checked")
            require(set(hashes(row.get("input_owner_sha256"), len(CASES))) == set(CASES), "Missing actual native loader input hashes")
            for name, result in checks.items():
                if name not in GOLDENS:
                    require(result == {"quarantined": True, "state_access_refused": True, "complete_payload_preserved": True},
                            "Future/corrupt data must remain completely quarantined")
                    continue
                _sha, _size, _schema, objectives, intelligence = GOLDENS[name]
                expected = {"healthy": True, "colony": COLONY, "individual": INDIVIDUAL, "lease": LEASE,
                            "mission": MISSION, "completed_day": 73, "mission_status": "OUTBOUND", "mission_departed_day": 73,
                            "mission_due_day": 74, "departure_elapsed_tick": 1_752_000, "objectives": objectives,
                            "intelligence": intelligence, "duplicate_refused": intelligence, "fresh_report_control": True,
                            "serialized_state_unchanged": True, "original_objective_exact": objectives, "original_fact_exact": intelligence}
                require(all(type(result.get(key)) is type(value) and result[key] == value for key, value in expected.items()),
                        "Historical identities, ownership, mission cutoff or nonvacuous replay checks failed")
                if intelligence:
                    require(all(result.get(key) == value for key, value in {"event": EVENT, "observed_tick": 1_752_100,
                            "delivered_tick": 1_752_100, "delivered_day": 73, "exposures": 1}.items()), "Original fact was rescaled or replayed")
                require(result.get("canonical_state_sha256") == owners[name]["payload_sha256"], "Native disk does not contain checked state")
    require(len(identities) == 3, "Seed, migration and reopen must occur in three separate JVMs")
    require(reference.get("world") != reports["migrate"].get("world") and reports["migrate"].get("world") == reports["reopen"].get("world"),
            "Migrate only the verified copy, then reopen that same copied world")
    require(reports["migrate"]["boot_time"] == reference["finished_tick"]
            and reports["reopen"]["boot_time"] == reports["migrate"]["finished_tick"], "Original native level.dat time did not reopen")
    for old, new in (("seed", "migrate"), ("migrate", "reopen")):
        require(reports[new]["input_owner_sha256"] == {name: owner["file_sha256"] for name, owner in reports[old]["owners"].items()},
                "Native files were replaced between processes")
    require(reports["migrate"]["checks"] == reports["reopen"]["checks"], "Persisted history or replay changed after native reopen")
    require(reports["migrate"]["owners"] == reports["reopen"]["owners"], "Native reopen changed retained owner bytes")
    require(ready.get("status") == "holding_actual_minecraft_lock" and ready.get("source") == host["source"]
            and ready.get("run") == run and ready.get("pid") == reference["pid"]
            and ready.get("world") == reference["world"] and ready.get("owners") == reference["owners"],
            "Missing original live Minecraft lock barrier")
    live = host.get("live_backup")
    require(type(live) is dict and live.get("minecraft_pid") == reference["pid"]
            and live.get("process_alive_before") is True and live.get("process_alive_after") is True
            and live.get("exit_code") == 1 and live.get("destination_absent") is True
            and live.get("world") == reference["world"]
            and live.get("backup_pid") != reference["pid"], "Backup must refuse the actual running Minecraft world's lock")
    integer(live, "backup_pid", 1, 2**63 - 1)
    require(SHA.fullmatch(str(live.get("stderr_sha256", ""))), "Retain the actual backup refusal log")
    require(host.get("original_world_unchanged") is True and host.get("backup_unchanged") is True
            and host.get("copy_was_byte_identical") is True, "Stopped original/backup integrity is mandatory")
    return {"schema": 1, "status": "passed", "source": host["source"], "run": run, "provider": reference["provider"],
            "file_store": reference["file_store"], "os": reference["os"], "native_processes": 3,
            "legacy_layouts": list(GOLDENS), "quarantine_controls": list(CASES[3:]), "scope": SCOPE}


def verify_owner(path, name, stage, observation, goldens):
    require(path.stat().st_size <= 1024 * 1024 and digest(path) == observation["file_sha256"], "Retained native owner bytes changed")
    data = tag(read_nbt(path, limit=1024 * 1024), "data", 10)
    require(tag(data, "schema", 3) == 1, "Wrong real SavedData wrapper")
    payload = tag(data, "state", 7)
    require(len(payload) == observation["payload_size"] and hashlib.sha256(payload).hexdigest() == observation["payload_sha256"]
            and struct.unpack(">i", payload[:4])[0] == observation["inner_schema"], "Actual NBT differs from the native observation")
    if stage == "seed" and name in GOLDENS:
        require(payload == goldens[name] and set(data) == {"schema", "state"}, "Native seed must contain unchanged genuine old bytes")
    if name not in GOLDENS:
        expected = (struct.pack(">i", 13) + goldens["schema11-both"][4:]) if name == "future-inner-schema" else goldens["schema11-both"][:-1]
        require(payload == expected and set(data) == {"schema", "state", "unknown_owner_field"}
                and tag(data, "unknown_owner_field", 8) == "preserve-entire-original-" + name, "Quarantine altered complete original data")
    return payload


def verify_run(path, expected_source, required_os=None):
    root = path.resolve().parent
    host = json.loads(bounded(path))
    require(host.get("source") == expected_source, "Evidence source differs from exact reviewed checkout")
    prepared = verify_prepared(root / "prepared-source.json")
    require(host.get("prepared_manifest_sha256") == prepared["sha256"], "Prepared exact-source/compiled identity changed")
    reports = {stage: json.loads(bounded(root / ("original" if stage == "seed" else "working-copy") / (stage + "-result.json"))) for stage in STAGES}
    ready = json.loads(bounded(root / "original/seed-ready.json"))
    result = validate_reports(host, reports, ready, required_os)
    goldens = {}
    for name, (checksum, size, *_rest) in GOLDENS.items():
        raw = bounded(root / "original/golden-inputs" / (name + ".bin"), 1024)
        require(len(raw) == size and hashlib.sha256(raw).hexdigest() == checksum, "Retained genuine fixture changed")
        goldens[name] = raw
    for process, stage in zip(host["processes"], STAGES):
        folder = root / ("original" if stage == "seed" else "working-copy")
        require(digest(folder / (stage + "-console.log")) == process.get("log_sha256"), "Original native console was replaced")
        for name in CASES:
            verify_owner(root / "owner-files" / stage / (alias(name) + ".dat"), name, stage, reports[stage]["owners"][name], goldens)
    refusal = bounded(root / "live-backup-stderr.log", 1024 * 1024)
    require(hashlib.sha256(refusal).hexdigest() == host["live_backup"]["stderr_sha256"]
            and b"World session lock unavailable; close Minecraft and retry" in refusal, "Wrong actual Minecraft lock refusal")
    records = {name: json.loads(bounded(root / "inventories" / (name + ".json"), 16 * 1024 * 1024)) for name in INVENTORIES}
    reference = records["original-stopped"]
    for name in ("backup-created", "copy-before-migrate", "original-after-migrate", "original-after-reopen", "backup-after-reopen"):
        require(records[name] == reference, "Original stopped world, backup or initial migration copy differs: " + name)
    require(records["copy-before-reopen"] == records["copy-after-migrate"], "Migrated world changed before native reopen")
    require(world_backup.describe(root / "original/native-world", source=True) == reference,
            "Retained original world was changed by migration/reopen")
    require(world_backup.verify(root / "verified-backup") == reference, "Original stopped-world backup is not intact")
    require(world_backup.describe(root / "working-copy/native-world", source=True) == records["copy-after-reopen"],
            "Retained copied world differs from actual final native shutdown")
    for stage, inventory in (("seed", reference), ("migrate", records["copy-after-migrate"]), ("reopen", records["copy-after-reopen"])):
        for name in CASES:
            require(inventory["files"].get(owner_path(name), {}).get("sha256") == reports[stage]["owners"][name]["file_sha256"],
                    "Current serialized schema check must match files after native shutdown")
    for folder, stage in (("original", "seed"), ("working-copy", "reopen")):
        data = tag(read_nbt(root / folder / "native-world/level.dat", limit=16 * 1024 * 1024), "Data", 10)
        require(tag(data, "Time", 4) == reports[stage]["finished_tick"], "Actual native saved clock differs after shutdown")
    result["original_inventory_sha256"] = canonical_sha(reference)
    result["prepared_manifest_sha256"] = prepared["sha256"]
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--require-os", choices=("Linux", "Windows"), required=True)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = verify_run(args.report, args.source, args.require_os)
    text = json.dumps(result, indent=2) + "\n"
    if args.output:
        require(not args.output.exists(), "Do not overwrite original qualification receipts")
        args.output.write_text(text, encoding="utf-8")
    print(text, end="")


if __name__ == "__main__":
    main()
