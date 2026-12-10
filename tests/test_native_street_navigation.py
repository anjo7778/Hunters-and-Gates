"""Negative controls for the independent native receipt checker, not gameplay evidence."""
import copy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_street_navigation as proof


class NativeStreetReceiptTests(unittest.TestCase):
    def test_manifest_requires_exact_metadata_profile_and_original_pinned_runtime(self):
        source = "a" * 40
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            for kind in ("classes/java", "resources"):
                for name in ("main", "cityProvider-metadata", "cityRoadTest"):
                    file = root / "addon/build" / kind / name / "fixture.bin"
                    file.parent.mkdir(parents=True, exist_ok=True); file.write_bytes(b"compiled")
            pin = root / "addon/.runtime-libs/original.jar"
            pin.parent.mkdir(parents=True); pin.write_bytes(b"pinned")
            lock = root / "addon/modern-city-dependencies.lock.json"
            lock.write_text(json.dumps({"mods": [{"filename": pin.name, "size": pin.stat().st_size,
                                                   "sha256": hashlib.sha256(pin.read_bytes()).hexdigest()}]}))
            def git(*args):
                return "" if args[0] == "status" else source if args[-1] == "HEAD" else "b" * 40
            with patch.object(proof, "ROOT", root), patch.object(proof, "git", side_effect=git):
                manifest = proof.source_manifest(source)
                self.assertEqual(len(manifest["compiled_sha256"]), 6)
                actual = root / "addon/build/classes/java/cityProvider-metadata/fixture.bin"
                actual.unlink()
                stale = root / "addon/build/classes/java/cityProvider/fixture.bin"
                stale.parent.mkdir(parents=True); stale.write_bytes(b"compiled")
                with self.assertRaisesRegex(ValueError, "cityProvider-metadata"): proof.source_manifest(source)
                actual.write_bytes(b"compiled"); pin.write_bytes(b"different")
                with self.assertRaisesRegex(ValueError, "Changed original native runtime"): proof.source_manifest(source)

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
                      "checks": sorted(proof.REQUIRED[phase]), "loaded_chunks": [[0, 0], [1, 0]],
                      "surface_controls": {
                          "marking": {"block": "minecraft:quartz_block", "position": [8, 69, 8],
                                      "surface16": 1120, "bound_reason": "CLEAR", "unbound_reason": "OBSTRUCTED"},
                          "sidewalk": {"block": "minecraft:stone_slab", "position": [0, 70, 0],
                                       "bound_reason": "NO_PAVEMENT"}},
                      "native_elevation": {
                          "native_base_level": 64, "native_context_level": 64,
                          "site_level": 69, "site_center": [8, 8], "site_reach": 256,
                          "native_shift": 5, "provider_street_level": 69,
                          "position": [8, 69, 8], "block": "roads:asphalt", "layers": 16,
                          "surface16": 1120, "bound_reason": "CLEAR"}}
            stop = {**identity, "binding_file_sha256": "1" * 64, "level_file_sha256": "2" * 64}
            reports.extend((record, stop))
        reports[0]["movement"] = {"ticks": 300, "travelled": 56, "progress": 58, "maximum_step": .4,
                                   "final_speed": 0, "parked_ticks": 20,
                                   "vehicle_uuid": "12345678-1234-1234-1234-123456789019"}
        return manifest, reports, source

    def test_complete_receipt_pair_has_all_original_checks(self):
        manifest, reports, source = self.fixtures()
        # The native hint anchors a bounded search; the actual collision top is
        # measured independently and is not assumed to equal that hint.
        self.assertNotEqual(reports[0]["native_elevation"]["provider_street_level"],
                            reports[0]["native_elevation"]["surface16"] / 16)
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

    def test_native_markings_cannot_admit_sidewalks_or_unbound_materials(self):
        for control, field, value in (("marking", "block", "roads:asphalt"),
                                       ("marking", "unbound_reason", "CLEAR"),
                                       ("marking", "unbound_reason", "UNLOADED"),
                                       ("marking", "surface16", 1121),
                                       ("marking", "position", 12),
                                       ("sidewalk", "bound_reason", "CLEAR"),
                                       ("sidewalk", "position", [0, "70", 0])):
            manifest, reports, source = self.fixtures()
            for index in (0, 2):
                reports[index]["surface_controls"][control][field] = value
            self.assertTrue(proof.validate(manifest, *reports, source), (control, field))

    def test_untranslated_native_base_and_missing_shift_cannot_qualify(self):
        for change in ({"provider_street_level": 64}, {"native_base_level": 69},
                       {"native_context_level": 63}, {"site_level": 70},
                       {"native_shift": True},
                       {"native_shift": 0, "site_level": 64, "provider_street_level": 64}):
            manifest, reports, source = self.fixtures()
            for index in (0, 2):
                reports[index]["native_elevation"].update(change)
            self.assertIn("Provider road hint lacks the actual nonzero native terrain-site translation",
                          proof.validate(manifest, *reports, source), change)

    def test_native_elevation_requires_original_loaded_pavement_and_known_site(self):
        for field, value in (("position", [2048, 69, 2048]), ("position", [8, "69", 8]),
                             ("site_center", [10000, 10000]), ("site_center", None),
                             ("site_reach", -1), ("site_reach", True)):
            manifest, reports, source = self.fixtures()
            for index in (0, 2):
                reports[index]["native_elevation"][field] = value
            self.assertIn("Native elevation lacks its original loaded road column and influencing cached site",
                          proof.validate(manifest, *reports, source), field)

    def test_native_height_cannot_be_inferred_from_hint_or_forged_material(self):
        for field, value in (("surface16", 69 * 16), ("surface16", 1121),
                             ("surface16", True), ("layers", 0), ("layers", 17),
                             ("position", [8, 74, 8]), ("block", "minecraft:stone_slab"),
                             ("bound_reason", "NO_PAVEMENT")):
            manifest, reports, source = self.fixtures()
            for index in (0, 2):
                reports[index]["native_elevation"][field] = value
            self.assertIn("Native elevation lacks an independently measured original physical road surface",
                          proof.validate(manifest, *reports, source), field)

    def test_self_consistent_but_changed_native_elevation_cannot_supply_reopen(self):
        manifest, reports, source = self.fixtures()
        reports[2]["native_elevation"].update({"site_level": 70, "native_shift": 6,
                                               "provider_street_level": 70,
                                               "position": [8, 70, 8], "surface16": 1136})
        self.assertIn("Original native base, site shift, provider hint or physical surface changed across restart",
                      proof.validate(manifest, *reports, source))

    def test_failed_or_malformed_evidence_never_qualifies(self):
        for field, value in (("status", "failed"), ("checks", [{}]), ("binding", []),
                             ("route", []), ("movement", []), ("surface_controls", []),
                             ("native_elevation", []), ("native_elevation", {}),
                             ("error", "native failure")):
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
