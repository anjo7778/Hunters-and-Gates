#!/usr/bin/env python3
"""Static byte/target/retention checks only. Never invokes a JVM or changes Git refs/index."""
from pathlib import Path
from collections import defaultdict, deque
import copy
import hashlib
import importlib.util
import json
import re
import shutil
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parent
BASE = ROOT / 'baseline'
CANDIDATE = ROOT / 'candidate'
CLIENT = 'addon/src/clientTest/java/com/huntersandgates/test/client/'
HELPER = CLIENT + 'RailPassengerProtocolObservation.java'
JOURNEY = CLIENT + 'RenderedModernTransitJourneys.java'
MIXIN = CLIENT + 'mixin/RailTicketAdmissionObservationMixin.java'
READER = Path('/dev/shm/phase6-client-20261204/fa2-rail/read_mtr_methods.py')
ADDON = Path('/dev/shm/phase6-native-core-collection-observation/original-addon.jar')
EXTRAS = Path('/workspace/scratch/f4c6675a8493/gradle-cache/caches/modules-2/files-2.1/io.github.llamalad7/mixinextras-neoforge/0.5.5/26f2905a37afd203c3da1d6a2e164472a7531b41/mixinextras-neoforge-0.5.5.jar')


def identity(raw):
    return {'bytes': len(raw), 'sha256': hashlib.sha256(raw).hexdigest(),
            'git_blob': hashlib.sha1(b'blob ' + str(len(raw)).encode() + b'\0' + raw).hexdigest()}


def method(text, signature):
    start = text.index(signature)
    at = text.index('{', start)
    depth = 1
    while depth:
        at += 1
        if text[at] == '{':
            depth += 1
        elif text[at] == '}':
            depth -= 1
    return text[start:at + 1]


def declared_methods(raw):
    """Read annotation method names/descriptors without loading a Java class."""
    from pure_class_reader import Reader
    r = Reader(raw)
    assert r.number(4) == 0xcafebabe
    r.take(4)
    cp = [None] * r.number(2)
    at = 1
    while at < len(cp):
        tag = r.number(1)
        if tag == 1:
            cp[at] = r.take(r.number(2)).decode('utf-8', 'replace')
        elif tag in (3, 4):
            r.take(4)
        elif tag in (5, 6):
            r.take(8)
            at += 1
        elif tag in (7, 8, 16, 19, 20):
            r.take(2)
        elif tag in (9, 10, 11, 12, 17, 18):
            r.take(4)
        elif tag == 15:
            r.take(3)
        else:
            raise AssertionError(tag)
        at += 1
    r.take(6)
    r.take(2 * r.number(2))

    def attributes():
        for _ in range(r.number(2)):
            r.take(2)
            r.take(r.number(4))

    for _ in range(r.number(2)):
        r.take(6)
        attributes()
    result = []
    for _ in range(r.number(2)):
        flags = r.number(2)
        name, descriptor = cp[r.number(2)], cp[r.number(2)]
        result.append({'name': name, 'descriptor': descriptor, 'flags': flags})
        attributes()
    attributes()
    assert r.at == len(raw)
    return result


