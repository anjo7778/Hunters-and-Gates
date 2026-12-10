"""Negative checker controls; these synthetic reports are not native qualification."""
from copy import deepcopy
import gzip
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_monster_save_migration as gate
from test_workshop_restart import prepared_manifest


def fixture():
    run = "00000000-0000-4000-8000-000000000001"
    common = {"schema": 1, "status": "passed", "source": "a" * 40, "run": run,
              "provider": "sun.nio.fs.WindowsFileSystemProvider", "file_store": "NTFS", "os": "Windows 11",
              "java": "21.0.13", "native_seed": 107,
              "loaded_mods": dict.fromkeys(("huntersgates", "huntersgates_test", "slrforge", "hunter_society"), "fixture"),
              "golden_sha256": {name: row[0] for name, row in gate.GOLDENS.items()}}
    reports = {}
    processes = []
    for index, stage in enumerate(gate.STAGES):
        report = {**deepcopy(common), "stage": stage, "pid": index + 100, "process_started": f"2026-12-07T12:0{index}:00Z",
                  "world": "C:/fixture/" + ("original" if stage == "seed" else "working-copy") + "/native-world",
                  "boot_time": index * 4, "finished_tick": (index + 1) * 4, "owners": {}}
        for name in gate.CASES:
            inner = (gate.GOLDENS[name][2] if stage == "seed" else 12) if name in gate.GOLDENS else (13 if name == "future-inner-schema" else 11)
            report["owners"][name] = {"alias": gate.alias(name), "file": gate.owner_path(name),
                    "file_sha256": ("b" if stage == "seed" else "c") * 64,
                    "payload_sha256": "d" * 64, "payload_size": 950, "outer_schema": 1, "inner_schema": inner}
        if stage != "seed":
            report["input_owner_sha256"] = {name: row["file_sha256"] for name, row in reports[gate.STAGES[index - 1]]["owners"].items()}
            report["checks"] = {}
            for name in gate.CASES:
                if name not in gate.GOLDENS:
                    report["checks"][name] = {"quarantined": True, "state_access_refused": True, "complete_payload_preserved": True}
                    continue
                intelligence = gate.GOLDENS[name][4]
                check = {"healthy": True, "colony": gate.COLONY, "individual": gate.INDIVIDUAL, "lease": gate.LEASE,
                         "mission": gate.MISSION, "completed_day": 73, "mission_status": "OUTBOUND",
                         "mission_departed_day": 73, "mission_due_day": 74, "departure_elapsed_tick": 1_752_000,
                         "objectives": gate.GOLDENS[name][3], "intelligence": intelligence, "duplicate_refused": intelligence,
                         "fresh_report_control": True, "serialized_state_unchanged": True, "canonical_state_sha256": "d" * 64,
                         "original_objective_exact": gate.GOLDENS[name][3], "original_fact_exact": intelligence}
                if intelligence:
                    check.update(event=gate.EVENT, observed_tick=1_752_100, delivered_tick=1_752_100, delivered_day=73, exposures=1)
                report["checks"][name] = check
        reports[stage] = report
        processes.append({"stage": stage, "pid": index + 100, "exit_code": 0, "timed_out": False, "wall_seconds": 2.0})
    ready = {**deepcopy(reports["seed"]), "status": "holding_actual_minecraft_lock"}
    host = {"schema": 1, "status": "passed", "source": common["source"], "source_mode": "exact_committed", "run": run,
            "runtime_profile": gate.PROFILE, "timeout_seconds": 240, "processes": processes,
            "original_world_unchanged": True, "backup_unchanged": True, "copy_was_byte_identical": True,
            "live_backup": {"minecraft_pid": 100, "backup_pid": 999, "process_alive_before": True,
                            "process_alive_after": True, "exit_code": 1, "destination_absent": True,
                            "world": reports["seed"]["world"], "stderr_sha256": "e" * 64}}
    return host, reports, ready


