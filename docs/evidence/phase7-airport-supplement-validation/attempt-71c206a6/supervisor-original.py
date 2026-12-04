from pathlib import Path
import subprocess, os, signal, time, json, hashlib, zipfile
REPO=Path('/workspace/scratch/a74b51486894/phase7-dossier-guild-fixture-recovery')
OUT=Path('/workspace/scratch/a74b51486894/phase7-ci-193/airport-supplement-71c206a6/partial-native-standalone')
OUT.mkdir(parents=True,exist_ok=False)
SOURCE='71c206a60da3aad9977003b25ad477bd44f8ab1c'
assert subprocess.check_output(['git','-C',str(REPO),'rev-parse','HEAD']).decode().strip()==SOURCE
assert not subprocess.check_output(['git','-C',str(REPO),'diff','--name-only']).strip()
EVIDENCE=REPO/'addon/build/modern-test-world/modern-evidence'
env=os.environ.copy()
env.update(JAVA_HOME='/workspace/scratch/88cd5a588ced/toolchain/jdk-21.0.13.1+2',PATH='/workspace/scratch/88cd5a588ced/toolchain/jdk-21.0.13.1+2/bin:/usr/local/bin:/usr/bin:/bin',GRADLE_USER_HOME='/workspace/scratch/848ad0b8d481/phase7-gradle-cache',GITHUB_SHA=SOURCE,HG_XVFB_DISPLAY='195',LIBGL_ALWAYS_SOFTWARE='1',ALSOFT_DRIVERS='null')
cmd=['python3', '/workspace/scratch/88cd5a588ced/toolchain/x11/run_xvfb.py', '/workspace/scratch/88cd5a588ced/toolchain/jdk-21.0.13.1+2/bin/java', '@/workspace/scratch/a74b51486894/phase7-dossier-guild-fixture-recovery/addon/build/moddev/modernClientSmokeRunClasspath.txt', '@/workspace/scratch/a74b51486894/phase7-dossier-guild-fixture-recovery/addon/build/moddev/modernClientSmokeRunVmArgs.txt', '-Dfml.modFolders=huntersgates%%/workspace/scratch/a74b51486894/phase7-dossier-guild-fixture-recovery/addon/build/classes/java/main:huntersgates%%/workspace/scratch/a74b51486894/phase7-dossier-guild-fixture-recovery/addon/build/resources/main:huntersgates_client_test%%/workspace/scratch/a74b51486894/phase7-dossier-guild-fixture-recovery/addon/build/classes/java/clientTest:huntersgates_client_test%%/workspace/scratch/a74b51486894/phase7-dossier-guild-fixture-recovery/addon/build/resources/clientTest', '-XX:ActiveProcessorCount=4', '-Dfile.encoding=UTF-8', '-Duser.country=', '-Duser.language=en', '-Duser.variant=', 'net.neoforged.devlaunch.Main', '@/workspace/scratch/a74b51486894/phase7-dossier-guild-fixture-recovery/addon/build/moddev/modernClientSmokeRunProgramArgs.txt']
started=time.time(); began=time.monotonic(); owned={}; reason=None; result=None; last_step=None
record={'source_commit':SOURCE,'source_tree':subprocess.check_output(['git','-C',str(REPO),'rev-parse','HEAD^{tree}']).decode().strip(),'command':cmd,'scope':'Intentional partial native capture diagnostic; original full fixture with explicitly approved120-minute outer limit; no full acceptance claim.','diagnostic_process_cap_seconds':1200,'target_capture_names':['airport','airport_exterior_supplement','penthouse'],'game_heap_mib':3072,'game_active_processors':4,'fixture_total_limit_millis':7200000,'extended_budget_applied':True,'started_unix':started}
(OUT/'launch.json').write_text(json.dumps(record,indent=2)+'\n')
def descendants(parent):
    pairs={}
    for q in Path('/proc').glob('[0-9]*/stat'):
        try: pairs[int(q.parent.name)]=int(q.read_text().split(') ',1)[1].split()[1])
        except (OSError,ValueError,IndexError): pass
    found={parent}
    for _ in range(16):
        newer={p for p,pp in pairs.items() if pp in found}
        if newer<=found: break
        found|=newer
    return found
