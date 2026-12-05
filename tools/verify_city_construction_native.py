"""Verify physical native construction evidence; this is not transport or full-city acceptance."""
from pathlib import Path
import argparse,hashlib,json,re
OWNERS={'huntersgates_countries','huntersgates_physical_cities','huntersgates_city_provider','huntersgates_modern_world','huntersgates_infrastructure','huntersgates_road_network','huntersgates_road_construction','huntersgates_rail_infrastructure','huntersgates_waterway_survey'}
def verify(result:Path,world:Path,source:str,reopen=False,original:Path|None=None):
    data=json.loads(result.read_text(encoding='utf-8'))
    if data.get('schema')!=2 or data.get('status')!='passed' or data.get('source')!=source:raise ValueError('Missing, failed or stale native construction evidence')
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
    if reopen:
        if original is None:raise ValueError('Reopen needs the immutable original successful fresh result')
        original_bytes=original.read_bytes();earlier=json.loads(original_bytes.decode('utf-8'))
        if data.get('previous_result_sha256')!=hashlib.sha256(original_bytes).hexdigest():raise ValueError('Reopen is not bound to the original result bytes')
        if earlier.get('source')!=source or earlier.get('status')!='passed' or earlier.get('native_stop_completed') is not True or earlier.get('mode')!='fresh':raise ValueError('Missing source-matched original fresh proof')
        old={x['name']:x for x in earlier.get('checks',[])}
        if old.get('existing_owners_and_final_native_grades_active')!=active or old.get('actual_original_hospital_constructed_and_ready')!=built or old.get('actual_native_roads_surface_constructed')!=road:raise ValueError('Actual construction or physical blocks changed across reopen')
        restored=values['real_reopen_restores_frozen_city_construction']
        if restored.get('resurveyed_city_terrain') is not False or restored.get('same_facility')!=built['facility']:raise ValueError('Missing original saved readiness/no-resurvey observation')
    return data

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('result',type=Path);p.add_argument('--world',type=Path,required=True);p.add_argument('--source',required=True);p.add_argument('--reopen',action='store_true');p.add_argument('--original',type=Path);a=p.parse_args()
    data=verify(a.result,a.world,a.source,a.reopen,a.original);print('Verified',len(data['checks']),'native construction component checks; full transport/city acceptance remains separate')
if __name__=='__main__':main()
