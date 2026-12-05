"""Reader controls only. Synthetic tuples never qualify native gameplay."""
from __future__ import annotations

from copy import deepcopy
import gzip
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_npc_mining_restart import (CRYSTAL, MARKER, BODY_SHA, AFTER_SHA, CALLS_SHA,
                                      BILLING_BODY_SHA, BILLING_AFTER_SHA, BILLING_CALLS_SHA,
                                      NativeNbt, block_position, identity_rows,
                                      integer, inventory, marker, native_id, verify_fixture,
                                      native_economy, verify_transforms, verify_readiness, verify_archive, verify_flow, verify_snapshot,
                                      verify_headless_porter, verify_connected_porter, verify_porter_file_presence, region_entities)
from run_npc_mining_restart import archive_world, restore_original_capture


def uid(value: int) -> tuple:
    return struct.unpack(">iiii", uuid.UUID(int=value).bytes)


def nbt_payload(kind, value):
    if kind in (1, 3, 4):
        return struct.pack({1: ">b", 3: ">i", 4: ">q"}[kind], value)
    if kind in (5, 6):
        return struct.pack({5: ">f", 6: ">d"}[kind], value)
    if kind == 8:
        raw = value.encode("utf-8"); return struct.pack(">H", len(raw)) + raw
    if kind == 11:
        return struct.pack(">i", len(value)) + b"".join(struct.pack(">i", x) for x in value)
    if kind == 7:
        return struct.pack(">i", len(value)) + value
    if kind == 9:
        child, rows = value
        return bytes([child]) + struct.pack(">i", len(rows)) + b"".join(nbt_payload(child, row) for row in rows)
    if kind == 10:
        return b"".join(bytes([child]) + nbt_payload(8, key) + nbt_payload(child, row)
                        for key, (child, row) in value.items()) + b"\0"
    raise AssertionError(kind)


def marker_root(admission, *, schema_kind=3, clock_kind=4):
    typed = {k: (11, v) for k, v in admission.items() if k in ("id", "gate", "guild", "guild_owner", "team")}
    typed.update({k: (clock_kind, admission[k]) for k in ("claim_tick", "admitted_tick", "start_cycle", "policy_revision")})
    typed.update(schema=(schema_kind, admission["schema"]), end=(8, admission["end"]), crew=(9, (11, admission["crew"])))
    return b"\x0a\0\0" + nbt_payload(10, {"marker": (10, typed)})


