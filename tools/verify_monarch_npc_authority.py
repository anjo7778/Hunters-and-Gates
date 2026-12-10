"""Verify a real native NPC Plague Partial award, including its original saved proof."""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from verify_monarch_void_pursuit import bounded, document, identity, require
from verify_monarch_authority_expedition import read_nbt, field, rows, uid, fact, verify_manifest, derived

TEST = 'huntersgates:monarch_npc_plague_native_authority'
WORLD = 'gametest-monarch-npc-plague-authority'
EVIDENCE = 'monarch-npc-plague-authority-evidence.json'
MANIFEST = 'monarch-npc-trial-prefix-source.json'


def verify_receipt(row: dict, marker: str, source: str, *, expected_test: str = TEST) -> list[dict]:
    require(type(row.get('schema')) is int and row['schema'] == 1
            and (row.get('status'),row.get('scope'),row.get('test')) ==
            ('pass','native_npc_planner_partial_authority_trial',expected_test), 'Wrong NPC Authority receipt')
    require(re.fullmatch(r'[0-9a-f]{40}',source) is not None and row.get('source_commit') == source,
            'Wrong executed source commit')
    require(row.get('fresh_world_run') == identity(marker), 'Stale native world receipt')
    for key in ('partial_earned','terminal_observed','saved_world_readback','boss_state_unmodified',
                'supplied_earlier_mastery_and_fragment','controlled_survival_and_navigation'):
        require(row.get(key) is True, 'Missing award, witness or disclosed fixture: '+key)
    require(row.get('complete_earned') is False and type(row.get('direct_ability_calls')) is int
            and row['direct_ability_calls'] == 0, 'Unsupported award or selected-ability bypass')
    ids=[identity(row.get(key)) for key in ('original_body','instance','boss','attempt','fragment')]
    holder=row.get('holder')
    require(type(holder) is str and holder.startswith('NATIVE_HUNTER:'), 'Wrong original holder kind')
    ids.append(identity(holder.split(':',1)[1]))
    require(len(set(ids)) == len(ids), 'Aliased original body, target or proof identity')
    require(type(row.get('native_deaths')) is int and row['native_deaths'] == 1
            and type(row.get('native_drops')) is int and row['native_drops'] == 1
            and type(row.get('native_boss_hits')) is int and row['native_boss_hits'] > 0,
            'Missing original native boss death/drop/damage')
    for key in ('native_boss_damage','boss_original_health','boss_original_max_health'):
        require(type(row.get(key)) in (int,float) and math.isfinite(row[key]) and row[key] > 0,
                'Invalid actual boss measurement: '+key)
    require(row['boss_original_health'] == row['boss_original_max_health'] > 20,
            'Original boss did not start untouched at full native health')
    prefix=row.get('ordered_prefix')
    require(type(prefix) is dict and prefix.get('scope') == 'native_npc_planner_partial_prefix_only'
            and prefix.get('status') == 'pass' and prefix.get('schema') == 2,
            'Missing actual paid pre-boss sequence')
    require(all(prefix.get(k) == row[k] for k in ('fresh_world_run','holder','original_body','instance','attempt')),
            'The paid prefix belongs to another original expedition')
    require(type(prefix.get('direct_ability_calls')) is int and prefix['direct_ability_calls'] == 0
            and prefix.get('native_party_admission') is True
            and prefix.get('original_consumed_fragment') == row['fragment'] and prefix.get('partial_earned') is False
            and prefix.get('complete_earned') is False and prefix.get('terminal_observed') is False,
            'The pre-boss prefix cannot substitute for the later award')
    outcomes=prefix.get('ordered_paid_outcomes')
    require(type(prefix.get('attempt_started_at')) is int and 0<=prefix['attempt_started_at']<2**63,
            'Invalid original admission tick')
    require(type(outcomes) is list and len(outcomes) == 2
            and [v.get('ability') for v in outcomes] == ['monarch_plague_domain','monarch_plague_brood'],
            'Wrong ordered paid abilities')
    require(outcomes[0].get('target') == outcomes[1].get('target')
            and identity(outcomes[0]['target']) not in ids,
            'Brood did not contribute to the original colony enemy')
    require(identity(outcomes[0]['native_cast']) != identity(outcomes[1]['native_cast']),
            'Brood reused the Domain payment')
    for outcome in outcomes:
        require(identity(outcome.get('native_cast')) == outcome.get('planner_receipt')
                and type(outcome.get('paid_fatigue')) is int and outcome['paid_fatigue'] > 0,
                'Missing positive original native payment')
        require(all(type(outcome.get(k)) is int and 0<=outcome[k]<2**63 for k in ('payment_tick','outcome_tick'))
                and prefix['attempt_started_at'] < outcome['payment_tick'] <= outcome['outcome_tick'],
                'Payment occurred outside the continuous attempt')
    require(outcomes[0]['outcome_tick'] < outcomes[1]['payment_tick']
            and 0 <= outcomes[1]['outcome_tick']-outcomes[0]['outcome_tick'] <= 200,
            'Paid objectives are out of order or outside their original window')
    return outcomes


