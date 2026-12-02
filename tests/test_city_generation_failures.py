"""Diagnostic summaries use synthetic captures and never confer audit acceptance."""
from contextlib import redirect_stderr, redirect_stdout
from copy import deepcopy
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import summarize_city_generation_failures as diagnostic


def chunk(x=0, digest="a", counts=None):
    return {"chunk_x": x, "chunk_z": 0, "min_y": -64, "max_y": 319, "hash_scope": "synthetic block IDs",
            "sha256": digest * 64, "block_counts": counts or {"minecraft:air": 98300, "minecraft:glass": 4},
            "above_ground_min_y": 72, "above_ground_max_y": 167,
            "above_ground_block_counts": {"minecraft:air": 24572, "minecraft:glass": 4},
            "native_city": True, "native_building": "synthetic", "ground_y": 71, "floors": 4,
            "ruin_level": -1, "explosions": 0}


def world(label, snapshots=None):
    snapshots = [chunk(), chunk(1)] if snapshots is None else snapshots
    return {"label": label, "seed": 3, "actual_level_seed": 3,
            "manifest": [{"chunk_x": x, "chunk_z": 0} for x in range(2)], "explicit_full_requests": 2,
            "scanned_chunks": len(snapshots), "scans_complete": len(snapshots) == 2,
            "chunks": {f"{item['chunk_x']},0": item for item in snapshots},
            "native_observations": {"events": []}, "metadata_readback": {}}


def report(worlds=None):
    return {"schema": 1, "status": "failed", "seed": 3, "source_commit": "e" * 40,
            "recorded_at": "2026-12-01T16:00:00Z", "current_step": "compare independent worlds",
            "error": "Actual full-height block or native metadata differs", "explicit_full_requests": 4,
            "worlds": [world("forward"), world("reverse")] if worlds is None else worlds}


def diagnostic_world():
    result = world("forward", [chunk()])
    result["manifest"] = [{"chunk_x": x, "chunk_z": 0} for x in range(98)]
    return result


def feature_trace():
    return {"schema": 1, "scope": "synthetic successful region writes, not provenance", "manifest_size": 98,
            "observed_writes": 2, "sample_limit": 512, "omitted_samples": 0, "transition_limit": 256,
            "omitted_transition_writes": 0, "error_count": 0, "errors": [], "stopped": True,
            "transitions": [{"feature": "minecraft:rooted_azalea_tree", "before": "minecraft:terracotta",
                             "after": "minecraft:rooted_dirt", "count": 2}],
            "samples": [{"sequence": i, "generating_chunk": [0, 0], "target_chunk": [0, 0], "position": [i, 80, 0],
                         "feature": "minecraft:rooted_azalea_tree", "before": "minecraft:terracotta", "after": "minecraft:rooted_dirt"}
                        for i in (1, 2)]}


def generation_metadata(city=True):
    return {"native_city": city, "native_building": "synthetic" if city else None,
            "selected_building": "synthetic", "has_building": city, "city_level": 0, "ground_y": 71, "floors": 5,
            "multibuilding_position": [0, 0, 1, 1], "direct_structure_avoidance": not city,
            "outside_chunk": False, "city_dispatch_before_void_check": city}


def add_generation_call(world, same=False):
    generation = generation_metadata()
    readback = generation_metadata(False)
    original = {"chunk_x": 0, "chunk_z": 0, "building_info_identity_hash": 42, "provider_identity_hash": 7,
                "generation_world_class": "net.minecraft.server.level.WorldGenRegion", "returned_original": True,
                "stage": "complete", "metadata": generation, "region_center": [0, 0],
                "structure_references": [{"chunk_x": x, "chunk_z": z, "available": True,
                                          "structure_type_count": 0, "truncated": False, "structures": []}
                                         for z in range(-1, 2) for x in range(-1, 2)]}
    world["native_generation_calls"] = {"schema": 1, "scope": "synthetic original references", "manifest_size": 98,
            "captured_chunks": 1, "duplicates": 0, "error_count": 0, "errors": [], "stopped": True, "chunks": {"0,0": original}}
    world["metadata_readback"] = {"0,0": {"chunk_x": 0, "chunk_z": 0, "read_index": 1, "stage": "complete",
            "recorded_event_kind": "city", "native_city": False, "native_building": None,
            "generation_call": {"captured": True, "readback_identity_hash": 42,
                                "same_building_info_reference": same, "generation_metadata": deepcopy(generation),
                                "retained_original_metadata": deepcopy(generation), "original_metadata_unchanged": True,
                                "readback_metadata": readback, "generation_metadata_equal": False}}}


