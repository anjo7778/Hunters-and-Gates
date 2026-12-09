"""Reject altered copies of one genuinely passing all-nine native campaign."""
import argparse, gzip, hashlib, json, shutil, tempfile
from pathlib import Path
from verify_monarch_solo_matrix import audit, require
from verify_monarch_solo_trial import load
from verify_monarch_authority_expedition import field, rows, records, fact

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("run",type=Path);p.add_argument("--output",type=Path);a=p.parse_args();source=a.run.resolve();baseline=audit(source);checked=[]
    winning=baseline["campaigns"][0]["stages"][0]
    authority=field(load(source/"actual-native-save/huntersgates_world_powers.dat"),"authority_v1",10)
    original=records(rows(authority,"attempts"),"id")[winning["attempt"]]
    required_debit=next(fact(f)["native_cast"] for f in rows(original,"facts") if fact(f)["native_cast"] is not None)
    def edit_json(path,edit):
        data=json.loads(path.read_text(encoding="utf8"));edit(data);path.write_text(json.dumps(data),encoding="utf8")
    def dirty(run):edit_json(run/"launch.json",lambda d:d.update(diff="altered uncommitted source"))
    def failed(run):edit_json(run/"launch.json",lambda d:d.update(exit_code=1))
    def wrong_source(run):edit_json(run/"actual-native-save/capture.json",lambda d:d.update(source="0"*40))
    def missing_save(run):edit_json(run/"actual-native-save/capture.json",lambda d:d.update(files=d["files"][1:]))
    def missing_debit(run):
        path=run/"gradle.log";lines=path.read_text(encoding="utf8").splitlines();event=required_debit
        path.write_text("\n".join(l for l in lines if not ("HG_SOLO_NATIVE_PAYMENT" in l and " event="+event+" " in l)),encoding="utf8")
    def wrong_payer(run):
        path=run/"gradle.log";raw=path.read_text(encoding="utf8");raw=raw.replace("HG_SOLO_NATIVE_PAYMENT holder=NATIVE_HUNTER:","HG_SOLO_NATIVE_PAYMENT holder=PLAYER:");path.write_text(raw,encoding="utf8")
    def missing_spawn(run):
        path=run/"gradle.log";lines=path.read_text(encoding="utf8").splitlines();index=next(i for i,l in enumerate(lines) if "HG_MONARCH_SOLO_ORIGINAL_SPAWN" in l and " instance="+winning["instance"]+" " in l);del lines[index];path.write_text("\n".join(lines),encoding="utf8")
    def relabeled_protocol(run):
        path=run/"actual-native-save/huntersgates_world_powers.dat";raw=gzip.decompress(path.read_bytes());require(b"solo_expedition_v6" in raw,"No original protocol")
        path.write_bytes(gzip.compress(raw.replace(b"solo_expedition_v6",b"solo_expedition_v5"),mtime=0))
        def update(d):
            for item in d["files"]:
                if item["name"]==path.name:item.update(bytes=path.stat().st_size,sha256=hashlib.sha256(path.read_bytes()).hexdigest())
        edit_json(run/"actual-native-save/capture.json",update)
    for name,edit in (("dirty_source",dirty),("failed_execution",failed),("changed_capture_source",wrong_source),("missing_saved_hash",missing_save),("missing_actual_debit",missing_debit),("foreign_payer",wrong_payer),("missing_original_enemy",missing_spawn),("relabeled_protocol_with_updated_checksum",relabeled_protocol)):
        with tempfile.TemporaryDirectory(prefix="monarch-matrix-control-") as temp:
            run=Path(temp)/"altered"
            shutil.copytree(source,run);edit(run)
            try:audit(run)
            except (ValueError,KeyError,AssertionError):checked.append(name)
            else:raise AssertionError("Altered native evidence was accepted: "+name)
    result=dict(status="pass",scope="altered_copies_of_actual_passing_native_matrix",controls=checked)
    raw=json.dumps(result,indent=2)+"\n"
    if a.output:a.output.write_text(raw,encoding="utf8")
    print(raw,end="")
if __name__=="__main__":main()
