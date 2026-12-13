"""Sans-only ordinary native save/adopt/reopen/death and paid-source proof.
Never selects a user save, earns a trial, or runs city/transport fixtures.
"""
from pathlib import Path
import argparse,hashlib,json,math,os,re,shutil,subprocess,time,uuid
import world_backup

ROOT=Path(__file__).resolve().parents[1]
STAGES=('seed','adopted','reopened')

def require(value,reason):
    if not value:raise ValueError(reason)

def verify_titan(row):
    """Independent conservative geometry checks plus original native facts."""
    def number(x):return type(x) in (int,float) and math.isfinite(x)
    def vector(v):
        require(isinstance(v,dict) and set(v)=={'x','y','z'} and all(number(x) for x in v.values()),'Finite original Titan beam points required')
        return tuple(v[k] for k in ('x','y','z'))
    def closest(point,start,end):
        delta=tuple(b-a for a,b in zip(start,end));den=sum(x*x for x in delta);require(den>0,'A real Titan beam cannot be a zero-length marker')
        t=max(0,min(1,sum((p-a)*v for p,a,v in zip(point,start,delta))/den));return tuple(a+t*v for a,v in zip(start,delta))
    def distance(point,start,end):return math.dist(point,closest(point,start,end))
    bodies=row['titan_actual_both_bodies'];require(len(bodies)==2 and len(set(bodies))==2 and all(str(uuid.UUID(x))==x for x in bodies)
        and row['titan_actual_off_axis_body'] in bodies,'Two distinct original native Titan bodies, including the actual off-axis body, required')
    frame=row['titan_actual_native_frame'];require(len(frame['nodes'])==1,'One actual Titan cannot be replaced by several Standards')
    node=frame['nodes'][0];require(node['kind']=='TITAN' and node['charge']==24 and node['phase']=='FIRING' and 24<=node['age']<28,'Actual full24tick native Titan charge and original firing phase required')
    start,end=vector(node['origin']),vector(node['end']);box=row['titan_actual_off_axis_bounds'];keys={'minX','minY','minZ','maxX','maxY','maxZ'}
    require(set(box)==keys and all(number(x) for x in box.values()) and all(0<box['max'+k]-box['min'+k]<=8 for k in 'XYZ'),'Actual finite original off-axis native body bounds required')
    center=tuple((box['min'+k]+box['max'+k])/2 for k in 'XYZ');radius=math.hypot((box['maxX']-box['minX'])/2,(box['maxZ']-box['minZ'])/2)
    beam_point=closest(center,start,end)
    # A finite point ON the original segment and an actual point IN the body
    # prove real volume intersection. Requiring the center wrongly rejects a
    # legitimate edge hit even though the native full body was actually hurt.
    body_point=tuple(max(box['min'+k],min(box['max'+k],q)) for k,q in zip('XYZ',beam_point))
    require(distance((center[0],center[2]),(start[0],start[2]),(end[0],end[2]))-radius>.5 and math.dist(beam_point,body_point)<=2,
            'Actual off-axis body must be conservatively outside Standard radius with a real body-surface witness inside Titan radius')
    require(row['titan_native_width']==4 and row['titan_native_weighted_points']==3 and row['earliest_damage_after_native_ticks']>=24,
            'Original native Titan width, weighted capacity and real damage timing required')
    require(type(row['titan_collateral_paid_native_facts']) is int and row['titan_collateral_paid_native_facts']>0 and number(row['titan_collateral_actual_health_lost']) and row['titan_collateral_actual_health_lost']>0,
            'A cosmetic wide frame cannot substitute for actual collateral HP decrease and original paid damage facts')
    require(str(uuid.UUID(row['titan_original_native_event']))==row['titan_original_native_event']
            and all(row[k] is True for k in ('titan_actual_wide_hit_not_standard','titan_no_early_native_damage','titan_explicit_choices_restored_after_cleanup')),
            'Original Titan event, no early native damage and exact explicit type/count cleanup required')
    return True

def verify_precision(row):
    """Strict retained-byte check of the separate actual held native action."""
    def number(value):return type(value) in (int,float) and math.isfinite(value)
    def point(key):
        value=row[key];require(isinstance(value,dict) and set(value)=={'x','y','z'} and all(number(x) for x in value.values()),'Finite original precision coordinates required')
        return tuple(value[k] for k in ('x','y','z'))
    paid,debit=row['precision_paid_native_mana'],row['precision_paid_native_debit']
    require(number(paid) and number(debit) and paid==debit and paid>0,'One original actual precision mana receipt/debit required')
    origin,destination,aim=(point(k) for k in ('precision_actual_origin','precision_actual_destination','precision_actual_aim_point'))
    distance=row['precision_actual_displacement'];horizontal=math.hypot(destination[0]-origin[0],destination[2]-origin[2])
    require(number(distance) and abs(distance-math.dist(origin,destination))<1e-6 and 4<horizontal<5.2 and math.dist(destination,aim)**2<.5,
            'Actual aimed supported precision displacement cannot be a fixed quick blink or edited pose summary')
    ticks=row['precision_held_native_ticks'];require(type(ticks) is int and 6<=ticks<40,'Actual precision input lease must be held and released before its native expiry')
    require(str(uuid.UUID(row['precision_original_event']))==row['precision_original_event'],'Original native precision event identity required')
    require(isinstance(row['precision_actual_raw_before'],str) and row['precision_actual_raw_before']==row['precision_actual_raw_after']
            and type(row['precision_actual_settings_before']) is int and row['precision_actual_settings_before']>=0
            and row['precision_actual_settings_before']==row['precision_actual_settings_after'],'Actual assertion-time precision raw skill/settings custody required')
    require(all(row[k] is True for k in ('precision_unopened_cancelled_release_without_effect','precision_actual_aimed_supported_destination',
            'precision_exact_custody_capacity_cleanup','precision_both_replays_rejected')),'Native precision cancel/unopened release, actual safe landing, cleanup and both replay controls required')
    return True

def digest(path):
    require(path.is_file() and not path.is_symlink(),'Missing or linked evidence '+str(path))
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def read_json(path):
    require(path.is_file() and not path.is_symlink() and 0<path.stat().st_size<=16*1024*1024,'Bounded original JSON required '+str(path))
    return json.loads(path.read_text(encoding='utf-8'))

def write(path,data):
    path.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')

def git(*args):
    env=os.environ.copy()
    for key in ('GIT_DIR','GIT_WORK_TREE','GIT_INDEX_FILE'):env.pop(key,None)
    return subprocess.check_output(['git',*args],cwd=ROOT,env=env)

def exact_source(source):
    require(re.fullmatch('[0-9a-f]{40}',source) and git('rev-parse','HEAD').decode().strip()==source,'Exact immutable committed Sans source required')
    require(not git('diff','--name-only') and not git('diff','--cached','--name-only'),'Tracked source changed during native qualification')

