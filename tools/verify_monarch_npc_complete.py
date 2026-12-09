"""Verify one original NPC's actually earned Partial and later Complete journey."""
from __future__ import annotations
import argparse,json,math
from pathlib import Path
import xml.etree.ElementTree as ET
from verify_monarch_void_pursuit import bounded,document,identity,require
from verify_monarch_authority_expedition import read_nbt,field,rows,uid,fact,derived,verify_manifest
from verify_monarch_npc_authority import verify_receipt,verify_save,verify_brood_damage

TEST='huntersgates:monarch_npc_plague_native_complete_journey'
WORLD='gametest-monarch-npc-plague-complete'
EVIDENCE='monarch-npc-plague-complete-evidence.json'
MANIFEST='monarch-npc-trial-prefix-source.json'

def native_return(returned,holder,instance,body):
    require(type(returned) is dict and returned.get('holder')==holder
            and returned.get('instance')==instance and returned.get('retired_body')==body
            and returned.get('original_body_retired') is True,'Missing original native return observation')
    for counter in ('wins','losses','raids','public_successes'):
        before,after=returned.get(counter+'_before'),returned.get(counter+'_after')
        require(type(before) is int and type(after) is int and 0<=before<2**63-1
                and after==before+(0 if counter=='losses' else 1),'The native return did not record exactly one real successful raid: '+counter)

def native_rest(rest,holder,first_body,second_body):
    require(type(rest) is dict and rest.get('resource_fields_written') is False and rest.get('cooldowns_reset') is False,
            'Native recovery cannot reset resource fields or cooldowns')
    start,ready=rest.get('started_at'),rest.get('ready_at')
    require(type(start) is int and type(ready) is int and 0<=start<ready<2**63,'Missing elapsed native recovery')
    bodies,before,after=(rest.get(k) for k in ('original_profiles_and_canonical_bodies','fatigue_before','observed_native_fatigue'))
    require(type(bodies) is dict and len(bodies)==8 and holder.split(':')[-1] in bodies
            and type(before) is dict and type(after) is dict and set(before)==set(after)==set(bodies),
            'Native recovery must observe all eight original party profiles')
    for profile,body in bodies.items():identity(profile);identity(body)
    require(len(set(bodies.values()))==8 and not ({first_body,second_body}&set(bodies.values())),
            'Recovery replaced an original raid body or reused a canonical home body')
    require(all(type(value) is int and 0<=value<=100 for value in before.values())
            and all(type(value) is int and value==0 for value in after.values()),'Native fatigue did not recover before the later expedition')

