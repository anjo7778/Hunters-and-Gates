"""Check original native furniture evidence, not full city/service acceptance."""
import argparse,hashlib,json,re
from pathlib import Path
from uuid import UUID
PIN='819fda8059b210e9de8b9275c8b8e0d931054af5a5ad47771c72d9fd4ab85e88'
def verify(path,source,reopen=False,original=None):
    d=json.loads(Path(path).read_text())
    if d.get('schema')!=1 or d.get('status')!='passed' or d.get('native_stop_completed') is not True or d.get('source')!=source:raise ValueError('Missing original completed/source-matched native furniture proof')
    if d.get('mode')!=('reopen' if reopen else 'fresh') or type(d.get('elapsed_ms')) is not int or not 0<d['elapsed_ms']<=180000:raise ValueError('Wrong native furniture mode or elapsed bound')
    names=['actual_pinned_native_furniture_and_resolved_pools','actual_generated_native_house_furniture','actual_native_storage_inventory_survives_reopen' if reopen else 'actual_native_storage_menu_conserves_items','actual_native_seating_and_ordinary_dismount_cleanup']
    checks=d.get('checks',[])
    if len(checks)!=4 or [x.get('name') for x in checks]!=names:raise ValueError('Missing/duplicate/out-of-order original furniture checks')
    identity,house,storage,seat=checks
    if identity.get('mod_version')!='3.4.1' or identity.get('binary_sha256')!=PIN or not re.fullmatch('[0-9a-f]{64}',identity.get('configuration','')):raise ValueError('Wrong original native furniture binary/configuration')
    pools=identity.get('pools',{})
    if not isinstance(pools,dict) or len(pools)<8 or any(not k.startswith('cityworld:furniture/') or type(v) is not int or v<=0 for k,v in pools.items()):raise ValueError('Native furniture pools did not resolve')
    if house.get('chunk')!=d.get('selected_chunk') or not isinstance(house.get('native_type'),str) or 'House' not in house['native_type']:raise ValueError('No original generated native house identity')
    materials=house.get('materials',{})
    if not isinstance(materials,dict) or len(materials)<3 or any(not k.startswith('mcwfurnitures:') or type(v) is not int or v<=0 for k,v in materials.items()):raise ValueError('Native furniture placements cannot be replaced by vanilla/metadata')
    for field in ['storage','chair']:
        p=house.get(field)
        if not isinstance(p,list) or len(p)!=3 or any(type(n) is not int for n in p) or not -64<=p[1]<=319 or [p[0]//16,p[2]//16]!=house['chunk']:raise ValueError('Missing actual native furniture position')
    if storage.get('storage')!=house['storage'] or seat.get('chair')!=house['chair'] or house['storage']==house['chair']:raise ValueError('Native interactions target different furniture')
    for field in ['stored_bread_before','stored_bread_after','player_bread_after']:
        if type(storage.get(field)) is not int or not 0<=storage[field]<=1000000:raise ValueError('Missing actual native item counts')
    if storage['player_bread_after']!=0 or storage.get('complete_items_and_components_conserved') is not True or not isinstance(storage.get('native_menu'),str) or storage['native_menu'].endswith('InventoryMenu'):raise ValueError('No original production-menu conservation')
    if not reopen and storage['stored_bread_after']!=storage['stored_bread_before']+6:raise ValueError('The actual six-item transfer did not occur')
    if reopen and storage['stored_bread_after']!=storage['stored_bread_before']:raise ValueError('Reopen observation changed the stored items')
    try:UUID(seat.get('seat_uuid',''))
    except (ValueError,TypeError,AttributeError):raise ValueError('Missing actual native seat identity')
    if seat.get('empty_seat_removed') is not True or type(seat.get('observed_seated_ticks')) is not int or seat['observed_seated_ticks']<5 or type(seat.get('cleanup_ticks')) is not int or not 1<=seat['cleanup_ticks']<=40:raise ValueError('Missing ordinary native seat/dismount lifecycle')
    if reopen:
        if original is None:raise ValueError('Real reopen requires its original successful fresh bytes')
        raw=Path(original).read_bytes();old=json.loads(raw)
        if d.get('previous_result_sha256')!=hashlib.sha256(raw).hexdigest() or old.get('status')!='passed' or old.get('source')!=source or old.get('mode')!='fresh':raise ValueError('Reopen is not tied to the exact original result')
        if old['checks'][:2]!=checks[:2] or old.get('selected_chunk')!=d['selected_chunk'] or old['checks'][2]['stored_bread_after']!=storage['stored_bread_before']:raise ValueError('Saved furniture, configuration or real inventory changed')
        if old['checks'][3]['seat_uuid']==seat['seat_uuid']:raise ValueError('Reopen reused a retired seat body')
    return d
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('result',type=Path);p.add_argument('--source',required=True);p.add_argument('--reopen',action='store_true');p.add_argument('--original',type=Path);a=p.parse_args();r=verify(a.result,a.source,a.reopen,a.original);print('Verified',len(r['checks']),'native furniture component checks; full city/service acceptance remains separate')
