"""Original native failures and incomplete inventory must never become acceptance."""
from copy import deepcopy
import json
from pathlib import Path
import sys
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import alpha1_profile
import verify_alpha1_native as reader


class Alpha1NativeEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.run = str(uuid.uuid4())
        self.directory = Path(self.temp.name) / self.run
        self.directory.mkdir()
        self.source = "a" * 40
        self.inventory = Path(self.temp.name) / "inventory.json"
        self.case = {"holder": "com.huntersandgates.test.NativeFixture", "method": "actualCase", "name": "actualcase"}
        self.write(self.inventory, {"schema": 1, "profile": reader.PROFILE, "component_only": True,
                                    "expected_count": 1, "cases": [self.case]})
        (self.directory / "alpha1-native.marker").write_text(self.run + "\n")
        self.summary = {
            "schema": 1, "status": "passed", "component_only": True, "source": self.source, "run": self.run,
            "profile": reader.PROFILE, "seed": 9,
            "generator": "net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator",
            "expected_count": 1, "batches": 1, "finished_batches": 1, "pid": 100,
            "started_utc": "2026-12-10T12:00:00Z", "updated_utc": "2026-12-10T12:00:01Z",
            "selected": [{**self.case, "template": "huntersgates:formation_arena", "timeout_ticks": 100}],
            "outcomes": [{"name": "actualcase", "required": True, "started": True, "done": True,
                          "passed": True, "failed": False, "runtime_ms": 1}],
        }
        pins = alpha1_profile.runtime_pins(reader.ROOT)
        self.runtime = {"profile": reader.PROFILE, "source_commit": self.source,
                        "runtime_artifacts": [p["filename"] for p in pins],
                        "third_party": [{k: p[k] for k in ("filename", "size", "sha256")} for p in pins]}
        self.write(self.directory / "alpha1-runtime-inputs.json", self.runtime)
        self.report = self.directory / "gametest-results.xml"
        self.report.write_text('<testsuite failures="0"><testcase name="actualcase" time="0.001"/></testsuite>')
        self.save()

    @staticmethod
    def write(path, value):
        path.write_text(json.dumps(value), encoding="utf-8")

    def save(self):
        self.write(self.directory / "alpha1-native-summary.json", self.summary)

    def verify(self):
        return reader.verify(self.directory, self.source, self.inventory)

    def test_success_stays_component_only_and_hashes_original_evidence(self):
        result = self.verify()
        self.assertFalse(result["qualification"])
        self.assertEqual(result["original_cases"], 1)
        self.assertEqual(len(result["original_evidence"]), 5)

    def test_missing_or_repeated_original_xml_case_is_rejected(self):
        for body in ("", '<testcase name="actualcase"/><testcase name="actualcase"/>', '<testcase name="foreign"/>'):
            with self.subTest(body=body):
                self.report.write_text("<testsuite>" + body + "</testsuite>")
                with self.assertRaises(ValueError): self.verify()

    def test_original_xml_failure_error_and_skip_remain_failure(self):
        for kind in ("failure", "error", "skipped"):
            with self.subTest(kind=kind):
                self.report.write_text('<testsuite><testcase name="actualcase"><' + kind + '/></testcase></testsuite>')
                with self.assertRaises(ValueError): self.verify()

    def test_stale_foreign_source_run_and_flat_world_are_rejected(self):
        original = deepcopy(self.summary)
        for key, value in (("source", "b" * 40), ("run", str(uuid.uuid4())), ("profile", "legacy"),
                           ("seed", 0), ("seed", 3), ("generator", "net.minecraft.world.level.levelgen.FlatLevelSource")):
            with self.subTest(key=key):
                self.summary = {**deepcopy(original), key: value}; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_no_partial_cancelled_or_failed_terminal_result(self):
        for status in ("running", "blocked", "incomplete", "cancelled", "failed"):
            with self.subTest(status=status):
                self.summary["status"] = status; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_case_and_batch_must_both_be_terminal(self):
        original = deepcopy(self.summary)
        for key in ("required", "started", "done", "passed"):
            with self.subTest(key=key):
                self.summary = deepcopy(original); self.summary["outcomes"][0][key] = False; self.save()
                with self.assertRaises(ValueError): self.verify()
        self.summary = deepcopy(original); self.summary["finished_batches"] = 0; self.save()
        with self.assertRaises(ValueError): self.verify()

    def test_changed_missing_duplicate_and_physical_runtime_inputs_are_rejected(self):
        original = deepcopy(self.runtime)
        mutations = []
        changed = deepcopy(original); changed["third_party"][0]["sha256"] = "0" * 64; mutations.append(changed)
        missing = deepcopy(original); missing["third_party"].pop(); mutations.append(missing)
        duplicate = deepcopy(original); duplicate["runtime_artifacts"].append(duplicate["runtime_artifacts"][0]); mutations.append(duplicate)
        physical = deepcopy(original); physical["runtime_artifacts"].append("mtr-forged.jar"); mutations.append(physical)
        for index, value in enumerate(mutations):
            with self.subTest(index=index):
                self.write(self.directory / "alpha1-runtime-inputs.json", value)
                with self.assertRaises(ValueError): self.verify()

    def test_native_selection_and_outcomes_cannot_omit_or_repeat(self):
        original = deepcopy(self.summary)
        for key in ("selected", "outcomes"):
            for rows in ([], original[key] + original[key]):
                with self.subTest(key=key, count=len(rows)):
                    self.summary = deepcopy(original); self.summary[key] = rows; self.save()
                    with self.assertRaises(ValueError): self.verify()


if __name__ == "__main__":
    unittest.main()
