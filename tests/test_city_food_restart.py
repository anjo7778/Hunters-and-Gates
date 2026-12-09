"""Negative gate controls only; synthetic temporary files are not native qualification."""
from copy import deepcopy
import gzip
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import run_city_food_restart as host_tool
import verify_city_food_restart as gate
from test_workshop_restart import prepared_manifest

RUN = "00000000-0000-4000-8000-000000000001"
DRIVER = "00000000-0000-4000-8000-000000000002"
SOURCE = "a" * 40


def pair():
    owners = {**gate.FIXED_OWNERS, "society": "data/hunter_society.dat"}
    original = {relative: "b" * 64 for relative in ("level.dat", *owners.values(), "region/r.0.0.mca", "entities/r.0.0.mca")}
    first = {"shipment_id": "shipment:1", "sequence": 1, "source": "food/city_cycle/warehouse", "destination": "f/0/0/shop/0",
             "commodity": "minecraft:bread", "quantity": 8, "payment": 32}
    second = {**first, "shipment_id": "shipment:2", "sequence": 2}
    common = {"schema": 1, "run": RUN, "cut": gate.CUT, "source_sha": SOURCE,
              "scenario": gate.SCENARIO, "checkpoint_kind": gate.CHECKPOINT, "pilot_enabled": True,
              "provider": "sun.nio.fs.LinuxFileSystemProvider", "file_store": "overlay", "os": "Linux", "java": "21.0.13.1",
              "world": "/synthetic/case/native-world", "native_seed": 606, "manifest": first,
              "owner_paths": owners, "original_driver_uuid": DRIVER, "original_driver_preserved": True,
              "source_initial": 16, "receiver_initial": 16, "food_initial": 1100, "city_initial": 1_000_000,
              "money_initial": 1_001_100, "money_final": 1_001_100,
              "source_balance_initial": 998, "driver_balance_initial": 102, "driver_balance_final": 102,
              "receiver_balance_initial": 5000, "scheduler_interval_ticks": 200,
              "modern_generation_policy": deepcopy(gate.DISABLED_MODERN_POLICY)}
    fault = {**deepcopy(common), "stage": "fault", "status": "interrupted_at_verified_barrier", "pid": 100,
             "process_started": "2026-12-08T12:00:00Z", "boot_time": 0, "interruption_time": 420, "saved_world_tick": 420,
             "halt_code": 73, "graceful_shutdown": False, "source_state": "READY", "receiver_state": "APPLIED",
             "source_ack_present": False, "completed_deliveries": 0, "source_final": 8, "receiver_final": 24,
             "food_final": 1100, "city_final": 999_968, "in_flight_payment": 32, "source_balance_final": 998,
             "receiver_balance_final": 4888, "receiver_external_outflow": 32, "modern_policy_saved_before_work": True,
             "fault_owner_sha256": deepcopy(original), "fault_nbt_sha256": "c" * 64,
             "arrival_observed": True, "full_checkpoint_verified": True, "arrival_tick": 300,
             "receiver_saved_observed_tick": 420, "original_body_checkpoint_position": {"x": 10., "y": 80., "z": 10.}}
    resume = {**deepcopy(common), "stage": "resume", "status": "passed", "pid": 101,
              "process_started": "2026-12-08T12:01:00Z", "boot_time": 420, "interruption_time": 420, "saved_world_tick": 420,
              "finished_tick": 980, "no_replay_ticks": 220, "same_native_world": True, "exact_native_owners_loaded": True,
              "actual_return_observed": True, "second_delivery_observed": True, "original_ack_observed": True,
              "original_ack_count": 1, "second_ack_count": 1, "second_manifest": second, "completed_deliveries": 2,
              "source_final": 0, "receiver_final": 32, "food_final": 1164, "city_final": 999_936, "in_flight_payment": 0,
              "source_balance_final": 1062, "receiver_balance_final": 4856, "receiver_external_outflow": 64,
              "modern_policy_loaded_exactly": True, "resume_owner_sha256": deepcopy(original),
              "runner_forced_chunks_cleared": True, "forced_chunk_cleanup_policy": gate.FORCED_CHUNK_CLEANUP,
              "verified_pre_shutdown_owner_sha256": deepcopy(original), "result_nbt_sha256": "d" * 64,
              "level_dat_startup": {"original_sha256": original["level.dat"], "loaded_sha256": original["level.dat"],
                                    "original_last_played": 1000, "loaded_last_played": 2000, "native_data_unchanged": True},
              "original_body_loaded": True, "saved_materialization_marker_loaded": True, "original_body_loaded_tick": 421,
              "original_body_loaded_from_disk": True, "original_body_load_event_count": 1,
              "movement_observation_policy": gate.MOVEMENT_OBSERVATION, "motion_observation_started_tick": 421,
              "motion_observation_finished_tick": 980, "motion_observed_ticks": 560, "motion_server_post_samples": 559,
              "helper_attachment_tick": 430, "max_observed_tick_displacement": .3, "walked_before_helper": 2.,
              "original_body_position_at_helper": {"x": 12., "y": 80., "z": 10.},
              "original_body_position_loaded": {"x": 10., "y": 80., "z": 10.}, "walked_distance_after_restart": 40.,
              "checkpoint_tick_semantics": "first_observed_world_ticks_not_write_timestamps",
              "journeys": [dict(sequence=1, quantity=8, payment=32, admitted_tick=200, arrival_tick=300,
                                source_ready_saved_tick=400, receiver_saved_tick=420, source_paid_saved_tick=440, return_to_dock_tick=500),
                           dict(sequence=2, quantity=8, payment=32, admitted_tick=600, arrival_tick=700,
                                source_ready_saved_tick=720, receiver_saved_tick=740, source_paid_saved_tick=760, return_to_dock_tick=800)]}
    host = {"cut": gate.CUT, "run": RUN, "status": "passed", "fault_pid": 100, "resume_pid": 101,
            "fault_exit": 73, "resume_exit": 0, "fault_timed_out": False, "resume_timed_out": False,
            "fault_wall_seconds": 50., "resume_wall_seconds": 60., "before_resume_owner_sha256": deepcopy(original),
            "after_resume_owner_sha256": deepcopy(original)}
    return fault, resume, host