def prepared():
    value = prepared_manifest(gate.PROFILE)
    for name in ("run_monster_save_migration.py", "verify_monster_save_migration.py", "world_backup.py",
                 "verify_native_parking_commission.py", "native_parking_profiles.py"):
        value["source_files"]["tools/" + name] = "a" * 64
    value["source_files"]["tests/test_monster_save_migration.py"] = "a" * 64
    value["source_files"][".github/workflows/legacy-save-migration.yml"] = "a" * 64
    value["source_files"]["addon/src/gameTest/java/com/huntersandgates/test/MonsterSaveMigrationServer.java"] = "a" * 64
    value["compiled_files"]["addon/build/classes/java/gameTest/com/huntersandgates/test/MonsterSaveMigrationServer.class"] = "b" * 64
    for name, row in gate.GOLDENS.items():
        value["source_files"][gate.GOLDEN_DIRECTORY + "/" + name + ".bin"] = row[0]
    return value


def native_nbt(payload, extra=None):
    def named(kind, name, body):
        encoded = name.encode("ascii")
        return bytes((kind,)) + struct.pack(">H", len(encoded)) + encoded + body
    fields = named(3, "schema", struct.pack(">i", 1)) + named(7, "state", struct.pack(">i", len(payload)) + payload)
    if extra:
        text = extra.encode("ascii")
        fields += named(8, "unknown_owner_field", struct.pack(">H", len(text)) + text)
    return gzip.compress(b"\x0a\x00\x00" + named(10, "data", fields + b"\x00")
                         + named(3, "DataVersion", struct.pack(">i", 3955)) + b"\x00", mtime=0)


