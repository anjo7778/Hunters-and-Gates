"""Corruption controls for the independent original-file reader, not gameplay evidence."""
from __future__ import annotations

import copy
import gzip
import hashlib
import json
from pathlib import Path
import struct
import tempfile
import unittest
import uuid
import zlib

import verify_artifact_history as v


def uid(number): return str(uuid.UUID(int=number))
ITEM, A, B, INSTANCE, ADOPTION, LOT, PAYMENT = map(uid, range(1, 8))


def native_uuid(value): return struct.unpack(">iiii", uuid.UUID(value).bytes)


def node(value):
    types = {}
    def visit(value, path=()):
        if type(value) is dict:
            types[path] = 10
            for key, child in value.items(): visit(child, (*path, key))
        elif type(value) is list:
            types[path] = 9
            for i, child in enumerate(value): visit(child, (*path, str(i)))
        elif type(value) is tuple: types[path] = 11
        elif type(value) is str: types[path] = 8
        elif type(value) is bytes: types[path] = 7
        elif type(value) is float: types[path] = 6
        elif type(value) is int:
            types[path] = 3 if path[-1] in {"schema", "sequence", "country", "count"} else 1 if path[-1] in {"issued", "enabled"} else 4
        else: raise AssertionError(type(value))
    visit(value)
    return v.Node(value, types)


def mark(owner, revision):
    return {"identity": ITEM, "owner": owner, "token": uid(100 + revision), "revision": revision, "ready_at": 400}


def nmark(value):
    return {key: native_uuid(item) if key in {"identity", "owner", "token"} else item for key, item in value.items()}


def observed(kind="PLAYER_HANDOFF"):
    return {"kind": kind, "identity": ITEM, "from": {"kind": "PLAYER", "id": A}, "to": {"kind": "PLAYER", "id": B},
            "before": mark(A, 0), "after": mark(B, 1), "originals": [], "paid": 0, "instance": INSTANCE,
            "cycle": 21, "tick": 210, "country": 0}


def nobserved(row):
    result = {key: value for key, value in row.items() if value is not None}
    result["identity"] = native_uuid(row["identity"])
    result["from"] = {"kind": row["from"]["kind"], "id": native_uuid(row["from"]["id"])}
    result["to"] = {"kind": row["to"]["kind"], "id": native_uuid(row["to"]["id"])}
    if row["before"]: result["before"] = nmark(row["before"])
    if row["after"]: result["after"] = nmark(row["after"])
    result["originals"] = [{"id": native_uuid(value)} for value in row["originals"]]
    if row["instance"]: result["instance"] = native_uuid(row["instance"])
    return result


def raw_history():
    before = {"stage": "RELIC", **nmark(mark(A, 0)), "instance": native_uuid(INSTANCE)}
    row = observed()
    return {"schema": 1, "adoption": native_uuid(ADOPTION), "seed": 42, "history_start": 10,
            "adopted_cycle": 20, "adopted_tick": 200, "adoption_baseline": before, "baseline": copy.deepcopy(before),
            "revision": 1, "enabled": 1, "policy_cycle": 20, "policy_tick": 200, "lineage": native_uuid(ITEM),
            "receipts": [{"sequence": 0, "event": native_uuid(v.event_id(ADOPTION, 0, row)), "observation": nobserved(row)}], "gaps": []}


def current(): return {"stage": "RELIC", **mark(B, 1), "instance": INSTANCE}


def decoded(): return v.read_history(node(raw_history()), current(), 21, 210)


def encode_event(event):
    def text(value):
        raw = value.encode("ascii"); return struct.pack(">H", len(raw)) + raw
    def links(values): return bytes([len(values)]) + b"".join(uuid.UUID(value).bytes for value in values)
    return uuid.UUID(event["id"]).bytes + struct.pack(">q", event["cycle"]) + uuid.UUID(event["region"]).bytes + b"".join(
        text(event[key]) for key in ("kind", "origin", "visibility")) + links(event["subjects"]) + links(event["causes"])


def block(raw, compressed=True):
    compressor = zlib.compressobj(level=1, wbits=-15)
    encoded = compressor.compress(raw) + compressor.flush()
    use = compressed and len(encoded) < len(raw)
    stored = encoded if use else raw
    return struct.pack(">BiiI", int(use), len(raw), len(stored), zlib.crc32(raw)) + stored


