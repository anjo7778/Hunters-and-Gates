"""Reader/runner controls, never substitute native startup or gameplay evidence."""
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
SPEC = importlib.util.spec_from_file_location("construction_pair", ROOT / "tools/run_city_construction_pair.py")
M = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(M)


class StartupObservationTests(unittest.TestCase):
    def valid(self):
        return {"status": "passed", "native_stop_completed": True, "startup_observation": {
            "jvm_uptime_at_server_started_ms": 5000, "level_load_to_server_started_ms": 1000,
            "loaded_chunks_at_server_started": 7}}

    def test_accepts_only_measured_completed_native_startup(self):
        data = self.valid()
        self.assertEqual(M.startup_observation(data), data["startup_observation"])
        for field in ("status", "native_stop_completed", "startup_observation"):
            changed = self.valid()
            changed.pop(field)
            with self.assertRaises(ValueError):
                M.startup_observation(changed)

    def test_rejects_impossible_or_non_numeric_measurements(self):
        for field, invalid in (("jvm_uptime_at_server_started_ms", 0),
                               ("jvm_uptime_at_server_started_ms", True),
                               ("level_load_to_server_started_ms", -1),
                               ("level_load_to_server_started_ms", 5001),
                               ("loaded_chunks_at_server_started", "7")):
            changed = self.valid()
            changed["startup_observation"][field] = invalid
            with self.assertRaises(ValueError):
                M.startup_observation(changed)

    def test_failed_copy_preserves_original_and_refuses_partial_destination_reuse(self):
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder);source=root/'original';source.mkdir();(source/'a').write_bytes(b'original');target=root/'copy';before=M.cache_snapshot(source)
            with patch.object(M.shutil,'copy2',side_effect=OSError('controlled copy failure')):
                with self.assertRaises(OSError):M.copy_verified_cache(source,target)
            self.assertEqual(M.cache_snapshot(source),before)
            self.assertTrue(target.is_dir())
            with self.assertRaises(ValueError):M.copy_verified_cache(source,target)

    def test_cache_snapshot_observes_actual_bytes_without_writing(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            self.assertEqual(M.cache_snapshot(root / "cache"), {})
            (root / "cache").mkdir()
            sample = root / "cache/elevation.bin"
            sample.write_bytes(b"original dataset fixture")
            snapshot = M.cache_snapshot(root / "cache")
            self.assertEqual(snapshot["elevation.bin"]["sha256"], M.digest(sample))
            self.assertEqual(sample.read_bytes(), b"original dataset fixture")
            self.assertEqual(list(root.iterdir()), [root / "cache"])

    def test_source_mismatch_precedes_any_native_or_filesystem_mutation(self):
        with patch.object(M.subprocess, "check_output", return_value="b" * 40), \
                patch.object(M, "checked_process") as launch:
            with self.assertRaisesRegex(ValueError, "not this checkout"):
                M.run("a" * 40, Path("missing.jar"), "c" * 64, "example", Path("missing"))
            launch.assert_not_called()

    def test_process_duration_excludes_later_verification_work(self):
        with tempfile.TemporaryDirectory() as folder, \
                patch.object(M.subprocess, "Popen") as popen, \
                patch.object(M.time, "monotonic", side_effect=[10.0, 12.5]):
            popen.return_value.wait.return_value = 0
            duration = M.checked_process(["native-command"], Path(folder) / "native.log", {})
            self.assertEqual(duration, 2.5)
            popen.return_value.wait.assert_called_once_with(timeout=1800)

    def test_verified_cache_copy_is_independent_and_detects_mutation(self):
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder);source=root/"cold";target=root/"warm"
            source.mkdir();(source/"terrain.bin").write_bytes(b"original geographic bytes")
            original=M.copy_verified_cache(source,target)
            self.assertEqual(original,M.cache_snapshot(target))
            (target/"terrain.bin").write_bytes(b"independent changed bytes")
            self.assertEqual((source/"terrain.bin").read_bytes(),b"original geographic bytes")
            with self.assertRaises(ValueError):M.copy_verified_cache(source,target)

    def test_independent_copy_refuses_nested_destination_before_mutating_original(self):
        with tempfile.TemporaryDirectory() as folder:
            source=Path(folder)/"source";source.mkdir();(source/"original.bin").write_bytes(b"native bytes")
            with self.assertRaisesRegex(ValueError,"independent"):
                M.copy_verified_cache(source,source/"nested")
            self.assertFalse((source/"nested").exists())
            self.assertEqual(list(source.iterdir()),[source/"original.bin"])

    def test_disk_shortage_precedes_creating_a_dataset_copy(self):
        from types import SimpleNamespace
        with tempfile.TemporaryDirectory() as folder:
            source=Path(folder)/"source";source.mkdir();(source/"original.bin").write_bytes(b"native bytes")
            target=Path(folder)/"target"
            with patch.object(M.shutil,"disk_usage",return_value=SimpleNamespace(free=1)):
                with self.assertRaisesRegex(RuntimeError,"disk headroom"):
                    M.copy_verified_cache(source,target)
            self.assertFalse(target.exists())

    def test_redirected_entry_is_rejected_before_dataset_bytes_are_read(self):
        from types import SimpleNamespace
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder)
            entry=SimpleNamespace(name="redirect",path=str(root/"redirect"),stat=lambda **unused:SimpleNamespace(st_mode=M.stat.S_IFLNK,st_file_attributes=0))
            with patch.object(M.os,"scandir") as scan,patch.object(M,"digest") as read:
                scan.return_value.__enter__.return_value=[entry]
                with self.assertRaisesRegex(ValueError,"redirected"):
                    M.cache_snapshot(root)
                read.assert_not_called()

    def test_warm_benchmark_requires_fresh_matching_world_not_reopen(self):
        import copy
        cold=self.valid();cold.update(mode="fresh",source="a"*40,native_version="pinned",checks=[{"name":"real physical fixture"}],provider_configuration_hash="b"*64)
        warm=copy.deepcopy(cold)
        M.matched_results(cold,warm)
        for field,value in (("mode","reopen"),("source","c"*40),("checks",[]),("provider_configuration_hash","d"*64)):
            changed=copy.deepcopy(warm);changed[field]=value
            with self.assertRaises(ValueError):M.matched_results(cold,changed)

    def test_unclean_source_precedes_native_launch(self):
        with patch.object(M.subprocess, "check_output", side_effect=["a" * 40, " M source.java"]), \
                patch.object(M, "checked_process") as launch:
            with self.assertRaisesRegex(ValueError, "Freeze tracked source"):
                M.run("a" * 40, Path("missing.jar"), "c" * 64, "example", Path("missing"))
            launch.assert_not_called()


if __name__ == "__main__":
    unittest.main()
