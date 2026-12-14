"""Qualify the actual Alpha 2 native selection candidate, with controlled starts.

Reuses the preserved 13 native owner regressions and adds seven configured
original-selector cases plus the original configured lifecycle/Shadow pair.
This cannot qualify a combat campaign or later Authority/God progression.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
import math
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import uuid

import run_alpha2_monarch_acquisition as closed
from run_alpha2_native_components import gradle_launcher, validate_report

ROOT=closed.ROOT
INVENTORY=Path('tools/alpha2_monarch_candidate_inventory.json')
SELECTION_FILE='addon/src/gameTest/java/com/huntersandgates/test/Alpha2ConfiguredMonarchSelectionGameTests.java'
PHASES=('legacy-components','configured-alpha2-selections')
PROFILE_PREFIX='HG_ALPHA2_MONARCH_SELECTION_PROFILE'
SELECTION_PREFIX='HG_ALPHA2_MONARCH_SELECTED'
PROFILE=re.compile(PROFILE_PREFIX+r' alpha2=(true|false) fresh=(true|false) shared=(\d+) ranged=(\d+) mode=([A-Z_]+)')
SELECTED=re.compile(SELECTION_PREFIX+r' id=([a-z_]+) native=([a-z0-9_:]+) job=(\d+) claim=([a-z0-9_:]+) owner=([a-f0-9-]{36}) finished=(true|false) holders=(\d+)')
EXPECTED={
    'destruction':('sololeveling:antares',10,'monarch:antares'),
    'frost':('sololeveling:sillad',3,'monarch:sillad'),
    'evolution':('sololeveling:rakan',9,'monarch:rakan'),
    'plague':('huntersgates:plague',1000,'vessel:huntersgates:plague'),
    'iron_body':('huntersgates:iron_body',1000,'vessel:huntersgates:iron_body'),
    'creation':('huntersgates:creation',1000,'vessel:huntersgates:creation'),
    'void':('huntersgates:void',1000,'vessel:huntersgates:void')}
require=closed.require
digest=closed.digest


def inventory(root: Path=ROOT) -> tuple[dict[str,list[str]],dict[str,str]]:
    value=json.loads((root/INVENTORY).read_text(encoding='utf-8'))
    require(value['schema']==1 and value['closed_guard_source']=='fd1ebadf409b464291de75d71f9415d6d667a44c'
            and value['closed_guard_tree']=='5f669436043a137978c444059f401c63fd9aee5c','Original closed guard qualification identity changed')
    require(value['native_prerequisites_are_controlled_starting_records'] is True
            and value['player_native_admission_candidate_open'] is True and value['new_npc_advancement_open'] is False
            and value['earned_campaign_qualified'] is False and value['later_authority_or_god_qualified'] is False,
            'Component candidate cannot claim an earned campaign or later awards')
    require(value['legacy_inventory']==closed.INVENTORY.as_posix()
            and digest(root/closed.INVENTORY)==value['legacy_inventory_sha256'],'Original 13/4 inventory was modified')
    original,hashes=closed.inventory(root)
    require(hashes[closed.CONFIGURED]==value['preserved_configured_source_sha256'],'Original configured lifecycle/Shadow source changed')
    require(value['configured_selection_file']==SELECTION_FILE,'Native selector source inventory changed')
    generated=closed.GENERATED.findall((root/SELECTION_FILE).read_text(encoding='utf-8'))
    require(generated==value['configured_selection_cases'] and len(generated)==len(set(generated))==7,
            'Exactly seven original configured selector cases are required')
    preserved=value['preserved_configured_cases']
    require(preserved==['huntersgates:alpha2_monarch_existing_native_owner_wiring',
                        'huntersgates:alpha2_shadow_original_first_job_preserved']
            and set(preserved)<=set(original[closed.PHASES[1]]),'Original actual-profile lifecycle and Shadow regressions are required')
    cases=generated+preserved
    require(len(set(cases))==9,'Configured native candidate selection is duplicated')
    hashes[SELECTION_FILE]=digest(root/SELECTION_FILE)
    return {PHASES[0]:original[closed.PHASES[0]],PHASES[1]:cases},hashes


def first_job_controls(console: str, players: Path, reserved) -> list[dict]:
    """Two controlled level crossings. Preserve original retry state and no Job ownership."""
    prefix = 'HG_FIRST_JOB_CONTROLLED'
    lines = [line for line in console.splitlines() if line.startswith(prefix)]
    require(len(lines) == console.count(prefix) == 2, 'Require two original first Job controls')
    seen = {*reserved, str(uuid.UUID(int=0))}
    observed = []
    for line, threshold in zip(lines, (40, 61)):
        match = re.fullmatch(prefix + r' actor=([0-9a-f-]{36}) threshold=' + str(threshold)
                             + r' attempt=([0-9a-f-]{36}) xp=0\.25 points=10\.0 retry=200', line)
        require(match is not None, 'Wrong native threshold, XP, points or retry')
        owner, attempt = match.groups()
        for key in (owner, attempt):
            require(str(uuid.UUID(key)) == key and key not in seen, 'Reused or invalid first Job identity')
            seen.add(key)
        path = players / (owner + '.dat')
        require(path.is_file() and not path.is_symlink() and path.resolve() == path.absolute()
                and 0 < path.stat().st_size <= 16*1024*1024, 'Missing original first Job save')
        player = closed.read_nbt(path,limit=16*1024*1024)
        tag = closed.tag
        words = tag(player,'UUID',11)
        hp = tag(player,'Health',5)
        require(len(words)==4 and b''.join(w.to_bytes(4,'big',signed=True) for w in words)==uuid.UUID(owner).bytes
                and math.isfinite(hp) and hp>0 and tag(player,'playerGameType',3)==0
                and tag(player,'Dimension',8)=='minecraft:overworld','Expected original living Survival owner')
        stats = tag(tag(player,'neoforge:attachments',10),'sololeveling:player_variables',10)
        require(tag(stats,'Player',1)==1 and tag(stats,'Level',6)==threshold
                and tag(stats,'Xp',6)==.25 and tag(stats,'SkillPoints',6)==10
                and all(tag(stats,k,6)==0 for k in ('JOB','jobtimer','jobadvpoint','JobChange_timer'))
                and all(tag(stats,k,8)=='' for k in ('vesselType','vesselIdentity'))
                and tag(stats,'unlocked_quests',8).split(',').count('job_change')==1
                and tag(stats,'finished_quests',8) in ('','""'), 'Unsettled XP or unexpected quest, Job or Vessel')
        native = tag(player,'NeoForgeData',10)
        persisted = tag(native,'PlayerPersisted',10)
        retry = tag(persisted,'slr_job_change_retry_after',4)
        require(retry>=200 and tag(persisted,'slr_job_change_failure_notice',1)==1
                and tag(native,'slr_job_change_dungeon',1)==0
                and 'huntersgates:monarch_stage_xp_v1' not in persisted
                and 'huntersgates:independent_vessel_v1' not in persisted,
                'Missing original retry or awarded progression after refusal')
        observed.append(dict(owner=owner,threshold=threshold,attempt=attempt,sha256=digest(path),
                             retry_after=retry,controlled_start=True,earned_campaign_qualified=False))
    return observed


def validate_native_observations(console: str) -> dict:
    require(console.count(PROFILE_PREFIX)==1 and PROFILE.findall(console)==[('true','true','1','1','LIVING_WORLD')],
            'Exactly one original configured fresh Alpha 2 policy observation is required')
    rows=SELECTED.findall(console)
    require(console.count(SELECTION_PREFIX)==len(rows)==7 and {row[0] for row in rows}==set(EXPECTED),
            'Exactly seven actual original-selector owner observations are required')
    owners=set();observed=[]
    for identity,native,job,key,owner,finished,holders in rows:
        require((native,int(job),key)==EXPECTED[identity] and finished=='true' and holders=='1',
                'Observed native identity, original claim, quest finish or owner count differs')
        require(str(uuid.UUID(owner))==owner and owner not in owners,'Each disclosed native fixture must have its own canonical current owner')
        owners.add(owner)
        observed.append({'identity':identity,'native_vessel':native,'native_job':int(job),'native_claim_key':key,
                         'native_owner':owner,'native_quest_finished':True,'native_claim_holder_count':1,
                         'native_prerequisites_are_controlled_starting_records':True})
    return {'actual_profile':'alpha2-age-of-monarchs-v1','fresh_world':True,'shared_progression_version':1,
            'sans_ranged_version':1,'monarch_mode':'LIVING_WORLD','original_native_selections':sorted(observed,key=lambda row:row['identity']),
            'earned_campaign_qualified':False,'later_authority_or_god_qualified':False}


REJOIN_PREFIX='HG_ALPHA21_MONARCH_REJOIN'
REJOIN=re.compile(REJOIN_PREFIX+r' id=([a-z_]+) native=([a-z0-9_:]+) job=(\d+) claim=([a-z0-9_:]+) owner=([a-f0-9-]{36}) saved=([a-f0-9]{64}) holders=(\d+) respawned=true(?=\s|$)')


def validate_rejoins(console: str, players: Path, selections: dict) -> list[dict]:
    rows=REJOIN.findall(console)
    require(console.count(REJOIN_PREFIX)==len(rows)==7 and {row[0] for row in rows}==set(EXPECTED),
            'Require one disk-backed login per configured Monarch')
    seen={row['native_owner'] for row in selections['original_native_selections']}
    results=[]
    for identity,native,job,key,owner,saved,count in rows:
        require((native,int(job),key)==EXPECTED[identity] and count=='1','Unexpected returning identity or claim count')
        profile=uuid.UUID(owner)
        require(str(profile)==owner and owner not in seen,'Rejoin case requires its own independent character')
        seen.add(owner)
        # PlayerDataStorage rotates the first logout to .dat_old during the second logout.
        hashes=[];banks=[];skills=[]
        for suffix in ('.dat_old','.dat'):
            path=players/(owner+suffix)
            require(path.is_file() and not path.is_symlink() and 0<path.stat().st_size<=16*1024*1024,
                    'Missing or invalid original player save')
            record=closed.read_nbt(path,limit=16*1024*1024)
            words=closed.tag(record,'UUID',11)
            require(len(words)==4 and b''.join(w.to_bytes(4,'big',signed=True) for w in words)==profile.bytes,
                    'Player file belongs to another profile')
            require(closed.tag(record,'Health',5)>0,'Dead profile persisted instead of the living body')
            stats=closed.tag(closed.tag(record,'neoforge:attachments',10),'sololeveling:player_variables',10)
            bank={k:closed.tag(stats,k,6) for k in ('Level','Xp','SkillPoints','golds','JOB')}
            require(all(math.isfinite(v) and v>=0 for v in bank.values()) and bank['JOB']==int(job)
                    and bank['Level']>=100 and bank['Level'].is_integer() and bank['SkillPoints'].is_integer(),
                    'Invalid progression or different job on disk')
            skills.append(closed.tag(stats,'Plist',8))
            banks.append(bank)
            hashes.append(digest(path))
        require(skills[0]==skills[1],'Native learned list changed across terminal player files')
        require(banks[0]==banks[1],'Native progression changed after the disk login and respawn')
        require(hashes[0]==saved,'Archived pre-login player data does not match the original observation')
        results.append(dict(identity=identity,owner=owner,before_sha256=saved,after_sha256=hashes[1],
                            controlled_start=True,whole_process_restart=False,native_respawn=True,bank=banks[1]))
    return sorted(results,key=lambda item:item['identity'])


INDEPENDENT_PREFIX='HG_ALPHA21_INDEPENDENT'
INDEPENDENT=re.compile(INDEPENDENT_PREFIX+r' id=([a-z_]+) owner=([a-f0-9-]{36}) claim=([a-z0-9_:]+) points=0 rejoin=true respawn=true(?=\s|$)')


STARTER_PREFIX='HG_ALPHA21_STARTER'
STARTER=re.compile(STARTER_PREFIX+r' id=([a-z_]+) owner=([a-f0-9-]{36}) root=([a-z0-9_]+) paid=([1-9][0-9]{0,9}) cd=([1-9][0-9]{0,9}) effect=([A-Z_]+) repeat=false(?=\s|$)')
STARTER_ROOTS={'destruction':('destruction_1','BEAM'),'frost':('ice_2','DOMAIN'),
               'evolution':('adaptation_1','BARRIER'),'plague':('poison_2','DOMAIN'),
               'iron_body':('super_strength_1','AREA_ATTACK'),'creation':('creation_1','SUMMON'),
               'void':('dimensional_manipulation_1','BEAM')}


def paid_starters(console,paths):
    owners={r['identity']:r['owner'] for r in paths}
    matches=STARTER.findall(console)
    require(len(paths)==len(owners)==len(set(owners.values()))==len(matches)==console.count(STARTER_PREFIX)==7
            and set(owners)==set(STARTER_ROOTS)=={m[0] for m in matches},'Expected one paid starter per independent holder')
    results=[]
    for identity,owner,root,paid,cooldown,effect in matches:
        require(owner==owners[identity] and (root,effect)==STARTER_ROOTS[identity]
                and max(int(paid),int(cooldown))<=2147483647,'Mismatched starter receipt or invalid payment')
        results.append(dict(identity=identity,owner=owner,root=root,paid=int(paid),cooldown=int(cooldown),
                            effect=effect,repeat_denied=True,controlled_start=True,full_combat_verified=False))
    return sorted(results,key=lambda r:r['identity'])


ELITE_PREFIX='HG_ALPHA21_ELITE'
ELITE=re.compile(ELITE_PREFIX+r' owner=([a-f0-9-]{36}) registration=([a-f0-9-]{36}) target=([a-f0-9-]{36}) cost=([1-9][0-9]{0,9}) hp=100 rejoin=true(?=\s|$)')


def checked_encounters(console,saved,paths):
    rows=closed.tag(saved,'independent_monarch_evidence_v1',10)
    matches=ELITE.findall(console)
    require(len(matches)==console.count(ELITE_PREFIX)==1 and len(rows)==8,'One separate elite journey required')
    owner,registration,target,cost=matches[0]
    wanted=owner+'/iron_body'
    require(wanted in rows and int(cost)<=2147483647,'Missing controlled Iron Body holder or invalid cost')
    fresh=fresh_rows({k:v for k,v in rows.items() if k!=wanted},paths)
    used={str(uuid.UUID(int=0))}|{item[k] for item in fresh for k in ('owner','registration')}
    row=closed.tag(rows,wanted,10)
    def verify(group,key,expected):
        raw=closed.tag(group,key,11)
        require(len(raw)==4 and all(-(2**31)<=i<2**31 for i in raw),'Invalid UUID words')
        body=str(uuid.UUID(bytes=b''.join(i.to_bytes(4,'big',signed=True) for i in raw)))
        require(body==expected and body not in used,'Copied or mismatched elite evidence')
        used.add(body)
    require(set(row)=={'owner','monarch','registration','gates','elites','apex'}
            and closed.tag(row,'monarch',8)=='iron_body' and not closed.tag(row,'gates',10)
            and not closed.tag(row,'apex',10),'Elite must not earn another type of evidence')
    verify(row,'owner',owner)
    verify(row,'registration',registration)
    elites=closed.tag(row,'elites',10)
    require(set(elites)=={'0'},'Require one single victory')
    verify(elites,'0',target)
    return fresh,dict(owner=owner,registration=registration,target=target,cost=int(cost),controlled=True,
                      original_hp=100,earned_campaign_qualified=False)


def independent_world_records(saved,paths):
    """Every tested acquisition has its own world proof and starts with zero victories."""
    rows=closed.tag(saved,'independent_monarch_evidence_v1',10)
    return fresh_rows(rows,paths)


def fresh_rows(rows,paths):
    wanted={p['owner']+'/'+p['identity'] for p in paths}
    require(len(wanted)==len(paths)==7 and set(rows)==wanted,'World registration count or holder mismatch')
    def stored_uuid(row,key):
        raw=closed.tag(row,key,11)
        require(len(raw)==4,'UUID must have four words')
        return str(uuid.UUID(bytes=b''.join(value.to_bytes(4,'big',signed=True) for value in raw)))
    seen={p['owner'] for p in paths}|{str(uuid.UUID(int=0))}
    results=[]
    for p in paths:
        owner=p['owner'];name=p['identity']
        row=closed.tag(rows,owner+'/'+name,10)
        require(set(row)=={'owner','monarch','registration','gates','elites','apex'}
                and stored_uuid(row,'owner')==owner and closed.tag(row,'monarch',8)==name,
                'Independent world and native player must refer to the same claim')
        registration=stored_uuid(row,'registration')
        require(registration not in seen,'Original registration must be unique')
        seen.add(registration)
        for field in ('gates','elites','apex'):
            require(closed.tag(row,field,10)=={},'Starter or login fabricated a Gate or exceptional victory')
        results.append(dict(identity=name,registration=registration,owner=owner))
    return sorted(results,key=lambda r:r['identity'])


def independent_record(record,owner,identity):
    native,job,_=EXPECTED[identity]
    profile=uuid.UUID(owner)
    def check_owner(obj,key):
        words=closed.tag(obj,key,11)
        require(len(words)==4 and b''.join(w.to_bytes(4,'big',signed=True) for w in words)==profile.bytes,
                'Profile or independent choice belongs to another owner')
    check_owner(record,'UUID')
    hp=closed.tag(record,'Health',5)
    require(math.isfinite(hp) and hp>0 and closed.tag(record,'playerGameType',3)==0,'Living Survival owner required')
    persisted=closed.tag(closed.tag(record,'NeoForgeData',10),'PlayerPersisted',10)
    marker=closed.tag(persisted,'huntersgates:independent_vessel_v1',10)
    check_owner(marker,'owner')
    require(set(marker)=={'owner','vessel'} and closed.tag(marker,'vessel',8)==native,
            'Independent player path and canonical Vessel must agree')
    stats=closed.tag(closed.tag(record,'neoforge:attachments',10),'sololeveling:player_variables',10)
    stored=native.split(':')[1] if job!=1000 else native
    require(closed.tag(stats,'Player',1)==1 and closed.tag(stats,'vesselType',8)=='monarch'
            and closed.tag(stats,'vesselIdentity',8)==stored,'Native identity or System mismatch')
    require(closed.tag(stats,'jobadvpoint',6)==closed.tag(stats,'jobtimer',6)==0
            and 'job_change' not in {x.strip() for x in closed.tag(stats,'finished_quests',8).split(',')},
            'Unexpected native Job progress for independent acquisition')
    bank={k:closed.tag(stats,k,6) for k in ('Level','Xp','SkillPoints','golds','JOB')}
    require(all(math.isfinite(v) and v>=0 for v in bank.values()) and bank['JOB']==job
            and bank['Level']>=100 and bank['Level'].is_integer() and bank['SkillPoints'].is_integer(),
            'Invalid native independent progression')
    return bank,closed.tag(stats,'finished_quests',8),closed.tag(stats,'Plist',8)


def validate_independent(console,players,selections,rejoins):
    rows=INDEPENDENT.findall(console)
    require(console.count(INDEPENDENT_PREFIX)==len(rows)==7 and {r[0] for r in rows}==set(EXPECTED),
            'One independent native claim per shared identity is required')
    seen={row['native_owner'] for row in selections['original_native_selections']}|{row['owner'] for row in rejoins}
    results=[]
    for identity,owner,key in rows:
        require(owner not in seen and str(uuid.UUID(owner))==owner and key==EXPECTED[identity][2],
                'Distinct native profiles and matching claim keys required')
        seen.add(owner)
        hashes=[];records=[]
        for suffix in ('.dat_old','.dat'):
            path=players/(owner+suffix)
            require(path.is_file() and not path.is_symlink() and 0<path.stat().st_size<=16*1024*1024,
                    'Missing independent player save')
            records.append(independent_record(closed.read_nbt(path,limit=16*1024*1024),owner,identity))
            hashes.append(digest(path))
        require(records[0]==records[1],'Progression, completed quests or skills changed on independent login and respawn')
        results.append(dict(identity=identity,owner=owner,claim=key,controlled_start=True,bank=records[1][0],
                            before_sha256=hashes[0],after_sha256=hashes[1],whole_process_restart=False,
                            native_respawn=True,job_credit=False,earned_campaign_qualified=False))
    return sorted(results,key=lambda row:row['identity'])


def main() -> int:
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',default=os.environ.get('GITHUB_SHA',''))
    parser.add_argument('--gradle',default='gradlew.bat' if os.name=='nt' else './gradlew')
    parser.add_argument('--timeout',type=int,default=1800)
    args=parser.parse_args()
    require(60<=args.timeout<=3600,'Native process timeout must be bounded')
    source=closed.git('rev-parse','HEAD')
    require(re.fullmatch('[a-f0-9]{40}',args.source) is not None and source==args.source,'Exact current committed candidate source is required')
    require(not closed.git('status','--porcelain','--untracked-files=all'),'Native candidate evidence requires clean committed source')
    cases,hashes=inventory();build=ROOT/'addon/build'
    require(not build.is_symlink(),'Disposable build directory must not be linked');build.mkdir(exist_ok=True)
    run=datetime.now(timezone.utc).strftime('%Y%m%dT%H%M%S%fZ')+'-'+uuid.uuid4().hex[:8]
    output=build/'alpha2-monarch-candidate'/run;output.mkdir(parents=True,exist_ok=False)
    initial_free=closed.reserve(build);lock=build/'.alpha2-monarch-acquisition.lock'
    with lock.open('x',encoding='utf-8') as stream:stream.write(run+'\n')
    record={'schema':1,'source_commit':source,'source_tree':closed.git('rev-parse','HEAD^{tree}'),'run':run,'status':'failed',
            'inventory_sha256':digest(ROOT/INVENTORY),'source_files':hashes,'phases':[],'initial_free_bytes':initial_free,
            'native_prerequisites_are_controlled_starting_records':True,'player_native_admission_candidate_open':True,
            'new_npc_advancement_open':False,'earned_campaign_qualified':False,'later_authority_or_god_qualified':False,
            'limitations':['Only original native selection/claim/lifecycle components are qualified by controlled starts.',
                           'No earned Igris/Job combat campaign, rendered rejoin, NPC ascension or later Authority/God is qualified.']}
    try:
        for phase in PHASES:
            closed.reserve(build);directory=output/phase;directory.mkdir()
            world=build/('gametest-world' if phase==PHASES[0] else 'alpha2-monarch-admission-world')
            require(not world.is_symlink(),'Disposable native runtime must not be a link')
            prior=directory/'prior-runtime';owns=False
            expression='^(?:'+'|'.join(re.escape(name) for name in cases[phase])+')$'
            require(len(expression)<=4096,'Fixed native selection exceeds the original filter bound')
            command=[*gradle_launcher(args.gradle),'--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false']
            command+=['-PfullPackRuntime=true'] if phase==PHASES[0] else ['-Palpha1Runtime=true','-Palpha2MonarchAdmissionTests=true']
            command+=['-PgameTestFilter='+expression,':verifyPinnedDependencies',':verifyGameTestRuntimeIsolation',':runGameTestServer']
            item={'phase':phase,'status':'failed','required_cases':cases[phase],'command':command,'native_process_exit':None}
            record['phases'].append(item);process=None
            try:
                if world.exists():require(world.is_dir(),'Existing runtime must be a directory');world.rename(prior)
                owns=True;(directory/'prepared.json').write_text(json.dumps(item,indent=2)+'\n',encoding='utf-8')
                print('Running '+phase+' ('+str(len(cases[phase]))+' exact cases): '+str(directory),flush=True)
                with (directory/'console.original.log').open('xb') as log:
                    env=os.environ.copy();env['GITHUB_SHA']=source
                    process=subprocess.Popen(command,cwd=ROOT/'addon',env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=os.name!='nt')
                    item['native_launcher_pid']=process.pid;deadline=time.monotonic()+args.timeout
                    try:
                        while process.poll() is None:
                            closed.reserve(build);require(time.monotonic()<deadline,'Bounded native process timeout');time.sleep(1)
                    finally:closed.stop(process,log)
                item['native_process_exit']=process.returncode
                report=world/'gametest-results.xml';require(report.stat().st_size<=4*1024*1024,'Native XML exceeds the read budget')
                item['native']=validate_report(report.read_bytes(),cases[phase],process.returncode)
                item['saved_policy']=closed.observe_saved(world,closed.PHASES[0] if phase==PHASES[0] else closed.PHASES[1])
                if phase==PHASES[1]:
                    console=directory/'console.original.log';require(console.stat().st_size<=64*1024*1024,'Native console exceeds the read budget')
                    log_text=console.read_text(encoding='utf-8',errors='replace')
                    item['original_observations']=validate_native_observations(log_text)
                    item['disk_rejoins']=validate_rejoins(log_text,world/'world'/'playerdata',item['original_observations'])
                    item['independent_paths']=validate_independent(log_text,world/'world'/'playerdata',
                                                                   item['original_observations'],item['disk_rejoins'])
                    item['paid_starters']=paid_starters(log_text,item['independent_paths'])
                    reserved={r['native_owner'] for r in item['original_observations']['original_native_selections']}
                    reserved.update(r['owner'] for r in item['independent_paths'])
                    reserved.update(r['owner'] for r in item['disk_rejoins'])
                    item['first_job_controls']=first_job_controls(log_text,world/'world'/'playerdata',reserved)
                    policy=closed.read_nbt(world/'world/data/huntersgates_world_powers.dat',limit=64*1024*1024)
                    item['world_registrations'],item['elite_combat']=checked_encounters(log_text,closed.tag(policy,'data',10),item['independent_paths'])
                require(closed.git('rev-parse','HEAD')==source and not closed.git('status','--porcelain','--untracked-files=all')
                        and inventory()[1]==hashes,'Original source changed during native candidate qualification')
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
