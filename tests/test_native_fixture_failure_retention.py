"""Original failed fixture evidence must stay bounded, attributable and unchanged."""
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from collect_addon_results import (
    retain_native_fixture_failures, FIXTURE_FAILURE_LIMITS, FIXTURE_FAILURE_LOG_LIMITS,
)


class NativeFixtureFailureRetentionTest(unittest.TestCase):
    def test_original_sidecar_manifest_and_exception_context_are_retained(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "modern-native-evidence"
            source.mkdir()
            name = "full-native-fixture-arsenal_mastery-failure.json"
            original = (json.dumps({"source_commit": "a" * 40, "trigger": "original_paid_cast_predicate_false",
                                    "rows": ["original failure " + "x" * 1300]}) + "\n").encode()
            (source / name).write_bytes(original)
            world = root / "gametest-world"
            (world / "logs").mkdir(parents=True)
            manifest = b'{"source_commit":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","run_nonce":"original"}\n'
            (world / "native-weapon-contract-run.json").write_bytes(manifest)
            context = b"[Server] Contributed ability huntersgates:arsenal_pinning_lances failed\njava.lang.IllegalStateException: original\n\tat original.Owner.execute(Owner.java:42)\n"
            (world / "logs/latest.log").write_bytes(b"unrelated before\n" + context)
            output = root / "retained"
            report = retain_native_fixture_failures(root, output, "a" * 40)
            self.assertEqual(original, (output / name).read_bytes())
            self.assertEqual(hashlib.sha256(original).hexdigest(), report["retained"][name]["sha256"])
            self.assertTrue(report["retained"][name]["source_matches"])
            self.assertEqual(manifest, (output / "full-run-manifest.json").read_bytes())
            self.assertEqual(context, (output / "full-native-failure-context.log").read_bytes())
            self.assertEqual(1, report["logs"]["full"]["matched_lines"])
            self.assertEqual("OBSERVATION_ONLY_NO_ACCEPTANCE", report["scope"])
            self.assertNotIn("passed", report)

    def test_only_allowed_failure_names_with_bounded_regular_bytes_are_retained(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "modern-native-evidence"
            source.mkdir()
            outside = root / "outside.json"
            outside.write_text('{"source_commit":"earlier"}')
            linked = "full-native-fixture-arsenal_mastery-failure.json"
            oversized = "full-native-fixture-native_redgate-failure.json"
            (source / linked).symlink_to(outside)
            (source / oversized).write_bytes(b"x" * (FIXTURE_FAILURE_LIMITS["file_bytes"] + 1))
            (source / "full-native-fixture-unregistered-failure.json").write_text("unregistered")
            report = retain_native_fixture_failures(root, root / "retained", "a" * 40)
            self.assertEqual({}, report["retained"])
            self.assertEqual("linked_or_not_regular", report["unavailable"][linked])
            self.assertEqual("file_byte_bound", report["unavailable"][oversized])
            self.assertNotIn("full-native-fixture-unregistered-failure.json", report["unavailable"])

    def test_stale_source_and_destination_conflicts_remain_explicit(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "modern-native-evidence"
            source.mkdir()
            name = "full-native-fixture-native_redgate-failure.json"
            original = b'{"source_commit":"earlier","trigger":"original_timeout"}'
            (source / name).write_bytes(original)
            output = root / "retained"
            first = retain_native_fixture_failures(root, output, "a" * 40)
            self.assertFalse(first["retained"][name]["source_matches"])
            (source / name).write_text('{"source_commit":"different"}')
            second = retain_native_fixture_failures(root, output, "a" * 40)
            self.assertEqual({}, second["retained"])
            self.assertEqual("conflicting_existing_destination", second["unavailable"][name])
            self.assertEqual(original, (output / name).read_bytes())

    def test_large_failure_log_bounds_do_not_leak_partial_lines_or_overwrite_context(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            logs = root / "gametest-world/logs"
            logs.mkdir(parents=True)
            marker = b"HG_NATIVE_FAILURE_OBSERVATION {\"fixture\":\"native_redgate\"}\n"
            oversized = b"x" * (FIXTURE_FAILURE_LOG_LIMITS["line_bytes"] + 20) + b"\n"
            stack = b"\tat original.Owner.waitForNative(Owner.java:8)\n"
            many_markers = (b"HG_NATIVE_FAILURE_OBSERVATION " + b"bounded-row" * 100 + b"\n") * 512
            (logs / "latest.log").write_bytes(marker + oversized + stack + b"unrelated\n" * 50 + many_markers)
            output = root / "retained"
            report = retain_native_fixture_failures(root, output, "a" * 40)
            retained = (output / "full-native-failure-context.log").read_bytes()
            self.assertIn(marker, retained)
            self.assertIn(stack, retained)
            self.assertNotIn(b"x" * 20, retained)
            self.assertEqual(1, report["logs"]["full"]["oversized_lines_dropped"])
            self.assertLessEqual(len(retained), FIXTURE_FAILURE_LOG_LIMITS["retained_bytes"])
            self.assertGreater(report["logs"]["full"]["capacity_lines_dropped"], 0)
            (logs / "latest.log").write_bytes(marker + b"different original context\n")
            second = retain_native_fixture_failures(root, output, "a" * 40)
            self.assertEqual("conflicting_existing_destination", second["logs"]["full"]["status"])
            self.assertEqual(retained, (output / "full-native-failure-context.log").read_bytes())


if __name__ == "__main__":
    unittest.main()
