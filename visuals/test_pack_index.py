"""Generated pack indexing must not activate packs or hide collisions."""
import json
import stat
import tempfile
import unittest
import warnings
import zipfile
from pathlib import Path

import index_packs as bundle


class PackIndexTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.folder = Path(self.temp.name)
        self.scope = bundle.PROFILES["core"]
        for i, (name, namespaces) in enumerate(self.scope.items()):
            self.make_zip(name, [("assets/" + namespaces[0] + "/textures/block/test_" + str(i) + ".png", b"original")])

    def make_zip(self, name, resources, metadata=None):
        metadata = {"pack": {"pack_format": 34, "description": name}} if metadata is None else metadata
        with zipfile.ZipFile(self.folder / name, "w") as archive:
            archive.writestr("pack.mcmeta", json.dumps(metadata))
            archive.writestr("pack.png", b"fixture-icon")
            for path, data in resources:
                archive.writestr(path, data)

    def test_deterministic_and_opt_in(self):
        options = self.folder / "options.txt"
        options.write_bytes(b"user settings")
        first = bundle.write_index(self.folder, "core").read_bytes()
        second = bundle.write_index(self.folder, "core").read_bytes()
        self.assertEqual(first, second)
        result = json.loads(first)
        self.assertEqual(result["resource_count"], 4)
        self.assertEqual([p["filename"] for p in result["packs"]], list(self.scope))
        for pack in result["packs"]:
            raw = (self.folder / pack["filename"]).read_bytes()
            self.assertEqual(pack["sha256"], bundle.digest(raw))
            self.assertEqual(pack["size"], len(raw))
            self.assertTrue(pack["optional"])
            self.assertFalse(pack["default_enabled"])
        self.assertEqual(options.read_bytes(), b"user settings")

    def test_all_nine_members(self):
        for i, (name, namespaces) in enumerate(bundle.COMPAT.items()):
            self.make_zip(name, [("assets/" + namespaces[0] + "/textures/test_" + str(i) + ".png", b"original")])
        result = bundle.index(self.folder, "full")
        self.assertEqual(len(result["packs"]), 9)
        self.assertEqual(result["resource_count"], 9)
        with self.assertRaisesRegex(ValueError, "bundle membership"):
            bundle.index(self.folder, "core")

    def test_missing_and_stale_zip_rejected(self):
        with self.assertRaisesRegex(ValueError, "bundle membership"):
            bundle.index(self.folder, "full")
        (self.folder / "HG-Old.zip").write_bytes(b"old")
        with self.assertRaisesRegex(ValueError, "bundle membership"):
            bundle.index(self.folder, "core")
        (self.folder / "HG-Old.zip").unlink()
        (self.folder / "HG-City-Roads.zip").unlink()
        with self.assertRaisesRegex(ValueError, "bundle membership"):
            bundle.index(self.folder, "core")

    def test_collision_never_replaces_last_valid_index(self):
        before = bundle.write_index(self.folder, "core").read_bytes()
        shared = "assets/minecraft/textures/block/test_1.png"
        self.make_zip("HG-City-Roads.zip", [(shared, b"original")])
        with self.assertRaisesRegex(ValueError, "Resource collision"):
            bundle.write_index(self.folder, "core")
        self.assertEqual((self.folder / bundle.INDEX_NAME).read_bytes(), before)

    def test_invalid_member_and_namespace(self):
        for member in ("../bad.png", "assets/minecraft/../bad.png",
                       "assets/minecraft/textures//bad.png",
                       "assets/minecraft/textures/UPPER.png",
                       "assets/wom/textures/bad.png", "data/minecraft/foo.json",
                       "random.jar", "assets/minecraft/textures/a.png.mcmeta"):
            with self.subTest(member=member):
                self.make_zip("HG-City-Roads.zip", [(member, b"test")])
                with self.assertRaises(ValueError):
                    bundle.index(self.folder, "core")

    def test_metadata_and_duplicate_rejected(self):
        name = "HG-City-Roads.zip"
        path = "assets/minecraft/textures/test.png"
        self.make_zip(name, [(path, b"test")],
                      {"pack": {"pack_format": 35, "description": "wrong version"}})
        with self.assertRaisesRegex(ValueError, "pack format"):
            bundle.index(self.folder, "core")
        self.make_zip(name, [(path, b"test")],
                      {"pack": {"pack_format": 34, "description": "filter"}, "filter": {}})
        with self.assertRaisesRegex(ValueError, "metadata fields"):
            bundle.index(self.folder, "core")
        with warnings.catch_warnings():
            warnings.simplefilter("ignore", UserWarning)
            self.make_zip(name, [(path, b"one"), (path, b"two")])
        with self.assertRaisesRegex(ValueError, "Duplicate ZIP member"):
            bundle.index(self.folder, "core")

    def test_symlink_entries_and_size_rejected(self):
        name = "HG-City-Roads.zip"
        path = "assets/minecraft/textures/test.png"
        link = zipfile.ZipInfo(path)
        link.create_system = 3
        link.external_attr = (stat.S_IFLNK | 0o777) << 16
        self.make_zip(name, [(link, b"link")])
        with self.assertRaisesRegex(ValueError, "Non-regular"):
            bundle.index(self.folder, "core")
        self.make_zip(name, [(path, b"")])
        with self.assertRaisesRegex(ValueError, "resource size"):
            bundle.index(self.folder, "core")


if __name__ == "__main__":
    unittest.main()
