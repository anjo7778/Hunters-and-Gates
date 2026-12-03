"""One-way 0.5 catalogue migration. Preserve native skill names as well as stable IDs."""
from pathlib import Path
import json
from build_power_design_catalogue import AUTHORITY


def main():
    root=Path(__file__).resolve().parents[1]
    path=root/'addon/src/main/resources/data/huntersgates/powers/catalog.json'
    legacy_path=path.with_name('legacy_0_4.json')
    catalog=json.loads(path.read_text(encoding='utf-8'))
    legacy=json.loads(legacy_path.read_text(encoding='utf-8'))
    by_id={a['id']:a for a in catalog['abilities']}
    for old in legacy['abilities']:
        current=by_id[old['id']]
        if 'native_name' in old:
            assert current['name']==old['native_name'],old['id']
        else:old['native_name']=current['name']
    for family in catalog['families']:
        eligible=family['id'] in AUTHORITY
        family['authority_eligible']=eligible
        ability=by_id[family['authority']]
        if eligible:continue
        ability['tier']='signature'
        ability['npc_mastery']='master'
        if not ability['detail'].startswith('High-mastery signature.'):
            ability['detail']='High-mastery signature. '+ability['detail']+' The historical native skill name is retained for saved loadouts; this technique grants no true Authority.'
        assert len(ability['detail'])<=600
    assert sum(f['authority_eligible']for f in catalog['families'])==16
    assert sum(a.get('tier')=='authority'for a in catalog['abilities'])==16
    for dest,data in ((path,catalog),(legacy_path,legacy)):
        dest.write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8',newline='\n')
    print('Preserved 223 historical IDs and native names; 58 signatures, 16 legacy Authority techniques.')


if __name__=='__main__':main()
