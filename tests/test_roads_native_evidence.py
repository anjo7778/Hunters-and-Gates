import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
from uuid import uuid4
import xml.etree.ElementTree as ET

SPEC = importlib.util.spec_from_file_location('roads_evidence', Path(__file__).parents[1] / 'tools/verify_roads_native.py')
VERIFIER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(VERIFIER)


class RoadsEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.world = Path(self.temporary.name)
        (self.world / 'road-evidence').mkdir()
        self.xml = ET.Element('testsuite')
        for name in VERIFIER.CASES:
            ET.SubElement(self.xml, 'testcase', name=name)
        self.write_xml()
        for name, (origin, key, minimum) in VERIFIER.REPORTS.items():
            record = dict(schema=1, status='passed', source='exact-source', ticks=400, preparation_ticks=20,
                          travelled=minimum+10, highest_y=76, final_position=[origin+146,72,960000.5])
            record[key] = str(uuid4())
            if key == 'vehicle_uuid':
                record.update(final_speed=0, final_y=72, passenger='city_bus' in name,
                              policy='native sixteen-layer physics fixture' if name.endswith('sixteenth') else 'roads_2_0_layered_half_steps_v1')
            else:
                record.update(no_ai=False, no_gravity=False,
                              blocked_observation_ticks=60 if name.endswith('blocked-resume') else 0)
            self.path(name).write_text(json.dumps(record), encoding='utf-8')

    def path(self, name):
        return self.world / 'road-evidence' / ('layered-' + name + '.json')

    def write_xml(self):
        ET.ElementTree(self.xml).write(self.world / 'gametest-results.xml', encoding='utf-8')

    def test_complete_source_matched_physical_evidence_is_accepted(self):
        self.assertEqual(5, len(VERIFIER.verify(self.world, 'exact-source')))
        with self.assertRaisesRegex(ValueError, 'stale'):
            VERIFIER.verify(self.world, 'other-source')

    def test_missing_duplicate_and_failed_cases_cannot_hide_behind_motion_reports(self):
        original = list(self.xml)
        for change in ('missing', 'duplicate', 'failure', 'skipped'):
            with self.subTest(change=change):
                self.xml[:] = original
                if change == 'missing':
                    self.xml.remove(original[0])
                elif change == 'duplicate':
                    ET.SubElement(self.xml, 'testcase', name=VERIFIER.CASES[0])
                else:
                    ET.SubElement(self.xml, change)
                self.write_xml()
                with self.assertRaises(ValueError):
                    VERIFIER.verify(self.world, 'exact-source')

    def test_unbraked_stationary_or_invalid_native_body_reports_are_rejected(self):
        path = self.path('huntersgates-city_bus-kernel')
        original = json.loads(path.read_text())
        for key, value in [('preparation_ticks', 6001), ('travelled', 0), ('travelled', float('nan')), ('highest_y', True),
                           ('final_speed', .5), ('passenger', False), ('vehicle_uuid', 'not-a-uuid'),
                           ('final_position', [0,72,0]), ('policy', 'different-road')]:
            with self.subTest(key=key):
                record = dict(original)
                record[key] = value
                path.write_text(json.dumps(record), encoding='utf-8')
                with self.assertRaises(ValueError):
                    VERIFIER.verify(self.world, 'exact-source')

    def test_bypassed_navigation_and_missing_blockage_observation_are_rejected(self):
        path = self.path('villager-blocked-resume')
        original = json.loads(path.read_text())
        for key, value in [('no_ai', True), ('no_gravity', True), ('blocked_observation_ticks', 0)]:
            with self.subTest(key=key):
                record = dict(original)
                record[key] = value
                path.write_text(json.dumps(record), encoding='utf-8')
                with self.assertRaises(ValueError):
                    VERIFIER.verify(self.world, 'exact-source')


if __name__ == '__main__':
    unittest.main()
