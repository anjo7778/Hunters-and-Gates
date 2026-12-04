"""Pure-Python class-file evidence reader; never loads or executes a Java class."""
from pathlib import Path
import hashlib
import json
import struct
import zipfile

ROOT = Path(__file__).resolve().parent
CACHE = Path('/workspace/scratch/f4c6675a8493/hunters-and-gates/addon/.runtime-libs')


class Reader:
    def __init__(self, data):
        self.data, self.at = data, 0

    def take(self, size):
        data = self.data[self.at:self.at + size]
        assert len(data) == size
        self.at += size
        return data

    def number(self, size):
        return int.from_bytes(self.take(size), 'big')


def parse(data):
    r = Reader(data)
    assert r.number(4) == 0xcafebabe
    minor, major, count = r.number(2), r.number(2), r.number(2)
    cp = [None] * count
    index = 1
    while index < count:
        tag = r.number(1)
        if tag == 1:
            cp[index] = (tag, r.take(r.number(2)).decode('utf-8', 'replace'))
        elif tag in (3, 4):
            cp[index] = (tag, r.take(4))
        elif tag in (5, 6):
            cp[index] = (tag, r.take(8))
            index += 1
        elif tag in (7, 8, 16, 19, 20):
            cp[index] = (tag, r.number(2))
        elif tag in (9, 10, 11, 12, 17, 18):
            cp[index] = (tag, r.number(2), r.number(2))
        elif tag == 15:
            cp[index] = (tag, r.number(1), r.number(2))
        else:
            raise ValueError(('constant-pool tag', tag))
        index += 1

    def symbol(index):
        value = cp[index]
        if value[0] == 1:
            return value[1]
        if value[0] in (7, 8, 16):
            return symbol(value[1])
        if value[0] == 12:
            return symbol(value[1]) + ':' + symbol(value[2])
        if value[0] in (9, 10, 11):
            return symbol(value[1]) + '.' + symbol(value[2])
        return repr(value)

    r.number(2)
    owner, superclass = symbol(r.number(2)), r.number(2)
    r.take(r.number(2) * 2)

    def attributes():
        result = {}
        for _ in range(r.number(2)):
            name = symbol(r.number(2))
            result[name] = r.take(r.number(4))
        return result

    for _ in range(r.number(2)):
        r.take(6)
        attributes()
    methods = {}
    for _ in range(r.number(2)):
        r.number(2)
        name, descriptor = symbol(r.number(2)), symbol(r.number(2))
        attrs = attributes()
        if 'Code' in attrs:
            code = Reader(attrs['Code'])
            code.take(4)
            methods[(name, descriptor)] = code.take(code.number(4))
    attributes()
    assert r.at == len(data)
    return owner, methods, symbol


def sha(data):
    return hashlib.sha256(data).hexdigest()


jar = CACHE / 'SLR1.3.3.jar'
raw = jar.read_bytes()
assert len(raw) == 42573194 and sha(raw) == '06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb'
classes, parsed = {}, {}
with zipfile.ZipFile(jar) as archive:
    for stem, package in [('DungeonRuntimeGenerator', 'dungeon/runtime'), ('DungeonEncounterRuntime', 'dungeon/runtime'),
                          ('ProceduralDungeonCompletionHandler', 'dungeon'), ('DungeonReturnPortalSpawner', 'dungeon/runtime'),
                          ('DungeonInstanceSavedData$Instance', 'dungeon/runtime'), ('Portal12Entity', 'entity')]:
        member = f'net/solocraft/{package}/{stem}.class'
        data = archive.read(member)
        classes[stem] = {'member': member, 'size_bytes': len(data), 'sha256': sha(data)}
        parsed[stem] = parse(data)


def code_for(stem, name):
    matches = [(descriptor, code) for (method, descriptor), code in parsed[stem][1].items() if method == name]
    assert len(matches) == 1, (stem, name, len(matches))
    return matches[0]


