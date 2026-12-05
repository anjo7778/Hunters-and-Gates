"""Ordinary reopen checker controls only; these scratch files are not native proof."""
from copy import deepcopy
import json
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

from tests.test_native_parking_commission import BASE_MS, nbt
from tests.test_native_parking_transport import clock, fixture
import run_native_parking_transport as runner
import verify_native_parking_transport as proof


def level(last_played, tick=400):
    sample = clock(tick)
    return {"Data": (10, {"LastPlayed": (4, last_played), "Time": (4, tick), "DayTime": (4, sample["day_time"]),
            "neoDayTimePerTick": (5, struct.unpack(">f", struct.pack(">I", sample["native_rate_bits"]))[0]),
            "neoDayTimeFraction": (5, struct.unpack(">f", struct.pack(">I", sample["native_fraction_bits"]))[0]),
            "WorldGenSettings": (10, {"seed": (4, 9)}), "ScheduledEvents": (9, [])})}


def write_fresh(directory):
    manifest, reports, source = fixture()
    directory.mkdir(parents=True)
    for relative in reports[1]["owners_sha256"]:
        path = directory / "world" / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(("original checker owner " + relative).encode())
        reports[1]["owners_sha256"][relative] = proof.digest(path)
    path = directory / "world/level.dat"
    path.write_bytes(nbt(level(BASE_MS)))
    reports[1]["level_file_sha256"] = proof.digest(path)
    reports[2]["loaded_owner_sha256"] = deepcopy(reports[1]["owners_sha256"])
    reports[3]["owners_sha256"] = deepcopy(reports[1]["owners_sha256"])
    (directory / "city-parking-source.json").write_text(json.dumps(manifest))
    (directory / "city-parking-native.marker").write_text(manifest["run_id"] + "\n")
    (directory / "city-parking-fresh.json").write_text(json.dumps(reports[0]))
    reports[1]["report_sha256"] = proof.digest(directory / "city-parking-fresh.json")
    (directory / "city-parking-fresh-stopped.json").write_text(json.dumps(reports[1]))
    return manifest, reports, source


def prepare_reopen(directory, manifest, source):
    with patch.object(proof.commissioning, "verify_files", return_value={}), \
            patch.object(runner, "now", return_value="2026-12-04T20:00:01Z"):
        runner.checkpoint_reopen_launch(directory, source)
        with patch.object(proof, "ROOT", directory.parents[2]), \
                patch.object(proof, "source_manifest", return_value=deepcopy(manifest)):
            proof.prepare(directory, source, "reopen", proof.PROFILE)


def write_startup(directory, reports):
    folder = directory / "original-native-startup"
    folder.mkdir()
    (folder / "level.dat_old").write_bytes((directory / "original-native-owners/level.dat").read_bytes())
    (folder / "level.dat").write_bytes(nbt(level(BASE_MS + 2000)))
    startup = {"launch_sha256": proof.digest(directory / proof.REOPEN_LAUNCH),
               "input_level_sha256": reports[1]["level_file_sha256"],
               "startup_level_sha256": proof.digest(folder / "level.dat"), "captured_utc": "2026-12-04T20:00:02.500Z"}
    reports[2]["startup"] = startup
    return {"processes": [{"phase": "prepared"}, {"phase": "economics"},
                          {"phase": "fresh", "finished_utc": "2026-12-04T20:00:00.900Z"},
                          {"phase": "reopen", "launch_receipt_sha256": startup["launch_sha256"],
                           "started_utc": "2026-12-04T20:00:01.100Z", "finished_utc": "2026-12-04T20:00:04Z"}]}