def archive_bytes(events=None, pending=None, *, compressed=True):
    state = decoded()
    if events is None: events = [v.projected(state, state["receipts"][0])]
    if pending is None: pending = []
    header = struct.pack(">iiiqqH", 0x48474348, 5, 1, 42, 10, len("ESTABLISHED")) + b"ESTABLISHED" + bytes([0])
    header += struct.pack(">i", 1) + uuid.UUID(v.country_region(42, 0)).bytes
    for rows in (events, pending):
        header += struct.pack(">i", len(rows))
        for start in range(0, len(rows), 1024): header += block(b"".join(map(encode_event, rows[start:start + 1024])), compressed)
    return header + struct.pack(">qq", 0, -1)


def nbt_bytes(root):
    def text(value):
        raw = value.encode('utf-8'); return struct.pack('>H', len(raw)) + raw
    def body(node):
        kind, value = node.types[node.path], node.value
        if kind in (1, 3, 4, 5, 6): return struct.pack('>' + {1: 'b', 3: 'i', 4: 'q', 5: 'f', 6: 'd'}[kind], value)
        if kind == 8: return text(value)
        if kind in (7, 11, 12):
            return struct.pack('>i', len(value)) + (value if kind == 7 else b''.join(struct.pack('>i' if kind == 11 else '>q', n) for n in value))
        if kind == 9:
            child = node.types[(*node.path, '0')] if value else 0
            return bytes([child]) + struct.pack('>i', len(value)) + b''.join(body(v.Node(item, node.types, (*node.path, str(i)))) for i, item in enumerate(value))
        if kind == 10:
            return b''.join(bytes([node.types[(*node.path, key)]]) + text(key) + body(node.child(key)) for key in value) + b'\x00'
        raise AssertionError(kind)
    return gzip.compress(b'\x0a\x00\x00' + body(root), mtime=0)


def saved_phase(directory, change=None):
    """Synthetic exact-format reader input only, deliberately never native gameplay evidence."""
    unique = {'schema': 3, 'issued': 1, 'claim': nmark(mark(B, 1)), 'history': raw_history(),
              'discovery': {'identity': native_uuid(ITEM), 'finder': native_uuid(A), 'token': native_uuid(uid(500)),
                            'instance': native_uuid(INSTANCE), 'encounter': 'native:encounter', 'marker': 'native_marker'}}
    society = {'simulationCycle': 21, 'hunters': [], 'players': [{'playerId': native_uuid(A)}, {'playerId': native_uuid(B)}],
               v.CHRONICLE: archive_bytes(), v.SERVICES: {'commerce': {'lots': [], 'payments': []}, 'life': b'{"people":[],"families":{"dependents":[]}}'}}
    country = {'schema': 1, 'state_json': json.dumps({'seed': 42, 'config': {'countryCount': 1}, 'citizens': []}).encode()}
    physical = {'id': v.ITEM, 'count': 1, 'components': {'minecraft:custom_data': {v.ITEM: {'identity': native_uuid(ITEM), 'token': native_uuid(uid(101)), 'revision': 1}}}}
    a = {'UUID': native_uuid(A), 'Inventory': [], 'neoforge:attachments': {'sololeveling:player_variables': {'golds': 1000.0}}}
    b = {'UUID': native_uuid(B), 'Inventory': [physical], 'neoforge:attachments': {'sololeveling:player_variables': {'golds': 1000.0}}}
    owners = {f'data/{v.UNIQUE}.dat': node({'data': unique}), 'data/hunter_society.dat': node({'data': society}),
              f'data/{v.COUNTRY}.dat': node({'data': country}), f'playerdata/{A}.dat': node(a), f'playerdata/{B}.dat': node(b)}
    if change: change(owners)
    hashes = {}
    for relative, root in owners.items():
        path = directory / 'phase' / relative; path.parent.mkdir(parents=True, exist_ok=True)
        raw = nbt_bytes(root); path.write_bytes(raw); hashes[relative] = hashlib.sha256(raw).hexdigest()
    return {'native_cycle': 21, 'native_tick': 210, 'files': hashes, 'players': [A, B]}


