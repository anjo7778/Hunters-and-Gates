import copy
import sys
from pathlib import Path
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from integration_acceptance import SCOPES
from integration_receipts import validate_pair


def fixture():
    identity = {"base": "a" * 40, "head": "b" * 40, "checkout": "c" * 40,
                "tree": "d" * 40, "pull_request": 210}
    receipts = []
    for run_id, scope in enumerate(("powers", "compatibility"), 100):
        _, label, _, jobs, _ = SCOPES[scope]
        receipts.append(dict(identity, schema=1, scope=label, status="passed",
                             errors=[], required_jobs=sorted(jobs), run_id=run_id, attempt=1))
    return (*receipts, identity)


class ReceiptPairTests(unittest.TestCase):
    def test_two_matching_independent_receipts(self):
        powers, compatibility, identity = fixture()
        self.assertEqual(validate_pair(powers, compatibility, identity), [])
        compatibility["attempt"] = 2
        self.assertEqual(validate_pair(powers, compatibility, identity), [])

    def test_stale_candidate_fields(self):
        for field in ("base", "head", "checkout", "tree", "pull_request"):
            with self.subTest(field=field):
                powers, compatibility, identity = fixture()
                compatibility[field] = 211 if field == "pull_request" else "e" * 40
                self.assertTrue(validate_pair(powers, compatibility, identity))

    def test_matching_receipts_for_wrong_candidate_are_rejected(self):
        powers, compatibility, identity = fixture()
        powers["tree"] = compatibility["tree"] = "e" * 40
        self.assertTrue(validate_pair(powers, compatibility, identity))

    def test_old_powers_inventory_and_head_only_windows_cannot_certify_the_merge(self):
        powers, compatibility, identity = fixture()
        powers["required_jobs"] = [job for job in powers["required_jobs"]
                                  if not job.startswith(("workshop-preflight / ", "workshop-restart / ",
                                                         "food-economy / ", "currency-economy / ", "npc-locomotion-smoke / ", "legacy-save-migration / ", "shared-progression / "))]
        self.assertEqual(len(powers["required_jobs"]), 19)
        self.assertTrue(validate_pair(powers, compatibility, identity))
        powers, compatibility, identity = fixture()
        powers["checkout"] = identity["head"]
        self.assertTrue(validate_pair(powers, compatibility, identity))

    def test_wrong_scope_failure_missing_jobs_or_invalid_run(self):
        powers, compatibility, identity = fixture()
        for field, value in (("scope", powers["scope"]), ("schema", True),
                             ("status", "blocked"), ("errors", ["failed"]),
                             ("required_jobs", []), ("run_id", powers["run_id"]),
                             ("run_id", 0), ("attempt", True)):
            with self.subTest(field=field, value=value):
                bad = copy.deepcopy(compatibility)
                bad[field] = value
                self.assertTrue(validate_pair(powers, bad, identity))

    def test_pre_food_inventory_cannot_certify_current_main_integration(self):
        powers, compatibility, identity = fixture()
        powers["required_jobs"] = [job for job in powers["required_jobs"]
                                  if not job.startswith(("food-economy / ", "currency-economy / ", "npc-locomotion-smoke / ", "legacy-save-migration / ", "shared-progression / "))]
        self.assertEqual(len(powers["required_jobs"]), 23)
        self.assertTrue(validate_pair(powers, compatibility, identity))

    def test_pre_locomotion_thirty_two_leaf_inventory_cannot_certify_combined_source(self):
        powers, compatibility, identity = fixture()
        powers["required_jobs"] = [job for job in powers["required_jobs"]
                                  if not job.startswith(("npc-locomotion-smoke / ", "legacy-save-migration / ", "shared-progression / "))]
        self.assertEqual(len(powers["required_jobs"]), 32)
        self.assertIn("powers: incomplete or changed required-job inventory",
                      validate_pair(powers, compatibility, identity))

    def test_pre_migration_thirty_three_leaf_inventory_cannot_certify_schema_twelve_release(self):
        powers, compatibility, identity = fixture()
        powers["required_jobs"] = [job for job in powers["required_jobs"]
                                  if not job.startswith(("legacy-save-migration / ", "shared-progression / "))]
        self.assertEqual(len(powers["required_jobs"]), 33)
        self.assertIn("powers: incomplete or changed required-job inventory",
                      validate_pair(powers, compatibility, identity))

    def test_pre_progression_thirty_five_leaf_receipt_cannot_certify_the_current_merge(self):
        powers,compatibility,identity=fixture()
        self.assertEqual(len(powers["required_jobs"]),37)
        powers["required_jobs"]=[job for job in powers["required_jobs"] if not job.startswith("shared-progression / ")]
        self.assertEqual(len(powers["required_jobs"]),35)
        self.assertIn("powers: incomplete or changed required-job inventory",validate_pair(powers,compatibility,identity))

    def test_invalid_expected_identity_or_non_object(self):
        powers, compatibility, identity = fixture()
        self.assertTrue(validate_pair(powers, [], identity))
        identity["head"] = "main"
        self.assertTrue(validate_pair(powers, compatibility, identity))


if __name__ == "__main__":
    unittest.main()
