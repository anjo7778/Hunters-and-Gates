"""Input-binding tests in disposable local Git repositories; no Java or native execution."""
from __future__ import annotations

import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import capture_infinite_evolution_checkpoint as capture


class CheckpointInputCaptureTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.repository = Path(self.temporary.name)
        self.command("init", "--quiet")
        self.write(".gitignore", "addon/build/\ntest-results/\n")
        self.write("addon/src/main/java/Observed.java", "// synthetic tracked source binding only\n")
        self.write("tools/input.py", "# synthetic tracked source binding only\n")
        self.write("docs/scope.md", "Documentation is also part of the exact tracked checkout.\n")
        self.write("tests/__init__.py", "")
        self.command("add", ".")
        self.command("-c", "user.name=Checkpoint Fixture", "-c", "user.email=checkpoint@example.invalid",
                     "-c", "commit.gpgsign=false", "commit", "--quiet", "-m", "Synthetic input-binding fixture")
        self.head = self.command("rev-parse", "HEAD").decode().strip()
        for relative in capture.REQUIRED_CLASSES:
            # Only a bounded binary-input fixture, not a claim of executable bytecode.
            self.write(relative, b"\xca\xfe\xba\xbe\0\0\0\x41synthetic-checksum-input")
        for relative in capture.REQUIRED_RESOURCES:
            self.write(relative, "synthetic processed-resource checksum input\n")

    def command(self, *args):
        return subprocess.run(["git", *args], cwd=self.repository, capture_output=True, timeout=10, check=True).stdout

    def write(self, relative, data):
        path = self.repository / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data if isinstance(data, bytes) else data.encode())
        return path

    def snapshot(self):
        record = capture.capture(self.repository, self.head)
        path = self.repository / "test-results/checkpoint-source.json"
        capture.write_new(path, record)
        return path, capture.checksum(path), record

    def test_actual_clean_git_checkout_captures_all_tracked_inputs_and_exact_profile(self):
        _, _, record = self.snapshot()
        self.assertEqual("published_commit", record["source_mode"])
        self.assertEqual(self.head, record["head"])
        self.assertIn("docs/scope.md", record["files"])
        self.assertIn("tests/__init__.py", record["files"])
        self.assertEqual(list(capture.CLASS_ROOTS), record["class_roots"])
        self.assertIn("gameTest-pack-no-cities-no-transport-society-no-tacz", record["class_roots"][1])

    def test_unchanged_inputs_pass_without_claiming_native_success(self):
        path, checksum, _ = self.snapshot()
        result = capture.verify_unchanged(self.repository, self.head, path, checksum)
        self.assertEqual("PASS", result["result"])
        self.assertEqual({"source": [], "compiled": [], "resources": []}, result["changed"])
        self.assertIn("does not replace actual native XML", result["limit"])

    def test_different_published_sha_is_rejected(self):
        with self.assertRaisesRegex(ValueError, "checkout HEAD"):
            capture.capture(self.repository, "0" * 40)

    def test_dirty_tracked_source_is_rejected(self):
        self.write("addon/src/main/java/Observed.java", "changed before capture")
        with self.assertRaisesRegex(ValueError, "Git source binding rejected"):
            capture.capture(self.repository, self.head)

    def test_staged_source_change_is_rejected(self):
        self.write("tools/input.py", "changed in the index")
        self.command("add", "tools/input.py")
        with self.assertRaises(ValueError):
            capture.capture(self.repository, self.head)

    def test_dirty_gitignore_cannot_hide_untracked_sources(self):
        self.write(".gitignore", "addon/\ntest-results/\n")
        self.write("addon/src/main/java/Hidden.java", "untracked source")
        with self.assertRaises(ValueError):
            capture.capture(self.repository, self.head)

    def test_untracked_source_or_acceptance_inputs_are_rejected(self):
        self.write("tools/untracked.py", "untracked fixture code")
        with self.assertRaisesRegex(ValueError, "Untracked source"):
            capture.capture(self.repository, self.head)

    def test_ignored_test_outputs_do_not_become_source_inputs(self):
        self.write("test-results/previous.log", "ignored observation")
        _, _, record = self.snapshot()
        self.assertNotIn("test-results/previous.log", record["files"])

    def test_empty_processed_resource_is_bound(self):
        relative = capture.RESOURCE_ROOTS[0] + "/empty-resource"
        self.write(relative, "")
        _, _, record = self.snapshot()
        self.assertEqual(capture.checksum(self.repository / relative), record["processed_resources"][relative])

    def test_generic_game_test_directory_cannot_replace_actual_selected_profile(self):
        selected = self.repository / capture.CLASS_ROOTS[1]
        selected.rename(self.repository / "addon/build/classes/java/gameTest")
        with self.assertRaisesRegex(ValueError, "Selected compiled output directory"):
            capture.capture(self.repository, self.head)

    def test_compiled_source_change_is_detected_after_runtime(self):
        path, checksum, _ = self.snapshot()
        self.write(capture.REQUIRED_CLASSES[0], b"\xca\xfe\xba\xbechanged-after-capture")
        result = capture.verify_unchanged(self.repository, self.head, path, checksum)
        self.assertEqual("FAIL", result["result"])
        self.assertEqual([capture.REQUIRED_CLASSES[0]], [row["path"] for row in result["changed"]["compiled"]])

    def test_added_class_is_not_silently_omitted_from_post_runtime_inventory(self):
        path, checksum, _ = self.snapshot()
        relative = capture.CLASS_ROOTS[1] + "/NewlyGenerated.class"
        self.write(relative, b"\xca\xfe\xba\xbeadditional-class-input")
        result = capture.verify_unchanged(self.repository, self.head, path, checksum)
        self.assertEqual("FAIL", result["result"])
        self.assertIsNone(result["changed"]["compiled"][0]["before"])

    def test_removed_required_class_is_rejected(self):
        path, checksum, _ = self.snapshot()
        (self.repository / capture.REQUIRED_CLASSES[0]).unlink()
        with self.assertRaises(ValueError):
            capture.verify_unchanged(self.repository, self.head, path, checksum)

    def test_resource_change_is_detected_after_runtime(self):
        path, checksum, _ = self.snapshot()
        self.write(capture.REQUIRED_RESOURCES[0], "modified processed native registration")
        result = capture.verify_unchanged(self.repository, self.head, path, checksum)
        self.assertEqual("FAIL", result["result"])
        self.assertEqual(capture.REQUIRED_RESOURCES[0], result["changed"]["resources"][0]["path"])

    def test_source_change_after_capture_is_rejected(self):
        path, checksum, _ = self.snapshot()
        self.write("docs/scope.md", "changed tracked source description")
        with self.assertRaises(ValueError):
            capture.verify_unchanged(self.repository, self.head, path, checksum)

    def test_non_class_payload_cannot_impersonate_a_compiled_input(self):
        self.write(capture.REQUIRED_CLASSES[0], b"not-a-class-file")
        with self.assertRaisesRegex(ValueError, "not an actual JVM class"):
            capture.capture(self.repository, self.head)

    def test_linked_compiled_file_is_rejected(self):
        path = self.repository / capture.REQUIRED_CLASSES[0]
        path.unlink()
        path.symlink_to(self.repository / capture.REQUIRED_CLASSES[1])
        with self.assertRaisesRegex(ValueError, "linked input"):
            capture.capture(self.repository, self.head)

    def test_captured_manifest_cannot_be_rewritten_to_match_changed_inputs(self):
        path, checksum, record = self.snapshot()
        record["captured_unix_ns"] += 1
        path.write_text(json.dumps(record))
        with self.assertRaisesRegex(ValueError, "manifest changed"):
            capture.verify_unchanged(self.repository, self.head, path, checksum)

    def test_manifest_cannot_substitute_another_output_profile(self):
        path, _, record = self.snapshot()
        record["class_roots"][1] = "addon/build/classes/java/gameTest"
        path.write_text(json.dumps(record))
        with self.assertRaisesRegex(ValueError, "selected input roots"):
            capture.verify_unchanged(self.repository, self.head, path, capture.checksum(path))

    def test_manifest_cannot_traverse_to_a_different_source(self):
        path, _, record = self.snapshot()
        record["files"]["../outside.java"] = "0" * 64
        path.write_text(json.dumps(record))
        with self.assertRaisesRegex(ValueError, "Malformed captured"):
            capture.verify_unchanged(self.repository, self.head, path, capture.checksum(path))

    def test_capture_never_overwrites_earlier_original_manifest(self):
        path, checksum, record = self.snapshot()
        with self.assertRaises(FileExistsError):
            capture.write_new(path, record)
        self.assertEqual(checksum, capture.checksum(path))

    def test_unknown_manifest_schema_is_rejected(self):
        path, _, record = self.snapshot()
        record["schema"] = 2
        path.write_text(json.dumps(record))
        with self.assertRaises(ValueError):
            capture.read_manifest(path)

    def transport_inputs(self):
        roots, required = capture.class_inputs(capture.TRANSPORT_PROFILE)
        for relative in required:
            self.write(relative, b"\xca\xfe\xba\xbe\0\0\0\x41synthetic-transport-checksum-input")
        return roots, required

    def test_transport_profile_binds_its_actual_city_and_vehicle_outputs(self):
        roots, required = self.transport_inputs()
        record = capture.capture(self.repository, self.head, capture.TRANSPORT_PROFILE)
        self.assertEqual(capture.TRANSPORT_PROFILE, record["runtime_profile"])
        self.assertEqual(list(roots), record["class_roots"])
        self.assertTrue(set(required) <= record["compiled_files"].keys())
        self.assertFalse(any(path.startswith(capture.CLASS_ROOTS[1] + "/") for path in record["compiled_files"]))
        path = self.repository / "test-results/transport-source.json"
        capture.write_new(path, record)
        result = capture.verify_unchanged(self.repository, self.head, path, capture.checksum(path), capture.TRANSPORT_PROFILE)
        self.assertEqual("PASS", result["result"])

    def test_transport_profile_cannot_reuse_only_default_compilation(self):
        with self.assertRaisesRegex(ValueError, "Selected compiled output directory"):
            capture.capture(self.repository, self.head, capture.TRANSPORT_PROFILE)

    def test_transport_native_holder_is_required_even_when_other_classes_exist(self):
        _, required = self.transport_inputs()
        holder = next(path for path in required if path.endswith("/NativeTransportCalendarGameTests.class"))
        (self.repository / holder).unlink()
        with self.assertRaisesRegex(ValueError, "outputs are incomplete"):
            capture.capture(self.repository, self.head, capture.TRANSPORT_PROFILE)

    def test_transport_manifest_cannot_change_the_independently_selected_default_profile(self):
        self.transport_inputs()
        record = capture.capture(self.repository, self.head, capture.TRANSPORT_PROFILE)
        path = self.repository / "test-results/transport-source.json"
        capture.write_new(path, record)
        with self.assertRaisesRegex(ValueError, "profile or schema"):
            capture.verify_unchanged(self.repository, self.head, path, capture.checksum(path))

    def test_transport_class_change_after_capture_is_detected(self):
        _, required = self.transport_inputs()
        record = capture.capture(self.repository, self.head, capture.TRANSPORT_PROFILE)
        path = self.repository / "test-results/transport-source.json"
        capture.write_new(path, record)
        holder = next(item for item in required if item.endswith("/NativeTransportCalendarGameTests.class"))
        self.write(holder, b"\xca\xfe\xba\xbechanged-transport-holder")
        result = capture.verify_unchanged(self.repository, self.head, path, capture.checksum(path), capture.TRANSPORT_PROFILE)
        self.assertEqual("FAIL", result["result"])
        self.assertEqual([holder], [row["path"] for row in result["changed"]["compiled"]])

    def test_unknown_profile_cannot_select_arbitrary_output_roots(self):
        with self.assertRaisesRegex(ValueError, "Unsupported compiled runtime profile"):
            capture.capture(self.repository, self.head, "pack-arbitrary")


if __name__ == "__main__":
    unittest.main()
