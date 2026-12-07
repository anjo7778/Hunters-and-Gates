import copy
import unittest
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from plan_slr_combined_runtime import merge


class CombinedRuntimePlanTests(unittest.TestCase):
    def setUp(self):
        self.shared = {"modrinthProjectID": "R2OftAxM", "modrinthVersionID": "XTVZDOol",
                       "filename": "FarmersDelight-1.21.1-1.3.4.jar", "size": 3160490,
                       "sha256": "a" * 64, "modIds": {"farmersdelight": "1.3.4"}}
        self.food = {"projectId": "R2OftAxM", "versionId": "XTVZDOol",
                     "filename": self.shared["filename"], "size": self.shared["size"],
                     "sha256": self.shared["sha256"], "modId": "farmersdelight", "modVersion": "1.3.4"}

    def test_exact_shared_archive_loaded_once(self):
        result = merge([("hunterlife", self.shared), ("food", self.food)])
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["sources"], ["hunterlife", "food"])

    def test_conflicting_shared_provider_refused(self):
        for field, value in [("sha256", "b" * 64), ("versionId", "new"), ("size", 42),
                             ("modVersion", "2.0"), ("filename", "different.jar")]:
            with self.subTest(field=field), self.assertRaises(ValueError):
                merge([("hunterlife", self.shared), ("food", {**self.food, field: value})])

    def test_same_mod_id_from_different_project_refused(self):
        other = {**self.food, "projectId": "another", "versionId": "other", "filename": "other.jar",
                 "sha256": "b" * 64}
        with self.assertRaises(ValueError):
            merge([("hunterlife", self.shared), ("food", other)])

    def test_noncolliding_provider_retained(self):
        other = {**self.food, "projectId": "other", "versionId": "other", "filename": "other.jar",
                 "sha256": "b" * 64, "modId": "other_mod"}
        self.assertEqual(len(merge([("hunterlife", self.shared), ("food", other)])), 2)

    def test_input_not_mutated(self):
        original = copy.deepcopy(self.shared)
        merge([("hunterlife", self.shared), ("food", self.food)])
        self.assertEqual(original, self.shared)


if __name__ == "__main__":
    unittest.main()
