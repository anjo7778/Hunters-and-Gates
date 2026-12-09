"""Run the original selected native GameTest profile and retain exact source evidence."""
import argparse,datetime,hashlib,json,os,pathlib,shutil,signal,subprocess,time,xml.etree.ElementTree as ET
parser=argparse.ArgumentParser();parser.add_argument("--repo",required=True);parser.add_argument("--source",required=True);parser.add_argument("--out",required=True)
parser.add_argument("--food-tests",action="store_true",help="Use the existing focused Food profile with its pinned optional food runtime and original food world directory")
selection=parser.add_mutually_exclusive_group();selection.add_argument("--extra-method",action="append",default=[]);selection.add_argument("--only-method",action="append",default=[])
args=parser.parse_args();repo=pathlib.Path(args.repo);out=pathlib.Path(args.out);runtime=pathlib.Path(__file__).resolve().parent
source=subprocess.check_output(["git","rev-parse","HEAD"],cwd=repo,text=True).strip()
assert source==args.source and subprocess.check_output(["git","status","--porcelain"],cwd=repo)==b""
world=repo/("addon/build/gametest-food-world" if args.food_tests else "addon/build/gametest-world")
assert not world.exists(),"Preserve any earlier world and select a fresh disposable run before this invocation"
out.mkdir(exist_ok=False)
methods=["reservedReceiverRepublishesOnlyItsSavedObservedCellAndNeverDuplicatesHiddenBodies","hiddenOriginalVehicleCannotErasePendingRegionalRecoveryOrQualifyAsAbsent","staleNativeBodyRestoresExactCheckpointBeforeHiddenRegistrationWithoutInventoryDrops","matchingNativeMarkerPreservesLaterObservationAndConflictsRemainUnpublished"]
assert all(method.isidentifier() for method in args.extra_method)
methods=args.only_method if args.only_method else methods+args.extra_method
assert methods and all(method.isidentifier() for method in methods) and len(set(methods))==len(methods)
cmd=["python3",str(runtime/"run_regional_gradle.py"),"-I",str(runtime/"declared-artifacts.init.gradle"),"-Dorg.gradle.jvmargs=-Xmx512m -XX:ActiveProcessorCount=2","-PgameTestFilter="+"|".join(methods),":runGameTestServer"]
if args.food_tests:cmd[2:2]=["-PfoodTestsOnly=true","-PfoodRuntime=true"]
environment=os.environ.copy();environment["GITHUB_SHA"]=source
(out/"command.json").write_text(json.dumps({"source_revision":source,"command":cmd,"cwd":str(repo/"addon"),"started_utc":datetime.datetime.now(datetime.timezone.utc).isoformat(),"methods":methods,"method_selection":"explicit methods only" if args.only_method else "original four body controls plus explicit extras","launcher_inputs_sha256":{p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in (pathlib.Path(__file__),runtime/"run_regional_gradle.py",runtime/"declared-artifacts.init.gradle")},"monitor":"Read-only SIGQUIT and JDK thread dumps if shutdown remains unfinished for 60 seconds after actual tests complete. An interrupted invocation never qualifies as a completed process pass."},indent=2)+"\n")
print(json.dumps({"started":source,"out":str(out)}),flush=True)
start=time.monotonic();completed_at=None;interrupted=False
logpath=out/"gradle.log"
with logpath.open("w") as log:
 process=subprocess.Popen(cmd,cwd=repo/"addon",env=environment,stdout=log,stderr=subprocess.STDOUT)
 while process.poll() is None:
  time.sleep(1)
  text=logpath.read_text(errors="replace")
  if "GAME TESTS COMPLETE" in text and "Saving worlds" in text:
   if completed_at is None:completed_at=time.monotonic()
   if time.monotonic()-completed_at>=60:
    interrupted=True
    jcmd=runtime/"jdk-21.0.13.1+2/bin/jcmd"
    inventory=subprocess.run([str(jcmd),"-l"],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=15)
    (out/"jvm-inventory.txt").write_text(inventory.stdout)
    targets=[]
    for line in inventory.stdout.splitlines():
     if "net.neoforged.devlaunch.Main" in line:
      token=line.split()[0]
      if token.isdigit():targets.append(int(token))
    for pid in targets:
     try:__import__("os").kill(pid,signal.SIGQUIT)
     except ProcessLookupError:pass
    if targets:time.sleep(2)
    for pid in targets:
     with (out/("native-threads-"+str(pid)+".txt")).open("w") as dump:
      subprocess.run([str(jcmd),str(pid),"Thread.print","-l"],stdout=dump,stderr=subprocess.STDOUT,timeout=20)
     try:__import__("os").kill(pid,signal.SIGTERM)
     except ProcessLookupError:pass
    try:process.wait(timeout=10)
    except subprocess.TimeoutExpired:
     for pid in targets:
      try:__import__("os").kill(pid,signal.SIGKILL)
      except ProcessLookupError:pass
     process.terminate()
    break
 try:exit_code=process.wait(timeout=15)
 except subprocess.TimeoutExpired:process.kill();exit_code=process.wait();interrupted=True
xmlpath=world/"gametest-results.xml";cases=[];failures=errors=skipped=0
if xmlpath.exists():
 shutil.copy2(xmlpath,out/"gametest-results.xml");node=ET.parse(xmlpath).getroot();cases=list(node.iter("testcase"))
 failures=sum(len(n.findall("failure")) for n in cases);errors=sum(len(n.findall("error")) for n in cases);skipped=sum(len(n.findall("skipped")) for n in cases)
selected_names=sorted(n.get("name","").lower() for n in cases)
expected_names=sorted(x.lower() for x in methods)
selection_matches=selected_names==expected_names
head_after=subprocess.check_output(["git","rev-parse","HEAD"],cwd=repo,text=True).strip();clean=not subprocess.check_output(["git","status","--porcelain"],cwd=repo)
summary={"source_revision":source,"head_after":head_after,"clean_after":clean,"exit_code":exit_code,"elapsed_seconds":round(time.monotonic()-start,3),"shutdown_diagnostic_interruption":interrupted,"case_count":len(cases),"case_names":selected_names,"selection_matches":selection_matches,"failures":failures,"errors":errors,"skipped":skipped,"qualified":exit_code==0 and not interrupted and len(cases)==len(methods) and selection_matches and not (failures or errors or skipped) and head_after==source and clean,"log_sha256":hashlib.sha256(logpath.read_bytes()).hexdigest()}
(out/"summary.json").write_text(json.dumps(summary,indent=2)+"\n");print(json.dumps(summary),flush=True)
raise SystemExit(0 if summary["qualified"] else 1)
