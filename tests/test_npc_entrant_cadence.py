from __future__ import annotations

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_npc_entrant_cadence import POLICY, verify_cadence


def valid_record():
    return {
        "attack_cadence_policy": POLICY, "fixture_minimum_attack_interval_ticks": 1,
        "custody_tick_bound": 4000, "attempts": 3, "fully_charged_attempts": 3,
        "invalid_native_charge_attempts": 0, "non_increasing_native_tick_attempts": 0,
        "admitted_tick_mismatches": 0, "previous_interval_mismatches": 0,
        "first_attack_game_time": 100, "last_attack_game_time": 111,
        "minimum_observed_attack_interval": 5,
        "minimum_admitted_native_charge": 1.0, "maximum_admitted_native_charge": 1.0,
        "native_player_attack_post_events": 0, "native_player_attack_damage": 0.0,
        "rows_omitted_by_cap": 0, "file_rows_dropped": 0,
        "rows": [
            {"attempt": number, "game_time": tick, "admitted_game_time": tick,
             "admitted_native_attack_strength": 1.0, "ticks_since_previous_attempt": interval,
             "custody_elapsed_ticks": tick - 99, "player_before": {"attack_strength": 1.0}}
            for number, tick, interval in ((1, 100, -1), (2, 105, 5), (3, 111, 6))
        ],
    }


class NativeEntrantCadenceTests(unittest.TestCase):
    def test_native_full_charge_under_twenty_ticks_does_not_require_damage(self):
        result = verify_cadence(valid_record())
        self.assertEqual(result["attempts"], 3)
        self.assertFalse(result["native_damage_success_inferred"])
        self.assertFalse(result["custody_success_inferred"])

    def test_no_admitted_attempts_remain_valid(self):
        data = valid_record()
        data.update(attempts=0, fully_charged_attempts=0, rows=[],
                    first_attack_game_time=-1, last_attack_game_time=-1,
                    minimum_observed_attack_interval=-1,
                    minimum_admitted_native_charge=None, maximum_admitted_native_charge=None)
        self.assertEqual(verify_cadence(data)["attempts"], 0)
        # Gson omits null-valued fields in the genuine zero-attempt receipt.
        del data["minimum_admitted_native_charge"]
        del data["maximum_admitted_native_charge"]
        self.assertEqual(verify_cadence(data)["attempts"], 0)

    def test_partial_charge_cannot_hide_in_omitted_rows(self):
        for updates in ({"fully_charged_attempts": 2}, {"minimum_admitted_native_charge": .99},
                        {"invalid_native_charge_attempts": 1}):
            with self.subTest(updates=updates):
                data = valid_record()
                data["rows"] = [data["rows"][-1]]
                data["rows_omitted_by_cap"] = 2
                data.update(updates)
                with self.assertRaises(ValueError):
                    verify_cadence(data)

    def test_duplicate_regressed_or_mismatched_native_tick_is_rejected(self):
        for key in ("non_increasing_native_tick_attempts", "admitted_tick_mismatches", "previous_interval_mismatches"):
            with self.subTest(key=key):
                data = valid_record()
                data[key] = 1
                with self.assertRaises(ValueError):
                    verify_cadence(data)
        data = valid_record()
        data["last_attack_game_time"] = 101
        with self.assertRaises(ValueError):
            verify_cadence(data)

    def test_retained_partial_nonfinite_or_foreign_tick_is_rejected(self):
        for key, value in (("admitted_native_attack_strength", .99),
                           ("admitted_native_attack_strength", float("nan")),
                           ("admitted_game_time", 112),
                           ("custody_elapsed_ticks", 4000),
                           ("ticks_since_previous_attempt", 0)):
            with self.subTest(key=key, value=value):
                data = valid_record()
                data["rows"][-1][key] = value
                with self.assertRaises(ValueError):
                    verify_cadence(data)

    def test_more_than_one_attempt_per_custody_tick_is_rejected(self):
        data = valid_record()
        data.update(attempts=4001, fully_charged_attempts=4001, rows_omitted_by_cap=3998)
        with self.assertRaises(ValueError):
            verify_cadence(data)

    def test_former_fixture_policy_cannot_certify_native_cadence(self):
        data = valid_record()
        data["minimum_attack_cadence"] = 20
        with self.assertRaises(ValueError):
            verify_cadence(data)

    def test_missing_final_or_inconsistent_interval_is_rejected(self):
        data = valid_record()
        data["rows"] = data["rows"][:-1]
        data["rows_omitted_by_cap"] = 1
        with self.assertRaises(ValueError):
            verify_cadence(data)
        data = valid_record()
        data["rows"][-1]["ticks_since_previous_attempt"] = 5
        with self.assertRaises(ValueError):
            verify_cadence(data)


if __name__ == "__main__":
    unittest.main()
