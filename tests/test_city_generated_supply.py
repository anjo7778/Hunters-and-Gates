"""Synthetic tamper controls for the reader; never native gameplay evidence."""
from copy import deepcopy
import json
from pathlib import Path
import sys
import tempfile
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools'))
import verify_city_generated_supply as gate
from tests.test_city_food_generation import observed
from tests.test_city_food_restart import nbt


def example():
    data = observed()
    district = data['food_district']
    source = next(p for p in district['premises'] if p['kind'] == 'WAREHOUSE')
    def shipment(sequence):
        return dict(sequence=sequence, source=source['id'], destination=district['retail'], commodity='minecraft:bread',
                    quantity=8, payment=16, position=dict(dimension='minecraft:overworld', x=40, y=80, z=0))
    journeys = [dict(manifest=shipment(i), driver=source['workers'][0], samples=200, walked=30.0,
                     largest_step=.2, arrived=True, paid=True, returned=True) for i in (1, 2)]
    data['food_supply'] = dict(schema=2, stage='deliver', scope='Synthetic test only', retail=district['retail'], supplier=source['id'],
                               ordinary_ticks=1000, reopen=True, last_paid=shipment(2), journeys=journeys)
    return data


def owners(world, row, mutation=None):
    paid = row['last_paid']
    food = dict(citySupplyAcknowledgements={row['retail']: paid}, deliveryCount=2, shipmentSequence=2, shipments={})
    city = dict(businesses=[dict(facility=row['retail'], finiteFoodSupplier=row['supplier'],
        lastFoodIntake=dict(shipmentSequence=2, source=row['supplier'], destination=row['retail'], good='BREAD', quantity=8, payment=16))])
    if mutation:
        mutation(food, city)
    directory = world/'data'
    directory.mkdir()
    (directory/'huntersgates_food_economy.dat').write_bytes(nbt({'data': (10, {
        'automatic_city_supply': (1, 1), 'city_supply_activated': (1, 1), 'economy': (7, json.dumps(food).encode())})}))
    (directory/'hunter_society.dat').write_bytes(nbt({'data': (10, {'worldAgeInitialized': (1, 1),
        'huntersgates_society_services': (10, {'citylife': (7, json.dumps(city).encode())})})}))


class GeneratedSupplyEvidenceTests(unittest.TestCase):
    def test_two_original_courier_journeys_and_matching_primaries(self):
        data = example()
        row = gate.observation(data, data['food_district'])
        with tempfile.TemporaryDirectory() as name:
            world = Path(name)
            owners(world, row)
            gate.saved_owners(world, row)

    def test_single_delivery_duplicate_sequence_and_foreign_worker_rejected(self):
        changes = [lambda r: r['journeys'].pop(),
                   lambda r: r['journeys'][1]['manifest'].update(sequence=1),
                   lambda r: r['journeys'][0].update(driver=str(UUID(int=99999))),
                   lambda r: r['journeys'][0]['manifest'].update(destination='f/0/9/shop/99'),
                   lambda r: r['journeys'][0]['manifest'].update(quantity=True)]
        for change in changes:
            with self.subTest(change=change):
                data = example()
                change(data['food_supply'])
                with self.assertRaises(ValueError):
                    gate.observation(data, data['food_district'])

    def test_payment_and_return_need_actual_continuous_outward_observations(self):
        for change in [dict(arrived=False), dict(walked=0), dict(largest_step=1.6),
                       dict(largest_step=float('nan')), dict(paid=False), dict(returned=False)]:
            data = example()
            data['food_supply']['journeys'][0].update(change)
            with self.assertRaises(ValueError):
                gate.observation(data, data['food_district'])

    def test_reports_cannot_replace_missing_paid_or_retired_source(self):
        for change in [lambda f, c: f['citySupplyAcknowledgements'].clear(),
                       lambda f, c: f['shipments'].update({'shipment:2': {}}),
                       lambda f, c: f.update(deliveryCount=1),
                       lambda f, c: f['citySupplyAcknowledgements'][next(iter(f['citySupplyAcknowledgements']))].update(payment=17)]:
            row = example()['food_supply']
            # Keep the independent expected report outside mutations of saved bytes.
            with tempfile.TemporaryDirectory() as name:
                world = Path(name)
                owners(world, deepcopy(row), change)
                with self.assertRaisesRegex(ValueError, 'Original Food primary'):
                    gate.saved_owners(world, row)

    def test_independent_city_binding_and_receipt_cannot_be_reseeded(self):
        for change in [lambda f, c: c['businesses'].clear(),
                       lambda f, c: c['businesses'][0].update(finiteFoodSupplier=str(UUID(int=1))),
                       lambda f, c: c['businesses'][0]['lastFoodIntake'].update(shipmentSequence=1),
                       lambda f, c: c['businesses'][0]['lastFoodIntake'].update(quantity=7)]:
            row = example()['food_supply']
            with tempfile.TemporaryDirectory() as name:
                world = Path(name)
                owners(world, deepcopy(row), change)
                with self.assertRaisesRegex(ValueError, 'Original Society primary'):
                    gate.saved_owners(world, row)

    def test_reopen_preserves_original_binding_and_monotonic_paid_sequence(self):
        first = example()
        reopened = deepcopy(first)
        reopened['food_supply'].update(stage='verify', journeys=[])
        gate.observation(reopened, reopened['food_district'], 'verify', first)
        reopened['food_supply']['last_paid']['sequence'] = 1
        with self.assertRaisesRegex(ValueError, 'rolled back'):
            gate.observation(reopened, reopened['food_district'], 'verify', first)

    def test_setup_cannot_be_promoted_to_deliveries_or_final_receipt_reopen(self):
        data=example();row=data['food_supply'];row.update(stage='setup',reopen=False,supplier='',journeys=[]);row.pop('last_paid')
        gate.observation(data,data['food_district'],'setup')
        with self.assertRaises(ValueError):gate.observation(data,data['food_district'],'deliver')
        completed=example();completed['food_supply'].update(stage='verify',journeys=[])
        with self.assertRaises(ValueError):gate.observation(completed,completed['food_district'],'verify',data)


if __name__ == '__main__':
    unittest.main()
