"""Offline regression tests for the disposable automotive definition builder."""
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import packlib
import stage_global_automotive as automotive


def jar():
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, "w") as archive:
        archive.writestr("test.txt", "fixture only")
    return stream.getvalue()


class AutomotiveCandidateTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        self.source = self.root / "base"
        self.source.mkdir()
        (self.source / "overrides").mkdir()
        self.output = self.root / "candidate"
        self.catalog = packlib.read_json(automotive.CATALOG)
        self.mod = {"name": "Fixture", "projectID": 123, "fileID": 456,
                    "filename": "fixture.jar", "sha256": "0" * 64,
                    "size": 1, "side": "both",
                    "url": "https://edge.forgecdn.net/files/0/456/fixture.jar"}
        self.manifest = {"manifestType": "minecraftModpack", "manifestVersion": 1,
                         "overrides": "overrides", "minecraft": {"version": "1.21.1",
                         "modLoaders": [{"id": "neoforge-21.1.259", "primary": True}]},
                         "files": [{"projectID": 123, "fileID": 456, "required": True}]}
        self.lock = {"schema": 1, "minecraft": "1.21.1", "neoforge": "21.1.259",
                     "mods": [self.mod], "overrides": {}}
        self.save_base()

    def save_base(self):
        packlib.write_json(self.source / "manifest.json", self.manifest)
        packlib.write_json(self.source / "pack.lock.json", self.lock)

    def test_all_and_core(self):
        self.assertEqual(len(automotive.select(self.catalog, "all")), 11)
        self.assertEqual(len(automotive.select(self.catalog, "core")), 9)
        self.assertTrue(all(r["tier"] != "experimental"
                            for r in automotive.select(self.catalog, "core")))

    def test_url_escapes_filename(self):
        self.assertEqual(automotive.cdn_url(self.catalog["packs"][0]),
                         "https://edge.forgecdn.net/files/7926/606/"
                         "Immersive%20Vehicles-1.21.1-24.0.0.jar")

    def test_build_preserves_active_definition(self):
        before = {p: p.read_bytes() for p in self.source.glob("*.json")}
        payload = jar()
        result = automotive.build(self.source, self.output, fetch=lambda _: payload)
        manifest, lock = packlib.validate(self.output)
        self.assertEqual(len(result["packs"]), 11)
        self.assertEqual(len(lock["mods"]), 12)
        self.assertEqual(manifest["files"][0], self.manifest["files"][0])
        self.assertEqual(lock["mods"][0], self.mod)
        for p, data in before.items():
            self.assertEqual(p.read_bytes(), data)
        for mod in lock["mods"][1:]:
            self.assertEqual(mod["sha256"], packlib.digest(payload))
            self.assertEqual(mod["size"], len(payload))
        self.assertEqual(result["status"], "downloaded_not_qualified")

    def test_bad_download_does_not_publish_candidate(self):
        with self.assertRaises(packlib.PackError):
            automotive.build(self.source, self.output, fetch=lambda _: b"not a jar")
        self.assertFalse(self.output.exists())

    def test_conflict_rejected_before_download(self):
        self.mod["projectID"] = self.catalog["packs"][0]["projectID"]
        self.manifest["files"][0]["projectID"] = self.mod["projectID"]
        self.save_base()
        with self.assertRaises(packlib.PackError):
            automotive.build(self.source, self.output,
                             fetch=lambda _: self.fail("unexpected download"))
        self.assertFalse(self.output.exists())

    def test_existing_output_is_not_modified(self):
        self.output.mkdir()
        sentinel = self.output / "sentinel"
        sentinel.write_text("keep")
        with self.assertRaises(packlib.PackError):
            automotive.build(self.source, self.output,
                             fetch=lambda _: self.fail("unexpected download"))
        self.assertEqual(sentinel.read_text(), "keep")

    def test_dependency_order_rejected(self):
        self.catalog["packs"].reverse()
        with self.assertRaises(packlib.PackError):
            automotive.select(self.catalog, "all")


if __name__ == "__main__":
    unittest.main()
