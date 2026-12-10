import tempfile
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET

from tools.verify_hunter_classes import EXPECTED, verify


class NativeClassReceiptTests(unittest.TestCase):
    def read(self, names, failure=None, summary=None):
        root = ET.Element('testsuite', summary or {})
        for i, name in enumerate(names):
            case = ET.SubElement(root, 'testcase', name=name)
            if i == 0 and failure:
                ET.SubElement(case, failure)
        with tempfile.TemporaryDirectory() as directory:
            report = Path(directory) / 'raw.xml'
            report.write_bytes(ET.tostring(root))
            return verify(report)

    def test_requires_every_raw_case_once(self):
        names = sorted(EXPECTED)
        self.assertEqual(self.read(names)['native_cases'], names)
        for invalid in ([], names[:-1], names + [names[0]], names[:-1] + ['another_case']):
            with self.subTest(names=invalid), self.assertRaises(ValueError):
                self.read(invalid)

    def test_rejects_failed_errored_and_skipped_cases(self):
        for kind in ('failure', 'error', 'skipped'):
            with self.subTest(kind=kind), self.assertRaises(ValueError):
                self.read(sorted(EXPECTED), failure=kind)

    def test_rejects_nonzero_native_summary_even_without_a_child(self):
        for kind in ('failures', 'errors', 'skipped'):
            with self.subTest(kind=kind), self.assertRaises(ValueError):
                self.read(sorted(EXPECTED), summary={kind: '1'})


if __name__ == '__main__':
    unittest.main()
