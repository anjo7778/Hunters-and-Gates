from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_city_counter_diagnostic import report


class CityCounterDiagnosticReportTest(unittest.TestCase):
    def test_requires_original_exact_passing_cases(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "report.xml"
            def check(body, valid):
                path.write_text("<testsuite>" + body + "</testsuite>", encoding="utf-8")
                if valid:
                    self.assertEqual(report(path, {"example"}, "huntersgates:empty", False)["cases"], ["example"])
                else:
                    with self.assertRaises(ValueError):
                        report(path, {"example"}, "huntersgates:empty", False)
            good = '<testcase classname="huntersgates:empty" name="example"/>'
            check(good, True)
            check("", False)
            check(good + good, False)
            check(good + '<testcase classname="huntersgates:empty" name="other"/>', False)
            check(good.replace("huntersgates:empty", "wrong"), False)
            check('<testcase classname="huntersgates:empty" name="example"><failure/></testcase>', False)
            check('<testcase classname="huntersgates:empty" name="example"><skipped/></testcase>', False)
            check('<testcase classname="huntersgates:empty" name="example" status="notrun"/>', False)

    def test_gradle_jvm_case_names(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "report.xml"
            path.write_text('<testsuite><testcase classname="example.JvmTest" name="check()"/></testsuite>',
                            encoding="utf-8")
            self.assertEqual(report(path, {"check"}, "example.JvmTest", True)["cases"], ["check"])
