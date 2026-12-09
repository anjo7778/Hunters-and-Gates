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

    def test_unclean_source_precedes_native_launch(self):
        with patch.object(M.subprocess, "check_output", side_effect=["a" * 40, " M source.java"]), \
                patch.object(M, "checked_process") as launch:
            with self.assertRaisesRegex(ValueError, "Freeze tracked source"):
                M.run("a" * 40, Path("missing.jar"), "c" * 64, "example", Path("missing"))
            launch.assert_not_called()


if __name__ == "__main__":
    unittest.main()
