from pathlib import Path
import hashlib,json,shutil,subprocess,sys
root=Path(__file__).resolve().parent.parent
prefix=sys.argv[1];prepare=prefix+'-prepare';verify=prefix+'-verify'
native=root/'addon/build/gametest-world'
source=subprocess.check_output(['git','rev-parse','HEAD'],cwd=root,text=True,encoding='utf8').strip()
result=subprocess.run([sys.executable,str(root/'work/run_fresh_solo.py'),prepare,'monarch_solo_recovery_prepare','-PmonarchSoloRecoveryPhase=prepare'],cwd=root)
out=root/'work'/prepare;log=(out/'gradle.log').read_text(encoding='utf8',errors='replace')
assert result.returncode==1 and 'non-zero exit value 64' in log,'The actual opt-in native halt must be observed, never fabricated as a passing test'
metadata=json.loads((native/'monarch-solo-recovery-prepared.json').read_text(encoding='utf8'))
assert metadata['source']==source and metadata['expected_process_exit']==64
def capture(stage,phase):
    destination=root/'work'/stage/'actual-native-save';destination.mkdir(exist_ok=False);files=[]
    paths=list((native/'world/data').glob('*.dat'))+list((native/'world/dimensions/huntersgates/monarch_trials/entities').glob('*.mca'))
    for path in paths:
        relative=path.relative_to(native);target=destination/relative;target.parent.mkdir(parents=True,exist_ok=True)
        raw=path.read_bytes();target.write_bytes(raw);assert target.read_bytes()==raw
        files.append(dict(path=relative.as_posix(),bytes=len(raw),sha256=hashlib.sha256(raw).hexdigest()))
    for name in ('monarch-solo-recovery-prepared.json','monarch-solo-recovery-verified.json'):
        if (native/name).exists():shutil.copyfile(native/name,destination/name)
    (destination/'capture.json').write_text(json.dumps(dict(source=source,phase=phase,files=files),indent=2)+'\n',encoding='utf8')
capture(prepare,'actual abrupt native process exit 64; not a passing GameTest')
launch=json.loads((out/'launch.json').read_text(encoding='utf8'));launch['expected_native_abrupt_exit']=64
launch['scope']='actual interrupted disposable process; intentionally no passed GameTest XML'
(out/'launch.json').write_text(json.dumps(launch,indent=2)+'\n',encoding='utf8')
subprocess.run([sys.executable,str(root/'work/run_stage.py'),verify,':runGameTestServer','-PgameTestFilter=monarch_solo_recovery_verify','-PmonarchSoloRecoveryPhase=verify'],cwd=root,check=True)
capture(verify,'new JVM, same actual native save, native recovery assertions')
print('Verified actual separate-process recovery; native case also asserts saved voluntary disclosure and a fresh uncontaminated trial')
