"""Ordinary native Sans custody and separately selected first-Job proof.
Only explicit disposable worlds; original quest/trial owners earn any first Job.
"""
from pathlib import Path
import argparse,hashlib,json,math,os,re,shutil,subprocess,time,uuid
import world_backup

ROOT=Path(__file__).resolve().parents[1]
STAGES=('seed','adopted','reopened')
COMPLETED_JOB_UTILITIES={'sans_awakened_eye':'Awakened Eye of Judgment','sans_sovereign_break_free':'Sovereign Break-Free'}

def require(value,reason):
    if not value:raise ValueError(reason)

def digest(path):
    require(path.is_file() and not path.is_symlink(),'Missing or linked evidence '+str(path))
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def read_json(path):
    require(path.is_file() and not path.is_symlink() and 0<path.stat().st_size<=16*1024*1024,'Bounded original JSON required '+str(path))
    return json.loads(path.read_text(encoding='utf-8'))

def write(path,data):
    path.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')

def git(*args, input=None):
    env=os.environ.copy()
    for key in ('GIT_DIR','GIT_WORK_TREE','GIT_INDEX_FILE'):env.pop(key,None)
    return subprocess.check_output(['git',*args],cwd=ROOT,env=env,input=input)

def exact_source(source):
    require(re.fullmatch('[0-9a-f]{40}',source) and git('rev-parse','HEAD').decode().strip()==source,'Exact immutable committed Sans source required')
    require(not git('diff','--name-only') and not git('diff','--cached','--name-only'),'Tracked source changed during native qualification')

def verify_source_blobs(source, files):
    """Read the same immutable Git blobs in small batches, including on Windows."""
    names = list(files)
    for start in range(0, len(names), 32):
        group = names[start:start+32]
        require(all(not any(ch in name for ch in '\r\n\x00') for name in group), 'Invalid Git manifest path')
        query = ''.join(source + ':' + name + '\n' for name in group).encode('utf-8')
        data = git('cat-file', '--batch', input=query)
        offset = 0
        for name in group:
            end = data.find(b'\n', offset)
            require(end >= offset, 'Missing Git response for ' + name)
            header = re.fullmatch(rb'[0-9a-f]{40} blob ([0-9]+)', data[offset:end])
            require(header is not None, 'Missing original Git blob ' + name)
            begin = end + 1
            end = begin + int(header.group(1))
            require(data[end:end+1] == b'\n' and hashlib.sha256(data[begin:end]).hexdigest() == files[name],
                    'Prepared source differs from its exact Git blob ' + name)
            offset = end + 1
        require(offset == len(data), 'Unexpected extra Git output')

def verify_manifest(path,source):
    exact_source(source);m=read_json(path)
    require(m['schema']==1 and 'no-cities-no-transport' in m['runtime_profile'],'Sans-only prepared profile required')
    require(len(m['source_files'])>100 and len(m['compiled_files'])>100,'Full prepared source/bytecode inventory required')
    for field in ('source_files','compiled_files'):
        for name,expected in m[field].items():
            relative=Path(name);require(not relative.is_absolute() and '..' not in relative.parts,'Invalid native manifest path')
            require(digest(ROOT/relative)==expected,'Changed native manifest input '+name)
    verify_source_blobs(source,m['source_files'])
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

def verify_walk_start_plans(row,enemies):
    require(row.get('native_job_walk_start_controller')=='actual_supported_pose_to_clear_first_center',
            'An original clear pose cannot be replaced by an unverified current block centre')
    plans=row['native_job_walk_start_plans']
    require(type(plans)is list and len(plans)<=128,'Actual-pose walking plans must remain bounded observations')
    def point(value):
        return type(value)is dict and set(value)=={'x','y','z'} and all(type(v)in(int,float)and math.isfinite(v)and abs(v)<=30_000_000 for v in value.values())
    def block(value):
        require(type(value)is str and re.fullmatch(r'-?\d+, -?\d+, -?\d+',value),'An original walking cell must retain exact finite block coordinates')
        return tuple(int(v)for v in value.split(', '))
    previous=None
    for plan in plans:
        tick=plan['native_tick'];origin=plan['origin'];start=block(plan['start_block'])
        require(type(tick)is int and tick>0 and(previous is None or tick>previous)and point(origin)
                and start==tuple(math.floor(origin[k])for k in('x','y','z'))
                and str(uuid.UUID(plan['original_target']))==plan['original_target']and plan.get('original_target_current')is True
                and(plan['original_target']in enemies or(plan.get('original_target_is_return_portal')is True and plan.get('original_selection_pending')is True)),
                'The actual-pose route must retain its current original body, block and target')
        require(plan['maximum_start_candidates']==5 and plan['maximum_inspected_cells']==625
                and plan['maximum_axis_distance']==12 and plan['maximum_connector_samples']==9
                and type(plan['inspected_cells'])is int and 5<=plan['inspected_cells']<=625
                and type(plan['current_center_weight'])is int and plan['current_center_weight']in(-1,1,101,201),
                'Starting-pose checks must retain the original bounded geometry search and normal bar-mining costs')
        seeds=plan['accepted_start_centers'];require(type(seeds)is list and len(seeds)<=5,'At most the current centre and four cardinal neighbours may seed a route')
        seen=set()
        for seed in seeds:
            require(point(seed)and seed['y']==origin['y']and seed['x']%1==.5 and seed['z']%1==.5,
                    'Starting centres must retain actual feet height and real half-block floor columns')
            cell=(math.floor(seed['x']),start[1],math.floor(seed['z']))
            require(cell not in seen and abs(cell[0]-start[0])+abs(cell[2]-start[2])<=1
                    and(cell!=start or plan['current_center_weight']==1),
                    'A blocked current centre or distant diagonal cannot become a free starting waypoint')
            seen.add(cell)
        count=plan['route_cells']
        require(type(count)is int and 0<=count<=625 and bool(count)==bool(seeds)
                and plan['normal_mining_fallback']is(count==0),
                'No connected clear seed must preserve the normal collision-checked mining fallback')
        if count:
            first=plan['first_waypoint'];goal=block(plan['goal'])
            require(point(first)and first in seeds and plan.get('first_connector_verified')is True
                    and goal[1]==start[1]and abs(goal[0]-start[0])<=12 and abs(goal[2]-start[2])<=12,
                    'A route must begin at its actual swept and supported connector, within the unchanged floor search')
        else:
            require(not any(k in plan for k in('first_waypoint','first_connector_verified','goal')),
                    'An empty plan cannot claim an invented first connector or completed route')
        previous=tick

def verify_retreat_holds(row):
    decisions=row.get('native_job_walk_decision_observations')
    require(type(decisions)is list and len(decisions)<=12,'Missing bounded native walk decisions')
    for decision in decisions:
        if decision['planner']!='retained_retreat' or decision['selected_travel']!=0:
            continue
        move=decision['ordinary_input']
        origin=decision['origin']
        require(type(origin)is dict and set(origin)=={'x','y','z'}
                and all(type(v)in(int,float) and math.isfinite(v) and abs(v)<=30_000_000 for v in origin.values())
                and move['native_tick']==decision['native_tick'] and move['origin']==origin
                and move['requested']==origin,
                'An exhausted retreat may turn or cast but cannot request an unchecked strafe')


def verify_crowded_native_inputs(row,enemies):
    require(row.get('native_job_crowd_escape_controller')=='original_supported_input_increases_observed_clearance',
            'Crowded native footwork must remain distinct from a qualified two-block safe retreat')
    moves=row['native_job_crowd_escape_inputs']
    require(type(moves)is list and len(moves)<=256,'Crowded native input observations must remain bounded')
    def finite(value):return type(value)in(int,float)and math.isfinite(value)
    def point(value):return type(value)is dict and set(value)=={'x','y','z'}and all(finite(v)and abs(v)<=30_000_000 for v in value.values())
    def distance_squared(left,right):return sum((left[k]-right[k])**2 for k in('x','y','z'))
    previous_tick=None
    for move in moves:
        tick=move['native_tick'];step=move['native_step']
        require(type(tick)is int and tick>0 and(previous_tick is None or tick>previous_tick)
                and move['input']=='ServerboundMovePlayerPacket.PosRot'and step in(.18,.28)
                and move['maximum_directions']==16 and move['maximum_supported_steps']==8,
                'Only the bounded original walking input and existing direction/step budgets can escape a crowd')
        require(all(point(move[k])for k in('origin','requested','actual','heading','previous_heading')),
                'Crowded native input coordinates and directions must be finite original observations')
        bodies=move['bodies']
        require(type(bodies)is list and 0<len(bodies)<=64 and len({b['id']for b in bodies})==len(bodies)
                and all(b['id']in enemies and point(b['position'])and b['visible']is True and b['current']is True and b['alive']is True for b in bodies),
                'Crowded escape requires the actual current visible original living opponents, without synthetic or duplicate bodies')
        values={key:min(distance_squared(move[key],b['position'])for b in bodies)for key in('origin','requested','actual')}
        for key,field in [('origin','before'),('requested','requested'),('actual','after')]:
            observed=move['nearest_original_enemy_squared_'+field]
            require(finite(observed)and abs(observed-values[key])<=1e-6,'Crowd clearance must agree with the actual frozen original-body positions')
        require(0<=values['origin']<4 and values['requested']>values['origin']+1e-7,
                'This fallback is only an improving input from an already crowded body; it does not weaken safe-retreat clearance')
        requested=math.sqrt(distance_squared(move['origin'],move['requested']));actual=math.sqrt(distance_squared(move['origin'],move['actual']))
        require(abs(requested-step)<=1e-6 and finite(move['actual_travel'])and abs(move['actual_travel']-actual)<=1e-6
                and actual<=step+1e-6 and abs(move['requested']['y']-move['origin']['y'])<1e-7
                and abs(move['actual']['y']-move['origin']['y'])<1e-7,
                'Crowded escape must observe the actual bounded horizontal native step rather than teleportation or requested motion alone')
        require(type(move['native_moved'])is bool and move['native_moved']==(actual>1e-7)
                and(not move['native_moved']or values['actual']>values['origin']+1e-7),
                'A refused movement is not physical escape; actual accepted movement must improve current clearance')
        require(move['loaded_supported_request']is True and move['loaded_supported_actual']is True and move['actual_block_collision']is False,
                'Requested and actual crowded positions both require loaded support and original body collision checks')
        heading=move['heading'];previous=move['previous_heading']
        require(abs(sum(v*v for v in heading.values())-1)<=1e-6 and abs(heading['y'])<1e-7
                and(abs(sum(v*v for v in previous.values()))<=1e-7 or abs(sum(v*v for v in previous.values())-1)<=1e-6)
                and all(abs(move['requested'][k]-move['origin'][k]-step*heading[k])<=1e-6 for k in('x','y','z')),
                'The reported crowd heading must match the actual ordinary requested input')
        require(finite(move['planned_travel'])and step-1e-6<=move['planned_travel']<=8*step+1e-6
                and finite(move['planned_clearance_squared'])and move['planned_clearance_squared']>=values['requested']-1e-6,
                'Crowded lookahead remains bounded and cannot claim a worse endpoint as improving escape')
        for resource in('health','mana'):
            before,after=move[resource+'_before'],move[resource+'_after']
            require(finite(before)and finite(after)and before==after and(before>0 if resource=='health'else before>=0),
                    'Ordinary crowded walking cannot heal the original actor or change its native mana')
        previous_tick=tick

