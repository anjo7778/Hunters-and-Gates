#!/usr/bin/env python3
"""Read pinned class bytes only; never load/execute Java or mutate source/refs."""
from collections import Counter
from pathlib import Path
import hashlib
import importlib.util
import json
import os
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parent
ADDON = Path('/dev/shm/phase6-native-core-collection-observation/original-addon.jar')
MTR = Path('/workspace/scratch/f4c6675a8493/hunters-and-gates/addon/.runtime-libs/MTR-neoforge-4.1.0-beta.2+1.21.1.jar')
REPO = '/workspace/scratch/b14867117a1a/hunters-and-gates'
READER = Path('/dev/shm/phase6-client-20261204/fa2-rail/read_mtr_methods.py')
PURE_READER = Path('/dev/shm/phase6-client-20261204/native-entity-lifetime-review/pure_class_reader.py')
GUARD_PATH = 'addon/src/main/java/com/huntersandgates/transport/service/MtrTicketGuard.java'
GUARD_MEMBER = 'com/huntersandgates/transport/service/MtrTicketGuard.class'
GUARD_BLOB = '2d7f455a567f906eb7713935c4848356e1dd1ef5'
METHOD = ('allowPacket', '(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z')


def identity(raw):
    return {'bytes': len(raw), 'sha256': hashlib.sha256(raw).hexdigest(),
            'git_blob': hashlib.sha1(b'blob ' + str(len(raw)).encode() + b'\0' + raw).hexdigest()}


def file_sha(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b''):
            h.update(block)
    return {'bytes': path.stat().st_size, 'sha256': h.hexdigest()}


def class_header(raw, reader):
    """Resolve native inheritance without class loading; CP owners stay authoritative."""
    r = reader(raw)
    assert r.number(4) == 0xcafebabe
    r.take(4)
    cp = [None] * r.number(2)
    i = 1
    while i < len(cp):
        tag = r.number(1)
        if tag == 1:
            cp[i] = r.take(r.number(2)).decode('utf-8', 'replace')
        elif tag in (3, 4):
            r.take(4)
        elif tag in (5, 6):
            r.take(8)
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            cp[i] = r.number(2)
        elif tag in (9, 10, 11, 12, 17, 18):
            r.take(4)
        elif tag == 15:
            r.take(3)
        else:
            raise AssertionError(('CP tag', tag))
        i += 1
    r.take(2)
    this_index, super_index = r.number(2), r.number(2)
    return cp[cp[this_index]], None if super_index == 0 else cp[cp[super_index]]


