"""Failure controls for Alpha 2 delivery/observation; no Minecraft acceptance.

Synthetic archives, NBT and process observations below exercise checker refusal.
They are never uploaded or reported as actual native gameplay evidence.
"""
from copy import deepcopy
import gzip
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import alpha1_candidate_delivery as alpha1
import alpha2_candidate_delivery as installed
import alpha2_profile as alpha
import compatibility
import packlib
from tests.test_native_parking_commission import nbt

SOURCE = "a" * 40
TREE = "b" * 40
PROCESS_FAILURE = "Dedicated server failed startup or clean shutdown; see logs / crash reports."


def refused_receipt():
    return {"status": "fail", "startup": False, "commands": [], "native_storage_write": False,
            "native_witness_confirmed": False, "native_save_confirmed": False, "exit_code": 1}


def refusal_console(message):
    return ("[12:00:00] [Server thread/ERROR] [minecraft/MinecraftServer]: Encountered an unexpected exception\n"
            + "java.lang.IllegalStateException: " + message + "\n"
            + "\tat com.huntersandgates.release.Alpha1Policy.requireCompatible(Alpha1Policy.java:55)\n")


def marker_bytes(profile=installed.PROFILE, schema=(3, 1), extra=None):
    return nbt({"data": (10, {"schema": schema, "profile": (8, profile), **(extra or {})})})


def saved_files(work):
    for name in compatibility.PERSISTENCE_FILES:
        path = work / compatibility.WORLD_NAME / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(("checker-only saved bytes: " + name).encode())
    (work / compatibility.WORLD_NAME / installed.MARKER).write_bytes(marker_bytes())


class Alpha2CandidateBindingTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="alpha2-candidate-checker-")
        self.addCleanup(temporary.cleanup)
        self.folder = Path(temporary.name).resolve()
        self.manifest, self.lock, self.configs = alpha.definition(ROOT)
        for name, data in {"manifest.json": json.dumps(self.manifest).encode(),
                           "pack.lock.json": json.dumps(self.lock).encode(), **self.configs}.items():
            path = self.folder / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
        stream = io.BytesIO()
        with zipfile.ZipFile(stream, "w") as archive:
            for owner in ("release/Alpha1Profile", "release/Alpha1Policy", "integration/waystones/Alpha1Waystones"):
                archive.writestr("com/huntersandgates/" + owner + ".class", b"checker-only class placeholder")
        self.addon = self.folder / "local-addon" / ("huntersgates-" + installed.VERSION + ".jar")
        self.addon.parent.mkdir()
        self.addon.write_bytes(stream.getvalue())
        self.record = {"schema": 1, "profile": installed.PROFILE, "version": installed.VERSION,
                       "status": "prepared-not-accepted", "publication_allowed": False,
                       "studio_activation_allowed": False, "new_world_only": True,
                       "source_commit": SOURCE, "source_tree": TREE,
                       "definition_sha256": {name: packlib.file_hash(self.folder / name)
                                              for name in ("manifest.json", "pack.lock.json")},
                       "third_party": alpha.runtime_pins(ROOT),
                       "local_addon": {"path": self.addon.relative_to(self.folder).as_posix(),
                                       "sha256": packlib.file_hash(self.addon), "size": self.addon.stat().st_size}}
        self.write_record()

    def write_record(self):
        packlib.write_json(self.folder / "candidate.json", self.record)

    def read(self, sha=None, git=None):
        with patch.object(alpha1.subprocess, "check_output", side_effect=git or [SOURCE, TREE, ""]):
            return installed.read_candidate(ROOT, self.folder, SOURCE, sha)

    def test_alpha1_public_reader_stays_fixed_to_alpha1(self):
        with patch.object(alpha1.subprocess, "check_output") as command:
            with self.assertRaisesRegex(packlib.PackError, "unaccepted Alpha 1"):
                alpha1.read_candidate(ROOT, self.folder, SOURCE)
            command.assert_not_called()

    def test_alpha2_rejects_wrong_profile_version_status_and_source_before_git_or_process(self):
        original = deepcopy(self.record)
        changes = (("profile", "alpha1-awakening-v1"), ("profile", "unknown"), ("version", "0.7.0-alpha.1"),
                   ("status", "accepted"), ("publication_allowed", True), ("studio_activation_allowed", True),
                   ("new_world_only", False), ("source_commit", "c" * 40))
        for key, value in changes:
            with self.subTest(key=key, value=value):
                self.record = {**original, key: value}
                self.write_record()
                with patch.object(alpha1.subprocess, "check_output") as command:
                    with self.assertRaisesRegex(packlib.PackError, "unaccepted Alpha 2"):
                        installed.read_candidate(ROOT, self.folder, SOURCE)
                    command.assert_not_called()

    def test_exact_clean_source_and_tree_are_required(self):
        for answers in (("c" * 40, TREE), (SOURCE, "c" * 40), (SOURCE, TREE, " M changed.java")):
            with self.subTest(answers=answers), self.assertRaises(packlib.PackError):
                self.read(git=list(answers))

    def test_original_bytes_dependencies_configs_and_independent_digest_are_bound(self):
        with patch.object(alpha1.publication, "inspect_jar", return_value={"checked": "provider"}) as inspect:
            candidate = self.read(self.record["local_addon"]["sha256"])
            self.assertEqual(candidate.record["profile"], installed.PROFILE)
            self.assertEqual(len(candidate.record["third_party"]), 24)
            inspect.assert_called_once_with(self.addon.read_bytes(), installed.VERSION, require_provider=True)
        with self.assertRaisesRegex(packlib.PackError, "independently supplied"):
            self.read("f" * 64)
        self.addon.write_bytes(self.addon.read_bytes() + b"changed")
        with self.assertRaisesRegex(packlib.PackError, "size/hash"):
            self.read()

    def test_missing_dependency_or_changed_source_configuration_is_rejected(self):
        original = deepcopy(self.record)
        self.record["third_party"].pop()
        self.write_record()
        with self.assertRaisesRegex(packlib.PackError, "twenty-four"):
            self.read()
        self.record = original
        self.write_record()
        (self.folder / "overrides/config/huntersgates-release.toml").write_text('profile = "legacy"\n')
        with self.assertRaises(packlib.PackError):
            self.read()

    def test_alpha1_payload_entry_point_cannot_relabel_an_alpha2_candidate(self):
        with patch.object(alpha1.publication, "inspect_jar", return_value={}):
            candidate = self.read()
        destination = self.folder / "new-destination"
        destination.mkdir()
        with self.assertRaisesRegex(packlib.PackError, "explicit delivery profile"):
            alpha1.install_payload(candidate, destination, self.folder / "cache")
        self.assertEqual(list(destination.iterdir()), [])


