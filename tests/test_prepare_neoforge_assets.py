from pathlib import Path
import json
import os
import subprocess
import sys
import tempfile
from types import SimpleNamespace
import unittest
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import prepare_neoforge_assets as assets

def failure(task=":downloadAssets", status=304, host="https://resources.download.minecraft.net/b4/b463fa"):
    return f"java.io.IOException: Failed to download {host}: HTTP Status Code {status}\nExecution failed for task '{task}'.\n"

class AssetPreparationTests(unittest.TestCase):
    def run_sequence(self, responses):
        temporary = tempfile.TemporaryDirectory(prefix="hg-asset-preparation-control-")
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name); (root / "addon").mkdir()
        (root / "addon" / ("gradlew.bat" if os.name == "nt" else "gradlew")).write_text("owned mock only")
        calls, sleeps = [], []
        def invoke(command, **kwargs):
            self.assertEqual(command[1:], ["--no-daemon", "-PfullPackRuntime=true", ":downloadAssets"])
            self.assertEqual(kwargs["cwd"], root / "addon")
            self.assertEqual(kwargs["stdin"], subprocess.DEVNULL)
            calls.append(command)
            code, text = responses[len(calls)-1]
            kwargs["stdout"].write(text.encode())
            return SimpleNamespace(returncode=code)
        output = root / "retained"
        code = assets.prepare(root, output, run=invoke, sleep=sleeps.append, source="0"*40)
        result = json.loads((output / "result.json").read_text())
        return code, result, calls, sleeps, output

    def test_success_does_not_invoke_any_gameplay_or_retry(self):
        code, result, calls, sleeps, _ = self.run_sequence([(0, "all official hashes verified")])
        self.assertEqual((code, len(calls), sleeps, result["status"]), (0, 1, [], "prepared_assets_only"))

    def test_original_304_asset_failure_is_preserved_before_one_preparation_retry(self):
        code, result, calls, sleeps, output = self.run_sequence([(1, failure()), (0, "verified original asset")])
        self.assertEqual((code, len(calls), sleeps), (0, 2, [5]))
        self.assertEqual((output / "attempt-1.log").read_text(), failure())
        self.assertTrue(result["attempts"][0]["retryable_asset_network_failure"])

    def test_native_failure_is_never_retried_even_after_an_asset_warning(self):
        text = failure() + "Execution failed for task ':runGameTestServer'.\n"
        code, result, calls, sleeps, _ = self.run_sequence([(1, text)])
        self.assertEqual((code, len(calls), sleeps, result["status"]), (1, 1, [], "failed_assets_only"))

    def test_three_preparation_failures_stop_and_preserve_every_attempt(self):
        code, result, calls, sleeps, output = self.run_sequence([(1, failure())]*3)
        self.assertEqual((code, len(calls), sleeps), (1, 3, [5, 10]))
        self.assertEqual(len(result["attempts"]), 3)
        for number in range(1, 4):
            self.assertEqual((output / f"attempt-{number}.log").read_text(), failure())

    def test_nontransient_asset_error_is_not_retried(self):
        code, result, calls, sleeps, _ = self.run_sequence([(1, failure(status=404))])
        self.assertEqual((code, len(calls), sleeps), (1, 1, []))

    def test_other_hosts_or_configuration_failures_are_not_retried(self):
        self.assertFalse(assets.retryable_asset_failure(failure(host="https://unrelated.invalid/asset")))
        self.assertFalse(assets.retryable_asset_failure(failure()+ "Execution failed for task ':compileJava'.\n"))
        self.assertTrue(assets.retryable_asset_failure(failure(status=503)))

if __name__ == "__main__":
    unittest.main()
