"""Actual isolated installer-file controls with explicitly synthetic JAR bytes.

These are unit regressions, not the Windows published-byte job. Only that job
uses real release/API downloads and a distinct interrupted child process.
"""
from copy import deepcopy
import json
import os
from pathlib import Path
import sys
import unittest
from unittest.mock import patch
import uuid

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT/"tools"))
from tests.test_native_city_definition import DefinitionFixture, GitNetwork, archive
import native_city_definition as definition
import native_city_profile as native
import packlib as pack
import verify_native_city_delivery as delivery


class NativeCityDeliveryTests(DefinitionFixture):
    def setUp(self):
        super().setUp()
        self.downloads = {self.published.pins["first_party"][0]["url"]:self.core_bytes,
                          self.published.pins["city_provider"]["url"]:self.provider_bytes}
        self.runtimes = deepcopy(native.REVIEWED_NATIVE_RUNTIME)
        for pin in self.runtimes:
            data = archive({"META-INF/neoforge.mods.toml":
                f'modLoader="javafml"\n[[mods]]\nmodId="{pin["modId"]}"\nversion="{pin["version"]}"\n'.encode()})
            pin.update(size=len(data), sha256=pack.digest(data))
            self.downloads[pin["url"]] = data
        reviewed = patch.object(native, "REVIEWED_NATIVE_RUNTIME", self.runtimes)
        reviewed.start(); self.addCleanup(reviewed.stop)
        ordinary = json.loads((ROOT/"pack.lock.json").read_bytes())["mods"][0]
        data = archive({"fixture.txt":b"explicit synthetic ordinary dependency"})
        ordinary.update(size=len(data), sha256=pack.digest(data))
        self.downloads[ordinary["url"]] = data
        self.lock = {"schema":4, "profile":native.PROFILE, "definition_path":native.DEFINITION_PATH,
                     "minecraft":"1.21.1", "neoforge":"21.1.259", "mods":[ordinary], "external_runtime":[],
                     **deepcopy(self.published.pins), "native_runtime":self.runtimes,
                     "overrides":{"overrides/config/example.toml":pack.digest(b"fixture=true\n")}}
        manifest = json.loads((ROOT/"manifest.json").read_bytes())
        manifest.update(name=native.NAME, version=definition.VERSION,
                        files=[{"projectID":ordinary["projectID"], "fileID":ordinary["fileID"], "required":True}])
        for name,data in {"manifest.json":definition.encoded(manifest), "pack.lock.json":definition.encoded(self.lock),
                          "overrides/config/example.toml":b"fixture=true\n"}.items():
            pack.atomic(self.source.root/native.DEFINITION_PATH/name, data)
        self.source.commit(); self.commit = self.source.sha
        self.output = self.base/"proof"
        self.root, self.instance = delivery.layout(self.output)
        self.definition = definition.definition(self.root, self.commit, GitNetwork(self.source).fetch)
        self.preserved = delivery.preserved_files(self.output, self.instance)
        for path,data in self.preserved.items():
            pack.atomic(path, data)
        self.provider = self.instance/".minecraft/mods"/self.lock["city_provider"]["filename"]

    def sync(self):
        return pack.sync(self.root, self.definition, self.commit, self.downloads.__getitem__,
                         instance=self.instance, profile=native.PROFILE)

    def test_native_first_install_keeps_every_disposable_neighbor_and_default_profile_guard(self):
        first = self.sync()
        self.assertEqual(first, delivery.check_installed(self.root, self.instance, self.definition, self.commit))
        delivery.check_preserved(self.preserved)
        before = delivery.owner_snapshot(self.instance, first)
        with self.assertRaisesRegex(pack.PackError, "legacy profile"):
            pack.verify_installed(self.root, instance=self.instance)
        self.assertEqual(delivery.owner_snapshot(self.instance, first), before)
        self.assertEqual(first["native_identity"]["profile"], native.PROFILE)
        self.assertFalse((self.root/"prism").exists())

    def test_first_install_rollback_refusal_and_same_release_repair_rollback_are_distinct(self):
        first = self.sync(); original = delivery.owner_snapshot(self.instance, first)
        with self.assertRaisesRegex(pack.PackError, "No earlier installed pack version"):
            pack.rollback(self.root, instance=self.instance, profile=native.PROFILE)
        self.assertEqual(delivery.owner_snapshot(self.instance, first), original)
        self.provider.unlink(); missing = delivery.owner_snapshot(self.instance, first)
        self.assertIn("missing or changed", delivery.require_missing_provider_denial(self.root, self.instance))
        repaired = self.sync()
        self.assertEqual(repaired["commit"], first["commit"])
        self.assertNotEqual(repaired["backup"], first["backup"])
        delivery.check_installed(self.root, self.instance, self.definition, self.commit)
        self.assertEqual(pack.rollback(self.root, instance=self.instance, profile=native.PROFILE), first)
        self.assertEqual(delivery.owner_snapshot(self.instance, first), missing)
        delivery.require_missing_provider_denial(self.root, self.instance)
        self.sync(); delivery.check_installed(self.root, self.instance, self.definition, self.commit)
        delivery.check_preserved(self.preserved)

    def pending(self):
        """Keep a real journal by also interrupting the owner's exception restore.

        The production Windows proof uses os._exit instead. This direct control
        deliberately does not present this exception path as a process cut.
        """
        record = self.sync(); self.provider.unlink()
        before = delivery.owner_snapshot(self.instance, record)
        original, failed = pack.atomic, False
        def fault(path, data):
            nonlocal failed
            if failed:
                raise OSError("Synthetic interruption of exception recovery")
            original(path, data)
            if Path(path) == self.instance/"mmc-pack.json":
                failed = True
                raise OSError("Synthetic direct boundary control")
        with patch.object(pack, "atomic", side_effect=fault), self.assertRaises(OSError):
            self.sync()
        self.assertTrue((self.root/"pending.json").exists())
        return record, before

    def test_original_pending_owner_recovers_real_before_images_and_refuses_changed_backups(self):
        record, before = self.pending()
        pending = pack.read_native_json(self.root/"pending.json")
        tx = self.root/"backups"/pending["backup"]
        self.assertFalse((tx/"complete.json").exists())
        backup = tx/"config/example.toml"; original = backup.read_bytes()
        backup.write_bytes(b"changed after interruption")
        actual = delivery.owner_snapshot(self.instance, record)
        with self.assertRaisesRegex(pack.PackError, "Backup file hash mismatch"):
            pack.recover(self.root, instance=self.instance, profile=native.PROFILE)
        self.assertEqual(delivery.owner_snapshot(self.instance, record), actual)
        backup.write_bytes(original)  # This is a synthetic negative control only.
        with pack.exclusive(self.root):
            pack.recover(self.root, instance=self.instance, profile=native.PROFILE)
        self.assertFalse((self.root/"pending.json").exists())
        self.assertEqual(delivery.owner_snapshot(self.instance, record), before)
        delivery.require_missing_provider_denial(self.root, self.instance)
        self.sync(); delivery.check_installed(self.root, self.instance, self.definition, self.commit)
        delivery.check_preserved(self.preserved)

    def test_cut_protocol_binds_process_exit_original_journal_and_exact_file_state(self):
        record, before = self.pending()
        pending = pack.read_native_json(self.root/"pending.json")
        tx = self.root/"backups"/pending["backup"]
        context = {"run_id":str(uuid.UUID(int=3)), "source":{"commit":self.commit, "tree":self.source.tree, "clean":True},
                   "definition_commit":self.commit, "started_utc":delivery.now()}
        receipt = {"schema":1, "scope":delivery.SCOPE, **context, "process_id":os.getpid()+1,
                   "parent_process_id":os.getpid(), "captured_utc":delivery.now(), "boundary":delivery.CUT_BOUNDARY,
                   "exit_code":delivery.CUT_CODE, "pending_sha256":pack.file_hash(self.root/"pending.json"),
                   "journal_sha256":pack.file_hash(tx/"transaction.json"), "transaction":pending["backup"],
                   "owners":delivery.owner_snapshot(self.instance, record)}
        del receipt["started_utc"]
        path = self.output/"interruption-cut.json"
        pack.write_json(path, receipt)
        self.assertEqual(delivery.validate_cut(self.output, context, os.getpid()+1, delivery.CUT_CODE, self.root, self.instance, record), receipt)
        for key,value in (("process_id", os.getpid()), ("parent_process_id", 1), ("run_id", str(uuid.UUID(int=4))),
                          ("boundary", "synthetic"), ("journal_sha256", "f"*64), ("owners", before),
                          ("captured_utc", "1900-01-01T00:00:00Z"), ("schema", True)):
            changed = deepcopy(receipt); changed[key] = value; pack.write_json(path, changed)
            with self.subTest(key=key), self.assertRaises(pack.PackError):
                delivery.validate_cut(self.output, context, os.getpid()+1, delivery.CUT_CODE, self.root, self.instance, record)
        pack.write_json(path, receipt)
        with self.assertRaises(pack.PackError):
            delivery.validate_cut(self.output, context, os.getpid()+1, 0, self.root, self.instance, record)
        with self.assertRaises(pack.PackError):
            delivery.validate_cut(self.output, context, os.getpid()+2, delivery.CUT_CODE, self.root, self.instance, record)

    def test_cache_repair_cannot_download_or_accept_an_unmanaged_jar(self):
        self.sync(); self.provider.unlink()
        pack.sync(self.root, self.definition, self.commit, delivery.deny_download,
                  instance=self.instance, profile=native.PROFILE)
        bad = self.instance/".minecraft/mods/extra.jar"; bad.write_bytes(b"unmanaged")
        with self.assertRaises(pack.PackError):
            delivery.check_installed(self.root, self.instance, self.definition, self.commit)

    def test_snapshot_and_create_new_evidence_do_not_follow_links_or_replace_records(self):
        target = self.base/"outside"; target.write_bytes(b"outside")
        linked = self.base/"linked"
        try:
            linked.symlink_to(target)
        except OSError:
            self.skipTest("Symbolic links unavailable")
        with self.assertRaises(pack.PackError): delivery.file_identity(linked)
        record = self.output/"one.json"
        delivery.create_json(record, {"one":1})
        before = record.read_bytes()
        with self.assertRaises(FileExistsError): delivery.create_json(record, {"one":2})
        self.assertEqual(record.read_bytes(), before)
        self.assertEqual(target.read_bytes(), b"outside")

    def test_only_actual_original_distribution_bytes_are_recorded(self):
        downloads = delivery.ArtifactDownloads(self.lock, self.output)
        pin = self.lock["mods"][0]
        with patch.object(pack, "download", return_value=self.downloads[pin["url"]]) as actual:
            downloads(pin["url"])
        actual.assert_called_once_with(pin["url"], pin["size"])
        self.assertEqual(downloads.rows[0]["sha256"], pin["sha256"])
        with self.assertRaises(pack.PackError): downloads("https://unapproved.invalid/other.jar")
        with patch.object(pack, "download", return_value=b"wrong"), self.assertRaises(pack.PackError):
            downloads(pin["url"])

    @unittest.skipIf(os.name == "nt", "This control specifically proves non-Windows rejection")
    def test_non_windows_controls_cannot_emit_actual_windows_qualification(self):
        output = self.base/"not-qualified"
        with self.assertRaisesRegex(pack.PackError, "must run on Windows"):
            delivery.run(self.source.root, output, self.source.sha, self.source.sha)
        self.assertFalse(output.exists())