def source_checks():
    manifest = json.loads((ROOT / 'source-manifest.json').read_text())
    api = json.loads((ROOT / 'base-source-binding.json').read_text())
    leaves = {row['path']: row for row in api['selected_actual_api_leaves']}
    for row in manifest['files']:
        base, candidate = (BASE / row['path']).read_bytes(), (CANDIDATE / row['path']).read_bytes()
        assert identity(base) == row['baseline']
        assert identity(candidate) == row['candidate']
        assert row['baseline']['git_blob'] == leaves[row['path']]['sha']
    assert identity((ROOT / 'candidate.patch').read_bytes()) == manifest['patch']
    check = ROOT / 'patch-check'
    if check.exists():
        shutil.rmtree(check)
    shutil.copytree(BASE, check)
    for arguments in [[], ['-R']]:
        subprocess.run(['git', 'apply', '--check', *arguments, str(ROOT / 'candidate.patch')],
                       cwd=check, check=True, capture_output=True)
        subprocess.run(['git', 'apply', *arguments, str(ROOT / 'candidate.patch')],
                       cwd=check, check=True, capture_output=True)
        expected = CANDIDATE if not arguments else BASE
        for row in manifest['files']:
            assert (check / row['path']).read_bytes() == (expected / row['path']).read_bytes()

    # Removing only the new observations and their two required brace expansions
    # must restore every original controller byte, including original call order.
    journey = (CANDIDATE / JOURNEY).read_text()
    observed = re.findall(r'^\s*observeRailGuide\(ride,leg,.*?;', journey, re.M)
    assert len(observed) == 11
    restored = re.sub(r'^ *observeRailGuide\(ride,leg,.*?;\n', '', journey, flags=re.M)
    helper = method(restored, '    /** The observer consumes only this call\'s already-held path/body/support facts. */')
    restored = restored.replace(helper + '\n', '', 1)
    expanded = ('||!onRailApproachSegment(mc.player.position(),leg.railApproachFrom,leg.railApproachPath.get(leg.railApproachPoint)))){\n'
                '            invalidateRailPath(leg);\n        }')
    original = ('||!onRailApproachSegment(mc.player.position(),leg.railApproachFrom,leg.railApproachPath.get(leg.railApproachPoint))))\n'
                '            invalidateRailPath(leg);')
    assert restored.count(expanded) == 1
    restored = restored.replace(expanded, original)
    expanded = ('if(!firm||!mc.player.onGround()){\n'
                '                invalidateRailPath(leg);setRailWaitingCrouch(true);return false;\n            }')
    original = 'if(!firm||!mc.player.onGround()){invalidateRailPath(leg);setRailWaitingCrouch(true);return false;}'
    assert restored.count(expanded) == 1
    restored = restored.replace(expanded, original)
    assert restored.encode() == (BASE / JOURNEY).read_bytes()

    before, after = (BASE / HELPER).read_text(), (CANDIDATE / HELPER).read_text()
    retained = ['public static void select(', 'private static Context client(', 'private static Context server(',
                'private static Map<String,Object> nativeState(', 'public static Call beginNative(',
                'public static void endNative(', 'public static void nativeWrite(', 'private static Packet packet(',
                'public static Call beginPacket(', 'public static Consumer<byte[]> observeDispatch(',
                'private static Call beginDispatch(', 'public static Call beginAdmission(',
                'public static Call beginRejection(', 'public static Call beginDisembark(',
                'public static Call beginClientExit(', 'public static void end(', 'private static void append(']
    for signature in retained:
        assert method(before, signature) == method(after, signature), signature
    assert 'CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024' in after
    guide = method(after, 'public static void guide(')
    assert all(token not in guide for token in ('append(', '.getBlockState(', '.getChunk(', '.supported(', '.isReady('))
    assert 'scope.session.clientActor!=actor' in guide
    assert '!scope.ticket.equals(ticket.toString())' in guide
    assert 'scope.selectedVehicle!=vehicle' in guide
    assert 'if(body!=null)guide.latestBody=snapshot;' in guide
    assert 'Map.entry("latest_nonnull_body_observation",guide.latestBody)' in after
    assert 'finally{RailPassengerProtocolObservation.endAdmission(capture,call,returned,value);}' in (CANDIDATE / MIXIN).read_text()
    return {'three_file_patch_forward_and_reverse_exact': True,
            'whole_controller_reversal_exact': True, 'guide_sites': len(observed),
            'original_protocol_methods_byte_identical': retained,
            'original_protocol_and_total_caps_preserved': True,
            'guide_does_not_append_protocol_or_query_world': True}


