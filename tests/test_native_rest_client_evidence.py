"""Synthetic rejection controls only; genuine acceptance requires the rendered native client evidence."""
import copy
import gzip
import hashlib
from fractions import Fraction
from pathlib import Path
import sys
import struct
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_native_rest_client import activity_receipt, actor, player_file


def fixture(kind="REST"):
    sleep = kind == "SLEEP"
    reached = 160 if sleep else 80
    first = {"health": 20 if sleep else 12, "maximum_health": 20, "food": 20, "saturation": 20,
             "exhaustion": 0, "sleeping": sleep, "sleep_counter": 0, "bed": 17 if sleep else 0, "game_time": 100}
    last = dict(first, health=20, saturation=20 if sleep else 8, sleeping=False, bed=0,
                sleep_counter=100 if sleep else 0, game_time=100 + reached)
    fraction = Fraction(reached, 6000 if sleep else 72000)
    return {"label": "sleep_morning" if sleep else "rest_completed", "activity": kind,
            "id": "00000000-0000-0000-0000-000000000001", "owner": "00000000-0000-0000-0000-000000000002",
            "epoch": "00000000-0000-0000-0000-000000000003", "settings_revision": 5,
            "status": "COMPLETED", "reason": "NATIVE_MORNING_WAKE" if sleep else "NATIVE_FOOD_RECOVERED",
            "started_game_time": 100, "requested_ticks": 6000 if sleep else 1200, "reached_ticks": reached,
            "native_ticks": list(range(101, 101 + reached)), "ordinary_player_ticks": reached, "absent_owner_terminal_ticks": 0,
            "native_tick_rate": 20, "sprint_generations": list(range(1, 1 + reached // 20)),
            "start_position": {"solar_day": 0, "phase": "SUNRISE" if sleep else "DAYLIGHT", "numerator": "0", "denominator": "1"},
            "last_position": {"solar_day": 0, "phase": "SUNRISE" if sleep else "DAYLIGHT",
                              "numerator": str(fraction.numerator), "denominator": str(fraction.denominator)},
            "initial_actor": first, "terminal_actor": last, "saved_actor": dict(last),
            "native_sleeping_ticks": reached - 1 if sleep else 0, "observed_health_increase": 0 if sleep else 8,
            "bed": 17 if sleep else 0, "health_target": 0 if sleep else 20, "native_food_healing": 0 if sleep else 8}


class NativeRestClientEvidence(unittest.TestCase):
    def reject(self, change, kind="REST"):
        value = fixture(kind); change(value)
        with self.assertRaises((ValueError, TypeError, KeyError)):
            activity_receipt(value, "sleep_morning" if kind == "SLEEP" else "rest_completed")

    def test_actual_prefix_can_finish_only_the_native_goal(self):
        for kind in ("REST", "SLEEP"):
            value = fixture(kind); activity_receipt(value, value["label"])
            self.assertLess(value["reached_ticks"], value["requested_ticks"])

    def test_manual_wake_cannot_be_relabelled_morning(self):
        value = fixture("SLEEP"); value.update(label="sleep_manual", status="INTERRUPTED", reason="UNSAFE_WORLD")
        activity_receipt(value, "sleep_manual")
        value.update(status="COMPLETED", reason="NATIVE_MORNING_WAKE")
        with self.assertRaises(ValueError): activity_receipt(value, "sleep_manual")

    def test_unrun_sleep_tail_is_not_credited(self):
        self.reject(lambda value: value.__setitem__("reached_ticks", 6000), "SLEEP")

    def test_sleep_does_not_jump_to_next_solar_day(self):
        self.reject(lambda value: value["last_position"].__setitem__("solar_day", 1), "SLEEP")

    def test_actual_native_sleeping_ticks_required(self):
        self.reject(lambda value: value.__setitem__("native_sleeping_ticks", 0), "SLEEP")

    def test_original_wake_counter_required(self):
        self.reject(lambda value: value["terminal_actor"].__setitem__("sleep_counter", 0), "SLEEP")

    def test_skipped_or_replayed_native_tick_rejected(self):
        for tick in (110, 112):
            self.reject(lambda value: value["native_ticks"].__setitem__(10, tick))

    def test_food_healing_requires_matching_observed_health(self):
        self.reject(lambda value: value.__setitem__("native_food_healing", 9))

    def test_no_synthetic_full_health_or_cost_free_healing(self):
        self.reject(lambda value: value["terminal_actor"].__setitem__("health", 19))
        self.reject(lambda value: value["terminal_actor"].__setitem__("saturation", 20))

    def test_rest_must_begin_with_actual_injury(self):
        self.reject(lambda value: value["initial_actor"].__setitem__("health", 20))

    def test_changed_health_capacity_or_missing_native_player_ticks_rejected(self):
        self.reject(lambda value: value["terminal_actor"].__setitem__("maximum_health", 21))
        self.reject(lambda value: value.__setitem__("ordinary_player_ticks", 0))

    def test_single_unbounded_or_reused_sprint_rejected(self):
        self.reject(lambda value: value.__setitem__("sprint_generations", [1]))
        self.reject(lambda value: value.__setitem__("sprint_generations", [1, 2, 2, 4]))

    def test_resource_loss_requires_actual_lost_native_resource(self):
        value = fixture(); value.update(label="rest_resources", status="INTERRUPTED", reason="RECOVERY_RESOURCES_CHANGED", requested_ticks=126000)
        with self.assertRaises(ValueError): activity_receipt(value, "rest_resources")
        value["terminal_actor"].update(food=17, health=19)
        activity_receipt(value, "rest_resources")

    def test_same_tick_heal_cannot_hide_actual_native_damage(self):
        value = fixture(); value.update(label="rest_damage", status="INTERRUPTED", reason="UNSAFE_WORLD", requested_ticks=126000)
        value["damage_control"] = {"id": value["id"], "game_time": 179, "observed_reached_ticks": 79,
                                   "before_health": 16, "after_damage": 14, "after_heal": 16}
        for action_time in (179, 180):
            value["damage_control"]["game_time"] = action_time
            activity_receipt(value, "rest_damage")
        for field, changed in (("after_damage", 16), ("after_heal", 17), ("game_time", 178), ("game_time", 181),
                               ("observed_reached_ticks", 78), ("observed_reached_ticks", 80),
                               ("id", "00000000-0000-0000-0000-000000000009")):
            invalid = copy.deepcopy(value); invalid["damage_control"][field] = changed
            with self.subTest(field=field), self.assertRaises(ValueError): activity_receipt(invalid, "rest_damage")

    def test_nan_and_wrong_native_actor_types_rejected(self):
        value = fixture()["initial_actor"]
        for field, changed in (("health", float("nan")), ("food", True), ("sleeping", 1), ("game_time", -1)):
            bad = copy.deepcopy(value); bad[field] = changed
            with self.subTest(field=field), self.assertRaises(ValueError): actor(bad)

    def test_original_uuid_int_array_and_saved_actor_fields_are_decoded(self):
        owner = "fedcba98-7654-3210-89ab-cdef01234567"
        state = fixture()["terminal_actor"]
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory)
            summary = self.write_player(path, owner, state)
            player_file(path, summary, state, owner, "terminal_player.dat")
            with self.assertRaises(ValueError):
                player_file(path, summary, state, "00000000-0000-0000-0000-000000000002", "terminal_player.dat")
            altered = dict(state, health=state["health"] - 1)
            with self.assertRaises(ValueError):
                player_file(path, summary, altered, owner, "terminal_player.dat")

    def test_uuid_list_cannot_substitute_for_original_native_int_array(self):
        owner = "fedcba98-7654-3210-89ab-cdef01234567"
        state = fixture()["terminal_actor"]
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory)
            summary = self.write_player(path, owner, state, uuid_list=True)
            with self.assertRaises(ValueError):
                player_file(path, summary, state, owner, "terminal_player.dat")

    @staticmethod
    def write_player(directory, owner, state, uuid_list=False):
        def tag(kind, name, payload):
            encoded = name.encode("utf-8")
            return bytes([kind]) + struct.pack(">H", len(encoded)) + encoded + payload
        words = uuid.UUID(owner).bytes
        uuid_payload = (bytes([3]) if uuid_list else b"") + struct.pack(">i", 4) + words
        body = tag(9 if uuid_list else 11, "UUID", uuid_payload)
        for key, observed, kind, encoding in (("Health", "health", 5, ">f"), ("foodLevel", "food", 3, ">i"),
                ("foodSaturationLevel", "saturation", 5, ">f"), ("foodExhaustionLevel", "exhaustion", 5, ">f"),
                ("SleepTimer", "sleep_counter", 2, ">h")):
            body += tag(kind, key, struct.pack(encoding, state[observed]))
        raw = gzip.compress(b"\x0a\x00\x00" + body + b"\x00")
        (directory / "terminal_player.dat").write_bytes(raw)
        return {"filename": "terminal_player.dat", "bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest()}


if __name__ == "__main__":
    unittest.main()
