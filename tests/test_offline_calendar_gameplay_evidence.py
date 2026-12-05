"""Synthetic negative controls only; these tests are not native gameplay acceptance."""
from __future__ import annotations

from copy import deepcopy
from fractions import Fraction
import hashlib
import importlib.util
from pathlib import Path
import struct
import sys
import unittest
import uuid

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
spec = importlib.util.spec_from_file_location("gameplay_restart_verifier", ROOT / "tools/verify_offline_calendar_gameplay.py")
verify = importlib.util.module_from_spec(spec); spec.loader.exec_module(verify)


def point(value: Fraction) -> dict:
    fraction = (value - 13_000) / 10_000
    return {"day": 0, "phase": "NIGHT", "numerator": str(fraction.numerator), "denominator": str(fraction.denominator)}


def checkpoint(status="APPLIED") -> dict:
    journal_id = "00000000-0000-0000-0000-000000000001"
    raw = hashlib.md5(("huntersgates:offline:v1:" + journal_id + ":1").encode()).digest()
    journal = {"schema": 2 if status == "APPLIED" else 1, "seed": 606, "journal": journal_id, "sequence": 1,
               "status": status, "departure": {"operation": str(uuid.UUID(bytes=raw, version=3)),
                "stopped_at": "2026-01-01T00:00:00Z", "epoch": "00000000-0000-0000-0000-000000000002",
                "revision": 1, "position": point(Fraction(17_999)), "settings": deepcopy(verify.SETTINGS), "mode": "LIMITED", "cap": "0.001"}}
    if status in ("APPLIED", "PENDING"):
        journal["first_return"] = "2026-01-01T00:00:30.000000001Z"
        journal["proposal"] = {"observed_ticks": 600, "admitted_ticks": 100, "excluded_ticks": 500,
                               "excluded_subtick_ns": 1, "end": point(Fraction(17_999) + Fraction(500, 21))}
    if status == "APPLIED":
        journal["resolution"] = {"disposition": "COMPLETED", "batch_revision": 6, "committed_ticks": 100,
                "cancelled_ticks": 0, "excluded_ticks": 500, "excluded_subtick_ns": 1, "reason": "",
                "required_owners": ["a", "b", "c"], "committed_owner_sha256": {name: "0" * 64 for name in ("a", "b", "c")}}
    return {"schema": 1, "revision": 3 if status == "APPLIED" else 2, "configuration_revision": 0,
            "configuration": {"mode": "LIMITED", "cap": "0.001", "domains": list(verify.DOMAINS)}, "journal": journal,
            "departure": {"configuration_revision": 0, "domains": list(verify.DOMAINS), "monster_growth": 1,
                "growth_revision": 1, "ecology_day": 63, "native_game_time": 1_512_001,
                "ecology_sha256": "0" * 64, "living_time_sha256": "1" * 64, "native_solar_sha256": "2" * 64,
                "protection_sha256": "3" * 64}}


def terminal(journal: dict) -> dict:
    admission = deepcopy(journal); resolution = admission.pop("resolution"); admission["schema"] = 1; admission["status"] = "PENDING"
    return {"schema": 2, "admission": admission, "required_owners": resolution["required_owners"],
            "revision": resolution["batch_revision"], "committed_ticks": resolution["committed_ticks"],
            "disposition": "COMPLETED", "reason": "", "committed_owner_sha256": resolution["committed_owner_sha256"]}


