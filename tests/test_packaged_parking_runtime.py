"""Synthetic checker controls; no generated world or packaged JVM is simulated."""
from copy import deepcopy
import hashlib
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"tools"))
import city_provider_package as city
import native_parking_profiles as profiles
import packaged_parking_runtime as packaged
import verify_native_parking_transport as parking
import verify_native_parking_commission as commission
from test_native_parking_transport import fixture as loose_fixture, uid
from test_native_parking_commission import fixture as commission_fixture, write_evidence

ROOT = Path(__file__).resolve().parents[1]


def save(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2)+"\n", encoding="utf-8")


def packaged_fixture():
    """A separately identified schema-two checker shape, never native evidence."""
    original, reports, source = loose_fixture()
    inputs = {name: hashlib.sha256((ROOT/name).read_bytes()).hexdigest() for name in city.SOURCE_INPUTS}
    provenance = {
        "schema":1,"scope":city.SCOPE,
        "artifact":{"modId":city.MOD_ID,"version":city.VERSION,"filename":city.FILENAME},
        "source":{"repository":"https://github.com/anjo7778/Hunters-and-Gates","revision":source,
                  "tree":original["source_tree"],"inputs_sha256":inputs},
        "minecraft":"1.21.1","neoforge":"21.1.259","java":21,"preset":city.PRESET_ID,
        "dependency_lock_sha256":city.LOCK_SHA256,"native_dependencies":json.loads((ROOT/city.LOCK).read_bytes())["mods"],
        "classes_sha256":{name:"b"*64 for name in city.CLASSES},
    }
    provider_entries = {name:"c"*64 for name in city.FILES}; provider_entries.update(provenance["classes_sha256"])
    core_entries = {name:"d"*64 for name in packaged.REPRESENTATIVES["huntersgates"]}
    core_entries["pack.mcmeta"] = "d"*64
    core_entries[packaged.wukong_provider.NESTED_PATH] = "e"*64
    artifacts = {
        "huntersgates":{"path":packaged.CORE_PATH,"filename":Path(packaged.CORE_PATH).name,"sha256":"1"*64,
                        "size":100,"version":packaged.CORE_VERSION,"entries_sha256":core_entries},
        city.MOD_ID:{"path":packaged.PROVIDER_PATH,"filename":city.FILENAME,"sha256":"2"*64,"size":100,
                     "version":city.VERSION,"entries_sha256":provider_entries,"provenance":provenance},
    }
    required = {name for name in parking.REQUIRED_COMPILED if any(name.startswith(base+"/") for base in packaged.FIXTURE_ROOTS)}
    required.add("addon/build/classes/java/cityParkingTest/com/huntersandgates/test/city/NativeParkingPackagedRuntime.class")
    build = {}
    for mod, kind in (("huntersgates","main"),(city.MOD_ID,"cityProvider-metadata")):
        build.update({"addon/build/classes/java/"+kind+"/"+name:value for name,value in artifacts[mod]["entries_sha256"].items()
                      if name.endswith(".class")})
    manifest = {"schema":2,"source_commit":source,"source_tree":original["source_tree"],"run_id":original["run_id"],
                "runtime_profile":profiles.PACKAGED,"preset":city.PRESET_ID,"source_sha256":original["source_sha256"],
                "compiled_sha256":{name:"3"*64 for name in required},"build_compiled_sha256":build,
                "build_resources_sha256":{"addon/build/resources/main/pack.mcmeta":"d"*64},
                "runtime_sha256":original["runtime_sha256"],"provider_sha256":original["provider_sha256"],
                "artifacts":artifacts,"artifact_sha256":{row["path"]:row["sha256"] for row in artifacts.values()},
                "nested_runtime_sha256":{packaged.wukong_provider.NESTED_PATH:"e"*64},
                "nested_classes_sha256":{name:"4"*64 for name in packaged.REPRESENTATIVES["wukong"]},
                "launch":{"schema":1,"runtime_profile":profiles.PACKAGED,"source_commit":source,
                          "processes":{phase:{"classpath":["/checker/actual.jar"],"mod_classes":"checker-only"} for phase in profiles.PHASES}},
                "launch_sha256":"5"*64}
    for row in reports:
        row.update(runtime_profile=profiles.PACKAGED,runtime_attestation_sha256="6"*64,generator_attestation_sha256="7"*64)
    return manifest, reports, source, required


