"""Synthetic reader and host controls; none of these records are native gameplay evidence."""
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
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_municipal_restart import (OBSERVER_PROPERTIES, PROFILE, project_departure, read_nbt,
                                     verify_chain, verify_departure_owners, verify_manifest, verify_run, recorded_native_path)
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
               "data/huntersgates_modern_world.dat", "data/chunks.dat", "region/r.2734.2734.mca", "playerdata/" + PLAYER + ".dat")}
    for index, (stage, at) in enumerate(zip(stages, times)):
        row = dict(schema=1, run=RUN, stage=stage, status="passed" if index == 2 else stage + "_saved",
                   pid=201 + index, process_started=f"2026-12-09T01:0{index}:00Z", world=str(Path("/isolated/native-world").resolve()), native_seed=707,
                   tick_rate=20, native_stop_returned=True, setup_process_only=index == 0,
                   boot_time=0 if index == 0 else times[index - 1], saved_time=at, fuel_started=100,
                   capture_phase="stop_request_before_native_shutdown", stop_requested_time=at,
                   native_cells_verified_from_disk=True, no_native_ticks_after_stop_request=True,
                   stop_request_artifact=stage+"-request.nbt", stop_request_sha256="9"*64,
                   saved_services_match_stop_request=False, saved_services_match_native_departure_projection=True,
                   native_departure_projection_verified=True,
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
                       original_forced_tickets_loaded=True, native_playerdata_loaded=True, original_body_absent=True, exact_saved_modern_activation_loaded=True)
            if index == 1:
                row.update(first_cargo_delivered=True, first_delivery_tick=410, normal_view_materialized_tick=351,
                           walked=14.5, largest_step=.48)
        rows.append(row)
    host = dict(schema=1, run=RUN, observer_properties=OBSERVER_PROPERTIES.copy(), native_stage_tick_budget=2000)
    for index, stage in enumerate(stages): host.update({stage + "_pid": 201 + index, stage + "_exit": 0, stage + "_timed_out": False})
    return [*rows, host]


def nbt_uuid(value):
    raw = uuid.UUID(value).int
    return 11, [part if part < 2**31 else part - 2**32 for part in
                ((raw >> shift) & 0xffffffff for shift in (96, 64, 32, 0))]


def nbt_payload(node):
    """Small explicit writer for synthetic controls, never native evidence."""
    kind, value = node
    if kind in range(1, 7): return struct.pack(">" + {1:"b", 2:"h", 3:"i", 4:"q", 5:"f", 6:"d"}[kind], value)
    if kind == 7: return struct.pack(">i", len(value)) + value
    if kind == 8:
        raw = value.encode("utf-8"); return struct.pack(">H", len(raw)) + raw
    if kind == 9:
        child, rows = value
        return struct.pack(">Bi", child, len(rows)) + b"".join(nbt_payload((child, row)) for row in rows)
    if kind == 10:
        return b"".join(bytes([child[0]]) + nbt_payload((8, key)) + nbt_payload(child)
                        for key, child in value.items()) + b"\0"
    if kind in (11, 12): return struct.pack(">i", len(value)) + b"".join(struct.pack(">i" if kind == 11 else ">q", n) for n in value)
    raise AssertionError(kind)


def write_nbt(path, node):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(gzip.compress(bytes([node[0]]) + b"\0\0" + nbt_payload(node), mtime=0))
    return hashlib.sha256(path.read_bytes()).hexdigest()


def disabled_activation():
    return 10, dict(schema=(3, 3), policy=(8, "modern_world_v3_ordered_feature_inputs"), enabled=(1, 0),
                    **{key:(8, "") for key in ("cities", "roads", "facilities", "construction", "rail")})


