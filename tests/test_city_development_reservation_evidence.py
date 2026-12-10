from copy import deepcopy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from tools.verify_city_development_reservation import reservation, verify


def record(society=True, template=None):
    return {
        'source': 'f' * 40, 'status': 'passed', 'native_stop_completed': True, 'mode': 'fresh',
        'checks': [{'name': 'existing_owners_and_final_native_grades_active', 'infrastructure': 'a' * 64}],
        'development_reservation': {
            'schema': 1, 'facility': 'f/0/0/shop/0',
            'template': template or ('modern_furnished_v5_housing_infill' if society else 'modern_furnished_v4_structural_repair'),
            'society_present': society, 'deferred': society, 'land_ready': True,
            'service_ready': not society, 'property_registered': False, 'business_registered': False,
            'initial_cells': 1026, 'superstructure_cells': 0 if society else 450,
            'native_chunks': [[4, 5]], 'block_sha256': 'b' * 64, 'plan_sha256': 'a' * 64,
        },
    }


class DevelopmentReservationEvidenceTests(unittest.TestCase):
    def test_present_and_absent_profiles_keep_distinct_geometry_and_readiness(self):
        for template in ('modern_furnished_v4_development', 'modern_furnished_v5_housing_infill'):
            with self.subTest(template=template):
                observed = reservation(record(template=template), True)
                self.assertEqual(observed['template'], template)
                self.assertEqual(observed['superstructure_cells'], 0)
        self.assertGreater(reservation(record(False), False)['superstructure_cells'], 0)
        with self.assertRaises(ValueError):
            reservation(record(False), True)

    def test_unfunded_service_property_or_superstructure_is_rejected(self):
        for template in ('modern_furnished_v4_development', 'modern_furnished_v5_housing_infill'):
            for field, value in [('service_ready', True), ('property_registered', True),
                                 ('business_registered', True), ('superstructure_cells', 1)]:
                data = record(template=template); data['development_reservation'][field] = value
                with self.subTest(template=template, field=field), self.assertRaises(ValueError):
                    reservation(data, True)

    def test_unknown_and_wrong_owner_template_policies_are_rejected(self):
        for society, templates in (
                (True, ('modern_furnished_v4_structural_repair', 'modern_furnished_v6_households',
                        'modern_furnished_v5_housing_infill_extra', '')),
                (False, ('modern_furnished_v4_development', 'modern_furnished_v5_housing_infill'))):
            for template in templates:
                data = record(society); data['development_reservation']['template'] = template
                with self.subTest(society=society, template=template), self.assertRaises(ValueError):
                    reservation(data, society)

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
            later['development_reservation']['template'] = 'modern_furnished_v4_development'
            result.write_text(json.dumps(later))
            with self.assertRaises(ValueError):
                verify(result, 'f' * 40, reopen=True, original=original)
            later['development_reservation']['template'] = before['development_reservation']['template']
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
