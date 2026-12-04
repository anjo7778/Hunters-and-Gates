"""Negative checker controls; generated dictionaries/NBT are not native proof."""
from copy import deepcopy
import gzip
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"tools"))
import verify_native_parking_commission as gate
from tests.test_native_parking_transport import uid
import verify_native_parking_transport as paid
import run_native_parking_transport as runner


def sha(value): return hashlib.sha256(value).hexdigest()
def text(value): return json.dumps(value, separators=(",", ":"))


def nbt(compound):
    """Small independent standard-NBT writer for bounded checker inputs only."""
    def string(value):
        raw=value.encode(); return struct.pack(">H", len(raw))+raw
    def value(kind, data):
        if kind in (1, 3, 4): return struct.pack({1:">b", 3:">i", 4:">q"}[kind], data)
        if kind == 7: return struct.pack(">i", len(data))+data
        if kind == 8: return string(data)
        if kind == 9: return bytes([10])+struct.pack(">i", len(data))+b"".join(value(10, entry) for entry in data)
        if kind == 10: return b"".join(bytes([kind])+string(key)+value(kind, data) for key, (kind, data) in data.items())+b"\0"
        raise AssertionError(kind)
    return gzip.compress(b"\x0a\0\0"+value(10, compound), mtime=0)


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
    for phase in gate.PHASES:
        files[phase]={"level.dat":b"checker original level bytes", f"playerdata/{actor}.dat":b"checker original player bytes",
                      gate.SOCIETY:society(before_json if phase in ("start","prepared") else expected_json)}
        if phase!="start": files[phase][gate.INFRASTRUCTURE]=infrastructure_after if phase=="recovered" else infrastructure_before
    records={}; hashes={}
    baseline={"initial_capital":0,"property_count":0,"property_ids":[],"public_funds":{}}
    economy={"initial_capital":1000000,"property_count":2,"property_ids":sorted(row[0] for row in endpoints),"public_funds":{"0":1000000}}
    for index,phase in enumerate(gate.PHASES):
        pid_index=max(0,index-1)
        row={"schema":1,"source":source,"run_id":run_id,"session":uid(20+pid_index),"process_id":100+pid_index,
             "captured_utc":"2026-12-04T20:00:00Z", "phase":"prepared" if phase=="start" else phase,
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
            if phase!="prepared": row.update(input_infrastructure_sha256=records[prior]["infrastructure_sha256"],input_society_sha256=records[prior]["society_sha256"])
            if phase=="recovered": row.update(prepared_sha256=hashes["prepared"],economics_sha256=hashes["economics"])
        records[phase]=row; hashes[phase]=sha((text(row)+"\n").encode())
    return records,hashes,source,run_id,files


def write_evidence(directory, records, files, source, run_id):
    (directory/"city-parking-source.json").write_text(text({"source_commit":source,"source_tree":"f"*40,"run_id":run_id}))
    for phase,row in records.items():
        (directory/gate.FILES[phase]).write_text(text(row)+"\n")
        for name,data in files[phase].items():
            path=directory/"commission-native-owners"/phase/name; path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(data)


class NativeCommissionVerifierTest(unittest.TestCase):
    def test_complete_three_process_cut_chain_and_actual_retained_nbt_are_consistent(self):
        records,hashes,source,run_id,files=fixture()
        self.assertEqual(gate.validate(records,hashes,source,run_id)["initial_capital"],1000000)
        with tempfile.TemporaryDirectory() as name:
            directory=Path(name); write_evidence(directory,records,files,source,run_id)
            self.assertEqual(gate.verify_files(directory,source)["manifest"],records["start"]["manifest"])

    def test_every_missing_cut_changed_phase_same_process_or_foreign_source_fails(self):
        for phase in gate.PHASES[1:]:
            for defect in ("missing","source","phase","committed","pid","clock","player","predecessor","input"):
                with self.subTest(phase=phase,defect=defect):
                    records,hashes,source,run_id,_=fixture(); row=records[phase]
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
                    records,hashes,source,run_id,_=fixture()
                    # Even a consistent altered clock at every cut cannot
                    # substitute for this original not-yet-enabled owner.
                    for row in records.values(): row[field]=wrong
                    with self.assertRaises(ValueError): gate.validate(records,hashes,source,run_id)

    def test_self_consistent_summary_cannot_hide_duplicate_bootstrap_or_private_property(self):
        for defect in ("capital","funds","owner","property","cursor"):
            with self.subTest(defect=defect):
                records,hashes,source,run_id,_=fixture(); start=records["start"]; expected=json.loads(start["citylife_expected"])
                if defect=="capital": expected["initialCapital"]*=2
                elif defect=="funds": expected["publicFunds"][0]["amount"]*=2
                elif defect=="owner": expected["properties"][0]["owner"]={"kind":"PLAYER","id":start["actor"]}
                elif defect=="property": expected["properties"].append(deepcopy(expected["properties"][0]))
                else: expected["facilityCursor"]+=1
                start["citylife_expected"]=text(expected); start["citylife_expected_sha256"]=sha(text(expected).encode())
                with self.assertRaises(ValueError): gate.validate(records,hashes,source,run_id)

    def test_actual_owner_bytes_and_original_native_endpoint_nbt_cannot_be_substituted(self):
        records,hashes,source,run_id,files=fixture()
        with tempfile.TemporaryDirectory() as name:
            directory=Path(name); write_evidence(directory,records,files,source,run_id)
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

    def test_exact_native_halt_marker_and_child_exit_are_both_required(self):
        records,hashes,_,_,_=fixture()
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
        records,hashes,source,run_id,_=fixture(); row=records["recovered"]; start=records["start"]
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
        records,hashes,source,run_id,files=fixture()
        with tempfile.TemporaryDirectory() as name:
            directory=Path(name); write_evidence(directory,records,files,source,run_id)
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
                row["log_sha256"]=gate.digest(log); host["processes"].append(row)
            path=directory/"city-parking-host.json"; path.write_text(text(host))
            gate.verify_host(directory,source,fresh,reopen)
            for defect in ("missing","reordered","successful_cut","timeout","source","old_task","pending"):
                with self.subTest(defect=defect):
                    altered=deepcopy(host)
                    if defect=="missing": altered["processes"].pop(0)
                    elif defect=="reordered": altered["processes"].reverse()
                    elif defect=="successful_cut": altered["processes"][0]["exit_code"]=0
                    elif defect=="timeout": altered["processes"][0]["timed_out"]=True
                    elif defect=="source": altered["source"]="0"*40
                    elif defect=="old_task": altered["processes"][0]["command"][-1]=":runCityParkingNative"
                    else: altered["status"]="verifying"
                    path.write_text(text(altered))
                    with self.assertRaises(ValueError): gate.verify_host(directory,source,fresh,reopen)


if __name__=="__main__": unittest.main()
