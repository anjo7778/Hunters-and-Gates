"""Synthetic original-class formatting controls only; never native acceptance."""
from pathlib import Path
import copy,sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_sans_class_skill_format as verify
import run_sans_rendered_client as rendered

class OriginalClassReconciliationControls(unittest.TestCase):
    def fixture(self,method='reconcileAliases'):
        prior=dict(owner='original',body=42,tick=80,observation=10,mana=11000,maximum=11000,sources=0,level=50,job=0,points=7,revision=21,quantity=0,blasterType='AUTO',automaticDodge=True,learned='Bone Barrage,Hunter Soul Grip,')
        after=dict(prior,tick=118,observation=30,learned='.'+prior['learned'])
        first=dict(prior,tick=80,observation=15);last=dict(first,observation=16,learned=after['learned'])
        return [dict(originalOwner='net.solocraft.procedures.ClassProgressionHelper.'+method,before=first,after=last)],prior,after
    def rejects(self,change):
        rows,a,b=self.fixture();change(rows,a,b)
        try:value=verify.verify_restoration(rows,a,b,'tick')
        except (ValueError,KeyError,TypeError):return
        self.assertFalse(value,'Invalid synthetic witness cannot authorize raw endpoint restoration')
    def test_observed_alias_restoration_is_parser_only(self):
        rows,a,b=self.fixture();self.assertTrue(verify.verify_restoration(rows,a,b,'tick'))
    def test_observed_rank_reconciliation_is_parser_only(self):
        rows,a,b=self.fixture('reconcileRankEntitlements');self.assertTrue(verify.verify_restoration(rows,a,b,'tick'))
    def test_original_common_mage_cleanup_requires_the_same_exact_witness(self):
        rows,a,b=self.fixture();rows[0]['originalOwner']='net.solocraft.util.MageSpellProgression.removeInvalidMageSkills';self.assertTrue(verify.verify_restoration(rows,a,b,'tick'))
    def test_other_mage_methods_are_not_formatting_authority(self):
        self.rejects(lambda r,a,b:r[0].update(originalOwner='net.solocraft.util.MageSpellProgression.unlockSkill'))
    def test_actual_same_native_tick_requires_later_observation_order(self):
        rows,a,b=self.fixture();b['tick']=80;self.assertTrue(verify.verify_restoration(rows,a,b,'tick'))
    def test_wrong_native_owner_is_rejected(self):self.rejects(lambda r,a,b:r[0].update(originalOwner='addon.fake'))
    def test_missing_actual_witness_cannot_restore(self):self.rejects(lambda r,a,b:r.clear())
    def test_before_baseline_same_tick_cannot_explain_future_change(self):self.rejects(lambda r,a,b:[r[0][k].update(observation=n) for k,n in (('before',5),('after',6))])
    def test_after_final_sample_cannot_explain_prior_change(self):self.rejects(lambda r,a,b:[r[0][k].update(observation=n) for k,n in (('before',40),('after',41))])
    def test_future_native_tick_cannot_be_hidden_by_plausible_sample_order(self):self.rejects(lambda r,a,b:[r[0][k].update(tick=200) for k in ('before','after')])
    def test_old_native_tick_cannot_be_hidden_by_plausible_sample_order(self):self.rejects(lambda r,a,b:[r[0][k].update(tick=79) for k in ('before','after')])
    def test_replayed_return_observation_is_rejected(self):self.rejects(lambda r,a,b:r.append(copy.deepcopy(r[0])))
    def test_reversed_call_order_is_rejected(self):self.rejects(lambda r,a,b:r[0]['before'].update(observation=17))
    def test_missing_original_observation_order_is_rejected(self):self.rejects(lambda r,a,b:r[0]['before'].pop('observation'))
    def test_boolean_is_not_an_original_observation_order(self):self.rejects(lambda r,a,b:r[0]['before'].update(observation=True))
    def test_original_native_tick_must_match_at_return(self):self.rejects(lambda r,a,b:r[0]['after'].update(tick=81))
    def test_another_actual_body_cannot_supply_witness(self):self.rejects(lambda r,a,b:[r[0][k].update(body=43) for k in ('before','after')])
    def test_another_owner_cannot_supply_witness(self):self.rejects(lambda r,a,b:[r[0][k].update(owner='other') for k in ('before','after')])
    def test_native_mana_change_is_rejected(self):self.rejects(lambda r,a,b:r[0]['after'].update(mana=12000))
    def test_native_setting_change_is_rejected(self):self.rejects(lambda r,a,b:r[0]['after'].update(revision=22))
    def test_native_source_allocation_change_is_rejected(self):self.rejects(lambda r,a,b:r[0]['after'].update(sources=1))
    def test_progression_change_even_at_both_callback_ends_is_rejected(self):self.rejects(lambda r,a,b:[r[0][k].update(points=8) for k in ('before','after')])
    def test_native_root_grant_is_rejected(self):self.rejects(lambda r,a,b:r[0]['after'].update(learned=b['learned']+'Unearned,'))
    def test_native_root_removal_is_rejected(self):self.rejects(lambda r,a,b:r[0]['after'].update(learned='.Bone Barrage,'))
    def test_native_root_reordering_is_rejected(self):self.rejects(lambda r,a,b:r[0]['after'].update(learned='.Hunter Soul Grip,Bone Barrage,'))
    def test_multiple_restored_dots_are_rejected(self):self.rejects(lambda r,a,b:r[0]['after'].update(learned='..'+a['learned']))
    def test_removal_is_not_a_restoration_witness(self):self.rejects(lambda r,a,b:[r[0]['before'].update(learned=b['learned']),r[0]['after'].update(learned=a['learned'])])
    def test_unobserved_final_raw_rewrite_is_rejected(self):self.rejects(lambda r,a,b:b.update(learned='.Unearned,'))
    def test_unbounded_original_changes_are_rejected(self):self.rejects(lambda r,a,b:r.extend([r[0]]*64))
    def test_rendered_settings_use_the_same_original_witness(self):
        rows,a,b=self.fixture();result=dict(native_settings_serializer_samples=[],native_settings_class_serializer_samples=rows)
        self.assertTrue(rendered.verify_settings_native_format(result,a,b))
    def test_historical_b35_missing_class_witness_remains_rejected(self):
        rows,a,b=self.fixture();result=dict(native_settings_serializer_samples=[])
        with self.assertRaises(ValueError):rendered.verify_settings_native_format(result,a,b)
    def test_observed_unmodified_call_alone_cannot_explain_restoration(self):self.rejects(lambda r,a,b:r[0]['after'].update(learned=a['learned']))

if __name__=='__main__':unittest.main()
