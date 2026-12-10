"""Reader failure controls use synthetic documents; they are not native execution evidence."""
from copy import deepcopy
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch
import uuid

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import packlib
import verify_optional_society as reader


class OptionalSocietyEvidenceTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="optional-society-reader-")
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name).resolve()
        self.directory = self.root / reader.DIRECTORY
        self.directory.mkdir()
        self.value = reader.inventory()
        self.source, self.tree, self.run = "a" * 40, "b" * 40, str(uuid.uuid4())
        (self.directory / "optional-society.marker").write_text(self.run + "\n")
        self.host_path = self.directory / "optional-society-host.json"
        self.witness_path = self.directory / "optional-society-runtime.json"
        self.host = {"schema": 1, "kind": "optional_society_host_v1", "source_commit": self.source,
                     "source_tree": self.tree, "run_id": self.run, "profile": "legacy", "runtime_profile": reader.RUNTIME_PROFILE,
                     "prepared_utc": "2026-12-10T12:00:00Z", "inventory_sha256": reader.digest(reader.INVENTORY),
                     "filter": reader.selection(self.value), "runtime_flags": dict(reader.FLAGS), "component_only": True}
        mods = {name: "reader-fixture" for name in self.value["required_mods"]}
        mods.update(minecraft="1.21.1", neoforge="21.1.259")
        self.witness = {"schema": 1, "kind": "optional_society_runtime_v1", "status": "stopped", "profile": "legacy",
                        "component_only": True, "source_commit": self.source, "run_id": self.run, "pid": 123,
                        "runtime_profile": reader.RUNTIME_PROFILE, "inventory_sha256": reader.digest(reader.INVENTORY),
                        "started_utc": "2026-12-10T12:00:01Z", "stopped_utc": "2026-12-10T12:00:02Z",
                        "loaded_mods": mods, "selected": deepcopy(self.value["cases"]), "game_test_server": True,
                        "native_profile_loaded": True, "absence_rechecked_after_tests": True,
                        "unavailable_classes": {loader: list(reader.SOCIETY_CLASSES) for loader in ("production", "test", "context")}}
        self.xml_path = self.directory / "gametest-results.xml"
        self.xml = '<testsuite failures="0">' + ''.join(
            '<testcase name="' + row["name"] + '" time="0.001"/>' for row in self.value["cases"]) + '</testsuite>'
        self.xml_path.write_text(self.xml)
        self.log_path = self.directory / "logs/latest.log"
        self.log_path.parent.mkdir()
        self.log = '\n'.join('HG_OPTIONAL_SOCIETY_ABSENCE_' + phase + ' run=' + self.run + ' source=' + self.source
                             + ' original_cases=10' for phase in ('STARTED', 'STOPPED'))
        self.log += '\nAll 10 required tests passed :)\nGame test server shutting down\n'
        self.log_path.write_text(self.log)
        self.launch = self.root / "launch-console.log"
        self.launch.write_text('Linked 120 GameTest holders in ' + reader.RUNTIME_PROFILE + ' using isolated compiled output.\n')
        self.save()

    def save(self):
        self.host_path.write_text(json.dumps(self.host))
        self.witness["host_sha256"] = reader.digest(self.host_path)
        self.witness_path.write_text(json.dumps(self.witness))

    def verify(self):
        return reader.verify(self.directory, self.source, self.launch, source_tree=self.tree)

    def test_complete_parser_fixture_remains_legacy_component_only(self):
        result = self.verify()
        self.assertEqual(result["original_cases"], 10)
        self.assertEqual(result["profile"], "legacy")
        self.assertFalse(result["qualification"])
        self.assertFalse(result["release_ready"])
        self.assertEqual(len(result["original_evidence"]), 7)

    def test_conditional_portal_success_without_native_absence_witness_is_rejected(self):
        self.witness_path.unlink()
        with self.assertRaisesRegex(ValueError, "Missing or unbounded"):
            self.verify()

    def test_unclosed_failed_or_nonlegacy_native_witness_never_counts(self):
        original = deepcopy(self.witness)
        for key, value in (("status", "started"), ("status", "failed"), ("profile", "alpha1-awakening-v1"),
                           ("absence_rechecked_after_tests", False), ("native_profile_loaded", False),
                           ("game_test_server", False), ("component_only", False), ("error", "native failure")):
            with self.subTest(key=key, value=value):
                self.witness = {**deepcopy(original), key: value}
                self.save()
                with self.assertRaisesRegex(ValueError, "complete original legacy runtime"):
                    self.verify()

    def test_actual_native_mod_presence_cannot_be_masked_by_the_filter_or_xml(self):
        original = deepcopy(self.witness)
        for mod in ("hunter_society", "lostcities", "automobility", "mtr", "simpleplanes", "waystones"):
            with self.subTest(mod=mod):
                self.witness = deepcopy(original)
                self.witness["loaded_mods"][mod] = "unexpected"
                self.save()
                with self.assertRaisesRegex(ValueError, "Actual native ModList"):
                    self.verify()

    def test_missing_original_core_mod_or_changed_loader_is_rejected(self):
        for mod in ("sololeveling", "huntersgates_test", "neoforge"):
            with self.subTest(mod=mod):
                previous = self.witness["loaded_mods"].pop(mod)
                self.save()
                with self.assertRaisesRegex(ValueError, "Actual native ModList"):
                    self.verify()
                self.witness["loaded_mods"][mod] = previous
        self.witness["loaded_mods"]["neoforge"] = "different"
        self.save()
        with self.assertRaisesRegex(ValueError, "Actual native ModList"):
            self.verify()

    def test_every_actual_class_loader_must_prove_the_original_society_types_absent(self):
        original = deepcopy(self.witness)
        for loader in ("production", "test", "context"):
            with self.subTest(loader=loader):
                self.witness = deepcopy(original)
                self.witness["unavailable_classes"][loader].pop()
                self.save()
                with self.assertRaisesRegex(ValueError, "Society native classes"):
                    self.verify()

    def test_stale_source_run_tree_or_host_runtime_selection_is_rejected(self):
        original = deepcopy(self.host)
        for key, value in (("source_commit", "c" * 40), ("source_tree", "c" * 40), ("run_id", str(uuid.uuid4())),
                           ("runtime_flags", {**reader.FLAGS, "withoutSociety": "false"}), ("filter", "^.*$"),
                           ("inventory_sha256", "f" * 64)):
            with self.subTest(key=key):
                self.host = {**deepcopy(original), key: value}
                self.save()
                with self.assertRaisesRegex(ValueError, "host identity must agree"):
                    self.verify()

    def test_native_selection_must_match_every_original_metadata_row(self):
        original = deepcopy(self.witness)
        variants = [self.value["cases"][:-1], [self.value["cases"][0]] * 10,
                    [{**self.value["cases"][0], "timeout_ticks": 200}, *self.value["cases"][1:]],
                    [{**self.value["cases"][0], "setup_ticks": False}, *self.value["cases"][1:]],
                    [{**self.value["cases"][0], "required": False}, *self.value["cases"][1:]]]
        for selected in variants:
            self.witness = {**deepcopy(original), "selected": selected}
            self.save()
            with self.assertRaisesRegex(ValueError, "Original native selection"):
                self.verify()

    def test_partial_extra_or_repeated_original_xml_never_qualifies(self):
        first = self.value["cases"][0]["name"]
        for change in (self.xml.replace('<testcase name="' + first + '" time="0.001"/>', ''),
                       self.xml.replace(first, 'differentcase'),
                       self.xml.replace('</testsuite>', '<testcase name="' + first + '" time="0.001"/></testsuite>')):
            self.xml_path.write_text(change)
            with self.assertRaisesRegex(ValueError, "Every exact original native case"):
                self.verify()

    def test_failure_error_skip_and_summary_disable_are_never_success(self):
        for kind in ("failure", "error", "skipped"):
            self.xml_path.write_text(self.xml.replace('time="0.001"/>', 'time="0.001"><' + kind + '/></testcase>', 1))
            with self.assertRaisesRegex(ValueError, "failed, errored or skipped"):
                self.verify()
        self.xml_path.write_text(self.xml.replace('failures="0"', 'disabled="1"'))
        with self.assertRaisesRegex(ValueError, "summary contains disabled"):
            self.verify()

    def test_native_crash_after_complete_xml_is_rejected(self):
        self.log_path.write_text(self.log + 'Game test server crashed\n')
        with self.assertRaisesRegex(ValueError, "runtime reported a crash"):
            self.verify()

    def test_original_lifecycle_and_all_required_outcomes_are_both_mandatory(self):
        for text in ('HG_OPTIONAL_SOCIETY_ABSENCE_STOPPED', 'All 10 required tests passed :)', 'Game test server shutting down'):
            self.log_path.write_text(self.log.replace(text, 'missing'))
            with self.assertRaises(ValueError):
                self.verify()

    def test_linkage_only_in_a_different_profile_cannot_prove_actual_absence(self):
        self.launch.write_text('Linked 120 GameTest holders in pack-society using isolated compiled output.\n')
        with self.assertRaisesRegex(ValueError, "source/classpath linkage"):
            self.verify()

    def test_host_rewrite_after_native_observation_cannot_rebind_the_result(self):
        self.host["prepared_utc"] = "2026-12-10T11:59:59Z"
        self.host_path.write_text(json.dumps(self.host))
        with self.assertRaisesRegex(ValueError, "complete original legacy runtime"):
            self.verify()

    def test_linked_original_xml_is_refused(self):
        original = self.root / "original.xml"
        original.write_text(self.xml)
        self.xml_path.unlink()
        try:
            self.xml_path.symlink_to(original)
        except (OSError, NotImplementedError):
            self.skipTest("This platform does not grant symlink creation for the reader refusal control")
        with self.assertRaisesRegex(ValueError, "linked or redirected"):
            self.verify()

    def test_duplicate_json_owner_fields_are_refused(self):
        text = self.witness_path.read_text()
        self.witness_path.write_text(text.replace('"schema": 1', '"schema": 1, "schema": 1'))
        with self.assertRaises(packlib.PackError):
            self.verify()

    def test_fresh_directory_preparation_preserves_every_existing_byte(self):
        directory = self.root / "checkout/addon/build" / reader.DIRECTORY
        directory.mkdir(parents=True)
        retained = directory / "gametest-results.xml"
        retained.write_bytes(b"original failure evidence")
        with patch.object(reader, "source_identity") as source:
            with self.assertRaisesRegex(ValueError, "preserve all earlier evidence"):
                reader.prepare(self.root / "checkout", self.source, directory)
            source.assert_not_called()
        self.assertEqual(retained.read_bytes(), b"original failure evidence")


if __name__ == "__main__":
    unittest.main()
