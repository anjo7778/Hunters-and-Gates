from pathlib import Path
import hashlib, json, re, sys
import xml.etree.ElementTree as ET
root = Path(__file__).resolve().parent.parent
folder = root/'work'/sys.argv[1]
launch = json.loads((folder/'launch.json').read_text())
result = dict(source=launch['source'], exit_code=launch['exit_code'], scope='derived-local-observations-not-acceptance')
jvm = [ET.parse(p).getroot() for p in (folder/'jvm').glob('TEST-*.xml')] if 'test' in launch['command'] else []
result['jvm'] = dict(suites=len(jvm), **{k:sum(int(r.get(k,'0')) for r in jvm) for k in ('tests','failures','errors','skipped')})
xml = folder/'native/gametest-results.xml'
if xml.is_file():
    r = ET.parse(xml).getroot()
    result['native'] = dict(cases=len(list(r.iter('testcase'))), failures=[f.get('message') for f in r.iter('failure')], errors=len(list(r.iter('error'))), skips=len(list(r.iter('skipped'))))
payments=[]; observations={}
for line in (folder/'gradle.log').read_text(errors='replace').splitlines():
    if 'HG_MONARCH_NPC_PLANNER_PAYMENT ' in line:
        payments.append(dict(p.split('=',1) for p in line.split('HG_MONARCH_NPC_PLANNER_PAYMENT ',1)[1].split()))
    m=re.search(r'(HG_MONARCH_NPC_[A-Z_]+) (\{.*\})$',line)
    if m:
        try: observations.setdefault(m[1],[]).append(json.loads(m[2]))
        except json.JSONDecodeError: pass
result['payments']=payments
result['observation_counts']={k:len(v) for k,v in observations.items()}
result['observations']=observations
path=folder/'native/huntersgates_world_powers.dat'
if path.is_file() and any('runMonarchNpcTrialPrefixGameTest' in x for x in launch['command']):
    sys.path.insert(0,str(root/'tools'))
    from verify_monarch_authority_expedition import read_nbt,field,rows,uid,fact
    saved=field(field(read_nbt(path.read_bytes()),'data',10),'authority_v1',10)
    result['attempts']=[dict(id=uid(a,'id'),status=field(a,'status',8),started_at=field(a,'started_at',4),ended_at=field(a,'ended_at',4),facts=[fact(f) for f in rows(a,'facts')]) for a in rows(saved,'attempts')]
    result['progress']=[dict(holder=field(v,'holder',8),monarch=field(v,'monarch',8),partial=uid(v,'partial') if 'partial' in v else None,complete=uid(v,'complete') if 'complete' in v else None) for v in rows(saved,'progress')]
result['files']={str(p.relative_to(folder)).replace('\\','/'):dict(bytes=p.stat().st_size,sha256=hashlib.sha256(p.read_bytes()).hexdigest()) for p in folder.rglob('*') if p.is_file() and p.name!='summary.json'}
(folder/'summary.json').write_text(json.dumps(result,indent=2)+'\n')
print(json.dumps({k:v for k,v in result.items() if k not in ('observations','files')},indent=2))
