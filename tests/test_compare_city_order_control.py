"""Synthetic negative protocol fixtures, never evidence of Minecraft generation."""
from copy import deepcopy
import hashlib
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import compare_city_order_control as control

SOURCE = "a" * 40


def synthetic_capture(direction):
    manifest = deepcopy(control.MANIFEST)
    order = manifest if direction == "forward" else list(reversed(manifest))
    pipeline = {
        "source": "Public FeatureSorter reconstruction from the actual generator's possibleBiomes and getBiomeGenerationSettings; no private supplier access",
        "possible_biomes": ["minecraft:plains"],
        "placed_features_by_step_and_index": [["minecraft:ore_coal"]],
        "sha256": hashlib.sha256(b"public-feature-inputs-v1\nbiome:minecraft:plains\n0:0:minecraft:ore_coal\n").hexdigest(),
    }
    samples = [{"x": target["chunk_x"] * 16 + 8, "z": target["chunk_z"] * 16 + 8,
                "ocean_floor_height": 65, "surface_height": 65} for target in manifest]
    chunks = {}
    for target in manifest:
        key = control._key(target)
        chunks[key] = {"chunk_x": target["chunk_x"], "chunk_z": target["chunk_z"], "min_y": -64, "max_y": 319,
                       "sha256": hashlib.sha256(("SYNTHETIC NEGATIVE FIXTURE " + key).encode()).hexdigest(),
                       "block_counts": {"minecraft:stone": 98_304}}
    runtime = {"huntersgates": "0.5.0-alpha.2", "huntersgates_test": "0.5.0-alpha.2",
               "lostcities": "1.21-8.4.8", "minecraft": "1.21.1", "neoforge": "21.1.259"}
    return {
        "schema": 1, "status": "completed", "errors": [], "phase": "awaiting_normal_server_stop",
        "scope": control.SCOPE, "source_identity": SOURCE, "direction": direction, "seed": 3, "actual_level_seed": 3,
        "minecraft": "1.21.1", "dimension": "minecraft:overworld", "generator_class": control.GENERATOR,
        "hash_scope": control.HASH_SCOPE, "min_y": -64, "max_y": 319,
        "native_profile": "", "city_disabled_verified": True, "native_city_information_requested": False,
        "world_path": "/synthetic/city-order-control-" + direction,
        "runtime_mods": [{"id": key, "version": value} for key, value in sorted(runtime.items())],
        "lifecycle": {"fresh_at_level_load": True, "fresh_path_sentinel_created": True, "ordinary_server_started": True,
                      "server_stopped": True, "level_data_saved": True, "saved_region_files": 4},
        "cold_check": {"verified": True, "no_players": True, "limit": control.COLD_LIMIT,
                       "full_targets_before_requests": 0, "full_load_events_before_requests": 0,
                       "required_distance_chunks": 64, "minimum_spawn_distance_chunks": 150},
        "explicit_full_requests": 98, "completed_full_requests": 98, "scanned_chunks": 98,
        "retained_tickets": 0, "peak_retained_tickets": 98, "repeated_full_loads": 0,
        "manifest": manifest, "request_order": deepcopy(order), "scan_order": deepcopy(manifest),
        "full_load_observations": [{"chunk_x": target["chunk_x"], "chunk_z": target["chunk_z"],
                                    "sequence": index, "new_chunk": True} for index, target in enumerate(order, 1)],
        "chunks": chunks,
        "base_height_samples": {"scope": control.HEIGHT_SCOPE, "sha256": control.base_height_fingerprint(samples),
                                "samples": samples, "sampled_coordinates": 98, "base_height_calls": 196, "elapsed_nanos": 1},
        "feature_pipeline": pipeline, "feature_pipeline_sha256_at_finish": pipeline["sha256"],
    }


