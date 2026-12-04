"""Synthetic rejection controls for the verifier, never native restart acceptance evidence."""
from __future__ import annotations

import copy
import gzip
import hashlib
import importlib.util
import json
from pathlib import Path
import struct
import tempfile
import unittest
import uuid

SOURCE = "1" * 40
ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("audit_restart_verifier", ROOT / "tools/verify_offline_calendar_restart.py")
verify = importlib.util.module_from_spec(spec); spec.loader.exec_module(verify)


def nbt(value: dict) -> bytes:
    def string(text):
        raw = text.encode("utf-8"); return struct.pack(">H", len(raw)) + raw

    def entry(name, data):
        if type(data) is dict:
            return b"\x0a" + string(name) + b"".join(entry(k, v) for k, v in data.items()) + b"\x00"
        if type(data) is str:
            return b"\x08" + string(name) + string(data)
        kind = 1 if name in ("capturing", "enabled") else 3 if name in ("schema", "daylight", "night", "sunrise", "sunset") else 4
        return bytes([kind]) + string(name) + struct.pack({1: ">b", 3: ">i", 4: ">q"}[kind], data)

    return gzip.compress(entry("", value), mtime=0)


class VerifierFixture:
    """Deliberately tiny invented receipts for testing whether evidence mutations are rejected."""
    def __init__(self, root: Path):
        self.root = root; self.case = root / "case"; self.case.mkdir()
        self.journal_id = "00000000-0000-0000-0000-000000000001"
        self.run = "00000000-0000-0000-0000-000000000002"
        sources = {"addon/src/" + name: "0" * 64 for name in (
            "OfflineCalendarRestartServer.java", "OfflineCalendarAuditServer.java", "OfflineCalendarAuditStore.java",
            "OfflineCalendarJournal.java", "OfflineCalendarJournalSavedData.java", "EvolutionClockEvents.java")}
        sources.update({"tools/" + name: "0" * 64 for name in ("run_offline_calendar_restart.py", "verify_offline_calendar_restart.py")})
        folders = "huntersgates%%/tmp/main:huntersgates_test%%/tmp/test"
        manifest = {"schema": 1, "runtime_profile": verify.PROFILE, "source_files": sources,
                    "compiled_files": {"addon/build/classes/OfflineCalendarRestartServer.class": "0" * 64},
                    "runtime_mods": [{"name": name, "sha256": verify.NATIVE_PROVIDERS.get(name, "0" * 64)}
                                     for name in ("SLHS-1.0.11.jar", "SLR1.3.3.jar", "epic.jar", "curios.jar")],
                    "launch": {"main_class": "net.neoforged.devlaunch.Main", "classpath": ["/test/" + str(i) for i in range(10)],
                               "jvm_provider_arguments": ["-Dfml.modFolders=" + folders], "mod_classes": folders,
                               "argument_files_sha256": {"addon/build/vm.txt": "0" * 64, "addon/build/program.txt": "0" * 64}}}
        self.write_json(root / "prepared-source.json", manifest)
        self.host = {"schema": 1, "status": "passed", "source": SOURCE, "source_mode": "exact_committed", "run": self.run,
                     "prepared_manifest_sha256": verify.digest(root / "prepared-source.json"), "processes": []}
        self.reports = {}
        empty = self.checkpoint(0, "EMPTY")
        stop1 = self.checkpoint(1, "STOPPED")
        seal1 = self.checkpoint(1, "EXCLUDED")
        stop2 = self.checkpoint(2, "STOPPED")
        seal2 = self.checkpoint(2, "EXCLUDED", capturing=0)
        snapshots = {
            "capture": {"ready": empty, "after-stopping": stop1, "after-stop": stop1},
            "seal-crash": {"before-start": stop1, "ready": seal1},
            "resume": {"before-start": seal1, "ready": seal1, "after-stopping": stop2, "after-stop": stop2},
            "disable": {"before-start": stop2, "ready": seal2, "after-stopping": seal2, "after-stop": seal2},
            "blocked": {k: verify.CORRUPT for k in ("before-start", "ready", "after-stopping", "after-stop")}}
        world = {"game_time": 0, "day_time": 0, "day_rate_bits": 1065353216, "day_fraction_bits": 0, "players": 0}
        previous_level = None
        ticks = 1000
        for index, stage in enumerate(verify.STAGES):
            clock = {"capture": 0, "seal-crash": 2, "resume": 4, "disable": 6, "blocked": 8}[stage]
            start = f"2026-01-01T00:00:{clock:02d}Z"
            finish = f"2026-01-01T00:00:{clock + 1:02d}.999Z"
            row = {"stage": stage, "pid": 100 + index, "exit": 86 if stage == "seal-crash" else 0, "timed_out": False, "wall_seconds": 1}
            self.host["processes"].append(row)
            report = {"schema": 1, "stage": stage, "run": self.run, "pid": row["pid"], "process_started": start,
                      "observation_started": start, "finished": finish, "os": "Linux", "java": "21", "provider": "LinuxFileSystemProvider",
                      "file_store": "overlay", "world": "/tmp/synthetic/native-world", "seed": 606,
                      "startup_world": world, "startup_world_after": world, "unauthorized_rejected": True,
                      "repeated_status_unchanged": True, "blocked": stage == "blocked", "stopping_observed": stage != "seal-crash",
                      "status": "interrupted_after_verified_seal" if stage == "seal-crash" else "passed"}
            self.reports[stage] = report
            for moment, data in snapshots[stage].items():
                path = self.case / (stage + "-" + moment + ".nbt")
                path.write_bytes(data if type(data) is bytes else nbt(data))
                report[{"before-start": "before_start_sha256", "ready": "ready_sha256", "after-stopping": "after_stopping_sha256", "after-stop": "after_stop_sha256"}[moment]] = verify.digest(path)
            if previous_level is not None:
                original = self.case / ("host-before-" + stage + "-level.dat"); original.write_bytes(previous_level)
                report["original_level_sha256"] = verify.digest(original)
                report["original_last_played"] = ticks
                report["native_level_unchanged"] = True
            ticks += 1
            loaded = nbt({"Data": {"Time": 0, "DayTime": 0, "LastPlayed": ticks, "WorldGenSettings": {"seed": 606}}})
            loaded_file = self.case / (stage + "-loaded-level.dat"); loaded_file.write_bytes(loaded)
            report["loaded_level_sha256"] = verify.digest(loaded_file)
            report["loaded_last_played"] = ticks
            if stage == "seal-crash":
                previous_level = loaded
            else:
                ticks += 1
                previous_level = nbt({"Data": {"Time": 0, "DayTime": 0, "LastPlayed": ticks, "WorldGenSettings": {"seed": 606}}})
                report["saved_level_sha256"] = hashlib.sha256(previous_level).hexdigest()
        self.save()

    @staticmethod
    def write_json(path, value):
        path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")

    def save(self):
        self.write_json(self.root / "host-report.json", self.host)
        for stage, report in self.reports.items():
            self.write_json(self.case / (stage + "-result.json"), report)

    def checkpoint(self, sequence, status, capturing=1):
        journal = {"schema": 1, "seed": 606, "journal": self.journal_id, "sequence": sequence, "status": status}
        if sequence:
            raw = hashlib.md5(f"huntersgates:offline:v1:{self.journal_id}:{sequence}".encode("utf-8")).digest()
            position = {"day": 0, "phase": "DAYLIGHT", "numerator": "0", "denominator": "1"}
            stop_second, return_second = (1, 3) if sequence == 1 else (5, 7)
            journal["departure"] = {"operation": str(uuid.UUID(bytes=raw, version=3)), "stopped_at": f"2026-01-01T00:00:{stop_second:02d}Z",
                                    "revision": 0, "position": position, "mode": "DISABLED",
                                    "settings": {"enabled": 0, "daylight": 60, "night": 35, "sunrise": 5, "sunset": 5}}
            if sequence == 2:
                journal["prior_through"] = "2026-01-01T00:00:03Z"
            if status == "EXCLUDED":
                journal["first_return"] = f"2026-01-01T00:00:{return_second:02d}Z"
                journal["proposal"] = {"observed_ticks": 40, "admitted_ticks": 0, "excluded_ticks": 40, "excluded_subtick_ns": 0, "end": position}
        return {"schema": 1, "capturing": capturing, "journal": journal}

    def verify(self):
        self.save()
        return verify.verify_run(self.root / "host-report.json", SOURCE, "Linux")


class OfflineCalendarRestartEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        self.fixture = VerifierFixture(Path(self.temp.name))

    def test_complete_synthetic_receipts_exercise_verifier_not_native_acceptance(self):
        self.assertEqual(self.fixture.verify()["processes"], 5)

    def test_missing_duplicate_reordered_and_timed_out_processes_are_rejected(self):
        original = copy.deepcopy(self.fixture.host["processes"])
        variants = (original[:-1], [original[0], *original], [original[1], original[0], *original[2:]])
        for variant in variants:
            with self.subTest(variant=variant):
                self.fixture.host["processes"] = variant
                with self.assertRaises(ValueError): self.fixture.verify()
        self.fixture.host["processes"] = original
        original[1]["timed_out"] = True
        with self.assertRaises(ValueError): self.fixture.verify()

    def test_wrong_exit_and_unobserved_native_assertions_are_rejected(self):
        self.fixture.host["processes"][1]["exit"] = 0
        with self.assertRaises(ValueError): self.fixture.verify()
        self.fixture.host["processes"][1]["exit"] = 86
        self.fixture.reports["resume"]["repeated_status_unchanged"] = False
        with self.assertRaises(ValueError): self.fixture.verify()

    def test_changed_native_time_and_world_identity_are_rejected(self):
        report = self.fixture.reports["resume"]
        report["startup_world_after"] = dict(report["startup_world"], game_time=1)
        with self.assertRaises(ValueError): self.fixture.verify()
        report["startup_world_after"] = report["startup_world"]
        report["world"] = "/tmp/another-world"
        with self.assertRaises(ValueError): self.fixture.verify()

    def test_reused_process_is_not_a_reopen(self):
        before = self.fixture.reports["capture"]
        report = self.fixture.reports["resume"]
        report["pid"] = before["pid"]; report["process_started"] = before["process_started"]
        self.fixture.host["processes"][2]["pid"] = before["pid"]
        with self.assertRaises(ValueError): self.fixture.verify()

    def test_tampered_original_nbt_and_level_bytes_are_rejected(self):
        for name in ("resume-ready.nbt", "host-before-resume-level.dat"):
            with self.subTest(name=name):
                path = self.fixture.case / name; original = path.read_bytes()
                path.write_bytes(original + b"tampered")
                with self.assertRaises(ValueError): self.fixture.verify()
                path.write_bytes(original)

    def test_level_mutation_is_rejected_even_when_reports_and_hashes_are_rewritten(self):
        path = self.fixture.case / "resume-loaded-level.dat"
        value = verify.NbtReader(path.read_bytes(), level=True).root()
        value["Data"]["DayTime"] = 24_000
        path.write_bytes(nbt(value))
        self.fixture.reports["resume"]["loaded_level_sha256"] = verify.digest(path)
        self.fixture.reports["resume"]["native_level_unchanged"] = True
        with self.assertRaises(ValueError): self.fixture.verify()

    def test_rewritten_corruption_is_rejected_even_with_updated_hash(self):
        path = self.fixture.case / "blocked-after-stop.nbt"; path.write_bytes(b"reset")
        checksum = verify.digest(path)
        self.fixture.reports["blocked"]["after_stop_sha256"] = checksum
        self.fixture.reports["blocked"]["after_stopping_sha256"] = checksum
        (self.fixture.case / "blocked-after-stopping.nbt").write_bytes(b"reset")
        with self.assertRaises(ValueError): self.fixture.verify()

    def test_recomputed_or_admitted_absence_fails_independent_nbt_arithmetic(self):
        path = self.fixture.case / "seal-crash-ready.nbt"
        for mutation in ("admitted", "excluded", "observation"):
            with self.subTest(mutation=mutation):
                value = self.fixture.checkpoint(1, "EXCLUDED")
                if mutation == "admitted": value["journal"]["proposal"]["admitted_ticks"] = 1
                elif mutation == "excluded": value["journal"]["proposal"]["excluded_ticks"] = 39
                else: value["journal"]["first_return"] = "2026-01-01T00:00:04Z"
                path.write_bytes(nbt(value))
                with self.assertRaises(ValueError): verify.read_checkpoint(path)

    def test_foreign_operation_and_unknown_fields_are_rejected(self):
        path = self.fixture.case / "capture-after-stop.nbt"
        value = self.fixture.checkpoint(1, "STOPPED")
        value["journal"]["departure"]["operation"] = str(uuid.uuid4()); path.write_bytes(nbt(value))
        with self.assertRaises(ValueError): verify.read_checkpoint(path)
        value = self.fixture.checkpoint(1, "STOPPED"); value["unknown"] = "future"; path.write_bytes(nbt(value))
        with self.assertRaises(ValueError): verify.read_checkpoint(path)

    def test_dirty_diagnostic_cannot_claim_exact_source_or_wrong_os(self):
        self.fixture.host["source_mode"] = "working_tree_diagnostic"
        with self.assertRaises(ValueError): self.fixture.verify()
        self.fixture.host["source_mode"] = "exact_committed"; self.fixture.save()
        with self.assertRaises(ValueError): verify.verify_run(self.fixture.root / "host-report.json", SOURCE, "Windows")

    def test_prepared_manifest_cannot_omit_native_observer(self):
        path = self.fixture.root / "prepared-source.json"
        value = json.loads(path.read_bytes()); value["compiled_files"] = {"addon/build/Other.class": "0" * 64}
        self.fixture.write_json(path, value); self.fixture.host["prepared_manifest_sha256"] = verify.digest(path)
        with self.assertRaises(ValueError): self.fixture.verify()

    def test_real_pinned_provider_identity_and_bytes_are_required(self):
        path = self.fixture.root / "prepared-source.json"
        original = json.loads(path.read_bytes())
        for index, field, changed in ((0, "name", "hunter-society.jar"),
                                      (0, "sha256", "0" * 64),
                                      (1, "name", "slrforge-1.0.0.jar")):
            with self.subTest(provider=index, field=field):
                value = copy.deepcopy(original)
                value["runtime_mods"][index][field] = changed
                self.fixture.write_json(path, value)
                self.fixture.host["prepared_manifest_sha256"] = verify.digest(path)
                with self.assertRaises(ValueError): self.fixture.verify()


if __name__ == "__main__":
    unittest.main()