class DeliveryWorkflowTests(unittest.TestCase):
    def test_workflow_requires_committed_profile_and_keeps_original_delivery_workflow(self):
        text = (ROOT/".github/workflows/native-city-delivery.yml").read_text()
        self.assertIn("needs.source.outputs.ready == 'true'", text)
        self.assertIn("windows-latest", text)
        self.assertIn("fetch-depth: 0", text)
        self.assertIn("verify_native_city_delivery.py run", text)
        self.assertIn("native_city_definition.py availability", text)
        pull_paths = text.split("  pull_request:\n", 1)[1].split("  push:\n", 1)[0]
        push_paths = text.split("  push:\n", 1)[1].split("  workflow_dispatch:\n", 1)[0]
        pull = {line.strip() for line in pull_paths.splitlines() if line.lstrip().startswith("- '")}
        push = {line.strip() for line in push_paths.splitlines() if line.lstrip().startswith("- '")}
        self.assertEqual(push, pull)
        self.assertIn("- 'tests/test_city_provider_release.py'", push)
        self.assertEqual(pack.file_hash(ROOT/".github/workflows/delivery-smoke.yml"),
                         "3e9783ef34168c9fbbcda6150c71b03ebb67489cbf2b357b2ae6269453db2e2b")


if __name__ == "__main__":
    unittest.main()