class NativeMonsterMigrationGateTests(unittest.TestCase):
    def test_policy_accepts_complete_checker_fixture_only(self):
        host, reports, ready = fixture()
        result = gate.validate_reports(host, reports, ready, "Windows")
        self.assertEqual(result["native_processes"], 3)
        self.assertEqual(result["legacy_layouts"], list(gate.GOLDENS))
        self.assertIn("fixture-only", result["scope"])

    def test_all_three_distinct_clean_native_processes_and_deadlines_required(self):
        for mutation in ("missing", "reordered", "reused", "timeout", "deadline", "exit", "status"):
            with self.subTest(mutation=mutation):
                host, reports, ready = fixture()
                if mutation == "missing": reports.pop("reopen")
                elif mutation == "reordered": host["processes"].reverse()
                elif mutation == "reused":
                    reports["reopen"]["pid"] = reports["migrate"]["pid"]
                    reports["reopen"]["process_started"] = reports["migrate"]["process_started"]
                    host["processes"][2]["pid"] = reports["migrate"]["pid"]
                elif mutation == "timeout": host["processes"][1]["timed_out"] = True
                elif mutation == "deadline": host["processes"][1]["wall_seconds"] = 242
                elif mutation == "exit": host["processes"][1]["exit_code"] = 74
                else: reports["migrate"]["status"] = "failed"
                with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")

    def test_native_source_provider_and_original_runtime_cannot_be_substituted(self):
        for field, value in (("source", "b" * 40), ("run", "00000000-0000-4000-8000-000000000002"),
                             ("java", "17.0.1"), ("native_seed", 108), ("loaded_mods", {}), ("provider", "fixture")):
            with self.subTest(field=field):
                host, reports, ready = fixture(); reports["migrate"][field] = value
                with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")
        host, reports, ready = fixture()
        with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Linux")
        host["source_mode"] = "working_tree_diagnostic"
        with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")

    def test_backup_must_refuse_while_real_minecraft_process_is_alive(self):
        for field, value in (("process_alive_before", False), ("process_alive_after", False), ("exit_code", 0),
                             ("destination_absent", False), ("minecraft_pid", 999), ("backup_pid", 100)):
            with self.subTest(field=field):
                host, reports, ready = fixture(); host["live_backup"][field] = value
                with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")
        host, reports, ready = fixture(); ready["status"] = "passed"
        with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")

    def test_only_verified_copy_may_be_migrated_and_same_copy_must_reopen(self):
        for field in ("original_world_unchanged", "backup_unchanged", "copy_was_byte_identical"):
            host, reports, ready = fixture(); host[field] = False
            with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")
        for change in ("original", "different_copy", "wrong_clock", "replaced_owner"):
            host, reports, ready = fixture()
            if change == "original": reports["migrate"]["world"] = reports["seed"]["world"]
            elif change == "different_copy": reports["reopen"]["world"] = "another/native-world"
            elif change == "wrong_clock": reports["reopen"]["boot_time"] += 1
            else: reports["reopen"]["input_owner_sha256"]["schema11-both"] = "f" * 64
            with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")

    def test_each_old_layout_ownership_and_nonvacuous_replay_are_required(self):
        for name in gate.GOLDENS:
            for field, value in (("mission", gate.LEASE), ("individual", gate.COLONY), ("departure_elapsed_tick", 1_752_100),
                                 ("fresh_report_control", False), ("serialized_state_unchanged", False), ("healthy", False)):
                host, reports, ready = fixture(); reports["migrate"]["checks"][name][field] = value
                with self.subTest(name=name, field=field), self.assertRaises(ValueError):
                    gate.validate_reports(host, reports, ready, "Windows")
        for field, value in (("observed_tick", 73), ("delivered_tick", 73), ("exposures", 2), ("duplicate_refused", False)):
            host, reports, ready = fixture(); reports["migrate"]["checks"]["schema11-both"][field] = value
            with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")

    def test_no_missing_legacy_owner_or_current_schema_claim_from_old_bytes(self):
        for stage in gate.STAGES:
            host, reports, ready = fixture(); reports[stage]["owners"].pop("schema10-intelligence")
            with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")
        host, reports, ready = fixture(); reports["migrate"]["owners"]["schema11-both"]["inner_schema"] = 11
        with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")
        host, reports, ready = fixture(); reports["reopen"]["checks"]["future-inner-schema"]["quarantined"] = False
        with self.assertRaises(ValueError): gate.validate_reports(host, reports, ready, "Windows")

    def test_prepared_manifest_requires_compiled_fixture_and_genuine_source_payloads(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "manifest.json"
            value = prepared(); path.write_text(json.dumps(value))
            gate.verify_prepared(path)
            for mutation in ("compiled", "golden", "host"):
                value = prepared()
                if mutation == "compiled":
                    value["compiled_files"] = {name: sha for name, sha in value["compiled_files"].items() if "MonsterSaveMigrationServer" not in name}
                elif mutation == "golden":
                    value["source_files"][gate.GOLDEN_DIRECTORY + "/schema10-objectives.bin"] = "f" * 64
                else: value["source_files"].pop("tools/world_backup.py")
                path.write_text(json.dumps(value))
                with self.assertRaises(ValueError): gate.verify_prepared(path)

    def test_retained_nbt_is_independently_read_and_original_payloads_are_exact(self):
        goldens = {name: (ROOT / gate.GOLDEN_DIRECTORY / (name + ".bin")).read_bytes() for name in gate.GOLDENS}
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "owner.dat"
            for name in gate.CASES:
                payload = goldens.get(name, goldens["schema11-both"])
                if name == "future-inner-schema": payload = struct.pack(">i", 13) + payload[4:]
                if name == "truncated-inner-state": payload = payload[:-1]
                extra = None if name in gate.GOLDENS else "preserve-entire-original-" + name
                path.write_bytes(native_nbt(payload, extra))
                observed = {"file_sha256": gate.digest(path), "payload_size": len(payload),
                            "payload_sha256": hashlib.sha256(payload).hexdigest(), "inner_schema": struct.unpack(">i", payload[:4])[0]}
                self.assertEqual(gate.verify_owner(path, name, "seed", observed, goldens), payload)
                altered = payload[:-1] + bytes((payload[-1] ^ 1,))
                path.write_bytes(native_nbt(altered, extra))
                observed.update(file_sha256=gate.digest(path), payload_sha256=hashlib.sha256(altered).hexdigest())
                with self.subTest(name=name), self.assertRaises(ValueError):
                    gate.verify_owner(path, name, "seed", observed, goldens)

    def test_workflow_is_separate_bounded_and_has_both_actual_providers(self):
        text = (ROOT / ".github/workflows/legacy-save-migration.yml").read_text()
        for token in ("workflow_call:", "ubuntu-latest", "windows-latest", "timeout-minutes: 30", "github.sha",
                      "run_monster_save_migration.py", "verify_monster_save_migration.py", "prepareWorkshopRestartEnvironment"):
            self.assertIn(token, text)
        self.assertEqual(gate.TIMEOUT, 240)
        native = (ROOT / "addon/src/gameTest/java/com/huntersandgates/test/MonsterSaveMigrationServer.java").read_text()
        self.assertIn('level.getDataStorage().get(new SavedData.Factory<>', native)
        self.assertIn("MonsterSocietySavedData::load", native)
        self.assertNotIn("MonsterSocietyServer.existingData", native)


if __name__ == "__main__":
    unittest.main()
