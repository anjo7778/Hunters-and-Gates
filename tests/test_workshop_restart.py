"""Negative controls for the evidence gate, not simulated native recovery passes."""
from copy import deepcopy
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

SPEC = importlib.util.spec_from_file_location("verify_workshop_restart", Path(__file__).resolve().parents[1] / "tools/verify_workshop_restart.py")
gate = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(gate)


def prepared_manifest(profile):
    """Complete checker input only; these hashes are not native run evidence."""
    sources={f"addon/src/manifest-fixture/Source{index}.java":"a"*64 for index in range(100)}
    sources.update({"addon/src/manifest-fixture/"+name:"b"*64 for name in (
        "NativeSocietyWorkshopRestartGameTests.java", "WorkshopRestartServer.java", "WorkshopRestartProbe.java",
        "WorkshopRestartCheckpointMixin.java", "WorkshopScheduler.java", "WorkshopSaveCheckpoint.java", "AtomicSocietySave.java")})
    prefix="addon/build/classes/java/gameTest-"+profile+"/com/huntersandgates/test/"
    compiled={prefix+f"ManifestFixture{index}.class":"c"*64 for index in range(100)}
    compiled[prefix+"NativeSocietyWorkshopRestartGameTests.class"]="d"*64
    names=["SLR1.3.3.jar","SLHS-1.0.11.jar",*(f"manifest-fixture-{index}.jar" for index in range(8))]
    folders="huntersgates%%fixture-main;huntersgates_test%%"+prefix
    return {"schema":1,"runtime_profile":profile,"source_files":sources,"compiled_files":compiled,
            "runtime_mods":[{"name":name,"sha256":"e"*64} for name in names],
            "launch":{"main_class":"net.neoforged.devlaunch.Main",
                      "classpath":["fixture-runtime/"+name for name in names],
                      "jvm_provider_arguments":["-Dfml.modFolders="+folders],"mod_classes":folders,
                      "argument_files_sha256":{"addon/build/fixture-vm.txt":"f"*64,
                                               "addon/build/fixture-program.txt":"1"*64}}}


def pair(cut="staged_witness"):
    identities = [f"00000000-0000-4000-8000-{number:012d}" for number in range(1, 8)]
    owners = {name: "a" * 64 for name in (
        "level.dat", "data/hunter_society.dat", "data/huntersgates_countries.dat", "data/huntersgates_infrastructure.dat",
        "data/huntersgates_modern_world.dat",
        "playerdata/" + identities[2] + ".dat", "region/r.1.1.mca", "entities/r.1.1.mca")}
    common = {"schema": 1, "run": identities[0], "cut": cut, "provider": "sun.nio.fs.WindowsFileSystemProvider",
              "file_store": "NTFS", "os": "Windows 11", "java": "21.0.13", "world": "C:/test/native-world",
              "native_seed": 606, "baseline_time": 4, "interruption_time": 1004,
              "original_hunter": identities[1], "original_supplier": identities[2], "original_body": identities[3],
              "original_lots": identities[4:7], "original_job": "00000000-0000-4000-8000-000000000008",
              "modern_generation_policy": {"schema": 3, "policy": "modern_world_v3_ordered_feature_inputs",
                                           "enabled": False, "healthy": True, "cities": "", "roads": "",
                                           "facilities": "", "construction": "", "rail": ""},
              "checkpoint_observations": [{"owner": "society", "tick": 1004, "success": True, "nanos": 1000}]}
    fault = {**deepcopy(common), "stage": "fault", "status": "interrupted_at_verified_barrier", "pid": 100,
             "process_started": "2026-12-03T12:00:00Z", "halt_code": 73, "graceful_shutdown": False,
             "fault_owner_sha256": deepcopy(owners), "fault_nbt_sha256": "b" * 64,
             "baseline_owner_sha256": deepcopy(owners), "modern_policy_saved_before_work": True,
             "checkpoint_owner": "society" if cut in {"furnishing_intent", "collecting_intent"} else "machines"}
    resume = {**deepcopy(common), "stage": "resume", "status": "passed", "pid": 101,
              "process_started": "2026-12-03T12:00:10Z", "boot_time": 4, "finished_tick": 2004,
              "same_native_world": True, "exact_native_owners_loaded": True, "exact_controller_checkpoint_loaded": True,
              "supplier_playerdata_loaded": True, "supplier_observer_loaded": True,
              "modern_policy_loaded_exactly": True,
              "original_body_loaded": True, "resume_owner_sha256": deepcopy(owners),
              "level_dat_startup": {"original_sha256": owners["level.dat"], "loaded_sha256": owners["level.dat"],
                                    "original_last_played": 1796291509729, "loaded_last_played": 1796291530675,
                                    "native_data_unchanged": True},
              "verified_pre_shutdown_owner_sha256": deepcopy(owners), "result_nbt_sha256": "c" * 64,
              "hunter_gold": 997, "supplier_gold": 503, "combat_xp": 0, "no_replay_ticks": 400,
              "observed_resume_ticks": 2000, "peak_mana": 1000, "recipe_mana": 150, "remaining_mana": 850,
              "production_count": 1, "outcome": "completed_exactly_once"}
    if cut == "furnishing_intent":
        resume.update(production_count=0, remaining_mana=0, outcome="protected_incomplete_furnishing")
    host = {"cut": cut, "run": identities[0], "fault_pid": 100, "resume_pid": 101, "fault_exit": 73, "resume_exit": 0,
            "fault_timed_out": False, "resume_timed_out": False, "before_resume_owner_sha256": deepcopy(owners),
            "after_resume_owner_sha256": deepcopy(owners)}
    return fault, resume, host


