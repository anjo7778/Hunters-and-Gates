"""Failure attribution must survive collection without becoming acceptance."""
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from collect_addon_results import retain_treasury_observations, TREASURY_DIAGNOSTIC_LIMITS


class TreasuryDiagnosticRetentionTest(unittest.TestCase):
    def test_complete_original_long_record_and_failed_status_are_preserved(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "modern-native-evidence"
            source.mkdir()
            name = "full-treasury-npc-gate_of_babylon_crossfire_treasury-attribution.json"
            data = (json.dumps({"source_commit": "a" * 40, "status": "probe_failed",
                                "original_record": "x" * 1481}) + "\n").encode()
            (source / name).write_bytes(data)
            output = root / "retained"
            report = retain_treasury_observations(root, output, "a" * 40)
            self.assertEqual(data, (output / name).read_bytes())
            self.assertEqual(hashlib.sha256(data).hexdigest(), report["retained"][name]["sha256"])
            self.assertTrue(report["retained"][name]["source_matches"])
            self.assertEqual("OBSERVATION_ONLY_NO_ACCEPTANCE", report["scope"])
            self.assertNotIn("passed", report)

    def test_linked_and_oversized_sidecars_are_explicitly_unavailable(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "modern-native-evidence"
            source.mkdir()
            outside = root / "outside.json"
            outside.write_text('{"source_commit":"private"}')
            linked = "full-treasury-npc-linked-attribution.json"
            oversized = "full-treasury-npc-large-attribution.json"
            (source / linked).symlink_to(outside)
            (source / oversized).write_bytes(b"x" * (TREASURY_DIAGNOSTIC_LIMITS["file_bytes"] + 1))
            report = retain_treasury_observations(root, root / "retained", "a" * 40)
            self.assertEqual({}, report["retained"])
            self.assertEqual("linked_or_not_regular", report["unavailable"][linked])
            self.assertEqual("file_byte_bound", report["unavailable"][oversized])

    def test_different_source_or_conflicting_previous_file_cannot_look_current(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "modern-native-evidence"
            source.mkdir()
            name = "full-treasury-npc-failure.json"
            data = b'{"source_commit":"earlier","status":"probe_failed"}'
            (source / name).write_bytes(data)
            output = root / "retained"
            report = retain_treasury_observations(root, output, "a" * 40)
            self.assertFalse(report["retained"][name]["source_matches"])
            (source / name).write_text('{"source_commit":"different"}')
            report = retain_treasury_observations(root, output, "a" * 40)
            self.assertEqual({}, report["retained"])
            self.assertEqual("conflicting_existing_destination", report["unavailable"][name])
            self.assertEqual(data, (output / name).read_bytes())


if __name__ == "__main__":
    unittest.main()
