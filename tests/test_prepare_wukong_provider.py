"""Check clean Gradle output creation without sacrificing local-edit custody."""
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import prepare_wukong_provider as provider


class PreparationTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.upstream = self.root / "upstream"
        (self.upstream / ".git").mkdir(parents=True)
        self.output = self.root / ".wukong-port-work"

    def prepare(self):
        def generate(command, **kwargs):
            target = Path(command[-1])
            target.mkdir()
            (target / "Staff.java").write_bytes(b"generated source\n")

        with patch.object(provider, "git", side_effect=[provider.SOURCE, ""]), \
                patch.object(provider.shutil, "which", return_value="node"), \
                patch.object(provider.subprocess, "run", side_effect=generate) as generation:
            provider.prepare(self.root, self.upstream)
            generation.assert_called_once()

    def test_gradle_precreated_empty_directory_is_populated_and_can_be_regenerated(self):
        self.output.mkdir()
        self.prepare()
        expected = {"Staff.java": hashlib.sha256(b"generated source\n").hexdigest()}
        self.assertEqual(json.loads((self.output / ".generated-source-inventory.json").read_text()), expected)
        self.prepare()
        self.assertEqual((self.output / "Staff.java").read_text(), "generated source\n")

    def test_unowned_nonempty_directory_is_preserved(self):
        self.output.mkdir()
        (self.output / "my-work.txt").write_text("keep this")
        with self.assertRaisesRegex(RuntimeError, "not owned"):
            self.prepare()
        self.assertEqual((self.output / "my-work.txt").read_text(), "keep this")

    def test_modified_owned_source_is_preserved(self):
        self.prepare()
        (self.output / "Staff.java").write_text("my local edit")
        with self.assertRaisesRegex(RuntimeError, "local changes"):
            self.prepare()
        self.assertEqual((self.output / "Staff.java").read_text(), "my local edit")

    def test_output_symlink_is_rejected_even_when_target_is_empty_or_missing(self):
        target = self.root / "elsewhere"
        target.mkdir()
        try:
            self.output.symlink_to(target, target_is_directory=True)
        except OSError as error:
            if getattr(error, "winerror", None) == 1314:
                self.skipTest("Windows symlink privilege is unavailable; native loader checks remain required")
            raise
        with self.assertRaisesRegex(RuntimeError, "not owned"):
            self.prepare()
        self.assertEqual(list(target.iterdir()), [])
        target.rmdir()
        with self.assertRaisesRegex(RuntimeError, "not owned"):
            self.prepare()
        self.assertTrue(self.output.is_symlink())


if __name__ == "__main__":
    unittest.main()
