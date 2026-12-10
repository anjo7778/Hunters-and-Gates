"""Failure controls for new-folder candidate tooling; no Minecraft/build acceptance."""
from pathlib import Path
import json
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import alpha1_candidate_delivery as delivery
import alpha1_installed_compatibility as installed
import packlib


class CandidateDestinationTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory(prefix="alpha1-delivery-test-")
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name).resolve()

    def test_exclusive_new_folder_never_merges_or_replaces_existing_content(self):
        target = self.root / "new-client"
        self.assertEqual(delivery.new_directory(target), target)
        original = target / "player-data.dat"
        original.write_bytes(b"original owned bytes")
        with self.assertRaisesRegex(packlib.PackError, "new destination"):
            delivery.new_directory(target)
        self.assertEqual(original.read_bytes(), b"original owned bytes")

    def test_save_studio_and_managed_instance_trees_are_refused_before_creation(self):
        for name in ("saves", ".minecraft", "instances", "Test Studio", "MTS-Hunters-and-Gates"):
            with self.subTest(name=name):
                parent = self.root / name
                parent.mkdir()
                target = parent / "new-empty-folder"
                with self.assertRaisesRegex(packlib.PackError, "save, managed launcher instance or Test Studio"):
                    delivery.new_directory(target)
                self.assertFalse(target.exists())

    def test_linked_parent_cannot_redirect_an_empty_candidate_destination(self):
        original = self.root / "original"
        original.mkdir()
        link = self.root / "link"
        try:
            link.symlink_to(original, target_is_directory=True)
        except (OSError, NotImplementedError):
            self.skipTest("This platform does not grant symbolic-link creation for the negative control")
        with self.assertRaisesRegex(packlib.PackError, "Linked or redirected"):
            delivery.new_directory(link / "new")
        self.assertEqual(list(original.iterdir()), [])

    def test_prepared_source_and_checkout_files_are_never_runtime_destinations(self):
        candidate = self.root / "candidate"
        candidate.mkdir()
        with self.assertRaisesRegex(packlib.PackError, "read-only"):
            delivery.new_directory(candidate / "new", candidate=candidate)
        source = self.root / "checkout"
        source.mkdir()
        with self.assertRaisesRegex(packlib.PackError, "ignored build directory"):
            delivery.new_directory(source / "new", source_root=source)
        build = source / "addon/build"
        build.mkdir(parents=True)
        self.assertEqual(delivery.new_directory(build / "new", source_root=source), build / "new")
        results = source / "test-results"
        results.mkdir()
        with self.assertRaisesRegex(packlib.PackError, "ignored build directory"):
            delivery.new_directory(results / "client", source_root=source)
        self.assertEqual(delivery.new_directory(results / "compatibility", source_root=source, evidence=True),
                         results / "compatibility")

    def test_client_payload_cannot_overwrite_even_an_unrelated_file(self):
        target = self.root / "partial"
        target.mkdir()
        original = target / "options.txt"
        original.write_bytes(b"owned user options")
        with self.assertRaisesRegex(packlib.PackError, "empty destination"):
            delivery.install_payload(None, target, self.root / "cache")
        self.assertEqual(original.read_bytes(), b"owned user options")


class CandidateQualificationRefusalTests(unittest.TestCase):
    def test_no_eula_or_unbounded_timeout_never_reads_or_launches_a_candidate(self):
        with patch.object(delivery, "read_candidate") as read, patch.object(installed.subprocess, "Popen") as launch:
            with self.assertRaisesRegex(packlib.PackError, "EULA"):
                installed.run(ROOT, ROOT, ROOT / "not-created", "a" * 40)
            for duration in (True, 0, 59, 1201):
                with self.subTest(duration=duration), self.assertRaisesRegex(packlib.PackError, "bounded server pass timeout"):
                    installed.run(ROOT, ROOT, ROOT / "not-created", "a" * 40, eula=True, seconds=duration)
            read.assert_not_called()
            launch.assert_not_called()

    def test_wrong_source_or_premature_acceptance_is_rejected_before_any_process(self):
        with tempfile.TemporaryDirectory(prefix="alpha1-record-test-") as directory:
            folder = Path(directory).resolve()
            original = {"schema": 1, "profile": delivery.alpha.PROFILE, "version": delivery.alpha.VERSION,
                        "status": "prepared-not-accepted", "publication_allowed": False,
                        "studio_activation_allowed": False, "new_world_only": True, "source_commit": "a" * 40}
            cases = [("source_commit", "b" * 40), ("publication_allowed", True),
                     ("studio_activation_allowed", True), ("status", "accepted"), ("new_world_only", False)]
            for key, value in cases:
                with self.subTest(key=key):
                    (folder / "candidate.json").write_text(json.dumps({**original, key: value}))
                    with patch.object(delivery.subprocess, "check_output") as command:
                        with self.assertRaisesRegex(packlib.PackError, "exact prepared, unpublished and unaccepted"):
                            delivery.read_candidate(ROOT, folder, "a" * 40)
                        command.assert_not_called()

    def test_archive_verification_rejects_changed_missing_or_extra_bytes(self):
        with tempfile.TemporaryDirectory(prefix="alpha1-archives-test-") as directory:
            root = Path(directory).resolve()
            mods = root / "mods"
            mods.mkdir()
            artifact = mods / "original.jar"
            artifact.write_bytes(b"original inspected build")
            receipt = {"files": {"mods/original.jar": {"size": artifact.stat().st_size,
                                                      "sha256": packlib.file_hash(artifact)}}}
            delivery.verify_archives(root, receipt)
            artifact.write_bytes(b"different build")
            with self.assertRaisesRegex(packlib.PackError, "archive changed"):
                delivery.verify_archives(root, receipt)
            artifact.unlink()
            with self.assertRaisesRegex(packlib.PackError, "exactly its original"):
                delivery.verify_archives(root, receipt)
            artifact.write_bytes(b"original inspected build")
            (mods / "unexpected.jar").write_bytes(b"unreviewed")
            with self.assertRaisesRegex(packlib.PackError, "exactly its original"):
                delivery.verify_archives(root, receipt)


if __name__ == "__main__":
    unittest.main()
