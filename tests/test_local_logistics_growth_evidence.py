"""Independent reader controls; synthetic values are never native gameplay evidence."""
from copy import deepcopy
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
from verify_local_logistics_growth import (
    INT_FIELDS, MARKER, TEXT_FIELDS, awarded, live_region, live_region_entities, progression, receipt_event, strict_json,
    validate_award, validate_operation_state, validate_policy, validate_receipt, validate_terminal_transition, verify_case,
)


def receipt(**changes):
    row = dict(rule="native-local-porter-v1", hunter=str(uuid.UUID(int=1)), body=str(uuid.UUID(int=2)),
               guild=str(uuid.UUID(int=3)), gate=str(uuid.UUID(int=4)), claim_tick=99, session_cycle=0,
               last_mine_tick=6099, collected_tick=6147, cycle=1, previous_work_cycle=-1, policy_revision=2,
               rank=3, crystal="sololeveling:mana_crystal_c", offered=1, delivered=1,
               stored_before=1, stored_after=0, storage_before=0, storage_after=1,
               reserve=71, session_crystals=1, treasury=999075)
    row.update(changes); row["event"] = receipt_event(row)
    return row


def evolution(**changes):
    value = dict(schema=1, curve="native-quadratic-continuation-v1", level="1", xp="23", fractional_xp=0,
                 efficiency_permille=1050, initial_native_level=1, initial_awakening_power=100,
                 initial_power_ceiling=200, initial_combat_power=100)
    value.update(changes)
    return value


def completion(before, source, level, xp, fraction):
    result = deepcopy(before)
    result.update(schema=4, level=str(level), xp=str(xp), fractional_xp=fraction, local_logistics=source)
    return result


def policy():
    return dict(schema=7, revision=2, npc_growth=1, monster_growth=0, factions=0,
                supernatural_combat=0, npc_partial_authority=0, npc_complete_authority=0, npc_logistics=1)


def native_field(kind, value):
    if kind in (3, 4):
        return struct.pack(">i" if kind == 3 else ">q", value)
    if kind == 8:
        raw = value.encode("utf-8")
        return struct.pack(">H", len(raw)) + raw
    if kind in (11, 12):
        return struct.pack(">i", len(value)) + b"".join(struct.pack(">i" if kind == 11 else ">q", item) for item in value)
    if kind == 9:
        child, items = value
        return bytes([child]) + struct.pack(">i", len(items)) + b"".join(native_field(child, item) for item in items)
    if kind == 10:
        return b"".join(bytes([child]) + native_field(8, key) + native_field(child, item)
                        for key, (child, item) in value.items()) + b"\0"
    raise AssertionError(kind)


def terrain_chunk(x=0, z=0):
    return b"\x0a\0\0" + native_field(10, {"xPos": (3, x), "zPos": (3, z), "block_entities": (9, (10, []))})


def entity_chunk(x=0, z=0, identity=1):
    actor = {"UUID": (11, struct.unpack(">iiii", uuid.UUID(int=identity).bytes))}
    return b"\x0a\0\0" + native_field(10, {"Position": (11, (x, z)), "Entities": (9, (10, [actor]))})


def flushed_region(chunks, *, mode=2, padded=False):
    raw = bytearray(8192)
    offset = 2
    for slot, plain in chunks:
        payload = gzip.compress(plain, mtime=0) if mode == 1 else zlib.compress(plain) if mode == 2 else plain
        record = struct.pack(">I", len(payload) + 1) + bytes([mode]) + payload
        sectors = (len(record) + 4095) // 4096
        raw[slot * 4:slot * 4 + 4] = ((offset << 8) | sectors).to_bytes(4, "big")
        if len(raw) < offset * 4096:
            raw.extend(bytes(offset * 4096 - len(raw)))
        raw.extend(record)
        offset += sectors
    if padded:
        raw.extend(bytes((-len(raw)) % 4096))
    return bytes(raw)


