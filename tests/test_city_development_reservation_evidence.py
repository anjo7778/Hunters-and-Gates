from copy import deepcopy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from tools.verify_city_development_reservation import reservation, verify


def record(society=True):
    return {
        'source': 'f' * 40, 'status': 'passed', 'native_stop_completed': True, 'mode': 'fresh',
        'checks': [{'name': 'existing_owners_and_final_native_grades_active', 'infrastructure': 'a' * 64}],
        'development_reservation': {
            'schema': 1, 'facility': 'f/0/0/shop/0',
            'template': 'modern_furnished_v4_development' if society else 'modern_furnished_v4_structural_repair',
            'society_present': society, 'deferred': society, 'land_ready': True,
            'service_ready': not society, 'property_registered': False, 'business_registered': False,
            'initial_cells': 1026, 'superstructure_cells': 0 if society else 450,
            'native_chunks': [[4, 5]], 'block_sha256': 'b' * 64, 'plan_sha256': 'a' * 64,
        },
    }


# Actual reservation row from source413 CI run47878099613/artifact16099711078.
# Its native construction reader passed; this parser input is not a new run.
NATIVE_HOUSING_RESERVATION = {'block_sha256': '9554f365e15144416ba4ec3dd244faf1b4a6d3833d2160d46c419b6b2f01709c',
 'business_registered': False,
 'deferred': True,
 'facility': 'f/0/2/shop/0',
 'initial_cells': 1282,
 'land_ready': True,
 'native_chunks': [[29256, -9591]],
 'plan_sha256': '72d83f005a8dc541f7e74a2a3226f75d7926c2a7937e4db2a40cbd7b81994ec3',
 'property_registered': False,
 'schema': 1,
 'service_ready': False,
 'society_present': True,
 'superstructure_cells': 0,
 'template': 'modern_furnished_v5_housing_infill'}


