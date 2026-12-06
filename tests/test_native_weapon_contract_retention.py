import hashlib
import json
import os
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import collect_addon_results as evidence


class NativeWeaponContractRetentionTests(unittest.TestCase):
    SOURCE = "a" * 40
    NONCE = "50eef1ac-2abc-4a15-8b27-557ad33ac30e"
    PROFILE = "pack-no-cities-no-transport-society-legacy-city-provider-no-tacz"

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.build = self.root / "build"
        self.output = self.root / "collected"
        self.run = self.build / "gametest-world"
        self.receipts = self.run / "native-weapon-contracts"
        self.receipts.mkdir(parents=True)
        self.manifest_path = self.run / "native-weapon-contract-run.json"
        self.manifest = {
            "schema": 1, "kind": "native_weapon_contract_run_v1",
            "source_commit": self.SOURCE, "runtime_profile": self.PROFILE,
            "run_nonce": self.NONCE, "generated_at": "2026-12-06T01:40:00Z",
            "ci_run_id": "123", "ci_run_attempt": "1", "ci_job": "native-modern",
            "source_files": {"addon/build.gradle": "b" * 64},
        }
        self.write_manifest()

    def write_manifest(self):
        raw = (json.dumps(self.manifest, indent=2) + "\r\n").encode()
        self.manifest_path.write_bytes(raw)
        return raw

    def write_case(self, name="case.json", **changes):
        case = {
            "schema": 1, "kind": "native_weapon_contract_case_v1",
            "source_commit": self.SOURCE, "runtime_profile": self.PROFILE,
            "run_nonce": self.NONCE, "test_name": name.removesuffix(".json"),
            "item": "huntersgates:primordium_earthshaker", "role": "TANKER",
            "scenario": "native_ai", "status": "native_assertions_completed",
            "native_rows": [{"ordinal": 1, "hit": False}, {"ordinal": 2, "hit": False}],
            "assessment": {"verdict": "MISSES_ONLY", "errors": []},
        }
        case.update(changes)
        raw = (json.dumps(case, indent=2) + "\r\n").encode()
        (self.receipts / name).write_bytes(raw)
        return raw

    def collect(self, *, source=SOURCE, environment=None):
        with patch.dict(os.environ, environment or {}, clear=True):
            return evidence.retain_native_weapon_contracts(self.build, self.output, source)

    def retained(self, name):
        return self.output / "native-weapon-contracts/full/receipts" / name

    def test_original_success_failure_and_empty_absence_are_preserved_without_verdict_changes(self):
        manifest_bytes = self.manifest_path.read_bytes()
        completed = self.write_case("ai.json")
        failed = self.write_case("failure.json", scenario="controlled_hit", status="native_failure",
                                 native_rows=[], native_error="Original native assertion failed",
                                 assessment={"verdict": "INVALID", "errors": ["native failure"]})
        absent = self.build / "gametest-without-society"
        (absent / "native-weapon-contracts").mkdir(parents=True)
        absent_manifest = {**self.manifest, "runtime_profile": self.PROFILE.replace("-society-", "-no-society-")}
        (absent / "native-weapon-contract-run.json").write_text(json.dumps(absent_manifest))

        result = self.collect()
        full = result["profiles"]["full"]
        self.assertEqual(self.retained("ai.json").read_bytes(), completed)
        self.assertEqual(self.retained("failure.json").read_bytes(), failed)
        self.assertEqual((self.retained("ai.json").parents[1] / "native-weapon-contract-run.json").read_bytes(), manifest_bytes)
        self.assertEqual(full["files_seen"], 2)
        self.assertEqual(full["files_retained"], 2)
        self.assertEqual(full["manifest"]["sha256"], hashlib.sha256(manifest_bytes).hexdigest())
        self.assertEqual(full["errors"], [])
        by_name = {Path(record["source"]).name: record for record in full["receipts"]}
        self.assertEqual(by_name["ai.json"]["sha256"], hashlib.sha256(completed).hexdigest())
        self.assertEqual(by_name["ai.json"]["original_assessment_verdict"], "MISSES_ONLY")
        self.assertEqual(by_name["failure.json"]["status"], "native_failure")
        self.assertEqual(by_name["failure.json"]["errors"], [])
        self.assertNotIn("status", result)
        self.assertNotIn("passed", result)
        self.assertFalse((self.output / "result.json").exists())
        absence = result["profiles"]["without-society"]
        self.assertTrue(absence["receipt_directory_present"])
        self.assertEqual(absence["files_seen"], 0)
        self.assertEqual(absence["errors"], [])
        self.assertEqual(absence["manifest"]["errors"], [])

    def test_stale_nonce_is_explicit_and_original_bytes_are_not_rewritten(self):
        raw = self.write_case(run_nonce="1acb0765-e61e-4c61-97ab-47a981ca5d9a")
        result = self.collect()["profiles"]["full"]
        self.assertEqual(result["manifest"]["errors"], [])
        self.assertIn("run_nonce_mismatch", result["receipts"][0]["errors"])
        self.assertEqual(self.retained("case.json").read_bytes(), raw)
        self.assertEqual((self.receipts / "case.json").read_bytes(), raw)

    def test_wrong_source_and_same_source_ci_rerun_cannot_be_mistaken_for_current_capture(self):
        self.write_case()
        changed_source = self.collect(source="c" * 40)["profiles"]["full"]
        self.assertIn("source_commit_mismatch", changed_source["manifest"]["errors"])
        self.assertIn("expected_source_commit_mismatch", changed_source["receipts"][0]["errors"])
        rerun = self.collect(environment={"GITHUB_RUN_ID": "123", "GITHUB_RUN_ATTEMPT": "2",
                                          "GITHUB_JOB": "native-modern"})["profiles"]["full"]
        self.assertIn("ci_run_attempt_mismatch", rerun["manifest"]["errors"])
        self.assertIn("run_manifest_invalid", rerun["receipts"][0]["errors"])
        other_profile = self.write_case(runtime_profile="pack-cities-transport-no-society-no-tacz")
        mismatch = self.collect()["profiles"]["full"]["receipts"][0]
        self.assertIn("runtime_profile_mismatch", mismatch["errors"])
        self.assertEqual(self.retained("case.json").read_bytes(), other_profile)

    def test_row_file_and_manifest_bounds_report_loss_without_truncating_original_json(self):
        rows = self.write_case("rows.json", native_rows=[{}] * 129)
        oversized = b" " * (128 * 1024 + 1)
        (self.receipts / "large.json").write_bytes(oversized)
        full = self.collect()["profiles"]["full"]
        records = {Path(record["source"]).name: record for record in full["receipts"]}
        self.assertIn("native_row_limit_exceeded", records["rows.json"]["errors"])
        self.assertEqual(self.retained("rows.json").read_bytes(), rows)
        self.assertIn("file_size_limit_exceeded", records["large.json"]["errors"])
        self.assertEqual(records["large.json"]["source_bytes"], len(oversized))
        self.assertIsNone(records["large.json"]["sha256"])
        self.assertFalse(self.retained("large.json").exists())
        self.manifest_path.write_bytes(b" " * (16 * 1024 + 1))
        full = self.collect()["profiles"]["full"]
        self.assertIn("file_size_limit_exceeded", full["manifest"]["errors"])
        self.assertIsNone(full["manifest"]["retained_file"])
        self.assertFalse((self.output / "native-weapon-contracts/full/native-weapon-contract-run.json").exists())

    def test_file_overflow_is_counted_and_retention_is_deterministic(self):
        for number in reversed(range(65)):
            self.write_case(f"case_{number:03}.json", native_rows=[])
        full = self.collect()["profiles"]["full"]
        self.assertTrue(full["directory_enumeration_complete"])
        self.assertEqual(full["files_seen"], 65)
        self.assertEqual(full["files_retained"], 64)
        self.assertEqual(full["overflow_files"], 1)
        self.assertIn("file_count_limit_exceeded", full["errors"])
        self.assertEqual([Path(record["source"]).name for record in full["receipts"]],
                         [f"case_{number:03}.json" for number in range(64)])
        self.assertFalse(self.retained("case_064.json").exists())

    def test_partial_failure_capture_and_read_failure_remain_explicit(self):
        partial = b'{"schema":1,"status":"native_failure","native_error":"unfinished'
        (self.receipts / "partial.json").write_bytes(partial)
        self.write_case("unreadable.json", status="native_failure")
        original_open = Path.open

        def denied(path, *args, **kwargs):
            if path == self.receipts / "unreadable.json":
                raise PermissionError("Simulated original capture read failure")
            return original_open(path, *args, **kwargs)

        with patch.object(Path, "open", denied):
            full = self.collect()["profiles"]["full"]
        records = {Path(record["source"]).name: record for record in full["receipts"]}
        self.assertEqual(self.retained("partial.json").read_bytes(), partial)
        self.assertTrue(any(error.startswith("invalid_json:") for error in records["partial.json"]["errors"]))
        self.assertIn("read_failed:PermissionError", records["unreadable.json"]["errors"])
        self.assertIsNone(records["unreadable.json"]["retained_file"])
        self.assertFalse(self.retained("unreadable.json").exists())

    def test_missing_current_capture_removes_only_stale_collector_outputs(self):
        self.write_case()
        self.collect()
        world = self.run / "world/original-save.dat"
        world.parent.mkdir()
        world.write_bytes(b"untouched native world bytes")
        self.manifest_path.unlink()
        shutil.rmtree(self.receipts)
        full = self.collect()["profiles"]["full"]
        self.assertIn("missing", full["manifest"]["errors"])
        self.assertIn("receipt_directory_missing", full["errors"])
        self.assertEqual(full["files_retained"], 0)
        self.assertFalse(self.retained("case.json").exists())
        self.assertFalse((self.output / "native-weapon-contracts/full/native-weapon-contract-run.json").exists())
        self.assertEqual(world.read_bytes(), b"untouched native world bytes")

    def test_linked_manifest_or_case_is_not_read_as_original_capture(self):
        outside = self.root / "outside.json"
        outside.write_text('{"original":"not in this native run"}')
        (self.receipts / "linked.json").symlink_to(outside)
        self.manifest_path.unlink()
        self.manifest_path.symlink_to(outside)
        full = self.collect()["profiles"]["full"]
        self.assertIn("not_a_regular_file", full["manifest"]["errors"])
        self.assertIn("not_a_regular_file", full["receipts"][0]["errors"])
        self.assertEqual(full["files_retained"], 0)
        self.assertEqual(outside.read_text(), '{"original":"not in this native run"}')


if __name__ == "__main__":
    unittest.main()
