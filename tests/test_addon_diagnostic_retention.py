import contextlib
import hashlib
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import collect_addon_results as evidence


class AddonDiagnosticRetentionTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.build = self.root / "addon/build"
        self.source = self.build / "gametest-world/development-journey-evidence/full-shop-development.json"
        self.source.parent.mkdir(parents=True)
        self.output = self.root / "test-results/powers"
        self.output.mkdir(parents=True)
        self.target = self.output / "full-shop-development.json"
        self.metadata = self.output / "full-shop-retention.json"

    def tearDown(self):
        self.temp.cleanup()

    def retain(self, commit="b" * 40):
        report = evidence.retain_full_shop_diagnostic(self.build, self.output, commit)
        self.assertEqual(json.loads(self.metadata.read_bytes()), report)
        self.assertEqual(report["source_commit"], commit)
        self.assertEqual(report["limit_bytes"], 64 * 1024 * 1024)
        return report

    def seed_stale_evidence(self):
        self.target.write_bytes(b"old receipt")
        self.metadata.write_text(json.dumps({"source_commit": "a" * 40, "status": "retained_original",
                                             "file": self.target.name, "sha256": "0" * 64, "bytes": 11}))

    def assert_unavailable(self, status):
        report = self.retain()
        self.assertEqual(report["status"], status)
        self.assertFalse(self.target.exists())
        for key in ("file", "sha256", "bytes"):
            self.assertNotIn(key, report)
        return report

    def test_original_failed_json_and_binary_bytes_are_retained_verbatim(self):
        for data in (b'{ "passed": false, "failure": "original timeout", "tail": [1, 2] }\r\n',
                     b'\xff\x00{ "passed": false }\r\n'):
            with self.subTest(payload=data):
                self.source.write_bytes(data)
                report = self.retain()
                self.assertEqual(report["status"], "retained_original")
                self.assertEqual(report["bytes"], len(data))
                self.assertEqual(report["original_bytes"], len(data))
                self.assertEqual(report["sha256"], hashlib.sha256(data).hexdigest())
                self.assertEqual(self.target.read_bytes(), data)
                self.assertEqual(self.source.read_bytes(), data)

    def test_original_above_generic_16_mib_limit_is_retained_below_64_mib(self):
        data = b"native trace\r\n" * (17 * 1024 * 1024 // 14 + 1)
        self.assertGreater(len(data), 16 * 1024 * 1024)
        self.assertLess(len(data), 64 * 1024 * 1024)
        self.source.write_bytes(data)
        report = self.retain()
        self.assertEqual(report["status"], "retained_original")
        self.assertEqual(report["sha256"], hashlib.sha256(data).hexdigest())
        self.assertEqual(self.target.read_bytes(), data)

    def test_missing_current_source_removes_stale_payload_and_refreshes_metadata(self):
        self.seed_stale_evidence()
        self.assert_unavailable("missing")

    def test_linked_source_is_not_read_or_copied(self):
        original = self.root / "unrelated.json"
        original.write_bytes(b'{"passed":false}')
        self.source.symlink_to(original)
        self.seed_stale_evidence()
        self.assert_unavailable("linked")
        self.assertEqual(original.read_bytes(), b'{"passed":false}')

    def test_empty_and_oversized_sources_remove_stale_payload(self):
        for size, status in ((0, "empty"), (64 * 1024 * 1024 + 1, "oversized")):
            with self.subTest(size=size):
                with self.source.open("wb") as stream:
                    if size:
                        stream.seek(size - 1)
                        stream.write(b"x")
                self.seed_stale_evidence()
                report = self.assert_unavailable(status)
                self.assertEqual(report["original_bytes"], size)

    def test_stale_target_link_is_removed_without_writing_its_destination(self):
        original = self.root / "unrelated.json"
        original.write_bytes(b"must stay unchanged")
        self.target.symlink_to(original)
        self.source.write_bytes(b"new original receipt")
        report = self.retain()
        self.assertEqual(report["status"], "retained_original")
        self.assertFalse(self.target.is_symlink())
        self.assertEqual(self.target.read_bytes(), b"new original receipt")
        self.assertEqual(original.read_bytes(), b"must stay unchanged")

    def test_diagnostic_does_not_change_xml_or_collected_acceptance(self):
        native = self.build / "gametest-world/gametest-results.xml"
        xml = b'<testsuite><testcase name="fullshop" classname="huntersgates:empty"><failure message="original deadline" /></testcase></testsuite>'
        native.write_bytes(xml)
        with patch.dict("os.environ", {"GITHUB_SHA": "c" * 40}), contextlib.redirect_stdout(io.StringIO()):
            before = evidence.collect(self.root)
            self.source.write_bytes(b'{ "passed": false, "cursor": 342 }\r\n')
            after = evidence.collect(self.root)
        self.assertEqual(after, before)
        self.assertEqual(after["native_integration"], {"status": "fail", "tests": 1, "failed": 1, "skipped": 0,
            "failure_details": [{"test": "fullshop", "classname": "huntersgates:empty", "kind": "failure", "message": "original deadline"}],
            "failure_details_omitted": 0})
        self.assertEqual(native.read_bytes(), xml)
        self.assertEqual((self.output / "gametest-world/gametest-results.xml").read_bytes(), xml)
        self.assertEqual(self.target.read_bytes(), self.source.read_bytes())
        self.assertEqual(json.loads(self.metadata.read_bytes())["source_commit"], "c" * 40)


if __name__ == "__main__":
    unittest.main()
