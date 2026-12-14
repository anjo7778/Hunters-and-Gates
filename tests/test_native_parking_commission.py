"""Negative checker controls; generated dictionaries/NBT are not native proof."""
from copy import deepcopy
from datetime import datetime, timezone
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

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"tools"))
import verify_native_parking_commission as gate
from tests.test_native_parking_transport import uid
import verify_native_parking_transport as paid
import run_native_parking_transport as runner


def sha(value): return hashlib.sha256(value).hexdigest()
def text(value): return json.dumps(value, separators=(",", ":"))


def nbt(compound, root_name=""):
    """Small independent standard-NBT writer for bounded checker inputs only."""
    def string(value):
        raw=value.encode(); return struct.pack(">H", len(raw))+raw
    def value(kind, data):
        if kind in (1, 2, 3, 4, 5, 6): return struct.pack({1:">b", 2:">h", 3:">i", 4:">q", 5:">f", 6:">d"}[kind], data)
        if kind == 7: return struct.pack(">i", len(data))+data
        if kind == 8: return string(data)
        if kind == 9:
            element, entries = data if isinstance(data, tuple) else (10, data)
            return bytes([element])+struct.pack(">i", len(entries))+b"".join(value(element, entry) for entry in entries)
        if kind == 10: return b"".join(bytes([kind])+string(key)+value(kind, data) for key, (kind, data) in data.items())+b"\0"
        raise AssertionError(kind)
    return gzip.compress(b"\x0a"+string(root_name)+value(10, compound), mtime=0)


BASE_MS = int(datetime(2026, 12, 4, 20, tzinfo=timezone.utc).timestamp()) * 1000


def level_data(last_played):
    return {"Data": (10, {"LastPlayed": (4, last_played), "Time": (4, 400), "DayTime": (4, 400),
                         "neoDayTimePerTick": (5, -1.0), "neoDayTimeFraction": (5, 0.0),
                         "WorldGenSettings": (10, {"seed": (4, 9)}), "ScheduledEvents": (9, [])})}


