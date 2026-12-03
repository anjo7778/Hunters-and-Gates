import copy
import json
from pathlib import Path
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_phase6_workshop_windows import UNIT_REQUIRED, PROVIDER_PREFIX, verify_units


class WindowsWorkshopQualificationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.proof = {"os_name": "Windows Server test", "java_specification": "21", "java_version": "21.0.13",
                      "provider": "sun.nio.fs.WindowsFileSystemProvider", "file_store_type": "NTFS",
                      "windows_lock_outcome": "denied_then_recovered", "original_bytes_preserved": True}
        self.write_reports()

    def write_reports(self, mutation=None, proof=None):
        for suite, names in UNIT_REQUIRED.items():
            document = ET.Element("testsuite", name=suite)
            for name in names:
                ET.SubElement(document, "testcase", classname=suite, name=name)
            if suite.endswith("AtomicSocietySaveProviderTest"):
                ET.SubElement(document, "system-out").text = PROVIDER_PREFIX + json.dumps(self.proof if proof is None else proof)
            if mutation:
                mutation(suite, document)
            ET.ElementTree(document).write(self.root / ("TEST-" + suite + ".xml"), encoding="utf-8")

    def test_accepts_every_case_once_with_actual_windows_provider_marker(self):
        result = verify_units(self.root)
        self.assertEqual(result["status"], "pass")
        self.assertEqual(result["passed"], 9)
        self.assertEqual(result["provider"], self.proof)
        self.assertEqual(len(result["report_sha256"]), 3)

    def test_rejects_skips_failures_missing_duplicate_and_foreign_cases(self):
        for failure in ("skipped", "failure", "error", "missing", "duplicate", "foreign", "notrun"):
            def mutate(suite, document):
                if not suite.endswith("AtomicSocietySaveProviderTest"):
                    return
                case = next(node for node in document.findall("testcase") if node.get("name").startswith("nativeDeleteSharingPolicy"))
                if failure == "missing":
                    document.remove(case)
                elif failure == "duplicate":
                    document.append(copy.deepcopy(case))
                elif failure == "foreign":
                    case.set("classname", "synthetic.Placeholder")
                elif failure == "notrun":
                    case.set("status", "notrun")
                else:
                    ET.SubElement(case, failure)
            with self.subTest(failure=failure):
                self.write_reports(mutation=mutate)
                with self.assertRaises(ValueError):
                    verify_units(self.root)

    def test_rejects_non_windows_wrong_java_or_unproved_lock_recovery(self):
        changes = ({"os_name": "Linux"}, {"provider": "sun.nio.fs.LinuxFileSystemProvider"},
                   {"java_specification": "17"}, {"java_version": "17.0.15"}, {"file_store_type": ""},
                   {"windows_lock_outcome": "unsupported"}, {"original_bytes_preserved": False})
        for change in changes:
            with self.subTest(change=change):
                self.write_reports(proof={**self.proof, **change})
                with self.assertRaises(ValueError):
                    verify_units(self.root)

    def test_rejects_missing_duplicate_and_misattributed_provider_proof(self):
        for failure in ("missing", "duplicate", "foreign"):
            def mutate(suite, document):
                if suite.endswith("AtomicSocietySaveProviderTest"):
                    output = document.find("system-out")
                    if failure in {"missing", "foreign"}:
                        output.text = ""
                    elif failure == "duplicate":
                        output.text += "\n" + output.text
                elif failure == "foreign" and suite.endswith("AtomicSocietySaveTest"):
                    ET.SubElement(document, "system-out").text = PROVIDER_PREFIX + json.dumps(self.proof)
            with self.subTest(failure=failure):
                self.write_reports(mutation=mutate)
                with self.assertRaises(ValueError):
                    verify_units(self.root)

    def test_rejects_missing_or_unexpected_report_file(self):
        extra = self.root / "TEST-synthetic.xml"
        extra.write_text("<testsuite/>")
        with self.assertRaises(ValueError):
            verify_units(self.root)
        extra.unlink()
        next(self.root.glob("TEST-*.xml")).unlink()
        with self.assertRaises(ValueError):
            verify_units(self.root)


if __name__ == "__main__":
    unittest.main()
