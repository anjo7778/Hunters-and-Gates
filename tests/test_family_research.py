"""Research ownership, truthful status and permission admission regressions."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import family_research as research


class FamilyResearchTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix="hg-research-")
        self.root = Path(self.temp.name)
        self.write("powers/baseline.json", {"schema": 1, "families": ["ice", "fire"]})
        self.manifest = {"schema": 1, "assets": [], "first_party_assets": []}
        self.documents = {}
        for family in ("fire", "ice"):
            path = "addon/src/main/resources/assets/huntersgates/families/" + family + "/model.json"
            data = ("original imported fixture " + family).encode()
            target = self.root / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
            item = {"id": family + "/model", "path": path, "sha256": hashlib.sha256(data).hexdigest(),
                "source_url": "https://example.org/art/v1", "license_evidence": "https://example.org/art/v1/LICENSE",
                "source_path": "original/model.json", "author": "Example creator", "attribution": "MIT, retain notice",
                "license": "MIT", "license_verified": True}
            self.manifest["assets"].append(item)
            self.write("powers/families/" + family + "/assets.json", {
                "schema": 1, "family": family, "records": {"assets": [item], "first_party_assets": []}, "shared_refs": []})
            self.documents[family] = research.initial_record(family, ["assets:" + family + "/model"])
        self.sync()

    def tearDown(self):
        self.temp.cleanup()

    def write(self, relative, value):
        target = self.root / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(research.encode(value))

    def sync(self):
        self.write("asset-library/manifest.json", self.manifest)
        for family, document in self.documents.items():
            self.write("powers/families/" + family + "/research.json", document)

    def assemble(self):
        self.sync()
        return research.assemble(self.root)

    def candidate(self, **changes):
        result = {"id": "selected_model", "source_type": "minecraft_mod",
            "source_url": "https://example.org/art/v1", "author": "Example creator", "source_version": "v1.0-exact",
            "source_files": ["original/model.json"], "license": "MIT", "license_verified": True,
            "license_evidence": ["https://example.org/art/v1/LICENSE"], "decision": "approved",
            "asset_refs": ["assets:fire/model"], "reason": "Reviewed MIT model is suitable for this family.",
            "comparison": {"online_vs_mod": "Mod model preserves the intended silhouette; available online candidates offer no demonstrated improvement.",
                "visible_improvement": "", "technical_suitability": "Finite low-poly mesh fits the native scale and shared renderer."},
            "rendered_artifacts": []}
        result.update(changes)
        return result

    def select(self, **changes):
        self.documents["fire"]["candidates"] = [self.candidate(**changes)]
        self.documents["fire"]["status"] = "reviewed"

    def test_current_74_family_records_are_schema_valid_and_read_without_mutation(self):
        paths = list((ROOT / "powers/families").glob("*/research.json"))
        before = {path: path.read_bytes() for path in paths}
        value = research.assemble(ROOT)
        self.assertEqual(len(value["families"]), 74)
        self.assertEqual({item['family'] for item in value['families']},set(research.load(ROOT/'powers/baseline.json')['families']))
        self.assertEqual(before, {path: path.read_bytes() for path in paths})

    def test_only_reviewed_project_original_assets_keep_existing_research_provenance(self):
        manifest = research.load(ROOT / "asset-library/manifest.json")
        index = research.asset_index(manifest)
        originals = [key for key, (_, record) in index.items() if record.get("license") == "PROJECT-ORIGINAL"]
        self.assertEqual(set(originals), {
            "assets:huntersgates/gui/civic_detail.png",
            "assets:huntersgates/gui/civic_panorama.png",
            "assets:huntersgates/gui/civic_theme.png",
            "assets:huntersgates/lang/en_us.json",
            "assets:huntersgates/modern/city_car.json",
            "assets:huntersgates/modern/city_taxi.json",
            "assets:huntersgates/modern/city_bus.json",
            "assets:huntersgates/modern/ambulance.json",
            "assets:huntersgates/modern/delivery_van.json",
            "assets:huntersgates/modern/freight_truck.json",
            "assets:huntersgates/modern/city_palette.png",
            "assets:huntersgates/modern/ambulance_siren.ogg",
            "assets:huntersgates/phone/smartphone.json",
            "assets:huntersgates/phone/hunter_license.json",
            "assets:huntersgates/phone/passport.json",
            "assets:huntersgates/phone/bank_card.json",
            "assets:huntersgates/phone/vehicle_key.json",
            "assets:huntersgates/phone/smartwatch.json",
            "assets:huntersgates/phone/hunter_scanner.json",
            "assets:huntersgates/phone/gate_detector.json",
            "assets:huntersgates/phone/device_palette.png",
            "assets:huntersgates/immersion/textures/item/hunter_license.png",
            "assets:huntersgates/immersion/models/item/gate_scanner.json",
            "assets:huntersgates/immersion/textures/item/gate_scanner.png",
            "assets:huntersgates/immersion/models/item/slumber_elixir.json",
            "assets:huntersgates/immersion/textures/item/slumber_elixir.png",
            "assets:huntersgates/immersion/models/item/advanced_gate_scanner.json",
            "assets:huntersgates/immersion/textures/item/advanced_gate_scanner.png",
            "assets:huntersgates/immersion/sounds/emergency/gate_warning.ogg",
            "assets:typography/inter/provider",
            "assets:typography/orbitron/provider",
            "assets:typography/rajdhani/provider",
            "assets:huntersgates/modern/city_car.json",
            "assets:huntersgates/modern/city_taxi.json",
            "assets:huntersgates/modern/city_bus.json",
            "assets:huntersgates/modern/ambulance.json",
            "assets:huntersgates/modern/delivery_van.json",
            "assets:huntersgates/modern/freight_truck.json",
            "assets:huntersgates/modern/city_palette.png",
            "assets:huntersgates/phone/hunter_license.json",
            "assets:huntersgates/phone/passport.json",
            "assets:huntersgates/phone/bank_card.json",
            "assets:huntersgates/phone/vehicle_key.json",
            "assets:huntersgates/phone/smartwatch.json",
            "assets:huntersgates/phone/hunter_scanner.json",
            "assets:huntersgates/phone/gate_detector.json",
            "assets:huntersgates/modern/ambulance_siren.ogg",
            "assets:huntersgates/phone/device_palette.png",
            "assets:huntersgates/immersion/textures/item/hunter_license.png",
            "assets:huntersgates/immersion/models/item/gate_scanner.json",
            "assets:huntersgates/immersion/textures/item/gate_scanner.png",
            "assets:huntersgates/immersion/models/item/slumber_elixir.json",
            "assets:huntersgates/immersion/textures/item/slumber_elixir.png",
            "assets:huntersgates/immersion/models/item/advanced_gate_scanner.json",
            "assets:huntersgates/immersion/textures/item/advanced_gate_scanner.png",
            "assets:huntersgates/immersion/sounds/emergency/gate_warning.ogg",
        })
        for key in originals:
            self.assertEqual(research.verified_asset(ROOT, key, index)[1]["license"], "PROJECT-ORIGINAL")
        forged = self.manifest["assets"][0]
        forged.update(license="PROJECT-ORIGINAL", source="Hunters & Gates original civic concept")
        with self.assertRaisesRegex(research.ResearchError, "Unverified research asset permission"):
            self.assemble()

    def test_initial_scaffold_factory_is_honestly_pending_without_freezing_lane_progress(self):
        families=research.load(ROOT/'powers/baseline.json')['families']
        records=[research.initial_record(family,[]) for family in families]
        self.assertEqual(len(records),74)
        self.assertTrue(all(item['status']=='pending' and not item['candidates'] and item['gaps'] for item in records))
        # A worker may legitimately progress its record; assembled fixture data
        # is validated by permission/schema rules, not by its initial status.
        self.select()
        self.assertEqual(next(item for item in self.assemble()['families'] if item['family']=='fire')['status'],'reviewed')

    def test_aggregate_is_deterministic_and_accepts_generated_manifest_in_memory(self):
        first = research.encode(self.assemble())
        self.assertEqual(first, research.encode(research.assemble(self.root, deepcopy(self.manifest))))
        value = research.assemble(self.root)
        value["historical_exclusions"][0]["reason"] = "caller mutation"
        self.assertEqual(first, research.encode(research.assemble(self.root)))
        self.assertEqual([item["family"] for item in value["families"]], ["fire", "ice"])

    def test_verified_asset_hash_cache_is_local_to_one_assembly(self):
        path = self.root / "powers/families/ice/assets.json"
        canonical = json.loads(path.read_text())
        canonical["shared_refs"].append("assets:fire/model")
        self.write(path.relative_to(self.root), canonical)
        self.documents["ice"]["existing_asset_refs"].append("assets:fire/model")
        self.sync()
        original = Path.read_bytes
        counts = {}
        paths = {self.root / item["path"] for item in self.manifest["assets"]}
        def counted(path):
            if path in paths:
                counts[path] = counts.get(path, 0) + 1
            return original(path)
        with patch.object(Path, "read_bytes", counted):
            research.assemble(self.root)
        self.assertEqual(set(counts.values()), {1})
        self.assertEqual(len(counts), 2)
        (self.root / self.manifest["assets"][0]["path"]).write_bytes(b"changed after previous assembly")
        with self.assertRaisesRegex(research.ResearchError, "integrity"):
            research.assemble(self.root)

    def test_scaffold_only_creates_missing_records_without_replacing_work(self):
        self.documents["ice"]["status"] = "in_progress"
        self.sync()
        path = self.root / "powers/families/fire/research.json"
        path.unlink()
        self.assertEqual(research.scaffold(self.root), ["fire"])
        self.assertEqual(research.scaffold(self.root), [])
        result = research.assemble(self.root)
        self.assertEqual(result["families"][0]["status"], "pending")
        self.assertEqual(result["families"][1]["status"], "in_progress")

    def test_cross_family_envelope_and_missing_fragment_fail(self):
        self.documents["fire"]["family"] = "ice"
        with self.assertRaisesRegex(research.ResearchError, "Cross-family"):
            self.assemble()
        self.documents["fire"]["family"] = "fire"
        self.sync()
        (self.root / "powers/families/fire/research.json").unlink()
        with self.assertRaisesRegex(research.ResearchError, "Missing family research"):
            research.assemble(self.root)

    def test_duplicate_json_keys_and_candidate_ids_are_rejected(self):
        self.sync()
        path = self.root / "powers/families/fire/research.json"
        path.write_text(path.read_text().replace('"schema": 1', '"schema": 1, "schema": 1'))
        with self.assertRaisesRegex(research.ResearchError, "Duplicate research JSON"):
            research.assemble(self.root)
        self.documents["fire"]["candidates"] = [self.candidate(), self.candidate()]
        with self.assertRaisesRegex(research.ResearchError, "candidate ID"):
            self.assemble()

    def test_missing_preserved_refs_and_unknown_manifest_refs_fail(self):
        self.documents["fire"]["existing_asset_refs"] = []
        with self.assertRaisesRegex(research.ResearchError, "Missing preserved"):
            self.assemble()
        self.documents["fire"]["existing_asset_refs"] = ["assets:fire/model"]
        self.manifest["assets"].pop(0)
        with self.assertRaisesRegex(research.ResearchError, "Missing verified manifest"):
            self.assemble()

    def test_cross_family_selection_cannot_borrow_unreferenced_assets(self):
        self.select(asset_refs=["assets:ice/model"])
        with self.assertRaisesRegex(research.ResearchError, "Cross-family selected"):
            self.assemble()

    def test_reviewed_empty_or_only_rejected_research_is_inconsistent(self):
        self.documents["fire"]["status"] = "reviewed"
        with self.assertRaisesRegex(research.ResearchError, "documented selection"):
            self.assemble()
        self.documents["fire"]["candidates"] = [self.candidate(decision="rejected", asset_refs=[])]
        with self.assertRaisesRegex(research.ResearchError, "documented selection"):
            self.assemble()

    def test_approved_selection_requires_verified_candidate_and_manifest_permission(self):
        for changes in ({"license_verified": False}, {"license": "CC-BY-4.0"}, {"license_evidence": []}):
            with self.subTest(changes=changes):
                self.select(**changes)
                with self.assertRaisesRegex(research.ResearchError, "Unverified approved"):
                    self.assemble()
        self.select()
        self.manifest["assets"][0]["license_verified"] = False
        with self.assertRaisesRegex(research.ResearchError, "Unverified research asset"):
            self.assemble()

    def test_approved_selection_requires_exact_version_files_and_references(self):
        for changes in ({"source_version": None}, {"source_files": []}, {"asset_refs": []}):
            with self.subTest(changes=changes):
                self.select(**changes)
                with self.assertRaisesRegex(research.ResearchError, "exact source version"):
                    self.assemble()

    def test_online_selection_requires_visible_and_technical_mod_comparison(self):
        self.select(source_type="online_library")
        with self.assertRaisesRegex(research.ResearchError, "visible improvement"):
            self.assemble()
        self.documents["fire"]["candidates"][0]["comparison"]["visible_improvement"] = "Smoother silhouette and articulated animation than compared mod asset."
        self.assertEqual(self.assemble()["families"][0]["status"], "reviewed")
        self.documents["fire"]["candidates"][0]["comparison"]["online_vs_mod"] = ""
        with self.assertRaisesRegex(research.ResearchError, "comparison online_vs_mod"):
            self.assemble()

    def test_unresolved_and_rejected_candidates_do_not_import_anything(self):
        for decision in ("unresolved", "rejected"):
            self.documents["fire"]["status"] = "in_progress"
            item = self.candidate(decision=decision, source_version=None, author=None, source_files=[], license=None,
                license_verified=False, license_evidence=[], asset_refs=[])
            self.documents["fire"]["candidates"] = [item]
            self.assemble()
            item["asset_refs"] = ["assets:fire/model"]
            with self.assertRaisesRegex(research.ResearchError, "cannot select"):
                self.assemble()

    def test_native_reference_identifies_runtime_resources_without_copying_them(self):
        self.select(source_type="native", source_url="https://www.minecraft.net/", source_version="Minecraft 1.21.1",
            source_files=["minecraft:entity/wolf"], license=None, license_verified=False, license_evidence=[],
            decision="native_reference", asset_refs=[])
        self.assemble()
        self.documents["fire"]["candidates"][0]["asset_refs"] = ["assets:fire/model"]
        with self.assertRaisesRegex(research.ResearchError, "without copied asset refs"):
            self.assemble()

    def test_original_plan_is_explicit_and_cannot_relabel_imported_art(self):
        self.select(source_type="original", source_url=None, author="Project contributors", source_version=None,
            source_files=[], license=None, license_verified=False, license_evidence=[], decision="original", asset_refs=[])
        self.assemble()  # Research plan, not a claim that art was implemented or rendered.
        self.documents["fire"]["candidates"][0]["asset_refs"] = ["assets:fire/model"]
        with self.assertRaisesRegex(research.ResearchError, "cannot relabel imported art"):
            self.assemble()

    def test_reused_candidate_keeps_verified_assets_without_claiming_new_import(self):
        self.select(decision="reused")
        self.assertEqual(self.assemble()["families"][0]["candidates"][0]["decision"], "reused")
        self.documents["fire"]["candidates"][0]["source_type"] = "native"
        with self.assertRaisesRegex(research.ResearchError, "origin does not match"):
            self.assemble()

    def test_duplicate_selection_and_duplicate_references_are_rejected(self):
        self.select(asset_refs=["assets:fire/model", "assets:fire/model"])
        with self.assertRaisesRegex(research.ResearchError, "Duplicate research selected"):
            self.assemble()
        self.documents["fire"]["candidates"] = [self.candidate(), self.candidate(id="another_selection")]
        with self.assertRaisesRegex(research.ResearchError, "Duplicate selected"):
            self.assemble()

    def test_permanent_provenance_links_and_rendered_hashes_are_required(self):
        self.select(source_url="https://user:token@example.org/model")
        with self.assertRaisesRegex(research.ResearchError, "credential-free"):
            self.assemble()
        self.select(rendered_artifacts=[{"reference": "test-results/powers/fire.png", "source_commit": "a" * 40, "sha256": "b" * 64}])
        self.assemble()
        self.documents["fire"]["candidates"][0]["rendered_artifacts"][0]["sha256"] = "not-an-image-hash"
        with self.assertRaisesRegex(research.ResearchError, "exact source and image hashes"):
            self.assemble()

    def test_historical_exclusions_cannot_be_silently_removed(self):
        self.documents["fire"]["preserved_exclusions"].remove("weapons_of_miracles")
        with self.assertRaisesRegex(research.ResearchError, "exclusions must be preserved"):
            self.assemble()

    def test_new_assets_cannot_hide_in_existing_refs_or_be_labeled_reused(self):
        self.write("powers/baseline.json", {"schema": 1, "families": ["fire", "ice"],
            "asset_order": {"assets": ["assets:ice/model"], "first_party_assets": []}})
        with self.assertRaisesRegex(research.ResearchError, "New family art requires explicit"):
            self.assemble()
        self.select(decision="reused")
        with self.assertRaisesRegex(research.ResearchError, "New family art requires explicit"):
            self.assemble()
        self.select()
        self.assemble()

    def test_approved_selection_must_match_manifest_origin_and_exact_files(self):
        for changes in ({"source_url": "https://example.org/another-source"}, {"author": "Another creator"},
                        {"source_files": ["unrelated/model.json"]}, {"license_evidence": ["https://example.org/other-license"]}):
            with self.subTest(changes=changes):
                self.select(**changes)
                with self.assertRaisesRegex(research.ResearchError, "exact canonical source"):
                    self.assemble()

    def test_new_first_party_art_requires_explicit_original_selection(self):
        self.write("powers/baseline.json", {"schema": 1, "families": ["fire", "ice"],
            "asset_order": {"assets": ["assets:fire/model", "assets:ice/model"], "first_party_assets": []}})
        path = "addon/src/main/resources/assets/huntersgates/families/fire/original.json"
        self.write(path, {"original": True})
        record = {"path": path, "source_commit": "a" * 40, "provenance": "Original project work.",
            "sha256": hashlib.sha256((self.root / path).read_bytes()).hexdigest()}
        self.manifest["first_party_assets"].append(record)
        canonical_path = self.root / "powers/families/fire/assets.json"
        canonical = json.loads(canonical_path.read_text())
        canonical["records"]["first_party_assets"].append(record)
        self.write(canonical_path.relative_to(self.root), canonical)
        reference = "first_party_assets:" + path
        self.documents["fire"]["existing_asset_refs"].append(reference)
        self.select(source_type="original", source_url=None, decision="original", license=None,
            license_verified=False, license_evidence=[], asset_refs=[])
        with self.assertRaisesRegex(research.ResearchError, "New family art requires explicit"):
            self.assemble()
        self.documents["fire"]["candidates"][0]["asset_refs"] = [reference]
        self.assemble()


if __name__ == "__main__":
    unittest.main()