class NativeParkingReopenTest(unittest.TestCase):
    def test_every_raw_owner_is_exact_before_host_launch_and_again_before_native_launch(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name) / "addon/build/city-parking-native-reopen"
            manifest, reports, source = write_fresh(directory)
            originals = {p.relative_to(directory / "world"): p.read_bytes() for p in (directory / "world").rglob("*") if p.is_file()}
            self.assertEqual(6, len(originals))
            for relative, original in originals.items():
                with self.subTest(owner=str(relative)):
                    path = directory / "world" / relative
                    path.write_bytes(nbt(level(BASE_MS + 1)) if str(relative) == "level.dat" else b"changed before launch")
                    with patch.object(proof.commissioning, "verify_files", return_value={}), self.assertRaises(ValueError):
                        runner.checkpoint_reopen_launch(directory, source)
                    self.assertFalse((directory / proof.REOPEN_LAUNCH).exists())
                    path.write_bytes(original)
            prepare_reopen(directory, manifest, source)
            for relative, original in originals.items():
                self.assertEqual(original, (directory / "world" / relative).read_bytes())
                self.assertEqual(original, (directory / "original-native-owners" / relative).read_bytes())
                with self.subTest(after_host=str(relative)):
                    path = directory / "world" / relative
                    path.write_bytes(nbt(level(BASE_MS + 1)) if str(relative) == "level.dat" else b"changed after host launch check")
                    with patch.object(proof.commissioning, "verify_files", return_value={}), self.assertRaises(ValueError):
                        proof.verify_reopen_launch(directory, source, live_boundary=True)
                    path.write_bytes(original)
            with patch.object(proof.commissioning, "verify_files", return_value={}), self.assertRaises(FileExistsError):
                runner.checkpoint_reopen_launch(directory, source)

    def test_launch_must_bind_the_exact_source_run_stop_actor_and_six_file_inventory(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name) / "addon/build/city-parking-native-reopen"
            manifest, reports, source = write_fresh(directory)
            prepare_reopen(directory, manifest, source)
            path = directory / proof.REOPEN_LAUNCH
            original = path.read_bytes(); launch = json.loads(original)
            for field in ("source", "run_id", "manifest", "actor", "predecessor_sha256", "level_sha256", "owners_sha256", "phase", "captured_utc"):
                with self.subTest(field=field):
                    changed = deepcopy(launch); changed[field] = {} if field == "owners_sha256" else "wrong"
                    path.write_text(json.dumps(changed))
                    with patch.object(proof.commissioning, "verify_files", return_value={}), self.assertRaises(ValueError):
                        proof.verify_reopen_launch(directory, source, live_boundary=True)
                    path.write_bytes(original)
            path.unlink()
            with patch.object(proof, "ROOT", directory.parents[2]), \
                    patch.object(proof, "source_manifest", return_value=deepcopy(manifest)), \
                    patch.object(proof.commissioning, "verify_files", return_value={}), self.assertRaises(ValueError):
                proof.prepare(directory, source, "reopen", proof.PROFILE)

    def test_retained_native_backup_primary_and_host_order_are_independent_required_evidence(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name) / "addon/build/city-parking-native-reopen"
            manifest, reports, source = write_fresh(directory)
            prepare_reopen(directory, manifest, source)
            host = write_startup(directory, reports)
            with patch.object(proof.commissioning, "verify_files", return_value={}):
                proof.verify_reopen_startup(directory, source, reports[1], reports[2], host)
                for relative in ("level.dat", "level.dat_old"):
                    path = directory / "original-native-startup" / relative
                    original = path.read_bytes(); path.write_bytes(b"replacement")
                    with self.subTest(file=relative), self.assertRaises(ValueError):
                        proof.verify_reopen_startup(directory, source, reports[1], reports[2], host)
                    path.write_bytes(original)
                for defect in ("missing_launch", "different_launch", "not_stopped", "before_launch", "after_exit"):
                    changed = deepcopy(host)
                    if defect == "missing_launch": changed["processes"][3].pop("launch_receipt_sha256")
                    elif defect == "different_launch": changed["processes"][3]["launch_receipt_sha256"] = "0" * 64
                    elif defect == "not_stopped": changed["processes"][2]["finished_utc"] = "2026-12-04T20:00:01.001Z"
                    elif defect == "before_launch": changed["processes"][3]["started_utc"] = "2026-12-04T20:00:00.999Z"
                    else: changed["processes"][3]["finished_utc"] = "2026-12-04T20:00:02.499Z"
                    with self.subTest(defect=defect), self.assertRaises(ValueError):
                        proof.verify_reopen_startup(directory, source, reports[1], reports[2], changed)
                # Rehashing both the receipt and retained file cannot authorize
                # even one elapsed tick or a changed original native float.
                for field, value in (("Time", (4, 401)), ("DayTime", (4, 67)), ("neoDayTimePerTick", (5, 1.0)),
                                     ("neoDayTimeFraction", (5, 0.0)), ("LastPlayed", (4, BASE_MS + 3000))):
                    changed = level(BASE_MS + 2000); changed["Data"][1][field] = value
                    path = directory / "original-native-startup/level.dat"; path.write_bytes(nbt(changed))
                    reports[2]["startup"]["startup_level_sha256"] = proof.digest(path)
                    with self.subTest(field=field), self.assertRaises(ValueError):
                        proof.verify_reopen_startup(directory, source, reports[1], reports[2], host)

    def test_complete_file_verifier_requires_startup_and_keeps_final_stop_files_exact(self):
        with tempfile.TemporaryDirectory() as name:
            directory = Path(name) / "addon/build/city-parking-native-reopen"
            manifest, reports, source = write_fresh(directory)
            prepare_reopen(directory, manifest, source)
            host = write_startup(directory, reports)
            path = directory / "world/level.dat"; path.write_bytes(nbt(level(BASE_MS + 3500, 600)))
            reports[3]["level_file_sha256"] = proof.digest(path)
            (directory / "city-parking-reopen.json").write_text(json.dumps(reports[2]))
            reports[3]["report_sha256"] = proof.digest(directory / "city-parking-reopen.json")
            (directory / "city-parking-reopen-stopped.json").write_text(json.dumps(reports[3]))
            with patch.object(proof, "source_manifest", return_value=deepcopy(manifest)), \
                    patch.object(proof.commissioning, "verify_files", return_value={}), \
                    patch.object(proof.commissioning, "verify_host", return_value=host):
                self.assertEqual("passed", proof.verify_files(directory, source)["status"])
                backup = directory / "original-native-startup/level.dat_old"; saved = backup.read_bytes(); backup.unlink()
                self.assertEqual("blocked", proof.verify_files(directory, source)["status"])
                backup.write_bytes(saved)
                # The observed startup exception does not apply to either
                # immutable original copies or the final stopped-world files.
                for relative in ("world/level.dat", "original-native-owners/level.dat"):
                    path = directory / relative; original = path.read_bytes(); path.write_bytes(nbt(level(BASE_MS + 4000, 600)))
                    with self.subTest(file=relative): self.assertEqual("blocked", proof.verify_files(directory, source)["status"])
                    path.write_bytes(original)


if __name__ == "__main__":
    unittest.main()
