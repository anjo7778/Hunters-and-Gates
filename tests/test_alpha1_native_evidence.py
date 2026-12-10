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
            "preparation": {"columns": 65, "requested": 65, "ready": 65, "pending": 0, "real_ticks": 100,
                            "elapsed_ms": 5_000, "retained_tickets": 0, "runner_started": True,
                            "arena_columns": 16, "citylife_support_columns": 49, "deadline_ms": 360_000,
                            "deadline_scope": "entire_preparation_before_first_case", "stage": "complete",
                            "groups": [{"name": "arena", "columns": 16, "elapsed_ms": 2_000},
                                       {"name": "original_city_life", "columns": 49, "elapsed_ms": 3_000}],
                            "requests_per_tick_limit": 2, "pending_limit": 4},
            "citylife_support": {"owner": "com.huntersandgates.test.NativeSocietyCityLifeGameTests",
                                 "fixture_origin": [16384, 199, 16384], "columns": self.support_columns()},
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

    @staticmethod
    def support_columns():
        # Reviewed native nine-facility footprint plus the actual entry neighbors.
        footprints = ((18538, 18539, 18539), (18542, 18544, 18540), (18547, 18548, 18539),
                      (18551, 18552, 18539), (18554, 18554, 18538), (18557, 18558, 18540),
                      (18561, 18562, 18539), (18564, 18565, 18539), (18567, 18568, 18539))
        columns = {(x, z) for left, right, far in footprints
                   for x in range(left, right + 1) for z in range(18538, far + 1)}
        columns.update((x, 18537) for x in (18538, 18543, 18547, 18551, 18554, 18557, 18561, 18564, 18567))
        return [list(pair) for pair in sorted(columns)]

    def save(self):
        self.write(self.directory / "alpha1-native-summary.json", self.summary)

    def verify(self):
        return reader.verify(self.directory, self.source, self.inventory)

    def test_success_stays_component_only_and_hashes_original_evidence(self):
        result = self.verify()
        self.assertFalse(result["qualification"])
        self.assertEqual(result["original_cases"], 1)
        self.assertEqual(len(result["original_evidence"]), 5)
        self.assertEqual(result["preparation"], self.summary["preparation"])

    def test_missing_partial_or_unknown_preparation_proof_is_rejected(self):
        original = deepcopy(self.summary)
        for value in (None, {}, {key: value for key, value in original["preparation"].items() if key != "deadline_ms"},
                      {**original["preparation"], "second_stage_deadline_ms": 360_000}):
            with self.subTest(value=value):
                self.summary = deepcopy(original); self.summary["preparation"] = value; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_passed_label_cannot_hide_unprepared_columns_pending_futures_or_tickets(self):
        original = deepcopy(self.summary)
        for key, value in (("columns", 56), ("ready", 16), ("requested", 20), ("pending", 4),
                           ("arena_columns", 15), ("citylife_support_columns", 40), ("retained_tickets", 1),
                           ("runner_started", False), ("runner_started", 1), ("pending", False)):
            with self.subTest(key=key, value=value):
                self.summary = deepcopy(original); self.summary["preparation"][key] = value; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_original_fixed_finite_six_minute_total_bound_is_required(self):
        original = deepcopy(self.summary)
        for key, value in (("deadline_ms", 180_000), ("deadline_ms", 720_000), ("deadline_ms", 0),
                           ("deadline_ms", 360_000.0), ("deadline_ms", float("inf")),
                           ("deadline_scope", "each_preparation_stage_before_first_case"), ("deadline_scope", "per_tick"),
                           ("stage", "arena"), ("stage", "city_life"),
                           ("elapsed_ms", -1), ("elapsed_ms", 0), ("elapsed_ms", 360_000), ("elapsed_ms", 720_000),
                           ("elapsed_ms", float("nan")), ("elapsed_ms", float("inf")),
                           ("elapsed_ms", 1.0), ("elapsed_ms", True)):
            with self.subTest(key=key, value=value):
                self.summary = deepcopy(original); self.summary["preparation"][key] = value; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_each_original_region_requires_a_finite_diagnostic_duration(self):
        original = deepcopy(self.summary)
        for index in range(2):
            for key, value in (("name", "replacement"), ("columns", 40), ("columns", True),
                               ("deadline_seconds", 180), ("deadline_seconds", 360),
                               ("elapsed_ms", -1), ("elapsed_ms", 0), ("elapsed_ms", 360_000),
                               ("elapsed_ms", 720_000), ("elapsed_ms", float("nan")),
                               ("elapsed_ms", float("inf")), ("elapsed_ms", 1.0), ("elapsed_ms", True)):
                with self.subTest(index=index, key=key, value=value):
                    self.summary = deepcopy(original)
                    self.summary["preparation"]["groups"][index][key] = value
                    self.save()
                    reason = "finite diagnostic duration" if key == "elapsed_ms" else "region identity"
                    with self.assertRaisesRegex(ValueError, reason): self.verify()

    def test_missing_repeated_unordered_or_inconsistent_region_records_are_rejected(self):
        original = deepcopy(self.summary)
        groups = original["preparation"]["groups"]
        for value in (None, [], groups[:1], groups + groups[:1], list(reversed(groups)),
                      [groups[0], groups[0]], [{**groups[0], "extra_deadline": 360}, groups[1]],
                      [groups[0], {key: value for key, value in groups[1].items() if key != "elapsed_ms"}],
                      [groups[0], {**groups[1], "elapsed_ms": 4_000}],
                      [groups[0], {**groups[1], "elapsed_ms": 2_999}]):
            with self.subTest(value=value):
                self.summary = deepcopy(original); self.summary["preparation"]["groups"] = value; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_preparation_request_limits_and_real_ticks_are_not_relaxed(self):
        original = deepcopy(self.summary)
        for key, value in (("requests_per_tick_limit", 3), ("requests_per_tick_limit", 1),
                           ("pending_limit", 5), ("pending_limit", 4.0), ("real_ticks", 0),
                           ("real_ticks", 34), ("real_ticks", True), ("real_ticks", 35.0)):
            with self.subTest(key=key, value=value):
                self.summary = deepcopy(original); self.summary["preparation"][key] = value; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_complete_regions_share_the_fixed_total_without_separate_caps(self):
        for arena_ms, citylife_ms in ((50_000, 250_000), (250_000, 50_000), (122_782, 237_217)):
            with self.subTest(arena_ms=arena_ms, citylife_ms=citylife_ms):
                self.summary["preparation"].update(elapsed_ms=arena_ms + citylife_ms, real_ticks=7_200)
                self.summary["preparation"]["groups"][0]["elapsed_ms"] = arena_ms
                self.summary["preparation"]["groups"][1]["elapsed_ms"] = citylife_ms
                self.save()
                self.assertFalse(self.verify()["qualification"])

    def test_complete_regions_cannot_exceed_or_restart_the_total_clock(self):
        original = deepcopy(self.summary)
        for total_ms in (360_000, 360_001, 720_000):
            with self.subTest(total_ms=total_ms):
                self.summary = deepcopy(original)
                self.summary["preparation"].update(elapsed_ms=total_ms, real_ticks=7_200)
                self.summary["preparation"]["groups"][0]["elapsed_ms"] = 122_782
                self.summary["preparation"]["groups"][1]["elapsed_ms"] = total_ms - 122_782
                self.save()
                with self.assertRaisesRegex(ValueError, "six-minute total deadline"): self.verify()
        self.summary = deepcopy(original)
        self.summary["preparation"].update(elapsed_ms=180_000, real_ticks=7_200)
        self.summary["preparation"]["groups"][0]["elapsed_ms"] = 122_782
        self.summary["preparation"]["groups"][1]["elapsed_ms"] = 237_218
        self.save()
        with self.assertRaisesRegex(ValueError, "entire observed total preparation time"):
            self.verify()

    def test_original_per_stage_receipt_is_not_relabelled_as_a_total_bound(self):
        self.summary["preparation"]["deadline_ms"] = 180_000
        self.summary["preparation"]["deadline_scope"] = "each_preparation_stage_before_first_case"
        for group in self.summary["preparation"]["groups"]:
            group["deadline_seconds"] = 180
        self.save()
        with self.assertRaises(ValueError): self.verify()

    def test_original_citylife_owner_origin_and_each_support_column_are_required(self):
        original = deepcopy(self.summary)
        support = original["citylife_support"]
        mutations = (None, {**support, "owner": "other.NativeFixture"},
                     {**support, "fixture_origin": [16384, 200, 16384]},
                     {**support, "fixture_origin": [16384, 199.0, 16384]},
                     {**support, "columns": support["columns"][:-1]},
                     {**support, "columns": support["columns"][:-1] + [support["columns"][0]]},
                     {**support, "columns": [[18538, True]] + support["columns"][1:]})
        for index, value in enumerate(mutations):
            with self.subTest(index=index):
                self.summary = deepcopy(original); self.summary["citylife_support"] = value; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_changed_support_coordinate_is_rejected_even_with_49_distinct_pairs(self):
        columns = self.summary["citylife_support"]["columns"]
        columns[0] = [columns[0][0] + 1_000, columns[0][1]]
        self.assertEqual(len({tuple(pair) for pair in columns}), 49)
        self.save()
        with self.assertRaisesRegex(ValueError, "support coordinates changed"):
            self.verify()

    def test_translated_or_unrelated_support_coordinates_are_rejected(self):
        original = deepcopy(self.summary)
        actual = original["citylife_support"]["columns"]
        for columns in ([[x + 1, z] for x, z in actual], [[x, z - 1] for x, z in actual],
                        [[index, -100] for index in range(49)]):
            with self.subTest(first=columns[0]):
                self.summary = deepcopy(original)
                self.summary["citylife_support"]["columns"] = columns
                self.assertEqual(len({tuple(pair) for pair in columns}), 49)
                self.save()
                with self.assertRaisesRegex(ValueError, "support coordinates changed"):
                    self.verify()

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
