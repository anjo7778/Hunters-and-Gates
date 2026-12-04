import tempfile
import re
import unittest
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_phase6_workshop_preflight import REQUIRED, TEST_ROOT, methods, verify_report, diagnostic_filter, MAX_FILTER_LENGTH
from audit_phase6_callback import summarize


class WorkshopPreflightTest(unittest.TestCase):
    def test_complete_expected_report_only(self):
        expected = ["alpha", "beta"]
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "native.xml"
            def report(cases):
                root = ET.Element("testsuite")
                for name, status, clazz in cases:
                    node = ET.SubElement(root, "testcase", name=name, classname=clazz)
                    if status:
                        ET.SubElement(node, status)
                ET.ElementTree(root).write(path, encoding="utf-8")
                return verify_report(path, expected)
            good = [("alpha", None, "huntersgates:empty"), ("beta", None, "huntersgates:empty")]
            result = report(good)
            self.assertEqual(result["status"], "pass")
            self.assertFalse(result["release_acceptance"])
            for cases in (good[:1], good + good[:1], good + [("other", None, "huntersgates:empty")],
                          [good[0], ("beta", "failure", "huntersgates:empty")],
                          [good[0], ("beta", "error", "huntersgates:empty")],
                          [good[0], ("beta", "skipped", "huntersgates:empty")],
                          [good[0], ("beta", None, "synthetic.UnitTest")]):
                with self.subTest(cases=cases):
                    self.assertEqual(report(cases)["status"], "fail")

    def test_required_source_method_discovery_is_strict(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            test_root = root / TEST_ROOT
            test_root.mkdir(parents=True)
            for suite, names in REQUIRED.items():
                (test_root / (suite + ".java")).write_text(
                    "\n".join("@GameTest(template=\"empty\") public static void " + name + "(GameTestHelper helper) {}"
                              for name in names))
            expected = methods(root)
            self.assertEqual(len(expected), sum(map(len, REQUIRED.values())))
            first = next(iter(REQUIRED))
            path = test_root / (first + ".java")
            path.write_text("")
            with self.assertRaises(ValueError):
                methods(root)

    def test_exact_expanded_native_selection_fits_test_mod_and_keeps_every_case(self):
        root = Path(__file__).resolve().parents[1]
        expected = methods(root)
        expression = diagnostic_filter(expected)
        mixin = (root / "addon/src/gameTest/java/com/huntersandgates/test/mixin/DiagnosticGameTestFilterMixin.java").read_text()
        bound = re.search(r"expression\.length\(\)>(\d+)", mixin)
        self.assertIsNotNone(bound)
        self.assertEqual(int(bound.group(1)), MAX_FILTER_LENGTH)
        self.assertLessEqual(len(expression), MAX_FILTER_LENGTH)
        pattern = re.compile(expression, re.IGNORECASE)
        for name in expected:
            self.assertIsNotNone(pattern.search(name))
            self.assertIsNotNone(pattern.search("huntersgates:" + name))
            self.assertIsNone(pattern.search(name + "_unrelated"))
        self.assertIsNone(pattern.search("unrelated_native_test"))
        with self.assertRaises(ValueError):
            diagnostic_filter([])
        with self.assertRaises(ValueError):
            diagnostic_filter(["same", "same"])
        with self.assertRaises(ValueError):
            diagnostic_filter(["x" * MAX_FILTER_LENGTH])

    def test_callback_metadata_is_bounded_and_excludes_non_target_code(self):
        disassembly = """public final class Example {
  private static boolean accepted();
    Code:
       0: invokestatic  #1 // Method nativeCheck:()Z
       3: ifeq          8
       6: iconst_1
       7: ireturn
       8: iconst_0
       9: ireturn
  public static void unrelated();
    Code:
       0: return
}
"""
        result = summarize(disassembly, ("accepted",))
        self.assertEqual(list(result), ["accepted"])
        self.assertEqual(result["accepted"][1], {"offset": 3, "opcode": "ifeq", "target": 8})
        self.assertNotIn("iconst", str(result))
        self.assertEqual(result["accepted"][0]["reference"], "nativeCheck:()Z")
        with self.assertRaises(ValueError):
            summarize(disassembly, ("absent",))

    def test_callback_metadata_records_native_capability_writes(self):
        disassembly = """public final class Example {
  private static void update();
    Code:
       0: iconst_0
       1: putfield      #7 // Field NativeState.dungeoning:Z
       4: return
}
"""
        self.assertEqual(summarize(disassembly, ("update",))["update"], [
            {"offset": 1, "opcode": "putfield", "reference": "NativeState.dungeoning:Z"},
            {"offset": 4, "opcode": "return"},
        ])


if __name__ == "__main__":
    unittest.main()
