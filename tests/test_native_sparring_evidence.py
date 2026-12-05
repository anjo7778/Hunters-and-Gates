"""Synthetic reader counterexamples only; these do not create native acceptance."""
from copy import deepcopy
import hashlib
import gzip
import json
import os
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch
import uuid

ROOT = Path(__file__).resolve().parents[1]
REPOSITORY = Path(os.environ.get("SPARRING_EVIDENCE_REPOSITORY", ROOT))
sys.path[:0] = [str(ROOT / "tools"), str(REPOSITORY / "tools")]
import verify_native_sparring as evidence
from verify_native_sparring import (
    CASES, CATALOGUE, LONG_MAX, OriginalOwners, View, admitted, bind_terminal_source, efficiency, fbits, growth, initial_rates, native_providers, native_xml,
    payment, receipt, required_sources, source_event, terminal_observation, training_xp, useful_hit,
)


def tagged(kind, value): return kind, value
def text(value): return tagged(8, value)
def number(value): return tagged(4, value)
def integer(value): return tagged(3, value)
def flag(value): return tagged(1, int(value))
def real(value): return tagged(5, float(value))
def uid(high, low): return str(uuid.UUID(int=(high << 64) | low))
def native_id(value): return tagged(11, struct.unpack(">iiii", uuid.UUID(value).bytes))


def build(spec):
    types = {}
    def walk(value, path):
        if isinstance(value, dict):
            types[path] = 10
            return {key: walk(v, path + (key,)) for key, v in value.items()}
        if isinstance(value, list):
            types[path] = 9
            return [walk(v, path + (str(i),)) for i, v in enumerate(value)]
        kind, result = value; types[path] = kind; return result
    result = walk(spec, ())
    return result, types


def view(spec):
    data, types = build(spec); return View(data, types)


def receipt_spec():
    def use(high, technique, paid, hit, before, after):
        return {"cast": text(uid(high, 10)), "ability": text(technique), "paid_tick": number(paid), "hit_tick": number(hit),
                "fatigue": integer(19), "power_revision": number(7), "health_before": real(before), "health_after": real(after)}
    result = {"rule": text("native-fire-sparring-v1"), "event": text(uid(99, 1)), "discipline": text("ARCANE"),
              "hunter": text(uid(1, 11)), "opponent": text(uid(2, 22)), "body": text(uid(3, 33)), "opponent_body": text(uid(4, 44)),
              "session": text(uid(5, 55)), "opponent_session": text(uid(6, 66)), "tournament": text(uid(7, 10)), "match": text(uid(8, 10)),
              "cycle": number(10), "started_tick": number(100), "completed_tick": number(280), "outcome": text("RING_OUT"),
              "winner": text(uid(1, 11)), "evolution_revision": number(2), "catalogue_sha256": text("0123456789abcdef" * 4),
              "uses": [use(9, "fire_1", 105, 110, 100, 97), use(10, "fire_2", 225, 245, 95, 93)],
              "opponent_uses": [use(11, "fire_1", 106, 111, 100, 97), use(12, "fire_2", 226, 246, 95, 93)]}
    data, _ = build(result); result["event"] = text(source_event(data)); return result


def original_growth_spec():
    hunter = uid(1, 11)
    value = {"schema": integer(2), "hunter_id": text(hunter), "native_mastery_potential": integer(100),
             "curve": {"id": text("native-society-v1"), "max_award": number(100_000),
                       "thresholds": {rank: number(amount) for rank, amount in
                                      (("E", 80), ("D", 160), ("C", 320), ("B", 640), ("A", 1280),
                                       ("S", 2560), ("SS", 5120), ("SSS", 10240), ("EX", 20480))}},
             "evolution": {"schema": integer(1), "curve": text("native-quadratic-continuation-v1"),
                           "level": text("35"), "xp": text("0"), "fractional_xp": integer(0),
                           "efficiency_permille": integer(1250), "initial_native_level": integer(35),
                           "initial_awakening_power": number(100), "initial_power_ceiling": number(500),
                           "initial_combat_power": number(103)}}
    value.update({key: text("E") for key in ("awakening", "current", "unlocked", "potential", "registered")})
    value.update({key: number(0) for key in ("training", "base_awakening_power", "base_power_ceiling",
                                           "training_sessions", "raids", "wins", "sequence", "last_evaluation_cycle")})
    return {"hunterId": native_id(hunter), "huntersgates_growth": value}