def main():
    spec = importlib.util.spec_from_file_location('reader', READER)
    reader = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(reader)
    from pure_class_reader import Reader

    addon_id, mtr_id = file_sha(ADDON), file_sha(MTR)
    assert addon_id == {'bytes': 20762813, 'sha256': 'f049da19957ae748704af93fbbf941eeb451b0788cadccefb28ca88c9a5b3087'}
    assert mtr_id == {'bytes': 110673298, 'sha256': 'ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa'}
    with zipfile.ZipFile(ADDON) as z:
        raw = z.read(GUARD_MEMBER)
    assert identity(raw)['sha256'] == '697ae74f22b459f5ece65789c4a9192d022a14c36457743191c6298b24b08ff5'
    owner, methods, symbol = reader.parse(raw)
    code = methods[METHOD]
    assert len(code) == 1223
    assert hashlib.sha256(code).hexdigest() == '578064ef7cfe85c850abf1fb8997f03c5f59e630db93137ca23ced1cc82c4e7d'
    text = reader.disassemble(raw, {'allowPacket'})
    calls = []
    for line in text.splitlines()[1:]:
        parts = line.split(None, 3)
        if len(parts) == 4 and parts[1] in ('invokevirtual', 'invokeinterface', 'invokestatic', 'invokespecial'):
            calls.append({'offset': int(parts[0]), 'opcode': parts[1], 'target': parts[3]})
    by_target = {}
    for row in calls:
        by_target.setdefault(row['target'], []).append(row['offset'])
    op = 'java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;'
    optional_offsets = [8, 76, 553, 738, 781, 799, 842, 878]
    assert by_target[op] == optional_offsets
    roles = ['plan', 'simulator', 'trip', 'origin_stop', 'origin_platform',
             'destination_stop', 'destination_platform', 'mtr_route_link']
    casts = ['com/huntersandgates/transport/service/RailInfrastructurePlan',
             'org/mtr/core/simulation/Simulator',
             'com/huntersandgates/transport/service/TransportState$Trip',
             'com/huntersandgates/transport/service/RailInfrastructurePlan$Stop',
             'org/mtr/core/data/Platform',
             'com/huntersandgates/transport/service/RailInfrastructurePlan$Stop',
             'org/mtr/core/data/Platform', 'java/lang/String']
    optional = []
    for ordinal, (offset, role, cast) in enumerate(zip(optional_offsets, roles, casts)):
        assert code[offset] == 0xb6 and code[offset + 3] == 0xc0
        actual_cast = symbol(int.from_bytes(code[offset + 4:offset + 6], 'big'))
        assert actual_cast == cast, (ordinal, actual_cast, cast)
        optional.append({'ordinal': ordinal, 'offset': offset, 'source_role': role, 'following_checkcast': actual_cast})

    expected = {
        'com/huntersandgates/transport/service/TransportService.clock:(Lnet/minecraft/server/MinecraftServer;)J': [723],
        'com/huntersandgates/transport/service/TransportState.available:(Lcom/huntersandgates/transport/service/TransportState$Route;)Z': [890],
        'com/huntersandgates/transport/service/TransportState$Trip.departureCycle:()J': [900],
        'com/huntersandgates/city/infrastructure/InfrastructureServer.isReady:(Lnet/minecraft/server/level/ServerLevel;Ljava/lang/String;)Z': [921],
        'net/minecraft/server/level/ServerPlayer.distanceToSqr:(Lnet/minecraft/world/phys/Vec3;)D': [936],
        'org/mtr/core/data/VehicleExtraData.getThisPlatformId:()J': [951],
        'org/mtr/core/data/Platform.getId:()J': [956, 989],
        'org/mtr/core/data/VehicleExtraData.getDoorMultiplier:()I': [968],
        'org/mtr/core/data/VehicleExtraData.getNextPlatformId:()J': [984],
        'org/mtr/core/data/VehicleExtraData.getThisRouteId:()J': [1001],
        'org/mtr/core/data/VehicleExtraData.getNextRouteId:()J': [1023],
        'com/huntersandgates/transport/service/MtrNativeAdapter.stableId:(Ljava/lang/String;)J': [150, 1011, 1033],
    }
    for target, offsets in expected.items():
        assert by_target[target] == offsets, (target, by_target.get(target), offsets)
    expected_branches = {
        893: (0x99, 1040), 904: (0x9b, 1040), 909: (0xc6, 1040),
        924: (0x99, 1040), 943: (0x9d, 1040), 960: (0x9a, 1040),
        971: (0x9e, 1040), 976: (0xc6, 1040), 993: (0x9a, 1040),
        1015: (0x99, 1049), 1037: (0x99, 1049),
    }
    for offset, (opcode, target) in expected_branches.items():
        assert code[offset] == opcode
        assert offset + int.from_bytes(code[offset + 1:offset + 3], 'big', signed=True) == target

    # Concrete mismatch checks: do not accept source-declaration owners instead of CP owners,
    # a wrong native return descriptor, or a shifted origin-platform ordinal.
    absent = [
        'net/minecraft/world/entity/Entity.distanceToSqr:(Lnet/minecraft/world/phys/Vec3;)D',
        'org/mtr/core/data/NameColorDataBase.getId:()J',
        'org/mtr/core/data/VehicleExtraData.getDoorMultiplier:()D',
    ]
    assert all(target not in by_target for target in absent)
    assert optional[3]['following_checkcast'] != 'org/mtr/core/data/Platform'
    assert optional[5]['following_checkcast'] != 'org/mtr/core/data/Platform'

    inheritance = []
    with zipfile.ZipFile(MTR) as native:
        for start, method in [
            ('org/mtr/core/data/Platform', ('getId', '()J')),
            ('org/mtr/core/data/VehicleExtraData', ('getThisPlatformId', '()J')),
            ('org/mtr/core/data/VehicleExtraData', ('getNextPlatformId', '()J')),
            ('org/mtr/core/data/VehicleExtraData', ('getThisRouteId', '()J')),
            ('org/mtr/core/data/VehicleExtraData', ('getNextRouteId', '()J')),
            ('org/mtr/core/data/VehicleExtraData', ('getDoorMultiplier', '()I')),
        ]:
            chain, current = [], start
            for _ in range(16):
                body = native.read(current + '.class')
                actual, parent = class_header(body, Reader)
                assert actual == current
                _, native_methods, _ = reader.parse(body)
                chain.append({'owner': current, **identity(body)})
                if method in native_methods:
                    definition = native_methods[method]
                    inheritance.append({'call_site_owner': start, 'method': method[0],
                                        'descriptor': method[1], 'declaration_owner': current,
                                        'code': identity(definition), 'chain': chain})
                    break
                current = parent
            else:
                raise AssertionError(('unresolved native getter', start, method))

    env = dict(os.environ, GIT_NO_LAZY_FETCH='1')
    source_rows = []
    for revision in ['cb7bf5cd', '60b78010071ae6f75c6512a1f1bd585a65ec01c9']:
        line = subprocess.check_output(['git', '-C', REPO, 'ls-tree', revision, '--', GUARD_PATH], env=env).decode().strip()
        assert line.split()[2] == GUARD_BLOB
        source_rows.append({'revision': revision, 'ls_tree': line})
    source = subprocess.check_output(['git', '-C', REPO, 'cat-file', 'blob', GUARD_BLOB], env=env)
    assert identity(source)['git_blob'] == GUARD_BLOB
    assert identity(source)['sha256'] == '8913b8e48823c95978c62e8a433d9d6d3aea935417a71cb24cfd82db9a732542'
    api = json.loads((ROOT / 'source-api-binding.json').read_text())
    assert api['source'] == '0f659e43d14039fa69ce98bfdcc2752faecd570e'
    assert api['tree_sha'] == 'e6fb5c083fe264e3ea1f6c6e157adfec3a6d5ce3' and api['tree_truncated'] is False
    assert api['leaf']['sha'] == GUARD_BLOB and api['leaf']['path'] == GUARD_PATH

    report = {
        'schema': 1, 'kind': 'independent_compiled_admission_observation_target_audit',
        'scope': 'Pure Python byte decoding and read-only Git objects. No JVM, compilation, mixin injection, native execution or previous-failure-operand claim.',
        'tested_source': api['source'], 'tested_tree': api['tree_sha'],
        'addon_reference': {**addon_id, 'source_scope': 'Original cb7 compiled addon; relevant production source remains byte-identical through60b and0f.'},
        'native_jar': mtr_id, 'class_member': GUARD_MEMBER, 'class_identity': identity(raw),
        'method': {'owner': owner, 'name': METHOD[0], 'descriptor': METHOD[1], 'code': identity(code)},
        'guard_source': {'path': GUARD_PATH, **identity(source), 'git_reads': source_rows, 'actual_0f_api_leaf': api['leaf']},
        'original_reader_dependencies': [{'path': str(p), **identity(p.read_bytes())} for p in [READER, PURE_READER]],
        'optional_or_else_sites': optional,
        'group_getter_and_authority_targets': [{'target': target, 'static_site_count': len(offsets), 'offsets': offsets} for target, offsets in expected.items()],
        'guard_short_circuit_branches': [{'offset': offset, 'opcode_hex': hex(op), 'target': target} for offset, (op, target) in expected_branches.items()],
        'native_getter_inheritance': inheritance,
        'meaningful_mismatch_controls': {'incorrect_owner_or_return_descriptor_absent': absent, 'stop_ordinals3_and5_are_not_platforms': True},
        'interpretation_limits': [
            'Static site counts are not counts of runtime evaluations. Earlier guards and short-circuit branches may prevent any later getter from executing.',
            'Clock is read before stop/platform resolution; it must not be reread while reporting.',
            'Origin/destination platform Optional.orElse is skipped when its Stop is null. Absence of that callback means not evaluated, not false.',
            'The booked-route stableId call is ordinal1 for current route and ordinal2 for next route; ordinal0 is an earlier managed-depot lookup.',
            'The next-route getter and second route stableId execute only when the current-route comparison fails.',
            'Use the exact constant-pool owner/descriptor at the hook site, even when a method is declared in a superclass.',
            'Each wrapper must forward original arguments once, return the same value and preserve original exceptions and original enclosing RuntimeException handling.',
            'This audit checks observation targets. Candidate source, gating, capture lifecycle, bounded retention and actual injection still require separate review.'
        ],
    }
    (ROOT / 'MtrTicketGuard.allowPacket.bytecode.txt').write_text(text)
    (ROOT / 'independent-target-review.json').write_text(json.dumps(report, indent=2) + '\n')
    print(json.dumps({'verdict': 'PASS_STATIC_TARGET_BINDING', 'optional_sites': len(optional),
                      'target_signatures': len(expected), 'short_circuit_branches': len(expected_branches),
                      'getter_hierarchies': len(inheritance), 'mismatch_controls': 5,
                      'review': identity((ROOT / 'independent-target-review.json').read_bytes())}))


if __name__ == '__main__':
    main()
