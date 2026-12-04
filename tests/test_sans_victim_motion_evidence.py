"""Synthetic parser adversaries only; no test here claims Minecraft rendered."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from sans_victim_motion_evidence import CAPTURES, PHASES, verify_sans_victim_motion
from sans_victim_motion_fixtures import synthetic_victim_motion_receipt


class SansVictimMotionEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.good = synthetic_victim_motion_receipt()

    @staticmethod
    def case(data, name="clear"):
        return data["sans_judgment_victim_motion"]["cases"][name]

    @staticmethod
    def shot(data, phase="lift", name="clear"):
        return data["screenshots"][f"probe_sans_final_judgment_mobile_{name}_{phase}"]

    def reject(self, change):
        data = deepcopy(self.good)
        change(data)
        with self.assertRaisesRegex(ValueError, "Sans Judgment victim motion"):
            verify_sans_victim_motion(data)

    def test_complete_disclosed_parser_contract(self):
        self.assertEqual(set(verify_sans_victim_motion(self.good)), set(PHASES))
        self.assertIn("not runtime evidence", self.good["synthetic_fixture"])

    def test_partial_or_missing_cases_cannot_pass(self):
        self.reject(lambda d: d.pop("sans_judgment_victim_motion"))
        self.reject(lambda d: d["sans_judgment_victim_motion"].update(completed=False))
        self.reject(lambda d: d["sans_judgment_victim_motion"].update(failure="native tick failed"))
        self.reject(lambda d: d["sans_judgment_victim_motion"].update(schema=True))
        for name in PHASES:
            self.reject(lambda d: d["sans_judgment_victim_motion"]["cases"].pop(name))
        for name in CAPTURES:
            self.reject(lambda d: d["screenshots"].pop(name))

    def test_fresh_actual_identities_and_entity_ids_are_required(self):
        for field in ("owner_uuid", "target_uuid", "source_uuid", "observer_uuid"):
            for invalid in (None, "not-a-uuid", str(UUID(int=0)), 42):
                with self.subTest(field=field, invalid=invalid):
                    self.reject(lambda d: self.case(d).update({field: invalid}))
        self.reject(lambda d: self.case(d).update(owner_uuid=self.case(d)["observer_uuid"]))
        self.reject(lambda d: self.case(d, "ceiling").update(target_uuid=self.case(d)["target_uuid"]))
        self.reject(lambda d: self.case(d, "ceiling").update(target_uuid=self.case(d)["source_uuid"]))
        self.reject(lambda d: self.case(d, "ceiling").update(source_uuid=self.case(d)["source_uuid"]))
        self.reject(lambda d: self.case(d, "ceiling").update(observer_uuid=str(UUID(int=99))))
        self.reject(lambda d: self.case(d).update(source_entity_id=self.case(d)["target_entity_id"]))
        self.reject(lambda d: self.case(d, "ceiling").update(target_entity_id=self.case(d)["target_entity_id"]))

    def test_independent_paid_cases_cannot_reuse_an_owner_even_with_matching_frame_provenance(self):
        def reuse_owner(data):
            owner = self.case(data)["owner_uuid"]
            self.case(data, "ceiling")["owner_uuid"] = owner
            for phase in PHASES["ceiling"]:
                self.shot(data, phase, "ceiling")["family_phase"]["owner_uuid"] = owner
        self.reject(reuse_owner)

    def test_gravity_enabled_native_fixture_and_qualification_are_not_optional(self):
        for field, value in (("no_gravity", True), ("no_ai", True), ("knockback_resistance", 1),
                             ("knockback_resistance", False), ("entity_type", "huntersgates:proxy"),
                             ("voluntary_motion", "fixture_teleport_every_tick")):
            self.reject(lambda d: self.case(d)["body_fixture"].update({field: value}))
        for field, value in (("native_authority", False), ("real_fragment_consumed", False),
                             ("setup", "natural_progression_playthrough")):
            self.reject(lambda d: self.case(d)["qualification_fixture"].update({field: value}))

    def test_real_payment_and_unmodified_cooldown(self):
        for field, value in (("commits", 0), ("commits", 2), ("paid", 0), ("paid", 301),
                             ("maximum_mana", 0), ("mana_after_opening", 1000), ("mana_after_cleanup", 1000),
                             ("mana_after_cleanup", 699), ("cooldown_opening", 0), ("cooldown_retained", False)):
            with self.subTest(field=field):
                self.reject(lambda d: self.case(d)["payment"].update({field: value}))

    def test_native_claim_capacity_and_other_owners_are_preserved(self):
        for field, value in (("limit_after_claim", 2), ("limit_after_cleanup", 0), ("count_after_claim", 0),
                             ("count_after_cleanup", 1), ("other_claims_preserved", False),
                             ("observer_claims_preserved", False)):
            self.reject(lambda d: self.case(d)["native_claim"].update({field: value}))
        self.reject(lambda d: self.case(d)["native_claim"].update(count_before=1, count_after_claim=2, count_after_cleanup=1))

    def test_unchanged_native_unlimited_capacity_remains_valid(self):
        data = deepcopy(self.good)
        for case in data["sans_judgment_victim_motion"]["cases"].values():
            case["native_claim"].update(limit_before=0, limit_after_claim=0, limit_after_cleanup=0,
                                        count_before=2, count_after_claim=3, count_after_cleanup=2)
        self.assertEqual(set(verify_sans_victim_motion(data)), set(PHASES))

    def test_source_samples_cover_every_real_tick_and_are_bounded(self):
        self.reject(lambda d: self.case(d)["samples"].pop(15))
        self.reject(lambda d: self.case(d)["samples"].append(deepcopy(self.case(d)["samples"][-1])))
        self.reject(lambda d: self.case(d)["samples"][15].update(age=14))
        self.reject(lambda d: self.case(d)["samples"][15].update(tick=self.case(d)["samples"][14]["tick"]))
        self.reject(lambda d: self.case(d)["samples"].reverse())
        self.reject(lambda d: self.case(d)["samples"][10].update(body_clear=False))
        self.reject(lambda d: self.case(d)["samples"][10].update(no_gravity=True))
        self.reject(lambda d: self.case(d)["samples"][10].update(motion_state="FAKE_ANIMATION"))

    def test_actual_five_tick_lift_cannot_be_replaced_by_a_snap_or_unowned_motion(self):
        for field, value in (("controlled", False), ("no_ai", False), ("motion_ticks", 1),
                             ("motion_state", "NONE"), ("health", 999)):
            self.reject(lambda d: self.case(d)["samples"][9].update({field: value}))
        self.reject(lambda d: self.case(d)["samples"][8]["position"].__setitem__(1, 83.4))
        self.reject(lambda d: self.case(d)["samples"][12]["position"].__setitem__(1, 81))
        self.reject(lambda d: self.case(d)["samples"][7].update(controlled=True))
        self.reject(lambda d: self.case(d)["samples"][7]["position"].__setitem__(0, 1.5))

    def test_first_left_throw_retains_native_diminishing_and_frozen_plane(self):
        for age in (45, 46, 47):
            self.reject(lambda d: self.case(d)["samples"][age].update(motion_ticks=5))
            self.reject(lambda d: self.case(d)["samples"][age].update(controlled=False))
            self.reject(lambda d: self.case(d)["samples"][age]["position"].__setitem__(2, 11))
        self.reject(lambda d: self.case(d)["samples"][47]["position"].__setitem__(0, -7.5))
        self.reject(lambda d: self.case(d)["samples"][44]["position"].__setitem__(0, -1))

    def test_ceiling_must_bound_the_whole_body_without_inventing_a_hit(self):
        self.reject(lambda d: self.case(d, "ceiling").update(ceiling_bottom=0))
        self.reject(lambda d: self.case(d, "ceiling").update(ceiling_bottom=84.2))
        self.reject(lambda d: self.case(d, "ceiling")["samples"][12]["position"].__setitem__(1, 83.4))
        self.reject(lambda d: self.case(d, "ceiling")["samples"][21]["position"].__setitem__(0, 63))
        self.reject(lambda d: self.case(d, "ceiling").update(impact=deepcopy(self.case(d)["impact"])))
        self.reject(lambda d: self.case(d, "ceiling").update(impact=None))

    def test_fall_must_be_a_real_unmodified_native_event_and_actual_landing(self):
        for field, value in (("raw_distance", 0), ("raw_distance", 8), ("adjusted_distance", 1),
                             ("multiplier_after", 0), ("canceled_before", True), ("canceled_after", True),
                             ("credit_retired", False), ("health_after", 999), ("landing_age", 8),
                             ("landing_age", 37), ("event_tick", 0), ("landing_tick", 0)):
            with self.subTest(field=field):
                self.reject(lambda d: self.case(d)["fall"].update({field: value}))
        self.reject(lambda d: self.case(d)["fall"]["landing_position"].__setitem__(1, 83.4))
        self.reject(lambda d: self.case(d)["samples"][23].update(controlled=True))
        self.reject(lambda d: self.case(d)["samples"][23].update(no_ai=True))

    def test_impact_requires_actual_geometry_attributed_damage_and_health_change(self):
        for field, value in (("age", 48), ("damage", 0), ("damage", 6.66), ("bone_touches", False),
                             ("owner_uuid", str(UUID(int=99))), ("source_uuid", str(UUID(int=99))),
                             ("target_uuid", str(UUID(int=99))), ("health_after", 1000)):
            self.reject(lambda d: self.case(d)["impact"].update({field: value}))
        self.reject(lambda d: self.case(d)["samples"][49].update(health=1000))
        self.reject(lambda d: self.shot(d, "impact")["family_phase"]["body"].update(hurt_time=0))

    def test_every_owned_state_must_be_restored_and_observed_after_retirement(self):
        for name in PHASES:
            cleanup = self.case(self.good, name)["cleanup"]
            for flag in cleanup.keys() - {"retirement", "retired_age", "observed_ticks"}:
                with self.subTest(case=name, flag=flag):
                    self.reject(lambda d: self.case(d, name)["cleanup"].update({flag: False}))
            self.reject(lambda d: self.case(d, name)["cleanup"].update(observed_ticks=7))
        self.reject(lambda d: self.case(d)["cleanup"].update(retirement="after_ceiling_landing"))
        self.reject(lambda d: self.case(d)["cleanup"].update(retired_age=240))
        self.reject(lambda d: self.case(d, "ceiling")["cleanup"].update(retired_age=37))

    def test_frames_require_correct_names_dimensions_hashes_and_order(self):
        for field, value in (("filename", "../victim.png"), ("width", 0), ("height", 1),
                             ("sampled_colors", 1), ("sha256", "not-a-digest"), ("source_ability", "other")):
            self.reject(lambda d: self.shot(d).update({field: value}))
        self.reject(lambda d: self.shot(d).update(sha256=self.shot(d, "grounded")["sha256"]))
        self.reject(lambda d: self.shot(d).update(world_frame=self.shot(d, "grounded")["world_frame"]))
        self.reject(lambda d: self.shot(d, "landed").update(world_frame=1))

    def test_saved_phase_binds_the_actual_source_and_native_snapshot(self):
        for field, value in (("fixture", "proxy_scene"), ("case", "ceiling"), ("phase", "grounded"),
                             ("source_uuid", str(UUID(int=99))), ("target_uuid", str(UUID(int=99))),
                             ("owner_uuid", str(UUID(int=99))), ("source_present", False)):
            self.reject(lambda d: self.shot(d)["family_phase"].update({field: value}))
        self.reject(lambda d: self.shot(d)["family_phase"]["server_sample"].update(tick=0))
        self.reject(lambda d: self.shot(d, "cleanup")["family_phase"].update(source_present=True))

    def test_native_mesh_draw_rejects_proxies_stale_frames_and_unchanged_entities(self):
        for field, value in (("renderer", "proxy_animation"), ("entity_id", 999),
                             ("target_uuid", str(UUID(int=99))), ("frame", 1), ("partial", 2),
                             ("draw_count", 1), ("distinct_positions", 1)):
            self.reject(lambda d: self.shot(d)["family_phase"]["body"].update({field: value}))
        self.reject(lambda d: self.shot(d)["family_phase"]["body"].update(world_position=self.case(d)["start"].copy()))
        self.reject(lambda d: self.shot(d)["family_phase"]["body"].update(entity_position=self.case(d)["start"].copy()))
        self.reject(lambda d: self.shot(d, "left")["family_phase"]["body"].update(entity_position=self.case(d)["start"].copy()))
        self.reject(lambda d: self.shot(d, "landed")["family_phase"]["body"].update(world_position=[.5, 83.4, 10.5]))

    def test_camera_motion_or_projection_change_cannot_substitute_for_victim_motion(self):
        for field, value in (("fixed", False), ("target_visible", False), ("frame", 1), ("look", [0, 0, 0])):
            self.reject(lambda d: self.shot(d)["family_phase"]["camera"].update({field: value}))
        self.reject(lambda d: self.shot(d)["family_phase"]["camera"]["position"].__setitem__(1, 84))
        self.reject(lambda d: self.shot(d)["family_phase"]["camera"].update(look=[1, 0, 0]))
        self.reject(lambda d: self.shot(d)["family_phase"]["camera"]["projection"].__setitem__(0, 2))

    def test_actual_matrices_cannot_be_static_zero_or_collapsed(self):
        self.reject(lambda d: self.shot(d)["family_phase"]["body"].update(pose_matrix=[0] * 16))
        self.reject(lambda d: self.shot(d)["family_phase"]["body"]["pose_matrix"].__setitem__(0, 0))
        self.reject(lambda d: self.shot(d)["family_phase"]["body"]["pose_matrix"].__setitem__(15, 0))
        self.reject(lambda d: self.shot(d)["family_phase"]["body"].update(
            pose_matrix=self.shot(d, "grounded")["family_phase"]["body"]["pose_matrix"].copy()))
        self.reject(lambda d: self.shot(d)["family_phase"]["camera"].update(projection=[0] * 16))
        self.assertEqual(self.shot(self.good)["family_phase"]["camera"]["projection"][15], 0)
        verify_sans_victim_motion(self.good)

    def test_nonfinite_or_malformed_measurements_fail_closed(self):
        for invalid in (float("nan"), float("inf"), -float("inf"), True, "1", None):
            with self.subTest(value=invalid):
                self.reject(lambda d: self.case(d)["payment"].update(maximum_mana=invalid))
                self.reject(lambda d: self.case(d)["samples"][8]["position"].__setitem__(1, invalid))
                self.reject(lambda d: self.shot(d)["family_phase"]["body"]["pose_matrix"].__setitem__(12, invalid))
                self.reject(lambda d: self.shot(d)["family_phase"]["camera"]["projection"].__setitem__(0, invalid))
        for value in (None, [], "receipt", {}):
            with self.assertRaisesRegex(ValueError, "Sans Judgment victim motion"):
                verify_sans_victim_motion(value)


if __name__ == "__main__":
    unittest.main()