def verify_crowd_passage_inputs(row,enemies):
    policy=row.get('native_job_crowd_passage_controller')
    current_policy='null_or_single_step_fixed_floor_eight_tick_native_prefix'
    require(policy in('null_greedy_fixed_floor_eight_tick_native_prefix',current_policy),
            'A finite crowded passage must remain distinct from greedy improvement and safe retreat')
    moves=row['native_job_crowd_passage_inputs']
    require(type(moves)is list and len(moves)<=128,'Finite passage observations remain bounded')
    def finite(v):return type(v)in(int,float)and math.isfinite(v)
    def point(p):return type(p)is dict and set(p)=={'x','y','z'}and all(finite(v)and abs(v)<=30_000_000 for v in p.values())
    def d2(a,b):return sum((a[k]-b[k])**2 for k in('x','y','z'))
    def distance(bodies,p):return math.sqrt(min(d2(p,b['position'])for b in bodies))
    def segment_distance(bodies,a,b):
        delta={k:b[k]-a[k]for k in('x','y','z')};length=sum(v*v for v in delta.values());best=math.inf
        for body in bodies:
            t=0 if length==0 else max(0,min(1,sum((body['position'][k]-a[k])*delta[k]for k in delta)/length))
            best=min(best,d2(body['position'],{k:a[k]+t*delta[k]for k in delta}))
        return math.sqrt(best)
    def route_point(move,n):return {k:move['route_origin'][k]+n*move['native_step']*move['heading'][k]for k in('x','y','z')}
    def single_step_proof(move,bodies,current):
        proof=move['single_step_greedy'];step=move['native_step']
        require(type(proof)is dict and set(proof)=={'selected_direction','previous_heading','candidate_directions'},
                'A single-step admission retains its complete actual greedy decision')
        candidates=proof['candidate_directions'];previous_heading=proof['previous_heading']
        require(type(candidates)is list and len(candidates)==16 and point(previous_heading)
                and abs(previous_heading['y'])<1e-7
                and(min(abs(sum(v*v for v in previous_heading.values())-n)for n in(0,1))<=1e-6),
                'The original sixteen rays and optional retained heading bound the comparison')
        spent=0;scores=[];headings=[]
        for i,candidate in enumerate(candidates):
            require(type(candidate)is dict and set(candidate)=={'direction','heading','inspected_steps','accepted_prefix_travel','stopped_by','evaluated_steps','score'}
                    and type(candidate['direction'])is int and candidate['direction']==i,
                    'Every original direction keeps its actual ordered evaluation')
            heading=candidate['heading'];evaluated=candidate['evaluated_steps'];inspected=candidate['inspected_steps']
            require(point(heading)and abs(sum(v*v for v in heading.values())-1)<=1e-6 and abs(heading['y'])<1e-7
                    and type(inspected)is int and 1<=inspected<=2 and type(evaluated)is list and len(evaluated)==inspected,
                    'A complete one-step scan retains the refusal immediately after each accepted prefix')
            accepted=0;clearance=current*current;stop=None
            for n,fact in enumerate(evaluated,1):
                require(type(fact)is dict and set(fact)=={'step','supported','clearance_squared','previous_clearance_squared','clearance_guard_rejected'}
                        and type(fact['step'])is int and fact['step']==n and type(fact['supported'])is bool
                        and finite(fact['clearance_squared'])and finite(fact['previous_clearance_squared'])and stop is None,
                        'Greedy proof cannot add evaluations after its original first refusal')
                at={k:move['origin'][k]+step*n*heading[k]for k in heading}
                require(abs(fact['clearance_squared']-min(d2(at,b['position'])for b in bodies))<=1e-7
                        and abs(fact['previous_clearance_squared']-clearance)<=1e-7,
                        'The greedy prefix uses the same current original body positions')
                if not fact['supported']:
                    require(fact['clearance_guard_rejected']=='unevaluated','Refused native support must preserve the original clearance short circuit')
                    stop='loaded_support_or_collision'
                else:
                    rejected=fact['clearance_squared']<=fact['previous_clearance_squared']+1e-7
                    require(type(fact['clearance_guard_rejected'])is bool and fact['clearance_guard_rejected']is rejected,
                            'The evaluated clearance guard must retain its actual result')
                    if rejected:stop='no_clearance_gain'
                    else:accepted=n;clearance=fact['clearance_squared']
            require(accepted in(0,1)and inspected==accepted+1 and candidate['stopped_by']==stop and stop is not None
                    and finite(candidate['accepted_prefix_travel'])and abs(candidate['accepted_prefix_travel']-accepted*step)<=1e-7,
                    'No direction may hide a continuing two-step greedy prefix')
            if accepted:
                score=4*step+min(clearance-current*current,16)+2*sum(heading[k]*previous_heading[k]for k in heading)
                require(finite(candidate['score'])and abs(candidate['score']-score)<=1e-7,'The unchanged greedy score and heading preference choose the retained fallback')
                scores.append((i,candidate['score']))
            else:require(candidate['score']=='unevaluated','A refused first step cannot acquire a fabricated score')
            spent+=inspected;headings.append(tuple(heading[k]for k in('x','y','z')))
        require(len(set(headings))==16 and scores and type(proof['selected_direction'])is int
                and proof['selected_direction']==max(scores,key=lambda item:item[1])[0]
                and type(move['greedy_inspected'])is int and move['greedy_inspected']==spent
                and move['segment_inspections']>=spent+move['route_steps'],
                'The complete actual scan, strict score winner and spent budget must survive admission')
        retained=candidates[proof['selected_direction']]['heading']
        at={k:move['origin'][k]+step*retained[k]for k in retained}
        require(move['route_steps']>=2 and tuple(move['heading'][k]for k in('x','y','z'))in headings
                and distance(bodies,move['endpoint'])>distance(bodies,at)+1e-7,
                'Only a genuinely longer verified passage with a better endpoint can replace the one-step greedy choice')
    fixed=('route_id','route_origin','heading','native_step','route_steps','started_at','expires_at','initial_distance','minimum_distance','required_distance','endpoint')
    previous=None;greedy_ticks={m['native_tick']for m in row['native_job_crowd_escape_inputs']}
    for move in moves:
        tick,step,completed,count=move['native_tick'],move['native_step'],move['completed_inputs'],move['route_steps']
        require(type(tick)is int and tick>0 and(previous is None or tick>previous['native_tick'])and tick not in greedy_ticks
                and move['input']=='ServerboundMovePlayerPacket.PosRot'and step in(.18,.28)
                and type(count)is int and 1<=count<=8 and type(completed)is int and 0<=completed<count
                and type(move['route_id'])is int and move['route_id']>0 and type(move['admitted'])is bool,
                'One native input retains the original speed and finite eight-step route')
        require(type(move['started_at'])is int and type(move['expires_at'])is int and move['started_at']<=tick<move['expires_at']==move['started_at']+8,
                'A passage has one original eight-tick expiry, never a rolling deadline')
        require(all(point(move[k])for k in('route_origin','origin','requested','actual','heading','endpoint'))
                and abs(sum(v*v for v in move['heading'].values())-1)<=1e-6 and abs(move['heading']['y'])<1e-7,
                'Passage points and normalized horizontal heading must be finite')
        require(all(finite(move[k])for k in('initial_distance','minimum_distance','required_distance','current_suffix_minimum_distance',
                                           'current_endpoint_distance','actual_distance','actual_segment_minimum_distance','actual_travel'))
                and 0<=move['initial_distance']<2 and abs(move['minimum_distance']-max(0,move['initial_distance']-step))<=1e-7
                and abs(move['required_distance']-move['initial_distance']-step)<=1e-7,
                'The single temporary approach allowance and strictly better goal use distance units')
        require(d2(move['origin'],route_point(move,completed))<=1e-12 and d2(move['requested'],route_point(move,completed+1))<=1e-12
                and d2(move['endpoint'],route_point(move,count))<=1e-12,
                'Native pose drift cancels a passage; it cannot rebase or skip waypoints')
        bodies=move['bodies'];ids={b['id']for b in bodies}
        require(type(bodies)is list and 0<len(bodies)<=64 and len(ids)==len(bodies)
                and all(b['id']in enemies and point(b['position'])and b['visible']is True and b['current']is True and b['alive']is True for b in bodies),
                'Every passage uses current visible original bodies, without replacement or larger scans')
        current=distance(bodies,move['origin'])
        require(0<=current<2 and type(move['segment_inspections'])is int and move['maximum_segment_inspections']==128
                and count-completed<=move['segment_inspections']<=128,
                'Greedy admission and the fallback share the original128-segment work limit')
        candidates=move['null_greedy_candidates']
        reason=move.get('admission_reason','null_greedy')
        require(reason in('null_greedy','single_step_dead_end')
                and(policy==current_policy and 'admission_reason'in move and type(move.get('single_step_greedy'))is dict
                    or policy!=current_policy and reason=='null_greedy'),
                'Current passage evidence declares its exact admission policy without relabeling a non-null greedy choice')
        if move['admitted']:
            require(completed==0 and tick==move['started_at']and abs(current-move['initial_distance'])<=1e-7
                    and(previous is None or move['route_id']>previous['route_id']and current+1e-7>=previous['required_distance']),
                    'A new route starts at its actual origin; unfinished approach budgets cannot ratchet')
            if reason=='null_greedy':
                require(move['greedy_inspected']==16 and move['segment_inspections']>=16+count
                        and type(candidates)is list and len(candidates)==16 and move.get('single_step_greedy',{})=={},
                        'The original null-greedy admission retains all sixteen first refusals')
                for candidate in candidates:
                    heading=candidate['heading'];clear=candidate['native_supported_first_step']
                    require(point(heading)and abs(sum(v*v for v in heading.values())-1)<=1e-6 and abs(heading['y'])<1e-7 and type(clear)is bool,
                            'The null result retains each actual native first-step decision')
                    requested={k:move['origin'][k]+step*heading[k]for k in heading}
                    require(not clear or min(d2(requested,b['position'])for b in bodies)<=current*current+1e-7,
                            'An available supported greedy improvement cannot be replaced by a passage')
                require(len({tuple(c['heading'][k]for k in('x','y','z'))for c in candidates})==16,'All sixteen original directions must be distinct')
            else:
                require(candidates==[],'Single-step admission cannot manufacture a null-greedy candidate set')
                single_step_proof(move,bodies,current)
        else:
            require(previous is not None and previous['route_continues']is True and all(move[k]==previous[k]for k in fixed)
                    and completed==previous['completed_inputs']+1 and ids=={b['id']for b in previous['bodies']}
                    and move['greedy_inspected']==0 and move['segment_inspections']==count-completed and candidates==[]
                    and reason==previous.get('admission_reason','null_greedy')and move.get('single_step_greedy',{})=={},
                    'Continuation retains the original route, body set, fixed floor and endpoint after its actual prior input')
        points=[move['origin']]+[route_point(move,n)for n in range(completed+1,count+1)]
        minimum=min(segment_distance(bodies,a,b)for a,b in zip(points,points[1:]));endpoint=distance(bodies,move['endpoint'])
        require(abs(minimum-move['current_suffix_minimum_distance'])<=1e-7 and minimum+1e-7>=move['minimum_distance']
                and abs(endpoint-move['current_endpoint_distance'])<=1e-7 and endpoint>=move['required_distance']
                and move['full_remaining_native_geometry_verified']is True,
                'Every next packet needs the whole live native suffix and continuous body-distance floor')
        travel=math.sqrt(d2(move['origin'],move['actual']));actual=distance(bodies,move['actual']);actual_min=segment_distance(bodies,move['origin'],move['actual'])
        exact=d2(move['actual'],move['requested'])<=1e-12
        require(abs(travel-move['actual_travel'])<=1e-7 and travel<=step+1e-6 and abs(move['actual']['y']-move['origin']['y'])<1e-7
                and abs(actual-move['actual_distance'])<=1e-7 and abs(actual_min-move['actual_segment_minimum_distance'])<=1e-7
                and actual_min+1e-7>=move['minimum_distance']and move['exact_requested_step']is exact
                and move['route_continues']is(exact and completed+1<count)
                and move['loaded_supported_actual']is True and move['actual_block_collision']is False,
                'Actual accepted movement must retain native support, collision, finite speed and the same fixed floor')
        for resource in('health','mana'):
            before,after=move[resource+'_before'],move[resource+'_after']
            require(finite(before)and finite(after)and before==after and(before>0 if resource=='health'else before>=0),
                    'Ordinary passage footwork cannot heal the actor or change native mana')
        previous=move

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

