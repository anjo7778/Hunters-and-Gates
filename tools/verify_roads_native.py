"""Verify bounded native Roads handling evidence; this does not certify whole-city transport."""
import argparse
from collections import Counter
import json
import math
from pathlib import Path
from uuid import UUID
import xml.etree.ElementTree as ET

CASES = tuple(name.lower() for name in (
    'layeredRoadsAllSixteenNativeShapesAndSaveStatesPreserveTheirHeight',
    'layeredRoadsNativeTaxiClimbsDescendsAndBrakesOnProductionGrades',
    'layeredRoadsNativeBusCarriesTheSameNpcAcrossProductionGrades',
    'layeredRoadsNativeTaxiHandlesAllSixteenLayerHeightsWithoutRelocation',
    'layeredRoadsNativeVillagerWalksUpAndDownAllSixteenLayers',
    'layeredRoadsNativeVillagerCannotCrossARealBlockedRoadThenResumes',
    'layeredRoadsActualPavementDamageAndInventoryObstaclesStillBlockTraffic',
))
REPORTS = {
    'huntersgates-city_taxi-kernel': (941056, 'vehicle_uuid', 140),
    'huntersgates-city_bus-kernel': (942080, 'vehicle_uuid', 140),
    'huntersgates-city_taxi-sixteenth': (943104, 'vehicle_uuid', 140),
    'villager-sixteenth': (944128, 'npc_uuid', 135),
    'villager-blocked-resume': (945152, 'npc_uuid', 95),
}


def number(value, low, high):
    return type(value) in (int, float) and math.isfinite(value) and low <= value <= high


def verify(world, source):
    world = Path(world)
    xml = world / 'gametest-results.xml'
    if xml.stat().st_size > 20_000_000:
        raise ValueError('Oversized native XML')
    root = ET.parse(xml).getroot()
    cases = list(root.iter('testcase'))
    if not cases or any(list(root.iter(tag)) for tag in ('failure', 'error', 'skipped')):
        raise ValueError('Native suite is missing, failed or skipped')
    counts = Counter(case.get('name', '').lower() for case in cases)
    if any(counts[name] != 1 for name in CASES):
        raise ValueError('Missing or duplicated native Roads cases')
    identities, records = set(), {}
    for name, (origin, identity_key, minimum_travel) in REPORTS.items():
        path = world / 'road-evidence' / ('layered-' + name + '.json')
        if path.stat().st_size > 65_536:
            raise ValueError('Oversized native motion report')
        record = json.loads(path.read_text(encoding='utf-8'))
        if record.get('schema') != 1 or record.get('status') != 'passed' or record.get('source') != source:
            raise ValueError('Failed, missing or stale native motion report')
        if (not number(record.get('travelled'), minimum_travel, 220)
                or not number(record.get('highest_y'), 75.5, 78)
                or type(record.get('ticks')) is not int or not 60 <= record['ticks'] < 1950
                or type(record.get('preparation_ticks')) is not int or not 1 <= record['preparation_ticks'] <= 6000):
            raise ValueError('Missing bounded native uphill/downhill motion')
        position = record.get('final_position', [])
        if (len(position) != 3 or not number(position[0], origin + 140, origin + 170)
                or not number(position[1], 71.9, 73)
                or not number(position[2], 959997, 960005)):
            raise ValueError('Native body did not finish on its own course')
        try:
            identity = UUID(record[identity_key])
        except (KeyError, ValueError, AttributeError, TypeError) as error:
            raise ValueError('Missing actual native body identity') from error
        if identity.int == 0 or identity in identities:
            raise ValueError('Missing or reused native body identity')
        identities.add(identity)
        if identity_key == 'vehicle_uuid':
            if (not number(record.get('final_speed'), -.02, .02)
                    or record.get('final_y') != position[1]
                    or record.get('passenger') is not ('city_bus' in name)):
                raise ValueError('Missing native braking or retained passenger proof')
            policy = ('native sixteen-layer physics fixture' if name.endswith('sixteenth')
                      else 'roads_2_0_layered_half_steps_v1')
            if record.get('policy') != policy:
                raise ValueError('Wrong road material/geometry policy')
        else:
            blocked = 60 if name.endswith('blocked-resume') else 0
            if (record.get('no_ai') is not False or record.get('no_gravity') is not False
                    or type(record.get('blocked_observation_ticks')) is not int
                    or record['blocked_observation_ticks'] != blocked):
                raise ValueError('Missing normal native navigation or physical obstruction proof')
        records[name] = record
    return records


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('world', type=Path)
    parser.add_argument('--source', required=True)
    args = parser.parse_args()
    verify(args.world, args.source)
    print('Verified seven native Roads cases and five physical motion reports; whole-city transport remains separate')


if __name__ == '__main__':
    main()
