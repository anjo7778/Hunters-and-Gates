"""Strict original native personal-utility evidence; never client/hover proof."""
from pathlib import Path
import hashlib,json,math,uuid

def require(value,message):
    if not value:raise ValueError(message)

def number(value):return type(value) in (int,float) and math.isfinite(value)
def vector(value):
    require(isinstance(value,dict) and set(value)=={'x','y','z'} and all(number(x) and abs(x)<30_000_000 for x in value.values()),'Finite original native vector required')

def body(sample,owner,identity):
    require(sample['owner']==owner and sample['body']==identity and type(identity) is int,'Same original native owner/body required')
    require(sample['level']==80 and sample['job']==0 and sample['points']==7,'Controlled Master utility fixture cannot claim earned progression or a Job')
    require(all(sample[k] is False for k in ('no_gravity','no_physics','flying','may_fly')) and number(sample['gravity']) and 0<sample['gravity']<=1,'Original gravity/physics/flight flags must remain native')
    require(number(sample['mana']) and number(sample['maximum']) and 0<=sample['mana']<=sample['maximum'],'Original finite paid mana context required')
    require(type(sample['native_tick']) is int and type(sample['player_tick']) is int and sample['native_tick']>=0 and sample['player_tick']>=0,'Original player/server clocks required')
    vector(sample['position']);vector(sample['velocity'])

def native_skill_observations(row,owner,identity):
    """Original unmodified native raw snapshots; no normalized replacement."""
    def sample(value):
        require(value['owner']==owner and value['body']==identity and value['level']==80 and value['job']==0 and value['points']==7,
                'Original native skill sample body/progression required')
        require(all(type(value[k]) is int for k in ('body','nativeTick','playerTick','sources','revision'))
                and value['nativeTick']>=0 and value['playerTick']>=0 and value['sources']>=0 and isinstance(value['learned'],str),
                'Exact bounded original native skill snapshot required')
        require(number(value['mana']) and number(value['maximum']) and 0<=value['mana']<=value['maximum'],'Original native skill snapshot resource context required')
    join=row['utility_original_join_serialization'];require(join['originalOwner']=='net.minecraft.server.players.PlayerList.placeNewPlayer','Only the actual original native join boundary may explain join formatting')
    first,last=join['before'],join['after'];sample(first);sample(last)
    for field in ('owner','body','world','nativeTick','playerTick','level','job','points'):
        require(first[field]==last[field],'Original native join changed skill identity/progression: '+field)
    require(first==row['utility_native_before_join'],'Retain the exact original pre-join/load sample')
    require(first['learned']==last['learned'] or not first['learned'].startswith('.') and last['learned']=='.'+first['learned'],
            'Original native join can restore only its one leading sentinel; no learned grant/removal/reordering')
    transactions=row['utility_original_skill_serializations'];require(isinstance(transactions,list) and len(transactions)<=64,'Bounded actual original native serializer observations required')
    previous=last['nativeTick'];removals=[]
    for tx in transactions:
        require(tx['originalOwner']=='net.solocraft.util.JobSkillManager.syncJobSkills','Only pinned original native serializer calls may explain sentinel removal')
        a,b=tx['before'],tx['after'];sample(a);sample(b)
        require(a['nativeTick']>=previous,'Original native serializer observations cannot replay an earlier clock');previous=a['nativeTick']
        for field in ('owner','body','world','nativeTick','playerTick','level','job','points','mana','maximum','sources','revision'):
            require(a[field]==b[field],'Actual original formatter changed custody: '+field)
        require(a['learned']==b['learned'] or not b['learned'].startswith('.') and a['learned']=='.'+b['learned'],
                'Actual original native formatter may remove only one leading sentinel')
        removals.append((a['learned'],b['learned'],b['nativeTick']))
    def raw(original,actual,tick):
        if original==actual:return True
        if original==first['learned'] and actual==last['learned'] and last['nativeTick']<=tick:return True
        return not actual.startswith('.') and original=='.'+actual and any(a==original and b==actual and at<=tick for a,b,at in removals)
    before,saved=row['utility_native_before_save'],row['utility_native_after_save_and_close'];sample(before);sample(saved)
    require(saved['learned']==before['learned'],'Exact original raw skills must survive actual native save/close')
    require(raw(last['learned'],before['learned'],before['nativeTick']),'Saved native raw skills require the actual original formatting chain')
    return raw