def verify_post_job_learning_results(output,host):
    """Current native ownership path; controlled job prerequisites are explicit."""
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='beginner' and host['scenario']=='post-job-learning' and len(host['processes'])==3,
            'Three separate post-Job native learning processes with disclosed historical research required')
    require(len({(r['pid'],r['process_started']) for r in rows})==3,'Learning requires three distinct native JVMs')
    baseline={'Bone Barrage','Gaster Blaster','Hunter Shortcut','Hunter Soul Grip','Hunter Emergency Shortcut'}
    core={'Bone Barrage','Gaster Blaster','Hunter Shortcut'}
    flight='Soul Levitation'
    utilities=set(COMPLETED_JOB_UTILITIES.values())
    def names(raw):
        require(isinstance(raw,str) and len(raw)<65536,'Bounded original native learned string required')
        values=[v for v in re.split('[.,]',raw) if v]
        require(len(values)==len(set(values)),'Duplicate native learning entry')
        return set(values)
    archive=None;previous=None
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==process['stage']==stage and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],
                'Wrong native process, source, actor or world')
        require(process['exit_code']==0 and not process['timed_out'] and row['world']==str(output/'native-world') and row['owner']==rows[0]['owner'] and str(uuid.UUID(row['owner']))==row['owner'],
                'Learning failed or used a foreign native player/world')
        require(row['development']=='beginner' and row['controlled_mastery_fixture'] is True and row['qualification_scenario']=='post-job-learning'
                and row.get('native_source_arena_real_enclosure') is True and row['native_source_arena_feet_y']==64,'Current controlled native post-Job setup required')
        require(digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],
                'Retained original native learning player or log changed')
        before=names(row['learning_before']);after=names(row['learning_after'])
        if stage=='seed':
            require(row.get('learning_seed_uses_original_owner_only') is True and row.get('seed_original_periodic_learning_settled') is True
                    and row['seed_original_learning_native_ticks']>=40 and before==after and core<=after and not (baseline-core)&after
                    and flight not in after and not utilities&after and row.get('controlled_historical_flight_name')is not True
                    and row.get('controlled_historical_utility_names')is not True,
                    'Legacy learning seed uses the original owner and may pregrant neither missing consolidated roots nor completed-Job Flight/utilities')
        else:
            require(row['initial_ready_tick']>0 and 0<=row['learning_elapsed_native_ticks']<100 and before==previous and before<=after
                    and baseline<=after and flight in after and utilities<=after and after-before<=baseline|{flight}|utilities,
                    'Original cadence may add only consolidated roots and canonical completed-Job Flight/utilities while preserving exact unrelated/reopen custody')
            require(all(row.get(k) is True for k in ('learning_original_periodic_owner','learning_original_skills_preserved','learning_only_consolidated_additions','learning_baseline_usable_after_job','learning_native_job_retained','learning_no_trial_or_authority_grant')),
                    'Normal current native learning must preserve the prior job and grant no new trial or Authority')
            require(row.get('learning_flight_root')=='sans_soul_levitation'and row.get('learning_flight_name')==flight
                    and row.get('learning_flight_completed_native_job')is True and row.get('learning_flight_original_periodic_owner')is True,
                    'Only the original completed native Job and original periodic learning may authorize the canonical Flight addition')
            require(row.get('learning_utility_roots')==COMPLETED_JOB_UTILITIES
                    and row.get('learning_utilities_completed_native_job')is True and row.get('learning_utilities_original_periodic_owner')is True,
                    'Only exact canonical utility roots from original periodic completed-Job learning are authorized additions')
            require(row['learning_actual_skill_points']==7 and row['learning_actual_level']==40,'Learning cannot alter original native SP/level')
            require(re.fullmatch('[0-9a-f]{64}',row['archive_sha256']) and (archive is None or row['archive_sha256']==archive),'Learning changed its immutable legacy archive')
            archive=row['archive_sha256']
        previous=after
    require(digest(output/'native-world/data'/('huntersgates_sans_legacy_'+rows[0]['owner']+'.dat'))==archive,'Original learning archive bytes changed')
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':archive,'scenario':'post-job-learning',
            'scope':'Original periodic native learning after authenticated Judgment job/claim, exact unrelated skill preservation and disk reopen. Initial quest prerequisites and historical research are controlled; no naturally earned first-Job campaign, later Authority, rendered or full Sans acceptance.'}

