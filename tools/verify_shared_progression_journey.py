"""Read-only gate for three real native numerical checkpoint processes.
Controlled XP fixtures qualify persistence/adoption/login/death, not earned combat.
"""
from pathlib import Path
import argparse,hashlib,json,math,re,uuid
from copy import deepcopy
import world_backup
from verify_native_parking_commission import read_nbt,tag
from verify_workshop_restart import bounded,digest,require,verify_manifest

LEVELS=(10,50,100,250,1000,10000,100000,1000000)
STAGES=('seed','adopted','reopened')
SCOPE='controlled native XP checkpoints; actual disk, offline adoption, login and death; not earned combat or Sans trials'

def identity(n):
    return str(uuid.UUID(bytes=hashlib.md5(('HG-native-progression-'+str(n)).encode('utf-8')).digest(),version=3))

def numerical(row,n):
    require(type(row) is dict,'Missing native numerical observation')
    fields={'level':n,'xp':.125,'max_xp':16*n+8,'points':7+3*n,'strength':10+n,'agility':20+n,
            'perception':30+n,'vitality':40+n,'intelligence':50+n,'durability':60+n,'job':0,'rank':0,'system':True}
    require(all(type(row.get(k)) in (int,float) and row[k]==v if k!='system' else row.get(k) is True for k,v in fields.items()),
            'Native XP, automatic rewards, job, rank or System changed')
    require(type(row.get('previous')) in (int,float) and math.isfinite(row['previous']) and 0<=row['previous']<=n,'Invalid native previous-level checkpoint')

def validate(host,reports,source,required_os=None):
    require(host.get('schema')==1 and host.get('status')=='passed' and host.get('source_mode')=='exact_committed'
            and host.get('source')==source and re.fullmatch('[0-9a-f]{40}',source) and host.get('scope')==SCOPE,'Incomplete or wrong-source native journey')
    require(set(reports)==set(STAGES) and len(host.get('processes',[]))==3,'Three original native processes required')
    require(str(uuid.UUID(host.get('run',''))) == host['run'],'Exact native run UUID required')
    identities=set();prior=None
    for process,stage in zip(host['processes'],STAGES):
        r=reports[stage]
        require(process.get('stage')==stage and process.get('exit_code')==0 and process.get('timed_out') is False
                and 0<process.get('wall_seconds',0)<=301,'Native process failed, timed out, or ran out of order')
        require(r.get('schema')==1 and r.get('status')=='passed' and r.get('stage')==stage and r.get('source')==source
                and r.get('run')==host.get('run') and r.get('scope')==SCOPE and r.get('pid')==process.get('pid')
                and r.get('policy')==(0 if stage=='seed' else 1),'Wrong native phase identity or actual adoption policy')
        started=r.get('process_started');require(type(started) is str and started.endswith('Z') and 'T' in started,'Missing original JVM identity')
        identities.add((r['pid'],started))
        require(type(r.get('boot_time')) is int and type(r.get('finished_tick')) is int and r['finished_tick']>=r['boot_time'],'Missing native world clock')
        require(type(r.get('os')) is str and (r['os']=='Linux' or r['os'].startswith('Windows')),'Actual native provider required')
        if required_os=='Windows':require(r['os'].startswith('Windows'),'Actual Minecraft on Windows is required')
        elif required_os=='Linux':require(r['os']=='Linux','Actual Minecraft on Linux is required')
        elif required_os is not None:raise ValueError('Unknown required native provider')
        if prior is not None:
            require(r['boot_time']==prior['finished_tick'],'Actual level.dat clock did not reopen')
            require(r.get('world')==prior.get('world') and r['os']==prior['os'],'A different world/provider cannot substitute for reopening')
        rows=r.get('checkpoints',{});require(set(rows)==set(map(str,LEVELS)),'All eight original level checkpoints required')
        for n in LEVELS:
            row=rows[str(n)];require(row.get('uuid')==identity(n),'Original native player identity changed');numerical(row.get('raw_loaded'),n)
            if stage in ('seed','adopted'):require(row.get('raw_mp')==123,'Offline adoption refilled native MP')
            if prior is not None:
                p=prior['checkpoints'][str(n)]
                require(row['raw_loaded']==p.get('after_login',p['raw_loaded']) and row.get('raw_mp')==p.get('after_login_mp',p['raw_mp']),
                        'Native playerdata changed across a stopped-world boundary')
            if stage!='seed':
                numerical(row.get('after_login'),n)
                maximum=row.get('native_maximum_mp');mp=row.get('after_login_mp')
                require(type(maximum) in (int,float) and math.isfinite(maximum) and maximum>0 and type(mp) in (int,float)
                        and math.isfinite(mp) and 0<=mp<=maximum,'Native login MP is invalid')
            if stage=='reopened':
                numerical(row.get('after_death'),n);mp=row.get('after_death_mp')
                require(type(mp) in (int,float) and math.isfinite(mp) and 0<=mp<=row['native_maximum_mp'],'Native death MP is invalid')
        prior=r
    require(len(identities)==3,'A single JVM cannot substitute for process restart')
    return {'status':'passed','source':source,'processes':3,'checkpoints':8,'scope':SCOPE}

