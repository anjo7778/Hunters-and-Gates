"""Bounded isolated native timber after diagnostic; never a full acceptance substitute."""
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path
import gzip
import hashlib
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'addon/build/native-timber-movement-diagnostic'
CASES=[
    'originalCollectorWalksChopsAndListsFiniteOriginalOak',
    'postHarvestCallbackSetupKeepsBusyNavigationDenialAndIsolatesNativeControls',
    'originalIdleStrollCannotReplaceValidTimberChop',
    'originalTacticalCombatKeepsItsReplacementPathWhenTimberStops',
]
FILTER='^(?:'+'|'.join(CASES)+')$'
EXPECTED_MODS={
    'curios':'9.5.1+1.21.1','epicfight':'21.17.3.1','epicparcool':'21.0.0',
    'geckolib':'4.9.5','hunter_society':'0.17.0.14','huntersgates':'0.6.0-alpha.1',
    'huntersgates_test':'0.6.0-alpha.1','lostcities':'1.21-8.4.8','minecraft':'1.21.1',
    'neoforge':'21.1.259','parcool':'3.4.3.3','playeranimator':'2.0.4+1.21.1',
    'slrdungeons':'0.34.1-beta','slrforge':'1.0.0','sls':'1.2.0',
    'sololeveling':'1.3.3','wom':'2.0.178',
}
SOURCE_PATHS=[
    '.github/workflows/phase7-native-timber-movement-diagnostic.yml',
    '.github/workflows/city-client.yml','tools/phase7_native_timber_movement_diagnostic.py',
    'tools/fetch_addon_dependencies.py','tools/packlib.py','pack.lock.json',
    'addon/build.gradle','addon/settings.gradle','addon/gradle.properties','addon/dependencies.lock.json',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyTimberGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyTimberMovementGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCityLifeGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/HuntersGatesTestMod.java',
    'addon/src/gameTest/java/com/huntersandgates/test/mixin/DiagnosticGameTestFilterMixin.java',
    'addon/src/gameTest/resources/huntersgates.game_test.diagnostic.mixins.json',
    'addon/src/gameTest/resources/META-INF/neoforge.mods.toml',
    'addon/src/main/java/com/huntersandgates/citylife/TimberEvents.java',
    'addon/src/main/java/com/huntersandgates/society/commerce/TimberService.java',
    'addon/src/main/java/com/huntersandgates/society/mixin/TimberIdleStrollMixin.java',
    'addon/src/main/java/com/huntersandgates/society/commerce/TimberState.java',
    'addon/src/main/java/com/huntersandgates/society/commerce/CommerceState.java',
    'addon/src/main/java/com/huntersandgates/society/commerce/CommerceService.java',
    'addon/src/main/java/com/huntersandgates/society/SocietyServices.java',
    'addon/src/main/java/com/huntersandgates/society/SocietyServicesCarrier.java',
    'addon/src/main/java/com/huntersandgates/society/mixin/ForgeMovementGoalMixin.java',
    'addon/src/main/resources/huntersgates.society.mixins.json',
    'addon/src/main/resources/META-INF/neoforge.mods.toml',
]

def stamp():return datetime.now(timezone.utc).isoformat()
def sha(raw):return hashlib.sha256(raw).hexdigest()
def save(name,value):
    path=OUT/name;path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(value,indent=2)+'\n')
def load(name):return json.loads((OUT/name).read_text())
def record(path):
    raw=path.read_bytes()
    return {'path':path.relative_to(OUT).as_posix(),'bytes':len(raw),'sha256':sha(raw)}
def git(*args):return subprocess.check_output(['git',*args],cwd=ROOT,text=True).strip()