class Alpha2MarkerAndProcessTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="alpha2-process-checker-")
        self.addCleanup(temporary.cleanup)
        self.work = Path(temporary.name).resolve()
        self.output = self.work / "evidence"
        self.output.mkdir()
        self.args = self.work / "unix_args.txt"
        self.args.write_text("checker-only arguments")

    def test_exact_native_marker_types_profile_and_closed_schema(self):
        saved_files(self.work)
        original = installed.profile_marker(self.work)
        self.assertEqual(original["profile"], installed.PROFILE)
        invalid = (marker_bytes(profile="alpha1-awakening-v1"), marker_bytes(profile="unknown"),
                   marker_bytes(schema=(1, 1)), marker_bytes(schema=(3, 2)),
                   marker_bytes(extra={"invented": (1, 1)}), b"not a saved NBT file")
        for value in invalid:
            with self.subTest(value=value):
                (self.work / compatibility.WORLD_NAME / installed.MARKER).write_bytes(value)
                with self.assertRaises((packlib.PackError, ValueError, OSError)):
                    installed.profile_marker(self.work)

    def test_two_processes_keep_original_launcher_world_witness_timeout_and_marker(self):
        calls = []
        def boot(java, argfile, work, output, phase, witness, seconds, receipt, *, saved=None):
            calls.append((java, argfile, work, output, phase, witness, seconds))
            if phase == "initial":
                saved_files(work)
            else:
                self.assertEqual(compatibility.saved_world_snapshot(work), saved)
            receipt.update(phase=phase, status="pass")
        result = {"stages": {}}
        with patch.object(compatibility, "boot_server", side_effect=boot), patch.object(installed, "retained_world", return_value={}):
            installed.qualify_same_profile("java", self.args, self.work, self.output, 600, result)
        self.assertEqual([call[4] for call in calls], ["initial", "reopen"])
        self.assertEqual(calls[0][:4], calls[1][:4])
        self.assertEqual(calls[0][5:], calls[1][5:])
        self.assertEqual(calls[0][6], 600)
        self.assertEqual(result["profile_marker_after_initial_shutdown"], result["profile_marker_after_reopen_shutdown"])

    def test_first_process_failure_cannot_create_a_reopen_pass(self):
        result = {"stages": {}}
        with patch.object(compatibility, "boot_server", side_effect=packlib.PackError("startup failed")) as launch:
            with self.assertRaises(packlib.PackError):
                installed.qualify_same_profile("java", self.args, self.work, self.output, 600, result)
        self.assertEqual(launch.call_count, 1)
        self.assertNotIn("same_profile_reopen", result["stages"])

    def test_changed_marker_bytes_cannot_be_reported_as_same_profile_reopen(self):
        def boot(java, argfile, work, output, phase, witness, seconds, receipt, *, saved=None):
            if phase == "initial":
                saved_files(work)
            else:
                path = work / compatibility.WORLD_NAME / installed.MARKER
                path.write_bytes(gzip.compress(gzip.decompress(path.read_bytes()), mtime=1))
        result = {"stages": {}}
        with patch.object(compatibility, "boot_server", side_effect=boot):
            with self.assertRaisesRegex(packlib.PackError, "marker bytes changed"):
                installed.qualify_same_profile("java", self.args, self.work, self.output, 600, result)
        self.assertNotIn("same_profile_reopen", result["stages"])

    def test_no_eula_or_unbounded_timeout_never_reads_or_launches_candidate(self):
        with patch.object(installed, "read_candidate") as read, patch.object(compatibility, "boot_server") as launch:
            with self.assertRaisesRegex(packlib.PackError, "EULA"):
                installed.run(ROOT, ROOT, ROOT / "not-created", SOURCE)
            for duration in (True, 0, 59, 1201):
                with self.subTest(duration=duration), self.assertRaisesRegex(packlib.PackError, "bounded server pass timeout"):
                    installed.run(ROOT, ROOT, ROOT / "not-created", SOURCE, eula=True, seconds=duration)
            read.assert_not_called()
            launch.assert_not_called()


