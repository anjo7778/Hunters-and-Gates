import copy
import hashlib
import io
import json
from pathlib import Path
import sys
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import prepare_food_test as fixture


class FoodFixtureTests(unittest.TestCase):
    def setUp(self):
        self.lock = json.loads((ROOT / "addon/food-test.lock.json").read_text())

    def test_presser_diagnostic_keeps_symbolic_facts_and_not_constants(self):
        sample = """  private void findActiveRecipe();
    descriptor: ()V
    Code:
       0: getstatic #7 // Field recipes:Ljava/util/List;
       3: ldc #9 // String omitted constant
       5: invokeinterface #10, 1 // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
    LineNumberTable:
      line 127: 5
"""
        facts = fixture.presser_symbolic_facts(sample)
        self.assertIn("private void findActiveRecipe();", facts)
        self.assertIn("descriptor: ()V", facts)
        self.assertIn("0: getstatic recipes:Ljava/util/List;", facts)
        self.assertIn("5: invokeinterface java/util/List.iterator:()Ljava/util/Iterator;", facts)
        self.assertIn("line 127: 5", facts)
        self.assertNotIn("omitted constant", "\n".join(facts))
        self.assertEqual(121, len(fixture.presser_symbolic_facts(sample * 100)))
        unrelated = sample.replace("findActiveRecipe", "unrelated") * 100
        self.assertEqual("private void findActiveRecipe();", fixture.presser_symbolic_facts(unrelated + sample)[0])

    def test_presser_reference_scan_includes_owner_and_all_direct_candidate_classes(self):
        owner = fixture.PRESSER_OWNER
        payload = io.BytesIO()
        with zipfile.ZipFile(payload, "w") as jar:
            jar.writestr(owner + ".class", b"RECIPES")
            jar.writestr("client/Menu.class", owner.encode() + b"\x00RECIPES")
            jar.writestr("common/Constructor.class", owner.encode() + b"\x00init")
            jar.writestr("other/Unrelated.class", b"RECIPES")
            jar.writestr("META-INF/versions/21/" + owner + ".class", b"RECIPES")
        with zipfile.ZipFile(payload) as jar:
            self.assertEqual(sorted([owner + ".class", "client/Menu.class",
                                     "common/Constructor.class",
                                     "META-INF/versions/21/" + owner + ".class"]),
                             fixture.presser_reference_candidates(jar))

    def test_presser_reference_facts_identify_exact_owner_and_initializers(self):
        owner = fixture.PRESSER_OWNER
        sample = f"""  public static void init();
    descriptor: ()V
    Code:
       0: getstatic #7 // Field RECIPES:Ljava/util/List;
       3: invokeinterface #8, 1 // InterfaceMethod java/util/List.clear:()V
       8: ldc #9 // String omitted constant
  public void caller();
    descriptor: ()V
    Code:
       0: invokestatic #10 // Method {owner}.init:()V
       3: getstatic #11 // Field {owner}.RECIPES:Ljava/util/List;
       6: invokeinterface #12, 1 // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
  public void unrelated();
    descriptor: ()V
    Code:
       0: getstatic #13 // Field other/Recipe.RECIPES:Ljava/util/List;
       3: invokeinterface #14, 1 // InterfaceMethod java/util/List.clear:()V
"""
        direct = fixture.presser_reference_facts(sample, owner=False)
        self.assertIn("public void caller();", direct)
        self.assertIn(f"0: invokestatic {owner}.init:()V", direct)
        self.assertIn(f"3: getstatic {owner}.RECIPES:Ljava/util/List;", direct)
        self.assertIn("6: invokeinterface java/util/List.iterator:()Ljava/util/Iterator;", direct)
        self.assertNotIn("public static void init();", direct)
        self.assertNotIn("public void unrelated();", direct)
        owning = fixture.presser_reference_facts(sample, owner=True)
        self.assertIn("public static void init();", owning)
        self.assertIn("0: getstatic RECIPES:Ljava/util/List;", owning)
        self.assertIn("3: invokeinterface java/util/List.clear:()V", owning)
        self.assertNotIn("omitted constant", "\n".join(owning))
        self.assertNotIn("public void unrelated();", owning)

    def test_actual_lock_pins_all_external_mods_and_transitive_dependencies(self):
        mods = fixture.validate_lock(self.lock)
        self.assertEqual(9, len(mods))
        korean = next(mod for mod in mods if mod["modId"] == "korean_food")
        self.assertIn({"modId": "farmersdelight", "versionRange": "[1.3.2,)"}, korean["requiredDependencies"])
        bakery = next(mod for mod in mods if mod["modId"] == "bakery")
        self.assertTrue({"foundation", "farm_and_charm", "architectury"}.issubset({dep["modId"] for dep in bakery["requiredDependencies"]}))

    def test_cannot_convert_fixture_lock_into_pack_activation(self):
        self.lock["integrationAllowed"] = True
        with self.assertRaises(fixture.FoodFixtureError): fixture.validate_lock(self.lock)

    def test_path_traversal_and_duplicate_artifacts_rejected(self):
        self.lock["mods"][0]["filename"] = "../../mods/food.jar"
        with self.assertRaises(fixture.FoodFixtureError): fixture.validate_lock(self.lock)

    def test_correct_hash_cannot_authorize_a_different_project_url(self):
        self.lock["mods"][0]["url"] = self.lock["mods"][1]["url"]
        with self.assertRaises(fixture.FoodFixtureError): fixture.validate_lock(self.lock)

    def test_untrusted_download_hosts_and_plain_http_fail(self):
        for url in ("http://cdn.modrinth.com/data/file.jar", "https://cdn.modrinth.com.evil/data/file.jar",
                    "https://user@cdn.modrinth.com/data/file.jar", "https://cdn.modrinth.com/data/file.jar?x=1"):
            with self.subTest(url=url), self.assertRaises(fixture.FoodFixtureError): fixture.checked_url(url)

    def test_dependency_range_validates_the_actual_neoforge_floor(self):
        self.assertTrue(fixture.within_range("21.1.259", "[21.1.247,)"))
        self.assertFalse(fixture.within_range("21.1.219", "[21.1.247,)"))
        self.assertTrue(fixture.within_range("1.21.1", "[1.21.1, 1.21.2)"))
        self.assertFalse(fixture.within_range("1.21.2", "[1.21.1, 1.21.2)"))
        self.assertFalse(fixture.within_range("1.21.0", "[1.21.1]"))

    def test_missing_required_dependency_fails_even_with_valid_artifact_hash(self):
        obs = [{"modId": "bakery", "dependencies": [{"modId": "missinglibrary", "type": "required", "versionRange": "[1,)"}],
                "artifactLicense": "Custom", "recipeIds": []}]
        with self.assertRaisesRegex(fixture.FoodFixtureError, "missinglibrary"):
            fixture.audit_dependencies(self.lock, obs)

    def test_native_artifact_identity_is_checked_after_byte_integrity(self):
        data = io.BytesIO()
        with zipfile.ZipFile(data, "w") as jar:
            jar.writestr("META-INF/neoforge.mods.toml", 'modLoader="javafml"\nlicense="MIT"\n[[mods]]\nmodId="wrong"\nversion="1.0"\n')
        blob = data.getvalue()
        mod = {"filename": "test.jar", "modId": "expected", "modVersion": "1.0", "size": len(blob),
               "sha256": hashlib.sha256(blob).hexdigest(), "sha512": hashlib.sha512(blob).hexdigest()}
        with self.assertRaisesRegex(fixture.FoodFixtureError, "identity"):
            fixture.verify_artifact(mod, blob)

    def test_tampered_bytes_fail_before_inspection(self):
        mod = copy.deepcopy(self.lock["mods"][0])
        with self.assertRaisesRegex(fixture.FoodFixtureError, "byte verification"):
            fixture.verify_artifact(mod, b"tampered")

    def test_license_disagreement_is_retained_in_report(self):
        obs = [{"modId": "korean_food", "dependencies": [], "artifactLicense": "All Rights Reserved", "recipeIds": []}]
        self.assertIn("project MIT / artifact ARR mismatch", fixture.audit_dependencies(self.lock, obs)[0])


if __name__ == "__main__":
    unittest.main()
