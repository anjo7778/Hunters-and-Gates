"""Synthetic verifier rejection tests; no input here is native gameplay evidence."""
import copy
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from tests.test_monarch_npc_authority import native_model,ident,uuid_tag,compound_list
from verify_monarch_authority_expedition import Nbt,derived
from verify_monarch_npc_complete import TEST,receipt,saved_journey


def model():
    first,before=native_model();first['test']=TEST
    row=dict(schema=1,status='pass',test=TEST,scope='native_npc_plague_two_original_expeditions',
             source_commit='a'*40,fresh_world_run=ident(1),holder=first['holder'],fragment=first['fragment'],
             partial_attempt=first['attempt'],first_instance=first['instance'],first_body=first['original_body'],
             complete_attempt=ident(21),second_instance=ident(22),second_body=ident(23),second_boss=ident(24),
             first_native_return=True,partial_earned=True,complete_earned=True,saved_world_readback=True,
             supplied_earlier_mastery_and_starting_fragment=True,supplied_partial_or_complete_facts=False,
             controlled_survival_targeting_and_navigation=True,direct_ability_calls=0,first_partial_award=first,
             second_native_deaths=1,second_native_drops=1,second_native_hits=3,second_native_damage=1000,
             second_original_boss_health=1000,second_original_boss_max_health=1000)
    row['first_native_return_observation']=dict(holder=row['holder'],instance=row['first_instance'],retired_body=row['first_body'],
        original_body_retired=True,wins_before=5,wins_after=6,losses_before=0,losses_after=0,
        raids_before=6,raids_after=7,public_successes_before=0,public_successes_after=1)
    profiles=[row['holder'].split(':')[-1]]+[ident(200+i) for i in range(1,8)]
    row['native_home_rest']=dict(started_at=210,ready_at=250,
        original_profiles_and_canonical_bodies={profile:ident(300+i) for i,profile in enumerate(profiles)},
        fatigue_before={profile:88 for profile in profiles},observed_native_fatigue={profile:0 for profile in profiles},
        resource_fields_written=False,cooldowns_reset=False)
    outcomes=[]
    for i,(ability,cast,target,payment,tick) in enumerate((
            ('domain',30,40,310,320),('domain',30,41,310,330),
            ('brood',31,40,350,360),('manifestation',32,41,390,400))):
        outcomes.append(dict(ability='monarch_plague_'+ability,native_cast=ident(cast),planner_receipt=ident(cast),
                             target=ident(target),event=ident(50+i),paid_fatigue=21,payment_tick=payment,outcome_tick=tick))
    prefix=dict(schema=2,status='pass',scope='native_npc_planner_complete_prefix_only',
                fresh_world_run=row['fresh_world_run'],holder=row['holder'],original_body=row['second_body'],
                instance=row['second_instance'],attempt=row['complete_attempt'],original_consumed_fragment=row['fragment'],
                attempt_started_at=300,native_party_admission=True,direct_ability_calls=0,partial_earned=True,
                complete_earned=False,terminal_observed=False,ordered_paid_outcomes=outcomes)
    row['second_ordered_prefix']=prefix
    def proof(event,objective,target,tick,cast=None):
        result=dict(event=uuid_tag(event),objective=Nbt(8,objective),target=uuid_tag(target),tick=Nbt(4,tick),
                    encounter=uuid_tag(row['second_instance']))
        if cast:result['native_cast']=uuid_tag(cast)
        return result
    facts=[proof(row['complete_attempt'],'authority_plague_complete/expedition_infection_v2',row['second_body'],300)]
    paid=set()
    for name,outcome in zip(('colony_origin_infection_v2','colony_spreads_infection_v2','brood_reinforces','living_colony_strikes'),outcomes):
        facts.append(proof(outcome['event'],'authority_plague_complete/'+name,outcome['target'],outcome['outcome_tick'],outcome['native_cast']))
        if outcome['native_cast'] not in paid:
            facts.append(proof(derived('authority_payment:'+outcome['native_cast']),
                               'authority_paid_fatigue/'+outcome['ability'],row['second_body'],outcome['payment_tick'],outcome['native_cast']))
            paid.add(outcome['native_cast'])
    facts.append(proof(derived('authority_terminal:'+row['holder']+':'+row['second_instance']),
                       'authority_plague_complete/exceptional_defeat_v1',row['second_boss'],500))
    attempt=dict(id=uuid_tag(row['complete_attempt']),holder=Nbt(8,row['holder']),monarch=Nbt(8,'plague'),
                 stage=Nbt(8,'COMPLETE'),status=Nbt(8,'COMPLETED'),fragment=uuid_tag(row['fragment']),
                 started_at=Nbt(4,300),ended_at=Nbt(4,500))
    freeze(attempt,facts)
    final=copy.deepcopy(before);final['revision']=Nbt(4,11)
    final['attempts']=compound_list([v.value for v in final['attempts'].value]+[attempt])
    final['progress'].value[0].value['complete']=uuid_tag(row['complete_attempt'])
    return row,before,final