def verify_motion_intent(row):
    """Original controlled native packet evidence, NOT real keyboard proof."""
    for prefix in ('levitation_motion_no_source','levitation_motion_data_only','levitation_motion_after_cleanup'):
        before,after=row[prefix+'_before'],row[prefix+'_after']
        require(before==after,'Steering data alone cannot change raw native body/resource/custody: '+prefix)
    require(row['levitation_motion_no_source_before']['sources']==row['levitation_motion_after_cleanup_before']['sources']==0
            and row['levitation_motion_data_only_before']['sources']==1,'Packets require their one already paid original source; no source creation')
    source=row['levitation_actual_source_uuid'];require(str(uuid.UUID(source))==source,'Exact original paid controller UUID required')
    command=row['levitation_actual_controlled_motion_command'];accepted=row['levitation_actual_controlled_motion_accepted']
    require(command['session']==row['controls_session'] and command['source']==source and type(command['sequence']) is int and command['sequence']==1
            and command['strafe']==0 and command['forward']==1 and command['jumping'] is True and command['descending'] is False,
            'Exact controlled command on original current native controls/source required')
    for field in ('sequence','strafe','forward','jumping','descending'):
        require(accepted[field]==command[field],'Actual accepted intent differs from original native packet: '+field)
    require(type(accepted['receivedTick']) is int and accepted['receivedTick']==row['levitation_motion_data_only_after']['native_tick'],
            'Only original native receipt clock can time steering TTL')
    force=row['levitation_actual_controlled_direction_force'];expiry=row['levitation_actual_controlled_motion_expiry']
    require(force['owner']==expiry['owner']==row['owner'] and force['body']==expiry['body']==row['levitation_initial']['body']
            and force['input']==accepted and accepted['receivedTick']<force['nativeTick']<=accepted['receivedTick']+4,
            'Later original paid force must consume this same accepted bounded intent in its native TTL')
    vector(force['desired']);vector(expiry['desired'])
    require(force['desired']['x']**2+force['desired']['z']**2>0 and force['desired']['y']>0,
            'Controlled native forward/jump intent must actually reach paid motion planning')
    require(expiry['nativeTick']>=accepted['receivedTick']+5 and expiry['nativeTick']>force['nativeTick']
            and expiry['input']==dict(sequence=0,receivedTick=-1,strafe=0,forward=0,jumping=False,descending=False)
            and expiry['desired']==dict(x=0,y=0,z=0),'Expired native input must become neutral, never renew itself or hold a stale direction')
    for key in ('levitation_motion_without_source_rejected','levitation_original_motion_replay_epoch_rate_rejected','levitation_original_motion_after_cleanup_rejected'):
        require(row[key] is True,'Original native input negative control must pass: '+key)
    return True

def verify_action(row):
    """Synthetic controls can exercise this schema, never qualify native play."""
    owner=row['owner'];require(str(uuid.UUID(owner))==owner,'Canonical original owner required')
    verify_motion_intent(row)
    samples=[row[k] for k in ('levitation_initial','levitation_actual_before_root','levitation_after_root','levitation_before_dismiss','levitation_immediate_after_dismiss','levitation_after_cleanup')]
    first,before,paid,dismiss,immediate,clean=samples;identity=first['body']
    raw=native_skill_observations(row,owner,identity)
    previous=0
    for sample in samples:
        body(sample,owner,identity)
        require(sample['native_tick']>=previous and raw(first['learned'],sample['learned'],sample['native_tick']),'Exact original chronology and witnessed native raw learned custody required')
        previous=sample['native_tick']
    edits=row['levitation_actual_utility_edits'];require(type(edits) is int and edits in (0,1),'Only an actual required native utility wheel edit is allowed')
    require(first['revision']+edits==before['revision'] and all(s['revision']==before['revision'] for s in samples[2:]),'Original acknowledged saved choice only; no action-time setting edit')
    roots=row['levitation_native_roots'];require(isinstance(roots,list) and len(roots)==1,'Exactly one actual original native utility root required')
    root=roots[0];uuid.UUID(root['event'])
    require(root['actor']==owner and root['source_ability']=='sans_soul_levitation' and root['native_tick']==before['native_tick']==paid['native_tick']
            and type(root['actual_paid_mana']) is int and root['actual_paid_mana']>0 and before['mana']-paid['mana']==root['actual_paid_mana'],'Exact positive original native root debit must precede personal force')
    require([s['sources'] for s in samples]==[0,0,1,1,0,0],'One source only during the original paid interval; exact cleanup required')
    require(dismiss['native_tick']-root['native_tick']>=26 and dismiss['native_tick']==immediate['native_tick'] and clean['native_tick']>=immediate['native_tick']+3,'Original paid interval and actual later cleanup chronology required')
    require(dismiss['mana']==immediate['mana']==clean['mana'] and dismiss['position']==immediate['position'] and dismiss['velocity']==immediate['velocity'],'Native dismissal cannot refund, move, erase momentum or take delayed upkeep')
    require(type(row['levitation_native_recovery_at_dismiss']) is int and row['levitation_native_recovery_at_dismiss']>0,'Native root recovery must not be reset by dismissal')
    for field in ('levitation_replayed_root_input_rejected','levitation_original_service_forgery_rejected','levitation_original_cleanup_and_recovery','levitation_no_real_client_or_hover_claim'):
        require(row[field] is True,'Original native negative/cleanup checks and explicit physical-evidence limit are mandatory: '+field)
    motions=row['levitation_native_motions'];require(isinstance(motions,list) and 20<=len(motions)<=128,'Repeated bounded original paid native force observations required')
    previous=root['native_tick']
    for entry in motions:
        motion,actual=entry['motion'],entry['owner'];body(actual,owner,identity)
        require(raw(first['learned'],actual['learned'],actual['native_tick']),'Original force-time body cannot rewrite raw learned skills')
        require(type(motion['nativeTick']) is int and previous<motion['nativeTick']<=dismiss['native_tick'] and 0<=actual['native_tick']-motion['nativeTick']<=1,'Actual current/recent original force samples must advance, not replay')
        previous=motion['nativeTick']
        require(type(motion['work']) is int and 1<=motion['work']<=40 and motion['gravity']==first['gravity'] and all(motion[k] is False for k in ('noGravity','noPhysics','flying')),'Actual force stays within original paid workload and native gravity/physics')
        for key in ('position','before','desired','actualAfter'):vector(motion[key])
        require(motion['owner']==owner and motion['body']==identity,'Exact force-time owner/body must match the original controller observation')
        # Native travel may legitimately advance between force return and the
        # later owner poll. Keep BOTH raw observations without replacing one.
        require(motion['work']>=math.ceil(20*motion['gravity']),'Even zero-intent native personal service must pay for original gravity workload')
    debits=row['levitation_native_upkeep'];require(isinstance(debits,list) and 1<=len(debits)<=32,'Later original opaque native upkeep required')
    events={root['event']};previous=root['native_tick']
    for debit in debits:
        uuid.UUID(debit['event']);require(debit['event'] not in events,'A root or continuing debit cannot be replayed');events.add(debit['event'])
        require(type(debit['native_tick']) is int and previous<debit['native_tick']<=dismiss['native_tick'],'Only actual later native debit chronology is valid');previous=debit['native_tick']
        require(type(debit['actual_paid_mana']) is int and debit['actual_paid_mana']>0 and number(debit['before']) and number(debit['after'])
                and debit['after']>=0 and debit['before']-debit['after']==debit['actual_paid_mana'],'Opaque service must record exact positive native bank subtraction')
    return True

