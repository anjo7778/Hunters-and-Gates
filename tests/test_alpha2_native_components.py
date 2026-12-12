import sys
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools'))
import run_alpha2_native_components as native


class Alpha2NativeComponentsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.required, cls.hashes = native.inventory()

    def report(self, names=None, tag=None, suite_attributes=None):
        names = self.required if names is None else names
        root = ET.Element('testsuite', {'tests': str(len(names)), **(suite_attributes or {})})
        for name in names:
            case = ET.SubElement(root, 'testcase', {'name': name})
            if tag and name == names[0]:
                ET.SubElement(case, tag)
        return ET.tostring(root)

    def test_fixed_inventory_requires_all_31_original_and_8_authority_cases(self):
        self.assertEqual(39, len(self.required))
        self.assertEqual(7, len(self.hashes))
        self.assertEqual(self.required, native.validate_report(self.report(), self.required, 0)['actual_cases'])
        self.assertLessEqual(len('^(?:' + '|'.join(self.required) + ')$'), 4096)

    def test_missing_duplicate_extra_or_zero_native_cases_cannot_pass(self):
        for names in ([], self.required[:-1], self.required[:-1] + [self.required[0]], self.required + ['foreigncase']):
            with self.subTest(names=names), self.assertRaises(ValueError):
                native.validate_report(self.report(names), self.required, 0)

    def test_crash_skips_and_declared_failure_counts_cannot_reuse_a_green_report(self):
        with self.assertRaises(ValueError):
            native.validate_report(self.report(), self.required, 1)
        for tag in ('failure', 'error', 'skipped'):
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                native.validate_report(self.report(tag=tag), self.required, 0)
        for key in ('failures', 'errors', 'skipped'):
            with self.subTest(key=key), self.assertRaises(ValueError):
                native.validate_report(self.report(suite_attributes={key: '1'}), self.required, 0)
        with self.assertRaises(ValueError):
            native.validate_report(b'<!DOCTYPE testsuite>' + self.report(), self.required, 0)

    def test_native_profile_observation_cannot_be_relabelled_as_activation(self):
        original = 'HG_AUTHORITY_PROFILE_OBSERVED alpha2=false fresh_alpha2=false shared=0 ranged=0 revision=9'
        observed = native.validate_profile('[Server thread/INFO] ' + original)
        self.assertFalse(observed['activation_qualified'])
        self.assertEqual(9, observed['observed_policy_revision'])
        for bad in ('', original + '\n' + original, original.replace('alpha2=false', 'alpha2=true', 1),
                    original.replace('shared=0', 'shared=1'), original.replace('ranged=0', 'ranged=1')):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                native.validate_profile(bad)


if __name__ == '__main__':
    unittest.main()
