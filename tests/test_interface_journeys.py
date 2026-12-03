"""Synthetic negative checks and one historical hosted milestone regression."""
from copy import deepcopy
from pathlib import Path
import json
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_interface_journeys as journeys
from interface_journey_fixtures import synthetic_interface_result


class InterfaceJourneyTests(unittest.TestCase):
    def setUp(self):
        self.result = synthetic_interface_result()

    def verify(self, result=None):
        actual = self.result if result is None else result
        journeys.verify_interface_journeys(actual, actual["screenshots"], actual["checks"])

    def assert_rejected(self, change, message="Interface journey"):
        result = deepcopy(self.result)
        change(result)
        with self.assertRaisesRegex(ValueError, message):
            self.verify(result)

    def test_coherent_synthetic_transcript_passes(self):
        self.verify()
        self.assertEqual(len(self.result["player_academy"]["certificates"]), 3)
        self.assertEqual(len(self.result["screenshots"]), 19)

    def test_required_milestones_match_failed_hosted_transcript(self):
        recorded = json.loads((Path(__file__).parent / "fixtures" /
                               "hosted-interface-milestones-15698098201.json").read_text(encoding="utf-8"))
        self.assertEqual(recorded["status"], "failed")
        self.assertEqual(recorded["source_commit"], "a5d5ff419f819a09d46397e7358a5d8599267cb9")
        self.assertEqual(recorded["artifact_id"], 15698098201)
        self.assertFalse(recorded["rejoin_reached"])
        # These labels were retained verbatim from the hosted result, independently
        # of the synthetic fixture and the verifier constants being checked.
        checks = recorded["checks"]
        self.assertEqual(len(checks), 50)
        required = journeys.ACADEMY_CHECK_ORDER + journeys.GUILD_CHECK_ORDER
        for label in required:
            self.assertEqual(checks.count(label), 1, label)
        positions = [checks.index(label) for label in required]
        self.assertEqual(positions, sorted(positions))

    def test_confirmation_receipt_and_save_order_cannot_be_omitted_or_repeated(self):
        label = "confirm earned personal academy examination 2"
        self.assert_rejected(lambda r: r["checks"].remove(label))
        self.assert_rejected(lambda r: r["checks"].append(label))

    def test_native_receipt_before_its_ui_confirmation_is_rejected(self):
        def receipt_first(result):
            checks = result["checks"]
            first = checks.index("confirm native guild officer assignment")
            second = checks.index("guild officer packet changes only administrative grade")
            checks[first], checks[second] = checks[second], checks[first]
        self.assert_rejected(receipt_first, "out of order")

    def test_certificate_rejoin_proof_before_actual_rejoin_is_rejected(self):
        def proof_before_rejoin(result):
            checks = result["checks"]
            proof = "earned personal academy certificates survive actual reconnect"
            checks.remove(proof)
            checks.insert(checks.index("saved singleplayer rejoins"), proof)
        self.assert_rejected(proof_before_rejoin, "out of order")

    def test_native_flags_do_not_replace_actual_client_receipts(self):
        for field in ("owner_snapshot_received", "grade_snapshot_received", "rejoined_snapshot_received", "rejoin_membership_restored"):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["guild_administration"].__setitem__(field, False))

    def test_prior_empty_readers_are_not_positive_journey_evidence(self):
        self.assert_rejected(lambda r: r.pop("player_academy"))
        self.assert_rejected(lambda r: r.pop("guild_administration"))
        self.assert_rejected(lambda r: r["screenshots"].pop("society_player_earned_3"))
        self.assert_rejected(lambda r: r["screenshots"].pop("society_guild_diplomacy"))

    def test_pre_enrollment_history_cannot_satisfy_the_first_course(self):
        for field, value in (("enrolled_progress", 1), ("baseline", 40), ("civic_before", 40)):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["player_academy"]["courses"][0].__setitem__(field, value))
        self.assert_rejected(lambda r: r["screenshots"]["society_player_enrolled_1"].__setitem__("progress", 1))

    def test_both_native_and_civic_clear_counters_must_advance(self):
        for course_index, field, value in ((0, "native_after", 21), (1, "civic_after", 42),
                                          (2, "recorded_clears", 0), (0, "verified_clears", 41)):
            with self.subTest(course=course_index, field=field):
                self.assert_rejected(lambda r: r["player_academy"]["courses"][course_index].__setitem__(field, value))
        self.assert_rejected(lambda r: r["player_academy"].__setitem__("historical_native_after", 20))

    def test_an_examination_cannot_skip_or_duplicate_an_award(self):
        for field, value in (("certificate_count", 2), ("certificate_revision", 4), ("enrollment_revision", 3)):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["player_academy"]["courses"][0].__setitem__(field, value))
        self.assert_rejected(lambda r: r["player_academy"]["certificates"].append(deepcopy(r["player_academy"]["certificates"][-1])))

    def test_examinations_cannot_mint_money_rank_abilities_or_clear_credit(self):
        for field, value in (("wallet_after_exam", 10001), ("rank_after_exam", "S"),
                             ("learned_skills_unchanged", False), ("native_after_exam", 23),
                             ("civic_after_exam", 43)):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["player_academy"]["courses"][0].__setitem__(field, value))

    def test_certificate_must_match_the_recorded_exam_and_region(self):
        for field, value in (("country", 1), ("course", "ELITE"), ("baseline", 41),
                             ("verified_clears", 46), ("awarded", 99)):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["player_academy"]["certificates"][1].__setitem__(field, value))

    def test_world_rejoin_must_retain_all_certificates_and_native_counters(self):
        for field, value in (("rejoined_certificate_count", 2), ("rejoined_revision", 4),
                             ("rejoined_native_clears", 29), ("rejoined_civic_clears", 51),
                             ("save_rejoin_verified", False)):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["player_academy"].__setitem__(field, value))
        self.assert_rejected(lambda r: r["screenshots"]["society_player_certificates_rejoined"].__setitem__("certificate_count", 0))

    def test_progress_screens_must_agree_with_native_exam_receipts(self):
        for name, field, value in (("society_player_exam_ready_2", "progress", 2),
                                   ("society_player_earned_1", "required", 1),
                                   ("society_player_earned_3", "enrolled", True),
                                   ("society_player_earned_2", "snapshot_day", 0),
                                   ("society_player_enrolled_1", "can_exam", True)):
            with self.subTest(name=name, field=field):
                self.assert_rejected(lambda r: r["screenshots"][name].__setitem__(field, value))

    def test_false_flags_and_boolean_numbers_do_not_certify_a_journey(self):
        for field in ("teacher_noncombat", "review_cancelled_without_award", "position_restored", "citizenship_preserved"):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["player_academy"].__setitem__(field, 1))
        self.assert_rejected(lambda r: r["player_academy"]["courses"][0].__setitem__("required", True))
        self.assert_rejected(lambda r: r["guild_administration"].__setitem__("roster_before", True))

    def test_guild_receipt_and_rejoin_must_use_the_same_native_identity(self):
        another = "b9000000-0000-4000-8000-000000000009"
        for frame in ("society_guild_finances", "society_guild_grade_receipt", "society_guild_rejoined"):
            with self.subTest(frame=frame):
                self.assert_rejected(lambda r: r["screenshots"][frame].__setitem__("guild_id", another))
        self.assert_rejected(lambda r: r["guild_administration"].__setitem__("owner_after", another))
        self.assert_rejected(lambda r: r["guild_administration"].__setitem__("rejoined_grade", "MEMBER"))

    def test_concealed_member_cannot_be_the_rendered_management_target(self):
        self.assert_rejected(lambda r: r["screenshots"]["society_guild_personnel"].__setitem__("member_target", r["guild_administration"]["hidden_member_uuid"]))
        self.assert_rejected(lambda r: r["guild_administration"].__setitem__("concealed_member_excluded", False))
        self.assert_rejected(lambda r: r["guild_administration"].__setitem__("hidden_member_uuid", r["guild_administration"]["member_uuid"]))

    def test_grade_appointment_cannot_change_money_roster_salary_or_hunter_rank(self):
        for field, value in (("treasury_after", 25001), ("wallet_after", 9999), ("roster_after", 3),
                             ("salary_after", 24), ("rank_after", "S")):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["guild_administration"].__setitem__(field, value))

    def test_guild_membership_and_saved_treasury_must_be_restored(self):
        for field, value in (("player_membership_restored", False), ("rejoined_treasury", 25000),
                             ("save_rejoin_verified", False)):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["guild_administration"].__setitem__(field, value))
        self.assert_rejected(lambda r: r["screenshots"]["society_guild_rejoined"].__setitem__("treasury", 25000))

    def test_review_must_precede_applied_grade_and_remain_read_only(self):
        for field in ("review_read_only", "cancel_read_only", "grade_packet"):
            with self.subTest(field=field):
                self.assert_rejected(lambda r: r["guild_administration"].__setitem__(field, False))
        self.assert_rejected(lambda r: r["screenshots"]["society_guild_grade_review"].__setitem__("action", "Assign vice master"))
        self.assert_rejected(lambda r: r["screenshots"]["society_guild_personnel"].__setitem__("member_grade", "OFFICER"))

    def test_compact_readers_cannot_be_desktop_frames_or_unusable_fallbacks(self):
        for frame in ("society_player_enrolled_compact", "society_guild_personnel_compact"):
            for field, value in (("gui_width", 480), ("gui_height", 270), ("ready", False)):
                with self.subTest(frame=frame, field=field):
                    self.assert_rejected(lambda r: r["screenshots"][frame].__setitem__(field, value))

    def test_required_readers_must_be_usable_and_non_pausing(self):
        for frame, field, value in (("society_guild_logistics", "ready", False),
                                    ("society_player_earned_3", "non_pausing", False),
                                    ("society_guild_finances", "gui_width", 0),
                                    ("society_player_exam_ready_3", "construct_kind", -1)):
            with self.subTest(frame=frame, field=field):
                self.assert_rejected(lambda r: r["screenshots"][frame].__setitem__(field, value))


if __name__ == "__main__":
    unittest.main()
