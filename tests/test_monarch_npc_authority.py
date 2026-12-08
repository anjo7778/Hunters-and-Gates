"""Synthetic validator inputs only; these tests never supply native earning evidence."""
from pathlib import Path
import sys
import json
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
from uuid import UUID

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_monarch_npc_authority import TEST,verify_receipt,verify_save,verify_brood_damage
from verify_monarch_authority_expedition import Nbt,derived


def ident(n):return str(UUID(int=n))


def model():
    row=dict(schema=1,status='pass',test=TEST,scope='native_npc_planner_partial_authority_trial',
            source_commit='a'*40,fresh_world_run=ident(1),original_body=ident(2),instance=ident(3),
            boss=ident(4),attempt=ident(5),fragment=ident(6),holder='NATIVE_HUNTER:'+ident(7),
            partial_earned=True,complete_earned=False,terminal_observed=True,saved_world_readback=True,
            boss_state_unmodified=True,supplied_earlier_mastery_and_fragment=True,
            controlled_survival_and_navigation=True,direct_ability_calls=0,native_deaths=1,native_drops=1,
            native_boss_hits=3,native_boss_damage=1000,boss_original_health=1000,boss_original_max_health=1000)
    prefix={k:row[k] for k in ('fresh_world_run','holder','original_body','instance','attempt')}
    prefix.update(schema=2,status='pass',scope='native_npc_planner_partial_prefix_only',
            native_party_admission=True,original_consumed_fragment=row['fragment'],attempt_started_at=100,
            direct_ability_calls=0,partial_earned=False,complete_earned=False,terminal_observed=False,
            ordered_paid_outcomes=[dict(ability=ability,native_cast=ident(9+i),planner_receipt=ident(9+i),
                    target=ident(8),event=ident(11+i),paid_fatigue=21,payment_tick=101+26*i,outcome_tick=120+20*i)
                    for i,ability in enumerate(('monarch_plague_domain','monarch_plague_brood'))])
    row['ordered_prefix']=prefix
    return row


class NativeAuthorityReceiptTests(unittest.TestCase):
    def check(self,row):return verify_receipt(row,ident(1),'a'*40)
    def test_accepts_disclosed_positive_model_only(self):self.assertEqual(len(self.check(model())),2)
    def test_rejects_missing_final_witnesses_and_fixture_disclosure(self):
        for key in ('partial_earned','terminal_observed','saved_world_readback','boss_state_unmodified',
                    'supplied_earlier_mastery_and_fragment','controlled_survival_and_navigation'):
            with self.subTest(key=key):
                row=model();row[key]=False
                with self.assertRaises(ValueError):self.check(row)
    def test_rejects_prefix_instead_of_completed_award(self):
        row=model();row['scope']='native_npc_planner_partial_prefix_only'
        with self.assertRaises(ValueError):self.check(row)
    def test_rejects_complete_claim_and_direct_cast(self):
        for key,value in (('complete_earned',True),('direct_ability_calls',1),('direct_ability_calls',False)):
            row=model();row[key]=value
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_another_world_source_and_original_body(self):
        for key,value in (('fresh_world_run',ident(99)),('source_commit','b'*40),('boss',ident(2)),
                          ('original_body',ident(3)),('holder','PLAYER:'+ident(7))):
            row=model();row[key]=value
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_damaged_boss_or_fabricated_measurements(self):
        for key,value in (('boss_original_health',999),('native_deaths',True),('native_drops',0),
                          ('native_boss_damage',float('nan')),('native_boss_hits',0)):
            row=model();row[key]=value
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_prefix_identity_and_consumption_replacement(self):
        for key in ('holder','original_body','instance','attempt','original_consumed_fragment'):
            row=model();row['ordered_prefix'][key]=ident(99)
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_early_award_in_prefix(self):
        for key in ('partial_earned','complete_earned','terminal_observed'):
            row=model();row['ordered_prefix'][key]=True
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_different_enemy_or_reused_payment(self):
        for key,value in (('target',ident(99)),('native_cast',ident(9)),('planner_receipt',ident(99)),
                          ('paid_fatigue',0),('paid_fatigue',True),('ability','poison_1')):
            row=model();row['ordered_prefix']['ordered_paid_outcomes'][1][key]=value
            with self.assertRaises(ValueError):self.check(row)
    def test_rejects_payment_before_admission_and_expired_combination(self):
        for key,value in (('payment_tick',100),('payment_tick',119),('outcome_tick',321),('outcome_tick',True)):
            row=model();row['ordered_prefix']['ordered_paid_outcomes'][1][key]=value
            with self.assertRaises(ValueError):self.check(row)


def uuid_tag(value):
    n=UUID(value).int
    parts=[(n>>shift)&0xffffffff for shift in (96,64,32,0)]
    return Nbt(11,tuple(p if p<2**31 else p-2**32 for p in parts))


def compound_list(values):return Nbt(9,tuple(Nbt(10,v) for v in values))