def receipt(row,marker,source):
    require(type(row.get('schema')) is int and row['schema']==1 and (row.get('status'),row.get('test'),row.get('scope'))==
            ('pass',TEST,'native_npc_plague_two_original_expeditions'),'Wrong combined native journey receipt')
    require(row.get('fresh_world_run')==identity(marker) and row.get('source_commit')==source,'Stale native journey')
    for key in ('partial_earned','complete_earned','saved_world_readback','first_native_return',
                'supplied_earlier_mastery_and_starting_fragment','controlled_survival_targeting_and_navigation'):
        require(row.get(key) is True,'Missing actual stage or disclosed fixture: '+key)
    require(row.get('supplied_partial_or_complete_facts') is False and type(row.get('direct_ability_calls')) is int
            and row['direct_ability_calls']==0,'Supplied trial proof or selected-ability bypass')
    partial=row.get('first_partial_award');require(type(partial) is dict,'Missing actually earned first Partial')
    verify_receipt(partial,marker,source,expected_test=TEST)
    native_return(row.get('first_native_return_observation'),row.get('holder'),row.get('first_instance'),row.get('first_body'))
    native_rest(row.get('native_home_rest'),row.get('holder'),row.get('first_body'),row.get('second_body'))
    for key,original in (('holder','holder'),('fragment','fragment'),('partial_attempt','attempt'),
                         ('first_instance','instance'),('first_body','original_body')):
        require(row.get(key)==partial[original],'The later journey replaced the first '+key)
    for key in ('complete_attempt','second_instance','second_body','second_boss'):identity(row.get(key))
    ids=[row[k] for k in ('partial_attempt','complete_attempt','first_instance','second_instance','first_body','second_body','second_boss')]
    require(len(ids)==len(set(ids)),'Reused native attempt, body or instance')
    for key in ('second_native_deaths','second_native_drops'):
        require(type(row.get(key)) is int and row[key]==1,'Missing exact second native death/drop')
    for key in ('second_native_damage','second_original_boss_health','second_original_boss_max_health'):
        require(type(row.get(key)) in (int,float) and math.isfinite(row[key]) and row[key]>0,'Invalid second native boss measurement')
    require(type(row.get('second_native_hits')) is int and row['second_native_hits']>0
            and row.get('second_original_boss_health')==row.get('second_original_boss_max_health')
            and row.get('second_original_boss_health',0)>20,'The second boss did not retain its real native combat state')
    prefix=row.get('second_ordered_prefix')
    require(type(prefix) is dict and prefix.get('scope')=='native_npc_planner_complete_prefix_only'
            and prefix.get('schema')==2 and prefix.get('status')=='pass' and prefix.get('partial_earned') is True
            and prefix.get('complete_earned') is False and prefix.get('terminal_observed') is False,
            'The second opening sequence cannot substitute for its terminal award')
    for key,value in (('fresh_world_run',marker),('holder',row['holder']),('original_body',row['second_body']),
                      ('instance',row['second_instance']),('attempt',row['complete_attempt']),('original_consumed_fragment',row['fragment'])):
        require(prefix.get(key)==value,'Wrong second original prefix identity: '+key)
    require(prefix.get('native_party_admission') is True and type(prefix.get('direct_ability_calls')) is int
            and prefix['direct_ability_calls']==0,'Missing original second party or native planner')
    outcomes=prefix.get('ordered_paid_outcomes')
    require(type(outcomes) is list and len(outcomes)==4 and [o.get('ability') for o in outcomes]==
            ['monarch_plague_domain','monarch_plague_domain','monarch_plague_brood','monarch_plague_manifestation'],
            'Wrong Complete native sequence')
    start=prefix.get('attempt_started_at');require(type(start) is int and 0<=start<2**63,'Invalid native admission tick')
    for outcome in outcomes:
        for key in ('target','event','native_cast'):identity(outcome.get(key))
        require(outcome['native_cast']==outcome.get('planner_receipt') and type(outcome.get('paid_fatigue')) is int
                and outcome['paid_fatigue']>0 and type(outcome.get('payment_tick')) is int
                and type(outcome.get('outcome_tick')) is int and start<outcome['payment_tick']<=outcome['outcome_tick'],
                'Missing original completed native payment')
    require(outcomes[0]['target']!=outcomes[1]['target'] and outcomes[2]['target']==outcomes[0]['target']
            and outcomes[3]['target']==outcomes[1]['target'] and outcomes[0]['native_cast']==outcomes[1]['native_cast']
            and len({o['native_cast'] for o in outcomes})==3,'Broken original spread/paid-source/target relation')
    require(len({o['event'] for o in outcomes})==4 and not ({o['target'] for o in outcomes}&set(ids))
            and outcomes[0]['outcome_tick']<=outcomes[1]['outcome_tick']
            and outcomes[1]['outcome_tick']<outcomes[2]['payment_tick']
            and outcomes[2]['outcome_tick']<outcomes[3]['payment_tick'],'Replayed or out-of-order second-stage observation')
    for previous,current,limit in zip(outcomes,outcomes[1:],(120,160,160)):
        require(0<=current['outcome_tick']-previous['outcome_tick']<=limit,'Expired Complete combination')
    return outcomes

def authority(raw):return field(field(read_nbt(raw),'data',10),'authority_v1',10)
def attempt_map(saved):
    attempts=rows(saved,'attempts');result={uid(a,'id'):a for a in attempts}
    require(len(result)==len(attempts),'Duplicate saved attempt')
    return result
def frozen(attempt):
    facts=[fact(f) for f in rows(attempt,'facts')]
    require(len(facts)==len({f['event'] for f in facts}),'Duplicate saved event')
    qualifying=[uid(v,'event') for v in rows(attempt,'qualifying')]
    require(len(qualifying)==len(set(qualifying)) and set(qualifying)=={f['event'] for f in facts},'Unfrozen native trial facts')
    return {f['event']:f for f in facts}

