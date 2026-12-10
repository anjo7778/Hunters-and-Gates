"""Synthetic rejection controls only; these files are never native evidence."""
from copy import deepcopy
from datetime import datetime, timezone
import gzip
import json
import os
from pathlib import Path
import shutil
import struct
import sys
import tempfile
import unittest
from unittest.mock import Mock, patch
import uuid
import zlib

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import run_food_livestock_restart as host_tool
import verify_food_livestock_restart as gate
from test_workshop_restart import prepared_manifest

SOURCE = "a" * 40
RUN = str(uuid.UUID(int=100))
LAND = [str(uuid.UUID(int=i)) for i in range(1, 9)]
FISH = [str(uuid.UUID(int=i)) for i in range(20, 36)]


def pair():
    files = {name: "b" * 64 for name in (gate.FOOD, "level.dat", "entities/r.0.0.mca", "region/r.0.0.mca")}
    cut = {**files, gate.FOOD: "c" * 64}
    common = {"schema": 1, "scenario": gate.SCENARIO, "cut": gate.CUT, "scope": gate.SCOPE,
              "run": RUN, "source_sha": SOURCE, "world": "/synthetic/case/native-world", "native_seed": 606,
              "boot_time": 0, "explicit_chunk_count": 56, "requested_chunks": [[x, z] for x in range(7) for z in range(8)],
              "origin": [1, 192, 1], "district": "synthetic", "livestock_site": "land", "fishery_site": "fish",
              "retired_uuid": LAND[0], "old_chunk": [1, 1], "moved_chunk": [2, 1], "food_path": gate.FOOD,
              "old_entity_region": "entities/r.0.0.mca", "initial_land_members": LAND.copy(), "initial_fish_members": FISH.copy(),
              "active_land_members": LAND[1:], "active_fish_members": FISH.copy(), "recipe": gate.RECIPE,
              "ready_at": 100, "before_economy_now": 100, "economy_now": 200, "total_money": 1000, "beef": 0, "leather": 0,
              "native_land_count": 7, "native_fish_count": 16, "model_land_population": 6,
              "fixture_sha256": "d" * 64, "before_food_sha256": files[gate.FOOD], "cut_food_sha256": cut[gate.FOOD],
              "before_level_sha256": files["level.dat"]}
    fault = {**deepcopy(common), "stage": "fault", "pid": 101, "process_started": "2026-12-09T12:00:00Z",
             "status": "cut_ready", "passed": False, "intended_exit": 73, "full_checkpoint_hashes": files,
             "cut_hashes": cut, "original_pending_job": True, "retired_before_output": True, "native_region_unchanged": True}
    joined = [{"uuid": identity, "site": "land" if identity in LAND else "fish", "species": "minecraft:cow",
               "loaded_from_disk": True, "canceled": False, "events": 1, "chunk": [1, 1], "tick": 20}
              for identity in LAND[1:] + FISH]
    resume = {**deepcopy(common), "stage": "resume", "pid": 102, "process_started": "2026-12-09T12:02:00Z",
              "economy_now": 300, "pre_ticket_economy_now": 200, "retry_economy_now": 300,
              "retry_visits": 4, "retry_visit_budget": 128,
              "status": "passed", "passed": True, "original_owner_loaded": True, "food_paused_before_tickets": True,
              "stale_registered": False, "harvest_attempts": 1, "harvest_successes": 0, "grant_refused": True,
              "runner_completed": True, "active_disk_joins": joined,
              "retired_disk_join": {"uuid": LAND[0], "site": "land", "species": "minecraft:cow", "loaded_from_disk": True,
                                    "canceled": True, "events": 1, "chunk": [1, 1], "tick": 20}}
    host = {"fault_pid": 101, "resume_pid": 102, "fault_timed_out": False, "resume_timed_out": False,
            "fault_exit": 73, "resume_exit": 0, "before_resume_hashes": deepcopy(cut)}
    return fault, resume, host


