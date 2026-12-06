"""Export only an independently verified native city preview for user-controlled development play."""
import argparse
import gzip
import hashlib
import json
import math
import os
from pathlib import Path
import re
import tarfile

from verify_city_provider_preview import verify, required_frame_names

MAX_WORLD_BYTES = 512 * 1024 * 1024
MAX_FILES = 20000


def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(131072), b''):
            h.update(block)
    return h.hexdigest()


def linked(path):
    return path.is_symlink() or getattr(path, 'is_junction', lambda: False)()


def component(value):
    return isinstance(value, str) and value not in ('.', '..') and re.fullmatch(r'[A-Za-z0-9_.-]{1,128}', value)


def export(game, output, source, seed, market_frontage=False):
    game = Path(game).resolve()
    evidence = game / 'provider-evidence'
    result = (verify(evidence, source, seed, architecture=True, market_frontage=True)
              if market_frontage else verify(evidence, source, seed))
    for frame in result.get('frames', []):
        if result.get('civilization_mode') == 'native_construction_2' and frame.get('name') == 'creation-settings':
            continue  # Verified creation GUI is photographed before a world/player exists.
        for key in ('player_position', 'camera_position'):
            value = frame.get(key)
            if not isinstance(value, list) or len(value) != 3 or not all(type(n) in (int, float) and math.isfinite(n) for n in value):
                raise ValueError('Missing actual native player/camera pose')
        if sum((a-b)**2 for a,b in zip(frame['player_position'], frame['camera_position'])) > 64:
            raise ValueError('Native camera is detached from its preview player')
    if len(result.get('frames', [])) != len(required_frame_names(result)):
        raise ValueError('Missing native camera observations')
    folder = result.get('world')
    if not component(folder):
        raise ValueError('Unsafe or missing verified world name')
    saves = game / 'saves'
    world = saves / folder
    if linked(saves) or linked(world) or world.resolve().parent != saves.resolve() or not world.is_dir():
        raise ValueError('World escapes the native saves directory or is missing')
    rejoin = next(check for check in result['checks'] if check.get('step') == 'same-provider real disk-save and fresh native server rejoin')
    checkpoint = rejoin.get('checkpoint')
    if not component(checkpoint) or not checkpoint.endswith('.dat'):
        raise ValueError('Missing actual saved provider checkpoint identity')
    for path in (world / 'level.dat', world / 'data' / checkpoint):
        if linked(path) or not path.is_file() or path.stat().st_size == 0:
            raise ValueError('Missing native level or provider save data')
    records, aliases, total, directories = [], set(), 0, 0
    for base, names, files in os.walk(world, followlinks=False):
        directories += 1
        if directories > MAX_FILES:
            raise ValueError('Oversized world directory tree')
        for name in names:
            if linked(Path(base) / name):
                raise ValueError('Linked world directories cannot be exported')
        for name in sorted(files):
            path = Path(base) / name
            if linked(path) or not path.is_file():
                raise ValueError('Linked or special world files cannot be exported')
            relative = path.relative_to(world).as_posix()
            reserved = {'CON', 'PRN', 'AUX', 'NUL'} | {prefix + str(n) for prefix in ('COM', 'LPT') for n in range(1, 10)}
            if any(not component(part) or part.endswith('.') or part.split('.')[0].upper() in reserved for part in path.relative_to(world).parts):
                raise ValueError('World paths cannot be represented safely on Windows')
            if relative == 'session.lock':
                continue
            if relative.casefold() in aliases:
                raise ValueError('World paths collide on Windows')
            aliases.add(relative.casefold())
            stat = path.stat()
            total += stat.st_size
            if total > MAX_WORLD_BYTES or len(records) >= MAX_FILES:
                raise ValueError('Oversized native preview world')
            records.append(dict(path=relative, size=stat.st_size, sha256=digest(path), mtime_ns=stat.st_mtime_ns))
    output = Path(output).resolve()
    if output.is_relative_to(world.resolve()) or world.resolve().is_relative_to(output):
        raise ValueError('Export output overlaps the native world')
    output.mkdir(parents=True, exist_ok=False)
    temporary = output / 'city-world.tar.gz.partial'
    archive = output / 'city-world.tar.gz'
    try:
        with temporary.open('xb') as raw, gzip.GzipFile(filename='', mode='wb', fileobj=raw, mtime=0) as compressed, tarfile.open(fileobj=compressed, mode='w|') as bundle:
            for record in sorted(records, key=lambda record: record['path']):
                path = world / record['path']
                info = tarfile.TarInfo('world/' + record['path'])
                info.size, info.mode, info.mtime = record['size'], 0o600, 0
                with path.open('rb') as stream:
                    bundle.addfile(info, stream)
                if path.stat().st_mtime_ns != record['mtime_ns'] or path.stat().st_size != record['size']:
                    raise ValueError('Native save changed during export')
        if temporary.stat().st_size > MAX_WORLD_BYTES:
            raise ValueError('Oversized compressed native world')
        temporary.replace(archive)
        manifest = dict(schema=1, status='VERIFIED_GENERATOR_PREVIEW', source=source, seed=seed,
                        original_world=folder, archive=archive.name, archive_sha256=digest(archive),
                        uncompressed_bytes=total, file_count=len(records),
                        preview_result_sha256=digest(evidence / 'result.json'), terrain_mode=result.get('terrain_mode', 'vanilla'),
                        architecture_mode=result.get('architecture_mode', 'legacy'),
                        scope='Development free roam from native generation/furniture/save-rejoin/frame checks; full civilization and transport acceptance remains separate',
                        files=[{key: record[key] for key in ('path', 'size', 'sha256')} for record in records])
        (output / 'manifest.json').write_text(json.dumps(manifest, indent=2) + '\n', encoding='utf-8')
        return manifest
    finally:
        if temporary.exists():
            temporary.unlink()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('game', type=Path)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--source', required=True)
    parser.add_argument('--seed', type=int, required=True)
    parser.add_argument('--market-frontage', action='store_true')
    args = parser.parse_args()
    result = export(args.game, args.output, args.source, args.seed, args.market_frontage)
    print('Exported verified development preview:', result['file_count'], 'files /', result['uncompressed_bytes'], 'bytes; full acceptance remains separate')


if __name__ == '__main__':
    main()