def native_request(row=None):
    row = row or receipts()[0]
    city = dict(civilians=[dict(id=WORKER, position=dict(x=10, y=81, z=20), health=18,
                               gold=200, cargo=7, untouched='Preserve \\"quotes\\" and 雪')], publicFunds=900_000)
    # Deliberate spacing/escapes ensure the independent projection preserves
    # original bytes instead of serializing an allegedly equivalent whole owner.
    raw = json.dumps(city, ensure_ascii=False, separators=(", ", ": ")).encode()
    services = 10, dict(citylife=(7, raw), civic=(7, b'{"unchanged":true}'), schema=(3, 1))
    player = dict(id=nbt_uuid(PLAYER), name=(8, "SyntheticObserver"), gold=(4, 123),
                  x=(6, 1.5), y=(6, 81.0), z=(6, 1.5))
    snapshot = dict(run=(8, row["run"]), seed=(4, 707), saved_time=(4, row["saved_time"]), worker=nbt_uuid(WORKER),
                    services=services, infrastructure=(10, dict(fingerprint=(8, "synthetic-original"))), modern_activation=disabled_activation(),
                    cells=(10, dict(original=(8, "synthetic cells"))), players=(9, (10, [player])))
    body = dict(logical_id=nbt_uuid(WORKER), native_id=nbt_uuid(WORKER), observed_tick=(4, row["saved_time"]),
                operator=(1, 1), civilian_tag=(1, 1), alive=(1, 1), removed=(1, 0),
                block_x=(3, 11), block_y=(3, 81), block_z=(3, 20),
                x=(6, 11.5), y=(6, 81.0), z=(6, 20.25), health=(5, 19.25))
    return 10, dict(schema=(3, 1), run=(8, row["run"]), stage=(8, row["stage"]),
                    status=(8, "incomplete_stop_request"), native_stop_returned=(1, 0),
                    snapshot=(10, snapshot), native_bodies=(9, (10, [body])))


def native_files(case, owner_root, row):
    request = native_request(row); snapshot = request[1]["snapshot"][1]
    projected, _ = project_departure(request)
    row["stop_request_sha256"] = write_nbt(case / row["stop_request_artifact"], request)
    witness = deepcopy(snapshot); witness["services"] = projected
    player = 10, dict(UUID=nbt_uuid(PLAYER), Pos=(9, (6, [1.5, 81.0, 1.5])), synthetic=(8, "original native observer"))
    witness["players"][1][1][0]["native_data"] = player
    row["witness_sha256"] = write_nbt(case / (row["stage"] + ".nbt"), (10, witness))
    for relative in row["owner_sha256"]:
        path = owner_root / relative
        if relative == "data/hunter_society.dat": node = 10, dict(data=(10, dict(huntersgates_society_services=projected)))
        elif relative == "data/huntersgates_infrastructure.dat": node = 10, dict(data=snapshot["infrastructure"])
        elif relative == "data/huntersgates_modern_world.dat": node = 10, dict(data=snapshot["modern_activation"])
        elif relative == "level.dat": node = 10, dict(Data=(10, dict(Time=(4, row["saved_time"]))))
        elif relative == "playerdata/" + PLAYER + ".dat": node = player
        else: node = 10, dict(synthetic=(8, row["stage"] + relative))
        row["owner_sha256"][relative] = write_nbt(path, node)
    return request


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

    def test_original_world_path_keeps_windows_or_linux_identity_on_either_reader_host(self):
        for world in ("/home/runner/runs/" + RUN + "/native-case/native-world",
                      "J:/evidence/runs/" + RUN + "/native-case/native-world"):
            rows = receipts()
            for row in rows[:3]: row["world"] = world
            self.assertEqual(verify_chain(*rows)["native_jvms"], 3)
            self.assertEqual(recorded_native_path(world).name, "native-world")
            rows[1]["world"] = world.replace("native-case", "another-case")
            with self.assertRaises(ValueError): verify_chain(*rows)

    def test_recorded_path_rejects_relative_drive_relative_rooted_and_traversal_spelling(self):
        for world in ("native-world", "C:native-world", "\\native-world", "/tmp/../native-world",
                      "J:/evidence/../native-world", "/tmp\\native-world", "", "/tmp/\0native-world"):
            with self.subTest(world=world), self.assertRaises(ValueError): recorded_native_path(world)

    def test_all_three_normal_processes_and_sole_observer_are_required(self):
        for index, key, value in ((0,"status","passed"), (1,"status","running"), (2,"native_stop_returned",False),
                                  (1,"stage","burning"), (1,"setup_process_only",True), (3,"reopen_exit",74),
                                  (3,"exhausted_timed_out",True), (3,"burning_exit",False), (3,"native_stage_tick_budget",4000)):
            with self.subTest(key=key): self.rejected(lambda r:r[index].__setitem__(key,value))
        self.rejected(lambda r:r[3]["observer_properties"].append("-Dhuntersgates.developmentRestart=true"))

    def test_pre_stop_snapshot_alone_or_a_later_saved_tick_cannot_qualify(self):
        for index, key, value in ((0,"capture_phase","after_world_close"), (1,"native_cells_verified_from_disk",False),
                                  (2,"no_native_ticks_after_stop_request",False), (2,"stop_requested_time",1959),
                                  (1,"native_departure_projection_verified",False),
                                  (2,"saved_services_match_native_departure_projection",False),
                                  (0,"stop_request_artifact","another-request.nbt")):
            with self.subTest(key=key): self.rejected(lambda r:r[index].__setitem__(key,value))
        self.rejected(lambda r:r[1].pop("native_cells_verified_from_disk"))
        self.rejected(lambda r:r[2].pop("stop_request_sha256"))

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


