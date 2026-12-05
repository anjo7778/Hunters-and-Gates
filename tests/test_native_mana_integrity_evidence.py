"""Reader corruption controls over immutable originals; not new gameplay runs."""
from copy import deepcopy
from fractions import Fraction
import hashlib
import json
import math
import os
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import zlib

ROOT = Path(__file__).resolve().parents[1]
REPOSITORY = Path(os.environ.get("MANA_EVIDENCE_REPOSITORY", ROOT))
sys.path[:0] = [str(ROOT / "tools"), str(REPOSITORY / "tools")]
from verify_native_mana_integrity import (
    ARC, CASES, CATALOGUE, DRAIN, LINK, SIPHON, NativeProof, bits, exact_debit, from_bits,
    native_quote, native_xml, read_catalogue, relative_file, source_bindings, strict_json, verify_proof,
)


class ManaEvidenceControls(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.directory = ROOT / "tests/fixtures/native_mana_integrity"
        cls.provenance = json.loads((cls.directory / "provenance.json").read_text())
        cls.catalogue, cls.catalogue_sha = read_catalogue(REPOSITORY / CATALOGUE)
        assert cls.catalogue_sha == cls.provenance["catalogue_sha256"]
        cls.originals = {}
        for row in cls.provenance["members"]:
            path = cls.directory / row["file"]
            raw = path.read_bytes()
            assert len(raw) == row["bytes"] and hashlib.sha256(raw).hexdigest() == row["sha256"]
            if path.suffix == ".nbt":
                parser = NativeProof(raw); data = parser.root()
                cls.originals[data["journey"]] = (data, parser.types, path.name, raw)
        assert set(cls.originals) == set(CASES)

    def fixture(self, journey="ORDINARY"):
        data, types, _, _ = self.originals[journey]
        return deepcopy(data), types.copy()

    def verify(self, data, types):
        return verify_proof(data, types, self.catalogue, self.catalogue_sha)

    def rejected(self, journey, mutate, pattern=None):
        data, types = self.fixture(journey)
        mutate(data, types)
        with self.assertRaisesRegex(ValueError, pattern or "."):
            self.verify(data, types)

    @staticmethod
    def mana(owner, value):
        owner["mana"] = value; owner["mana_raw_bits"] = bits(value); owner["original_variables"]["MP"] = value

    def test_untouched_native_ordinary_proof(self):
        data, types = self.fixture(); result = self.verify(data, types)
        self.assertEqual(result["actual_native_hits"], 1)
        self.assertEqual([x["paid"] for x in result["paid_events"]], [440])

    def test_untouched_native_limits_and_all_three_real_owner_controls(self):
        data, types = self.fixture("LIMITS"); result = self.verify(data, types)
        self.assertEqual([x["control"] for x in result["in_flight_owner_controls"]], ["MANA", "CAPABILITY", "REGISTRATION"])
        self.assertEqual(result["actual_native_hits"], 4)
        self.assertEqual([x["paid"] for x in result["paid_events"]], [440])

    def test_untouched_native_channels_have_six_pulses_and_actual_upkeep_refusal(self):
        data, types = self.fixture("CHANNELS"); result = self.verify(data, types)
        self.assertEqual(result["original_source_ticks"], 102)
        self.assertEqual(result["channels"][DRAIN]["actual_damage_pulses"], 6)
        self.assertEqual(result["channels"][LINK]["actual_integer_upkeeps"], 1)
        self.assertEqual(result["channels"][DRAIN]["original_ieee_refund_gain"], 549.9999999999964)

    def test_untouched_native_siphon_preserves_both_ordinary_ieee_paths(self):
        data, types = self.fixture("TRANSFER"); result = self.verify(data, types)
        self.assertEqual(result["actual_native_hits"], 2)
        self.assertEqual([x["paid"] for x in result["paid_events"]], [440, 440])

    def test_original_native_xml_has_all_four_successful_cases(self):
        report = native_xml(self.directory / "gametest-results.xml", tuple(CASES))
        self.assertEqual(set(report["cases"]), set(CASES))

    def test_schema_future_and_wrong_primitive_type_are_rejected(self):
        self.rejected("ORDINARY", lambda d, t: d.update(schema=3))
        self.rejected("ORDINARY", lambda d, t: t.update({("schema",): 4}))

    def test_unfinished_native_observation_is_rejected(self):
        self.rejected("ORDINARY", lambda d, t: d.update(completed=0))

    def test_unknown_export_fields_are_rejected(self):
        self.rejected("ORDINARY", lambda d, t: d.update(fixture_expected_payment=440))

    def test_missing_reordered_and_duplicate_operations_are_rejected(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"].pop(1))
        self.rejected("ORDINARY", lambda d, t: d["operations"].reverse())
        self.rejected("ORDINARY", lambda d, t: d["operations"].append(deepcopy(d["operations"][2])))

    def test_original_owner_uuid_cannot_be_encoded_as_a_list(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["after"].update(player=list(d["operations"][2]["after"]["player"])))
        self.rejected("ORDINARY", lambda d, t: t.update({("operations", "2", "after", "player"): 9}))

    def test_raw_finite_original_balance_must_match_observation(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["after"]["original_variables"].update(MP=3560.5))

    def test_original_mp_must_retain_its_native_double_type(self):
        self.rejected("ORDINARY", lambda d, t: t.update({("operations", "2", "after", "original_variables", "MP"): 5}))

    def test_changed_quote_basis_is_rejected(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["before"].update(original_effective_intelligence=101.0))

    def test_changed_native_capacity_is_rejected(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["before"].update(native_maximum=11001.0))

    def test_actual_connected_player_tick_prerequisite_cannot_be_invented(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["before"].update(actual_player_posts=0))
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["before"].update(native_tick_count=0))

    def test_missing_original_regeneration_hold_is_rejected(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["before"]["original_persistent_data"].pop("cd_mana_refresh"))

    def test_synchronous_native_owner_tick_cannot_change(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["after"].update(game_time=d["operations"][2]["after"]["game_time"]+1))

    def test_coherently_repriced_receipt_cannot_replace_original_native_quote(self):
        def alter(d, t):
            row = d["operations"][2]; receipt = row["receipts"][0]
            row["actual_native_quote"] = 441; receipt["paid"] = 441
            self.mana(row["after"], 3559.25)
            receipt.update(native_mana_after=3559.25, native_mana_after_bits=bits(3559.25))
        self.rejected("ORDINARY", alter, "quote|price")

    def test_native_quote_observation_cannot_be_truncated_or_replaced(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2].update(actual_native_quote=439))
        self.rejected("LIMITS", lambda d, t: d["operations"][5].update(actual_narrowed_native_quote=8589934628))

    def test_receipt_cannot_use_another_actor_or_ability(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["receipts"][0].update(actor=d["actual_native_hits"][0]["target"]))
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["receipts"][0].update(ability=SIPHON))

    def test_receipt_cannot_change_the_catalogue_or_payment_kind(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["receipts"][0].update(catalogue="0"*64))
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["receipts"][0].update(payment_kind="MANAGED_FATIGUE"))

    def test_receipt_cannot_claim_same_balance_or_rounded_large_debit(self):
        def no_payment(d, t):
            row = d["operations"][2]; receipt = row["receipts"][0]
            self.mana(row["after"], row["before"]["mana"])
            receipt.update(native_mana_after=row["before"]["mana"], native_mana_after_bits=bits(row["before"]["mana"]))
        self.rejected("ORDINARY", no_payment, "residual")
        with self.assertRaisesRegex(ValueError, "residual"):
            exact_debit(float(2**60), 440, float(2**60)-440)

    def test_duplicate_paid_native_event_is_rejected(self):
        self.rejected("TRANSFER", lambda d, t: d["operations"][1]["receipts"][0].update(event=d["operations"][0]["receipts"][0]["event"]))

    def test_other_cast_session_cannot_lend_a_receipt(self):
        self.rejected("TRANSFER", lambda d, t: d["operations"][1]["receipts"][0].update(session=d["operations"][1]["receipts"][0]["event"]))

    def test_original_cooldown_expiry_must_match_exact_native_clock(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][2]["after"]["original_persistent_data"].update({"cd_huntersgates:"+ARC:d["operations"][2]["game_time"]+99}))
        self.rejected("ORDINARY", lambda d, t: t.update({("operations", "2", "after", "original_persistent_data", "cd_huntersgates:"+ARC): 3}))

    def test_unpaid_refusal_cannot_acquire_original_cooldown(self):
        def alter(d, t):
            d["operations"][0]["after"]["original_persistent_data"]["cd_huntersgates:"+ARC] = d["operations"][0]["game_time"]+100
            t[("operations", "0", "after", "original_persistent_data", "cd_huntersgates:"+ARC)] = 4
        self.rejected("ORDINARY", alter)

    def test_final_capability_roundtrip_cannot_recredit_original_mp(self):
        self.rejected("ORDINARY", lambda d, t: d["original_capability_reopened"].update(MP=4000.25))

    def test_free_path_cannot_borrow_useful_paid_receipt(self):
        self.rejected("ORDINARY", lambda d, t: d["operations"][3]["receipts"].append(deepcopy(d["operations"][2]["receipts"][0])))

    def test_raw_nan_payload_preservation_uses_explicit_long_not_canonical_nbt_nan(self):
        data, types = self.fixture("LIMITS")
        self.assertTrue(math.isnan(data["operations"][2]["before"]["original_variables"]["MP"]))
        self.assertEqual(data["operations"][2]["before"]["mana_raw_bits"], 0x7ff8000000000012)
        self.rejected("LIMITS", lambda d, t: d["operations"][2]["after"].update(mana_raw_bits=0x7ff8000000000013))

    def test_original_invalid_balance_cannot_be_sanitized_silently(self):
        self.rejected("LIMITS", lambda d, t: self.mana(d["operations"][4]["after"], 0.0))

    def test_numeric_refusal_status_cannot_be_missing_or_unbounded(self):
        self.rejected("LIMITS", lambda d, t: d["operations"][0].update(numeric_status=""))
        self.rejected("LIMITS", lambda d, t: d["operations"][0].update(numeric_status="x"*513))

    def test_capability_restoration_flag_does_not_replace_original_values(self):
        def alter(d, t):
            c = d["actual_owner_controls"][1]
            c["original_before"]["Intelligence"] = c["original_after_restoration"]["Intelligence"] = 101.0
            c["replacement_observed"]["Intelligence"] = 101.0
        self.rejected("LIMITS", alter, "substituted")

    def test_actual_owner_controls_cannot_be_missing_reordered_or_retyped(self):
        self.rejected("LIMITS", lambda d, t: d["actual_owner_controls"].pop())
        self.rejected("LIMITS", lambda d, t: d["actual_owner_controls"].reverse())
        self.rejected("LIMITS", lambda d, t: t.update({("actual_owner_controls", "1", "actual_capability_replaced"): 3}))

    def test_observed_invalid_capability_and_registration_cannot_revive(self):
        self.rejected("LIMITS", lambda d, t: d["actual_owner_controls"][1].update(actual_capability_replaced=0))
        self.rejected("LIMITS", lambda d, t: d["actual_owner_controls"][2].update(actual_registration_absent=0))
        self.rejected("LIMITS", lambda d, t: d["actual_owner_controls"][2].update(actual_original_registration_restored=0))

    def test_changed_native_attachment_must_retain_its_valid_replacement_balance(self):
        self.rejected("LIMITS", lambda d, t: d["actual_owner_controls"][1]["replacement_observed"].update(MP=3560.25))

    def test_fresh_later_cast_is_required_after_invalidation(self):
        self.rejected("LIMITS", lambda d, t: d["operations"][-1]["receipts"].clear())

    def test_native_hp_must_match_untouched_target_serializer(self):
        self.rejected("ORDINARY", lambda d, t: d["actual_native_hits"][0]["original_target_after"].update(Health=2000.0))
        self.rejected("ORDINARY", lambda d, t: t.update({("actual_native_hits", "0", "original_target_after", "Health"): 6}))

    def test_coherent_original_hp_change_still_requires_native_float_subtraction(self):
        def alter(d, t):
            h = d["actual_native_hits"][0]; h["health_after"] += 1
            h["original_target_after"]["Health"] = h["health_after"]
        self.rejected("ORDINARY", alter, "HP subtraction")

    def test_unobserved_absorption_cannot_supply_useful_damage(self):
        def alter(d, t):
            h = d["actual_native_hits"][0]; h["absorption_before"] = 4.0
            h["original_target_before"]["AbsorptionAmount"] = 4.0
        self.rejected("ORDINARY", alter, "absorption")

    def test_other_target_or_later_hit_cannot_supply_original_operation(self):
        self.rejected("ORDINARY", lambda d, t: d["actual_native_hits"][0]["original_target_after"].update(UUID=d["actual_final_owners"][0]["player"]))
        self.rejected("ORDINARY", lambda d, t: d["actual_native_hits"][0].update(game_time=d["actual_native_hits"][0]["game_time"]+1))

    def test_actual_hit_must_precede_its_registry_payment(self):
        self.rejected("ORDINARY", lambda d, t: d["actual_native_hits"][0].update(actual_mana_bits=bits(3560.25)))

    def test_source_uuid_cannot_borrow_another_native_controller(self):
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][0]["original_source_before"].update(UUID=d["actual_source_ticks"][-1]["source"]))

    def test_source_age_and_actual_tick_prefix_cannot_skip_or_repeat(self):
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"].pop(2))
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][2].update(age_after=4))
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][2].update(game_time=d["actual_source_ticks"][1]["game_time"]))

    def test_controller_cannot_end_early_or_survive_terminal_refusal(self):
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][2].update(removed=1))
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][-1].update(removed=0))

    def test_whole_channel_budget_is_recomputed_from_actual_native_intelligence(self):
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][9].update(refundBudget=27.0))

    def test_source_confirmed_damage_must_follow_actual_hostile_hp_loss(self):
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][9].update(confirmedDamage=3.0))

    def test_original_refund_entitlement_and_ieee_gain_are_checked_separately(self):
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][9].update(refundedMana=100.0))
        def alter(d, t):
            row = d["actual_source_ticks"][9]; value = row["original_owner_after"]["mana"] + .1
            self.mana(row["original_owner_after"], value); row["mana_after_bits"] = bits(value)
        self.rejected("CHANNELS", alter, "refund addition")

    def test_idle_source_cannot_award_a_refund(self):
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][8].update(refundedMana=1.0))

    def test_original_refund_target_hp_cannot_jump_between_pulses(self):
        def alter(d, t):
            h = d["actual_native_hits"][1]
            for side in ("before", "after"):
                h["health_"+side] -= 1
                h["original_target_"+side]["Health"] = h["health_"+side]
        self.rejected("CHANNELS", alter, "continuity")

    def test_real_upkeep_cannot_keep_the_same_original_balance(self):
        def alter(d, t):
            row = d["actual_source_ticks"][61+20]; value = row["original_owner_before"]["mana"]
            self.mana(row["original_owner_after"], value); row["mana_after_bits"] = bits(value)
        self.rejected("CHANNELS", alter, "residual")

    def test_later_precision_input_cannot_move_to_another_original_age(self):
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][-2].update(controlled_precision_input=1))
        self.rejected("CHANNELS", lambda d, t: d["actual_source_ticks"][-1].update(controlled_precision_input=0))

    def test_precision_refusal_cannot_debit_or_refill_original_native_mp(self):
        def alter(d, t):
            row = d["actual_source_ticks"][-1]; value = math.nextafter(row["original_owner_before"]["mana"], 0.0)
            self.mana(row["original_owner_after"], value); row["mana_after_bits"] = bits(value)
        self.rejected("CHANNELS", alter, "balance")

    def test_final_cleanup_restores_only_observed_preinjection_native_balance(self):
        self.rejected("CHANNELS", lambda d, t: self.mana(d["actual_final_owners"][0], 11000.0))

    def test_original_siphon_cannot_change_donor_or_native_catalogue_amount(self):
        self.rejected("TRANSFER", lambda d, t: d["operations"][0]["donor_after"].update(player=d["operations"][0]["before"]["player"]))
        self.rejected("TRANSFER", lambda d, t: d["operations"][0].update(actual_catalogue_drain=21.0))

    def test_siphon_donor_credit_and_cast_fee_are_distinct_original_writes(self):
        self.rejected("TRANSFER", lambda d, t: self.mana(d["operations"][0]["donor_after"], 400.5))
        self.rejected("TRANSFER", lambda d, t: d["operations"][0]["receipts"][0].update(native_mana_before=4000.25, native_mana_before_bits=bits(4000.25)))

    def test_siphon_cannot_rewrite_fractional_prerequisite_to_hide_ordinary_rounding(self):
        self.rejected("TRANSFER", lambda d, t: self.mana(d["operations"][1]["before"], 500.0))

    def test_siphon_actual_hit_follows_transfer_and_precedes_cast_debit(self):
        self.rejected("TRANSFER", lambda d, t: d["actual_native_hits"][0].update(actual_mana_bits=bits(4000.25)))

    def test_native_decoder_rejects_concatenated_gzip_and_trailing_nbt(self):
        raw = self.originals["ORDINARY"][3]
        with self.assertRaisesRegex(ValueError, "concatenated"):
            NativeProof(raw+raw)
        native = zlib.decompress(raw, 31)
        encoder = zlib.compressobj(wbits=31); changed = encoder.compress(native+b"\0")+encoder.flush()
        parser = NativeProof(changed)
        with self.assertRaisesRegex(ValueError, "Trailing"):
            parser.root()

    def test_native_decoder_rejects_unknown_element_type_even_for_empty_list(self):
        # Unnamed compound with one empty list named x; malformed child type99.
        native = b"\x0a\x00\x00\x09\x00\x01x\x63\x00\x00\x00\x00\x00"
        encoder = zlib.compressobj(wbits=31); raw = encoder.compress(native)+encoder.flush()
        with self.assertRaisesRegex(ValueError, "list element type"):
            NativeProof(raw).root()

    def test_original_xml_fail_skip_duplicate_and_missing_case_are_rejected(self):
        original = (self.directory / "gametest-results.xml").read_text()
        import xml.etree.ElementTree as ET
        for mode in ("failure", "skipped", "duplicate", "missing"):
            with self.subTest(mode=mode), tempfile.TemporaryDirectory() as temp:
                root = ET.fromstring(original); parent = next(x for x in root.iter() if x.find("testcase") is not None)
                case = parent.find("testcase")
                if mode in ("failure", "skipped"): ET.SubElement(case, mode)
                elif mode == "duplicate": parent.append(deepcopy(case))
                else: parent.remove(case)
                path = Path(temp) / "result.xml"; ET.ElementTree(root).write(path)
                with self.assertRaises(ValueError): native_xml(path, tuple(CASES))

    def test_source_manifest_hash_and_ambiguous_source_map_are_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "source.json"
            path.write_text(json.dumps({"schema":1,"source_mode":"working_tree_diagnostic","head":"0"*40,"files":{},"source_files":{}}))
            with self.assertRaisesRegex(ValueError, "hash changed"):
                source_bindings(path, REPOSITORY, "0"*64)
            with self.assertRaisesRegex(ValueError, "Ambiguous"):
                source_bindings(path, REPOSITORY, hashlib.sha256(path.read_bytes()).hexdigest())

    def test_original_file_paths_cannot_escape_or_follow_symlinks(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp); (root/"real").write_text("actual")
            with self.assertRaises(ValueError): relative_file(root, "../real")
            (root/"alias").symlink_to(root/"real")
            with self.assertRaises(ValueError): relative_file(root, "alias")

    def test_duplicate_json_and_nonfinite_source_literals_are_rejected(self):
        for raw in (b'{"schema":1,"schema":1}', b'{"value":NaN}'):
            with self.subTest(raw=raw), self.assertRaises(ValueError): strict_json(raw)

    def test_independent_integer_debit_accepts_exact_fractional_residual(self):
        exact_debit(4000.25, 440, 3560.25)
        exact_debit(float(2**60), 256, float(2**60)-256)
        with self.assertRaises(ValueError): exact_debit(float.fromhex("0x1.fffffffffffffp+1023"), 440, float.fromhex("0x1.fffffffffffffp+1023"))

    def test_independent_native_quote_keeps_floor_stage_target_and_modifier(self):
        self.assertEqual(native_quote(100, "MEDIUM"), 440)
        self.assertEqual(native_quote(0, "NOMINAL"), 20)
        self.assertEqual(native_quote(100, "MEDIUM", stage=2, targets=3, modifier=.5), math.ceil(440*1.1*1.3*.5))
        self.assertEqual(native_quote(100, "MEDIUM", modifier=0), 0)
        self.assertEqual(native_quote(float(2**31-1), "MEDIUM"), 8589934628)


if __name__ == "__main__":
    unittest.main()