def verify(output,host):
    output=Path(output);require(host['status']=='passed' and host['scenario']=='levitation' and host['development']=='master' and len(host['processes'])==3,'Separate original three-process controlled Master utility profile required')
    rows=[json.loads((output/(s+'-result.json')).read_text(encoding='utf8')) for s in ('seed','adopted','reopened')]
    identities=set();controls=set();archive=None;saved_raw=None
    for stage,row,process in zip(('seed','adopted','reopened'),rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['qualification_scenario']=='levitation' and row['source']==host['source'] and row['run']==host['run'] and row['stage']==stage,'Exact original source/process/stage success required')
        require(row['development']=='master' and row['controlled_mastery_fixture'] is True,'Do not present controlled Expert seed as earned mastery/Authority')
        require(row['world']==str(output/'native-world') and row['owner']==rows[0]['owner'],'Original native world/owner custody required')
        join=row['utility_original_join_serialization'];native_skill_observations(row,row['owner'],join['before']['body'])
        loaded=row['utility_native_before_join']['learned']
        if saved_raw is not None:require(loaded==saved_raw,'Next actual native process must load EXACT raw skills saved by its predecessor; no normalization')
        require(row['learned']==(join['after']['learned'] if stage=='seed' else loaded),'Retain the exact original baseline rather than substituting a later raw snapshot')
        saved_raw=row['utility_native_after_save_and_close']['learned']
        require(row['native_source_arena_real_enclosure'] is True and row['native_source_arena_feet_y']==64,'Original bounded disposable source arena required')
        require(row['native_connection_registered'] is True and row['native_connection_current_listener'] is True and row['native_actual_player_ticks']>=2,'Original registered server connection alone must tick its real PlayerList body')
        identity=(row['pid'],row['process_started']);require(identity not in identities,'Three distinct actual native JVMs required');identities.add(identity)
        require(process['stage']==stage and process['pid']==row['pid'] and process['exit_code']==0 and process['timed_out'] is False,'Host/native process identities and outcomes must agree')
        player=output/'player-files'/stage/(row['owner']+'.dat');require(hashlib.sha256(player.read_bytes()).hexdigest()==process['native_player_sha256'],'Retained exact original native player bytes required')
        if stage!='seed':
            require(row['initial_ready_tick']>0,'Actual native adopted-body readiness required');verify_action(row)
            nonce=row['controls_session'];require(str(uuid.UUID(nonce))==nonce and nonce not in controls,'Real native control nonce must rotate after reopen');controls.add(nonce)
            if archive is None:archive=row['archive_sha256']
            require(row['archive_sha256']==archive,'Original historical migration archive cannot change')
    saved=output/'native-world/data'/('huntersgates_sans_legacy_'+rows[0]['owner']+'.dat')
    require(hashlib.sha256(saved.read_bytes()).hexdigest()==archive,'Native saved migration archive must match original source-specific proof')
    return dict(status='passed',source=host['source'],run=host['run'],distinct_native_processes=3,archive_sha256=archive,scope='Controlled Expert native utility root/opaque paid upkeep/input replay/force/source cleanup and save/reopen custody only. NOT earned progression, actual client translation, high-airborne chaining, physical hover, floating-detector qualification or full Sans acceptance.')