def verify_manifest(path,source):
    exact_source(source);m=read_json(path)
    require(m['schema']==1 and 'no-cities-no-transport' in m['runtime_profile'],'Sans-only prepared profile required')
    require(len(m['source_files'])>100 and len(m['compiled_files'])>100,'Full prepared source/bytecode inventory required')
    for field in ('source_files','compiled_files'):
        for name,expected in m[field].items():
            relative=Path(name);require(not relative.is_absolute() and '..' not in relative.parts,'Invalid native manifest path')
            require(digest(ROOT/relative)==expected,'Changed native manifest input '+name)
            if field=='source_files':
                require(hashlib.sha256(git('show',source+':'+name)).hexdigest()==expected,'Prepared source differs from its exact Git blob '+name)
    for name,expected in m['launch']['argument_files_sha256'].items():require(digest(ROOT/name)==expected,'Changed ModDev launch arguments')
    for mod in m['runtime_mods']:require(digest(ROOT/'addon/.runtime-libs'/mod['name'])==mod['sha256'],'Changed pinned native runtime')
    require(any(name.endswith('/NativeSansRangedJourneyServer.class') for name in m['compiled_files']),'Actual Sans native server was not compiled')
    return m

def tree_hashes(world):
    result={}
    for path in sorted(world.rglob('*')):
        require(not path.is_symlink(),'Linked native world input')
        if path.is_file() and path.name!='session.lock':result[path.relative_to(world).as_posix()]=digest(path)
    return result

def reserve(directory):
    require(shutil.disk_usage(directory).free>=4*1024**3,'Unchanged 4GiB native disk reserve required')

def native_adopt(kind,world,backup,java,launch,output):
    helper,marker=(('com.huntersandgates.progression.SharedProgressionAdoption','HG_SHARED_PROGRESSION_ADOPTION ')
                   if kind=='shared' else ('com.huntersandgates.families.sans.ranged.RangedKitAdoption','HG_SANS_RANGED_WORLD_ADOPTION '))
    cp=output/(kind+'-offline-classpath.args')
    cp.write_text('-classpath\n"'+os.pathsep.join(launch['offline_classpath']).replace('\\','/')+'"\n',encoding='utf-8')
    def invoke(apply):
        command=[str(java),'@'+str(cp),helper,'--world',str(world)]
        if apply:command+=['--backup',str(backup),'--apply']
        result=subprocess.run(command,cwd=ROOT/'addon',capture_output=True,text=True,timeout=120)
        (output/(kind+('-apply.log' if apply else '-preflight.log'))).write_text(result.stdout+result.stderr,encoding='utf-8')
        require(result.returncode==0,'Original offline '+kind+' adoption helper failed')
        rows=[line[len(marker):] for line in result.stdout.splitlines() if line.startswith(marker)]
        require(len(rows)==1,'Exactly one original native adoption receipt required');return json.loads(rows[0])
    require(invoke(False).get('status')=='PREFLIGHT_ONLY','Fresh native adoption preflight required')
    reserve(output);world_backup.create(world,backup);world_backup.verify(backup)
    before=tree_hashes(world);receipt=invoke(True);after=tree_hashes(world)
    require(receipt.get('status')=='ADOPTED_FOR_NEXT_START','Original offline metadata adoption did not commit')
    policy='data/huntersgates_world_powers.dat'
    require(before.keys()==after.keys() and before[policy]!=after[policy]
            and all(before[name]==after[name] for name in before if name!=policy),'Offline adoption changed an original player, region or other world file')
    write(output/(kind+'-adoption.json'),{'native_receipt':receipt,'before':before,'after':after})

def verify_lifecycle_results(output,host):
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='advanced' and host['scenario']=='lifecycle' and len(host['processes'])==3,'Separate original controlled Advanced lifecycle processes required')
    require(len({(r['pid'],r['process_started']) for r in rows})==3,'Lifecycle needs three distinct native JVMs')
    require(len({r['owner'] for r in rows})==len({r['world'] for r in rows})==len({r['learned'] for r in rows})==1,'Lifecycle must retain original physical-world custody and native learned history')
    archive=None;sources=set()
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==process['stage']==stage and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],'Wrong lifecycle native process/source/run')
        require(process['exit_code']==0 and not process['timed_out'] and row['world']==str(output/'native-world') and str(uuid.UUID(row['owner']))==row['owner'],'Failed or foreign lifecycle native process/world')
        require(row['development']=='advanced' and row['controlled_mastery_fixture'] is True and row['qualification_scenario']=='lifecycle' and row.get('native_source_arena_real_enclosure') is True and row['native_source_arena_feet_y']==64,'Lifecycle fixture is explicit controlled native work, never earned progress')
        require(digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],'Lifecycle original player/log bytes changed')
        if stage=='seed':continue
        require(row['initial_ready_tick']>0 and row['gaster_lifecycle_native_entry_price']==row['gaster_lifecycle_entry_native_debit']>0 and row['gaster_lifecycle_native_cooldown_at_entry']>0 and row.get('gaster_lifecycle_no_source_before_entry') is True,'Actual original custody and paid native lifecycle admission required')
        controller=row['gaster_lifecycle_source'];require(str(uuid.UUID(controller))==controller and controller not in sources,'Lifecycle cannot resurrect the earlier saved native source');sources.add(controller)
        if archive is None:archive=row['archive_sha256']
        require(row['archive_sha256']==archive and re.fullmatch('[0-9a-f]{64}',archive),'Lifecycle historical archive custody changed')
        if stage=='adopted':
            require(row['gaster_lifecycle_last_live_elapsed_native_ticks']>=1022 and row['gaster_lifecycle_last_live_source_age']>=1022
                    and 1023<=row['gaster_lifecycle_expired_elapsed_native_ticks']<=1026 and row['gaster_lifecycle_upkeep_payments']==51 and row['gaster_lifecycle_actual_upkeep_mana']>0
                    and row['gaster_lifecycle_paid_charge_hits']>0 and row.get('gaster_lifecycle_exact_finite_expiry') is True and row.get('gaster_lifecycle_no_post_expiry_debits') is True,'Original live source must pay all51 maintenance cycles and actually reach/expire at its finite native lifetime')
        else:
            require(0<row['gaster_lifecycle_death_elapsed_native_ticks']<8 and row['replacement_ready_tick']>row['initial_ready_tick']
                    and all(row.get(k) is True for k in ('gaster_lifecycle_death_during_paid_charge','gaster_lifecycle_old_session_cannot_recast','gaster_lifecycle_actual_death_source_cleanup','gaster_lifecycle_new_body_fresh_custody','gaster_lifecycle_unfinished_charge_revoked')),
                    'Actual native death must revoke the unfinished paid charge and original source/session; replacement must repeat native disk custody without free work')
    require(digest(output/'native-world/data'/('huntersgates_sans_legacy_'+rows[0]['owner']+'.dat'))==archive,'Lifecycle original archive bytes changed')
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':archive,'scenario':'lifecycle',
            'scope':'Separate controlled original-native finite Gaster lifetime/paid upkeep/real death and fresh body custody. Does not replace combat journeys or qualify earned Job/trials/rendered/full Sans.'}

