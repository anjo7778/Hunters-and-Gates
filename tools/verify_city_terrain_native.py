"""Reject incomplete combined-terrain component evidence; this is not full-city acceptance."""
import argparse
import json
from pathlib import Path

EXPECTED = {
    'actual_native_delegate_spawn_and_country_origin',
    'actual_geographic_column_variation',
    'physical_city_road_on_native_geographic_terrain',
    'physical_native_rural_ground',
}


def integer(value, low, high):
    return type(value) is int and low <= value <= high


def verify(path, source):
    path = Path(path)
    if path.stat().st_size > 1_000_000:
        raise ValueError('Oversized terrain evidence')
    result = json.loads(path.read_text(encoding='utf-8'))
    if result.get('schema') != 1 or result.get('status') != 'passed' or result.get('source') != source:
        raise ValueError('Missing, failed or stale combined-terrain result')
    checks = result.get('checks', [])
    if len(checks) != 4 or {item.get('name') for item in checks} != EXPECTED:
        raise ValueError('Missing or duplicated native combined-terrain checks')
    checks = {item['name']: item for item in checks}
    origin = checks['actual_native_delegate_spawn_and_country_origin']
    spawn = origin.get('spawn', [])
    if (len(spawn) != 3 or spawn[0] != 471170 or spawn[2] != -150613
            or not integer(spawn[1], -63, 318)
            or origin.get('provider_version') != '7.3.1+hg.terrain.1/adapter-2-roads-2.0.0'):
        raise ValueError('Wrong native geographic spawn or source-built provider identity')
    config = origin.get('configuration_hash', '')
    if len(config) != 64 or any(char not in '0123456789abcdef' for char in config):
        raise ValueError('Missing exact resolved world-configuration identity')
    heights = checks['actual_geographic_column_variation'].get('heights', [])
    if len(heights) != 9 or not all(integer(y, -63, 318) for y in heights) or len(set(heights)) < 2:
        raise ValueError('Geographic evidence is flat, incomplete or outside standard height')
    road = checks['physical_city_road_on_native_geographic_terrain']
    paved, clear = road.get('paved_columns'), road.get('clear_columns')
    if not integer(paved, 32, 256) or not integer(clear, 32, paved):
        raise ValueError('Missing bounded physical pavement and two-block clearance')
    materials = road.get('materials', {})
    if not materials or not all(isinstance(key, str) and (key.startswith('minecraft:') or key == 'roads:asphalt') and integer(count, 1, 2048) for key, count in materials.items()):
        raise ValueError('Missing actual native road materials')
    if not integer(materials.get('roads:asphalt'), 32, 2048):
        raise ValueError('The selected Roads palette has no actual native asphalt proof')
    rural = checks['physical_native_rural_ground']
    if not integer(rural.get('supported_columns'), 8, 16):
        raise ValueError('Missing actual native rural support')
    heights = rural.get('native_heights', [])
    if len(heights) != 16 or not all(integer(y, -63, 318) for y in heights):
        raise ValueError('Missing native rural column measurements')
    for item in [road, rural]:
        chunk = item.get('chunk', [])
        if len(chunk) != 2 or not all(integer(n, -125000, 125000) for n in chunk):
            raise ValueError('Invalid actual native chunk coordinates')
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('evidence', type=Path)
    parser.add_argument('--source', required=True)
    args = parser.parse_args()
    verify(args.evidence, args.source)
    print('Verified 4 native combined-terrain component checks; full integration/visual acceptance remains separate')


if __name__ == '__main__':
    main()