def fixture():
    source="a"*40; run_id=uid(1); actor=uid(2)
    binding={"provider":"huntersgates:cityworld", "version":"7.3.1", "seed":9,
             "dimension":"minecraft:overworld", "configuration":"b"*64}
    provider=paid.binding_fingerprint(binding); geometry="c"*64
    endpoints=[]
    for index in range(2):
        x=index*4; service=x*16+1; berth=x*16-8
        connector=[(xx, 8, 1120, "d"*64) for xx in range(service, berth-1, -1)]
        footprint=[(xx, zz, 1120, "d"*64) for zz in range(5, 12) for xx in range(berth-3, berth+4)]
        lot=f"huntersgates:cityworld/minecraft:overworld/9/lot/{x}/0"; district=f"native/{index}"
        canonical=(f"native_parking_endpoint_v1\n{provider}\n{len(lot)}:{lot}\n{len(district)}:{district}\n{x}|0|69|0|{index}\npedestrian\n"
                   +"".join("|".join(map(str, column))+"\n" for column in connector)+"berth\n"
                   +"".join("|".join(map(str, column))+"\n" for column in footprint))
        fingerprint=sha(canonical.encode())
        def columns(values):
            return [{"x":(3, cx), "z":(3, cz), "surface16":(3, height), "physical":(8, physical)} for cx, cz, height, physical in values]
        native={"provider":(8, provider), "lot":(8, lot), "district":(8, district), "chunk_x":(3, x), "chunk_z":(3, 0),
                "hint":(3, 69), "country":(3, 0), "city":(3, index), "connector":(9, columns(connector)), "berth":(9, columns(footprint))}
        endpoints.append(("native-parking/"+fingerprint, canonical, native, x, index))
    endpoints.sort()
    manifest=sha((f"huntersgates:native_infrastructure:v1\n9\n{geometry}\n{provider}\n"+"".join(row[1] for row in endpoints)).encode())
    before={"schema":1, "infrastructure":"", "initialCapital":0, "externalInflow":0, "externalOutflow":0,
            "facilityCursor":0, "personCursor":0, "incidentCursor":0, "density":8, "businessCursor":0,
            "parcelCursor":0, "hunterCursor":0}
    for key in ("properties", "civilians", "households", "businesses", "incidents", "reports", "trainingSessions", "repairs", "parcels", "hunterJourneys", "publicFunds", "recovery"):
        before[key]=[]
    expected=deepcopy(before); expected.update(infrastructure=manifest, initialCapital=1000000, publicFunds=[{"country":0,"amount":1000000}])
    public=str(uuid.UUID(bytes=hashlib.md5(b"huntersgates:citylife:government:0").digest(), version=3))
    expected["properties"]=[{"id":row[0], "kind":"PARKING", "address":f"Public native parking at {row[3]}, 0, district {row[4]}",
                             "country":0, "city":row[4], "price":0, "nightlyRent":0, "owner":{"kind":"PUBLIC","id":public},
                             "listed":False, "locked":False, "rentalUntil":-1, "guests":[], "grade":"E", "equipment":[], "version":0} for row in endpoints]
    before_json, expected_json=text(before), text(expected)
    society=lambda payload: nbt({"data":(10,{"huntersgates_society_services":(10,{"citylife":(7,payload.encode())})})})
    native={"schema":(3,3), "source":(8,"native_parking_endpoint_v1"), "seed":(4,9), "geometry":(8,geometry),
            "fingerprint":(8,manifest), "binding":(10,{"schema":(3,1), **{key:(4 if key=="seed" else 8, value) for key,value in binding.items()}}),
            "commissioner":(8,actor), "committed":(1,0), "endpoints":(9,[row[2] for row in endpoints])}
    infrastructure_before=nbt({"data":(10,native)})
    committed=deepcopy(native); committed["committed"]=(1,1)
    infrastructure_after=nbt({"data":(10,committed)})
    files={}
    for index,phase in enumerate(gate.PHASES):
        files[phase]={"level.dat":nbt(level_data(BASE_MS+max(0,index-1)*2000)), f"playerdata/{actor}.dat":b"checker original player bytes",
                      gate.SOCIETY:society(before_json if phase in ("start","prepared") else expected_json)}
        if phase!="start": files[phase][gate.INFRASTRUCTURE]=infrastructure_after if phase=="recovered" else infrastructure_before
    records={}; hashes={}; launches={}
    baseline={"initial_capital":0,"property_count":0,"property_ids":[],"public_funds":{}}
    economy={"initial_capital":1000000,"property_count":2,"property_ids":sorted(row[0] for row in endpoints),"public_funds":{"0":1000000}}
    for index,phase in enumerate(gate.PHASES):
        pid_index=max(0,index-1)
        row={"schema":1,"source":source,"run_id":run_id,"session":uid(20+pid_index),"process_id":100+pid_index,
             "captured_utc":f"2026-12-04T20:00:0{pid_index*2}.500Z", "phase":"prepared" if phase=="start" else phase,
             "status":{"start":"armed","prepared":"interrupted","economics":"interrupted","recovered":"recovered"}[phase],
             "world_relative":"world","manifest":manifest,"game_time":400,"day_time":400,
             "native_rate_bits":-1082130432,"native_fraction_bits":0,
             "society_sha256":sha(files[phase][gate.SOCIETY]),"level_sha256":sha(files[phase]["level.dat"]),"player_sha256":sha(files[phase][f"playerdata/{actor}.dat"])}
        if phase=="start":
            row.update(actor=actor,origin=endpoints[0][0],destination=endpoints[1][0],chunks=[[x,z] for z in range(-3,4) for x in range(-1,6)],
                       player_balance=0,citylife_before=before_json,citylife_expected=expected_json,
                       citylife_before_sha256=sha(before_json.encode()),citylife_expected_sha256=sha(expected_json.encode()),
                       before_economy=baseline,expected_economy=economy)
        else:
            prior=gate.PHASES[index-1]
            row.update(committed=phase=="recovered",commissioner=actor,infrastructure_sha256=sha(files[phase][gate.INFRASTRUCTURE]),
                       citylife_sha256=sha((before_json if phase=="prepared" else expected_json).encode()),
                       economy=baseline if phase=="prepared" else economy,predecessor_sha256=hashes[prior],start_sha256=hashes["start"])
            if phase in gate.CUT_CODES: row.update(exit_code=gate.CUT_CODES[phase],boundary=gate.CUT_BOUNDARIES[phase])
            if phase!="prepared":
                launch={"schema":1,"status":"verified","phase":phase,"source":source,"run_id":run_id,
                        "world_relative":"world","manifest":manifest,"actor":actor,"predecessor_sha256":hashes[prior],
                        "captured_utc":f"2026-12-04T20:00:0{pid_index*2-1}Z","host_process_id":90,
                        **{key:records[prior][key] for key in ("level_sha256","player_sha256","society_sha256","infrastructure_sha256")}}
                launches[phase]=launch
                files[phase+"-startup"]={"level.dat_old":files[prior]["level.dat"],"level.dat":files[phase]["level.dat"]}
                row.update(input_infrastructure_sha256=records[prior]["infrastructure_sha256"],input_society_sha256=records[prior]["society_sha256"],
                           input_level_sha256=records[prior]["level_sha256"],input_player_sha256=records[prior]["player_sha256"],
                           launch_sha256=sha((text(launch)+"\n").encode()),startup_level_sha256=row["level_sha256"])
            if phase=="recovered": row.update(prepared_sha256=hashes["prepared"],economics_sha256=hashes["economics"])
        records[phase]=row; hashes[phase]=sha((text(row)+"\n").encode())
    return records,hashes,source,run_id,files,launches


