import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import world_backup as backup


class WorldBackupTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.base = Path(self.tmp.name)
        self.world = self.base / "save"
        self.world.mkdir()
        (self.world / "session.lock").write_bytes(b"lock")
        (self.world / "level.dat").write_bytes(b"world")
        (self.world / "data").mkdir()
        (self.world / "data" / "huntersgates_countries.dat_old").write_bytes(b"recover")
        (self.world / "playerdata").mkdir()
        (self.world / "playerdata" / "actor.dat").write_bytes(b"player")
        (self.world / "empty").mkdir()
        self.target = self.base / "backup"

    def test_whole_world_and_recovery_copy_verified(self):
        record = backup.create(self.world, self.target)
        self.assertEqual(record, backup.verify(self.target))
        self.assertEqual(record, backup.describe(self.world, source=True))
        self.assertFalse((self.target / "world" / "session.lock").exists())
        self.assertTrue((self.target / "world" / "empty").is_dir())
        self.assertEqual((self.world / "session.lock").read_bytes(), b"lock")
        self.assertEqual((self.target / "world/data/huntersgates_countries.dat_old").read_bytes(), b"recover")

    def test_existing_backup_and_nested_destination_not_overwritten(self):
        self.target.mkdir()
        sentinel = self.target / "keep"
        sentinel.write_bytes(b"keep")
        with self.assertRaises(FileExistsError):
            backup.create(self.world, self.target)
        self.assertEqual(sentinel.read_bytes(), b"keep")
        with self.assertRaises(backup.BackupError):
            backup.create(self.world, self.world / "nested")
        self.assertFalse((self.world / "nested").exists())

    def test_tampered_copy_or_manifest_rejected(self):
        backup.create(self.world, self.target)
        (self.target / "world/level.dat").write_bytes(b"altered")
        with self.assertRaises(backup.BackupError):
            backup.verify(self.target)
        (self.target / "world/level.dat").write_bytes(b"world")
        manifest = self.target / "manifest.json"
        record = json.loads(manifest.read_text())
        record["files"]["../../outside"] = {"size": 1, "sha256": "a" * 64}
        manifest.write_text(json.dumps(record))
        with self.assertRaises(backup.BackupError):
            backup.verify(self.target)

    def test_held_session_lock_refuses_backup_in_separate_process(self):
        with backup.world_lock(self.world):
            result = subprocess.run([sys.executable, str(ROOT / "tools/world_backup.py"),
                                     "create", str(self.world), str(self.target)],
                                    capture_output=True, text=True, timeout=15)
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn("session lock unavailable", result.stderr)
        self.assertFalse(self.target.exists())

    def test_source_change_leaves_no_success_manifest(self):
        original = backup.shutil.copy2
        def changed(src, dst):
            result = original(src, dst)
            if src.name == "level.dat":
                src.write_bytes(b"external edit")
            return result
        with patch.object(backup.shutil, "copy2", side_effect=changed):
            with self.assertRaises(backup.BackupError):
                backup.create(self.world, self.target)
        self.assertFalse((self.target / "manifest.json").exists())

    def test_missing_session_lock_never_created(self):
        (self.world / "session.lock").unlink()
        with self.assertRaises(FileNotFoundError):
            backup.create(self.world, self.target)
        self.assertFalse((self.world / "session.lock").exists())
        self.assertFalse(self.target.exists())

    def test_symlink_rejected_without_following_it(self):
        outside = self.base / "outside"
        outside.write_text("untouched")
        try:
            (self.world / "link").symlink_to(outside)
        except (OSError, NotImplementedError):
            self.skipTest("platform cannot create symbolic links")
        with self.assertRaises(backup.BackupError):
            backup.create(self.world, self.target)
        self.assertEqual(outside.read_text(), "untouched")
        self.assertFalse(self.target.exists())


if __name__ == "__main__":
    unittest.main()
