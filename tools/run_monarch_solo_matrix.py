"""Run the exact nine native personal campaigns in a fresh CI checkout and retain actual saves."""
import argparse, datetime, hashlib, json, os, shutil, subprocess, sys
from pathlib import Path

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("output",type=Path);parser.add_argument("--offline",action="store_true");args=parser.parse_args()
    root=Path(__file__).resolve().parent.parent;out=args.output.resolve();out.mkdir(parents=True,exist_ok=False)
    native=root/"addon/build/gametest-world";world=native/"world";xml=native/"gametest-results.xml"
    if world.exists() or xml.exists():raise SystemExit("A fresh disposable native world and report are required; existing files are preserved")
    source=subprocess.check_output(["git","rev-parse","HEAD"],cwd=root,text=True,encoding="utf8").strip()
    diff=subprocess.check_output(["git","diff","HEAD"],cwd=root,text=True,encoding="utf8")
    if diff:raise SystemExit("Commit the exact source before the native matrix")
    if os.environ.get("GITHUB_ACTIONS")=="true" and os.environ.get("GITHUB_SHA")!=source:raise SystemExit("CI checkout does not match its source SHA")
    env=dict(os.environ);env["GITHUB_SHA"]=source
    pattern="same.*NpcEarnsBothStagesAlone|samePlagueNpcEarnsPartialAndCompleteAcrossDistinctSoloTrials"
    env["ORG_GRADLE_PROJECT_gameTestFilter"]=pattern
    command=[str(root/("addon/gradlew.bat" if os.name=="nt" else "addon/gradlew")),"--no-daemon","--no-parallel","--max-workers=2","--console=plain","-PfullPackRuntime=true","-PmonarchSoloCampaigns=true",":runGameTestServer"]
    if args.offline:command.insert(1,"--offline")
    record=dict(source=source,diff=diff,filter=pattern,command=command,started=datetime.datetime.now(datetime.timezone.utc).isoformat(),scope="nine_disclosed_prepared_native_personal_campaigns",ci_acceptance=os.environ.get("GITHUB_ACTIONS")=="true")
    def write(): (out/"launch.json").write_text(json.dumps(record,indent=2)+"\n",encoding="utf8")
    write()
    with (out/"gradle.log").open("wb") as log:result=subprocess.run(command,cwd=root/"addon",env=env,stdout=log,stderr=subprocess.STDOUT)
    record.update(exit_code=result.returncode,finished=datetime.datetime.now(datetime.timezone.utc).isoformat(),fresh_native_outputs=xml.is_file())
    if xml.is_file():
        (out/"native").mkdir();shutil.copyfile(xml,out/"native/gametest-results.xml")
    if subprocess.check_output(["git","diff","HEAD"],cwd=root,text=True,encoding="utf8")!=diff:record["verification_error"]="Tracked source changed during the native run"
    saved=out/"actual-native-save";saved.mkdir();files=[]
    for name in ("huntersgates_world_powers.dat","huntersgates_monarch_solo_trials.dat","sololeveling_dungeon_instances.dat"):
        path=world/"data"/name
        if not path.is_file():continue
        raw=path.read_bytes();(saved/name).write_bytes(raw);files.append(dict(name=name,bytes=len(raw),sha256=hashlib.sha256(raw).hexdigest()))
    (saved/"capture.json").write_text(json.dumps(dict(source=source,completed_native_exit=result.returncode,fresh_xml=xml.is_file(),scope="actual completed disposable native save; no process-restart claim",files=files),indent=2)+"\n",encoding="utf8")
    write();print("\n".join((out/"gradle.log").read_text(encoding="utf8",errors="replace").splitlines()[-20:]))
    if result.returncode:return result.returncode
    if record.get("verification_error") or not xml.is_file():return 2
    from verify_monarch_solo_matrix import audit
    report=audit(out);(out/"independent-matrix-audit.json").write_text(json.dumps(report,indent=2)+"\n",encoding="utf8")
    print("Verified all nine actual saved personal campaigns");return 0
if __name__=="__main__":sys.exit(main())