def verify_gravity_results(output,host):
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='advanced' and host['scenario']=='gravity' and len(host['processes'])==3,'Separate original controlled Advanced gravity processes required')
    require(len({(r['pid'],r['process_started']) for r in rows})==3 and len({r['owner'] for r in rows})==len({r['world'] for r in rows})==len({r['learned'] for r in rows})==1,'Gravity needs original distinct processes with unchanged world/owner/learned custody')
    archive=None
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==process['stage']==stage and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],'Wrong gravity native process/source/run')
        require(process['exit_code']==0 and not process['timed_out'] and row['world']==str(output/'native-world') and str(uuid.UUID(row['owner']))==row['owner'],'Failed or foreign gravity native process/world')
        require(row['development']=='advanced' and row['controlled_mastery_fixture'] is True and row['qualification_scenario']=='gravity' and row.get('native_source_arena_real_enclosure') is True and row['native_source_arena_feet_y']==64,'Gravity fixture is explicit controlled native work, never earned progress')
        require(digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],'Gravity original player/log bytes changed')
        if stage=='seed':continue
        require(row['initial_ready_tick']>0 and row.get('native_gravity_all_four_actions') is True and row.get('native_gravity_full_resistance_rejected_without_payment') is True,'Original fresh physical body readiness and all four actual gravity actions required')
        if archive is None:archive=row['archive_sha256']
        require(row['archive_sha256']==archive and re.fullmatch('[0-9a-f]{64}',archive),'Gravity historical archive custody changed')
        actions=row['native_gravity_actions'];require([x['action'] for x in actions]==['WELL','CRUSH','REPULSION','GRIP'],'Every actual deliberately selected native gravity action required')
        require(len({x['original_target'] for x in actions})==4,'Each action isolates its own real original native body')
        for action in actions:
            require(action['native_entry_price']==action['native_debit']>0 and 6<=action['first_motion_after_native_ticks']<40 and action['actual_displacement']>.01
                    and all(action.get(k) is True for k in ('original_flags_preserved','source_control_capacity_released','native_input_replay_rejected')),
                    'Actual native gravity requires positive exact debit, charged physical movement, original flags, native source/control/capacity release and no replay')
            require(action['samples'] and len(action['samples'])<=80,'Bounded original native physics samples required')
            if action['action']=='CRUSH':require(action['actual_health_lost']>0 and action['paid_native_damage_facts']>0 and action['peak_lift']>.5 and action.get('actual_lift_and_slam_before_damage') is True,'Crush requires real lift/downward native impulse/supported landing and attributable paid damage')
            else:require(action['directional_displacement']>.1 and action.get('no_hidden_damage') is True,'Native gravity displacement must follow the selected direction without hidden damage')
    require(digest(output/'native-world/data'/('huntersgates_sans_legacy_'+rows[0]['owner']+'.dat'))==archive,'Gravity original archive bytes changed')
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':archive,'scenario':'gravity',
            'scope':'Separate controlled original-native four gravity actions/paid physical bodies/real Crush landing. Does not replace combat/lifecycle or qualify earned Job/trials/rendered/full Sans.'}

def verify_learning_results(output,host):
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='beginner' and host['scenario']=='learning' and len(host['processes'])==3,'Separate ordinary Beginner native learning journey required')
    require(len({(r['pid'],r['process_started']) for r in rows})==3,'Learning needs three original distinct native JVMs')
    expected={'Bone Barrage','Gaster Blaster','Hunter Shortcut','Hunter Soul Grip','Hunter Emergency Shortcut'}
    original={'Bone Barrage','Gaster Blaster','Hunter Shortcut'}
    def names(raw):
        require(isinstance(raw,str) and len(raw)<65536,'Bounded original native learned string required')
        values=[v for v in re.split('[.,]',raw) if v]
        require(len(values)==len(set(values)),'Duplicate native baseline learning')
        return set(values)
    archive=None
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==process['stage']==stage and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],'Wrong original learning process/source/run')
        require(process['exit_code']==0 and not process['timed_out'] and row['world']==str(output/'native-world') and row['owner']==rows[0]['owner'] and str(uuid.UUID(row['owner']))==row['owner'],'Failed or foreign native learning player/world')
        require(row['development']=='beginner' and row['controlled_mastery_fixture'] is False and row['qualification_scenario']=='learning' and row.get('native_source_arena_real_enclosure') is True and row['native_source_arena_feet_y']==64,'Learning cannot use Advanced mastery fixtures or replace another scenario')
        require(digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],'Original native learning player/log bytes changed')
        before=names(row['learning_before']);after=names(row['learning_after'])
        if stage=='seed':
            require(row.get('learning_seed_uses_original_owner_only') is True and before==after==original,'Seed must use only the original normal owner for the three legacy awakening roots')
        else:
            require(row['initial_ready_tick']>0 and 0<=row['learning_elapsed_native_ticks']<100 and after==expected and before==(original if stage=='adopted' else expected),'Normal original periodic learning and exact reopen custody required')
            require(all(row.get(k) is True for k in ('learning_original_periodic_owner','learning_original_skills_preserved','learning_only_five_consolidated_roots','learning_baseline_usable_before_job','learning_native_job_still_locked')),'Baseline roots must be normally learned/usable without issuing a job/trial/Authority')
            require(row['learning_actual_skill_points']==7 and row['learning_actual_level']==10 and row['learning_native_denial']=='Complete the native Job Change quest, level and points requirements before entering.','Normal learning must retain native SP/level and the genuine native Job Change gate')
            require(re.fullmatch('[0-9a-f]{64}',row['archive_sha256']) and (archive is None or row['archive_sha256']==archive),'Learning must preserve the original migration archive')
            archive=row['archive_sha256']
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':archive,'scenario':'learning','scope':'Actual original periodic native starter learning, preservation/reopen and locked native Job Change only; controlled awakening/level10, not earned level/mastery, six-chamber combat or Authority acceptance.'}

