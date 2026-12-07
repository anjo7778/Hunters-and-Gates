"""Reader contracts; captured old XML and fabricated inputs are not new native proof."""
from copy import deepcopy
import hashlib
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET


SPEC = importlib.util.spec_from_file_location(
    'development_compatibility_reader',
    Path(__file__).parents[1] / 'tools/verify_city_development_compatibility.py')
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


# Unchanged native output from CI run 47878099613, artifact 16098416100,
# addon/build/gametest-development-compatibility/gametest-results.xml.
# This predecessor report tests parsing only; it does not qualify newer source.
NATIVE_COMPONENT_XML = (
    b'<?xml version="1.0" encoding="UTF-8" standalone="no"?>'
    b'<testsuite><testsuite time="10.952" timestamp="2026-12-07T19:56:58.997569945Z">'
    b'<testcase classname="huntersgates:empty" name="dependencychangespreservesaveddevelopmentandstructuralpolicies" time="0.207"/>'
    b'<testcase classname="huntersgates:empty" name="freshabsentdevelopmentownerkeepsfulloriginalshopandexactreservations" time="0.07"/>'
    b'</testsuite></testsuite>')
NATIVE_COMPONENT_XML_SHA256 = 'da317e4758afbb003d86d079682541291cfcd9e4f0e2ce6750b53dddbdd4f00d'


class DevelopmentCompatibilityEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.world = self.root / 'world'
        (self.world / 'data').mkdir(parents=True)
        self.result = self.root / 'result.json'
        self.original = self.root / 'original.json'
        self.components = self.root / 'gametest-results.xml'
        self.components.write_text('<testsuite>' + ''.join(
            f'<testcase name="{name}" classname="huntersgates:empty" time="0.25"/>'
            for name in sorted(MODULE.COMPONENT_CASES)) + '</testsuite>')
        (self.world / 'level.dat').write_bytes(b'parser fixture only; not native NBT')
        self.data = dict(
            schema=1, status='passed', mode='fresh', source='a' * 40,
            scope=MODULE.SCOPE, native_stop_completed=True,
            native_version=MODULE.NATIVE_VERSION, native_jar_sha256='b' * 64,
            component_xml_sha256=MODULE.sha256(self.components.read_bytes()),
            elapsed_ms=1234, geometry='1' * 64, survey='2' * 64,
            configuration='3' * 64, physical_sha256='4' * 64,
            capabilities=deepcopy(MODULE.CAPABILITIES),
            world_root='/native/parser-fixture/world', world_seed=9,
            initialized_at_load=False, jvm_pid=100, jvm_started_ms=1000,
            level_dat_sha256=MODULE.sha256((self.world / 'level.dat').read_bytes()))
        for name in MODULE.OWNERS:
            (self.world / 'data' / f'{name}.dat').write_bytes(name.encode())
            self.data[name + '_sha256'] = hashlib.sha256(name.encode()).hexdigest()
        self.data['checks'] = [
            dict(name='hg_saved_sites_bound_before_native_planning', logical_sites=32,
                 admitted_sites=4, loaded_chunks=0, native_platmaps=0,
                 geometry='1' * 64, survey='2' * 64),
            dict(name=MODULE.FRESH_CHECK, coordinates=100, native_height_calls=200),
            dict(name='actual_saved_native_checkpoint_and_provider', schema=4,
                 provider=MODULE.POLICY, configuration='3' * 64),
        ]
        self.data['checks'] += [dict(
            name=f'actual_native_chunk_{i}', chunk=[i % 3 - 20, i // 3 + 5],
            ground_y=77, logical_native_y=64, metadata_y=77, native_type='parser fixture',
            native_road=True, ground_support_blocks=256, first_floor_support_blocks=0,
            metadata_api_ready=True) for i in range(9)]
        self.data['checks'] += [
            dict(name='actual_native_road_surfaces_match_saved_grade', road_chunks=9),
            dict(name='actual_generated_city_blocks_persist', sha256='4' * 64),
            dict(name='unbound_and_conflicting_native_policy_denied', random_height_calls=0),
            dict(name='frozen_native_policy_and_negative_coordinates', random_height_calls=0),
        ]

    def verify(self, reopen=False):
        self.result.write_text(json.dumps(self.data))
        return MODULE.verify(self.result, self.world, 'a' * 40, 'b' * 64,
                             self.components, reopen, self.original if reopen else None)

    def prepare_reopen(self):
        self.verify()
        self.original.write_bytes(self.result.read_bytes())
        self.data['mode'] = 'reopen'
        self.data['initialized_at_load'] = True
        self.data['jvm_pid'] += 1
        self.data['jvm_started_ms'] += 1
        self.data['previous_result_sha256'] = MODULE.sha256(self.original.read_bytes())
        self.data['checks'][1] = {'name': MODULE.REOPEN_CHECK}

    def test_actual_native_reporter_wrapper_keeps_exact_xml_and_required_cases(self):
        self.assertEqual(NATIVE_COMPONENT_XML_SHA256, MODULE.sha256(NATIVE_COMPONENT_XML))
        self.components.write_bytes(NATIVE_COMPONENT_XML)
        result = MODULE.verify_components(self.components)
        self.assertEqual(MODULE.COMPONENT_SCOPE, result['scope'])
        self.assertEqual(sorted(MODULE.COMPONENT_CASES), result['cases'])
        self.assertEqual(NATIVE_COMPONENT_XML_SHA256, result['xml_sha256'])

    def test_native_wrapper_cannot_hide_missing_duplicate_extra_or_failed_work(self):
        mutations = {
            'second suite': lambda root: root.append(deepcopy(root[0])),
            'mixed outer testcase': lambda root: root.append(deepcopy(root[0][0])),
            'extra nesting': lambda root: root[0].append(ET.Element('testsuite')),
            'duplicate name': lambda root: root[0][0].set('name', root[0][1].get('name')),
            'missing case': lambda root: root[0].remove(root[0][1]),
            'extra case': lambda root: root[0].append(deepcopy(root[0][0])),
        }
        for description, mutate in mutations.items():
            with self.subTest(description=description):
                root = ET.fromstring(NATIVE_COMPONENT_XML)
                mutate(root)
                self.components.write_bytes(ET.tostring(root))
                with self.assertRaises(ValueError):
                    MODULE.verify_components(self.components)
        for tag in ('failure', 'error', 'skipped'):
            for level in ('outer', 'inner', 'case'):
                with self.subTest(tag=tag, level=level):
                    root = ET.fromstring(NATIVE_COMPONENT_XML)
                    target = {'outer': root, 'inner': root[0], 'case': root[0][0]}[level]
                    ET.SubElement(target, tag)
                    self.components.write_bytes(ET.tostring(root))
                    with self.assertRaises(ValueError):
                        MODULE.verify_components(self.components)

    def test_native_wrapper_checks_counters_on_both_suites(self):
        valid = {'tests': '2', 'failures': '0', 'errors': '0', 'skipped': '0'}
        root = ET.fromstring(NATIVE_COMPONENT_XML)
        root.attrib.update(valid)
        root[0].attrib.update(valid)
        self.components.write_bytes(ET.tostring(root))
        MODULE.verify_components(self.components)
        for outer in (True, False):
            for counter in valid:
                with self.subTest(outer=outer, counter=counter):
                    root = ET.fromstring(NATIVE_COMPONENT_XML)
                    suite = root if outer else root[0]
                    suite.set(counter, '3' if counter == 'tests' else '1')
                    self.components.write_bytes(ET.tostring(root))
                    with self.assertRaises(ValueError):
                        MODULE.verify_components(self.components)

    def test_actual_wrapped_xml_still_requires_exact_native_observer_hash(self):
        self.components.write_bytes(NATIVE_COMPONENT_XML)
        MODULE.verify_components(self.components)
        with self.assertRaises(ValueError):
            self.verify()
        self.data['component_xml_sha256'] = NATIVE_COMPONENT_XML_SHA256
        self.assertEqual(NATIVE_COMPONENT_XML_SHA256,
                         self.verify()['detached_components']['xml_sha256'])

    def test_complete_parser_contract_keeps_native_and_detached_scopes_separate(self):
        receipt = self.verify()
        self.assertEqual(MODULE.SCOPE, receipt['scope'])
        self.assertEqual(9, receipt['native_full_chunks'])
        self.assertEqual(16, receipt['native_checks'])
        self.assertEqual(MODULE.COMPONENT_SCOPE, receipt['detached_components']['scope'])
        self.assertEqual(sorted(MODULE.COMPONENT_CASES), receipt['detached_components']['cases'])
        self.prepare_reopen()
        self.assertEqual('reopen', self.verify(True)['mode'])

    def test_compile_only_or_gradle_success_without_native_result_is_denied(self):
        with self.assertRaises(ValueError):
            MODULE.verify(self.result, self.world, 'a' * 40, 'b' * 64, self.components)
        self.components.unlink()
        with self.assertRaises(ValueError):
            self.verify()

    def test_missing_extra_duplicate_or_wrong_component_test_is_denied(self):
        original = self.components.read_text()
        first = sorted(MODULE.COMPONENT_CASES)[0]
        cases = [
            '<testsuite/>',
            original.replace(first, 'anunrelatedtest'),
            original.replace(first, sorted(MODULE.COMPONENT_CASES)[1]),
            original.replace('</testsuite>', '<testcase name="extra" classname="huntersgates:empty" time="1"/></testsuite>'),
            original.replace('huntersgates:empty', 'a:copied_fixture'),
        ]
        for content in cases:
            with self.subTest(content=content):
                self.components.write_text(content)
                with self.assertRaises(ValueError):
                    MODULE.verify_components(self.components)

    def test_failed_skipped_or_unexecuted_component_xml_is_denied(self):
        original = self.components.read_text()
        for child in ('failure', 'error', 'skipped'):
            with self.subTest(child=child):
                self.components.write_text(original.replace('/>', f'><{child}/></testcase>', 1))
                with self.assertRaises(ValueError):
                    MODULE.verify_components(self.components)
        for bad in (original.replace('time="0.25"', 'time="NaN"'),
                    original.replace('<testsuite>', '<testsuite tests="2" skipped="1">'),
                    '<!DOCTYPE testsuite []>' + original):
            self.components.write_text(bad)
            with self.assertRaises(ValueError):
                MODULE.verify_components(self.components)

    def test_component_xml_bytes_are_bound_to_the_actual_native_observer(self):
        self.components.write_text(self.components.read_text().replace('0.25', '0.50'))
        MODULE.verify_components(self.components)
        with self.assertRaises(ValueError):
            self.verify()

    def test_physical_mode_wrong_binary_and_unfinished_stop_are_denied(self):
        baseline = deepcopy(self.data)
        for key, value in [('scope', 'full_physical_construction'), ('native_stop_completed', False),
                           ('native_version', '7.3.1+hg.civilization.1'), ('native_jar_sha256', 'c' * 64),
                           ('source', 'c' * 40), ('status', 'awaiting_native_stop'),
                           ('world_seed', 10), ('initialized_at_load', True)]:
            with self.subTest(key=key):
                self.data = deepcopy(baseline)
                self.data[key] = value
                with self.assertRaises(ValueError):
                    self.verify()
        for key, value in MODULE.CAPABILITIES.items():
            with self.subTest(capability=key):
                self.data = deepcopy(baseline)
                self.data['capabilities'][key] = not value if isinstance(value, bool) else 'old-policy'
                with self.assertRaises(ValueError):
                    self.verify()
        self.data = deepcopy(baseline)
        self.data['capabilities']['society_loaded'] = 0
        with self.assertRaises(ValueError):
            self.verify()

    def test_changed_missing_owner_or_full_physical_backup_is_denied(self):
        for path in [self.world / 'level.dat'] + [self.world / 'data' / f'{owner}.dat' for owner in MODULE.OWNERS]:
            before = path.read_bytes()
            path.write_bytes(before + b'changed')
            with self.assertRaises(ValueError):
                self.verify()
            path.unlink()
            with self.assertRaises(ValueError):
                self.verify()
            path.write_bytes(before)
        for owner in MODULE.PHYSICAL_OWNERS:
            for suffix in ('.dat', '.dat_old'):
                path = self.world / 'data' / (owner + suffix)
                path.write_bytes(b'foreign physical owner')
                with self.assertRaises(ValueError):
                    self.verify()
                path.unlink()

    def test_original_ten_minute_bound_cannot_be_broadened_or_coerced(self):
        for elapsed in (0, 600_001, True, '100'):
            self.data['elapsed_ms'] = elapsed
            with self.assertRaises(ValueError):
                self.verify()
        self.data['elapsed_ms'] = 600_000
        self.verify()

    def test_missing_duplicate_nonadjacent_or_unmeasured_full_chunks_are_denied(self):
        baseline = deepcopy(self.data)
        for change in ('missing', 'duplicate', 'nonadjacent', 'unmeasured', 'unshifted', 'unsupported'):
            self.data = deepcopy(baseline)
            if change == 'missing':
                self.data['checks'].pop(3)
            elif change == 'duplicate':
                self.data['checks'][4]['chunk'] = self.data['checks'][3]['chunk']
            elif change == 'nonadjacent':
                self.data['checks'][4]['chunk'][0] += 4
            elif change == 'unmeasured':
                self.data['checks'][4]['metadata_api_ready'] = False
            elif change == 'unshifted':
                self.data['checks'][4]['metadata_y'] = 64
            else:
                self.data['checks'][4]['ground_support_blocks'] = 0
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.verify()

    def test_unbounded_resurvey_or_random_policy_fallback_is_denied(self):
        self.data['checks'][1]['coordinates'] = 7201
        self.data['checks'][1]['native_height_calls'] = 14402
        with self.assertRaises(ValueError):
            self.verify()
        self.data['checks'][1].update(coordinates=100, native_height_calls=200)
        self.data['checks'][-1]['random_height_calls'] = 1
        with self.assertRaises(ValueError):
            self.verify()

    def test_reopen_requires_new_jvm_same_world_original_bytes_and_no_resurvey(self):
        self.prepare_reopen()
        baseline = deepcopy(self.data)
        for key, value in [('world_root', '/different/native/world'), ('jvm_started_ms', 1000),
                           ('previous_result_sha256', 'c' * 64), ('physical_sha256', 'c' * 64)]:
            self.data = deepcopy(baseline)
            self.data[key] = value
            if key == 'jvm_started_ms':
                self.data['jvm_pid'] = 100
            if key == 'physical_sha256':
                self.data['checks'][13]['sha256'] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.verify(True)
        self.data = deepcopy(baseline)
        self.data['checks'][1] = dict(name=MODULE.FRESH_CHECK, coordinates=100, native_height_calls=200)
        with self.assertRaises(ValueError):
            self.verify(True)
        self.data = deepcopy(baseline)
        self.original.write_text(self.original.read_text() + '\n')
        with self.assertRaises(ValueError):
            self.verify(True)

    def test_wrong_or_incomplete_original_cannot_be_laundered_with_a_new_hash(self):
        self.prepare_reopen()
        prior = json.loads(self.original.read_text())
        prior['native_stop_completed'] = False
        self.original.write_text(json.dumps(prior))
        self.data['previous_result_sha256'] = MODULE.sha256(self.original.read_bytes())
        with self.assertRaises(ValueError):
            self.verify(True)

    def test_duplicate_json_keys_and_unsupported_scope_claims_are_denied(self):
        self.verify()
        self.result.write_text(self.result.read_text().replace('"schema": 1', '"schema": 1, "schema": 1'))
        with self.assertRaises(ValueError):
            MODULE.verify(self.result, self.world, 'a' * 40, 'b' * 64, self.components)
        self.data['generated_hg_shop_ready'] = True
        with self.assertRaises(ValueError):
            self.verify()


if __name__ == '__main__':
    unittest.main()
