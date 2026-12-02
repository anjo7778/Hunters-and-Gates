"""Read-only saved-road analysis; source-equivalent Dijkstra/Path compaction.

This does not run Minecraft or claim that a native vehicle traversed a route.
The input is the unmodified disposable native replay's saved road checkpoint.
"""
from pathlib import Path
import collections
import gzip
import hashlib
import heapq
import io
import json
import struct
import subprocess
import sys

ROOT = Path('/workspace/scratch/c8e16ef8422a')
DATA = ROOT / 'ferry-clock-replay/addon/build/modern-test-world/saves/hunters-gates-modern-smoke/data/huntersgates_road_construction.dat'
SOURCE = '800ca0b'
ROUTE = 'addon/src/main/java/com/huntersandgates/transport/service/RoadVehicleRoute.java'
raw = DATA.read_bytes()
stream = io.BytesIO(gzip.decompress(raw))

def number(fmt):
    return struct.unpack('>' + fmt, stream.read(struct.calcsize('>' + fmt)))[0]

def string():
    return stream.read(number('H')).decode('utf-8')

def payload(kind):
    if kind in (1, 2, 3, 4, 5, 6):
        return number({1: 'b', 2: 'h', 3: 'i', 4: 'q', 5: 'f', 6: 'd'}[kind])
    if kind == 7:
        return stream.read(number('i'))
    if kind == 8:
        return string()
    if kind == 9:
        subtype = number('B')
        return [payload(subtype) for _ in range(number('i'))]
    if kind == 10:
        result = {}
        while (subtype := number('B')):
            key = string()
            result[key] = payload(subtype)
        return result
    if kind in (11, 12):
        return [number('i' if kind == 11 else 'q') for _ in range(number('i'))]
    raise ValueError('Unsupported NBT type: ' + str(kind))

kind = number('B')
string()
saved = payload(kind)['data']
assert stream.read() == b''
points = [tuple(saved['vertices'][i:i + 2]) for i in range(0, len(saved['vertices']), 3)]
indices = {point: index for index, point in enumerate(points)}
spans = list(zip(saved['spans'][::2], saved['spans'][1::2]))
adjacent = [[] for _ in points]

def distance(a, b):
    return abs(a[0] - b[0]) + abs(a[1] - b[1])

def direction(a, b):
    return ((b[0] > a[0]) - (b[0] < a[0]), (b[1] > a[1]) - (b[1] < a[1]))

for a, b in spans:
    length = distance(points[a], points[b])
    adjacent[a].append((b, length))
    adjacent[b].append((a, length))
for edges in adjacent:
    edges.sort()
ends = {row['id']: indices[tuple(row['points'][-2:])]
        for row in saved['access'] if tuple(row['points'][-2:]) in indices}

def compact(sequence):
    result = []
    for point in sequence:
        if result and result[-1] == point:
            continue
        while len(result) > 1 and direction(result[-2], result[-1]) == direction(result[-1], point):
            result.pop()
        result.append(point)
    return result

classes = {'S_jog': {}, 'U_pair': {}, 'terminal_short_link': {}}
route_classes = collections.Counter()
all_turns, short_turns = set(), set()
routes, routes_with_short_turn = 0, 0
for origin, start in sorted(ends.items()):
    costs, previous = [10**30] * len(points), [-1] * len(points)
    costs[start], queue = 0, [(0, start)]
    while queue:
        cost, current = heapq.heappop(queue)
        if cost != costs[current]:
            continue
        for target, length in adjacent[current]:
            if cost + length < costs[target]:
                costs[target], previous[target] = cost + length, current
                heapq.heappush(queue, (costs[target], target))
    for destination, finish in sorted(ends.items()):
        if finish == start or costs[finish] == 10**30:
            continue
        sequence, at = [], finish
        while at != -1:
            sequence.append(points[at])
            at = previous[at]
        path = compact(sequence[::-1])
        routes += 1
        found_short = False
        for index in range(1, len(path) - 1):
            shape = tuple(path[index - 1:index + 2])
            all_turns.add(shape)
            if min(distance(shape[0], shape[1]), distance(shape[1], shape[2])) < 16:
                short_turns.add(shape)
                found_short = True
        routes_with_short_turn += found_short
        found_classes = set()
        for index in range(len(path) - 1):
            length = distance(path[index], path[index + 1])
            if length >= 16:
                continue
            if index == 0 or index + 2 == len(path):
                category = 'terminal_short_link'
                shape = tuple(path[max(0, index - 1):min(len(path), index + 3)])
            else:
                shape = tuple(path[index - 1:index + 3])
                first, middle, last = [direction(a, b) for a, b in zip(shape, shape[1:])]
                assert first[0] * middle[0] + first[1] * middle[1] == 0
                assert middle[0] * last[0] + middle[1] * last[1] == 0
                category = 'S_jog' if first == last else 'U_pair'
                assert category == 'S_jog' or first == (-last[0], -last[1])
            found_classes.add(category)
            classes[category].setdefault(shape, {
                'origin': origin, 'destination': destination, 'shape': shape,
                'short_link_length': length,
                'shape_lengths': [distance(a, b) for a, b in zip(shape, shape[1:])],
                'full_compacted_path': path,
            })
        route_classes.update(found_classes)

source_bytes = subprocess.check_output(['git', 'show', SOURCE + ':' + ROUTE], cwd=ROOT / 'Hunters-and-Gates')
result = {
    'scope': 'Read-only Python reproduction of the source sorted Dijkstra and collinear Path compaction on an actual native saved graph. No Minecraft/JVM execution, source/save modification, vehicle movement or closure changes.',
    'saved_input': {'path': str(DATA), 'bytes': len(raw), 'sha256': hashlib.sha256(raw).hexdigest(),
                    'construction_fingerprint': saved['fingerprint'], 'policy': saved['policy']},
    'algorithm_source': {'commit': SOURCE, 'path': ROUTE, 'sha256': hashlib.sha256(source_bytes).hexdigest(),
                         'tie_order': 'Distance then vertex index; sorted adjacent vertex; replace predecessor only for strictly smaller distance',
                         'closure_set': []},
    'vertices': len(points), 'spans': len(spans), 'access_endpoints': len(ends),
    'ordered_shortest_routes': routes, 'distinct_oriented_compacted_turn_triples': len(all_turns),
    'turn_triples_with_adjacent_link_under16': len(short_turns),
    'routes_with_any_short_compacted_turn': routes_with_short_turn,
    'classification_unit': 'Interior classes use four-point contexts around each short link; terminal class uses endpoint contexts. These counts are not a partition of the turn-triple counts. A route may contain several classes.',
    'classes': {},
}
for category, rows in classes.items():
    records = sorted(rows.values(), key=lambda row: (row['short_link_length'], sum(row['shape_lengths']), row['shape']))
    result['classes'][category] = {
        'distinct_oriented_contexts': len(records),
        'distinct_contexts_ignoring_reversal': len({min(shape, shape[::-1]) for shape in rows}),
        'routes_containing_class': route_classes[category],
        'short_length_distribution': dict(sorted(collections.Counter(row['short_link_length'] for row in records).items())),
        'shortest_exact_examples': records[:3],
        'all_contexts': records,
    }
assert DATA.read_bytes() == raw
json.dump(result, sys.stdout, indent=2)
print()
