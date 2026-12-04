"""Require real native HG city placement and disk-backed fresh/reopen evidence."""
from pathlib import Path
import argparse,hashlib,json,re
OWNERS=['huntersgates_physical_cities','huntersgates_city_provider','huntersgates_countries']

def verify(result:Path,world:Path,source:str,reopen=False):
    data=json.loads(result.read_text(encoding='utf-8'))
    if data.get('schema')!=1 or data.get('status')!='passed' or data.get('mode')!=('reopen' if reopen else 'fresh') or data.get('source')!=source:
        raise ValueError('Missing, failed or stale native country/city evidence')
    if data.get('native_stop_completed') is not True:raise ValueError('No observed successful native server drain/save completion')
    if data.get('native_version')!='7.3.1+hg.civilization.1':raise ValueError('Wrong source-built native city provider')
    if type(data.get('elapsed_ms')) is not int or not 0<data['elapsed_ms']<=600_000:raise ValueError('Native city proof exceeded its real bound')
    for key in ['geometry','survey','configuration','physical_sha256']:
        if not re.fullmatch('[0-9a-f]{64}',data.get(key,'')):raise ValueError('Missing saved/native city identity')
    if not (world/'level.dat').is_file():raise ValueError('No real saved main world')
    for owner in OWNERS:
        actual=hashlib.sha256((world/'data'/f'{owner}.dat').read_bytes()).hexdigest()
        if data.get(owner+'_sha256')!=actual:raise ValueError('Actual saved owner bytes differ from reported checkpoint')
    checks=data.get('checks');expected={'hg_saved_sites_bound_before_native_planning','actual_saved_native_checkpoint_and_provider','actual_generated_city_blocks_persist','actual_native_road_surfaces_match_saved_grade','unbound_and_conflicting_native_policy_denied','frozen_native_policy_and_negative_coordinates'}|{f'actual_native_chunk_{i}' for i in range(9)}
    expected.add('real_reopen_restores_without_terrain_resurvey' if reopen else 'actual_detached_native_terrain_survey')
    if not isinstance(checks,list) or len(checks)!=len(expected) or {x.get('name') for x in checks}!=expected:raise ValueError('Missing/duplicated native placement checks')
    values={x['name']:x for x in checks};sites=values['hg_saved_sites_bound_before_native_planning']
    if (type(sites.get('logical_sites')) is not int or type(sites.get('admitted_sites')) is not int or not 1<=sites['admitted_sites']<=sites['logical_sites']<=288
        or sites.get('loaded_chunks')!=0 or sites.get('native_platmaps')!=0 or sites.get('geometry')!=data['geometry'] or sites.get('survey')!=data['survey']):
        raise ValueError('Cities were not actually bound before chunk/native lot planning')
    if any(values[name].get('random_height_calls')!=0 for name in ['unbound_and_conflicting_native_policy_denied','frozen_native_policy_and_negative_coordinates']):raise ValueError('Native policy denial or frozen lookup invoked random terrain planning')
    saved=values['actual_saved_native_checkpoint_and_provider']
    if saved.get('schema')!=4 or saved.get('configuration')!=data['configuration'] or saved.get('provider')!='huntersgates:country-aligned-cityworld/v1/native-7.3.1+hg.civilization.1':
        raise ValueError('Wrong native saved policy or provider binding')
    chunks=[];grade=None
    for i in range(9):
        chunk=values[f'actual_native_chunk_{i}'];position=chunk.get('chunk')
        if not isinstance(position,list) or len(position)!=2 or any(type(n) is not int for n in position):raise ValueError('Invalid actual chunk geometry')
        if (type(chunk.get('ground_y')) is not int or not 71<=chunk['ground_y']<=119 or (chunk['ground_y']-71)%6
            or chunk.get('metadata_y')!=chunk['ground_y'] or type(chunk.get('logical_native_y')) is not int
            or not isinstance(chunk.get('native_type'),str) or not chunk['native_type']):raise ValueError('Missing native shifted-ground/lot proof')
        if grade is None:grade=chunk['ground_y']
        if grade!=chunk['ground_y']:raise ValueError('One frozen city changed grades between chunks')
        if chunk.get('metadata_api_ready') is not True:raise ValueError('Missing explicit native metadata API observation after process replacement')
        if type(chunk.get('native_road')) is not bool or any(type(chunk.get(key)) is not int or not 0<=chunk[key]<=256 for key in ['ground_support_blocks','first_floor_support_blocks']) or chunk['ground_support_blocks']+chunk['first_floor_support_blocks']<=0:
            raise ValueError('Actual native support planes were not measured')
        if chunk['native_road'] and chunk['ground_support_blocks']<=0:raise ValueError('An actual road lacks support at the saved grade')
        chunks.append(tuple(position))
    if len(set(chunks))!=9 or set(chunks)!={(x,z) for x in range(min(x for x,z in chunks),min(x for x,z in chunks)+3) for z in range(min(z for x,z in chunks),min(z for x,z in chunks)+3)}:
        raise ValueError('Nine actual adjacent FULL chunks were not measured')
    roads=sum(values[f'actual_native_chunk_{i}']['native_road'] for i in range(9))
    if not roads or values['actual_native_road_surfaces_match_saved_grade'].get('road_chunks')!=roads:raise ValueError('No actual native road-grade/clearance proof')
    if values['actual_generated_city_blocks_persist'].get('sha256')!=data['physical_sha256']:raise ValueError('Missing real native block fingerprint')
    if not reopen:
        survey=values['actual_detached_native_terrain_survey'];count=survey.get('coordinates')
        if type(count) is not int or not 1<=count<=7200 or survey.get('native_height_calls')!=count*2:raise ValueError('Missing bounded actual native height measurements')
    return data

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('result',type=Path);parser.add_argument('--world',type=Path,required=True);parser.add_argument('--source',required=True);parser.add_argument('--reopen',action='store_true');args=parser.parse_args()
    data=verify(args.result,args.world,args.source,args.reopen);print('Verified',len(data['checks']),'native city placement checks; full services and transport acceptance remain separate')
if __name__=='__main__':main()
