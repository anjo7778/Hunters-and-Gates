"""Synthetic validator inputs only; these tests never supply native earning evidence."""
from pathlib import Path
import sys
import unittest
from uuid import UUID

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_monarch_npc_authority import TEST,verify_receipt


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


if __name__=='__main__':unittest.main()