class Alpha2RefusalOracleTests(unittest.TestCase):
    def test_exact_production_exception_before_startup_is_required(self):
        receipt = refused_receipt()
        console = refusal_console(installed.SAVED_REFUSAL)
        installed.require_refusal(receipt, PROCESS_FAILURE, console, installed.SAVED_REFUSAL)
        mutations = (("startup", True), ("commands", ["list"]), ("native_storage_write", True),
                     ("native_witness_confirmed", True), ("native_save_confirmed", True),
                     ("exit_code", -9), ("exit_code", None), ("status", "pass"))
        for key, value in mutations:
            with self.subTest(key=key), self.assertRaises(packlib.PackError):
                installed.require_refusal({**receipt, key: value}, PROCESS_FAILURE, console, installed.SAVED_REFUSAL)
        for failure in (None, "Server startup / shutdown timed out.", "unrelated loader error"):
            with self.subTest(failure=failure), self.assertRaises(packlib.PackError):
                installed.require_refusal(receipt, failure, console, installed.SAVED_REFUSAL)
        for wrong in (installed.SAVED_REFUSAL, refusal_console(installed.UNKNOWN_REFUSAL),
                      console.replace("com.huntersandgates.release.Alpha1Policy.", "other.Owner.")):
            with self.subTest(console=wrong), self.assertRaises(packlib.PackError):
                installed.require_refusal(receipt, PROCESS_FAILURE, wrong, installed.SAVED_REFUSAL)

    def test_controls_use_independent_copies_and_never_change_original_world(self):
        with tempfile.TemporaryDirectory(prefix="alpha2-copy-checker-") as directory:
            root = Path(directory).resolve()
            work = root / "original"
            work.mkdir()
            output = root / "evidence"
            output.mkdir()
            saved_files(work)
            (work / "config").mkdir()
            (work / installed.CONFIG).write_text('profile = "' + installed.PROFILE + '"\n')
            args = work / "unix_args.txt"
            args.write_text("checker-only arguments")
            (work / "mods").mkdir()
            addon = work / "mods/checker.jar"
            addon.write_bytes(b"checker-only archive")
            original = installed.profile_marker(work)
            visited = []
            result = {"stages": {}, "installed": {"files": {"mods/checker.jar": installed.installed.identity(addon)}}}
            def boot(java, argfile, copied, evidence, phase, witness, seconds, receipt, *, saved=None):
                self.assertNotEqual(copied, work)
                self.assertEqual(installed.profile_marker(copied), original)
                self.assertEqual(seconds, 600)
                configured = installed.tomllib.loads((copied / installed.CONFIG).read_text())["profile"]
                expected = dict((value, message) for _, value, message in installed.REFUSALS)[configured]
                visited.append(copied)
                (evidence / "server-console.log").write_text(refusal_console(expected))
                receipt.update(refused_receipt())
                raise packlib.PackError(PROCESS_FAILURE)
            with patch.object(compatibility, "boot_server", side_effect=boot):
                installed.qualify_refusals("java", args, work, output, 600, result)
            self.assertEqual(len(visited), 3)
            self.assertEqual(len(set(visited)), 3)
            self.assertTrue(all(not copied.exists() for copied in visited))
            self.assertEqual(installed.profile_marker(work), original)
            self.assertTrue(all(row["status"] == "pass" and row["native_process"]["status"] == "fail"
                                for row in result["refusal_controls"]))

    def test_marker_witness_mutation_or_silent_profile_correction_cannot_pass_a_refusal(self):
        for mutation in ("marker", "storage", "profile"):
            with self.subTest(mutation=mutation), tempfile.TemporaryDirectory(prefix="alpha2-refusal-negative-") as directory:
                root = Path(directory).resolve()
                work, output = root / "original", root / "evidence"
                work.mkdir(); output.mkdir()
                saved_files(work)
                (work / "config").mkdir()
                (work / installed.CONFIG).write_text('profile = "' + installed.PROFILE + '"\n')
                args = work / "unix_args.txt"
                args.write_text("checker-only arguments")
                (work / "mods").mkdir()
                archive = work / "mods/checker.jar"
                archive.write_bytes(b"checker-only archive")
                original = installed.profile_marker(work)
                original_world = compatibility.saved_world_snapshot(work)
                result = {"stages": {}, "installed": {"files": {"mods/checker.jar": installed.installed.identity(archive)}}}
                def boot(java, argfile, copied, evidence, phase, witness, seconds, receipt, *, saved=None):
                    (evidence / "server-console.log").write_text(refusal_console(installed.SAVED_REFUSAL))
                    (copied / "crash-reports").mkdir()
                    (copied / "crash-reports/crash-checker-server.txt").write_text("checker-only crash report")
                    receipt.update(refused_receipt())
                    if mutation == "marker":
                        path = copied / compatibility.WORLD_NAME / installed.MARKER
                        path.write_bytes(gzip.compress(gzip.decompress(path.read_bytes()), mtime=1))
                    elif mutation == "storage":
                        (copied / compatibility.WORLD_NAME / installed.COMMAND_STORAGE).write_bytes(b"changed witness bytes")
                    else:
                        (copied / installed.CONFIG).write_text('profile = "legacy"\n')
                    raise packlib.PackError(PROCESS_FAILURE)
                with patch.object(compatibility, "boot_server", side_effect=boot):
                    with self.assertRaisesRegex(packlib.PackError, "marker bytes|witness bytes|silently corrected"):
                        installed.qualify_refusals("java", args, work, output, 600, result)
                self.assertNotIn("refuses_alpha1", result["stages"])
                self.assertEqual(installed.profile_marker(work), original)
                self.assertEqual(compatibility.saved_world_snapshot(work), original_world)
                self.assertTrue((output / "refusal-alpha1/crash-reports/crash-checker-server.txt").is_file())
                self.assertIn("crash-reports/crash-checker-server.txt", result["refusal_controls"][0]["native_logs"])


if __name__ == "__main__":
    unittest.main()
