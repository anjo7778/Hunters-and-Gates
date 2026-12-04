"""Negative controls for the independent native receipt checker, not gameplay evidence."""
import copy
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_street_navigation as proof


class NativeStreetReceiptTests(unittest.TestCase):
    def fixtures(self):
        source = "a" * 40
        run_id = "12345678-1234-1234-1234-123456789012"
        manifest = {"schema": 1, "source_commit": source, "source_tree": "b" * 40,
                    "run_id": run_id, "compiled_sha256": {"class": "c" * 64},
                    "provider_sha256": {"runtime": "d" * 64},
                    "runtime_profile": "full-pack-cityworld-roads-automobility"}
        binding = {"provider": "huntersgates:cityworld", "dimension": "minecraft:overworld",
                   "seed": 9, "configuration": "e" * 64, "version": "fixture"}
        route = {"distance": 64, "fingerprint": "native-" + "f" * 64, "provider": "d" * 64,
                 "references": ["a", "b", "c", "d", "e"],
                 "samples": [{"x": i, "y": 70, "z": 0, "distance": i, "lane": 0} for i in range(15)]}
        reports = []
        for index, phase in enumerate(("fresh", "reopen")):
            identity = {"schema": 1, "status": "passed", "phase": phase, "source": source,
                        "run_id": run_id, "process_id": index + 1,
                        "session": f"12345678-1234-1234-1234-12345678901{index}"}
            record = {**identity, "binding": copy.deepcopy(binding), "route": copy.deepcopy(route),
                      "checks": sorted(proof.REQUIRED[phase]), "loaded_chunks": [[0, 0], [1, 0]]}
            stop = {**identity, "binding_file_sha256": "1" * 64, "level_file_sha256": "2" * 64}
            reports.extend((record, stop))
        reports[0]["movement"] = {"ticks": 300, "travelled": 56, "progress": 58, "maximum_step": .4,
                                   "final_speed": 0, "parked_ticks": 20,
                                   "vehicle_uuid": "12345678-1234-1234-1234-123456789019"}
        return manifest, reports, source

    def test_complete_receipt_pair_has_all_original_checks(self):
        manifest, reports, source = self.fixtures()
        self.assertEqual([], proof.validate(manifest, *reports, source))

    def test_any_missing_physical_check_blocks_acceptance(self):
        for index in (0, 2):
            for check in proof.REQUIRED["fresh" if index == 0 else "reopen"]:
                manifest, reports, source = self.fixtures()
                reports[index]["checks"].remove(check)
                self.assertTrue(proof.validate(manifest, *reports, source), check)

    def test_another_tree_process_or_world_cannot_supply_a_reopen(self):
        for index, field, value in ((2, "source", "9" * 40), (2, "run_id", "other"),
                                    (2, "process_id", 1), (3, "session", "other"),
                                    (1, "binding_file_sha256", "8" * 64)):
            manifest, reports, source = self.fixtures()
            reports[index][field] = value
            self.assertTrue(proof.validate(manifest, *reports, source), (index, field))

    def test_snapshot_from_an_extra_dimension_is_not_overworld_admission(self):
        manifest, reports, source = self.fixtures()
        for index in (0, 2):
            reports[index]["binding"]["dimension"] = "huntersgates:city_provider_native_test"
        self.assertTrue(proof.validate(manifest, *reports, source))

    def test_changed_route_reference_or_height_does_not_restore(self):
        manifest, reports, source = self.fixtures()
        reports[2]["route"]["references"][0] = "another route"
        self.assertTrue(proof.validate(manifest, *reports, source))
        manifest, reports, source = self.fixtures()
        reports[2]["route"]["samples"][4]["y"] += 1 / 16
        self.assertTrue(proof.validate(manifest, *reports, source))

    def test_shortened_motion_teleport_or_unbraked_vehicle_is_rejected(self):
        for field, value in (("travelled", 20), ("progress", 20), ("maximum_step", 2),
                             ("final_speed", .02), ("parked_ticks", 19), ("ticks", 1750),
                             ("travelled", float("nan"))):
            manifest, reports, source = self.fixtures()
            reports[0]["movement"][field] = value
            self.assertTrue(proof.validate(manifest, *reports, source), field)

    def test_failed_or_malformed_evidence_never_qualifies(self):
        for field, value in (("status", "failed"), ("checks", [{}]), ("binding", []),
                             ("route", []), ("movement", []), ("error", "native failure")):
            manifest, reports, source = self.fixtures()
            reports[0][field] = value
            self.assertTrue(proof.validate(manifest, *reports, source), field)

    def test_fresh_preparation_cannot_replace_an_existing_world(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            directory = root / "addon/build/city-road-native-existing"
            world = directory / "world"
            world.mkdir(parents=True)
            original = world / "level.dat"
            original.write_bytes(b"original native world")
            with patch.object(proof, "ROOT", root), patch.object(proof, "source_manifest", return_value={}):
                with self.assertRaisesRegex(ValueError, "Preserve the previous"):
                    proof.prepare(directory, "a" * 40, "fresh")
            self.assertEqual(b"original native world", original.read_bytes())
            self.assertFalse((directory / "city-road-native.marker").exists())


if __name__ == "__main__":
    unittest.main()