def native_model():
    row=model();holder=row['holder'];prefix=row['ordered_prefix']
    def proof(event,objective,target,tick,cast=None,encounter=None):
        v=dict(event=uuid_tag(event),objective=Nbt(8,objective),target=uuid_tag(target),tick=Nbt(4,tick),
               encounter=uuid_tag(encounter or row['instance']))
        if cast:v['native_cast']=uuid_tag(cast)
        return v
    attuned_id=ident(13);consume_id=ident(14)
    before=[proof(ident(15),'authority_plague_attuned_original_v1',row['fragment'],10,
                  encounter=derived('authority_attunement:'+attuned_id))]
    facts=[proof(row['attempt'],'authority_plague_partial/expedition_infection_v2',row['original_body'],100)]
    for i,outcome in enumerate(prefix['ordered_paid_outcomes']):
        facts.append(proof(outcome['event'],'authority_plague_partial/'+
                           ('colony_takes_hold_infection_v2' if i==0 else 'brood_converges'),
                           outcome['target'],outcome['outcome_tick'],outcome['native_cast']))
        facts.append(proof(derived('authority_payment:'+outcome['native_cast']),
                           'authority_paid_fatigue/'+outcome['ability'],row['original_body'],
                           outcome['payment_tick'],outcome['native_cast']))
    facts.append(proof(derived('authority_terminal:'+holder+':'+row['instance']),
                       'authority_plague_partial/exceptional_defeat_v1',row['boss'],200))
    def attempt(value,stage,items,start,end):
        return dict(id=uuid_tag(value),holder=Nbt(8,holder),monarch=Nbt(8,'plague'),stage=Nbt(8,stage),
                    fragment=uuid_tag(row['fragment']),status=Nbt(8,'COMPLETED'),started_at=Nbt(4,start),
                    ended_at=Nbt(4,end),facts=compound_list(items),
                    qualifying=compound_list([dict(event=f['event']) for f in items]))
    attuned=attempt(attuned_id,'ATTUNED',before,9,11);attuned['consumed_by']=uuid_tag(consume_id)
    earned=attempt(row['attempt'],'PARTIAL',facts,100,200)
    consumed=dict(id=uuid_tag(consume_id),kind=Nbt(8,'CONSUME'),status=Nbt(8,'COMMITTED'),
                  attempt=uuid_tag(attuned_id),fragment=uuid_tag(row['fragment']),native_receipt=uuid_tag(ident(17)))
    consumed['from']=Nbt(10,dict(kind=Nbt(8,'HUNTER_LOT'),owner=uuid_tag(ident(7)),container=uuid_tag(ident(18))))
    progress=dict(holder=Nbt(8,holder),monarch=Nbt(8,'plague'),partial=uuid_tag(row['attempt']),
                  fragment=uuid_tag(row['fragment']),attunement=uuid_tag(attuned_id))
    authority=dict(schema=Nbt(3,1),revision=Nbt(4,10),attempts=compound_list([attuned,earned]),
                   transactions=compound_list([consumed]),progress=compound_list([progress]),
                   fragments=compound_list([dict(id=uuid_tag(row['fragment']),consumed=Nbt(1,1))]))
    return row,authority


class PairedBroodObservationTests(unittest.TestCase):
    def observation(self):
        outcome=model()['ordered_prefix']['ordered_paid_outcomes'][1]
        return outcome,dict(pulse_path='summon',phase='damage_post_before_status',world_tick=outcome['outcome_tick'],
            target=outcome['target'],actual_hostile=True,matches_colony_target=True,paired_incoming_snapshot=True,
            observed_health_absorption_delta=2.5,source_candidates=[dict(native_cast=outcome['native_cast'],paid_receipt_present=True)])
    def check(self,outcome,observation):
        with TemporaryDirectory() as temporary:
            root=Path(temporary);(root/'logs').mkdir()
            (root/'logs/latest.log').write_text('HG_MONARCH_NPC_PLAGUE_PULSE '+json.dumps(observation)+'\n',encoding='utf-8')
            return verify_brood_damage(root,outcome)
    def test_accepts_matching_synthetic_paired_delta(self):self.assertEqual(self.check(*self.observation()),2.5)
    def test_rejects_nominal_damage_without_a_paired_actual_delta(self):
        for key,value in (('observed_health_absorption_delta',0),('observed_health_absorption_delta',float('nan')),
                          ('paired_incoming_snapshot',False),('actual_hostile',False),('matches_colony_target',False),
                          ('target',ident(99)),('world_tick',999),('phase','incoming')):
            with self.subTest(key=key,value=value):
                outcome,row=self.observation();row[key]=value;row['original_damage']=999
                with self.assertRaises(ValueError):self.check(outcome,row)
    def test_rejects_another_cast_or_unpaid_source(self):
        for key,value in (('native_cast',ident(99)),('paid_receipt_present',False)):
            outcome,row=self.observation();row['source_candidates'][0][key]=value
            with self.assertRaises(ValueError):self.check(outcome,row)