class NativeOperationLifecycleControls(unittest.TestCase):
    """Corruption controls only; these values are not retained native observations."""
    def setUp(self):
        uid = lambda n: str(uuid.UUID(int=n))
        wire = lambda n: struct.unpack(">iiii", uuid.UUID(int=n).bytes)
        self.report = dict(guild=uid(1), guild_owner=uid(2), team=uid(3), crew=[uid(n) for n in range(10, 14)])
        self.claim = dict(gate=uid(4), claim_tick=99)
        permission = dict(schema=1, id=wire(5), gate=wire(4), guild=wire(1), guild_owner=wire(2), team=wire(3),
                          crew=[wire(n) for n in range(10, 14)], claim_tick=99, admitted_tick=99,
                          start_cycle=0, policy_revision=1, end="NONE")
        self.delivered = dict(gateId=wire(4), guildId=wire(1), teamId=wire(3), claimedAtTick=99,
                              active=1, startCycle=0, crew=[{"id": member} for member in permission["crew"]],
                              stored=0, reserve=71, gateRank=3, sessionCrystals=1, sessionAccidents=0, lastMineTick=6099)
        self.delivered[MARKER] = permission
        self.replay = deepcopy(self.delivered)
        self.replay.update(active=0, startCycle=-1, crew=[], sessionCrystals=0, lastMineTick=6181)
        self.replay[MARKER]["end"] = "POLICY_CHANGED"

    def validate(self, op, phase="replayed", types=None):
        validate_operation_state(op, self.report, self.claim, phase, 1, types)

    def types(self, op):
        result = {(key,): kind for key, kind in dict(gateId=11, guildId=11, teamId=11, claimedAtTick=4,
                  active=1, startCycle=4, crew=9, stored=3, reserve=3, gateRank=3,
                  sessionCrystals=3, sessionAccidents=3, lastMineTick=4).items()}
        if "billingPlayerId" in op: result[("billingPlayerId",)] = 11
        result.update({(MARKER, key): kind for key, kind in dict(schema=3, id=11, gate=11, guild=11,
                      guild_owner=11, team=11, crew=9, claim_tick=4, admitted_tick=4, start_cycle=4, policy_revision=4, end=8).items()})
        result.update({(MARKER, "crew", str(i)): 11 for i in range(4)})
        return result

    def test_original_active_phases_and_terminal_null_default_are_distinct(self):
        for phase in ("baseline", "extracted", "delivered"):
            self.validate(self.delivered, phase, self.types(self.delivered))
        self.validate(self.replay, types=self.types(self.replay))
        validate_terminal_transition(self.delivered, self.replay, 6181)

    def test_only_stopped_original_guild_owner_default_is_accepted(self):
        self.replay["billingPlayerId"] = self.replay[MARKER]["guild_owner"]
        self.validate(self.replay, types=self.types(self.replay))
        validate_terminal_transition(self.delivered, self.replay, 6181)

    def test_owner_billing_is_rejected_during_every_active_phase(self):
        self.delivered["billingPlayerId"] = self.delivered[MARKER]["guild_owner"]
        for phase in ("baseline", "extracted", "delivered"):
            with self.subTest(phase=phase), self.assertRaises(ValueError):
                self.validate(self.delivered, phase)

    def test_terminal_observer_or_worker_or_foreign_billing_is_rejected(self):
        for identity in (10, 20, 99):
            self.replay["billingPlayerId"] = struct.unpack(">iiii", uuid.UUID(int=identity).bytes)
            with self.subTest(identity=identity), self.assertRaises(ValueError):
                self.validate(self.replay)

    def test_terminal_session_cannot_reactivate_or_retain_work_fields(self):
        for field, value in (("active", 1), ("startCycle", 0), ("crew", self.delivered["crew"]),
                             ("stored", 1), ("sessionCrystals", 1), ("sessionAccidents", 1)):
            changed = deepcopy(self.replay); changed[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError): self.validate(changed)

    def test_terminal_reason_must_be_the_actual_explicit_policy_stop(self):
        for end in ("NONE", "NATIVE_COMPLETION", "IDENTITY_CHANGED", "UNAVAILABLE", "RIGHTS_CHANGED", "CLOCK_CHANGED", "future"):
            changed = deepcopy(self.replay); changed[MARKER]["end"] = end
            with self.subTest(end=end), self.assertRaises(ValueError): self.validate(changed)

    def test_live_phase_cannot_borrow_a_closed_marker(self):
        changed = deepcopy(self.delivered); changed[MARKER]["end"] = "POLICY_CHANGED"
        with self.assertRaises(ValueError): self.validate(changed, "delivered")

    def test_original_operation_and_admission_owners_are_independently_bound(self):
        other = struct.unpack(">iiii", uuid.UUID(int=99).bytes)
        for key in ("gateId", "guildId", "teamId"):
            changed = deepcopy(self.replay); changed[key] = other
            with self.subTest(key=key), self.assertRaises(ValueError): self.validate(changed)
        for key in ("gate", "guild", "guild_owner", "team"):
            changed = deepcopy(self.replay); changed[MARKER][key] = other
            with self.subTest(marker=key), self.assertRaises(ValueError): self.validate(changed)

    def test_admitted_crew_cannot_be_replaced_reordered_or_duplicated(self):
        crew = self.replay[MARKER]["crew"]
        for members in (crew[:3], crew[::-1], [crew[0]] * 4):
            changed = deepcopy(self.replay); changed[MARKER]["crew"] = members
            with self.subTest(crew=members), self.assertRaises(ValueError): self.validate(changed)

    def test_future_admission_and_wrong_claim_are_rejected(self):
        for key, value in (("claim_tick", 100), ("admitted_tick", 100), ("start_cycle", 2), ("policy_revision", 0)):
            changed = deepcopy(self.replay); changed[MARKER][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): self.validate(changed)

    def test_native_primitive_types_are_required_for_terminal_fields(self):
        self.replay["billingPlayerId"] = self.replay[MARKER]["guild_owner"]
        original = self.types(self.replay)
        for key in original:
            wrong = original.copy(); wrong[key] = 3 if original[key] != 3 else 4
            with self.subTest(key=key), self.assertRaises(ValueError): self.validate(self.replay, types=wrong)

    def test_replay_cannot_substitute_an_otherwise_valid_admission(self):
        for key, value in (("id", struct.unpack(">iiii", uuid.UUID(int=99).bytes)), ("policy_revision", 2), ("start_cycle", 1)):
            changed = deepcopy(self.replay); changed[MARKER][key] = value
            self.validate(changed)
            with self.subTest(key=key), self.assertRaises(ValueError):
                validate_terminal_transition(self.delivered, changed, 6181)

    def test_equal_float_reserve_or_rank_cannot_substitute_native_int(self):
        for key in ("reserve", "gateRank"):
            changed = deepcopy(self.replay); changed[key] = float(changed[key])
            wrong_types = self.types(changed); wrong_types[(key,)] = 6
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.validate(changed, types=wrong_types)

    def test_native_stop_clock_is_exact_and_cannot_be_rewound_or_advanced(self):
        for tick in (6099, 6180, 6182, 12181):
            changed = deepcopy(self.replay); changed["lastMineTick"] = tick
            with self.subTest(tick=tick), self.assertRaises(ValueError):
                validate_terminal_transition(self.delivered, changed, 6181)

    def test_terminal_observation_cannot_change_finite_reserve_or_cargo(self):
        for key, value in (("reserve", 70), ("reserve", 72), ("stored", 1)):
            changed = deepcopy(self.replay); changed[key] = value
            with self.subTest(key=key, value=value), self.assertRaises(ValueError):
                validate_terminal_transition(self.delivered, changed, 6181)