def launch_control(directory):
    """Exercise the real argv producer with Popen mocked; never start a JVM."""
    repository = directory / "checkout"
    root = repository / "addon/build/workshop-restart/food-livestock-runs" / str(uuid.UUID(int=200))
    case = root / gate.CUT; case.mkdir(parents=True)
    prepared = prepared_manifest(gate.PROFILE); config = prepared["launch"]
    vm, program = repository / gate.VM_RELATIVE, repository / gate.PROGRAM_RELATIVE
    vm.parent.mkdir(parents=True)
    vm.write_text("-Dneoforge.enableGameTest=true\n-Dhuntersgates.workshopRestart=true\n")
    program.write_text("--launchTarget\nforgeserverdev\n")
    config.update(vm_file=str(vm), program_file=str(program),
                  argument_files_sha256={gate.VM_RELATIVE: gate.digest(vm), gate.PROGRAM_RELATIVE: gate.digest(program)})
    (root / "prepared-source.json").write_text(json.dumps(prepared))
    for original, name in ((vm, "launch-vm-args.txt"), (program, "launch-program-args.txt")):
        shutil.copyfile(original, root / name)
    classpath = root / "launch-classpath-args.txt"
    canonical = os.pathsep.join(config["classpath"])
    classpath.write_text('-cp\n"' + canonical.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8")
    fault, resume, row = pair(); row["run"] = RUN
    host = {"source": SOURCE, "source_mode": "exact_committed", "java": str(directory / "synthetic-java"),
            "heap_mib": 2048, "timeout_seconds": 600, "started": datetime.now(timezone.utc).isoformat(), "case": row,
            "launch_files_sha256": {name: gate.digest(root / name) for name in
                                    ("launch-vm-args.txt", "launch-program-args.txt", "launch-classpath-args.txt")}}
    # This is a mocked launch, so use deterministic non-overlapping clock
    # intervals. Windows wall-clock granularity can give both immediate mocked
    # processes the same timestamp, making the overlap rejection a no-op.
    host["started"] = "2026-12-09T11:59:59+00:00"
    for stage, native, code in (("fault", fault, 73), ("resume", resume, 0)):
        process = Mock(pid=native["pid"]); process.wait.return_value = code
        instants = [datetime.fromisoformat("2026-12-09T12:00:" + second + "+00:00")
                    for second in (("00", "01") if stage == "fault" else ("02", "03"))]
        with patch.object(host_tool, "datetime") as clock, \
                patch.object(host_tool.subprocess, "Popen", return_value=process) as popen:
            clock.now.side_effect = instants
            row.update(host_tool.launch(Path(host["java"]), vm, program, config, classpath, case, RUN, stage,
                                        SOURCE, host["timeout_seconds"], host["heap_mib"]))
            actual_environment = popen.call_args.kwargs["env"]
            if any(name in actual_environment for name in ("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS")):
                raise AssertionError("The host passed inherited Java options to Popen")
            if actual_environment.get("MOD_CLASSES") != config["mod_classes"]:
                raise AssertionError("The host changed the prepared native mod roots")
        native["world"] = str(case / "native-world")
        native["process_started"] = row[stage + "_host_started"]
    host["finished"] = "2026-12-09T12:00:04+00:00"
    return root, host, fault, resume


def encoded_nbt(fields):
    def string(value):
        raw = value.encode(); return struct.pack(">H", len(raw)) + raw
    def body(kind, value):
        if kind in (1, 3, 4, 6): return struct.pack({1: ">b", 3: ">i", 4: ">q", 6: ">d"}[kind], value)
        if kind == 7: return struct.pack(">i", len(value)) + value
        if kind == 8: return string(value)
        if kind == 9:
            element, values = value
            return bytes([element]) + struct.pack(">i", len(values)) + b"".join(body(element, entry) for entry in values)
        if kind == 10: return b"".join(bytes([entry[0]]) + string(key) + body(*entry) for key, entry in value.items()) + b"\0"
        if kind == 11: return struct.pack(">i", len(value)) + b"".join(struct.pack(">i", item) for item in value)
        raise AssertionError("Unsupported synthetic control tag")
    return b"\x0a\0\0" + body(10, fields)


def uuid_ints(identity):
    return struct.unpack(">iiii", uuid.UUID(identity).bytes)


def food_fields(before=False):
    active = LAND if before else LAND[1:]
    species = {identity: "minecraft:cow" if i < 3 else "minecraft:chicken" if i < 6 else "minecraft:pig"
               for i, identity in enumerate(LAND)}
    rosters = [{"site": (8, site), "dimension": (8, "minecraft:overworld"), "kind": (8, kind),
                "members": (9, (10, [{"uuid": (11, uuid_ints(identity)), "species": (8, species[identity] if site == "land" else "minecraft:cod")}
                                     for identity in identities]))}
               for site, kind, identities in (("land", "LIVESTOCK", active), ("fish", "FISHERY", FISH))]
    ledger = {"schema": 1, "now": 100 if before else 200, "mealInterval": 2400, "cursor": 1,
        "businesses": {"land": {"kind": "LIVESTOCK", "balance": 900, "population": 6, "open": True,
        "nextWork": 200 if before else 300, "stock": {},
        "workers": [{"id": "worker", "role": "RANCHER", "start": 6, "end": 18, "paidUntil": 1000}],
        "jobs": {gate.RECIPE: {"recipe": gate.RECIPE, "readyAt": 100, "outputs": {"minecraft:beef": 3, "minecraft:leather": 1}, "populationDelta": -1}}}},
        "citizens": {"worker": {"id": "worker", "kind": "CIVILIAN", "available": True, "employer": "land",
        "balance": 100, "nextRoutine": 200 if before else 300, "hunger": 20, "nextHunger": 1000,
        "rationUntil": 0, "activity": "WORKING"}}, "shipments": {}, "orders": {}}
    fields = {"schema": (3, 3), "enabled": (1, 1), "economy": (7, json.dumps(ledger).encode()),
              "livestock_rosters": (9, (10, rosters)), "livestock_founded": (9, (8, ["land", "fish"])),
              "districts": (9, (10, [{"id": (8, "synthetic"), "commissioned": (1, 1)}]))}
    return fields, ledger


class LivestockRestartRejectionTests(unittest.TestCase):
    def test_coherent_synthetic_pair_is_only_a_gate_control(self):
        fault, resume, host = pair()
        self.assertEqual(gate.verify_pair(fault, resume, host, SOURCE)["native_processes"], 2)

    def test_distinct_later_native_process_is_required(self):
        for mutation in ("same_pid", "earlier_start", "no_timezone", "different_world"):
            with self.subTest(mutation=mutation):
                fault, resume, host = pair()
                if mutation == "same_pid": resume["pid"] = host["resume_pid"] = fault["pid"]
                elif mutation == "earlier_start": resume["process_started"] = "2026-12-09T11:00:00Z"
                elif mutation == "no_timezone": resume["process_started"] = "2026-12-09T12:02:00"
                else: resume["world"] = "/synthetic/copied-world"
                with self.assertRaises((ValueError, TypeError)): gate.verify_pair(fault, resume, host, SOURCE)

    def test_cut_cannot_be_relabelled_success_or_timeout(self):
        for stage, key, value in (("fault", "passed", True), ("fault", "intended_exit", 0),
                                   ("host", "fault_exit", 0), ("host", "resume_timed_out", True)):
            with self.subTest(key=key):
                fault, resume, host = pair(); {"fault": fault, "resume": resume, "host": host}[stage][key] = value
                with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)

    def test_no_other_original_owner_may_change_at_food_cut(self):
        fault, resume, host = pair(); fault["cut_hashes"]["entities/r.0.0.mca"] = "e" * 64
        host["before_resume_hashes"] = deepcopy(fault["cut_hashes"])
        with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)

    def test_pre_resume_world_replacement_is_rejected(self):
        fault, resume, host = pair(); host["before_resume_hashes"][gate.FOOD] = "e" * 64
        with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)

    def test_same_food_primary_is_not_a_retirement_checkpoint(self):
        fault, resume, host = pair(); fault["full_checkpoint_hashes"][gate.FOOD] = fault["cut_hashes"][gate.FOOD]
        with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)

    def test_founder_replacement_and_repeated_disk_join_are_rejected(self):
        for key, value in (("loaded_from_disk", False), ("canceled", True), ("events", 2), ("site", "invented")):
            fault, resume, host = pair(); resume["active_disk_joins"][0][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)

    def test_retired_cow_requires_actual_denied_native_disk_join(self):
        for key, value in (("loaded_from_disk", False), ("canceled", False), ("events", 0), ("uuid", LAND[1])):
            fault, resume, host = pair(); resume["retired_disk_join"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)

    def test_declared_bound_and_output_cannot_be_widened(self):
        for key, value in (("explicit_chunk_count", 57), ("beef", 3), ("harvest_successes", 1), ("stale_registered", True)):
            fault, resume, host = pair(); resume[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)

    def test_wrong_source_and_missing_original_block_owner_are_rejected(self):
        fault, resume, host = pair(); resume["source_sha"] = "f" * 40
        with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)
        fault, resume, host = pair(); del fault["cut_hashes"]["region/r.0.0.mca"]
        with self.assertRaises(ValueError): gate.verify_pair(fault, resume, host, SOURCE)

    def test_raw_saved_owner_requires_pending_paid_job_and_no_output(self):
        for mutation in ("none", "output", "unpaid", "changed_job", "changed_money", "retired_membership", "legacy"):
            with self.subTest(mutation=mutation), tempfile.TemporaryDirectory() as temporary:
                fault, _, _ = pair(); fields, ledger = food_fields()
                if mutation == "output": ledger["businesses"]["land"]["stock"]["minecraft:beef"] = 3
                elif mutation == "unpaid": ledger["businesses"]["land"]["workers"][0]["paidUntil"] = 199
                elif mutation == "changed_job": ledger["businesses"]["land"]["jobs"][gate.RECIPE]["readyAt"] = 101
                elif mutation == "changed_money": ledger["businesses"]["land"]["balance"] = 1000
                elif mutation == "retired_membership": fields, ledger = food_fields(before=True)
                elif mutation == "legacy": fields["schema"] = (3, 1)
                fields["economy"] = (7, json.dumps(ledger).encode())
                path = Path(temporary) / "food.dat"; path.write_bytes(gzip.compress(encoded_nbt({"data": (10, fields)})))
                if mutation == "none": self.assertEqual(gate.verify_food(path, fault), ledger)
                else:
                    with self.assertRaises(ValueError): gate.verify_food(path, fault)

    def test_old_entity_is_read_from_actual_anvil_entry(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); (root / "entities").mkdir()
            path = root / "entities/r.0.0.mca"; fault, _, _ = pair()
            fields = {"Position": (11, (1, 1)), "Entities": (9, (10, [{"id": (8, "minecraft:cow"), "UUID": (11, uuid_ints(LAND[0])),
                "Pos": (9, (6, [17.5, 193.0, 17.5])), "NeoForgeData": (10, {"huntersgates_food_livestock": (1, 1), "huntersgates_food_site": (8, "land")})}]))}
            payload = zlib.compress(encoded_nbt(fields)); entry = struct.pack(">I", len(payload) + 1) + b"\x02" + payload
            header = bytearray(8192); header[4 * 33:4 * 33 + 4] = b"\0\0\x02\x01"
            path.write_bytes(header + entry + bytes(4096 - len(entry)))
            gate.verify_old_native_body(root, fault)
            wrong = deepcopy(fault); wrong["retired_uuid"] = LAND[1]
            with self.assertRaises(ValueError): gate.verify_old_native_body(root, wrong)
            path.write_bytes(path.read_bytes()[:-4096])
            with self.assertRaises(ValueError): gate.verify_old_native_body(root, fault)

    def test_saved_cow_requires_original_native_site_and_position(self):
        for mutation in ("site", "stock", "position"):
            with self.subTest(mutation=mutation), tempfile.TemporaryDirectory() as temporary:
                root = Path(temporary); (root / "entities").mkdir(); fault, _, _ = pair()
                entity = {"id": (8, "minecraft:cow"), "UUID": (11, uuid_ints(LAND[0])),
                          "Pos": (9, (6, [17.5, 193.0, 17.5])),
                          "NeoForgeData": (10, {"huntersgates_food_livestock": (1, 1), "huntersgates_food_site": (8, "land")})}
                if mutation == "site": entity["NeoForgeData"][1]["huntersgates_food_site"] = (8, "foreign")
                elif mutation == "stock": entity["NeoForgeData"][1]["huntersgates_food_livestock"] = (1, 0)
                else: entity["Pos"] = (9, (6, [48.5, 193.0, 17.5]))
                fields = {"Position": (11, (1, 1)), "Entities": (9, (10, [entity]))}
                payload = zlib.compress(encoded_nbt(fields)); entry = struct.pack(">I", len(payload) + 1) + b"\x02" + payload
                header = bytearray(8192); header[132:136] = b"\0\0\x02\x01"
                (root / "entities/r.0.0.mca").write_bytes(header + entry + bytes(4096 - len(entry)))
                with self.assertRaises(ValueError): gate.verify_old_native_body(root, fault)

    def test_unpadded_native_sector_requires_every_payload_byte(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "r.0.0.mca"
            raw = encoded_nbt({"Position": (11, (1, 1)), "Entities": (9, (10, []))})
            payload = zlib.compress(raw); entry = struct.pack(">I", len(payload) + 1) + b"\x02" + payload
            header = bytearray(8192); header[132:136] = b"\0\0\x02\x01"
            path.write_bytes(header + entry)
            self.assertNotEqual(path.stat().st_size % 4096, 0)
            self.assertEqual(gate.tag(gate.read_entity_chunk(path, [1, 1]), "Position", 11), (1, 1))
            path.write_bytes(path.read_bytes()[:-1])
            with self.assertRaises(ValueError): gate.read_entity_chunk(path, [1, 1])

    def test_scheduler_allowance_cannot_hide_economic_mutation(self):
        _, before = food_fields()
        after = deepcopy(before); after["now"] += 100
        after["businesses"]["land"]["nextWork"] += 100; after["citizens"]["worker"]["nextRoutine"] += 100
        gate.verify_scheduler_only(before, after, retry=True)
        for mutation in ("stock", "balanced_money", "job", "population", "cursor", "deadline"):
            with self.subTest(mutation=mutation):
                altered = deepcopy(after)
                if mutation == "stock": altered["businesses"]["land"]["stock"]["minecraft:beef"] = 3
                elif mutation == "balanced_money":
                    altered["businesses"]["land"]["balance"] += 1; altered["citizens"]["worker"]["balance"] -= 1
                elif mutation == "job": altered["businesses"]["land"]["jobs"].clear()
                elif mutation == "population": altered["businesses"]["land"]["population"] += 1
                elif mutation == "cursor": altered["cursor"] = 2
                else: altered["citizens"]["worker"]["nextRoutine"] += 1
                with self.assertRaises(ValueError): gate.verify_scheduler_only(before, altered, retry=True)

    def test_cut_replays_only_visits_before_the_actual_herd_callback(self):
        _, before = food_fields(before=True)
        before["citizens"]["worker"].update(nextHunger=199, activity="IDLE")
        after = deepcopy(before); after.update(now=200, cursor=1)
        after["businesses"]["land"]["nextWork"] = 300
        after["citizens"]["worker"].update(nextRoutine=300, nextHunger=2600, hunger=18, activity="WORKING")
        gate.verify_scheduler_only(before, after, retry=False)
        for field, value in (("hunger", 20), ("nextHunger", 2599), ("activity", "IDLE"), ("nextRoutine", 200)):
            with self.subTest(field=field):
                altered = deepcopy(after); altered["citizens"]["worker"][field] = value
                with self.assertRaises(ValueError): gate.verify_scheduler_only(before, altered, retry=False)
        # A different starting cursor reaches the business before this citizen.
        before["cursor"] = 0
        untouched = deepcopy(before); untouched.update(now=200, cursor=1)
        untouched["businesses"]["land"]["nextWork"] = 300
        gate.verify_scheduler_only(before, untouched, retry=False)
        with self.assertRaises(ValueError): gate.verify_scheduler_only(before, after, retry=False)

    def test_retry_derives_hunger_ration_expiry_and_paid_shift(self):
        for ration_until, hunger, shift, activity in ((301, 19, (6, 18), "WORKING"),
                (300, 18, (6, 18), "WORKING"), (0, 18, (18, 6), "IDLE"),
                (0, 18, (0, 0), "WORKING")):
            with self.subTest(ration_until=ration_until, shift=shift):
                _, before = food_fields()
                before["citizens"]["worker"].update(nextHunger=299, rationUntil=ration_until, activity="IDLE")
                before["businesses"]["land"]["workers"][0].update(start=shift[0], end=shift[1])
                after = deepcopy(before); after["now"] = 300
                after["businesses"]["land"]["nextWork"] = 400
                after["citizens"]["worker"].update(nextRoutine=400, nextHunger=2700, hunger=hunger, activity=activity)
                gate.verify_scheduler_only(before, after, retry=True)
                for field, value in (("hunger", 20), ("nextHunger", 2699), ("activity", "SHOPPING")):
                    altered = deepcopy(after); altered["citizens"]["worker"][field] = value
                    with self.assertRaises(ValueError): gate.verify_scheduler_only(before, altered, retry=True)

    def test_not_due_unavailable_player_and_closed_business_are_unchanged(self):
        for condition in ("not_due", "unavailable", "player", "closed_business"):
            with self.subTest(condition=condition):
                _, before = food_fields()
                citizen = before["citizens"]["worker"]
                if condition == "not_due": citizen["nextRoutine"] = 301
                elif condition == "unavailable": citizen["available"] = False
                elif condition == "player": citizen["kind"] = "PLAYER"
                else: before["businesses"]["land"]["open"] = False
                after = deepcopy(before); after["now"] = 300
                if condition == "closed_business": after["citizens"]["worker"]["nextRoutine"] = 400
                else: after["businesses"]["land"]["nextWork"] = 400
                gate.verify_scheduler_only(before, after, retry=True)
                altered = deepcopy(after)
                if condition == "closed_business": altered["businesses"]["land"]["nextWork"] = 400
                else: altered["citizens"]["worker"]["nextRoutine"] = 400
                with self.assertRaises(ValueError): gate.verify_scheduler_only(before, altered, retry=True)

    def test_scheduler_rejects_order_changes_and_unmodeled_routines(self):
        for mutation in ("shopping", "delivery", "meal_interval", "owner_order"):
            with self.subTest(mutation=mutation):
                _, before = food_fields()
                if mutation == "shopping": before["citizens"]["worker"].update(hunger=16, nextHunger=1000)
                elif mutation == "delivery": before["citizens"]["worker"]["activity"] = "DELIVERING"
                elif mutation == "meal_interval": before["mealInterval"] = 0
                else:
                    before["citizens"]["second"] = deepcopy(before["citizens"]["worker"])
                    before["citizens"]["second"]["id"] = "second"
                after = deepcopy(before); after["now"] = 300
                after["businesses"]["land"]["nextWork"] = 400
                after["citizens"]["worker"]["nextRoutine"] = 400
                if mutation == "owner_order": after["citizens"] = dict(reversed(list(after["citizens"].items())))
                with self.assertRaises(ValueError): gate.verify_scheduler_only(before, after, retry=True)

    def test_host_refuses_changed_or_linked_original_world_file(self):
        with tempfile.TemporaryDirectory() as temporary:
            case = Path(temporary); (case / "native-world/data").mkdir(parents=True)
            original = case / "native-world" / gate.FOOD; original.write_bytes(b"synthetic control")
            expected = {gate.FOOD: gate.digest(original)}
            self.assertEqual(host_tool.capture_files(case, expected), expected)
            original.write_bytes(b"changed")
            with self.assertRaises(ValueError): host_tool.capture_files(case, expected)
            original.unlink(); original.symlink_to(case / "absent")
            with self.assertRaises(ValueError): host_tool.capture_files(case, expected)

    def test_prepared_manifest_requires_all_acceptance_inputs(self):
        prepared = prepared_manifest(gate.PROFILE)
        prepared["source_files"].update({name: "a" * 64 for name in gate.REQUIRED_SOURCES})
        for name in (*gate.JAVA_CLASSES, "FoodSavedData", "FoodLivestockCustody", "FoodProductionSites"):
            prepared["compiled_files"]["addon/build/classes/synthetic/" + name + ".class"] = "b" * 64
        prepared["launch"]["argument_files_sha256"] = {gate.VM_RELATIVE: "c" * 64, gate.PROGRAM_RELATIVE: "d" * 64}
        prepared["launch"].update(vm_file="/synthetic/" + gate.VM_RELATIVE, program_file="/synthetic/" + gate.PROGRAM_RELATIVE)
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "prepared.json"; path.write_text(json.dumps(prepared)); gate.verify_prepared(path)
            del prepared["source_files"]["tools/verify_food_livestock_restart.py"]
            path.write_text(json.dumps(prepared))
            with self.assertRaises(ValueError): gate.verify_prepared(path)

    def test_recorded_launch_binds_original_inputs_after_evidence_retention(self):
        with tempfile.TemporaryDirectory() as temporary:
            root, host, fault, resume = launch_control(Path(temporary))
            gate.verify_launch(root, host, host["case"], fault, resume, SOURCE)
            retained = Path(temporary) / "retained"; retained.mkdir()
            for name in ("prepared-source.json", *host["launch_files_sha256"]):
                shutil.copyfile(root / name, retained / name)
            gate.verify_launch(retained, host, host["case"], fault, resume, SOURCE)

    def test_each_recorded_command_requires_exact_prepared_argv(self):
        with tempfile.TemporaryDirectory() as temporary:
            root, host, fault, resume = launch_control(Path(temporary))
            for stage in ("fault", "resume"):
                for change in ("heap", "java", "classpath_path", "vm_path", "program_path", "provider",
                               "main_class", "source", "run", "stage", "extra_option", "missing_override"):
                    changed = deepcopy(host); command = changed["case"][stage + "_command"]
                    if change == "heap": command[1] = "-Xmx4096m"
                    elif change == "java": command[0] = "/other/java"
                    elif change == "classpath_path": command[5] = "@/other/launch-classpath-args.txt"
                    elif change == "vm_path": command[6] = "@/other/" + gate.VM_RELATIVE
                    elif change == "program_path": command[-1] = "@/other/" + gate.PROGRAM_RELATIVE
                    elif change == "provider": command[7] = "-Dfml.modFolders=other"
                    elif change == "main_class": command[-2] = "unrelated.Launcher"
                    elif change == "extra_option": command.insert(-2, "-Dhuntersgates.foodRuntime=true")
                    elif change == "missing_override": command.remove("-Dhuntersgates.workshopRestart=false")
                    else:
                        key = {"source": "roadHandlingSource", "run": "foodLivestockRestartRun", "stage": "foodLivestockRestartStage"}[change]
                        index = next(i for i, value in enumerate(command) if value.startswith("-Dhuntersgates." + key + "="))
                        command[index] += "-changed"
                    with self.subTest(stage=stage, change=change), self.assertRaises(ValueError):
                        gate.verify_launch(root, changed, changed["case"], fault, resume, SOURCE)

    def test_self_rehashed_launch_copies_cannot_escape_prepared_manifest(self):
        with tempfile.TemporaryDirectory() as temporary:
            root, host, fault, resume = launch_control(Path(temporary))
            for name in host["launch_files_sha256"]:
                path = root / name; original = path.read_bytes()
                path.write_bytes(original + b"unprepared override\n")
                changed = deepcopy(host); changed["launch_files_sha256"][name] = gate.digest(path)
                with self.subTest(name=name), self.assertRaises(ValueError):
                    gate.verify_launch(root, changed, changed["case"], fault, resume, SOURCE)
                path.write_bytes(original)

    def test_prepared_launch_paths_must_share_original_checkout(self):
        with tempfile.TemporaryDirectory() as temporary:
            root, host, fault, resume = launch_control(Path(temporary))
            path = root / "prepared-source.json"; original = json.loads(path.read_text())
            for field, value in (("vm_file", "/other/vm.txt"), ("program_file", "/other/" + gate.PROGRAM_RELATIVE),
                                 ("vm_file", gate.VM_RELATIVE)):
                changed = deepcopy(original); changed["launch"][field] = value; path.write_text(json.dumps(changed))
                with self.subTest(field=field, value=value), self.assertRaises(ValueError):
                    gate.verify_launch(root, host, host["case"], fault, resume, SOURCE)
            path.write_text(json.dumps(original))
            fault["world"] = resume["world"] = "/other/" + gate.CUT + "/native-world"
            with self.assertRaises(ValueError): gate.verify_launch(root, host, host["case"], fault, resume, SOURCE)

    def test_launch_limits_and_committed_source_are_strict(self):
        with tempfile.TemporaryDirectory() as temporary:
            root, host, fault, resume = launch_control(Path(temporary))
            for key, value in (("heap_mib", 4097), ("heap_mib", True), ("timeout_seconds", 601),
                               ("timeout_seconds", 59), ("source_mode", "working_tree_diagnostic"), ("source", "f" * 40)):
                changed = deepcopy(host); changed[key] = value
                with self.subTest(key=key, value=value), self.assertRaises(ValueError):
                    gate.verify_launch(root, changed, changed["case"], fault, resume, SOURCE)

    def test_host_lifetimes_must_separate_and_contain_the_reported_processes(self):
        with tempfile.TemporaryDirectory() as temporary:
            root, host, fault, resume = launch_control(Path(temporary))
            for change in ("overlap", "native_too_early", "native_too_late", "missing_timezone", "host_started_late", "host_finished_early"):
                changed = deepcopy(host); first, second = deepcopy(fault), deepcopy(resume)
                if change == "overlap": changed["case"]["resume_host_started"] = changed["case"]["fault_host_started"]
                elif change == "native_too_early": first["process_started"] = "2000-01-01T00:00:00Z"
                elif change == "native_too_late": second["process_started"] = "2099-01-01T00:00:00Z"
                elif change == "missing_timezone": changed["case"]["fault_host_started"] = "2026-12-09T12:00:00"
                elif change == "host_started_late": changed["started"] = changed["finished"]
                else: changed["finished"] = changed["started"]
                with self.subTest(change=change), self.assertRaises(ValueError):
                    gate.verify_launch(root, changed, changed["case"], first, second, SOURCE)

    def test_jvm_environment_policy_is_required_for_each_process(self):
        with tempfile.TemporaryDirectory() as temporary:
            root, host, fault, resume = launch_control(Path(temporary))
            for stage in ("fault", "resume"):
                for suffix, value in (("jvm_environment_policy", "inherited"), ("removed_java_option_names", None),
                                      ("removed_java_option_names", ["MOD_CLASSES"]),
                                      ("removed_java_option_names", ["_JAVA_OPTIONS", "_JAVA_OPTIONS"])):
                    changed = deepcopy(host); changed["case"][stage + "_" + suffix] = value
                    with self.subTest(stage=stage, suffix=suffix, value=value), self.assertRaises(ValueError):
                        gate.verify_launch(root, changed, changed["case"], fault, resume, SOURCE)

    def test_host_removes_inherited_java_options_before_popen(self):
        with tempfile.TemporaryDirectory() as temporary:
            with patch.dict(host_tool.os.environ, {name: "-DsyntheticControl=true" for name in
                                                  ("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS")}):
                root, host, fault, resume = launch_control(Path(temporary))
            for stage in ("fault", "resume"):
                self.assertEqual(set(host["case"][stage + "_removed_java_option_names"]),
                                 {"JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS"})
            gate.verify_launch(root, host, host["case"], fault, resume, SOURCE)

    def test_xml_requires_the_single_actual_native_resume_case(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "result.xml"
            for body in ('<testcase name="unrelated"/>', f'<testcase name="{gate.XML_CASE}" classname="huntersgates:empty"><failure/></testcase>', ""):
                path.write_text('<testsuite>' + body + '</testsuite>')
                with self.assertRaises(ValueError): gate.verify_xml(path)


if __name__ == "__main__":
    unittest.main()