def ecology(*, day=64, xp="30", practices=1, trailing=b"", cursor=0, active=0, difficulty=None) -> bytes:
    """Invented format sample, explicitly not evidence of a real world or kernel run."""
    data = bytearray()
    def number(code, value): data.extend(struct.pack(">" + code, value))
    def integer(value): number("i", value)
    def long(value): number("q", value)
    def text(value):
        encoded = value.encode("ascii"); number("H", len(encoded)); data.extend(encoded)
    def identity(value): data.extend(uuid.UUID(int=value).bytes)
    def region(): integer(400); integer(400)
    integer(11 if difficulty is None else 13); long(606); long(day); number("B", cursor)
    if cursor: region()
    integer(1)
    region(); text("UNDEAD"); identity(10); long(0); long(day + cursor)
    for value in (1, 16, 1, 0, 499, 1000, 120): integer(value)
    identity(10); integer(0); long(0); long(0); long(-1); number("B", 0); number("B", 1)
    identity(11); text("DEATH_WARDEN"); long(56); long(-1)
    integer(0); integer(0); integer(0)  # missions, raid archive, diplomacy
    long(1); integer(active); integer(0); integer(1)  # serial, leases, sightings, vitals
    region(); identity(11); text("EXCEPTIONAL"); long(1); number("f", 1); long(63)
    for _ in range(6): integer(0)  # native campaign bounded archives
    long(day); integer(0); integer(0); integer(0); integer(0)  # disasters and native objective tracks
    integer(1); identity(11); region(); number("B", 1); text("1"); text(xp); integer(0)
    long(day + cursor); long(0); long(practices); long(0)
    if difficulty is not None:
        integer(0)  # Original undead has no route adaptation population.
        long(difficulty["revision"]); text(difficulty["mode"]); long(difficulty["selected_after_day"])
    return bytes(data) + trailing


def selected_difficulty():
    return {"revision": 1, "mode": "NATURAL_DYNAMIC", "selected_after_day": 63}


def planning_wrapper(*, difficulty=None, pending=True):
    raw = ecology(day=63 if pending else 64, cursor=int(pending), difficulty=difficulty)
    root = {"version": 1 if difficulty is None else 2, "mode": "LIMITED", "ecologySelected": 1,
            "baseEcologyDay": 63, "targetEcologyDay": 64, "growthEnabled": 1,
            "totalWorkUnits": 1 if pending else 2,
            "nativeOwner": {"schema": 1, "state": tuple(value if value < 128 else value - 256 for value in raw)}}
    if difficulty is not None:
        root.update(difficultyRevision=difficulty["revision"], difficultyMode=difficulty["mode"],
                    difficultyAfterDay=difficulty["selected_after_day"])
    return root


def protected_fixture():
    root = {"Data": {"Time": 1512098, "DayTime": 17999, "neoDayTimeFraction": 0.0,
                     "neoDayTimePerTick": 5 / 21, "LastPlayed": 100, "UnrelatedOwner": {"amount": 8}}}
    types = {(): 10, ("Data",): 10, ("Data", "Time"): 4, ("Data", "DayTime"): 4,
             ("Data", "neoDayTimeFraction"): 5, ("Data", "neoDayTimePerTick"): 5,
             ("Data", "LastPlayed"): 4, ("Data", "UnrelatedOwner"): 10, ("Data", "UnrelatedOwner", "amount"): 3}
    inventory = {"player_directory": True, "files": {"hunter_society.dat": "a" * 64, "raids.dat": "b" * 64}}
    return root, types, inventory


def native_binding_reference(sequence):
    """Small read-only reference from the two original Windows JVM operations.

    This fixes the native Java binding representation; it is not a substitute
    for the independently retained original files in gameplay acceptance.
    """
    journal = {"seed": 606, "journal": "e474ef91-e947-4edf-9cab-1af7062a0878", "sequence": sequence,
               "status": "APPLIED", "departure": {"mode": "LIMITED", "settings": deepcopy(verify.SETTINGS),
                "cap": "0.001", "epoch": "1fedcad9-d86d-4071-bfab-323dab1d6ff9", "revision": 1}}
    if sequence == 1:
        journal["departure"].update(operation="ad79ddf9-edd9-3861-978a-92a1e084135d",
            stopped_at="2026-12-04T23:21:06.580208800Z", position=point(Fraction(17_999)))
        journal["first_return"] = "2026-12-04T23:21:25.246908100Z"
        ecology = "2e76cda6d5c47101197b95b8f0c37604"
    else:
        journal["departure"].update(operation="f9ff8e0f-b0d3-31aa-b290-65a0344a5cc1",
            stopped_at="2026-12-04T23:22:06.587706Z", position=point(Fraction(17_999) + Fraction(500, 21)))
        journal["first_return"] = "2026-12-04T23:22:26.283333400Z"
        journal["prior_through"] = "2026-12-04T23:21:25.246908100Z"
        ecology = "23323b9acbe3f85794d868be0ac4c244"
    frozen = {"domains": list(verify.DOMAINS), "monster_growth": 1, "ecology_day": 62 + sequence}
    return journal, frozen, ["calendar_native", "calendar_saved", "monster_ecology_" + ecology]


