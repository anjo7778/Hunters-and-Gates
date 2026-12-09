"""Synthetic reader and host controls; none of these records are native gameplay evidence."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_municipal_restart import OBSERVER_PROPERTIES, PROFILE, verify_chain, verify_manifest, verify_run
from run_municipal_restart import launch, retain_checkpoint

RUN = "8ae344a7-e6f8-4bec-8354-8fe47a571724"
WORKER = "7f20de8b-3058-49e5-b357-c7025d9d2502"
PLAYER = "3125145f-6062-49b9-9f0c-c6ccf6c9b0c2"
SOURCE = "f/0/1/government/0"
FUNDS = dict(money=1_000_000, public=900_000, initial_capital=1_000_000, external_inflow=0, external_outflow=0)
POLICY = dict(revision=1, density=1, autonomous_summits=False, autonomous_tactics=False)


def slot(item, count):
    return dict(item="minecraft:" + item if count else "", count=count)


def resources(cut):
    initial = cut == "initial"; partial = cut == "burning"
    banks = [dict(input=slot("cobblestone", 9 if initial else 8 if partial else 1), fuel=slot("coal", int(initial)),
                  output=slot("stone", 0 if initial else 1 if partial else 8), burn=1350 if partial else 0,
                  cook=50 if partial else 0, cook_total=200) for _ in range(3)]
    if not initial: banks[0]["output"] = slot("stone", 0 if partial else 7)
    return dict(furnaces=banks, clean=[2 if initial else 3 if partial else 0, 0, 0, 0, 0],
                sewage=[1 if initial or partial else 3, 0 if initial or partial else 1, 0, 0, 0],
                rain=[int(initial), 0, 0, 0, 0], charcoal=2 if initial else 0,
                stock_stone=0 if initial or partial else 1, cargo_stone=int(partial))


def operator(delivered=0, carried=False):
    return dict(worker=WORKER, employer="f/0/1/workshop/0", worker_gold=200 + (45 if delivered else 0),
                employer_cash=5000 + delivered - (45 if delivered else 0), wages=45 if delivered else 0,
                last_paid_cycle=0 if delivered else -1, work_cycle=0, delivered_batches=delivered,
                job=dict(facility=SOURCE, supplier=SOURCE, worker=WORKER, work="OUTPUT", bank=0,
                         item="minecraft:stone", phase="CARRY", count=1) if carried else None)


def receipts():
    stages = ("burning", "exhausted", "reopen"); times = (350, 1740, 1960); rows = []
    owners = {name: "a" * 64 for name in ("level.dat", "data/hunter_society.dat", "data/huntersgates_infrastructure.dat",
               "data/chunks.dat", "region/r.2734.2734.mca", "playerdata/" + PLAYER + ".dat")}
    for index, (stage, at) in enumerate(zip(stages, times)):
        row = dict(schema=1, run=RUN, stage=stage, status="passed" if index == 2 else stage + "_saved",
                   pid=201 + index, process_started=f"2026-12-09T01:0{index}:00Z", world="/isolated/native-world", native_seed=707,
                   tick_rate=20, native_stop_returned=True, setup_process_only=index == 0,
                   boot_time=0 if index == 0 else times[index - 1], saved_time=at, fuel_started=100,
                   capture_phase="stop_request_before_native_shutdown", stop_requested_time=at,
                   native_cells_verified_from_disk=True, no_native_ticks_after_stop_request=True,
                   worker=WORKER, source_facility=SOURCE, plan="a" * 64,
                   resources=resources(stage), operator=operator(int(index > 0), index == 0),
                   funds=dict(FUNDS, public=FUNDS["public"] - int(index > 0)), policy=deepcopy(POLICY),
                   settlements=1 if index == 0 else 4, denied_settlements=0 if index == 0 else 200,
                   power_observation=7 if index == 0 else 0, water_observation=3 if index == 0 else 0,
                   services_sha256=("b", "c", "d")[index] * 64, infrastructure_sha256="e" * 64,
                   witness_sha256=("f", "0", "1")[index] * 64, owner_sha256=deepcopy(owners))
        if index == 0:
            row.update(declared_initial_resources=resources("initial"), initial_resources=resources("initial"),
                       initial_funds=deepcopy(FUNDS), initial_policy=deepcopy(POLICY), initial_operator=operator())
        else:
            prior = rows[-1]
            row.update({"initial_" + key: deepcopy(prior[key]) for key in
                        ("resources", "funds", "policy", "operator", "services_sha256", "infrastructure_sha256", "settlements")})
            row.update(previous_witness_sha256=prior["witness_sha256"], exact_saved_services_loaded=True,
                       exact_saved_infrastructure_loaded=True, exact_saved_native_cells_loaded=True,
                       original_forced_tickets_loaded=True, native_playerdata_loaded=True, original_body_absent=True)
            if index == 1:
                row.update(first_cargo_delivered=True, first_delivery_tick=410, normal_view_materialized_tick=351,
                           walked=14.5, largest_step=.48)
        rows.append(row)
    host = dict(schema=1, run=RUN, observer_properties=OBSERVER_PROPERTIES.copy(), native_stage_tick_budget=2000)
    for index, stage in enumerate(stages): host.update({stage + "_pid": 201 + index, stage + "_exit": 0, stage + "_timed_out": False})
    return [*rows, host]


def manifest():
    required = ("NativeSocietyMunicipalRestartGameTests.java", "MunicipalRestartServer.java", "MunicipalGeneration.java",
                "NativeSocietyMunicipalPlantOperationsGameTests.java", "MunicipalWaterWorks.java", "MunicipalPlantOperations.java", "MunicipalPlantCustody.java", "CityLifeCodec.java", "CityCivilianViewPersistenceMixin.java",
                "NativeStopEvidence.java", "NativeStopEvidenceMixin.java", "run_municipal_restart.py",
                "verify_municipal_restart.py", "test_municipal_restart_evidence.py")
    source = {"source/" + name: "a" * 64 for name in required}
    source.update({f"source/Other{i}.java": "b" * 64 for i in range(100)})
    compiled = {"compiled/" + name: "c" * 64 for name in ("NativeSocietyMunicipalRestartGameTests.class", "MunicipalRestartServer.class", "NativeSocietyMunicipalPlantOperationsGameTests.class", "MunicipalPlantCustody.class")}
    compiled.update({f"compiled/Other{i}.class": "d" * 64 for i in range(100)})
    folders = "huntersgates%%/actual/main:huntersgates_test%%/actual/test"
    return dict(schema=1, runtime_profile=PROFILE, source_files=source, compiled_files=compiled,
                runtime_mods=[dict(name=name, sha256="e" * 64) for name in ("SLR1.3.3.jar", "SLHS-1.0.11.jar", *(f"dependency{i}.jar" for i in range(8)))],
                launch=dict(main_class="net.neoforged.devlaunch.Main", classpath=[f"/actual/classpath{i}" for i in range(10)],
                            jvm_provider_arguments=["-Dfml.modFolders=" + folders], mod_classes=folders,
                            argument_files_sha256={"addon/build/moddev/vm.txt": "f" * 64, "addon/build/moddev/program.txt": "a" * 64}))


class EvidenceTests(unittest.TestCase):
    def rejected(self, mutate):
        rows = receipts(); mutate(rows)
        with self.assertRaises(ValueError): verify_chain(*rows)

    def test_complete_synthetic_chain_retains_component_scope(self):
        result = verify_chain(*receipts())
        self.assertEqual((result["native_jvms"], result["native_stone_produced"], result["charcoal_used"], result["ordinary_same_cycle_wages"]), (3, 24, 2, 45))
        self.assertIn("no generated city", result["scope"])

    def test_all_three_normal_processes_and_sole_observer_are_required(self):
        for index, key, value in ((0,"status","passed"), (1,"status","running"), (2,"native_stop_returned",False),
                                  (1,"stage","burning"), (1,"setup_process_only",True), (3,"reopen_exit",74),
                                  (3,"exhausted_timed_out",True), (3,"burning_exit",False), (3,"native_stage_tick_budget",4000)):
            with self.subTest(key=key): self.rejected(lambda r:r[index].__setitem__(key,value))
        self.rejected(lambda r:r[3]["observer_properties"].append("-Dhuntersgates.developmentRestart=true"))

    def test_pre_stop_snapshot_alone_or_a_later_saved_tick_cannot_qualify(self):
        for index, key, value in ((0,"capture_phase","after_world_close"), (1,"native_cells_verified_from_disk",False),
                                  (2,"no_native_ticks_after_stop_request",False), (2,"stop_requested_time",1959)):
            with self.subTest(key=key): self.rejected(lambda r:r[index].__setitem__(key,value))
        self.rejected(lambda r:r[1].pop("native_cells_verified_from_disk"))

    def test_same_jvm_clock_reset_or_other_world_cannot_qualify(self):
        for index, key, value in ((1,"process_started","2026-12-09T01:00:00Z"), (1,"world","/another/native-world"),
                                  (2,"native_seed",708), (1,"boot_time",351), (2,"tick_rate",100), (2,"saved_time",5000), (1,"worker",PLAYER)):
            with self.subTest(key=key): self.rejected(lambda r:r[index].__setitem__(key,value))
        self.rejected(lambda r:(r[1].update(pid=201), r[3].update(exhausted_pid=201)))

    def test_native_fuel_input_output_and_saved_cargo_are_conserved(self):
        self.rejected(lambda r:r[0]["resources"]["furnaces"][0].update(burn=0))
        self.rejected(lambda r:r[1]["resources"]["furnaces"][1].update(burn=1))
        self.rejected(lambda r:r[2]["resources"]["furnaces"][2].update(fuel=slot("coal",1)))
        self.rejected(lambda r:r[2]["resources"]["furnaces"][1]["output"].update(count=9))
        self.rejected(lambda r:r[0]["resources"].update(cargo_stone=0))
        self.rejected(lambda r:r[1]["resources"].update(stock_stone=2))

    def test_filter_or_water_resurrection_and_duplicate_settlement_are_denied(self):
        for index, key, value in ((0,"charcoal",1), (1,"charcoal",2), (2,"clean",[1,0,0,0,0]),
                                  (1,"sewage",[3,0,0,0,0]), (2,"rain",[1,0,0,0,0])):
            with self.subTest(key=key): self.rejected(lambda r:r[index]["resources"].__setitem__(key,value))
        self.rejected(lambda r:r[1].update(settlements=5))
        self.rejected(lambda r:r[2].update(denied_settlements=0))

    def test_loaded_owner_cannot_be_hydrated_or_omitted(self):
        for key in ("exact_saved_services_loaded", "exact_saved_infrastructure_loaded", "exact_saved_native_cells_loaded",
                    "original_forced_tickets_loaded", "native_playerdata_loaded", "original_body_absent"):
            with self.subTest(key=key): self.rejected(lambda r:r[1].__setitem__(key,False))
        self.rejected(lambda r:r[1]["initial_resources"].update(charcoal=2))
        self.rejected(lambda r:r[1]["initial_operator"]["job"].update(phase="PICKUP",count=0))
        self.rejected(lambda r:r[2].update(initial_services_sha256="f"*64))
        self.rejected(lambda r:r[2].update(previous_witness_sha256="e"*64))

    def test_real_native_delivery_and_same_worker_are_required(self):
        self.rejected(lambda r:r[0]["operator"]["job"].update(worker=PLAYER))
        self.rejected(lambda r:r[0]["operator"]["job"].update(item="minecraft:coal"))
        for key, value in (("first_cargo_delivered",False), ("first_delivery_tick",350), ("walked",0),
                           ("largest_step",2), ("walked",float("nan")), ("normal_view_materialized_tick",411)):
            with self.subTest(key=key): self.rejected(lambda r:r[1].__setitem__(key,value))

    def test_original_work_fee_and_wage_cannot_replay(self):
        for key, value in (("worker_gold",290), ("wages",90), ("employer_cash",5000), ("delivered_batches",2), ("last_paid_cycle",1)):
            with self.subTest(key=key): self.rejected(lambda r:r[1]["operator"].__setitem__(key,value))
        for key, value in (("money",1_000_001), ("public",900_000), ("external_inflow",1), ("external_outflow",1)):
            with self.subTest(key=key): self.rejected(lambda r:r[2]["funds"].__setitem__(key,value))
        self.rejected(lambda r:r[2]["policy"].update(revision=0))

    def test_original_native_world_owners_are_mandatory(self):
        for key in receipts()[0]["owner_sha256"]:
            with self.subTest(key=key): self.rejected(lambda r:r[1]["owner_sha256"].pop(key))
        self.rejected(lambda r:r[1]["owner_sha256"].update({"../foreign.dat":"a"*64}))


class HostControls(unittest.TestCase):
    def test_independent_reader_rejects_changed_original_native_disk_bytes(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);case=root/"native-case";case.mkdir();rows=receipts();host=rows[-1]
            manifest_path=root/"prepared-source.json";manifest_path.write_text(json.dumps(manifest()))
            host.update(status="passed",source="a"*40,source_mode="exact_committed",
                        prepared_manifest_sha256=hashlib.sha256(manifest_path.read_bytes()).hexdigest())
            for index,row in enumerate(rows[:3]):
                stage=row["stage"];row["world"]=str(case/"native-world")
                witness=case/(stage+".nbt");witness.write_bytes(("synthetic control witness "+stage).encode())
                row["witness_sha256"]=hashlib.sha256(witness.read_bytes()).hexdigest()
                if index:row["previous_witness_sha256"]=rows[index-1]["witness_sha256"]
                owner_root=case/(stage+"-native-files") if index<2 else case/"native-world"
                for relative in row["owner_sha256"]:
                    owner=owner_root/relative;owner.parent.mkdir(parents=True,exist_ok=True)
                    owner.write_bytes(("synthetic original "+stage+relative).encode())
                    row["owner_sha256"][relative]=hashlib.sha256(owner.read_bytes()).hexdigest()
                if index<2:host["before_"+rows[index+1]["stage"]+"_owner_sha256"]=deepcopy(row["owner_sha256"])
                (case/(stage+"-result.json")).write_text(json.dumps(row))
            report=root/"host-result.json";report.write_text(json.dumps(host))
            self.assertEqual(verify_run(report,"a"*40)["status"],"passed")
            (case/"burning-native-files/data/hunter_society.dat").write_bytes(b"synthetic replacement")
            with self.assertRaisesRegex(ValueError,"original saved owner"):verify_run(report,"a"*40)

    def test_checkpoint_retains_original_bytes_and_rejects_changed_or_replaced_files(self):
        with tempfile.TemporaryDirectory() as temporary:
            case=Path(temporary);world=case/"native-world";world.mkdir()
            expected={}
            for i in range(5):
                path=world/f"owner{i}.dat";path.write_bytes(f"original {i}".encode());expected[path.name]=hashlib.sha256(path.read_bytes()).hexdigest()
            self.assertEqual(retain_checkpoint(case,"burning",expected),expected)
            with self.assertRaises(ValueError):retain_checkpoint(case,"burning",expected)
            (world/"owner0.dat").write_bytes(b"rehydrated")
            with self.assertRaises(ValueError):retain_checkpoint(case,"exhausted",expected)
            self.assertEqual((case/"burning-native-files/owner0.dat").read_bytes(),b"original 0")

    def test_native_launch_overrides_other_observers_and_keeps_original_clock(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);config=dict(jvm_provider_arguments=["-Dhuntersgates.developmentRestart=true"],main_class="net.neoforged.devlaunch.Main",mod_classes="actual")
            with patch("run_municipal_restart.subprocess.Popen") as process:
                process.return_value.pid=777;process.return_value.wait.return_value=0
                result=launch(Path("/verified/java"),root/"vm",root/"program",config,root/"classpath",root,RUN,"exhausted",300,2048)
                args=process.call_args.args[0]
                self.assertLess(args.index("-Dhuntersgates.developmentRestart=true"),args.index("-Dhuntersgates.developmentRestart=false"))
                self.assertEqual(args[args.index(OBSERVER_PROPERTIES[0]):args.index(OBSERVER_PROPERTIES[0])+4],OBSERVER_PROPERTIES)
                self.assertNotIn("neoforge.gameTestServer"," ".join(args));self.assertEqual(result["exhausted_exit"],0)

    def test_prepared_source_requires_new_observer_owner_and_verifier(self):
        with tempfile.TemporaryDirectory() as temporary:
            path=Path(temporary)/"manifest.json"
            def verify(row):path.write_text(json.dumps(row));return verify_manifest(path)
            self.assertEqual(verify(manifest())["native_jars"],10)
            for group,key in (("source_files","source/MunicipalPlantOperations.java"),("source_files","source/verify_municipal_restart.py"),
                              ("source_files","source/MunicipalPlantCustody.java"),("compiled_files","compiled/MunicipalPlantCustody.class"),
                              ("compiled_files","compiled/MunicipalRestartServer.class")):
                row=manifest();del row[group][key]
                with self.subTest(key=key),self.assertRaises(ValueError):verify(row)
            row=manifest();row["runtime_profile"]="pack-cities-transport-society-legacy-city-provider-no-tacz"
            with self.assertRaises(ValueError):verify(row)
            row=manifest();row["launch"]["main_class"]="net.minecraft.gametest.framework.GameTestServer"
            with self.assertRaises(ValueError):verify(row)


if __name__ == "__main__": unittest.main()
