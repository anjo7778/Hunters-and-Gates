"""Contract tests only; no generated fixture is native gameplay proof."""
import importlib.util
from pathlib import Path
import sys
import unittest
import json
import tempfile
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_city_provider_preview as verifier

class TerrainPreviewContractTest(unittest.TestCase):
    def evidence(self):
        return {"terrain_mode": "tellus", "checks": [
            {"step": "validated native geographic city origin", "codec": "cityworld:hg_terrain",
             "terrain_delegate": "tellus:earth", "provider_version": "7.3.1+hg.terrain.1/adapter-2",
             "origin": [471170, -150613], "spawn": [471170, 67, -150613]},
            {"step": "observed native geographic ground", "supported_columns": 16,
             "samples": [{"x": i, "y": 67, "z": 1, "block": "minecraft:grass_block", "dry_support": True} for i in range(16)]}]}

    def test_combined_preview_requires_an_extra_actual_landscape(self):
        self.assertEqual(3, len(verifier.required_frame_names({})))
        self.assertEqual(4, len(verifier.required_frame_names(self.evidence())))
        self.assertIn("rural-terrain", verifier.required_frame_names(self.evidence()))

    def test_unknown_mode_cannot_reduce_required_proof(self):
        with self.assertRaisesRegex(ValueError, "Unknown"):
            verifier.required_frame_names({"terrain_mode": "unsupported"})

    def test_matching_actual_codec_spawn_and_ground_are_admitted(self):
        verifier.verify_terrain(self.evidence())

    def test_wrong_origin_or_delegate_are_rejected(self):
        for key, value in (("origin", [0, 0]), ("terrain_delegate", "minecraft:noise"), ("provider_version", "7.3.1")):
            data = self.evidence()
            data["checks"][0][key] = value
            with self.assertRaisesRegex(ValueError, "do not agree"):
                verifier.verify_terrain(data)

    def test_missing_or_duplicate_native_witness_is_rejected(self):
        data = self.evidence()
        data["checks"].append(data["checks"][0])
        with self.assertRaisesRegex(ValueError, "Missing/duplicate"):
            verifier.verify_terrain(data)

    def test_invalid_or_insufficient_actual_ground_is_rejected(self):
        data = self.evidence()
        data["checks"][1]["supported_columns"] = 0
        with self.assertRaisesRegex(ValueError, "supported"):
            verifier.verify_terrain(data)
        data = self.evidence()
        data["checks"][1]["samples"][0]["y"] = 2000
        with self.assertRaisesRegex(ValueError, "column"):
            verifier.verify_terrain(data)

    def test_column_count_cannot_disagree_with_individual_observations(self):
        data = self.evidence()
        data["checks"][1]["samples"][0]["dry_support"] = False
        with self.assertRaisesRegex(ValueError, "disagree"):
            verifier.verify_terrain(data)

    def construction(self):
        data = self.evidence()
        data["civilization_mode"] = "native_construction_2"
        data["checks"][0].update(codec="cityworld:hg_civilization", provider_version="7.3.1+hg.civilization.2/adapter-2")
        data["checks"][1].update(outside_city_and_infrastructure=True,chunk=[0,0],natural_columns=16,native_cover_samples=[10,10,10,10])
        for sample in data["checks"][1]["samples"]:sample["natural_support"]=True
        data["checks"].extend([
            {"step":"observed native skyline camera clearance","all_roof_columns_full":True,"roof_columns":25,
             "policy":"oblique_roof_street_fit_v1","pavement_y":72,"camera_column_roof_y":72,"max_observed_city_roof_y":180,
             "camera_y":132,"camera_eye_y":133.62,"look_y":126,"center_distance":136},
            {"step": "applied actual native creation controls", "preset": "huntersgates:modern_civilization",
             "countries": 4, "physical_cities": True, "city_toggle_editable": False},
            {"step": "native creation handoff reached saved authoritative owners", "countries": 4,
             "size": 4096, "regional_cities": 3, "infrastructure": True,"settlement_layout":"CITIES","capital_radius":512,"regional_radius":320}])
        return data

    def test_construction_requires_creation_frame_and_matching_native_codec(self):
        data = self.construction()
        self.assertEqual(5, len(verifier.required_frame_names(data)))
        self.assertIn("creation-settings", verifier.required_frame_names(data))
        verifier.verify_terrain(data)
        verifier.verify_creation(data)
        data["checks"][0]["codec"] = "cityworld:hg_terrain"
        with self.assertRaisesRegex(ValueError, "do not agree"):
            verifier.verify_terrain(data)

    def test_creation_must_reach_actual_saved_country_owner(self):
        data = self.construction()
        data["checks"][-1]["countries"] = 8
        with self.assertRaisesRegex(ValueError, "disagree"):
            verifier.verify_creation(data)
        data = self.construction()
        data["checks"].pop()
        with self.assertRaisesRegex(ValueError, "Missing/duplicate"):
            verifier.verify_creation(data)

    def test_construction_countryside_cannot_be_reserved_or_use_another_chunk(self):
        for key,value in [('outside_city_and_infrastructure',False),('chunk',[1,1])]:
            data=self.construction();data['checks'][1][key]=value
            with self.assertRaisesRegex(ValueError,'countryside'):verifier.verify_terrain(data)
    def test_construction_roof_survey_cannot_use_unloaded_columns_or_crop_towers(self):
        for key,value in [('all_roof_columns_full',False),('roof_columns',0),('camera_column_roof_y',-64),('camera_y',190),('policy','unknown'),('camera_y',80),('look_y',250)]:
            data=self.construction();roof=next(x for x in data['checks'] if x['step']=='observed native skyline camera clearance');roof[key]=value
            with self.assertRaisesRegex(ValueError,'skyline'):verifier.verify_creation(data)
        data=self.construction();data['checks']=[x for x in data['checks'] if x['step']!='observed native skyline camera clearance']
        with self.assertRaisesRegex(ValueError,'roof'):verifier.verify_creation(data)

    def test_urban_bare_cover_does_not_supply_natural_countryside(self):
        data=self.construction();data['checks'][1]['natural_columns']=0
        with self.assertRaisesRegex(ValueError,'soil'):verifier.verify_terrain(data)
        data=self.construction();data['checks'][1]['samples'][0]['natural_support']=False
        with self.assertRaisesRegex(ValueError,'soil'):verifier.verify_terrain(data)

    def test_native_land_cover_must_be_original_natural_metadata(self):
        for cover in [[50,50,50,50],[0,0,0,0],[10,50,50,10],[True,10,10,10],[]]:
            data=self.construction();data['checks'][1]['native_cover_samples']=cover
            with self.assertRaisesRegex(ValueError,'land-cover'):verifier.verify_terrain(data)

    def test_preview_profile_cannot_silently_fall_back(self):
        for mode, terrain in (("unknown", "tellus"), ("native_construction_2", "vanilla")):
            with self.assertRaises(ValueError):
                verifier.required_frame_names({"civilization_mode": mode, "terrain_mode": terrain})

    def test_construction_frame_requires_full_loaded_native_view_and_completed_renderer(self):
        complete = dict(name="downtown", readiness_sample="after_level_before_framebuffer_readback", native_render_complete=True, rendered_sections=100,
                        native_view_distance=10, required_view_chunk_count=441, loaded_view_chunk_count=441)
        verifier.verify_native_city_frame(complete)
        for key, value in (("loaded_view_chunk_count", 288), ("native_render_complete", False),
                           ("required_view_chunk_count", 49), ("native_view_distance", 3),
                           ("rendered_sections", 0), ("loaded_view_chunk_count", True), ("readiness_sample", "after_readback")):
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, "full visible"):
                verifier.verify_native_city_frame(dict(complete, **{key: value}))
        old_view = dict(complete)
        old_view.pop("native_view_distance")
        with self.assertRaisesRegex(ValueError, "full visible"):
            verifier.verify_native_city_frame(old_view)
        verifier.verify_native_city_frame(dict(name="creation-settings"))

    def test_combined_terrain_rejects_partial_downtown_even_with_every_old_chunk(self):
        archived = dict(name="downtown", native_view_distance=8, rendered_sections=144,
                        loaded_view_chunk_count=57, required_view_chunk_count=57,
                        readiness_sample="after_level_before_framebuffer_readback",
                        native_render_complete=False)
        with self.assertRaises(ValueError):
            verifier.verify_combined_terrain_frame(archived)
        with self.assertRaises(ValueError):
            verifier.verify_combined_terrain_frame(dict(archived, native_render_complete=True))
        ready = dict(archived, native_render_complete=True, loaded_view_chunk_count=205,
                     required_view_chunk_count=205)
        verifier.verify_combined_terrain_frame(ready)
        for change in (dict(native_render_complete=False), dict(loaded_view_chunk_count=204),
                       dict(readiness_sample="after_readback"), dict(rendered_sections=0)):
            with self.subTest(change=change), self.assertRaises(ValueError):
                verifier.verify_combined_terrain_frame(dict(ready, **change))
        with self.assertRaises(ValueError):
            verifier.verify_native_city_frame(ready)

    def test_component_reopen_can_never_count_as_fresh_full_acceptance(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root/"result.json").write_text(json.dumps({"diagnostic_reopen": True, "status": "PREVIEW_COMPLETE"}))
            with self.assertRaisesRegex(ValueError, "diagnostic"):
                verifier.verify(root)

if __name__ == "__main__":
    unittest.main()
