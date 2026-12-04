import importlib.util
from pathlib import Path
import tempfile
import unittest

MODULE = Path(__file__).resolve().parents[1] / "tools" / "verify_infinite_evolution.py"
SPEC = importlib.util.spec_from_file_location("evolution_evidence", MODULE)
evidence = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(evidence)


class EvolutionEvidenceTest(unittest.TestCase):
    def report(self, text):
        root = tempfile.TemporaryDirectory()
        self.addCleanup(root.cleanup)
        path = Path(root.name) / "native.xml"
        path.write_text(text)
        return path

    def test_missing_case_is_not_a_pass(self):
        path = self.report('<testsuite><testcase name="prefix.executed"/></testsuite>')
        with self.assertRaises(ValueError):
            evidence.verify_native(path, frozenset({"executed", "missing"}))

    def test_duplicate_native_case_is_rejected(self):
        path = self.report('<testsuite><testcase name="prefix.one"/><testcase name="other.one"/></testsuite>')
        with self.assertRaises(ValueError):
            evidence.verify_native(path, frozenset({"one"}))

    def test_failed_skipped_and_empty_reports_are_rejected(self):
        for child in ('<failure/>', '<error/>', '<skipped/>'):
            with self.subTest(child=child), self.assertRaises(ValueError):
                evidence.verify_native(self.report(f'<testsuite><testcase name="one">{child}</testcase></testsuite>'), frozenset({"one"}))
        with self.assertRaises(ValueError):
            evidence.verify_native(self.report('<testsuite/>'), frozenset({"one"}))

    def test_real_native_name_prefixes_and_case_are_normalized(self):
        path = self.report('<testsuite><testcase name="huntersgates:Holder.One"/><testcase name="other.two"/></testsuite>')
        self.assertEqual(2, evidence.verify_native(path, frozenset({"one", "two"})))


if __name__ == "__main__":
    unittest.main()