def saved_journey(row,first_raw,final_raw,outcomes):
    first=row['first_partial_award'];verify_save(first,first_raw,first['ordered_prefix']['ordered_paid_outcomes'])
    original=authority(first_raw);final=authority(final_raw)
    require(field(final,'schema',3)==1 and field(final,'revision',4)>field(original,'revision',4),'Unsupported or stale later save')
    before=attempt_map(original);after=attempt_map(final)
    old=before[row['partial_attempt']];retained=after.get(row['partial_attempt'])
    require(retained is not None and frozen(old)==frozen(retained),'The Complete journey rewrote the earned Partial')
    for key,kind in (('holder',8),('monarch',8),('stage',8),('status',8),('started_at',4),('ended_at',4)):
        require(field(old,key,kind)==field(retained,key,kind),'The first completed stage changed: '+key)
    progress=[p for p in rows(final,'progress') if field(p,'holder',8)==row['holder'] and field(p,'monarch',8)=='plague']
    require(len(progress)==1 and uid(progress[0],'partial')==row['partial_attempt'] and uid(progress[0],'complete')==row['complete_attempt']
            and uid(progress[0],'fragment')==row['fragment'],'Wrong final native stage chain')
    consumed=[t for t in rows(final,'transactions') if field(t,'kind',8)=='CONSUME' and uid(t,'fragment')==row['fragment']]
    require(len(consumed)==1 and field(consumed[0],'status',8)=='COMMITTED','The original fragment was consumed again or lost')
    prior_consumed=[t for t in rows(original,'transactions') if field(t,'kind',8)=='CONSUME' and uid(t,'fragment')==row['fragment']]
    require(len(prior_consumed)==1 and prior_consumed[0]==consumed[0],'The later journey replaced its original consumption')
    fragments=[f for f in rows(final,'fragments') if uid(f,'id')==row['fragment']]
    require(len(fragments)==1 and field(fragments[0],'consumed',1)==1,'The consumed fragment was revived')
    earned=after.get(row['complete_attempt']);require(earned is not None,'Missing actually earned Complete attempt')
    require(field(earned,'holder',8)==row['holder'] and field(earned,'monarch',8)=='plague' and field(earned,'stage',8)=='COMPLETE'
            and field(earned,'status',8)=='COMPLETED' and uid(earned,'fragment')==row['fragment']
            and field(earned,'started_at',4)>field(old,'ended_at',4),'The later native attempt did not follow the first award')
    require(field(old,'ended_at',4)<=row['native_home_rest']['started_at']<row['native_home_rest']['ready_at']
            <field(earned,'started_at',4),'The native recovery did not occur between the actual earned stages')
    facts=frozen(earned);header=facts.get(row['complete_attempt']);used=set()
    require(header is not None and header['objective']=='authority_plague_complete/expedition_infection_v2'
            and header['target']==row['second_body'] and header['encounter']==row['second_instance'] and header['native_cast'] is None
            and header['tick']==field(earned,'started_at',4)==row['second_ordered_prefix']['attempt_started_at'],'Wrong second original admission')
    used.add(header['event'])
    names=('colony_origin_infection_v2','colony_spreads_infection_v2','brood_reinforces','living_colony_strikes')
    for name,outcome in zip(names,outcomes):
        f=facts.get(outcome['event']);payment=facts.get(derived('authority_payment:'+outcome['native_cast']))
        require(f is not None and f['objective']=='authority_plague_complete/'+name and f['target']==outcome['target']
                and f['native_cast']==outcome['native_cast'] and f['tick']==outcome['outcome_tick'] and f['encounter']==row['second_instance'],
                'A second saved outcome differs from its real native observation')
        require(payment is not None and payment['objective']=='authority_paid_fatigue/'+outcome['ability']
                and payment['native_cast']==outcome['native_cast'] and payment['target']==row['second_body']
                and payment['tick']==outcome['payment_tick'] and payment['encounter']==row['second_instance'],'Missing second-stage original payment')
        used.update((f['event'],payment['event']))
    last=outcomes[-1]['outcome_tick'];continuations=0
    for index in range(1,31):
        allowed={'authority_plague_complete/continuation_'+str(index)+'/'+a:a for a in
                 ('monarch_plague_domain','monarch_plague_brood','monarch_plague_manifestation')}
        activity=[f for f in facts.values() if f['objective'] in allowed]
        if not activity:break
        require(len(activity)==1,'Duplicate later continuation');activity=activity[0];cast=activity['native_cast']
        require(cast is not None and activity['target'] not in (None,row['second_body']) and activity['encounter']==row['second_instance']
                and 600<=activity['tick']-last<=2400 and activity['tick']-header['tick']<=18000,'Invalid later paid continuation')
        payment=facts.get(derived('authority_payment:'+cast))
        require(payment is not None and payment['objective']=='authority_paid_fatigue/'+allowed[activity['objective']]
                and payment['target']==row['second_body'] and payment['native_cast']==cast and payment['encounter']==row['second_instance']
                and header['tick']<payment['tick']<=activity['tick'],'Unpaid later continuation')
        used.update((activity['event'],payment['event']));last=activity['tick'];continuations+=1
    terminal=facts.get(derived('authority_terminal:'+row['holder']+':'+row['second_instance']))
    require(terminal is not None and terminal['objective']=='authority_plague_complete/exceptional_defeat_v1'
            and terminal['target']==row['second_boss'] and terminal['encounter']==row['second_instance'] and terminal['native_cast'] is None
            and terminal['tick']==field(earned,'ended_at',4) and 0<=terminal['tick']-last<=2400
            and terminal['tick']-header['tick']<=18000,'Missing or expired original second boss terminal')
    used.add(terminal['event']);require(used==set(facts),'Unreviewed second-stage proof')
    return continuations

