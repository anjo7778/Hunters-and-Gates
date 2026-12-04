from pathlib import Path
import subprocess,os,sys,json,hashlib,datetime,xml.etree.ElementTree as ET
R=Path(__file__).resolve().parents[2];BASE='38c860df285979206fb953d67541f03864ba1b80';CASE='nativetankerusespaidwornxgradebattleaxewithoutrankgrant'
def retain_weapon_funds(source, destination, repeated=False):
    limits = {"scan_bytes": 128 * 1024 * 1024, "line_bytes": 32768,
              "retained_bytes": 256 * 1024, "retained_lines": 64}
    if repeated:limits.update(retained_bytes=1024*1024,retained_lines=256)
    report = {"source": str(source), "source_present": source.is_file(),
              "limits": limits, "source_bytes": 0, "scanned_bytes": 0,
              "matched_lines": 0, "retained_lines": 0, "retained_bytes": 0,
              "oversized_matches_dropped": 0, "capacity_matches_dropped": 0,
              "partial_line_dropped": False, "scan_limit_reached": False}
    if not source.is_file():
        return report
    report["source_bytes"] = source.stat().st_size
    retained = []
    with source.open("rb") as stream:
        while report["scanned_bytes"] < min(report["source_bytes"], limits["scan_bytes"]):
            size = min(limits["line_bytes"] + 1, limits["scan_bytes"] - report["scanned_bytes"])
            line = stream.readline(size)
            if not line:
                break
            report["scanned_bytes"] += len(line)
            matched = b"HG_NATIVE_WEAPON_FUNDS " in line or b"HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE " in line
            oversized = len(line) > limits["line_bytes"]
            complete = line.endswith(b"\n") or report["scanned_bytes"] >= report["source_bytes"]
            while not complete and report["scanned_bytes"] < limits["scan_bytes"]:
                size = min(limits["line_bytes"] + 1, limits["scan_bytes"] - report["scanned_bytes"])
                rest = stream.readline(size)
                if not rest:
                    complete = True
                    break
                oversized = True
                report["scanned_bytes"] += len(rest)
                complete = rest.endswith(b"\n") or report["scanned_bytes"] >= report["source_bytes"]
            if not complete:
                report["partial_line_dropped"] = True
                break
            if not matched:
                continue
            report["matched_lines"] += 1
            if oversized:
                report["oversized_matches_dropped"] += 1
            elif (report["retained_lines"] >= limits["retained_lines"]
                  or report["retained_bytes"] + len(line) > limits["retained_bytes"]):
                report["capacity_matches_dropped"] += 1
            else:
                retained.append(line)
                report["retained_lines"] += 1
                report["retained_bytes"] += len(line)
    report["scan_limit_reached"] = report["scanned_bytes"] < report["source_bytes"]
    if retained:
        destination.write_bytes(b"".join(retained))
    return report

def main():
 mode=sys.argv[1];assert mode in {'focused','full','repeated'};head=subprocess.check_output(['git','rev-parse','HEAD'],cwd=R,text=True).strip();assert head==os.environ['GITHUB_SHA']
 allowed={'addon/src/gameTest/java/com/huntersandgates/test/NativeWeaponFundsObservation.java','addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyExpandedWeaponGameTests.java','.github/workflows/phase4-weapon-funds-observation.yml','diagnostics/phase4-weapon-funds/run.py'}
 assert set(subprocess.check_output(['git','diff','--name-only',BASE,'HEAD'],cwd=R,text=True).splitlines())==allowed
 out=R/'test-results/weapon-funds-observation'/mode;out.mkdir(parents=True,exist_ok=False);world=R/'addon/build/gametest-world'
 if world.exists():
  assert mode in {'full','repeated'} and (out.parent/'focused/result.json').is_file();dest=R/('addon/build/weapon-focused-before-'+mode+'-world-preserved');assert dest.resolve().parent==(R/'addon/build').resolve() and not dest.exists() and world.resolve().parent==(R/'addon/build').resolve() and not world.is_symlink() and not world.is_junction();world.rename(dest)
 java=Path(os.environ['JAVA_HOME'])/'bin/java.exe';command=[str(java),'-Xmx64m','-classpath','gradle/wrapper/gradle-wrapper.jar','org.gradle.wrapper.GradleWrapperMain','--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true','-PcityRuntime=true','-PtransportRuntime=true']
 if mode=='focused':command+=['-PgameTestFilter='+CASE]
 elif mode=='repeated':command+=['-PgameTestFilter=^huntersgates:observed_xaxe_repeat_']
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
   cases=list(ET.parse(report).getroot().iter('testcase'));record['test_count']=len(cases);record['failures']=[{'name':c.get('name'),'messages':[f.get('message') for f in c.findall('failure')+c.findall('error')]} for c in cases if c.findall('failure') or c.findall('error')];record['skips']=sum(bool(c.findall('skipped')) for c in cases);record['expected_test_count']=1 if mode=='focused' else 8 if mode=='repeated' else 1119;record['native_pass']=len(cases)==record['expected_test_count'] and not record['failures'] and record['skips']==0
   if mode=='focused':assert len(cases)==1 and CASE in cases[0].get('name','').lower()
  record['funds_retention']=retain_weapon_funds(world/'logs/latest.log',out/'native-weapon-funds.log',mode=='repeated')
 record.update(exit_code=proc.returncode,finished_utc=datetime.datetime.now(datetime.timezone.utc).isoformat());(out/'result.json').write_text(json.dumps(record,indent=2),encoding='utf-8');print(json.dumps(record,indent=2));raise SystemExit(proc.returncode if proc.returncode else int(not record.get('native_pass',False)))
if __name__=='__main__':main()
