"""Adversarial gates for the separate genuine native God acquisition receipt."""
import copy
import hashlib
import json
from pathlib import Path
import sys
import subprocess
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_god_acquisition import FLAGS, LEDGERS, MANIFEST_SOURCES, TEST, WORLD, assert_clean_source, verify_evidence, verify_report, verify_run, verify_source_manifest


class GodAcquisitionEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.directory = Path(self.temp.name) / WORLD
        self.directory.mkdir()
        self.xml = self.directory / "gametest-results.xml"
        self.xml.write_text(f'<testsuite><testcase name="{TEST}" classname="huntersgates:empty" time="1.5"/></testsuite>')
        inventory = b"original compressed inventory test bytes"
        (self.directory / "god-acquired-inventory.nbt").write_bytes(inventory)
        self.row = dict.fromkeys(FLAGS, True)
        self.row.update(schema=1, status="pass", scope="native_god_acquisition", test=TEST,
                        world_directory=WORLD, fixture_level=350, fixture_stats=3000,
                        native_licence=6, native_threat=9, actual_death_events=1, actual_drop_events=1,
                        core_count=1, crystal_receipts=1, treasure_receipts=1, forced_rng=False,
                        dungeon="slrdungeons:the_absolute_being", dimension="sololeveling:dungeon_dimension_s",
                        room="slrdungeons:the_absolute_being_lair", boss_type="slrdungeons:that_which_made_them",
                        encounter="r13:boss", marker="r13:boss_spawn", boss_initial_health=2000.0,
                        native_activation="loaded_marker_chunks",
                        boss_initial_max_health=2000.0, native_player_attacks=7, native_damage_hits=6,
                        native_attack_events=8, native_attack_cancellations=0, native_incoming_events=6,
                        native_incoming_cancellations=0, fixture_weapon="slrdungeons:divine_blade",
                        native_solo_power=1_000_000, native_solo_requirement=500_000,
                        native_damage=2000.0, native_attack_attribute=450.0, native_elapsed_ticks=260,
                        fixture_loaded_chunks=9, crystal_outcome="NONE", treasure_outcome="NONE",
                        inventory_sha256=hashlib.sha256(inventory).hexdigest(), saved_data_sha256={})
        for name in ("fresh_world_run", "gate", "instance", "finder", "boss", "core_identity"):
            self.row[name] = str(uuid.uuid4())
        (self.directory / "fresh-world.marker").write_text(self.row["fresh_world_run"] + "\n")
        data = self.directory / "world/data"
        data.mkdir(parents=True)
        for name in LEDGERS:
            raw = ("original " + name).encode()
            (data / (name + ".dat")).write_bytes(raw)
            self.row["saved_data_sha256"][name] = hashlib.sha256(raw).hexdigest()
        self.source_root = Path(self.temp.name) / "compiled-source"
        profile = "pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
        compiled_prefix = "addon/build/classes/java/gameTest-" + profile + "/com/huntersandgates/test/"
        self.manifest = {"schema": 1, "fresh_world_run": self.row["fresh_world_run"], "runtime_profile": profile,
                         "source_files": {}, "compiled_files": {}}
        compiled = ("addon/build/classes/java/main/com/huntersandgates/equipment/NativeAegisDiscovery.class",
                    compiled_prefix + "NativeSocietyGodAcquisitionGameTests.class",
                    compiled_prefix + "mixin/DiagnosticGameTestFilterMixin.class")
        for group, paths in (("source_files", MANIFEST_SOURCES), ("compiled_files", compiled)):
            for relative in paths:
                raw = ("original test bytes " + relative).encode()
                path = self.source_root / relative
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(raw)
                self.manifest[group][relative] = hashlib.sha256(raw).hexdigest()
        self.manifest_path = self.directory / "god-acquisition-source.json"
        self.manifest_path.write_text(json.dumps(self.manifest))
        self.write_evidence()

    def write_evidence(self):
        (self.directory / "god-acquisition-evidence.json").write_text(json.dumps(self.row))

    def test_exact_required_native_result_accepts_honest_empty_rolls(self):
        result, files = verify_run(self.directory)
        self.assertEqual((result["passed"], result["crystal_outcome"], result["treasure_outcome"]), (1, "NONE", "NONE"))
        self.assertEqual(len(files), 9)
        self.assertNotIn("source_commit", result)
        self.assertFalse(result["workspace_bytes_verified"])
        verified, _ = verify_run(self.directory, self.source_root)
        self.assertTrue(verified["workspace_bytes_verified"])

    def test_zero_duplicate_extra_and_wrong_cases_cannot_green(self):
        case = f'<testcase name="{TEST}" classname="huntersgates:empty"/>'
        for text in ("", case + case, case + '<testcase name="unrelated"/>', case.replace(TEST, "controlled_custody"),
                     case.replace("huntersgates:empty", "minecraft:empty")):
            with self.subTest(text=text):
                self.xml.write_text("<testsuite>" + text + "</testsuite>")
                with self.assertRaises(ValueError):
                    verify_report(self.xml)

    def test_failed_optional_skipped_or_aggregate_error_is_not_success(self):
        for child in ("failure", "error", "skipped"):
            for placement in (f'<testcase name="{TEST}" classname="huntersgates:empty"><{child}/></testcase>',
                              f'<testcase name="{TEST}" classname="huntersgates:empty"/><{child}/>'):
                with self.subTest(child=child, placement=placement):
                    self.xml.write_text("<testsuite>" + placement + "</testsuite>")
                    with self.assertRaises(ValueError):
                        verify_report(self.xml)
        self.xml.write_text(f'<testsuite failures="1"><testcase name="{TEST}" classname="huntersgates:empty"/></testsuite>')
        with self.assertRaises(ValueError):
            verify_report(self.xml)

    def test_each_actual_acquisition_claim_is_mandatory(self):
        for flag in FLAGS:
            for value in (False, None, 1, "true"):
                with self.subTest(flag=flag, value=value):
                    row = copy.deepcopy(self.row)
                    row[flag] = value
                    with self.assertRaises(ValueError):
                        verify_evidence(row)

    def test_no_forced_reward_no_reduced_boss_and_real_damage_required(self):
        changes = ({"forced_rng": True}, {"boss_initial_health": 1}, {"boss_initial_max_health": 3000},
                   {"native_damage": 0}, {"native_damage": float("nan")}, {"native_damage_hits": 0},
                   {"native_player_attacks": 0}, {"native_attack_attribute": 0}, {"native_damage_hits": 8},
                   {"actual_death_events": 2}, {"actual_drop_events": 0}, {"core_count": 2},
                   {"crystal_receipts": 2}, {"treasure_receipts": True}, {"fixture_loaded_chunks": 17},
                   {"crystal_outcome": "FORCED_GOD"}, {"treasure_outcome": ""}, {"native_licence": 9})
        for change in changes:
            with self.subTest(change=change):
                row = copy.deepcopy(self.row)
                row.update(change)
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_original_world_identity_and_saved_bytes_cannot_be_substituted(self):
        (self.directory / "fresh-world.marker").write_text(str(uuid.uuid4()))
        with self.assertRaisesRegex(ValueError, "another disposable"):
            verify_run(self.directory)
        (self.directory / "fresh-world.marker").write_text(self.row["fresh_world_run"])
        (self.directory / "god-acquired-inventory.nbt").write_bytes(b"replacement")
        with self.assertRaisesRegex(ValueError, "inventory bytes"):
            verify_run(self.directory)

    def test_each_original_ledger_hash_is_required(self):
        for name in LEDGERS:
            path = self.directory / "world/data" / (name + ".dat")
            original = path.read_bytes()
            path.write_bytes(original + b"changed")
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "SavedData bytes"):
                verify_run(self.directory)
            path.write_bytes(original)

    def test_distinct_native_provenance_is_required(self):
        for change in ({"boss": self.row["finder"]}, {"instance": "no-instance"}, {"marker": ""},
                       {"dungeon": "slrdungeons:blood_catacombs"}, {"room": "slrdungeons:the_absolute_being_hall"},
                       {"boss_type": "minecraft:husk"}):
            with self.subTest(change=change):
                row = copy.deepcopy(self.row)
                row.update(change)
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_disclosed_native_prerequisite_and_real_gate_qualification_are_required(self):
        for change in ({"fixture_weapon": "minecraft:netherite_sword"}, {"native_solo_power": 1},
                       {"native_solo_requirement": 0}, {"native_damage_hits": 7},
                       {"native_attack_events": 0}, {"native_incoming_events": 0}):
            with self.subTest(change=change):
                row = copy.deepcopy(self.row)
                row.update(change)
                with self.assertRaises(ValueError):
                    verify_evidence(row)

    def test_fresh_run_is_explicit_and_default_suite_remains_unfiltered(self):
        root = Path(__file__).resolve().parents[1]
        build = (root / "addon/build.gradle").read_text()
        self.assertIn("godAcquisitionGameTest {", build)
        self.assertIn("delete directory", build[build.index("def prepareGodAcquisitionEnvironment"):])
        self.assertIn("systemProperty 'huntersgates.godAcquisition', 'true'", build)
        self.assertIn("systemProperty 'huntersgates.gameTestFilter', '^huntersgates:god_native_acquisition$'", build)
        source = (root / "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGodAcquisitionGameTests.java").read_text()
        self.assertIn("if (!Boolean.getBoolean(PROPERTY)) return List.of();", source)
        self.assertIn('TEST, "huntersgates:empty", 12_000, 0, true', source)
        mixin = (root / "addon/src/gameTest/java/com/huntersandgates/test/mixin/DiagnosticGameTestFilterMixin.java").read_text()
        self.assertIn("selected.size()!=1||!selected.getFirst().required()", mixin)
        self.assertIn("if(expression.isEmpty())return;", mixin)
        preparation = build[build.index("def prepareGodAcquisitionEnvironment"):]
        self.assertIn("dependsOn tasks.named('compileGameTestJava'), tasks.named('processGameTestResources'), tasks.named('classes')", preparation)
        self.assertIn("god-acquisition-source.json", preparation)

    def test_compiled_sources_and_loaded_class_bytes_are_bound_to_fresh_run(self):
        for group in ("source_files", "compiled_files"):
            relative = next(iter(self.manifest[group]))
            original = (self.source_root / relative).read_bytes()
            (self.source_root / relative).write_bytes(original + b"changed after compile")
            with self.subTest(group=group), self.assertRaisesRegex(ValueError, "bytes changed after compilation"):
                verify_run(self.directory, self.source_root)
            (self.source_root / relative).write_bytes(original)
        changed = copy.deepcopy(self.manifest)
        changed["fresh_world_run"] = str(uuid.uuid4())
        self.manifest_path.write_text(json.dumps(changed))
        with self.assertRaisesRegex(ValueError, "another fresh"):
            verify_source_manifest(self.manifest_path, self.row["fresh_world_run"])

    def test_current_runtime_profiles_keep_exact_source_and_class_hashes(self):
        original_profile = self.manifest["runtime_profile"]
        for cities in ("cities", "no-cities"):
            for transport in ("transport", "no-transport"):
                for provider in ("-legacy-city-provider",):
                    profile = f"pack-{cities}-{transport}-society{provider}-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
                    with self.subTest(profile=profile):
                        manifest = copy.deepcopy(self.manifest)
                        manifest["runtime_profile"] = profile
                        manifest["compiled_files"] = {}
                        for relative, digest in self.manifest["compiled_files"].items():
                            selected = relative.replace(original_profile, profile)
                            path = self.source_root / selected
                            path.parent.mkdir(parents=True, exist_ok=True)
                            path.write_bytes((self.source_root / relative).read_bytes())
                            manifest["compiled_files"][selected] = digest
                        self.manifest_path.write_text(json.dumps(manifest))
                        result, _ = verify_run(self.directory, self.source_root)
                        self.assertEqual(result["runtime_profile"], profile)
                        self.assertTrue(result["workspace_bytes_verified"])
                        for relative in (*MANIFEST_SOURCES[:3],
                                         next(path for path in manifest["compiled_files"] if "/gameTest-" in path)):
                            path = self.source_root / relative
                            original = path.read_bytes()
                            path.write_bytes(original + b"changed after compile")
                            with self.subTest(changed=relative), self.assertRaisesRegex(ValueError, "bytes changed after compilation"):
                                verify_run(self.directory, self.source_root)
                            path.write_bytes(original)

    def test_unpinned_profiles_remain_rejected_with_matching_class_paths(self):
        profile = "pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
        rejected = (
            profile.replace("pack-", "minimal-", 1),
            profile.replace("-society-", "-no-society-"),
            profile.replace("legacy-city-provider", "city-provider-preview"),
            profile.replace("legacy-city-provider", "other-city-provider"),
            profile.replace("-no-tacz", "-tacz"),
            *(profile.replace("-no-tacz", f"-{option}-no-tacz") for option in (
                "tellus-terrain", "native-civilization", "native-construction", "original-architecture",
                "native-furnishings-original", "facility-proof", "currency-candidate")),
            profile + "-development-compatibility", profile + "-unexpected", profile + "\n",
        )
        for selected in rejected:
            with self.subTest(profile=selected):
                manifest = copy.deepcopy(self.manifest)
                manifest["runtime_profile"] = selected
                manifest["compiled_files"] = {
                    path.replace(self.manifest["runtime_profile"], selected): digest
                    for path, digest in self.manifest["compiled_files"].items()
                }
                self.manifest_path.write_text(json.dumps(manifest))
                with self.assertRaisesRegex(ValueError, "wrong pinned runtime profile"):
                    verify_source_manifest(self.manifest_path, self.row["fresh_world_run"])

    def test_declared_profile_cannot_reuse_other_profile_compiled_classes(self):
        manifest = copy.deepcopy(self.manifest)
        manifest["compiled_files"] = {
            path.replace(manifest["runtime_profile"], manifest["runtime_profile"].replace("-legacy-city-provider", "")): digest
            for path, digest in manifest["compiled_files"].items()
        }
        self.manifest_path.write_text(json.dumps(manifest))
        with self.assertRaisesRegex(ValueError, "mixes native runtime profiles"):
            verify_source_manifest(self.manifest_path, self.row["fresh_world_run"])

    def test_manifest_requires_current_baseline_profile_dimensions(self):
        baseline = self.manifest["runtime_profile"]
        rejected = (
            "pack-cities-transport-society-no-tacz",
            baseline.replace("-no-food-mods", "-food-mods"),
            baseline.replace("-no-currency-mod", "-currency-mod"),
            baseline.replace("-preserve-", "-legacy-"),
            baseline.replace("-preserve-", "-builtin-"),
            baseline.replace("-preserve-", "-lightmanscurrency-"),
            baseline.replace("-baseline-", "-food-tests-"),
            baseline.replace("-baseline-", "-currency-tests-"),
            baseline.replace("-society-", "-no-society-"),
            baseline.replace("-no-tacz", "-tacz"),
            baseline + "-extra",
        )
        for profile in rejected:
            with self.subTest(profile=profile):
                value = copy.deepcopy(self.manifest)
                value["runtime_profile"] = profile
                self.manifest_path.write_text(json.dumps(value))
                with self.assertRaisesRegex(ValueError, "wrong pinned runtime profile"):
                    verify_source_manifest(self.manifest_path, self.row["fresh_world_run"])

    def test_current_baseline_retains_all_accepted_city_transport_variants(self):
        baseline = self.manifest["runtime_profile"]
        for cities in ("cities", "no-cities"):
            for transport in ("transport", "no-transport"):
                profile = (f"pack-{cities}-{transport}-society-legacy-city-provider-no-food-mods"
                           "-no-currency-mod-preserve-baseline-no-tacz")
                with self.subTest(profile=profile):
                    value = copy.deepcopy(self.manifest)
                    value["runtime_profile"] = profile
                    value["compiled_files"] = {
                        path.replace("gameTest-" + baseline + "/", "gameTest-" + profile + "/"): digest
                        for path, digest in value["compiled_files"].items()
                    }
                    self.manifest_path.write_text(json.dumps(value))
                    self.assertEqual(
                        verify_source_manifest(self.manifest_path, self.row["fresh_world_run"])["runtime_profile"],
                        profile,
                    )
    def test_missing_test_source_or_wrong_compiled_profile_cannot_pass(self):
        for mutation in (
            lambda value: value["source_files"].pop(MANIFEST_SOURCES[-2]),
            lambda value: value["compiled_files"].clear(),
            lambda value: value["compiled_files"].update({"addon/build/classes/java/gameTest-stale/Unexpected.class": "f" * 64}),
            lambda value: value["source_files"].update({"../outside.java": "f" * 64}),
        ):
            value = copy.deepcopy(self.manifest)
            mutation(value)
            self.manifest_path.write_text(json.dumps(value))
            with self.assertRaises(ValueError):
                verify_source_manifest(self.manifest_path, self.row["fresh_world_run"])

    def manifest_with_profile(self, profile):
        value = copy.deepcopy(self.manifest)
        old = value["runtime_profile"]
        value["runtime_profile"] = profile
        value["compiled_files"] = {path.replace("gameTest-" + old + "/", "gameTest-" + profile + "/"): digest
                                   for path, digest in value["compiled_files"].items()}
        return value

    def test_only_current_explicit_legacy_profiles_qualify_acquisition_sources(self):
        for city in ("cities", "no-cities"):
            for transport in ("transport", "no-transport"):
                profile = f"pack-{city}-{transport}-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
                with self.subTest(profile=profile):
                    self.manifest_path.write_text(json.dumps(self.manifest_with_profile(profile)))
                    result = verify_source_manifest(self.manifest_path, self.row["fresh_world_run"])
                    self.assertEqual(result["runtime_profile"], profile)

    def test_old_or_optional_provider_profiles_cannot_substitute_for_legacy_acquisition(self):
        baseline = self.manifest["runtime_profile"]
        profiles = (
            "pack-cities-transport-society-no-tacz",
            "pack-cities-transport-society-legacy-city-provider-no-tacz",
            "pack-cities-transport-society-no-food-mods-no-currency-mod-preserve-baseline-no-tacz",
            "pack-cities-transport-society-city-provider-preview-no-tacz",
            "pack-cities-transport-society-city-provider-preview-tellus-terrain-no-tacz",
            "pack-cities-transport-society-legacy-city-provider-tellus-terrain-no-tacz",
            "pack-cities-transport-society-legacy-city-provider-currency-candidate-no-tacz",
            "pack-cities-transport-society-legacy-city-provider-tacz",
            baseline.replace("-legacy-city-provider-", "-city-provider-preview-"),
            baseline.replace("-legacy-city-provider-", "-city-provider-preview-tellus-terrain-"),
            baseline.replace("-legacy-city-provider-", "-legacy-city-provider-tellus-terrain-"),
            baseline.replace("-no-tacz", "-currency-candidate-no-tacz"),
            baseline.replace("-society-", "-no-society-"),
            baseline.replace("pack-", "minimal-", 1),
        )
        for profile in profiles:
            with self.subTest(profile=profile):
                # Move the compiled directory together with the label so this
                # proves profile exclusion, not merely a mismatched path.
                self.manifest_path.write_text(json.dumps(self.manifest_with_profile(profile)))
                with self.assertRaisesRegex(ValueError, "wrong pinned runtime profile"):
                    verify_source_manifest(self.manifest_path, self.row["fresh_world_run"])

    def test_exact_source_receipt_rejects_staged_unstaged_and_untracked_code(self):
        root = Path(self.temp.name) / "source"
        root.mkdir()
        subprocess.run(["git", "init", "-q"], cwd=root, check=True, capture_output=True)
        source = root / "addon/src/main/java/NativeSource.java"
        source.parent.mkdir(parents=True)
        source.write_text("original source\n")
        subprocess.run(["git", "add", "addon"], cwd=root, check=True, capture_output=True)
        subprocess.run(["git", "-c", "user.name=HG Test", "-c", "user.email=test@example.invalid",
                        "commit", "-qm", "Original test source"], cwd=root, check=True, capture_output=True)
        commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip()
        self.assertEqual(assert_clean_source(root, commit), commit)
        source.write_text("changed source\n")
        with self.assertRaisesRegex(ValueError, "staged or unstaged"):
            assert_clean_source(root, commit)
        subprocess.run(["git", "add", "addon"], cwd=root, check=True, capture_output=True)
        with self.assertRaisesRegex(ValueError, "staged or unstaged"):
            assert_clean_source(root, commit)
        subprocess.run(["git", "restore", "--staged", "addon"], cwd=root, check=True, capture_output=True)
        source.write_text("original source\n")
        new = source.with_name("NewUncheckedSource.java")
        new.write_text("new source\n")
        with self.assertRaisesRegex(ValueError, "untracked"):
            assert_clean_source(root, commit)
        new.unlink()
        self.assertEqual(assert_clean_source(root, commit), commit)


if __name__ == "__main__":
    unittest.main()
