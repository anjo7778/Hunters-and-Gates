"""Offline guard checks; no GitHub job or Minecraft execution is implied."""
from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[1]
WORKFLOW = ROOT / ".github/workflows/slr-gameplay-compatibility.yml"
COMBINED = "integration/system-stability-unified-slr-20261207"
FOLLOWUP = "fix/routing-bridges-completion-20261207"
ORIGINAL = (
    "(github.ref == 'refs/heads/checkpoint/slr-gameplay-compatibility-20261206' "
    "|| github.ref == 'refs/heads/integration/system-stability-routing-bridges-20261207')"
)
COMBINED_PR = (
    "(github.event_name == 'pull_request' && github.base_ref == 'main' "
    f"&& github.head_ref == '{COMBINED}' "
    "&& github.event.pull_request.head.repo.full_name == github.repository)"
)
FOLLOWUP_PR = (
    "(github.event_name == 'pull_request' "
    f"&& github.base_ref == '{COMBINED}' && github.head_ref == '{FOLLOWUP}' "
    "&& github.event.pull_request.head.repo.full_name == github.repository)"
)
PROGRESSION_DISPATCH = (
    "(github.event_name == 'workflow_dispatch' "
    "&& github.ref == 'refs/heads/development/shared-uncapped-progression-20261209' "
    "&& inputs.qualify_progression)"
)
PROFILES = {
    "native": ["auras", "hunterlife", "both"],
    "monarch_aura": ["auras", "both"],
    "routing": ["pinned", "prefer-sls"],
    "rendered": ["baseline", "auras", "hunterlife", "both"],
}


class CombinedQualificationWorkflowTests(unittest.TestCase):
    def setUp(self):
        self.workflow = WORKFLOW.read_text(encoding="utf-8")
        self.header, self.jobs = self.workflow.split("\njobs:\n", 1)
        self.bodies = dict(re.findall(
            r"^  ([a-z_-]+):\n(.*?)(?=^  [a-z_-]+:\n|\Z)",
            self.jobs, flags=re.M | re.S,
        ))

    def test_combined_pr_event_has_no_large_diff_path_filter(self):
        self.assertIn(f"\n  pull_request:\n    branches: [main, {COMBINED}]\n", self.header)
        self.assertNotIn("    paths:", self.header)
        self.assertIn("\n  workflow_dispatch:\n", self.header)

    def test_preserve_original_push_scopes_without_duplicate_combined_push(self):
        self.assertIn(
            "    branches: ['checkpoint/slr-gameplay-compatibility-20261206', "
            "'integration/system-stability-routing-bridges-20261207']",
            self.header,
        )
        self.assertNotIn(COMBINED, self.header.split("  pull_request:", 1)[0])
        self.assertNotIn(FOLLOWUP, self.header.split("  pull_request:", 1)[0])

    def test_all_eleven_execution_leaves_use_the_exact_same_repo_pr_guard(self):
        self.assertEqual(set(self.bodies), set(PROFILES) | {"integration-slr-acceptance", "progression-slr-acceptance"})
        self.assertEqual(sum(map(len, PROFILES.values())), 11)
        expected = "    if: " + "${{ " + ORIGINAL + " || " + COMBINED_PR + " || " + FOLLOWUP_PR + " || " + PROGRESSION_DISPATCH + " }}"
        for job, profiles in PROFILES.items():
            with self.subTest(job=job):
                body = self.bodies[job]
                self.assertEqual(re.findall(r"^    if:.*$", body, re.M), [expected])
                self.assertIn("        profile: [" + ", ".join(profiles) + "]", body)
                self.assertIn("      fail-fast: false", body)

    def test_progression_receipt_is_separate_metadata_and_requires_explicit_branch_dispatch(self):
        body = self.bodies["progression-slr-acceptance"]
        expected = "    if: ${{ !cancelled() && " + PROGRESSION_DISPATCH + " }}"
        self.assertEqual(re.findall(r"^    if:.*$", body, re.M), [expected])
        self.assertIn("    needs: [native, monarch_aura, routing, rendered]", body)
        self.assertIn("          ref: ${{ github.sha }}", body)
        self.assertIn("          fetch-depth: 0", body)
        self.assertIn("python tools/verify_progression_qualification.py --scope slr", body)
        self.assertNotIn("strategy:", body)
        self.assertIn("          if-no-files-found: error", body)

    def test_every_job_explicitly_checks_out_the_event_commit(self):
        for job in PROFILES:
            body = self.bodies[job]
            with self.subTest(job=job):
                self.assertEqual(len(re.findall(r"^      - uses: actions/checkout@", body, re.M)), 1)
                self.assertIn("          persist-credentials: false\n          ref: ${{ github.sha }}", body)
                self.assertEqual(re.findall(r"^          ref:.*$", body, re.M),
                                 ["          ref: ${{ github.sha }}"])

    def test_collector_runs_only_for_combined_pr_and_requires_all_groups(self):
        body = self.bodies["integration-slr-acceptance"]
        expected = "    if: ${{ !cancelled() && " + COMBINED_PR[1:-1] + " }}"
        self.assertEqual(re.findall(r"^    if:.*$", body, re.M), [expected])
        self.assertIn("    needs: [native, monarch_aura, routing, rendered]", body)
        self.assertIn("          ref: ${{ github.sha }}", body)
        self.assertIn("          fetch-depth: 0", body)
        self.assertIn("--scope slr", body)
        self.assertIn("          if-no-files-found: error", body)


if __name__ == "__main__":
    unittest.main()
