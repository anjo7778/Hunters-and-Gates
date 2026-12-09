"""Check generated automatic local supply in addition to original Food generation.

Requires actual stopped native owner bytes. Regional freight and natural
customer purchases have separate acceptance requirements.
"""
from pathlib import Path
from uuid import UUID
import argparse
import hashlib
import json
import math
from verify_city_food_generation import verify as generation, observation as district_observation, require
from verify_native_parking_commission import read_nbt, tag, parse_json

GOODS = {'minecraft:bread': 'BREAD', 'minecraft:apple': 'APPLE',
         'minecraft:baked_potato': 'BAKED_POTATO', 'minecraft:cooked_beef': 'COOKED_BEEF'}


def manifest(value, supplier, retail):
    require(type(value) is dict and set(value) == {'sequence', 'source', 'destination', 'commodity', 'quantity', 'payment', 'position'},
            'Missing exact original generated shipment manifest')
    require(value['source'] == supplier and value['destination'] == retail and value['commodity'] in GOODS,
            'Generated shipment changed original source, destination or food identity')
    require(type(value['sequence']) is int and value['sequence'] > 0 and type(value['quantity']) is int
            and 1 <= value['quantity'] <= 8 and type(value['payment']) is int
            and 1 <= value['payment'] <= 100000 * value['quantity'], 'Invalid finite shipment amount or sequence')
    p = value['position']
    require(type(p) is dict and set(p) == {'dimension', 'x', 'y', 'z'} and p['dimension'] == 'minecraft:overworld'
            and all(type(p[k]) is int for k in ('x', 'y', 'z'))
            and abs(p['x']) <= 2000000 and abs(p['z']) <= 2000000 and -64 <= p['y'] <= 319,
            'Generated shipment lacks its actual native destination')
    return value


def observation(data, district, stage='deliver', original=None):
    row = data.get('food_supply')
    fields = {'schema', 'stage', 'scope', 'retail', 'supplier', 'ordinary_ticks', 'reopen', 'journeys'}
    if stage != 'setup':
        fields.add('last_paid')
    require(stage in ('setup', 'deliver', 'verify') and type(row) is dict and set(row) == fields
            and type(row['schema']) is int and row['schema'] == 2 and row['stage'] == stage and row['reopen'] is (stage != 'setup')
            and type(row['ordinary_ticks']) is int and 1 <= row['ordinary_ticks'] <= 6000,
            'Missing bounded normally generated automatic supply observation')
    require(row['retail'] == district['retail'] and type(row['scope']) is str and row['scope'], 'Supply belongs to another original shop')
    if stage == 'setup':
        require(row['journeys'] == [] and type(row['supplier']) is str, 'Setup cannot claim delivery journeys')
        require(not row['supplier'] or row['supplier'] in {p['id'] for p in district['premises']
                if p['kind'] in ('WAREHOUSE', 'AGRICULTURAL_CENTER')}, 'Setup binding names another source')
        return row
    sources = [p for p in district['premises'] if p['id'] == row['supplier'] and p['kind'] in ('WAREHOUSE', 'AGRICULTURAL_CENTER')]
    require(len(sources) == 1, 'Supply was not bound to its original generated source')
    workers = set(sources[0]['workers'])
    manifest(row['last_paid'], row['supplier'], row['retail'])
    journeys = row['journeys']
    require(type(journeys) is list and len(journeys) <= 32, 'Unbounded generated journey inventory')
    if stage == 'verify':
        require(not journeys and original is not None, 'Reopen requires original fresh observations, not replacement journeys')
        first = observation(original, district_observation(original), 'deliver')
        require(first['retail'] == row['retail'] and first['supplier'] == row['supplier']
                and row['last_paid']['sequence'] >= first['last_paid']['sequence'], 'Reopen changed or rolled back the original binding or paid sequence')
        return row
    sequences = set()
    completed = 0
    for j in journeys:
        require(type(j) is dict and set(j) == {'manifest', 'driver', 'samples', 'walked', 'largest_step', 'arrived', 'paid', 'returned'},
                'Missing native generated courier observation')
        m = manifest(j['manifest'], row['supplier'], row['retail'])
        require(m['sequence'] not in sequences and m['position'] == row['last_paid']['position'], 'Duplicate or remapped generated shipment')
        sequences.add(m['sequence'])
        require(type(j['driver']) is str and str(UUID(j['driver'])) == j['driver'] and j['driver'] in workers,
                'Generated courier is not an original source worker')
        require(type(j['samples']) is int and 1 <= j['samples'] <= 6000
                and all(type(j[k]) in (int, float) and math.isfinite(j[k]) and j[k] >= 0 for k in ('walked', 'largest_step'))
                and j['largest_step'] <= 1.5 and all(type(j[k]) is bool for k in ('arrived', 'paid', 'returned')),
                'Missing bounded continuous native courier movement')
        require(not j['paid'] or j['arrived'] and j['walked'] > 3 and m['sequence'] <= row['last_paid']['sequence'],
                'Generated payment precedes actual observed native arrival')
        require(not j['returned'] or j['paid'], 'Generated return precedes payment')
        completed += int(j['returned'])
    require(completed >= 2 and row['last_paid']['sequence'] in sequences, 'Two actual generated deliveries and returns are required')
    return row