class DevelopmentReservationEvidenceTests(unittest.TestCase):
    def test_actual_native_municipal_cohort_still_has_no_unfunded_shop(self):
        # Original stopped generated setup at 897b8e2c, unchanged native row.
        observed = {
            'schema': 1, 'facility': 'f/0/0/shop/0', 'template': 'modern_furnished_v10_municipal_district',
            'society_present': True, 'deferred': True, 'land_ready': True,
            'service_ready': False, 'property_registered': False, 'business_registered': False,
            'initial_cells': 1282, 'superstructure_cells': 0, 'native_chunks': [[29218, -9671]],
            'block_sha256': 'd9c35c61088aa44f7ac17798efca02765eb0a6e35e714b17a9bdd3d52e0e59ca',
            'plan_sha256': '8e3c27abcb303d01e909634790487615be5e5e64b8e04ba3067e01265f42817d',
        }
        data = record(); data['development_reservation'] = deepcopy(observed)
        data['checks'][0]['infrastructure'] = observed['plan_sha256']
        self.assertEqual(reservation(data, True), observed)

    def test_actual_native_housing_cohort_shop_keeps_its_reservation_only(self):
        data = record()
        data['development_reservation'] = deepcopy(NATIVE_HOUSING_RESERVATION)
        data['checks'][0]['infrastructure'] = NATIVE_HOUSING_RESERVATION['plan_sha256']
        self.assertEqual(reservation(data, True), NATIVE_HOUSING_RESERVATION)
        self.assertEqual(data['development_reservation']['superstructure_cells'], 0)
        self.assertFalse(data['development_reservation']['property_registered'])
        self.assertFalse(data['development_reservation']['business_registered'])

    def test_policy_admission_remains_explicit_and_absence_cannot_enroll_housing(self):
        for society in (True, False):
            policies = ['modern_furnished_v4', 'modern_furnished_v5_workshop_assets',
                        'modern_furnished_v5_housing_infill_unknown', 'modern_furnished_v6_housing_infill',
                        'modern_furnished_v10_municipal_supplier', 'modern_furnished_v10_municipal_district_unknown']
            policies += ['modern_furnished_v4_structural_repair'] if society else [
                'modern_furnished_v4_development', 'modern_furnished_v5_housing_infill', 'modern_furnished_v10_municipal_district']
            for policy in policies:
                data = record(society); data['development_reservation']['template'] = policy
                with self.subTest(society=society, policy=policy), self.assertRaises(ValueError):
                    reservation(data, society)

    def test_recognizing_housing_does_not_migrate_a_saved_shop_policy_on_reopen(self):
        policies = ('modern_furnished_v4_development', 'modern_furnished_v5_housing_infill', 'modern_furnished_v10_municipal_district')
        with tempfile.TemporaryDirectory() as tmp:
            original = Path(tmp) / 'fresh.json'; result = Path(tmp) / 'reopen.json'
            for policy in policies:
                before = record(); before['development_reservation']['template'] = policy
                original.write_text(json.dumps(before))
                later = deepcopy(before); later['mode'] = 'reopen'
                later['previous_result_sha256'] = hashlib.sha256(original.read_bytes()).hexdigest()
                result.write_text(json.dumps(later))
                with self.subTest(policy=policy):
                    self.assertEqual(verify(result, 'f' * 40, reopen=True, original=original),
                                     before['development_reservation'])
                later['development_reservation']['template'] = next(p for p in policies if p != policy)
                result.write_text(json.dumps(later))
                with self.subTest(changed_from=policy), self.assertRaises(ValueError):
                    verify(result, 'f' * 40, reopen=True, original=original)

    def test_present_and_absent_profiles_keep_distinct_geometry_and_readiness(self):
        self.assertEqual(reservation(record(), True)['superstructure_cells'], 0)
        self.assertGreater(reservation(record(False), False)['superstructure_cells'], 0)
        with self.assertRaises(ValueError):
            reservation(record(False), True)

    def test_unfunded_service_property_or_superstructure_is_rejected(self):
        for policy in ('modern_furnished_v4_development', 'modern_furnished_v5_housing_infill', 'modern_furnished_v10_municipal_district'):
            for field, value in [('service_ready', True), ('property_registered', True),
                                 ('business_registered', True), ('superstructure_cells', 1), ('land_ready', False)]:
                data = record(); data['development_reservation']['template'] = policy
                data['development_reservation'][field] = value
                with self.subTest(policy=policy, field=field), self.assertRaises(ValueError):
                    reservation(data, True)

    def test_absent_owner_cannot_leave_an_unbuildable_placeholder(self):
        for field, value in [('superstructure_cells', 0), ('service_ready', False), ('deferred', True)]:
            data = record(False); data['development_reservation'][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                reservation(data, False)

    def test_wrong_owner_and_duplicate_chunks_cannot_substitute(self):
        for field, value in [('plan_sha256', 'c' * 64), ('native_chunks', [[4, 5], [4, 5]]),
                             ('land_ready', 1), ('initial_cells', True), ('block_sha256', '')]:
            data = record(); data['development_reservation'][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                reservation(data, True)

    def test_real_reopen_requires_the_exact_original_record_and_result_bytes(self):
        with tempfile.TemporaryDirectory() as tmp:
            original = Path(tmp) / 'fresh.json'; result = Path(tmp) / 'reopen.json'
            before = record(); original.write_text(json.dumps(before))
            later = deepcopy(before); later['mode'] = 'reopen'
            later['previous_result_sha256'] = hashlib.sha256(original.read_bytes()).hexdigest()
            result.write_text(json.dumps(later))
            self.assertEqual(verify(result, 'f' * 40, reopen=True, original=original), before['development_reservation'])
            later['development_reservation']['block_sha256'] = 'd' * 64
            result.write_text(json.dumps(later))
            with self.assertRaises(ValueError):
                verify(result, 'f' * 40, reopen=True, original=original)
            later['development_reservation']['block_sha256'] = 'b' * 64
            later['previous_result_sha256'] = '0' * 64; result.write_text(json.dumps(later))
            with self.assertRaises(ValueError):
                verify(result, 'f' * 40, reopen=True, original=original)

    def test_unstopped_stale_or_failed_native_process_never_passes(self):
        with tempfile.TemporaryDirectory() as tmp:
            result = Path(tmp) / 'result.json'
            for field, value in [('source', 'e' * 40), ('status', 'awaiting_native_stop'),
                                 ('native_stop_completed', False), ('mode', 'reopen')]:
                data = record(); data[field] = value; result.write_text(json.dumps(data))
                with self.subTest(field=field), self.assertRaises(ValueError):
                    verify(result, 'f' * 40)


if __name__ == '__main__':
    unittest.main()