def freeze(attempt,facts):
    attempt['facts']=compound_list(facts)
    attempt['qualifying']=compound_list([dict(event=f['event']) for f in facts])


class CompleteReceiptTests(unittest.TestCase):
    def check(self,row):return receipt(row,ident(1),'a'*40)
    def test_accepts_consistent_disclosed_synthetic_model(self):self.assertEqual(len(self.check(model()[0])),4)
    def test_rejects_missing_return_award_or_control_disclosure(self):
        for key in ('first_native_return','partial_earned','complete_earned','saved_world_readback',
                    'supplied_earlier_mastery_and_starting_fragment','controlled_survival_targeting_and_navigation'):
            with self.subTest(key=key):
                row,_,_=model();row[key]=False
                with self.assertRaises(ValueError):self.check(row)
    def test_rejects_supplied_later_proof_and_direct_cast(self):
        for key,value in (('supplied_partial_or_complete_facts',True),('direct_ability_calls',1),('direct_ability_calls',False)):
            row,_,_=model();row[key]=value
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_missing_replayed_or_unsuccessful_native_return(self):
        for key,value in (('wins_after',5),('wins_after',7),('losses_after',1),('raids_after',6),
                          ('public_successes_after',0),('wins_before',True),('retired_body',ident(99)),
                          ('original_body_retired',False),('holder','foreign')):
            row,_,_=model();row['first_native_return_observation'][key]=value
            with self.assertRaises(ValueError):self.check(row)
        row,_,_=model();del row['first_native_return_observation']
        with self.assertRaises(ValueError):self.check(row)
    def test_rejects_resource_resets_and_unobserved_native_recovery(self):
        for key,value in (('resource_fields_written',True),('cooldowns_reset',True),('ready_at',210),('started_at',True)):
            row,_,_=model();row['native_home_rest'][key]=value
            with self.assertRaises(ValueError):self.check(row)
        for mutation in ('unrecovered','missing','reused','raid_body','foreign_holder'):
            row,_,_=model();rest=row['native_home_rest'];profiles=list(rest['fatigue_before'])
            if mutation=='unrecovered':rest['observed_native_fatigue'][profiles[0]]=1
            elif mutation=='missing':del rest['fatigue_before'][profiles[0]]
            elif mutation=='reused':rest['original_profiles_and_canonical_bodies'][profiles[1]]=rest['original_profiles_and_canonical_bodies'][profiles[0]]
            elif mutation=='raid_body':rest['original_profiles_and_canonical_bodies'][profiles[0]]=row['first_body']
            else:del rest['original_profiles_and_canonical_bodies'][profiles[0]]
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_reused_instance_body_and_attempt(self):
        for key,value in (('second_instance','first_instance'),('second_body','first_body'),('complete_attempt','partial_attempt')):
            row,_,_=model();row[key]=row[value]
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_missing_untouched_native_boss_and_finite_measurements(self):
        for key,value in (('second_native_deaths',0),('second_native_drops',True),('second_native_hits',0),
                          ('second_original_boss_health',999),('second_native_damage',float('nan'))):
            row,_,_=model();row[key]=value
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_broken_original_target_and_cast_relationships(self):
        for index,key,value in ((1,'target',ident(40)),(2,'target',ident(41)),(3,'target',ident(40)),
                                (1,'native_cast',ident(99)),(2,'event',ident(50))):
            row,_,_=model();row['second_ordered_prefix']['ordered_paid_outcomes'][index][key]=value
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_prepaid_and_expired_followups(self):
        for index,key,value in ((2,'payment_tick',329),(3,'payment_tick',359),(1,'outcome_tick',441),(2,'paid_fatigue',0)):
            row,_,_=model();row['second_ordered_prefix']['ordered_paid_outcomes'][index][key]=value
            with self.assertRaises(ValueError):self.check(row)