def saved_owners(world, row):
    food = tag(read_nbt(world / 'data/huntersgates_food_economy.dat', limit=8 * 1024 * 1024), 'data', 10)
    require(tag(food, 'automatic_city_supply', 1) == 1 and tag(food, 'city_supply_activated', 1) == 1,
            'Original automatic binding policy was not durably saved')
    native = tag(read_nbt(world / 'data/hunter_society.dat'), 'data', 10)
    require(tag(native, 'worldAgeInitialized', 1) == 1, 'Original native Society bootstrap did not complete')
    services = tag(native, 'huntersgates_society_services', 10)
    city = parse_json(tag(services, 'citylife', 7).decode('utf-8'))
    businesses = [b for b in city['businesses'] if b['facility'] == row['retail']]
    if row['stage'] == 'setup':
        require(len(businesses) == 1 and (businesses[0].get('finiteFoodSupplier') or '') == row['supplier'],
                'Original Society primary lost the generated ready shop or its existing binding')
        return
    economy = parse_json(tag(food, 'economy', 7).decode('utf-8'))
    paid = row['last_paid']
    require(economy.get('citySupplyAcknowledgements', {}).get(row['retail']) == paid
            and economy.get('deliveryCount', 0) >= 2 and economy.get('shipmentSequence', 0) >= paid['sequence']
            and f"shipment:{paid['sequence']}" not in economy.get('shipments', {}), 'Original Food primary lacks the exact retired paid receipt')
    expected = dict(shipmentSequence=paid['sequence'], source=paid['source'], destination=paid['destination'],
                    good=GOODS[paid['commodity']], quantity=paid['quantity'], payment=paid['payment'])
    require(len(businesses) == 1 and businesses[0].get('finiteFoodSupplier') == row['supplier']
            and businesses[0].get('lastFoodIntake') == expected, 'Original Society primary differs from its finite binding or paid receipt')


def verify(result, world, source, stage='setup', original=None, setup_world=None, delivery=None, delivery_world=None):
    reopen = stage != 'setup'
    require(stage in ('setup', 'deliver', 'verify'), 'Unknown generated supply phase')
    if reopen:
        require(original is not None and setup_world is not None, 'Reopened proof requires preserved original setup owner bytes')
        verify(original, setup_world, source, 'setup')
    district = generation(result, world, source, reopen, original)
    data = json.loads(result.read_bytes())
    first = None
    if stage == 'verify':
        require(delivery is not None and delivery_world is not None, 'Final verification requires the preceding actual delivery process and its stopped bytes')
        verify(delivery, delivery_world, source, 'deliver', original, setup_world)
        first = json.loads(delivery.read_bytes())
        require(data.get('food_supply_previous_sha256') == hashlib.sha256(delivery.read_bytes()).hexdigest(),
                'Final process is not bound to the exact original completed delivery report')
    row = observation(data, district, stage, first)
    hashes = data.get('food_supply_native_owner_sha256')
    require(type(hashes) is dict and set(hashes) == {'hunter_society.dat'}
            and hashes['hunter_society.dat'] == hashlib.sha256((world/'data/hunter_society.dat').read_bytes()).hexdigest(),
            'Stopped proof omits or mismatches the original Society primary bytes')
    saved_owners(world, row)
    return row


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('result', type=Path)
    p.add_argument('--world', type=Path, required=True)
    p.add_argument('--source', required=True)
    p.add_argument('--stage', choices=['setup', 'deliver', 'verify'], required=True)
    p.add_argument('--original', type=Path)
    p.add_argument('--setup-world', type=Path)
    p.add_argument('--delivery', type=Path)
    p.add_argument('--delivery-world', type=Path)
    args = p.parse_args()
    row = verify(args.result, args.world, args.source, args.stage, args.original, args.setup_world, args.delivery, args.delivery_world)
    print('Verified generated automatic local Food supply phase:', row['stage'], row['retail'])


if __name__ == '__main__':
    main()
