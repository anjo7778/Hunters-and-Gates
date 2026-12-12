"""Synthetic host-join parser controls only; never native save/load acceptance."""
from pathlib import Path
import copy,hashlib,sys,unittest,uuid
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_sans_reopen_skill_custody as proof

class OriginalReopenCustodyControls(unittest.TestCase):
    def fixture(self):
        owner=str(uuid.UUID(int=1));tag=dict(owner=owner,learned='Skill,',Level=80,JOB=0,SkillPoints=7,MP=9980)
        snbt='{UUID:[I;0,0,0,1],"neoforge:attachments":{"sololeveling:player_variables":{Plist:"Skill,",Level:80.0d,JOB:0.0d,SkillPoints:7.0d,MP:9980.0d}}}'
        old=dict(owner=owner,body=42,world='minecraft:overworld',observation=10,nativeTick=100,playerTick=80,learned='.Skill,',level=80,job=0,points=7,revision=1,utility='LEVITATION',preferenceStatus='HEALTHY',sources=1,paidSource=str(uuid.UUID(int=2)),mana=9980)
        current=copy.deepcopy(old);current.update(body=43,observation=30,nativeTick=85,playerTick=80,learned='Skill,',sources=0,paidSource=None,mana=11000)
        def boundary(kind,body,obs,tick,ptick,listed):
            return dict(boundary=kind,owner=owner,body=body,world=old['world'],observation=obs,native_tick=tick,player_tick=ptick,actual_current_player_list_body=listed,
                original_tag_fields=copy.deepcopy(tag),original_native_tag_snbt=snbt,actual_tag_bytes=512,original_native_state_available=True,actual_raw_learned='.' if kind=='load_head' else 'Skill,',actual_level=80,actual_job=0,actual_points=7,
                original_stack=['net.minecraft.world.entity.Entity.'+('saveWithoutId(Tag)' if kind=='save_return' else 'load(Tag)'), 'net.minecraft.server.players.PlayerList.'+('save(Player)' if kind=='save_return' else 'load(Player)')])
        def formatter(body,first,last,tick):
            a=copy.deepcopy(body);a.update(observation=first,nativeTick=tick,learned='.Skill,');b=copy.deepcopy(a);b.update(observation=last,learned='Skill,');return dict(originalOwner=proof.FORMATTER,before=a,after=b)
        result=dict(reopened_original_logout_baseline=copy.deepcopy(old),reopened_actual_assertion_snapshot=copy.deepcopy(current),reopened_original_paid_support=False,
            original_native_save_load_boundaries=[boundary('save_return',42,13,102,81,True),boundary('load_head',43,14,5,0,False),boundary('load_return',43,15,5,0,False)],
            native_serializations=[formatter(old,11,12,101)],reopened_native_serializations=[formatter(current,20,21,85)],reopened_original_raw_negative_controls=sorted(proof.NEGATIVE_CONTROLS),
            reopened_original_raw_custody=dict(mode='original_saved_load_tag_and_owned_formatter',saved_observation=13,load_head_observation=14,load_return_observation=15,old_formatter_after=12,new_formatter_after=21,original_tag=tag,original_snbt_sha256=hashlib.sha256(snbt.encode()).hexdigest()))
        return result,old,current
    def reject(self,change):
        r,a,b=self.fixture();change(r,a,b)
        with self.assertRaises((ValueError,KeyError,TypeError)):proof.verify(r,a,b)
    def test_complete_synthetic_join_is_parser_only(self):r,a,b=self.fixture();self.assertTrue(proof.verify(r,a,b))
    def test_original_exact_raw_branch_is_unchanged(self):r,a,b=self.fixture();b['learned']=a['learned'];self.assertTrue(proof.verify({},a,b))
    def test_input_diagnostics_are_not_mutated(self):r,a,b=self.fixture();before=copy.deepcopy((r,a,b));proof.verify(r,a,b);self.assertEqual(before,(r,a,b))
    def test_no_generic_prefix_normalization(self):self.reject(lambda r,a,b:b.update(learned='Different,'))
    def test_double_sentinel_is_not_normalized(self):self.reject(lambda r,a,b:a.update(learned='..Skill,'))
    def test_same_body_is_rejected(self):self.reject(lambda r,a,b:b.update(body=a['body']))
    def test_foreign_owner_is_rejected(self):self.reject(lambda r,a,b:b.update(owner=str(uuid.UUID(int=3))))
    def test_inherited_source_is_rejected(self):self.reject(lambda r,a,b:b.update(sources=1))
    def test_inherited_support_is_rejected(self):self.reject(lambda r,a,b:r.update(reopened_original_paid_support=True))
    def test_no_source_at_logout_is_rejected(self):self.reject(lambda r,a,b:a.update(sources=0))
    def test_changed_points_is_rejected(self):self.reject(lambda r,a,b:b.update(points=8))
    def test_changed_preferences_is_rejected(self):self.reject(lambda r,a,b:b.update(revision=2))
    def test_replaced_baseline_is_rejected(self):self.reject(lambda r,a,b:r['reopened_original_logout_baseline'].update(mana=1))
    def test_missing_load_return_is_rejected(self):self.reject(lambda r,a,b:r['original_native_save_load_boundaries'].pop())
    def test_reordered_boundaries_are_rejected(self):self.reject(lambda r,a,b:r['original_native_save_load_boundaries'].reverse())
    def test_saved_tag_cannot_change_before_load(self):self.reject(lambda r,a,b:r['original_native_save_load_boundaries'][1].update(original_native_tag_snbt='{}'))
    def test_foreign_native_load_projection_is_rejected(self):self.reject(lambda r,a,b:r['original_native_save_load_boundaries'][1]['original_tag_fields'].update(MP=1))
    def test_loaded_native_capability_must_match(self):self.reject(lambda r,a,b:r['original_native_save_load_boundaries'][2].update(actual_raw_learned='.Skill,'))
    def test_old_save_cannot_precede_logout(self):self.reject(lambda r,a,b:r['original_native_save_load_boundaries'][0].update(native_tick=99))
    def test_load_must_start_on_new_body(self):self.reject(lambda r,a,b:r['original_native_save_load_boundaries'][1].update(player_tick=1))
    def test_foreign_native_boundary_stack_is_rejected(self):self.reject(lambda r,a,b:r['original_native_save_load_boundaries'][0].update(original_stack=['addon.fake']))
    def test_missing_old_formatter_is_rejected(self):self.reject(lambda r,a,b:r.update(native_serializations=[]))
    def test_foreign_old_formatter_is_rejected(self):self.reject(lambda r,a,b:r['native_serializations'][0].update(originalOwner='addon.fake'))
    def test_formatter_cannot_change_mana(self):self.reject(lambda r,a,b:r['native_serializations'][0]['after'].update(mana=9999))
    def test_missing_new_formatter_is_rejected(self):self.reject(lambda r,a,b:r.update(reopened_native_serializations=[]))
    def test_future_formatter_is_rejected(self):self.reject(lambda r,a,b:[r['reopened_native_serializations'][0][side].update(nativeTick=86) for side in ('before','after')])
    def test_fabricated_witness_index_is_rejected(self):self.reject(lambda r,a,b:r['reopened_original_raw_custody'].update(saved_observation=12))
    def test_missing_native_refusal_control_is_rejected(self):self.reject(lambda r,a,b:r['reopened_original_raw_negative_controls'].pop())
    def saved_raw_fixture(self):
        r,a,b=self.fixture();w=r['reopened_original_raw_custody'];tag=w['original_tag'];tag['learned']=a['learned']
        for row in r['original_native_save_load_boundaries']:
            row['original_tag_fields']=copy.deepcopy(tag);row['original_native_tag_snbt']=row['original_native_tag_snbt'].replace('Plist:"Skill,"','Plist:".Skill,"')
            if row['boundary']!='load_head':row['actual_raw_learned']=a['learned']
        w.update(mode='original_saved_raw_then_owned_formatter',old_formatter_after=-1,original_snbt_sha256=hashlib.sha256(r['original_native_save_load_boundaries'][0]['original_native_tag_snbt'].encode()).hexdigest())
        r['native_serializations']=[];r['reopened_original_raw_negative_controls']=sorted(proof.SAVED_RAW_CONTROLS);return r,a,b
    def reject_saved_raw(self,change):
        r,a,b=self.saved_raw_fixture();change(r,a,b)
        with self.assertRaises((ValueError,KeyError,TypeError)):proof.verify(r,a,b)
    def test_exact_logout_raw_saved_unchanged_then_new_native_formatter_is_parser_only(self):r,a,b=self.saved_raw_fixture();self.assertTrue(proof.verify(r,a,b))
    def test_saved_raw_branch_requires_new_native_formatter(self):self.reject_saved_raw(lambda r,a,b:r.update(reopened_native_serializations=[]))
    def test_saved_raw_branch_rejects_foreign_new_formatter(self):self.reject_saved_raw(lambda r,a,b:r['reopened_native_serializations'][0].update(originalOwner='addon.fake'))
    def test_saved_raw_branch_rejects_formatter_mana_change(self):self.reject_saved_raw(lambda r,a,b:r['reopened_native_serializations'][0]['after'].update(mana=2))
    def test_saved_raw_branch_rejects_a_claimed_pre_save_formatter(self):self.reject_saved_raw(lambda r,a,b:r['reopened_original_raw_custody'].update(old_formatter_after=12))
    def test_saved_raw_branch_cannot_claim_the_other_mode(self):self.reject_saved_raw(lambda r,a,b:r['reopened_original_raw_custody'].update(mode='original_saved_load_tag_and_owned_formatter'))
    def test_saved_raw_branch_keeps_complete_tag_equality(self):self.reject_saved_raw(lambda r,a,b:r['original_native_save_load_boundaries'][1].update(original_native_tag_snbt='{}'))
    def test_saved_raw_branch_cannot_omit_applicable_negative_controls(self):self.reject_saved_raw(lambda r,a,b:r['reopened_original_raw_negative_controls'].pop())
    def test_saved_raw_branch_cannot_substitute_old_format_refusals(self):self.reject_saved_raw(lambda r,a,b:r.update(reopened_original_raw_negative_controls=sorted(proof.NEGATIVE_CONTROLS)))

if __name__=='__main__':unittest.main()
