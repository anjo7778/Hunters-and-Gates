"""Synthetic proof parser controls only. Never launch a client or qualify hover."""
from pathlib import Path
import copy,sys,unittest,uuid
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import run_sans_levitation_client as proof
import prepare_sans_x11_keys as keys

def identity(n):return str(uuid.UUID(int=n))
def point(x=0,y=0,z=0):return dict(x=x,y=y,z=z)

class OriginalUtilityClientControls(unittest.TestCase):
    def fixture(self):
        owner=identity(1);source=identity(2);marker=dict(source='a'*40,owner=owner,visual_variant='levitation',native_development='master')
        baseline=dict(owner=owner,body=42,nativeTick=0,playerTick=80,world='minecraft:overworld',position=point(y=64),velocity=point(),gravity=.08,
            noGravity=False,noPhysics=False,flying=False,mayFly=False,invulnerable=False,onGround=True,passenger=False,crouching=False,health=20,
            mana=11000,maximum=11000,level=80,job=0,points=7,learned='Hunter Soul Levitation,',revision=13,utility='LEVITATION',sources=0,paidSource=None,force=None,accepted=None)
        def body(t,y=66,mana=10900,paid=source):
            d=copy.deepcopy(baseline);d.update(nativeTick=t,playerTick=80+t,position=point(z=2,y=y),onGround=y==64,mana=mana,sources=1 if paid else 0,paidSource=paid)
            if paid:
                intent=dict(sequence=t+1,receivedTick=t,strafe=0,forward=0,jumping=False,descending=False)
                d.update(accepted=copy.deepcopy(intent),force=dict(owner=owner,body=42,nativeTick=t,position=point(z=2,y=y),before=point(),desired=point(),actualAfter=point(),work=2,gravity=.08,noGravity=False,noPhysics=False,flying=False,input=intent))
            return d
        result=dict(source=marker['source'],owner=owner,status='passed',initial=baseline,ground_y=64,after_root=body(11,y=64,mana=10960),ascent=body(15),hover_first=body(20),hover_last=body(120,mana=10600),
            descent=body(130,y=64.5,mana=10520),landed=body(140,y=64,mana=10500,paid=None),logout_active=body(151,y=64,mana=10460,paid=identity(3)),
            first_nonce=identity(4),reopened_nonce=identity(5),hover_native_ticks=101,native_bodies=[body(t,mana=10900-(t-20)*3) for t in range(20,121)],client_bodies=[],
            roots=[dict(event=identity(6),owner=owner,ability='sans_soul_levitation',paid=40,bank_before=11000,bank_after=10960,native_tick=10),dict(event=identity(7),owner=owner,ability='sans_soul_levitation',paid=40,bank_before=10500,bank_after=10460,native_tick=150)],
            upkeep=[dict(event=identity(10+i),owner=owner,source=source,nativeTick=t,paid=40,before=10900-i*40,after=10860-i*40) for i,t in enumerate(range(20,121,20))])
        result['ascent']['accepted'].update(jumping=True,forward=1);result['ascent']['force']['input'].update(jumping=True,forward=1);result['ascent']['force']['desired']=point(y=.18,z=.24)
        result['descent']['crouching']=True;result['descent']['accepted']['descending']=True
        for label in ('activate','dismiss','reactivate_for_logout'):result[label+'_actual_glfw_intent']=dict(client_tick=10,press_client_tick=8,action='UTILITY',key='F22')
        result['reopened']=body(90,y=64,mana=10460,paid=None);result['reopened']['body']=43
        tx=body(40);result['native_serializations']=[dict(originalOwner='net.solocraft.util.JobSkillManager.syncJobSkills',before=tx,after=copy.deepcopy(tx))]
        for t in range(20,121):
            result['client_bodies'].append(dict(frame=t,client_tick=t,observed_native_tick=t,position=point(z=2,y=66),velocity=point(),on_ground=False,no_gravity=False,no_physics=False,flying=False,passenger=False,gravity=.08,forward=0,strafe=0,jumping=False,descending=False,original_jump_key_down=False,sans_owns_jump_input=True,screen='none'))
        result['client_bodies'].insert(0,dict(result['client_bodies'][0],observed_native_tick=15,original_jump_key_down=True,forward=1))
        result['client_bodies'].append(dict(result['client_bodies'][-1],observed_native_tick=130,descending=True))
        return result,marker
    def reject(self,change):
        d,m=self.fixture();change(d,m)
        with self.assertRaises((ValueError,TypeError,KeyError)):proof.verify_proof(d,m)
    def test_complete_synthetic_schema_is_parser_only(self):
        d,m=self.fixture();self.assertEqual(proof.verify_proof(d,m)['actual_native_roots'],2)
    def test_wrong_source_is_rejected(self):self.reject(lambda d,m:d.update(source='b'*40))
    def test_failed_actual_client_is_rejected(self):self.reject(lambda d,m:d.update(status='failed'))
    def test_other_owner_is_rejected(self):self.reject(lambda d,m:d['initial'].update(owner=identity(99)))
    def test_another_body_during_hover_is_rejected(self):self.reject(lambda d,m:d['native_bodies'][50].update(body=43))
    def test_no_gravity_during_hover_is_rejected(self):self.reject(lambda d,m:d['native_bodies'][50].update(noGravity=True))
    def test_flight_permission_during_hover_is_rejected(self):self.reject(lambda d,m:d['native_bodies'][50].update(mayFly=True))
    def test_invulnerability_during_hover_is_rejected(self):self.reject(lambda d,m:d['native_bodies'][50].update(invulnerable=True))
    def test_vehicle_cannot_replace_unmounted_input(self):self.reject(lambda d,m:d['native_bodies'][50].update(passenger=True))
    def test_unearned_native_points_are_rejected(self):self.reject(lambda d,m:d['hover_last'].update(points=8))
    def test_root_event_replay_is_rejected(self):self.reject(lambda d,m:d['roots'][1].update(event=d['roots'][0]['event']))
    def test_free_root_is_rejected(self):self.reject(lambda d,m:d['roots'][0].update(paid=0))
    def test_invented_root_bank_is_rejected(self):self.reject(lambda d,m:d['roots'][0].update(bank_after=11000))
    def test_wrong_upkeep_source_is_rejected(self):self.reject(lambda d,m:d['upkeep'][0].update(source=identity(99)))
    def test_no_native_upkeep_is_rejected(self):self.reject(lambda d,m:d.update(upkeep=[]))
    def test_expired_payment_cannot_fund_force(self):self.reject(lambda d,m:d.update(upkeep=d['upkeep'][:1]))
    def test_missing_native_hover_tick_is_rejected(self):self.reject(lambda d,m:d['native_bodies'].pop(50))
    def test_replayed_native_hover_tick_is_rejected(self):self.reject(lambda d,m:d['native_bodies'][50].update(nativeTick=d['native_bodies'][49]['nativeTick']))
    def test_grounded_native_body_is_not_hover(self):self.reject(lambda d,m:d['native_bodies'][50].update(onGround=True))
    def test_changed_source_cannot_inherit_hover(self):self.reject(lambda d,m:d['native_bodies'][50].update(paidSource=identity(99)))
    def test_upward_intent_cannot_impersonate_neutral_hover(self):self.reject(lambda d,m:d['native_bodies'][50]['accepted'].update(jumping=True))
    def test_unbounded_fall_cannot_impersonate_hover(self):self.reject(lambda d,m:d['native_bodies'][50]['position'].update(y=65))
    def test_stale_force_cannot_support_hover(self):self.reject(lambda d,m:d['native_bodies'][50]['force'].update(nativeTick=0))
    def test_ascent_correction_cannot_start_a_settled_hover(self):
        self.reject(lambda d,m:d['hover_first']['force']['desired'].update(y=.18))
    def test_same_bank_cannot_impersonate_paid_hover(self):self.reject(lambda d,m:d['hover_last'].update(mana=d['hover_first']['mana']))
    def test_no_client_frames_is_rejected(self):self.reject(lambda d,m:d.update(client_bodies=[]))
    def test_original_jump_key_must_actually_be_held(self):self.reject(lambda d,m:d['client_bodies'][0].update(original_jump_key_down=False))
    def test_held_key_without_paid_sans_input_ownership_is_rejected(self):self.reject(lambda d,m:d['client_bodies'][0].update(sans_owns_jump_input=False))
    def test_duplicate_vanilla_jump_during_paid_ascent_is_rejected(self):self.reject(lambda d,m:d['client_bodies'][0].update(jumping=True))
    def test_server_ascent_without_original_local_key_is_rejected(self):self.reject(lambda d,m:d['client_bodies'][0].pop('original_jump_key_down'))
    def test_sleeping_client_cannot_qualify_native_hover(self):self.reject(lambda d,m:[c.update(client_tick=1) for c in d['client_bodies']])
    def test_stale_client_clock_is_rejected(self):self.reject(lambda d,m:[c.update(observed_native_tick=1) for c in d['client_bodies']])
    def test_client_nogravity_is_rejected(self):self.reject(lambda d,m:d['client_bodies'][50].update(no_gravity=True))
    def test_client_on_floor_is_rejected(self):self.reject(lambda d,m:d['client_bodies'][50].update(on_ground=True))
    def test_client_position_must_actually_hover(self):self.reject(lambda d,m:d['client_bodies'][50]['position'].update(y=65))
    def test_missing_actual_native_crouch_is_rejected(self):self.reject(lambda d,m:d['descent'].update(crouching=False))
    def test_wheel_hold_cannot_impersonate_tap(self):self.reject(lambda d,m:d['activate_actual_glfw_intent'].update(client_tick=20))
    def test_source_must_actually_retire_on_dismissal(self):self.reject(lambda d,m:d['landed'].update(sources=1))
    def test_logout_must_have_a_new_paid_source(self):self.reject(lambda d,m:d['logout_active'].update(paidSource=d['after_root']['paidSource']))
    def test_reopen_cannot_reuse_old_body(self):self.reject(lambda d,m:d['reopened'].update(body=42))
    def test_reopen_cannot_reuse_old_nonce(self):self.reject(lambda d,m:d.update(reopened_nonce=d['first_nonce']))
    def test_reopen_cannot_inherit_old_source(self):self.reject(lambda d,m:d['reopened'].update(sources=1))
    def test_reopen_cannot_rewrite_raw_skills(self):self.reject(lambda d,m:d['reopened'].update(learned='Unearned,'))
    def test_logout_cannot_save_and_reopen_an_added_root(self):self.reject(lambda d,m:[d[k].update(learned='Unearned,') for k in ('logout_active','reopened')])
    def test_identical_raw_endpoints_with_original_intermediate_removal_are_parser_only(self):
        d,m=self.fixture();a=d['native_serializations'][0]['before'];a['learned']='.'+a['learned'];d['initial']['learned']='.'+d['initial']['learned'];d['landed']['learned']='.'+d['landed']['learned']
        self.assertEqual(proof.verify_proof(d,m)['status'],'passed')
    def test_original_serializer_cannot_be_missing(self):self.reject(lambda d,m:d.update(native_serializations=[]))
    def test_wrong_native_serializer_is_rejected(self):self.reject(lambda d,m:d['native_serializations'][0].update(originalOwner='addon.fake'))
    def test_native_serializer_cannot_grant_mana(self):self.reject(lambda d,m:d['native_serializations'][0]['after'].update(mana=11001))
    def test_native_serializer_cannot_change_original_points(self):self.reject(lambda d,m:[s.update(points=8) for s in (d['native_serializations'][0]['before'],d['native_serializations'][0]['after'])])

class OriginalUtilityLaunchControls(unittest.TestCase):
    def fixture(self):
        marker=dict(source='a'*40,owner=identity(1),visual_variant='levitation',native_development='master')
        argv=['./gradlew','--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true','-PsansRangedClientOwner='+marker['owner'],'-PsansRangedClientVariant=levitation',':runSansRangedClient']
        return marker,argv
    def test_explicit_utility_command_is_parser_only(self):
        m,c=self.fixture();self.assertEqual(keys.client_command(c,m,m['source'],'levitation'),c)
    def test_ordinary_fixture_cannot_supply_master_utility(self):
        m,c=self.fixture();m['native_development']='beginner'
        with self.assertRaises(ValueError):keys.client_command(c,m,m['source'],'levitation')
    def test_other_process_cannot_be_added(self):
        m,c=self.fixture();c.append(':runClient')
        with self.assertRaises(ValueError):keys.client_command(c,m,m['source'],'levitation')
    def test_changed_heap_guard_is_rejected(self):
        m,c=self.fixture();c[3]='-Dorg.gradle.jvmargs=-Xmx16g'
        with self.assertRaises(ValueError):keys.client_command(c,m,m['source'],'levitation')

if __name__=='__main__':unittest.main()