def write_evidence(directory, records, files, source, run_id, launches):
    (directory/"city-parking-source.json").write_text(text({"source_commit":source,"source_tree":"f"*40,"run_id":run_id}))
    for phase,row in records.items():
        # The predecessor digest above binds the exact UTF-8 bytes including a single LF on Windows too.
        (directory/gate.FILES[phase]).write_bytes((text(row)+"\n").encode())
    for phase,owners in files.items():
        for name,data in owners.items():
            path=directory/"commission-native-owners"/phase/name; path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(data)
    for phase,row in launches.items():
        (directory/gate.LAUNCH_FILES[phase]).write_bytes((text(row)+"\n").encode())


class NativeCommissionVerifierTest(unittest.TestCase):
    def test_complete_three_process_cut_chain_and_actual_retained_nbt_are_consistent(self):
        records,hashes,source,run_id,files,launches=fixture()
        self.assertEqual(gate.validate(records,hashes,source,run_id)["initial_capital"],1000000)
        with tempfile.TemporaryDirectory() as name:
            directory=Path(name); write_evidence(directory,records,files,source,run_id,launches)
            self.assertEqual(gate.verify_files(directory,source)["manifest"],records["start"]["manifest"])

    def test_every_missing_cut_changed_phase_same_process_or_foreign_source_fails(self):
        for phase in gate.PHASES[1:]:
            for defect in ("missing","source","phase","committed","pid","clock","player","predecessor","input"):
                with self.subTest(phase=phase,defect=defect):
                    records,hashes,source,run_id,_,_=fixture(); row=records[phase]
                    if defect=="missing": records.pop(phase)
                    elif defect=="source": row["source"]="f"*40
                    elif defect=="phase": row["status"]="passed"
                    elif defect=="committed": row["committed"]=not row["committed"]
                    elif defect=="pid": row["process_id"]=records["start"]["process_id"] if phase!="prepared" else 999
                    elif defect=="clock": row["game_time"]+=1
                    elif defect=="player": row["player_sha256"]="0"*64
                    elif defect=="predecessor": row["predecessor_sha256"]="0"*64
                    elif phase=="prepared": row["society_sha256"]="0"*64
                    else: row["input_society_sha256"]="0"*64
                    with self.assertRaises(ValueError): gate.validate(records,hashes,source,run_id)

    def test_pre_activation_clock_requires_the_exact_original_vanilla_sentinel(self):
        self.assertEqual(struct.unpack(">i",struct.pack(">f",-1.0))[0],gate.VANILLA_RATE_BITS)
        for field,values in (("native_rate_bits",(1065353216,1042983595,-2147483648,2143289344,False,-1082130432.0)),
                             ("native_fraction_bits",(1,1065353216,-2147483648,False,0.0))):
            for wrong in values:
                with self.subTest(field=field,value=wrong):
                    records,hashes,source,run_id,_,_=fixture()
                    # Even a consistent altered clock at every cut cannot
                    # substitute for this original not-yet-enabled owner.
                    for row in records.values(): row[field]=wrong
                    with self.assertRaises(ValueError): gate.validate(records,hashes,source,run_id)

    def test_self_consistent_summary_cannot_hide_duplicate_bootstrap_or_private_property(self):
        for defect in ("capital","funds","owner","property","cursor"):
            with self.subTest(defect=defect):
                records,hashes,source,run_id,_,_=fixture(); start=records["start"]; expected=json.loads(start["citylife_expected"])
                if defect=="capital": expected["initialCapital"]*=2
                elif defect=="funds": expected["publicFunds"][0]["amount"]*=2
                elif defect=="owner": expected["properties"][0]["owner"]={"kind":"PLAYER","id":start["actor"]}
                elif defect=="property": expected["properties"].append(deepcopy(expected["properties"][0]))
                else: expected["facilityCursor"]+=1
                start["citylife_expected"]=text(expected); start["citylife_expected_sha256"]=sha(text(expected).encode())
                with self.assertRaises(ValueError): gate.validate(records,hashes,source,run_id)

    def test_actual_owner_bytes_and_original_native_endpoint_nbt_cannot_be_substituted(self):
        records,hashes,source,run_id,files,launches=fixture()
        with tempfile.TemporaryDirectory() as name:
            directory=Path(name); write_evidence(directory,records,files,source,run_id,launches)
            for phase in gate.PHASES:
                for relative in files[phase]:
                    with self.subTest(phase=phase,owner=relative):
                        path=directory/"commission-native-owners"/phase/relative; original=path.read_bytes(); path.write_bytes(b"replacement")
                        with self.assertRaises(ValueError): gate.verify_files(directory,source)
                        path.write_bytes(original)
            # Rehashing a changed real NBT owner cannot hide a wrong COMMITTED
            # state behind matching receipt hashes.
            path=directory/"commission-native-owners/prepared"/gate.INFRASTRUCTURE
            path.write_bytes(files["recovered"][gate.INFRASTRUCTURE])
            changed=deepcopy(records["prepared"]); changed["infrastructure_sha256"]=gate.digest(path)
            with self.assertRaises(ValueError): gate.verify_owner_bytes(path.parents[1],records["start"],changed,"prepared")

    def test_native_startup_allows_only_the_observed_typed_last_played_write(self):
        with tempfile.TemporaryDirectory() as name:
            previous, startup = Path(name)/"level.dat_old", Path(name)/"level.dat"
            previous.write_bytes(nbt(level_data(BASE_MS)))
            original=level_data(BASE_MS+2000)
            startup.write_bytes(nbt(original))
            gate.verify_startup_level(previous,startup,"2026-12-04T20:00:01Z","2026-12-04T20:00:02.500Z")
            for defect in ("time","day_time","rate","signed_zero","nested_seed","added","removed","root_name",
                           "empty_list_type","last_played_type","missing_last_played","unchanged","rewound","before_launch","after_observation"):
                with self.subTest(defect=defect):
                    changed=deepcopy(original); data=changed["Data"][1]; root_name=""
                    if defect=="time": data["Time"]=(4,401)
                    elif defect=="day_time": data["DayTime"]=(4,401)
                    elif defect=="rate": data["neoDayTimePerTick"]=(5,1.0)
                    elif defect=="signed_zero": data["neoDayTimeFraction"]=(5,-0.0)
                    elif defect=="nested_seed": data["WorldGenSettings"][1]["seed"]=(4,10)
                    elif defect=="added": data["unexpected"]=(1,1)
                    elif defect=="removed": data.pop("ScheduledEvents")
                    elif defect=="root_name": root_name="changed"
                    elif defect=="empty_list_type": data["ScheduledEvents"]=(9,(3,[]))
                    elif defect=="last_played_type": data["LastPlayed"]=(6,float(BASE_MS+2000))
                    elif defect=="missing_last_played": data.pop("LastPlayed")
                    else: data["LastPlayed"]=(4,BASE_MS+{"unchanged":0,"rewound":-1,"before_launch":999,"after_observation":2501}[defect])
                    startup.write_bytes(nbt(changed,root_name))
                    with self.assertRaises(ValueError):
                        gate.verify_startup_level(previous,startup,"2026-12-04T20:00:01Z","2026-12-04T20:00:02.500Z")

    def test_raw_prelaunch_checkpoint_cannot_accept_even_a_last_played_change(self):
        records,hashes,source,run_id,files,launches=fixture()
        with tempfile.TemporaryDirectory() as name:
            directory=Path(name); write_evidence(directory,records,files,source,run_id,launches)
            launch_path=directory/gate.LAUNCH_FILES["economics"]; launch_path.unlink()
            for relative,data in files["prepared"].items():
                path=directory/"world"/relative; path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(data)
            originals={relative:(directory/"world"/relative).read_bytes() for relative in files["prepared"]}
            for relative,original in originals.items():
                with self.subTest(owner=relative):
                    path=directory/"world"/relative
                    path.write_bytes(nbt(level_data(BASE_MS+1)) if relative=="level.dat" else b"changed before native startup")
                    with self.assertRaises(ValueError): runner.checkpoint_launch(directory,source,"economics")
                    self.assertFalse(launch_path.exists())
                    path.write_bytes(original)
            with patch.object(runner,"now",return_value="2026-12-04T20:00:01Z"):
                checksum=runner.checkpoint_launch(directory,source,"economics")
            self.assertEqual(checksum,gate.digest(launch_path))
            gate.verify_launch(directory,source,"economics",live_boundary=True)
            for relative,original in originals.items(): self.assertEqual((directory/"world"/relative).read_bytes(),original)
            with self.assertRaises(FileExistsError): runner.checkpoint_launch(directory,source,"economics")
            (directory/"world/level.dat").write_bytes(nbt(level_data(BASE_MS+1)))
            with self.assertRaises(ValueError): gate.verify_launch(directory,source,"economics",live_boundary=True)

    def test_launch_identity_and_actual_startup_primary_and_backup_are_mandatory(self):
        records,hashes,source,run_id,files,launches=fixture()
        with tempfile.TemporaryDirectory() as name:
            directory=Path(name); write_evidence(directory,records,files,source,run_id,launches)
            for phase in gate.LAUNCH_FILES:
                path=directory/gate.LAUNCH_FILES[phase]; original=path.read_bytes()
                for defect in ("source","run_id","manifest","actor","predecessor_sha256","phase","captured_utc","level_sha256","player_sha256","society_sha256","infrastructure_sha256"):
                    with self.subTest(phase=phase,field=defect):
                        altered=deepcopy(launches[phase]); altered[defect]="2026-12-04T19:59:59Z" if defect=="captured_utc" else "wrong"
                        path.write_text(text(altered))
                        with self.assertRaises(ValueError): gate.verify_files(directory,source)
                        path.write_bytes(original)
                path.unlink()
                with self.assertRaises(ValueError): gate.verify_files(directory,source)
                path.write_bytes(original)
                for relative in ("level.dat","level.dat_old"):
                    path=directory/"commission-native-owners"/(phase+"-startup")/relative
                    original=path.read_bytes(); path.write_bytes(b"substituted actual startup evidence")
                    with self.subTest(phase=phase,file=relative), self.assertRaises(ValueError): gate.verify_files(directory,source)
                    path.write_bytes(original)
            # Consistent receipt rehashes cannot turn a changed gameplay field
            # into the one observed native LastPlayed transition.
            changed=level_data(BASE_MS+2000); changed["Data"][1]["Time"]=(4,401); changed=nbt(changed)
            for phase in ("economics","economics-startup"):
                (directory/"commission-native-owners"/phase/"level.dat").write_bytes(changed)
            altered=deepcopy(records["economics"]); altered.update(level_sha256=sha(changed),startup_level_sha256=sha(changed))
            (directory/gate.FILES["economics"]).write_text(text(altered)+"\n")
            with self.assertRaisesRegex(ValueError,"besides Data.LastPlayed"): gate.verify_files(directory,source,through="economics")

    def test_gradle_preparation_rechecks_the_host_handoff_before_the_native_child(self):
        records,hashes,source,run_id,files,launches=fixture()
        with tempfile.TemporaryDirectory() as name:
            root=Path(name); directory=root/"addon/build/city-parking-native-prelaunch"; directory.mkdir(parents=True)
            write_evidence(directory,records,files,source,run_id,launches)
            for phase in ("economics","recovered"): (directory/gate.FILES[phase]).unlink()
            (directory/"city-parking-native.marker").write_text(run_id+"\n")
            for relative,data in files["prepared"].items():
                path=directory/"world"/relative; path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(data)
            manifest=gate.read(directory/"city-parking-source.json"); manifest.pop("run_id")
            with patch.object(paid,"ROOT",root), patch.object(paid,"source_manifest",return_value=manifest):
                paid.prepare(directory,source,"economics",paid.PROFILE)
                launch=directory/gate.LAUNCH_FILES["economics"]; original=launch.read_bytes(); launch.unlink()
                with self.assertRaises(ValueError): paid.prepare(directory,source,"economics",paid.PROFILE)
                launch.write_bytes(original)
                changed=deepcopy(launches["economics"]); changed["predecessor_sha256"]="0"*64
                launch.write_text(text(changed))
                with self.assertRaises(ValueError): paid.prepare(directory,source,"economics",paid.PROFILE)
                launch.write_bytes(original)
                (directory/"world/level.dat").write_bytes(nbt(level_data(BASE_MS+1)))
                with self.assertRaises(ValueError): paid.prepare(directory,source,"economics",paid.PROFILE)

    def test_exact_native_halt_marker_and_child_exit_are_both_required(self):
        records,hashes,_,_,_,_=fixture()
        with tempfile.TemporaryDirectory() as name:
            log=Path(name)/"host.log"
            for phase,code in gate.CUT_CODES.items():
                row=records[phase]
                marker=(f"HG_NATIVE_PARKING_COMMISSION_CUT phase={phase} exit_code={code} source={row['source']} run_id={row['run_id']} "
                        f"session={row['session']} pid={row['process_id']} manifest={row['manifest']} receipt_sha256={hashes[phase]}")
                actual=marker+f"\nProcess 'command java' finished with non-zero exit value {code}\n"
                log.write_text(actual); gate.verify_cut_log(log,phase,row,hashes[phase],1,False)
                for defect in ("missing","wrong_exit","wrong_hash","duplicate","successful","timeout"):
                    with self.subTest(phase=phase,defect=defect):
                        content=actual
                        if defect=="missing": content=actual.replace(marker,"")
                        elif defect=="wrong_exit": content=actual.replace(f"exit value {code}","exit value 1")
                        elif defect=="wrong_hash": content=actual.replace(hashes[phase],"0"*64)
                        elif defect=="duplicate": content+=marker+"\n"
                        log.write_text(content)
                        with self.assertRaises(ValueError): gate.verify_cut_log(log,phase,row,hashes[phase],0 if defect=="successful" else 1,defect=="timeout")

    def test_malformed_bounded_nbt_and_unknown_original_schema_fail_closed(self):
        with tempfile.TemporaryDirectory() as name:
            path=Path(name)/"bad.dat"
            for raw in (b"", b"\x01\0\0\0", b"\x0a\0\0\x0c\0\1x\x7f\xff\xff\xff", b"\x0a\0\0\0extra"):
                with self.subTest(raw=raw):
                    path.write_bytes(gzip.compress(raw))
                    with self.assertRaises(ValueError): gate.read_nbt(path)
            path.write_bytes(gzip.compress(b"x"*100))
            with self.assertRaises(ValueError): gate.read_nbt(path,limit=32)

    def test_recovered_helper_session_can_differ_but_paid_process_and_original_handoff_cannot(self):
        records,hashes,source,run_id,_,_=fixture(); row=records["recovered"]; start=records["start"]
        summary={"receipt_file":gate.FILES["recovered"], "receipt_sha256":hashes["recovered"],
                 "start_sha256":hashes["start"],"prepared_sha256":hashes["prepared"],"economics_sha256":hashes["economics"],
                 "process_id":row["process_id"],"session":row["session"],"manifest":start["manifest"],
                 "citylife_sha256":row["citylife_sha256"],"initial_capital":1000000}
        fresh={"commissioning_recovery":summary,"process_id":row["process_id"],"session":uid(88),"chunks":start["chunks"],
               "infrastructure":{"fingerprint":start["manifest"],"commissioner":start["actor"]},"custody":{"saved":{"actor":start["actor"]}}}
        reopen={"commissioning_recovery":deepcopy(summary),"process_id":103}
        gate.validate(records,hashes,source,run_id,fresh=fresh,reopen=reopen)
        for defect in ("missing","foreign_pid","helper_session","reopen_cut_pid","actor"):
            with self.subTest(defect=defect):
                f,r=deepcopy(fresh),deepcopy(reopen)
                if defect=="missing": f.pop("commissioning_recovery")
                elif defect=="foreign_pid": f["process_id"]=999
                elif defect=="helper_session": f["commissioning_recovery"]["session"]=f["session"]
                elif defect=="reopen_cut_pid": r["process_id"]=records["prepared"]["process_id"]
                else: f["custody"]["saved"]["actor"]=uid(99)
                with self.assertRaises(ValueError): gate.validate(records,hashes,source,run_id,fresh=f,reopen=r)

    def test_host_requires_all_four_original_processes_and_real_cut_failures(self):
        records,hashes,source,run_id,files,launches=fixture()
        with tempfile.TemporaryDirectory() as name:
            directory=Path(name); write_evidence(directory,records,files,source,run_id,launches)
            fresh={"process_id":102,"session":uid(88)}; reopen={"process_id":103,"session":uid(89)}
            native=[records["prepared"],records["economics"],fresh,reopen]
            command=["gradle","--no-daemon","--console=plain","--max-workers=2","-PfullPackRuntime=true","-PcityRuntime=true",
                     "-PtransportRuntime=true","-PcityProviderPreview=true","-PcityPreviewRun=test"]
            host={"schema":1,"status":"passed","source":source,"source_tree":"f"*40,"run_label":"test","processes":[]}
            self.assertEqual([phase for phase,_ in runner.PROCESSES],["prepared","economics","fresh","reopen"])
            for index,((phase,task),report) in enumerate(zip(runner.PROCESSES,native)):
                log=directory/f"host-{phase}.log"
                row={"phase":phase,"command":command+[task],"native_process_id":report["process_id"],"native_session":report["session"],
                     "run_id":run_id,"gradle_process_id":500+index,"timed_out":False,"wall_seconds":5.0,"exit_code":0}
                if phase in gate.CUT_CODES:
                    code=gate.CUT_CODES[phase]
                    log.write_text(f"HG_NATIVE_PARKING_COMMISSION_CUT phase={phase} exit_code={code} source={source} run_id={run_id} "
                                   f"session={report['session']} pid={report['process_id']} manifest={report['manifest']} receipt_sha256={hashes[phase]}\n"
                                   f"Process 'command java' finished with non-zero exit value {code}\n")
                    row.update(exit_code=1,native_receipt_sha256=hashes[phase])
                else:
                    log.write_text("checker native successful stop log\n")
                    stopped=directory/f"city-parking-{phase}-stopped.json"; stopped.write_text(text(report))
                    row["stopped_report_sha256"]=gate.digest(stopped)
                if phase in ("economics","fresh"):
                    row["launch_receipt_sha256"]=gate.digest(directory/gate.LAUNCH_FILES["economics" if phase=="economics" else "recovered"])
                row["log_sha256"]=gate.digest(log); host["processes"].append(row)
            path=directory/"city-parking-host.json"; path.write_text(text(host))
            gate.verify_host(directory,source,fresh,reopen)
            for defect in ("missing","reordered","successful_cut","timeout","source","old_task","pending","missing_launch","changed_launch"):
                with self.subTest(defect=defect):
                    altered=deepcopy(host)
                    if defect=="missing": altered["processes"].pop(0)
                    elif defect=="reordered": altered["processes"].reverse()
                    elif defect=="successful_cut": altered["processes"][0]["exit_code"]=0
                    elif defect=="timeout": altered["processes"][0]["timed_out"]=True
                    elif defect=="source": altered["source"]="0"*40
                    elif defect=="old_task": altered["processes"][0]["command"][-1]=":runCityParkingNative"
                    elif defect=="missing_launch": altered["processes"][1].pop("launch_receipt_sha256")
                    elif defect=="changed_launch": altered["processes"][2]["launch_receipt_sha256"]="0"*64
                    else: altered["status"]="verifying"
                    path.write_text(text(altered))
                    with self.assertRaises(ValueError): gate.verify_host(directory,source,fresh,reopen)


if __name__=="__main__": unittest.main()
