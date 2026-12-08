"""Qualify normally generated complete Food premises and their original saved owners.

This adds to the unchanged native construction gate. It does not qualify
regional freight, restaurant purchases, courier arrival or full Citylife.
"""
from pathlib import Path
from uuid import UUID
import argparse
import hashlib
import json
import re
from verify_city_construction_native import verify as construction
from verify_native_parking_commission import parse_json, read_nbt, tag

KINDS = set('FARM GREENHOUSE LIVESTOCK FISHERY FOOD_FACTORY WAREHOUSE AGRICULTURAL_CENTER SUPERMARKET CONVENIENCE_STORE KOREAN_RESTAURANT JAPANESE_RESTAURANT FAST_FOOD STEAKHOUSE CAFE BAKERY BUTCHER FISH_MARKET HUNTER_CAFETERIA GUILD_CAFETERIA'.split())
FIELDS = {'schema', 'facility', 'retail', 'district', 'layout', 'geometry', 'infrastructure',
          'original_owner_bound', 'commissioned', 'premises', 'native_chunks'}


def require(value, message):
    if not value:
        raise ValueError(message)


def observation(data):
    row = data.get('food_district')
    require(type(row) is dict and set(row) == FIELDS and type(row['schema']) is int and row['schema'] == 1,
            'Missing complete normally generated Food observation')
    match = re.fullmatch(r'f/(\d+)/(\d+)/food_district/0', row['facility'])
    require(match is not None, 'Missing original Food reservation identity')
    country, city = match.groups()
    require(row['district'] == f'city_food_{country}_{city}' and row['retail'] == f'f/{country}/{city}/shop/99',
            'Food observation lost its paired original retail reservation')
    require(type(row['layout']) is int and row['layout'] == 2 and row['commissioned'] is True
            and row['original_owner_bound'] is True, 'Food observation has not completed original commissioning')
    require(all(type(row[k]) is str and re.fullmatch('[0-9a-f]{64}', row[k]) for k in ['geometry', 'infrastructure']),
            'Missing original frozen Food/infrastructure identity')
    active = [c for c in data.get('checks', []) if c.get('name') == 'existing_owners_and_final_native_grades_active']
    require(len(active) == 1 and active[0].get('infrastructure') == row['infrastructure'], 'Food belongs to another infrastructure owner')
    premises = row['premises']
    require(type(premises) is list and len(premises) == 19 and {p.get('kind') for p in premises} == KINDS,
            'Complete Food observation requires all nineteen distinct premises')
    workers = set()
    for p in premises:
        original_id = str(UUID(bytes=hashlib.md5((row['district'] + ':' + p['kind']).encode('utf-8')).digest(), version=3))
        require(set(p) == {'id', 'kind', 'counter', 'workers'} and p['id'] == original_id,
                'Food business identity differs from its original district')
        require(type(p['counter']) is list and len(p['counter']) == 3 and all(type(n) is int for n in p['counter'])
                and abs(p['counter'][0]) <= 2_000_000 and abs(p['counter'][2]) <= 2_000_000 and -64 <= p['counter'][1] <= 319,
                'Missing actual original counter position')
        require(type(p['workers']) is list and 1 <= len(p['workers']) <= 32, 'Missing original employed Food identities')
        for worker in p['workers']:
            require(str(UUID(worker)) == worker and worker not in workers, 'Duplicate or malformed original Food worker')
            workers.add(worker)
    chunks = row['native_chunks']
    require(type(chunks) is list and 1 <= len(chunks) <= 80 and all(type(c) is list and len(c) == 2
            and all(type(n) is int and abs(n) <= 125000 for n in c) for c in chunks)
            and len({tuple(c) for c in chunks}) == len(chunks), 'Missing finite original native Food chunks')
    return row


def saved_owners(world, row):
    root = tag(read_nbt(world / 'data/huntersgates_infrastructure.dat', limit=32*1024*1024), 'data', 10)
    require(tag(root, 'food_owner_bound', 1) == 1 and tag(root, 'fingerprint', 8) == row['infrastructure'],
            'Original infrastructure primary lacks its admitted Food owner')
    food = tag(read_nbt(world / 'data/huntersgates_food_economy.dat', limit=8*1024*1024), 'data', 10)
    require(tag(food, 'schema', 3) == 1 and tag(food, 'enabled', 1) == 1, 'Original Food primary is unavailable or disabled')
    districts = [d.value for d in tag(food, 'districts', 9) if d.kind == 10 and tag(d.value, 'id', 8) == row['district']]
    require(len(districts) == 1, 'Original Food primary lost its generated district')
    d = districts[0]
    require(tag(d, 'commissioned', 1) == 1 and tag(d, 'layout', 3) == 2 and tag(d, 'dimension', 8) == 'minecraft:overworld'
            and tag(d, 'fingerprint', 8) == row['geometry'], 'Original Food primary lost its completed frozen geometry')
    economy = parse_json(tag(food, 'economy', 7).decode('utf-8'))
    for p in row['premises']:
        business = economy.get('businesses', {}).get(p['id'])
        require(type(business) is dict and business.get('kind') == p['kind']
                and business.get('position') == dict(zip(('dimension', 'x', 'y', 'z'), ('minecraft:overworld', *p['counter'])))
                and sorted(w['id'] for w in business.get('workers', [])) == p['workers'],
                'Original Food primary differs from observed premise or employed identities')


def verify(result, world, source, reopen=False, original=None):
    data = construction(result, world, source, reopen, original)
    row = observation(data)
    require('huntersgates_food_economy.dat' in data['saved_owner_sha256'], 'Stopped native proof omits original Food primary bytes')
    saved_owners(world, row)
    if reopen:
        require(original is not None and observation(json.loads(original.read_bytes())) == row,
                'Original generated Food geometry or worker identities changed after process reopen')
    return row


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('result', type=Path)
    parser.add_argument('--world', type=Path, required=True)
    parser.add_argument('--source', required=True)
    parser.add_argument('--reopen', action='store_true')
    parser.add_argument('--original', type=Path)
    args = parser.parse_args()
    row = verify(args.result, args.world, args.source, args.reopen, args.original)
    print('Verified normally generated nineteen-premise Food district:', row['district'])


if __name__ == '__main__':
    main()
