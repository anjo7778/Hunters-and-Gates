import hashlib
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import native_benchmark_log as evidence


A = "HG_INTELLIGENCE_BENCH "
B = "HG_PHASE8_POPULATION_BEGIN "


class NativeBenchmarkLogTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name) / "latest.log"

    def write(self, data):
        self.path.write_bytes(data)
        return evidence.read_markers(self.path, (A, B))

    def test_large_original_is_scanned_completely_without_archiving_unrelated_text(self):
        begin = b"[native] " + B.encode() + b'{"start":1}\r\n'
        measurement = b"[native] " + A.encode() + b'{"samples":[]}\n'
        raw = begin + (b"unrelated " + b"x" * 1013 + b"\n") * 17000 + measurement
        self.assertGreater(len(raw), evidence.WHOLE_LOG_BYTES)
        result = self.write(raw)
        self.assertEqual(result.text, B + '{"start":1}\n' + A + '{"samples":[]}\n')
        self.assertEqual(result.source_bytes, len(raw))
        self.assertEqual(result.source_sha256, hashlib.sha256(raw).hexdigest())
        self.assertEqual(self.path.read_bytes(), raw)

    def test_valid_prefix_never_accepts_a_scan_bound_or_hidden_late_marker(self):
        raw = A.encode() + b"{}\n" + b"x\n" * 50 + A.encode() + b"{}\n"
        self.path.write_bytes(raw)
        with patch.object(evidence, "SCAN_BYTES", len(raw) - 1), self.assertRaises(ValueError):
            evidence.read_markers(self.path, (A,))
        result = evidence.read_markers(self.path, (A,))
        self.assertEqual(result.text.count(A), 2)

    def test_repeated_same_line_and_incomplete_record_fail(self):
        for raw in (A.encode() + b"{} " + A.encode() + b"{}\n", A.encode() + b"{}"):
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                self.write(raw)

    def test_line_payload_and_record_caps_fail_closed(self):
        for raw in (b"x" * (evidence.LINE_BYTES + 1) + b"\n" + A.encode() + b"{}\n",
                    A.encode() + b" " * (evidence.PAYLOAD_BYTES + 1) + b"\n",
                    (A.encode() + b"{}\n") * (evidence.MAX_RECORDS + 1)):
            with self.subTest(length=len(raw)), self.assertRaises(ValueError):
                self.write(raw)

    def test_missing_linked_and_invalid_utf8_marker_fail(self):
        with self.assertRaises(OSError):
            evidence.read_markers(self.path, (A,))
        original = self.path.with_name("original.log")
        original.write_bytes(A.encode() + b"{}\n")
        self.path.symlink_to(original)
        with self.assertRaises(ValueError):
            evidence.read_markers(self.path, (A,))
        self.path.unlink()
        with self.assertRaises(ValueError):
            self.write(A.encode() + b"\xff\n")

    def test_unrelated_log_has_no_measurement(self):
        self.assertEqual(self.write(b"unrelated\n").text, "")


if __name__ == "__main__":
    unittest.main()
