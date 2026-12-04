from pathlib import Path
import datetime, gzip, hashlib, json, os, shutil, subprocess, sys, time
BASE=Path('/workspace/scratch/72d8675a9424')
REPO=BASE/'phase7'
PROOF=BASE/'phase7-fixture-ordering-proof'
name=sys.argv[1]
settings={
 'fuel-negative': (True, ':runGameTestServer', '^nativeWorkshopSettledFuelSecondCallerKeepsOriginalSurplusHeld$'),
 'native-fixed': (True, ':runGameTestServer', '^(nativeWorkshopConsumesOneOwnedCrystalAndRecoversFuelWitness|nativeWorkshopSettledFuelSecondCallerKeepsOriginalSurplusHeld|originalLivingBodySurvivesOtherTicketOwnersUntilEveryOwnerReleases|acquisitionTicketBudgetRejectsSeventeenthAndClosedOwnersWithoutGlobalFlags)$'),
 'npc-ordinary': (False, ':runNpcAegisAcquisitionGameTest', None)}
modern,task,selector=settings['native-fixed' if name=='native-fixed-retry1' else name]
out=PROOF/name
out.mkdir()
source=REPO/'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCommerceGameTests.java'
fixed=(BASE/'phase7-workshop-fuel-proof/NativeSocietyCommerceGameTests.fixed.java').read_bytes()
assert source.read_bytes()==fixed, 'Current frozen fuel source differs'
if name=='fuel-negative':
 variant=(BASE/'phase7-workshop-fuel-proof/NativeSocietyCommerceGameTests.unconditional-second-caller.java').read_bytes()
 assert hashlib.sha256(variant).hexdigest()=='aa654b95303fc629b808bb2dee526786c218574d89493ac9389860e809833e47'
 source.write_bytes(variant)
world=REPO/'addon/build'/('gametest-npc-aegis-acquisition' if name=='npc-ordinary' else 'gametest-world')
if world.exists(): shutil.move(str(world),out/'prior-disposable-world')
args=['timeout','--signal=TERM','--kill-after=30s','20m','bash',
'/workspace/scratch/1b79c3526799/toolchain/gradle-9.2.1/bin/gradle','--no-daemon','--offline','--max-workers=2',
'-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false',
'-I',str(BASE/'runtime-maven/verified-neoforge.init.gradle'),'-I',str(BASE/'runtime-maven/verified-junit.init.gradle'),
'-PfullPackRuntime=true','-PcityRuntime='+str(modern).lower(),'-PtransportRuntime='+str(modern).lower()]
if selector: args+=['-PgameTestFilter='+selector]
args+=[task]
env=os.environ.copy();env.update(JAVA_HOME='/workspace/scratch/1b79c3526799/toolchain/jdk-21.0.13.1+2',GRADLE_USER_HOME=str(BASE/'phase7-gradle'),GITHUB_SHA='333af9fc5f147b9323441d98324437d46d007d69')
source_names=['NativeSocietyCommerceGameTests','NativeSocietyGodAcquisitionGameTests','NativeSocietyNpcAegisAcquisitionGameTests','NativeSocietyAcquisitionTicketGameTests']
hashes={}
for stem in source_names:
 p=source.parent/(stem+'.java');data=p.read_bytes();hashes[str(p.relative_to(REPO))]=hashlib.sha256(data).hexdigest()
 if stem=='NativeSocietyCommerceGameTests': (out/'actual-commerce-source.java.gz').write_bytes(gzip.compress(data,mtime=0))
record={'schema':1,'status':'running','scope':'Focused diagnostic only; not final combined-source acceptance','source_base':env['GITHUB_SHA'],'source_files':hashes,'command':args,'runtime_profile':'full-modern' if modern else 'ordinary-no-cities-no-transport','started_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'selector':selector}
(out/'launch.json').write_text(json.dumps(record,indent=2)+'\n')
print('Starting',name, 'with exact source hashes; log',out/'native.log',flush=True)
started=time.monotonic()
code=None
try:
 with (out/'native.log').open('wb') as log:
  process=subprocess.Popen(args,cwd=REPO/'addon',env=env,stdout=log,stderr=subprocess.STDOUT)
  code=process.wait()
finally:
 record.update(status='completed',process_exit=code,elapsed_seconds=time.monotonic()-started,finished_utc=datetime.datetime.now(datetime.timezone.utc).isoformat())
 classes={}
 profile='pack-cities-transport-society-no-tacz' if modern else 'pack-no-cities-no-transport-society-no-tacz'
 classroot=REPO/'addon/build/classes/java'/('gameTest-'+profile)
 for stem in source_names:
  for p in classroot.rglob(stem+'*.class'):
   classes[str(p.relative_to(REPO))]=hashlib.sha256(p.read_bytes()).hexdigest()
 record['compiled_files']=classes
 (out/'launch.json').write_text(json.dumps(record,indent=2)+'\n')
 for filename in ('gametest-results.xml','native-workshop-fuel-diagnostic.json','native-boss-spawn-diagnostic.json','native-client-protocol-diagnostic.json','npc-aegis-acquisition-evidence.json','npc-aegis-acquisition-source.json','fresh-world.marker'):
  p=world/filename
  if p.is_file(): shutil.copy2(p,out/filename)
 if name=='fuel-negative':
  source.write_bytes(fixed)
  assert hashlib.sha256(source.read_bytes()).hexdigest()=='faf0312c75fe4dc9deb4570ddfc1e9f91b8f054dbd7fe71c55b4b2f3aafd7d7b'
  print('Restored exact frozen corrected fuel source.',flush=True)
print('Finished',name,'exit',code,'elapsed',round(time.monotonic()-started,3),flush=True)
sys.exit(code if code is not None else 1)