def verify_native_job_results(output,host):
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='beginner' and host['scenario']=='native-job' and len(host['processes'])==3,'Separate original native Job Change path with no seeded mastery required')
    require(len({(r['pid'],r['process_started']) for r in rows})==3 and len({r['owner'] for r in rows})==len({r['world'] for r in rows})==1,'Original native quest must retain one player/world across three distinct Main JVMs')
    historical=None
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==process['stage']==stage and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],'Wrong native Job Change process/source/run')
        require(process['exit_code']==0 and not process['timed_out'] and row['world']==str(output/'native-world') and str(uuid.UUID(row['owner']))==row['owner'],'Failed or foreign native job process/world')
        require(row['development']=='beginner' and row['controlled_mastery_fixture'] is False and row['qualification_scenario']=='native-job','Native Job Change cannot use seeded earned mastery or replace another journey')
        require(digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],'Original native job player/log bytes changed')
        if stage=='seed':
            require(row.get('native_job_seed_original_level_owner') is True and row['native_job_seed_original_point_investment']==113 and row['native_job_seed_real_stat_budget']=={'level':40,'strength':40,'agility':40,'perception':40,'vitality':93,'intelligence':100,'durability':40,'unspent_points':7},'Controlled level40 fixture must use original native automatic growth and debit its real available stat points')
            continue
        require(row['initial_ready_tick']>0 and row.get('native_job_weaponless') is True and 0<len(row['native_job_observations'])<=256,'Actual original custody, empty native hand and bounded native quest observation required')
        require(row.get('native_job_input_phase')=='ORIGINAL_SERVER_PRE_TICK','Original Job driver inputs must precede world/passive work without manually ticking a body')
        require(re.fullmatch('[0-9a-f]{64}',row['archive_sha256']) and (historical is None or historical==row['archive_sha256']),'Original native job migration archive changed')
        historical=row['archive_sha256']
        if stage=='adopted':
            require(all(row.get(k) is True for k in ('native_job_original_entry','native_job_original_quest_defeated','native_job_original_return_portal','native_job_no_premature_claim')),'Actual original quest entry/boss/advancement/return must precede replacement admission')
            require(row['native_job_original_quest_points']>=row['native_job_original_required_points']>0 and row['native_job_actual_paid_hits']>0 and row['native_job_actual_paid_damage']>0,'Original native quest must earn real required points and attributable paid damage')
            require(row['native_job_observations'][0]['points']==0,'Native quest points cannot be preseeded')
        else:
            require(row.get('native_job_basic_resistance_after_claim') is True,'Basic resistance requires an actual completed native claim')
            require(row.get('native_job_durable_after_claim_no_replay') is True,'Claimed native job must retain the durable checkpoint and reject replay')
            root,upkeep=row['manifest_root'],row['manifest_upkeep']
            for payment in (root,upkeep):
                require(type(payment) is dict and all(type(payment[k]) is str and str(uuid.UUID(payment[k]))==payment[k] for k in ('event','source')),'Original source and payment UUIDs required')
                require(type(payment['tick']) is int and payment['tick']>0 and all(type(payment[k]) in (float,int) and math.isfinite(payment[k]) and payment[k]>=0 for k in ('before','after','paid'))
                        and payment['paid']>0 and payment['paid']==int(payment['paid']) and payment['before']-payment['after']==payment['paid'],'Original positive integral Manifestation debit required')
            require(root['source']==upkeep['source'] and root['event']!=upkeep['event'] and upkeep['tick']==root['tick']+20
                    and row.get('manifest_dismissed_without_refund') is True,'Same source, distinct maintenance debit and no refund required')
            receipts=[r for r in row['native_job_actual_root_mana_receipts'] if r['source_ability']=='sans_authority']
            require(len(receipts)==1 and receipts[0]['actor']==row['owner'] and receipts[0]['event']==root['event']
                    and receipts[0]['observed_native_server_tick']==root['tick'] and receipts[0]['actual_paid_mana']==root['paid'],'Original player root receipt must match Manifestation')
            require(all(row.get(k) is True for k in ('native_job_original_eligibility_reopened','native_job_six_real_chambers','native_job_original_selection_and_finish','native_job_no_authority_grant','native_job_completed_certificate_rejected_during_custody_retirement','native_job_actual_claim_after_fresh_custody')),'Persisted real prerequisites, all six chambers, original selection/finish and no unearned Authority required')
            require(row['native_job_actual_identity']=='huntersgates:soul_warden' and row['native_job_actual_job']>0,'Actual original stable native Vessel assignment required')
            required={'GASTER':2,'BONES':2,'GRAVITY':1,'EVASION':1,'COMBINED':3,'GUARDIAN':1}
            require(set(row['native_job_actual_chambers'])==set(required) and set(row['native_job_original_chamber_enemies'])==set(required),'Each genuine chamber must retain its actual original bodies')
            ids=[]
            for chamber,count in required.items():
                actors=row['native_job_original_chamber_enemies'][chamber];require(len(actors)==count and all(str(uuid.UUID(a))==a for a in actors),'Wrong original chamber enemy custody');ids+=actors
            require(len(ids)==len(set(ids))==10,'No copied/replaced original body can certify another chamber')
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':historical,'scenario':'native-job','scope':'Actual original native quest and replacement six chambers/original Vessel selection only. Initial awakening/level40/resources are controlled; no earned level/mastery history, later Authority/trial/rendered/full Sans acceptance.'}