class WorkshopRestartEvidenceTest(unittest.TestCase):
    def test_manifest_accepts_only_current_complete_baseline_profile(self):
        # Synthetic gate input only; this does not claim native process evidence.
        baseline = ("pack-cities-transport-society-legacy-city-provider-no-food-mods"
                    "-no-currency-mod-preserve-baseline-no-tacz")
        sources = {f"addon/src/synthetic/Source{i}.java": "a" * 64 for i in range(100)}
        for name in ("NativeSocietyWorkshopRestartGameTests.java", "WorkshopRestartServer.java",
                     "WorkshopRestartProbe.java", "WorkshopRestartCheckpointMixin.java",
                     "WorkshopScheduler.java", "WorkshopSaveCheckpoint.java", "AtomicSocietySave.java"):
            sources["addon/src/synthetic/" + name] = "a" * 64
        compiled = {f"addon/build/classes/synthetic/Class{i}.class": "b" * 64 for i in range(100)}
        compiled["addon/build/classes/synthetic/NativeSocietyWorkshopRestartGameTests.class"] = "b" * 64
        folders = "huntersgates%%/synthetic/main;huntersgates_test%%/synthetic/test"
        manifest = {
            "schema": 1, "runtime_profile": baseline,
            "source_files": sources, "compiled_files": compiled,
            "runtime_mods": [{"name": name, "sha256": "c" * 64}
                             for name in ["SLR1.3.3.jar", "SLHS-1.0.11.jar"]
                             + [f"synthetic-{i}.jar" for i in range(8)]],
            "launch": {
                "main_class": "net.neoforged.devlaunch.Main",
                "classpath": [f"/synthetic/classpath/{i}" for i in range(10)],
                "jvm_provider_arguments": ["-Dfml.modFolders=" + folders],
                "mod_classes": folders,
                "argument_files_sha256": {
                    "addon/build/moddev/workshopRestartRunVmArgs.txt": "d" * 64,
                    "addon/build/moddev/workshopRestartRunProgramArgs.txt": "e" * 64,
                },
            },
        }
        rejected = (
            "pack-cities-transport-society-legacy-city-provider-no-tacz",
            baseline.replace("-legacy-city-provider", ""),
            baseline.replace("-legacy-city-provider", "-city-provider-preview"),
            baseline.replace("-legacy-city-provider", "-city-provider-preview-tellus-terrain"),
            baseline.replace("-legacy-city-provider", "-legacy-city-provider-tellus-terrain"),
            baseline.replace("-no-tacz", "-currency-candidate-no-tacz"),
            baseline.replace("pack-", "minimal-", 1),
            "pack-cities-transport-society-no-tacz",
            baseline.replace("-no-food-mods", "-food-mods"),
            baseline.replace("-no-currency-mod", "-currency-mod"),
            baseline.replace("-preserve-", "-legacy-"),
            baseline.replace("-preserve-", "-builtin-"),
            baseline.replace("-preserve-", "-lightmanscurrency-"),
            baseline.replace("-baseline-", "-food-tests-"),
            baseline.replace("-baseline-", "-currency-tests-"),
            baseline.replace("-cities-", "-no-cities-"),
            baseline.replace("-transport-", "-no-transport-"),
            baseline.replace("-society-", "-no-society-"),
            baseline.replace("-no-tacz", "-tacz"),
            baseline + "-extra",
        )
        with tempfile.TemporaryDirectory() as name:
            path = Path(name) / "prepared-source.json"
            path.write_text(json.dumps(manifest))
            self.assertEqual(gate.verify_manifest(path)["native_jars"], 10)
            for profile in rejected:
                with self.subTest(profile=profile):
                    manifest["runtime_profile"] = profile
                    path.write_text(json.dumps(manifest))
                    with self.assertRaisesRegex(ValueError, "Wrong compiled native restart profile"):
                        gate.verify_manifest(path)
            manifest["runtime_profile"] = baseline
            for label, mutate, message in (
                ("missing source hashes", lambda row: row.pop("source_files"), "Missing original owner hashes"),
                ("invalid source hash", lambda row: row["source_files"].update({
                    "addon/src/synthetic/Source0.java": ""}), "Invalid original hash"),
                ("missing compiled native case", lambda row: row["compiled_files"].pop(
                    "addon/build/classes/synthetic/NativeSocietyWorkshopRestartGameTests.class"),
                    "Native scenario was not compiled"),
                ("missing argument hash", lambda row: row["launch"]["argument_files_sha256"].pop(
                    "addon/build/moddev/workshopRestartRunVmArgs.txt"), "Missing original owner hashes"),
                ("missing classpath", lambda row: row["launch"].update(classpath=[]),
                    "Missing canonical Gradle run classpath"),
                ("missing mod folders", lambda row: row["launch"].update(jvm_provider_arguments=[]),
                    "Wrong compiled native mod folders"),
            ):
                with self.subTest(control=label):
                    changed = deepcopy(manifest)
                    mutate(changed)
                    path.write_text(json.dumps(changed))
                    with self.assertRaisesRegex(ValueError, message):
                        gate.verify_manifest(path)

    def test_all_six_distinct_expected_outcomes_are_required(self):
        for cut in gate.CUTS:
            with self.subTest(cut=cut):
                self.assertEqual(gate.verify_pair(*pair(cut), required_os="Windows")["cut"], cut)

    def test_same_jvm_or_graceful_first_exit_is_not_interruption_evidence(self):
        for field in ("same_process", "graceful", "host_exit"):
            with self.subTest(field=field):
                fault, resume, host = pair()
                if field == "same_process":
                    resume["pid"] = host["resume_pid"] = fault["pid"]
                    resume["process_started"] = fault["process_started"]
                elif field == "graceful": fault["graceful_shutdown"] = True
                else: host["fault_exit"] = 0
                with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)

    def test_world_reset_or_changed_disk_owner_is_rejected(self):
        for field in ("clock", "world", "society", "body_region"):
            with self.subTest(field=field):
                fault, resume, host = pair()
                if field == "clock": resume["boot_time"] = 0
                elif field == "world": resume["world"] = "C:/fresh/native-world"
                elif field == "society": resume["resume_owner_sha256"]["data/hunter_society.dat"] = "d" * 64
                else: del host["before_resume_owner_sha256"]["entities/r.1.1.mca"]
                with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)

    def test_recreated_body_original_lot_or_reservation_is_rejected(self):
        for field in ("original_body", "original_job", "original_lots"):
            with self.subTest(field=field):
                fault, resume, host = pair()
                if field == "original_lots": resume[field][0] = "00000000-0000-4000-8000-000000000099"
                else: resume[field] = "00000000-0000-4000-8000-000000000099"
                with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)

    def test_missing_enabled_corrupt_or_rebuilt_generation_policy_cannot_admit_the_fixture(self):
        for stage in ("fault", "resume"):
            for defect in ("missing", "enabled", "unhealthy", "schema", "policy", "component", "unknown_field", "boolean_alias"):
                with self.subTest(stage=stage, defect=defect):
                    fault, resume, host = pair()
                    row = fault if stage == "fault" else resume
                    policy = row["modern_generation_policy"]
                    if defect == "missing": del row["modern_generation_policy"]
                    elif defect == "enabled": policy["enabled"] = True
                    elif defect == "unhealthy": policy["healthy"] = False
                    elif defect == "schema": policy["schema"] = 99
                    elif defect == "policy": policy["policy"] = "modern_world_v1"
                    elif defect == "component": policy["facilities"] = "f" * 64
                    elif defect == "unknown_field": policy["reconstructed"] = True
                    else: policy["enabled"] = 0
                    with self.assertRaisesRegex(ValueError, "disabled modern generation policy"):
                        gate.verify_pair(fault, resume, host)

    def test_original_generation_policy_bytes_are_required_at_every_native_boundary(self):
        for stage, field in (("fault", "baseline_owner_sha256"), ("fault", "fault_owner_sha256"),
                             ("host", "before_resume_owner_sha256"), ("resume", "resume_owner_sha256"),
                             ("resume", "verified_pre_shutdown_owner_sha256"), ("host", "after_resume_owner_sha256")):
            for defect in ("missing", "changed"):
                with self.subTest(stage=stage, field=field, defect=defect):
                    fault, resume, host = pair()
                    row = {"fault": fault, "resume": resume, "host": host}[stage]
                    if defect == "missing": del row[field][gate.MODERN_POLICY_OWNER]
                    else: row[field][gate.MODERN_POLICY_OWNER] = "e" * 64
                    with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)

    def test_explicit_policy_must_precede_work_and_be_loaded_exactly(self):
        for stage, field in (("fault", "modern_policy_saved_before_work"), ("resume", "modern_policy_loaded_exactly")):
            with self.subTest(stage=stage):
                fault, resume, host = pair()
                (fault if stage == "fault" else resume)[field] = False
                with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)

    def test_replay_window_must_follow_original_custody_clock_catch_up(self):
        fault, resume, host = pair("released_markers")
        # A completely settled original can reopen early, but observing 400
        # early ticks cannot stand in for the post-interruption replay window.
        resume["finished_tick"] = fault["interruption_time"] + 399
        with self.assertRaisesRegex(ValueError, "Replay observation began"):
            gate.verify_pair(fault, resume, host)
        resume["finished_tick"] += 1
        self.assertEqual(gate.verify_pair(fault, resume, host)["cut"], "released_markers")

    def test_native_startup_timestamp_requires_exact_level_data_comparison(self):
        fault, resume, host = pair()
        resume["resume_owner_sha256"]["level.dat"] = "d" * 64
        resume["level_dat_startup"]["loaded_sha256"] = "d" * 64
        self.assertEqual(gate.verify_pair(fault, resume, host)["cut"], "staged_witness")
        for field in ("native_data_unchanged", "original_sha256", "loaded_sha256", "loaded_last_played", "preboot_bytes"):
            with self.subTest(field=field):
                changed = deepcopy(resume); changed_host = deepcopy(host)
                if field == "native_data_unchanged": changed["level_dat_startup"][field] = False
                elif field == "loaded_last_played": changed["level_dat_startup"][field] = 0
                elif field == "preboot_bytes": changed_host["before_resume_owner_sha256"]["level.dat"] = "d" * 64
                else: changed["level_dat_startup"][field] = "e" * 64
                with self.assertRaises(ValueError): gate.verify_pair(fault, changed, changed_host)

    def test_double_credit_energy_refund_or_changed_native_payment_is_rejected(self):
        for field, value in (("production_count", 2), ("remaining_mana", 1000), ("hunter_gold", 1000),
                             ("supplier_gold", 500), ("combat_xp", 1)):
            with self.subTest(field=field):
                fault, resume, host = pair(); resume[field] = value
                with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)

    def test_unsafe_furnishing_repair_and_false_quarantine_completion_are_rejected(self):
        fault, resume, host = pair("furnishing_intent")
        resume["outcome"] = "completed_exactly_once"
        with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)
        fault, resume, host = pair("capture_witness")
        resume["outcome"] = "quarantined"
        with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)

    def test_timeout_partial_status_and_missing_native_reload_proof_fail(self):
        for field in ("timeout", "partial", "original_body_loaded", "supplier_observer_loaded",
                      "exact_controller_checkpoint_loaded", "no_replay_ticks", "level_dat_startup"):
            with self.subTest(field=field):
                fault, resume, host = pair()
                if field == "timeout": host["resume_timed_out"] = True
                elif field == "partial": resume["status"] = "running"
                elif field == "no_replay_ticks": resume[field] = 20
                else: resume[field] = False
                with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host)

    def test_windows_claim_requires_real_provider_observation(self):
        fault, resume, host = pair()
        for row in (fault, resume):
            row.update(os="Linux", provider="sun.nio.fs.LinuxFileSystemProvider", file_store="overlay")
        self.assertEqual(gate.verify_pair(fault, resume, host, "Linux")["provider"], "sun.nio.fs.LinuxFileSystemProvider")
        with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, "Windows")

    def test_xml_must_be_one_actual_unskipped_recovery(self):
        with tempfile.TemporaryDirectory() as name:
            path = Path(name) / "native.xml"
            case = '<testcase name="huntersgates:workshop_restart_resume" classname="huntersgates:empty"/>'
            path.write_text('<testsuite failures="0">' + case + '</testsuite>')
            self.assertEqual(len(gate.verify_xml(path)), 64)
            for body in ("", case + case, case.replace('/>', '><skipped/></testcase>'),
                         case.replace("workshop_restart_resume", "workshop_restart_fault")):
                path.write_text('<testsuite>' + body + '</testsuite>')
                with self.assertRaises(ValueError): gate.verify_xml(path)


if __name__ == "__main__":
    unittest.main()