class NativeSavedAwardTests(unittest.TestCase):
    def verify(self,row,authority):
        root={'data':Nbt(10,{'authority_v1':Nbt(10,authority)})}
        with patch('verify_monarch_npc_authority.read_nbt',return_value=root):
            return verify_save(row,b'synthetic-validator-input',row['ordered_prefix']['ordered_paid_outcomes'])
    def test_accepts_consistent_synthetic_native_model(self):self.verify(*native_model())
    def test_rejects_missing_or_invented_stage(self):
        for key,value in (('partial',uuid_tag(ident(99))),('complete',uuid_tag(ident(99)))):
            row,a=native_model();a['progress'].value[0].value[key]=value
            with self.assertRaises(ValueError):self.verify(row,a)
    def test_rejects_abandoned_or_unqualified_original_attempt(self):
        for change in ('status','qualifying'):
            row,a=native_model();attempt=a['attempts'].value[1].value
            attempt[change]=Nbt(8,'ABANDONED') if change=='status' else compound_list([])
            with self.assertRaises(ValueError):self.verify(row,a)
    def test_rejects_uncommitted_consumption_or_foreign_original_lot(self):
        row,a=native_model();a['transactions'].value[0].value['status']=Nbt(8,'PREPARED')
        with self.assertRaises(ValueError):self.verify(row,a)
        row,a=native_model();a['transactions'].value[0].value['from'].value['owner']=uuid_tag(ident(99))
        with self.assertRaises(ValueError):self.verify(row,a)
    def test_rejects_a_different_saved_boss_or_payment(self):
        for index in (2,5):
            row,a=native_model();a['attempts'].value[1].value['facts'].value[index].value['target']=uuid_tag(ident(99))
            with self.assertRaises(ValueError):self.verify(row,a)
    def test_rejects_replayed_payment_identity(self):
        row,a=native_model();a['attempts'].value[1].value['facts'].value[2].value['event']=uuid_tag(ident(99))
        with self.assertRaises(ValueError):self.verify(row,a)

    def continuation_model(self):
        row,a=native_model();earned=a['attempts'].value[1].value
        cast=ident(30);event=ident(31)
        def proof(identity,objective,target,tick):
            return dict(event=uuid_tag(identity),objective=Nbt(8,objective),target=uuid_tag(target),
                        tick=Nbt(4,tick),encounter=uuid_tag(row['instance']),native_cast=uuid_tag(cast))
        payment=proof(derived('authority_payment:'+cast),'authority_paid_fatigue/monarch_plague_brood',row['original_body'],799)
        activity=proof(event,'authority_plague_partial/continuation_1/monarch_plague_brood',row['boss'],800)
        facts=[v.value for v in earned['facts'].value]+[payment,activity]
        facts[5]['tick']=Nbt(4,2600);earned['ended_at']=Nbt(4,2600)
        self.freeze(earned,facts)
        return row,a
    @staticmethod
    def freeze(earned,facts):
        earned['facts']=compound_list(facts)
        earned['qualifying']=compound_list([dict(event=f['event']) for f in facts])
    def test_accepts_exact_paid_hostile_continuation(self):self.assertEqual(self.verify(*self.continuation_model()),1)
    def test_rejects_terminal_that_revives_an_idle_opening_sequence(self):
        row,a=native_model();earned=a['attempts'].value[1].value
        earned['facts'].value[5].value['tick']=Nbt(4,2600);earned['ended_at']=Nbt(4,2600)
        with self.assertRaises(ValueError):self.verify(row,a)
    def test_rejects_continuation_without_its_payment_even_when_all_remaining_facts_are_frozen(self):
        row,a=self.continuation_model();earned=a['attempts'].value[1].value
        facts=[v.value for v in earned['facts'].value];del facts[6];self.freeze(earned,facts)
        with self.assertRaises(ValueError):self.verify(row,a)
    def test_rejects_expired_or_foreign_continuation(self):
        for change in ('tick','encounter','native_cast','target'):
            row,a=self.continuation_model();earned=a['attempts'].value[1].value
            earned['facts'].value[7].value[change]=Nbt(4,3000) if change=='tick' else uuid_tag(row['original_body'] if change=='target' else ident(99))
            with self.assertRaises(ValueError):self.verify(row,a)
    def test_rejects_skipped_or_unauthored_continuation(self):
        for objective in ('authority_plague_partial/continuation_2/monarch_plague_brood',
                          'authority_plague_partial/continuation_1/bone_barrage'):
            row,a=self.continuation_model();a['attempts'].value[1].value['facts'].value[7].value['objective']=Nbt(8,objective)
            with self.assertRaises(ValueError):self.verify(row,a)
    def test_rejects_unreviewed_extra_fact_even_if_in_qualifying_set(self):
        row,a=native_model();earned=a['attempts'].value[1].value
        fake=dict(earned['facts'].value[5].value);fake['event']=uuid_tag(ident(99));fake['objective']=Nbt(8,'fabricated_boss_pressure')
        self.freeze(earned,[v.value for v in earned['facts'].value]+[fake])
        with self.assertRaises(ValueError):self.verify(row,a)


if __name__=='__main__':unittest.main()
