"""Offline negative controls for SLR trial evidence, not Minecraft execution."""
import copy
import hashlib
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_slr_addon_trial as trial

SOURCE = "a" * 40
def fixture():
    artifacts = []
    for n, (role, (project, file_id, filename, _)) in enumerate(trial.CANDIDATES.items()):
        artifacts.append({"role": role, "projectID": project, "fileID": file_id,
                          "filename": filename, "size": 123 + n,
                          "sha256": hashlib.sha256(role.encode()).hexdigest(),
                          "modIds": {"test_" + role: "1.0.0"},
                          "observationSource": "official-cdn-observed"})
    return {"schema": 1, "scope": "isolated-slr-addon-metadata-only",
            "managedPackChanged": False, "nativeGameplayPassed": False,
            "approvedForRuntime": False, "artifacts": artifacts}

def log(items, stages):
    return "\n".join(f"HG_SLR_ADDON_RUNTIME stage={stage} id={mod_id} version=1.0.0 sha256={item['sha256']}"
                     for stage in stages for mod_id, (item, _) in trial.expected_ids(items).items())

def client(items):
    return {"schema": 1, "status": "passed", "verification_scope": "full", "source_commit": SOURCE,
            "slr_addon_runtime": {mod_id: {"version": version, "size": str(item["size"]),
                "filename": item["filename"], "sha256": item["sha256"]}
                for mod_id, (item, version) in trial.expected_ids(items).items()}}

class TrialEvidenceTests(unittest.TestCase):
    def test_profile_and_directory_identity(self):
        items = trial.reviewed_candidates(fixture(), "both")
        self.assertEqual([item["role"] for item in items], ["auras", "hunterlife"])
        native, rendered = trial.directories(items, "both", "pinned")
        self.assertTrue(native.startswith("slr-addon-gametest-both-"))
        self.assertEqual(rendered.replace("client", "gametest"), native)
        self.assertNotEqual(trial.directories(items, "both", "prefer-sls")[1], rendered)

    def test_reject_wrong_or_unverified_artifact(self):
        for key, value in (("fileID", 123), ("observationSource", "local-unverified"),
                           ("sha256", "fake"), ("modIds", {"minecraft": "1"})):
            data = fixture()
            data["artifacts"][0][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                trial.reviewed_candidates(data, "both")

    def test_lifecycle_exact(self):
        items = trial.reviewed_candidates(fixture(), "both")
        stages = ("client-title", "client-reconnected", "client-completed")
        text = log(items, stages)
        trial.check_runtime_log(text, items, stages)
        for invalid in (text + "\n" + text, "\n".join(text.splitlines()[:-1]),
                        text.replace(items[0]["sha256"], "a" * 64)):
            with self.assertRaises(ValueError):
                trial.check_runtime_log(invalid, items, stages)

    def test_rendered_missing_or_wrong_identity(self):
        items = trial.reviewed_candidates(fixture(), "both")
        result = client(items)
        trial.check_client(result, items, SOURCE)
        for key, value in (("source_commit", "b" * 40), ("verification_scope", "focused_gallery"),
                           ("status", "failed"), ("slr_addon_runtime", {})):
            bad = copy.deepcopy(result)
            bad[key] = value
            with self.assertRaises(ValueError):
                trial.check_client(bad, items, SOURCE)

    def test_actual_reporter_family_collisions_are_counted_not_collapsed(self):
        key = ("huntersgates:empty", "allsixstagesareearnedthroughauthorednativeoutcomes")
        node = f'<testcase classname="{key[0]}" name="{key[1]}"/>'.encode()
        original = b'<testsuite>' + node * 8 + b'</testsuite>'
        self.assertEqual(trial.compare_native(original, original), 8)
        for count in (1, 7, 9):
            candidate = b'<testsuite>' + node * count + b'</testsuite>'
            with self.assertRaises(ValueError):
                trial.compare_native(original, candidate)
        skipped = b'<testsuite>' + node * 7 + node.replace(b'/>', b'><skipped/></testcase>') + b'</testsuite>'
        with self.assertRaises(ValueError):
            trial.compare_native(original, skipped)
        other = b'<testsuite><testcase classname="huntersgates:empty" name="other"/>' * 1
        with self.assertRaises(ValueError):
            trial.native_cases(other + b'<testcase classname="huntersgates:empty" name="other"/></testsuite>')

    def test_native_coverage_cannot_shrink(self):
        base = b'<testsuite><testcase classname="huntersgates:one" name="a"/><testcase classname="huntersgates:two" name="b"/></testsuite>'
        self.assertEqual(trial.compare_native(base, base), 2)
        for bad in (base.replace(b'<testcase classname="huntersgates:two" name="b"/>', b''),
                    base.replace(b'name="b"/>', b'name="b"><skipped/></testcase>'),
                    base.replace(b'name="b"/>', b'name="b"><failure/></testcase>')):
            with self.assertRaises(ValueError):
                trial.compare_native(base, bad)

if __name__ == "__main__":
    unittest.main()