class ArtifactHistoryReaderTest(unittest.TestCase):
    def test_original_long_fields_uuid_width_and_deterministic_private_projection(self):
        state = decoded(); archive = v.chronicle(archive_bytes())
        v.validate_archive(state, archive, complete=True)
        self.assertEqual(archive["events"][0]["subjects"], [ITEM, A, B])
        self.assertEqual(archive["events"][0]["visibility"], "PRIVATE")
        self.assertEqual(archive["events"][0]["origin"], "COMMITTED")

    def test_numeric_equal_wrong_nbt_width_is_rejected(self):
        for path, wrong in ((('schema',), 4), (('revision',), 3), (('enabled',), 3), (('receipts', '0', 'sequence'), 4),
                            (('receipts', '0', 'observation', 'country'), 4), (('receipts', '0', 'observation', 'paid'), 3)):
            with self.subTest(path=path):
                value = node(raw_history()); value.types[path] = wrong
                with self.assertRaises(ValueError): v.read_history(value, current(), 21, 210)

    def test_equal_uuid_values_in_long_array_are_rejected(self):
        for path in (('adoption',), ('lineage',), ('receipts', '0', 'event'), ('receipts', '0', 'observation', 'from', 'id')):
            with self.subTest(path=path):
                value = node(raw_history()); value.types[path] = 12
                with self.assertRaises(ValueError): v.read_history(value, current(), 21, 210)

    def test_noncompound_original_receipt_row_is_rejected(self):
        value = node(raw_history()); value.types[('receipts', '0')] = 8
        with self.assertRaises(ValueError): v.read_history(value, current(), 21, 210)

    def test_unknown_history_version_extra_or_missing_field(self):
        for mutation in (lambda r: r.update(schema=2), lambda r: r.update(unreviewed=1), lambda r: r.pop('adoption_baseline')):
            raw = raw_history(); mutation(raw)
            with self.assertRaises(ValueError): v.read_history(node(raw), current(), 21, 210)

    def test_coherent_changed_receipt_without_its_deterministic_id_is_rejected(self):
        raw = raw_history(); raw['receipts'][0]['observation']['cycle'] = 22
        with self.assertRaises(ValueError): v.read_history(node(raw), current(), 22, 210)

    def test_unknown_geographic_country_cannot_be_a_receipt(self):
        row = observed(); row['country'] = 32
        with self.assertRaises(ValueError): v.observation(node(nobserved(row)))
        row['country'] = 31; self.assertEqual(v.observation(node(nobserved(row)))['country'], 31)

    def test_future_actual_clock_or_foreign_instance_is_rejected(self):
        for change in ('cycle', 'tick', 'instance'):
            with self.subTest(change=change):
                raw = raw_history(); row = observed()
                row[change] = 22 if change == 'cycle' else 211 if change == 'tick' else uid(99)
                raw['receipts'][0] = {'sequence': 0, 'event': native_uuid(v.event_id(ADOPTION, 0, row)), 'observation': nobserved(row)}
                with self.assertRaises(ValueError): v.read_history(node(raw), current(), 21, 210)

    def test_future_claim_revision_cannot_become_past_completed_history(self):
        actual = current(); actual['revision'] = 0
        with self.assertRaises(ValueError): v.read_history(node(raw_history()), actual, 21, 210)

    def test_current_token_owner_and_deadline_must_match_completed_receipt(self):
        for field, changed in (('owner', uid(99)), ('token', uid(99)), ('ready_at', 401)):
            with self.subTest(field=field):
                actual = current(); actual[field] = changed
                with self.assertRaises(ValueError): v.read_history(node(raw_history()), actual, 21, 210)

    def test_self_owner_or_same_token_is_not_a_completed_handoff(self):
        for field in ('to', 'token'):
            row = observed()
            if field == 'to': row['to'] = row['from']; row['after']['owner'] = A
            else: row['after']['token'] = row['before']['token']
            with self.assertRaises(ValueError): v.observation(node(nobserved(row)))

    def test_escrow_deposit_requires_exact_single_lot_and_same_player(self):
        row = observed('ESCROW_DEPOSITED'); row['to'] = row['from']; row['after']['owner'] = A; row['originals'] = [LOT]
        self.assertEqual(v.observation(node(nobserved(row))), row)
        row['originals'] = []
        with self.assertRaises(ValueError): v.observation(node(nobserved(row)))

    def test_paid_sale_requires_two_distinct_original_sources_and_positive_payment(self):
        row = observed('AUCTION_SETTLED'); row['paid'] = 20; row['originals'] = [LOT, PAYMENT]
        self.assertEqual(v.observation(node(nobserved(row))), row)
        for sources, amount in (([LOT, LOT], 20), ([LOT], 20), ([LOT, PAYMENT], 0), ([LOT, PAYMENT], 1_000_000_000_001)):
            row['originals'], row['paid'] = sources, amount
            with self.assertRaises(ValueError): v.observation(node(nobserved(row)))

    def test_core_cannot_claim_player_recovery_or_restored_token(self):
        row = observed('CORE_RECOVERED'); row.update(before=None, after=None, originals=[LOT], paid=0)
        row['to'] = row['from'] = {'kind': 'HUNTER', 'id': A}
        self.assertEqual(v.observation(node(nobserved(row))), row)
        row['to'] = row['from'] = {'kind': 'PLAYER', 'id': A}
        with self.assertRaises(ValueError): v.observation(node(nobserved(row)))

    def test_restoration_requires_actual_zero_revision_original_and_no_previous_claim(self):
        row = observed('RESTORED'); row['before'] = None; row['from'] = row['to']; row['after'] = mark(B, 0); row['after']['ready_at'] = 0
        self.assertEqual(v.observation(node(nobserved(row))), row)
        row['after']['revision'] = 1
        with self.assertRaises(ValueError): v.observation(node(nobserved(row)))

    def test_duplicate_reordered_or_oversized_retained_sequence_is_rejected(self):
        for count in (2, 257):
            raw = raw_history(); raw['receipts'] *= count
            with self.assertRaises(ValueError): v.read_history(node(raw), current(), 21, 210)

    def test_policy_disable_requires_exact_phase_and_explicit_first_gap(self):
        raw = raw_history(); raw.update(revision=2, enabled=0, policy_cycle=21, policy_tick=210)
        raw['baseline'] = {'stage': 'RELIC', **nmark(mark(B, 1)), 'instance': native_uuid(INSTANCE)}
        with self.assertRaises(ValueError): v.read_history(node(raw), current(), 21, 210)
        raw['gaps'] = [{'kind': 'PAUSED', 'cycle': 21, 'tick': 210}]
        self.assertFalse(v.read_history(node(raw), current(), 21, 210)['enabled'])
        raw['enabled'] = 1
        with self.assertRaises(ValueError): v.read_history(node(raw), current(), 21, 210)

    def test_repeated_gap_does_not_become_another_tick_fact(self):
        raw = raw_history(); raw['gaps'] = [{'kind': 'CAPACITY', 'cycle': 21, 'tick': 210}] * 2
        with self.assertRaises(ValueError): v.read_history(node(raw), current(), 21, 210)

    def test_resume_requires_its_first_discontinuity_marker(self):
        raw = raw_history(); raw.update(revision=3, enabled=1, policy_cycle=21, policy_tick=210)
        raw['gaps'] = [{'kind': 'PAUSED', 'cycle': 20, 'tick': 200}]
        with self.assertRaises(ValueError): v.read_history(node(raw), current(), 21, 210)
        raw['gaps'].append({'kind': 'RESUMED', 'cycle': 21, 'tick': 210})
        self.assertTrue(v.read_history(node(raw), current(), 21, 210)['enabled'])

    def test_compressed_and_uncompressed_original_archive_have_equal_events(self):
        self.assertEqual(v.chronicle(archive_bytes()), v.chronicle(archive_bytes(compressed=False)))

    def test_original_block_checksum_truncation_trailing_and_header_version(self):
        raw = archive_bytes(compressed=False)
        for changed in (raw[:-1], raw + b'\x00', raw[:4] + struct.pack('>i', 4) + raw[8:]):
            with self.assertRaises(ValueError): v.chronicle(changed)
        offset = 4 * 3 + 8 * 2 + 2 + len('ESTABLISHED') + 1 + 4 + 16 + 4 + 9
        changed = bytearray(raw); changed[offset] ^= 1
        with self.assertRaises(ValueError): v.chronicle(bytes(changed))

    def test_archive_block_rejects_allocation_bomb_before_expansion(self):
        raw = bytearray(archive_bytes()); offset = 4 * 3 + 8 * 2 + 2 + len('ESTABLISHED') + 1 + 4 + 16 + 4
        raw[offset + 1:offset + 5] = struct.pack('>i', 512 * 1024 + 1)
        with self.assertRaises(ValueError): v.chronicle(bytes(raw))

    def test_original_compressed_block_cannot_hide_a_trailing_deflate_stream(self):
        raw = archive_bytes(); offset = 4 * 3 + 8 * 2 + 2 + len('ESTABLISHED') + 1 + 4 + 16 + 4
        mode, size, length, checksum = struct.unpack('>BiiI', raw[offset:offset + 13]); self.assertEqual(mode, 1)
        mutated = raw[:offset] + struct.pack('>BiiI', mode, size, length + 1, checksum) + raw[offset + 13:offset + 13 + length] + b'\x00' + raw[offset + 13 + length:]
        with self.assertRaises(ValueError): v.chronicle(mutated)

    def test_pending_is_not_archived_acceptance(self):
        state = decoded(); event = v.projected(state, state['receipts'][0]); archive = v.chronicle(archive_bytes([], [event]))
        v.validate_archive(state, archive)
        with self.assertRaises(ValueError): v.validate_archive(state, archive, complete=True)

    def test_orphan_unknown_subject_public_rumor_and_date_changes_are_rejected(self):
        for field, value in (('id', uid(99)), ('subjects', [ITEM, B, A]), ('visibility', 'PUBLIC'), ('origin', 'RUMOR'), ('cycle', 20), ('causes', [uid(99)])):
            state = decoded(); event = v.projected(state, state['receipts'][0]); event[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError): v.validate_archive(state, v.chronicle(archive_bytes([event])), complete=True)

    def test_foreign_archive_seed_or_start_cannot_import_same_named_receipt(self):
        for field in ('seed', 'start'):
            archive = v.chronicle(archive_bytes()); archive[field] += 1
            with self.assertRaises(ValueError): v.validate_archive(decoded(), archive, complete=True)

    def test_duplicate_archive_or_pending_source_is_rejected(self):
        state = decoded(); event = v.projected(state, state['receipts'][0])
        for events, pending in (([event, event], []), ([event], [event])):
            with self.assertRaises(ValueError): v.chronicle(archive_bytes(events, pending))

    def test_native_payment_and_funded_bid_bind_exact_new_settlement(self):
        row = observed('AUCTION_SETTLED'); row['originals'] = [LOT, PAYMENT]; row['paid'] = 20
        before = {'owner': row['from'], 'bidder': row['to'], 'bid': 20, 'item': row['before']}
        after = {'owner': row['to'], 'bidder': None, 'bid': 0, 'unique_last_paid': 20, 'status': 'STORED', 'item': row['after']}
        funded = {'lots': {LOT: before}, 'payments': {}}
        settled = {'lots': {LOT: after}, 'payments': {PAYMENT: {'owner': row['from'], 'amount': 20}}}
        v.auction(row, funded, settled)
        for mutation in (lambda s: s['payments'].clear(), lambda s: s['payments'][PAYMENT].update(amount=19),
                         lambda s: s['payments'][PAYMENT].update(owner=row['to']), lambda s: s['lots'][LOT].update(status='AUCTION'),
                         lambda s: s['lots'][LOT]['item'].update(token=uid(99))):
            candidate = copy.deepcopy(settled); mutation(candidate)
            with self.assertRaises(ValueError): v.auction(row, funded, candidate)
        funded['payments'][PAYMENT] = settled['payments'][PAYMENT]
        with self.assertRaises(ValueError): v.auction(row, funded, settled)

    def test_same_item_components_need_exact_original_token_nbt_width(self):
        raw = {'id': v.ITEM, 'count': 1, 'components': {'minecraft:custom_data': {v.ITEM: {'identity': native_uuid(ITEM), 'token': native_uuid(uid(100)), 'revision': 0}}}}
        self.assertEqual(v.read_item(node(raw))['identity'], ITEM)
        typed = node(raw); typed.types[('components', 'minecraft:custom_data', v.ITEM, 'identity')] = 12
        with self.assertRaises(ValueError): v.read_item(typed)
        raw['count'] = 2
        with self.assertRaises(ValueError): v.read_item(node(raw))

    def test_unrelated_original_guild_custody_is_not_a_history_actor(self):
        raw = node({'kind': 'GUILD', 'id': native_uuid(A)})
        self.assertEqual(v.actor(raw, custody=True)['kind'], 'GUILD')
        with self.assertRaises(ValueError): v.actor(raw)

    def test_duplicate_json_fields_and_nonfinite_values_are_rejected(self):
        for raw in (b'{"schema":1,"schema":1}', b'{"money":NaN}', b'{"money":Infinity}', b'[]'):
            with self.assertRaises(ValueError): v.exact_json(raw)

    def test_actual_file_decoder_checks_original_player_item_and_claim_together(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary); row = saved_phase(path)
            actual = v.read_phase(path, 'phase', row)
            self.assertEqual(actual['claim'], mark(B, 1)); self.assertEqual(actual['physical'][0][0], B)
            self.assertEqual(actual['wallets'], {A: 1000, B: 1000})

    def test_original_file_decoder_rejects_missing_or_duplicate_physical_original(self):
        def missing(owners): owners[f'playerdata/{B}.dat'].value['Inventory'].clear()
        def duplicate(owners):
            a = owners[f'playerdata/{A}.dat'].value
            a['Inventory'] = copy.deepcopy(owners[f'playerdata/{B}.dat'].value['Inventory'])
            owners[f'playerdata/{A}.dat'] = node(a)
        for mutation in (missing, duplicate):
            with tempfile.TemporaryDirectory() as temporary:
                path = Path(temporary); row = saved_phase(path, mutation)
                with self.assertRaises(ValueError): v.read_phase(path, 'phase', row)

    def test_original_file_decoder_rejects_wrong_physical_owner_with_valid_token(self):
        def mutation(owners):
            a, b = owners[f'playerdata/{A}.dat'].value, owners[f'playerdata/{B}.dat'].value
            a['Inventory'], b['Inventory'] = b['Inventory'], []
            owners[f'playerdata/{A}.dat'], owners[f'playerdata/{B}.dat'] = node(a), node(b)
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary); row = saved_phase(path, mutation)
            with self.assertRaises(ValueError): v.read_phase(path, 'phase', row)

    def test_equal_native_wallet_in_wrong_nbt_type_is_rejected(self):
        def mutation(owners): owners[f'playerdata/{B}.dat'].types[('neoforge:attachments', 'sololeveling:player_variables', 'golds')] = 5
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary); row = saved_phase(path, mutation)
            with self.assertRaises(ValueError): v.read_phase(path, 'phase', row)

    def test_saved_native_actor_identity_is_required_independently_of_receipt(self):
        def mutation(owners): owners['data/hunter_society.dat'].value['data']['players'].pop()
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary); row = saved_phase(path, mutation)
            with self.assertRaises(ValueError): v.read_phase(path, 'phase', row)

    def test_saved_country_seed_cannot_be_rewritten_to_match_report_only(self):
        def mutation(owners): owners[f'data/{v.COUNTRY}.dat'].value['data']['state_json'] = b'{"seed":43,"config":{"countryCount":1}}'
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary); row = saved_phase(path, mutation)
            with self.assertRaises(ValueError): v.read_phase(path, 'phase', row)

    def test_report_hash_or_omitted_original_file_cannot_hide_native_bytes(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary); row = saved_phase(path)
            changed = copy.deepcopy(row); changed['files'][f'data/{v.UNIQUE}.dat'] = '0' * 64
            with self.assertRaises(ValueError): v.read_phase(path, 'phase', changed)
            changed = copy.deepcopy(row); del changed['files'][f'playerdata/{A}.dat']
            with self.assertRaises(ValueError): v.read_phase(path, 'phase', changed)


if __name__ == '__main__': unittest.main()
