"""Verify physical native construction evidence; this is not transport or full-city acceptance."""
from pathlib import Path
import argparse,hashlib,json,re
OWNERS={'huntersgates_countries','huntersgates_physical_cities','huntersgates_city_provider','huntersgates_modern_world','huntersgates_infrastructure','huntersgates_road_network','huntersgates_road_construction','huntersgates_rail_infrastructure','huntersgates_waterway_survey'}
def verify(result:Path,world:Path,source:str):
    data=json.loads(result.read_text(encoding='utf-8'))
    if data.get('schema')!=1 or data.get('status')!='passed' or data.get('source')!=source:raise ValueError('Missing, failed or stale native construction evidence')
    if data.get('native_version')!='7.3.1+hg.civilization.2' or data.get('native_stop_completed') is not True:raise ValueError('Wrong native source or no successful native shutdown')
    if type(data.get('elapsed_ms')) is not int or not 0<data['elapsed_ms']<=1_200_000:raise ValueError('Missing bounded real elapsed time')
    if not (world/'level.dat').is_file():raise ValueError('No actual saved world')
    saved=data.get('saved_owner_sha256',{})
    if not {n+'.dat' for n in OWNERS}.issubset(saved):raise ValueError('A required original saved owner is missing')
    for name,sha in saved.items():
        if not re.fullmatch(r'huntersgates_[a-z_]+\.dat',name):raise ValueError('Invalid saved owner path')
        if hashlib.sha256((world/'data'/name).read_bytes()).hexdigest()!=sha:raise ValueError('Actual owner bytes differ from final native save')
    expected={'existing_owners_and_final_native_grades_active','facility_is_not_ready_from_metadata','actual_original_hospital_constructed_and_ready','original_native_water_columns_retained','native_fleet_assignments_reject_disconnected_country_hubs'}
    checks=data.get('checks',[])
    if len(checks)!=len(expected) or {x.get('name') for x in checks}!=expected:raise ValueError('Missing or duplicate physical construction checks')
    water=next(x for x in checks if x['name']=='original_native_water_columns_retained')
    if water.get('height')!=384 or water.get('matching_blocks')!=384 or type(water.get('waterway_probes')) is not int or not 0<=water['waterway_probes']<=32768 or type(water.get('accepted_connections')) is not int or not 0<=water['accepted_connections']<=576 or not re.fullmatch('[0-9a-f]{64}',water.get('waterway_fingerprint','')):raise ValueError('Missing actual original native block-column proof')
    values={x['name']:x for x in checks};active=values['existing_owners_and_final_native_grades_active'];before=values['facility_is_not_ready_from_metadata'];built=values['actual_original_hospital_constructed_and_ready']
    if any(type(active.get(k)) is not int or active[k]<=0 for k in ['city_sites','admitted','facilities']) or not active['admitted']<=active['city_sites']<=288:raise ValueError('No actual finite original city/facility plan')
    for key in ['roads','rail','infrastructure']:
        if not re.fullmatch('[0-9a-f]{64}',active.get(key,'')):raise ValueError('Missing original physical plan identity')
    if not before.get('facility') or before['facility']!=built.get('facility') or type(before.get('required_chunks')) is not int or not 1<=before['required_chunks']<=100 or built.get('full_chunks')!=before['required_chunks']:raise ValueError('Actual completion does not match the originally unbuilt facility')
    if any(type(built.get(k)) is not int or built[k]<2 for k in ['beds','doors','rooms']) or not re.fullmatch('[0-9a-f]{64}',built.get('block_sha256','')):raise ValueError('Missing furnished physical hospital observation')
    return data

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('result',type=Path);p.add_argument('--world',type=Path,required=True);p.add_argument('--source',required=True);a=p.parse_args()
    data=verify(a.result,a.world,a.source);print('Verified',len(data['checks']),'native construction component checks; full transport/city acceptance remains separate')
if __name__=='__main__':main()
