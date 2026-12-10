"""Bounded diagnostic retention does not replace actual native outcomes."""
import contextlib
import io
import json
from pathlib import Path
import re
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import collect_addon_results as evidence


def batch(name):
    return f"[GameTestRunner]: Running test batch '{name}:0' (1 tests)...\n"


def marker(prefix, value):
    return f"[NativeSocietyGateLifecycleGameTests]: {prefix} {value}\n"


class GateLogCollectionTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.log = self.root / "addon/build/gametest-world/logs/latest.log"
        self.log.parent.mkdir(parents=True)

    def read(self, text):
        self.log.write_text(text, encoding="utf-8")
        return evidence.gate_lifecycle_observations(self.log)

    def collect(self):
        with contextlib.redirect_stdout(io.StringIO()):
            return evidence.collect(self.root)

    def test_marker_and_case_allowlists_cover_the_original_gate_fixture(self):
        root = Path(__file__).resolve().parents[1]
        source = (root / "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGateLifecycleGameTests.java").read_text()
        markers = set(re.findall(r'"(HG_NATIVE_[A-Z_]+)(?= )', source))
        cases = {name.lower() for name in evidence._GAME_METHOD.findall(source)}
        self.assertEqual(set(evidence.GATE_MARKERS), markers)
        self.assertEqual(set(evidence.GATE_CASES.values()), cases)

    def test_each_case_and_prefix_keeps_first_and_last_without_repeated_tail_flooding(self):
        text = "unrelated private log content\n"
        for name in ("huntersgates_native_hidden_annex_journey", "huntersgates_native_red_gate_journey"):
            text += batch(name) + marker("HG_NATIVE_RED_ENTRY_SNAPSHOT", "entry=true")
            text += "".join(marker("HG_NATIVE_RED_RETURN_AFTER", f"stage={i}") for i in range(20))
        result = self.read(text)
        self.assertEqual(result["marker_lines_observed"], 42)
        self.assertEqual(len(result["groups"]), 4)
        self.assertEqual(len(result["case_batches"]), 2)
        self.assertTrue(all(row["observed_batches"] == 1 for row in result["case_batches"].values()))
        self.assertEqual(result["non_marker_lines_ignored"], 3)
        for group in result["groups"]:
            self.assertNotEqual(group["case"], "unattributed")
            if group["prefix"] == "HG_NATIVE_RED_RETURN_AFTER":
                self.assertEqual(group["observed_lines"], 20)
                self.assertEqual(group["omitted_middle_lines"], 18)
                self.assertIn("stage=0", group["first"]["text"])
                self.assertIn("stage=19", group["last"]["text"])
                self.assertLess(group["first"]["byte_offset"], group["last"]["byte_offset"])
        self.assertNotIn("unrelated private log content", json.dumps(result))

    def test_other_batch_and_scan_gap_cannot_borrow_previous_case_attribution(self):
        head = batch("huntersgates_native_hidden_annex_journey") + marker("HG_NATIVE_RED_ENTRY_SNAPSHOT", "first=true")
        tail = marker("HG_NATIVE_RED_RETURN_AFTER", "after_gap=true") + batch("huntersgates_native_red_gate_journey")
        tail += marker("HG_NATIVE_RED_ENTRY_SNAPSHOT", "last=true")
        data = head + "x" * 4000 + "\n" + tail
        with patch.object(evidence, "GATE_SCAN_BYTES", 1024):
            result = self.read(data)
        self.assertEqual(result["scanned_bytes"], 1024)
        self.assertEqual(result["unscanned_bytes"], len(data.encode()) - 1024)
        self.assertEqual(len(result["scan_ranges"]), 2)
        self.assertGreater(result["boundary_fragment_bytes_omitted"], 0)
        after = next(g for g in result["groups"] if g["prefix"] == "HG_NATIVE_RED_RETURN_AFTER")
        self.assertEqual(after["case"], "unattributed")
        result = self.read(head + batch("unrelated_case") + marker("HG_NATIVE_RED_RETURN_AFTER", "other=true"))
        after = next(g for g in result["groups"] if g["prefix"] == "HG_NATIVE_RED_RETURN_AFTER")
        self.assertEqual(after["case"], "unattributed")

    def test_oversized_original_lines_are_not_partially_emitted_and_scrubbed_text_is_bounded(self):
        text = batch("huntersgates_native_red_gate_journey")
        text += marker("HG_NATIVE_RED_RETURN_BEFORE", "--accessToken do-not-retain " + "x" * 900)
        text += marker("HG_NATIVE_RED_RETURN_AFTER", "secret=do-not-retain " + "y" * 140)
        with patch.object(evidence, "GATE_READ_LINE_BYTES", 256), patch.object(evidence, "GATE_TEXT_BYTES", 96):
            result = self.read(text)
        before = next(g for g in result["groups"] if g["prefix"] == "HG_NATIVE_RED_RETURN_BEFORE")["first"]
        after = next(g for g in result["groups"] if g["prefix"] == "HG_NATIVE_RED_RETURN_AFTER")["first"]
        self.assertIsNone(before["text"])
        self.assertEqual(before["text_omission"], "oversized original line")
        self.assertEqual(result["oversized_lines"], 1)
        self.assertTrue(after["text_truncated"])
        self.assertLessEqual(len(after["text"].encode()), 96)
        self.assertNotIn("do-not-retain", json.dumps(result))

    def test_only_scrubbed_known_marker_lines_are_retained(self):
        values = ("authorization=Bearer bearer-secret --accessToken cli-secret password=password-secret "
                  "email=owner@example.test host=192.0.2.7 "
                  "gate=679cc110-2eb3-422d-842c-666ebc5bd9a5 path=C:/Users/PrivateOwner/data")
        result = self.read(batch("huntersgates_native_red_gate_journey")
                           + marker("HG_NATIVE_RED_ENTRY_SNAPSHOT", values)
                           + marker("HG_NATIVE_UNRELATED_SECRET", "unknown-secret"))
        encoded = json.dumps(result)
        for value in ("bearer-secret", "cli-secret", "password-secret", "owner@example.test", "192.0.2.7",
                      "679cc110-2eb3-422d-842c-666ebc5bd9a5", "PrivateOwner", "unknown-secret"):
            self.assertNotIn(value, encoded)
        self.assertIn("[REDACTED]", encoded)
        self.assertEqual(result["marker_lines_observed"], 1)

    def test_all_case_prefix_first_last_records_fit_total_bound_even_with_json_escaping(self):
        text = ""
        for name in [*evidence.GATE_CASES, "unrelated_case"]:
            text += batch(name)
            for prefix in evidence.GATE_MARKERS:
                for i in range(2):
                    text += marker(prefix, f"observation={i} " + "\x00" * 1100)
        self.read(text)
        result = self.collect()
        path = self.root / "test-results/powers/gametest-world/gate-lifecycle-observations.json"
        retained = json.loads(path.read_text())
        # Five native cases plus unattributed lines, for all eleven known
        # prefixes including an unavailable lifecycle-observer receipt.
        self.assertEqual(len(retained["groups"]), 66)
        self.assertLessEqual(path.stat().st_size, evidence.GATE_OUTPUT_BYTES)
        self.assertEqual(result["gate_lifecycle_diagnostics"]["gametest-world"]["bytes"], path.stat().st_size)
        self.assertEqual(retained["status"], "diagnostic_only")

    def test_growth_receipts_keep_existing_file_bound_and_diagnostics_do_not_override_native_failure(self):
        for profile in ("gametest-world", "gametest-without-society"):
            folder = self.root / "addon/build" / profile / "growth-journey-evidence"
            folder.mkdir(parents=True)
            (folder / "automatic-annex-development.json").write_text('{"stage":"original"}')
            with (folder / "oversized.json").open("wb") as stream:
                stream.seek(16 * 1024 * 1024)
                stream.write(b"x")
        (self.log.parent.parent / "gametest-results.xml").write_text(
            '<testsuite><testcase classname="huntersgates:empty" name="original"><failure message="original failure"/></testcase></testsuite>')
        self.read(batch("huntersgates_native_red_gate_journey") + marker("HG_NATIVE_RED_GATE_JOURNEY", "nativeReturn=true"))
        result = self.collect()
        self.assertEqual(result["native_integration"]["status"], "fail")
        for profile in ("gametest-world", "gametest-without-society"):
            folder = self.root / "test-results/powers" / profile / "growth-journey-evidence"
            self.assertTrue((folder / "automatic-annex-development.json").is_file())
            self.assertFalse((folder / "oversized.json").exists())
        absent = result["gate_lifecycle_diagnostics"]["gametest-without-society"]
        self.assertEqual(absent["status"], "diagnostic_only")
        self.assertEqual(absent["source_status"], "missing")


if __name__ == "__main__":
    unittest.main()