def verify_save(row: dict, raw: bytes, outcomes: list[dict]) -> int:
    authority=field(field(read_nbt(raw),'data',10),'authority_v1',10)
    require(field(authority,'schema',3)==1 and field(authority,'revision',4)>0, 'Unsupported native Authority save')
    attempts={uid(a,'id'):a for a in rows(authority,'attempts')}
    progress=[p for p in rows(authority,'progress') if field(p,'holder',8)==row['holder']
              and field(p,'monarch',8)=='plague']
    require(len(progress)==1, 'Missing or duplicate original saved progression')
    progress=progress[0]
    require(uid(progress,'partial')==row['attempt'] and 'complete' not in progress
            and uid(progress,'fragment')==row['fragment'], 'Wrong saved Partial or invented Complete')
    earned=attempts.get(row['attempt']);attuned=attempts.get(uid(progress,'attunement'))
    require(earned is not None and attuned is not None, 'Original saved attempts are missing')
    all_events=set()
    for attempt,stage in ((attuned,'ATTUNED'),(earned,'PARTIAL')):
        require(field(attempt,'status',8)=='COMPLETED' and field(attempt,'stage',8)==stage
                and field(attempt,'holder',8)==row['holder'] and field(attempt,'monarch',8)=='plague'
                and uid(attempt,'fragment')==row['fragment'], 'Uncompleted, foreign or replaced attempt')
        facts=[fact(f) for f in rows(attempt,'facts')]
        events={f['event'] for f in facts};qualifying=[uid(v,'event') for v in rows(attempt,'qualifying')]
        require(len(events)==len(facts) and len(qualifying)==len(set(qualifying))
                and set(qualifying)==events and not events.intersection(all_events),
                'The award did not freeze all and only its own original proof')
        all_events.update(events)
    consumed_id=uid(attuned,'consumed_by')
    consumed=[t for t in rows(authority,'transactions') if uid(t,'id')==consumed_id]
    require(len(consumed)==1 and field(consumed[0],'kind',8)=='CONSUME'
            and field(consumed[0],'status',8)=='COMMITTED' and uid(consumed[0],'attempt')==uid(attuned,'id')
            and uid(consumed[0],'fragment')==row['fragment'] and 'native_receipt' in consumed[0],
            'Missing committed original physical fragment consumption')
    require(field(field(consumed[0],'from',10),'kind',8)=='HUNTER_LOT'
            and uid(field(consumed[0],'from',10),'owner')==row['holder'].split(':',1)[1],
            'Original consumed lot belonged to another native Hunter')
    fragment=[f for f in rows(authority,'fragments') if uid(f,'id')==row['fragment']]
    require(len(fragment)==1 and field(fragment[0],'consumed',1)==1, 'Original fragment was not consumed')
    attuned_facts=[fact(f) for f in rows(attuned,'facts')]
    require(len(attuned_facts)==1 and attuned_facts[0]['objective']=='authority_plague_attuned_original_v1'
            and attuned_facts[0]['target']==row['fragment']
            and attuned_facts[0]['native_cast'] is None
            and attuned_facts[0]['encounter']==derived('authority_attunement:'+uid(attuned,'id'))
            and field(attuned,'ended_at',4)<field(earned,'started_at',4), 'Attunement is not earlier original custody')
    facts=[fact(f) for f in rows(earned,'facts')]
    used=set()
    header=[f for f in facts if f['event']==row['attempt']]
    require(len(header)==1 and header[0]['objective']=='authority_plague_partial/expedition_infection_v2'
            and header[0]['target']==row['original_body'] and header[0]['encounter']==row['instance']
            and header[0]['native_cast'] is None
            and header[0]['tick']==field(earned,'started_at',4)==row['ordered_prefix']['attempt_started_at'],
            'Wrong original NPC admission header')
    used.add(header[0]['event'])
    for index,outcome in enumerate(outcomes):
        observed=[f for f in facts if f['event']==outcome['event']]
        objective='authority_plague_partial/'+('colony_takes_hold_infection_v2' if index==0 else 'brood_converges')
        require(len(observed)==1 and observed[0]['objective']==objective
                and observed[0]['native_cast']==outcome['native_cast'] and observed[0]['target']==outcome['target']
                and observed[0]['tick']==outcome['outcome_tick'] and observed[0]['encounter']==row['instance'],
                'Saved combat outcome differs from its original paid observation')
        payment=[f for f in facts if f['objective']=='authority_paid_fatigue/'+outcome['ability']
                 and f['native_cast']==outcome['native_cast']]
        require(len(payment)==1 and payment[0]['event']==derived('authority_payment:'+outcome['native_cast'])
                and payment[0]['target']==row['original_body']
                and payment[0]['tick']==outcome['payment_tick'] and payment[0]['encounter']==row['instance'],
                'Saved outcome lacks its independent original payment')
        used.update((observed[0]['event'],payment[0]['event']))
    last=outcomes[-1]['outcome_tick'];continuations=0
    for index in range(1,31):
        names={'authority_plague_partial/continuation_'+str(index)+'/'+ability:ability
               for ability in ('monarch_plague_domain','monarch_plague_brood')}
        activity=[f for f in facts if f['objective'] in names]
        if not activity:break
        require(len(activity)==1,'Duplicate paid continuation index')
        activity=activity[0];cast=activity['native_cast'];ability=names[activity['objective']]
        require(cast is not None and activity['target'] not in (None,row['original_body'])
                and activity['encounter']==row['instance'] and 600<=activity['tick']-last<=2400
                and activity['tick']-header[0]['tick']<=18000,'Expired or foreign paid hostile continuation')
        payment=[f for f in facts if f['event']==derived('authority_payment:'+cast)]
        require(len(payment)==1 and payment[0]['objective']=='authority_paid_fatigue/'+ability
                and payment[0]['native_cast']==cast and payment[0]['target']==row['original_body']
                and payment[0]['encounter']==row['instance']
                and header[0]['tick']<payment[0]['tick']<=activity['tick'],
                'Paid continuation lacks its exact original native payment')
        used.update((activity['event'],payment[0]['event']));last=activity['tick'];continuations+=1
    terminal=[f for f in facts if f['objective']=='authority_plague_partial/exceptional_defeat_v1']
    require(len(terminal)==1 and terminal[0]['target']==row['boss'] and terminal[0]['encounter']==row['instance']
            and terminal[0]['event']==derived('authority_terminal:'+row['holder']+':'+row['instance'])
            and terminal[0]['native_cast'] is None and terminal[0]['tick']==field(earned,'ended_at',4)
            and terminal[0]['tick']>=outcomes[-1]['outcome_tick'], 'Missing actual original boss terminal witness')
    require(0<=terminal[0]['tick']-last<=2400 and terminal[0]['tick']-header[0]['tick']<=18000,
            'The terminal cannot revive an idle or expired trial')
    used.add(terminal[0]['event'])
    require(used=={f['event'] for f in facts},'Unreviewed, skipped or unsupported saved trial fact')
    return continuations


