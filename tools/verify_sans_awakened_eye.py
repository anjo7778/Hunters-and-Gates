"""Strict original paid Eye evidence; never earned learning or client proof."""
from pathlib import Path
import hashlib,json,math,uuid
from verify_sans_personal_levitation import require,number,vector,body,native_skill_observations

def verify_action(row):
    owner=row['owner'];initial=row['eye_initial'];identity=initial['body']
    raw=native_skill_observations(row,owner,identity)
    states=[initial,*[row[k] for k in ('eye_after_root','eye_before_dismiss','eye_after_dismiss')]]
    for sample in states:
        body(sample,owner,identity);require(raw(initial['learned'],sample['learned'],sample['native_tick']),'Exact original native formatter chain required for Eye raw custody')
    initial,root,before,after=states
    require([s['sources'] for s in states]==[0,1,1,0] and all(s['revision']==initial['revision'] for s in states),'One actual source without a settings rewrite required')
    require(root['native_tick']>=initial['native_tick'] and before['native_tick']-root['native_tick']>=26 and before['native_tick']==after['native_tick'],'Original native root/upkeep/dismiss chronology required')
    for field in ('position','velocity','mana','level','job','points','learned','revision'):
        require(before[field]==after[field],'Eye cleanup cannot change original native body/resources/settings: '+field)
    receipt=row['eye_original_root'];source=row['eye_original_source']
    require(str(uuid.UUID(source))==source and str(uuid.UUID(receipt['event']))==receipt['event'] and receipt['actor']==owner
            and receipt['source_ability']=='sans_karmic_retribution' and receipt['native_tick']==root['native_tick'],'Original registered learned alias/native source/root event required')
    require(type(receipt['actual_paid_mana']) is int and receipt['actual_paid_mana']>0 and number(receipt['bank_before']) and number(receipt['bank_after'])
            and receipt['bank_before']-receipt['bank_after']==receipt['actual_paid_mana'] and receipt['bank_after']==root['mana'],'Actual exact positive root bank subtraction required')
    debits=row['eye_original_upkeep'];require(isinstance(debits,list) and 1<=len(debits)<=128,'Original bounded opaque Eye upkeep required')
    seen={receipt['event']};previous=root['native_tick']
    for d in debits:
        require(str(uuid.UUID(d['event']))==d['event'] and d['event'] not in seen,'Eye native payment event cannot replay');seen.add(d['event'])
        require(type(d['native_tick']) is int and previous<d['native_tick']<=before['native_tick'] and d['native_tick']-previous>=20,'Original twenty-native-tick service interval required');previous=d['native_tick']
        require(d['source']==source and type(d['paid']) is int and d['paid']>0 and number(d['before']) and number(d['after']) and d['after']>=0 and d['before']-d['after']==d['paid'],'Exact source-bound positive actual native continuing debit required')
    require(before['mana']<root['mana'],'Actual continuing service must spend original native mana')
    arrow=row['eye_actual_rear_arrow'];vector(arrow['position']);vector(arrow['velocity']);vector(arrow['owner_position']);vector(arrow['owner_look'])
    require(arrow['native_tick']==root['native_tick'] and arrow['owner_position']==root['position'] and str(uuid.UUID(arrow['original_arrow']))==arrow['original_arrow'],'Same original native root/body/rear arrow observation required')
    delta=[arrow['position'][k]-arrow['owner_position'][k] for k in ('x','z')];look=[arrow['owner_look'][k] for k in ('x','z')]
    require(abs(math.hypot(*delta)-6)<1e-6 and sum(a*b for a,b in zip(delta,look))<-5.9,'An actual distant rear arrow cannot be a front/close warning')
    trajectories=arrow['actual_paid_trajectories'];width=arrow['original_arrow_width']
    require(number(width) and 0<width<=4 and isinstance(trajectories,list) and len(trajectories)==1,'One bounded exact scalar original arrow projection required')
    trajectory=trajectories[0];segments=trajectory['segments']
    require(trajectory['originalSource']==arrow['original_arrow'] and isinstance(segments,list) and 1<=len(segments)<=4,'Actual original paid snapshot must contain this arrow trajectory')
    origin=arrow['position'];motion=arrow['velocity']
    for i,segment in enumerate(segments,1):
        vector(segment['from']);vector(segment['to'])
        require(type(segment['afterTicks']) is int and segment['afterTicks']==i and segment['nativeVolumePresent'] is False
                and segment['from']==origin and number(segment['width']) and abs(segment['width']-min(4,max(1,width)+i*.15))<1e-9,'Exact ordered original native dry-arrow geometry required')
        delta={k:segment['to'][k]-origin[k] for k in ('x','y','z')};square=sum(v*v for v in motion.values())
        require(1e-6<=square<=256,'Original supported native arrow velocity required')
        along=sum(delta[k]*motion[k] for k in delta)/square
        require(-1e-9<=along<=1+1e-9 and all(abs(delta[k]-along*motion[k])<=1e-6 for k in delta)
                and (i==len(segments) or abs(along-1)<=1e-9),'Scalar trajectory cannot invent travel past the actual native clipped ray')
        origin={k:origin[k]+motion[k] for k in origin};motion={k:motion[k]*.99+(-.05 if k=='y' else 0) for k in motion}
    for key in ('eye_original_passive_cast_rejected','eye_original_replay_rejected','eye_original_service_forgery_rejected','eye_original_cleanup_restores_passive','eye_original_immediate_shared_forecast','eye_no_earned_or_physical_client_claim'):
        require(row[key] is True,'Original native Eye control required: '+key)
    return True

