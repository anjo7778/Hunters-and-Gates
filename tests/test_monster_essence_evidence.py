"""Synthetic corruption controls for the independent reader; no native gameplay is claimed."""
from copy import deepcopy
import gzip
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_monster_essence as verifier


def evidence():
    seed, initial, start = 606, 7, 100
    colony = verifier.name_uuid("hg-ecology-1:606:8:8:UNDEAD")
    individual = verifier.name_uuid("hg-presence-1:" + colony + ":1")
    row = dict(schema=1, test=verifier.TEST, status="pass", fresh_world_run=str(uuid.UUID(int=1)),
               world_seed=seed, colony=colony, individual=individual, original_body=individual, home=[8, 8],
               controlled_owner_debug_colony=True, controlled_sculk_survey_platform=True, controlled_creative_observer=True,
               native_projection=True, native_return=True, solar_cycle_native_ticks=4800, initial_day=initial,
               measured_from_tick=start, final_tick=start + 14_300 + 20, native_keepalive_replies=[17],
               phases=[], native_file_reopens=5, same_day_replay_ticks=20, mana_capacity_claimed=False,
               essence_profile="essence_v1", essence_cost=2, essence_raw_xp=15)
    tick = start
    for ordinal, elapsed in enumerate((4700, 4800, 4800), 1):
        tick += elapsed; sessions = 1 if ordinal < 3 else 2
        row["phases"].append(dict(day=initial + ordinal, tick=tick, elapsed_since_boundary=elapsed, enabled=ordinal != 2,
                                 stock=19 if ordinal == 3 else 21, population=9, canonical_earned_xp=str((45, 75, 120)[ordinal - 1]),
                                 practices=ordinal, essence_sessions=sessions, essence_spent=sessions * 2, observed_day=initial + ordinal))
    return row


class Payload:
    def __init__(self, row, ordinal, *, sighting=False):
        self.raw, self.offsets = bytearray(), {}
        day, home = row["initial_day"] + ordinal, (8, 8)
        def region(): self.number("i", home[0]); self.number("i", home[1])
        self.number("i", 14, "schema"); self.number("q", row["world_seed"], "seed"); self.number("q", day, "day")
        self.number("B", 0, "pending"); self.number("i", 1, "colonies"); region(); self.text("UNDEAD")
        self.identity(row["colony"], "colony"); self.number("q", row["initial_day"]); self.number("q", day)
        for value in (1, 6, 2, 0): self.number("i", value)
        self.number("i", (23, 21, 21, 19)[ordinal], "stock"); self.number("i", 512 if ordinal == 0 else 500)
        self.number("i", ordinal); self.identity(row["colony"]); self.number("i", 0)
        for value in (0, 0, -1): self.number("q", value)
        self.number("B", 0); self.number("B", 0)
        for _ in range(3): self.number("i", 0)
        self.number("q", 1); self.number("i", 0, "physical_leases"); self.number("i", int(sighting))
        if sighting:
            region(); self.text("UNDEAD"); self.identity(row["individual"]); self.number("q", 1)
            self.number("i", 2176); self.number("i", 2176)
            for _ in range(3): self.number("q", row["initial_day"])
            self.number("q", 1); self.number("q", 0); self.text("RETURNED")
        self.number("i", 1); region(); self.identity(row["individual"], "vitals_id"); self.text("DEFENDER")
        self.number("q", 1); self.number("f", 1., "health"); self.number("q", row["initial_day"])
        self.number("i", int(ordinal > 0))
        if ordinal:
            region(); self.text("SUSTAIN"); self.number("B", 0)
            self.number("q", row["initial_day"] + 1); self.number("q", day); self.number("i", 0); self.number("q", 0)
        self.number("i", 0); self.number("i", 1); region(); self.text("BLIGHTED"); self.number("i", 90, "fertility")
        self.number("q", row["initial_day"])
        for _ in range(3): self.number("i", 0)
        self.number("q", day)
        for _ in range(4): self.number("i", 0)
        self.number("i", 1); self.identity(row["individual"], "growth_id"); region(); self.number("B", 0)
        self.text("1"); self.text(str((0, 45, 75, 120)[ordinal]), "xp"); self.number("i", 0)
        self.number("q", day, "growth_observed"); self.number("q", 0); self.number("q", ordinal, "practices"); self.number("q", 0)
        self.number("i", 0); self.number("B", 0); self.text("essence_v1", "profile")
        revision = (1, 1, 2, 3)[ordinal]
        self.number("q", revision, "revision"); self.number("B", int(ordinal != 2), "enabled")
        self.number("q", row["initial_day"]); self.number("q", row["initial_day"] + revision - 1, "selected_after")
        sessions = (0, 1, 1, 2)[ordinal]; self.number("i", int(sessions > 0), "receipts")
        if sessions:
            self.identity(row["individual"], "receipt_id"); region(); self.number("q", row["initial_day"] + 1)
            self.number("q", day, "receipt_observed"); self.number("q", sessions, "sessions"); self.number("q", sessions * 2, "spent")

    def number(self, code, value, name=None):
        if name: self.offsets[name] = len(self.raw)
        self.raw.extend(struct.pack(">" + code, value))
    def text(self, value, name=None):
        raw = value.encode("ascii"); self.number("H", len(raw))
        if name: self.offsets[name] = len(self.raw)
        self.raw.extend(raw)
    def identity(self, value, name=None):
        if name: self.offsets[name] = len(self.raw)
        self.raw.extend(uuid.UUID(value).bytes)
    def replace(self, name, code, value):
        changed = bytearray(self.raw); struct.pack_into(">" + code, changed, self.offsets[name], value)
        return bytes(changed)