def verify_brood_damage(directory: Path, outcome: dict) -> float:
    hits=[]
    for line in bounded(directory/'logs/latest.log',32*1024*1024).decode('utf-8',errors='replace').splitlines():
        if 'HG_MONARCH_NPC_PLAGUE_PULSE ' not in line:continue
        hit=json.loads(line.split('HG_MONARCH_NPC_PLAGUE_PULSE ',1)[1])
        delta=hit.get('observed_health_absorption_delta')
        if (hit.get('pulse_path')=='summon' and hit.get('phase')=='damage_post_before_status'
                and hit.get('world_tick')==outcome['outcome_tick'] and hit.get('target')==outcome['target']
                and hit.get('actual_hostile') is True and hit.get('matches_colony_target') is True
                and hit.get('paired_incoming_snapshot') is True and type(delta) in (int,float) and math.isfinite(delta) and delta>=1
                and any(s.get('native_cast')==outcome['native_cast'] and s.get('paid_receipt_present') is True
                        for s in hit.get('source_candidates',[]))):hits.append(hit)
    require(bool(hits),'Missing independently paired actual Brood damage from its original paid source')
    return hits[0]['observed_health_absorption_delta']


def verify(directory: Path, repository: Path, source: str) -> dict:
    marker=identity(bounded(directory/'fresh-world.marker',128).decode().strip())
    report=ET.fromstring(bounded(directory/'gametest-results.xml',2*1024*1024))
    cases=list(report.iter('testcase'))
    require(len(cases)==1 and cases[0].get('name')==TEST
            and cases[0].get('status','run') in ('run','pass','passed')
            and not any(list(report.iter(k)) for k in ('failure','error','skipped','disabled')),
            'The full native Authority case did not pass')
    for suite in report.iter('testsuite'):
        require(all(suite.get(k,'0')=='0' for k in ('failures','errors','skipped','disabled')),
                'Native suite records a failure or skip')
    row=document(directory/EVIDENCE,2*1024*1024)
    outcomes=verify_receipt(row,marker,source)
    saved=directory/'world/data/huntersgates_world_powers.dat'
    if not saved.is_file():saved=directory/'huntersgates_world_powers.dat'
    continuations=verify_save(row,bounded(saved,8*1024*1024),outcomes)
    actual_brood_damage=verify_brood_damage(directory,outcomes[1])
    provenance=verify_manifest(directory,marker,repository,manifest_name=MANIFEST,
            additional_sources=('addon/src/main/java/com/huntersandgates/equipment/NativeDungeonFootprint.java',),
            additional_test_classes=('NativeSocietyMonarchNpcTrialPrefixGameTests$PlagueAuthorityFixture.class',))
    result=dict(status='pass',scope='native_npc_partial_authority_with_saved_proof',source_commit=source,
            fresh_world_run=marker,attempt=row['attempt'],partial_earned=True,complete_earned=False,
            verified_paid_hostile_continuations=continuations,
            ordered_paid_outcomes=outcomes,actual_brood_damage=actual_brood_damage,source_manifest=provenance)
    return result


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory',type=Path);parser.add_argument('--source',required=True)
    parser.add_argument('--repository',type=Path,default=Path(__file__).resolve().parents[1])
    parser.add_argument('--output',type=Path)
    args=parser.parse_args();result=verify(args.directory,args.repository,args.source)
    data=json.dumps(result,indent=2)+'\n'
    if args.output:args.output.write_text(data,encoding='utf-8')
    print(data,end='')
