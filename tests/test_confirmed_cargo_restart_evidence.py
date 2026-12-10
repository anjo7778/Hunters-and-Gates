"""Synthetic malformed-evidence controls; these are not native gameplay qualification."""
from __future__ import annotations
import copy
import gzip
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid
import zlib
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_confirmed_cargo_restart import (DEATH_TICKS, OBSERVER_PROPERTIES, PHASE_TICKS, NATIVE_SCHEMA,
    Nbt, digest, finance, inflate, native_finances, native_uuid, nbt, proof, region_chunk, verify_native, verify_pair,
    verify_publication_ownership)

RUN = "11111111-1111-4111-8111-111111111111"
JOB = "22222222-2222-4222-8222-222222222222"
WORKER = "33333333-3333-4333-8333-333333333333"
PLAYER = "44444444-4444-4444-8444-444444444444"
DENIED = "55555555-5555-4555-8555-555555555555"
ITEM = "66666666-6666-4666-8666-666666666666"
CHUNKS = [[x, z] for z in range(19, 22) for x in range(19, 22)]


def pair():
    finances = {"initialCapital": 1000, "externalInflow": 0, "externalOutflow": 0,
                "publicFunds": [{"country": 0, "amount": 900}], "people": {WORKER: 0},
                "companies": {"workshop": {"cash": 100, "totalSales": 0, "totalWages": 0}}}
    records = [{"position": [400, 81, 400], "block": "minecraft:iron_door", "properties": {"half": "lower", "facing": "north"}},
               {"position": [400, 82, 400], "block": "minecraft:iron_door", "properties": {"half": "upper", "facing": "north"}},
               {"position": [400, 80, 400], "block": "minecraft:smooth_quartz", "properties": {}}]
    base = {"job": JOB, "worker": WORKER, "supplier": "workshop", "item": "minecraft:smooth_quartz", "cargo_index": 2,
            "pose": [326.5, 81.0, 326.5], "dimension": "minecraft:overworld", "finances": finances, "money": 1000,
            "records": records, "plan": "a" * 64, "work_cycle": 0}
    def state(cut, tick):
        held = cut != "completed"
        return {"tick": tick, "job": JOB, "worker": WORKER, "cursor": 0, "restored": 0, "support_index": 2, "paid_ahead": [],
                "repair_worker": WORKER if held else "", "cargo": 1 if held else 0, "cargo_item": base["item"] if held else "", "cargo_index": 2 if held else -1,
                "confirmation": proof(base) if cut in ("saved", "loaded") else None,
                "health": 20 if cut == "alive" else 0, "routine": "WORKING" if cut == "alive" else "DECEASED",
                "body_registered": cut == "alive", "source_empty": None if cut == "loaded" else True,
                "finances": copy.deepcopy(finances), "money": 1000,
                "native_items": [] if held else [{"uuid": ITEM, "item": base["item"], "count": 1, "position": [326.7, 81.0, 326.6]}]}
    owners = {key: "a" * 64 for key in ("level.dat", "data/hunter_society.dat", "data/huntersgates_infrastructure.dat", "data/chunks.dat",
              "playerdata/" + PLAYER + ".dat", "region/r.0.0.mca", "entities/r.0.0.mca")}
    common = {"schema": 1, "run": RUN, "world": str(Path("/isolated/native-world").resolve()), "native_seed": 606, "tick_rate": 20,
              "phase_tick_limit": PHASE_TICKS, "death_interval": DEATH_TICKS, "native_stop_returned": True,
              "original_records": records, "source_barrel_position": [328, 82, 328], "chunks": CHUNKS,
              "observer": PLAYER, "baseline": base, "society_file": "data/hunter_society.dat", "infrastructure_file": "data/huntersgates_infrastructure.dat",
              "owner_sha256": owners, "witness_sha256": "b" * 64, "killed_tick": 30}
    checkpoint = dict(copy.deepcopy(common), stage="checkpoint", status="checkpoint_saved", pid=1001,
                      process_started="2026-12-07T12:00:00Z", finished="2026-12-07T12:00:20Z", boot_time=0, prepared_tick=10, saved_time=60,
                      before_kill=state("alive", 30), stopped_state=state("saved", 60), denied_publications=1, denied_candidates=[DENIED],
                      publications=[], actual_pending_before_confirmation=True, guarded_denial=True, body_retired_before_stop=True)
    event = {"tick": 70, "uuid": ITEM, "item": base["item"], "count": 1, "position": base["pose"], "guarded": True,
             "proof_reserved": True, "cargo_reserved": True, "worker_retained": True, "previously_invisible": True, "event_canceled": False}
    resume = dict(copy.deepcopy(common), stage="resume", status="passed", pid=1002,
                  process_started="2026-12-07T12:00:30Z", finished="2026-12-07T12:00:50Z", boot_time=60, prepared_tick=60, saved_time=100,
                  initial_state=state("loaded", 60), stopped_state=state("completed", 100), publications=[event], accepted_tick=70, no_replay_ticks=30,
                  previous_witness_sha256="b" * 64, exact_saved_services_loaded=True, exact_saved_infrastructure_loaded=True,
                  original_forced_chunks_loaded=True, native_playerdata_loaded=True, original_body_absent=True, exact_native_barrel_loaded=True,
                  native_entity_chunks_ready=True, resume_fixture_constructions=0, resume_chunk_tickets_added=0)
    host = {"schema": 1, "status": "passed", "run": RUN, "source": "a" * 40, "source_mode": "exact_committed",
            "observer_properties": OBSERVER_PROPERTIES, "phase_tick_limit": PHASE_TICKS, "checkpoint_pid": 1001, "resume_pid": 1002,
            "checkpoint_exit": 0, "resume_exit": 0, "checkpoint_timed_out": False, "resume_timed_out": False,
            "before_resume_owner_sha256": copy.deepcopy(owners)}
    return checkpoint, resume, host