class CompareCityOrderControlTests(unittest.TestCase):
    def setUp(self):
        self.forward = synthetic_capture("forward")
        self.reverse = synthetic_capture("reverse")

    def test_accepts_recorded_linux_and_windows_paths_on_either_verifier_host(self):
        for prefix in ("/synthetic/", "C:\\synthetic\\", "\\\\server\\share\\synthetic\\"):
            with self.subTest(prefix=prefix):
                forward, reverse = deepcopy(self.forward), deepcopy(self.reverse)
                forward["world_path"] = prefix + "city-order-control-forward"
                reverse["world_path"] = prefix + "city-order-control-reverse"
                result = control.compare(forward, reverse, SOURCE)
                self.assertTrue(result["captures_validated"])
                self.assertFalse(result["city_audit_acceptance"])

    def test_rejects_relative_drive_relative_and_wrong_leaf_recorded_paths(self):
        for path in ("city-order-control-forward", "C:city-order-control-forward",
                     "\\synthetic\\city-order-control-forward", "/synthetic/wrong-world",
                     "/synthetic/city-order-control-forward\0"):
            with self.subTest(path=path):
                forward = deepcopy(self.forward)
                forward["world_path"] = path
                with self.assertRaisesRegex(ValueError, "disposable save path"):
                    control.compare(forward, self.reverse, SOURCE)

    def test_rejects_incomplete_lifecycle_wrong_source_and_active_city_profile(self):
        attacks = [
            (lambda report: report["lifecycle"].update(server_stopped=False), "lifecycle checkpoint"),
            (lambda report: report.update(source_identity="b" * 40), "source, direction"),
            (lambda report: report.update(native_profile="huntersgates_modern_v1"), "city generation disabled"),
        ]
        for attack, message in attacks:
            with self.subTest(message=message):
                report = deepcopy(self.forward)
                attack(report)
                with self.assertRaisesRegex(ValueError, message):
                    control.compare(report, self.reverse, SOURCE)

    def test_rejects_same_request_order_and_missing_target_evidence(self):
        self.reverse["request_order"] = deepcopy(self.forward["request_order"])
        with self.assertRaisesRegex(ValueError, "FULL request order"):
            control.compare(self.forward, self.reverse, SOURCE)
        self.reverse = synthetic_capture("reverse")
        del self.reverse["chunks"]["-1,-165"]
        with self.assertRaisesRegex(ValueError, "exact 98 targets"):
            control.compare(self.forward, self.reverse, SOURCE)

    def test_rejects_tampered_height_and_feature_fingerprints(self):
        self.forward["base_height_samples"]["samples"][0].update(ocean_floor_height=66, surface_height=66)
        with self.assertRaisesRegex(ValueError, "height fingerprint"):
            control.compare(self.forward, self.reverse, SOURCE)
        self.forward = synthetic_capture("forward")
        self.forward["feature_pipeline"]["placed_features_by_step_and_index"][0].append("minecraft:ore_diamond")
        with self.assertRaisesRegex(ValueError, "feature pipeline hash"):
            control.compare(self.forward, self.reverse, SOURCE)

    def test_rejects_incomplete_full_height_counts_and_reused_coordinate_hashes(self):
        self.forward["chunks"]["-1,-165"]["block_counts"]["minecraft:stone"] -= 1
        with self.assertRaisesRegex(ValueError, "full build height"):
            control.compare(self.forward, self.reverse, SOURCE)
        self.forward = synthetic_capture("forward")
        self.forward["chunks"]["0,-165"]["sha256"] = self.forward["chunks"]["-1,-165"]["sha256"]
        with self.assertRaisesRegex(ValueError, "reused one block hash"):
            control.compare(self.forward, self.reverse, SOURCE)

    def test_rejects_same_hash_with_incompatible_full_block_histogram(self):
        self.reverse["chunks"]["-1,-165"]["block_counts"] = {"minecraft:stone": 98_303, "minecraft:dirt": 1}
        with self.assertRaisesRegex(ValueError, "Identical full-height hashes"):
            control.compare(self.forward, self.reverse, SOURCE)


if __name__ == "__main__":
    unittest.main()
