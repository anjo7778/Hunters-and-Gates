import contextlib
import hashlib
import io
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import collect_addon_results as collector
import retain_native_observations as retention


class NativeObservationRetentionTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        self.source = self.root / "input/latest.log"
        self.source.parent.mkdir()
        self.output = self.root / "diagnostics"

    def record(self, index=0, prefix=None):
        return b"[server/INFO] " + (prefix or retention.PREFIXES[0]) + json.dumps(
            {"scope": "OBSERVATION_ONLY_NO_ACCEPTANCE", "field": "tick", "value": index},
            separators=(",", ":")).encode() + b"\n"

    def run_retention(self, data=None, **overrides):
        if data is not None:
            self.source.write_bytes(data)
        return retention.retain(self.source, self.output, "full", root=self.root,
                                limits={**retention.LIMITS, **overrides})

    def retained(self):
        return (self.output / "full-native-observations.log").read_bytes()

    def test_preserves_only_original_allowlisted_bytes_and_never_changes_source(self):
        records = [self.record(index, prefix).replace(b"\n", b"\r\n")
                   for index, prefix in enumerate(retention.PREFIXES)]
        original = b"ordinary log line\n" + b"unrelated\n".join(records) + b"unrelated final line\n"
        self.source.write_bytes(original)
        before = self.source.stat()
        report = self.run_retention()
        self.assertEqual(self.retained(), b"".join(records))
        self.assertEqual(self.source.read_bytes(), original)
        self.assertEqual(self.source.stat().st_mtime_ns, before.st_mtime_ns)
        self.assertEqual(report["matched_lines"], 4)
        self.assertEqual(report["retained_lines"], 4)
        self.assertEqual(report["source_sha256"], hashlib.sha256(original).hexdigest())
        self.assertEqual(report["retained_sha256"], hashlib.sha256(self.retained()).hexdigest())
        self.assertEqual(report["source"], "input/latest.log")
        self.assertEqual(report["scope"], "OBSERVATION_ONLY_NO_ACCEPTANCE")
        self.assertTrue(report["record_window_complete"])
        self.assertNotIn("status", report)

    def test_overlong_record_is_drained_and_counted_even_when_prefix_crosses_read_boundary(self):
        original = b"x" * 124 + retention.PREFIXES[0] + b"y" * 300 + b"\n" + self.record()
        report = self.run_retention(original, line_bytes=128)
        self.assertEqual(self.retained(), self.record())
        self.assertEqual(report["matched_lines"], 2)
        self.assertEqual(report["oversized_matches_dropped"], 1)
        self.assertFalse(report["record_window_complete"])
        self.assertEqual(report["source_sha256"], hashlib.sha256(original).hexdigest())

    def test_scan_boundary_drops_partial_match_without_manufacturing_a_record_or_source_hash(self):
        first, second = self.record(1), self.record(2)
        boundary = len(first) + len(b"[server/INFO] ") + len(retention.PREFIXES[0]) + 5
        original = first + second
        report = self.run_retention(original, scan_bytes=boundary)
        self.assertEqual(self.retained(), first)
        self.assertEqual(report["scanned_bytes"], boundary)
        self.assertTrue(report["scan_limit_reached"])
        self.assertTrue(report["partial_line_dropped"])
        self.assertEqual(report["incomplete_matches_dropped"], 1)
        self.assertIsNone(report["source_sha256"])
        self.assertEqual(report["scanned_bytes_sha256"], hashlib.sha256(original[:boundary]).hexdigest())
        self.assertFalse(report["record_window_complete"])

    def test_each_independent_capacity_retains_the_newest_complete_records_in_original_order(self):
        records = [self.record(index) for index in range(4)]
        for limits in ({"retained_lines": 2}, {"retained_bytes": len(records[0]) * 2}):
            with self.subTest(limits=limits):
                report = self.run_retention(b"".join(records), **limits)
                self.assertEqual(self.retained(), b"".join(records[-2:]))
                self.assertEqual(report["capacity_matches_dropped"], 2)
                self.assertEqual(report["retained_lines"], 2)
                self.assertFalse(report["record_window_complete"])
        report = self.run_retention(records[0], retained_bytes=len(records[0]) - 1)
        self.assertEqual(self.retained(), b"")
        self.assertEqual(report["capacity_matches_dropped"], 1)

    def test_maximum_rail_flush_fits_without_borrowing_the_64_line_weapon_window(self):
        # Producer contract: (32 samples + 16 physics events) * 24 fields + 10
        # summary fields. Each JSON payload has at most 640 UTF-8 bytes.
        records = []
        for index in range((32 + 16) * 24 + 10):
            payload = json.dumps({"scope": "OBSERVATION_ONLY_NO_ACCEPTANCE", "field": "sample",
                                  "index": index, "value": "x" * 520}, separators=(",", ":")).encode()
            self.assertLessEqual(len(payload), 640)
            records.append(b"[00:00:00] [Render thread/INFO] " + retention.PREFIXES[1] + payload + b"\n")
        original = b"".join(records)
        report = self.run_retention(original)
        self.assertEqual(report["retained_lines"], 1162)
        self.assertTrue(report["record_window_complete"])
        self.assertEqual(self.retained(), original)

    def test_missing_or_nonregular_source_clears_an_older_diagnostic_window(self):
        self.run_retention(self.record())
        self.source.unlink()
        report = self.run_retention()
        self.assertEqual(report["source_state"], "missing")
        self.assertEqual(self.retained(), b"")
        self.assertFalse(report["record_window_complete"])
        self.source.mkdir()
        report = self.run_retention()
        self.assertEqual(report["source_state"], "non_regular_file_rejected")
        self.assertEqual(self.retained(), b"")
        self.assertFalse(report["record_window_complete"])

    def test_profile_traversal_and_paths_outside_known_root_are_rejected_before_any_write(self):
        original = self.record()
        self.source.write_bytes(original)
        for profile in ("../outside", "/absolute", "nested/name", "nested\\name", ".", "x" * 65):
            with self.subTest(profile=profile), self.assertRaises(ValueError):
                retention.retain(self.source, self.output, profile, root=self.root)
        for source, output in ((self.root / "../outside.log", self.output),
                               (self.source, self.root / "../outside")):
            with self.subTest(source=source, output=output), self.assertRaises(ValueError):
                retention.retain(source, output, "full", root=self.root)
        self.assertFalse(self.output.exists())
        self.assertEqual(self.source.read_bytes(), original)

    def test_source_and_output_symlinks_are_rejected_even_when_the_target_is_inside_root(self):
        self.source.write_bytes(self.record())
        linked = self.root / "linked"
        linked.symlink_to(self.source.parent, target_is_directory=True)
        for source, output in ((linked / "latest.log", self.output),
                               (self.source, linked / "diagnostics")):
            with self.subTest(source=source, output=output), self.assertRaises(ValueError):
                retention.retain(source, output, "full", root=self.root)
        self.output.mkdir()
        target = self.output / "full-native-observations.log"
        target.symlink_to(self.source)
        with self.assertRaises(ValueError):
            self.run_retention()
        self.assertEqual(self.source.read_bytes(), self.record())

    def test_output_alias_and_hardlinks_cannot_overwrite_original_or_unrelated_bytes(self):
        self.source.write_bytes(self.record())
        with self.assertRaisesRegex(ValueError, "original source"):
            retention.retain(self.source.parent / "full-native-observations.log", self.source.parent,
                             "full", root=self.root)
        self.output.mkdir()
        for name in ("full-native-observations.log", "full-native-observations-retention.json"):
            target = self.output / name
            os.link(self.source, target)
            with self.subTest(target=name), self.assertRaisesRegex(ValueError, "hardlinked"):
                self.run_retention()
            self.assertEqual(self.source.read_bytes(), self.record())
            target.unlink()

    def test_all_reads_are_bounded_and_source_change_prevents_a_complete_source_hash(self):
        original = self.record()
        self.source.write_bytes(original)
        original_open = Path.open
        sizes = []

        class ChangingReader:
            def __enter__(reader):
                reader.stream = original_open(self.source, "rb")
                return reader

            def __exit__(reader, *args):
                reader.stream.close()

            def readline(reader, size):
                self.assertGreater(size, 0)
                self.assertLessEqual(size, retention.LIMITS["line_bytes"] + 1)
                sizes.append(size)
                data = reader.stream.readline(size)
                if len(sizes) == 1:
                    with original_open(self.source, "ab") as changed:
                        changed.write(b"later source content\n")
                return data

        def opened(path, mode="r", *args, **kwargs):
            return ChangingReader() if path == self.source and mode == "rb" else original_open(path, mode, *args, **kwargs)

        with patch.object(Path, "open", opened):
            report = self.run_retention()
        self.assertTrue(sizes)
        self.assertTrue(report["source_changed_during_scan"])
        self.assertIsNone(report["source_sha256"])
        self.assertFalse(report["record_window_complete"])

    def test_baseline_keeps_compact_failure_above_whole_log_bound_without_granting_acceptance(self):
        native = self.root / "addon/build/gametest-world"
        (native / "logs").mkdir(parents=True)
        log = native / "logs/latest.log"
        record = self.record(prefix=retention.PREFIXES[3])
        # Sparse input exercises the actual >16-MiB collector exclusion without
        # consuming scarce shared disk space or allocating an oversized string.
        with log.open("wb") as stream:
            stream.seek(16 * 1024 * 1024 + 1)
            stream.write(b"\n" + record)
        (native / "gametest-results.xml").write_text(
            '<testsuite><testcase name="original_native_failure" classname="huntersgates:empty">'
            '<failure message="original failure"/></testcase></testsuite>', encoding="utf-8")
        with patch.dict(os.environ, {"GITHUB_SHA": "1" * 40}, clear=True), contextlib.redirect_stdout(io.StringIO()):
            result = collector.collect(self.root)
        evidence = self.root / "test-results/powers"
        self.assertFalse((evidence / "gametest-world/logs/latest.log").exists())
        self.assertEqual((evidence / "native-observations/full-native-observations.log").read_bytes(), record)
        self.assertEqual(result["native_integration"]["status"], "fail")
        self.assertEqual(result["native_integration"]["failed"], 1)
        self.assertEqual(result["without_optional_society"]["status"], "not_run")
        self.assertEqual(result["phase8_simulation"]["status"], "unverified")
        self.assertNotIn("native_observations", result)


if __name__ == "__main__":
    unittest.main()