class NativeDepartureControls(unittest.TestCase):
    def test_observed_position_and_ceiling_health_preserve_every_other_original_byte(self):
        request = native_request(); original = deepcopy(request)
        projected, observation = project_departure(request)
        before = request[1]["snapshot"][1]["services"][1]["citylife"][1]
        expected = before.replace(b'"x": 10', b'"x": 11').replace(b'"health": 18', b'"health": 20')
        self.assertEqual(projected[1]["citylife"], (7, expected))
        self.assertEqual(observation["changed_scalar_count"], 2)
        self.assertEqual((observation["before_health"], observation["native_health"], observation["saved_health"]), (18, 19.25, 20))
        self.assertEqual(request, original)
        request[1]["native_bodies"][1][1][0]["health"] = (5, 0.25)
        self.assertEqual(project_departure(request)[1]["saved_health"], 1)
        request[1]["native_bodies"][1][1][0]["health"] = (5, 24.25)
        self.assertEqual(project_departure(request)[1]["saved_health"], 20)

    def test_wrong_body_identity_time_tag_liveness_coordinates_or_types_cannot_project(self):
        mutations = [("native_id", nbt_uuid(PLAYER)), ("logical_id", nbt_uuid(PLAYER)), ("observed_tick", (4, 351)),
                     ("operator", (1, 0)), ("civilian_tag", (1, 0)), ("alive", (1, 0)), ("removed", (1, 1)),
                     ("block_x", (3, 12)), ("x", (6, 12.5)), ("y", (6, float("nan"))),
                     ("block_x", (2, 11)), ("health", (6, 19.25)), ("health", (5, float("inf"))), ("health", (5, 0.0))]
        for key, value in mutations:
            request = native_request(); request[1]["native_bodies"][1][1][0][key] = value
            with self.subTest(key=key, value=value), self.assertRaises(ValueError): project_departure(request)
        for count in (0, 2):
            request = native_request(); bodies = request[1]["native_bodies"][1][1]; bodies[:] = bodies * count
            with self.subTest(body_count=count), self.assertRaises(ValueError): project_departure(request)
        for axis, outside in (("x", 2_000_001), ("z", -2_000_001), ("y", -65), ("y", 4096)):
            request = native_request(); body = request[1]["native_bodies"][1][1][0]
            body["block_" + axis] = (3, outside); body[axis] = (6, float(outside))
            with self.subTest(axis=axis, outside=outside), self.assertRaises(ValueError): project_departure(request)

    def test_duplicate_identity_or_untyped_original_scalar_cannot_project(self):
        for change in (lambda city:city["civilians"].append(deepcopy(city["civilians"][0])),
                       lambda city:city["civilians"][0]["position"].update(x="10"),
                       lambda city:city["civilians"][0].update(health=True),
                       lambda city:city["civilians"][0].pop("position")):
            request = native_request(); services = request[1]["snapshot"][1]["services"][1]
            city = json.loads(services["citylife"][1]); change(city); services["citylife"] = (7, json.dumps(city).encode())
            with self.assertRaises(ValueError): project_departure(request)
        request = native_request(); services = request[1]["snapshot"][1]["services"][1]
        services["citylife"] = (7, services["citylife"][1].replace(b'"x": 10', b'"x": 10, "x": 10'))
        with self.assertRaises(ValueError): project_departure(request)

    def test_independent_native_owner_reader_rejects_money_cargo_or_other_scalar_changes(self):
        with tempfile.TemporaryDirectory() as temporary:
            case = Path(temporary); owner_root = case / "burning-native-files"; row = receipts()[0]
            native_files(case, owner_root, row)
            self.assertEqual(verify_departure_owners(case, owner_root, row)["saved_health"], 20)
            path = owner_root / "data/hunter_society.dat"; original = read_nbt(path)
            for old, replacement in ((b'"gold": 200', b'"gold": 201'), (b'"cargo": 7', b'"cargo": 8'),
                                     (b'"publicFunds": 900000', b'"publicFunds": 900001'),
                                     (b'"y": 81', b'"y": 82')):
                changed = deepcopy(original); services = changed[1]["data"][1]["huntersgates_society_services"][1]
                raw = services["citylife"][1]; self.assertIn(old, raw); services["citylife"] = (7, raw.replace(old, replacement))
                write_nbt(path, changed)
                with self.subTest(replacement=replacement), self.assertRaisesRegex(ValueError, "independently observed native departure"):
                    verify_departure_owners(case, owner_root, row)
            changed = deepcopy(original); changed[1]["data"][1]["huntersgates_society_services"][1]["civic"] = (7, b'{"unchanged":false}')
            write_nbt(path, changed)
            with self.assertRaises(ValueError): verify_departure_owners(case, owner_root, row)

    def test_missing_rewritten_request_or_other_witness_field_cannot_be_substituted(self):
        with tempfile.TemporaryDirectory() as temporary:
            case = Path(temporary); owner_root = case / "burning-native-files"; row = receipts()[0]
            native_files(case, owner_root, row); request_path = case / row["stop_request_artifact"]
            original = request_path.read_bytes(); request_path.unlink()
            with self.assertRaises(ValueError): verify_departure_owners(case, owner_root, row)
            request_path.write_bytes(original); request = read_nbt(request_path)
            request[1]["native_bodies"][1][1][0]["block_x"] = (3, 12); write_nbt(request_path, request)
            with self.assertRaisesRegex(ValueError, "stop-request bytes changed"): verify_departure_owners(case, owner_root, row)
            # Even with an updated digest, forged exact/native coordinates do
            # not grant permission to accept different original saved owners.
            row["stop_request_sha256"] = hashlib.sha256(request_path.read_bytes()).hexdigest()
            with self.assertRaises(ValueError): verify_departure_owners(case, owner_root, row)
            request_path.write_bytes(original); row["stop_request_sha256"] = hashlib.sha256(original).hexdigest()
            witness_path = case / "burning.nbt"; witness = read_nbt(witness_path); witness[1]["cells"] = (10, {})
            write_nbt(witness_path, witness)
            with self.assertRaisesRegex(ValueError, "another original stop-request field"):
                verify_departure_owners(case, owner_root, row)

    def test_authored_activation_must_be_original_disabled_native_checkpoint(self):
        with tempfile.TemporaryDirectory() as temporary:
            case=Path(temporary);owner_root=case/"burning-native-files";row=receipts()[0]
            native_files(case,owner_root,row)
            path=owner_root/"data/huntersgates_modern_world.dat";original=path.read_bytes()
            path.unlink()
            with self.assertRaises(ValueError):verify_departure_owners(case,owner_root,row)
            path.write_bytes(original)
            for key,value in (("enabled",(1,1)),("enabled",(3,0)),("schema",(3,2)),
                              ("policy",(8,"foreign")),("cities",(8,"a"*64))):
                node=read_nbt(path);node[1]["data"]=disabled_activation();node[1]["data"][1][key]=value
                write_nbt(path,node)
                with self.subTest(key=key,value=value),self.assertRaises(ValueError):verify_departure_owners(case,owner_root,row)
                path.write_bytes(original)
            # A byte-valid off record still cannot replace a different original snapshot.
            request=read_nbt(case/row["stop_request_artifact"])
            request[1]["snapshot"][1]["modern_activation"][1]["rail"]=(8,"foreign")
            row["stop_request_sha256"]=write_nbt(case/row["stop_request_artifact"],request)
            with self.assertRaises(ValueError):verify_departure_owners(case,owner_root,row)

    def test_bounded_native_parser_rejects_truncation_trailing_bytes_and_wrong_root(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "native.nbt"
            for raw in (b"\x0a\x00\x00", b"\x0a\x00\x00\x00extra", b"\x03\x00\x00\x00\x00\x00\x00",
                        b"\x0a\x00\x00\x09\x00\x01x\x03\x7f\xff\xff\xff"):
                path.write_bytes(gzip.compress(raw))
                with self.subTest(raw=raw), self.assertRaises(ValueError): read_nbt(path)


class HostControls(unittest.TestCase):
    def synthetic_run(self, root, recorded_root=None):
        case=root/"native-case";case.mkdir(parents=True);rows=receipts();host=rows[-1]
        manifest_path=root/"prepared-source.json";manifest_path.write_text(json.dumps(manifest()))
        host.update(status="passed",source="a"*40,source_mode="exact_committed",
                    prepared_manifest_sha256=hashlib.sha256(manifest_path.read_bytes()).hexdigest())
        for index,row in enumerate(rows[:3]):
            stage=row["stage"];row["world"]=str((recorded_root or root)/"native-case/native-world")
            owner_root=case/(stage+"-native-files") if index<2 else case/"native-world"
            native_files(case,owner_root,row)
            if index:row["previous_witness_sha256"]=rows[index-1]["witness_sha256"]
            if index<2:host["before_"+rows[index+1]["stage"]+"_owner_sha256"]=deepcopy(row["owner_sha256"])
            (case/(stage+"-result.json")).write_text(json.dumps(row))
        report=root/"host-result.json";report.write_text(json.dumps(host))
        return report,case

    def test_independent_reader_rejects_changed_original_native_disk_bytes(self):
        with tempfile.TemporaryDirectory() as temporary:
            report,case=self.synthetic_run(Path(temporary))
            self.assertEqual(verify_run(report,"a"*40)["status"],"passed")
            (case/"burning-native-files/data/hunter_society.dat").write_bytes(b"synthetic replacement")
            with self.assertRaisesRegex(ValueError,"original saved owner"):verify_run(report,"a"*40)

    def test_explicit_archive_relocation_keeps_original_receipts_and_rejects_other_roots(self):
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary)/"downloaded-evidence"
            recorded=Path("/original/addon/build/municipal-restart/runs").resolve()/RUN
            report,case=self.synthetic_run(root,recorded)
            originals={p:p.read_bytes() for p in case.glob("*-result.json")}
            with self.assertRaisesRegex(ValueError,"another native world"):verify_run(report,"a"*40)
            result=verify_run(report,"a"*40,recorded)
            self.assertEqual(result["status"],"passed")
            self.assertEqual(result["relocation"],dict(enabled=True,recorded_run_root=str(recorded),
                                                      actual_run_root=str(root.resolve()),original_receipts_rewritten=False))
            self.assertEqual(originals,{p:p.read_bytes() for p in originals})
            for wrong in (Path("relative/runs")/RUN,recorded.parent/PLAYER,recorded.parent/"not-a-uuid",
                          recorded.parent/".."/"runs"/RUN):
                with self.subTest(root=str(wrong)),self.assertRaises(ValueError):verify_run(report,"a"*40,wrong)
            # Even a consistent forged world across all three receipts cannot
            # redirect byte reads or qualify against the explicit original root.
            for p,raw in originals.items():
                row=json.loads(raw);row["world"]=str(recorded/"other-case/native-world");p.write_text(json.dumps(row))
            with self.assertRaisesRegex(ValueError,"another recorded native world"):verify_run(report,"a"*40,recorded)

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
