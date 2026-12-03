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
            r"(?m)^  release-history-rules:\n    if: startsWith\(github.ref, 'refs/heads/release/huntersgates-v'\)\n    uses: \./\.github/workflows/history-rules.yml$",
        )
        publisher = powers.split("\n  publish-prerelease:", 1)[1]
        needs = re.search(r"(?m)^    needs: \[(.*?)\]$", publisher)
        self.assertIsNotNone(needs)
        self.assertEqual(
            set(needs.group(1).replace(" ", "").split(",")),
            {"build-and-test", "client-smoke", "city-smoke", "modern-smoke", "release-history-rules"},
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
