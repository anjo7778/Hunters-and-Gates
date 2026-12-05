from copy import deepcopy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_story_smoke as story


class StoryWelcomeEvidenceTests(unittest.TestCase):
    def evidence(self):
        society = {"provider": "hunter_society", "loaded": True, "eligible": True, "should_prompt": True}
        system = {"provider": "sls", "loaded": True, "eligible": False, "should_prompt": True}
        after_society = {**society, "should_prompt": False}
        welcome = {"started_tick": 30, "settled_tick": 62,
                   "before": [society, system], "after": [after_society, deepcopy(system)],
                   "later_actions": [{"provider": "hunter_society", "control": "Later", "tick": 61,
                                      "screen": "com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen",
                                      "screen_width": 480, "screen_height": 270, "x": 240.0, "y": 223.0,
                                      "step": story.WELCOME_STEP}]}
        camera = {"handoff_tick": 300, "optional_welcomes_settled_before_handoff": True}
        checks = [story.WELCOME_STEP, "open initial journal through actual client command",
                  "real native cinematic takes camera after story yields to null"]
        return welcome, camera, checks

    def test_real_later_action_settles_society_while_unawakened_system_prompt_stays_ineligible(self):
        story.verify_welcome(*self.evidence())

    def test_already_dismissed_or_absent_provider_needs_no_invented_input(self):
        welcome, camera, checks = self.evidence()
        welcome["before"][0]["should_prompt"] = False
        welcome["later_actions"] = []
        story.verify_welcome(welcome, camera, checks)
        for phase in ("before", "after"):
            for provider in welcome[phase]:
                provider.update(loaded=False, eligible=False, should_prompt=False)
        story.verify_welcome(welcome, camera, checks)

    def test_pending_eligible_provider_cannot_be_silently_cleared_or_left_pending(self):
        for mutation in ("missing_input", "late_input", "pending_society", "pending_system", "bypass_society"):
            with self.subTest(mutation=mutation):
                welcome, camera, checks = self.evidence()
                if mutation == "missing_input":
                    welcome["later_actions"] = []
                elif mutation == "late_input":
                    welcome["later_actions"][0]["tick"] = 63
                elif mutation == "pending_society":
                    welcome["after"][0]["should_prompt"] = True
                elif mutation == "pending_system":
                    welcome["after"][1]["eligible"] = True
                else:
                    welcome["after"][0]["eligible"] = False
                with self.assertRaises(ValueError):
                    story.verify_welcome(welcome, camera, checks)

    def test_settlement_must_precede_both_journal_and_camera(self):
        for mutation in ("check_order", "tick_order", "handoff_recheck"):
            with self.subTest(mutation=mutation):
                welcome, camera, checks = self.evidence()
                if mutation == "check_order":
                    checks[0], checks[1] = checks[1], checks[0]
                elif mutation == "tick_order":
                    camera["handoff_tick"] = welcome["settled_tick"]
                else:
                    camera["optional_welcomes_settled_before_handoff"] = False
                with self.assertRaises(ValueError):
                    story.verify_welcome(welcome, camera, checks)

    def test_native_input_receipt_requires_correct_screen_control_and_real_coordinates(self):
        for field, value in (("screen", "unrelated.Screen"), ("control", "Skip"), ("x", -1), ("y", float("nan"))):
            with self.subTest(field=field):
                welcome, camera, checks = self.evidence()
                welcome["later_actions"][0][field] = value
                with self.assertRaises(ValueError):
                    story.verify_welcome(welcome, camera, checks)