def exported_launch(root):
    source = "a"*40
    fixture_roots = [root/name for name in packaged.FIXTURE_ROOTS]
    for path in fixture_roots:path.mkdir(parents=True)
    jars = [root/name for name in packaged.ARTIFACT_PATHS.values()]
    for path in jars:path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(b"checker file, not a JAR qualification")
    folders = os.pathsep.join(packaged.FIXTURE_ID+"%%"+str(path) for path in fixture_roots)
    result = {"schema":1,"runtime_profile":profiles.PACKAGED,"source_commit":source,"processes":{}}
    for phase, task in zip(profiles.PHASES, profiles.TASKS[profiles.PACKAGED]):
        vm, program = [root/("addon/build/moddev/"+phase+kind+".txt") for kind in ("VmArgs","ProgramArgs")]
        for path in (vm,program):path.parent.mkdir(parents=True,exist_ok=True);path.write_text("original checker launch "+phase)
        result["processes"][phase] = {"task":task,"main_class":"net.neoforged.devlaunch.Main",
            "classpath":[str(path) for path in (*fixture_roots,*jars)],"mod_classes":folders,
            "jvm_provider_arguments":["-Dfml.modFolders="+folders],"vm_file":str(vm),"program_file":str(program),
            "argument_files_sha256":{str(path):packaged.digest(path) for path in (vm,program)}}
    return result, source


def native_observations(directory):
    """Write temporary adversarial reader inputs, not real process receipts."""
    manifest, _, source, _ = packaged_fixture()
    save(directory/"city-parking-source.json",manifest)
    manifest_hash = packaged.digest(directory/"city-parking-source.json")
    host = {"runtime_profile":profiles.PACKAGED,"source":source,"source_tree":manifest["source_tree"],"processes":[]}
    reports=[]
    for index,phase in enumerate(profiles.PHASES):
        header={"schema":1,"status":"observed","runtime_profile":profiles.PACKAGED,"source":source,
                "run_id":manifest["run_id"],"source_manifest_sha256":manifest_hash,"phase":phase,
                "process_id":100+index,"session":uid(200+index),"captured_utc":"2026-12-04T20:00:01Z"}
        mods={mod:{key:artifact[key] for key in ("path","sha256","size","version")} for mod,artifact in manifest["artifacts"].items()}
        mods["wukong"]={"parent_mod":"huntersgates","parent_sha256":manifest["artifacts"]["huntersgates"]["sha256"],
            "sha256":manifest["nested_runtime_sha256"][packaged.wukong_provider.NESTED_PATH],
            "version":packaged.wukong_provider.VERSION,"native_path":"union:/checker/nested.jar"}
        dependencies={pin["modId"]:{"path":"addon/.runtime-libs/"+pin["filename"],"sha256":pin["sha256"],"version":pin["version"]}
                      for pin in manifest["artifacts"][city.MOD_ID]["provenance"]["native_dependencies"]}
        classes={}
        for mod,names in packaged.REPRESENTATIVES.items():
            entries=manifest["nested_classes_sha256"] if mod=="wukong" else manifest["artifacts"][mod]["entries_sha256"]
            for name in names:
                uri="union:/checker/"+mod+"!/"+name
                classes[name]={"module":mod,"module_uri":"union:/checker/"+mod,"code_source":"union:/checker/"+mod,
                               "class_resource":uri,"mod_resource":uri,"sha256":entries[name]}
        files=[{"mods":[packaged.FIXTURE_ID],"kind":"original_fixture"}]
        for mod in ("huntersgates",city.MOD_ID,"wukong","cityworld","roads","tellus"):
            original=mods[mod] if mod in packaged.ARTIFACT_PATHS else mods["huntersgates"] if mod=="wukong" else dependencies[mod]
            files.append({"mods":[mod],"kind":"nested" if mod=="wukong" else "artifact",
                          "parent_path":original["path"],"parent_sha256":original["sha256"]})
        runtime={**header,"mods":mods,"native_dependencies":dependencies,"classes":classes,"mod_files":files,
                 "java_class_path":manifest["launch"]["processes"][phase]["classpath"],
                 "mod_folders":manifest["launch"]["processes"][phase]["mod_classes"],
                 "mod_classes_environment_present":False,"mod_classes_environment":"","mod_folders_file":""}
        save(directory/f"city-parking-runtime-{phase}.json",runtime)
        generator={**header,"captured_utc":"2026-12-04T20:00:02Z","dimension":"minecraft:overworld","seed":9,
            "preset":city.PRESET_ID,"settings":deepcopy(city.SETTINGS_VALUE),"resolved_settings":{"checker":"not actual codec evidence"},
            "generator":deepcopy(city.PRESET_VALUE["dimensions"]["minecraft:overworld"]["generator"]),
            "runtime_attestation_sha256":packaged.digest(directory/f"city-parking-runtime-{phase}.json")}
        save(directory/f"city-parking-generator-{phase}.json",generator)
        report={"runtime_profile":profiles.PACKAGED,"process_id":header["process_id"],"session":uid(300+index),
                "source":source,"run_id":manifest["run_id"],"runtime_attestation_sha256":generator["runtime_attestation_sha256"],
                "generator_attestation_sha256":packaged.digest(directory/f"city-parking-generator-{phase}.json")}
        reports.append(report)
        host["processes"].append({"phase":phase,"native_process_id":report["process_id"],"native_session":report["session"],
                                  "started_utc":"2026-12-04T20:00:00Z","finished_utc":"2026-12-04T20:00:03Z"})
    return manifest,reports,host


