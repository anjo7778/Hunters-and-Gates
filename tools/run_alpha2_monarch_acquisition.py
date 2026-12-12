"""Native Monarch admission components and a real configured closed Alpha 2 startup.

The seven release entries stay closed. Controlled prerequisites and historical
holders are disclosed; neither phase is an earned campaign or release pass.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import time
import tomllib
import uuid

from run_alpha2_native_components import gradle_launcher, validate_report
from verify_native_parking_commission import read_nbt, tag

ROOT=Path(__file__).resolve().parents[1]
INVENTORY=Path('tools/alpha2_monarch_native_inventory.json')
BASELINE='56dcd6971abe9fc5158f84c2eda1604c5c197610'
COMPONENT='addon/src/gameTest/java/com/huntersandgates/test/Alpha2NativeMonarchClaimsGameTests.java'
CONTRIBUTED='addon/src/gameTest/java/com/huntersandgates/test/MonarchVesselSelectionGameTests.java'
JUDGMENT='addon/src/gameTest/java/com/huntersandgates/test/Alpha2JudgmentAdmissionGameTests.java'
CONFIGURED='addon/src/gameTest/java/com/huntersandgates/test/Alpha2ConfiguredMonarchAdmissionGameTests.java'
PROFILE_FILE='profiles/alpha2-age-of-monarchs/overrides/config/huntersgates-release.toml'
BOOTSTRAP_SOURCES=(
    'addon/src/gameTest/java/com/huntersandgates/test/mixin/Alpha2MonarchAdmissionWorldMixin.java',
    'addon/src/gameTest/resources/huntersgates.game_test.diagnostic.mixins.json',
    'addon/src/gameTest/resources/META-INF/neoforge.mods.toml',
    'addon/build.gradle',
)
METHOD=re.compile(r'@GameTest\([^)]*\)\s+public\s+static\s+void\s+(\w+)\s*\(')
GENERATED=re.compile(r'new TestFunction\("[^\"]+","([^\"]+)"')
PROFILE=re.compile(r'HG_ALPHA2_MONARCH_ADMISSION_PROFILE alpha2=(true|false) fresh=(true|false) shared=(\d+) ranged=(\d+) mode=([A-Z_]+)')
PHASES=('legacy-components','configured-alpha2')
MINIMUM_FREE=4*1024**3


def require(value: bool,message: str) -> None:
    if not value:raise ValueError(message)


def digest(path: Path) -> str:
    require(path.is_file() and not path.is_symlink(),'Missing or linked original input: '+str(path))
    with path.open('rb') as stream:return hashlib.file_digest(stream,'sha256').hexdigest()


def inventory(root: Path=ROOT) -> tuple[dict[str,list[str]],dict[str,str]]:
    value=json.loads((root/INVENTORY).read_text(encoding='utf-8'))
    require(value['schema']==1 and value['baseline_source']==BASELINE
            and value['earned_campaign_qualified'] is False and value['seven_route_release_admission_open'] is False,
            'Closed acquisition inventory identity changed')
    files=value['legacy_component_files']
    require(set(files)=={COMPONENT,CONTRIBUTED,JUDGMENT} and value['configured_profile_file']==CONFIGURED,
            'Native owner file inventory changed')
    require(set(value['preserved_source_sha256'])=={CONTRIBUTED,JUDGMENT},'Original contributed/Judgment source identity is required')
    hashes={};cases=[]
    for path,selected in files.items():
        require(isinstance(selected,list) and len(selected)==len(set(selected)),'Duplicate native component selection')
        actual=[name.lower() for name in METHOD.findall((root/path).read_text(encoding='utf-8'))]
        require(set(selected)<=set(actual),'Selected original native method is missing: '+path)
        if path in (COMPONENT,JUDGMENT):require(set(selected)==set(actual),'New native owner cases cannot be omitted')
        hashes[path]=digest(root/path)
        if path in value['preserved_source_sha256']:
            require(hashes[path]==value['preserved_source_sha256'][path],'Original native owner regression source changed: '+path)
        cases.extend(selected)
    configured=GENERATED.findall((root/CONFIGURED).read_text(encoding='utf-8'))
    require(configured==value['configured_profile_cases'] and len(configured)==len(set(configured))==4,
            'Exactly four original configured-profile native cases are required')
    require(len(cases)==len(set(cases))==13 and len(files[COMPONENT])==7 and len(files[CONTRIBUTED])==4 and len(files[JUDGMENT])==2,
            'All seven new guard, four contributed and two Judgment cases are required')
    require(all(re.fullmatch(r'[a-z][a-z0-9_]*',name) for name in cases)
            and all(re.fullmatch(r'huntersgates:[a-z][a-z0-9_]*',name) for name in configured),'Invalid native case identity')
    hashes[CONFIGURED]=digest(root/CONFIGURED)
    hashes[PROFILE_FILE]=digest(root/PROFILE_FILE)
    hashes.update({path:digest(root/path) for path in BOOTSTRAP_SOURCES})
    return {PHASES[0]:sorted(cases),PHASES[1]:configured},hashes


def validate_profile(console: str) -> dict:
    observed=PROFILE.findall(console)
    require(observed==[('true','true','1','1','LIVING_WORLD')],
            'Exactly one real fresh Alpha 2 profile/metadata/default observation is required')
    return {'alpha2':True,'fresh_world':True,'shared_progression_version':1,'sans_ranged_version':1,
            'monarch_mode':'LIVING_WORLD','new_acquisition_qualified':False}


def validate_policy(saved: dict,phase: str) -> dict:
    require(phase in PHASES,'Unknown native phase')
    adopted=phase==PHASES[1]
    schema=tag(saved,'schema',3)
    shared=tag(saved,'shared_progression_version',3) if 'shared_progression_version' in saved else 0
    ranged=tag(saved,'sans_ranged_version',3) if 'sans_ranged_version' in saved else 0
    require((schema,shared,ranged)==((2,1,1) if adopted else (1,0,0)),
            'Original saved native policy has missing, malformed or wrong version metadata')
    policy=json.loads(tag(saved,'policy_json',8))
    require(type(policy) is dict,'Original native power settings must be an object')
    monarchs=policy.get('monarchs',{})
    require(type(monarchs) is dict,'Original native Monarch settings must be an object')
    mode=monarchs.get('mode','LEGACY')
    require(mode==('LIVING_WORLD' if adopted else 'LEGACY'),'Native mode fixture was not preserved/restored')
    return {'schema':schema,'shared_progression_version':shared,'sans_ranged_version':ranged,'monarch_mode':mode}


def validate_release_configuration(active: bytes,source: bytes,backup: bytes|None) -> dict:
    require(0<len(active)<=1024*1024 and 0<len(source)<=1024*1024,'Release configuration exceeds the original read budget')
    if backup is not None:require(backup==source,'Native backup must preserve the exact original configured source')
    expected={'profile':'alpha2-age-of-monarchs-v1'}
    try:
        require(tomllib.loads(active.decode('utf-8'))==tomllib.loads(source.decode('utf-8'))==expected,
                'Native release configuration changed its actual profile or added unreviewed settings')
    except (UnicodeDecodeError,tomllib.TOMLDecodeError) as failure:
        raise ValueError('Native release configuration is malformed') from failure
    if active!=source:
        require(backup==source,'Native comment normalization must preserve the exact original configured source backup')
    return {'source_sha256':hashlib.sha256(source).hexdigest(),'active_sha256':hashlib.sha256(active).hexdigest(),
            'original_backup_sha256':hashlib.sha256(backup).hexdigest() if backup is not None else None,
            'profile':expected['profile'],'native_comment_normalization_observed':active!=source}


def observe_saved(runtime: Path,phase: str) -> dict:
    world=runtime/'world';data=world/'data'
    policy=data/'huntersgates_world_powers.dat'
    require(policy.stat().st_size<=64*1024*1024,'Original policy file exceeds the read budget')
    observed=validate_policy(tag(read_nbt(policy,limit=64*1024*1024),'data',10),phase)
    claims=data/'sololeveling_vessel_claims.dat'
    ledger=tag(read_nbt(claims,limit=16*1024*1024),'data',10)
    require(tag(ledger,'Claims',9)==[],'Controlled native fixtures did not restore the original empty claim ledger')
    observed.update({'world_power_sha256':digest(policy),'native_claim_sha256':digest(claims),'native_claim_count':0})
    release=data/'huntersgates_release_profile.dat'
    if phase==PHASES[1]:
        marker=tag(read_nbt(release,limit=1024*1024),'data',10)
        require(set(marker)=={'schema','profile'} and tag(marker,'schema',3)==1
                and tag(marker,'profile',8)=='alpha2-age-of-monarchs-v1','Actual native release marker is not Alpha 2')
        observed['release_marker_sha256']=digest(release)
        active=runtime/'config/huntersgates-release.toml';backup=runtime/'config/huntersgates-release-1.toml.bak'
        for config in (active,ROOT/PROFILE_FILE):
            require(0<config.stat().st_size<=1024*1024,'Release configuration exceeds the original read budget');digest(config)
        if backup.exists():
            require(0<backup.stat().st_size<=1024*1024,'Original release configuration backup exceeds the read budget');digest(backup)
        observed['release_configuration']=validate_release_configuration(active.read_bytes(),(ROOT/PROFILE_FILE).read_bytes(),
                                                                          backup.read_bytes() if backup.exists() else None)
    else:require(not release.exists(),'Unchanged legacy component world cannot have a scoped release marker')
    return observed


def git(*args: str) -> str:
    return subprocess.check_output(['git',*args],cwd=ROOT,text=True).strip()


def reserve(path: Path) -> int:
    free=shutil.disk_usage(path).free
    require(free>=MINIMUM_FREE,'Original 4GiB native disk reserve required')
    return free


def stop(process: subprocess.Popen,log) -> None:
    if process.poll() is not None:return
    if os.name=='nt':
        subprocess.run(['taskkill','/PID',str(process.pid),'/T','/F'],stdout=log,stderr=subprocess.STDOUT,check=False,timeout=30)
    else:
        try:os.killpg(process.pid,signal.SIGTERM)
        except ProcessLookupError:return
        try:process.wait(timeout=10)
        except subprocess.TimeoutExpired:os.killpg(process.pid,signal.SIGKILL)
    process.wait(timeout=30)


def main() -> int:
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',default=os.environ.get('GITHUB_SHA',''))
    parser.add_argument('--gradle',default='gradlew.bat' if os.name=='nt' else './gradlew')
    parser.add_argument('--timeout',type=int,default=1800)
    args=parser.parse_args()
    require(60<=args.timeout<=3600,'Native process timeout must be bounded')
    source=git('rev-parse','HEAD')
    require(re.fullmatch('[a-f0-9]{40}',args.source) is not None and source==args.source,'Exact current committed source is required')
    require(not git('status','--porcelain','--untracked-files=all'),'Native admission evidence requires clean committed source')
    cases,hashes=inventory()
    build=ROOT/'addon/build';require(not build.is_symlink(),'Disposable build directory must not be linked');build.mkdir(exist_ok=True)
    run=datetime.now(timezone.utc).strftime('%Y%m%dT%H%M%S%fZ')+'-'+uuid.uuid4().hex[:8]
    output=build/'alpha2-monarch-acquisition'/run;output.mkdir(parents=True,exist_ok=False)
    initial_free=reserve(build)
    lock=build/'.alpha2-monarch-acquisition.lock'
    with lock.open('x',encoding='utf-8') as stream:stream.write(run+'\n')
    record={'schema':1,'source_commit':source,'source_tree':git('rev-parse','HEAD^{tree}'),'run':run,
            'status':'failed','inventory_sha256':digest(ROOT/INVENTORY),'source_files':hashes,'phases':[],
            'initial_free_bytes':initial_free,'seven_route_release_admission_open':False,
            'earned_campaign_qualified':False,'later_authority_or_god_qualified':False,
            'limitations':['Legacy controlled guarded-owner acceptance does not establish new Alpha 2 acquisition.',
                           'Configured Alpha 2 covers fresh policy, closed release scope and native lifecycle components.',
                           'Character prerequisites and historical holders are explicit synthetic starting records; no earned campaign or rendered reconnect.']}
    try:
        for phase in PHASES:
            reserve(build)
            directory=output/phase;directory.mkdir()
            world=build/('gametest-world' if phase==PHASES[0] else 'alpha2-monarch-admission-world')
            require(not world.is_symlink(),'Disposable native runtime must not be a link')
            prior=directory/'prior-runtime';owns=False
            expression='^(?:'+'|'.join(re.escape(name) for name in cases[phase])+')$'
            require(len(expression)<=4096,'Fixed native selection exceeds the original filter bound')
            command=[*gradle_launcher(args.gradle),'--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false']
            command+=['-PfullPackRuntime=true'] if phase==PHASES[0] else ['-Palpha1Runtime=true','-Palpha2MonarchAdmissionTests=true']
            command+=['-PgameTestFilter='+expression,':verifyPinnedDependencies',':verifyGameTestRuntimeIsolation',':runGameTestServer']
            item={'phase':phase,'status':'failed','required_cases':cases[phase],'command':command,'native_process_exit':None}
            record['phases'].append(item)
            process=None
            try:
                if world.exists():require(world.is_dir(),'Existing runtime must be a directory');world.rename(prior)
                owns=True
                (directory/'prepared.json').write_text(json.dumps(item,indent=2)+'\n',encoding='utf-8')
                print('Running '+phase+' ('+str(len(cases[phase]))+' exact cases): '+str(directory),flush=True)
                with (directory/'console.original.log').open('xb') as log:
                    env=os.environ.copy();env['GITHUB_SHA']=source
                    process=subprocess.Popen(command,cwd=ROOT/'addon',env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=os.name!='nt')
                    item['native_launcher_pid']=process.pid;deadline=time.monotonic()+args.timeout
                    try:
                        while process.poll() is None:
                            reserve(build);require(time.monotonic()<deadline,'Bounded native process timeout')
                            time.sleep(1)
                    finally:stop(process,log)
                item['native_process_exit']=process.returncode
                item['native']=validate_report((world/'gametest-results.xml').read_bytes(),cases[phase],process.returncode)
                item['saved_policy']=observe_saved(world,phase)
                if phase==PHASES[1]:item['profile']=validate_profile((directory/'console.original.log').read_text(encoding='utf-8',errors='replace'))
                require(git('rev-parse','HEAD')==source and not git('status','--porcelain','--untracked-files=all')
                        and inventory()[1]==hashes,'Original source changed during native admission qualification')
                item['status']='passed'
            finally:
                if process is not None:item['native_process_exit']=process.returncode
                if owns and world.exists():world.rename(directory/'runtime')
                if prior.exists():prior.rename(world)
                if (directory/'console.original.log').is_file():item['console_sha256']=digest(directory/'console.original.log')
                (directory/'result.json').write_text(json.dumps(item,indent=2)+'\n',encoding='utf-8')
        record['status']='passed'
    except (OSError,ValueError,KeyError,subprocess.SubprocessError) as failure:
        record['failure']=type(failure).__name__+': '+str(failure)
    finally:
        lock.unlink();record['final_free_bytes']=shutil.disk_usage(build).free
        (output/'result.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
    print(json.dumps({'status':record['status'],'source':source,'evidence':str(output),'failure':record.get('failure')},indent=2),flush=True)
    return 0 if record['status']=='passed' else 1


if __name__=='__main__':
    try:sys.exit(main())
    except (OSError,ValueError,KeyError) as failure:
        print(str(failure),file=sys.stderr);sys.exit(1)