def prepared():
    result = prepared_manifest(gate.PROFILE)
    result["source_files"].update({key: "a" * 64 for key in gate.REQUIRED_SOURCES})
    for name in (*gate.NATIVE_CLASSES, "FoodRuntime", "FoodSavedData", "NativeCitySupplyScheduler", "NativeCitySupplySettlement"):
        result["compiled_files"]["addon/build/classes/synthetic/" + name + ".class"] = "b" * 64
    result["launch"].update(vm_file="/synthetic/repo/" + gate.VM_RELATIVE, program_file="/synthetic/repo/" + gate.PROGRAM_RELATIVE,
                            argument_files_sha256={gate.VM_RELATIVE: "c" * 64, gate.PROGRAM_RELATIVE: "d" * 64})
    return result


def nbt(fields):
    def string(value):
        value = value.encode("utf-8"); return struct.pack(">H", len(value)) + value
    def body(kind, value):
        if kind in (1, 3, 4): return struct.pack({1: ">b", 3: ">i", 4: ">q"}[kind], value)
        if kind == 7: return struct.pack(">i", len(value)) + value
        if kind == 8: return string(value)
        if kind == 9:
            element, values = value; return bytes([element]) + struct.pack(">i", len(values)) + b"".join(body(element, entry) for entry in values)
        if kind == 10: return b"".join(bytes([entry[0]]) + string(name) + body(*entry) for name, entry in value.items()) + b"\0"
        if kind == 12: return struct.pack(">i", len(value)) + b"".join(struct.pack(">q", entry) for entry in value)
        raise AssertionError("Unexpected synthetic NBT type")
    return gzip.compress(b"\x0a\0\0" + body(10, fields), mtime=0)