def verify_adoption_backup(root,host,migration):
    require(migration.get('schema')==1 and migration.get('status')=='ADOPTED_FOR_NEXT_START'
            and migration.get('previous_version')==0 and migration.get('target_version')==1
            and migration.get('raw_player_or_npc_files_modified') is False,'No metadata-only original offline adoption')
    backup=root/'verified-backup'
    require(digest(backup/'manifest.json')==migration.get('backup_manifest_sha256'),'Original backup manifest changed')
    inventory=world_backup.verify(backup)
    before=backup/'world/data/huntersgates_world_powers.dat';after=root/'adopted-policy.dat'
    require(digest(before)==migration.get('policy_before_sha256')
            and digest(after)==migration.get('policy_after_sha256'),'Original pre/post adoption policy bytes changed')
    before_name,before_root=read_nbt(before,limit=16*1024*1024,exact_types=True)
    after_name,after_root=read_nbt(after,limit=16*1024*1024,exact_types=True)
    before_data=tag(before_root,'data',10);after_data=tag(after_root,'data',10)
    version='shared_progression_version'
    require(version not in before_data or tag(before_data,version,3)==0,'Original world was already adopted')
    require(tag(after_data,version,3)==1 and tag(after_data,'revision',4)==tag(before_data,'revision',4)+1,
            'Adoption must change only version and one policy revision')
    restored=deepcopy(after_root);restored_data=tag(restored,'data',10)
    if version in before_data:restored_data[version]=before_data[version]
    else:restored_data.pop(version)
    restored_data['revision']=before_data['revision']
    require(after_name==before_name and restored==before_root,'Adoption altered unrelated original policy data')
    seed=host.get('native_player_files',{}).get('seed',{})
    require(set(seed)=={identity(n)+'.dat' for n in LEVELS},'Original seed player files required in backup')
    for name,sha in seed.items():
        require(inventory['files'].get('playerdata/'+name,{}).get('sha256')==sha,'Offline backup changed original native playerdata')


def verify(path,source,required_os=None):
    root=Path(path).resolve().parent;host=json.loads(bounded(path));reports={}
    prepared=root/'prepared-source.json';verify_manifest(prepared)
    require(digest(prepared)==host.get('prepared_manifest_sha256'),'Prepared source manifest changed')
    for stage in STAGES:
        reports[stage]=json.loads(bounded(root/(stage+'-result.json')))
        process=next((p for p in host.get('processes',[]) if p.get('stage')==stage),{})
        require(digest(root/(stage+'-console.log'))==process.get('log_sha256'),'Original native process log changed')
        files=host.get('native_player_files',{}).get(stage,{})
        require(set(files)=={identity(n)+'.dat' for n in LEVELS},'Missing original playerdata files')
        for name,sha in files.items():require(digest(root/'player-files'/stage/name)==sha,'Original native playerdata bytes changed')
    migration=json.loads(bounded(root/'adoption.json'))
    verify_adoption_backup(root,host,migration)
    for name,sha in host['native_player_files']['reopened'].items():
        require(digest(root/'native-world/playerdata'/name)==sha,'Final retained world playerdata changed')
    level=tag(read_nbt(root/'native-world/level.dat',limit=16*1024*1024),'Data',10)
    require(tag(level,'Time',4)==reports['reopened']['finished_tick'],'Final native saved world clock differs')
    return validate(host,reports,source,required_os)

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--report',type=Path,required=True);p.add_argument('--source',required=True)
    p.add_argument('--require-os',choices=('Linux','Windows'))
    p.add_argument('--output',type=Path);a=p.parse_args();r=verify(a.report,a.source,a.require_os)
    if a.output:a.output.write_text(json.dumps(r,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(r,indent=2))
