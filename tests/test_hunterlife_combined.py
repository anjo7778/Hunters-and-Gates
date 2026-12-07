import copy
import json
from pathlib import Path
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from verify_hunterlife_native import select, require_gameplay_cases, HUNTERLIFE_GAMEPLAY_CASES, POPULATION_GAMEPLAY_CASES


class CombinedHunterLifeProfileTests(unittest.TestCase):
    def setUp(self):
        self.lock = json.loads((ROOT / "addon/hunterlife-dependency-trial.audit.json").read_bytes())
        self.audit = json.loads((ROOT / "addon/slr-addon-trial.audit.json").read_bytes())

    def test_combined_profile_keeps_the_entire_reviewed_hunterlife_closure(self):
        native = select(self.lock, "hunterlife")
        combined = select(self.lock, "both", self.audit)
        self.assertEqual(combined[1:], native)
        self.assertEqual(combined[0]["modIds"], {"slr_aura": "1.2.3"})
        self.assertEqual(len(combined), 11)
        self.assertEqual(len({key for item in combined for key in item["modIds"]}), 11)

    def test_combined_profile_rejects_a_different_hunterlife_archive_or_identity(self):
        for key, value in (("sha256", "0" * 64), ("size", 1),
                           ("modIds", {"hunterbond": "unreviewed"}), ("fileID", 1)):
            with self.subTest(key=key):
                lock = copy.deepcopy(self.lock)
                lock["hunter"][key] = value
                with self.assertRaises(ValueError):
                    select(lock, "both", self.audit)

    def test_combined_profile_cannot_duplicate_a_provider(self):
        self.lock["dependencies"].append(copy.deepcopy(self.lock["hunter"]))
        with self.assertRaises(ValueError):
            select(self.lock, "both", self.audit)

    def test_combined_profile_cannot_use_unobserved_aura_metadata(self):
        self.audit["artifacts"][0]["observationSource"] = "filename-guess"
        with self.assertRaises(ValueError):
            select(self.lock, "both", self.audit)


class NativeLifecycleCaseGateTests(unittest.TestCase):
    def report(self, names, skipped=None, failed=None):
        return ("<testsuite>" + "".join(
            '<testcase classname="huntersgates:empty" name="' + name + '">'
            + ("<skipped/>" if name == skipped else "<failure/>" if name == failed else "")
            + "</testcase>" for name in names) + "</testsuite>").encode()

    def test_every_positive_lifecycle_case_is_required(self):
        names = (*HUNTERLIFE_GAMEPLAY_CASES, *POPULATION_GAMEPLAY_CASES)
        self.assertEqual(require_gameplay_cases(self.report(names), names), list(names))
        for name in names:
            with self.subTest(missing=name), self.assertRaises(ValueError):
                require_gameplay_cases(self.report([n for n in names if n != name]), names)

    def test_skips_failures_and_duplicates_cannot_qualify_lifecycle(self):
        names = HUNTERLIFE_GAMEPLAY_CASES
        for xml in (self.report(names, skipped=names[0]), self.report(names, failed=names[0]),
                    self.report((*names, names[0]))):
            with self.subTest(xml=xml), self.assertRaises(ValueError):
                require_gameplay_cases(xml, names)

if __name__ == "__main__":
    unittest.main()