class LiveRegionReaderControls(unittest.TestCase):
    def test_native_open_and_closed_padding_have_identical_complete_chunks(self):
        for mode in (1, 2, 3):
            with self.subTest(mode=mode):
                opened = flushed_region([(0, terrain_chunk())], mode=mode)
                closed = flushed_region([(0, terrain_chunk())], mode=mode, padded=True)
                self.assertNotEqual(0, len(opened) % 4096)
                self.assertEqual(live_region(opened, 0, 0), live_region(closed, 0, 0))
                self.assertEqual(0, live_region(opened, 0, 0)[(0, 0)]["xPos"])

    def test_native_old_unallocated_tail_does_not_supply_current_payload(self):
        raw = flushed_region([(0, terrain_chunk())])
        # Native writes may reuse a lower sector and leave a prior allocation's
        # tail in the open file. Only current header slots establish authority.
        older_tail = raw + bytes(12288 - len(raw)) + b"old released allocation"
        self.assertEqual(live_region(raw, 0, 0), live_region(older_tail, 0, 0))

    def test_every_allocated_chunk_is_parsed_including_unselected_slots(self):
        good = flushed_region([(0, terrain_chunk()), (1, terrain_chunk(1, 0))])
        self.assertEqual({(0, 0), (1, 0)}, set(live_region(good, 0, 0)))
        malformed_other = flushed_region([(0, terrain_chunk()), (1, terrain_chunk(1, 0) + b"trailing")])
        with self.assertRaisesRegex(ValueError, "Trailing bytes"):
            live_region(malformed_other, 0, 0)

    def test_cut_payload_is_not_mistaken_for_omitted_final_sector_padding(self):
        original = flushed_region([(0, terrain_chunk())])
        for removed in (1, 2, 8):
            with self.subTest(removed=removed), self.assertRaises(ValueError):
                live_region(original[:-removed], 0, 0)

    def test_shortened_compressed_stream_fails_even_with_a_matching_declared_size(self):
        raw = bytearray(flushed_region([(0, terrain_chunk())]))
        size = int.from_bytes(raw[8192:8196], "big")
        raw[8192:8196] = (size - 1).to_bytes(4, "big")
        with self.assertRaisesRegex(ValueError, "incomplete original live chunk compression"):
            live_region(bytes(raw[:-1]), 0, 0)

    def test_trailing_compressed_member_or_bytes_are_rejected(self):
        for suffix in (b"garbage", zlib.compress(terrain_chunk())):
            with self.subTest(suffix=suffix[:8]):
                raw = bytearray(flushed_region([(0, terrain_chunk())]))
                size = int.from_bytes(raw[8192:8196], "big")
                raw[8192:8196] = (size + len(suffix)).to_bytes(4, "big")
                raw.extend(suffix)
                with self.assertRaises(ValueError): live_region(bytes(raw), 0, 0)

    def test_declared_header_sectors_must_match_actual_native_buffer_size(self):
        raw = bytearray(flushed_region([(0, terrain_chunk())], padded=True))
        raw[3] = 2
        raw.extend(bytes(4096))
        with self.assertRaisesRegex(ValueError, "inconsistent original live chunk payload"):
            live_region(bytes(raw), 0, 0)

    def test_header_offsets_cannot_escape_or_overlap_header_or_another_chunk(self):
        original = flushed_region([(0, terrain_chunk()), (1, terrain_chunk(1, 0))])
        for location in (1, (1 << 8) | 1, (2 << 8), (20 << 8) | 1):
            bad = bytearray(original); bad[:4] = location.to_bytes(4, "big")
            with self.subTest(location=location), self.assertRaises(ValueError): live_region(bytes(bad), 0, 0)
        bad = bytearray(original); bad[4:8] = bad[:4]
        with self.assertRaisesRegex(ValueError, "Overlapping"):
            live_region(bytes(bad), 0, 0)

    def test_bad_compression_external_stub_and_broken_nbt_fail_closed(self):
        for mode in (0, 4, 128, 130):
            raw = bytearray(flushed_region([(0, terrain_chunk())])); raw[8196] = mode
            with self.subTest(mode=mode), self.assertRaises(ValueError): live_region(bytes(raw), 0, 0)
        with self.assertRaises(ValueError): live_region(flushed_region([(0, b"not NBT")]), 0, 0)
        with self.assertRaises(ValueError): live_region(flushed_region([(0, terrain_chunk()[:-1])]), 0, 0)

    def test_malformed_or_cut_region_headers_are_rejected(self):
        for raw in (b"", bytes(8191), bytes(8192) + b"x"):
            if len(raw) > 8192:
                raw = bytearray(raw); raw[:4] = ((2 << 8) | 1).to_bytes(4, "big"); raw = bytes(raw)
            with self.subTest(size=len(raw)), self.assertRaises(ValueError): live_region(raw, 0, 0)

    def test_original_chunk_coordinates_must_match_every_header_slot(self):
        with self.assertRaises(ValueError): live_region(flushed_region([(0, terrain_chunk(1, 0))]), 0, 0)
        with self.assertRaises(ValueError): live_region(flushed_region([(0, terrain_chunk())]), 1, 0)
        with self.assertRaises(ValueError): live_region_entities(flushed_region([(0, entity_chunk(1, 0))]), 0, 0)

    def test_all_current_entities_and_uuid_uniqueness_survive_open_region_read(self):
        raw = flushed_region([(0, entity_chunk()), (1, entity_chunk(1, 0, 2))])
        self.assertEqual(2, len(live_region_entities(raw, 0, 0)))
        duplicate = flushed_region([(0, entity_chunk()), (1, entity_chunk(1, 0, 1))])
        with self.assertRaisesRegex(ValueError, "Duplicated original physical UUID"):
            live_region_entities(duplicate, 0, 0)

    def test_equal_terrain_coordinate_values_cannot_replace_native_int_tags(self):
        for key in ("xPos", "zPos"):
            fields = {"xPos": (3, 0), "zPos": (3, 0), "block_entities": (9, (10, []))}
            fields[key] = (4, 0)
            plain = b"\x0a\0\0" + native_field(10, fields)
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, "terrain chunk disagrees"):
                live_region(flushed_region([(0, plain)]), 0, 0)

    def test_equal_entity_position_values_cannot_replace_native_int_array(self):
        fields = {"Position": (12, (0, 0)), "Entities": (9, (10, []))}
        plain = b"\x0a\0\0" + native_field(10, fields)
        with self.assertRaisesRegex(ValueError, "entity chunk disagrees"):
            live_region_entities(flushed_region([(0, plain)]), 0, 0)

    def test_equal_uuid_values_cannot_replace_native_int_array(self):
        actor = {"UUID": (12, struct.unpack(">iiii", uuid.UUID(int=1).bytes))}
        fields = {"Position": (11, (0, 0)), "Entities": (9, (10, [actor]))}
        plain = b"\x0a\0\0" + native_field(10, fields)
        with self.assertRaisesRegex(ValueError, "UUID NBT type"):
            live_region_entities(flushed_region([(0, plain)]), 0, 0)

    def test_entity_rows_must_be_original_compounds(self):
        fields = {"Position": (11, (0, 0)), "Entities": (9, (3, [1]))}
        plain = b"\x0a\0\0" + native_field(10, fields)
        with self.assertRaisesRegex(ValueError, "entity compound"):
            live_region_entities(flushed_region([(0, plain)]), 0, 0)


