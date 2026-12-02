from copy import deepcopy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import prepare_tacz_trial as trial


class TaczTrialTests(unittest.TestCase):
    def metadata(self):
        return {"id": trial.VERSION, "project_id": trial.PROJECT,
                "version_number": "1.2.0-hotfix", "version_type": "release",
                "game_versions": ["1.21.1"], "loaders": ["neoforge"],
                "files": [{"primary": True, "filename": trial.FILENAME,
                           "url": trial.ARTIFACT, "size": trial.PINNED_SIZE,
                           "hashes": {"sha512": trial.PINNED_SHA512, "sha1": trial.PINNED_SHA1}}]}

    def test_exact_primary_candidate(self):
        doc = self.metadata()
        doc["files"].append(dict(doc["files"][0], primary=False, filename="sources.jar"))
        self.assertEqual(trial.selected_file(doc), doc["files"][0])

    def test_wrong_version_or_platform_rejected(self):
        for key, value in (("id", "wrong"), ("project_id", "other"),
                           ("version_type", "beta"), ("game_versions", ["1.20.1"]),
                           ("loaders", ["forge"]), ("version_number", "1.2.0")):
            with self.subTest(key=key), self.assertRaises(ValueError):
                trial.selected_file(dict(self.metadata(), **{key: value}))

    def test_wrong_identity_digest_size_and_ambiguous_file_rejected(self):
        for change in ({"url": "https://example.com/a.jar"}, {"filename": "sources.jar"},
                       {"size": trial.MAX_BYTES + 1}, {"size": True},
                       {"primary": False}, {"size": trial.PINNED_SIZE - 1},
                       {"hashes": {"sha512": "a" * 128, "sha1": trial.PINNED_SHA1}},
                       {"hashes": {"sha512": "a" * 128}},
                       {"hashes": {"sha512": "z" * 128, "sha1": "b" * 40}}):
            doc = self.metadata()
            doc["files"][0].update(change)
            with self.subTest(change=change), self.assertRaises(ValueError):
                trial.selected_file(doc)
        doc = self.metadata()
        doc["files"].append(deepcopy(doc["files"][0]))
        with self.assertRaises(ValueError):
            trial.selected_file(doc)
