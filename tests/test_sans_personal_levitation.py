"""Synthetic parser controls only; never actual native force or physical hover."""
from pathlib import Path
import copy,sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_sans_personal_levitation as proof

class OriginalPersonalUtilityControls(unittest.TestCase):
    owner='00000000-0000-0000-0000-000000000001'
    def fixture(self):
        def vec(x=0,y=0,z=0):return dict(x=x,y=y,z=z)
        def sample(tick,mana,sources,revision=11):
            return dict(owner=self.owner,body=42,native_tick=tick,player_tick=tick-20,position=vec(),velocity=vec(y=.08),mana=mana,maximum=11000,sources=sources,level=80,job=0,points=7,learned='.Soul Levitation,',revision=revision,gravity=.08,no_gravity=False,no_physics=False,flying=False,may_fly=False)
        result=dict(owner=self.owner,levitation_initial=sample(99,1000,0,10),levitation_actual_before_root=sample(100,1000,0),levitation_after_root=sample(100,980,1),levitation_before_dismiss=sample(127,940,1),levitation_immediate_after_dismiss=sample(127,940,0),levitation_after_cleanup=sample(140,940,0),levitation_actual_utility_edits=1,levitation_native_recovery_at_dismiss=13,
            levitation_replayed_root_input_rejected=True,levitation_original_service_forgery_rejected=True,levitation_original_cleanup_and_recovery=True,levitation_no_real_client_or_hover_claim=True,
            levitation_native_roots=[dict(event='00000000-0000-0000-0000-000000000002',actor=self.owner,source_ability='sans_soul_levitation',actual_paid_mana=20,native_tick=100)],
            levitation_native_upkeep=[dict(event='00000000-0000-0000-0000-000000000003',native_tick=120,actual_paid_mana=40,before=980,after=940)],levitation_native_motions=[])
        for tick in range(101,127):
            motion=dict(owner=self.owner,body=42,nativeTick=tick,position=vec(),before=vec(),desired=vec(),actualAfter=vec(y=.08),work=2,gravity=.08,noGravity=False,noPhysics=False,flying=False)
            result['levitation_native_motions'].append(dict(motion=motion,owner=sample(tick,980 if tick<120 else 940,1)))
        def native(value):
            return dict(owner=value['owner'],body=value['body'],world='minecraft:overworld',nativeTick=value['native_tick'],playerTick=value['player_tick'],learned=value['learned'],level=value['level'],job=value['job'],points=value['points'],mana=value['mana'],maximum=value['maximum'],sources=value['sources'],revision=value['revision'])
        joined=native(result['levitation_initial']);joined.update(nativeTick=1,playerTick=0)
        loaded=copy.deepcopy(joined);loaded['learned']=joined['learned'][1:]
        result.update(utility_original_skill_serializations=[],utility_original_join_serialization=dict(originalOwner='net.minecraft.server.players.PlayerList.placeNewPlayer',before=loaded,after=joined),utility_native_before_join=copy.deepcopy(loaded),utility_native_before_save=native(result['levitation_after_cleanup']),utility_native_after_save_and_close=native(result['levitation_after_cleanup']))
        command=dict(session='00000000-0000-0000-0000-000000000005',source='00000000-0000-0000-0000-000000000004',sequence=1,strafe=0,forward=1,jumping=True,descending=False)
        accepted=dict(sequence=1,receivedTick=101,strafe=0,forward=1,jumping=True,descending=False)
        force=dict(owner=self.owner,body=42,nativeTick=102,input=copy.deepcopy(accepted),desired=vec(y=.18,z=.24))
        expiry=dict(owner=self.owner,body=42,nativeTick=107,input=dict(sequence=0,receivedTick=-1,strafe=0,forward=0,jumping=False,descending=False),desired=vec())
        result.update(controls_session=command['session'],levitation_actual_source_uuid=command['source'],levitation_actual_controlled_motion_command=command,levitation_actual_controlled_motion_accepted=accepted,
                      levitation_actual_controlled_direction_force=force,levitation_actual_controlled_motion_expiry=expiry,levitation_motion_without_source_rejected=True,levitation_original_motion_replay_epoch_rate_rejected=True,levitation_original_motion_after_cleanup_rejected=True)
        for prefix,original in [('levitation_motion_no_source',result['levitation_actual_before_root']),('levitation_motion_data_only',sample(101,980,1)),('levitation_motion_after_cleanup',result['levitation_after_cleanup'])]:
            result[prefix+'_before']=copy.deepcopy(original);result[prefix+'_after']=copy.deepcopy(original)
        return result
    def reject(self,change):
        data=self.fixture();change(data)
        with self.assertRaises((ValueError,KeyError,TypeError)):proof.verify_action(data)
    def motion(self,data):return data['levitation_native_motions'][0]['motion']
    def test_complete_synthetic_schema_is_parser_only(self):self.assertTrue(proof.verify_action(self.fixture()))
    def test_later_real_owner_poll_may_advance_after_force_time(self):
        data=self.fixture();data['levitation_native_motions'][0]['owner']['position']['z']=.1
        self.assertTrue(proof.verify_action(data))
    def removed_dot(self):
        data=self.fixture();first=copy.deepcopy(data['utility_native_before_save']);first.update(nativeTick=120,playerTick=100,mana=980,sources=1)
        last=copy.deepcopy(first);last['learned']=first['learned'][1:]
        data['utility_original_skill_serializations']=[dict(originalOwner='net.solocraft.util.JobSkillManager.syncJobSkills',before=first,after=last)]
        for key in ('levitation_before_dismiss','levitation_immediate_after_dismiss','levitation_after_cleanup','utility_native_before_save','utility_native_after_save_and_close'):data[key]['learned']=last['learned']
        for entry in data['levitation_native_motions']:
            if entry['owner']['native_tick']>=120:entry['owner']['learned']=last['learned']
        return data
    def test_actual_formatter_relation_is_parser_only_not_a_raw_rewrite(self):self.assertTrue(proof.verify_action(self.removed_dot()))
    def test_removed_dot_without_original_callback_evidence_is_rejected(self):
        data=self.removed_dot();data['utility_original_skill_serializations']=[]
        with self.assertRaises(ValueError):proof.verify_action(data)
    def test_original_formatter_cannot_change_native_mana(self):
        data=self.removed_dot();data['utility_original_skill_serializations'][0]['after']['mana']+=1
        with self.assertRaises(ValueError):proof.verify_action(data)
    def test_foreign_formatter_owner_is_rejected(self):
        data=self.removed_dot();data['utility_original_skill_serializations'][0]['originalOwner']='addon.fake'
        with self.assertRaises(ValueError):proof.verify_action(data)
    def test_native_join_cannot_grant_another_skill(self):self.reject(lambda d:d['utility_original_join_serialization']['after'].update(learned='.Soul Levitation,Granted,'))
    def test_native_save_cannot_silently_normalize_raw_skills(self):self.reject(lambda d:d['utility_native_after_save_and_close'].update(learned='Soul Levitation,'))
    def test_input_data_cannot_debit_mana(self):self.reject(lambda d:d['levitation_motion_data_only_after'].update(mana=979))
    def test_input_cannot_spawn_without_funding(self):self.reject(lambda d:d['levitation_motion_no_source_after'].update(sources=1))
    def test_input_cannot_move_after_cleanup(self):self.reject(lambda d:d['levitation_motion_after_cleanup_after']['position'].update(y=90))
    def test_other_native_source_cannot_supply_input(self):self.reject(lambda d:d['levitation_actual_controlled_motion_command'].update(source=self.owner))
    def test_other_native_controls_epoch_cannot_supply_input(self):self.reject(lambda d:d['levitation_actual_controlled_motion_command'].update(session=self.owner))
    def test_intent_uses_original_native_receipt_time(self):self.reject(lambda d:d['levitation_actual_controlled_motion_accepted'].update(receivedTick=100))
    def test_expired_direction_cannot_still_drive_force(self):self.reject(lambda d:d['levitation_actual_controlled_motion_expiry']['desired'].update(y=.18))
    def test_unobserved_forward_intent_cannot_be_a_claimed_effect(self):self.reject(lambda d:d['levitation_actual_controlled_direction_force']['desired'].update(z=0))
    def test_missing_original_root_is_rejected(self):self.reject(lambda d:d.update(levitation_native_roots=[]))
    def test_duplicate_root_is_rejected(self):self.reject(lambda d:d['levitation_native_roots'].append(copy.deepcopy(d['levitation_native_roots'][0])))
    def test_unpaid_root_is_rejected(self):self.reject(lambda d:d['levitation_native_roots'][0].update(actual_paid_mana=0))
    def test_wrong_actual_mana_delta_is_rejected(self):self.reject(lambda d:d['levitation_after_root'].update(mana=979))
    def test_different_native_root_is_rejected(self):self.reject(lambda d:d['levitation_native_roots'][0].update(source_ability='gaster_blaster'))
    def test_replaced_original_body_is_rejected(self):self.reject(lambda d:d['levitation_after_root'].update(body=43))
    def test_unearned_job_is_rejected(self):self.reject(lambda d:d['levitation_after_cleanup'].update(job=1))
    def test_skill_grant_is_rejected(self):self.reject(lambda d:d['levitation_before_dismiss'].update(learned='.Soul Levitation,Granted,'))
    def test_raw_skill_normalization_is_not_silent(self):self.reject(lambda d:d['levitation_after_cleanup'].update(learned='Soul Levitation,'))
    def test_free_flight_flag_is_rejected(self):self.reject(lambda d:d['levitation_before_dismiss'].update(flying=True))
    def test_disabled_native_gravity_is_rejected(self):self.reject(lambda d:d['levitation_before_dismiss'].update(no_gravity=True))
    def test_fake_zero_gravity_is_rejected(self):self.reject(lambda d:d['levitation_before_dismiss'].update(gravity=0))
    def test_no_collision_is_rejected(self):self.reject(lambda d:d['levitation_before_dismiss'].update(no_physics=True))
    def test_missing_actual_upkeep_is_rejected(self):self.reject(lambda d:d.update(levitation_native_upkeep=[]))
    def test_root_receipt_replayed_as_upkeep_is_rejected(self):self.reject(lambda d:d['levitation_native_upkeep'][0].update(event=d['levitation_native_roots'][0]['event']))
    def test_later_debit_without_actual_bank_subtraction_is_rejected(self):self.reject(lambda d:d['levitation_native_upkeep'][0].update(after=980))
    def test_upkeep_in_future_is_rejected(self):self.reject(lambda d:d['levitation_native_upkeep'][0].update(native_tick=150))
    def test_controller_identity_transfer_is_rejected(self):self.reject(lambda d:self.motion(d).update(body=43))
    def test_original_owner_transfer_is_rejected(self):self.reject(lambda d:self.motion(d).update(owner='00000000-0000-0000-0000-000000000004'))
    def test_fake_future_force_is_rejected(self):self.reject(lambda d:self.motion(d).update(nativeTick=150))
    def test_replayed_motion_is_rejected(self):self.reject(lambda d:d['levitation_native_motions'][1]['motion'].update(nativeTick=101))
    def test_unbounded_actual_force_work_is_rejected(self):self.reject(lambda d:self.motion(d).update(work=41))
    def test_nan_motion_is_rejected(self):self.reject(lambda d:self.motion(d)['actualAfter'].update(y=float('nan')))
    def test_unpriced_original_gravity_work_is_rejected(self):self.reject(lambda d:self.motion(d).update(work=1))
    def test_zero_pretravel_hover_velocity_is_valid_parser_data(self):
        data=self.fixture()
        for entry in data['levitation_native_motions']:entry['motion']['actualAfter']['y']=0
        self.assertTrue(proof.verify_action(data))
    def test_too_few_native_observations_is_rejected(self):self.reject(lambda d:d.update(levitation_native_motions=d['levitation_native_motions'][:10]))
    def test_more_than_bounded_observations_is_rejected(self):self.reject(lambda d:d.update(levitation_native_motions=d['levitation_native_motions']*5))
    def test_dismissal_cannot_refund_mana(self):self.reject(lambda d:d['levitation_immediate_after_dismiss'].update(mana=960))
    def test_dismissal_cannot_cancel_native_recovery(self):self.reject(lambda d:d.update(levitation_native_recovery_at_dismiss=0))
    def test_dismissal_cannot_reset_momentum(self):self.reject(lambda d:d['levitation_immediate_after_dismiss']['velocity'].update(y=0))
    def test_dismissal_cannot_teleport(self):self.reject(lambda d:d['levitation_immediate_after_dismiss']['position'].update(y=100))
    def test_delayed_debit_after_cleanup_is_rejected(self):self.reject(lambda d:d['levitation_after_cleanup'].update(mana=920))
    def test_residual_source_after_cleanup_is_rejected(self):self.reject(lambda d:d['levitation_after_cleanup'].update(sources=1))
    def test_component_evidence_cannot_suppress_client_limitation(self):self.reject(lambda d:d.update(levitation_no_real_client_or_hover_claim=False))

if __name__=='__main__':unittest.main()
