"""Rejection controls for actual integrated-native evidence; these are not runtime acceptance."""
import copy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_calendar_client import native_provider_pins, native_provider_roster, receipt, visible_text


def fixture():
    return {"label": "completed", "id": "00000000-0000-0000-0000-000000000001",
            "owner": "00000000-0000-0000-0000-000000000002", "epoch": "00000000-0000-0000-0000-000000000003",
            "status": "COMPLETED", "reason": "TARGET_REACHED", "started_game_time": 100, "requested_ticks": 1200,
            "reached_ticks": 1200, "native_ticks": list(range(101, 1301)), "ordinary_player_ticks": 1200,
            "absent_owner_terminal_ticks": 0, "start_player_position": [0.5, -60, 0.5], "last_player_position": [0.5, -60, 0.5],
            "native_tick_rate": 20, "sprint_generations": list(range(1, 61)),
            "start_position": {"solar_day": 0, "phase": "DAYLIGHT", "numerator": "0", "denominator": "1"},
            "last_position": {"solar_day": 0, "phase": "DAYLIGHT", "numerator": "1", "denominator": "60"}}


class CalendarClientEvidence(unittest.TestCase):
    def test_valid_control(self):
        receipt(fixture(), "completed")

    def reject(self, change):
        value = copy.deepcopy(fixture()); change(value)
        with self.assertRaises((ValueError, TypeError, KeyError)):
            receipt(value, "completed")

    def test_skipped_actual_tick(self):
        self.reject(lambda v: v["native_ticks"].__setitem__(10, 112))

    def test_duplicate_actual_tick(self):
        self.reject(lambda v: v["native_ticks"].__setitem__(10, 110))

    def test_synthetic_solar_jump(self):
        self.reject(lambda v: v["last_position"].__setitem__("numerator", "2"))

    def test_changed_tick_rate(self):
        self.reject(lambda v: v.__setitem__("native_tick_rate", 200))

    def test_missing_player_simulation(self):
        self.reject(lambda v: v.__setitem__("ordinary_player_ticks", 0))

    def test_single_unbounded_sprint(self):
        self.reject(lambda v: v.__setitem__("sprint_generations", [1]))

    def test_reused_sprint_generation(self):
        self.reject(lambda v: v["sprint_generations"].__setitem__(10, 10))

    def test_interruption_relabelled_as_completion(self):
        self.reject(lambda v: v.__setitem__("reason", "UNSAFE_WORLD"))

    def test_noncanonical_fraction(self):
        self.reject(lambda v: v["last_position"].update(numerator="2", denominator="120"))

    def test_absent_owner_cannot_claim_player_ticks(self):
        self.reject(lambda v: v.__setitem__("absent_owner_terminal_ticks", 1))

    def test_unrelated_blocker_cannot_claim_movement(self):
        value = fixture(); value.update(label="movement", status="INTERRUPTED", reason="UNSAFE_WORLD", requested_ticks=126000)
        with self.assertRaises(ValueError):
            receipt(value, "movement")
        value["last_player_position"][0] += 0.3
        receipt(value, "movement")

    def test_original_addon_pin_is_included_without_changing_runtime_locks(self):
        pins = native_provider_pins(Path(__file__).resolve().parents[1])
        self.assertEqual(pins["curios-neoforge-9.5.1+1.21.1.jar"],
                         "a45df2125c26219974aba7507ffc9afe7b83acc941a386af3faacb1cc0056fde")
        native_provider_roster([{"name": name, "sha256": checksum} for name, checksum in pins.items()], pins)

    def test_missing_duplicate_extra_or_changed_provider_is_rejected(self):
        pins = native_provider_pins(Path(__file__).resolve().parents[1])
        mods = [{"name": name, "sha256": checksum} for name, checksum in pins.items()]
        changed = copy.deepcopy(mods); changed[0]["sha256"] = "0" * 64
        for invalid in (mods[:-1], mods + [mods[0]], mods + [{"name": "unlocked.jar", "sha256": "0" * 64}],
                        [mods[1], *mods[1:]], changed):
            with self.subTest(invalid=invalid[0]["name"]), self.assertRaises(ValueError):
                native_provider_roster(invalid, pins)

    def test_actual_wrapped_calendar_line_keeps_its_order_and_content(self):
        visible_text([" leap day", "Calendar: 365-day calendar, no"], "calendar_before_wait")
        visible_text(["Native wait completed: 1200/1200"], "wait_completed")
        for lines in (["Calendar: 365-day calendar, no", " leap day"], ["Calendar: 366-day calendar, no", " leap day"],
                      [" leap day", "Calendar: 365-day calendar,"], []):
            with self.subTest(lines=lines), self.assertRaises(ValueError): visible_text(lines, "calendar_rejoined")

    def test_nonvisible_or_changed_completion_text_is_rejected(self):
        for lines in (["Native wait completed: 1199/1200"], ["Wait requested: 1200/1200"], [123], ["x" * 513]):
            with self.subTest(lines=lines), self.assertRaises(ValueError): visible_text(lines, "wait_completed")


if __name__ == "__main__":
    unittest.main()
