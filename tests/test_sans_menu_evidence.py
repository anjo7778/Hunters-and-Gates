"""Source and synthetic contract tests; these never claim that Minecraft ran or rendered."""
from copy import deepcopy
from pathlib import Path
import json
import hashlib
import re
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from sans_menu_evidence import FLAGS, PAGES, PREFIX, RESTORED_CHECK, verify_colossus_menu


class SansControlRosterSourceTests(unittest.TestCase):
    def test_explicit_rendered_roster_matches_authored_and_packaged_roots(self):
        root = Path(__file__).resolve().parents[1]
        probe = root / "addon/src/clientTest/java/com/huntersandgates/families/sans/clienttest/SansMenuClientProbe.java"
        declaration = re.search(r"EXPECTED_ROOT_IDS\s*=\s*Set\.of\((.*?)\);", probe.read_text(encoding="utf-8"), re.S)
        self.assertIsNotNone(declaration, "The rendered probe needs an independent explicit expected roster")
        expected = re.findall(r'"([a-z][a-z0-9_]*)"', declaration[1])
        self.assertEqual(len(expected), 73)
        self.assertEqual(len(set(expected)), len(expected), "Expected roots must be unique")
        self.assertTrue({"sans_awakened_eye", "sans_sovereign_break_free"}.issubset(expected))
        # Compare independent authoring and shipped resources. The runtime probe
        # still checks the actual decoded packet against its explicit roster.
        for relative in ("powers/families/sans/abilities.json",
                         "addon/src/main/resources/data/huntersgates/powers/catalog.json"):
            with self.subTest(resource=relative):
                abilities = json.loads((root / relative).read_text(encoding="utf-8"))["abilities"]
                actual = [ability["id"] for ability in abilities if ability["family"] == "sans"]
                self.assertEqual(len(actual), len(expected))
                self.assertEqual(set(actual), set(expected))


class SansMenuEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.good = json.loads((Path(__file__).parent / "fixtures/sans_colossus_menu.json").read_text(encoding="utf-8"))
        for name, frame in self.good["screenshots"].items():
            frame["sha256"] = hashlib.sha256(name.encode()).hexdigest()

    @staticmethod
    def frame(result, suffix="roster"):
        return result["screenshots"][PREFIX + suffix]

    @classmethod
    def view(cls, result, suffix="roster"):
        return cls.frame(result, suffix)["family_screen"]

    @classmethod
    def acceptance(cls, result):
        return cls.view(result, "reopened")["acceptance"]

    def reject(self, mutate):
        result = deepcopy(self.good)
        mutate(result)
        with self.assertRaisesRegex(ValueError, "Colossus menu"):
            verify_colossus_menu(result)

    def test_complete_contract_passes_without_claiming_runtime_execution(self):
        verify_colossus_menu(self.good)
        self.assertIn("Unit-test data only", self.good["synthetic_fixture"])

    def test_all_four_tabs_and_dormant_and_reopened_frames_are_required(self):
        for name in PAGES:
            with self.subTest(name=name):
                self.reject(lambda result: result["screenshots"].pop(name))

    def test_only_the_production_screen_and_correct_tab_count(self):
        for suffix in ("roster", "orders", "attacks", "recovery", "dormant", "reopened"):
            with self.subTest(suffix=suffix):
                self.reject(lambda result: self.frame(result, suffix).update(screen_class="test.FakeMenu"))
                self.reject(lambda result: self.view(result, suffix).update(page="DEBUG"))
                self.reject(lambda result: self.frame(result, suffix).pop("family_screen"))

    def test_frame_source_and_gui_capture_context_are_required(self):
        for field, value in (("construct_kind", -1), ("construct_kind", False),
                             ("source_ability", "gaster_blaster"), ("viewpoint", "normal third-person")):
            with self.subTest(field=field):
                self.reject(lambda result: self.frame(result).update({field: value}))

    def test_different_pages_cannot_reuse_a_framebuffer(self):
        self.reject(lambda result: self.frame(result, "orders").update(sha256=self.frame(result)["sha256"]))
        self.reject(lambda result: self.frame(result, "orders").update(sha256="unverified"))

    def test_frames_must_be_distinct_positive_and_in_capture_order(self):
        for value in (0, -1, True, float("nan"), 110, 2**31):
            with self.subTest(value=value):
                self.reject(lambda result: self.frame(result, "attacks").update(render_frame=value))
        self.reject(lambda result: self.frame(result, "reopened").update(render_frame=101))
        self.reject(lambda result: result.update(rendered_frames=149))
        self.reject(lambda result: result.pop("rendered_frames"))

    def test_packet_sequence_must_be_actual_bounded_integer(self):
        for value in (None, True, -1, 1.5, 2**31):
            with self.subTest(value=value):
                self.reject(lambda result: self.view(result).update(packet_sequence=value))
        for value in (None, True, 0, -1, 1.5, 33):
            with self.subTest(session=value):
                self.reject(lambda result: self.view(result).update(packet_session=value))

    def test_capacity_selection_and_count_cannot_be_invented(self):
        for field, value in (("capacity", 3), ("capacity", True), ("active", 2),
                             ("active", True), ("selected", 1), ("selected", False)):
            with self.subTest(field=field, value=value):
                self.reject(lambda result: self.view(result).update({field: value}))
        for suffix in ("dormant", "reopened"):
            with self.subTest(suffix=suffix):
                self.reject(lambda result: self.view(result, suffix).update(selected=0))

    def test_slot_order_health_and_readiness_are_validated(self):
        for index, field, value in ((0, "slot", 2), (1, "slot", True),
                                   (0, "health_bps", 10001), (0, "health_bps", -1), (0, "health_bps", 0),
                                   (1, "health_bps", True), (1, "health_bps", -2),
                                   (0, "active", False), (0, "orders", False),
                                   (1, "active", True), (1, "orders", True),
                                   (0, "phase", ""), (0, "phase", "x" * 65)):
            with self.subTest(index=index, field=field, value=value):
                self.reject(lambda result: self.view(result)["slots"][index].update({field: value}))
        self.reject(lambda result: self.view(result)["slots"].pop())

    def test_locked_slot_cannot_disclose_health_or_become_actionable(self):
        for field, value in (("health_bps", 10000), ("active", True),
                             ("orders", True), ("phase", "Dormant")):
            with self.subTest(field=field):
                self.reject(lambda result: self.view(result)["slots"][2].update({field: value}))

    def test_usable_screen_dimensions_are_required(self):
        for field, value in (("gui_width", 267), ("gui_height", 177),
                             ("gui_width", True), ("gui_height", float("inf"))):
            with self.subTest(field=field, value=value):
                self.reject(lambda result: self.view(result).update({field: value}))

    def test_visible_widget_geometry_must_fit_without_overlap(self):
        for field, value in (("x", -1), ("y", -1), ("width", 500),
                             ("height", 0), ("x", float("nan")), ("width", True)):
            with self.subTest(field=field, value=value):
                self.reject(lambda result: self.view(result)["widgets"][0].update({field: value}))
        self.reject(lambda result: self.view(result)["widgets"][1].update(x=14))

    def test_hidden_missing_or_unbounded_controls_do_not_pass(self):
        self.reject(lambda result: self.view(result)["widgets"][0].update(visible=False))
        self.reject(lambda result: self.view(result)["widgets"].pop())
        self.reject(lambda result: self.view(result).update(widgets=self.view(result)["widgets"] * 3))
        self.reject(lambda result: self.view(result)["widgets"][0].update(label="x" * 161))
        self.reject(lambda result: self.view(result)["widgets"][0].update(active="false"))
        self.reject(lambda result: self.view(result)["widgets"][0].update(visible=1))

    def test_selected_tabs_and_locked_or_selected_roster_buttons_are_disabled(self):
        for suffix, label in (("roster", "Roster"), ("orders", "Orders"),
                              ("attacks", "Attacks"), ("recovery", "Recovery"),
                              ("roster", "Colossus 3: Locked"),
                              ("dormant", "Selected 2: Dormant / 55% HP")):
            with self.subTest(suffix=suffix, label=label):
                def mutate(result):
                    next(widget for widget in self.view(result, suffix)["widgets"] if widget["label"] == label)["active"] = True
                self.reject(mutate)

    def test_roster_text_must_match_its_actual_slot_health_and_state(self):
        self.reject(lambda result: self.view(result)["widgets"][4].update(label="Selected 1: follow / 100% HP"))
        self.reject(lambda result: self.view(result, "dormant")["widgets"][5].update(label="Selected 2: follow / 55% HP"))

    def test_live_orders_and_physical_attacks_must_be_ready_with_beam_disabled(self):
        for suffix, label, active in (("orders", "Hold", False), ("orders", "Dismiss Colossus", False),
                                      ("attacks", "Claw", False), ("attacks", "Gaster beam (4% mana)", True)):
            with self.subTest(suffix=suffix, label=label):
                def mutate(result):
                    next(widget for widget in self.view(result, suffix)["widgets"] if widget["label"] == label)["active"] = active
                self.reject(mutate)

    def test_settings_are_canonical_bounded_and_acknowledged(self):
        for value in (None, "", "future:1", "1:0:1:91:NORMAL:DISABLED", "1:0:1:025:NORMAL:DISABLED", "x" * 81):
            with self.subTest(value=value):
                self.reject(lambda result: self.view(result).update(baseline=value, draft=value))
        self.reject(lambda result: self.view(result).update(draft="1:1:1:25:NORMAL:DISABLED"))

    def test_reopened_settings_match_the_saved_change(self):
        self.reject(lambda result: self.acceptance(result).update(saved_settings="1:0:1:25:NORMAL:DISABLED"))
        self.reject(lambda result: self.acceptance(result).update(initial_settings=self.acceptance(result)["saved_settings"]))
        self.reject(lambda result: self.acceptance(result).update(initial_settings="1:1:1:25:NORMAL:DISABLED"))

    def test_each_real_interaction_and_rejection_is_mandatory(self):
        for flag in FLAGS:
            for value in (False, "true", 1, None):
                with self.subTest(flag=flag, value=value):
                    self.reject(lambda result: self.acceptance(result).update({flag: value}))
            with self.subTest(flag=flag, missing=True):
                self.reject(lambda result: self.acceptance(result).pop(flag))

    def test_real_responses_require_matching_request_and_session_identities(self):
        for field, value in (("request_sequence", 0), ("response_sequence", 9),
                             ("request_session", 0), ("response_session", 2),
                             ("success", "true"), ("message", "x" * 161),
                             ("selected", True), ("active", False)):
            with self.subTest(field=field):
                self.reject(lambda result: self.acceptance(result)["responses"][0].update({field: value}))

    def test_each_required_action_and_its_actual_outcome_are_observed(self):
        for index in range(12):
            with self.subTest(index=index):
                self.reject(lambda result: self.acceptance(result)["responses"].pop(index))
                self.reject(lambda result: self.acceptance(result)["responses"][index].update(action="REFRESH_WRONG"))
                self.reject(lambda result: self.acceptance(result)["responses"][index].update(success=not self.acceptance(result)["responses"][index]["success"]))
        self.reject(lambda result: self.acceptance(result)["responses"].append(deepcopy(self.acceptance(result)["responses"][0])))
        self.reject(lambda result: self.acceptance(result)["responses"][1].update(message="Order refused"))
        self.reject(lambda result: self.acceptance(result)["responses"][7].update(active=1))

    def test_replay_must_reference_a_real_prior_accepted_request(self):
        self.reject(lambda result: self.acceptance(result)["responses"][9].update(request_sequence=99, response_sequence=99))
        self.reject(lambda result: self.acceptance(result)["responses"][9].update(request_session=3, response_session=3))

    def test_packets_cannot_be_assembled_from_out_of_order_cases(self):
        def reorder(result):
            rows = self.acceptance(result)["responses"]
            rows[6], rows[7] = rows[7], rows[6]
            for index in (6, 7):
                rows[index]["request_sequence"] = rows[index]["response_sequence"] = index - 5
        self.reject(reorder)

    def test_foreign_token_silence_and_three_command_opens_are_required(self):
        for field, value in (("foreign_reply_count", 1), ("foreign_reply_count", False),
                             ("command_opens", 2), ("command_opens", True), ("command_opens", 33)):
            with self.subTest(field=field, value=value):
                self.reject(lambda result: self.acceptance(result).update({field: value}))

    def test_frames_and_action_receipts_must_bind_to_passive_received_packets(self):
        self.reject(lambda result: self.acceptance(result).pop("received_states"))
        self.reject(lambda result: self.view(result, "dormant").update(packet_sequence=999))
        self.reject(lambda result: self.view(result, "reopened").update(packet_session=1))
        self.reject(lambda result: self.acceptance(result)["received_states"][0].update(open=False))
        self.reject(lambda result: self.acceptance(result)["received_states"].append(deepcopy(self.acceptance(result)["received_states"][0])))
        def drop_apply(result):
            states = self.acceptance(result)["received_states"]
            states[:] = [row for row in states if row["message"] != "Recovery preferences saved."]
        self.reject(drop_apply)

    def test_two_distinct_source_and_payment_identities_are_required(self):
        for field in ("source_uuids", "receipt_ids"):
            for value in ([], ["not-an-id", "also-invalid"], [None, None],
                          ["11111111-1111-4111-8111-111111111111"] * 2,
                          ["00000000-0000-0000-0000-000000000000", "22222222-2222-4222-8222-222222222222"]):
                with self.subTest(field=field, value=value):
                    self.reject(lambda result: self.acceptance(result).update({field: value}))
        self.reject(lambda result: self.acceptance(result).update(receipt_ids=self.acceptance(result)["source_uuids"]))

    def test_each_source_requires_the_exact_rounded_native_payment(self):
        for value in ([180], [0, 180], [179, 180], [180, 181], [180.0, 180], [True, 180]):
            with self.subTest(value=value):
                self.reject(lambda result: self.acceptance(result).update(paid_amounts=value))
        for value in (0, -1, True, "1000", float("nan"), float("inf"), 10**400):
            with self.subTest(value=value):
                self.reject(lambda result: self.acceptance(result).update(native_max_mana=value))
        result = deepcopy(self.good)
        self.acceptance(result).update(native_max_mana=1001, paid_amounts=[181, 181])
        verify_colossus_menu(result)

    def test_fixture_cleanup_is_required(self):
        self.reject(lambda result: result["checks"].remove(RESTORED_CHECK))


if __name__ == "__main__":
    unittest.main()