def prepare():
    OUT.mkdir(parents=True,exist_ok=True)
    head=git('rev-parse','HEAD');assert head==os.environ['GITHUB_SHA']
    subprocess.run(['git','diff','--exit-code','HEAD'],cwd=ROOT,check=True)
    files=[]
    for name in SOURCE_PATHS:
        source=ROOT/name;target=OUT/'source'/name
        raw=source.read_bytes();target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(raw)
        files.append({'path':name,'bytes':len(raw),'sha256':sha(raw)})
    save('source.json',{'schema':1,'diagnostic_only':True,'full_acceptance':False,
        'source_commit':head,'source_tree':git('rev-parse','HEAD^{tree}'),
        'run_id':os.environ['GITHUB_RUN_ID'],'run_attempt':os.environ['GITHUB_RUN_ATTEMPT'],
        'ref':os.environ['GITHUB_REF'],'files':files})
    save('selection.json',{'cases':CASES,'filter':FILTER,'selected':4,'registered':717,
        'runtime':'Original fullPackRuntime=true/cityRuntime=true; transport absent',
        'expected_mods':EXPECTED_MODS,'baseline_property':{'huntersgates.timberMovementBaseline':'false'},
        'game_test_timeout_ticks':1000,'original_work_guard_ticks':950,'original_replay_ticks':100,
        'process_minutes':20,'job_minutes':30,'full_acceptance':False,
        'scope':'After the narrow idle-start guard: two original complete timber cases plus controlled idle-stroll and combat-preemption cases; no historical-cause claim.'})
    init=OUT/'diagnostic-init.gradle'
    init.write_text('''import groovy.json.JsonOutput
allprojects {
    tasks.withType(JavaExec).configureEach {
        if (name == 'runGameTestServer') {
            systemProperty 'huntersgates.timberMovementBaseline', 'false'
            doFirst {
                def record = [executable: javaLauncher.get().executablePath.asFile.toString(),
                    workingDirectory: gameDirectory.get().asFile.toString(), allJvmArgs: allJvmArgs,
                    mainClass: mainClass.orNull, mainModule: mainModule.orNull,
                    classpath: (classpath.files + classpathProvider.files).collect { it.toString() },
                    args: args, argumentProviders: argumentProviders.collect { it.asArguments().toList() }]
                def output = new File(project.projectDir, 'build/native-timber-movement-diagnostic/native-java-launch.json')
                output.parentFile.mkdirs()
                output.text = JsonOutput.prettyPrint(JsonOutput.toJson(record)) + '\\n'
            }
        }
    }
}
''')
    command=['./gradlew','--no-daemon','-I',str(init),'-PfullPackRuntime=true','-PcityRuntime=true',
        '-PgameTestFilter='+FILTER,'runGameTestServer']
    save('command.json',{'source_commit':head,'working_directory':'addon','argv':command,
        'runtime_defaults':'Original heap, processor and worker defaults; no native clock or retry adjustment.'})
    print(json.dumps({'source':head,'tree':git('rev-parse','HEAD^{tree}'),'files':len(files),'selection':CASES}))

def run():
    command=load('command.json');assert command['source_commit']==os.environ['GITHUB_SHA']==git('rev-parse','HEAD')
    started=stamp();timer=time.monotonic();timed_out=False
    with (OUT/'native-stdout.log').open('wb') as stream:
        process=subprocess.Popen(command['argv'],cwd=ROOT/command['working_directory'],
            stdout=stream,stderr=subprocess.STDOUT,start_new_session=True)
        try:code=process.wait(timeout=20*60)
        except subprocess.TimeoutExpired:
            timed_out=True;os.killpg(process.pid,signal.SIGTERM)
            try:process.wait(timeout=30)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid,signal.SIGKILL);process.wait()
            code=124
    save('native-exit.json',{'source_commit':command['source_commit'],'started_utc':started,'finished_utc':stamp(),
        'elapsed_seconds':time.monotonic()-timer,'returncode':code,'timed_out':timed_out,
        'process_limit_seconds':1200,'termination_grace_seconds':30,'diagnostic_only':True,'full_acceptance':False})
    print('\n'.join((OUT/'native-stdout.log').read_text(errors='replace').splitlines()[-100:]))
    return code if code>=0 else 128-code