def observed_pair(hidden_ticks=0):
    """Synthetic section observations exercise only the evidence reader."""
    checkpoint, resume, host = pair()
    checkpoint["schema"] = resume["schema"] = NATIVE_SCHEMA
    checkpoint["publication_ownership"] = []
    rows = []
    for tick in range(resume["accepted_tick"], resume["saved_time"] + 1):
        hidden = tick - resume["accepted_tick"] < hidden_ticks
        rows.append({"tick": tick, "uuid": ITEM, "item": "minecraft:smooth_quartz", "count": 1,
                     "position": list(resume["stopped_state"]["native_items"][0]["position"]),
                     "level_matches": True, "alive": True, "removed": False, "added": True, "always_ticking": False,
                     "known_uuid": True, "section_count": 1, "exact_section_member": True,
                     "section_status": "HIDDEN" if hidden else "TICKING", "section_accessible": not hidden,
                     "visible_same": not hidden, "visible_absent": hidden, "entities_loaded": not hidden,
                     "position_ticking": not hidden, "event_canceled": False})
    resume["publication_ownership"] = rows
    return checkpoint, resume, host


class Ints(list): pass
class Longs(list): pass


def payload(value):
    if type(value) is dict:
        return 10, b"".join(bytes([kind]) + text(key) + raw for key, val in value.items() for kind, raw in [payload(val)]) + b"\0"
    if isinstance(value, Ints): return 11, struct.pack(">i", len(value)) + b"".join(struct.pack(">i", v) for v in value)
    if isinstance(value, Longs): return 12, struct.pack(">i", len(value)) + b"".join(struct.pack(">q", v) for v in value)
    if type(value) is bytes: return 7, struct.pack(">i", len(value)) + value
    if type(value) is str: return 8, text(value)
    if type(value) is int: return (3, struct.pack(">i", value)) if -(2**31) <= value < 2**31 else (4, struct.pack(">q", value))
    if type(value) is float: return 6, struct.pack(">d", value)
    if type(value) is list:
        pairs = [payload(v) for v in value]; kind = pairs[0][0] if pairs else 10
        assert all(k == kind for k, _ in pairs)
        return 9, bytes([kind]) + struct.pack(">i", len(value)) + b"".join(raw for _, raw in pairs)
    raise TypeError(type(value))


def text(value):
    encoded = value.encode(); return struct.pack(">H", len(encoded)) + encoded


def raw_nbt(value): return b"\x0a\0\0" + payload(value)[1]


def uuid_tag(value): return Ints(struct.unpack(">4i", uuid.UUID(value).bytes))


def write_region(path, x, z, value):
    compressed = zlib.compress(raw_nbt(value)); entry = struct.pack(">I", len(compressed) + 1) + b"\x02" + compressed
    sectors = (len(entry) + 4095) // 4096; header = bytearray(8192); index = 4 * ((x % 32) + 32 * (z % 32))
    header[index:index + 4] = ((2 << 8) | sectors).to_bytes(4, "big")
    path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(header + entry + b"\0" * (sectors * 4096 - len(entry)))