def remember_owned(parent):
    for pid in descendants(parent):
        try: owned.setdefault(pid,Path(f'/proc/{pid}/stat').read_text().split(') ',1)[1].split()[19])
        except (OSError,ValueError,IndexError): pass
def signal_owned(pid, sig):
    try:
        current=Path(f'/proc/{pid}/stat').read_text().split(') ',1)[1].split()[19]
        if owned.get(pid)==current: os.kill(pid,sig)
    except (OSError,ValueError,IndexError): pass
with (OUT/'process-original.log').open('wb') as log:
    child=subprocess.Popen(cmd,cwd=REPO/'addon/build/modern-test-world',env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=True)
    (OUT/'supervisor-child.json').write_text(json.dumps({'supervisor_pid':os.getpid(),'child_pid':child.pid,'process_group':child.pid})+'\n')
    print(json.dumps({'state':'started','child_pid':child.pid,'source':SOURCE,'purpose':'partial airport capture only'}),flush=True)
    while child.poll() is None:
        remember_owned(child.pid)
        if time.monotonic()-began>1200:
            reason='diagnostic_process_cap'; break
        try:
            rp=EVIDENCE/'result.json'
            if rp.stat().st_mtime<started: raise ValueError('stale prior result')
            raw=rp.read_bytes(); result=json.loads(raw)
            if result.get('source_commit')!=SOURCE: raise ValueError('different source')
            if result.get('current_step')!=last_step:
                last_step=result.get('current_step')
                print(json.dumps({'state':'progress','step':last_step,'status':result.get('status'),'captures':len(result.get('screenshots',{}))}),flush=True)
            shots=result.get('screenshots',{})
            if all(name in shots for name in record['target_capture_names']):
                for name in record['target_capture_names']:
                    item=shots[name]; b=(EVIDENCE/item['filename']).read_bytes()
                    assert hashlib.sha256(b).hexdigest()==item['sha256']
                assert shots['airport']['world_frame']<shots['airport_exterior_supplement']['world_frame']<shots['penthouse']['world_frame']
                (OUT/'result-at-stop-original.json').write_bytes(raw)
                reason='target_captures_and_next_ordinary_report'; break
            if result.get('status')=='failed':
                reason='original_fixture_failed'; break
        except (OSError,ValueError,KeyError,AssertionError): pass
        time.sleep(2)
    if reason is not None and child.poll() is None:
        print(json.dumps({'state':'stopping_owned_diagnostic','reason':reason}),flush=True)
        remember_owned(child.pid)
        try: os.killpg(child.pid,signal.SIGTERM)
        except ProcessLookupError: pass
        for pid in set(owned)-{child.pid}:
            signal_owned(pid,signal.SIGTERM)
        try: child.wait(timeout=15)
        except subprocess.TimeoutExpired:
            for pid in owned:
                signal_owned(pid,signal.SIGKILL)
            child.wait(timeout=15)
    else:
        reason=reason or 'process_exited_before_target'
    exit_code=child.wait()
files=[]
if EVIDENCE.is_dir():
    archive=OUT/'original-partial-client-evidence.zip'
    with zipfile.ZipFile(archive,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=6) as z:
        for p in sorted(EVIDENCE.rglob('*')):
            if p.is_file():
                b=p.read_bytes(); rel=p.relative_to(EVIDENCE).as_posix(); z.writestr(rel,b)
                files.append({'file':rel,'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest()})
    data=archive.read_bytes(); record['archive']={'file':archive.name,'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest()}
record.update(stop_reason=reason,process_exit_code=exit_code,elapsed_seconds=time.monotonic()-began,full_normal_accepted=False,original_result_status=None if result is None else result.get('status'),files=files)
log=(OUT/'process-original.log').read_bytes(); record['process_log']={'file':'process-original.log','bytes':len(log),'sha256':hashlib.sha256(log).hexdigest()}
record['tracked_source_unchanged']=not subprocess.check_output(['git','-C',str(REPO),'diff','--name-only']).strip()
(OUT/'receipt.json').write_text(json.dumps(record,indent=2)+'\n')
print(json.dumps({'state':'finished','reason':reason,'exit_code':exit_code,'full_normal_accepted':False,'files':len(files)}),flush=True)