def verify_native_job_results(output,host):
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='beginner' and host['scenario']=='native-job' and len(host['processes'])==3,'Separate original native Job Change path with no seeded mastery required')
    require(len({(r['pid'],r['process_started']) for r in rows})==3 and len({r['owner'] for r in rows})==len({r['world'] for r in rows})==1,'Original native quest must retain one player/world across three distinct Main JVMs')
    historical=None
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==process['stage']==stage and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],'Wrong native Job Change process/source/run')
        require(process['exit_code']==0 and not process['timed_out'] and row['world']==str(output/'native-world') and str(uuid.UUID(row['owner']))==row['owner'],'Failed or foreign native job process/world')
        require(row['development']=='beginner' and row['controlled_mastery_fixture'] is False and row['controlled_native_job_fixture'] is False
                and row['qualification_scenario']=='native-job' and row['qualification_path']=='native_class_first_job'
                and row['native_job_setup']=='controlled_native_class_level_resources_only' and row['native_job_prejob_class']=='sololeveling:combat_mage',
                'Native Job Change needs an original ordinary class and may not seed earned mastery/job/certificates or replace another journey')
        require(digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],'Original native job player/log bytes changed')
        if stage=='seed':
            require(row.get('native_job_seed_original_level_owner') is True and row['native_job_seed_original_point_investment']==113 and row['native_job_seed_real_stat_budget']=={'level':40,'strength':40,'agility':40,'perception':40,'vitality':93,'intelligence':100,'durability':40,'unspent_points':7},'Controlled level40 fixture must use original native automatic growth and debit its real available stat points')
            require(row.get('native_job_seed_recovery_owner')=='original_native_mana_regen'
                    and row.get('native_job_seed_artificial_recovery_suppression') is False
                    and row.get('native_job_seed_mana_refresh_remaining')==0,
                    'The native survival quest must retain original recovery, without a fixture-created mana_refresh clock or artificial recovery owner')
            continue
        require(row.get('native_job_weaponless') is True and 0<len(row['native_job_observations'])<=256,'Actual empty native hand and bounded native quest observation required')
        require(row.get('native_job_input_controller')=='loaded_local_walk_retained_native_doorway_visible_cast',
                'Original native movement/mining and current visible casting inputs must remain distinct from encounter or progression grants')
        require(row.get('native_job_live_enemy_scan_limit')==64 and row.get('native_job_cumulative_enemy_record_limit')==256,
                'Keep the original64 live scan while bounding the separate cumulative two-phase native identity record')
        if stage=='adopted':
            require(row.get('native_job_input_strategy')=='paid_opening_melee_control_once_per_attacking_ranged_then_free_native_basic'
                    and row.get('native_job_projectile_budget_controller')=='original_ready_effective_domain_quote'
                    and row.get('native_job_ranged_supplement_controller')=='one_paid_input_per_original_attacking_ranged_body'
                    and type(row.get('native_job_ranged_supplement_limit_per_body'))is int and row['native_job_ranged_supplement_limit_per_body']==1
                    and type(row.get('native_job_ranged_supplement_maximum_distance'))is int and row['native_job_ranged_supplement_maximum_distance']==18
                    and row.get('native_job_retreat_controller')=='current_supported_continuous_tangent',
                    'The ordinary-input strategy candidate must retain explicit original resource and movement owners')
            require(all(row.get(k) is True for k in ('native_job_original_entry','native_job_original_quest_defeated','native_job_original_return_portal','native_job_no_premature_claim')),'Actual original quest entry/boss/advancement/return must precede replacement admission')
            require(row['native_job_original_quest_points']>=row['native_job_original_required_points']>0 and row['native_job_actual_paid_hits']>0 and row['native_job_actual_paid_damage']>0,'Original native quest must earn real required points and attributable paid damage')
            require(row['native_job_observations'][0]['points']==0,'Native quest points cannot be preseeded')
            require(row.get('native_job_prejob_has_no_sans_custody') is True and 'initial_ready_tick' not in row and 'archive_sha256' not in row,
                    'Original pre-Job class must not have standalone Sans migration custody or a temporary trial grant')
            enemies=row['native_job_original_enemy_ids'];require(0<len(enemies)<=256 and len(set(enemies))==len(enemies) and all(str(uuid.UUID(v))==v for v in enemies),'Original two-phase native quest bodies must be retained within the finite cumulative recording budget')
            captures=row['native_job_original_body_captures']
            require(row.get('native_job_original_body_capture_controller')=='first_current_native_ticking_body_never_rebind'
                    and type(captures)is list and 0<len(captures)<=256,
                    'Original physical identity must bind once to a current native ticking body within the unchanged record budget')
            captured_bodies={};previous_capture_tick=0
            for capture in captures:
                require(type(capture)is dict and set(capture)=={'target','actor','world','native_tick','body_native_ticks',
                        'native_entity_id','current_loaded_original_body','entity_ticking_chunk','native_active_attempt','alive','removed'}
                        and capture['target']in enemies and capture['target']not in captured_bodies and capture['actor']==row['owner']
                        and isinstance(capture['world'],str)and re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9_./-]+',capture['world'])
                        and type(capture['native_tick'])is int and capture['native_tick']>=previous_capture_tick and capture['native_tick']>0
                        and type(capture['body_native_ticks'])is int and capture['body_native_ticks']>0
                        and type(capture['native_entity_id'])is int and capture['native_entity_id']>=0
                        and all(capture[k]is True for k in('current_loaded_original_body','entity_ticking_chunk','native_active_attempt','alive'))
                        and capture['removed']is False,
                        'An unticked, foreign, unloaded or retired body cannot bind original identity; a later matching UUID cannot rebind it')
                captured_bodies[capture['target']]=capture;previous_capture_tick=capture['native_tick']
            verify_walk_start_plans(row,enemies)
            interruptions=row['native_job_original_mining_interruptions']
            require(row.get('native_job_mining_preemption')=='current_original_visible_hostile_before_continuation'
                    and type(interruptions)is list and len(interruptions)<=128,
                    'A retained mining input must yield to a current visible original hostile before continuing its old doorway')
            prior_interruption=None
            for interruption in interruptions:
                tick=interruption['native_tick']
                require(type(tick)is int and tick>0 and(prior_interruption is None or tick>prior_interruption)
                        and type(interruption['elapsed_native_ticks'])is int and 0<=interruption['elapsed_native_ticks']<700
                        and interruption['input']=='ABORT_DESTROY_BLOCK'
                        and interruption['target']in enemies and interruption['target_native_visible']is True
                        and interruption['original_body_current']is True,
                        'Mining interruption must use an ordinary native abort and its actual current original visible opponent')
                require(type(interruption['target_distance_squared'])in(int,float)
                        and math.isfinite(interruption['target_distance_squared'])and interruption['target_distance_squared']>=0
                        and isinstance(interruption['original_mining_block'],str)
                        and re.fullmatch(r'-?\d+, -?\d+, -?\d+',interruption['original_mining_block'])
                        and isinstance(interruption['original_block_before'],str)and interruption['original_block_before']
                        and interruption['original_block_after']==interruption['original_block_before'],
                        'An input-only interruption cannot remove or replace the native mining block')
                for resource in('health','mana'):
                    before,after=interruption[resource+'_before'],interruption[resource+'_after']
                    require(type(before)in(int,float)and type(after)in(int,float)and math.isfinite(before)and math.isfinite(after)
                            and before==after and(before>0 if resource=='health'else before>=0),
                            'Interrupting a mining input cannot heal the player or change the native resource bank')
                for key in('position_before','position_after'):
                    point=interruption[key]
                    require(type(point)is dict and set(point)=={'x','y','z'}
                            and all(type(v)in(int,float)and math.isfinite(v)and abs(v)<=30_000_000 for v in point.values()),
                            'Original mining interruption coordinates must be finite native observations')
                require(interruption['position_before']==interruption['position_after']
                        and interruption['mining_active_after']is False and interruption['doorway_active_after']is False,
                        'The abort must release the old mining input without moving the body or retaining its doorway')
                prior_interruption=tick
            basic_setup=row['native_job_basic_slot_setup']
            require(basic_setup['skill']=='Flame Weaving' and basic_setup['input_owner']=='native_equip_buttons_and_use_skill_message'
                    and type(basic_setup['slot'])is int and 1<=basic_setup['slot']<=16
                    and type(basic_setup['raw_learned_index'])is int and 1<=basic_setup['raw_learned_index']<=256
                    and basic_setup['learned_before']==basic_setup['learned_after'] and 'Flame Weaving'in basic_setup['learned_before']
                    and 0<len(basic_setup['learned_before'])<=256 and type(basic_setup['already_equipped'])is bool,
                    'The original native basic must be selected from its actual unchanged learned list through ordinary native equip inputs')
            before_slots,after_slots=basic_setup['slots_before'],basic_setup['slots_after']
            require(len(before_slots)==len(after_slots)==16 and all(isinstance(v,str)for v in before_slots+after_slots),
                    'Native basic selection must retain all sixteen original slot values')
            for slot,(before,after)in enumerate(zip(before_slots,after_slots),1):
                require((after=='Flame Weaving' and (before=='Flame Weaving' if basic_setup['already_equipped']else not before.strip()or before=='empty'))
                        if slot==basic_setup['slot']else before==after,
                        'Selecting a learned basic cannot replace an unrelated occupied native skill slot')
            require(all(isinstance(basic_setup[k],(int,float))and math.isfinite(basic_setup[k])for k in('mana_before','mana_after'))
                    and basic_setup['mana_before']==basic_setup['mana_after']>=0,'Ordinary equip input cannot refill or debit original native mana')
            focus=row['native_job_original_focus_inputs']
            require(row.get('native_job_offensive_target_controller')=='retained_unobstructed_ranged_then_observed_frontline' and 0<len(focus)<=512,
                    'Bounded ordinary aim must distinguish an unobstructed original ranged threat from a current living-body interception')
            previous_focus_tick=None
            for choice in focus:
                require(type(choice['native_tick'])is int and choice['native_tick']>0 and (previous_focus_tick is None or choice['native_tick']>previous_focus_tick)
                        and choice['target']in enemies and choice['movement_threat']in enemies and choice['target_current_ray']is True
                        and choice['target_first_observed_body']==choice['target']
                        and isinstance(choice['target_health'],(int,float))and math.isfinite(choice['target_health'])and choice['target_health']>0,
                        'Only the actual visible living original body can become an offensive focus')
                require(type(choice['target_native_ranged'])is bool and type(choice['target_native_target_owner'])is bool
                        and type(choice['previous_eligible'])is bool and type(choice['previous_native_ranged'])is bool
                        and choice['previous']in ['none',*enemies] and type(choice['previous_terrain_visible'])is bool
                        and choice['previous_first_observed_body']in ['none',*enemies]
                        and type(choice['visible_ranged_count'])is int and type(choice['terrain_visible_ranged_count'])is int
                        and 0<=choice['visible_ranged_count']<=choice['terrain_visible_ranged_count']<=64,
                        'Ranged priority must retain bounded observed native target identities and original classification')
                require(not choice['previous_eligible']or choice['previous']!='none'and choice['previous_terrain_visible']
                        and choice['previous_first_observed_body']==choice['previous'],
                        'Retained eligibility requires the actual original body to be the first observed contact')
                require(choice['previous_terrain_visible']or choice['previous_first_observed_body']=='none',
                        'An unobserved ray cannot supply a claimed interception')
                intercepted=(choice['previous_native_ranged']and choice['previous_terrain_visible']
                             and choice['previous_first_observed_body']not in('none',choice['previous']))
                require(not(choice['previous_eligible']and choice['previous_native_ranged'])
                        and (not choice['previous_eligible']or choice['visible_ranged_count']>0),
                        'A nearer fresh body cannot replace a retained genuinely unobstructed ranged threat or unfinished visible frontline')
                reason=choice['reason']
                require(reason in('unobstructed_ranged','intercepted_ranged_frontline','visible_frontline'),
                        'An original aim change must explain its observed selection')
                if reason=='unobstructed_ranged':
                    require(choice['target_native_ranged']and choice['visible_ranged_count']>0 and not intercepted,
                            'An unobstructed native ranged selection cannot conceal an intercepted prior ray')
                else:
                    require((reason=='intercepted_ranged_frontline'and intercepted and not choice['previous_eligible'])
                            or(reason=='visible_frontline'and not intercepted and choice['visible_ranged_count']==0),
                            'Frontline fallback requires the actual intercepted archer or no unobstructed ranged target')
                    near=choice['nearest_visible_distance'];candidates=choice['frontline_candidates']
                    require(isinstance(near,(int,float))and math.isfinite(near)and near>=0 and choice['frontline_band']==1.5
                            and 0<len(candidates)<=64 and len({c['id']for c in candidates})==len(candidates),
                            'The current visible frontline must have a finite local selection band and original identity limit')
                    for candidate in candidates:
                        require(candidate['id']in enemies and all(isinstance(candidate[k],(int,float))and math.isfinite(candidate[k])for k in('health','distance'))
                                and candidate['health']>0 and near<=candidate['distance']<=near+1.5,
                                'Only actual nearby visible living originals may be compared for a finishing input')
                    selected=min(candidates,key=lambda c:(c['health'],c['distance']))
                    require(abs(min(c['distance']for c in candidates)-near)<.000001
                            and selected['id']==choice['target']and selected['health']==choice['target_health'],
                            'A low-health local frontline choice cannot be replaced by a fresh distant body')
                previous_focus_tick=choice['native_tick']
            casts=row['native_job_original_class_cast_inputs'];require(row.get('native_job_class_shot_spacing')==12 and 0<len(casts)<=512,'Bounded original paid projectile timing required')
            prior_tick=None;native_receipts=set();ranged_supplement_targets=set()
            for cast in casts:
                require(type(cast['native_basic_cooldown_before'])is int and cast['native_basic_cooldown_before']>=0
                        and (cast['input_reason']=='opening_paid_control' and prior_tick is None
                             and not any(b['native_tick']<cast['native_tick'] for b in row['native_job_original_basic_inputs'])
                             or cast['input_reason']=='observed_close_uncontrolled_melee' and prior_tick is not None
                             and cast['target_native_ranged']is False and cast['target_native_target_owner']is True
                             and 0<=cast['target_distance_squared']<16 and cast['target_native_rooted']is False
                             and cast['target_native_slowed']is False and cast['ability']in('ice_1','wind_1','earth_1')
                             or cast['input_reason']=='observed_attacking_ranged_once' and prior_tick is not None
                             and cast['target_native_ranged']is True and cast['target_native_target_owner']is True
                             and 0<=cast['target_distance_squared']<=18*18 and cast['ability']in('ice_1','wind_1','earth_1')),
                        'After one paid opening, only current close uncontrolled melee or one current original attacking ranged body may take the free basic window')
                require(type(cast['native_tick'])is int and cast['native_tick']>0 and (prior_tick is None or cast['native_tick']-prior_tick>=12)
                        and cast['ability']in('ice_1','earth_1','wind_1','fire_1') and cast['target']in enemies
                        and type(cast['target_native_invulnerable_time'])is int and 0<=cast['target_native_invulnerable_time']<=10
                        and type(cast['target_native_fire_immune'])is bool and type(cast['target_native_rooted'])is bool
                        and type(cast['target_native_slowed'])is bool
                        and type(cast['target_distance_squared'])in(int,float)and math.isfinite(cast['target_distance_squared'])
                        and cast['target_distance_squared']>=0 and not(cast['ability']=='fire_1'and cast['target_native_fire_immune']),
                        'One registered original class projectile per observed native hurt window; no copied targets or overlapping fixture casts')
                require(all(isinstance(cast[k],(int,float))and math.isfinite(cast[k])for k in('mana_before','mana_after'))
                        and type(cast['native_quote'])is int and cast['native_quote']>0
                        and cast['mana_before']-cast['mana_after']==cast['native_quote']==cast['receipt_paid']and cast['mana_after']>=0
                        and type(cast['native_cooldown_after'])is int and cast['native_cooldown_after']>0
                        and str(uuid.UUID(cast['native_receipt']))==cast['native_receipt']and cast['native_receipt']not in native_receipts
                        and cast['receipt_actor']==row['owner'],
                        'Staggered input requires its original native receipt, exact positive debit and unchanged paid cooldown owner')
                native_receipts.add(cast['native_receipt'])
                budget=cast['domain_budget'];prior_domains=[d for d in row['native_job_original_domain_inputs']if d['native_tick']<cast['native_tick']]
                rotation=0 if not prior_domains else 1 if prior_domains[-1]['ability']=='ice_2'else 0
                require(type(budget['originalRotation'])is int and budget['originalRotation']==rotation
                        and type(budget['observedFireImmune'])is bool
                        and budget['observedBody']==cast['movement_threat']and budget['observedBody']in enemies
                        and budget['ability']==('ice_2'if budget['observedFireImmune']else('ice_2','fire_2')[rotation])
                        and type(budget['learned'])is bool and type(budget['ready'])is bool
                        and type(budget['nativeQuote'])is int and budget['nativeQuote']>0
                        and type(budget['nativeCooldown'])is int and budget['nativeCooldown']>=0
                        and isinstance(budget['world'],str)and re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9_./-]+',budget['world'])
                        and type(budget['worldTick'])is int and budget['worldTick']>=0,
                        'A projectile reserve must retain the current original body fire immunity, effective domain, quote, cooldown and world clock')
                same_world=[d for d in prior_domains if d['world']==budget['world']]
                require(budget['priorPaidUntil']==(same_world[-1]['paid_until']if same_world else 0)
                        and budget['ready']==(budget['learned']and budget['nativeCooldown']==0 and budget['worldTick']>=budget['priorPaidUntil'])
                        and type(budget['reserve'])is int and budget['reserve']==(budget['nativeQuote']if budget['ready']else 0)
                        and cast['mana_after']>=budget['reserve'],
                        'An optional paid projectile cannot consume a ready domain quote or hide an existing full paid lifetime')
                if budget['learned']:
                    area_quotes=4 if cast['input_reason']=='observed_attacking_ranged_once' else 1
                    require(cast['mana_after']>=area_quotes*budget['nativeQuote'],
                            'Optional projectile spent the tactical area budget during native cooldown or active field')
                preceding=[choice for choice in focus if choice['native_tick']<=cast['native_tick']]
                require(preceding and preceding[-1]['target']==cast['target'] and cast['movement_threat']in enemies and cast['target_current_ray']is True
                        and cast['target_first_observed_body']==cast['target']
                        and type(cast['target_native_ranged'])is bool and type(cast['target_native_target_owner'])is bool
                        and cast['target_native_ranged']==preceding[-1]['target_native_ranged']
                        and isinstance(cast['target_health'],(int,float))and math.isfinite(cast['target_health'])and cast['target_health']>0,
                        'Paid input must aim at its current original visible living focus, independently of ordinary movement')
                if cast['input_reason']=='observed_attacking_ranged_once':
                    proof=cast.get('ranged_supplement')
                    require(type(proof)is dict and set(proof)=={'original_target','original_actor','original_world','first_observed_tick',
                            'original_native_entity_id','current_native_entity_id',
                            'same_original_body_actor_world','current_loaded_original_body','native_active_attempt','previous_supplements',
                            'supplements_after','maximum_per_original_body','maximum_distance','native_projectile_cooldown_before'},
                            'A supplemental ranged input needs its bounded original physical-body and native-attempt observation')
                    first_focus=min(choice['native_tick']for choice in focus if choice['target']==cast['target'])
                    capture=captured_bodies.get(cast['target'])
                    require(proof['original_target']==cast['target']and proof['original_actor']==row['owner']
                            and proof['original_world']==budget['world']and type(proof['first_observed_tick'])is int
                            and 0<proof['first_observed_tick']<=first_focus<=cast['native_tick']
                            and capture is not None and proof['first_observed_tick']==capture['native_tick']
                            and proof['original_actor']==capture['actor']and proof['original_world']==capture['world']
                            and type(proof['original_native_entity_id'])is int and type(proof['current_native_entity_id'])is int
                            and proof['original_native_entity_id']==proof['current_native_entity_id']==capture['native_entity_id']
                            and all(proof[k]is True for k in('same_original_body_actor_world','current_loaded_original_body','native_active_attempt')),
                            'UUID/tag agreement alone cannot replace the same original live body, actor, world and current native attempt')
                    require(all(type(proof[k])is int for k in('previous_supplements','supplements_after','maximum_per_original_body',
                                'maximum_distance','native_projectile_cooldown_before'))
                            and proof['previous_supplements']==0 and proof['supplements_after']==proof['maximum_per_original_body']==1
                            and proof['maximum_distance']==18 and proof['native_projectile_cooldown_before']==0
                            and cast['target']not in ranged_supplement_targets,
                            'One genuine paid supplement per original ranged body cannot reset after focus, LOS or cooldown changes')
                    ranged_supplement_targets.add(cast['target'])
                else:
                    require('ranged_supplement'not in cast,'Opening and original melee reasons cannot carry a hidden ranged supplement')
                prior_tick=cast['native_tick']
            basics=row['native_job_original_basic_inputs'];require(0<len(basics)<=512,'Bounded original unpaid native basic inputs must be distinct from paid addon receipts')
            for basic in basics:
                require(basic['skill']=='Flame Weaving' and basic['native_slot']==basic_setup['slot'] and basic['target']in enemies
                        and type(basic['native_tick'])is int and basic['native_tick']>0 and basic['target_current_ray']is True
                        and basic['target_first_observed_body']==basic['target']
                        and type(basic['target_native_fire_immune'])is bool
                        and type(basic['target_native_invulnerable_time'])is int and 0<=basic['target_native_invulnerable_time']<=10
                        and isinstance(basic['target_health'],(int,float))and math.isfinite(basic['target_health'])and basic['target_health']>0,
                        'Original native basic input still requires its learned slot and actual visible living target/hurt window')
                preceding=[choice for choice in focus if choice['native_tick']<=basic['native_tick']]
                require(preceding and preceding[-1]['target']==basic['target'],'Native basic input must use the same current original offensive focus')
                require(all(isinstance(basic[k],(int,float))and math.isfinite(basic[k])for k in('mana_before','mana_after'))
                        and basic['mana_before']==basic['mana_after']>=0 and type(basic['native_quote'])is int and basic['native_quote']==0
                        and basic['native_cooldown_after']==9 and type(basic['native_recovery_before'])is int and basic['native_recovery_before']>=0
                        and basic['native_recovery_after']==40,'Zero-cost native basic must retain its real cooldown, exact zero quote and full original recovery delay even at low mana')
                require(type(basic['addon_paid_hits_before'])is int and basic['addon_paid_hits_before']>=0 and basic['addon_paid_hits_before']==basic['addon_paid_hits_after']
                        and type(basic['native_mode_before'])is bool and basic['native_mode_after']==basic['native_mode_before']
                        and type(basic['native_page_before'])is int and basic['native_page_before']in(1,2)and basic['native_page_after']==basic['native_page_before'],
                        'Native basic inputs cannot mint paid addon outcomes or leave unrelated native page/mode changes')
            shot_ticks=sorted(cast['native_tick']for cast in [*casts,*basics])
            require(all(right-left>=12 for left,right in zip(shot_ticks,shot_ticks[1:])),
                    'Native basics and paid projectiles share the same observed stagger; free input cannot overlap a paid shot')
            domains=row['native_job_original_domain_inputs'];deadlines={};prior_domain_tick=None
            require(row.get('native_job_domain_input_controller')=='observed_effective_domains_full_lifetime_nonoverlap'
                    and 2<=len(domains)<=128 and {d['ability']for d in domains}<={'ice_2','fire_2'},
                    'Effective original paid domains must exercise bounded full-lifetime separation without spending on an immune observed target')
            for index,domain in enumerate(domains):
                world=domain['world'];now=domain['world_tick']
                rotation=0 if index==0 else 1 if domains[index-1]['ability']=='ice_2'else 0
                require(isinstance(world,str)and re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9_./-]+',world)
                        and type(now)is int and now>=0 and type(domain['native_tick'])is int and domain['native_tick']>0
                        and(prior_domain_tick is None or domain['native_tick']>prior_domain_tick)
                        and type(domain['original_rotation'])is int and domain['original_rotation']==rotation
                        and type(domain['nearby_native_fire_immune'])is bool
                        and domain['ability']==('ice_2'if domain['nearby_native_fire_immune']else('ice_2','fire_2')[rotation]),
                        'Every actual domain choice must retain observed native fire immunity and its previous real input rotation')
                require(domain['duration_ticks']==120 and domain['pulse_ticks']==20
                        and domain['previous_paid_until']==deadlines.get(world,0)
                        and now>=domain['previous_paid_until']and domain['paid_until']==now+120,
                        'World-time pulses require the full paid120-tick lifetime to finish; a short start stagger still overlaps')
                require(domain['nearby_original_body']in enemies and isinstance(domain['nearby_distance_squared'],(int,float))
                        and math.isfinite(domain['nearby_distance_squared'])and 0<=domain['nearby_distance_squared']<25,
                        'Ordinary area input requires a current nearby original native body')
                require(all(isinstance(domain[k],(int,float))and math.isfinite(domain[k])for k in('mana_before','mana_after'))
                        and type(domain['native_quote'])is int and domain['native_quote']>0
                        and domain['mana_before']-domain['mana_after']==domain['native_quote']==domain['receipt_paid']and domain['mana_after']>=0
                        and type(domain['native_cooldown_before'])is int and domain['native_cooldown_before']==0
                        and domain['native_cooldown_after']==160 and domain['receipt_actor']==row['owner']
                        and str(uuid.UUID(domain['native_receipt']))==domain['native_receipt']and domain['native_receipt']not in native_receipts,
                        'A handled-but-refused input cannot supply a paid domain lifetime, native receipt or cooldown')
                earlier=[d for d in domains[:index]if d['world']==world and d['ability']==domain['ability']]
                require(not earlier or now-earlier[-1]['world_tick']>=160,
                        'Selecting ice again for fire immunity cannot bypass its original longer160-tick cooldown')
                native_receipts.add(domain['native_receipt']);deadlines[world]=domain['paid_until'];prior_domain_tick=domain['native_tick']
                require(len(deadlines)<=4,'Native domain evidence cannot expand its bounded world record')
            verify_retreat_holds(row)
            verify_crowded_native_inputs(row,enemies)
            verify_crowd_passage_inputs(row,enemies)
            retreat=row['native_job_retained_retreat_inputs'];require(len(retreat)<=128,'Ordinary retained retreat observations must remain bounded')
            prior_retreat=None
            for move in retreat:
                require(type(move['native_tick'])is int and move['native_tick']>0 and (prior_retreat is None or move['native_tick']>prior_retreat)
                        and move['maximum_directions']==16 and move['maximum_supported_steps']==8
                        and type(move['observed_original_bodies'])is int and 0<=move['observed_original_bodies']<=64
                        and type(move['continued_tangent'])is bool and move['native_step']in(.18,.28),
                        'Continuous steering keeps the original sixteen-direction/eight-step/sixty-four-body search and ordinary input speed')
                for key in('origin','supported_goal','heading','previous_heading'):
                    point=move[key];require(type(point)is dict and set(point)=={'x','y','z'}
                            and all(type(v)in(int,float)and math.isfinite(v)and abs(v)<=30_000_000 for v in point.values()),
                            'A steering observation must contain finite original native coordinates and direction')
                delta=[move['supported_goal'][k]-move['origin'][k]for k in('x','y','z')]
                heading=[move['heading'][k]for k in('x','y','z')];previous=[move['previous_heading'][k]for k in('x','y','z')]
                actual=math.sqrt(sum(v*v for v in delta));length=sum(v*v for v in heading);prior_length=sum(v*v for v in previous)
                require(all(type(move[k])in(int,float)and math.isfinite(move[k])for k in('travel','nearest_original_enemy_squared'))
                        and 0<move['travel']<=8*move['native_step']+1e-6 and abs(actual-move['travel'])<1e-6
                        and move['nearest_original_enemy_squared']>=4 and abs(length-1)<1e-6 and abs(heading[1])<1e-9
                        and (prior_length==0 or abs(prior_length-1)<1e-6)
                        and sum(a*b for a,b in zip(delta,heading))>=actual-1e-6,
                        'The selected original supported tangent cannot teleport, reverse its declared path or discard current hostile clearance')
                if move['continued_tangent']:
                    require(abs(prior_length-1)<1e-6 and sum(a*b for a,b in zip(previous,heading))>.999999
                            and abs(move['travel']-8*move['native_step'])<1e-6,
                            'A continued tangent must retain its real previous direction for one fully checked ordinary stretch')
                prior_retreat=move['native_tick']
            outcomes=row['native_job_original_class_paid_outcomes'];require(0<len(outcomes)<=512 and row['native_job_actual_paid_hits']>=len(outcomes),'Native class quest needs actual paid source outcomes')
            events=set()
            for fact in outcomes:
                require(str(uuid.UUID(fact['event']))==fact['event'] and fact['event'] not in events and fact['target'] in enemies
                        and fact['ability'] in ('fire_1','fire_2','ice_1','ice_2','wind_1','earth_1') and fact['actual']>0 and fact['native_tick']>0,
                        'Actual ordinary native class lease/receipt outcomes required; pre-Job Sans casts and copied targets are forbidden')
                events.add(fact['event'])
            require(sum(fact['actual'] for fact in outcomes)<=row['native_job_actual_paid_damage']+.000001,'Observed original native class damage cannot exceed actual paid outcomes')
        else:
            require(row['initial_ready_tick']>0 and re.fullmatch('[0-9a-f]{64}',row['archive_sha256'])
                    and row['native_job_trial_loan_original_class']=='sololeveling:combat_mage','Actual arena must establish fresh native Sans custody without replacing the original class')
            historical=row['archive_sha256']
            require(all(row.get(k) is True for k in ('native_job_original_eligibility_reopened','native_job_six_real_chambers','native_job_original_selection_and_finish','native_job_no_authority_grant','native_job_completed_certificate_rejected_during_custody_retirement','native_job_actual_claim_after_fresh_custody')),'Persisted real prerequisites, all six chambers, original selection/finish and no unearned Authority required')
            require(row.get('native_job_completed_native_proof') is True and row.get('native_job_temporary_loan_revoked') is True,'Completed actual native Job and settled temporary loan required')
            before_flight=row['native_job_preclaim_learned'];after_flight=row['native_job_postclaim_learned']
            utility_names=set(COMPLETED_JOB_UTILITIES.values())
            require(all(type(names)is list and 0<len(names)<=256 and all(isinstance(n,str)and n for n in names)
                        and len(names)==len(set(names))for names in(before_flight,after_flight))
                    and 'Soul Levitation'not in before_flight and 'Soul Levitation'in after_flight
                    and not utility_names&set(before_flight) and utility_names<=set(after_flight)
                    and set(before_flight)<=set(after_flight)
                    and set(after_flight)-set(before_flight)<={'Bone Barrage','Gaster Blaster','Hunter Shortcut','Hunter Soul Grip','Hunter Emergency Shortcut','Hunter Sans Authority','Soul Levitation'}|utility_names
                    and row.get('native_job_flight_root')=='sans_soul_levitation'and row.get('native_job_flight_original_periodic_owner')is True,
                    'A real first native Job may learn canonical Flight/utilities only after claim, without losing old skills or adding unearned later roots')
            require(row.get('native_job_utility_roots')==COMPLETED_JOB_UTILITIES
                    and row.get('native_job_utilities_completed_native_job')is True and row.get('native_job_utilities_original_periodic_owner')is True,
                    'First-Job utilities need actual completed native ownership and the original periodic learner, not historical names')
            require(row['native_job_actual_identity']=='huntersgates:soul_warden' and row['native_job_actual_job']>0,'Actual original stable native Vessel assignment required')
            required={'GASTER':2,'BONES':2,'GRAVITY':1,'EVASION':1,'COMBINED':3,'GUARDIAN':1}
            require(set(row['native_job_actual_chambers'])==set(required) and set(row['native_job_original_chamber_enemies'])==set(required),'Each genuine chamber must retain its actual original bodies')
            ids=[]
            for chamber,count in required.items():
                actors=row['native_job_original_chamber_enemies'][chamber];require(len(actors)==count and all(str(uuid.UUID(a))==a for a in actors),'Wrong original chamber enemy custody');ids+=actors
            require(len(ids)==len(set(ids))==10,'No copied/replaced original body can certify another chamber')
    require(digest(output/'native-world/data'/('huntersgates_sans_legacy_'+rows[0]['owner']+'.dat'))==historical,'Original first-Job arena custody archive bytes changed')
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':historical,'scenario':'native-job','scope':'Actual original native quest and replacement six chambers/original Vessel selection only. Initial awakening/level40/resources are controlled; no earned level/mastery history, later Authority/trial/rendered/full Sans acceptance.'}

