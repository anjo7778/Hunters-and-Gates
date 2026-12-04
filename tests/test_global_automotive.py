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
import mts_inventory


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


class MtsInventoryTests(unittest.TestCase):
    @staticmethod
    def archive(entries):
        buffer = io.BytesIO()
        with zipfile.ZipFile(buffer, "w") as z:
            for path, value in entries.items():
                z.writestr(path, json.dumps(value))
        return buffer.getvalue()

    def test_classic_layered_and_conditional(self):
        data = self.archive({
            "assets/example/packdefinition.json": {"packID": "example", "fileStructure": 1},
            "assets/example/jsondefs/vehicles/cars/car.json": {},
            "assets/example/other_pack/jsondefs/vehicles/truck.json": {},
            "assets/example/jsondefs/parts/engine.json": {},
            "assets/example/models/item/vehicles/car.json": {},
            "assets/unrelated/jsondefs/vehicles/ignored.json": {},
        })
        report = mts_inventory.inventory(data, "fixture")
        pack = report["packs"][0]
        self.assertEqual(pack["category_counts"], {"parts": 1, "vehicles": 2})
        self.assertEqual(len(pack["vehicle_definition_candidates"]), 2)
        self.assertEqual(sum(v["conditional"] for v in pack["vehicle_definition_candidates"]), 1)
        self.assertFalse(report["issues"])

    def test_modular_excludes_item_models(self):
        data = self.archive({
            "example/packdefinition.json": {"packID": "example", "fileStructure": 2},
            "assets/example/vehicles/sedan.json": {},
            "assets/example/vehicles/sedan_item.json": {},
            "assets/example/models/item/vehicles/sedan.json": {},
        })
        report = mts_inventory.inventory(data, "fixture")
        self.assertEqual(report["packs"][0]["category_counts"], {"vehicles": 1})

    def test_duplicate_master_ids_across_archives(self):
        data = self.archive({"example/packdefinition.json": {"packID": "example"}})
        report = mts_inventory.summarize([
            mts_inventory.inventory(data, "one"),
            mts_inventory.inventory(data, "two"),
        ])
        self.assertEqual(report["duplicate_pack_ids"], [{"pack_id": "example", "sources": ["one", "two"]}])
        self.assertTrue(report["requires_native_review"])

    def test_missing_and_invalid_master_remain_visible(self):
        self.assertEqual(mts_inventory.inventory(jar(), "fixture")["issues"],
                         [{"kind": "no_parsed_content_master"}])
        data = self.archive({"bad/packdefinition.json": {"packID": "../bad"}})
        report = mts_inventory.inventory(data, "fixture")
        self.assertEqual(report["unassigned_master_paths"], ["bad/packdefinition.json"])
        self.assertEqual(report["packs"], [])

    def test_static_inventory_never_claims_runtime_registration(self):
        data = self.archive({
            "example/packdefinition.json": {"packID": "example"},
            "assets/example/jsondefs/vehicles/plane.json": {},
        })
        report = mts_inventory.summarize([mts_inventory.inventory(data, "fixture")])
        self.assertEqual(report["status"], "static_inventory_not_native_registry")
        self.assertEqual(report["vehicle_definition_candidates"], 1)
        self.assertTrue(report["requires_native_review"])


if __name__ == "__main__":
    unittest.main()