def saved_payloads(row, final=False):
    current = row["second_manifest"] if final else row["manifest"]
    saved = {key: value for key, value in current.items() if key != "shipment_id"}
    source = {"balance": row["source_balance_final"], "stock": {"minecraft:bread": row["source_final"]},
              "workers": [{"id": DRIVER, "role": "DRIVER"}]}
    food = {"businesses": {current["source"]: source}, "citizens": {DRIVER: {"balance": row["driver_balance_final"], "kind": "CIVILIAN"}},
            "shipments": {}, "orders": {}, "deliveryCount": row["completed_deliveries"], "shipmentSequence": current["sequence"]}
    if final: food["citySupplyAcknowledgements"] = {current["destination"]: saved}
    else:
        food["shipments"] = {current["shipment_id"]: {"id": current["shipment_id"], "from": current["source"],
                             "to": current["destination"], "item": "minecraft:bread", "quantity": 8, "escrow": 0,
                             "courier": DRIVER, "status": "WAITING_FOR_CITY_RECEIPT", "citySupply": saved}}
    receipt = {"shipmentSequence": current["sequence"], "source": current["source"], "destination": current["destination"],
               "good": "BREAD", "quantity": 8, "payment": 32}
    internal = row["receiver_balance_initial"] - row["receiver_balance_final"] - row["receiver_external_outflow"]
    city = {"businesses": [{"facility": current["destination"], "cash": row["receiver_balance_final"],
                           "stock": {"BREAD": row["receiver_final"]}, "finiteFoodSupplier": current["source"], "lastFoodIntake": receipt,
                           "employees": [], "totalSales": 0, "totalWages": 0}], "initialCapital": 1_000_000, "externalInflow": 0,
            "civilians": [], "publicFunds": [{"country": 0, "amount": 995_000 + internal}], "externalOutflow": row["receiver_external_outflow"]}
    return food, city


def write_economies(folder, row, final=False, mutate=None):
    food, city = saved_payloads(row, final)
    materialized, native_hunters = [DRIVER], []
    if mutate: mutate(food, city, materialized, native_hunters)
    fields = {"schema": (3, 1), "enabled": (1, 1), "economy": (7, json.dumps(food).encode()),
              "materialized": (9, (8, materialized)), "native_hunters": (9, (8, native_hunters))}
    target = folder / row["owner_paths"]["food"]; target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(nbt({"data": (10, fields)}))
    (folder / row["owner_paths"]["society"]).write_bytes(nbt({"data": (10, {
        "huntersgates_society_services": (10, {"citylife": (7, json.dumps(city).encode())})})}))


def write_level(path, tick, played, seed=606):
    path.write_bytes(nbt({"Data": (10, {"Time": (4, tick), "LastPlayed": (4, played),
                                      "WorldGenSettings": (10, {"seed": (4, seed)})})}))


def write_chunks(path, forced, extra=1, forced_kind=12):
    path.write_bytes(nbt({"DataVersion": (3, 3955), "data": (10, {"Forced": (forced_kind, forced),
                          "mod_ticket_control": (10, {"preserved": (3, extra)})})}))


