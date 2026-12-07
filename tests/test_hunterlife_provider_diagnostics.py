import json
from pathlib import Path
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from verify_hunterlife_native import select, DIAGNOSTIC_PROFILES


class ProviderDiagnosticsTests(unittest.TestCase):
    def setUp(self):
        self.lock = json.loads((ROOT / "addon/hunterlife-dependency-trial.audit.json").read_text())

    def test_exact_provider_groups(self):
        for profile, roles in DIAGNOSTIC_PROFILES.items():
            with self.subTest(profile=profile):
                items = select(self.lock, profile)
                self.assertEqual({x["role"] for x in items}, set(roles))
                self.assertFalse(any("hunterbond" in x["modIds"] for x in items))
        self.assertEqual(len(select(self.lock, "hunterlife-providers")), 9)
        self.assertEqual(len(select(self.lock, "hunterlife")), 10)

    def test_missing_provider_rejected(self):
        self.lock["dependencies"] = []
        with self.assertRaises(ValueError):
            select(self.lock, "hunterlife-providers")

    def test_duplicate_provider_rejected(self):
        self.lock["dependencies"].append(self.lock["dependencies"][0])
        with self.assertRaises(ValueError):
            select(self.lock, "hunterlife-providers")

    def test_unexpected_hunterlife_rejected(self):
        self.lock["dependencies"][0]["modIds"] = {"hunterbond": "1"}
        with self.assertRaises(ValueError):
            select(self.lock, "hunterlife-providers")


if __name__ == "__main__":
    unittest.main()
