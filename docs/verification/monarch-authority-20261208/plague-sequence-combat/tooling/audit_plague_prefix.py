from pathlib import Path
import hashlib, json, sys
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parent.parent
folder=root/'work'/sys.argv[1]
launch=json.loads((folder/'launch.json').read_text(encoding='utf-8'))
assert launch['exit_code']==0 and not launch['diff'] and launch['fresh_native_outputs']
native=folder/'native'
xml=ET.parse(native/'gametest-results.xml').getroot()
assert len(list(xml.iter('testcase')))==1
assert not any(list(xml.iter(tag)) for tag in ('failure','error','skipped'))
receipt=json.loads((native/'monarch-npc-trial-prefix-evidence.json').read_text(encoding='utf-8'))
manifest=json.loads((native/'monarch-npc-trial-prefix-source.json').read_text(encoding='utf-8'))
assert receipt['status']=='pass' and receipt['schema']==2
assert receipt['scope']=='native_npc_planner_partial_prefix_only'
assert receipt['fresh_world_run']==manifest['fresh_world_run']==(native/'fresh-world.marker').read_text().strip()
assert receipt['direct_ability_calls']==0 and receipt['native_party_admission']
assert not any(receipt[k] for k in ('partial_earned','complete_earned','terminal_observed'))
outcomes=receipt['ordered_paid_outcomes']
assert len(outcomes)==2 and [r['ability'] for r in outcomes]==['monarch_plague_domain','monarch_plague_brood']
assert outcomes[0]['target']==outcomes[1]['target']
assert outcomes[0]['native_cast']!=outcomes[1]['native_cast']
assert 0<=outcomes[1]['outcome_tick']-outcomes[0]['outcome_tick']<=200
sys.path.insert(0,str(root/'tools'))
from verify_monarch_authority_expedition import read_nbt,field,rows,uid,fact
data=field(field(read_nbt((native/'huntersgates_world_powers.dat').read_bytes()),'data',10),'authority_v1',10)
a=next(a for a in rows(data,'attempts') if uid(a,'id')==receipt['attempt'])
facts=[fact(f) for f in rows(a,'facts')]
header=next(f for f in facts if f['event']==receipt['attempt'])
assert header['target']==receipt['original_body'] and header['encounter']==receipt['instance']
for outcome in outcomes:
    f=next(f for f in facts if f['event']==outcome['event'])
    assert f['native_cast']==outcome['native_cast'] and f['target']==outcome['target'] and f['tick']==outcome['outcome_tick']
    paid=[f for f in facts if f['objective']=='authority_paid_fatigue/'+outcome['ability'] and f['native_cast']==outcome['native_cast']]
    assert len(paid)==1 and paid[0]['target']==receipt['original_body'] and paid[0]['tick']==outcome['payment_tick']
    assert receipt['attempt_started_at']<outcome['payment_tick']<=outcome['outcome_tick'] and outcome['paid_fatigue']>0
assert not rows(a,'qualifying')
progress=next(p for p in rows(data,'progress') if field(p,'holder',8)==receipt['holder'] and field(p,'monarch',8)=='plague')
assert 'partial' not in progress and 'complete' not in progress
summary=json.loads((folder/'summary.json').read_text(encoding='utf-8'))
hits=[x for x in summary['observations'].get('HG_MONARCH_NPC_PLAGUE_PULSE',[])
    if x.get('pulse_path')=='summon' and x.get('phase')=='damage_post_before_status'
    and x.get('world_tick')==outcomes[1]['outcome_tick'] and x.get('target')==outcomes[1]['target']
    and x.get('actual_hostile') and x.get('matches_colony_target') and x.get('paired_incoming_snapshot')
    and x.get('observed_health_absorption_delta',0)>=1
    and any(s.get('native_cast')==outcomes[1]['native_cast'] and s.get('paid_receipt_present')
            for s in x.get('source_candidates',[]))]
assert hits, 'No matching independently paired Brood damage observation'
for group in ('source_files','compiled_files'):
    for name,expected in manifest[group].items():
        assert hashlib.sha256((root/name).read_bytes()).hexdigest()==expected,name
result=dict(scope='independent-native-prefix-journal-and-provenance-audit',source_commit=launch['source'],
    fresh_world_run=receipt['fresh_world_run'],ordered_paid_outcomes=outcomes,
    source_files=len(manifest['source_files']),compiled_files=len(manifest['compiled_files']),
    observed_brood_damage=hits[0]['observed_health_absorption_delta'],
    partial_earned=False,complete_earned=False,status='pass')
(folder/'independent-audit.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
print(json.dumps(result,indent=2))