def native_file(payload, schema_kind=3):
    def text(value):
        raw = value.encode(); return struct.pack(">H", len(raw)) + raw
    schema = struct.pack(">i" if schema_kind == 3 else ">q", 1)
    raw = b"\x0a\x00\x00\x03" + text("DataVersion") + struct.pack(">i", 3955)
    raw += b"\x0a" + text("data") + bytes([schema_kind]) + text("schema") + schema
    raw += b"\x07" + text("state") + struct.pack(">i", len(payload)) + payload + b"\x00\x00"
    return gzip.compress(raw)


class EssenceReaderControls(unittest.TestCase):
    def setUp(self): self.row = evidence()
    def parse(self, payload, ordinal=1): return verifier.EcologyReader(payload).parse(self.row, ordinal)
    def reject(self, name, code, value, ordinal=1):
        raw = Payload(self.row, ordinal).replace(name, code, value)
        with self.assertRaises((ValueError, UnicodeError)): self.parse(raw, ordinal)
    def test_all_five_complete_original_payloads(self):
        verifier.verify_evidence(self.row)
        for ordinal in (0, 1, 2, 3, 3):
            result = self.parse(bytes(Payload(self.row, ordinal).raw), ordinal)
            self.assertEqual((0, 45, 75, 120)[ordinal], result["xp"])
            self.assertEqual((0, 2, 2, 4)[ordinal], result["essence_spent"])
    def test_actual_optional_original_sighting_is_consumed(self):
        self.assertEqual(1, self.parse(bytes(Payload(self.row, 1, sighting=True).raw))["sightings"])
    def test_unknown_binary_schema_is_rejected(self): self.reject("schema", "i", 15)
    def test_foreign_world_seed_is_rejected(self): self.reject("seed", "q", 607)
    def test_unfinished_native_day_cannot_authorize_growth(self): self.reject("pending", "B", 1)
    def test_extra_native_colony_cannot_hide_resource_changes(self): self.reject("colonies", "i", 2)
    def test_unpaid_native_stock_cannot_match_an_award_label(self): self.reject("stock", "i", 23)
    def test_active_physical_body_cannot_receive_abstract_growth(self): self.reject("physical_leases", "i", 1)
    def test_preserved_original_wounds_preclude_claimed_full_health(self): self.reject("health", "f", .5)
    def test_abstract_habitat_label_cannot_replace_actual_survey(self): self.reject("fertility", "i", 100)
    def test_replayed_work_counter_is_rejected(self): self.reject("practices", "q", 2)
    def test_disabled_period_cannot_bank_a_second_essence_award(self): self.reject("sessions", "q", 2, ordinal=2)
    def test_receipt_cannot_claim_a_smaller_original_debit(self): self.reject("spent", "q", 1)
    def test_receipt_must_consume_the_actual_disabled_day(self): self.reject("receipt_observed", "q", 8, ordinal=2)
    def test_adoption_boundary_cannot_move_backwards(self): self.reject("selected_after", "q", 6)
    def test_invalid_native_boolean_is_rejected(self): self.reject("enabled", "B", 2)
    def test_future_state_cannot_be_accepted_as_opaque_trailing_bytes(self):
        with self.assertRaisesRegex(ValueError, "Trailing original ecology"):
            self.parse(bytes(Payload(self.row, 1).raw) + b"\x00")
    def test_receipt_cannot_substitute_another_individual(self):
        payload = Payload(self.row, 1); raw = payload.replace("receipt_id", "q", 0)
        with self.assertRaises(ValueError): self.parse(raw)
    def test_earned_xp_is_read_from_its_exact_canonical_field(self):
        payload = Payload(self.row, 1); raw = payload.replace("xp", "H", int.from_bytes(b"60", "big"))
        with self.assertRaises(ValueError): self.parse(raw)
    def test_original_native_envelope_and_byte_array_are_decoded(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "native.dat"; payload = bytes(Payload(self.row, 1).raw)
            path.write_bytes(native_file(payload))
            parsed, actual = verifier.read_native(path, self.row, 1)
            self.assertEqual(payload, actual); self.assertEqual(45, parsed["xp"])
    def test_coerced_native_schema_tag_type_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "native.dat"; path.write_bytes(native_file(bytes(Payload(self.row, 1).raw), schema_kind=4))
            with self.assertRaisesRegex(ValueError, "tag types"):
                verifier.read_native(path, self.row, 1)
    def test_body_identity_must_come_from_original_colony_and_serial(self):
        row = deepcopy(self.row); row["original_body"] = str(uuid.UUID(int=99))
        with self.assertRaises(ValueError): verifier.verify_evidence(row)
    def test_original_tick_bound_cannot_be_replaced_with_solar_labels(self):
        row = deepcopy(self.row); row["phases"][1]["elapsed_since_boundary"] = 1
        with self.assertRaises(ValueError): verifier.verify_evidence(row)
    def test_native_file_reopen_cannot_claim_a_process_restart(self):
        row = deepcopy(self.row); row["process_restart_claimed"] = True
        with self.assertRaises(ValueError): verifier.verify_evidence(row)
    def test_no_mana_capacity_is_inferred_from_essence_consumption(self):
        row = deepcopy(self.row); row["mana_capacity_claimed"] = True
        with self.assertRaises(ValueError): verifier.verify_evidence(row)

    def test_duplicate_json_fields_are_not_silently_normalized(self):
        with self.assertRaisesRegex(ValueError, "Duplicate native evidence field"):
            verifier.strict_json('{"schema":1,"schema":1}')

    def test_non_finite_json_cannot_enter_native_observations(self):
        with self.assertRaisesRegex(ValueError, "Non-finite native JSON"):
            verifier.strict_json('{"observation":NaN}')

    def test_bounded_compressed_input_cannot_expand_into_a_large_owner(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "native.dat"; path.write_bytes(gzip.compress(bytes(100_000)))
            with self.assertRaisesRegex(ValueError, "Oversized decompressed fixture ecology"):
                verifier.read_native(path, self.row, 1)

    def report(self, *, status="run", failures="0", duplicate=False):
        case = '<testcase classname="huntersgates:empty" name="' + verifier.TEST + '" status="' + status + '"/>'
        return '<testsuite failures="' + failures + '">' + case * (2 if duplicate else 1) + '</testsuite>'

    def check_report(self, xml):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "native.xml"; path.write_text(xml); verifier.verify_report(path)

    def test_exact_original_native_xml_case_is_required(self): self.check_report(self.report())

    def test_suite_failure_metadata_cannot_be_hidden_by_an_empty_case(self):
        with self.assertRaisesRegex(ValueError, "suite records failures"): self.check_report(self.report(failures="1"))

    def test_skipped_native_status_is_not_a_pass(self):
        with self.assertRaises(ValueError): self.check_report(self.report(status="skipped"))

    def test_duplicate_native_cases_are_not_a_single_producer(self):
        with self.assertRaises(ValueError): self.check_report(self.report(duplicate=True))

    def manifest(self):
        sources = dict.fromkeys(verifier.EXTRA_SOURCES, "a" * 64); classes = {}
        for name in ("MonsterEssenceGrowth", "MonsterEvolution", "MonsterSocietyState", "MonsterSocietySavedData", "MonsterSocietyServer", "MonsterGuardRuntime"):
            sources["addon/src/main/java/com/huntersandgates/monster/" + name + ".java"] = "a" * 64
            classes["addon/build/classes/java/main/com/huntersandgates/monster/" + name + ".class"] = "b" * 64
        sources["addon/src/gameTest/java/com/huntersandgates/test/NativeMonsterEssenceGameTests.java"] = "a" * 64
        classes["addon/build/classes/java/gameTest-" + verifier.PROFILE + "/com/huntersandgates/test/NativeMonsterEssenceGameTests.class"] = "b" * 64
        return dict(schema=1, fresh_world_run=self.row["fresh_world_run"], runtime_profile=verifier.PROFILE,
                    source_files=sources, compiled_files=classes)

    def check_manifest(self, manifest):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "source.json"; path.write_text(json.dumps(manifest))
            return verifier.source_manifest(path, self.row["fresh_world_run"])

    def test_source_manifest_binds_the_actual_owner_and_both_independent_decoder_helpers(self):
        result = self.check_manifest(self.manifest())
        self.assertFalse(result["workspace_bytes_verified"])
        self.assertEqual(verifier.PROFILE, result["runtime_profile"])

    def test_omitted_nbt_decoder_source_cannot_authorize_the_reader(self):
        manifest = self.manifest(); manifest["source_files"].pop("tools/verify_offline_calendar_restart.py")
        with self.assertRaisesRegex(ValueError, "Missing exact native proof sources"): self.check_manifest(manifest)

    def test_missing_canonical_compiled_owner_is_rejected(self):
        manifest = self.manifest(); manifest["compiled_files"].pop("addon/build/classes/java/main/com/huntersandgates/monster/MonsterEvolution.class")
        with self.assertRaisesRegex(ValueError, "Missing actual native resource/progression owner"): self.check_manifest(manifest)

    def test_a_foreign_optional_runtime_cannot_relabel_the_required_profile(self):
        manifest = self.manifest(); manifest["runtime_profile"] = "minimal"
        with self.assertRaisesRegex(ValueError, "runtime identity"): self.check_manifest(manifest)

    def test_unknown_manifest_fields_are_preserved_as_rejection(self):
        manifest = self.manifest(); manifest["unverified_future_input"] = True
        with self.assertRaisesRegex(ValueError, "Unknown or missing"): self.check_manifest(manifest)


if __name__ == "__main__": unittest.main()
