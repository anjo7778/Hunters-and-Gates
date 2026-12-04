"""Reject stale, incomplete or contradicted rendered recognition receipts.

All fixtures here are synthetic verifier inputs, never runtime acceptance evidence.
"""
from copy import deepcopy
from functools import lru_cache
import hashlib
import json
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import unittest
from uuid import UUID
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_recognition_client as verifier

SOURCE = "a" * 40
PLAYER, PROFILE, BODY, NEW_BODY = (str(UUID(int=value)) for value in (1, 2, 3, 4))
NATIVE_CHECKS = {
    "initial": ("actual_owner", "native_registration", "native_clear_callbacks", "canonical_observer",
                "exactly_one_private_memory", "no_rewards", "saved_checkpoint"),
    "reopen": ("actual_owner", "persisted_setting", "persisted_revision", "persisted_cooldowns",
               "persisted_memory", "persisted_counters_rewards", "persisted_native_identity", "no_rewards", "cooldown_no_replay"),
}


@lru_cache(maxsize=5)
def image_fixture(variant=0, blank=False):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\0" + bytes(0 if blank else (x * 17 + y * 31 + variant * 7) % 256
                                   for x in range(640 * 3)) for y in range(360))
    data = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0))
            + chunk(b"tEXt", b"synthetic fixture\0" + b"x" * 1200)
            + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b""))
    _, _, channels, rows = verifier._decode_png(data)
    colors = len({bytes(rows[y][x * channels:(x + 1) * channels])
                  for y in range(0, 360, 9) for x in range(0, 640, 9)})
    return data, colors