class CityGenerationFailureSummaryTests(unittest.TestCase):
    def test_missing_reverse_preserves_failure_and_unscanned_readback(self):
        forward = world("forward", [chunk()])
        forward["metadata_readback"] = {"1,0": {"chunk_x": 1, "chunk_z": 0, "read_index": 2,
            "stage": "complete", "recorded_event_kind": "city", "native_city": False, "native_building": None,
            "reacquired_information_same": True, "reacquired_provider_same": True,
            "before_read_is_actual_level": True, "after_metadata_is_actual_level": True}}
        original = report([forward])
        summary = diagnostic.summarize(original)
        self.assertFalse(summary["city_audit_acceptance"])
        self.assertEqual(summary["report_status"], "failed")
        self.assertEqual(summary["error"], original["error"])
        self.assertEqual(summary["source_commit"], original["source_commit"])
        self.assertEqual(summary["missing_worlds"], ["reverse"])
        self.assertEqual(summary["comparison"]["status"], "unavailable_missing_world")
        self.assertEqual(summary["worlds"][0]["completion"], "partial")
        mismatch = summary["worlds"][0]["native_metadata"]["event_kind_mismatches"]["items"][0]
        self.assertEqual(mismatch["chunk"], "1,0")
        self.assertEqual(mismatch["generation_object_identity"], "not_recorded")

    def test_matching_partial_overlap_is_never_complete_or_accepted(self):
        summary = diagnostic.summarize(report([world("forward"), world("reverse", [chunk()])]))
        comparison = summary["comparison"]
        self.assertEqual(comparison["matched_captured_chunks"], 1)
        self.assertEqual(comparison["status"], "partial_snapshot_comparison")
        self.assertFalse(comparison["complete_manifest_comparison"])
        self.assertTrue(comparison["hashes"]["observed_hashes_equal"])
        self.assertEqual(comparison["forward_only_captured_chunks"]["items"], ["1,0"])
        self.assertFalse(summary["city_audit_acceptance"])

    def test_full_height_and_above_ground_count_deltas_are_independent(self):
        original = report()
        reverse = original["worlds"][1]["chunks"]
        reverse["0,0"]["sha256"] = "b" * 64
        reverse["0,0"]["block_counts"] = {"minecraft:air": 98300, "minecraft:glass": 2, "minecraft:rooted_dirt": 2}
        reverse["0,0"]["above_ground_block_counts"] = {"minecraft:air": 24572, "minecraft:glass": 3, "minecraft:rooted_dirt": 1}
        reverse["1,0"]["sha256"] = "c" * 64
        reverse["1,0"]["block_counts"] = {"minecraft:air": 98299, "minecraft:glass": 5}
        comparison = diagnostic.summarize(original)["comparison"]
        self.assertEqual(comparison["hashes"]["different_chunks"]["count"], 2)
        aggregate = {row["block"]: row for row in comparison["full_height_counts"]["block_differences"]["items"]}
        self.assertEqual(aggregate["minecraft:glass"]["changed_chunks"], 2)
        self.assertEqual(aggregate["minecraft:glass"]["net_reverse_minus_forward"], -1)
        self.assertEqual(aggregate["minecraft:glass"]["sum_absolute_chunk_delta"], 3)
        self.assertEqual(comparison["above_ground_counts"]["different_chunks"]["count"], 1)

    def test_hash_difference_with_equal_counts_remains_visible(self):
        original = report()
        original["worlds"][1]["chunks"]["0,0"]["sha256"] = "b" * 64
        comparison = diagnostic.summarize(original)["comparison"]
        self.assertFalse(comparison["hashes"]["observed_hashes_equal"])
        self.assertTrue(comparison["full_height_counts"]["observed_counts_equal"])

    def test_identical_hash_with_different_counts_is_not_hidden(self):
        original = report()
        original["worlds"][1]["chunks"]["0,0"]["block_counts"]["minecraft:glass"] = 5
        comparison = diagnostic.summarize(original)["comparison"]
        self.assertEqual(comparison["hashes"]["identical_hashes_with_different_counts"]["items"], ["0,0"])

    def test_no_shared_snapshots_does_not_report_vacuous_equality(self):
        summary = diagnostic.summarize(report([world("forward", []), world("reverse", [])]))
        self.assertIsNone(summary["comparison"]["hashes"]["observed_hashes_equal"])
        self.assertIsNone(summary["comparison"]["full_height_counts"]["observed_counts_equal"])
        self.assertFalse(summary["comparison"]["complete_manifest_comparison"])

    def test_different_height_ranges_are_not_counted_as_comparable(self):
        original = report()
        original["worlds"][1]["chunks"]["0,0"]["above_ground_min_y"] = 78
        comparison = diagnostic.summarize(original)["comparison"]["above_ground_counts"]
        self.assertEqual(comparison["compared_chunks"], 1)
        self.assertEqual(comparison["incompatible_height_ranges"]["items"], ["0,0"])

    def test_bounds_preserve_total_counts_and_never_mutate_original(self):
        original = report()
        for value in original["worlds"][1]["chunks"].values():
            value["sha256"] = "b" * 64
            value["block_counts"] = {"minecraft:air": 98299, "minecraft:glass": 5}
        copy = deepcopy(original)
        comparison = diagnostic.summarize(original, max_details=1)["comparison"]
        self.assertEqual(comparison["hashes"]["different_chunks"], {"count": 2, "items": ["0,0"], "omitted": 1})
        self.assertEqual(comparison["full_height_counts"]["chunk_details"]["omitted"], 1)
        self.assertEqual(original, copy)

    def test_reported_pass_does_not_turn_summary_into_acceptance(self):
        original = report()
        original["status"] = "passed"
        original.pop("error")
        summary = diagnostic.summarize(original)
        self.assertEqual(summary["report_status"], "passed")
        self.assertEqual(summary["status"], "diagnostic_summary")
        self.assertFalse(summary["city_audit_acceptance"])

    def test_seed_disagreement_prevents_world_comparison(self):
        original = report()
        original["worlds"][1]["actual_level_seed"] = 23
        summary = diagnostic.summarize(original)
        self.assertEqual(summary["comparison"]["status"], "unavailable_inconsistent_seed")
        self.assertEqual(summary["seed_identity_issues"][0]["value"], 23)

    def test_feature_transition_counts_and_bounded_samples_remain_exact(self):
        forward = diagnostic_world()
        forward["feature_write_trace"] = feature_trace()
        summary = diagnostic.summarize(report([forward]), max_details=1)
        trace = summary["worlds"][0]["feature_write_trace"]
        self.assertEqual(trace["observed_writes"], 2)
        self.assertEqual(trace["transitions"][0]["count"], 2)
        self.assertEqual(trace["samples"]["omitted"], 1)
        self.assertEqual(trace["trace_omitted_samples"], 0)
        self.assertIn("provenance is not inferred", trace["provenance_limit"])
        self.assertFalse(summary["city_audit_acceptance"])

    def test_feature_trace_rejects_invalid_accounting_and_target_coordinates(self):
        for change in (lambda trace: trace.update(omitted_samples=1),
                       lambda trace: trace["transitions"][0].update(count=3),
                       lambda trace: trace["samples"][0].update(position=[32, 80, 0]),
                       lambda trace: trace.update(sample_limit=1024)):
            with self.subTest(change=change):
                forward = diagnostic_world()
                forward["feature_write_trace"] = feature_trace()
                change(forward["feature_write_trace"])
                with self.assertRaises(ValueError):
                    diagnostic.summarize(report([forward]))

    def test_native_reference_identity_uses_explicit_boolean_not_equal_hashes(self):
        forward = diagnostic_world()
        add_generation_call(forward)
        summary = diagnostic.summarize(report([forward]))
        native = summary["worlds"][0]["native_metadata"]
        self.assertEqual(native["generation_reference_identity_counts"], {"same": 0, "different": 1, "not_recorded": 0})
        mismatch = native["event_kind_mismatches"]["items"][0]
        self.assertEqual(mismatch["generation_object_identity"], "different")
        self.assertTrue(mismatch["retained_reference_comparison"]["original_metadata_unchanged"])
        self.assertFalse(mismatch["retained_reference_comparison"]["generation_metadata_equal"])

    def test_native_reference_requires_boolean_and_consistent_metadata(self):
        for change in (lambda call: call.update(same_building_info_reference="false"),
                       lambda call: call.update(generation_metadata_equal=True),
                       lambda call: call["generation_metadata"].update(floors=9)):
            with self.subTest(change=change):
                forward = diagnostic_world()
                add_generation_call(forward)
                change(forward["metadata_readback"]["0,0"]["generation_call"])
                with self.assertRaises(ValueError):
                    diagnostic.summarize(report([forward]))

    def test_native_capture_rejects_incomplete_structure_region_and_count(self):
        for change in (lambda calls: calls.update(captured_chunks=2),
                       lambda calls: calls["chunks"]["0,0"]["structure_references"].pop()):
            with self.subTest(change=change):
                forward = diagnostic_world()
                add_generation_call(forward)
                change(forward["native_generation_calls"])
                with self.assertRaises(ValueError):
                    diagnostic.summarize(report([forward]))

    def test_placeholder_reverse_and_empty_native_recorder_remain_partial(self):
        forward = world("forward")
        placeholder = {"label": "reverse", "seed": 3, "native_generation_calls": {}, "feature_write_trace": {}}
        summary = diagnostic.summarize(report([forward, placeholder]))
        self.assertEqual(summary["comparison"]["status"], "partial_snapshot_comparison")
        self.assertFalse(summary["comparison"]["complete_manifest_comparison"])
        self.assertEqual(summary["worlds"][1]["native_metadata"]["generation_calls"]["status"], "not_captured")

    def test_cli_writes_separate_output_and_refuses_to_overwrite_evidence(self):
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / "result.json"
            output = Path(directory) / "summary.json"
            original = json.dumps(report())
            source.write_text(original)
            self.assertEqual(diagnostic.main([str(source), "--output", str(output)]), 0)
            self.assertEqual(json.loads(output.read_text())["report_status"], "failed")
            with redirect_stderr(io.StringIO()):
                self.assertEqual(diagnostic.main([str(source), "--output", str(source)]), 1)
            self.assertEqual(source.read_text(), original)

    def test_cli_stdout_and_duplicate_input_rejection(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "result.json"
            path.write_text(json.dumps(report()))
            out = io.StringIO()
            with redirect_stdout(out):
                self.assertEqual(diagnostic.main([str(path)]), 0)
            self.assertFalse(json.loads(out.getvalue())["city_audit_acceptance"])
            path.write_text('{"schema":1,"status":"failed","status":"passed"}')
            with self.assertRaisesRegex(ValueError, "Duplicate"):
                diagnostic.read_report(path)


if __name__ == "__main__":
    unittest.main()
