"""Synthetic reader controls, never native gameplay evidence."""
import importlib.util
from pathlib import Path
import re
import tempfile
import unittest
import xml.etree.ElementTree as ET

PATH = Path(__file__).resolve().parents[1] / 'tools' / 'verify_citylife_supplier_components.py'
SPEC = importlib.util.spec_from_file_location('supplier_reader', PATH)
READER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(READER)
SOURCE = 'a' * 40


class SupplierReceiptTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path = Path(self.tmp.name) / 'native.xml'

    def suite(self, group, nested=False):
        names = READER.GROUPS[group]
        root = ET.Element('testsuite', tests=str(len(names)), failures='0', errors='0', skipped='0')
        suite = ET.SubElement(root, 'testsuite', root.attrib) if nested else root
        for name in names:
            ET.SubElement(suite, 'testcase', name=name.lower(), classname='huntersgates:empty', time='0.01')
        return root, suite

    def check(self, group, root, source=SOURCE):
        self.path.write_bytes(ET.tostring(root))
        return READER.verify(self.path, group, source)

    def test_exact_groups_and_pinned_nested_reporter(self):
        for group, names in READER.GROUPS.items():
            for nested in (False, True):
                root, _ = self.suite(group, nested)
                receipt = self.check(group, root)
                self.assertEqual(receipt['cases'], sorted(name.lower() for name in names))
                self.assertEqual(receipt['source'], SOURCE)
                self.assertEqual(receipt['scope'], READER.SCOPE)
                pattern = READER.selection(group)
                self.assertTrue(all(re.fullmatch(pattern, name.lower()) for name in names))
                self.assertIsNone(re.fullmatch(pattern, names[0] + 'suffix'))

    def test_missing_extra_duplicate_and_wrong_names(self):
        for action in ('remove', 'extra', 'duplicate', 'wrong'):
            root, suite = self.suite('raw', True)
            if action == 'remove':
                suite.remove(suite[0])
            elif action == 'extra':
                suite.append(ET.fromstring(ET.tostring(suite[0])))
            elif action == 'duplicate':
                suite[1].set('name', suite[0].get('name'))
            else:
                suite[0].set('name', 'other')
            with self.assertRaises(ValueError):
                self.check('raw', root)

    def test_failure_skip_error_counters_template_and_duration(self):
        for child in ('failure', 'error', 'skipped'):
            root, suite = self.suite('raw', True)
            ET.SubElement(suite[0], child)
            with self.assertRaises(ValueError):
                self.check('raw', root)
        for counter in ('failures', 'errors', 'skipped', 'tests'):
            root, _ = self.suite('raw', True)
            root.set(counter, '1')
            with self.assertRaises(ValueError):
                self.check('raw', root)
        for key, value in (('classname', 'another:fixture'), ('time', 'nan'), ('time', '-1')):
            root, suite = self.suite('raw')
            suite[0].set(key, value)
            with self.assertRaises(ValueError):
                self.check('raw', root)

    def test_missing_xml_wrong_sha_and_entity_declaration(self):
        with self.assertRaises(ValueError):
            READER.verify(self.path, 'water', SOURCE)
        root, _ = self.suite('water')
        with self.assertRaises(ValueError):
            self.check('water', root, 'latest')
        self.path.write_bytes(b'<!DOCTYPE testsuite [<!ENTITY x "bad">]><testsuite/>')
        with self.assertRaises(ValueError):
            READER.verify(self.path, 'water', SOURCE)


if __name__ == '__main__':
    unittest.main()