def rebind(directory, phase, report):
    runtime=directory/f"city-parking-runtime-{phase}.json";generator=directory/f"city-parking-generator-{phase}.json"
    value=packaged.read(generator);value["runtime_attestation_sha256"]=packaged.digest(runtime);save(generator,value)
    report.update(runtime_attestation_sha256=packaged.digest(runtime),generator_attestation_sha256=packaged.digest(generator))


class PackagedParkingPolicyTests(unittest.TestCase):
    def test_profile_selection_does_not_relabel_original_gameplay_evidence(self):
        manifest,reports,source,_=packaged_fixture()
        self.assertEqual([],parking.validate(manifest,*reports,source,runtime_profile=profiles.PACKAGED))
        self.assertTrue(parking.validate(manifest,*reports,source))
        loose,old,source=loose_fixture()
        self.assertEqual([],parking.validate(loose,*old,source))
        self.assertTrue(parking.validate(loose,*old,source,runtime_profile=profiles.PACKAGED))
        reports[2].pop("runtime_profile")
        self.assertTrue(parking.validate(manifest,*reports,source,runtime_profile=profiles.PACKAGED))

    def test_stale_unprofiled_compiled_provider_cannot_replace_exact_metadata_outputs(self):
        manifest, reports, source, required = packaged_fixture()
        manifest["build_compiled_sha256"] = {name.replace("/cityProvider-metadata/", "/cityProvider/"): checksum
                                               for name, checksum in manifest["build_compiled_sha256"].items()}
        self.assertTrue(packaged.validate_manifest(manifest, required))

    def test_source_pair_class_and_original_limit_changes_are_rejected(self):
        for defect in ("core_limit","provider_limit","tree","provenance_class","core_class","core_resource","loose_owner","external_staff","preset"):
            manifest,reports,source,_=packaged_fixture()
            if defect=="core_limit":manifest["artifacts"]["huntersgates"]["size"]=packaged.core_package.MAX_JAR+1
            elif defect=="provider_limit":manifest["artifacts"][city.MOD_ID]["size"]=city.MAX_JAR+1
            elif defect=="tree":manifest["artifacts"][city.MOD_ID]["provenance"]["source"]["tree"]="f"*40
            elif defect=="provenance_class":manifest["artifacts"][city.MOD_ID]["entries_sha256"][next(iter(city.CLASSES))]="f"*64
            elif defect=="core_class":manifest["build_compiled_sha256"][next(iter(manifest["build_compiled_sha256"]))]="f"*64
            elif defect=="core_resource":manifest["artifacts"]["huntersgates"]["entries_sha256"]["pack.mcmeta"]="f"*64
            elif defect=="loose_owner":manifest["compiled_sha256"]["addon/build/classes/java/main/Owner.class"]="f"*64
            elif defect=="external_staff":manifest["built_runtime_sha256"]={parking.BUILT_PROVIDER:"f"*64}
            else:manifest["preset"]="cityworld:normal"
            with self.subTest(defect=defect):self.assertTrue(parking.validate(manifest,*reports,source,runtime_profile=profiles.PACKAGED))

    def test_malformed_packaged_inventories_fail_closed(self):
        for key in ("compiled_sha256","build_compiled_sha256","build_resources_sha256","artifacts","nested_runtime_sha256","nested_classes_sha256","launch"):
            for bad in (None,[],True,1,"wrong"):
                manifest,_,_,required=packaged_fixture();manifest[key]=bad
                with self.subTest(key=key,bad=bad):self.assertTrue(packaged.validate_manifest(manifest,required))
        manifest,_,_,required=packaged_fixture();manifest["artifacts"]["huntersgates"]["entries_sha256"]={1:"bad"}
        self.assertTrue(packaged.validate_manifest(manifest,required))

    def test_separate_directory_and_flag_identity_is_mandatory(self):
        with tempfile.TemporaryDirectory() as value,patch.object(parking,"ROOT",Path(value)):
            root=Path(value);(root/"addon/build").mkdir(parents=True)
            for profile in profiles.TASKS:
                directory=root/"addon/build"/(profiles.DIRECTORIES[profile]+"-checker")
                self.assertEqual(directory,parking.proof_directory(directory,profile))
                other=profiles.PACKAGED if profile==profiles.LOOSE else profiles.LOOSE
                with self.assertRaises(ValueError):parking.proof_directory(directory,other)
            with self.assertRaises(ValueError):profiles.selected("packaged")
        self.assertNotEqual(profiles.FLAGS[profiles.LOOSE],profiles.FLAGS[profiles.PACKAGED])
        self.assertFalse(set(profiles.TASKS[profiles.LOOSE]) & set(profiles.TASKS[profiles.PACKAGED]))

    def test_preparation_selects_only_the_stable_new_world_preset_and_retains_actual_packages(self):
        with tempfile.TemporaryDirectory() as value:
            root=Path(value);directory=root/"addon/build/city-parking-packaged-native-checker"
            manifest,_,source,_=packaged_fixture()
            for mod,relative in packaged.ARTIFACT_PATHS.items():
                path=root/relative;path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(("checker artifact "+mod).encode())
                manifest["artifacts"][mod].update(sha256=packaged.digest(path),size=path.stat().st_size)
            save(root/"pack.lock.json",{"overrides":{}})
            with patch.object(parking,"ROOT",root),patch.object(parking,"source_manifest",return_value=deepcopy(manifest)):
                parking.prepare(directory,source,"prepared",profiles.PACKAGED)
                self.assertIn("level-type="+city.PRESET_ID+"\n",(directory/"server.properties").read_text())
                self.assertNotIn(profiles.PRESETS[profiles.LOOSE],(directory/"server.properties").read_text())
                self.assertFalse((directory/"world").exists())
                packaged.verify_retained_artifacts(directory,manifest)
                with self.assertRaises(ValueError):parking.prepare(directory,source,"prepared",profiles.PACKAGED)
                with self.assertRaises(ValueError):parking.prepare(directory,source,"prepared",profiles.LOOSE)

    def test_host_requires_the_four_packaged_tasks_and_rejects_loose_or_mixed_flags(self):
        records,hashes,source,run_id,files,launches=commission_fixture()
        with tempfile.TemporaryDirectory() as value:
            directory=Path(value);write_evidence(directory,records,files,source,run_id,launches)
            manifest=commission.read(directory/"city-parking-source.json");manifest["runtime_profile"]=profiles.PACKAGED
            save(directory/"city-parking-source.json",manifest)
            fresh={"process_id":102,"session":uid(88)};reopen={"process_id":103,"session":uid(89)}
            reports=[records["prepared"],records["economics"],fresh,reopen]
            command=["gradle","--no-daemon","--console=plain","--max-workers=2","-PfullPackRuntime=true",
                     "-PcityRuntime=true","-PtransportRuntime=true",profiles.FLAGS[profiles.PACKAGED],"-PcityPreviewRun=checker"]
            host={"schema":1,"status":"passed","source":source,"source_tree":manifest["source_tree"],
                  "runtime_profile":profiles.PACKAGED,"run_label":"checker","processes":[]}
            for index,(phase,task,report) in enumerate(zip(profiles.PHASES,profiles.TASKS[profiles.PACKAGED],reports)):
                log=directory/f"host-{phase}.log"
                row={"phase":phase,"command":command+[task],"native_process_id":report["process_id"],"native_session":report["session"],
                     "run_id":run_id,"gradle_process_id":500+index,"timed_out":False,"wall_seconds":5.0,"exit_code":0}
                if phase in commission.CUT_CODES:
                    code=commission.CUT_CODES[phase]
                    log.write_text(f"HG_NATIVE_PARKING_COMMISSION_CUT phase={phase} exit_code={code} source={source} run_id={run_id} "
                        f"session={report['session']} pid={report['process_id']} manifest={report['manifest']} receipt_sha256={hashes[phase]}\n"
                        f"Process 'command java' finished with non-zero exit value {code}\n")
                    row.update(exit_code=1,native_receipt_sha256=hashes[phase])
                else:
                    log.write_text("checker-only successful native-stop shape\n");stop=directory/f"city-parking-{phase}-stopped.json"
                    save(stop,report);row["stopped_report_sha256"]=packaged.digest(stop)
                if phase in ("economics","fresh"):
                    row["launch_receipt_sha256"]=packaged.digest(directory/commission.LAUNCH_FILES["economics" if phase=="economics" else "recovered"])
                row["log_sha256"]=packaged.digest(log);host["processes"].append(row)
            save(directory/"city-parking-host.json",host)
            commission.verify_host(directory,source,fresh,reopen,runtime_profile=profiles.PACKAGED)
            with self.assertRaises(ValueError):commission.verify_host(directory,source,fresh,reopen)
            for defect in ("loose_task","missing_flag","mixed_flag","wrong_host"):
                changed=deepcopy(host);command=changed["processes"][0]["command"]
                if defect=="loose_task":command[-1]=profiles.TASKS[profiles.LOOSE][0]
                elif defect=="missing_flag":command.remove(profiles.FLAGS[profiles.PACKAGED])
                elif defect=="mixed_flag":command.insert(-1,profiles.FLAGS[profiles.LOOSE])
                else:changed["runtime_profile"]=profiles.LOOSE
                save(directory/"city-parking-host.json",changed)
                with self.subTest(defect=defect),self.assertRaises(ValueError):commission.verify_host(directory,source,fresh,reopen,runtime_profile=profiles.PACKAGED)

    def test_original_exported_launch_accepts_only_actual_artifacts_and_fixture_roots(self):
        with tempfile.TemporaryDirectory() as value:
            root=Path(value);launch,source=exported_launch(root)
            self.assertIs(packaged.validate_launch(launch,root,source),launch)
            for defect in ("loose_main","loose_provider","loose_metadata_provider","missing_jar","extra_loose","duplicate_root","wrong_task","wrong_profile","external_staff"):
                changed=deepcopy(launch);row=changed["processes"]["prepared"]
                if defect in ("loose_main","loose_provider","loose_metadata_provider","extra_loose"):
                    name={"loose_main":"main","loose_provider":"cityProvider","loose_metadata_provider":"cityProvider-metadata","extra_loose":"unbound"}[defect]
                    path=root/"addon/build/classes/java"/name;path.mkdir(exist_ok=True);row["classpath"].append(str(path))
                elif defect=="missing_jar":row["classpath"].remove(str(root/packaged.CORE_PATH))
                elif defect=="duplicate_root":row["mod_classes"]+=os.pathsep+row["mod_classes"].split(os.pathsep)[0]
                elif defect=="wrong_task":row["task"]=profiles.TASKS[profiles.LOOSE][0]
                elif defect=="wrong_profile":changed["runtime_profile"]=profiles.LOOSE
                else:
                    path=root/packaged.wukong_provider.FILENAME;path.write_bytes(b"external staff");row["classpath"].append(str(path))
                with self.subTest(defect=defect),self.assertRaises(ValueError):packaged.validate_launch(changed,root,source)

    def test_generated_argument_bytes_and_only_original_mod_folder_authority_are_frozen(self):
        with tempfile.TemporaryDirectory() as value:
            root=Path(value);launch,source=exported_launch(root)
            path=Path(launch["processes"]["economics"]["vm_file"]);original=path.read_bytes();path.write_bytes(b"changed VM options")
            with self.assertRaises(ValueError):packaged.validate_launch(launch,root,source)
            path.write_bytes(original)
            changed=deepcopy(launch);changed["processes"]["fresh"]["jvm_provider_arguments"].append("-Dfml.modFolders=huntersgates%%/loose")
            with self.assertRaises(ValueError):packaged.validate_launch(changed,root,source)
            changed=deepcopy(launch);changed["processes"]["fresh"]["jvm_provider_arguments"].append("-Dfml.modFoldersFile=/loose/roots.txt")
            with self.assertRaises(ValueError):packaged.validate_launch(changed,root,source)

    def test_retained_artifacts_are_create_new_evidence_and_original_files_remain_exact(self):
        with tempfile.TemporaryDirectory() as value:
            root=Path(value);directory=root/"evidence";directory.mkdir();manifest,_,_,_=packaged_fixture()
            originals={}
            for mod,relative in packaged.ARTIFACT_PATHS.items():
                path=root/relative;path.parent.mkdir(parents=True,exist_ok=True);data=("actual checker input "+mod).encode();path.write_bytes(data)
                manifest["artifacts"][mod].update(sha256=packaged.digest(path),size=len(data));originals[path]=data
            packaged.retain_artifacts(directory,root,manifest)
            packaged.verify_retained_artifacts(directory,manifest)
            self.assertTrue(all(path.read_bytes()==data for path,data in originals.items()))
            with self.assertRaises(ValueError):packaged.retain_artifacts(directory,root,manifest)
            retained=directory/"packaged-artifacts"/city.FILENAME;retained.write_bytes(b"changed retained package")
            with self.assertRaises(ValueError):packaged.verify_retained_artifacts(directory,manifest)
            self.assertTrue(all(path.read_bytes()==data for path,data in originals.items()))

    def test_all_four_actual_observations_are_required_by_the_final_reader(self):
        with tempfile.TemporaryDirectory() as value:
            directory=Path(value);manifest,reports,host=native_observations(directory)
            self.assertEqual(set(profiles.PHASES),set(packaged.verify_attestations(directory,manifest,reports,host)))
            self.assertEqual({"prepared"},set(packaged.verify_attestations(directory,manifest,reports[:1],
                {**host,"processes":host["processes"][:1]},through="prepared")))
            with self.assertRaises(ValueError):packaged.verify_attestations(directory,manifest,reports[:3],{**host,"processes":host["processes"][:3]})
            (directory/"city-parking-generator-economics.json").unlink()
            with self.assertRaises(ValueError):packaged.verify_attestations(directory,manifest,reports,host)

    def test_rehashing_a_foreign_runtime_origin_does_not_authorize_it(self):
        for defect in ("source","pid","window","classpath","modfolders","environment_override","folders_file","missing_environment_observation",
                       "core_file","provider_file","staff_parent","dependency","class_bytes","class_resource","extra_mod"):
            with tempfile.TemporaryDirectory() as value,self.subTest(defect=defect):
                directory=Path(value);manifest,reports,host=native_observations(directory);path=directory/"city-parking-runtime-economics.json";runtime=packaged.read(path)
                if defect=="source":runtime["source"]="f"*40
                elif defect=="pid":runtime["process_id"]=999
                elif defect=="window":runtime["captured_utc"]="2026-12-04T21:00:00Z"
                elif defect=="classpath":runtime["java_class_path"]=["/loose/main"]
                elif defect=="modfolders":runtime["mod_folders"]="huntersgates%%/loose/main"
                elif defect=="environment_override":runtime.update(mod_classes_environment_present=True,mod_classes_environment="huntersgates%%/loose/main")
                elif defect=="folders_file":runtime["mod_folders_file"]="/loose/roots.txt"
                elif defect=="missing_environment_observation":runtime.pop("mod_classes_environment_present")
                elif defect=="core_file":runtime["mods"]["huntersgates"]["path"]="addon/build/classes/java/main"
                elif defect=="provider_file":runtime["mods"][city.MOD_ID]["sha256"]="f"*64
                elif defect=="staff_parent":runtime["mods"]["wukong"]["parent_mod"]="external"
                elif defect=="dependency":runtime["native_dependencies"]["cityworld"]["version"]="7.3.1+hg.terrain.1"
                elif defect=="class_bytes":runtime["classes"][next(iter(runtime["classes"]))]["sha256"]="f"*64
                elif defect=="class_resource":runtime["classes"][next(iter(runtime["classes"]))]["class_resource"]="file:/loose/Owner.class"
                else:runtime["mod_files"].append({"mods":["unbound"],"kind":"artifact","parent_path":"/unbound.jar","parent_sha256":"f"*64})
                save(path,runtime);rebind(directory,"economics",reports[1])
                with self.assertRaises(ValueError):packaged.verify_attestations(directory,manifest,reports,host)

    def test_rehashing_test_or_terrain_settings_cannot_substitute_for_the_packaged_generator(self):
        for defect in ("preset","seed","settings","type","settings_id","empty_resolved"):
            with tempfile.TemporaryDirectory() as value,self.subTest(defect=defect):
                directory=Path(value);manifest,reports,host=native_observations(directory);path=directory/"city-parking-generator-fresh.json";generator=packaged.read(path)
                if defect=="preset":generator["preset"]=profiles.PRESETS[profiles.LOOSE]
                elif defect=="seed":generator["seed"]=10
                elif defect=="settings":generator["settings"]["world"]["maxBuildingFloors"]=64
                elif defect=="type":generator["generator"]["type"]="cityworld:hg_terrain"
                elif defect=="settings_id":generator["generator"]["settings"]="cityworld:normal"
                else:generator["resolved_settings"]={}
                save(path,generator);rebind(directory,"fresh",reports[2])
                with self.assertRaises(ValueError):packaged.verify_attestations(directory,manifest,reports,host)

    def test_original_cut_and_normal_stop_must_bind_their_own_process(self):
        with tempfile.TemporaryDirectory() as value:
            directory=Path(value);manifest,reports,host=native_observations(directory)
            packaged.verify_receipt_binding(directory,"fresh",reports[2])
            for defect in ("missing","different_process","different_hash","loose_profile"):
                altered=deepcopy(reports[2])
                if defect=="missing":altered.pop("generator_attestation_sha256")
                elif defect=="different_process":altered["process_id"]=reports[1]["process_id"]
                elif defect=="different_hash":altered["runtime_attestation_sha256"]="f"*64
                else:altered["runtime_profile"]=profiles.LOOSE
                with self.subTest(defect=defect),self.assertRaises(ValueError):packaged.verify_receipt_binding(directory,"fresh",altered)

    def test_identical_fml_environment_roots_do_not_create_an_extra_authority(self):
        with tempfile.TemporaryDirectory() as value:
            directory=Path(value);manifest,reports,host=native_observations(directory)
            path=directory/"city-parking-runtime-fresh.json";runtime=packaged.read(path)
            runtime.update(mod_classes_environment_present=True,mod_classes_environment=runtime["mod_folders"])
            save(path,runtime);rebind(directory,"fresh",reports[2])
            self.assertEqual(set(profiles.PHASES),set(packaged.verify_attestations(directory,manifest,reports,host)))

    def test_a_reused_attestation_session_or_missing_native_mod_is_rejected(self):
        for defect in ("session","missing_mod","duplicate_mod"):
            with tempfile.TemporaryDirectory() as value,self.subTest(defect=defect):
                directory=Path(value);manifest,reports,host=native_observations(directory);path=directory/"city-parking-runtime-reopen.json";runtime=packaged.read(path)
                if defect=="session":
                    runtime["session"]=uid(200);generator=packaged.read(directory/"city-parking-generator-reopen.json");generator["session"]=uid(200)
                    save(directory/"city-parking-generator-reopen.json",generator)
                elif defect=="missing_mod":runtime["mod_files"]=[row for row in runtime["mod_files"] if row["mods"]!=["tellus"]]
                else:runtime["mod_files"].append(deepcopy(runtime["mod_files"][-1]))
                save(path,runtime);rebind(directory,"reopen",reports[3])
                with self.assertRaises(ValueError):packaged.verify_attestations(directory,manifest,reports,host)


if __name__=="__main__":unittest.main()