def verify(directory,repository,source):
    marker=identity(bounded(directory/'fresh-world.marker',128).decode().strip())
    report=ET.fromstring(bounded(directory/'gametest-results.xml',2*1024*1024));cases=list(report.iter('testcase'))
    require(len(cases)==1 and cases[0].get('name')==TEST and cases[0].get('status','run') in ('run','pass','passed')
            and not any(list(report.iter(k)) for k in ('failure','error','skipped','disabled')),
            'The exact native Complete journey did not pass')
    for suite in report.iter('testsuite'):
        require(all(suite.get(k,'0')=='0' for k in ('failures','errors','skipped','disabled')),'Native journey suite reports failure or skip')
    row=document(directory/EVIDENCE,2*1024*1024);outcomes=receipt(row,marker,source)
    require(document(directory/'npc-plague-first-native-return.json',128*1024)==row['first_native_return_observation']
            and document(directory/'npc-plague-native-home-rest.json',128*1024)==row['native_home_rest'],
            'Final journey rewrote the observed native return or home recovery')
    continuations=saved_journey(row,bounded(directory/'npc-plague-after-partial-world-policy.dat',8*1024*1024),
                               bounded(directory/'npc-plague-after-complete-world-policy.dat',8*1024*1024),outcomes)
    first_damage=verify_brood_damage(directory,row['first_partial_award']['ordered_prefix']['ordered_paid_outcomes'][1])
    second_damage=verify_brood_damage(directory,outcomes[2])
    provenance=verify_manifest(directory,marker,repository,manifest_name=MANIFEST,
        additional_sources=('addon/src/main/java/com/huntersandgates/equipment/NativeDungeonFootprint.java',),
        additional_test_classes=('NativeSocietyMonarchNpcTrialPrefixGameTests$PlagueAuthorityFixture.class',
                                 'NativeSocietyMonarchNpcTrialPrefixGameTests$PlagueCompleteFixture.class'))
    return dict(status='pass',scope='native_npc_plague_two_earned_stages',source_commit=source,fresh_world_run=marker,
                partial_earned=True,complete_earned=True,actual_original_instances=2,original_fragment_consumptions=1,
                second_paid_continuations=continuations,actual_partial_brood_damage=first_damage,actual_complete_brood_damage=second_damage,
                source_manifest=provenance,difficulty_acceptance=False,autonomous_navigation=False)

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('directory',type=Path);p.add_argument('--source',required=True)
    p.add_argument('--repository',type=Path,default=Path(__file__).resolve().parents[1]);p.add_argument('--output',type=Path);a=p.parse_args()
    result=json.dumps(verify(a.directory,a.repository,a.source),indent=2)+'\n'
    if a.output:a.output.write_text(result,encoding='utf-8')
    print(result,end='')
