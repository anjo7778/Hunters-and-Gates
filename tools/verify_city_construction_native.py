"""Verify physical native construction evidence; this is not transport or full-city acceptance."""
from pathlib import Path
import argparse,hashlib,json,re,math
from uuid import UUID
OWNERS={'huntersgates_countries','huntersgates_physical_cities','huntersgates_city_provider','huntersgates_modern_world','huntersgates_infrastructure','huntersgates_road_network','huntersgates_road_construction','huntersgates_rail_infrastructure','huntersgates_waterway_survey'}
def verify(result:Path,world:Path,source:str,reopen=False,original:Path|None=None,traffic=False):
    data=json.loads(result.read_text(encoding='utf-8'))
    if data.get('schema') not in (2,3) or data.get('status')!='passed' or data.get('source')!=source:raise ValueError('Missing, failed or stale native construction evidence')
    if data.get('mode','fresh')!=('reopen' if reopen else 'fresh'):raise ValueError('Wrong native persistence mode')
    if data.get('native_version')!='7.3.1+hg.civilization.2' or data.get('native_stop_completed') is not True:raise ValueError('Wrong native source or no successful native shutdown')
    if type(data.get('elapsed_ms')) is not int or not 0<data['elapsed_ms']<=1_200_000:raise ValueError('Missing bounded real elapsed time')
    if not (world/'level.dat').is_file():raise ValueError('No actual saved world')
    saved=data.get('saved_owner_sha256',{})
    if not {n+'.dat' for n in OWNERS}.issubset(saved):raise ValueError('A required original saved owner is missing')
    for name,sha in saved.items():
        if not re.fullmatch(r'huntersgates_[a-z_]+\.dat',name):raise ValueError('Invalid saved owner path')
        if hashlib.sha256((world/'data'/name).read_bytes()).hexdigest()!=sha:raise ValueError('Actual owner bytes differ from final native save')
    expected={'existing_owners_and_final_native_grades_active','facility_is_not_ready_from_metadata','actual_original_hospital_constructed_and_ready','original_native_water_columns_retained','native_fleet_assignments_reject_disconnected_country_hubs','actual_native_roads_surface_constructed'}
    if data['schema']==3:expected.add('original_native_deferred_terrain_completed_and_owned_blocks_preserved')
    if traffic:
        if data.get('traffic_mode') is not True:raise ValueError('Missing explicit generated-road traffic mode')
        expected.add('actual_native_bus_and_same_npc_traverse_generated_road')
    before_name='facility_ready_from_actual_previous_construction' if reopen else 'facility_is_not_ready_from_metadata'
    if reopen:
        expected.remove('facility_is_not_ready_from_metadata');expected.add(before_name);expected.add('real_reopen_restores_frozen_city_construction')
    checks=data.get('checks',[])
    if len(checks)!=len(expected) or {x.get('name') for x in checks}!=expected:raise ValueError('Missing or duplicate physical construction checks')
    water=next(x for x in checks if x['name']=='original_native_water_columns_retained')
    if water.get('height')!=384 or water.get('matching_blocks')!=384 or type(water.get('waterway_probes')) is not int or not 0<=water['waterway_probes']<=32768 or type(water.get('accepted_connections')) is not int or not 0<=water['accepted_connections']<=576 or not re.fullmatch('[0-9a-f]{64}',water.get('waterway_fingerprint','')):raise ValueError('Missing actual original native block-column proof')
    values={x['name']:x for x in checks};active=values['existing_owners_and_final_native_grades_active'];before=values[before_name];built=values['actual_original_hospital_constructed_and_ready']
    road=values['actual_native_roads_surface_constructed'];sample=road.get('sample')
    if (road.get('block')!='roads:asphalt' or type(road.get('layers')) is not int or road['layers']!=16
            or road.get('head_clear') is not True or road.get('policy')!='roads_2_0_layered_half_steps_v1'
            or not isinstance(sample,list) or len(sample)!=3 or any(type(n) is not int for n in sample)
            or abs(sample[0])>2_000_000 or abs(sample[2])>2_000_000 or not -64<=sample[1]<=319):raise ValueError('Missing actual full-layer native Roads block or driving clearance')
    if any(type(active.get(k)) is not int or active[k]<=0 for k in ['city_sites','admitted','facilities']) or not active['admitted']<=active['city_sites']<=288:raise ValueError('No actual finite original city/facility plan')
    for key in ['roads','rail','infrastructure']:
        if not re.fullmatch('[0-9a-f]{64}',active.get(key,'')):raise ValueError('Missing original physical plan identity')
    if not before.get('facility') or before['facility']!=built.get('facility') or type(before.get('required_chunks')) is not int or not 1<=before['required_chunks']<=100 or built.get('full_chunks')!=before['required_chunks']:raise ValueError('Actual completion does not match the originally unbuilt facility')
    if any(type(built.get(k)) is not int or built[k]<2 for k in ['beds','doors','rooms']) or not re.fullmatch('[0-9a-f]{64}',built.get('block_sha256','')):raise ValueError('Missing furnished physical hospital observation')
    if traffic:_traffic(values['actual_native_bus_and_same_npc_traverse_generated_road'],active)
    if data['schema']==3:
        _terrain(values['original_native_deferred_terrain_completed_and_owned_blocks_preserved'],world,reopen,road,before)
    if reopen:
        if original is None:raise ValueError('Reopen needs the immutable original successful fresh result')
        original_bytes=original.read_bytes();earlier=json.loads(original_bytes.decode('utf-8'))
        if data.get('previous_result_sha256')!=hashlib.sha256(original_bytes).hexdigest():raise ValueError('Reopen is not bound to the original result bytes')
        if earlier.get('source')!=source or earlier.get('status')!='passed' or earlier.get('native_stop_completed') is not True or earlier.get('mode')!='fresh':raise ValueError('Missing source-matched original fresh proof')
        old={x['name']:x for x in earlier.get('checks',[])}
        if traffic:
            if earlier.get('traffic_mode') is not True:raise ValueError('Original fresh world lacks generated-road traffic evidence')
            first=old.get('actual_native_bus_and_same_npc_traverse_generated_road',{});current=values['actual_native_bus_and_same_npc_traverse_generated_road']
            retired=[first.get('vehicle_uuid'),first.get('passenger_uuid'),*first.get('hitbox_uuids',[])]
            if current.get('previous_source_body_uuids')!=retired:raise ValueError('Reopen did not check the actual previously retired source bodies')
            if set(retired)&{current.get('vehicle_uuid'),current.get('passenger_uuid'),*current.get('hitbox_uuids',[])}:raise ValueError('Reopen cannot reuse a retired source body')
            for field in ['road_plan','route','references','course_end','native_chunks','pavement_sha256']:
                if first.get(field)!=current.get(field):raise ValueError('Generated native course changed across actual reopen: '+field)
        if old.get('existing_owners_and_final_native_grades_active')!=active or old.get('actual_original_hospital_constructed_and_ready')!=built or old.get('actual_native_roads_surface_constructed')!=road:raise ValueError('Actual construction or physical blocks changed across reopen')
        if data['schema']!=earlier.get('schema'):raise ValueError('Native proof profile changed across reopen')
        if data['schema']==3:
            terrain=values['original_native_deferred_terrain_completed_and_owned_blocks_preserved'];old_terrain=old.get(terrain['name'],{})
            if any(terrain.get(k)!=old_terrain.get(k) for k in ['chunk','road_chunk','samples','support_blocks','support_sha256','reference_sha256','policy','profile']):raise ValueError('Actual native reference terrain changed across reopen')
        restored=values['real_reopen_restores_frozen_city_construction']
        if restored.get('resurveyed_city_terrain') is not False or restored.get('same_facility')!=built['facility']:raise ValueError('Missing original saved readiness/no-resurvey observation')
    return data

