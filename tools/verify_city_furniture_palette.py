"""Verify only the explicit native furniture palette identity; require the original gameplay/preview reader too."""
import argparse,hashlib,json,re
from pathlib import Path
from verify_city_furniture_native import PIN
NAMES={'bookshelf','cabinet','chair','counter','desk','drawer','sink','sofa','table','wardrobe'}
def verify(result,manifest,source,palette="neutral_1"):
    raw=Path(manifest).read_bytes()
    if not 0<len(raw)<=16384:raise ValueError('Palette manifest exceeds its bound')
    expected=json.loads(raw.decode('utf-8'));pools=expected.get('pools')
    if expected.get('schema')!=1 or expected.get('policy')!='contemporary_neutral_1' or expected.get('binary_sha256')!=PIN or not isinstance(pools,dict) or set(pools)!=NAMES:raise ValueError('Wrong selected native furniture manifest')
    for entries in pools.values():
        if not isinstance(entries,list) or not 1<=len(entries)<=8 or any(not isinstance(x,str) or not re.fullmatch(r'mcwfurnitures:[a-z0-9_]{1,96}',x) for x in entries) or len(set(entries))!=len(entries):raise ValueError('Invalid selected native furniture references')
    original_counts=expected.get('original_pool_counts',{})
    if palette not in ('original','neutral_1') or set(original_counts)!=NAMES or any(type(x) is not int or not 1<=x<=1024 for x in original_counts.values()):raise ValueError('Missing original source-bound furniture pool baseline')
    data=json.loads(Path(result).read_text(encoding='utf-8'))
    if data.get('source')!=source:raise ValueError('Palette observation has a stale source')
    if data.get('status')=='passed' and data.get('native_stop_completed') is True:
        observations=[x for x in data.get('checks',[]) if x.get('name')=='actual_pinned_native_furniture_and_resolved_pools'];kind='native'
    elif data.get('status')=='PREVIEW_COMPLETE' and data.get('architecture_mode')=='native_furnishings_1':
        observations=[x for x in data.get('checks',[]) if x.get('step')=='observed pinned native furniture preview profile'];kind='client'
    else:raise ValueError('No completed native furniture or actual client result')
    if len(observations)!=1:raise ValueError('Missing or duplicate actual palette observation')
    observed=observations[0]
    expected_sha=hashlib.sha256(raw).hexdigest() if palette=='neutral_1' else ''
    if observed.get('furniture_palette')!=palette or observed.get('palette_resource_sha256')!=expected_sha or observed.get('binary_sha256')!=PIN:raise ValueError('The selected palette resource/binary was not actually observed')
    counts={'cityworld:furniture/'+name:(len(pools[name]) if palette=='neutral_1' else original_counts[name]) for name in NAMES}
    if observed.get('pools')!=counts or any(type(x) is not int for x in observed['pools'].values()):raise ValueError('Actual resolved native pools differ from the selected palette')
    return {'scope':'palette-identity-only','kind':kind,'source':source,'policy':palette,'resolved_tag_entries':sum(counts.values()),'original_native_or_preview_reader_still_required':True}
def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('result',type=Path);p.add_argument('--manifest',type=Path,required=True);p.add_argument('--source',required=True);p.add_argument('--palette',choices=['original','neutral_1'],default='neutral_1');a=p.parse_args();d=verify(a.result,a.manifest,a.source,a.palette);print('Verified',d['resolved_tag_entries'],'actual resolved native furniture tag entries for',d['policy'],'; original gameplay/preview proof remains separately required')
if __name__=='__main__':main()