def verify_melee_results(output,host):
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and host['development']=='beginner' and host['scenario']=='melee' and len(host['processes'])==3,'Separate actual native melee proof requires three completed original processes')
    require(len({(r['pid'],r['process_started']) for r in rows})==3 and len({r['owner'] for r in rows})==len({r['world'] for r in rows})==len({r['learned'] for r in rows})==1,'Original owner/world/learned list must persist across separate native melee processes')
    historical=None;enemies=set()
    for stage,row,process in zip(STAGES,rows,host['processes']):
        require(row['schema']==1 and row['status']=='passed' and row['stage']==process['stage']==stage and row['source']==host['source'] and row['run']==host['run'] and row['pid']==process['pid'],'Wrong original melee process identity/source')
        require(row['qualification_scenario']=='melee' and row['development']=='beginner' and row['controlled_mastery_fixture'] is True and process['exit_code']==0 and not process['timed_out'],'No other journey/mastery fixture can stand in for actual native melee')
        require(row['world']==str(output/'native-world') and str(uuid.UUID(row['owner']))==row['owner'] and digest(output/'player-files'/stage/(row['owner']+'.dat'))==process['native_player_sha256'] and digest(output/(stage+'-console.log'))==process['log_sha256'],'Original native melee player/log/world bytes changed')
        if stage=='seed':continue
        require(row['initial_ready_tick']>0 and re.fullmatch('[0-9a-f]{64}',row['archive_sha256']) and (historical is None or historical==row['archive_sha256']),'Actual original saved actor custody/archive required')
        historical=row['archive_sha256'];enemy=row['melee_original_enemy'];require(str(uuid.UUID(enemy))==enemy and enemy not in enemies,'Original distinct live native enemy required in each process');enemies.add(enemy)
        require(row['melee_paid_native_mana']==row['melee_paid_native_debit']>0 and row['melee_actual_displacement']>.5 and 0<=row['melee_original_attack_clock']<=4 and row['melee_original_recovery']>0,'Actual native melee readiness, paid original bank and actual movement required')
        move=row['melee_actual_paid_movement'];require(move['moved'] is True and move['result']=='CURRENT' and enemy in move['originalThreatSources'],'Actual original melee source must belong to the paid native movement')
        require(type(row.get('melee_enemy_ticks_after_payment')) is int and type(row.get('melee_server_ticks_after_payment')) is int
                and 8<=row['melee_enemy_ticks_after_payment']<=row['melee_server_ticks_after_payment']<=180
                and row['melee_enemy_ticks_after_payment']<=row['melee_actual_native_enemy_ticks']
                and type(row.get('melee_positive_incoming')) is int and row['melee_positive_incoming']==0,
                'Both the actual hostile body and the server must complete the eight-tick contact window without a hit')
        require(row['melee_actual_native_enemy_ticks']>=5 and row['melee_positive_no_native_health_loss'] is True and row['melee_disabled_actual_health_lost']>0 and row['melee_disabled_original_incoming_events']>0,'Real native opponent ticks/escape and real damage with defense disabled required')
        require(row['melee_original_ai_physics_and_damage_preserved'] is True and row['melee_original_automatic_preference_restored'] is True and row['melee_disabled_no_payment_or_free_defense'] is True,'No AI/physics/damage bypass, new debit/immunity or silent saved preference reset in negative control')
        require(row.get('melee_default_runtime_present_before_payment') is True,'Automatic native defense must be armed without a prior ranged cast or diagnostic runtime creation')
        require(row.get('ordinary_mastery_no_optional_observer') is True and row['ordinary_mastery_actual_health_lost']>0 and row['ordinary_mastery_paid_native_mana']>0
                and row['ordinary_mastery_after_tick']>row['ordinary_mastery_before_tick'] and row.get('ordinary_mastery_original_evidence_changed') is True,'Actual useful paid ordinary combat must change the existing native mastery evidence without installing an optional observer')
        require(row.get('ordinary_mastery_input_controller')=='native_white_barrage_settings'
                and row.get('ordinary_mastery_selected_pattern')=='BARRAGE' and row.get('ordinary_mastery_selected_color')=='WHITE'
                and row.get('ordinary_mastery_settings_preserved_native_owners')is True and row.get('ordinary_mastery_original_settings_restored')is True,
                'The ordinary mastery input must select existing White/Barrage through native settings and restore unrelated original custody')
        source=row.get('ordinary_mastery_original_source');cast_tick=row.get('ordinary_mastery_original_cast_tick')
        require(isinstance(source,str)and str(uuid.UUID(source))==source and type(cast_tick)is int and cast_tick>0,
                'One original actually paid native Bone source and its original cast tick are required')
        frames=row.get('ordinary_mastery_actual_bone_frames');require(type(frames)is list and 0<len(frames)<=16,'Actual bounded native primitive frames are required')
        prior_frame_tick=cast_tick;prior_revision=-1;fired=False
        for frame in frames:
            require(frame['source']==source and frame['original_target']==enemy and type(frame['native_tick'])is int
                    and prior_frame_tick<frame['native_tick']<=cast_tick+104 and type(frame['revision'])is int and frame['revision']>prior_revision,
                    'A displayed primitive must belong to the original paid body/target and an increasing native source tick')
            nodes=frame['nodes'];require(type(nodes)is list and 0<len(nodes)<=384 and len({n['id']for n in nodes})==len(nodes),'Original finite Bone primitive identities must not be duplicated')
            for node in nodes:
                require(type(node['id'])is int and 0<=node['id']<384 and node['kind']=='STANDARD' and node['color']=='WHITE' and type(node['charging'])is bool,
                        'The actual ordinary baseline source must retain its selected original White Standard primitive')
                for key in('base','tip'):
                    require(type(node[key])is dict and set(node[key])=={'x','y','z'}and all(type(v)in(int,float)and math.isfinite(v)for v in node[key].values()),
                            'Original native primitive geometry must remain finite')
                if not node['charging']:
                    require(frame['native_tick']-cast_tick>=8,'An ordinary White primitive cannot bypass the original native charge')
                    fired=True
            prior_frame_tick=frame['native_tick'];prior_revision=frame['revision']
        require(fired,'A charging display alone cannot replace an actual fired primitive and useful native damage')
    return {'status':'passed','source':host['source'],'run':host['run'],'distinct_native_processes':3,'archive_sha256':historical,'scenario':'melee','scope':'Audited native melee perception, actual paid escape/disabled-defense hit, and existing mastery owner receiving real unobserved paid damage. Controlled starting character and vanilla regression target; not earned level/trial history, all attacks, rendered or full Sans acceptance.'}