def performance_fixture():
    result = {"schema": 1, "status": "pass", "scope": verifier.PERFORMANCE_SCOPE,
              "scan_interval_ticks": 20, "limits_ms": {"p95": 50.0, "max": 250.0},
              "attempt_counter_instrumented": False, "clock_mutated": False,
              "cursor_mutated_by_probe": False, "cases": {}}
    for size in (16, 128):
        # Explicit negative-MSB half first, matching Java's signed UUID comparator.
        ids = [str(UUID(int=(2**127 if index < size // 2 else 0) + index + 100)) for index in range(size)]
        samples = []
        for index in range(32):
            start = (8 + index) * 16 % size
            end = (start + 15) % size
            samples.append({"game_tick": 360 + index * 20, "elapsed_ns": (index + 1) * 100_000,
                            "cursor_before": ids[(start - 1) % size], "cursor_after": ids[end],
                            "spatial_candidates": size, "selector_retained": 16})
        milliseconds = [sample["elapsed_ns"] / 1_000_000 for sample in samples]
        result["cases"][str(size)] = {
            "crowd_size": size, "warmup_passes": 8, "measured_passes": 32, "selector_max_retained": 16,
            "cursor_pages_verified": 40, "measured_unique_candidates": size,
            "measured_full_rotations": 32 * 16 // size, "fixture_entity_ids": ids, "samples": samples,
            "dispatcher_ms": {"samples": 32, "mean": sum(milliseconds) / 32, "p50": 1.6,
                              "p95": 3.1, "p99": 3.2, "max": 3.2},
            "zero_recognition_memories": True, "global_cooldown_unchanged": True,
            "canonical_bodies_continuous": True, "heap_before_bytes": 10000, "heap_after_bytes": 12000,
            "setup_and_audit_excluded": True, "first_game_tick": 200, "last_game_tick": 980,
            "global_checkpoint": -1, "timing_limits_passed": True, "remaining_fixture_bodies": 0,
            "continuous_tick_observations": 781, "minimum_live_fixture_bodies": size,
        }
    return result


def server_fixture():
    identity = {"player_id": PLAYER, "observer_profile_id": PROFILE, "observer_entity_id": BODY}
    baseline = {"native_clears": 25, "civic_clears": 25, "wallet": 100, "xp": 20.0,
                "rank": "E", "learned_skills": [], "ranker_fame": 25,
                "fame_from_gate_clears": 25, "public_reputation": 25}
    prepared = {**identity, **{key: baseline[key] for key in verifier.REWARDS}, "can_edit": True,
                "enabled": False, "policy_revision": 0, "game_tick": 100, "global_tick": -1,
                "observer_tick": -1, "memory_count": 0, "observer_present": True,
                "observer_concealed": True, "observer_distance": 14.0}
    recognized = {**prepared, "enabled": True, "policy_revision": 5, "game_tick": 2000,
                  "global_tick": 2000, "observer_tick": 2000, "memory_count": 1,
                  "observer_concealed": False, "observer_distance": 3.0}
    saved = {**recognized, "game_tick": 2005}
    memory = {"cycle": 0, "kind": "PUBLIC_RECOGNITION", "other": PLAYER,
              "text": "Synthetic private recognition memory", "public_record": False}
    common = {**identity, "initial_body_id": BODY, "country": 0,
              "fixture_provenance": verifier.PROVENANCE, "native_clear_callbacks": 25,
              "baseline": baseline, "saved": saved, "recognition_memory": memory}
    initial = {**common, "prepared": prepared, "recognized": recognized,
               "controls": [{"enabled": enabled, "previous_revision": index, "revision": index + 1,
                             "game_tick": 120 + index * 20}
                            for index, enabled in enumerate((True, False, True, False, True))],
               "checks": dict.fromkeys(NATIVE_CHECKS["initial"], True)}
    reopened = {**common, "reopened": {**saved, "game_tick": 2040},
                "no_replay": {**saved, "game_tick": 2100}, "controls": [],
                "checks": dict.fromkeys(NATIVE_CHECKS["reopen"], True),
                "owned_entities_removed": True, "position_restored": True,
                "reopened_body_id": BODY, "body_identity_preserved": True, "current_canonical_verified": True}
    checkpoint = {**identity, "schema": 1, "initial_body_id": BODY, "country": 0,
                  "observer_name": "Recognition acceptance witness", "baseline": baseline, "saved": saved,
                  "recognition_memory": memory, "position": [0, 100, 0], "observer_position": [3, 100, 0],
                  "return_position": [0, 64, 0], "return_yaw": 0, "return_pitch": 0, "return_no_gravity": False}
    return deepcopy(initial), deepcopy(reopened), deepcopy(checkpoint)


class RecognitionClientEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.evidence = self.root / "recognition-evidence"
        self.evidence.mkdir()
        initial, reopened, native_checkpoint = server_fixture()
        self.checkpoint = {"schema": 1, "source_commit": SOURCE, "world_folder": verifier.WORLD,
                           "process_id": 101, "server": native_checkpoint}
        self.reports = {}
        variant = 0
        for stage, server in (("initial", initial), ("reopen", reopened)):
            report = {"schema": 1, "status": "passed", "source_commit": SOURCE, "scope": verifier.SCOPE,
                      "stage": stage, "process_id": 101 if stage == "initial" else 202,
                      "first_process_id": 0 if stage == "initial" else 101, "world_folder": verifier.WORLD,
                      "run_id": "12345", "run_attempt": "1", "input": verifier.INPUT,
                      "world_frames": 3000, "rendered_frames": 5000, "checks": list(verifier.CHECKS[stage]),
                      "commands": ["enable", "disable"] if stage == "initial" else ["status"],
                      "server": server, "performance": performance_fixture() if stage == "initial" else {},
                      "screenshots": {}, "error": None}
            for index, name in enumerate(verifier.CAPTURES[stage]):
                data, colors = image_fixture(variant)
                variant += 1
                (self.evidence / (name + ".png")).write_bytes(data)
                capture = {"filename": name + ".png", "sha256": hashlib.sha256(data).hexdigest(),
                           "width": 640, "height": 360, "sampled_colors": colors,
                           "render_frame": 100 + index * 100, "world_frame": 50 + index * 20}
                if name == "recognition_greeting":
                    capture.update(rendered_chat=True, translation_key=verifier.GREETING,
                                   resolved_text="Recognition acceptance witness: Your Gate clear record is impressive.")
                else:
                    enabled = name != "recognition_policy_off"
                    capture.update(page="SETTINGS", recognition_enabled=enabled, owner_control_visible=True,
                                   gui_scale=2, policy_row="Public Hunter recognition",
                                   policy_lines=["Nearby greetings: On" if enabled else "Nearby greetings: Off"])
                report["screenshots"][name] = capture
            self.reports[stage] = report
        self.write()

    def write(self):
        data = (json.dumps(self.checkpoint, indent=2) + "\n").encode()
        (self.evidence / "checkpoint.json").write_bytes(data)
        for stage, report in self.reports.items():
            report["checkpoint_sha256"] = hashlib.sha256(data).hexdigest()
            (self.evidence / (stage + ".json")).write_text(json.dumps(report), encoding="utf-8")

    def verify(self):
        return verifier.verify(self.evidence, SOURCE, run_id="12345", run_attempt="1",
                               outcomes={"initial": "success", "reopen": "success"})

    def test_complete_receipts_pass_and_report_scope(self):
        result = self.verify()
        self.assertEqual(result["status"], "passed")
        self.assertEqual(result["screenshots"], 4)
        self.assertEqual(result["process_ids"], [101, 202])
        self.assertIn("neither frame rate", result["performance_scope"])

    def test_native_body_rematerialization_preserves_only_profile_identity(self):
        report = self.reports["reopen"]["server"]
        report.update(observer_entity_id=NEW_BODY, reopened_body_id=NEW_BODY, body_identity_preserved=False)
        for name in ("reopened", "no_replay"):
            report[name]["observer_entity_id"] = NEW_BODY
        self.write()
        self.assertFalse(self.verify()["native_identity"]["body_identity_preserved"])
        report["body_identity_preserved"] = True
        self.write()
        with self.assertRaisesRegex(ValueError, "canonical pointer"):
            self.verify()

    def test_source_run_process_and_checkpoint_must_match(self):
        for key, value in (("source_commit", "b" * 40), ("run_id", "555"), ("run_attempt", "2"),
                           ("process_id", 101), ("first_process_id", 102), ("world_folder", "another-world")):
            with self.subTest(key=key):
                old = self.reports["reopen"][key]
                self.reports["reopen"][key] = value
                self.write()
                with self.assertRaises(ValueError):
                    self.verify()
                self.reports["reopen"][key] = old
        self.write()
        with (self.evidence / "checkpoint.json").open("ab") as stream:
            stream.write(b" ")
        with self.assertRaisesRegex(ValueError, "checkpoint"):
            self.verify()

    def test_native_counter_cooldown_memory_and_profile_drift_fail(self):
        original = deepcopy(self.reports["reopen"]["server"])
        for key, value in (("wallet", 101), ("memory_count", 2), ("global_tick", 2001),
                           ("policy_revision", 6), ("observer_profile_id", NEW_BODY), ("observer_entity_id", NEW_BODY)):
            with self.subTest(key=key):
                self.reports["reopen"]["server"] = deepcopy(original)
                self.reports["reopen"]["server"]["no_replay"][key] = value
                self.write()
                with self.assertRaises(ValueError):
                    self.verify()

    def test_no_replay_needs_actual_elapsed_server_ticks(self):
        self.reports["reopen"]["server"]["no_replay"]["game_tick"] = 2099
        self.write()
        with self.assertRaisesRegex(ValueError, "60 real server ticks"):
            self.verify()

    def test_incomplete_controls_or_client_interactions_fail(self):
        self.reports["initial"]["server"]["controls"][2]["revision"] = 4
        self.write()
        with self.assertRaisesRegex(ValueError, "transition"):
            self.verify()
        self.reports["initial"]["server"]["controls"][2]["revision"] = 3
        self.reports["reopen"]["checks"].remove("reopened client receives no duplicate greeting")
        self.write()
        with self.assertRaisesRegex(ValueError, "interaction checks"):
            self.verify()

    def test_timing_distribution_cadence_fairness_and_continuity_are_recomputed(self):
        original = deepcopy(self.reports["initial"]["performance"])
        mutations = (
            lambda row: row["dispatcher_ms"].update(p95=0),
            lambda row: row["samples"][3].update(game_tick=999),
            lambda row: row["samples"][3].update(cursor_after=BODY),
            lambda row: row["samples"][3].update(cursor_before=BODY),
            lambda row: row.update(continuous_tick_observations=780),
            lambda row: row.update(minimum_live_fixture_bodies=127),
            lambda row: row.update(remaining_fixture_bodies=1),
        )
        for index, mutation in enumerate(mutations):
            with self.subTest(index=index):
                performance = deepcopy(original)
                mutation(performance["cases"]["128"])
                with self.assertRaises(ValueError):
                    verifier.verify_performance(performance)

    def test_even_consistent_timing_statistics_cannot_exceed_budget(self):
        performance = performance_fixture()
        row = performance["cases"]["16"]
        for sample in row["samples"]:
            sample["elapsed_ns"] = 51_000_000
        row["dispatcher_ms"] = dict.fromkeys(("mean", "p50", "p95", "p99", "max"), 51.0)
        row["dispatcher_ms"]["samples"] = 32
        with self.assertRaisesRegex(ValueError, "budget exceeded"):
            verifier.verify_performance(performance)

    def test_changed_or_blank_png_and_unresolved_localization_fail(self):
        name = "recognition_greeting"
        path = self.evidence / (name + ".png")
        original = path.read_bytes()
        path.write_bytes(original[:-1] + bytes((original[-1] ^ 1,)))
        with self.assertRaisesRegex(ValueError, "hash mismatch"):
            self.verify()
        capture = self.reports["initial"]["screenshots"][name]
        capture["sha256"] = hashlib.sha256(path.read_bytes()).hexdigest()
        self.write()
        with self.assertRaisesRegex(ValueError, "CRC"):
            self.verify()
        data, colors = image_fixture(blank=True)
        path.write_bytes(data)
        capture.update(sha256=hashlib.sha256(data).hexdigest(), sampled_colors=colors)
        self.write()
        with self.assertRaisesRegex(ValueError, "Blank"):
            self.verify()
        path.write_bytes(original)
        capture.update(sha256=hashlib.sha256(original).hexdigest(), sampled_colors=image_fixture(2)[1],
                       resolved_text="message.huntersgates.recognition.raids")
        self.write()
        with self.assertRaisesRegex(ValueError, "resolved and rendered"):
            self.verify()

    def test_missing_report_and_failed_launch_never_pass(self):
        with self.assertRaisesRegex(ValueError, "launches must exit successfully"):
            verifier.verify(self.evidence, SOURCE, outcomes={"initial": "failure", "reopen": "success"})
        (self.evidence / "initial.json").unlink()
        command = [sys.executable, str(Path(verifier.__file__)), "--evidence", str(self.evidence), "--expected-source", SOURCE]
        result = subprocess.run(command, capture_output=True, text=True, timeout=10)
        self.assertEqual(result.returncode, 1)
        receipt = json.loads((self.evidence / "verification.json").read_text())
        self.assertEqual(receipt["status"], "failed")
        self.assertIn("initial.json", receipt["error"])

    def test_reports_reject_duplicate_keys_nonfinite_numbers_and_links(self):
        path = self.evidence / "invalid.json"
        for content in ('{"schema":1,"schema":2}', '{"value":NaN}', '{"value":Infinity}'):
            with self.subTest(content=content):
                path.write_text(content)
                with self.assertRaises(ValueError):
                    verifier.load_json(path)
        path.unlink()
        path.symlink_to(self.evidence / "initial.json")
        with self.assertRaisesRegex(ValueError, "linked"):
            verifier.load_json(path)

    def test_diagnostics_are_bounded_scrubbed_and_preserved_without_reports(self):
        (self.root / "logs").mkdir()
        (self.root / "crash-reports").mkdir()
        log = b"ordinary bounded log line\n" * 20000 + b"--accessToken secret-run-token\n"
        crash = b"Contact test@example.com at /home/privateuser/path\n" + b"native crash line\n" * 20000
        (self.root / "logs/latest.log").write_bytes(log)
        (self.root / "crash-reports/crash-test.txt").write_bytes(crash)
        (self.evidence / "initial.json").unlink()
        result = verifier.collect(self.root, self.evidence, "initial")
        self.assertEqual(len(result["files"]), 2)
        self.assertEqual(result["errors"], [])
        for row in result["files"]:
            self.assertLessEqual(row["read_bytes"], 256 * 1024)
            self.assertLessEqual(row["retained_bytes"], 256 * 1024)
            self.assertTrue(row["truncated"])
        self.assertNotIn("secret-run-token", (self.evidence / "diagnostic-initial-latest.log").read_text())
        self.assertNotIn("test@example.com", (self.evidence / "diagnostic-initial-crash.txt").read_text())
        self.assertIn("native crash line", (self.evidence / "diagnostic-initial-crash.txt").read_text())
        verifier.collect(self.root, self.evidence, "reopen")
        self.assertTrue((self.evidence / "diagnostic-initial-crash.txt").is_file())
        self.assertTrue((self.evidence / "diagnostic-reopen-crash.txt").is_file())
        with self.assertRaises(ValueError):
            self.verify()


if __name__ == "__main__":
    unittest.main()