def target_checks():
    spec = importlib.util.spec_from_file_location('reader', READER)
    reader = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(reader)
    with zipfile.ZipFile(ADDON) as archive:
        raw = archive.read('com/huntersandgates/transport/service/MtrTicketGuard.class')
    assert identity(raw)['sha256'] == '697ae74f22b459f5ece65789c4a9192d022a14c36457743191c6298b24b08ff5'
    disassembly = reader.disassemble(raw, {'allowPacket'})
    sites = defaultdict(list)
    for line in disassembly.splitlines()[1:]:
        parts = line.split(None, 3)
        if len(parts) == 4 and parts[1].startswith('invoke'):
            sites[parts[3]].append(int(parts[0]))
    text = (CANDIDATE / MIXIN).read_text()
    pattern = re.compile(r'@WrapOperation\(method="([^"]+)",\s*at=@At\(value="INVOKE",target="([^"]+)"(?:,ordinal=(\d+))?\),require=1,allow=1\)\s*private static ([^\n]+)\{(.*?)\n    \}', re.S)
    wrappers = pattern.findall(text)
    assert len(wrappers) == 18
    audit = []
    for target_method, target, ordinal, signature, body in wrappers:
        assert target_method == 'allowPacket(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z'
        owner, name, descriptor = re.fullmatch(r'L([^;]+);([^\(]+)(\(.*)', target).groups()
        symbol = owner + '.' + name + ':' + descriptor
        candidates = sites[symbol]
        if ordinal:
            assert int(ordinal) < len(candidates)
            chosen = candidates[int(ordinal)]
        else:
            assert len(candidates) == 1
            chosen = candidates[0]
        assert body.count('original.call(') == 1 and body.count('return value;') == 1
        assert body.index('original.call(') < body.index('admissionOperand(') < body.index('return value;')
        assert all(token not in body for token in ('catch(', 'try{', 'getId(', 'getThis', 'getNext', 'isReady(', 'distanceToSqr('))
        assert body.count('RailPassengerProtocolObservation.') == 1
        key = re.search(r'admissionOperand\("([^"]+)"', body).group(1)
        audit.append({'target': target, 'ordinal': int(ordinal) if ordinal else None,
                      'static_site_count': len(candidates), 'selected_offset': chosen, 'recorded_key': key,
                      'handler': signature})
    assert len({row['recorded_key'] for row in audit}) == 18
    assert sorted(row['ordinal'] for row in audit if row['target'].startswith('Ljava/util/Optional;')) == [3, 4, 5, 6]
    assert sorted(row['ordinal'] for row in audit if 'stableId(' in row['target']) == [1, 2]
    for wrong in ['net/minecraft/world/entity/Entity.distanceToSqr:(Lnet/minecraft/world/phys/Vec3;)D',
                  'org/mtr/core/data/NameColorDataBase.getId:()J',
                  'org/mtr/core/data/VehicleExtraData.getDoorMultiplier:()D']:
        assert wrong not in sites
    with zipfile.ZipFile(EXTRAS) as archive:
        annotation = archive.read('com/llamalad7/mixinextras/injector/wrapoperation/WrapOperation.class')
    methods = declared_methods(annotation)
    pairs = {(x['name'], x['descriptor']) for x in methods}
    assert {('method', '()[Ljava/lang/String;'), ('at', '()[Lorg/spongepowered/asm/mixin/injection/At;'),
            ('require', '()I'), ('allow', '()I')} <= pairs
    return {'class': identity(raw), 'actual_call_targets': audit,
            'original_once_then_capture_then_unchanged_return': True,
            'wrong_owner_and_return_descriptor_controls': 3,
            'optional_and_stable_id_ordinal_controls': True,
            'annotation_jar': identity(EXTRAS.read_bytes()), 'annotation_class': identity(annotation),
            'annotation_methods': methods,
            'limits': 'Pure byte/static source proof. No Java compile, Mixin application or native runtime execution.'}