class SparringEvidenceControls(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        raw = (REPOSITORY / CATALOGUE).read_bytes(); cls.catalogue_sha = hashlib.sha256(raw).hexdigest()
        cls.catalogue = {r["id"]: r for r in json.loads(raw)["abilities"]}

    def rejected_receipt(self, mutate, pattern="."):
        spec = receipt_spec(); mutate(spec)
        with self.assertRaisesRegex(ValueError, pattern): receipt(view(spec))

    def test_complete_original_human_curve_and_terminal_human_rank(self):
        for rank in ("E", "D", "C", "B", "A", "S", "SS", "SSS", "EX", "X"):
            spec = original_growth_spec()
            for key in ("awakening", "current", "unlocked", "potential", "registered"):
                spec["huntersgates_growth"][key] = text(rank)
            result = growth(view(spec))
            self.assertEqual(result.value["current"], rank)
            self.assertEqual(len(result.value["curve"]["thresholds"]), 9)

    def test_missing_upper_original_thresholds_are_not_silently_omitted(self):
        for rank in ("SS", "SSS", "EX"):
            spec = original_growth_spec(); del spec["huntersgates_growth"]["curve"]["thresholds"][rank]
            with self.assertRaises(ValueError): growth(view(spec))

    def test_terminal_rank_has_no_next_threshold_and_unknown_ranks_are_rejected(self):
        for rank in ("X", "GOD"):
            spec = original_growth_spec(); spec["huntersgates_growth"]["curve"]["thresholds"][rank] = number(40960)
            with self.assertRaises(ValueError): growth(view(spec))
        spec = original_growth_spec(); spec["huntersgates_growth"]["current"] = text("GOD")
        with self.assertRaisesRegex(ValueError, "human rank"): growth(view(spec))

    def test_native_threshold_values_and_long_types_are_exact(self):
        for changed in (number(20481), number(0), integer(20480), tagged(6, 20480.0)):
            spec = original_growth_spec(); spec["huntersgates_growth"]["curve"]["thresholds"]["EX"] = changed
            with self.assertRaises(ValueError): growth(view(spec))

    def test_native_award_bound_and_curve_identity_are_original(self):
        for changed in (number(100001), number(0), integer(100000)):
            spec = original_growth_spec(); spec["huntersgates_growth"]["curve"]["max_award"] = changed
            with self.assertRaises(ValueError): growth(view(spec))
        spec = original_growth_spec(); spec["huntersgates_growth"]["curve"]["id"] = text("native-society-v2")
        with self.assertRaisesRegex(ValueError, "native curve"): growth(view(spec))

    def test_actual_saved_service_byte_array_can_exceed_generic_numeric_array_count(self):
        payload = bytes(range(256)) * 6170  # A native service-sized array, including signed-byte bit patterns.
        raw = b"\x0a\x00\x00\x07\x00\x04life" + struct.pack(">i", len(payload)) + payload + b"\x00"
        parser = OriginalOwners(gzip.compress(raw)); result = parser.root()
        self.assertEqual(result["life"], payload)
        self.assertEqual(parser.types[("life",)], 7)
        self.assertEqual(hashlib.sha256(result["life"]).digest(), hashlib.sha256(payload).digest())

    def test_saved_service_array_rejects_negative_truncated_and_oversized_lengths(self):
        for declared, payload in ((-1, b""), (9, b"123"), (16 * 1024 * 1024 + 1, b"")):
            raw = b"\x0a\x00\x00\x07\x00\x04life" + struct.pack(">i", declared) + payload + b"\x00"
            with self.assertRaisesRegex(ValueError, "byte array bounds"):
                OriginalOwners(gzip.compress(raw)).root()

    def test_saved_service_array_does_not_relax_other_types_or_gzip_framing(self):
        raw = b"\x0a\x00\x00\x0b\x00\x04life" + struct.pack(">i", 1_000_001) + b"\x00"
        with self.assertRaisesRegex(ValueError, "array bounds"):
            OriginalOwners(gzip.compress(raw)).root()
        framed = gzip.compress(b"\x0a\x00\x00\x00")
        with self.assertRaisesRegex(ValueError, "concatenated"):
            OriginalOwners(framed + framed).root()

    def test_valid_explicit_reciprocal_source(self):
        result = receipt(view(receipt_spec()))
        self.assertEqual([u["ability"] for u in result["uses"]], ["fire_1", "fire_2"])
        self.assertEqual(len({u["cast"] for u in result["uses"] + result["opponent_uses"]}), 4)

    def test_exact_types_reject_integer_alias_and_float_cost(self):
        self.rejected_receipt(lambda s: s.update(cycle=integer(10)))
        self.rejected_receipt(lambda s: s["uses"][0].update(fatigue=real(19)))
        self.rejected_receipt(lambda s: s["uses"][0].update(health_before=tagged(6, 100.0)))

    def test_unknown_missing_future_and_wrong_discipline_rejected(self):
        self.rejected_receipt(lambda s: s.update(qualified=flag(True)))
        self.rejected_receipt(lambda s: s.pop("match"))
        self.rejected_receipt(lambda s: s.update(rule=text("native-fire-sparring-v2")))
        self.rejected_receipt(lambda s: s.update(discipline=text("PHYSICAL")))

    def test_noncanonical_or_short_uuid_rejected(self):
        self.rejected_receipt(lambda s: s.update(hunter=text("1-1-1-1-1")))
        self.rejected_receipt(lambda s: s.update(hunter=text("AAAAAAAA-0000-0000-0000-000000000001")))

    def test_self_same_body_and_same_session_rejected(self):
        self.rejected_receipt(lambda s: s.update(opponent=s["hunter"]))
        self.rejected_receipt(lambda s: s.update(opponent_body=s["body"]))
        self.rejected_receipt(lambda s: s.update(opponent_session=s["session"]))

    def test_cancel_disqualification_and_winner_substitution_rejected(self):
        self.rejected_receipt(lambda s: s.update(outcome=text("DISQUALIFICATION")))
        self.rejected_receipt(lambda s: s.update(outcome=text("BYE")))
        self.rejected_receipt(lambda s: s.pop("winner"))
        self.rejected_receipt(lambda s: s.update(winner=text(uid(91, 1))))

    def test_both_distinct_techniques_are_required_for_each_actor(self):
        self.rejected_receipt(lambda s: s["uses"].pop())
        self.rejected_receipt(lambda s: s["opponent_uses"].clear())
        self.rejected_receipt(lambda s: s["uses"][1].update(ability=text("fire_1")))
        self.rejected_receipt(lambda s: s["uses"].reverse())

    def test_reused_one_paid_invocation_rejected(self):
        self.rejected_receipt(lambda s: s["opponent_uses"][0].update(cast=s["uses"][0]["cast"]), "Reused")

    def test_one_tick_early_late_and_stale_paid_use_rejected(self):
        self.rejected_receipt(lambda s: s["uses"][0].update(paid_tick=number(99)))
        self.rejected_receipt(lambda s: s["uses"][0].update(hit_tick=number(104)))
        self.rejected_receipt(lambda s: s["uses"][1].update(hit_tick=number(281)))
        self.rejected_receipt(lambda s: (s.update(completed_tick=number(1800)), s["uses"][1].update(hit_tick=number(1426))))

    def test_zero_absorption_only_partial_lethal_and_nonfinite_loss_rejected(self):
        for after in (100, 99.5, 0, -1, float("nan"), float("inf")):
            self.rejected_receipt(lambda s, after=after: s["uses"][0].update(health_after=real(after)))

    def test_exact_hp_bit_changes_source_uuid(self):
        data, _ = build(receipt_spec()); previous = source_event(data)
        data["uses"][0]["health_before"] = struct.unpack(">f", struct.pack(">i", fbits(100.0) + 1))[0]
        self.assertNotEqual(previous, source_event(data))
        self.rejected_receipt(lambda s: s["uses"][0].update(health_before=real(data["uses"][0]["health_before"])), "identity mismatch")

    def test_short_long_and_backward_duration_rejected(self):
        for completed in (139, 99, 72101):
            self.rejected_receipt(lambda s, completed=completed: s.update(completed_tick=number(completed)))

    def test_invalid_revision_and_unsigned_cost_coercion_rejected(self):
        self.rejected_receipt(lambda s: s.update(evolution_revision=number(0)))
        for paid in (0, -1, 101): self.rejected_receipt(lambda s, paid=paid: s["uses"][0].update(fatigue=integer(paid)))

    def terminal_inputs(self, completed_cycle=11):
        spec = receipt_spec(); spec["cycle"] = number(completed_cycle)
        data, _ = build(spec); spec["event"] = text(source_event(data)); source = receipt(view(spec))
        admission = {"event": source["tournament"], "match": source["match"], "started_tick": 100,
                     "cycle": 10, "evolution_revision": 2, "first": source["hunter"], "second": source["opponent"],
                     "rules": {"kind": "TRAINING", "format": "INDIVIDUAL", "recoveryTicks": 400},
                     "arena": {"dimension": "minecraft:overworld", "x": 10, "y": 64, "z": 20, "radius": 10}}
        native_match = {"id": source["match"], "round": 0, "slot": 0, "first": source["hunter"], "second": source["opponent"],
                        "winner": source["winner"], "outcome": "RING_OUT", "resolvedTick": 280, "contested": True}
        original = {"schema": 2, "enabled": True, "events": [{"id": source["tournament"], "status": "FINISHED", "closedTick": 280,
                    "rules": deepcopy(admission["rules"]), "arena": deepcopy(admission["arena"]), "matches": [native_match]}]}
        observed = {"event": native_id(source["tournament"]), "match": native_id(source["match"]),
                    "resolved_tick": number(280), "observed_tick": number(280), "cycle": number(completed_cycle),
                    "tournament": text(json.dumps(original))}
        return source, admission, observed

    def terminal(self, admission, observed):
        return terminal_observation(view(observed), admission, {admission["first"], admission["second"]})

    def test_original_terminal_cycle_can_advance_during_a_real_bout(self):
        for cycle in (10, 11):
            source, admission, observed = self.terminal_inputs(cycle)
            terminal = self.terminal(admission, observed); bind_terminal_source(source, admission, terminal)
            self.assertEqual(terminal["cycle"], cycle)
            self.assertEqual(terminal["original_match"]["resolvedTick"], source["completed_tick"])

    def test_coherent_receipt_cannot_borrow_admission_or_a_later_cycle(self):
        _, admission, observed = self.terminal_inputs(11); terminal = self.terminal(admission, observed)
        for cycle in (10, 12):
            forged, _, _ = self.terminal_inputs(cycle)  # Includes a valid recomputed source UUID.
            with self.assertRaisesRegex(ValueError, "terminal owner"):
                bind_terminal_source(forged, admission, terminal)

    def test_terminal_observation_requires_actual_same_callback_tick(self):
        for key, changed in (("observed_tick", 281), ("resolved_tick", 279), ("resolved_tick", 139), ("resolved_tick", 72101)):
            _, admission, observed = self.terminal_inputs(); observed[key] = number(changed)
            with self.assertRaisesRegex(ValueError, "terminal identity, clock or cycle"):
                self.terminal(admission, observed)

    def test_original_terminal_cycle_must_not_precede_admission(self):
        _, admission, observed = self.terminal_inputs(); observed["cycle"] = number(9)
        with self.assertRaisesRegex(ValueError, "terminal identity, clock or cycle"):
            self.terminal(admission, observed)

    def test_terminal_observation_does_not_coerce_nbt_types_or_unknown_fields(self):
        for key in ("resolved_tick", "observed_tick", "cycle"):
            _, admission, observed = self.terminal_inputs(); observed[key] = integer(observed[key][1])
            with self.assertRaisesRegex(ValueError, "NBT type"):
                self.terminal(admission, observed)
        _, admission, observed = self.terminal_inputs(); observed["result"] = flag(True)
        with self.assertRaises(ValueError): self.terminal(admission, observed)

    def test_terminal_observation_requires_exact_original_event_and_match(self):
        for key in ("event", "match"):
            _, admission, observed = self.terminal_inputs(); observed[key] = native_id(uid(70, 17))
            with self.assertRaisesRegex(ValueError, "terminal identity, clock or cycle"):
                self.terminal(admission, observed)
        _, admission, observed = self.terminal_inputs()
        original = json.loads(observed["tournament"][1]); original["events"][0]["matches"][0]["id"] = uid(70, 18)
        observed["tournament"] = text(json.dumps(original))
        with self.assertRaisesRegex(ValueError, "resolved match"): self.terminal(admission, observed)

    def test_terminal_original_rules_and_outcome_cannot_be_replaced(self):
        mutations = (
            lambda event: event.update(status="RUNNING"),
            lambda event: event["rules"].update(kind="RANKED"),
            lambda event: event["arena"].update(radius=11),
            lambda event: event.update(closedTick=281),
            lambda event: event["matches"][0].update(resolvedTick=281),
            lambda event: event["matches"][0].update(contested=False),
            lambda event: event["matches"][0].update(outcome="DISQUALIFICATION"),
            lambda event: event["matches"][0].update(winner=uid(70, 19)),
            lambda event: event["matches"][0].update(first=uid(70, 20)),
        )
        for mutate in mutations:
            _, admission, observed = self.terminal_inputs(); original = json.loads(observed["tournament"][1])
            mutate(original["events"][0]); observed["tournament"] = text(json.dumps(original))
            with self.assertRaisesRegex(ValueError, "contested terminal match"):
                self.terminal(admission, observed)

    def test_coherent_receipt_time_outcome_or_policy_cannot_replace_original_terminal(self):
        _, admission, observed = self.terminal_inputs(); terminal = self.terminal(admission, observed)
        for key, changed in (("completed_tick", number(281)), ("outcome", text("KNOCKOUT")),
                             ("evolution_revision", number(3)), ("winner", text(uid(2, 22)))):
            spec = receipt_spec(); spec["cycle"] = number(11); spec[key] = changed
            data, _ = build(spec); spec["event"] = text(source_event(data)); forged = receipt(view(spec))
            with self.assertRaisesRegex(ValueError, "terminal owner"):
                bind_terminal_source(forged, admission, terminal)

    def cast_inputs(self):
        actor, hunter, cast, session = uid(3, 33), uid(1, 11), uid(9, 10), uid(5, 55)
        ability, tick = "fire_1", 105
        def profile(fatigue, skills, ready):
            return {"hunterId": native_id(hunter), "rank": text("E"), "level": integer(35), "combatFatigue": integer(fatigue),
                    "combatSkillsUsed": number(skills), "combatMajorSkillsUsed": number(0),
                    "huntersgates_powers": {"hunter_id": text(hunter), "global_ready_at": number(ready), "ready_at": {ability: number(205)}}}
        def physical(fatigue, ready):
            return {"UUID": native_id(actor), "Health": real(100), "NeoForgeData": {"hs_ai_fatigue": integer(fatigue), "hs_ai_global_ready": number(ready)}}
        invocation = {"ability": text(ability), "game_time": number(tick), "round": integer(0), "body_before": physical(7, 100),
                      "profile_before": profile(7, 3, 100), "exact_native_owner": flag(True), "cast": native_id(cast), "returned": flag(True),
                      "body_after": physical(26, 211), "profile_after": profile(26, 4, 211)}
        paid = {"cast": native_id(cast), "actor": native_id(actor), "session": native_id(session), "ability": text(ability),
                "holder": text("NATIVE_HUNTER:" + hunter), "kind": text("MANAGED_FATIGUE"), "paid": integer(19), "tick": number(tick),
                "revision": number(7), "catalogue_sha256": text(self.catalogue_sha), "borrowed": flag(False), "round": integer(0),
                "native_body_after": deepcopy(invocation["body_after"]), "native_profile_after": deepcopy(invocation["profile_after"])}
        return paid, invocation, {actor: hunter}

    def verify_payment(self, paid, invocation, bodies):
        return payment(view(paid), view(invocation), self.catalogue, self.catalogue_sha, bodies)

    def test_original_fatigue_quote_and_deadlines_recomputed(self):
        paid, invocation, bodies = self.cast_inputs()
        result = self.verify_payment(paid, invocation, bodies)
        self.assertEqual(result["paid"], 19)

    def test_coherent_unsupported_reprice_does_not_replace_native_quote(self):
        paid, invocation, bodies = self.cast_inputs(); paid["paid"] = integer(20)
        for obj in (paid["native_body_after"], invocation["body_after"]): obj["NeoForgeData"]["hs_ai_fatigue"] = integer(27)
        for obj in (paid["native_profile_after"], invocation["profile_after"]): obj["combatFatigue"] = integer(27)
        with self.assertRaisesRegex(ValueError, "quote/debit"): self.verify_payment(paid, invocation, bodies)

    def test_equal_resources_and_missing_positive_cost_rejected(self):
        for amount in (0, -1):
            paid, invocation, bodies = self.cast_inputs(); paid["paid"] = integer(amount)
            with self.assertRaises(ValueError): self.verify_payment(paid, invocation, bodies)
        paid, invocation, bodies = self.cast_inputs(); invocation["body_after"] = deepcopy(invocation["body_before"])
        with self.assertRaisesRegex(ValueError, "quote/debit"): self.verify_payment(paid, invocation, bodies)

    def test_original_global_and_ability_deadlines_are_independent(self):
        paid, invocation, bodies = self.cast_inputs()
        invocation["body_after"]["NeoForgeData"]["hs_ai_global_ready"] = number(210)
        with self.assertRaisesRegex(ValueError, "global"): self.verify_payment(paid, invocation, bodies)
        paid, invocation, bodies = self.cast_inputs()
        invocation["profile_after"]["huntersgates_powers"]["ready_at"]["fire_1"] = number(206)
        with self.assertRaisesRegex(ValueError, "deadline"): self.verify_payment(paid, invocation, bodies)

    def test_wrong_holder_borrowed_older_tick_or_round_rejected(self):
        for key, value in (("holder", text("ENTITY_HUNTER:" + uid(1, 11))), ("borrowed", flag(True)), ("tick", number(106)), ("round", integer(1))):
            paid, invocation, bodies = self.cast_inputs(); paid[key] = value
            with self.assertRaises(ValueError): self.verify_payment(paid, invocation, bodies)

    def test_original_native_uuid_cannot_be_an_integer_list(self):
        paid, invocation, bodies = self.cast_inputs()
        paid["actor"] = [integer(v) for v in paid["actor"][1]]
        with self.assertRaisesRegex(ValueError, "NBT type"): self.verify_payment(paid, invocation, bodies)

    def test_returned_false_or_unbound_native_owner_rejected(self):
        for key in ("returned", "exact_native_owner"):
            paid, invocation, bodies = self.cast_inputs(); invocation[key] = flag(False)
            with self.assertRaises(ValueError): self.verify_payment(paid, invocation, bodies)

    def test_original_counter_and_receipt_owner_snapshot_substitution_rejected(self):
        paid, invocation, bodies = self.cast_inputs(); invocation["profile_after"]["combatSkillsUsed"] = number(3)
        with self.assertRaisesRegex(ValueError, "counters"): self.verify_payment(paid, invocation, bodies)
        paid, invocation, bodies = self.cast_inputs(); paid["native_profile_after"]["combatFatigue"] = integer(25)
        with self.assertRaisesRegex(ValueError, "snapshots"): self.verify_payment(paid, invocation, bodies)

    def hit_inputs(self):
        use = receipt(view(receipt_spec()))["uses"][0]
        paid_spec, cast, bodies = self.cast_inputs(); paid = self.verify_payment(paid_spec, cast, bodies)
        actor, target = uid(3, 33), uid(4, 44)
        def physical(health): return {"UUID": native_id(target), "Health": real(health), "NeoForgeData": {}}
        row = {"game_time": number(110), "actor": native_id(actor), "target": native_id(target), "ability": text("fire_1"),
               "operator": text("PROJECTILE"), "input": real(6), "cast": native_id(use["cast"]), "target_before": physical(100),
               "returned": flag(True), "target_after": physical(97),
               "actual_hp_writes": [{"before": real(100), "after": real(97), "source_actor": native_id(actor), "game_time": number(110)}]}
        return row, use, paid, actor, target

    def verify_hit(self, values):
        row, use, paid, actor, target = values
        return useful_hit(view(row), use, paid, actor, target, self.catalogue)

    def test_actual_paid_hp_write_requires_original_target_snapshots(self):
        values = self.hit_inputs(); self.assertEqual(self.verify_hit(values)["actual_hp_loss"], 3)
        values[0]["target_before"]["Health"] = real(99)
        with self.assertRaisesRegex(ValueError, "Original target before"): self.verify_hit(values)

    def test_no_or_duplicate_native_hp_write_rejected(self):
        for empty in (True, False):
            values = self.hit_inputs()
            if empty: values[0]["actual_hp_writes"].clear()
            else: values[0]["actual_hp_writes"].append(deepcopy(values[0]["actual_hp_writes"][0]))
            with self.assertRaises(ValueError): self.verify_hit(values)

    def test_unpaid_foreign_source_or_untyped_hit_rejected(self):
        for key, replacement in (("source_actor", native_id(uid(5, 50))), ("game_time", number(111))):
            values = self.hit_inputs(); values[0]["actual_hp_writes"][0][key] = replacement
            with self.assertRaisesRegex(ValueError, "HP write"): self.verify_hit(values)
        values = self.hit_inputs(); values[0]["operator"] = text("DAMAGE")
        with self.assertRaisesRegex(ValueError, "operator"): self.verify_hit(values)

    def test_zero_input_cannot_be_promoted_to_a_paid_use(self):
        values = self.hit_inputs(); values[0]["input"] = real(0)
        with self.assertRaises(ValueError): self.verify_hit(values)

    def test_existing_efficiency_long_boundary_preserves_projection(self):
        self.assertEqual(efficiency(1250, 1000, 0), 1250)
        self.assertEqual(efficiency(1250, 1000, 1), 1251)
        self.assertEqual(efficiency(1250, 1000, LONG_MAX), 10_000)
        with self.assertRaises(ValueError): efficiency(1250, 1000, LONG_MAX + 1)

    def test_identity_rates_are_bounded_original_steps(self):
        rates = initial_rates(uid(1, 11)); self.assertEqual(set(rates), {"PHYSICAL", "WEAPON_TECHNIQUE", "ARCANE", "HEALING"})
        self.assertTrue(all(850 <= v <= 1150 and (v - 850) % 10 == 0 for v in rates.values()))
        self.assertNotEqual(rates, initial_rates(uid(2, 22)))

    def test_original_seeded_lesson_is_repeatable_and_not_exported_xp(self):
        results = [training_xp(uid(1, 11), uid(2, 22), c) for c in range(100)]
        self.assertTrue(all(28 <= v <= 48 for v in results)); self.assertGreater(len(set(results)), 10)
        self.assertEqual(results, [training_xp(uid(1, 11), uid(2, 22), c) for c in range(100)])
        with self.assertRaises(ValueError): training_xp(uid(1, 11), uid(2, 22), -1)

    def test_original_xml_requires_all_selected_real_cases(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "original.xml"
            path.write_text('<testsuite>' + ''.join(f'<testcase name="nativesocietysparringgametests.{n.lower()}" time="0.2"/>' for n in CASES.values()) + '</testsuite>')
            self.assertEqual(set(native_xml(path, tuple(CASES))["cases"]), set(CASES))
            path.write_text('<testsuite><testcase name="' + CASES['EARNED'] + '" time="0.2"><failure/></testcase></testsuite>')
            with self.assertRaises(ValueError): native_xml(path, ('EARNED',))

    def test_bound_producers_include_actual_observation_hooks_and_original_owners(self):
        paths = required_sources()
        self.assertIn('addon/src/main/java/com/huntersandgates/society/life/LifeService.java', paths)
        self.assertIn('addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeSparringBoutObservationMixin.java', paths)
        self.assertIn('addon/src/main/java/com/huntersandgates/society/NativeSparringReceipt.java', paths)

    def provider_fixture(self):
        temporary = tempfile.TemporaryDirectory(); self.addCleanup(temporary.cleanup)
        repository = Path(temporary.name); location = repository / 'addon/.runtime-libs'; location.mkdir(parents=True)
        # Small synthetic file bytes exercise actual input hashing only, never native execution.
        owners = {}
        for name in ('original-first.jar', 'original-second.jar'):
            path = location / name; path.write_bytes(('synthetic provider hash fixture: ' + name).encode())
            owners[path.relative_to(repository).as_posix()] = hashlib.sha256(path.read_bytes()).hexdigest()
        return repository, owners

    def test_published_capture_without_local_inventory_still_checks_both_original_pins(self):
        repository, owners = self.provider_fixture()
        with patch.object(evidence, 'PROVIDERS', owners):
            result = native_providers({}, repository)
            self.assertEqual(result['pinned_native_provider_sha256'], owners)
            self.assertIsNone(result['native_jar_inventory_count'])
            (repository / next(iter(owners))).write_bytes(b'replaced actual original provider')
            with self.assertRaisesRegex(ValueError, 'pinned native providers changed'):
                native_providers({}, repository)

    def test_complete_local_native_inventory_is_verified_when_present(self):
        repository, owners = self.provider_fixture()
        extra = repository / 'addon/.runtime-libs/another-native.jar'; extra.write_bytes(b'other captured native bytes')
        inventory = {**owners, extra.relative_to(repository).as_posix(): hashlib.sha256(extra.read_bytes()).hexdigest()}
        with patch.object(evidence, 'PROVIDERS', owners):
            result = native_providers({'all_local_native_jars': inventory}, repository)
            self.assertEqual(result['native_jar_inventory_count'], 3)
            extra.write_bytes(b'changed original additional provider')
            with self.assertRaisesRegex(ValueError, 'inventory changed'):
                native_providers({'all_local_native_jars': inventory}, repository)

    def test_optional_native_inventory_cannot_be_null_empty_partial_or_omit_an_owner(self):
        repository, owners = self.provider_fixture()
        for invalid in (None, {}, {next(iter(owners)): next(iter(owners.values()))}):
            with patch.object(evidence, 'PROVIDERS', owners), self.assertRaises(ValueError):
                native_providers({'all_local_native_jars': invalid}, repository)

    def test_added_or_removed_native_jar_cannot_escape_a_retained_complete_inventory(self):
        repository, owners = self.provider_fixture()
        with patch.object(evidence, 'PROVIDERS', owners):
            extra = repository / 'addon/.runtime-libs/added-after-capture.jar'; extra.write_bytes(b'new runtime input')
            with self.assertRaisesRegex(ValueError, 'inventory changed'):
                native_providers({'all_local_native_jars': owners}, repository)
            extra.unlink(); (repository / next(iter(owners))).unlink()
            with self.assertRaises(ValueError):
                native_providers({'all_local_native_jars': owners}, repository)


if __name__ == '__main__': unittest.main()