def _terrain(terrain,world,reopen,road,before):
    if (terrain.get('profile')!='supported_native_deferred_stress_only' or terrain.get('policy')!='tellus_native_deferred_guard_v1'
            or any(terrain.get(k) is not True for k in ['pending_jobs_retired','tokens_retired','same_native_configuration'])
            or terrain.get('actual_save_reopen') is not reopen):raise ValueError('Missing actual native job retirement/explicit stress scope')
    for field in ['chunk','road_chunk']:
        value=terrain.get(field)
        if not isinstance(value,list) or len(value)!=2 or any(type(n) is not int or abs(n)>125000 for n in value):raise ValueError('Invalid actual native chunk coordinate')
    if terrain['road_chunk']!=[road['sample'][0]//16,road['sample'][2]//16]:raise ValueError('Protected callback job belongs to another road')
    samples=terrain.get('samples')
    if (not isinstance(samples,list) or len(samples)!=16 or terrain.get('support_blocks')!=48
            or any(not isinstance(p,list) or len(p)!=3 or any(type(n) is not int for n in p) or not -62<=p[1]<=318
                   or [p[0]//16,p[2]//16]!=terrain['chunk'] for p in samples)
            or len({tuple(p) for p in samples})!=16):raise ValueError('Missing finite actual full-chunk support samples')
    for field in ['support_sha256','reference_sha256','before_city_sha256','before_reference_sha256']:
        if not re.fullmatch('[0-9a-f]{64}',terrain.get(field,'')):raise ValueError('Missing actual native terrain block digest')
    if terrain['support_sha256']!=terrain['reference_sha256']:raise ValueError('Native terrain differs from actual unwrapped reference')
    for name in ['original_city_token','original_reference_token','original_protected_road_token']:
        token=terrain.get(name)
        if type(token) is not int or (token!=0 if reopen else token<=0):raise ValueError('No original native queued token / unexpected reopened regeneration')
    if type(terrain.get('protected_hospital_jobs')) is not int or terrain['protected_hospital_jobs']!=(0 if reopen else before['required_chunks']):raise ValueError('Missing native hospital job retirement')
    for name in ['city_callback','reference_callback']:
        tick=terrain.get(name,{})
        if (any(type(tick.get(k)) is not int for k in ['calls','duplicates','wrong_owner','first_server_tick','last_server_tick'])
                or tick['calls']<2 or tick['duplicates']!=0 or tick['wrong_owner']!=0 or tick['first_server_tick']<0
                or tick['calls']>tick['last_server_tick']-tick['first_server_tick']+1):raise ValueError('Native callback ownership or real server tick cadence failed')
    chunk=terrain['chunk'];name=f'r.{chunk[0]//32}.{chunk[1]//32}.mca'
    if not (world/'region'/name).is_file() or not (world/'dimensions/huntersgates/city_tellus_reference/region'/name).is_file():raise ValueError('No actual saved native terrain/reference region pair')

def _traffic(record,active):
    if record.get('road_plan')!=active['roads'] or not re.fullmatch('[0-9a-f]{64}',record.get('pavement_sha256','')):raise ValueError('Missing original road owner or actual pavement fingerprint')
    route=record.get('route','')
    if not route.startswith(active['roads'][:32]+'-'):raise ValueError('Traffic route belongs to another original road plan')
    try:
        vehicle=UUID(record.get('vehicle_uuid',''));passenger=UUID(record.get('passenger_uuid',''));UUID(route[33:])
    except (ValueError,TypeError,AttributeError):raise ValueError('Missing actual vehicle/passenger/route identities')
    if vehicle==passenger:raise ValueError('Vehicle and passenger must be different actual native bodies')
    for key in ['same_passenger_aboard','ordinary_ai_and_gravity','source_bodies_removed','source_hitboxes_removed','owned_chunk_tickets_released']:
        if record.get(key) is not True:raise ValueError('Incomplete native body/custody/cleanup proof: '+key)
    hitboxes=record.get('hitbox_uuids',[])
    try:ids=[UUID(x) for x in hitboxes]
    except (ValueError,TypeError,AttributeError):raise ValueError('Invalid native collision-body identity')
    if not 1<=len(ids)<=16 or len(set(ids))!=len(ids) or vehicle in ids or passenger in ids:raise ValueError('Missing distinct actual native collision bodies')
    for key,high in [('generation_wall_ms',1_200_000),('settlement_wall_ms',30_000)]:
        if type(record.get(key)) is not int or not 0<=record[key]<=high:raise ValueError('Missing original bounded native generation/settlement timing')
    previous=record.get('previous_source_body_uuids')
    if not isinstance(previous,list) or record.get('previous_source_bodies_absent') is not True:raise ValueError('Missing source-body persistence cleanup observation')
    try:retired=[UUID(x) for x in previous]
    except (ValueError,TypeError,AttributeError):raise ValueError('Invalid retired native source identity')
    if len(retired)>18 or len(set(retired))!=len(retired):raise ValueError('Invalid retired native source list')
    for key,low,high in [('preparation_ticks',1,6000),('ticks',20,1750),('actor_ticks',20,1755),('native_game_ticks',20,1755),('parked_ticks',20,1750)]:
        if type(record.get(key)) is not int or not low<=record[key]<=high:raise ValueError('Invalid bounded native traffic timing: '+key)
    if record['actor_ticks']<record['ticks'] or record['native_game_ticks']!=record['ticks'] or record['parked_ticks']>record['ticks']:raise ValueError('Traffic must retain actual body and game tick continuity')
    for key in ['course_end','travelled','displacement','projected_progress','maximum_step','final_speed']:
        if type(record.get(key)) not in (int,float) or not math.isfinite(record[key]):raise ValueError('Missing finite actual traffic observation: '+key)
    if not 88<=record['course_end']<=128 or not 64<=record['projected_progress']<=record['course_end']+4:raise ValueError('Native bus did not complete its bounded original course')
    if not 60<=record['displacement']<=record['travelled']+1e-6 or not record['travelled']<=2*record['ticks'] or not 0<record['maximum_step']<2 or not abs(record['final_speed'])<.02:raise ValueError('Stationary, relocated or unbraked native traffic is not accepted')
    chunks=record.get('native_chunks',[])
    if not isinstance(chunks,list) or not 1<=len(chunks)<=64 or any(not isinstance(c,list) or len(c)!=2 or any(type(n) is not int for n in c) for c in chunks) or len({tuple(c) for c in chunks})!=len(chunks):raise ValueError('Missing bounded unique actual native course chunks')
    refs=record.get('references',[])
    if not isinstance(refs,list) or not 2<=len(refs)<=256 or any(not isinstance(x,str) or not x or len(x)>128 for x in refs) or len(set(refs))!=len(refs):raise ValueError('Missing original bounded route references')

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('result',type=Path);p.add_argument('--world',type=Path,required=True);p.add_argument('--source',required=True);p.add_argument('--reopen',action='store_true');p.add_argument('--original',type=Path);p.add_argument('--traffic',action='store_true');a=p.parse_args()
    data=verify(a.result,a.world,a.source,a.reopen,a.original,a.traffic);print('Verified',len(data['checks']),'native construction component checks; full transport/city acceptance remains separate')
if __name__=='__main__':main()