def native_fixture(case: Path, row: dict, prior: bool, change=None):
    """Tiny synthetic native-format files strictly for malformed-reader controls."""
    root = case / ("checkpoint-native-files" if prior else "native-world"); base = row["baseline"]
    city = dict(initialCapital=1000, externalInflow=0, externalOutflow=0, publicFunds=[dict(country=0, amount=900)],
                civilians=[dict(id=WORKER, gold=0, health=0, routine="DECEASED")],
                businesses=[dict(facility="workshop", cash=100, totalSales=0, totalWages=0)], repairs=[])
    job = dict(id=JOB, cursor=0, restored=0, supportIndex=2, paidAhead=[], blocks=[dict(position=dict(zip(("x", "y", "z"), r["position"])), block=r["block"], properties=r["properties"]) for r in base["records"]])
    if prior:
        city["civilians"][0]["workCargoDeath"] = proof(base); job["repairWorker"] = WORKER
        job["repairCargo"] = dict(supplier="workshop", carrier=WORKER, item=base["item"], cursor=2)
    city["repairs"].append(job)
    if change: change(city)
    services = {"citylife": json.dumps(city).encode()}; infrastructure = {"synthetic_reader_fixture": "not gameplay evidence"}
    barrel = dict(id="minecraft:barrel", x=328, y=82, z=328, Items=[])
    forced = Longs((z << 32) | x for x, z in CHUNKS)
    observer = dict(id=uuid_tag(PLAYER), name="HG_Test", gold=0, x=338.5, y=81.0, z=326.5, mode=1)
    witness = dict(run=RUN, stage=row["stage"], seed=606, saved_time=row["saved_time"], baseline_json=json.dumps(base).encode(),
                   services=services, infrastructure=infrastructure, source_barrel=barrel, source_x=328, source_y=82, source_z=328,
                   chunks=forced, all_forced_chunks=forced, observer=observer)
    def save(relative, value):
        path = root / relative; path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(gzip.compress(raw_nbt(value)))
    save("level.dat", {"Data": {"Time": row["saved_time"]}})
    save(row["society_file"], {"data": {"huntersgates_society_services": services}})
    save(row["infrastructure_file"], {"data": infrastructure}); save("data/chunks.dat", {"data": {"Forced": forced}})
    save("playerdata/" + PLAYER + ".dat", {"UUID": uuid_tag(PLAYER), "playerGameType": 1, "Pos": [338.5, 81.0, 326.5], "Inventory": []})
    write_region(root / "region/r.0.0.mca", 20, 20, {"xPos": 20, "zPos": 20, "block_entities": [dict(barrel, keepPacked=0)]})
    entities = [] if prior else [{"id": "minecraft:item", "UUID": uuid_tag(ITEM), "Item": {"id": base["item"], "count": 1}, "Pos": [326.7, 81.0, 326.6]}]
    write_region(root / "entities/r.0.0.mca", 20, 20, {"Position": Ints([20, 20]), "Entities": entities})
    case.mkdir(parents=True, exist_ok=True); (case / (row["stage"] + ".nbt")).write_bytes(gzip.compress(raw_nbt(witness)))
    row["owner_sha256"] = {path.relative_to(root).as_posix(): digest(path) for path in root.rglob("*") if path.is_file()}
    return root, witness


