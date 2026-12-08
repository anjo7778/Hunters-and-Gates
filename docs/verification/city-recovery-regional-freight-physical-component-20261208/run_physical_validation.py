import argparse, datetime, hashlib, json, os, pathlib, signal, subprocess, time
ap=argparse.ArgumentParser()
ap.add_argument("label")
ap.add_argument("--profile", choices=["full", "without-transport", "without-society"], default="full")
ap.add_argument("--native", action="store_true")
a=ap.parse_args()
root=pathlib.Path("/workspace/scratch/9ea4160a4156")
repo=root/"city-recovery"; evidence=root/"recovery-acceptance-20261208"
base=json.loads((evidence/"timber-command.json").read_text())
argv=base["argv"][:]
argv=[x for x in argv if not x.startswith("-PgameTestFilter=") and x not in (":runGameTestServer", ":verifyGameTestRuntimeIsolation")]
if a.profile=="without-transport": argv=["-PtransportRuntime=false" if x=="-PtransportRuntime=true" else x for x in argv]
if a.profile=="without-society": argv=["-PwithoutSociety=true" if x=="-PwithoutSociety=false" else x for x in argv]
argv.append("-PgameTestFilter=originalpublicleathertravelsbetweencitiesinthesamenativevan$")
argv.append(":verifyGameTestRuntimeIsolation")
if a.native: argv.append(":runGameTestServer")
log=evidence/(a.label+".log"); result=evidence/(a.label+"-result.json")
if log.exists() or result.exists(): raise SystemExit("Refusing to overwrite existing evidence")
git=lambda *x:subprocess.check_output(["git", *x], cwd=repo, text=True).strip()
status=git("status", "--porcelain")
if status: raise SystemExit("Source must be committed and clean: "+status)
record={"label":a.label,"cwd":str(repo),"argv":argv,"environment":base["environment"],"profile":a.profile,"native":a.native,"commit":git("rev-parse","HEAD"),"tree":git("rev-parse","HEAD^{tree}"),"worktree_clean":True,"bound_seconds":300,"started_utc":datetime.datetime.now(datetime.timezone.utc).isoformat(),"timed_out":False}
env=os.environ.copy(); env.update(base["environment"])
t=time.monotonic()
with log.open("wb") as out:
    p=subprocess.Popen(argv,cwd=repo,env=env,stdout=out,stderr=subprocess.STDOUT,start_new_session=True)
    record["pid"]=p.pid
    print(json.dumps({"started":a.label,"pid":p.pid,"source":record["commit"],"log":str(log)}),flush=True)
    try: code=p.wait(timeout=300)
    except subprocess.TimeoutExpired:
        record["timed_out"]=True
        os.killpg(p.pid,signal.SIGTERM)
        try: code=p.wait(timeout=30)
        except subprocess.TimeoutExpired:
            os.killpg(p.pid,signal.SIGKILL); code=p.wait()
record.update(exit_code=code,elapsed_seconds=time.monotonic()-t,completed_utc=datetime.datetime.now(datetime.timezone.utc).isoformat(),log_sha256=hashlib.sha256(log.read_bytes()).hexdigest())
if a.native:
    xml=repo/"addon/build/gametest-world/gametest-results.xml"
    if xml.exists():
        saved=evidence/(a.label+".xml"); saved.write_bytes(xml.read_bytes())
        record["xml_sha256"]=hashlib.sha256(saved.read_bytes()).hexdigest()
        record["xml_path"]=str(saved)
result.write_text(json.dumps(record,indent=2)+"\n")
print(json.dumps(record,indent=2),flush=True)
print("\n".join(log.read_text(errors="replace").splitlines()[-60:]),flush=True)
raise SystemExit(code if not record["timed_out"] else 124)
