"""Unit inputs for rendered-facade receipt validation; never fresh-world evidence."""
from copy import deepcopy
from pathlib import Path
import math
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_era_smoke as era


class EraFacilityViewEvidenceTests(unittest.TestCase):
    def receipt(self):
        facility = {"kind": "HOSPITAL", "view_geometry": {
            "footprint": [-704, -368, -673, -321], "ground_y": 71, "facing": "WEST", "floors": 3}}
        eye = [-746.7, 93.62, -343.5]
        target = [-701.5, 80.5, -343.5]
        direction = [a - b for a, b in zip(target, eye)]
        distance = math.sqrt(sum(v * v for v in direction))
        view = {"source": "actual_client_facade_after_solid_blocks", "facility": "f/0/1/hospital/0",
                "camera_position": eye, "expected_eye": list(eye), "observer_feet": [-746.7, 92.0, -343.5],
                "target": target, "camera_look": [v / distance for v in direction],
                "camera_yaw": -90.0, "camera_pitch": math.degrees(math.atan2(13.12, 45.2)),
                "player_camera": True, "first_person": True, "native_director_idle": True,
                "camera_clear": True, "facade_in_frustum": True, "solid_render_frame": 100, "solid_world_frame": 70,
                "previous_completed_solid_frame": 99,
                "client_chunks": [[x, z] for x in (-47, -46, -45, -44, -43) for z in (-23, -22, -21)],
                "facade_samples": [{"position": [-702, y, z], "block": "minecraft:white_concrete",
                                    "client_matches": True, "unobstructed": True, "in_frustum": True}
                                   for z in (-356, -332) for y in (75, 85)],
                "target_sections": [{"origin": [-704, y, z], "compiled": True, "solid": True,
                                     "visible": True, "dirty": False, "current_task_complete": True,
                                     "completion_id": index + 1}
                                    for index, (y, z) in enumerate((y, z) for y in (64, 80) for z in (-368, -352, -336))]}
        shot = {"facility": view["facility"], "frame": 100, "world_frame": 70, "world_view": view}
        self.surface_hits(shot, facility)
        return shot, facility

    def surface_hits(self, shot, facility):
        """Construct metadata-unit inputs; this does not stand in for native ray evidence."""
        view = shot["world_view"]
        facing = facility["view_geometry"]["facing"]
        dx, dz = {"NORTH": (0, -1), "SOUTH": (0, 1), "WEST": (-1, 0), "EAST": (1, 0)}[facing]
        axis, normal = (0, dx) if dx else (2, dz)
        eye = view["camera_position"]
        for row in view["facade_samples"]:
            pos = row["position"]
            endpoint = [pos[0] + .5 + dx * .499, pos[1] + .5, pos[2] + .5 + dz * .499]
            plane = pos[axis] + (1 if normal > 0 else 0)
            fraction = (plane - eye[axis]) / (endpoint[axis] - eye[axis])
            row.update(ray_target=endpoint, hit_face=facing,
                       hit_point=[a + fraction * (b - a) for a, b in zip(eye, endpoint)])

    def pose(self, shot, facility, feet):
        view = shot["world_view"]
        eye = [feet[0], feet[1] + 1.62, feet[2]]
        direction = [a - b for a, b in zip(view["target"], eye)]
        length = math.sqrt(sum(v * v for v in direction))
        view.update(observer_feet=list(feet), camera_position=eye, expected_eye=list(eye),
                    camera_look=[v / length for v in direction],
                    camera_yaw=math.degrees(math.atan2(-direction[0], direction[2])),
                    camera_pitch=-math.degrees(math.atan2(direction[1], math.hypot(direction[0], direction[2]))))
        min_x, min_z, max_x, max_z = facility["view_geometry"]["footprint"]
        view["client_chunks"] = [[x, z]
            for x in range(math.floor(min(feet[0] - .4, min_x)) // 16,
                           (math.ceil(max(feet[0] + .4, max_x + 1)) - 1) // 16 + 1)
            for z in range(math.floor(min(feet[2] - .4, min_z)) // 16,
                           (math.ceil(max(feet[2] + .4, max_z + 1)) - 1) // 16 + 1)]
        self.surface_hits(shot, facility)

    def test_current_visible_facade_receipt_passes(self):
        era.verify_facility_view(*self.receipt(), "unit hospital")

    def test_north_facing_actual_supermarket_geometry_passes(self):
        shot, facility = self.receipt()
        facility = {"kind": "SUPERMARKET", "view_geometry": {
            "footprint": [-864, -272, -833, -241], "ground_y": 71, "facing": "NORTH", "floors": 1}}
        view = shot["world_view"]
        shot["facility"] = view["facility"] = "f/0/1/supermarket/0"
        view.update(camera_position=[-847.5, 83.62, -300.3], expected_eye=[-847.5, 83.62, -300.3],
                    observer_feet=[-847.5, 82.0, -300.3], target=[-847.5, 75.5, -269.5], camera_yaw=0.0,
                    camera_pitch=math.degrees(math.atan2(8.12, 30.8)))
        length = math.hypot(30.8, 8.12)
        view["camera_look"] = [0, -8.12 / length, 30.8 / length]
        view["client_chunks"] = [[x, z] for x in (-54, -53) for z in (-19, -18, -17, -16)]
        view["facade_samples"] = [{"position": [x, y, -270], "block": "minecraft:white_concrete",
                                   "client_matches": True, "unobstructed": True, "in_frustum": True}
                                  for x in (-856, -840) for y in (72, 75)]
        view["target_sections"] = [{"origin": [x, 64, -272], "compiled": True, "solid": True,
                                    "visible": True, "dirty": False, "current_task_complete": True,
                                    "completion_id": index + 7} for index, x in enumerate((-864, -848))]
        self.surface_hits(shot, facility)
        era.verify_facility_view(shot, facility, "unit supermarket")
        for lateral in (-8, 0, 8):
            for offset in (28.8, 20.8):
                sample = deepcopy(shot)
                self.pose(sample, facility, (-847.5 + lateral, 73, -271.5 - offset))
                era.verify_facility_view(sample, facility, "unit market finite mid-facade pose")

    def test_exact_twelve_poses_keep_the_original_loaded_corridor(self):
        poses = [(-703.5 - offset, 71 + 15 + rise, -343.5)
                 for rise in (6, 14, 22) for offset in (43.2, 35.2)]
        poses += [(-703.5 - offset, 78, -343.5 + lateral)
                  for lateral in (-12, 0, 12) for offset in (43.2, 35.2)]
        self.assertEqual(len(set(poses)), 12)
        baseline, _ = self.receipt()
        original_chunks = {tuple(p) for p in baseline["world_view"]["client_chunks"]}
        for feet in poses:
            with self.subTest(feet=feet):
                shot, facility = self.receipt()
                self.pose(shot, facility, feet)
                era.verify_facility_view(shot, facility, "unit finite facade pose")
                self.assertLessEqual({tuple(p) for p in shot["world_view"]["client_chunks"]}, original_chunks)

    def test_arbitrary_mid_facade_pose_is_rejected(self):
        for feet in ((-746.7, 79, -343.5), (-746.7, 78, -330.5), (-747.7, 78, -343.5)):
            with self.subTest(feet=feet):
                shot, facility = self.receipt()
                self.pose(shot, facility, feet)
                with self.assertRaises(ValueError):
                    era.verify_facility_view(shot, facility, "unit unlisted pose")

    def test_missing_center_wrong_face_or_obstructed_native_hit_is_rejected(self):
        for key in ("ray_target", "hit_point", "hit_face"):
            shot, facility = self.receipt()
            del shot["world_view"]["facade_samples"][0][key]
            with self.subTest(missing=key), self.assertRaises(ValueError):
                era.verify_facility_view(shot, facility, "unit missing native face hit")
        for key, value in (("ray_target", [-701.5, 75.5, -355.5]),
                           ("hit_face", "EAST"), ("hit_point", [-702, 76.5, -355.5])):
            shot, facility = self.receipt()
            shot["world_view"]["facade_samples"][0][key] = value
            with self.subTest(field=key), self.assertRaises(ValueError):
                era.verify_facility_view(shot, facility, "unit wrong native face hit")

    def test_short_facade_center_ray_counterexample_does_not_diagnose_hospital(self):
        # Saved32x32 NORTH supermarket geometry, highest/nearer configured view.
        # These analytic intersections are not a claim about Veteran's unknown foreground hit.
        eye = (-847.5, 99.62, -292.3)
        centre = (-855.5, 72.5, -269.5)
        exposed = (-855.5, 72.5, -269.999)
        def entry(target):
            t = (-270 - eye[2]) / (target[2] - eye[2])
            return tuple(a + t * (b - a) for a, b in zip(eye, target))
        self.assertAlmostEqual(entry(centre)[2], -270)
        self.assertAlmostEqual(entry(exposed)[2], -270)
        self.assertEqual(tuple(math.floor(v) for v in entry(centre)[:2]), (-856, 73))
        self.assertEqual(tuple(math.floor(v) for v in entry(exposed)[:2]), (-856, 72))
        hospital_eye = (-738.7, 109.62, -343.5)
        hospital_target = (-701.5, 75.5, -355.5)
        t = (-702 - hospital_eye[0]) / (hospital_target[0] - hospital_eye[0])
        actual = tuple(a + t * (b - a) for a, b in zip(hospital_eye, hospital_target))
        self.assertAlmostEqual(actual[0], -702)
        self.assertEqual(tuple(math.floor(v) for v in actual[1:]), (75, -356))

    def test_historical_fog_capture_without_target_render_receipt_fails(self):
        shot, facility = self.receipt()
        del shot["world_view"]
        with self.assertRaises(ValueError):
            era.verify_facility_view(shot, facility, "unit fog capture")

    def test_wrong_camera_owner_or_unready_view_fails(self):
        for key in ("player_camera", "first_person", "native_director_idle", "camera_clear", "facade_in_frustum"):
            for invalid in (False, 1, None):
                with self.subTest(key=key, invalid=invalid):
                    shot, facility = self.receipt(); shot["world_view"][key] = invalid
                    with self.assertRaises(ValueError):
                        era.verify_facility_view(shot, facility, "unit camera")

    def test_loaded_but_uncompiled_empty_dirty_or_invisible_target_fails(self):
        for key, invalid in (("compiled", False), ("solid", False), ("visible", False), ("dirty", True), ("current_task_complete", False)):
            with self.subTest(key=key):
                shot, facility = self.receipt(); shot["world_view"]["target_sections"][0][key] = invalid
                with self.assertRaises(ValueError):
                    era.verify_facility_view(shot, facility, "unit mesh")

    def test_missing_or_reused_native_completion_receipts_fail(self):
        for invalid in (None, 0, False, 2):
            with self.subTest(completion_id=invalid):
                shot, facility = self.receipt()
                shot["world_view"]["target_sections"][0]["completion_id"] = invalid
                with self.assertRaises(ValueError):
                    era.verify_facility_view(shot, facility, "unit current-task completion")

    def test_stale_or_unrelated_render_frame_fails(self):
        for key in ("solid_render_frame", "solid_world_frame"):
            with self.subTest(key=key):
                shot, facility = self.receipt(); shot["world_view"][key] -= 1
                with self.assertRaises(ValueError):
                    era.verify_facility_view(shot, facility, "unit frame")

    def test_missing_boolean_or_nonconsecutive_completed_solid_pass_fails(self):
        for invalid in (None, True, False, 0, 98, 100):
            with self.subTest(previous=invalid):
                shot, facility = self.receipt()
                shot["world_view"]["previous_completed_solid_frame"] = invalid
                with self.assertRaises(ValueError):
                    era.verify_facility_view(shot, facility, "unit previous mesh pass")
        shot, facility = self.receipt()
        del shot["world_view"]["previous_completed_solid_frame"]
        with self.assertRaises(ValueError):
            era.verify_facility_view(shot, facility, "unit missing previous mesh pass")

    def test_wrong_eye_direction_target_and_nonfinite_angles_fail(self):
        mutations = (("camera_position", [0, 100, 0]), ("camera_look", [0, 0, 1]),
                     ("target", [-701.5, 80.5, -342.5]), ("camera_yaw", 0),
                     ("camera_pitch", float("nan")), ("expected_eye", [0, 0, 0]),
                     ("observer_feet", [-746.7, 200, -343.5]))
        for key, value in mutations:
            with self.subTest(key=key):
                shot, facility = self.receipt(); shot["world_view"][key] = value
                with self.assertRaises(ValueError):
                    era.verify_facility_view(shot, facility, "unit pose")

    def test_missing_duplicate_wrong_sections_or_chunks_fail(self):
        for key in ("target_sections", "client_chunks"):
            for mutation in ("missing", "duplicate", "wrong"):
                with self.subTest(key=key, mutation=mutation):
                    shot, facility = self.receipt(); rows = shot["world_view"][key]
                    if mutation == "missing": rows.pop()
                    elif mutation == "duplicate": rows.append(deepcopy(rows[0]))
                    elif key == "client_chunks": rows[0][0] -= 1
                    else: rows[0]["origin"][0] -= 16
                    with self.assertRaises(ValueError):
                        era.verify_facility_view(shot, facility, "unit coverage")

    def test_obscured_offscreen_missing_or_wrong_facade_witness_fails(self):
        for key, invalid in (("client_matches", False), ("unobstructed", False), ("in_frustum", False),
                             ("block", "minecraft:air"), ("position", [-701, 75, -356])):
            with self.subTest(key=key):
                shot, facility = self.receipt(); shot["world_view"]["facade_samples"][0][key] = invalid
                with self.assertRaises(ValueError):
                    era.verify_facility_view(shot, facility, "unit witness")

    def test_actual_building_and_view_identity_must_match(self):
        shot, facility = self.receipt(); shot["world_view"]["facility"] = "f/0/1/supermarket/0"
        with self.assertRaises(ValueError):
            era.verify_facility_view(shot, facility, "unit identity")
        shot, facility = self.receipt(); facility["view_geometry"]["facing"] = "NORTH"
        with self.assertRaises(ValueError):
            era.verify_facility_view(shot, facility, "unit entrance")

    def test_real_target_draw_checkpoints_remain_mandatory(self):
        for name in ("hospital", "supermarket", "rejoined hospital"):
            self.assertIn(name + " actual target facade sections drawn", era.CHECKS)


if __name__ == "__main__":
    unittest.main()
