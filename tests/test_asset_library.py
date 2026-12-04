"""Family contribution permission, ownership and actual archive integrity checks."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_asset_library as assets
import family_content


class FamilyAssetLibraryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix="hunters-family-art-")
        self.root = Path(self.temp.name)
        self.runtime = assets.PREFIX + "assets/huntersgates/families/fire/"
        self.source = "asset-library/families/fire/"
        self.record = {
            "id": "fire/test_model", "path": self.runtime + "models/test.json",
            "source": "Reviewed independent example", "source_url": "https://example.org/art/v1",
            "source_path": "models/original.json", "author": "Example author",
            "license": "MIT", "license_verified": True,
            "license_evidence": "https://example.org/art/v1/LICENSE",
            "attribution": "Example author, MIT; retain notice.", "purpose": "Family test model",
            "notice_path": self.runtime + "licenses/Example-MIT.txt",
        }
        self.record["sha256"] = self.write(self.record["path"], b'{"model":"family-owned"}')
        self.record["notice_sha256"] = self.write(self.record["notice_path"], b"MIT License\nCopyright Example author\n")
        self.manifest = {"schema": 1, "assets": [self.record], "first_party_assets": []}
        self.sync()

    def tearDown(self):
        self.temp.cleanup()

    def write(self, path, data):
        target = self.root / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        return hashlib.sha256(data).hexdigest()

    def sync(self, owner="fire"):
        self.write("asset-library/manifest.json", json.dumps(self.manifest).encode())
        self.write("powers/families/fire/assets.json", json.dumps({
            "schema": 1, "family": owner,
            "records": {key: self.manifest[key] for key in ("assets", "first_party_assets")},
            "shared_refs": [],
        }).encode())

    def jar(self, change=None, omit=None):
        target = self.root / "test.jar"
        with zipfile.ZipFile(target, "w") as archive:
            for path in (self.root / assets.PREFIX).rglob("*"):
                if path.is_file():
                    name = path.relative_to(self.root / assets.PREFIX).as_posix()
                    if name != omit:
                        archive.writestr(name, change[1] if change and name == change[0] else path.read_bytes())
        return target

    def test_reviewed_family_import_and_notice_are_packaged_verbatim(self):
        self.assertEqual(assets.verify(self.root, self.jar()), 1)
        self.record["license"] = "CC0-1.0"
        self.sync()
        self.assertEqual(assets.verify(self.root), 1)

    def test_judgment_fragment_provenance_is_exact_and_notice_is_packaged(self):
        shared = json.loads((ROOT / "powers/shared/assets.json").read_text(encoding="utf-8"))
        record = deepcopy(next(item for item in shared["assets"] if item["source"] == assets.FRAGMENT_SOURCE))
        self.write(record["path"], (ROOT / record["path"]).read_bytes())
        notice = "Judgment-Fragment-Original.txt"
        for path in ("asset-library/licenses/" + notice, assets.PREFIX + "META-INF/licenses/" + notice):
            self.write(path, (ROOT / path).read_bytes())
        self.manifest["assets"].append(record)
        self.sync()
        self.assertEqual(assets.verify(self.root, self.jar()), 2)
        with self.assertRaisesRegex(ValueError, "Packaged asset/notice"):
            assets.verify(self.root, self.jar(omit="META-INF/licenses/" + notice))
        # This source admits exactly the reviewed JSON, not neighboring model
        # files or a general exception for artwork with matching bytes.
        record["path"] = assets.PREFIX + "assets/huntersgates/models/item/unreviewed_fragment.json"
        record["sha256"] = self.write(record["path"], (ROOT / next(iter(assets.FRAGMENT_PATHS))).read_bytes())
        self.sync()
        with self.assertRaisesRegex(ValueError, "Unverified redistribution permission"):
            assets.verify(self.root)

    def test_family_source_model_and_hashed_license_evidence_are_admitted(self):
        copy = deepcopy(self.record)
        copy["id"] = "fire/source_model"
        copy["path"] = self.source + "source.obj"
        copy["sha256"] = self.write(copy["path"], b"v 0 0 0\n")
        self.record["evidence_files"] = [{"path": self.source + "attribution.md",
            "sha256": self.write(self.source + "attribution.md", b"Reviewed MIT provenance receipt\n")}]
        self.manifest["assets"].append(copy)
        self.sync()
        self.assertEqual(assets.verify(self.root, self.jar()), 2)
        (self.root / self.record["evidence_files"][0]["path"]).write_text("tampered")
        with self.assertRaisesRegex(ValueError, "evidence integrity"):
            assets.verify(self.root)

    def test_first_party_family_art_requires_identical_source_copy_and_provenance(self):
        record = {"path": self.runtime + "textures/test.png", "source_path": self.source + "original.png",
            "source_commit": "a" * 40, "provenance": "Original project artwork authored for Fire.",
            "purpose": "Family visual"}
        record["sha256"] = self.write(record["path"], b"original-test-art")
        self.write(record["source_path"], b"original-test-art")
        self.manifest["first_party_assets"].append(record)
        self.sync()
        self.assertEqual(assets.verify(self.root, self.jar()), 2)
        (self.root / record["source_path"]).write_text("tampered")
        with self.assertRaisesRegex(ValueError, "First-party asset integrity"):
            assets.verify(self.root)

    def test_unverified_and_unadmitted_licenses_fail_closed(self):
        for key, value in (("license_verified", False), ("license", "CC-BY-4.0")):
            with self.subTest(key=key):
                original = self.record[key]
                self.record[key] = value
                self.sync()
                with self.assertRaisesRegex(ValueError, "Unverified"):
                    assets.verify(self.root)
                self.record[key] = original

    def test_import_requires_permanent_source_and_license_evidence(self):
        for key, value in (("source_url", None), ("license_evidence", "https://example.org/license?token=secret"),
                           ("license_evidence", "https://user:secret@example.org/license")):
            with self.subTest(key=key, value=value):
                original = self.record[key]
                if value is None:
                    del self.record[key]
                else:
                    self.record[key] = value
                self.sync()
                with self.assertRaises(ValueError):
                    assets.verify(self.root)
                self.record[key] = original

    def test_canonical_owner_and_generated_record_must_match(self):
        self.sync(owner="ice")
        with self.assertRaisesRegex(ValueError, "canonical owner"):
            assets.verify(self.root)
        self.sync()
        changed = deepcopy(self.manifest)
        changed["assets"][0]["purpose"] = "Unassembled change"
        self.write("asset-library/manifest.json", json.dumps(changed).encode())
        with self.assertRaisesRegex(ValueError, "canonical owner"):
            assets.verify(self.root)

    def test_notice_and_evidence_cannot_use_another_familys_paths(self):
        self.record["notice_path"] = self.record["notice_path"].replace("/fire/", "/ice/")
        self.sync()
        with self.assertRaisesRegex(ValueError, "owning runtime namespace"):
            assets.verify(self.root)
        self.record["notice_path"] = self.record["notice_path"].replace("/ice/", "/fire/")
        self.record["evidence_files"] = [{"path": "asset-library/families/ice/license.md", "sha256": "a" * 64}]
        self.sync()
        with self.assertRaisesRegex(ValueError, "owning source namespace"):
            assets.verify(self.root)

    def test_first_party_cannot_borrow_another_familys_source(self):
        record = {"path": self.runtime + "textures/test.png", "source_path": "asset-library/families/ice/test.png",
            "source_commit": "a" * 40, "provenance": "Original", "purpose": "Visual", "sha256": "a" * 64}
        self.manifest["first_party_assets"].append(record)
        self.sync()
        with self.assertRaisesRegex(ValueError, "first-party asset path"):
            assets.verify(self.root)

    def test_art_and_local_notice_tampering_fail(self):
        for key in ("path", "notice_path"):
            with self.subTest(key=key):
                target = self.root / self.record[key]
                original = target.read_bytes()
                target.write_bytes(b"tampered")
                with self.assertRaisesRegex(ValueError, "integrity"):
                    assets.verify(self.root)
                target.write_bytes(original)

    def test_actual_archive_requires_family_notice_and_untampered_art(self):
        notice = self.record["notice_path"].removeprefix(assets.PREFIX)
        for change, omit in ((None, notice), ((notice, b"changed license"), None),
                             ((self.record["path"].removeprefix(assets.PREFIX), b"changed art"), None)):
            with self.subTest(change=change, omit=omit), self.assertRaisesRegex(ValueError, "Packaged asset/notice"):
                assets.verify(self.root, self.jar(change=change, omit=omit))

    def test_unrecorded_family_art_or_license_documents_are_rejected(self):
        for path in (self.runtime + "models/unrecorded.json", self.source + "unrecorded.md", self.runtime + "sounds.json"):
            with self.subTest(path=path):
                self.write(path, b"unreviewed")
                with self.assertRaisesRegex(ValueError, "Unrecorded asset"):
                    assets.verify(self.root)
                (self.root / path).unlink()

    def test_family_generator_retains_notice_contract_and_all_legacy_asset_hashes(self):
        complete = self.root / "complete"
        for directory in ("powers", "asset-library", "addon/src/main/resources", "visuals/resourcepack"):
            shutil.copytree(ROOT / directory, complete / directory)
        for family_file in (complete / "powers/families").glob("*/family.json"):
            definition = json.loads(family_file.read_text(encoding="utf-8"))
            for kind in family_content.PROVIDERS:
                if kind in definition:
                    path = "addon/src/" + family_content.SOURCE_SETS[kind] + "/java/" + definition[kind].replace(".", "/") + ".java"
                    target = complete / path
                    target.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copy2(ROOT / path, target)
        original = json.loads((complete / "asset-library/manifest.json").read_text(encoding="utf-8"))
        original_verified_count = assets.verify(complete)
        canonical = complete / "powers/families/fire/assets.json"
        document = json.loads(canonical.read_text(encoding="utf-8"))
        document["records"]["assets"].append(self.record)
        canonical.write_text(json.dumps(document), encoding="utf-8")
        research_path = complete / "powers/families/fire/research.json"
        research_document = json.loads(research_path.read_text(encoding="utf-8"))
        research_document["existing_asset_refs"].append("assets:" + self.record["id"])
        research_document["candidates"].append({
            "id": "reviewed_test_model", "source_type": "online_library",
            "source_url": self.record["source_url"], "author": self.record["author"], "source_version": "v1-exact-fixture",
            "source_files": [self.record["source_path"]], "license": self.record["license"], "license_verified": True,
            "license_evidence": [self.record["license_evidence"]], "decision": "approved",
            "asset_refs": ["assets:" + self.record["id"]], "reason": "Reviewed fixture art with explicit MIT provenance.",
            "comparison": {"online_vs_mod": "Fixture comparison records the reviewed independent source against mod candidates.",
                "visible_improvement": "The selected fixture has the required family silhouette.",
                "technical_suitability": "A finite model is supported by the existing standalone renderer."},
            "rendered_artifacts": []})
        research_path.write_text(json.dumps(research_document), encoding="utf-8")
        for field in ("path", "notice_path"):
            target = complete / self.record[field]
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(self.root / self.record[field], target)
        family_content.generate(complete, write=True)
        self.assertEqual(family_content.generate(complete, check=True)["changed"], [])
        generated = json.loads((complete / "asset-library/manifest.json").read_text(encoding="utf-8"))
        for section in ("assets", "first_party_assets"):
            old = {item["path"]: item["sha256"] for item in original[section]}
            now = {item["path"]: item["sha256"] for item in generated[section]}
            self.assertTrue(old.items() <= now.items())
        self.assertEqual(assets.verify(complete), original_verified_count + 1)


if __name__ == "__main__":
    unittest.main()
