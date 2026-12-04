from pathlib import Path
import subprocess,json,hashlib,datetime,time,sys,re
root=Path("/tmp/phase7-isolated-integration-a74b51486894")
out=Path("/tmp/phase7-combined-final-validation")
kind=sys.argv[1]
commands={"python":[sys.executable,"-m","unittest","discover","-s","tests","-v"],"assets":[sys.executable,"tools/verify_asset_library.py"]}
command=commands[kind]
log=out/(kind+"-final.log")
start=datetime.datetime.now(datetime.timezone.utc).isoformat();clock=time.monotonic()
with log.open("wb") as stream:run=subprocess.run(command,cwd=root,stdout=stream,stderr=subprocess.STDOUT)
text=log.read_text(errors="replace")
result={"kind":kind,"command":command,"cwd":str(root),"started_utc":start,"completed_utc":datetime.datetime.now(datetime.timezone.utc).isoformat(),"wall_seconds":round(time.monotonic()-clock,3),"exit_code":run.returncode,"log":str(log),"bytes":log.stat().st_size,"sha256":hashlib.sha256(log.read_bytes()).hexdigest()}
if kind=="python":
 count=re.findall(r"Ran (\d+) tests? in ([\d.]+)s",text)
 result["tests"]=int(count[-1][0]) if count else None
 result["reported_seconds"]=float(count[-1][1]) if count else None
 result["failures"]=sum(int(x) for x in re.findall(r"failures=(\d+)",text))
 result["errors"]=sum(int(x) for x in re.findall(r"errors=(\d+)",text))
 result["unittest_ok"]=bool(re.search(r"^OK(?: \([^\n]*\))?$",text,re.M))
else:
 count=re.findall(r"Verified (\d+) licensed asset records",text)
 result["asset_records"]=int(count[-1]) if count else None
(out/(kind+"-result.json")).write_text(json.dumps(result,indent=2)+"\n")
print(json.dumps(result))
sys.exit(run.returncode)