def artifact(root):
    """A coherent gate fixture whose synthetic nature is explicit in this test module."""
    fault, resume, row = pair(); case = root / gate.CUT; case.mkdir()
    value = prepared(); vm = b"-Dneoforge.enableGameTest=true\n-Dhuntersgates.workshopRestart=true\n"; program = b"--launchTarget\nforgeserverdev\n"
    (root / "launch-vm-args.txt").write_bytes(vm); (root / "launch-program-args.txt").write_bytes(program)
    value["launch"]["argument_files_sha256"] = {gate.VM_RELATIVE: hashlib.sha256(vm).hexdigest(), gate.PROGRAM_RELATIVE: hashlib.sha256(program).hexdigest()}
    classpath = ":".join(value["launch"]["classpath"])
    (root / "launch-classpath-args.txt").write_bytes(('-cp\n"' + classpath + '"\n').encode("utf-8"))
    (root / "prepared-source.json").write_text(json.dumps(value))
    manifest_sha = gate.digest(root / "prepared-source.json")
    for stage, report in (("fault", fault), ("resume", resume)):
        snapshot = case / ("interrupted-native-files" if stage == "fault" else "final-native-files"); snapshot.mkdir()
        for relative in report["fault_owner_sha256" if stage == "fault" else "verified_pre_shutdown_owner_sha256"]:
            target = snapshot / relative; target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(b"synthetic native-file gate control")
        write_economies(snapshot, report, stage == "resume")
        write_level(snapshot / "level.dat", 420 if stage == "fault" else 980, 1000 if stage == "fault" else 3000)
        write_chunks(snapshot / report["owner_paths"]["forced_chunks"], (0, 1, 4294967297) if stage == "fault" else ())
        report["fault_owner_sha256" if stage == "fault" else "verified_pre_shutdown_owner_sha256"] = {
            relative: gate.digest(snapshot / relative) for relative in fault["fault_owner_sha256"]}
        row[stage + "_prepared_manifest_sha256"] = manifest_sha
        log = case / (stage + "-console.log"); log.write_text("Synthetic gate control; not a native JVM run.\n")
        row[stage + "_log_sha256"] = gate.digest(log)
    row["before_resume_owner_sha256"] = deepcopy(fault["fault_owner_sha256"])
    row["after_resume_owner_sha256"] = deepcopy(resume["verified_pre_shutdown_owner_sha256"])
    resume["verified_pre_shutdown_owner_sha256"][gate.FIXED_OWNERS["forced_chunks"]] = fault["fault_owner_sha256"][gate.FIXED_OWNERS["forced_chunks"]]
    resume["resume_owner_sha256"] = deepcopy(fault["fault_owner_sha256"])
    write_level(case / "startup-level.nbt", 420, 2000)
    resume["resume_owner_sha256"]["level.dat"] = gate.digest(case / "startup-level.nbt")
    resume["level_dat_startup"].update(original_sha256=fault["fault_owner_sha256"]["level.dat"], loaded_sha256=gate.digest(case / "startup-level.nbt"))
    for name in ("fixture.nbt", "fault.nbt", "result.nbt"): (case / name).write_bytes(nbt({"synthetic_gate_only": (1, 1)}))
    fault["fault_nbt_sha256"] = gate.digest(case / "fault.nbt"); resume["result_nbt_sha256"] = gate.digest(case / "result.nbt")
    row["fixture_nbt_sha256"] = gate.digest(case / "fixture.nbt")
    (case / "city-food-restart-run.marker").write_bytes((RUN + "\n").encode("ascii"))
    (case / "gametest-results.xml").write_text('<testsuite tests="1" failures="0"><testcase name="huntersgates:city_food_restart_resume" classname="huntersgates:empty"/></testsuite>')
    row["xml_sha256"] = gate.verify_xml(case / "gametest-results.xml")
    for stage, report in (("fault", fault), ("resume", resume)):
        path = case / (stage + "-result.json"); path.write_text(json.dumps(report)); row[stage + "_report_sha256"] = gate.digest(path)
        config = value["launch"]
        row[stage + "_command"] = ["/synthetic/java", "-Xmx1536m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=256m",
            "@/synthetic/run/launch-classpath-args.txt", "@" + config["vm_file"], *config["jvm_provider_arguments"],
            "-Dhuntersgates.workshopRestart=false", "-Dhuntersgates.experimentalNativeWorkshops=false",
            "-Dhuntersgates.cityFoodRestart=true", "-Dhuntersgates.cityFoodLocalPilot=true",
            "-Dhuntersgates.cityFoodRestartStage=" + stage, "-Dhuntersgates.cityFoodRestartCut=" + gate.CUT,
            "-Dhuntersgates.cityFoodRestartRun=" + RUN, "-Dhuntersgates.roadHandlingSource=" + SOURCE,
            config["main_class"], "@" + config["program_file"]]
    host = {"schema": 1, "status": "passed", "source": SOURCE, "source_mode": "exact_committed", "runtime_profile": gate.PROFILE,
            "scope": gate.SCOPE, "selected_cuts": [gate.CUT], "timeout_seconds": 240, "heap_mib": 1536, "java": "/synthetic/java",
            "prepared_manifest_sha256": manifest_sha, "cases": [row],
            "launch_files_sha256": {name: gate.digest(root / name) for name in
                                    ("launch-vm-args.txt", "launch-program-args.txt", "launch-classpath-args.txt")}}
    path = root / "host-result.json"; path.write_text(json.dumps(host))
    return path, host, fault, resume