class OfflineCalendarGameplayEvidenceTest(unittest.TestCase):
    def test_controlled_pending_and_applied_accounting_are_accepted(self):
        for status in ("STOPPED", "PENDING", "APPLIED"):
            with self.subTest(status=status): self.assertEqual(verify.gameplay(checkpoint(status))["status"], status)

    def test_extra_admitted_tick_cannot_hide_under_matching_summary(self):
        data = checkpoint(); data["journal"]["proposal"]["admitted_ticks"] = 101
        data["journal"]["proposal"]["excluded_ticks"] = 499; data["journal"]["resolution"]["committed_ticks"] = 101
        with self.assertRaises(ValueError): verify.gameplay(data)

    def test_recomputed_return_observation_is_rejected(self):
        data = checkpoint(); data["journal"]["first_return"] = "2026-01-01T00:00:31.000000001Z"
        with self.assertRaises(ValueError): verify.gameplay(data)

    def test_subtick_remainder_and_excluded_tail_are_independently_conserved(self):
        for field in ("excluded_ticks", "excluded_subtick_ns"):
            data = checkpoint(); data["journal"]["resolution"][field] += 1
            with self.subTest(field=field), self.assertRaises(ValueError): verify.gameplay(data)

    def test_disabled_mode_or_unselected_domain_cannot_be_relabelled_limited(self):
        data = checkpoint(); data["configuration"]["domains"] = ["calendar"]
        with self.assertRaises(ValueError): verify.gameplay(data)
        data = checkpoint(); data["journal"]["departure"]["mode"] = "FULL"
        with self.assertRaises(ValueError): verify.gameplay(data)

    def test_frozen_ecology_anchor_growth_and_game_time_reject_mutation(self):
        for field, value in (("ecology_day", 64), ("monster_growth", 0), ("growth_revision", 2), ("native_game_time", 0)):
            data = checkpoint(); data["departure"][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError): verify.gameplay(data)

    def test_missing_native_owner_and_forged_operation_are_rejected(self):
        data = checkpoint(); data["journal"]["resolution"]["required_owners"] = ["a", "b"]
        with self.assertRaises(ValueError): verify.gameplay(data)
        data = checkpoint(); data["journal"]["departure"]["operation"] = str(uuid.uuid4())
        with self.assertRaises(ValueError): verify.gameplay(data)

    def test_actual_terminal_batch_exactly_proves_the_consumed_journal(self):
        journal = checkpoint()["journal"]; batch = terminal(journal)
        verify.terminal_batch(batch, journal)
        for key, value in (("revision", 7), ("committed_ticks", 99), ("schema", 1), ("disposition", "CANCELLED")):
            changed = deepcopy(batch); changed[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): verify.terminal_batch(changed, journal)

    def test_each_native_operation_has_its_own_independently_recomputed_owner_binding(self):
        for sequence in (1, 2):
            journal, frozen, expected = native_binding_reference(sequence)
            with self.subTest(sequence=sequence):
                self.assertEqual(verify.operation_owner_names(journal, frozen), expected)
                verify.require_operation_owners(expected, journal, frozen)
                journal["status"] = "PENDING"
                self.assertEqual(verify.operation_owner_names(journal, frozen), expected)

    def test_first_operation_roster_cannot_be_reused_for_a_second_genuine_absence(self):
        first, _, previous = native_binding_reference(1)
        later, frozen, expected = native_binding_reference(2)
        self.assertEqual(first["journal"], later["journal"])
        self.assertNotEqual(previous, expected)
        with self.assertRaises(ValueError): verify.require_operation_owners(previous, later, frozen)

    def test_owner_binding_rejects_changed_admission_and_frozen_ecology_policy(self):
        journal, frozen, expected = native_binding_reference(2)
        for field, value in (("sequence", 1), ("seed", 607), ("first_return", journal["prior_through"]),
                             ("prior_through", "2026-12-04T23:21:25.246908101Z")):
            changed = deepcopy(journal); changed[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify.require_operation_owners(expected, changed, frozen)
        for field, value in (("ecology_day", 63), ("monster_growth", 0), ("domains", ["calendar"])):
            changed = deepcopy(frozen); changed[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify.require_operation_owners(expected, journal, changed)

    def test_missing_extra_or_renamed_native_operation_owners_are_rejected(self):
        journal, frozen, expected = native_binding_reference(1)
        for names in (expected[:-1], expected + ["extra"], ["changed", *expected[1:]], expected[::-1]):
            with self.subTest(names=names), self.assertRaises(ValueError):
                verify.require_operation_owners(names, journal, frozen)

    def test_terminal_owner_fingerprint_cannot_change_after_consumption(self):
        journal = checkpoint()["journal"]; batch = terminal(journal)
        batch["committed_owner_sha256"] = dict(batch["committed_owner_sha256"], a="a" * 64)
        with self.assertRaises(ValueError): verify.terminal_batch(batch, journal)

    def test_recovery_binds_all_four_fingerprints_to_its_own_genuine_departure(self):
        stopped = checkpoint("STOPPED"); current = checkpoint(); society = {"original": 1}
        verify.bound_departure(current, stopped, society, society)
        for field in ("ecology_sha256", "living_time_sha256", "native_solar_sha256", "protection_sha256"):
            changed = deepcopy(current); changed["departure"][field] = "f" * 64
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify.bound_departure(changed, stopped, society, society)
        with self.assertRaises(ValueError): verify.bound_departure(current, stopped, {"original": 2}, society)

    def test_a_later_genuine_departure_has_its_own_native_protection_baseline(self):
        stopped = checkpoint("STOPPED"); current = checkpoint()
        stopped["departure"]["protection_sha256"] = current["departure"]["protection_sha256"] = "a" * 64
        verify.bound_departure(current, stopped, {"normal_native_reconciliation": 2}, {"normal_native_reconciliation": 2})
        with self.assertRaises(ValueError):
            verify.bound_departure(current, checkpoint("STOPPED"), {"normal_native_reconciliation": 2}, {"original": 1})

    def test_prepared_after_images_must_match_original_durable_owners(self):
        before = {"level": {"Data": {"Time": 1512001, "DayTime": 17999, "neoDayTimeFraction": 0.0,
                                    "neoDayTimePerTick": 0.2}},
                  "clock": {"data": {"position": "before"}}, "monster": {"data": {"state": (0,)}}}
        after = deepcopy(before); after["level"]["Data"]["DayTime"] = 18022
        after["clock"]["data"]["position"] = "after"; after["monster"]["data"]["state"] = (30,)
        images = [{"id": "calendar_native", "before": {"schema": 1, "world_seed": 606,
                    "game_time": 1512001, "day_time": 17999, "fraction": 0.0, "rate": 0.2},
                    "after": {"schema": 1, "world_seed": 606, "game_time": 1512001,
                              "day_time": 18022, "fraction": 0.0, "rate": 0.2}},
                  {"id": "calendar_saved", "before": before["clock"]["data"], "after": after["clock"]["data"]},
                  {"id": "monster_ecology_" + "0" * 32, "before": before["monster"]["data"], "after": after["monster"]["data"]}]
        verify.prepared_owner_images(images, before, after)
        for owner in range(3):
            changed = deepcopy(images); changed[owner]["after"]["injected"] = 1
            with self.subTest(owner=owner), self.assertRaises(ValueError):
                verify.prepared_owner_images(changed, before, after)

    def test_native_ecology_reader_reaches_original_progression_fields(self):
        self.assertEqual(verify.NativeEcologyReader(ecology()).parse()["xp"], "30")
        self.assertEqual(verify.NativeEcologyReader(ecology(day=63, xp="0", practices=0)).parse()["practices"], 0)

    def test_adopted_native_policy_is_decoded_after_the_original_growth_and_empty_adaptation_fields(self):
        selected = selected_difficulty()
        raw = ecology(difficulty=selected)
        result = verify.NativeEcologyReader(raw).parse()
        self.assertEqual(result["difficulty"], selected)
        self.assertEqual((result["xp"], result["practices"]), ("30", 1))
        self.assertNotIn("difficulty", verify.NativeEcologyReader(ecology()).parse())
        with self.assertRaises(ValueError): verify.NativeEcologyReader(raw + b"extra").parse()
        with self.assertRaises(ValueError): verify.NativeEcologyReader(raw[:-1]).parse()

    def test_versioned_cataclysmic_bytes_preserve_exactly_one_original_paid_practice(self):
        selected = dict(selected_difficulty(), mode="CATACLYSMIC_V1")
        parsed = verify.NativeEcologyReader(ecology(difficulty=selected)).parse()
        self.assertEqual(parsed["difficulty"], selected)
        verify.require_monster_mode(parsed, "CATACLYSMIC_V1")
        with self.assertRaises(ValueError): verify.require_monster_mode(parsed, "NATURAL_DYNAMIC")
        natural = verify.NativeEcologyReader(ecology(difficulty=selected_difficulty())).parse()
        with self.assertRaises(ValueError): verify.require_monster_mode(natural, "CATACLYSMIC_V1")
        for xp, practices in (("60", 2), ("60", 1), ("30", 2), ("0", 0)):
            with self.subTest(xp=xp, practices=practices), self.assertRaises(ValueError):
                verify.NativeEcologyReader(ecology(difficulty=selected, xp=xp, practices=practices)).parse()

    def test_static_and_dynamic_native_policy_cannot_claim_new_individual_practice(self):
        for mode in ("STATIC", "DYNAMIC"):
            selected = dict(selected_difficulty(), mode=mode)
            parsed = verify.NativeEcologyReader(ecology(xp="0", practices=0, difficulty=selected)).parse()
            self.assertEqual(parsed["practices"], 0)
            with self.subTest(mode=mode), self.assertRaises(ValueError):
                verify.NativeEcologyReader(ecology(difficulty=selected)).parse()

    def test_adopted_native_policy_rejects_unknown_mode_legacy_revision_and_future_selection(self):
        for field, value in (("mode", "LEGACY"), ("mode", "CATCHUP"), ("mode", "CATACLYSMIC"),
                             ("mode", "CATACLYSMIC_V2"), ("revision", 0),
                             ("revision", -1), ("selected_after_day", 65), ("selected_after_day", -1)):
            selected = selected_difficulty(); selected[field] = value
            with self.subTest(field=field, value=value), self.assertRaises(ValueError):
                verify.NativeEcologyReader(ecology(difficulty=selected)).parse()
        for schema in (10, 12, 14):
            with self.subTest(schema=schema), self.assertRaises(ValueError):
                verify.NativeEcologyReader(struct.pack(">i", schema) + ecology(difficulty=selected_difficulty())[4:]).parse()

    def test_adopted_acceptance_cannot_be_satisfied_by_legacy_bytes_or_another_mode(self):
        selected = verify.NativeEcologyReader(ecology(difficulty=selected_difficulty())).parse()
        verify.require_monster_mode(selected, "NATURAL_DYNAMIC")
        legacy = verify.NativeEcologyReader(ecology()).parse()
        with self.assertRaises(ValueError): verify.require_monster_mode(legacy, "NATURAL_DYNAMIC")
        with self.assertRaises(ValueError): verify.require_monster_mode(selected, "STATIC")

    def test_version_two_owner_binding_freezes_each_policy_component_and_preserves_version_one(self):
        journal, frozen, legacy = native_binding_reference(1)
        selected = selected_difficulty(); adopted = verify.operation_owner_names(journal, frozen, selected)
        # Independently reproduced from the compiled native Java v2 adapter.
        self.assertEqual(adopted[-1], "monster_ecology_1c3d3a7b53d2522e1a4b7be686fffd08")
        self.assertEqual(verify.operation_owner_names(journal, frozen), legacy)
        self.assertNotEqual(adopted, legacy); verify.require_operation_owners(adopted, journal, frozen, selected)
        with self.assertRaises(ValueError): verify.require_operation_owners(legacy, journal, frozen, selected)
        for field, value in (("revision", 2), ("mode", "STATIC"), ("selected_after_day", 62)):
            changed = dict(selected); changed[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify.require_operation_owners(adopted, journal, frozen, changed)
        next_journal, next_frozen, _ = native_binding_reference(2)
        self.assertNotEqual(adopted, verify.operation_owner_names(next_journal, next_frozen, selected))
        with self.assertRaises(ValueError): verify.require_operation_owners(adopted, next_journal, next_frozen, selected)

    def test_both_original_and_adopted_planning_wrappers_bind_the_actual_partial_native_cursor(self):
        for policy in (None, selected_difficulty(), dict(selected_difficulty(), mode="CATACLYSMIC_V1")):
            for pending in (False, True):
                wrapper = planning_wrapper(difficulty=policy, pending=pending)
                with self.subTest(policy=policy, pending=pending):
                    result = verify.ecology_planning_wrapper(wrapper)
                    self.assertEqual(result["pending"], pending); self.assertEqual(result.get("difficulty"), policy)
                if pending:
                    raw = bytes(value & 255 for value in wrapper["nativeOwner"]["state"])
                    with self.assertRaises(ValueError): verify.NativeEcologyReader(raw).parse()

    def test_cataclysmic_binding_keeps_the_exact_immutable_profile_and_operation(self):
        journal, frozen, _ = native_binding_reference(1)
        selected = dict(selected_difficulty(), mode="CATACLYSMIC_V1")
        owners = verify.operation_owner_names(journal, frozen, selected)
        # The original Java adapter asserts this same independent reference.
        self.assertEqual(owners[-1], "monster_ecology_21ac42ca815c5ed9571b865af2249d98")
        verify.require_operation_owners(owners, journal, frozen, selected)
        for field, value in (("mode", "NATURAL_DYNAMIC"), ("mode", "CATACLYSMIC"),
                             ("mode", "CATACLYSMIC_V2"), ("revision", 2), ("selected_after_day", 62)):
            changed = dict(selected); changed[field] = value
            with self.subTest(field=field, value=value), self.assertRaises(ValueError):
                verify.require_operation_owners(owners, journal, frozen, changed)
        later, later_frozen, _ = native_binding_reference(2)
        with self.assertRaises(ValueError): verify.require_operation_owners(owners, later, later_frozen, selected)

    def test_adopted_planning_wrapper_rejects_downgrade_missing_fields_and_native_policy_replacement(self):
        original = planning_wrapper(difficulty=selected_difficulty())
        for field, value in (("version", 1), ("version", 3), ("difficultyRevision", 2),
                             ("difficultyMode", "STATIC"), ("difficultyMode", "LEGACY"),
                             ("difficultyAfterDay", 62), ("difficultyAfterDay", 64), ("totalWorkUnits", 0),
                             ("totalWorkUnits", 2), ("targetEcologyDay", 63), ("growthEnabled", 0), ("growthEnabled", 2)):
            changed = deepcopy(original); changed[field] = value
            with self.subTest(field=field, value=value), self.assertRaises(ValueError): verify.ecology_planning_wrapper(changed)
        for field in ("difficultyRevision", "difficultyMode", "difficultyAfterDay"):
            changed = deepcopy(original); del changed[field]
            with self.subTest(missing=field), self.assertRaises(ValueError): verify.ecology_planning_wrapper(changed)
        changed = planning_wrapper(); changed["difficultyMode"] = "STATIC"
        with self.assertRaises(ValueError): verify.ecology_planning_wrapper(changed)
        changed = deepcopy(original); changed["nativeOwner"] = planning_wrapper()["nativeOwner"]
        with self.assertRaises(ValueError): verify.ecology_planning_wrapper(changed)

    def test_versioned_profile_cannot_replace_a_pending_natural_or_later_profile(self):
        selected = dict(selected_difficulty(), mode="CATACLYSMIC_V1")
        original = planning_wrapper(difficulty=selected)
        verify.ecology_planning_wrapper(original)
        for mode in ("NATURAL_DYNAMIC", "CATACLYSMIC", "CATACLYSMIC_V2"):
            changed = deepcopy(original); changed["difficultyMode"] = mode
            with self.subTest(mode=mode), self.assertRaises(ValueError): verify.ecology_planning_wrapper(changed)
        changed = deepcopy(original); changed["nativeOwner"] = planning_wrapper(difficulty=selected_difficulty())["nativeOwner"]
        with self.assertRaises(ValueError): verify.ecology_planning_wrapper(changed)

    def test_adopted_wrapper_preserves_actual_long_byte_and_byte_array_nbt_types(self):
        original = planning_wrapper(difficulty=selected_difficulty())
        types = {(): 10, ("version",): 3, ("mode",): 8, ("ecologySelected",): 1, ("growthEnabled",): 1,
                 ("baseEcologyDay",): 4, ("targetEcologyDay",): 4, ("totalWorkUnits",): 4,
                 ("nativeOwner",): 10, ("nativeOwner", "schema"): 3, ("nativeOwner", "state"): 7,
                 ("difficultyRevision",): 4, ("difficultyMode",): 8, ("difficultyAfterDay",): 4}
        verify.ecology_planning_wrapper(original, types)
        for field, kind in ((("difficultyRevision",), 3), (("difficultyAfterDay",), 3),
                            (("ecologySelected",), 3), (("nativeOwner", "state"), 9)):
            changed = dict(types); changed[field] = kind
            with self.subTest(field=field), self.assertRaises(ValueError): verify.ecology_planning_wrapper(original, changed)
        changed = deepcopy(original); changed["nativeOwner"]["state"] = list(changed["nativeOwner"]["state"])
        with self.assertRaises(ValueError): verify.ecology_planning_wrapper(changed)

    def test_native_duplicate_xp_or_practice_is_rejected(self):
        for data in (ecology(xp="60"), ecology(practices=2), ecology(day=63, xp="30", practices=1)):
            with self.subTest(data=data[-50:]), self.assertRaises(ValueError): verify.NativeEcologyReader(data).parse()

    def test_native_incomplete_or_physical_owner_and_trailing_data_rejected(self):
        for data in (ecology(cursor=1), ecology(active=1), ecology(trailing=b"extra"), ecology()[:-1]):
            with self.subTest(size=len(data)), self.assertRaises(ValueError): verify.NativeEcologyReader(data).parse()

    def test_only_original_solar_fields_can_change_during_recovery(self):
        before = {"Data": {"Time": 1, "DayTime": 17999, "neoDayTimeFraction": 0.0, "neoDayTimePerTick": 0.2,
                           "LastPlayed": 100, "UnrelatedOwner": {"amount": 8}}}
        after = deepcopy(before); after["Data"]["DayTime"] = 18022
        verify.compare_non_solar(before, after)
        for field in ("Time", "LastPlayed"):
            changed = deepcopy(after); changed["Data"][field] += 1
            with self.subTest(field=field), self.assertRaises(ValueError): verify.compare_non_solar(before, changed)
        after["Data"]["UnrelatedOwner"]["amount"] = 9
        with self.assertRaises(ValueError): verify.compare_non_solar(before, after)

    def test_prelaunch_metadata_allows_only_native_last_played(self):
        before = {"Data": {"Time": 1, "DayTime": 18022, "LastPlayed": 100}}
        after = deepcopy(before); after["Data"]["LastPlayed"] = 101
        verify.compare_without_last_played(before, after)
        after["Data"]["DayTime"] += 1
        with self.assertRaises(ValueError): verify.compare_without_last_played(before, after)

    def test_numeric_tag_types_cannot_be_forged_as_matching_python_numbers(self):
        data = checkpoint()
        types = {("revision",): 4, ("configuration_revision",): 4, ("journal", "seed"): 4,
                 ("journal", "sequence"): 4, ("departure", "monster_growth"): 1, ("departure", "native_game_time"): 4}
        verify.gameplay(data, types)
        types["departure", "monster_growth"] = 3
        with self.assertRaises(ValueError): verify.gameplay(data, types)

    def test_digest_matches_an_original_native_dedicated_solar_reference(self):
        # Recorded from the genuine JVM's original native solar owner, not this
        # Python encoder. The reference fixes primitive types and float bits.
        root, _, _ = protected_fixture()
        self.assertEqual(verify.solar_digest(root), "f507c4b7e41de4a079fe6d17caf43b7cc041efd0e703bb472fa8b7addcf32b74")
        changed = deepcopy(root); changed["Data"]["Time"] += 1
        self.assertNotEqual(verify.solar_digest(changed), verify.solar_digest(root))

    def test_fourth_fingerprint_normalizes_only_native_solar_and_last_played(self):
        root, types, inventory = protected_fixture(); original = verify.protection_fingerprint(root, types, inventory)
        changed = deepcopy(root)
        for field in ("DayTime", "neoDayTimeFraction", "neoDayTimePerTick", "LastPlayed"): changed["Data"][field] += 1
        self.assertEqual(verify.protection_fingerprint(changed, types, inventory), original)
        changed["Data"]["Time"] += 1
        self.assertNotEqual(verify.protection_fingerprint(changed, types, inventory), original)
        changed = deepcopy(root); changed["Data"]["UnrelatedOwner"]["amount"] += 1
        self.assertNotEqual(verify.protection_fingerprint(changed, types, inventory), original)

    def test_fourth_fingerprint_binds_original_protected_bytes_and_directory(self):
        root, types, inventory = protected_fixture(); original = verify.protection_fingerprint(root, types, inventory)
        changed = deepcopy(inventory); del changed["files"]["raids.dat"]
        self.assertNotEqual(verify.protection_fingerprint(root, types, changed), original)
        changed = deepcopy(inventory); changed["files"]["hunter_society.dat"] = "f" * 64
        self.assertNotEqual(verify.protection_fingerprint(root, types, changed), original)
        changed = deepcopy(inventory); changed["player_directory"] = False
        self.assertNotEqual(verify.protection_fingerprint(root, types, changed), original)
        changed = deepcopy(inventory); changed["files"]["huntersgates_living_time.dat"] = "f" * 64
        with self.assertRaises(ValueError): verify.protection_fingerprint(root, types, changed)

    def test_native_digest_preserves_tag_types_and_canonicalizes_compound_order(self):
        a = {"a": 1, "b": "original"}; b = {"b": "original", "a": 1}
        types = {(): 10, ("a",): 3, ("b",): 8}
        self.assertEqual(verify.native_digest(a, types), verify.native_digest(b, types))
        changed = dict(types); changed["a",] = 4
        self.assertNotEqual(verify.native_digest(a, types), verify.native_digest(a, changed))

    def test_native_digest_refuses_undisclosed_hash_tree_buckets(self):
        names = ["".join("BB" if mask >> bit & 1 else "Aa" for bit in range(4)) for mask in range(16)]
        root = {name: 1 for name in names}; types = {(): 10, **{(name,): 3 for name in names}}
        with self.assertRaises(ValueError): verify.native_digest(root, types)


if __name__ == "__main__": unittest.main()
