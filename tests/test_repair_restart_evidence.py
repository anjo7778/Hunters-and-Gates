"""Synthetic reader/host controls only. These records are never native gameplay evidence."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_repair_restart import OBSERVER_PROPERTIES, verify_chain, verify_manifest
from run_repair_restart import launch, retain_checkpoint

RUN = "39fb1197-eb69-465c-a61c-6c9b2022bf20"
JOB = "b79d6a6b-ceac-473a-adfb-190c74f07676"
WORKER = "431cb848-0f1e-42aa-832f-e895ff1ab1df"
TICKET = "6d33d57c-6027-4b2e-a429-cf6a3868d540"
PLAYERS = ["1b5602df-7e2a-4f76-aa2f-6f5e5b04b403", "394e3053-f2cc-4d62-8f11-3200dfb8398c", "a6cf0190-a92e-40c2-9b1a-c711439024c5"]
TIMES = dict(pickup_tick=24180, booked_tick=24200, arrival_tick=24700,
             delivery_tick=24780, support_tick=24840, completion_tick=24900)
BASE = dict(money=34509255, treasury=1000, supplier_value=5000, stock_value=1000, sales=0,
            worker_gold=0, wages=0, last_paid_cycle=0, wage=45, transport_settlement=0, external_inflow=0, external_outflow=0)


def observed(name, tick, walked=30, process_walked=30, road_samples=5):
    phase = "support" if name == "support_paid" else "complete" if name == "door_paid" else name
    carried = phase in ("cargo", "pickup", "booked", "arrived")
    delivered = phase in ("delivered", "support", "complete")
    fees = 2 if phase == "complete" else 1 if phase == "support" else 0
    row = dict(tick=tick, job=JOB, worker=WORKER, ticket=None if phase in ("published", "pickup") else TICKET,
               cursor=3 if phase == "complete" else 0, restored=2 if phase == "complete" else 0,
               support_index=-1 if fees else 2, paid_ahead=[2] if phase == "support" else [],
               cargo=int(carried), cargo_index=2 if carried else -1, cargo_item="minecraft:smooth_quartz" if carried else "",
               repair_worker="" if phase == "complete" else WORKER,
               source_quartz=1 if phase == "published" else 0, worksite_quartz=1 if phase == "delivered" else 0,
               source_doors=0, worksite_doors=0 if phase == "complete" else 1, source_gold_ingots=5,
               money=BASE["money"], treasury=1000-(12 if delivered else 0)-fees,
               supplier_value=5000+(12 if delivered else 0)+fees, stock_value=1000, sales=12 if delivered else 0,
               worker_gold=45 if fees else 0, wages=45 if fees else 0, last_paid_cycle=1 if fees else 0,
               transport_settlement=0, external_inflow=0, external_outflow=0, baseline=deepcopy(BASE),
               journey_started=24100, cycle_wait_started=100, work_cycle=1, observed_cycle=0,
               plan="a"*64, road="b"*64, route="b"*32+"-2996fbfa-3c55-3fce-8055-37dd4e222bbb", route_distance=108,
               walked=walked, process_walked=process_walked, largest_step=0.55, road_samples=road_samples)
    row.update({key: value if tick >= value else -1 for key, value in TIMES.items()})
    return row


def records():
    props = dict(facing="north", half="lower", hinge="left", open="true", powered="false")
    return [dict(position=[1100038, 72, 600026], block="minecraft:iron_door", properties=props),
            dict(position=[1100038, 73, 600026], block="minecraft:iron_door", properties=dict(props, half="upper")),
            dict(position=[1100038, 71, 600026], block="minecraft:smooth_quartz", properties={})]


def receipts():
    owners = {path: "a"*64 for path in ("level.dat", "data/huntersgates_infrastructure.dat", "data/huntersgates_road_construction.dat",
              "data/hunter_society.dat", "data/chunks.dat", "region/r.2148.1171.mca", *("playerdata/"+p+".dat" for p in PLAYERS))}
    phases = ("cargo", "support", "complete"); times = (24250, 24840, 24900); rows = []
    for index, (stage, tick) in enumerate(zip(phases, times)):
        stopped = observed(stage, tick, (30, 120, 120.5)[index], (30, 90, .5)[index], (5, 300, 300)[index])
        native = deepcopy(records())
        for cell_index, cell in enumerate(native):
            if stage == "cargo" or stage == "support" and cell_index < 2: cell.update(block="minecraft:air", properties={})
        row = dict(schema=1, run=RUN, stage=stage, status="passed" if stage == "complete" else stage+"_saved",
                   pid=101+index, process_started=f"2026-12-07T01:0{index}:00Z", world=str(Path("/isolated/native-world").resolve()), native_seed=606,
                   tick_rate=20, native_stop_returned=True, boot_time=0 if index == 0 else times[index-1], saved_time=tick,
                   state=stopped, stopped_state=deepcopy(stopped), witness_sha256=("d", "e", "f")[index]*64,
                   owner_sha256=deepcopy(owners), players=PLAYERS.copy(), source_barrel_position=[1099958,72,600036],
                   worksite_barrel_position=[1100028,72,600052], road_proof_count=60, retained_chunks=160,
                   original_records=records(), native_cells=native)
        if index:
            row.update(previous_witness_sha256=rows[-1]["witness_sha256"], same_logical_worker=WORKER,
                       initial_state=dict(deepcopy(rows[-1]["state"]), process_walked=0),
                       initial_native_cells=deepcopy(rows[-1]["native_cells"]), normal_view_materialized_tick=times[index-1]+1,
                       exact_saved_services_loaded=True, exact_saved_infrastructure_loaded=True, exact_saved_road_view_loaded=True,
                       exact_native_barrels_loaded=True, exact_native_cells_loaded=True, native_playerdata_loaded=True,
                       original_body_absent=True, original_forced_chunks_loaded=True)
        names = (("published", "pickup", "booked"), ("arrived", "delivered", "support_paid"), ("door_paid",))[index]
        ticks = ((24100, 24180, 24200), (24700, 24780, 24840), (24900,))[index]
        row["events"] = [dict(observed(name, at), event=name) for name, at in zip(names, ticks)]
        rows.append(row)
    host = dict(schema=1, run=RUN, observer_properties=OBSERVER_PROPERTIES.copy(), cumulative_journey_ticks=2400)
    for i, stage in enumerate(phases): host.update({stage+"_pid":101+i, stage+"_exit":0, stage+"_timed_out":False})
    return [*rows, host]


class EvidenceTests(unittest.TestCase):
    def rejected(self, mutate):
        rows = receipts(); mutate(rows)
        with self.assertRaises(ValueError): verify_chain(*rows)

    def test_relative_world_cannot_qualify_even_when_all_receipts_agree(self):
        rows = list(receipts())
        for row in rows[:3]: row["world"] = "relative/native-world"
        with self.assertRaisesRegex(ValueError, "same original native world"):
            verify_chain(*rows)

    def test_complete_synthetic_chain_keeps_narrow_scope(self):
        result = verify_chain(*receipts())
        self.assertEqual((result["native_jvms"], result["delivery_gold"], result["labor_gold"], result["ordinary_wages"]), (3,12,2,45))
        self.assertIn("no generated-world", result["scope"])

    def test_all_three_normal_processes_are_required(self):
        for index, key, value in [(0,"status","passed"),(1,"status","running"),(2,"status","support_saved"),
                                  (1,"stage","cargo"),(2,"native_stop_returned",False),(3,"complete_exit",74),
                                  (3,"support_timed_out",True),(3,"cargo_pid",999),(3,"cargo_exit",False)]:
            with self.subTest(index=index,key=key): self.rejected(lambda r: r[index].__setitem__(key,value))

    def test_same_jvm_replacement_world_and_worker_are_denied(self):
        for index, key, value in [(1,"pid",101),(2,"process_started","2026-12-07T01:00:00Z"),
                                  (1,"world","/replacement/native-world"),(2,"native_seed",607),
                                  (1,"same_logical_worker",JOB),(1,"run",JOB)]:
            def change(r):
                r[index][key]=value
                if key=="pid": r[3][r[index]["stage"]+"_pid"]=value
            with self.subTest(index=index,key=key): self.rejected(change)

    def test_original_clock_and_cumulative_allowance_cannot_reset(self):
        for index,key,value in [(1,"boot_time",24251),(2,"boot_time",24250),(2,"tick_rate",100),
                                (2,"saved_time",26500)]:
            with self.subTest(key=key): self.rejected(lambda r:r[index].__setitem__(key,value))
        for key,value in [("journey_started",24840),("cycle_wait_started",0),("work_cycle",2),("observed_cycle",1)]:
            with self.subTest(key=key): self.rejected(lambda r:r[2]["state"].__setitem__(key,value))
        self.rejected(lambda r:r[3].__setitem__("cumulative_journey_ticks",4800))

    def test_future_cargo_cannot_be_lost_or_reassigned(self):
        for key,value in [("cargo",0),("cargo_index",0),("cargo_item","minecraft:iron_door"),("support_index",-1),
                          ("cursor",2),("restored",1),("source_quartz",1),("worksite_quartz",1),("repair_worker","")]:
            with self.subTest(key=key): self.rejected(lambda r:r[0]["state"].__setitem__(key,value))

    def test_paid_floor_is_not_prefix_completion_or_second_stock(self):
        for key,value in [("cursor",1),("restored",1),("paid_ahead",[]),("support_index",2),("cargo",1),
                          ("worksite_quartz",1),("worksite_doors",0),("repair_worker","")]:
            with self.subTest(key=key): self.rejected(lambda r:r[1]["state"].__setitem__(key,value))

    def test_final_pair_uses_two_total_work_fees_and_releases_original_worker(self):
        for key,value in [("cursor",2),("restored",3),("paid_ahead",[2]),("worksite_doors",1),("repair_worker",WORKER),
                          ("sales",24),("treasury",985),("supplier_value",5015),("worker_gold",90),("wages",90),("last_paid_cycle",2)]:
            with self.subTest(key=key): self.rejected(lambda r:r[2]["state"].__setitem__(key,value))

    def test_native_money_cannot_be_normalized_or_minted(self):
        for key,value in [("money",BASE["money"]+1),("treasury",988),("external_inflow",1),
                          ("external_outflow",1),("supplier_value",5012),("stock_value",999)]:
            with self.subTest(key=key): self.rejected(lambda r:r[1]["state"].__setitem__(key,value))
        self.rejected(lambda r:r[2]["state"]["baseline"].__setitem__("treasury",999))

    def test_absent_native_recovery_witness_fails(self):
        for key in ("exact_saved_services_loaded","exact_saved_infrastructure_loaded","exact_saved_road_view_loaded",
                    "exact_native_barrels_loaded","exact_native_cells_loaded","native_playerdata_loaded",
                    "original_body_absent","original_forced_chunks_loaded"):
            with self.subTest(key=key): self.rejected(lambda r:r[1].__setitem__(key,False))

    def test_initial_loaded_custody_cannot_be_hydrated(self):
        for key,value in [("cargo",0),("support_index",0),("money",BASE["money"]+1),("process_walked",1),("tick",24251)]:
            with self.subTest(key=key): self.rejected(lambda r:r[1]["initial_state"].__setitem__(key,value))
        self.rejected(lambda r:r[2]["initial_state"].__setitem__("paid_ahead",[]))

    def test_saved_native_world_owner_and_three_player_files_are_required(self):
        for key in ("level.dat","data/hunter_society.dat","data/huntersgates_road_construction.dat","data/chunks.dat","region/r.2148.1171.mca","playerdata/"+PLAYERS[0]+".dat"):
            with self.subTest(key=key): self.rejected(lambda r:r[1]["owner_sha256"].pop(key))
        self.rejected(lambda r:r[1].__setitem__("players",PLAYERS[:2]+[PLAYERS[0]]))
        self.rejected(lambda r:r[1]["owner_sha256"].__setitem__("../replacement.dat","a"*64))

    def test_actual_original_cells_and_record_order_are_required(self):
        self.rejected(lambda r:r[0]["native_cells"][2].update(block="minecraft:smooth_quartz"))
        self.rejected(lambda r:r[1]["native_cells"][2].update(block="minecraft:gold_block"))
        self.rejected(lambda r:r[2]["native_cells"][0]["properties"].update(facing="south"))
        self.rejected(lambda r:r[2]["native_cells"][1].update(block="minecraft:air",properties={}))
        self.rejected(lambda r:r[1]["original_records"].reverse())
        self.rejected(lambda r:r[1]["initial_native_cells"][2].update(block="minecraft:smooth_quartz"))

    def test_door_live_open_state_is_not_a_fixed_property_rewrite(self):
        r=receipts()
        for cell in r[2]["native_cells"][:2]: cell["properties"]["open"]="false"
        self.assertEqual(verify_chain(*r)["labor_gold"],2)

    def test_checkpoint_hash_and_original_road_cannot_change(self):
        self.rejected(lambda r:r[1].__setitem__("previous_witness_sha256","f"*64))
        self.rejected(lambda r:r[2].__setitem__("previous_witness_sha256","d"*64))
        for key,value in [("route","d"*64),("road","a"*64),("route_distance",107)]:
            with self.subTest(key=key): self.rejected(lambda r:r[1]["state"].__setitem__(key,value))
        self.rejected(lambda r:r[1].__setitem__("road_proof_count",0))

    def test_no_missing_duplicate_or_replayed_native_transitions(self):
        self.rejected(lambda r:r[1]["events"].pop())
        self.rejected(lambda r:r[1]["events"].__setitem__(1,deepcopy(r[1]["events"][0])))
        self.rejected(lambda r:r[2]["events"][0].__setitem__("tick",24840))
        self.rejected(lambda r:r[2]["state"].__setitem__("support_tick",24900))
        self.rejected(lambda r:r[0]["state"].__setitem__("delivery_tick",24249))

    def test_body_recreation_is_not_counted_as_native_walking(self):
        for key,value in [("process_walked",0),("walked",130),("largest_step",1.50001),("road_samples",1),
                          ("walked",float("nan")),("largest_step",float("inf"))]:
            with self.subTest(key=key): self.rejected(lambda r:r[1]["state"].__setitem__(key,value))
        self.rejected(lambda r:r[1].__setitem__("normal_view_materialized_tick",24250))

    def test_boolean_float_and_alternate_observer_aliases_are_denied(self):
        for key,value in [("cargo",True),("cursor",0.0),("money",float(BASE["money"])),("paid_ahead",[2.0])]:
            with self.subTest(key=key): self.rejected(lambda r:r[1]["state"].__setitem__(key,value))
        self.rejected(lambda r:r[3].__setitem__("observer_properties",OBSERVER_PROPERTIES+["-Dhuntersgates.developmentRestart=true"]))


class HostTests(unittest.TestCase):
    def test_exact_stopped_bytes_are_retained_before_reopening(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary); world=root/"native-world";world.mkdir()
            expected={}
            for index in range(9):
                name=f"data/native{index}.dat";p=world/name;p.parent.mkdir(exist_ok=True);p.write_bytes(bytes([index])+b"native")
                expected[name]=hashlib.sha256(p.read_bytes()).hexdigest()
            self.assertEqual(retain_checkpoint(root,"cargo",expected),expected)
            for name,sha in expected.items(): self.assertEqual(hashlib.sha256((root/"cargo-native-files"/name).read_bytes()).hexdigest(),sha)
            with self.assertRaises(ValueError): retain_checkpoint(root,"cargo",expected)
            (world/"data/native0.dat").write_bytes(b"changed")
            with self.assertRaises(ValueError): retain_checkpoint(root,"support",expected)

    def test_canonical_vm_observer_override_is_after_provider_arguments(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);config={"jvm_provider_arguments":["-Dhuntersgates.developmentRestart=true","-Dfml.modFolders=exact"],"main_class":"net.neoforged.devlaunch.Main","mod_classes":"exact"}
            with patch("run_repair_restart.subprocess.Popen") as process:
                process.return_value.pid=321;process.return_value.wait.return_value=0
                result=launch(Path("/verified/java"),root/"vm",root/"program",config,root/"classpath",root,RUN,"support",300,2048)
                command=process.call_args.args[0]
                self.assertLess(command.index("-Dhuntersgates.developmentRestart=true"),command.index("-Dhuntersgates.developmentRestart=false"))
                self.assertEqual(command[command.index(OBSERVER_PROPERTIES[0]):command.index(OBSERVER_PROPERTIES[0])+3],OBSERVER_PROPERTIES)
                self.assertEqual(result["support_exit"],0)
                process.return_value.wait.assert_called_once_with(timeout=300)


def manifest():
    required = ("NativeSocietyDevelopmentRestartGameTests.java", "DevelopmentRestartServer.java", "NativeSocietyDevelopmentJourneyGameTests.java",
                "CityDevelopment.java", "CityLifeCodec.java", "CityCivilianViewPersistenceMixin.java", "NativeStopEvidence.java", "NativeStopEvidenceMixin.java",
                "NativeSocietyRepairRestartGameTests.java", "RepairRestartServer.java", "NativeSocietyMunicipalJourneyGameTests.java", "CityReconstruction.java",
                "CityRepairCrew.java", "CityRepairProcurement.java", "MunicipalRepairSelection.java", "MunicipalRepairUnit.java", "MunicipalRepairSupply.java",
                "CityLifeState.java", "RoadConstructionSavedData.java", "RoadConstructionServer.java", "CityWalking.java",
                "run_repair_restart.py", "verify_repair_restart.py", "test_repair_restart_evidence.py")
    sources = {"source/"+name:"a"*64 for name in required}
    sources.update({f"source/Other{i}.java":"b"*64 for i in range(100)})
    compiled = {"compiled/"+name:"c"*64 for name in ("NativeSocietyDevelopmentRestartGameTests.class", "NativeSocietyRepairRestartGameTests.class", "RepairRestartServer.class")}
    compiled.update({f"compiled/Other{i}.class":"d"*64 for i in range(100)})
    folders = "huntersgates%%/actual/main:huntersgates_test%%/actual/test"
    return dict(schema=1, runtime_profile="pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz", source_files=sources, compiled_files=compiled,
                runtime_mods=[dict(name=name,sha256="e"*64) for name in ("SLR1.3.3.jar","SLHS-1.0.11.jar",*(f"dependency{i}.jar" for i in range(8)))],
                launch=dict(main_class="net.neoforged.devlaunch.Main",classpath=[f"/actual/classpath{i}" for i in range(10)],
                            jvm_provider_arguments=["-Dfml.modFolders="+folders],mod_classes=folders,
                            argument_files_sha256={"addon/build/moddev/vm.txt":"f"*64,"addon/build/moddev/program.txt":"a"*64}))


class PreparedManifestTests(unittest.TestCase):
    def verify(self, row):
        with tempfile.TemporaryDirectory() as temporary:
            path=Path(temporary)/"prepared.json";path.write_text(json.dumps(row));return verify_manifest(path)

    def test_original_preparation_must_include_new_compiled_observer_and_reader(self):
        self.assertEqual(self.verify(manifest())["native_jars"],10)
        for group,name in [("source_files","source/CityRepairProcurement.java"),
                           ("source_files","source/run_repair_restart.py"),
                           ("source_files","source/test_repair_restart_evidence.py"),
                           ("compiled_files","compiled/NativeSocietyRepairRestartGameTests.class"),
                           ("compiled_files","compiled/RepairRestartServer.class")]:
            with self.subTest(name=name):
                row=manifest();del row[group][name]
                with self.assertRaises(ValueError):self.verify(row)

    def test_alternate_profile_or_gametest_main_cannot_qualify(self):
        row=manifest();row["runtime_profile"]="without-society"
        with self.assertRaises(ValueError):self.verify(row)
        row=manifest();row["launch"]["main_class"]="net.minecraft.gametest.framework.GameTestServer"
        with self.assertRaises(ValueError):self.verify(row)

    def test_missing_native_owner_or_hash_is_rejected(self):
        row=manifest();row["runtime_mods"][0]["name"]="unreviewed-SLR.jar"
        with self.assertRaises(ValueError):self.verify(row)
        row=manifest();row["source_files"]["source/CityReconstruction.java"]=""
        with self.assertRaises(ValueError):self.verify(row)


if __name__ == "__main__": unittest.main()
