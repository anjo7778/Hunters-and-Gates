"""Read-only checkpoint diagnostics for the original shared Monarch runner.

An emitted summary never authorizes a stage or resumes a world. The host
runner and its original native observations remain the acceptance owners.
"""
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import uuid

from run_alpha2_shared_monarch import IDENTITIES, KINDS, original_file, original_uuid, require, stage_banks
from verify_native_parking_commission import digest, read_nbt, tag


def player_values(path, actor):
    data = read_nbt(path, limit=8 * 1024 * 1024)
    words = tag(data, 'UUID', 11)
    require(len(words) == 4 and uuid.UUID(bytes=struct.pack('>4i', *words)) == uuid.UUID(actor),
            'The saved player does not own this journey')
    state = tag(tag(data, 'neoforge:attachments', 10), 'sololeveling:player_variables', 10)
    values = {'health': tag(data, 'Health', 5), 'food': tag(data, 'foodLevel', 3),
              'saturation': tag(data, 'foodSaturationLevel', 5)}
    for key in ('Level', 'Xp', 'SkillPoints', 'Strength', 'MP', 'golds'):
        values[key] = tag(state, key, 6)
    require(all(math.isfinite(x) for x in values.values()), 'Non-finite native value')
    return values


def inspect(run, *, banks=False):
    result = run / 'result.json'
    require(original_file(result, 1024 * 1024), 'Missing or linked host result')
    host = json.loads(result.read_bytes())
    identity = host['identity']
    require(host['schema'] == 1 and identity in IDENTITIES and host['run'] == run.name
            and host['status'] in ('passed', 'failed'), 'Unknown campaign')
    for key in ('source_commit', 'source_tree'):
        require(re.fullmatch('[a-f0-9]{40}', host[key]), 'Missing source identity')
    root = run / 'runtime' / 'shared-monarch-evidence' / identity
    paths = [root / name for name in ('journey.original.json', 'journey.failure.original.json')]
    present = [p for p in paths if p.exists() or p.is_symlink()]
    require(len(present) == 1 and original_file(present[0], 1024 * 1024), 'Missing or competing journey files')
    journey = present[0]
    row = json.loads(journey.read_bytes())
    require(row['identity'] == identity and row['status'] == ('passed' if journey == paths[0] else 'failed'),
            'Journey identity mismatch')
    actor = original_uuid(row['actor'], 'Actor')
    stages = row['returned_stages']
    require([s['kind'] for s in stages] == list(KINDS[:len(stages)]), 'Returns must be an ordered prefix')
    if row['status'] == 'failed':
        require(row['completed_return_checkpoints'] == len(stages) and row['combined_journey_qualified'] is False,
                'Failure return count or scope mismatch')
    else:
        require(len(stages) == len(KINDS), 'Incomplete native success record')
    output = []
    seen = set()
    for stage in stages:
        kind = stage['kind']
        for key in ('attempt', 'return'):
            value = original_uuid(stage[key], key)
            require(value not in seen, 'Repeated stage identity')
            seen.add(value)
        for source in ('player', 'world'):
            name = kind.lower() + '-' + source + '.original.nbt'
            # Accept either producer's separator. Never open a path from JSON.
            recorded = stage[source + '_file'].replace('\\', '/')
            require(recorded == f'shared-monarch-evidence/{identity}/{name}', 'Unexpected checkpoint path')
            path = root / name
            require(original_file(path, 64 * 1024 * 1024) and digest(path) == stage[source + '_sha256'],
                    'Missing, changed or linked ' + source + ' record')
        output.append({'kind': kind, 'player_sha256': stage['player_sha256'], 'world_sha256': stage['world_sha256'],
                       **player_values(root / (kind.lower() + '-player.original.nbt'), actor)})
    result = {'diagnostic_only': True, 'source': host['source_commit'], 'tree': host['source_tree'],
            'host_status': host['status'], 'journey_status': row['status'], 'identity': identity,
            'host_sha256': digest(result), 'journey_sha256': digest(journey), 'actor': actor, 'returns': output}

    if banks:
        # Verify the original host digest even on a failed run. Never use
        # previously exported summaries to establish a post-level balance.
        console = run / 'console.original.log'
        require(original_file(console, 64 * 1024 * 1024), 'Missing or linked native console')
        raw = console.read_bytes()
        require(hashlib.sha256(raw).hexdigest() == host['console_sha256'], 'Changed native console')
        result['console_sha256'] = host['console_sha256']
        result['settled_banks'] = stage_banks(run / 'runtime', row, raw.decode('utf-8', 'strict'))
    return result


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('run', type=Path, help='Retained directory containing result.json and runtime/')
    parser.add_argument('--banks', action='store_true', help='Require original console and post-level native files')
    args = parser.parse_args()
    print(json.dumps(inspect(args.run.absolute(), banks=args.banks), indent=2, allow_nan=False))