class CityFoodRestartGateTests(unittest.TestCase):
    def test_complete_single_cut_policy_and_retained_gate_fixture(self):
        self.assertEqual(gate.verify_pair(*pair(), SOURCE, "Linux")["completed_deliveries"], 2)
        with tempfile.TemporaryDirectory() as name:
            path, *_ = artifact(Path(name))
            result = gate.verify_run(path, SOURCE, "Linux")
            self.assertEqual(result["native_processes"], 2)
            self.assertIn("not world-generation", result["scope"])

    def test_original_native_os_binds_classpath_separator_and_line_endings(self):
        for native_os, separator, newline in (("Linux", ":", "\n"), ("Windows 11", ";", "\r\n")):
            with self.subTest(native_os=native_os), tempfile.TemporaryDirectory() as name:
                root = Path(name); _, host, _, _ = artifact(root)
                config = json.loads((root / "prepared-source.json").read_text())["launch"]
                classpath = separator.join(config["classpath"])
                canonical = ('-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n').replace("\n", newline)
                original = root / "launch-classpath-args.txt"
                original.write_bytes(canonical.encode("utf-8"))
                gate.verify_launch(root, host, host["cases"][0], SOURCE, native_os)
                original.write_bytes(canonical.replace(separator, "!", 1).encode("utf-8"))
                with self.assertRaisesRegex(ValueError, "classpath"):
                    gate.verify_launch(root, host, host["cases"][0], SOURCE, native_os)

    def test_same_process_wrong_stage_source_world_and_graceful_or_timeout_exit_fail(self):
        changes = [lambda f, r, h: r.update(pid=f["pid"], process_started=f["process_started"]),
                   lambda f, r, h: h.update(resume_pid=999), lambda f, r, h: r.update(stage="fault"),
                   lambda f, r, h: r.update(source_sha="local"), lambda f, r, h: r.update(world="/fresh/native-world"),
                   lambda f, r, h: r.update(run="00000000-0000-4000-8000-000000000099"),
                   lambda f, r, h: f.update(graceful_shutdown=True), lambda f, r, h: h.update(fault_exit=0),
                   lambda f, r, h: h.update(resume_timed_out=True), lambda f, r, h: r.update(status="running"),
                   lambda f, r, h: r.update(process_started="2026-12-08T11:59:00Z")]
        for index, change in enumerate(changes):
            with self.subTest(control=index):
                values = pair(); change(*values)
                with self.assertRaises(ValueError): gate.verify_pair(*values, SOURCE, "Linux")

    def test_exact_unpaid_cut_and_stock_payment_conservation_required(self):
        for stage, key, value in ((0, "source_state", "RESERVED"), (0, "receiver_state", "ABSENT"), (0, "source_ack_present", True),
                (0, "in_flight_payment", 0), (0, "food_final", 1132), (0, "receiver_final", 16),
                (1, "food_final", 1196), (1, "city_final", 999_968), (1, "completed_deliveries", 3),
                (1, "source_final", 8), (1, "receiver_final", 40), (1, "original_ack_count", 2),
                (1, "second_ack_count", 0), (1, "receiver_balance_final", 999_968)):
            with self.subTest(stage=stage, field=key):
                values = pair(); values[stage][key] = value
                with self.assertRaises(ValueError): gate.verify_pair(*values, SOURCE)

    def test_manifest_identity_sequence_and_original_driver_cannot_be_substituted(self):
        for key, value in (("shipment_id", "shipment:1"), ("sequence", 3), ("source", "another-source"),
                           ("destination", "another-receiver"), ("quantity", 16), ("payment", 64)):
            with self.subTest(field=key):
                values = pair(); values[1]["second_manifest"][key] = value
                with self.assertRaises(ValueError): gate.verify_pair(*values, SOURCE)
        values = pair(); values[1]["original_driver_uuid"] = "00000000-0000-4000-8000-000000000099"
        with self.assertRaises(ValueError): gate.verify_pair(*values, SOURCE)

    def test_loaded_body_motion_order_and_post_ack_replay_interval_are_required(self):
        changes = [lambda f, r, h: r.pop("original_body_loaded"), lambda f, r, h: r.update(saved_materialization_marker_loaded=False),
                   lambda f, r, h: r.update(walked_distance_after_restart=0), lambda f, r, h: r.update(journeys=[]),
                   lambda f, r, h: r.update(original_body_loaded_tick=441), lambda f, r, h: r.update(no_replay_ticks=219),
                   lambda f, r, h: r.update(finished_tick=979), lambda f, r, h: f.update(full_checkpoint_verified=False),
                   lambda f, r, h: f.update(arrival_observed=False), lambda f, r, h: r.update(scheduler_interval_ticks=20),
                   lambda f, r, h: r["journeys"][1].update(admitted_tick=499),
                   lambda f, r, h: r["journeys"][1].update(arrival_tick=721),
                   lambda f, r, h: r["journeys"][1].update(source_paid_saved_tick=740),
                   lambda f, r, h: r["original_body_position_loaded"].update(x=20.)]
        for index, change in enumerate(changes):
            with self.subTest(control=index):
                values = pair(); change(*values)
                with self.assertRaises(ValueError): gate.verify_pair(*values, SOURCE)
        values = pair(); values[1]["journeys"][1]["admitted_tick"] = 500
        gate.verify_pair(*values, SOURCE)  # Same observer tick for return/admission is legitimate.

    def test_original_world_primary_forced_chunks_and_native_clock_cannot_be_replaced(self):
        changes = [lambda f, r, h: r.update(boot_time=0), lambda f, r, h: f.update(saved_world_tick=419),
                   lambda f, r, h: r.update(exact_native_owners_loaded=False),
                   lambda f, r, h: h["before_resume_owner_sha256"].update({"data/chunks.dat": "e" * 64}),
                   lambda f, r, h: r["verified_pre_shutdown_owner_sha256"].update({"data/chunks.dat": "e" * 64}),
                   lambda f, r, h: r.update(runner_forced_chunks_cleared=False),
                   lambda f, r, h: r.update(forced_chunk_cleanup_policy="arbitrary_replacement"),
                   lambda f, r, h: r["resume_owner_sha256"].update({"entities/r.0.0.mca": "e" * 64}),
                   lambda f, r, h: h["after_resume_owner_sha256"].update({gate.FIXED_OWNERS["food"]: "e" * 64}),
                   lambda f, r, h: r["level_dat_startup"].update(native_data_unchanged=False)]
        for index, change in enumerate(changes):
            with self.subTest(control=index):
                values = pair(); change(*values)
                with self.assertRaises(ValueError): gate.verify_pair(*values, SOURCE)

    def test_disk_load_witness_and_continuous_pre_helper_motion_cannot_be_replaced_by_late_observation(self):
        changes = [lambda r: r.update(original_body_loaded_from_disk=False), lambda r: r.update(original_body_load_event_count=2),
                   lambda r: r.update(motion_observation_started_tick=430), lambda r: r.update(motion_observation_finished_tick=979),
                   lambda r: r.update(motion_observed_ticks=540), lambda r: r.update(motion_server_post_samples=0),
                   lambda r: r.update(max_observed_tick_displacement=1.), lambda r: r.update(walked_before_helper=0.),
                   lambda r: r.update(helper_attachment_tick=420), lambda r: r.update(movement_observation_policy="helper_only"),
                   lambda r: r["original_body_position_at_helper"].update(x=50.)]
        for index, change in enumerate(changes):
            with self.subTest(control=index):
                values = pair(); change(values[1])
                with self.assertRaises(ValueError): gate.verify_pair(*values, SOURCE)

    def test_normal_batch_cleanup_can_only_empty_the_original_forced_long_array(self):
        with tempfile.TemporaryDirectory() as name:
            root = Path(name); original = root / "original-chunks.dat"; final = root / "final-chunks.dat"
            write_chunks(original, (0, 1, 4294967297)); write_chunks(final, ())
            gate.verify_forced_chunk_cleanup(original, final)
            for forced, extra, kind in (((1,), 1, 12), ((), 2, 12), ((8, []), 1, 9)):
                with self.subTest(forced=forced, extra=extra, kind=kind):
                    write_chunks(final, forced, extra, kind)
                    with self.assertRaises(ValueError): gate.verify_forced_chunk_cleanup(original, final)
            write_chunks(original, ()); write_chunks(final, ())
            with self.assertRaisesRegex(ValueError, "actual distinct forced chunks"):
                gate.verify_forced_chunk_cleanup(original, final)

    def test_changed_final_ticket_metadata_fails_even_with_updated_retained_hash(self):
        with tempfile.TemporaryDirectory() as name:
            root = Path(name); path, host, fault, _ = artifact(root)
            relative = gate.FIXED_OWNERS["forced_chunks"]
            final = root / gate.CUT / "final-native-files" / relative
            write_chunks(final, (), extra=2)
            host["cases"][0]["after_resume_owner_sha256"][relative] = gate.digest(final)
            path.write_text(json.dumps(host))
            with self.assertRaisesRegex(ValueError, "typed field besides data.Forced"):
                gate.verify_run(path, SOURCE, "Linux")

    def test_direct_saved_payload_rejects_invented_receipts_accounts_or_replaced_driver(self):
        changes = [lambda f, c, m, n: f["citySupplyAcknowledgements"].clear(),
                   lambda f, c, m, n: c["businesses"][0]["lastFoodIntake"].update(shipmentSequence=1),
                   lambda f, c, m, n: f.update(deliveryCount=3), lambda f, c, m, n: f.update(shipmentSequence=3),
                   lambda f, c, m, n: f["citizens"][DRIVER].update(balance=132),
                   lambda f, c, m, n: c["businesses"][0]["stock"].update(BREAD=40),
                   lambda f, c, m, n: m.clear(), lambda f, c, m, n: n.append(DRIVER),
                   lambda f, c, m, n: f["citizens"][DRIVER].update(kind="HUNTER")]
        for index, change in enumerate(changes):
            with self.subTest(control=index), tempfile.TemporaryDirectory() as name:
                folder = Path(name); report = pair()[1]; write_economies(folder, report, True, change)
                with self.assertRaises(ValueError): gate.verify_saved_economies(folder, report, True)

    def test_ordinary_receiver_restock_transfer_requires_the_matching_public_fund_credit(self):
        for final in (False, True):
            with self.subTest(final=final), tempfile.TemporaryDirectory() as name:
                folder = Path(name); report = pair()[1 if final else 0]
                write_economies(folder, report, final)
                gate.verify_saved_economies(folder, report, final)
                write_economies(folder, report, final, lambda f, c, m, n: c["publicFunds"][0].update(amount=995_000))
                with self.assertRaisesRegex(ValueError, "internal transfer is not matched"):
                    gate.verify_saved_economies(folder, report, final)

    def test_prepared_manifest_requires_new_acceptance_inputs_and_launch_path_binding(self):
        with tempfile.TemporaryDirectory() as name:
            path = Path(name) / "prepared-source.json"
            for missing in gate.REQUIRED_SOURCES:
                value = prepared(); value["source_files"].pop(missing); path.write_text(json.dumps(value))
                with self.subTest(missing=missing), self.assertRaisesRegex(ValueError, "omits city-food"):
                    gate.verify_prepared(path)
            for change in (lambda v: v["compiled_files"].pop("addon/build/classes/synthetic/CityFoodRestartServer.class"),
                           lambda v: v["launch"].update(vm_file="/synthetic/unhashed-vm.txt"),
                           lambda v: v.update(runtime_profile=gate.PROFILE.replace("-preserve-", "-builtin-"))):
                value = prepared(); change(value); path.write_text(json.dumps(value))
                with self.assertRaises(ValueError): gate.verify_prepared(path)

    def test_source_and_compiled_bytes_are_rechecked_before_resume(self):
        with tempfile.TemporaryDirectory() as name:
            repository = Path(name); value = prepared(); config = value["launch"]
            for group in (value["source_files"], value["compiled_files"], config["argument_files_sha256"]):
                for relative in group:
                    path = repository / relative; path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(b"prepared bytes")
                    group[relative] = gate.digest(path)
            config.update(vm_file=str(repository / gate.VM_RELATIVE), program_file=str(repository / gate.PROGRAM_RELATIVE))
            config["classpath"] = []
            for mod in value["runtime_mods"]:
                path = repository / "addon/.runtime-libs" / mod["name"]; path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(b"pinned jar control")
                mod["sha256"] = gate.digest(path); config["classpath"].append(str(path))
            path = repository / "prepared-source.json"; path.write_text(json.dumps(value))
            checksum = gate.verify_prepared(path, repository)["sha256"]
            changed = repository / "addon/build/classes/synthetic/CityFoodRestartServer.class"; changed.write_bytes(b"recompiled between JVMs")
            with patch.object(host_tool, "ROOT", repository), patch.object(host_tool, "committed_source", return_value=(SOURCE, "exact_committed")):
                with self.assertRaisesRegex(ValueError, "Source/compiled bytes changed"):
                    host_tool.recheck_prepared(path, checksum, SOURCE, "exact_committed", SOURCE)

    def test_retained_reports_logs_xml_nbt_launch_and_native_bytes_cannot_be_tampered(self):
        for relative in ("fault-result.json", "resume-console.log", "fault.nbt", "fixture.nbt", "result.nbt", "startup-level.nbt",
                         "gametest-results.xml", "interrupted-native-files/data/chunks.dat", "final-native-files/data/huntersgates_food_economy.dat"):
            with self.subTest(file=relative), tempfile.TemporaryDirectory() as name:
                root = Path(name); path, *_ = artifact(root); target = root / gate.CUT / relative
                target.write_bytes(target.read_bytes() + b"\nchanged")
                with self.assertRaises(ValueError): gate.verify_run(path, SOURCE, "Linux")
        with tempfile.TemporaryDirectory() as name:
            root = Path(name); path, host, *_ = artifact(root)
            host["cases"][0]["resume_command"].remove("-Dhuntersgates.workshopRestart=false")
            path.write_text(json.dumps(host))
            with self.assertRaisesRegex(ValueError, "override the inherited"): gate.verify_run(path, SOURCE)

    def test_local_diagnostic_cannot_be_promoted_or_relabelled_as_six_cut_qualification(self):
        with tempfile.TemporaryDirectory() as name:
            path, host, *_ = artifact(Path(name))
            host.update(source_mode="working_tree_diagnostic"); path.write_text(json.dumps(host))
            with self.assertRaisesRegex(ValueError, "Local diagnostic"): gate.verify_run(path, SOURCE)
            host.update(source_mode="exact_committed", selected_cuts=[gate.CUT, "staged_witness"]); path.write_text(json.dumps(host))
            with self.assertRaisesRegex(ValueError, "single controlled"): gate.verify_run(path, SOURCE)

    def test_typed_startup_level_data_allows_only_last_played(self):
        with tempfile.TemporaryDirectory() as name:
            folder = Path(name); before = folder / "level.dat"; after = folder / "startup.nbt"
            fault, resume, _ = pair(); write_level(before, 420, 1000); write_level(after, 420, 2000)
            gate.verify_level(before, after, fault, resume)
            write_level(after, 420, 2000, seed=607)
            with self.assertRaisesRegex(ValueError, "field besides LastPlayed"): gate.verify_level(before, after, fault, resume)
            write_level(after, 0, 2000)
            with self.assertRaisesRegex(ValueError, "checkpoint clock"): gate.verify_level(before, after, fault, resume)

    def test_xml_requires_exact_non_skipped_native_resume_case(self):
        cases = ('<testcase name="huntersgates:workshop_restart_resume" classname="huntersgates:empty"/>',
                 '<testcase name="huntersgates:city_food_restart_resume" classname="huntersgates:empty"><skipped/></testcase>',
                 '<testcase name="huntersgates:city_food_restart_resume" classname="wrong"/>', '')
        with tempfile.TemporaryDirectory() as name:
            path = Path(name) / "gametest-results.xml"
            for case in cases:
                path.write_text("<testsuite>" + case + "</testsuite>")
                with self.assertRaises(ValueError): gate.verify_xml(path)


if __name__ == "__main__":
    unittest.main()
