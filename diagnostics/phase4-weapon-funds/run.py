from pathlib import Path
import subprocess,os,sys,json,hashlib,datetime,xml.etree.ElementTree as ET
R=Path(__file__).resolve().parents[2];BASE='38c860df285979206fb953d67541f03864ba1b80';CASE='nativetankerusespaidwornxgradebattleaxewithoutrankgrant'
def main():
 mode=sys.argv[1];assert mode in {'focused','full'};head=subprocess.check_output(['git','rev-parse','HEAD'],cwd=R,text=True).strip();assert head==os.environ['GITHUB_SHA']
 allowed={'addon/src/gameTest/java/com/huntersandgates/test/NativeWeaponFundsObservation.java','addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyExpandedWeaponGameTests.java','.github/workflows/phase4-weapon-funds-observation.yml','diagnostics/phase4-weapon-funds/run.py'}
 assert set(subprocess.check_output(['git','diff','--name-only',BASE,'HEAD'],cwd=R,text=True).splitlines())==allowed
 out=R/'test-results/weapon-funds-observation'/mode;out.mkdir(parents=True,exist_ok=False);world=R/'addon/build/gametest-world'
 if world.exists():
  assert mode=='full' and (out.parent/'focused/result.json').is_file();dest=R/'addon/build/weapon-focused-world-preserved';assert not dest.exists() and world.resolve().parent==(R/'addon/build').resolve() and not world.is_symlink() and not world.is_junction();world.rename(dest)
 java=Path(os.environ['JAVA_HOME'])/'bin/java.exe';command=[str(java),'-Xmx64m','-classpath','gradle/wrapper/gradle-wrapper.jar','org.gradle.wrapper.GradleWrapperMain','--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true','-PcityRuntime=true','-PtransportRuntime=true']
 if mode=='focused':command+=['-PgameTestFilter='+CASE]
 command+=[':runGameTestServer'];record={'schema':1,'source':head,'mode':mode,'release_acceptance':False,'assertions_and_native_payments_unchanged':True,'started_utc':datetime.datetime.now(datetime.timezone.utc).isoformat()}
 raw=R/('diagnostic-weapon-'+mode+'.log')
 with raw.open('wb') as f:proc=subprocess.run(command,cwd=R/'addon',stdout=f,stderr=subprocess.STDOUT,timeout=1200)
 sys.path.insert(0,str(R/'tools'));from compatibility import scrub
 with raw.open('rb') as f:f.seek(max(0,raw.stat().st_size-4*1024*1024));data=f.read(4*1024*1024)
 (out/'console-bounded-scrubbed.log').write_text(scrub(data.decode('utf-8',errors='replace')),encoding='utf-8');record['console_original_bytes']=raw.stat().st_size
 if world.is_dir():
  for p in world.iterdir():
   if p.is_file() and p.suffix in {'.xml','.json','.marker'} and p.stat().st_size<=8*1024*1024:(out/p.name).write_bytes(p.read_bytes())
  report=world/'gametest-results.xml'
  if report.is_file():
   cases=list(ET.parse(report).getroot().iter('testcase'));record['test_count']=len(cases);record['failures']=[{'name':c.get('name'),'messages':[f.get('message') for f in c.findall('failure')+c.findall('error')]} for c in cases if c.findall('failure') or c.findall('error')];record['skips']=sum(bool(c.findall('skipped')) for c in cases)
   if mode=='focused':assert len(cases)==1 and CASE in cases[0].get('name','').lower()
  log=world/'logs/latest.log'
  if log.is_file():
   matches=[]
   with log.open('rb') as f:
    for line in f:
     if b'HG_NATIVE_WEAPON_FUNDS ' in line and len(line)<=32768 and len(matches)<64:matches.append(scrub(line.decode('utf-8',errors='replace')))
   text=''.join(matches);assert len(text.encode('utf-8'))<=262144;(out/'native-weapon-funds.log').write_text(text,encoding='utf-8');record['retained_observations']=len(matches)
 record.update(exit_code=proc.returncode,finished_utc=datetime.datetime.now(datetime.timezone.utc).isoformat());(out/'result.json').write_text(json.dumps(record,indent=2),encoding='utf-8');print(json.dumps(record,indent=2));raise SystemExit(proc.returncode)
if __name__=='__main__':main()