class StoryInputEvidenceTests(unittest.TestCase):
    """Synthetic parser cases; the hosted artifact supplies actual screen-input evidence."""

    def actions(self):
        return [
            ("StoryScreen", "Start journal"), ("StoryScreen", "Later"),
            ("StoryScreen", "Revisit lead"), ("StoryScreen", "Follow lead"),
            ("StoryScreen", "Cautious"), ("StoryScreen", "Pause journal"), ("StoryScreen", "Resume"),
            ("StoryScreen", "Dialogue"), ("StoryScreen", "Audio: on"), ("StoryScreen", "Replay line"),
            ("StoryScreen", "Audio: off"), ("StoryScreen", "Replay line"),
            ("StoryScreen", "Next line"), ("StoryScreen", "Earlier line"), ("StoryScreen", "Watch scene"),
            ("StorySceneScreen", "Auto: on"), ("StoryScreen", "Watch scene"),
            ("StoryScreen", "Campaign"), ("StoryScreen", "Begin campaign"), ("StoryScreen", "Enter expedition"),
            ("StoryScreen", "Campaign"), ("StoryScreen", "Leave expedition"),
            ("StoryScreen", "Campaign"), ("StoryScreen", "Resume expedition"),
            ("StoryScreen", "Campaign"), ("StoryScreen", "Leave expedition"),
        ]

    def evidence(self, confirmations=0):
        actions = [("CreateWorldScreen", "Create New World")]
        actions += [("ConfirmScreen", "Yes")] * confirmations
        actions += self.actions()
        return [{"screen": screen, "label": label, "screen_width": 480, "screen_height": 270,
                 "bounds": [12, 20, 140, 20]} for screen, label in actions]

    def reject(self, change):
        value = self.evidence()
        change(value)
        with self.assertRaises(ValueError):
            story.verify_clicks(value)

    def test_exact_controls_pass_without_manufacturing_optional_confirmation_clicks(self):
        self.assertEqual(len(self.actions()), 26)
        for confirmations in (0, 1, 2):
            with self.subTest(native_confirmations=confirmations):
                value = self.evidence(confirmations)
                self.assertEqual(len(value), 27 + confirmations)
                story.verify_clicks(value)

    def test_missing_or_duplicate_authored_action_is_rejected_at_every_position(self):
        for position in range(1, 27):
            with self.subTest(position=position):
                self.reject(lambda value, position=position: value.pop(position))
                self.reject(lambda value, position=position: value.insert(position + 1, deepcopy(value[position])))

    def test_authored_controls_cannot_be_reordered(self):
        for position in range(1, 26):
            def swap(value, position=position):
                value[position], value[position + 1] = value[position + 1], value[position]
            with self.subTest(position=position):
                self.reject(swap)

    def test_repeated_replay_watch_campaign_and_leave_controls_are_all_required(self):
        for label, expected in (("Replay line", 2), ("Watch scene", 2), ("Campaign", 4), ("Leave expedition", 2)):
            positions = [index for index, entry in enumerate(self.evidence()) if entry["label"] == label]
            self.assertEqual(len(positions), expected)
            for position in positions:
                with self.subTest(control=label, position=position):
                    self.reject(lambda value, position=position: value.pop(position))

    def test_matching_labels_on_the_wrong_authored_screen_cannot_pass(self):
        for position in range(1, 27):
            def wrong_screen(value, position=position):
                entry = value[position]
                entry["screen"] = "StorySceneScreen" if entry["screen"] == "StoryScreen" else "StoryScreen"
            with self.subTest(position=position):
                self.reject(wrong_screen)

    def test_real_creation_input_is_required_once_before_authored_controls(self):
        self.reject(lambda value: value.pop(0))
        self.reject(lambda value: value.insert(1, deepcopy(value[0])))
        self.reject(lambda value: value.append(value.pop(0)))
        self.reject(lambda value: value[0].update(label="Cancel"))
        self.reject(lambda value: value[0].update(screen="StoryScreen"))

    def test_native_creation_confirmations_cannot_replace_or_interrupt_story_actions(self):
        confirmation = {"screen": "ConfirmScreen", "label": "Yes", "screen_width": 480,
                        "screen_height": 270, "bounds": [12, 20, 140, 20]}
        for position in (0, 2, 10, 27):
            with self.subTest(position=position):
                self.reject(lambda value, position=position: value.insert(position, deepcopy(confirmation)))
        for label in ("No", "Later", "Replay line"):
            value = self.evidence(1)
            value[1]["label"] = label
            with self.subTest(label=label), self.assertRaises(ValueError):
                story.verify_clicks(value)

    def test_optional_welcome_and_backup_actions_cannot_substitute_for_story_input(self):
        for screen, label in (("HunterSocietyTutorialWelcomeScreen", "Later"),
                              ("SLSTutorialWelcomeScreen", "Later"), ("BackupConfirmScreen", "Proceed")):
            with self.subTest(screen=screen):
                self.reject(lambda value, screen=screen, label=label: value.insert(
                    1, {"screen": screen, "label": label, "screen_width": 480,
                        "screen_height": 270, "bounds": [12, 20, 140, 20]}))
        self.reject(lambda value: value[2].update(screen="HunterSocietyTutorialWelcomeScreen"))

    def test_input_list_and_native_rows_remain_bounded(self):
        for invalid in (None, {}, (), True, [], self.evidence(124)):
            with self.subTest(value_type=type(invalid).__name__), self.assertRaises(ValueError):
                story.verify_clicks(invalid)
        self.reject(lambda value: value.__setitem__(1, None))
        self.reject(lambda value: value[1].update(invented_input=True))
        for field in self.evidence()[1]:
            with self.subTest(missing=field):
                self.reject(lambda value, field=field: value[1].pop(field))

    def test_actual_native_widget_dimensions_and_bounds_remain_required(self):
        for field, invalid in (("screen_width", True), ("screen_width", 480.0), ("screen_width", 199),
                               ("screen_height", 119), ("screen_height", 1081), ("screen_height", "270"),
                               ("label", None), ("screen", True),
                               ("bounds", [0, 0, 0, 20]), ("bounds", [0, 0, 140, 0]),
                               ("bounds", [-1, 20, 140, 20]), ("bounds", [12, -1, 140, 20]),
                               ("bounds", [400, 20, 140, 20]), ("bounds", [12, 260, 140, 20]),
                               ("bounds", [True, 20, 140, 20]), ("bounds", [12.0, 20, 140, 20]),
                               ("bounds", [12, 20, 140])):
            with self.subTest(field=field, value=invalid):
                self.reject(lambda value, field=field, invalid=invalid: value[1].update({field: invalid}))


if __name__ == "__main__":
    unittest.main()
