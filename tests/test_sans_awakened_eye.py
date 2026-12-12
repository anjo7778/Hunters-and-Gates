"""Synthetic strict-parser controls only, never actual native Eye evidence."""
from pathlib import Path
import copy,sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_sans_awakened_eye as proof

class OriginalAwakenedEyeControls(unittest.TestCase):
    def fixture(self):
        owner='00000000-0000-0000-0000-000000000001';source='00000000-0000-0000-0000-000000000002';event='00000000-0000-0000-0000-000000000003';arrow='00000000-0000-0000-0000-000000000004'
        def sample(tick,mana,sources):return dict(owner=owner,body=42,native_tick=tick,player_tick=tick-20,position=dict(x=0,y=64,z=0),velocity=dict(x=0,y=-.0784,z=0),mana=mana,maximum=11000,sources=sources,level=80,job=0,points=7,learned='.Hunter Karmic Retribution,',revision=0,gravity=.08,no_gravity=False,no_physics=False,flying=False,may_fly=False)
        initial=sample(99,1000,0);root=sample(100,920,1);before=sample(126,840,1);after=sample(126,840,0)
        def native(s):return dict(owner=s['owner'],body=s['body'],world='minecraft:overworld',nativeTick=s['native_tick'],playerTick=s['player_tick'],learned=s['learned'],level=s['level'],job=s['job'],points=s['points'],mana=s['mana'],maximum=s['maximum'],sources=s['sources'],revision=s['revision'])
        joined=native(initial);joined.update(nativeTick=1,playerTick=0);loaded=copy.deepcopy(joined);loaded['learned']=joined['learned'][1:]
        return dict(owner=owner,eye_initial=initial,eye_after_root=root,eye_before_dismiss=before,eye_after_dismiss=after,eye_original_source=source,
            eye_original_root=dict(event=event,source_ability='sans_karmic_retribution',actor=owner,actual_paid_mana=80,native_tick=100,bank_before=1000,bank_after=920),
            eye_original_upkeep=[dict(event='00000000-0000-0000-0000-000000000005',source=source,native_tick=120,paid=80,before=920,after=840)],
            eye_actual_rear_arrow=dict(native_tick=100,original_arrow=arrow,original_arrow_width=.5,position=dict(x=0,y=65.62,z=-6),velocity=dict(x=0,y=0,z=1.6),owner_position=copy.deepcopy(root['position']),owner_look=dict(x=0,y=0,z=1),actual_paid_trajectories=[dict(originalSource=arrow,segments=[dict(afterTicks=1,**{'from':dict(x=0,y=65.62,z=-6)},to=dict(x=0,y=65.62,z=-4.4),width=1.15,nativeVolumePresent=False)])]),
            eye_original_passive_cast_rejected=True,eye_original_replay_rejected=True,eye_original_service_forgery_rejected=True,eye_original_cleanup_restores_passive=True,eye_original_immediate_shared_forecast=True,eye_no_earned_or_physical_client_claim=True,
            utility_original_skill_serializations=[],utility_original_join_serialization=dict(originalOwner='net.minecraft.server.players.PlayerList.placeNewPlayer',before=loaded,after=joined),utility_native_before_join=copy.deepcopy(loaded),utility_native_before_save=native(after),utility_native_after_save_and_close=native(after))
    def reject(self,change):
        d=self.fixture();change(d)
        with self.assertRaises((ValueError,KeyError,TypeError)):proof.verify_action(d)
    def test_complete_synthetic_schema_is_parser_only(self):self.assertTrue(proof.verify_action(self.fixture()))
    def test_no_real_upkeep_is_rejected(self):self.reject(lambda d:d.update(eye_original_upkeep=[]))
    def test_future_native_service_is_rejected(self):self.reject(lambda d:d['eye_original_upkeep'][0].update(native_tick=127))
    def test_early_native_service_is_rejected(self):self.reject(lambda d:d['eye_original_upkeep'][0].update(native_tick=119))
    def test_payment_event_replay_is_rejected(self):self.reject(lambda d:d['eye_original_upkeep'][0].update(event=d['eye_original_root']['event']))
    def test_foreign_source_service_is_rejected(self):self.reject(lambda d:d['eye_original_upkeep'][0].update(source=d['owner']))
    def test_unpaid_native_bank_is_rejected(self):self.reject(lambda d:d['eye_original_upkeep'][0].update(after=920))
    def test_cleanup_cannot_refund_mana(self):self.reject(lambda d:d['eye_after_dismiss'].update(mana=841))
    def test_cleanup_cannot_move_owner(self):self.reject(lambda d:d['eye_after_dismiss']['position'].update(y=65))
    def test_eye_cannot_grant_job_or_points(self):self.reject(lambda d:d['eye_after_root'].update(points=8))
    def test_front_arrow_cannot_prove_rear_perception(self):self.reject(lambda d:d['eye_actual_rear_arrow']['position'].update(z=6))
    def test_other_trajectory_cannot_replace_actual_arrow(self):self.reject(lambda d:d['eye_actual_rear_arrow']['actual_paid_trajectories'][0].update(originalSource=d['owner']))
    def test_source_cleanup_must_restore_passive_channel(self):self.reject(lambda d:d.update(eye_original_cleanup_restores_passive=False))
    def test_shared_spending_cannot_omit_new_eye_upkeep(self):self.reject(lambda d:d.update(eye_original_immediate_shared_forecast=False))
    def test_native_skill_format_cannot_silently_change(self):self.reject(lambda d:d['eye_before_dismiss'].update(learned='Hunter Karmic Retribution,'))
    def segment(self,d):return d['eye_actual_rear_arrow']['actual_paid_trajectories'][0]['segments'][0]
    def test_missing_actual_geometry_is_rejected(self):self.reject(lambda d:self.segment(d).pop('from'))
    def test_nonfinite_actual_geometry_is_rejected(self):self.reject(lambda d:self.segment(d)['to'].update(x=float('nan')))
    def test_reordered_original_forecast_is_rejected(self):self.reject(lambda d:self.segment(d).update(afterTicks=2))
    def test_replaced_actual_arrow_origin_is_rejected(self):self.reject(lambda d:self.segment(d)['from'].update(z=-5))
    def test_invented_forecast_width_is_rejected(self):self.reject(lambda d:self.segment(d).update(width=4))
    def test_future_travel_past_native_velocity_is_rejected(self):self.reject(lambda d:self.segment(d)['to'].update(z=100))
    def test_off_ray_native_trajectory_is_rejected(self):self.reject(lambda d:self.segment(d)['to'].update(x=1))
    def test_invented_melee_volume_is_rejected(self):self.reject(lambda d:self.segment(d).update(nativeVolumePresent=True))
    def test_duplicated_original_trajectory_is_rejected(self):self.reject(lambda d:d['eye_actual_rear_arrow']['actual_paid_trajectories'].append(copy.deepcopy(d['eye_actual_rear_arrow']['actual_paid_trajectories'][0])))

if __name__=='__main__':unittest.main()