class CompleteSavedJourneyTests(unittest.TestCase):
    def verify(self,row,before,final):
        root=lambda value:{'data':Nbt(10,{'authority_v1':Nbt(10,value)})}
        with patch('verify_monarch_npc_authority.read_nbt',return_value=root(before)), \
             patch('verify_monarch_npc_complete.read_nbt',side_effect=lambda raw:root(before if raw==b'first' else final)):
            return saved_journey(row,b'first',b'final',row['second_ordered_prefix']['ordered_paid_outcomes'])
    def test_accepts_two_synthetic_awards_with_one_consumption(self):self.assertEqual(self.verify(*model()),0)
    def test_rejects_recovery_outside_the_two_actual_earned_stages(self):
        for start,ready in ((199,250),(210,300),(210,301)):
            row,before,final=model();row['native_home_rest'].update(started_at=start,ready_at=ready)
            with self.assertRaises(ValueError):self.verify(row,before,final)
    def test_rejects_rewritten_first_award(self):
        row,before,final=model();final['attempts'].value[1].value['ended_at']=Nbt(4,201)
        with self.assertRaises(ValueError):self.verify(row,before,final)
    def test_rejects_missing_or_abandoned_second_award(self):
        for key,value in (('status',Nbt(8,'ABANDONED')),('stage',Nbt(8,'PARTIAL')),('started_at',Nbt(4,199))):
            row,before,final=model();final['attempts'].value[2].value[key]=value
            with self.assertRaises(ValueError):self.verify(row,before,final)
    def test_rejects_replaced_or_repeated_consumption_and_revived_fragment(self):
        for mutation in ('replace','repeat','revive'):
            row,before,final=model()
            if mutation=='replace':final['transactions'].value[0].value['native_receipt']=uuid_tag(ident(99))
            elif mutation=='repeat':final['transactions']=compound_list([v.value for v in final['transactions'].value]*2)
            else:final['fragments'].value[0].value['consumed']=Nbt(1,0)
            with self.assertRaises(ValueError):self.verify(row,before,final)
    def test_rejects_missing_payment_even_when_remaining_facts_are_frozen(self):
        row,before,final=model();earned=final['attempts'].value[2].value
        facts=[v.value for v in earned['facts'].value];del facts[2];freeze(earned,facts)
        with self.assertRaises(ValueError):self.verify(row,before,final)
    def test_rejects_forged_boss_terminal(self):
        row,before,final=model();final['attempts'].value[2].value['facts'].value[-1].value['target']=uuid_tag(ident(99))
        with self.assertRaises(ValueError):self.verify(row,before,final)
    def test_rejects_duplicate_attempt(self):
        row,before,final=model();final['attempts']=compound_list([v.value for v in final['attempts'].value]*2)
        with self.assertRaises(ValueError):self.verify(row,before,final)
    def test_rejects_unreviewed_extra_frozen_fact(self):
        row,before,final=model();earned=final['attempts'].value[2].value
        fake=dict(earned['facts'].value[-1].value);fake['event']=uuid_tag(ident(99));fake['objective']=Nbt(8,'invented_activity')
        freeze(earned,[v.value for v in earned['facts'].value]+[fake])
        with self.assertRaises(ValueError):self.verify(row,before,final)


if __name__=='__main__':unittest.main()