def verify_melee_results(output,host):
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='beginner' and host['scenario']=='melee' and len(host['processes'])==3,'Separate actual native melee proof requires three completed original processes')
    require(len({(r['pid'],r['process_started']) for r in rows})==3 and len({r['owner'] for r in rows})==len({r['world'] for r in rows})==1,'Original owner/world must persist across separate native melee processes')
    from verify_sans_melee_raw_custody import verify_raw_processes
    verify_raw_processes(rows)
    historical=None;enemies=set()
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==process['stage']==stage and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],'Wrong original melee process identity/source')
        require(row['qualification_scenario']=='melee' and row['development']=='beginner' and row['controlled_mastery_fixture'] is False and process['exit_code']==0 and not process['timed_out'],'No other journey/mastery fixture can stand in for actual native melee')
        require(row['world']==str(output/'native-world') and str(uuid.UUID(row['owner']))==row['owner'] and digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],'Original native melee player/log/world bytes changed')
        if stage=='seed':
            canonical=row['native_seed_skill_canonicalization']
            expected={'Bone Barrage','Hunter Shortcut','Gaster Blaster','Hunter Emergency Shortcut','Hunter Soul Grip'}
            resources=canonical['after_resources']
            require(canonical['original_owner']=='JobSkillManager.syncJobSkills'
                    and canonical['before_format']=='.'+canonical['after_format']
                    and canonical['post_join_format']==canonical['saved_format']==row['learned']==canonical['before_format']
                    and canonical['before_skills']==canonical['after_skills'] and len(canonical['after_skills'])==5
                    and canonical['post_join_skills']==canonical['after_skills']
                    and set(canonical['after_skills'])==expected
                    and canonical['after_skills']==[name for name in row['learned'][1:].split(',') if name]
                    and canonical['before_resources']==resources and set(resources)=={'level','points','job','mp','maximum'}
                    and all(type(value) in (int,float) and math.isfinite(value) for value in resources.values())
                    and resources['level']==10 and resources['points']==7 and resources['job']==0 and 0<=resources['mp']<=resources['maximum'] and resources['maximum']>0,
                    'Fresh native melee seed must prove the original serializer and actual native login/save bytes; exact later skill bytes and resource/skill custody remain mandatory')
            continue
        require(row['initial_ready_tick']>0 and re.fullmatch('[0-9a-f]{64}',row['archive_sha256']) and (historical is None or historical==row['archive_sha256']),'Actual original saved actor custody/archive required')
        historical=row['archive_sha256'];enemy=row['melee_original_enemy'];require(str(uuid.UUID(enemy))==enemy and enemy not in enemies,'Original distinct live native enemy required in each process');enemies.add(enemy)
        require(row['melee_paid_native_mana']==row['melee_paid_native_debit']>0 and row['melee_actual_displacement']>.5 and 0<=row['melee_original_attack_clock']<=4 and row['melee_original_recovery']>0,'Actual native melee readiness, paid original bank and actual movement required')
        require(row['melee_actual_defense_tick_phase']=='BEFORE_WORLD','Actual native melee defense must observe preparation before world/AI/controller work')
        move=row['melee_actual_paid_movement'];require(move['moved'] is True and move['result']=='CURRENT' and enemy in move['originalThreatSources'],'Actual original melee source must belong to the paid native movement')
        root=row['melee_root_motion_per_tick']
        require(row.get('melee_root_motion_original_observation') is True and row['melee_root_motion_original_body']==enemy
                and row['melee_root_motion_native_tick']==move['nativeTick'] and isinstance(root,list) and 4<=len(root)<=8
                and all(type(v) in (int,float) and math.isfinite(v) and 0<=v<=8 for v in root)
                and root[-1]>0 and root==sorted(root),'Actual same-tick original native body must supply the bounded authored movement curve; velocity-only or unrelated geometry cannot stand in')
        require(type(row['melee_full_observed_contact_ticks']) is int and len(root)<=row['melee_full_observed_contact_ticks']<=8
                and row.get('melee_original_observation_scope_retired') is True,'One native paid escape must outlast the complete observed contact window and retire its private one-cast observation scope')
        packet=row['melee_native_relative_step_packet'];wire=packet['wire_delta'];actual=packet['actual_delta']
        require(row.get('melee_ordinary_native_sync_unmodified') is True and row.get('melee_paid_sync_scope_retired') is True and row.get('melee_paid_step_no_owner_velocity_packet') is True and move['kind']=='STEP' and packet['relative_axes']==['X','Y','Z']
                and type(packet['teleport_id']) is int and 0<=packet['teleport_id']<2147483647 and packet['original_native_acknowledged'] is True,
                'Paid native step must preserve XYZ relative packet semantics and original ACK; ordinary native synchronization must remain unchanged')
        require(all(type(v.get(axis)) in (int,float) and math.isfinite(v[axis]) for v in (wire,actual,move['origin'],move['positionAfter']) for axis in ('x','y','z'))
                and sum(wire[a]**2 for a in ('x','y','z'))>.25
                and all(abs(wire[a]-actual[a])<1e-6 and abs(wire[a]-(move['positionAfter'][a]-move['origin'][a]))<1e-6 for a in ('x','y','z')),
                'Original relative wire displacement must equal actual paid body movement, never zero offsets or a copied unrelated packet')
        require(row['melee_actual_native_enemy_ticks']>=5 and row['melee_positive_no_native_health_loss'] is True and row['melee_disabled_actual_health_lost']>0 and row['melee_disabled_original_incoming_events']>0,'Real native opponent ticks/escape and real damage with defense disabled required')
        require(row['melee_original_ai_physics_and_damage_preserved'] is True and row['melee_original_automatic_preference_restored'] is True and row['melee_disabled_no_payment_or_free_defense'] is True,'No AI/physics/damage bypass, new debit/immunity or silent saved preference reset in negative control')
        require(row.get('melee_default_runtime_present_before_payment') is True,'Automatic native defense must be armed without a prior ranged cast or diagnostic runtime creation')
        require(row.get('legacy_native_chance_dodge_retired') is True and row.get('legacy_native_chance_dodge_caller_entry_rejected') is True
                and type(row.get('legacy_native_chance_dodge_actual_calls')) is int and row['legacy_native_chance_dodge_actual_calls']>0,
                'Actual native incoming hit must retire the adopted Sans unpaid random cancellation/unchecked teleport; caller observations cannot substitute')
        require(row.get('ordinary_mastery_no_optional_observer') is True and row['ordinary_mastery_actual_health_lost']>0 and row['ordinary_mastery_paid_native_mana']>0
                and row['ordinary_mastery_after_tick']>row['ordinary_mastery_before_tick'] and row.get('ordinary_mastery_original_evidence_changed') is True,'Actual useful paid ordinary combat must change the existing native mastery evidence without installing an optional observer')
        require(row.get('ordinary_karma_original_confirmed_damage_only') is True and row['ordinary_karma_before']==0
                and type(row['ordinary_karma_after']) in (int,float) and math.isfinite(row['ordinary_karma_after'])
                and 0<row['ordinary_karma_after']<=min(2,row['ordinary_mastery_actual_health_lost']*.1)+1e-6,
                'Only actual confirmed original paid damage can create finite native Karma, without optional observers or fabricated evasion marks')
        require(row.get('hostile_karma_actual_native_hit') is True and row.get('hostile_karma_fabricated_entry_rejected') is True
                and row.get('hostile_karma_paid_outgoing_after')==0
                and type(row.get('hostile_karma_after')) in (int,float) and math.isfinite(row['hostile_karma_after'])
                and 0<row['hostile_karma_after']<=min(2,row['melee_disabled_actual_health_lost']*.1)+1e-6,
                'Actual original hostile incoming damage must create bounded separately attributed Karma, reject fabricated entry, and never impersonate paid outgoing damage')
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':historical,'scenario':'melee','scope':'Audited native melee perception, actual paid escape/disabled-defense hit, and existing mastery owner receiving real unobserved paid damage. Controlled starting character and vanilla regression target; not earned level/trial history, all attacks, rendered or full Sans acceptance.'}

def verify_association(output,host):
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='beginner' and len(host['processes'])==3,'Three completed Association processes required')
    require(len({(r['pid'],r['process_started']) for r in rows})==3,'Reuse of a native process')
    require(rows[2]['native_cast_cost']>0 and rows[2]['native_hit_loss']>0 and rows[2]['starter_mastery_outcomes']==1,'Missing fresh paid combat or duplicate mastery')
    require(rows[0]['initial_station'] and rows[0]['station_removed'] and rows[0]['report_received'] and rows[1]['respawned'],'Missing evaluation, report or respawn')
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['stage']==stage and row['status']=='passed' and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],'Foreign Association result')
        require(process['exit_code']==0 and not process['timed_out'] and row['world']==str(output/'native-world') and row['owner']==rows[0]['owner'] and str(uuid.UUID(row['owner']))==row['owner'],'Failed or foreign Association process')
        require(digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],'Changed Association evidence')
        require(row['qualification_scenario']=='association' and not row['controlled_mastery_fixture'] and row['receipt']==rows[0]['receipt'] and str(uuid.UUID(row['receipt']))==row['receipt'],'Receipt changed or controlled character')
        require(row['npc_rejected'] and row['rank']==1 and row['quest_points']==0 and not row['quest_finished'] and row['starter_count']==5 and row['native_actual_player_ticks']>=2,'Wrong starter capabilities or fabricated qualification')
        require(row['concealment_confirmed'] is True,'Original concealed mode required before combat')
    final=rows[-1]
    require(0<=final['unarmed_slot']<9 and final['original_inventory_preserved'] is True,'Must preserve original inventory when selecting an empty hand')
    require(final['useful_starter_outcomes']==4 and final['copied_control_rejected'] is True and final['starter_cleanup'] is True,'Untrusted control evidence or surviving starter source')
    require(all(final[name+'_paid']>0 for name in ('bone_barrage','sans_soul_grip','shortcut'))
            and final['starter_bone_damage']>0 and final['starter_blue_impulses']>0 and final['starter_shortcut_distance']>=2,
            'All additional unarmed starter payments and actual effects required')
    require(rows[-1]['automatic_confirmed'] is True,'Paid attack must run under deliberately selected Automatic with private identity')
    return dict(status='passed',source=host['source'],run=host['run'],scenario='association',distinct_native_processes=3,scope='Fresh native evaluator, real policy and identity, five learned roots, quest isolation, death and disk custody. Paid unarmed beginner attacks, gravity and Shortcut. Evasion and higher achievements have separate checks.')

