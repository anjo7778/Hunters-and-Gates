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


if __name__ == "__main__":
    unittest.main()
