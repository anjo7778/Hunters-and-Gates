"""Read-only native objective observations; never a release qualification or fabricated outcome."""
from pathlib import Path
import subprocess,sys,os,json,hashlib,shutil,datetime,xml.etree.ElementTree as ET
R=Path(__file__).resolve().parents[2];BASE='38c860df285979206fb953d67541f03864ba1b80'
CASE='exceptionalindividualpursuesobservedthreatthroughrealnativecombatandreload'
def main():
 mode=sys.argv[1];assert mode in {'single','workshop','repeated','fuel','fuel-preset-positive','fuel-preset-negative'}
 source=subprocess.check_output(['git','rev-parse','HEAD'],cwd=R,text=True).strip();assert source==os.environ['GITHUB_SHA']
 changed=set(subprocess.check_output(['git','diff','--name-only',BASE,'HEAD'],cwd=R,text=True).splitlines())
 expected={'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyExceptionalObjectiveGameTests.java','.github/workflows/phase4-exceptional-diagnostic.yml','diagnostics/phase4-exceptional/run.py','addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCommerceGameTests.java'};assert changed==expected
 out=R/'test-results/phase4-exceptional'/mode;out.mkdir(parents=True,exist_ok=False)
 expression='nativeworkshopconsumesoneownedcrystalandrecoversfuelwitness' if mode.startswith('fuel-preset-') else CASE if mode=='single' else '^huntersgates:observed_objective_repeat_' if mode=='repeated' else '^huntersgates:observed_fuel_alignment_' if mode=='fuel' else subprocess.check_output([sys.executable,str(R/'tools/verify_phase6_workshop_preflight.py'),'--filter'],cwd=R,text=True).strip()
 command=[str(Path(os.environ['JAVA_HOME'])/'bin/java.exe'),'-Xmx64m','-Xms64m','-classpath','gradle/wrapper/gradle-wrapper.jar','org.gradle.wrapper.GradleWrapperMain','--no-daemon','--max-workers=4','-Dorg.gradle.jvmargs=-Xmx1536m','-PfullPackRuntime=true','-PcityRuntime=true','-PtransportRuntime=true','-PgameTestFilter='+expression,':runGameTestServer']
 record={'schema':1,'scope':'OBSERVATIONAL_DIAGNOSTIC_ONLY','release_acceptance':False,'base_source':BASE,'source':source,'mode':mode,'filter':expression,'changed_paths':sorted(changed),'started_utc':datetime.datetime.now(datetime.timezone.utc).isoformat()};(out/'start.json').write_text(json.dumps(record,indent=2),encoding='utf-8')
 run_env=dict(os.environ)
 if mode.startswith('fuel-preset-'):
  run_env['JAVA_TOOL_OPTIONS']=run_env.get('JAVA_TOOL_OPTIONS','')+' -Dhuntersgates.observeNativeFuelPreSettlement=true'+(' -Dhuntersgates.observeFuelLegacyHoldAssertion=true' if mode.endswith('negative') else '')
  record['controlled_actual_native_settlement']=True;record['legacy_hold_negative']=mode.endswith('negative')
 with (out/'console.log').open('wb') as f:proc=subprocess.run(command,cwd=R/'addon',env=run_env,stdout=f,stderr=subprocess.STDOUT,timeout=1200)
 world=R/'addon/build/gametest-world';report=world/'gametest-results.xml'
 if report.is_file():
  shutil.copy2(report,out/'native.xml');cases=list(ET.parse(report).getroot().iter('testcase'));record['native_cases']=[{'name':c.get('name'),'failures':[f.get('message') for f in c.findall('failure')+c.findall('error')],'skipped':bool(c.findall('skipped'))} for c in cases]
 else:record['native_cases']=[]
 log=world/'logs/latest.log'
 if log.is_file():
  with log.open('rb') as f:f.seek(max(0,log.stat().st_size-4*1024*1024));data=f.read(4*1024*1024)
  sys.path.insert(0,str(R/'tools'));from compatibility import scrub
  (out/'native-bounded.log').write_text(scrub(data.decode('utf-8',errors='replace')),encoding='utf-8')
 raw=(out/'console.log').read_text(encoding='utf-8',errors='replace');record.update(exit_code=proc.returncode,observations=[line for line in raw.splitlines() if 'HG_OBJECTIVE_' in line or 'HG_NATIVE_FUEL_' in line],finished_utc=datetime.datetime.now(datetime.timezone.utc).isoformat(),console_sha256=hashlib.sha256((out/'console.log').read_bytes()).hexdigest());(out/'result.json').write_text(json.dumps(record,indent=2),encoding='utf-8');print(json.dumps(record,indent=2))
 if mode.startswith('fuel-preset-'):assert len(record['native_cases'])==1 and 'nativeworkshopconsumesoneownedcrystalandrecoversfuelwitness' in record['native_cases'][0]['name'].lower()
 elif mode=='single':assert len(record['native_cases'])==1 and CASE in record['native_cases'][0]['name'].lower()
 elif mode=='fuel':assert len(record['native_cases'])==5 and all('observed_fuel_alignment_' in c['name'] for c in record['native_cases'])
 elif mode=='repeated':assert len(record['native_cases'])==8 and all('observed_objective_repeat_' in c['name'] for c in record['native_cases'])
 else:assert len(record['native_cases'])==55
 assert record['observations'],'The actual original combat case produced no diagnostic observations'
 if mode=='fuel-preset-negative':
  failures=record['native_cases'][0]['failures'];assert proc.returncode!=0 and len(failures)==1 and 'surplus remains held' in failures[0] and not record['native_cases'][0]['skipped'],'Expected only the original transient-state assertion to reject the real released state'
  print('EXPECTED_NEGATIVE_CONTROL_REPRODUCED: original held-only assertion rejects actual released native state');return
 raise SystemExit(proc.returncode if proc.returncode else int(any(c['failures'] or c['skipped'] for c in record['native_cases'])))
if __name__=='__main__':main()