def verify(output,host):
    output=Path(output);require(host['status']=='passed' and host['scenario']=='eye' and host['development']=='master' and len(host['processes'])==3,'Separate original three-process controlled Expert Eye profile required')
    rows=[json.loads((output/(s+'-result.json')).read_text(encoding='utf8')) for s in ('seed','adopted','reopened')]
    identities=set();controls=set();archive=None;saved_raw=None
    for stage,row,process in zip(('seed','adopted','reopened'),rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['qualification_scenario']=='eye' and row['source']==host['source'] and row['run']==host['run'] and row['stage']==stage,'Exact original Eye source/process/stage success required')
        require(row['development']=='master' and row['controlled_mastery_fixture'] is True,'Controlled Expert fixture never certifies earned progression/Authority')
        require(row['world']==str(output/'native-world') and row['owner']==rows[0]['owner'],'Original Eye disposable world/owner custody required')
        join=row['utility_original_join_serialization'];native_skill_observations(row,row['owner'],join['before']['body'])
        loaded=row['utility_native_before_join']['learned']
        if saved_raw is not None:require(loaded==saved_raw,'Next Eye process must load EXACT predecessor raw saved skill bytes')
        require(row['learned']==(join['after']['learned'] if stage=='seed' else loaded),'Original Eye baseline cannot be replaced with a later native formatting snapshot')
        saved_raw=row['utility_native_after_save_and_close']['learned']
        require(row['native_source_arena_real_enclosure'] is True and row['native_source_arena_feet_y']==64,'Actual bounded disposable source arena required')
        require(row['native_connection_registered'] is True and row['native_connection_current_listener'] is True and row['native_actual_player_ticks']>=2,'Actual original server connection must tick native Eye owner')
        identity=(row['pid'],row['process_started']);require(identity not in identities,'Three distinct actual native Eye JVMs required');identities.add(identity)
        require(process['stage']==stage and process['pid']==row['pid'] and process['exit_code']==0 and process['timed_out'] is False,'Original Eye host/native outcome and identity must agree')
        player=output/'player-files'/stage/(row['owner']+'.dat');require(hashlib.sha256(player.read_bytes()).hexdigest()==process['native_player_sha256'],'Retained exact original Eye player bytes required')
        if stage!='seed':
            require(row['initial_ready_tick']>0,'Actual current adopted Eye body readiness required');verify_action(row)
            nonce=row['controls_session'];require(str(uuid.UUID(nonce))==nonce and nonce not in controls,'Original Eye controls nonce must rotate after reopen');controls.add(nonce)
            if archive is None:archive=row['archive_sha256']
            require(row['archive_sha256']==archive,'Original Eye migration archive must remain unchanged')
    saved=output/'native-world/data'/('huntersgates_sans_legacy_'+rows[0]['owner']+'.dat');require(hashlib.sha256(saved.read_bytes()).hexdigest()==archive,'Exact original Eye migration archive bytes required')
    return dict(status='passed',source=host['source'],run=host['run'],distinct_native_processes=3,archive_sha256=archive,scope='Controlled Expert original learned Karma fixture: actual paid awakened Eye root/upkeep/replay/source binding, rear native arrow observation, cleanup and exact save/reopen. Not earned learning/mastery/Job/Authority, original hostile damage, physical client Eye or full Sans acceptance.')
