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
        return result
    def reject(self,change):
        data=self.fixture();change(data)
        with self.assertRaises((ValueError,KeyError,TypeError)):proof.verify_action(data)
    def motion(self,data):return data['levitation_native_motions'][0]['motion']
    def test_complete_synthetic_schema_is_parser_only(self):self.assertTrue(proof.verify_action(self.fixture()))
    def test_later_real_owner_poll_may_advance_after_force_time(self):
        data=self.fixture();data['levitation_native_motions'][0]['owner']['position']['z']=.1
        self.assertTrue(proof.verify_action(data))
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
