"""Corruption controls over copied, hash-bound original native fixture outputs.

The accepted files are actual native observations. The first payment file is an
actual failed/incomplete fixture and deliberately remains rejected; a separate
later corrected-payment run supplies the positive payment observation.
Mutated copies are negative controls, never new native qualification evidence.
"""
from __future__ import annotations

from copy import deepcopy
import gzip
import hashlib
import json
import math
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_epic_physical as v

FIXTURES = ROOT / "tests/fixtures/epic_physical"


def load(journey, complete=True):
    provenance = json.loads((FIXTURES / "provenance.json").read_text())
    row = next(row for row in provenance["files"] if row["path"].startswith(journey.lower() + "-")
               and (row["native_outcome"] == "PASS") == complete)
    path = FIXTURES / row["path"]
    decoder = v.StrictNbt(path.read_bytes())
    return decoder.root(), decoder.types, path.name


def at(value, path):
    for key in path:
        value = value[int(key)] if isinstance(value, list) else value[key]
    return value


def put(value, path, replacement):
    parent = at(value, path[:-1])
    key = int(path[-1]) if isinstance(parent, list) else path[-1]
    parent[key] = replacement


def string(value):
    raw = value.encode()
    return struct.pack(">H", len(raw)) + raw


def nbt_payload(value, types, path=()):
    kind = types[path]
    if kind in (1, 2, 3, 4, 5, 6):
        return struct.pack(">" + {1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[kind], value)
    if kind == 8:
        return string(value)
    if kind in (7, 11, 12):
        return struct.pack(">i", len(value)) + b"".join(struct.pack(">" + {7: "b", 11: "i", 12: "q"}[kind], n) for n in value)
    if kind == 9:
        child = types[(*path, "0")] if value else 0
        return bytes([child]) + struct.pack(">i", len(value)) + b"".join(nbt_payload(n, types, (*path, str(i))) for i, n in enumerate(value))
    if kind == 10:
        return b"".join(bytes([types[(*path, key)]]) + string(key) + nbt_payload(n, types, (*path, key)) for key, n in value.items()) + b"\0"
    raise AssertionError(kind)


def encoded(value, types):
    return gzip.compress(b"\x0a\0\0" + nbt_payload(value, types), mtime=0)


HIT = ("completed_steps", "0", "hits", "0")


class EpicNativeEvidenceTest(unittest.TestCase):
    def reject(self, journey, change, pattern=None):
        data, types, name = load(journey)
        change(data, types)
        with self.assertRaisesRegex(ValueError, pattern or "."):
            v.verify_proof(data, types, name)

    def mutate(self, journey, path, replacement, pattern=None):
        self.reject(journey, lambda data, _: put(data, path, replacement), pattern)

    def test_retained_original_bytes_match_real_native_provenance(self):
        provenance = json.loads((FIXTURES / "provenance.json").read_text())
        self.assertEqual(6, len(provenance["files"]))
        self.assertEqual("5a85e6847588b20c99c0325bfd326a47e51691267426791b47a69ccb0a674980", provenance["archive_sha256"])
        for row in provenance["files"]:
            raw = (FIXTURES / row["path"]).read_bytes()
            self.assertEqual(row["bytes"], len(raw))
            self.assertEqual(row["sha256"], hashlib.sha256(raw).hexdigest())

    def test_actual_calculators_native_proof_recomputes(self):
        self.assertEqual(5, v.verify_proof(*load("CALCULATORS"))["hits"])

    def test_actual_offhand_native_proof_recomputes(self):
        self.assertTrue(v.verify_proof(*load("OFFHAND"))["offhand_observed"])

    def test_actual_refusals_and_reused_source_proof_recompute(self):
        self.assertEqual(6, v.verify_proof(*load("REFUSALS"))["hits"])

    def test_actual_underflow_and_same_zero_native_proof_recompute(self):
        result = v.verify_proof(*load("UNDERFLOW"))
        self.assertEqual(3, result["hits"])
        self.assertFalse(result["nonzero_absorption_observed"])

    def test_actual_incomplete_payment_is_not_native_acceptance(self):
        with self.assertRaises(ValueError):
            v.verify_proof(*load("PAYMENT", complete=False))

    def test_actual_corrected_payment_earns_and_spends_both_original_stacks(self):
        result = v.verify_proof(*load("PAYMENT"))
        self.assertEqual(4, result["hits"])
        self.assertEqual(2, result["paid_native_requests"])

    def test_native_codec_roundtrip_retains_observations_and_types(self):
        for journey in v.CASES:
            data, types, name = load(journey)
            reader = v.StrictNbt(encoded(data, types))
            self.assertEqual(journey, v.verify_proof(reader.root(), reader.types, name)["journey"])

    def test_rejects_wrong_schema(self):
        self.mutate("OFFHAND", ("schema",), 1)

    def test_rejects_unknown_field(self):
        def change(data, types):
            data["claimed_success"] = 1
            types[("claimed_success",)] = 1
        self.reject("OFFHAND", change, "unknown or missing")

    def test_rejects_unrun_pending_tail(self):
        def change(data, types):
            data["pending_step"] = {}
            types[("pending_step",)] = 10
        self.reject("OFFHAND", change)

    def test_rejects_missing_required_step(self):
        self.reject("OFFHAND", lambda data, _: data["completed_steps"].pop())

    def test_rejects_wrong_plan_order(self):
        self.mutate("CALCULATORS", ("completed_steps", "0", "mode"), "PLAIN")

    def test_rejects_fabricated_paid_request(self):
        self.mutate("OFFHAND", ("paid_native_requests",), 1)

    def test_rejects_wrong_uuid_nbt_array_type(self):
        self.reject("OFFHAND", lambda _, types: types.update({("actor",): 12}), "NBT type")

    def test_rejects_uuid_list_substitution(self):
        self.reject("OFFHAND", lambda data, _: data.update(actor=list(data["actor"])), "INT_ARRAY")

    def test_rejects_noncanonical_filename(self):
        data, types, _ = load("OFFHAND")
        with self.assertRaisesRegex(ValueError, "filename"):
            v.verify_proof(data, types, "offhand-someone-else.nbt")

    def test_rejects_nbt_double_as_native_float(self):
        self.reject("CALCULATORS", lambda _, types: types.update({(*HIT, "actual_post"): 6}), "NBT type")

    def test_rejects_same_number_with_wrong_boolean_type(self):
        self.reject("OFFHAND", lambda _, types: types.update({("completed",): 3}), "NBT type")

    def test_rejects_nonfinite_actual_input(self):
        self.mutate("CALCULATORS", (*HIT, "shared_input"), math.nan)

    def test_rejects_native_attribute_sample_forgery(self):
        self.mutate("CALCULATORS", (*HIT, "native_attribute_raw"), 8192.0, "sample disagrees")

    def test_rejects_native_attribute_modifier_owner_tampering(self):
        self.mutate("CALCULATORS", (*HIT, "original_attack_attribute_owner", "base"), 1.0)

    def test_rejects_original_attribute_range_tampering(self):
        self.mutate("CALCULATORS", (*HIT, "original_attack_attribute_owner", "maximum"), 1024.0)

    def test_rejects_unknown_sanitizer_class(self):
        self.mutate("CALCULATORS", (*HIT, "original_attack_attribute_owner", "attribute_class"), "invented.Range")

    def test_rejects_critical_component_without_native_observation(self):
        self.mutate("CALCULATORS", (*HIT, "actual_critical_multiplier"), 1.5)

    def test_rejects_unready_native_attack(self):
        self.mutate("CALCULATORS", (*HIT, "actual_attack_readiness"), .5)

    def test_rejects_wrong_real_base_input(self):
        self.mutate("CALCULATORS", (*HIT, "actual_base_input"), 1.0)

    def test_rejects_wrong_real_source_input(self):
        self.mutate("CALCULATORS", (*HIT, "actual_source_input"), 1.0)

    def test_rejects_wrong_original_calculator_multiplier(self):
        self.mutate("CALCULATORS", (*HIT, "actual_base_calculator", "multiply"), 7.0)

    def test_rejects_negative_original_calculator_multiplier(self):
        self.mutate("CALCULATORS", (*HIT, "actual_source_calculator", "multiply"), -1.0)

    def test_rejects_setter_erasure_forgery(self):
        path = ("completed_steps", "1", "hits", "0", "actual_base_calculator", "set")
        self.mutate("CALCULATORS", path, math.nan)

    def test_rejects_expected_native_diagnostic_as_calculation_authority(self):
        self.mutate("CALCULATORS", (*HIT, "fixture_expected_native_baseline"), 1.0, "diagnostic")

    def test_rejects_expected_component_diagnostic_as_calculation_authority(self):
        self.mutate("CALCULATORS", (*HIT, "fixture_expected_additional_component"), 1.0, "diagnostic")

    def test_rejects_wrong_original_weapon(self):
        self.mutate("CALCULATORS", (*HIT, "original_source_owner", "used_item", "id"), "minecraft:diamond_sword")

    def test_rejects_forged_native_tier(self):
        self.mutate("CALCULATORS", (*HIT, "original_source_owner", "native_tier_level"), 3)

    def test_rejects_forged_original_item_enchantment(self):
        path = (*HIT, "original_source_owner", "used_item", "components", "minecraft:enchantments", "levels", "minecraft:sweeping_edge")
        self.mutate("CALCULATORS", path, 2)

    def test_rejects_false_extra_invocation_claim(self):
        self.mutate("CALCULATORS", (*HIT, "original_source_owner", "extra_order_basis"), "inferred_expected_order")

    def test_rejects_missing_sweeping_extra_owner(self):
        path = ("completed_steps", "2", "hits", "0", "original_source_owner", "extras")
        self.mutate("CALCULATORS", path, [])

    def test_rejects_missing_health_parameter_tampering(self):
        path = ("completed_steps", "4", "hits", "0", "original_source_owner", "extras", "0", "params", "0")
        self.mutate("CALCULATORS", path, .9)

    def test_rejects_unknown_extra_forgery(self):
        path = ("completed_steps", "1", "hits", "0", "original_source_owner", "extras", "0", "definition")
        self.mutate("REFUSALS", path, "invented_supported_definition")

    def test_rejects_source_subclass_or_foreign_direct_owner(self):
        self.mutate("CALCULATORS", (*HIT, "original_source_owner", "class"), "invented.EpicSource")
        self.reject("CALCULATORS", lambda data, _: put(data, (*HIT, "original_source_owner", "direct"), data["completed_steps"][0]["target"]))

    def test_rejects_native_health_nbt_scalar_disagreement(self):
        self.mutate("CALCULATORS", (*HIT, "original_target_after_settlement", "nbt", "Health"), 1.0)

    def test_rejects_health_and_nbt_changed_together_against_native_float_owner(self):
        def change(data, _):
            target = at(data, (*HIT, "original_target_after_settlement"))
            target["health"] -= 1
            target["nbt"]["Health"] -= 1
        self.reject("CALCULATORS", change, "float health subtraction")

    def test_rejects_unobserved_heal_during_pre(self):
        def change(data, _):
            target = at(data, (*HIT, "original_target_after_calculation"))
            target["health"] -= 1
            target["nbt"]["Health"] -= 1
        self.reject("CALCULATORS", change, "changed inside")

    def test_rejects_absorption_nbt_disagreement(self):
        self.mutate("CALCULATORS", (*HIT, "original_target_before", "nbt", "AbsorptionAmount"), 2.0)

    def test_native_absorption_and_float_subtraction_math_is_separately_bounded(self):
        before = {"health": 16777216.0, "max": 16777216.0, "absorption": 2.0, "raw": 16777216.0, "native": 16777216.0}
        after = {**before, "health": v.f32(16777216.0 - 3.0), "absorption": 0.0}
        v.settled(before, after, 5.0, 3.0)
        with self.assertRaises(ValueError):
            v.settled(before, {**after, "health": 16777214.0}, 5.0, 3.0)

    def test_rejects_wrong_ephemeral_native_payment_owner(self):
        self.mutate("CALCULATORS", ("completed_steps", "0", "native_innate_after_request", "identity"), 42)

    def test_rejects_fabricated_stack_scalar(self):
        self.mutate("CALCULATORS", ("completed_steps", "0", "stack_after_actual_hits"), 42)

    def test_rejects_initial_seeded_native_charge_even_if_scalar_matches(self):
        def change(data, _):
            step = data["completed_steps"][0]
            step["native_innate_before_request"]["stack"] = step["stack_before_request"] = 1
        self.reject("PAYMENT", change, "Initial native charge")

    def test_rejects_paid_innate_without_actual_native_stack_spend(self):
        def change(data, _):
            step = data["completed_steps"][1]
            step["native_innate_after_request"]["stack"] = step["stack_after_request"] = 1
        self.reject("PAYMENT", change, "consume exactly one")

    def test_rejects_combo_that_does_not_newly_earn_charge(self):
        def change(data, _):
            step = data["completed_steps"][0]
            step["native_innate_after_actual_hits"]["stack"] = step["stack_after_actual_hits"] = 0
        self.reject("PAYMENT", change, "freshly earn")

    def test_rejects_unrelated_policy_adoption(self):
        self.mutate("CALCULATORS", ("completed_steps", "0", "selected_policy_owner", "monster_growth"), 1)

    def test_rejects_policy_disabled_while_claiming_continuation(self):
        self.mutate("CALCULATORS", ("completed_steps", "0", "selected_policy_owner", "player_physical"), 0)

    def test_rejects_missing_actual_native_animation_end(self):
        self.mutate("CALCULATORS", ("completed_steps", "0", "native_animation_ends"), [])

    def test_rejects_false_natural_end(self):
        self.mutate("CALCULATORS", ("completed_steps", "0", "native_animation_ends", "0", "natural_end"), 0)

    def test_rejects_later_same_zero_write_removed(self):
        self.mutate("UNDERFLOW", ("completed_steps", "1", "hits", "0", "actual_later_container_write"), 0)

    def test_rejects_unrun_positive_underflow(self):
        self.mutate("UNDERFLOW", (*HIT, "final_native_pre"), 0.0)

    def test_rejects_session_invalidity_that_was_never_observed(self):
        self.mutate("REFUSALS", ("completed_steps", "3", "observed_session_invalidity"), 0)

    def test_rejects_pre_patch_invalidity_without_actual_callback(self):
        self.mutate("REFUSALS", ("completed_steps", "4", "pre_patch_native_callback"), 0)

    def test_rejects_nested_calculation_borrowing_outer_component(self):
        self.mutate("REFUSALS", ("completed_steps", "2", "nested_actual_result"), 8192.0)

    def test_rejects_reused_source_with_outer_amount(self):
        self.mutate("REFUSALS", ("original_reused_hit", "final_pre"), 8192.0)

    def test_rejects_reused_source_without_actual_native_input(self):
        self.mutate("REFUSALS", ("original_reused_hit", "original_hurt_input"), 0.0)

    def test_rejects_coherent_reused_base_output_and_native_health_rewrite(self):
        def change(data, types):
            hit = data["original_reused_hit"]
            self.assertEqual(9.0, hit["original_hurt_input"])
            self.assertEqual(9.0, hit["base_input"])
            hit["base_input"] = v.f32(hit["base_input"] * 2)
            base, _ = v.calculator(v.View(hit["base_calculator"], types,
                                         ("original_reused_hit", "base_calculator")), hit["base_input"])
            native, _ = v.calculator(v.View(hit["source_calculator"], types,
                                           ("original_reused_hit", "source_calculator")), base)
            hit["final_pre"] = hit["actual_post"] = native
            health = v.f32(hit["target_before"]["health"] - native)
            hit["target_after"]["health"] = hit["target_after"]["nbt"]["Health"] = health
            data["reused_source_actual_native_base"] = base
            data["reused_source_fixture_expected_final"] = native
            data["reused_source_actual_health_loss"] = v.f32(hit["target_before"]["health"] - health)
        self.reject("REFUSALS", change, "Unscoped neutral native base input")

    def test_rejects_offhand_identity_that_does_not_match_native_swap(self):
        data, _, _ = load("OFFHAND")
        index = next(i for i, s in enumerate(data["completed_steps"]) if s["hits"][0]["actual_offhand_item"])
        self.mutate("OFFHAND", ("completed_steps", str(index), "hits", "0", "used_item_identity"), 42)

    def test_rejects_no_actual_offhand_observation(self):
        self.mutate("OFFHAND", ("observed_offhand",), 0)

    def test_rejects_truncated_native_gzip(self):
        with self.assertRaises(ValueError):
            v.StrictNbt(next(FIXTURES.glob("offhand-*.nbt")).read_bytes()[:-5])

    def test_rejects_concatenated_gzip_members(self):
        with self.assertRaises(ValueError):
            v.StrictNbt(next(FIXTURES.glob("offhand-*.nbt")).read_bytes() + gzip.compress(b""))

    def test_rejects_expanded_bound(self):
        with self.assertRaises(ValueError):
            v.StrictNbt(gzip.compress(b"x" * (16 * 1024 * 1024 + 1)))

    def test_rejects_trailing_native_nbt_bytes(self):
        data, types, _ = load("OFFHAND")
        raw = b"\x0a\0\0" + nbt_payload(data, types) + b"\0"
        reader = v.StrictNbt(gzip.compress(raw))
        with self.assertRaises(ValueError):
            reader.root()

    def test_rejects_duplicate_native_compound_fields(self):
        raw = b"\x0a\0\0" + b"\x03" + string("schema") + struct.pack(">i", 2)
        raw += b"\x03" + string("schema") + struct.pack(">i", 2) + b"\0"
        with self.assertRaises(ValueError):
            v.StrictNbt(gzip.compress(raw)).root()

    def test_rejects_raw_file_symlink(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "linked.nbt"
            path.symlink_to(next(FIXTURES.glob("offhand-*.nbt")))
            with self.assertRaises(ValueError):
                v.read_proof(path)

    def test_rejects_wrong_source_manifest_hash(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "source.json"
            path.write_text('{}')
            with self.assertRaisesRegex(ValueError, "manifest hash"):
                v.source_bindings(path, ROOT, "0" * 64)

    def test_rejects_missing_required_original_source_binding(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "source.json"
            path.write_text(json.dumps({"schema": 1, "head": "0" * 40, "source_mode": "working_tree_diagnostic", "files": {"unrelated.java": "0" * 64}}))
            with self.assertRaisesRegex(ValueError, "binding is missing"):
                v.source_bindings(path, ROOT)

    def test_exact_required_source_binding_rejects_later_file_change(self):
        # Synthetic source files exercise only the binding gate, never native
        # execution. The actual provider constant is scoped to this test copy.
        with tempfile.TemporaryDirectory() as directory:
            repository = Path(directory)
            files = {}
            for relative in v.required_sources():
                file = repository / relative
                file.parent.mkdir(parents=True, exist_ok=True)
                file.write_text("Synthetic binding control: " + relative)
                files[relative] = v.digest(file)
            provider = repository / v.PROVIDER
            provider.parent.mkdir(parents=True, exist_ok=True)
            provider.write_bytes(b"synthetic provider binding only")
            manifest = repository / "source.json"
            manifest.write_text(json.dumps({"schema": 1, "head": "0" * 40, "source_mode": "working_tree_diagnostic", "files": files}))
            with patch.object(v, "PROVIDER_SHA", v.digest(provider)):
                self.assertEqual(files, v.source_bindings(manifest, repository)["required_sources"])
                manifest.write_text(json.dumps({"schema": 1, "source_mode": "working_tree_diagnostic", "source_files": files}))
                self.assertIsNone(v.source_bindings(manifest, repository)["base_revision"])
                changed = repository / "addon/src/main/java/com/huntersandgates/progression/NativeEpicPhysicalMath.java"
                changed.write_text("changed after freeze")
                with self.assertRaisesRegex(ValueError, "changed after retained freeze"):
                    v.source_bindings(manifest, repository)

    def test_published_source_cannot_omit_its_revision(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "source.json"
            path.write_text(json.dumps({"schema": 1, "source_mode": "published_commit", "source_files": {"unrelated": "0" * 64}}))
            with self.assertRaisesRegex(ValueError, "published source base"):
                v.source_bindings(path, ROOT)

    def test_rejects_policy_revision_not_owned_by_actual_adoption(self):
        self.mutate("CALCULATORS", ("completed_steps", "0", "selected_policy_owner", "revision"), 42)

    def test_nonzero_native_absorption_is_not_claimed_by_zero_observations(self):
        for journey in ("CALCULATORS", "OFFHAND", "REFUSALS", "UNDERFLOW"):
            self.assertFalse(v.verify_proof(*load(journey))["nonzero_absorption_observed"])

    def test_native_xml_requires_all_five_real_passing_cases(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "result.xml"
            cases = ''.join('<testcase name="nativeepicphysicalgametests.' + c.lower() + '" time="1.0" />' for c in v.CASES.values())
            path.write_text('<testsuite>' + cases + '</testsuite>')
            self.assertEqual(5, len(v.native_xml(path)["cases"]))
            path.write_text('<testsuite>' + cases.replace('time="1.0" />', 'time="1.0"><failure /></testcase>', 1) + '</testsuite>')
            with self.assertRaises(ValueError):
                v.native_xml(path)

    def test_rejects_missing_native_xml_case(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "result.xml"
            path.write_text('<testsuite tests="5" failures="0" />')
            with self.assertRaisesRegex(ValueError, "Missing actual"):
                v.native_xml(path)

    def test_explicit_subset_xml_does_not_qualify_the_missing_four_cases(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "result.xml"
            path.write_text('<testsuite><testcase name="' + v.CASES["PAYMENT"].lower() + '" time="1.0" /></testsuite>')
            self.assertEqual({"PAYMENT"}, set(v.native_xml(path, ("PAYMENT",))["cases"]))
            with self.assertRaises(ValueError):
                v.native_xml(path)


if __name__ == "__main__":
    unittest.main()