def retention_checks():
    # A synthetic, explicitly non-runtime stress payload extends the exact observed
    # 0f report. It cannot establish Java execution or the next native outcome.
    original = json.loads(Path('/dev/shm/phase6-ci-rail-protocol-0f659e43/originals/result.json').read_text())['native_rail_protocol_observation']
    value = copy.deepcopy(original)
    operands = {'server_cycle': '-9223372036854775808', 'origin_stop_present': True,
                'origin_platform_present': True, 'destination_stop_present': True,
                'destination_platform_present': True, 'route_available': True,
                'departure_cycle': '9223372036854775807', 'origin_ready': True,
                'distance_squared': 4096.000000000001, 'this_platform': '-9223372036854775808',
                'required_origin_platform': '-9223372036854775808', 'door_multiplier': -1,
                'next_platform': '-9223372036854775808', 'required_destination_platform': '-9223372036854775808',
                'this_route': '-9223372036854775808', 'expected_this_route': '-9223372036854775808',
                'next_route': '-9223372036854775808', 'expected_next_route': '-9223372036854775808'}
    operand_scope = 'Original call returns in original order only. Absent operands were not captured; short-circuited operands remain unknown. No reconstructed re-evaluation.'
    for event in value['first_events'] + value['last_events']:
        if event['kind'] == 'allow_packet_return':
            event['facts'].update(evaluated_operands=operands, operand_order=list(operands),
                                  operand_capture_available=True, operand_omissions=0, operand_scope=operand_scope)
    guide = []
    for context in range(1, 4):
        states = []
        for i in range(9):
            states.append({'observation': 100000 + i, 'observation_nanos': '9223372036854775807',
                           'phase': 'invalidate_final_point_or_segment_or_support',
                           'waypoint_index': 31, 'path_size': 32,
                           'from': [29999999.12345679, 319.123456789, -29999999.12345679],
                           'waypoint': [29999998.12345679, 318.123456789, -29999998.12345679],
                           'door_target': [29999997.12345679, 317.123456789, -29999997.12345679],
                           'body': [29999997.12345679, 317.123456789, -29999997.12345679,
                                    29999998.12345679, 319.123456789, -29999996.12345679],
                           'original_center_floor_supported': True, 'original_firm_footprint': False})
        plan = {'observation': 100000, 'path_size': 32, 'nodes_truncated': False,
                'nodes': [[29999999.12345679 - i, 319.123456789, -29999999.12345679 + i] for i in range(32)],
                'from': states[0]['from'], 'door_target': states[0]['door_target']}
        guide.append({'context': context, 'session': 1, 'observations': 100009, 'state_transitions': 100008,
                      'states_omitted': 100000, 'first_states': states[:2], 'last_states': states[2:8],
                      'latest_observation': states[8], 'latest_nonnull_body_observation': states[8],
                      'first_returned_plan': plan, 'last_returned_plan': plan,
                      'invalidation_counts': {x: 100000 for x in ['invalidate_no_current_eligible_door',
                          'invalidate_actor_or_door_changed', 'invalidate_native_pad_release_guard',
                          'invalidate_path_exhausted_or_segment_drift', 'invalidate_support_recovery',
                          'invalidate_waypoint_or_goal_support', 'invalidate_release_support_or_ground',
                          'invalidate_final_point_or_segment_or_support']}})
    value.update(guide_context_limit=3, guide_contexts_dropped=0, guide_first_limit=2, guide_last_limit=6,
                 guide_plan_node_limit=32, guide_observations=guide, admission_operand_limit=24,
                 guide_scope='Original returned path and actual guide branches only; compound branch labels do not identify an unrecorded operand. Same-phase/waypoint inputs coalesce. Latest nonnull-body row is retained separately with its own observed time/phase; it is not a new sample at a later bodyless invalidation. No additional support/world/authority query.')
    encoded = json.dumps({'native_rail_protocol_observation': value}, ensure_ascii=False, indent=2).encode()
    assert len(encoded) < 128 * 1024
    # More rows/contexts than authorized are not presented as fitting evidence.
    excess = copy.deepcopy(value)
    excess['guide_observations'] = guide * 4
    assert len(json.dumps({'native_rail_protocol_observation': excess}, indent=2).encode()) > 128 * 1024
    # Separate finite guide storage cannot change the already-observed protocol order.
    assert [e['sequence'] for e in value['first_events'] + value['last_events']] == list(range(1, 75))
    assert len(value['first_events']) == len(original['first_events'])
    assert len(value['last_events']) == len(original['last_events'])
    # The actual missing-door branch supplies no new body. It must not overwrite
    # the separately retained last input body or manufacture a later body sample.
    null_row = {'observation': 100010, 'observation_nanos': '9223372036854775807',
                'phase': 'invalidate_no_current_eligible_door', 'body': []}
    prior_body = copy.deepcopy(guide[0]['latest_nonnull_body_observation'])
    guide[0]['latest_observation'] = null_row
    assert guide[0]['latest_nonnull_body_observation'] == prior_body
    assert guide[0]['latest_nonnull_body_observation']['observation'] < null_row['observation']
    return {'kind': 'synthetic_serialization_headroom_not_java_execution',
            'actual_original_protocol_rows': 74, 'actual_original_protocol_bytes': len(json.dumps({'native_rail_protocol_observation': original}, indent=2).encode()),
            'extended_actual_protocol_and_full_guide_buffers_bytes': len(encoded),
            'unchanged_output_cap': 131072, 'remaining_bytes': 131072 - len(encoded),
            'synthetic_unauthorized_guide_expansion_exceeds_cap': True,
            'original_protocol_sequences_unchanged': True,
            'later_bodyless_invalidation_preserves_distinct_prior_body_row': True,
            'limits': 'Python pretty JSON sizing uses actual 0f protocol rows plus deliberately full new finite guide/operand values. It is not a guarantee that every future trace fits or a JVM/Gson execution. The unchanged Java whole-output cap explicitly returns an observer-only unavailable summary if exceeded, without changing the original journey status.'}


if __name__ == '__main__':
    out = {'schema': 1, 'source': source_checks(), 'targets': target_checks(), 'retention': retention_checks(),
           'limitations': ['No Java compilation, Mixin injection or native execution.',
                           'No prior grouped false operand or path-invalidation cause is established.',
                           'The first/last transition buffers omit intermediate guide facts; first/last returned plans may be truncated at 32 nodes.',
                           'Any absent/short-circuited/error operand remains unobserved, not false.']}
    (ROOT / 'author-controls.json').write_text(json.dumps(out, indent=2) + '\n')
    print(json.dumps({'status': 'PASS', 'report': identity((ROOT / 'author-controls.json').read_bytes()),
                      'guide_sites': out['source']['guide_sites'],
                      'operand_targets': len(out['targets']['actual_call_targets']),
                      'retention': out['retention']}, indent=2))
