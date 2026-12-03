"""Release history coverage must not depend on an earlier development run."""
from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[1]


class HistoryReleaseGateTests(unittest.TestCase):
    def test_publisher_requires_exact_release_history_rules(self):
        powers = (ROOT / ".github/workflows/powers.yml").read_text(encoding="utf-8")
        history = (ROOT / ".github/workflows/history-rules.yml").read_text(encoding="utf-8")
        client = (ROOT / ".github/workflows/client.yml").read_text(encoding="utf-8")
        self.assertRegex(history, r"(?m)^  workflow_call:\s*$")
        self.assertIn("history-rules-${{ github.workflow }}-${{ github.ref }}", history)
        self.assertRegex(
            powers,
            r"(?m)^  release-history-rules:\n    if: startsWith\(github.ref, 'refs/heads/release/huntersgates-v'\) \|\| github.ref == 'refs/heads/feature/phase317-final-acceptance'\n    uses: \./\.github/workflows/history-rules.yml$",
        )
        publisher = powers.split("\n  publish-prerelease:", 1)[1]
        needs = re.search(r"(?m)^    needs: \[(.*?)\]$", publisher)
        self.assertIsNotNone(needs)
        self.assertEqual(
            set(needs.group(1).replace(" ", "").split(",")),
            {"build-and-test", "client-smoke", "city-smoke", "modern-smoke", "release-history-rules",
             "release-generated-history"},
        )
        self.assertIn("python tools/verify_history_client.py", client)
        self.assertIn("python tools/verify_phase2_appearance.py", client)
        self.assertNotIn("continue-on-error: true", history)
        self.assertIn("set -euo pipefail", history)

    def test_release_covers_all_existing_standalone_history_smokes(self):
        history = (ROOT / ".github/workflows/history-rules.yml").read_text(encoding="utf-8")
        sources = set(p.stem for p in (ROOT / "tools/history-smoke").glob("*Smoke.java"))
        executed = set(re.findall(r'(?m)^          java (?:-Xmx512m )?-cp "\$out" (\w+Smoke)$', history))
        self.assertEqual(len(sources), 13)
        self.assertEqual(sources, executed)

    def test_publication_requires_both_generated_world_checks_on_exact_source(self):
        powers = (ROOT / ".github/workflows/powers.yml").read_text(encoding="utf-8")
        gate = (ROOT / ".github/workflows/generated-history-release.yml").read_text(encoding="utf-8")
        self.assertRegex(
            powers,
            r"(?m)^  release-generated-history:\n    if: startsWith\(github.ref, 'refs/heads/release/huntersgates-v'\) \|\| github.ref == 'refs/heads/feature/phase317-final-acceptance'\n    uses: \./\.github/workflows/generated-history-release.yml$",
        )
        self.assertRegex(gate, r"(?m)^  workflow_call:\s*$")
        self.assertNotIn("continue-on-error", gate)
        self.assertNotIn("contents: write", gate)
        self.assertNotIn("download-artifact", gate)
        for job, prop, timeout, process, verifier in (
            ("generated-repair", "generatedHistoryRepairSmoke", 45, 35, "verify_generated_history_repair.py"),
            ("generated-memorial", "generatedHistoryMemorialSmoke", 60, 48, "verify_generated_history_memorial.py"),
        ):
            with self.subTest(job=job):
                match = re.search(r"(?ms)^  " + job + r":\n(.*?)(?=^  [a-z][a-z-]*:\n|\Z)", gate)
                self.assertIsNotNone(match)
                job_source = match.group(1)
                self.assertIn("timeout-minutes: " + str(timeout), job_source)
                self.assertIn("ref: ${{ github.sha }}", job_source)
                self.assertIn("-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true", job_source)
                self.assertIn("-P" + prop + "=true runModernClientSmoke", job_source)
                self.assertIn("timeout --signal=TERM --kill-after=30s " + str(process) + "m", job_source)
                self.assertIn('python tools/' + verifier + ' --expected-source "$GITHUB_SHA" --expected-seed 24', job_source)
                self.assertNotRegex(job_source, r"(?m)^        if: (?!always\(\))")
                self.assertNotIn("|| true", job_source)
