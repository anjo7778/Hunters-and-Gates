"""Host refusal controls only: these never launch or qualify Minecraft."""
import hashlib
import importlib.util
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT=Path(__file__).resolve().parents[1]
spec=importlib.util.spec_from_file_location("casualty_restart_host",ROOT/"tools/run_citylife_casualty_restart_ci.py")
host=importlib.util.module_from_spec(spec);spec.loader.exec_module(host)

class CasualtyRestartHostRefusalTests(unittest.TestCase):
    def setUp(self):
        self.temporary=tempfile.TemporaryDirectory(prefix="citylife-casualty-host-")
        self.addCleanup(self.temporary.cleanup)
        self.root=Path(self.temporary.name).resolve();self.build=self.root/"build"
        self.prepared=self.build/"municipal-conduit-restart";self.prepared.mkdir(parents=True)
        (self.prepared/"template").mkdir()
        self.case=self.root/"completion-host-control"
        self.vm=self.build/"moddev/vm.txt";self.vm.parent.mkdir()
        self.vm.write_text("-Dhuntersgates.developmentRestart=true")
        self.program=self.vm.with_name("program.txt");self.program.write_text("forgeserverdev")
        self.observer=self.build/"classes/NativeSocietyRoadCasualtyRestartGameTests.class"
        self.observer.parent.mkdir();self.observer.write_bytes(b"host-test-placeholder-not-a-native-class")
        self.manifest={"purpose":"municipal_physical_continuity_restart_v1",
            "runtime_profile":"pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz",
            "compiled_root":str(self.build),"source_files":{},"compiled_files":{
                "classes/NativeSocietyRoadCasualtyRestartGameTests.class":host.sha(self.observer)},"runtime_mods":[],
            "launch":{"vm_file":str(self.vm),"program_file":str(self.program),
                "argument_files_sha256":{str(self.vm):host.sha(self.vm),str(self.program):host.sha(self.program)},
                "classpath":[],"jvm_provider_arguments":[],"mod_classes":"","main_class":"never.launch"}}
    def save(self):
        (self.prepared/"prepared-source.json").write_text(json.dumps(self.manifest))
    def invoke(self,phase="checkpoint"):
        self.save()
        with patch.object(sys,"argv",["host","--phase",phase,"--case",str(self.case),"--prepared",str(self.prepared),"--java",str(self.root/"absent-java")]), \
             patch.object(host.shutil,"disk_usage",return_value=type("Disk",(),{"free":8*1024**3})()), \
             patch.object(host.subprocess,"Popen",side_effect=AssertionError("Refusal control may never start a process")):
            host.main()
    def predecessor(self,**changes):
        self.case.mkdir();(self.case/"native-world").mkdir()
        (self.case/"road-work-checkpoint.nbt").write_bytes(b"not-native-proof")
        self.save();(self.case/"prepared-source.json").write_bytes((self.prepared/"prepared-source.json").read_bytes())
        prior={"status":"checkpoint_saved","native_stop_returned":True,
            "actual_full_work_native_death_pending":True,"witness_sha256":host.sha(self.case/"road-work-checkpoint.nbt"),"owner_sha256":{}}
        prior.update(changes);(self.case/"municipal-road-casualty-checkpoint.json").write_text(json.dumps(prior))
    def test_original_owner_is_resolved_before_child_boundary_checks(self):
        # Models the same canonical owner boundary without creating a junction
        # or changing permissions. A deployed runtime root may itself be an
        # intentional cache junction; its child must stay in that resolved root.
        alias=self.build/".."/"build"
        self.assertEqual(self.observer.resolve(),host.owned(alias,"classes/NativeSocietyRoadCasualtyRestartGameTests.class"))
        with self.assertRaisesRegex(RuntimeError,"Path escaped"):
            host.owned(alias,"../outside")
    def test_owner_paths_cannot_escape(self):
        for name in ("../outside",str(self.root.parent/"outside")):
            with self.assertRaisesRegex(RuntimeError,"Path escaped"):host.owned(self.root,name)
    def test_changed_compiled_observer_is_rejected(self):
        self.observer.write_bytes(b"changed")
        with self.assertRaisesRegex(RuntimeError,"input changed"):self.invoke()
        self.assertFalse(self.case.exists())
    def test_altered_argument_authority_is_rejected(self):
        self.manifest["launch"]["argument_files_sha256"][str(self.root/"foreign")]= "0"*64
        with self.assertRaisesRegex(RuntimeError,"argument authority"):self.invoke()
    def test_gametest_server_cannot_replace_ordinary_main(self):
        self.vm.write_text("-Dhuntersgates.developmentRestart=true -Dneoforge.gameTestServer=true")
        self.manifest["launch"]["argument_files_sha256"][str(self.vm)]=host.sha(self.vm)
        with self.assertRaisesRegex(RuntimeError,"Ordinary dedicated"):self.invoke()
    def test_existing_world_is_never_reset(self):
        self.case.mkdir();sentinel=self.case/"keep-save";sentinel.write_bytes(b"keep")
        with self.assertRaisesRegex(RuntimeError,"Never reset"):self.invoke()
        self.assertEqual(b"keep",sentinel.read_bytes())
    def test_report_without_normal_stop_cannot_reopen(self):
        self.predecessor(native_stop_returned=False)
        with self.assertRaisesRegex(RuntimeError,"normal native stop"):self.invoke("published")
    def test_missing_actual_death_phase_cannot_reopen(self):
        self.predecessor(actual_full_work_native_death_pending=False)
        with self.assertRaisesRegex(RuntimeError,"previous native casualty"):self.invoke("published")
    def test_modified_actual_owner_cannot_reopen(self):
        self.predecessor(owner_sha256={"level.dat":"0"*64});(self.case/"native-world/level.dat").write_bytes(b"changed")
        with self.assertRaisesRegex(RuntimeError,"stopped owner changed"):self.invoke("published")
    def test_missing_java_stops_before_any_child_launch(self):
        with self.assertRaisesRegex(RuntimeError,"Java executable unavailable"):self.invoke()
        self.assertTrue((self.case/"municipal-run.marker").exists())

if __name__=="__main__":unittest.main()
