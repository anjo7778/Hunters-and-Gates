"""Synthetic parser cases only; no test here claims Minecraft rendered."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from sans_authority_evidence import CAPTURES, COMMANDS, ROOTS, verify_sans_authority
from sans_authority_fixtures import qualification, synthetic_receipt
from verify_client_smoke import verify_native_qualification_denials


class SansAuthorityEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.good = synthetic_receipt()

    def reject(self, mutate):
        data = deepcopy(self.good)
        mutate(data)
        with self.assertRaisesRegex(ValueError, "Earned Sans Authority"):
            verify_sans_authority(data)

    def test_complete_contract_accepts_only_disclosed_synthetic_parser_data(self):
        self.assertEqual(set(verify_sans_authority(self.good)), set(ROOTS))
        self.assertIn("not runtime evidence", self.good["synthetic_fixture"])

    def test_every_paid_root_and_each_actual_phase_are_required(self):
        for root in ROOTS:
            self.reject(lambda d: d["sans_authority_positive"]["receipts"].pop(root))
        for name in CAPTURES:
            self.reject(lambda d: d["screenshots"].pop(name))

    def test_separate_owner_and_exact_source_identities_are_required(self):
        self.reject(lambda d: d["sans_authority_positive"].update(owner_uuid=d["sans_authority_positive"]["observer_uuid"]))
        self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[1]].update(source_uuid=d["sans_authority_positive"]["receipts"][ROOTS[0]]["source_uuid"]))
        for flag in ("client_owner_profile_seen", "owner_player_info_removed", "observer_player_info_preserved"):
            self.reject(lambda d: d["sans_authority_positive"].update({flag: False}))

    def test_native_payment_cooldown_and_retirement_cannot_be_waived(self):
        for field, value in (("native_commits", 0), ("free_cast", True), ("native_survival", False), ("opening_paid", 0),
                             ("mana_after_cleanup", 1000), ("cooldown_ticks", 0), ("cleanup_verified", False), ("cooldown_retained", False)):
            with self.subTest(field=field):
                self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[0]].update({field: value}))

    def test_native_claim_capacity_and_other_owners_cannot_be_modified(self):
        self.reject(lambda d: d["sans_authority_positive"].pop("native_claim_accounting"))
        for field, value in (("limit_after_claim", 2), ("limit_after_cleanup", 0), ("count_after_claim", 0),
                             ("count_after_cleanup", 1), ("caster_claim_created", False), ("caster_claim_released", False),
                             ("observer_claims_preserved", False), ("other_soul_warden_claims_preserved", False)):
            with self.subTest(field=field):
                self.reject(lambda d: d["sans_authority_positive"]["native_claim_accounting"].update({field: value}))
        self.reject(lambda d: d["sans_authority_positive"]["native_claim_accounting"].update(count_before=1, count_after_claim=2, count_after_cleanup=1))

    def test_quest_claims_cannot_be_presented_as_natural_progression(self):
        for field, value in (("progression_playthrough", True), ("real_fragment_consumed", False), ("god_observation_count", 18), ("ascension_claimed", False)):
            self.reject(lambda d: d["sans_authority_positive"]["qualification_fixture"].update({field: value}))

    def test_actual_upkeep_and_finite_target_budget_are_enforced(self):
        for root in (ROOTS[2], ROOTS[3]):
            self.reject(lambda d: d["sans_authority_positive"]["receipts"][root].update(upkeep_paid=0))
        self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[1]].update(damage=101))
        self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[3]].update(bystander_damage=1))
        self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[0]].update(damage=1))

    def test_armageddon_control_proves_off_ray_hostile_geometry_without_claiming_exclusivity(self):
        for root, scope in ((ROOTS[1], "observed_hostiles"), (ROOTS[3], "captured_victim")):
            self.reject(lambda d: d["sans_authority_positive"]["receipts"][root].update(target_scope=scope))
        for field, value in (("damage_budget_scope", "shared_across_all_victims"), ("bystander_role", "protected_ally")):
            self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[3]].update({field: value}))
        self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[3]].pop("off_ray_control"))
        for field, value in (("geometry", "assumed_position"), ("collision_margin", 0), ("observed_source_ticks", 260),
                             ("firing_ticks", 0), ("beam_segments_checked", 0), ("hostile_observed", False), ("intersections", 1)):
            with self.subTest(field=field):
                self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[3]]["off_ray_control"].update({field: value}))

    def test_final_judgment_requires_a_distinct_hostile_inside_actual_firing_geometry(self):
        self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[1]].pop("final_target_control"))
        self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[1]].update(bystander_role="unselected_hostile"))
        for field, value in (("geometry", "off_ray_control"), ("placement", "before_target_capture"),
                             ("eligible_hostile", False), ("captured_target_unchanged", False), ("shared_intersections", 0)):
            with self.subTest(field=field):
                self.reject(lambda d: d["sans_authority_positive"]["receipts"][ROOTS[1]]["final_target_control"].update({field: value}))

    def test_real_phases_cannot_be_replaced_by_idle_nodes_or_duplicate_pngs(self):
        firing = "probe_sans_final_judgment_earned_firing"
        warning = "probe_sans_gaster_armageddon_earned_warning"
        bones = "probe_sans_final_judgment_earned_bones"
        dominion = "probe_sans_absolute_dominion_earned_active"
        self.reject(lambda d: d["screenshots"][firing]["family_phase"]["geometry"]["nodes"][0].update(length=0))
        self.reject(lambda d: d["screenshots"][warning]["family_phase"]["geometry"]["nodes"][0].update(age=24))
        self.reject(lambda d: d["screenshots"][bones].update(sha256=d["screenshots"][dominion]["sha256"]))
        self.reject(lambda d: d["screenshots"][dominion]["family_phase"].update(production_draws=[]))

    def test_directional_captures_require_the_actual_owner_native_hand_and_current_frame(self):
        for phase in COMMANDS:
            name = "probe_sans_final_judgment_earned_" + phase
            self.reject(lambda d: d["screenshots"][name]["family_phase"].pop("caster_motion"))
            for field, value in (("owner_uuid", str(UUID(int=99))), ("renderer", "native_humanoid"),
                                 ("source", "bone_barrage"), ("gesture", "RAISE"), ("draw_frame", 1),
                                 ("elapsed_ticks", 2), ("elapsed_ticks", 10), ("other_parts_untouched", False),
                                 ("fixture_scope", "full_motion_lab_victim_choreography"), ("hand_matrix", [0] * 16)):
                with self.subTest(phase=phase, field=field):
                    self.reject(lambda d: d["screenshots"][name]["family_phase"]["caster_motion"].update({field: value}))
            wrong_side = "RIGHT" if phase == "command_left" else "LEFT"
            self.reject(lambda d: d["screenshots"][name]["family_phase"]["caster_motion"].update(arm=wrong_side))
            wrong_hand = "Hand_R" if phase == "command_left" else "Hand_L"
            self.reject(lambda d: d["screenshots"][name]["family_phase"]["caster_motion"].update(selected_hand_joint=wrong_hand))

    def test_directional_captures_reject_static_stale_or_body_moving_poses(self):
        name = "probe_sans_final_judgment_earned_command_left"
        for field, value in (("generation", 1), ("frames", 1), ("maximum_hand_change", .02),
                             ("maximum_hand_change", float("nan")), ("maximum_root_change", .001),
                             ("maximum_thigh_change", .001)):
            with self.subTest(field=field):
                self.reject(lambda d: d["screenshots"][name]["family_phase"]["caster_motion"]["motion"].update({field: value}))
        self.reject(lambda d: d["screenshots"][name]["family_phase"]["caster_motion"].update(arm_rotation=[-.50, 0, .10]))
        right = "probe_sans_final_judgment_earned_command_right"
        def replay(data):
            left = data["screenshots"][name]["family_phase"]["caster_motion"]
            later = data["screenshots"][right]["family_phase"]["caster_motion"]
            later["generation"] = later["motion"]["generation"] = left["generation"]
        self.reject(replay)

    def test_final_bone_capture_rejects_a_warning_marker_before_actual_firing(self):
        name = "probe_sans_final_judgment_earned_bones"
        for age in (0, 11):
            with self.subTest(age=age):
                self.reject(lambda d: d["screenshots"][name]["family_phase"]["geometry"]["nodes"][0].update(age=age))

    def test_positive_owner_never_substitutes_for_the_original_denied_actor(self):
        key = ROOTS[1]
        name = "probe_" + key + "_native_gate"
        reason = "native true Authority qualification unavailable"
        evidence = deepcopy(self.good)
        evidence.update(family_native_qualification_denied={key: {"reason": reason, "owner_uuid": str(UUID(int=2)),
            "native_dispatch_recognized": True, "committed_casts": 0, "mana_before": 100, "mana_after": 100,
            "cooldown_started": False, "native_qualification_available": False, "native_state_preserved": True, "screen_capture": name}},
            family_render_audit={key: ["sans:paid_gaster_nodes_1"]})
        evidence["screenshots"][name] = {"source_ability": key, "render_frame": 42, "family_screen": {
            "ability": key, "reason": reason, "committed_casts": 0, "native_qualification_available": False, "drawn_frames": 3}}
        catalog = {"abilities": [{"id": key, "family": "sans"}]}
        self.assertEqual(verify_native_qualification_denials(catalog, evidence), {key})
        for mutate in (lambda d: d["family_native_qualification_denied"][key].update(owner_uuid=str(UUID(int=1))),
                       lambda d: d["family_native_qualification_denied"][key].update(committed_casts=1),
                       lambda d: d["family_native_qualification_denied"][key].update(mana_after=99),
                       lambda d: d["sans_authority_positive"].update(client_sources_removed=False)):
            changed = deepcopy(evidence)
            mutate(changed)
            with self.assertRaises(ValueError):
                verify_native_qualification_denials(catalog, changed)


if __name__ == "__main__":
    unittest.main()
