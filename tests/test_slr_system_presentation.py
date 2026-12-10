"""Negative controls for presentation-only config changes."""
import copy
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_slr_system_presentation import verify_config


class PresentationPolicyTests(unittest.TestCase):
    def setUp(self):
        self.pinned = {"dungeons": {"replaceTheirSystem": True, "enableCustomDungeons": True},
                       "balance": {"dungeonBreakEnabled": True, "jejuEnabled": True},
                       "shadows": {"allowDungeonMobExtraction": True}}

    def test_pinned_is_unchanged(self):
        verify_config(self.pinned, copy.deepcopy(self.pinned), "pinned")

    def test_alternate_changes_one_value_without_mutating_managed(self):
        actual = copy.deepcopy(self.pinned)
        actual["dungeons"]["replaceTheirSystem"] = False
        verify_config(self.pinned, actual, "prefer-sls")
        self.assertIs(self.pinned["dungeons"]["replaceTheirSystem"], True)

    def test_rejects_wrong_setting(self):
        with self.assertRaises(ValueError):
            verify_config(self.pinned, self.pinned, "prefer-sls")

    def test_rejects_unrelated_gameplay_change(self):
        actual = copy.deepcopy(self.pinned)
        actual["dungeons"]["replaceTheirSystem"] = False
        actual["balance"]["dungeonBreakEnabled"] = False
        with self.assertRaises(ValueError):
            verify_config(self.pinned, actual, "prefer-sls")

    def test_rejects_wrong_managed_setting(self):
        self.pinned["dungeons"]["replaceTheirSystem"] = False
        with self.assertRaises(ValueError):
            verify_config(self.pinned, self.pinned, "prefer-sls")

    def test_rejects_non_boolean(self):
        actual = copy.deepcopy(self.pinned)
        actual["dungeons"]["replaceTheirSystem"] = 0
        with self.assertRaises(ValueError):
            verify_config(self.pinned, actual, "prefer-sls")

    def test_rejects_missing_and_extra_config(self):
        for mode in ("missing", "extra"):
            actual = copy.deepcopy(self.pinned)
            actual["dungeons"]["replaceTheirSystem"] = False
            if mode == "missing":
                del actual["shadows"]
            else:
                actual["balance"]["unknown"] = True
            with self.subTest(mode=mode), self.assertRaises(ValueError):
                verify_config(self.pinned, actual, "prefer-sls")


if __name__ == "__main__":
    unittest.main()