def collect():
    OUT.mkdir(parents=True,exist_ok=True);errors=[];copies=[];logs=[]
    source=load('source.json') if (OUT/'source.json').is_file() else {}
    if source.get('source_commit')!=os.environ['GITHUB_SHA'] or git('rev-parse','HEAD')!=os.environ['GITHUB_SHA']:
        errors.append('Missing or inconsistent source binding')
    for item in source.get('files',[]):
        original=ROOT/item['path'];frozen=OUT/'source'/item['path']
        if not frozen.is_file() or frozen.read_bytes()!=original.read_bytes() or sha(frozen.read_bytes())!=item['sha256']:
            errors.append('Frozen source differs: '+item['path'])
    candidates=[(ROOT/'addon/build/gametest-world/gametest-results.xml','native.xml'),
                (ROOT/'addon/build/gametest-world/gametest-results.partial.xml','native.partial.xml')]
    candidates += [(p,p.name) for p in (ROOT/'addon/build/moddev').glob('gameTestServer*') if p.is_file()]
    for path,name in candidates:
        if path.is_file():
            target=OUT/name;shutil.copyfile(path,target);copies.append(record(target))
    for path,name in [(OUT/'native-stdout.log','native-stdout.log.gz'),
        (ROOT/'addon/build/gametest-world/logs/latest.log','native-latest.log.gz'),
        (ROOT/'addon/build/gametest-world/logs/debug.log','native-debug.log.gz')]:
        if path.is_file():
            raw=path.read_bytes();target=OUT/name;target.write_bytes(gzip.compress(raw,compresslevel=6,mtime=0))
            assert gzip.decompress(target.read_bytes())==raw
            logs.append({'source':path.relative_to(ROOT).as_posix(),'original_bytes':len(raw),
                'original_sha256':sha(raw),'archive':record(target)})
    save('originals.json',{'logs':logs,'copies':copies})
    cases=[];xml=OUT/'native.xml'
    if xml.is_file():
        try:
            root=ET.parse(xml).getroot()
            for case in root.iter('testcase'):
                cases.append({'classname':case.get('classname'),'name':case.get('name'),'time':case.get('time'),
                    'issues':[{'kind':tag,'attributes':node.attrib,'text':node.text}
                        for tag in ('failure','error','skipped') for node in case.iter(tag)]})
            if Counter(row['name'] for row in cases)!=Counter(n.lower() for n in CASES):errors.append('Native testcase names differ')
            if any(row['classname']!='huntersgates:empty' for row in cases):errors.append('Native testcase template differs')
            if len({(r['classname'],r['name']) for r in cases})!=4:errors.append('Native testcase count/uniqueness differs')
            for suite in root.iter():
                if suite.tag in ('testsuite','testsuites'):
                    for tag,key in [('testcase','tests'),('failure','failures'),('error','errors'),('skipped','skipped')]:
                        if key in suite.attrib and int(suite.get(key))!=len(list(suite.iter(tag))):errors.append('XML declared count differs: '+key)
        except (ET.ParseError,ValueError) as failure:errors.append('Invalid complete native XML: '+str(failure))
    else:errors.append('No complete original native XML')
    latest=OUT/'native-latest.log.gz';actual_mods=[];selections=[];observations=[];completions=[]
    if latest.is_file():
        text=gzip.decompress(latest.read_bytes()).decode('utf-8');blocks=[];current=None
        for line in text.splitlines():
            if 'Mod List:' in line:
                if current:blocks.append(current)
                current=[];continue
            if current is not None:
                match=re.search(r'\t\t(.+)\s+([^\s]+)\s+\(([a-z0-9_.-]+)\)\s*$',line)
                if match:current.append({'id':match[3],'version':match[2]});continue
                if not line.strip() or 'Name Version (Mod Id)' in line:continue
                if current:blocks.append(current)
                current=None
        if current:blocks.append(current)
        if len(blocks)==1:actual_mods=blocks[0]
        else:errors.append('Expected one actual native mod list')
        if len(actual_mods)!=17 or {m['id']:m['version'] for m in actual_mods}!=EXPECTED_MODS:errors.append('Actual native runtime differs')
        selections=[{'selected':int(a),'registered':int(b),'expression':c} for a,b,c in re.findall(
            r'HG_DIAGNOSTIC_ONLY: (\d+) of (\d+) native tests selected by (.*?); this is not a full acceptance run',text)]
        if not selections or any(x!={'selected':4,'registered':717,'expression':FILTER} for x in selections):errors.append('Exact native selection witness differs')
        completions=[int(n) for n in re.findall(r'(\d+) GAME TESTS COMPLETE',text)]
        if completions!=[4]:errors.append('Original native completion count differs')
        for line in text.splitlines():
            marker='HG_TIMBER_MOVEMENT_OBSERVATION '
            if marker in line:
                try:observations.append(json.loads(line.split(marker,1)[1]))
                except json.JSONDecodeError:errors.append('Invalid movement observation JSON')
        if len(observations)>256:errors.append('Movement observation bounds exceeded')
    else:errors.append('No original native server log')
    launch=load('native-java-launch.json') if (OUT/'native-java-launch.json').is_file() else {}
    if '-Dhuntersgates.timberMovementBaseline=false' not in launch.get('allJvmArgs',[]):errors.append('Native after-mode system property not authenticated')
    exit_record=load('native-exit.json') if (OUT/'native-exit.json').is_file() else None
    if exit_record is None:errors.append('No original native process exit')
    failing=[c for c in cases if c['issues']]
    result={'schema':1,'recorded_utc':stamp(),'source_commit':os.environ['GITHUB_SHA'],
        'diagnostic_only':True,'full_acceptance':False,'native_process':exit_record,
        'integrity_errors':errors,'integrity_passed':not errors,'all_native_cases_passed':bool(cases) and not failing and not errors and exit_record is not None and exit_record['returncode']==0,
        'native_cases':cases,'nonpassing_cases':failing,'actual_mods':actual_mods,'selection_witnesses':selections,
        'completion_counts':completions,'movement_observations':observations,
        'independent_semantic_review_required':True,
        'scope':'Original after-run evidence for the narrow idle-start guard. Missing stimulus and unrelated failure remain distinct from demonstrated protection; actual native outcomes require independent semantic review and never establish full acceptance or the historical city failure cause.'}
    save('result.json',result)
    if (OUT/'native-stdout.log').is_file():
        # The complete byte-for-byte log is retained in its authenticated gzip.
        (OUT/'native-stdout.log').unlink()
    inventory=[record(p) for p in sorted(OUT.rglob('*')) if p.is_file() and p.name!='checksums.json']
    save('checksums.json',{'files':inventory})
    print(json.dumps({'integrity_passed':not errors,'native_cases':len(cases),'native_failures':len(failing),
        'observations':len(observations),'errors':errors,'full_acceptance':False}))
    return 0 if not errors else 1

if __name__=='__main__':
    if len(sys.argv)!=2 or sys.argv[1] not in ('prepare','run','collect'):raise SystemExit('Use prepare, run or collect')
    raise SystemExit({'prepare':prepare,'run':run,'collect':collect}[sys.argv[1]]() or 0)
