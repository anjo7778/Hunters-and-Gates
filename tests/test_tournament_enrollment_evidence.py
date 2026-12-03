"""Reject incomplete, mismatched or mutating NPC enrollment evidence."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_tournament_enrollment as enrollment
from tournament_enrollment_fixtures import synthetic_tournament_enrollment


class TournamentEnrollmentEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.result = synthetic_tournament_enrollment()

    def verify(self, result=None):
        actual = self.result if result is None else result
        enrollment.verify_tournament_enrollment(actual, actual["screenshots"], actual["checks"])

    def test_explicitly_synthetic_complete_contract_is_accepted(self):
        self.assertIn("SYNTHETIC", self.result["tournament_npc_enrollment"]["fixture"])
        self.verify()

    def test_selection_and_persistence_flags_must_be_actual_booleans(self):
        for field in ("candidate_received", "review_read_only", "cancel_read_only", "enroll_packet",
                      "receipt_received", "player_withdrawal_preserved_npc", "presence_restored", "save_rejoin_verified"):
            with self.subTest(field=field):
                changed = deepcopy(self.result)
                changed["tournament_npc_enrollment"][field] = 1
                with self.assertRaises(ValueError):
                    self.verify(changed)

    def test_review_is_bound_to_the_actual_event_profile_and_actor(self):
        for capture in enrollment.NPC_ENROLLMENT_FRAMES:
            for field in ("tournament_event", "tournament_hunter", "tournament_actor", "selected_target", "selected_record"):
                with self.subTest(capture=capture, field=field):
                    changed = deepcopy(self.result)
                    changed["screenshots"][capture][field] = "different-identity"
                    with self.assertRaises(ValueError):
                        self.verify(changed)

    def test_native_money_progression_and_undrawn_event_are_conserved(self):
        for field in ("wallet", "native_gold", "native_xp", "native_level", "prize", "matches"):
            with self.subTest(field=field):
                changed = deepcopy(self.result)
                changed["tournament_npc_enrollment"][field + "_after"] += 1
                with self.assertRaises(ValueError):
                    self.verify(changed)

    def test_confirmation_adds_only_one_npc_without_replacing_player(self):
        for field, value in (("revision_after", 9), ("entrants_before", 0), ("entrants_after", 3),
                             ("revision_before", True), ("native_xp_after", 17.0), ("matches_before", True)):
            with self.subTest(field=field):
                changed = deepcopy(self.result)
                changed["tournament_npc_enrollment"][field] = value
                with self.assertRaises(ValueError):
                    self.verify(changed)

    def test_public_candidate_cannot_expose_hidden_rank_or_different_name(self):
        for field, value in (("true_rank", "B"), ("registered_rank", "B"), ("public_name", "Anonymous Hunter"),
                             ("owner_authorized", False), ("candidate_visible", False), ("section", "EVENTS")):
            with self.subTest(field=field):
                changed = deepcopy(self.result)
                changed["screenshots"]["society_tournament_npc_candidates"][field] = value
                with self.assertRaises(ValueError):
                    self.verify(changed)

    def test_review_requires_exact_confirmation_without_raw_uuid_input(self):
        for field, value in (("review_matches", False), ("input_present", True), ("action", "Enter"),
                             ("selected_action", "tournament_enroll")):
            with self.subTest(field=field):
                changed = deepcopy(self.result)
                changed["screenshots"]["society_tournament_npc_review"][field] = value
                with self.assertRaises(ValueError):
                    self.verify(changed)

    def test_receipt_requires_real_selected_entrant_without_an_invented_bracket(self):
        for field, value in (("entrant_names", ["Synthetic Player", "Someone Else"]),
                             ("entrant_names", ["Synthetic Local Hunter", "Synthetic Local Hunter"]),
                             ("entrant_count", True), ("drawn_bracket", True), ("rounds", 1)):
            with self.subTest(field=field, value=value):
                changed = deepcopy(self.result)
                changed["screenshots"]["society_tournament_npc_receipt"][field] = value
                with self.assertRaises(ValueError):
                    self.verify(changed)

    def test_rejoin_requires_the_same_saved_npc_after_player_withdrawal(self):
        for field, value in (("rejoined_entrant_count", 2), ("rejoined_entrant_count", True), ("rejoined_status", "RUNNING")):
            with self.subTest(field=field):
                changed = deepcopy(self.result)
                changed["tournament_npc_enrollment"][field] = value
                with self.assertRaises(ValueError):
                    self.verify(changed)
        self.result["player_academy"]["student_uuid"] = "different-player"
        with self.assertRaises(ValueError):
            self.verify()

    def test_each_required_interaction_occurs_once_in_order(self):
        for step in enrollment.NPC_ENROLLMENT_CHECK_ORDER:
            with self.subTest(step=step):
                changed = deepcopy(self.result)
                changed["checks"].remove(step)
                with self.assertRaises(ValueError):
                    self.verify(changed)
        self.result["checks"].append(enrollment.NPC_ENROLLMENT_CHECK_ORDER[0])
        with self.assertRaises(ValueError):
            self.verify()

    def test_receipt_and_rejoin_cannot_precede_confirmation_or_world_closure(self):
        for early, late in (("native tournament entry packet enrolls exact Hunter", "confirm selected native tournament entry"),
                            ("native tournament enrollment survives actual reconnect", "world fully disconnected"),
                            ("tournament withdrawal releases entry without minting prizes", "review selected native tournament entry")):
            with self.subTest(early=early):
                changed = deepcopy(self.result)
                checks = changed["checks"]
                checks.remove(early)
                checks.insert(checks.index(late), early)
                with self.assertRaises(ValueError):
                    self.verify(changed)


if __name__ == "__main__":
    unittest.main()
