"""Negative evidence-reader controls; synthetic files never qualify native gameplay."""
from copy import deepcopy
import json
import hashlib
from pathlib import Path
import sys
import tempfile
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools'))
import verify_city_food_generation as gate
from tests.test_city_food_restart import nbt


def observed():
    row = dict(schema=1, facility='f/0/1/food_district/0', retail='f/0/1/shop/99', district='city_food_0_1', layout=2,
               geometry='a'*64, infrastructure='b'*64, original_owner_bound=True, commissioned=True,
               native_chunks=[[0, 0]], premises=[])
    for index, kind in enumerate(sorted(gate.KINDS)):
        original_id=str(UUID(bytes=hashlib.md5(('city_food_0_1:'+kind).encode()).digest(),version=3))
        row['premises'].append(dict(id=original_id, kind=kind, counter=[index, 80, 0],
                                    workers=[str(UUID(int=index+1))]))
    return dict(food_district=row, checks=[dict(name='existing_owners_and_final_native_grades_active', infrastructure='b'*64)])


def write_owners(world, row, change=None):
    businesses = {p['id']: dict(kind=p['kind'], position=dict(dimension='minecraft:overworld', x=p['counter'][0], y=80, z=0),
                              workers=[dict(id=w) for w in p['workers']]) for p in row['premises']}
    if change:
        change(businesses)
    data = world/'data';data.mkdir()
    (data/'huntersgates_infrastructure.dat').write_bytes(nbt({'data': (10, {'food_owner_bound': (1, 1), 'fingerprint': (8, 'b'*64)})}))
    district = {key: (kind, value) for key, kind, value in [('id',8,row['district']), ('layout',3,2), ('commissioned',1,1),
                ('dimension',8,'minecraft:overworld'), ('fingerprint',8,row['geometry'])]}
    (data/'huntersgates_food_economy.dat').write_bytes(nbt({'data': (10, {'schema': (3,1), 'enabled': (1,1),
        'districts': (9,(10,[district])), 'economy': (7,json.dumps(dict(businesses=businesses)).encode())})}))


class FoodGenerationEvidenceTests(unittest.TestCase):
    def test_original_java_name_uuid_is_used_instead_of_local_pilot_labels(self):
        actual=str(UUID(bytes=hashlib.md5(b'city_food_0_0:WAREHOUSE').digest(),version=3))
        self.assertEqual('f3ac28c6-fc1d-3698-902f-2bd4a1a0aede',actual)
        data=observed();data['food_district']['premises'][0]['id']='food/city_food_0_1/agricultural_center'
        with self.assertRaisesRegex(ValueError,'original district'):gate.observation(data)
    def test_all_original_premises_and_owner_bytes_are_required(self):
        data=observed();row=gate.observation(data)
        with tempfile.TemporaryDirectory() as name:
            world=Path(name);write_owners(world,row);gate.saved_owners(world,row)
        for mutate in [lambda r:r['premises'].pop(), lambda r:r['premises'][0].update(kind=r['premises'][1]['kind']),
                       lambda r:r.update(commissioned=False), lambda r:r.update(layout=True),
                       lambda r:r['premises'][0].update(workers=r['premises'][1]['workers']),
                       lambda r:r.update(infrastructure='c'*64)]:
            bad=deepcopy(data);mutate(bad['food_district'])
            with self.assertRaises(ValueError):gate.observation(bad)

    def test_report_cannot_substitute_for_missing_saved_business_or_original_worker(self):
        row=observed()['food_district'];first=row['premises'][0]['id']
        for mutate in [lambda b:b.pop(first), lambda b:b[first].update(workers=[]),
                       lambda b:b[first]['position'].update(x=999), lambda b:b[first].update(kind='WAREHOUSE')]:
            with tempfile.TemporaryDirectory() as name:
                world=Path(name);write_owners(world,row,mutate)
                with self.assertRaisesRegex(ValueError,'Original Food primary differs'):gate.saved_owners(world,row)