def verify_results(output,host):
    if host.get('scenario')=='association':return verify_association(output,host)
    if host.get('scenario')=='eye':
        import verify_sans_awakened_eye as eye
        return eye.verify(output,host)
    if host.get('scenario')=='levitation':
        import verify_sans_personal_levitation as levitation
        return levitation.verify(output,host)
    for stage in STAGES:
        row=read_json(output/(stage+'-result.json'))
        require(row.get('native_connection_registered') is True and row.get('native_connection_current_listener') is True and row.get('native_actual_player_ticks',0)>=2,'Original native server connection/current listener must actually tick the physical player body in every process')
    if host.get('scenario')=='native-job':return verify_native_job_results(output,host)
    if host.get('scenario')=='melee':return verify_melee_results(output,host)
    if host.get('scenario')=='learning':return verify_learning_results(output,host)
    if host.get('scenario')=='gravity':return verify_gravity_results(output,host)
    if host.get('scenario')=='lifecycle':return verify_lifecycle_results(output,host)
    require(host.get('scenario','combat')=='combat','Unknown native Sans qualification scenario')
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and len(host['processes'])==3,'All three native processes must complete')
    identities=set();controls=set();archive=None;learned=None
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==stage and row['source']==host['source'] and row['run']==host['run'],'Wrong or failed native process evidence')
        require(row.get('qualification_scenario','combat')=='combat','Lifecycle cannot replace the original combat journey')
        require(row.get('native_source_arena_real_enclosure') is True and row['native_source_arena_feet_y']==64,'Physical enclosed disposable source arena required; ambient combat cannot substitute for a native source')
        require(process['stage']==stage and row['pid']==process['pid'] and process['exit_code']==0 and not process['timed_out'],'Host/native process identities or exit outcomes disagree')
        identity=(row['pid'],row['process_started']);require(identity not in identities,'Must use distinct native JVMs');identities.add(identity)
        require(row['world']==str(output/'native-world') and row['owner']==rows[0]['owner'] and str(uuid.UUID(row['owner']))==row['owner'],'Native world and original owner must persist')
        if learned is None:learned=row['learned']
        require(row['learned']==learned,'Original native learned list changed across save/adoption/reopen')
        player=output/'player-files'/stage/(row['owner']+'.dat');require(digest(player)==process['native_player_sha256'],'Retained original native player file changed')
        if stage!='seed':
            require(row['initial_ready_tick']>0 and row['paid_native_mana']>0 and row['paid_native_debit']==row['paid_native_mana']
                    and row['native_cooldown_at_commit']>0 and row['paid_damage_facts']>0 and row['actual_health_lost']>0
                    and row['earliest_damage_after_native_ticks']>=8,'Missing native custody/payment/charge/damage proof')
            require(row.get('settings_only_native_wheel') is True and row['settings_revision_after']==row['settings_revision_before']+1,'A settings-only native wheel must complete its actual revision check without casting')
            require(all(row.get(k) is True for k in ('manual_settings_original_lease_without_cast','manual_settings_replay_and_unknown_rejected','manual_settings_exact_choices_restored','manual_settings_native_menu_uses_current_session')),'Actual manual edit/restore, replay rejection and the adopted native menu route are mandatory; no cast or retired menu may substitute')
            require(row.get('basic_resistance_absent_before_job') is True,'Baseline character cannot have post-Job resistance')
            require(row.get('manifestation_pre_job_tap_refused') is True,'Native Manifestation input must be refused before Job Change')
            require(all(row.get(k) is True for k in ('verdict_original_wheel_choice_without_entitlement','verdict_original_unearned_tap_rejected_without_effect','verdict_original_authority_choice_restored')),'Actual original Authority selection/tap/refusal/restore cannot grant native entitlement, payment, damage or progression')
            require(all(row.get(k) is True for k in ('focus_native_original_reticle_body','focus_native_replay_rejected','focus_native_clear_without_source_or_debit')),'Actual original native focus press, replay rejection and resource-free clear are mandatory')
            nonce=row['controls_session'];require(str(uuid.UUID(nonce))==nonce and nonce not in controls,'Native connection control nonce must rotate across processes');controls.add(nonce)
            require(row.get('gaster_retained_preparation_only') is True and 0<row['gaster_retained_points']<=72
                    and row['gaster_retained_next_volley_price']>0 and row['gaster_retained_maintenance_price']>0,
                    'An original real paid source must price future work without freeing occupied capacity or granting effects')
            require(row['gaster_persistent_entry_price']>0 and row['gaster_persistent_upkeep_debit']>0 and row['gaster_persistent_firing_debit']>0
                    and row['gaster_persistent_actual_debit']==row['gaster_persistent_entry_price']+row['gaster_persistent_upkeep_debit']+row['gaster_persistent_firing_debit']
                    and row['gaster_persistent_forecast_due_second']>0 and row['gaster_persistent_native_recovery_wait_ticks']>=1
                    and row['gaster_persistent_continued_native_hits']>=2 and row['gaster_persistent_elapsed_native_ticks']>40 and row['gaster_persistent_min_charge_ticks']>=8
                    and row['gaster_persistent_requested_mode']==('PURSUE' if host.get('development','beginner')=='advanced' else 'STATION')
                    and all(row.get(k) is True for k in ('gaster_persistent_pause_paid_finish_only','gaster_persistent_manual_mode_and_paid_recall',
                        'gaster_persistent_one_root_receipt','gaster_persistent_shared_capacity_retained','gaster_persistent_exact_cleanup','gaster_persistent_no_free_resurrection','gaster_persistent_shared_upkeep_forecast_only','gaster_persistent_paused_native_idle_frame')),
                    'Actual explicit sustained Gaster must pay separate upkeep/firing, charge and hit beyond finite entry, retain shared capacity, honor mode/pause/recall, and dismiss without resurrection')
            if stage=='adopted':require(row.get('gaster_persistent_actual_dismiss_input') is True,'Actual original input must dismiss a paid persistent source')
            if stage=='reopened':require(row.get('gaster_persistent_low_mp_retired_without_payment') is True
                    and row['gaster_persistent_low_mp_fixture_native_debit']>0 and 0<=row['gaster_persistent_low_mp_bank']<row['gaster_persistent_low_mp_protected_reserve'],
                    'Actual insufficient native bank must retire continued Gaster without another debit, refund, free work or held shared capacity')
            if host.get('development')=='advanced':verify_titan(row)
            if host.get('development')=='advanced':require(row['bone_naturally_stationary_ticks_before_cast']>=8 and 0<row['bone_natural_settling_ticks']<60
                    and row.get('bone_natural_setup_no_motion_or_payment') is True,'Original Advanced body must naturally settle before the stationary Bone proof, without forced movement or free funding')
            require(row.get('bone_preparation_only') is True and row['bone_preparation_native_price']>0 and 0<row['bone_preparation_points']<=384,
                    'Actual native bone preparation must remain bounded and priced; this is not proof of a bone attack')
            require(row['bone_paid_native_mana']>0 and row['bone_paid_native_debit']==row['bone_paid_native_mana']
                    and row['bone_paid_damage_facts']>0 and row['bone_actual_health_lost']>0 and row['bone_earliest_damage_after_native_ticks']>=8
                    and row.get('bone_source_expired_and_capacity_released') is True and row.get('bone_input_replay_rejected') is True,
                    'Actual native Bone payment, charge, damage, exact cleanup and replay rejection are required')
            require(row['shortcut_paid_native_mana']>0 and row['shortcut_paid_native_debit']==row['shortcut_paid_native_mana'] and row['shortcut_actual_displacement']>1
                    and row.get('shortcut_observer_saw_pre_movement_position') is True and row.get('shortcut_source_and_capacity_released') is True
                    and row.get('shortcut_original_world_preserved') is True and row.get('shortcut_input_replay_rejected') is True,
                    'Actual personal Shortcut requires original native debit/commit before displacement, original body/world, replay rejection and exact source cleanup')
            verify_precision(row)
            require(row.get('evasion_preparation_only') is True and row['evasion_preparation_native_price']>0 and row['evasion_preparation_kind'] in ('STEP','SHORTCUT')
                    and row.get('evasion_retired_projectile_invalidates_snapshot') is True,
                    'Native evasion preparation must observe an original projectile, price a joint loaded route without effects and invalidate retired source snapshots')
            require(row.get('evasion_changed_world_geometry_veto_without_effect') is True,
                    'Current identity bookkeeping cannot substitute for the actual changed-world geometry veto and must grant no native effects')
            require(row['evasion_paid_native_mana']>0 and row['evasion_paid_native_debit']==row['evasion_paid_native_mana'] and row['evasion_actual_displacement']>.5
                    and row['evasion_native_recovery_ticks']>0 and row.get('evasion_observer_saw_pre_movement_position') is True
                    and row.get('evasion_real_arrow_passed_old_body') is True and row.get('evasion_source_and_capacity_released') is True
                    and .19<row['evasion_native_walking_input_displacement']<.21 and row.get('evasion_native_walking_direction_preserved') is True
                    and row['evasion_disabled_real_arrow_health_lost']>0 and row.get('evasion_disabled_no_free_defense_or_payment') is True,
                    'Actual automatic evasion needs native debit/recovery before real body movement, real projectile miss and an actual disabled negative hit without free movement/payment')
            if host['development']=='beginner':
                require(str(uuid.UUID(row['evasion_actual_excluded_native_arrow']))==row['evasion_actual_excluded_native_arrow']
                        and row['evasion_unreachable_original_arrow_excluded_without_effect'] is True and row['evasion_excluded_arrow_mutation_invalidates_snapshot'] is True,
                        'An actual excluded native outgoing arrow must remain a stale-snapshot dependency without native effects')
            require(row['evasion_actual_defense_tick_phase']=='BEFORE_WORLD','Actual native projectile defense must observe preparation before world work')
            expected_root='sans_instinctive_dodge' if host['development']=='advanced' else 'sans_emergency_shortcut'
            require(row['evasion_original_learned_root']==expected_root and row.get('evasion_original_alias_clock_preserved') is True,
                    'Actual canonical/legacy learned evasion alias must preserve both its original native clock and the merged canonical deadline')
            require(row['manual_evasion_paid_native_mana']>0 and row['manual_evasion_paid_native_debit']==row['manual_evasion_paid_native_mana'] and row['manual_evasion_actual_displacement']>.5
                    and all(row.get(k) is True for k in ('manual_evasion_real_arrow_missed','manual_evasion_automatic_disabled','manual_evasion_source_capacity_released','manual_evasion_input_replay_rejected')),
                    'Actual emergency key must pay/move/miss using the learned canonical/legacy alias even with automatic evasion disabled; exact cleanup and replay rejection required')
            if archive is None:archive=row['archive_sha256']
            require(row['archive_sha256']==archive,'Historical original archive must remain unchanged')
        require(row['development']==host['development'] and row.get('controlled_mastery_fixture') is (host['development']=='advanced'),'Development fixture must be explicit and consistent across actual JVMs')
        if stage!='seed' and host['development']=='advanced':
            require(row['gravity_paid_native_mana']>0 and row['gravity_paid_native_debit']==row['gravity_paid_native_mana'] and row['gravity_actual_body_displacement']>.1
                    and row['gravity_first_motion_after_native_ticks']>=6 and row.get('gravity_source_and_control_released') is True
                    and row.get('gravity_input_replay_rejected') is True and row.get('gravity_original_ai_and_flags_preserved') is True,
                    'Actual paid gravity must move the original native body after charge, preserve flags, reject replay and release its original source/control')
            require(row['prison_paid_native_mana']>0 and row['prison_paid_native_debit']==row['prison_paid_native_mana'] and row.get('prison_native_counter_hit') is True
                    and row.get('prison_source_control_capacity_released') is True and row.get('prison_blocked_muzzle_rejected_without_payment') is True and row['prison_living_death_events']==0 and row['prison_core_native_health_before']>0,
                    'Actual paid native prison must admit a real enemy counter-hit and immediately release its own control/capacity without a mob death or refund')
        if stage=='reopened':require(row['replacement_ready_tick']>row['initial_ready_tick'] and row.get('replacement_controls_fresh_nonce_before_settings') is True,'Actual native death/new-body custody and fresh controls nonce before settings required')
    require(digest(output/'native-world/data'/('huntersgates_sans_legacy_'+rows[0]['owner']+'.dat'))==archive,'Original historical archive bytes must match native saved proof')
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':archive,
            'scope':'Controlled Sans native save/adopt/reopen/death, original custody and paid finite Gaster/Bone sources. No earned trial/Authority, complete combat, rendered or full redesign acceptance.'}

