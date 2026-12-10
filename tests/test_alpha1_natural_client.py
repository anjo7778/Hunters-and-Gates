"""Natural-client ownership/source guards, without claiming a Minecraft launch."""
from pathlib import Path
import json
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import alpha1_natural_client as natural
import packlib


class NaturalClientTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="alpha1-natural-test-")
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name).resolve()
        (self.root / ".gitignore").write_text("addon/build/\naddon/.runtime-libs/\n")
        (self.root / "source.txt").write_text("committed development sources\n")
        self.git("init", "-q")
        self.git("add", ".")
        self.commit()
        self.source = self.git("rev-parse", "HEAD")
        self.run = "32ea9c63-0537-4484-8f02-327206c110d7"
        self.directory = self.root / "addon/build/alpha1-natural" / self.run
        self.artifact = self.root / "addon/.runtime-libs/original.jar"
        self.artifact.parent.mkdir(parents=True)
        self.artifact.write_bytes(b"unit-test stand-in for a pinned runtime archive")
        self.pins = [{"filename": self.artifact.name, "size": self.artifact.stat().st_size,
                      "sha256": packlib.file_hash(self.artifact)}]
        self.configs = {"overrides/config/huntersgates-release.toml": b'profile = "alpha1-awakening-v1"\n',
                        "overrides/config/waystones-common.toml": b'[teleports]\nenableCosts = false\n'}
        for index, folder in enumerate(natural.PACK_DIRECTORIES):
            generated = self.root / "addon/build" / folder
            generated.mkdir(parents=True)
            (generated / f"pack-{index}.zip").write_bytes(b"unit-test resource pack bytes")
        for name, value in (("runtime_pins", self.pins), ("definition", ({}, {}, self.configs))):
            mocked = patch.object(natural.alpha, name, return_value=value)
            mocked.start()
            self.addCleanup(mocked.stop)

    def git(self, *arguments):
        return subprocess.check_output(["git", "-C", str(self.root), *arguments], text=True).strip()

    def commit(self):
        self.git("-c", "user.name=Guard Test", "-c", "user.email=guard@example.invalid", "commit", "-qm", "source")

    def prepare(self, *, resume=False, source=None, files=None, profile=None, run=None):
        return natural.prepare(self.root, source or self.source, run or self.run,
                               files if files is not None else [self.artifact.name],
                               profile or natural.RUNTIME_PROFILE, resume=resume)

    def retained(self):
        return {p.relative_to(self.directory).as_posix(): p.read_bytes()
                for p in self.directory.rglob("*") if p.is_file()}

    def test_fresh_session_has_only_reviewed_inputs_and_no_world_or_acceptance(self):
        result = self.prepare()
        marker = json.loads((self.directory / natural.MARKER).read_text())
        self.assertFalse(result["resumed"])
        self.assertFalse(result["natural_survival_accepted"])
        self.assertFalse(marker["packaged_client_qualified"])
        self.assertEqual(marker["source_commit"], self.source)
        self.assertEqual(marker["run"], self.run)
        self.assertFalse((self.directory / "saves").exists())
        self.assertFalse((self.directory / "options.txt").exists())
        self.assertFalse((self.directory / "alpha1-client.marker").exists())

    def test_resume_is_explicit_and_preserves_world_options_logs_and_evidence(self):
        self.prepare()
        for name in ("saves/Manual/level.dat", "options.txt", "logs/latest.log",
                     "alpha1-natural-evidence/observation-first.json"):
            path = self.directory / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(b"owned retained data")
        config = self.directory / "config/waystones-common.toml"
        config.write_text('# Native comments and expanded defaults\n[teleports]\notherDefault = 12\nenableCosts = false\n')
        before = self.retained()
        with self.assertRaisesRegex(packlib.PackError, "explicit resume"):
            self.prepare()
        self.assertTrue(self.prepare(resume=True)["resumed"])
        self.assertEqual(before, self.retained())

    def test_existing_unmarked_folder_is_never_adopted(self):
        self.directory.mkdir(parents=True)
        (self.directory / "original.dat").write_bytes(b"old save")
        before = self.retained()
        with self.assertRaises(packlib.PackError):
            self.prepare(resume=True)
        self.assertEqual(before, self.retained())

    def test_different_committed_source_cannot_resume_same_uuid(self):
        self.prepare()
        before = self.retained()
        (self.root / "source.txt").write_text("new source\n")
        self.git("add", "source.txt")
        self.commit()
        with self.assertRaisesRegex(packlib.PackError, "differs from this checkout"):
            self.prepare(resume=True)
        with self.assertRaisesRegex(packlib.PackError, "Resume marker differs"):
            self.prepare(resume=True, source=self.git("rev-parse", "HEAD"))
        self.assertEqual(before, self.retained())

    def test_dirty_or_unbound_source_fails_before_directory_creation(self):
        for source in ("local", "a" * 39, "A" * 40):
            with self.subTest(source=source), self.assertRaises(packlib.PackError):
                self.prepare(source=source)
        (self.root / "source.txt").write_text("uncommitted diagnostic\n")
        with self.assertRaisesRegex(packlib.PackError, "clean committed source"):
            self.prepare()
        self.assertFalse(self.directory.exists())

    def test_uuid_is_not_an_arbitrary_destination(self):
        for run in ("../old-save", str(self.root), self.run.upper(), "manual", "1-2-3-4-5"):
            with self.subTest(run=run), self.assertRaisesRegex(packlib.PackError, "complete lowercase"):
                self.prepare(run=run)
        self.assertFalse(self.directory.exists())

    def test_changed_runtime_bytes_fail_on_fresh_and_resume(self):
        self.prepare()
        before = self.retained()
        self.artifact.write_bytes(b"changed archive")
        with self.assertRaisesRegex(packlib.PackError, "Changed original runtime pin"):
            self.prepare(resume=True)
        with self.assertRaisesRegex(packlib.PackError, "Changed original runtime pin"):
            self.prepare(run="42ea9c63-0537-4484-8f02-327206c110d7")
        self.assertEqual(before, self.retained())

    def test_missing_extra_duplicate_runtime_or_changed_profile_is_refused(self):
        for files in ([], [self.artifact.name, "transport.jar"], [self.artifact.name, self.artifact.name]):
            with self.subTest(files=files), self.assertRaisesRegex(packlib.PackError, "Selected runtime archives"):
                self.prepare(files=files)
        with self.assertRaisesRegex(packlib.PackError, "unchanged reduced Alpha"):
            self.prepare(profile=natural.RUNTIME_PROFILE.replace("preserve", "builtin"))
        self.assertFalse(self.directory.exists())

    def test_resume_refuses_additional_discoverable_jars_without_touching_session(self):
        self.prepare()
        mods = self.directory / "mods"
        mods.mkdir()
        (mods / "README.txt").write_text("Ordinary notes are not discovered as mods.\n")
        (mods / "archived.jar.disabled").write_bytes(b"not selected by the pinned locator")
        self.prepare(resume=True)
        for name in ("unreviewed.jar", "UNREVIEWED.JAR"):
            with self.subTest(name=name):
                added = mods / name
                added.write_bytes(b"an additional native discovery candidate")
                before = self.retained()
                with self.assertRaisesRegex(packlib.PackError, "Additional JARs"):
                    self.prepare(resume=True)
                self.assertEqual(before, self.retained())
                added.unlink()

    def test_changed_reviewed_policy_is_not_repaired_on_resume(self):
        self.prepare()
        policy = self.directory / "config/huntersgates-release.toml"
        policy.write_text('profile = "legacy"\n')
        before = self.retained()
        with self.assertRaisesRegex(packlib.PackError, "Reviewed Alpha configuration changed"):
            self.prepare(resume=True)
        self.assertEqual(before, self.retained())

    def test_original_resource_pack_and_own_marker_must_match(self):
        self.prepare()
        pack = next((self.directory / "resourcepacks").iterdir())
        pack.write_bytes(b"changed art")
        with self.assertRaisesRegex(packlib.PackError, "Retained Alpha input changed"):
            self.prepare(resume=True)
        pack.write_bytes(b"unit-test resource pack bytes")
        marker = self.directory / natural.MARKER
        document = json.loads(marker.read_text())
        marker.write_text(json.dumps({**document, "natural_survival_accepted": True}))
        before = self.retained()
        with self.assertRaisesRegex(packlib.PackError, "Resume marker differs"):
            self.prepare(resume=True)
        self.assertEqual(before, self.retained())

    def test_linked_save_is_refused_without_touching_its_target(self):
        self.prepare()
        outside = self.root / "outside"
        outside.mkdir()
        original = outside / "level.dat"
        original.write_bytes(b"retained old world")
        # Keep the original bound source clean: ignore the external stand-in.
        with (self.root / ".git/info/exclude").open("a") as exclusions:
            exclusions.write("\noutside/\n")
        try:
            (self.directory / "saves").symlink_to(outside, target_is_directory=True)
        except (OSError, NotImplementedError):
            self.skipTest("Symbolic-link creation is unavailable")
        with self.assertRaisesRegex(packlib.PackError, "Linked files inside"):
            self.prepare(resume=True)
        self.assertEqual(original.read_bytes(), b"retained old world")

    def test_studio_and_old_save_roots_are_refused(self):
        for folder in ("Test Studio", "MTS-Hunters-and-Gates", "saves", "instances", ".minecraft"):
            with self.subTest(folder=folder), self.assertRaisesRegex(packlib.PackError, "old saves, managed launcher"):
                natural.game_directory(self.root / folder, self.run)

    def test_native_currency_expansion_keeps_original_parser_semantics(self):
        name = "config/lightmanscurrency-common.txt"
        original = (ROOT / "addon/currency-config" / name).read_bytes()
        self.configs["overrides/" + name] = original
        self.prepare()
        path = self.directory / name
        path.write_bytes(original + b"\n[native_extra_defaults]\nunused=false\n")
        self.prepare(resume=True)
        path.write_bytes(original.replace(b"canMint=false", b"canMint =false"))
        with self.assertRaisesRegex(packlib.PackError, "Ambiguous native currency"):
            self.prepare(resume=True)


if __name__ == "__main__":
    unittest.main()
