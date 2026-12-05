import copy
from pathlib import Path
import sys
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_scouting as reader


def uid(value):
    return str(uuid.UUID(int=0xABCD0000000000000000000000000000 + value))


def source():
    receipt = dict(hunter=uid(1), body=uid(2), gate=uid(3), cycle=1, previous_work_cycle=-1,
                   work_days_before=0, work_days_after=1, observed_tick=20, policy_revision=1,
                   country=0, threat=1)
    receipt["event"] = reader.event(receipt)
    return dict(schema=1, rule=reader.RULE, hunter=uid(1), gates=[uid(3)], latest=receipt)


def evolution():
    return dict(schema=1, curve="native-quadratic-continuation-v1", level="1", xp="0",
                fractional_xp=0, efficiency_permille=1050)


class OriginalScoutingReaderControls(unittest.TestCase):
    def test_original_portal_factory_has_native_c_rank(self):
        self.assertEqual(reader.fixture_gate_threat(dict(id="sololeveling:portal_1", NeoForgeData={})), 3)
        for gate in [dict(id="sololeveling:portal", NeoForgeData={}),
                     dict(id="sololeveling:portal_1"),
                     dict(id="sololeveling:portal_1", NeoForgeData={"slr_procedural_rank": "E"}),
                     dict(id="sololeveling:portal_1", NeoForgeData={"unreviewed_rank": 3})]:
            with self.subTest(gate=gate), self.assertRaises(ValueError):
                reader.fixture_gate_threat(gate)

    def rejected(self, mutate):
        value = source()
        mutate(value)
        with self.assertRaises((ValueError, AssertionError, TypeError, KeyError)):
            reader.validate_surveys(value)

    def test_original_shape_and_event(self):
        value = source()
        reader.validate_surveys(value)
        self.assertEqual(reader.event(value["latest"]), value["latest"]["event"])

    def test_unknown_schema_rule_and_fields(self):
        for key, value in [("schema", 2), ("schema", True), ("rule", "guessed"), ("reward", 4)]:
            with self.subTest(key=key, value=value):
                self.rejected(lambda s: s.__setitem__(key, value))

    def test_every_receipt_field_is_required(self):
        for key in reader.FIELDS + ("event",):
            with self.subTest(key=key):
                self.rejected(lambda s: s["latest"].pop(key))

    def test_canonical_identities_and_no_foreign_owner(self):
        for mutate in [lambda s: s.__setitem__("hunter", uid(1).upper()),
                       lambda s: s.__setitem__("hunter", uid(9)),
                       lambda s: s["gates"].__setitem__(0, uid(3).upper()),
                       lambda s: s["latest"].__setitem__("body", "1-2-3-4-5")]:
            self.rejected(mutate)

    def test_duplicate_missing_and_oversized_gate_lists(self):
        for gates in [[], [uid(3), uid(3)], [uid(4)], [uid(i) for i in range(3, 260)]]:
            self.rejected(lambda s: s.__setitem__("gates", gates))

    def test_invalid_native_country_boundary_has_its_own_event(self):
        for country in [-1, 32, 2**31 - 1]:
            def mutate(s):
                s["latest"]["country"] = country
                s["latest"]["event"] = reader.event(s["latest"])
            self.rejected(mutate)

    def test_native_work_and_clock_envelope(self):
        for key, value in [("cycle", -1), ("previous_work_cycle", 1), ("previous_work_cycle", -2),
                           ("work_days_before", -1), ("work_days_after", 0), ("work_days_after", 2),
                           ("observed_tick", -1), ("policy_revision", 0), ("threat", 0), ("threat", 10)]:
            def mutate(s):
                s["latest"][key] = value
                s["latest"]["event"] = reader.event(s["latest"])
            with self.subTest(key=key, value=value):
                self.rejected(mutate)

    def test_native_work_counter_saturates_without_rewriting_cycle(self):
        value = source()
        value["latest"].update(work_days_before=2**31 - 1, work_days_after=2**31 - 1,
                               cycle=2**31, previous_work_cycle=2**31 - 1)
        value["latest"]["event"] = reader.event(value["latest"])
        reader.validate_surveys(value)

    def test_boolean_and_float_values_do_not_impersonate_native_integers(self):
        for key in reader.LONGS | reader.INTS:
            for value in [True, 1.0]:
                def mutate(s):
                    s["latest"][key] = value
                    s["latest"]["event"] = reader.event(s["latest"])
                with self.subTest(key=key, value=value):
                    self.rejected(mutate)

    def test_source_event_cannot_be_reassigned(self):
        self.rejected(lambda s: s["latest"].__setitem__("event", uid(99)))

    def test_full_retained_identity_capacity(self):
        value = source()
        value["gates"] = [uid(i) for i in range(3, 259)]
        value["latest"].update(cycle=256, previous_work_cycle=255, work_days_before=255, work_days_after=256)
        value["latest"]["event"] = reader.event(value["latest"])
        reader.validate_surveys(value)

    def test_original_continuation_numbers_remain_exact_and_normalized(self):
        self.assertEqual(reader.progress(evolution()), (1, 0, 0))
        for key, value in [("level", "01"), ("level", "0"), ("xp", "137"), ("xp", "1.0"),
                           ("xp", "1e2"), ("fractional_xp", 1000), ("schema", 6)]:
            state = evolution(); state[key] = value
            with self.subTest(key=key, value=value), self.assertRaises(ValueError):
                reader.progress(state)

    def test_native_four_xp_uses_original_efficiency_and_fraction(self):
        state = evolution()
        self.assertEqual(reader.award(state, True), (1, 4, 200))
        state.update(xp="4", fractional_xp=200)
        self.assertEqual(reader.award(state, True), (1, 8, 400))
        self.assertEqual(reader.award(state, False), (1, 4, 200))

    def test_native_level_boundary_is_recomputed(self):
        state = evolution(); state.update(xp="135", fractional_xp=900)
        self.assertEqual(reader.award(state, True), (2, 3, 100))


if __name__ == "__main__":
    unittest.main()