def reuse_original_lifecycle_prepared(output,source):
    """Read and reverify immutable preparation; never rebuild/overwrite it."""
    original=ROOT/'addon/build/sans-ranged-journey-lifecycle'
    host=read_json(original/'host-result.json')
    require(host['source']==source and host['status']=='passed' and host['scenario']=='lifecycle' and host['development']=='advanced',
            'Only this exact source original successful lifecycle may supply immutable preparation')
    qualified=verify_lifecycle_results(original,host)
    require(qualified==read_json(original/'qualification.json'),'Original independently reverified lifecycle qualification must match its retained receipt')
    prepared=ROOT/'addon/build/sans-ranged-prepared/prepared-source.json'
    manifest=verify_manifest(prepared,source)
    require(digest(prepared)==digest(original/'prepared-source.json'),'Exact original immutable prepared manifest must match the completed lifecycle input')
    write(output/'verified-original-prepared-reuse.json',dict(source=source,original_lifecycle_run=host['run'],
          original_prepared_sha256=digest(prepared),original_qualification_sha256=digest(original/'qualification.json'),
          scope='Original same-source lifecycle fully reverified; all original current source/compiled/classpath hashes revalidated. No prepared output rebuilt, overwritten or replaced. New utility run/world/owner/markers/evidence remain separate.'))
    return prepared,manifest

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--source',required=True);parser.add_argument('--development',choices=['beginner','advanced','master'],default='beginner');parser.add_argument('--scenario',choices=['combat','lifecycle','gravity','learning','association','native-job','melee','levitation','eye'],default='combat');parser.add_argument('--prepared-from-lifecycle',action='store_true');args=parser.parse_args()
    require(args.scenario in ('combat','learning','association','native-job','melee','levitation','eye') or args.development=='advanced','Lifecycle/gravity use their explicit controlled Advanced native seed')
    require(args.scenario not in ('learning','association','native-job','melee') or args.development=='beginner','Learning cannot use a controlled Advanced mastery fixture')
    require((args.development=='master')==(args.scenario in ('levitation','eye')),'Controlled Master fixture is exclusive to separate personal Sans utility proofs')
    require(not args.prepared_from_lifecycle or args.scenario in ('levitation','eye') and args.development=='master','Immutable lifecycle preparation reuse is exclusive to the separate personal utility profiles')
    exact_source(args.source);output=ROOT/('addon/build/sans-ranged-journey'+('-eye' if args.scenario=='eye' else '-levitation' if args.scenario=='levitation' else '-melee' if args.scenario=='melee' else '-association' if args.scenario=='association' else '-native-job' if args.scenario=='native-job' else '-learning' if args.scenario=='learning' else '-lifecycle' if args.scenario=='lifecycle' else '-gravity' if args.scenario=='gravity' else '-advanced' if args.development=='advanced' else ''));output.mkdir(parents=True,exist_ok=False)
    host={'schema':1,'status':'running','source':args.source,'run':str(uuid.uuid4()),'processes':[],'development':args.development,'scenario':args.scenario};failure=None
    try:
        reserve(output)
        gradle=['./gradlew' if os.name!='nt' else 'gradlew.bat','--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true',':prepareSansRangedJourneyEnvironment']
        if args.prepared_from_lifecycle:
            prepared,manifest=reuse_original_lifecycle_prepared(output,args.source)
        else:
            with (output/'prepare.log').open('wb') as log:subprocess.run(gradle,cwd=ROOT/'addon',stdout=log,stderr=subprocess.STDOUT,check=True,timeout=900)
            prepared=ROOT/'addon/build/sans-ranged-prepared/prepared-source.json';manifest=verify_manifest(prepared,args.source)
        launch=manifest['launch'];shutil.copy2(prepared,output/'prepared-source.json')
        require('forgeserverdev' in Path(launch['program_file']).read_text() and 'neoforge.gameTestServer' not in Path(launch['vm_file']).read_text(),'Ordinary dedicated Main required')
        java=Path(os.environ['JAVA_HOME'])/'bin'/('java.exe' if os.name=='nt' else 'java');require(java.is_file(),'Pinned Java required')
        (output/'sans-ranged-journey.marker').write_text(host['run']+'\n',encoding='ascii')
        (output/'eula.txt').write_text('eula=true\n',encoding='ascii')
        (output/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nenable-query=false\nenable-rcon=false\nlevel-name=native-world\nlevel-seed=606\nlevel-type=minecraft:flat\ngenerate-structures=false\nview-distance=2\nsimulation-distance=3\nmax-tick-time=-1\nspawn-monsters=false\nspawn-animals=true\nspawn-npcs=true\n',encoding='ascii')
        for name,expected in read_json(ROOT/'pack.lock.json')['overrides'].items():
            relative=Path(name);require(name.startswith('overrides/') and '..' not in relative.parts and digest(ROOT/relative)==expected,'Changed original pack override')
            target=output/Path(*relative.parts[1:]);target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(ROOT/relative,target)
        cp=output/'classpath.args';cp.write_text('-classpath\n"'+os.pathsep.join(launch['classpath']).replace('\\','/')+'"\n',encoding='utf-8')
        for stage in STAGES:
            verify_manifest(prepared,args.source);reserve(output)
            if stage=='adopted' and args.scenario!='association':
                native_adopt('shared',output/'native-world',output/'shared-backup',java,launch,output)
                native_adopt('ranged',output/'native-world',output/'ranged-backup',java,launch,output)
            command=[str(java),'-Xmx2048m','-Xms256m','-XX:ActiveProcessorCount=4','-XX:MaxDirectMemorySize=256m','@'+str(cp),'@'+launch['vm_file'],*launch['jvm_provider_arguments'],
                     '-Dhuntersgates.workshopRestart=false','-Dhuntersgates.progressionJourney=false','-Dhuntersgates.sansRangedJourney=true',
                     # Preserve the original level-10 learning case and exact Job Change denial on its legacy profile.
                     '-Dhuntersgates.judgment.legacyTrials='+str(args.scenario in ('native-job','learning')).lower(),
                     *(['-Dhuntersgates.judgment.player='+str(uuid.UUID(bytes=hashlib.md5(('HG-Sans-disk-'+host['run']).encode()).digest(),version=3))] if args.scenario=='association' else []),
                     '-Dhuntersgates.sansAwakenedEyeJourney='+str(args.scenario=='eye').lower(),'-Dhuntersgates.sansLevitationJourney='+str(args.scenario=='levitation').lower(),'-Dhuntersgates.sansMeleeJourney='+str(args.scenario=='melee').lower(),'-Dhuntersgates.sansNativeJobJourney='+str(args.scenario=='native-job').lower(),'-Dhuntersgates.sansLearningJourney='+str(args.scenario=='learning').lower(),'-Dhuntersgates.sansGasterLifecycle='+str(args.scenario=='lifecycle').lower(),'-Dhuntersgates.sansGravityJourney='+str(args.scenario=='gravity').lower(),'-Dhuntersgates.sansRangedJourneyDevelopment='+args.development,'-Dhuntersgates.sansRangedJourneyStage='+stage,'-Dhuntersgates.sansRangedJourneyRun='+host['run'],'-Dhuntersgates.sansRangedJourneySource='+args.source,
                     launch['main_class'],'@'+launch['program_file']]
            env=os.environ.copy();env['MOD_CLASSES']=launch['mod_classes'];row={'stage':stage,'timed_out':False};host['processes'].append(row)
            began=time.monotonic();print(stage+': native Sans custody/payment process',flush=True)
            with (output/(stage+'-console.log')).open('wb') as stream:
                process=subprocess.Popen(command,cwd=output,env=env,stdin=subprocess.DEVNULL,stdout=stream,stderr=subprocess.STDOUT);row['pid']=process.pid
                try:row['exit_code']=process.wait(timeout=300)
                except BaseException as error:
                    row['timed_out']=isinstance(error,subprocess.TimeoutExpired)
                    if process.poll() is None:process.kill()
                    row['exit_code']=process.wait(timeout=30);raise
                finally:row['wall_seconds']=time.monotonic()-began
            row['log_sha256']=digest(output/(stage+'-console.log'));require(row['exit_code']==0,'Native Sans process failed '+stage)
            result=read_json(output/(stage+'-result.json'));require(result['status']=='passed','Actual native Sans assertions failed '+stage)
            native=output/'native-world/playerdata'/(result['owner']+'.dat');retained=output/'player-files'/stage/native.name;retained.parent.mkdir(parents=True);shutil.copy2(native,retained);row['native_player_sha256']=digest(native)
            write(output/'host-result.json',host)
        host['status']='passed';write(output/'qualification.json',verify_results(output,host))
    except BaseException as error:
        failure=error;host.update(status='failed',failure=str(error))
    finally:write(output/'host-result.json',host);print('Sans native evidence: '+str(output),flush=True)
    if failure:raise failure

if __name__=='__main__':main()
