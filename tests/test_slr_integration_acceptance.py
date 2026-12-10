"""Same-attempt SLR acceptance controls: synthetic metadata, not gameplay evidence."""
import copy
import re
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from integration_acceptance import SCOPES, SLR_REQUIRED, SLR_REQUIRED_GROUPS, validate_jobs
from integration_receipts import validate_combined

HEAD = "b" * 40
IDENTITY = {"base": "a" * 40, "head": HEAD, "checkout": "c" * 40,
            "tree": "d" * 40, "pull_request": 276}


def fixture():
    jobs = [{"id": i, "name": name, "head_sha": HEAD, "run_id": 42,
             "run_attempt": 1, "status": "completed", "conclusion": "success",
             "steps": [{"name": step, "status": "completed", "conclusion": "success"}
                       for step in steps]}
            for i, (name, steps) in enumerate(SLR_REQUIRED.items(), 1)]
    return [{"total_count": len(jobs), "jobs": jobs}], {
        group: {"result": "success"} for group in SLR_REQUIRED_GROUPS}


def receipt(scope, run_id):
    _, label, _, jobs, _ = SCOPES[scope]
    return dict(IDENTITY, schema=1, scope=label, status="passed", errors=[],
                required_jobs=sorted(jobs), run_id=run_id, attempt=1)


class SlrIntegrationAcceptanceTests(unittest.TestCase):
    def check(self, pages, needs):
        return validate_jobs(pages, needs, HEAD, 42, 1, scope="slr")

    def test_original_matrix_and_critical_steps(self):
        self.assertEqual(len(SLR_REQUIRED), 11)
        self.assertEqual(len(SLR_REQUIRED_GROUPS), 4)
        self.assertEqual(sum(map(len, SLR_REQUIRED.values())), 77)
        pages, needs = fixture()
        self.assertEqual(self.check(pages, needs), [])
        source = (ROOT / ".github/workflows/slr-gameplay-compatibility.yml").read_text()
        for name, steps in SLR_REQUIRED.items():
            group, profile = name[:-1].split(" (")
            body = re.search(rf"(?ms)^  {group}:\n(.*?)(?=^  [a-z_-]+:\n|\Z)", source).group(1)
            observed = []
            for match in re.finditer(r"(?m)^      - name: (.+)\n(?:        if: (.+)\n)?", body):
                step, condition = match.groups()
                if not condition or "matrix.profile" not in condition or f"matrix.profile == '{profile}'" in condition:
                    observed.append(step)
            self.assertEqual(list(steps), observed, name)

    def test_every_leaf_and_step_is_required(self):
        for name, steps in SLR_REQUIRED.items():
            with self.subTest(job=name):
                pages, needs = fixture()
                pages[0]["jobs"] = [j for j in pages[0]["jobs"] if j["name"] != name]
                pages[0]["total_count"] -= 1
                self.assertTrue(self.check(pages, needs))
                for field, value in (("head_sha", "e" * 40), ("run_id", 43),
                                     ("run_attempt", 2), ("conclusion", "skipped"),
                                     ("conclusion", "failure"), ("conclusion", "cancelled"),
                                     ("status", "in_progress")):
                    pages, needs = fixture()
                    next(j for j in pages[0]["jobs"] if j["name"] == name)[field] = value
                    self.assertTrue(self.check(pages, needs), (name, field, value))
                for step in steps:
                    for defect in ("missing", "duplicate", "skipped", "failure", "cancelled"):
                        pages, needs = fixture()
                        job = next(j for j in pages[0]["jobs"] if j["name"] == name)
                        record = next(s for s in job["steps"] if s["name"] == step)
                        if defect == "missing":
                            job["steps"].remove(record)
                        elif defect == "duplicate":
                            job["steps"].append(dict(record))
                        else:
                            record["conclusion"] = defect
                        self.assertTrue(self.check(pages, needs), (name, step, defect))

    def test_group_and_unexpected_job_fail_closed(self):
        for group in SLR_REQUIRED_GROUPS:
            pages, needs = fixture()
            needs[group]["result"] = "skipped"
            self.assertTrue(self.check(pages, needs))
        pages, needs = fixture()
        pages[0]["jobs"].append(dict(pages[0]["jobs"][0], id=999, name="extra"))
        pages[0]["total_count"] += 1
        self.assertTrue(self.check(pages, needs))

    def test_three_matching_receipts_and_no_pair_substitution(self):
        powers, compat, slr = (receipt(scope, i) for i, scope in
                               enumerate(("powers", "compatibility", "slr"), 100))
        self.assertEqual(validate_combined(powers, compat, slr, IDENTITY), [])
        self.assertTrue(validate_combined(powers, compat, None, IDENTITY))
        for key, value in (("schema", True), ("scope", compat["scope"]), ("status", "blocked"),
                           ("errors", ["failure"]), ("required_jobs", []),
                           ("run_id", powers["run_id"]), ("run_id", compat["run_id"]),
                           ("attempt", True), ("tree", "e" * 40), ("checkout", HEAD),
                           ("base", "e" * 40), ("head", "e" * 40), ("pull_request", 277)):
            with self.subTest(key=key, value=value):
                self.assertTrue(validate_combined(powers, compat, dict(slr, **{key: value}), IDENTITY))
        self.assertTrue(validate_combined(powers, dict(compat, status="blocked"), slr, IDENTITY))


if __name__ == "__main__":
    unittest.main()