def verify_results(output,host):
    require(host.get('scenario','combat')!='learning',
            'The old standalone pre-Job Sans learning scenario cannot qualify current native classes; the current first-Job path has its own strict evidence.')
    for stage in STAGES:
        row=read_json(output/(stage+'-result.json'))
        if stage=='seed':require(row.get('seed_original_periodic_learning_settled') is True and row.get('seed_original_learning_native_ticks',0)>=40,
                'Freeze the original learned list only after two actual native periodic class-owner cadences and a stable cadence')
        if host.get('scenario')!='native-job':require(row.get('qualification_path')=='post_job_migration' and row.get('controlled_native_job_fixture') is True
                and row.get('native_job_setup')=='synthetic_prerequisites_native_selector'
                and row.get('native_job_identity')=='huntersgates:soul_warden' and row.get('native_job_custody') is True,
                'Actual current native Judgment job/claim custody and explicit synthetic prerequisite disclosure required in every process')
        require(row.get('native_connection_registered') is True and row.get('native_connection_current_listener') is True and row.get('native_actual_player_ticks',0)>=2,'Original native server connection/current listener must actually tick the physical player body in every process')
    if host.get('scenario')=='native-job':return verify_native_job_results(output,host)
    if host.get('scenario')=='melee':return verify_melee_results(output,host)
    if host.get('scenario')=='post-job-learning':return verify_post_job_learning_results(output,host)
    if host.get('scenario')=='gravity':return verify_gravity_results(output,host)
    if host.get('scenario')=='lifecycle':return verify_lifecycle_results(output,host)
    require(host.get('scenario','combat')=='combat','Unknown native Sans qualification scenario')
    rows=[read_json(output/(stage+'-result.json')) for stage in STAGES]
    require(host['status']=='passed' and len(host['processes'])==3,'All three native processes must complete')
    identities=set();controls=set();archive=None;learned=None;pose_events=set()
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
            previous_tick=previous_generation=0
            for key,ability,gesture in (('native_paid_aim','gaster_blaster','AIM'),('native_paid_bone_pose','bone_barrage','FAN')):
                pose=row.get(key)
                require(type(pose) is dict and pose.get('source')==ability and pose.get('gesture')==gesture,
                        'The original paid Gaster and Bone inputs need their own server cues')
                event=pose.get('event')
                require(isinstance(event,str) and re.fullmatch(r'[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}',event)
                        and uuid.UUID(event).int!=0 and event not in pose_events,
                        'A native event may back only one combat pose including across restarts')
                pose_events.add(event)
                require(type(pose.get('generation')) is int and pose['generation']>previous_generation
                        and type(pose.get('native_tick')) is int and pose['native_tick']>previous_tick,
                        'The paid Bone pose must follow Gaster in this live server process')
                previous_tick,previous_generation=pose['native_tick'],pose['generation']
            require(row['initial_ready_tick']>0 and row['paid_native_mana']>0 and row['paid_native_debit']==row['paid_native_mana']
                    and row['native_cooldown_at_commit']>0 and row['paid_damage_facts']>0 and row['actual_health_lost']>0
                    and row['earliest_damage_after_native_ticks']>=8,'Missing native custody/payment/charge/damage proof')
            require(row.get('settings_only_native_wheel') is True and row['settings_revision_after']==row['settings_revision_before']+1,'A settings-only native wheel must complete its actual revision check without casting')
            require(all(row.get(k) is True for k in ('manual_settings_original_lease_without_cast','manual_settings_replay_and_unknown_rejected','manual_settings_exact_choices_restored','manual_settings_native_menu_uses_current_session')),'Actual manual edit/restore, replay rejection and the adopted native menu route are mandatory; no cast or retired menu may substitute')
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
            require(row['bone_naturally_stationary_ticks_before_cast']>=8 and 0<row['bone_natural_settling_ticks']<60
                    and row.get('bone_natural_setup_no_motion_or_payment') is True,'Original native body must naturally settle before the stationary Bone proof, without forced movement or free funding')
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
            expected_root='sans_instinctive_dodge' if host['development']=='advanced' else 'sans_emergency_shortcut'
            require(row['evasion_original_learned_root']==expected_root and row.get('evasion_original_alias_clock_preserved') is True,
                    'Actual canonical/legacy learned evasion alias must preserve both its original native clock and the merged canonical deadline')
            require(row['manual_evasion_paid_native_mana']>0 and row['manual_evasion_paid_native_debit']==row['manual_evasion_paid_native_mana'] and row['manual_evasion_actual_displacement']>.5
                    and all(row.get(k) is True for k in ('manual_evasion_real_arrow_missed','manual_evasion_automatic_disabled','manual_evasion_source_capacity_released','manual_evasion_input_replay_rejected')),
                    'Actual emergency key must pay/move/miss using the learned canonical/legacy alias even with automatic evasion disabled; exact cleanup and replay rejection required')
            if archive is None:archive=row['archive_sha256']
            require(row['archive_sha256']==archive,'Historical original archive must remain unchanged')
        require(row['development']==host['development'] and row.get('controlled_mastery_fixture') is True,'Development fixture must be explicit and consistent across actual JVMs')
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
            'scope':'Controlled post-Job native save/adopt/reopen/death, original Judgment job/claim custody and paid finite Gaster/Bone sources. Synthetic initial quest prerequisites and historical research, not naturally earned Job/mastery/trial/Authority, rendered or full redesign acceptance.'}

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--source',required=True);parser.add_argument('--development',choices=['beginner','advanced'],default='beginner');parser.add_argument('--scenario',choices=['combat','lifecycle','gravity','post-job-learning','native-job','melee'],default='combat');args=parser.parse_args()
    require(args.scenario in ('combat','post-job-learning','native-job','melee') or args.development=='advanced','Lifecycle/gravity use their explicit controlled Advanced native seed')
    require(args.scenario not in ('post-job-learning','native-job','melee') or args.development=='beginner','Learning/first Job cannot use a controlled Advanced mastery fixture')
    exact_source(args.source);output=ROOT/('addon/build/sans-ranged-journey'+('-melee' if args.scenario=='melee' else '-native-job' if args.scenario=='native-job' else '-post-job-learning' if args.scenario=='post-job-learning' else '-lifecycle' if args.scenario=='lifecycle' else '-gravity' if args.scenario=='gravity' else '-advanced' if args.development=='advanced' else ''));output.mkdir(parents=True,exist_ok=False)
    host={'schema':1,'status':'running','source':args.source,'run':str(uuid.uuid4()),'processes':[],'development':args.development,'scenario':args.scenario};failure=None
    try:
        reserve(output)
        from run_alpha2_native_components import gradle_launcher
        gradle=[*gradle_launcher('./gradlew' if os.name!='nt' else 'gradlew.bat'),'--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true',':prepareSansRangedJourneyEnvironment']
        with (output/'prepare.log').open('wb') as log:subprocess.run(gradle,cwd=ROOT/'addon',stdout=log,stderr=subprocess.STDOUT,check=True,timeout=900)
        prepared=ROOT/'addon/build/sans-ranged-prepared/prepared-source.json';manifest=verify_manifest(prepared,args.source);launch=manifest['launch'];shutil.copy2(prepared,output/'prepared-source.json')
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
            if stage=='adopted':
                native_adopt('shared',output/'native-world',output/'shared-backup',java,launch,output)
                native_adopt('ranged',output/'native-world',output/'ranged-backup',java,launch,output)
            command=[str(java),'-Xmx2048m','-Xms256m','-XX:ActiveProcessorCount=4','-XX:MaxDirectMemorySize=256m','@'+str(cp),'@'+launch['vm_file'],*launch['jvm_provider_arguments'],
                     '-Dhuntersgates.workshopRestart=false','-Dhuntersgates.progressionJourney=false','-Dhuntersgates.sansRangedJourney=true',
                     '-Dhuntersgates.sansMeleeJourney='+str(args.scenario=='melee').lower(),'-Dhuntersgates.sansNativeJobJourney='+str(args.scenario=='native-job').lower(),'-Dhuntersgates.sansLearningJourney='+str(args.scenario=='post-job-learning').lower(),'-Dhuntersgates.sansGasterLifecycle='+str(args.scenario=='lifecycle').lower(),'-Dhuntersgates.sansGravityJourney='+str(args.scenario=='gravity').lower(),'-Dhuntersgates.sansRangedJourneyDevelopment='+args.development,'-Dhuntersgates.sansRangedJourneyStage='+stage,'-Dhuntersgates.sansRangedJourneyRun='+host['run'],'-Dhuntersgates.sansRangedJourneySource='+args.source,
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