checks = []
targets = [
    ('DungeonRuntimeGenerator', 'persistAnchors', 94, 0x13, 'return_portal'),
    ('DungeonRuntimeGenerator', 'persistAnchors', 104, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.exit:()Ljava/util/Optional;'),
    ('DungeonRuntimeGenerator', 'persistAnchors', 116, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.setExit:(Lnet/minecraft/core/BlockPos;)Z'),
    ('DungeonEncounterRuntime', 'completeInstance', 60, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.exit:()Ljava/util/Optional;'),
    ('DungeonEncounterRuntime', 'completeInstance', 97, 0xb8, 'net/solocraft/dungeon/ProceduralDungeonCompletionHandler.safeReturnPortalPosition:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;'),
    ('DungeonEncounterRuntime', 'completeInstance', 105, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.setExit:(Lnet/minecraft/core/BlockPos;)Z'),
    ('DungeonEncounterRuntime', 'completeInstance', 175, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.setReturnPortalSuppressed:(Z)Z'),
    ('DungeonEncounterRuntime', 'completeInstance', 253, 0xb8, 'net/solocraft/dungeon/ProceduralDungeonCompletionHandler.spawnScopedReturnPortal:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;Ljava/lang/String;)Z'),
    ('DungeonEncounterRuntime', 'lambda$completeInstance$15', 1, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.playerStart:()Ljava/util/Optional;'),
    ('DungeonEncounterRuntime', 'ensureDeferredReturnPortal', 8, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.returnPortalSuppressed:()Z'),
    ('DungeonEncounterRuntime', 'ensureDeferredReturnPortal', 32, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.exit:()Ljava/util/Optional;'),
    ('DungeonEncounterRuntime', 'ensureDeferredReturnPortal', 127, 0xb8, 'net/solocraft/dungeon/ProceduralDungeonCompletionHandler.spawnScopedReturnPortal:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;Ljava/lang/String;)Z'),
    ('ProceduralDungeonCompletionHandler', 'spawnScopedReturnPortal', 41, 0xb6, 'net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.id:()Ljava/util/UUID;'),
    ('ProceduralDungeonCompletionHandler', 'spawnScopedReturnPortal', 46, 0xb8, 'net/solocraft/dungeon/runtime/DungeonReturnPortalSpawner.spawn:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Ljava/util/UUID;Ljava/lang/String;)Lnet/minecraft/world/entity/Entity;'),
]
for stem, name, offset, opcode, expected in targets:
    descriptor, code = code_for(stem, name)
    assert code[offset] == opcode
    index = int.from_bytes(code[offset + 1:offset + 3], 'big')
    observed = parsed[stem][2](index)
    assert observed == expected, (stem, name, offset, observed)
    checks.append({'class': stem, 'method': name, 'descriptor': descriptor, 'bytecode_offset': offset,
                   'opcode': hex(opcode), 'constant_pool_index': index, 'actual_symbol': observed, 'code_sha256': sha(code)})

getters = {}
for name in ('dimension', 'exit'):
    descriptor, code = code_for('DungeonInstanceSavedData$Instance', name)
    assert code[0:2] == b'\x2a\xb4' and code[-1] == 0xb0
    field = parsed['DungeonInstanceSavedData$Instance'][2](int.from_bytes(code[2:4], 'big'))
    if name == 'dimension':
        assert len(code) == 5
        call = None
    else:
        assert len(code) == 8 and code[4] == 0xb8
        call = parsed['DungeonInstanceSavedData$Instance'][2](int.from_bytes(code[5:7], 'big'))
        assert call == 'java/util/Optional.ofNullable:(Ljava/lang/Object;)Ljava/util/Optional;'
    getters[name] = {'descriptor': descriptor, 'raw_code_hex': code.hex(), 'field': field, 'only_additional_call': call,
                     'reads_world_or_saved_data': False, 'mutates_state_or_loads_chunks': False}

resource_jar = CACHE / 'slrdungeons-0.34.1-beta.jar'
resource_bytes = resource_jar.read_bytes()
assert len(resource_bytes) == 89310737 and sha(resource_bytes) == 'e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197'
with zipfile.ZipFile(resource_jar) as archive:
    entry = 'data/slrdungeons/slr/rooms/the_absolute_being_entrance.json'
    data = archive.read(entry)
    definition = json.loads(data)
    entrance = {'member': entry, 'sha256': sha(data), 'markers': definition['markers']}
retained = {}
for stem in ('DungeonRuntimeGenerator', 'DungeonEncounterRuntime', 'ProceduralDungeonCompletionHandler', 'Portal12Entity'):
    p = Path('/dev/shm/hg-npc-custody-readonly') / (stem + '.javap.txt')
    retained[str(p)] = {'size_bytes': p.stat().st_size, 'sha256': sha(p.read_bytes())}
report = {'schema': 1, 'scope': 'pure_Python_class_byte_reader_no_JVM_no_native_execution',
          'jar': {'path': str(jar), 'size_bytes': len(raw), 'sha256': sha(raw)},
          'resource_jar': {'path': str(resource_jar), 'size_bytes': len(resource_bytes), 'sha256': sha(resource_bytes)},
          'classes': classes, 'critical_method_offsets_independently_bound_to_original_class_bytes': checks,
          'actual_getters': getters, 'entrance_resource': entrance, 'retained_disassembly_files': retained,
          'limits': ['Checks bind the listed exact opcodes/constant-pool references and complete getter bodies, not every instruction in the retained disassembly.',
                     'No actual27 exit coordinates, suppression state, portal existence or native chunk visibility are inferred.']}
(ROOT / 'native-owner-binding.json').write_text(json.dumps(report, indent=2) + '\n')
print(json.dumps({'status': 'PASS', 'bound_references': len(checks), 'getters': getters, 'output': str(ROOT / 'native-owner-binding.json')}, indent=2))
