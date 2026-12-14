"""Run isolated Last Judgment components in the actual configured Alpha 2 world.

Historical Job holders are explicit starting fixtures. An original native
encounter, payment, death and return must supply every later qualification.
These components never qualify the first Job or the complete four-trial game.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import uuid

import run_alpha2_monarch_acquisition as original
from run_alpha2_shared_monarch import native_clock
from run_alpha2_native_components import gradle_launcher, validate_report

ROOT=original.ROOT
INVENTORY=Path('tools/alpha2_last_judgment_inventory.json')
METHOD=re.compile(r'@GameTest\([^)]*\)\s+public\s+static\s+void\s+(\w+)\s*\(')
PROFILE_PREFIX='HG_ALPHA2_LAST_JUDGMENT_PROFILE'
PROFILE=re.compile(PROFILE_PREFIX+r' alpha2=(true|false) fresh=(true|false) shared=(\d+) ranged=(\d+) mode=([A-Z_]+) seed=(\d+)')
require=original.require
digest=original.digest


def inventory(root: Path=ROOT) -> tuple[list[str],dict[str,str]]:
    value=json.loads((root/INVENTORY).read_text(encoding='utf-8'))
    require(value['schema']==1 and value['profile']=='alpha2-age-of-monarchs-v1'
            and value['historical_job_starting_records'] is True
            and value['first_job_qualified'] is False and value['four_trial_campaign_qualified'] is False,
            'Native components cannot claim an earned first Job or whole campaign')
    holders=value['native_holders']
    discovered={p.relative_to(root).as_posix() for p in (root/'addon/src/gameTest/java/com/huntersandgates/test').glob('NativeLastJudgment*GameTests.java')}
    discovered.update('addon/src/gameTest/java/com/huntersandgates/test/'+name for name in (
        'NativeRangedAuthorityGameTests.java','NativeRangedManifestationTimingGameTests.java',
        'NativeRangedManifestationBenefitGameTests.java','NativeRangedUtilityGameTests.java'))
    require(set(holders)==discovered,'Every new configured native holder must remain in the inventory')
    hashes={};cases=[]
    for path,selected in sorted(holders.items()):
        require(isinstance(selected,list) and selected and len(selected)==len(set(selected)),'Empty or duplicate native case selection')
        actual=[name.lower() for name in METHOD.findall((root/path).read_text(encoding='utf-8'))]
        require(set(selected)==set(actual) and len(actual)==len(set(actual)),
                'Every original native component must be retained: '+path)
        cases.extend(selected);hashes[path]=digest(root/path)
    require(len(cases)==len(set(cases))==value['required_case_count'],'Native case identities or exact count changed')
    require(all(re.fullmatch(r'[a-z][a-z0-9_]*',name) for name in cases),'Malformed native case identity')
    for path in value['supporting_sources']:
        require(path.startswith(('addon/','tools/','profiles/')) and '..' not in Path(path).parts,
                'Supporting input must be a repository file')
        hashes[path]=digest(root/path)
    require(value['original_sans_inventory']=='docs/alpha2/sans-native-inventory.json'
            and digest(root/value['original_sans_inventory'])==value['original_sans_inventory_sha256'],
            'The existing 46-case Sans inventory cannot be weakened by these additional components')
    hashes[INVENTORY.as_posix()]=digest(root/INVENTORY)
    hashes[original.PROFILE_FILE]=digest(root/original.PROFILE_FILE)
    return sorted(cases),hashes


# GameTestServer skips MinecraftServer's managed wait. With the accelerated
# loop the 1,200 arena ticks can elapse before native entity tracking starts.
# Reuse the shared harness for the entire process, never just a failing phase.
CLOCK_FLAG = "-Palpha2SharedMonarchNativeClock=true"


def observe_runtime(console: str) -> dict:
    return {"original_profile": validate_profile(console), "original_native_clock": native_clock(console)}


def validate_profile(console: str) -> dict:
    require(console.count(PROFILE_PREFIX)==1 and PROFILE.findall(console)==[('true','true','1','1','LIVING_WORLD','9')],
            'Exactly one original configured fresh normal-world Alpha2 observation is required')
    return {'actual_profile':'alpha2-age-of-monarchs-v1','fresh_world':True,'shared_progression_version':1,
            'sans_ranged_version':1,'monarch_mode':'LIVING_WORLD','native_seed':9,
            'historical_job_starting_records':True,'first_job_qualified':False,'four_trial_campaign_qualified':False}


def observe_pending_shutdown(process: subprocess.Popen, output: Path) -> list[dict]:
    """Read only this launcher's Java stacks after the original XML is written.

    A successful XML does not excuse a stuck process. Capture once, preserve
    the original deadline, and let the ordinary final exit checks decide.
    """
    if os.name=='nt' or process.poll() is not None:
        return []
    java_home=os.environ.get('JAVA_HOME')
    jcmd=Path(java_home)/'bin/jcmd' if java_home else None
    if jcmd is None or not jcmd.is_file():
        return []
    observations=[]
    try:
        group=os.getpgid(process.pid)
        candidates=[]
        for entry in Path('/proc').iterdir():
            if not entry.name.isdecimal():
                continue
            try:
                if (entry/'comm').read_text().strip()=='java' and os.getpgid(int(entry.name))==group:
                    candidates.append(int(entry.name))
            except (OSError,ValueError):
                continue
        for pid in sorted(candidates)[:3]:
            if process.poll() is not None or os.getpgid(pid)!=group:
                break
            path=output/f'native-shutdown-{pid}.threads.original.txt'
            result={'pid':pid,'path':path.name}
            try:
                with path.open('xb') as stream:
                    dump=subprocess.run([str(jcmd),str(pid),'Thread.print','-l'],stdout=stream,
                                        stderr=subprocess.STDOUT,timeout=8,check=False)
                result['exit']=dump.returncode
            except (OSError,subprocess.TimeoutExpired) as failure:
                result['failure']=type(failure).__name__
            if path.is_file():
                result['sha256']=digest(path);result['bytes']=path.stat().st_size
            observations.append(result)
    except (OSError,ValueError) as unavailable:
        observations.append({'failure':type(unavailable).__name__})
    return observations


def main() -> int:
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',default=os.environ.get('GITHUB_SHA',''))
    parser.add_argument('--gradle',default='gradlew.bat' if os.name=='nt' else './gradlew')
    parser.add_argument('--timeout',type=int,default=2400)
    args=parser.parse_args()
    require(60<=args.timeout<=3600,'Native process timeout must be bounded')
    source=original.git('rev-parse','HEAD')
    require(re.fullmatch('[a-f0-9]{40}',args.source) is not None and source==args.source,'Exact committed native source is required')
    require(not original.git('status','--porcelain','--untracked-files=all'),'Native evidence requires clean committed source')
    cases,hashes=inventory();build=ROOT/'addon/build'
    require(not build.is_symlink(),'Disposable native build directory must not be linked');build.mkdir(exist_ok=True)
    run=datetime.now(timezone.utc).strftime('%Y%m%dT%H%M%S%fZ')+'-'+uuid.uuid4().hex[:8]
    output=build/'alpha2-last-judgment'/run;output.mkdir(parents=True,exist_ok=False)
    initial_free=original.reserve(build);lock=build/'.alpha2-last-judgment.lock'
    with lock.open('x',encoding='utf-8') as stream:stream.write(run+'\n')
    world=build/'alpha2-last-judgment-world';prior=output/'prior-runtime';owns=False;process=None
    expression='^(?:'+'|'.join(re.escape(name) for name in cases)+')$'
    require(len(expression)<=4096,'Fixed native selection exceeds the original filter budget')
    command=[*gradle_launcher(args.gradle),'--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false',
             '-Palpha1Runtime=true','-Palpha2MonarchAdmissionTests=true','-Palpha2LastJudgmentTests=true',CLOCK_FLAG,
             '-PgameTestFilter='+expression,':verifyPinnedDependencies',':verifyGameTestRuntimeIsolation',':runGameTestServer']
    record={'schema':1,'source_commit':source,'source_tree':original.git('rev-parse','HEAD^{tree}'),'run':run,'status':'failed',
            'source_files':hashes,'required_cases':cases,'command':command,'native_process_exit':None,'initial_free_bytes':initial_free,
            'historical_job_starting_records':True,'first_job_qualified':False,'four_trial_campaign_qualified':False,
            'limitations':['Historical native Job/class/claim/certificate and starting statistics are explicitly supplied.',
                           'No Last Judgment history, private permit, paid action, victory or Authority award is supplied.',
                           'Declared historical starts do not qualify first Job combat, naturally earned complete campaigns, equal-development balance or rendered/ordinary Survival play.']}
    try:
        require(not world.is_symlink(),'Native runtime must not be linked')
        if world.exists():require(world.is_dir(),'Existing native runtime must be a directory');world.rename(prior)
        owns=True;(output/'prepared.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
        print('Running actual Alpha2 Last Judgment ('+str(len(cases))+' exact components): '+str(output),flush=True)
        with (output/'console.original.log').open('xb') as log:
            env=os.environ.copy();env['GITHUB_SHA']=source
            process=subprocess.Popen(command,cwd=ROOT/'addon',env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=os.name!='nt')
            record['native_launcher_pid']=process.pid;deadline=time.monotonic()+args.timeout
            report_seen=None;shutdown_observed=False
            try:
                while process.poll() is None:
                    original.reserve(build);require(time.monotonic()<deadline,'Bounded native process timeout')
                    if (world/'gametest-results.xml').is_file():
                        if report_seen is None:report_seen=time.monotonic()
                        if not shutdown_observed and time.monotonic()-report_seen>=90:
                            shutdown_observed=True
                            record['pending_shutdown_observation']=observe_pending_shutdown(process,output)
                    time.sleep(1)
            finally:original.stop(process,log)
        record['native_process_exit']=process.returncode
        report=world/'gametest-results.xml';require(report.stat().st_size<=4*1024*1024,'Native XML exceeds its read budget')
        record['native']=validate_report(report.read_bytes(),cases,process.returncode)
        record['saved_policy']=original.observe_saved(world,original.PHASES[1])
        console=output/'console.original.log';require(console.stat().st_size<=64*1024*1024,'Native console exceeds its read budget')
        record.update(observe_runtime(console.read_text(encoding='utf-8',errors='replace')))
        require(original.git('rev-parse','HEAD')==source and not original.git('status','--porcelain','--untracked-files=all')
                and inventory()[1]==hashes,'Original native source changed during qualification')
        record['status']='passed'
    except (OSError,ValueError,KeyError,subprocess.SubprocessError) as failure:
        record['failure']=type(failure).__name__+': '+str(failure)
    finally:
        if process is not None:record['native_process_exit']=process.returncode
        if owns and world.exists():world.rename(output/'runtime')
        if prior.exists():prior.rename(world)
        if (output/'console.original.log').is_file():record['console_sha256']=digest(output/'console.original.log')
        lock.unlink();record['final_free_bytes']=shutil.disk_usage(build).free
        (output/'result.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
    print(json.dumps({'status':record['status'],'source':source,'evidence':str(output),'failure':record.get('failure')},indent=2),flush=True)
    return 0 if record['status']=='passed' else 1


if __name__=='__main__':
    try:sys.exit(main())
    except (OSError,ValueError,KeyError) as failure:
        print(str(failure),file=sys.stderr);sys.exit(1)
