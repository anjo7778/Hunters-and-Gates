import copy
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

SPEC = importlib.util.spec_from_file_location('city_terrain_evidence', Path(__file__).parents[1] / 'tools/verify_city_terrain_native.py')
VERIFIER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(VERIFIER)


class CityTerrainEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.path = Path(self.temporary.name) / 'result.json'
        self.result = {'schema': 1, 'status': 'passed', 'source': 'exact-source', 'checks': [
            {'name': 'actual_native_delegate_spawn_and_country_origin', 'spawn': [471170, 67, -150613], 'provider_version': '7.3.1+hg.terrain.1/adapter-1', 'configuration_hash': 'a' * 64},
            {'name': 'actual_geographic_column_variation', 'heights': [66, 67, 68] * 3},
            {'name': 'physical_city_road_on_native_geographic_terrain', 'chunk': [29452, -9393], 'paved_columns': 220, 'clear_columns': 152, 'materials': {'minecraft:cyan_terracotta': 296}},
            {'name': 'physical_native_rural_ground', 'chunk': [29448, -9410], 'supported_columns': 16, 'native_heights': [68, 69, 70, 71] * 4},
        ]}

    def write(self, result):
        self.path.write_text(json.dumps(result), encoding='utf-8')

    def test_complete_component_record_is_accepted_only_for_its_source(self):
        self.write(self.result)
        self.assertEqual('passed', VERIFIER.verify(self.path, 'exact-source')['status'])
        with self.assertRaisesRegex(ValueError, 'stale'):
            VERIFIER.verify(self.path, 'different-source')

    def test_successful_process_cannot_hide_failed_or_missing_native_checks(self):
        for state in ['failed', 'running']:
            with self.subTest(state=state):
                result = copy.deepcopy(self.result)
                result['status'] = state
                self.write(result)
                with self.assertRaises(ValueError):
                    VERIFIER.verify(self.path, 'exact-source')
        result = copy.deepcopy(self.result)
        result['checks'][3] = result['checks'][2]
        self.write(result)
        with self.assertRaisesRegex(ValueError, 'duplicated'):
            VERIFIER.verify(self.path, 'exact-source')

    def test_placeholder_terrain_and_ocean_origin_are_rejected(self):
        for change in ['flat', 'origin']:
            with self.subTest(change=change):
                result = copy.deepcopy(self.result)
                if change == 'flat':
                    result['checks'][1]['heights'] = [65] * 9
                else:
                    result['checks'][0]['spawn'] = [0, 65, 0]
                self.write(result)
                with self.assertRaises(ValueError):
                    VERIFIER.verify(self.path, 'exact-source')

    def test_impossible_or_metadata_only_physical_measurements_are_rejected(self):
        for index, key, value in [(2, 'clear_columns', 221), (2, 'paved_columns', 0), (3, 'supported_columns', 0), (3, 'supported_columns', True)]:
            with self.subTest(key=key, value=value):
                result = copy.deepcopy(self.result)
                result['checks'][index][key] = value
                self.write(result)
                with self.assertRaises(ValueError):
                    VERIFIER.verify(self.path, 'exact-source')


if __name__ == '__main__':
    unittest.main()