def sample(rank=1, produced=1):
    # Independent literal controls for the former E example and the C portal
    # observed in the actual failed admission run. These are not native evidence.
    reserve, claim, cost, crystal = {1: (32, 100, 5, CRYSTAL),
                                   3: (72, 860, 65, "sololeveling:mana_crystal_c")}[rank]
    paid = 1_000_000 - claim
    f = {"schema": 1, "run": str(uuid.UUID(int=800)), "seed": 606,
         "guild": uid(1), "guild_owner": uid(2), "gate": uid(3), "team": uid(4),
         "session": uid(5), "porter": uid(6), "porter_body": uid(7), "claim_tick": 100,
         "captured_time": 3100, "initial_cycle": 0, "gate_rank": rank, "initial_reserve": reserve,
         "claim_cost": claim, "operating_cost": cost, "paid_balance": paid, "stone_slots": 2,
         "initial_porter_work": 0, "crew": [{"id": uid(i)} for i in range(20, 24)],
         "actors": [{"id": uid(i)} for i in (*range(20, 24), 6)]}
    porter_profile = {"hunterId": f["porter"], "slrGuildId": f["guild"], "status": "ACTIVE",
                      "presenceAnchored": 1, "presenceAmbient": 0, "presenceX": 600.0, "presenceY": 80.0,
                      "presenceZ": 345.5, "presenceLastSeenTick": 140}
    f["porter_anchor"] = {"x": 600.0, "y": 80.0, "z": 345.5}
    f["porter_dematerialized_tick"] = 140
    f["porter_profile_admitted"] = dict(porter_profile, presenceEntityId=f["porter_body"], presenceLastSeenTick=100)
    initial_body = {"id": "sololeveling:hunter", "UUID": f["porter_body"], "Health": 80.0,
                    "NeoForgeData": {"hs_managed_presence": 1, "hs_profile_id": native_id(f["porter"]), "hs_guild_id": native_id(f["guild"])}}
    f["porter_initial_presence"] = {"game_time": 100, "porter_profile": deepcopy(f["porter_profile_admitted"]),
        "connected_players": [], "observer_connection_registered": 0, "original_porter_body_present": 1,
        "porter_body_entity": initial_body}
    admission = {"schema": 1, "id": f["session"], "gate": f["gate"], "guild": f["guild"],
                 "guild_owner": f["guild_owner"], "team": f["team"], "crew": [uid(i) for i in range(20, 24)],
                 "claim_tick": 100, "admitted_tick": 100, "start_cycle": 0, "policy_revision": 1, "end": "NONE"}
    f["admission"] = admission
    operation = {"gateId": f["gate"], "guildId": f["guild"], "teamId": f["team"], "gateRank": rank,
                 "x": 601, "y": 80, "z": 344,
                 "claimedAtTick": 100, "lastMineTick": 100, "startCycle": 0, "active": 1,
                 "reserve": reserve, "stored": 0, "sessionCrystals": 0, "crew": f["crew"], MARKER: admission}
    stone = {"Items": [{"Slot": 0, "id": "minecraft:stone", "count": 64}, {"Slot": 1, "id": "minecraft:stone", "count": 64}]}
    native = {native_id(uid(i)): {"crystalsMined": 0} for i in range(20, 24)}
    baseline = {native_id(row["id"]): {"level": 1, "xp": 0, "rank": "E", "training": 0,
                                     "raids": 0, "wins": 0, "growth_training": 0} for row in f["actors"]}
    f.update(baseline_progress=baseline, captured_operation=deepcopy(operation),
             claim_operation=deepcopy(operation), captured_crew=deepcopy(native))
    captured = {"schema": 1, "run": f["run"], "stage": "capture", "name": "verified", "game_time": 3100, "cycle": 0,
                "balance": paid, "operation": deepcopy(operation), "guild": {"id": f["guild"], "ownerUUID": f["guild_owner"], "storage": stone},
                "guild_profile": {"slrGuildId": f["guild"], "treasury": paid, "totalOperatingExpenses": 0, "miningCrystals": 0},
                "profiles": deepcopy(native), "progress": deepcopy(baseline), "porter_work": 0, "chest": {"Items": []},
                "porter_profile": deepcopy(porter_profile), "connected_players": [],
                "original_porter_body_present": 0, "observer_connection_registered": 0}
    entry = deepcopy(captured); entry.update(stage="resume", name="entry")
    extracted = deepcopy(entry); extracted.update(name="extracted", game_time=6100, balance=paid-cost)
    extracted["operation"].update(lastMineTick=6100, reserve=reserve-produced, stored=produced, sessionCrystals=produced)
    extracted["guild_profile"].update(treasury=paid-cost, totalOperatingExpenses=cost, miningCrystals=produced)
    for p in extracted["profiles"].values():
        p["crystalsMined"] = max(1, produced // 4)
    delivered = deepcopy(extracted); delivered.update(name="delivered", game_time=6200, cycle=1, porter_work=1)
    delivered["porter_profile"]["presenceEntityId"] = uid(900)
    delivered["connected_players"] = [{"id": uid(901)}]
    delivered["observer_connection_registered"] = 1
    delivered["porter_body_entity"] = {"id": "sololeveling:hunter", "UUID": uid(900), "Health": 80.0,
        "NeoForgeData": {"hs_managed_presence": 1, "hs_profile_id": native_id(f["porter"]), "hs_guild_id": native_id(f["guild"])}}
    delivered["operation"]["stored"] = 0
    delivered["guild"]["storage"] = {"Items": [{"Slot": 0, "id": crystal, "count": produced}, {"Slot": 1, "id": "minecraft:stone", "count": 64}]}
    delivered["chest"] = {"Items": [{"Slot": 0, "id": "minecraft:stone", "count": 64}]}
    final = deepcopy(delivered); final.update(name="verified", game_time=6240)
    report = {"porter_control_cycle_before": 0, "porter_control_cycle_after": 1, "porter_cycle_disclosure": "Not a natural 24,000 tick interval",
              "porter_observer": native_id(uid(901)), "porter_rematerialized_body": native_id(uid(900)),
              "porter_observer_joined_tick": 6150, "porter_rematerialized_tick": 6160, "stage": "resume"}
    return f, captured, entry, extracted, delivered, final, report


def readiness_sample(stage="resume"):
    fixture, *_ = sample()
    initial = {"game_time": 3100, "fixture_chunk_request": False, "owners_ready": True,
               "entities_loaded": False, "position_ticking": False, "gate_present": False,
               "original_ownership_query_preserved": False, "billing_null": True, "porter_present": False,
               "last_mine_tick": fixture["claim_tick"], "reserve": fixture["initial_reserve"],
               "stored": 0, "balance": fixture["paid_balance"]}
    waiting = dict(initial, game_time=3120, fixture_chunk_request=True)
    loaded = dict(waiting, game_time=3122, entities_loaded=True, position_ticking=True,
                  gate_present=stage != "cold-missing", original_ownership_query_preserved=stage != "cold-missing")
    loading = {"gate": native_id(fixture["gate"]), "dimension": "minecraft:overworld",
               "requested_tick": 3120, "chunk_x": 37, "chunk_z": 21,
               "api": "ServerLevel.setChunkForced/getChunk",
               "chunks": [{"x": x, "z": z, "forced_before": False, "forced_after": True}
                          for x in range(36, 39) for z in range(20, 23)]}
    return fixture, {"stage": stage, "boot_time": 3100, "verified_time": 6240,
                     "chunk_loading": loading, "readiness": [initial, waiting, loaded]}


class MiningReaderTests(unittest.TestCase):
    def test_native_loading_request_is_bounded_to_each_saved_operation(self):
        for stage in ("resume", "cold-roster", "cold-missing"):
            fixture, report = readiness_sample(stage)
            verify_readiness(report, fixture)
        fixture, report = readiness_sample()
        edits = [lambda r: r["chunk_loading"].update(gate=str(uuid.UUID(int=999))),
                 lambda r: r["chunk_loading"].update(dimension="minecraft:the_nether"),
                 lambda r: r["chunk_loading"].update(chunk_x=38),
                 lambda r: r["chunk_loading"]["chunks"].pop(),
                 lambda r: r["chunk_loading"]["chunks"].append(deepcopy(r["chunk_loading"]["chunks"][0])),
                 lambda r: r["chunk_loading"]["chunks"][1].update(x=36, z=20),
                 lambda r: r["chunk_loading"]["chunks"][0].update(forced_after=False)]
        for edit in edits:
            wrong = deepcopy(report); edit(wrong)
            with self.assertRaises(ValueError):
                verify_readiness(wrong, fixture)

    def test_chunk_request_alone_cannot_substitute_for_actual_async_readiness(self):
        fixture, report = readiness_sample()
        for field in ("owners_ready", "entities_loaded", "position_ticking"):
            wrong = deepcopy(report); wrong["readiness"][-1][field] = False
            with self.assertRaises(ValueError):
                verify_readiness(wrong, fixture)
        wrong = deepcopy(report); wrong["readiness"].pop()
        with self.assertRaises(ValueError):
            verify_readiness(wrong, fixture)

    def test_pending_cold_load_cannot_spend_extract_or_rebase_the_original_clock(self):
        fixture, report = readiness_sample()
        for field, change in (("last_mine_tick", 1), ("reserve", -1), ("stored", 1), ("balance", -5)):
            wrong = deepcopy(report); wrong["readiness"][1][field] += change
            with self.assertRaises(ValueError):
                verify_readiness(wrong, fixture)

    def test_loading_request_order_and_native_boolean_types_are_required(self):
        fixture, report = readiness_sample()
        edits = [lambda r: r["chunk_loading"].update(requested_tick=3099),
                 lambda r: r["chunk_loading"].update(requested_tick=6241),
                 lambda r: r["chunk_loading"].update(requested_tick=3123),
                 lambda r: r["readiness"][0].update(fixture_chunk_request=True),
                 lambda r: r["readiness"][-1].update(fixture_chunk_request=False),
                 lambda r: r["readiness"][-1].update(game_time=3119),
                 lambda r: r["readiness"][-1].update(entities_loaded=1),
                 lambda r: r["chunk_loading"]["chunks"][0].update(forced_after=1)]
        for edit in edits:
            wrong = deepcopy(report); edit(wrong)
            with self.assertRaises(ValueError):
                verify_readiness(wrong, fixture)

    def test_loaded_missing_gate_is_distinct_from_a_successful_native_reappearance(self):
        fixture, missing = readiness_sample("cold-missing")
        verify_readiness(missing, fixture)
        wrong = deepcopy(missing); wrong["stage"] = "resume"
        with self.assertRaises(ValueError):
            verify_readiness(wrong, fixture)
        wrong = deepcopy(missing); wrong["readiness"][-1].update(gate_present=True, original_ownership_query_preserved=True)
        with self.assertRaises(ValueError):
            verify_readiness(wrong, fixture)
        wrong = deepcopy(missing); wrong["readiness"][-1]["billing_null"] = False
        with self.assertRaises(ValueError):
            verify_readiness(wrong, fixture)

    def test_initial_presence_is_immediate_when_native_cleanup_precedes_stable_progress_snapshot(self):
        f, c, *_ = sample()
        early = deepcopy(f); early["porter_dematerialized_tick"] = 101
        stable = deepcopy(c); stable.update(name="admitted", game_time=102)
        verify_fixture(early)
        verify_snapshot(stable, early, early["run"], "capture", "admitted")
        late = deepcopy(stable); late.update(f["porter_initial_presence"]); late["game_time"] = 102
        verify_snapshot(late, f, f["run"], "capture", "admitted")
        with self.assertRaises((ValueError, AssertionError)):
            verify_snapshot(late, early, early["run"], "capture", "admitted")
        wrong = deepcopy(f); wrong["porter_initial_presence"]["game_time"] = 102
        with self.assertRaises((ValueError, AssertionError)):
            verify_fixture(wrong)

    def test_headless_anchor_requires_genuine_absence_and_exact_original_identity(self):
        f, c, *_ = sample()
        verify_headless_porter(c, f)
        changes = [lambda s: s["porter_profile"].update(presenceEntityId=f["porter_body"]),
                   lambda s: s["porter_profile"].update(presenceX=600.5),
                   lambda s: s["porter_profile"].update(hunterId=uid(999)),
                   lambda s: s["porter_profile"].update(slrGuildId=uid(999)),
                   lambda s: s.update(porter_body_entity={}),
                   lambda s: s.update(original_porter_body_present=1),
                   lambda s: s.update(connected_players=[{"id": uid(901)}]),
                   lambda s: s.update(observer_connection_registered=1)]
        for change in changes:
            row = deepcopy(c); change(row)
            with self.assertRaises((ValueError, AssertionError, KeyError)):
                verify_headless_porter(row, f)

    def test_actual_saved_presence_distinguishes_headless_profile_from_later_native_body(self):
        f, c, e, x, d, z, r = sample()
        verify_porter_file_presence(f, {"stage": "capture"}, c, c["porter_profile"], [])
        verify_porter_file_presence(f, r, z, z["porter_profile"], [z["porter_body_entity"]])
        for bodies in ([], [z["porter_body_entity"], z["porter_body_entity"]],
                       [dict(z["porter_body_entity"], UUID=f["porter_body"])]):
            with self.assertRaises((ValueError, AssertionError)):
                verify_porter_file_presence(f, r, z, z["porter_profile"], bodies)
        with self.assertRaises((ValueError, AssertionError)):
            verify_porter_file_presence(f, {"stage": "capture"}, c, c["porter_profile"], [z["porter_body_entity"]])

    def test_new_body_must_belong_to_same_profile_and_cannot_resurrect_old_uuid(self):
        f, c, e, x, d, z, r = sample()
        verify_connected_porter(z, f, r)
        changes = [lambda s: s["porter_body_entity"]["NeoForgeData"].update(hs_profile_id=native_id(uid(999))),
                   lambda s: s["porter_body_entity"]["NeoForgeData"].update(hs_guild_id=native_id(uid(999))),
                   lambda s: s["porter_body_entity"]["NeoForgeData"].update(hs_managed_presence=0),
                   lambda s: s["porter_body_entity"].update(Health=0),
                   lambda s: s["porter_profile"].update(presenceEntityId=f["porter_body"]),
                   lambda s: s.update(original_porter_body_present=1)]
        for change in changes:
            row = deepcopy(z); change(row)
            with self.assertRaises((ValueError, AssertionError)):
                verify_connected_porter(row, f, r)
        wrong = deepcopy(r); wrong["porter_rematerialized_body"] = native_id(f["porter_body"])
        with self.assertRaises((ValueError, AssertionError)):
            verify_connected_porter(z, f, wrong)

    def test_observer_is_separate_connected_and_strictly_after_paid_extraction(self):
        for field, value in (("porter_observer_joined_tick", 6100), ("porter_rematerialized_tick", 6149),
                             ("porter_observer", native_id(uid(2))), ("porter_observer", native_id(uid(6)))):
            values = sample(); values[-1][field] = value
            with self.assertRaises((ValueError, AssertionError)):
                verify_flow(*values)
        for changes in ({"observer_connection_registered": 0}, {"connected_players": []},
                        {"connected_players": [{"id": uid(901)}, {"id": uid(902)}]}):
            values = sample(); values[5].update(changes)
            with self.assertRaises((ValueError, AssertionError)):
                verify_flow(*values)

    def test_native_entity_region_scans_all_allocated_chunks_and_rejects_duplicate_uuid(self):
        def region(second_id):
            result = bytearray(8192)
            for index, body_id in enumerate((uid(7), second_id)):
                payload = b"\x0a\0\0" + nbt_payload(10, {"Position": (11, (32 + index, 0)),
                    "Entities": (9, (10, [{"UUID": (11, body_id), "id": (8, "sololeveling:hunter")}]))})
                data = struct.pack(">I", len(payload) + 1) + b"\x03" + payload
                result[index * 4:index * 4 + 4] = ((index + 2) << 8 | 1).to_bytes(4, "big")
                result.extend(data + bytes(4096 - len(data)))
            return bytes(result)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "r.1.0.mca"; path.write_bytes(region(uid(8)))
            self.assertEqual([native_id(e["UUID"]) for e in region_entities(path, 1, 0)],
                             [native_id(uid(7)), native_id(uid(8))])
            path.write_bytes(region(uid(7)))
            with self.assertRaises((ValueError, AssertionError)):
                region_entities(path, 1, 0)

    def test_actual_c_portal_literal_costs_and_original_crystal_are_accepted(self):
        values = sample(3, 2); f, c, e, x, d, z, r = values
        verify_fixture(f)
        for row in (c, e, x, d, z):
            verify_snapshot(row, f, f["run"], row["stage"], row["name"])
        result = verify_flow(*values)
        self.assertEqual(result["operating_payment"], 65)
        self.assertEqual(result["native_crystal_item"], "sololeveling:mana_crystal_c")
        self.assertEqual(result["produced_crystals"], 2)

    def test_pinned_rank_table_preserves_high_rank_crystal_cap_and_native_rounding(self):
        expected = [(32, 100, 5, "e"), (48, 190, 10, "d"), (72, 860, 65, "c"),
                    (110, 4_000, 200, "b"), (160, 10_000, 540, "a"),
                    (240, 30_500, 1_450, "s"), (300, 38_500, 1_800, "s"),
                    (380, 48_500, 2_150, "s"), (480, 61_500, 2_850, "s")]
        for rank, (reserve, claim, cost, crystal) in enumerate(expected, 1):
            with self.subTest(rank=rank):
                actual = native_economy(rank)
                self.assertEqual((actual["reserve"], actual["claim_cost"], actual["operating_cost"], actual["crystal"]),
                                 (reserve, claim, cost, "sololeveling:mana_crystal_"+crystal))
        for invalid in (True, 0, 10, 1.0, "3"):
            with self.assertRaises((ValueError, AssertionError)):
                native_economy(invalid)

    def test_e_rank_cost_item_or_reserve_cannot_be_substituted_for_c_native_output(self):
        for field, value in (("initial_reserve", 32), ("claim_cost", 100), ("operating_cost", 5)):
            f, *_ = sample(3, 2); f[field] = value
            with self.assertRaises((ValueError, AssertionError)):
                verify_fixture(f)
        values = sample(3, 2); values[5]["guild"]["storage"]["Items"][0]["id"] = CRYSTAL
        with self.assertRaises((ValueError, AssertionError)):
            verify_flow(*values)
        values = sample(3, 2); values[3]["balance"] += 60
        with self.assertRaises((ValueError, AssertionError)):
            verify_flow(*values)

    def test_both_actual_transformed_methods_are_required_without_cross_substitution(self):
        original = {"transform": {"method": "wrapped$advanceMiningOperation", "before_sha256": BODY_SHA,
                                 "after_sha256": AFTER_SHA, "original_calls_sha256": CALLS_SHA, "patched_comparisons": 1},
                    "billing_transform": {"method": "persistentOperation", "before_sha256": BILLING_BODY_SHA,
                                          "after_sha256": BILLING_AFTER_SHA, "original_calls_sha256": BILLING_CALLS_SHA,
                                          "guarded_defaults": 1}}
        verify_transforms(original)
        missing = deepcopy(original); missing.pop("billing_transform")
        with self.assertRaises((ValueError, AssertionError)):
            verify_transforms(missing)
        for field, value in (("original_calls_sha256", CALLS_SHA), ("after_sha256", AFTER_SHA),
                             ("method", "migrateLegacyMiningOperation"), ("guarded_defaults", True),
                             ("guarded_defaults", 2)):
            wrong = deepcopy(original); wrong["billing_transform"][field] = value
            with self.assertRaises((ValueError, AssertionError)):
                verify_transforms(wrong)

    def test_original_paid_partial_interval_and_conserved_porter_control(self):
        f, c, e, x, d, z, r = sample(); verify_fixture(f)
        for row in (c, e, x, d, z):
            verify_snapshot(row, f, f["run"], row["stage"], row["name"])
        result = verify_flow(f, c, e, x, d, z, r)
        self.assertEqual(result["actual_native_ticks"], 6000)
        self.assertEqual(result["produced_crystals"], 1)
        self.assertFalse(result["delivery_xp_claimed"])
        self.assertFalse(result["natural_society_cycle_cadence_qualified"])

    def test_fresh_native_completion_keeps_original_credit_before_crew_release(self):
        f, c, e, x, d, z, r = sample()
        for row in (x, d, z):
            row["operation"][MARKER]["end"] = "NATIVE_COMPLETION"
            row["operation"]["crew"] = []; row["operation"]["active"] = 0
        self.assertEqual(verify_flow(f, c, e, x, d, z, r)["collected_crystals"], 1)

    def test_shortened_cadence_and_rebased_saved_departure_rejected(self):
        for mutation in ("early", "rebased"):
            values = sample(); f, c, e, x, d, z, r = values
            if mutation == "early":
                x["game_time"] = 6099
            else:
                e["operation"]["lastMineTick"] = 3100
            with self.assertRaises((ValueError, AssertionError)):
                verify_flow(*values)

    def test_unpaid_output_and_wrong_original_treasury_rejected(self):
        values = sample(); values[3]["balance"] += 5
        with self.assertRaises((ValueError, AssertionError)):
            verify_flow(*values)
        f, c, *_ = sample(); c["guild_profile"]["treasury"] += 100
        with self.assertRaises((ValueError, AssertionError)):
            verify_snapshot(c, f, f["run"], "capture", "verified")

    def test_seeded_stock_duplicate_crystals_and_discarded_stone_rejected(self):
        for mutation in ("seeded", "duplicated", "discarded"):
            values = sample(); f, c, e, x, d, z, r = values
            if mutation == "seeded":
                c["operation"]["stored"] = 1
            elif mutation == "duplicated":
                z["guild"]["storage"]["Items"][0]["count"] = 2
            else:
                z["chest"]["Items"] = []
            with self.assertRaises((ValueError, AssertionError)):
                verify_flow(*values)

    def test_earned_xp_or_foreign_body_progress_cannot_hide_in_same_receipt(self):
        f, c, *_ = sample(); first = next(iter(c["progress"])); c["progress"][first]["xp"] = 1
        with self.assertRaises((ValueError, AssertionError)):
            verify_snapshot(c, f, f["run"], "capture", "verified")

    def test_consumer_cycle_and_replay_boundary_are_exactly_disclosed(self):
        values = sample(); values[-1]["porter_control_cycle_after"] = 2
        with self.assertRaises((ValueError, AssertionError)):
            verify_flow(*values)
        values = sample(); values[-2]["game_time"] = 6239
        with self.assertRaises((ValueError, AssertionError)):
            verify_flow(*values)

    def test_original_marker_wire_types_and_unknown_schema_remain_strict(self):
        f, *_ = sample()
        reader = NativeNbt(gzip.compress(marker_root(f["admission"]), mtime=0)); root = reader.root()
        marker(root["marker"], f, end="NONE", types=reader.types, path=("marker",))
        for changed in (dict(schema_kind=1), dict(clock_kind=3)):
            reader = NativeNbt(marker_root(f["admission"], **changed), compressed=False); root = reader.root()
            with self.assertRaises((ValueError, AssertionError)):
                marker(root["marker"], f, end="NONE", types=reader.types, path=("marker",))
        for key, value in (("schema", 2), ("end", "FUTURE"), ("gate", uid(900))):
            wrong = deepcopy(f["admission"]); wrong[key] = value
            with self.assertRaises((ValueError, AssertionError)):
                marker(wrong, f, end=wrong["end"])

    def test_rejected_saved_session_cannot_be_read_as_active_again(self):
        f, *_ = sample(); closed = deepcopy(f["admission"]); closed["end"] = "IDENTITY_CHANGED"
        marker(closed, f, end="IDENTITY_CHANGED")
        with self.assertRaises((ValueError, AssertionError)):
            marker(closed, f, end="NONE")
        wrong = deepcopy(f["admission"]); wrong["claim_tick"] += 1
        with self.assertRaises((ValueError, AssertionError)):
            marker(wrong, f, end="NONE")

    def test_duplicate_native_crew_and_aliases_fail(self):
        f, *_ = sample(); f["crew"][1] = f["crew"][0]
        with self.assertRaises((ValueError, AssertionError)):
            identity_rows(f["crew"])
        f, *_ = sample(); f["porter_body"] = f["gate"]
        with self.assertRaises((ValueError, AssertionError)):
            verify_fixture(f)

    def test_nbt_duplicate_fields_trailing_bytes_and_wrong_array_bounds_fail(self):
        field = b"\x03\x00\x01a" + struct.pack(">i", 1)
        bad = [b"\x0a\0\0" + field + field + b"\0",
               b"\x0a\0\0\0x", b"\x0a\0\0\x07\x00\x01a" + struct.pack(">i", -1)]
        for raw in bad:
            with self.assertRaises((ValueError, AssertionError)):
                NativeNbt(raw, compressed=False).root()
        raw = b"\x0a\0\0" + nbt_payload(10, {"life": (7, b'{"people":[]}')})
        self.assertEqual(NativeNbt(raw, compressed=False).root()["life"], b'{"people":[]}')

    def test_duplicate_slots_boolean_pid_and_signed_positions_are_checked(self):
        with self.assertRaises((ValueError, AssertionError)):
            inventory({"Items": [{"Slot": 1, "id": CRYSTAL, "count": 1}, {"Slot": 1, "id": CRYSTAL, "count": 1}]})
        with self.assertRaises((ValueError, AssertionError)):
            integer(True, 1)
        packed = ((-30 & ((1 << 26) - 1)) << 38) | ((-42 & ((1 << 26) - 1)) << 12) | (-5 & 4095)
        self.assertEqual(block_position(packed), (-30, -5, -42))

    def test_complete_original_archive_roundtrip_and_path_escape_denial(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder); world = root / "native-world"; world.mkdir()
            (world / "level.dat").write_bytes(b"original opaque native bytes")
            archive = root / "capture-world.zip"; manifest = archive_world(world, archive)
            restored = root / "restored"; restore_original_capture(restored, archive, manifest)
            self.assertEqual((restored / "level.dat").read_bytes(), (world / "level.dat").read_bytes())
            with self.assertRaises((ValueError, AssertionError)):
                restore_original_capture(restored, archive, manifest)
            bad = root / "bad.zip"
            with zipfile.ZipFile(bad, "x") as output:
                output.writestr("../escaped", b"x")
            from verify_npc_mining_restart import digest
            import hashlib
            forged = {"sha256": digest(bad), "files": {"../escaped": hashlib.sha256(b"x").hexdigest()}}
            with self.assertRaises((ValueError, AssertionError)):
                restore_original_capture(root / "bad-world", bad, forged)
            self.assertFalse((root / "escaped").exists())

    def test_full_archive_is_independently_bound_to_each_original_owner(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder); world = root / "world"; world.mkdir()
            for index in range(6):
                (world / f"original-{index}.dat").write_bytes(bytes([index]) * 30)
            archive = root / "capture-world.zip"; saved = archive_world(world, archive)
            verify_archive(root, "capture", saved, saved["files"])
            wrong = dict(saved["files"]); wrong["original-0.dat"] = "0" * 64
            with self.assertRaises((ValueError, AssertionError)):
                verify_archive(root, "capture", saved, wrong)
            changed = deepcopy(saved); changed["files"]["original-0.dat"] = "0" * 64
            with self.assertRaises((ValueError, AssertionError)):
                verify_archive(root, "capture", changed, saved["files"])


if __name__ == "__main__":
    unittest.main()