class LocalLogisticsReaderControls(unittest.TestCase):
    def test_literal_native_c_source_and_fraction(self):
        row = receipt()
        validate_receipt(row)
        before = evolution()
        after = completion(before, row, 1, 24, 50)
        validate_award(before, after, row, True)
        self.assertEqual((1, 24, 50), progression(after))

    def test_stored_base_rate_keeps_a_subinteger_award(self):
        before = evolution(efficiency_permille=854)
        after = completion(before, receipt(), 1, 23, 854)
        validate_award(before, after, after["local_logistics"], True)
        with self.assertRaises(ValueError):
            validate_award(before, dict(after, xp="24", fractional_xp=0), receipt(), True)

    def test_per_delivery_cap_cannot_scale_with_an_entire_stack(self):
        source = receipt(offered=64, delivered=64, stored_before=64, storage_after=64, session_crystals=64)
        before = evolution(efficiency_permille=1000)
        validate_award(before, completion(before, source, 1, 30, 0), source, True)
        with self.assertRaises(ValueError):
            validate_award(before, completion(before, source, 1, 87, 0), source, True)

    def test_native_quadratic_boundary_and_fraction_are_both_preserved(self):
        before = evolution(xp="136", fractional_xp=950)
        source = receipt()
        validate_award(before, completion(before, source, 2, 1, 0), source, True)

    def test_exact_large_level_is_not_replaced_with_a_level_shortcut(self):
        before = evolution(level=str(10**90), xp="1")
        after = completion(before, receipt(), 10**90, 2, 50)
        validate_award(before, after, receipt(), True)
        with self.assertRaises(ValueError):
            validate_award(before, dict(after, level=str(10**90 + 1)), receipt(), True)

    def test_paused_completion_preserves_xp_but_consumes_its_new_source(self):
        before = evolution(fractional_xp=700)
        source = receipt()
        after = completion(before, source, 1, 23, 700)
        validate_award(before, after, source, False)
        with self.assertRaises(ValueError):
            validate_award(before, dict(after, xp="24", fractional_xp=750), source, False)

    def test_enabling_cannot_replay_a_paused_source(self):
        source = receipt()
        before = completion(evolution(), source, 1, 23, 0)
        with self.assertRaises(ValueError):
            validate_award(before, completion(before, source, 1, 24, 50), source, True)

    def test_later_actual_work_can_follow_the_paused_checkpoint(self):
        first = receipt()
        before = completion(evolution(), first, 1, 23, 0)
        later = receipt(gate=str(uuid.UUID(int=5)), claim_tick=6200, last_mine_tick=12200,
                        collected_tick=12250, cycle=2, previous_work_cycle=1, policy_revision=4)
        validate_award(before, completion(before, later, 1, 24, 50), later, True)

    def test_work_and_native_clock_regressions_fail_even_with_a_recomputed_identity(self):
        first = receipt()
        before = completion(evolution(), first, 1, 23, 0)
        for changes in (dict(cycle=1, previous_work_cycle=0), dict(cycle=2, previous_work_cycle=0),
                        dict(cycle=2, previous_work_cycle=1, collected_tick=6100)):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                later = receipt(**changes)
                validate_award(before, completion(before, later, 1, 24, 50), later, True)

    def test_activity_talent_medical_and_frozen_baselines_cannot_change(self):
        before = evolution(schema=3, talents={"unchanged": "exact native source"}, medical_support={"existing": "same"})
        source = receipt()
        after = completion(before, source, 1, 24, 50)
        validate_award(before, after, source, True)
        for key, value in (("efficiency_permille", 1051), ("initial_power_ceiling", 201),
                           ("talents", {"changed": 1}), ("medical_support", {}), ("activity_counter", 1)):
            with self.subTest(field=key), self.assertRaises(ValueError):
                validate_award(before, dict(after, **{key: value}), source, True)

    def test_every_identity_and_source_field_is_bound_to_the_event(self):
        original = receipt()
        for key in ("hunter", "body", "guild", "gate", "claim_tick", "last_mine_tick", "collected_tick",
                    "policy_revision", "treasury", "reserve", "session_crystals"):
            changed = deepcopy(original)
            changed[key] = str(uuid.UUID(int=99)) if key in ("hunter", "body", "guild", "gate") else changed[key]+1
            with self.subTest(field=key), self.assertRaises(ValueError):
                validate_receipt(changed)

    def test_custody_has_two_independent_exact_deltas(self):
        for changes in (dict(stored_after=1), dict(storage_after=2), dict(delivered=0), dict(delivered=2),
                        dict(offered=65), dict(stored_before=0), dict(storage_before=-1), dict(storage_after=2**31)):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                validate_receipt(receipt(**changes))

    def test_partial_original_insertion_is_valid_without_crediting_the_offer(self):
        source = receipt(offered=32, delivered=2, stored_before=40, stored_after=38, storage_before=3, storage_after=5)
        validate_receipt(source)
        self.assertEqual((1, 25, 100), awarded(evolution(), source["delivered"], True))

    def test_native_terminal_session_minus_one_is_distinct_from_a_future_session(self):
        validate_receipt(receipt(session_cycle=-1))
        for changes in (dict(session_cycle=-2), dict(session_cycle=2), dict(previous_work_cycle=1),
                        dict(claim_tick=6100), dict(last_mine_tick=6148), dict(policy_revision=0)):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                validate_receipt(receipt(**changes))

    def test_rank_seven_is_not_silently_treated_as_an_s_crystal(self):
        for changes in (dict(rank=7, crystal="sololeveling:mana_crystal_s"), dict(crystal="sololeveling:mana_crystal_d")):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                validate_receipt(receipt(**changes))

    def test_receipt_primitive_nbt_types_and_optional_schema_are_strict(self):
        source = receipt()
        kinds = {(key,): 8 if key in TEXT_FIELDS else 3 if key in INT_FIELDS else 4 for key in source}
        validate_receipt(source, kinds)
        for key in source:
            wrong = kinds.copy(); wrong[(key,)] = 4 if kinds[(key,)] != 4 else 3
            with self.subTest(field=key), self.assertRaises(ValueError):
                validate_receipt(source, wrong)
        for changes in ({"rule": "future"}, {"unknown": 1}, {"cycle": True}, {"body": "foreign"}):
            with self.subTest(changes=changes), self.assertRaises((ValueError, TypeError)):
                validate_receipt(dict(source, **changes))
        for key in source:
            wrong = source.copy(); wrong.pop(key)
            with self.subTest(missing=key), self.assertRaises(ValueError):
                validate_receipt(wrong)

    def test_owner_decimal_is_bounded_and_canonical(self):
        for value in (1, "+1", "01", "-1", "1.0", "١", "1"*4097):
            with self.subTest(value=str(value)[:20]), self.assertRaises(ValueError):
                progression(evolution(level=value))
        for changed in (dict(xp="137"), dict(fractional_xp=1000), dict(schema=5), dict(curve="shortcut")):
            with self.subTest(changed=changed), self.assertRaises(ValueError):
                progression(evolution(**changed))

    def test_new_policy_retains_independent_adoption_and_paused_state(self):
        original = policy(); validate_policy(original)
        validate_policy(dict(original, npc_logistics=0, player_physical=1, npc_talents=1))
        for changed in (dict(schema=6), dict(schema=8), dict(npc_growth=0), dict(npc_logistics=2),
                        dict(npc_logistics=True), dict(npc_logistics=1.0), dict(revision=0), dict(unknown=1)):
            with self.subTest(changed=changed), self.assertRaises(ValueError):
                validate_policy(dict(original, **changed))

    def test_policy_flag_width_is_checked_in_original_nbt(self):
        original = policy()
        kinds = {("data", k): 3 if k == "schema" else 4 if k == "revision" else 1 for k in original}
        validate_policy(original, kinds)
        for key in original:
            wrong = kinds.copy(); wrong[("data", key)] = 4 if kinds[("data", key)] != 4 else 3
            with self.subTest(key=key), self.assertRaises(ValueError):
                validate_policy(original, wrong)

    def test_duplicate_original_json_fields_cannot_hide_owner_conflicts(self):
        for raw in ('{"schema":1,"schema":7}', '{"nested":{"owner":1,"owner":2}}', '[{"schema":7}]'):
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                strict_json(raw)

    def test_claimed_process_success_without_original_owner_files_is_not_evidence(self):
        with tempfile.TemporaryDirectory() as raw:
            root = Path(raw)
            (root/"result.json").write_text(json.dumps({"schema": 1, "mode": "earned", "status": "passed",
                "kind": "original-native-file-snapshots", "natural_society_cycle_cadence_qualified": False,
                "process_restart_claimed": False, "guild": str(uuid.UUID(int=1))}))
            with self.assertRaises((ValueError, KeyError)):
                verify_case(root)

    def test_unobserved_jvm_or_natural_cycle_claims_are_rejected(self):
        for key in ("process_restart_claimed", "natural_society_cycle_cadence_qualified"):
            with self.subTest(key=key), tempfile.TemporaryDirectory() as raw:
                root = Path(raw)
                value = dict(schema=1, mode="earned", status="passed", kind="original-native-file-snapshots",
                             process_restart_claimed=False, natural_society_cycle_cadence_qualified=False)
                value[key] = True
                (root/"result.json").write_text(json.dumps(value))
                with self.assertRaises(ValueError): verify_case(root)



class AdoptedScoutingPolicyCompatibility(unittest.TestCase):
    def test_known_scouting_adoption_preserves_local_learning_policy(self):
        for enabled in (0, 1):
            value = policy(); value.update(schema=8, npc_scouting=enabled)
            validate_policy(value)

    def test_scouting_field_cannot_enter_old_schema_or_leave_adopted_schema(self):
        for value in (dict(policy(), npc_scouting=0), dict(policy(), schema=8)):
            with self.assertRaises(ValueError):
                validate_policy(value)

    def test_unknown_scouting_flag_and_future_policy_remain_rejected(self):
        for extra in (dict(schema=8, npc_scouting=2), dict(schema=8, npc_scouting=True),
                      dict(schema=9, npc_scouting=0)):
            value = policy(); value.update(extra)
            with self.assertRaises(ValueError):
                validate_policy(value)

if __name__ == "__main__":
    unittest.main()
