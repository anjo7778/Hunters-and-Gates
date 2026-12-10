"""Reject incomplete native coverage, an absent/wrong bank, and forged monetary receipts."""
import contextlib
import io
import json
import os
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_currency_results as currency

SOURCE = "b" * 40


class CurrencyEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.ci = patch.dict(os.environ, {"GITHUB_SHA": SOURCE})
        self.ci.start(); self.addCleanup(self.ci.stop)
        sources = self.root / currency.TEST_DIR
        sources.mkdir(parents=True)
        for path in (ROOT / currency.TEST_DIR).glob("Credits*GameTests.java"):
            shutil.copyfile(path, sources / path.name)
        shutil.copyfile(ROOT / currency.LOCK, self.root / currency.LOCK)
        shutil.copyfile(ROOT / currency.FOOD_LOCK, self.root / currency.FOOD_LOCK)
        self.expected = currency.currency_methods(self.root)
        self.names = [name for methods in self.expected.values() for name in methods]
        self.xml = self.root / "native/gametest-results.xml"
        self.xml.parent.mkdir()
        self.witness = self.xml.parent / "currency-runtime.json"
        pin = json.loads((self.root / currency.LOCK).read_text())["mods"][0]
        self.runtime = {"schema": 1, "currency_runtime": True, "currency_tests_only": True,
                        "source_commit": SOURCE, "backend": "lightmanscurrency", "accountAuthority": "personal_bank",
                        "unit": "Credits", "chain": "main", "creditsPerBaseUnit": 1,
                        "modId": pin["modId"], "modVersion": pin["modVersion"], "filename": pin["filename"], "sha256": pin["sha256"],
                        "automaticIssuanceDisabled": True, "builtInMirrorAccounts": 0,
                        "before": 100, "spent": 37, "after": 63, "nativeBankAfter": 63,
                        "counterpartyBefore": 100, "counterpartyAfter": 137, "totalBefore": 200, "totalAfter": 200, "total": 200,
                        "systemGoldBefore": 7319.25, "systemGoldAfter": 7319.25, "systemGoldUnchanged": True}
        self.write_xml()
        self.write_runtime()

    def legacy_food_stack(self):
        pins = json.loads((self.root / currency.FOOD_LOCK).read_text())["mods"]
        return {pin["modId"]: {"status": "READY", "version": pin["modVersion"], "filename": pin["filename"],
                              "sha256": pin["sha256"], "size": pin["size"]} for pin in pins}

    def write_xml(self, names=None):
        root = ET.Element("testsuite", failures="0", errors="0", skipped="0")
        for name in self.names if names is None else names:
            ET.SubElement(root, "testcase", name=name, classname="huntersgates:empty", status="run")
        ET.ElementTree(root).write(self.xml)

    def write_runtime(self):
        self.witness.write_text(json.dumps(self.runtime), encoding="utf-8")

    def verify(self):
        self.write_runtime()
        return currency.verify_native(self.root, self.xml, self.witness, SOURCE)

    def test_actual_fixture_and_each_current_native_method_pass_once(self):
        result = self.verify()
        self.assertEqual("passed", result["status"])
        self.assertEqual("native-lightmanscurrency", result["mode"])
        self.assertEqual(len(self.names), result["expected"])
        self.assertEqual(result["expected"], result["passed"])
        self.assertEqual(SOURCE, result["source"]["source_commit"])
        self.assertEqual(set(self.expected), set(result["coverage"]))
        self.assertEqual(currency.digest(self.xml.read_bytes()), result["reports"]["xml"]["sha256"])
        self.assertEqual(currency.digest(self.witness.read_bytes()), result["reports"]["runtime"]["sha256"])
        self.assertFalse(result["fixture"]["integrationAllowed"])
        self.assertEqual(200, result["observations"]["totalAfter"])

    def test_new_native_regression_automatically_increases_required_coverage(self):
        source = self.root / currency.TEST_DIR / "CreditsExtraGameTests.java"
        source.write_text('class CreditsExtraGameTests { @GameTest(template="empty") public static void newlyRequired(GameTestHelper h) {} }')
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "newlyrequired"): self.verify()
        self.write_xml(self.names + ["newlyrequired"])
        self.assertEqual(len(self.names) + 1, self.verify()["expected"])

    def test_public_payment_changes_are_bound_to_the_evidence_inventory(self):
        boundaries = ("phone/PhoneFinanceService.java", "society/SocietyPortal.java",
                      "society/commerce/CommerceService.java", "society/civic/CivicContractsService.java",
                      "citylife/CityLifeService.java")
        prefix = "addon/src/main/java/com/huntersandgates/"
        for relative in boundaries:
            source = self.root / (prefix + relative)
            source.parent.mkdir(parents=True, exist_ok=True)
            source.write_bytes(b"// Original public payment boundary\n")
        before = currency.attribution(self.root, SOURCE)
        for relative in boundaries:
            key = prefix + relative
            self.assertEqual(currency.digest((self.root / key).read_bytes()), before["source_files"][key])
        changed = prefix + boundaries[0]
        (self.root / changed).write_bytes(b"// Changed public payment boundary\n")
        after = currency.attribution(self.root, SOURCE)
        self.assertNotEqual(before["source_files"][changed], after["source_files"][changed])
        self.assertNotEqual(before["source_tree_sha256"], after["source_tree_sha256"])

    def test_comments_cannot_fake_tests_and_unsupported_annotations_fail_closed(self):
        source = self.root / next(iter(self.expected))
        source.write_text(source.read_text() + '\n// @GameTest(template="empty") public static void fake() {}\n')
        self.assertEqual(len(self.names), self.verify()["expected"])
        source.write_text(source.read_text() + '\n@GameTest(template="empty") void unsupported() {}\n')
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "unsupported"): self.verify()

    def test_missing_duplicate_and_wrong_namespace_cases_fail(self):
        for names in (self.names[:-1], self.names + [self.names[0]]):
            self.write_xml(names)
            with self.assertRaisesRegex(currency.CurrencyEvidenceError, "exactly once"): self.verify()
        self.write_xml()
        tree = ET.parse(self.xml); tree.getroot().find("testcase").set("classname", "ordinary.junit.Class")
        tree.write(self.xml)
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "namespace"): self.verify()

    def test_skips_failures_errors_and_disabled_cases_are_rejected(self):
        for tag in ("failure", "error", "skipped", "disabled"):
            self.write_xml()
            tree = ET.parse(self.xml); ET.SubElement(tree.getroot().find("testcase"), tag)
            tree.write(self.xml)
            with self.subTest(tag=tag), self.assertRaises(currency.CurrencyEvidenceError): self.verify()
        self.write_xml()
        tree = ET.parse(self.xml); tree.getroot().set("failures", "1"); tree.write(self.xml)
        with self.assertRaises(currency.CurrencyEvidenceError): self.verify()

    def test_absent_mod_builtin_backend_and_wallet_authority_cannot_claim_compatibility(self):
        for field, value in (("currency_runtime", False), ("backend", "builtin"), ("accountAuthority", "wallet"),
                             ("builtInMirrorAccounts", 1), ("automaticIssuanceDisabled", False), ("creditsPerBaseUnit", True)):
            previous = self.runtime[field]; self.runtime[field] = value
            with self.subTest(field=field), self.assertRaises(currency.CurrencyEvidenceError): self.verify()
            self.runtime[field] = previous

    def test_actual_loaded_artifact_hash_name_and_version_are_bound(self):
        for field, value in (("modId", "other"), ("modVersion", "1.21-2.3.0.5"), ("filename", "renamed.jar"), ("sha256", "0" * 64)):
            previous = self.runtime[field]; self.runtime[field] = value
            with self.subTest(field=field), self.assertRaisesRegex(currency.CurrencyEvidenceError, "exact pin"): self.verify()
            self.runtime[field] = previous

    def test_runtime_commit_must_match_the_current_ci_commit(self):
        self.runtime["source_commit"] = "a" * 40
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "attributed"): self.verify()
        self.runtime["source_commit"] = "local"
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "attributed"): self.verify()
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "contradicts"):
            currency.verify_native(self.root, self.xml, self.witness, "c" * 40)

    def test_partial_debit_wrong_native_bank_and_counterparty_creation_are_rejected(self):
        for field, value in (("spent", 36), ("nativeBankAfter", 64), ("counterpartyAfter", 138), ("totalAfter", 201),
                             ("before", True), ("spent", 0), ("total", -1)):
            previous = self.runtime[field]; self.runtime[field] = value
            with self.subTest(field=field), self.assertRaises(currency.CurrencyEvidenceError): self.verify()
            self.runtime[field] = previous

    def test_private_system_gold_requires_an_actual_unchanged_positive_sentinel(self):
        for field, value in (("systemGoldAfter", 7318.25), ("systemGoldUnchanged", False), ("systemGoldBefore", 0),
                             ("systemGoldAfter", True)):
            previous = self.runtime[field]; self.runtime[field] = value
            with self.subTest(field=field), self.assertRaises(currency.CurrencyEvidenceError): self.verify()
            self.runtime[field] = previous

    def test_missing_witness_duplicate_json_nonfinite_values_and_symlinks_fail(self):
        self.witness.unlink()
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "Missing"):
            currency.verify_native(self.root, self.xml, self.witness, SOURCE)
        self.witness.write_text('{"schema":1,"schema":1}')
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "Duplicate"):
            currency.verify_native(self.root, self.xml, self.witness, SOURCE)
        self.witness.write_text('{"value":NaN}')
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "Non-finite"):
            currency.verify_native(self.root, self.xml, self.witness, SOURCE)
        target = self.witness.with_name("target.json"); target.write_text(json.dumps(self.runtime))
        self.witness.unlink(); self.witness.symlink_to(target)
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "symlinked"):
            currency.verify_native(self.root, self.xml, self.witness, SOURCE)

    def test_entities_and_summary_only_xml_cannot_replace_real_cases(self):
        self.xml.write_text('<!DOCTYPE testsuite [<!ENTITY x "unsafe">]><testsuite/>')
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "DTD"): self.verify()
        self.xml.write_text('<testsuite tests="4" failures="0"/>')
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "individual"): self.verify()

    def test_phase4_profile_requires_its_methods_and_actual_native_mods(self):
        holder = self.root / currency.TEST_DIR / "CreditsPhase4GameTests.java"
        holder.write_text('class CreditsPhase4GameTests { @GameTest(template="empty") public static void actualPhase4Payment(GameTestHelper h) {} }')
        self.runtime.update(phase4_currency_tests=True, phase4_city_loaded=True,
                            phase4_society_loaded=True, phase4_transport_loaded=["automobility", "mtr", "simpleplanes"])
        self.write_runtime()
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "actualphase4payment"):
            currency.verify_native(self.root, self.xml, self.witness, SOURCE, phase4=True)
        self.write_xml(self.names + ["actualphase4payment"])
        result = currency.verify_native(self.root, self.xml, self.witness, SOURCE, phase4=True)
        self.assertTrue(result["phase4_integration"])
        self.assertEqual("native-lightmanscurrency-phase4", result["mode"])
        for key, wrong in (("phase4_currency_tests", False), ("phase4_city_loaded", False),
                           ("phase4_society_loaded", False), ("phase4_transport_loaded", ["mtr"])):
            original = self.runtime[key]; self.runtime[key] = wrong; self.write_runtime()
            with self.subTest(key=key), self.assertRaisesRegex(currency.CurrencyEvidenceError, "actual city"):
                currency.verify_native(self.root, self.xml, self.witness, SOURCE, phase4=True)
            self.runtime[key] = original
        self.write_runtime()
        self.assertFalse(self.verify()["phase4_integration"])

    def test_phase4_profile_rejects_a_missing_source_holder(self):
        (self.root / currency.TEST_DIR / "CreditsPhase4GameTests.java").unlink(missing_ok=True)
        with self.assertRaisesRegex(currency.CurrencyEvidenceError, "holder is missing"):
            currency.verify_native(self.root, self.xml, self.witness, SOURCE, phase4=True)

    def test_preserved_wallet_proof_requires_native_fraction_and_unchanged_bank(self):
        holder = self.root / currency.TEST_DIR / "LegacyCurrencyGameTests.java"
        holder.write_text('class LegacyCurrencyGameTests { @GameTest(template="empty") public static void unchangedLegacyWallet(GameTestHelper h) {} }')
        self.write_xml(["unchangedlegacywallet"])
        self.runtime.update(backend="legacy", configuration="preserve", authorityPersisted=True,
                            food_runtime=True, food_mods=self.legacy_food_stack(),
                            nativeGoldBefore=1000.25, nativeGoldAfterDebit=963.25, nativeGoldAfterCredit=974.25,
                            spent=37, credited=11, publicBalance=974, nativeBankBefore=50, nativeBankAfter=50)
        self.write_runtime()
        result = currency.verify_native(self.root, self.xml, self.witness, SOURCE, legacy=True)
        self.assertTrue(result["legacy_authority_preserved"])
        self.assertTrue(result["legacy_full_food_stack"])
        self.assertEqual(9, result["fixture"]["food_mod_count"])
        self.assertEqual(self.legacy_food_stack(), result["observations"]["food_mods"])
        self.assertEqual("native-lightmanscurrency-preserved-legacy", result["mode"])
        for key, wrong in (("nativeGoldAfterCredit", 974), ("nativeBankAfter", 51),
                           ("configuration", "builtin"), ("configuration", []), ("authorityPersisted", False),
                           ("credited", True), ("builtInMirrorAccounts", 1)):
            original = self.runtime[key]; self.runtime[key] = wrong; self.write_runtime()
            with self.subTest(key=key), self.assertRaises(currency.CurrencyEvidenceError):
                currency.verify_native(self.root, self.xml, self.witness, SOURCE, legacy=True)
            self.runtime[key] = original
        self.write_runtime()
        self.write_xml([])
        with self.assertRaises(currency.CurrencyEvidenceError):
            currency.verify_native(self.root, self.xml, self.witness, SOURCE, legacy=True)

    def test_legacy_acceptance_rejects_missing_food_runtime_or_any_changed_native_food(self):
        pins = json.loads((self.root / currency.FOOD_LOCK).read_text())["mods"]
        runtime = {"food_runtime": True, "food_mods": self.legacy_food_stack()}
        self.assertEqual(self.legacy_food_stack(), currency.verify_legacy_food_stack(runtime, pins))
        for flag in (None, False, "true"):
            changed = dict(runtime)
            if flag is None:
                del changed["food_runtime"]
            else:
                changed["food_runtime"] = flag
            with self.subTest(flag=flag), self.assertRaises(currency.CurrencyEvidenceError):
                currency.verify_legacy_food_stack(changed, pins)
        for mods in (None, [], {}, {**self.legacy_food_stack(), "unreviewed": {}}):
            changed = {"food_runtime": True, "food_mods": mods}
            with self.subTest(mods=mods), self.assertRaises(currency.CurrencyEvidenceError):
                currency.verify_legacy_food_stack(changed, pins)
        for mod_id in self.legacy_food_stack():
            missing = self.legacy_food_stack()
            del missing[mod_id]
            with self.subTest(missing=mod_id), self.assertRaises(currency.CurrencyEvidenceError):
                currency.verify_legacy_food_stack({"food_runtime": True, "food_mods": missing}, pins)
            for key, wrong in (("status", "ABSENT"), ("version", "wrong"), ("filename", "renamed.jar"),
                               ("sha256", "0" * 64), ("size", True)):
                changed = self.legacy_food_stack()
                changed[mod_id][key] = wrong
                with self.subTest(mod_id=mod_id, key=key), self.assertRaises(currency.CurrencyEvidenceError):
                    currency.verify_legacy_food_stack({"food_runtime": True, "food_mods": changed}, pins)

    def test_cli_writes_reviewable_report_only_after_native_proof(self):
        output = self.root / "results/currency.json"
        arguments = ["--root", str(self.root), "--xml", str(self.xml), "--runtime", str(self.witness),
                     "--source-sha", SOURCE, "--output", str(output)]
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, currency.main(arguments))
        self.assertEqual("passed", json.loads(output.read_text())["status"])
        output.unlink(); self.runtime["currency_runtime"] = False; self.write_runtime()
        with contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(1, currency.main(arguments))
        self.assertFalse(output.exists())


if __name__ == "__main__":
    unittest.main()
