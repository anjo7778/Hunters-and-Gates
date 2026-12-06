"""Negative evidence cases: stale coverage, wrong fixtures, forged receipts and PNGs."""
import contextlib
import copy
import io
import json
import os
from pathlib import Path
import re
import shutil
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET
import zlib

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_food_results as food

SOURCE = "a" * 40


def png(seed=0, blank=False):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)
    row = bytes(640 * 3) if blank else bytes((x + seed) % 256 for x in range(640 * 3))
    pixels = (b"\0" + row) * 360
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b""))


class FoodEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.ci = patch.dict(os.environ, {"GITHUB_SHA": SOURCE})
        self.ci.start()
        self.addCleanup(self.ci.stop)
        target = self.root / food.TEST_DIR
        target.mkdir(parents=True)
        for source in (ROOT / food.TEST_DIR).glob("Food*GameTests.java"):
            shutil.copyfile(source, target / source.name)
        shutil.copyfile(ROOT / food.LOCK, self.root / food.LOCK)
        shutil.copyfile(ROOT / food.CURRENCY_LOCK, self.root / food.CURRENCY_LOCK)
        for relative in food.CURRENCY_CREATION_SOURCES:
            (self.root / relative).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / relative, self.root / relative)
        self.methods = food.food_methods(self.root)
        self.names = [name for names in self.methods.values() for name in names]
        self.xml = self.root / "native/gametest-results.xml"
        self.xml.parent.mkdir()
        self.witness = self.xml.parent / "food-runtime.json"
        self.evidence = self.root / "client/food-evidence"
        self.evidence.mkdir(parents=True)
        self.mods = self.loaded_mods()
        self.runtime = {"schema": 1, "food_runtime": True, "source_commit": SOURCE, "mods": self.mods}
        self.write_native()
        self.write_json(self.witness, self.runtime)
        captures = {}
        for index, name in enumerate(food.CAPTURES):
            data = png(index)
            (self.evidence / (name + ".png")).write_bytes(data)
            captures[name] = {"file": name + ".png", "width": 640, "height": 360, "sha256": food.digest(data)}
        self.client = {
            "schema": 1, "status": "passed", "recorded_at": "2026-12-03T16:00:00Z", "source_commit": SOURCE,
            "frame_count": 200, "checks": list(food.CLIENT_CHECKS), "captures": captures,
            "scope": "Disposable native client; explicit test fixtures", "fixture_grants": "Test-only founding stock, Credits and independent private System Gold witness",
            "human_visual_acceptance": "not claimed", "physical_keyboard_input": "not claimed",
            "observations": {
                "creation_settings": {"enabled": True, "hunger": "RELAXED"},
                "food_runtime": True, "food_mods": self.mods,
                "currency_backend": "builtin", "currency_backend_after_rejoin": "builtin", "lightmanscurrency_version": "",
                "currency_creation": {
                    "screen": "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen",
                    "choice_sequence": ["CREDITS", "CLASSIC_GOLD", "CREDITS"],
                    "label_sequence": ["Money: Credits", "Money: Classic Gold", "Money: Credits"],
                    "native_selector_clicks": 2, "world_folder": "hunters-gates-food-smoke",
                    "world_absent_before_create": True, "exact_world_path": True,
                    "owner_uuid": "12345678-1234-1234-1234-123456789abc",
                    "server_owner_uuid": "12345678-1234-1234-1234-123456789abc",
                    "configuration": "builtin", "unselected_backend": "builtin",
                    "authority_before_funding": "builtin", "authority_marker_present_before_funding": True,
                    "public_balance_before_funding": 0, "ledger_revision_before_funding": 0,
                    "ledger_accounts_before_funding": 0, "ledger_receipts_before_funding": 0,
                    "same_world_after_rejoin": True, "same_owner_after_rejoin": True,
                    "configuration_after_rejoin": "builtin", "authority_after_rejoin": "builtin",
                },
                "physical_sites": sorted(food.BUSINESSES), "placed_blocks": 50000,
                "meal_items": sorted(food.MEALS), "actual_save_rejoin": True,
                "food_money_at_save": 10000, "food_money_after_rejoin": 10000,
                "currency": "Credits", "world_credits_before": 1000, "world_credits_after": 994, "world_credits_after_rejoin": 994,
                "system_gold_before": 7319.0, "system_gold_after": 7319.0, "system_gold_after_rejoin": 7319.0,
                "purchase": {"item": "minecraft:bread", "price": 6, "currency": "Credits", "world_credits_before": 1000,
                             "world_credits_after": 994, "system_gold_before": 7319.0, "system_gold_after": 7319.0, "native_item_count": 1},
            },
        }
        self.write_client()

    @staticmethod
    def write_json(path, value):
        path.write_text(json.dumps(value), encoding="utf-8")

    def loaded_mods(self, absent=False):
        lock = json.loads((self.root / food.LOCK).read_text())
        result = {}
        for mod in lock["mods"]:
            row = {"expected_version": mod["modVersion"], "version": None if absent else mod["modVersion"],
                   "status": "ABSENT" if absent else "READY"}
            if not absent:
                row.update(filename=mod["filename"], sha256=mod["sha256"])
            result[mod["modId"]] = row
        return result

    def write_native(self, cases=None):
        suite = ET.Element("testsuite", failures="0", skipped="0", errors="0")
        for name in self.names if cases is None else cases:
            ET.SubElement(suite, "testcase", name=name, classname="huntersgates:empty", status="run")
        ET.ElementTree(suite).write(self.xml)

    def write_client(self):
        self.write_json(self.evidence / "result.json", self.client)

    def native(self, absent=False):
        return food.verify_native(self.root, self.xml, SOURCE, absent)

    def rendered(self, currency_backend="builtin"):
        self.write_client()
        return food.verify_client(self.root, self.evidence, SOURCE, currency_backend)

    def test_current_native_methods_pass_exactly_once_with_actual_artifact_hashes(self):
        result = self.native()
        self.assertEqual("passed", result["status"])
        self.assertEqual(len(self.names), result["expected"])
        self.assertEqual(result["expected"], result["passed"])
        self.assertEqual(9, len(result["fixture"]["loaded_mods"]))
        self.assertEqual(food.digest((self.root / food.LOCK).read_bytes()), result["fixture"]["lock_sha256"])
        self.assertEqual(SOURCE, result["source"]["source_commit"])
        self.assertEqual(set(self.methods), set(result["coverage"]))
        self.assertEqual(food.digest(self.xml.read_bytes()), result["reports"]["xml"]["sha256"])

    def test_new_annotated_regression_strengthens_gate_without_changing_verifier(self):
        path = self.root / food.TEST_DIR / "FoodNewGameTests.java"
        path.write_text('class FoodNewGameTests { @GameTest(template="empty") public static void newRegression(GameTestHelper h) {} }')
        with self.assertRaisesRegex(food.FoodEvidenceError, "newregression"):
            self.native()
        self.write_native(self.names + ["newregression"])
        self.assertEqual(len(self.names) + 1, self.native()["expected"])

    def test_comments_and_string_literals_cannot_invent_source_coverage(self):
        path = self.root / next(iter(self.methods))
        path.write_text(path.read_text() + '\n// @GameTest() public static void fake() {}\n'
                        + '/* @GameTest() public static void fake2() {} */\n'
                        + 'class Text { String s = "@GameTest() public static void fake3() {}"; }\n')
        self.assertEqual(self.methods, food.food_methods(self.root))

    def test_unsupported_or_duplicate_annotations_fail_closed(self):
        path = self.root / food.TEST_DIR / "FoodNewGameTests.java"
        for text in ('@GameTest() private static void hidden() {}',
                     '@GameTest() public static void ' + self.names[0] + '() {}'):
            path.write_text("class New {" + text + "}")
            with self.subTest(text=text), self.assertRaises(food.FoodEvidenceError):
                self.native()

    def test_missing_and_duplicate_native_results_cannot_be_replaced_by_aggregate_counts(self):
        for names in (self.names[1:], self.names + [self.names[0]]):
            self.write_native(names)
            with self.subTest(count=len(names)), self.assertRaisesRegex(food.FoodEvidenceError, "exactly once"):
                self.native()

    def test_focused_food_profile_cannot_load_stale_non_food_classes(self):
        self.runtime["food_tests_only"] = True
        self.write_json(self.witness, self.runtime)
        self.assertTrue(self.native()["food_tests_only"])
        self.write_native(self.names + ["unrelatedstalesuite"])
        with self.assertRaisesRegex(food.FoodEvidenceError, "stale"):
            self.native()

    def test_failed_skipped_disabled_wrong_namespace_and_notrun_cases_fail(self):
        for invalid in ("failure", "error", "skipped", "disabled", "namespace", "notrun"):
            self.write_native()
            tree = ET.parse(self.xml)
            case = tree.getroot().find("testcase")
            if invalid == "namespace":
                case.set("classname", "forged:empty")
            elif invalid == "notrun":
                case.set("status", "notrun")
            else:
                ET.SubElement(case, invalid)
            tree.write(self.xml)
            with self.subTest(invalid=invalid), self.assertRaises(food.FoodEvidenceError):
                self.native()

    def test_bad_xml_and_reported_aggregate_failure_are_rejected(self):
        for value in (b"not xml", b'<!DOCTYPE testsuite [<!ENTITY a "boom">]><testsuite/>' ,
                      self.xml.read_bytes().replace(b'failures="0"', b'failures="1"')):
            self.xml.write_bytes(value)
            with self.subTest(value=value[:30]), self.assertRaises(food.FoodEvidenceError):
                self.native()

    def test_absence_mode_still_requires_every_current_food_test_and_no_loaded_mods(self):
        self.runtime.update(food_runtime=False, mods=self.loaded_mods(absent=True))
        self.write_json(self.witness, self.runtime)
        result = self.native(absent=True)
        self.assertEqual(len(self.names), result["expected"])
        self.assertEqual([], result["fixture"]["loaded_mods"])
        self.assertEqual("without-food", result["fixture"]["mode"])
        with self.assertRaisesRegex(food.FoodEvidenceError, "verification mode"):
            self.native()
        self.write_native(self.names[:-1])
        with self.assertRaises(food.FoodEvidenceError):
            self.native(absent=True)

    def test_incomplete_wrong_version_and_wrong_loaded_bytes_cannot_claim_fixture_pass(self):
        original = copy.deepcopy(self.runtime)
        for mode in ("missing", "version", "expected_version", "filename", "sha256", "status"):
            self.runtime = copy.deepcopy(original)
            if mode == "missing":
                self.runtime["mods"].pop("farmersdelight")
            else:
                self.runtime["mods"]["farmersdelight"][mode] = "wrong"
            self.write_json(self.witness, self.runtime)
            with self.subTest(mode=mode), self.assertRaises(food.FoodEvidenceError):
                self.native()

    def test_stale_or_missing_runtime_witness_cannot_be_attributed_to_current_ci(self):
        for commit in ("local", "b" * 40, None):
            self.runtime["source_commit"] = commit
            self.write_json(self.witness, self.runtime)
            with self.subTest(commit=commit), self.assertRaisesRegex(food.FoodEvidenceError, "attributed"):
                self.native()
        self.witness.unlink()
        with self.assertRaisesRegex(food.FoodEvidenceError, "Missing"):
            self.native()

    def test_source_sha_cannot_override_ci_identity(self):
        with self.assertRaisesRegex(food.FoodEvidenceError, "contradicts"):
            food.verify_native(self.root, self.xml, "b" * 40)

    def test_client_gate_matches_every_native_scheduled_step_and_capture_in_order(self):
        source = (ROOT / food.CLIENT_SOURCE).read_text(encoding="utf-8")
        schedule = source.split("private void schedule(){", 1)[1].split("private FoodDistrictPlan.Site site(", 1)[0]
        literal = r'"(?:\\.|[^"\\])*"'
        helpers = r"waitFor|action|serverAction|serverAwait|waitTicks|capture"
        events = []
        for call in re.finditer(r"\b(" + helpers + r")\s*\(\s*(" + literal + r")\s*[,)]", schedule):
            label = json.loads(call.group(2))
            events.append((call.start(), ["capture " + label if call.group(1) == "capture" else label]))
        # The only repeated queued steps are the actual world-creation mode buttons.
        # Expand their declared labels instead of copying the verifier's expectations.
        loop = (r"for\s*\(\s*String\s+label\s*:\s*List\.of\((?P<values>[^)]*)\)\s*\)\s*"
                r"action\(\s*(?P<prefix>" + literal + r")\s*\+\s*label\s*,")
        for call in re.finditer(loop, schedule):
            values = json.loads("[" + call.group("values") + "]")
            events.append((call.start(), [json.loads(call.group("prefix")) + value for value in values]))
        self.assertEqual(len(re.findall(r"\b(?:" + helpers + r")\s*\(", schedule)), len(events),
                         "Every queued client step must have a statically checked label; update this contract for a new scheduling form")
        declared = tuple(label for _, labels in sorted(events) for label in labels)
        self.assertEqual(declared, food.CLIENT_CHECKS)
        self.assertEqual(tuple(label.removeprefix("capture ") for label in declared if label.startswith("capture ")),
                         food.CAPTURES)

    def test_client_requires_seven_actual_pngs_native_purchase_and_real_rejoin(self):
        result = self.rendered()
        self.assertEqual(7, result["captures_passed"])
        self.assertEqual(len(food.CLIENT_CHECKS), result["checks_passed"])
        self.assertEqual(9, len(result["fixture"]["loaded_mods"]))
        self.assertEqual("not claimed", result["human_visual_acceptance"])
        for name, capture in result["captures"].items():
            self.assertEqual(food.digest((self.evidence / (name + ".png")).read_bytes()), capture["sha256"])

    def test_native_creation_selector_and_handoff_sources_are_required_and_byte_bound(self):
        result = self.rendered()
        hashes = result["source"]["new_world_currency_source_files"]
        self.assertEqual({path.as_posix() for path in food.CURRENCY_CREATION_SOURCES}, set(hashes))
        for relative in food.CURRENCY_CREATION_SOURCES:
            self.assertEqual(food.digest((self.root / relative).read_bytes()), hashes[relative.as_posix()])
            self.assertEqual(hashes[relative.as_posix()], result["source"]["source_files"][relative.as_posix()])
            original = (self.root / relative).read_bytes()
            (self.root / relative).unlink()
            try:
                with self.subTest(source=relative.as_posix()), self.assertRaisesRegex(food.FoodEvidenceError, "creation source"):
                    self.rendered()
            finally:
                (self.root / relative).write_bytes(original)

    def test_creation_requires_both_observed_native_money_button_clicks(self):
        original = copy.deepcopy(self.client["observations"]["currency_creation"])
        for key, value in (("screen", "fixture"), ("choice_sequence", ["CREDITS"]),
                           ("choice_sequence", ["CLASSIC_GOLD", "CREDITS", "CLASSIC_GOLD"]),
                           ("label_sequence", ["Money: Credits"]), ("native_selector_clicks", 0),
                           ("native_selector_clicks", True), ("native_selector_clicks", None)):
            self.client["observations"]["currency_creation"] = {**original, key: value}
            with self.subTest(key=key, value=value), self.assertRaises(food.FoodEvidenceError):
                self.rendered()
        self.client["observations"].pop("currency_creation")
        with self.assertRaises(food.FoodEvidenceError):
            self.rendered()

    def test_selected_authority_must_precede_fixture_money_and_have_no_legacy_import(self):
        original = copy.deepcopy(self.client["observations"]["currency_creation"])
        invalid = [("authority_before_funding", "legacy"), ("authority_after_rejoin", "legacy"),
                   ("authority_marker_present_before_funding", False)]
        invalid += [(key, value) for key in ("public_balance_before_funding", "ledger_revision_before_funding",
                                           "ledger_accounts_before_funding", "ledger_receipts_before_funding")
                    for value in (1, True, None)]
        for key, value in invalid:
            self.client["observations"]["currency_creation"] = {**original, key: value}
            with self.subTest(key=key, value=value), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_creation_cannot_claim_to_replace_an_existing_world_or_another_owner(self):
        original = copy.deepcopy(self.client["observations"]["currency_creation"])
        for key, value in (("world_absent_before_create", False), ("exact_world_path", False),
                           ("same_world_after_rejoin", False), ("same_owner_after_rejoin", False),
                           ("world_folder", "../existing"), ("world_folder", ""),
                           ("owner_uuid", "not-an-owner"), ("owner_uuid", None),
                           ("server_owner_uuid", "12345678-1234-1234-1234-123456789abd"),
                           ("configuration_after_rejoin", "preserve"), ("unselected_backend", "legacy")):
            self.client["observations"]["currency_creation"] = {**original, key: value}
            with self.subTest(key=key, value=value), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_builtin_selection_also_accepts_preserve_with_a_legacy_unselected_default(self):
        self.client["observations"]["currency_creation"].update(
            configuration="preserve", configuration_after_rejoin="preserve", unselected_backend="legacy")
        self.assertEqual("passed", self.rendered()["status"])

    def test_purchase_and_save_checks_cannot_be_missing_duplicated_or_reordered(self):
        original = list(self.client["checks"])
        for required in ("paid menu purchase settles in Credits and preserves private System Gold",
                         "select Classic Gold through the native money control",
                         "select Credits through the native money control",
                         "verify native new-world currency selection before fixture funding"):
            for mode in ("missing", "duplicate", "reorder"):
                checks = list(original)
                if mode == "missing":
                    checks.remove(required)
                elif mode == "duplicate":
                    checks.append(required)
                else:
                    checks.remove(required)
                    checks.append(required)
                self.client["checks"] = checks
                with self.subTest(required=required, mode=mode), self.assertRaises(food.FoodEvidenceError):
                    self.rendered()

    def test_incomplete_failed_and_wrong_source_client_runs_fail(self):
        original = copy.deepcopy(self.client)
        for field, value in (("status", "running"), ("status", "failed"), ("error", "failure"),
                             ("current_step", "still saving"), ("source_commit", "b" * 40), ("frame_count", 0)):
            self.client = copy.deepcopy(original)
            self.client[field] = value
            with self.subTest(field=field, value=value), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_missing_capture_mismatched_hash_dimensions_and_traversal_fail(self):
        original = copy.deepcopy(self.client["captures"])
        name = food.CAPTURES[0]
        for mode in ("missing", "hash", "width", "traversal"):
            self.client["captures"] = copy.deepcopy(original)
            row = self.client["captures"][name]
            if mode == "missing":
                self.client["captures"].pop(name)
            elif mode == "hash":
                row["sha256"] = "0" * 64
            elif mode == "width":
                row["width"] = 641
            else:
                row["file"] = "../outside.png"
            with self.subTest(mode=mode), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_corrupt_truncated_and_blank_capture_rejected_even_with_matching_recorded_hash(self):
        name = food.CAPTURES[0]
        original = png()
        for data in (original[:-8], original[:33] + b"broken" + original[39:], png(blank=True), b""):
            (self.evidence / (name + ".png")).write_bytes(data)
            self.client["captures"][name]["sha256"] = food.digest(data)
            with self.subTest(bytes=len(data)), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_native_receipt_must_charge_exact_price_once_and_deliver_item(self):
        original = copy.deepcopy(self.client["observations"]["purchase"])
        for key, value in (("world_credits_after", 1000), ("world_credits_after", -1), ("price", 0),
                           ("price", True), ("native_item_count", 0), ("item", "not-an-id")):
            self.client["observations"]["purchase"] = {**original, key: value}
            with self.subTest(key=key, value=value), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_food_receipt_cannot_route_to_private_gold_or_omit_credits_identity(self):
        original = copy.deepcopy(self.client["observations"]["purchase"])
        for key, value in (("currency", "System Gold"), ("currency", None), ("system_gold_after", 7313.0),
                           ("system_gold_before", 0), ("system_gold_before", True), ("system_gold_after", None)):
            self.client["observations"]["purchase"] = {**original, key: value}
            with self.subTest(key=key, value=value), self.assertRaises(food.FoodEvidenceError):
                self.rendered()
        legacy = {**original, "wallet_before": 1000, "wallet_after": 994}
        legacy.pop("world_credits_before")
        legacy.pop("world_credits_after")
        self.client["observations"]["purchase"] = legacy
        with self.assertRaises(food.FoodEvidenceError):
            self.rendered()

    def test_two_balances_must_survive_the_same_actual_rejoin(self):
        original = copy.deepcopy(self.client["observations"])
        for key, value in (("system_gold_after_rejoin", 7318.0), ("system_gold_after_rejoin", None),
                           ("system_gold_before", -1), ("system_gold_after", float("nan")),
                           ("world_credits_after_rejoin", 1000), ("world_credits_after_rejoin", None),
                           ("world_credits_before", 1001), ("world_credits_after", True), ("currency", "gold")):
            self.client["observations"] = {**original, key: value}
            with self.subTest(key=key, value=value), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_currency_backend_is_exact_and_persists_across_rejoin(self):
        original = copy.deepcopy(self.client["observations"])
        for key, value in (("currency_backend", None), ("currency_backend", "lightmanscurrency"),
                           ("currency_backend_after_rejoin", "lightmanscurrency"), ("lightmanscurrency_version", None)):
            self.client["observations"] = {**original, key: value}
            with self.subTest(key=key), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_lightman_client_requires_preserve_native_selection_and_exact_native_version(self):
        lock = json.loads((self.root / food.CURRENCY_LOCK).read_text())
        version = next(mod["modVersion"] for mod in lock["mods"] if mod["modId"] == "lightmanscurrency")
        observed = self.client["observations"]
        observed.update(currency_backend="lightmanscurrency", currency_backend_after_rejoin="lightmanscurrency",
                        lightmanscurrency_version=version)
        creation = observed["currency_creation"]
        creation.update(label_sequence=["Money: Credits (bank)", "Money: Classic Gold", "Money: Credits (bank)"],
                        configuration="preserve", configuration_after_rejoin="preserve", unselected_backend="legacy",
                        authority_before_funding="lightmanscurrency", authority_after_rejoin="lightmanscurrency")
        result = self.rendered("lightmanscurrency")
        self.assertEqual("lightmanscurrency", result["fixture"]["currency_backend"])
        self.assertEqual(version, result["fixture"]["lightmanscurrency_version"])
        with self.assertRaises(food.FoodEvidenceError):
            self.rendered()
        for invalid in ("", version + "-changed"):
            observed["lightmanscurrency_version"] = invalid
            with self.subTest(version=invalid), self.assertRaises(food.FoodEvidenceError):
                self.rendered("lightmanscurrency")
        observed["lightmanscurrency_version"] = version
        for forced in ("lightmanscurrency", "builtin", "legacy", None):
            creation.update(configuration=forced, configuration_after_rejoin=forced, unselected_backend=forced)
            with self.subTest(configuration=forced), self.assertRaisesRegex(food.FoodEvidenceError, "preserve"):
                self.rendered("lightmanscurrency")

    def test_client_cannot_skip_saved_world_physical_sites_meals_or_fixture(self):
        original = copy.deepcopy(self.client["observations"])
        for key, value in (("actual_save_rejoin", False), ("physical_sites", []), ("meal_items", []),
                           ("food_runtime", False), ("food_mods", {}), ("placed_blocks", 0)):
            self.client["observations"] = {**original, key: value}
            with self.subTest(key=key), self.assertRaises(food.FoodEvidenceError):
                self.rendered()

    def test_duplicate_json_members_are_not_silently_overwritten(self):
        self.witness.write_text('{"schema":1,"schema":1}')
        with self.assertRaisesRegex(food.FoodEvidenceError, "Duplicate JSON"):
            self.native()

    def test_cli_writes_machine_readable_success_and_failure_with_nonzero_exit(self):
        output = self.root / "summary/native.json"
        args = ["native", "--root", str(self.root), "--xml", str(self.xml), "--source-sha", SOURCE,
                "--output", str(output)]
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(0, food.main(args))
            self.assertEqual("passed", json.loads(output.read_text())["status"])
            self.write_native(self.names[1:])
            self.assertEqual(1, food.main(args))
        failure = json.loads(output.read_text())
        self.assertEqual("failed", failure["status"])
        self.assertIn("exactly once", failure["error"])


if __name__ == "__main__":
    unittest.main()
