from pathlib import Path
import hashlib
import json
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import retain_native_fixture_evidence as evidence


class NativeFixtureRetentionTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.source, self.output = self.root / "original", self.root / "retained"
        self.source.mkdir()

    def original(self, relative, data):
        path = self.source / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return path

    def test_original_bytes_and_distinct_profiles_are_not_rewritten(self):
        data = b'{"native_body":true,"position":[1.25,72.0,-4.5]}\n'
        path = self.original("housing-journey-evidence/household-entry-observations.json", data)
        report = evidence.retain(self.source, self.output)
        target = self.output / path.relative_to(self.source)
        self.assertEqual(target.read_bytes(), data)
        self.assertEqual(report["files"][0]["sha256"], hashlib.sha256(data).hexdigest())
        self.assertEqual(report["status"], "diagnostic_only")
        self.assertEqual(report["retained_bytes"], len(data))
        self.assertEqual(json.loads((self.output / "retention.json").read_text()), report)

    def test_large_original_has_an_explicit_omission_and_compact_report_survives(self):
        self.original("housing-journey-evidence/full-house-occupancy.json", b"x" * 33)
        self.original("housing-journey-evidence/household-entry-observations.json", b"{}\n")
        with patch.object(evidence, "FILE_BYTES", 32):
            report = evidence.retain(self.source, self.output)
        rows = {row["path"]: row for row in report["files"]}
        self.assertEqual(rows["housing-journey-evidence/full-house-occupancy.json"]["status"], "file_limit")
        self.assertEqual(rows["housing-journey-evidence/household-entry-observations.json"]["status"], "retained")
        self.assertFalse((self.output / "housing-journey-evidence/full-house-occupancy.json").exists())

    def test_level_resource_root_receipts_are_retained_at_their_original_paths(self):
        originals = [
            self.original("world/growth-journey-evidence/stair-edge-work-descent.json", b'{"passed":false}\n'),
            self.original("world/development-journey-evidence/occupied-start-movement.json", b'{"actual_contact":true}\n'),
            self.original("world/colossus-mastery-evidence/first-certificate.json", b'{"status":"diagnostic_only","paid_seconds":46}\n'),
            self.original("world/weapon-funds-evidence/primordium_heavens_edge-tanker.json", b'{"status":"diagnostic_only","market_gold":3446,"daily_salary":2466}\n'),
            self.original("world/native-gate-lifecycle-evidence/nativeburiedannexrevealsandcompletesprivateobjectivethroughrealbossdeaths.json", b'{"status":"diagnostic_only","stage":0}\n'),
        ]
        report = evidence.retain(self.source, self.output)
        rows = {row["path"]: row for row in report["files"]}
        for original in originals:
            relative = original.relative_to(self.source)
            self.assertEqual((self.output / relative).read_bytes(), original.read_bytes())
            self.assertEqual(rows[relative.as_posix()]["sha256"], hashlib.sha256(original.read_bytes()).hexdigest())
            self.assertEqual(rows[relative.as_posix()]["status"], "retained")
        self.assertEqual(report["retained_files"], 5)

    def test_total_bound_records_every_omitted_original(self):
        for name in ["a", "b", "c"]:
            self.original(f"growth-journey-evidence/{name}.json", b"{}\n")
        with patch.object(evidence, "TOTAL_BYTES", 6):
            report = evidence.retain(self.source, self.output)
        self.assertEqual(report["retained_bytes"], 6)
        self.assertEqual([row["status"] for row in report["files"]], ["retained", "retained", "total_limit"])

    def test_unrelated_world_files_and_external_symlinks_are_not_exported(self):
        external = self.root / "unrelated.json"
        external.write_bytes(b"private")
        folder = self.source / "development-lectern-evidence"
        folder.mkdir()
        (folder / "foreign.json").symlink_to(external)
        self.original("world/playerdata/private.json", b"unrelated")
        report = evidence.retain(self.source, self.output)
        self.assertEqual(report["retained_files"], 0)
        self.assertEqual(len(report["files"]), 1)
        self.assertEqual(report["files"][0]["status"], "not_owned_regular_file")

    def test_discovery_is_bounded_and_unknown_omissions_are_explicit(self):
        for name in ["a", "b", "c"]:
            self.original(f"housing-journey-evidence/{name}.json", b"{}\n")
        self.original("growth-journey-evidence/late.json", b"{}\n")
        with patch.object(evidence, "DISCOVERY_COUNT", 2):
            report = evidence.retain(self.source, self.output)
        self.assertEqual(report["discovered_files"], 2)
        self.assertEqual(len(report["files"]), 2)
        self.assertTrue(report["undiscovered_files_unknown"])
        groups = {row["directory"]: row for row in report["groups"]}
        self.assertEqual(groups["housing-journey-evidence"]["discovery_status"], "truncated_limit")
        self.assertEqual(groups["growth-journey-evidence"]["discovery_status"], "not_scanned_limit")


if __name__ == "__main__":
    unittest.main()