class ConfirmedCargoRestartEvidenceTest(unittest.TestCase):
    def test_complete_synthetic_pair_has_only_normal_stop_scope(self):
        result = verify_pair(*pair())
        self.assertTrue(result["new_jvm"]); self.assertEqual(1, result["accepted_items"])
        self.assertFalse(result["crash_atomicity"]); self.assertFalse(result["walking"])

    def reject(self, mutate):
        a, b, h = pair(); mutate(a, b, h)
        with self.assertRaises(ValueError): verify_pair(a, b, h)

    def test_installed_hidden_item_must_become_visible_before_normal_saved_stop(self):
        a, b, h = observed_pair(hidden_ticks=3)
        self.assertTrue(verify_pair(a, b, h)["normal_saved_stop"])
        self.assertEqual({"observed_ticks": 31, "hidden_ticks": 3},
                         verify_publication_ownership(b, b["publications"][0]))

    def test_every_actual_native_item_ownership_operand_is_required(self):
        for key, bad in (("level_matches", False), ("alive", False), ("removed", True), ("added", False),
                         ("known_uuid", False), ("exact_section_member", False), ("section_count", 0),
                         ("section_count", 2), ("count", 0), ("count", 2), ("count", True),
                         ("always_ticking", True), ("event_canceled", True), ("uuid", WORKER)):
            a, b, h = observed_pair(hidden_ticks=3); b["publication_ownership"][0][key] = bad
            with self.subTest(key=key, bad=bad), self.assertRaises(ValueError): verify_pair(a, b, h)

    def test_missing_section_or_visibility_disagreement_never_excuses_lost_cargo(self):
        for key, bad in (("section_status", None), ("section_status", "MISSING"), ("section_accessible", True),
                         ("visible_same", True), ("visible_absent", False), ("entities_loaded", 1)):
            a, b, h = observed_pair(hidden_ticks=3); b["publication_ownership"][0][key] = bad
            with self.subTest(key=key, bad=bad), self.assertRaises(ValueError): verify_pair(a, b, h)

    def test_hidden_ownership_cannot_replace_final_visible_native_item(self):
        with self.assertRaises(ValueError): verify_pair(*observed_pair(hidden_ticks=PHASE_TICKS))

    def test_section_ownership_cannot_omit_repeat_or_reorder_ordinary_ticks(self):
        for mutate in (lambda rows: rows.pop(1), lambda rows: rows.insert(1, copy.deepcopy(rows[0])),
                       lambda rows: rows.reverse(), lambda rows: rows.pop(), lambda rows: rows.__delitem__(slice(0, 2))):
            a, b, h = observed_pair(); mutate(b["publication_ownership"])
            with self.subTest(mutate=mutate), self.assertRaises(ValueError): verify_pair(a, b, h)

    def test_subscriber_order_may_first_observe_on_next_tick_without_moving_publication_clock(self):
        a, b, h = observed_pair(); b["publication_ownership"].pop(0)
        self.assertTrue(verify_pair(a, b, h)["normal_saved_stop"])
        self.assertEqual(70, b["accepted_tick"]); self.assertEqual(30, b["no_replay_ticks"])

    def test_current_schema_requires_complete_ownership_evidence_in_both_phases(self):
        for mutate in (lambda a, b: b.pop("publication_ownership"),
                       lambda a, b: b["publication_ownership"][0].pop("known_uuid"),
                       lambda a, b: a.update(publication_ownership=[{}]), lambda a, b: a.update(schema=1)):
            a, b, h = observed_pair(); mutate(a, b)
            with self.subTest(mutate=mutate), self.assertRaises(ValueError): verify_pair(a, b, h)

    def test_final_native_ownership_pose_must_equal_the_actual_saved_item(self):
        a, b, h = observed_pair(); b["publication_ownership"][-1]["position"][0] += 1
        with self.assertRaises(ValueError): verify_pair(a, b, h)

    def test_final_native_ownership_requires_loaded_ticking_item_section(self):
        for key, bad in (("section_status", "TRACKED"), ("entities_loaded", False), ("position_ticking", False)):
            a, b, h = observed_pair(); b["publication_ownership"][-1][key] = bad
            with self.subTest(key=key), self.assertRaises(ValueError): verify_pair(a, b, h)

    def test_requires_two_actual_pids(self): self.reject(lambda a, b, h: (b.update(pid=1001), h.update(resume_pid=1001)))
    def test_requires_a_later_process_start(self): self.reject(lambda a, b, h: b.update(process_started=a["process_started"]))
    def test_cannot_replace_native_world(self): self.reject(lambda a, b, h: b.update(world="/another/native-world"))
    def test_cannot_shift_saved_native_clock(self): self.reject(lambda a, b, h: b.update(boot_time=61))
    def test_requires_successful_native_stop_return(self): self.reject(lambda a, b, h: a.update(native_stop_returned=False))
    def test_rejects_host_timeout_even_with_green_receipt(self): self.reject(lambda a, b, h: h.update(resume_timed_out=True))
    def test_requires_actual_original_pending_event(self): self.reject(lambda a, b, h: a.update(actual_pending_before_confirmation=False))
    def test_requires_actual_native_denial(self): self.reject(lambda a, b, h: a.update(denied_publications=0, denied_candidates=[]))
    def test_cannot_hydrate_original_dead_body(self): self.reject(lambda a, b, h: b["initial_state"].update(body_registered=True))
    def test_cannot_rebuild_fixture_or_force_chunks_on_resume(self):
        for key in ("resume_fixture_constructions", "resume_chunk_tickets_added"):
            with self.subTest(key=key): self.reject(lambda a, b, h: b.update({key: 1}))
    def test_requires_exact_original_death_dimension_and_pose(self):
        self.reject(lambda a, b, h: a["stopped_state"]["confirmation"].update(dimension="minecraft:the_nether"))
        self.reject(lambda a, b, h: b["publications"][0].update(position=[327.5, 81.0, 326.5]))
    def test_requires_exact_proof_quantity_type(self): self.reject(lambda a, b, h: a["stopped_state"]["confirmation"].update(count=True))
    def test_cannot_advance_unpaid_cursor_or_pay_support(self):
        self.reject(lambda a, b, h: b["stopped_state"].update(cursor=1))
        self.reject(lambda a, b, h: b["stopped_state"].update(paid_ahead=[2]))
    def test_cannot_replay_or_restore_original_cargo(self):
        self.reject(lambda a, b, h: b["publications"].append(copy.deepcopy(b["publications"][0])))
        self.reject(lambda a, b, h: b["stopped_state"].update(cargo=1))
    def test_each_publication_reservation_and_visibility_guard_is_required(self):
        for key in ("guarded", "proof_reserved", "cargo_reserved", "worker_retained", "previously_invisible"):
            with self.subTest(key=key): self.reject(lambda a, b, h: b["publications"][0].update({key: False}))
    def test_cannot_hide_account_drift(self): self.reject(lambda a, b, h: b["stopped_state"]["finances"]["publicFunds"][0].update(amount=901))
    def test_original_public_fund_array_is_retained_without_reordering_or_copy(self):
        value = pair()[0]["baseline"]["finances"]
        value["publicFunds"] = [{"country": 31, "amount": 1_000_000_000_000_000}, {"country": 0, "amount": 0}]
        self.assertIs(value, finance(value))
        self.assertEqual([31, 0], [row["country"] for row in value["publicFunds"]])

    def test_original_public_fund_country_bound_accepts_all_32_once(self):
        value = pair()[0]["baseline"]["finances"]
        value["publicFunds"] = [{"country": n, "amount": n} for n in range(32)]
        self.assertIs(value, finance(value))

    def test_public_funds_reject_object_alias_empty_and_unbounded_arrays(self):
        for funds in ({"0": 900}, [], [{"country": 0, "amount": 900}] * 33, None):
            value = pair()[0]["baseline"]["finances"]; value["publicFunds"] = funds
            with self.subTest(funds=funds):
                with self.assertRaises(ValueError): finance(value)

    def test_public_funds_reject_duplicate_native_country_records(self):
        value = pair()[0]["baseline"]["finances"]
        value["publicFunds"] = [{"country": 0, "amount": 900}, {"country": 0, "amount": 0}]
        with self.assertRaisesRegex(ValueError, "Duplicate"): finance(value)

    def test_public_funds_require_exact_native_record_fields(self):
        for row in ({"country": 0}, {"amount": 900}, {"country": 0, "amount": 900, "other": 0}, [0, 900]):
            value = pair()[0]["baseline"]["finances"]; value["publicFunds"] = [row]
            with self.subTest(row=row):
                with self.assertRaises(ValueError): finance(value)

    def test_public_fund_country_requires_bounded_integer_not_bool(self):
        for country in (-1, 32, True, False, "0", 0.0, None):
            value = pair()[0]["baseline"]["finances"]; value["publicFunds"][0]["country"] = country
            with self.subTest(country=country):
                with self.assertRaises(ValueError): finance(value)

    def test_public_fund_amount_requires_native_money_bound_and_integer(self):
        for amount in (-1, 1_000_000_000_000_001, True, False, "900", 900.0, None):
            value = pair()[0]["baseline"]["finances"]; value["publicFunds"][0]["amount"] = amount
            with self.subTest(amount=amount):
                with self.assertRaises(ValueError): finance(value)

    def test_native_finance_projection_retains_actual_codec_array(self):
        funds = [{"country": 0, "amount": 900}]
        city = dict(initialCapital=1000, externalInflow=0, externalOutflow=0, publicFunds=funds,
                    civilians=[dict(id=WORKER, gold=0)],
                    businesses=[dict(facility="workshop", cash=100, totalSales=0, totalWages=0)])
        projected = native_finances(city)
        self.assertIs(funds, projected["publicFunds"])
        self.assertEqual(pair()[0]["baseline"]["finances"], finance(projected))

    def test_native_treasury_drift_fails_even_when_native_hashes_match(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); a, _, _ = pair()
            native_fixture(case, a, True, lambda city: city["publicFunds"][0].update(amount=901))
            with self.assertRaisesRegex(ValueError, "cargo/account"): verify_native(case, a, True)

    def test_valid_public_fund_record_order_drift_is_not_normalized(self):
        a, b, h = pair()
        for value in (a["baseline"], b["baseline"], a["before_kill"], a["stopped_state"], b["initial_state"], b["stopped_state"]):
            value["finances"]["publicFunds"] = [{"country": 0, "amount": 900}, {"country": 1, "amount": 0}]
        b["stopped_state"]["finances"]["publicFunds"].reverse()
        with self.assertRaisesRegex(ValueError, "money changed"): verify_pair(a, b, h)

    def test_cannot_change_original_tick_budgets(self):
        self.reject(lambda a, b, h: b.update(phase_tick_limit=161))
        self.reject(lambda a, b, h: b.update(no_replay_ticks=29))
    def test_original_owner_hash_chain_must_match(self): self.reject(lambda a, b, h: h["before_resume_owner_sha256"].update({"level.dat": "c" * 64}))
    def test_original_record_order_is_immutable(self): self.reject(lambda a, b, h: a["original_records"].reverse())
    def test_copied_payload_alias_cannot_replace_original_saved_owner(self):
        for key in ("society_file", "infrastructure_file"):
            def mutate(a, b, h):
                alias = "data/copied-owner.dat"
                a["owner_sha256"][alias] = a["owner_sha256"][a[key]]
                a[key] = alias
            with self.subTest(key=key): self.reject(mutate)

    def test_native_decoder_rejects_alias_even_when_copied_file_and_hash_match(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); a, _, _ = pair(); root, _ = native_fixture(case, a, True)
            alias = root / "data/copied-owner.dat"; alias.write_bytes((root / a["society_file"]).read_bytes())
            a["society_file"] = "data/copied-owner.dat"; a["owner_sha256"][a["society_file"]] = digest(alias)
            with self.assertRaisesRegex(ValueError, "exact original"): verify_native(case, a, True)


    def test_actual_format_checkpoint_and_final_region_owners_are_read(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); a, b, _ = pair(); native_fixture(case, a, True); native_fixture(case, b, False)
            self.assertEqual(0, verify_native(case, a, True)["native_saved_items"])
            self.assertEqual(1, verify_native(case, b, False)["native_saved_items"])

    def test_changed_native_cargo_fails_even_with_updated_file_digest(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); a, _, _ = pair()
            native_fixture(case, a, True, lambda city: city["repairs"][0]["repairCargo"].update(item="minecraft:iron_door"))
            with self.assertRaisesRegex(ValueError, "cargo/account"): verify_native(case, a, True)

    def test_saved_item_count_must_match_actual_region(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); _, b, _ = pair(); root, _ = native_fixture(case, b, False)
            path = root / "entities/r.0.0.mca"
            write_region(path, 20, 20, {"Position": Ints([20, 20]), "Entities": []}); b["owner_sha256"]["entities/r.0.0.mca"] = digest(path)
            with self.assertRaisesRegex(ValueError, "entity region"): verify_native(case, b, False)

    def test_native_zero_byte_region_means_no_stored_chunks(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "r.0.0.mca"; path.write_bytes(b"")
            self.assertIsNone(region_chunk(path, 20, 20))
            self.assertIsNone(region_chunk(path, 31, 31))

    def test_checkpoint_accepts_bound_native_zero_byte_entity_region(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); a, _, _ = pair(); root, _ = native_fixture(case, a, True)
            path = root / "entities/r.0.0.mca"; path.write_bytes(b"")
            a["owner_sha256"]["entities/r.0.0.mca"] = digest(path)
            self.assertEqual(0, verify_native(case, a, True)["native_saved_items"])

    def test_completed_resume_cannot_replace_its_actual_item_with_empty_region(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); _, b, _ = pair(); root, _ = native_fixture(case, b, False)
            path = root / "entities/r.0.0.mca"; path.write_bytes(b"")
            b["owner_sha256"]["entities/r.0.0.mca"] = digest(path)
            with self.assertRaisesRegex(ValueError, "entity region"): verify_native(case, b, False)

    def test_nonzero_truncated_region_is_never_an_empty_region(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "r.0.0.mca"
            for size in (1, 4095, 4096, 8191):
                with self.subTest(size=size):
                    path.write_bytes(bytes(size))
                    with self.assertRaisesRegex(ValueError, "Truncated actual native region header"): region_chunk(path, 20, 20)

    def test_zero_byte_nbt_is_still_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "owner.dat"; path.write_bytes(b"")
            with self.assertRaisesRegex(ValueError, "Empty"): nbt(path)
            with self.assertRaisesRegex(ValueError, "Empty"): Nbt(b"")

    def test_zero_byte_region_symlink_is_still_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp); (root / "original.mca").write_bytes(b"")
            path = root / "r.0.0.mca"; path.symlink_to(root / "original.mca")
            with self.assertRaisesRegex(ValueError, "linked"): region_chunk(path, 20, 20)

    def test_native_barrel_cannot_receive_recreated_input(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); _, b, _ = pair(); root, witness = native_fixture(case, b, False)
            barrel = copy.deepcopy(witness["source_barrel"]); barrel["Items"] = [{"Slot": 0, "id": "minecraft:smooth_quartz", "count": 1}]
            path = root / "region/r.0.0.mca"; write_region(path, 20, 20, {"xPos": 20, "zPos": 20, "block_entities": [dict(barrel, keepPacked=0)]})
            b["owner_sha256"]["region/r.0.0.mca"] = digest(path)
            with self.assertRaisesRegex(ValueError, "source barrel"): verify_native(case, b, False)

    def test_native_loaded_barrel_marker_cannot_be_omitted_or_claim_pending(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); a, _, _ = pair(); root, witness = native_fixture(case, a, True)
            path = root / "region/r.0.0.mca"
            write_region(path, 20, 20, {"xPos": 20, "zPos": 20, "block_entities": [dict(witness["source_barrel"], keepPacked=1)]})
            a["owner_sha256"]["region/r.0.0.mca"] = digest(path)
            with self.assertRaisesRegex(ValueError, "serialization marker"): verify_native(case, a, True)

    def test_native_forced_owner_must_contain_original_tickets(self):
        with tempfile.TemporaryDirectory() as temp:
            case = Path(temp); a, _, _ = pair(); root, _ = native_fixture(case, a, True)
            path = root / "data/chunks.dat"; path.write_bytes(gzip.compress(raw_nbt({"data": {"Forced": Longs([])}})))
            a["owner_sha256"]["data/chunks.dat"] = digest(path)
            with self.assertRaisesRegex(ValueError, "forced-ticket"): verify_native(case, a, True)

    def test_native_nbt_rejects_truncation_and_duplicate_fields(self):
        with self.assertRaises(ValueError): Nbt(b"\x0a\0\0\x03\0\x01x\0").root()
        duplicate = b"\x0a\0\0" + (b"\x03\0\x01x" + struct.pack(">i", 1)) * 2 + b"\0"
        with self.assertRaisesRegex(ValueError, "duplicate"): Nbt(duplicate).root()

    def test_compressed_evidence_cannot_hide_trailing_stream(self):
        with self.assertRaises(ValueError): inflate(gzip.compress(raw_nbt({})) + b"trailing", 31)

    def test_native_uuid_has_exact_signed_int_array(self):
        self.assertEqual(WORKER, native_uuid(list(uuid_tag(WORKER))))
        with self.assertRaises(ValueError): native_uuid([0, 0, 0, True])

    def test_region_requires_internal_bounded_native_allocation(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "r.0.0.mca"; write_region(path, 20, 20, {"Position": Ints([20, 20]), "Entities": []})
            self.assertEqual([20, 20], region_chunk(path, 20, 20)["Position"])
            data = bytearray(path.read_bytes()); data[8196] = 130; path.write_bytes(data)
            with self.assertRaises(ValueError): region_chunk(path, 20, 20)

    def test_hashed_native_files_are_not_followed_through_symlinks(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp); (path / "actual").write_bytes(b"native"); (path / "link").symlink_to(path / "actual")
            with self.assertRaises(ValueError): digest(path / "link")


if __name__ == "__main__": unittest.main()
