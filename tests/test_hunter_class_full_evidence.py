"""Synthetic metadata rejection cases only; these are never runtime evidence."""
import copy,json,sys,tempfile,unittest
from pathlib import Path
from uuid import UUID
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import hunter_class_full_evidence as contract
import verify_client_smoke as client

def uid(number):return str(UUID(int=number))
def receipt():
    result={'schema':2,'status':'passed','verification_scope':'full','source_commit':'a'*40,'character_system':contract.MODEL,
        'catalog_sha256':client.CATALOG_SHA,'screenshots':{},'class_admission':{'fire_1':{'owner_uuid':uid(1)}}}
    settings={k:True for k in ('creation_handoff','owner_authorized','owner_packet_apply','save_rejoin_verified',
        'native_class_primary','no_family_assignment','retired_guard_rejected','advancement_stale_rejected','advancement_draft_preserved',
        'advancement_explicit_reload','advancement_resize_preserved')}
    settings.update(character_system=contract.MODEL,base_revision=10,conflict_revision=11,applied_revision=12,saved_revision=13,reconnected_revision=14)
    result['world_settings']=settings
    for name,role in contract.CLASS_BROWSER_FRAMES.items():result['screenshots'][name]={'screen':'hunter_classes','construct_kind':-2,
        'selected_role':role,'widgets_in_bounds':True,'creation_draft':name=='class_creation',
        'native_class':'creation' if name=='class_creation' else 'sololeveling:none','gui_width':640,'gui_height':360}
    for name,(status,revision) in contract.CLASS_OWNER_FRAMES.items():result['screenshots'][name]={'screen':'class_advancements',
        'construct_kind':-2,'widgets_in_bounds':True,'result_status':status,'base_revision':settings[revision],
        'candidate_chance':1002,'creation_draft':False,'apply_enabled':status!='conflict','monarch_mode':'UNIQUE',
        'gui_scale':1 if name.endswith('_wide') else 2,'gui_width':640,'gui_height':360}
    player_job={'setup':'synthetic_earned_state','progression_playthrough':False,'monarch_id':'judgment',
        'native_selection_committed':True,'native_unique_claim':True,'restores_original_native_state':True}
    result['native_hunter_classes']={'native_job_rejoin_fixture':{'qualification':player_job,'actual_world_rejoins':2},
        **{k:True for k in ('all_saved_class_archives_preserved','native_job_and_claim_saved','saved_system_player',
        'no_family_assignment','original_native_state_restored')},'saved_native_job':'judgment','saved_native_vessel':'huntersgates:soul_warden',
        'saved_native_class':'sololeveling:fighter','saved_player_uuid':uid(1)}
    npc_job={'setup':'synthetic_earned_state','progression_playthrough':False,'monarch_id':'judgment','native_career_observed':True,
        'native_unique_claim':True,'restores_original_policy':True,'eligible_hostile_defeat_recorded':False,'saved_retainer_count':0}
    result['npc_combat']={'native_class':'sololeveling:fighter','native_job':'judgment','no_family_assignment':True,
        'fixture_profile_and_claim_removed':True,'native_job_fixture':npc_job}
    result['npc_squad']={'native_class':'sololeveling:support_mage','native_job':'judgment','no_family_assignment':True,
        'fixture_profiles_and_claim_removed':True,'native_job_fixture':copy.deepcopy(npc_job)}
    result['native_class_npc']={'caster_entity_uuid':uid(10),'construct_uuid':uid(11),'replacement_presence_uuid':uid(12),'original_profile_id':uid(13),
        'family':'fire','ability':'fire_1','native_class':'sololeveling:combat_mage','native_job':'','native_job_fixture':{},
        **{k:True for k in ('normal_native_tick','no_family_assignment','actual_world_rejoined','exact_growth_and_native_xp_preserved',
        'exact_cooldowns_and_fatigue_preserved')},'target_health_before':200,'target_health_after':194,'native_fatigue_before':0,
        'native_fatigue_after':10,'native_skill_uses':1}
    result['screenshots']['npc_class_mage']={'actor':'managed_native_class_npc','native_class':'sololeveling:combat_mage',
        'caster_entity_uuid':uid(10),'construct_uuid':uid(11),'source_ability':'fire_1','construct_kind':3,'construct_age':5}
    result['native_tank_guard']={'caster_entity_uuid':uid(20),'target_entity_uuid':uid(21),'effect_uuid':uid(22),
        'family':'barriers','ability':'barriers_2','native_class':'sololeveling:tanker','native_job':'','guard_source':'slr_hunter_ai_block',
        'fixture_rng_seed':4096,**{k:True for k in ('actual_damage_event','guard_event_canceled','normal_native_tick',
        'transient_charge_cleared','save_rejoin_verified','no_family_assignment','retired_guard_denied')},'incoming_damage':12,
        'blocked_damage':12,'guard_health_before':100,'guard_health_after':100,'energy_before':0,'energy_after_guard':0,
        'retired_energy_after_cast':0,'target_health_before':200,'target_health_after':197,'guard_game_tick':20,'cast_game_tick':25,
        'ability_ready_at':125,'global_ready_at':45,'native_fatigue_before':0,'native_fatigue_after':10,'native_skill_uses':1,
        'defense_cooldown_after_guard':26}
    result['screenshots']['npc_tank_bulwark']={'actor':'managed_native_npc','construct_kind':-3,'effect_uuid':uid(22),
        'effect_style':3,'effect_age':4,'effect_lifetime':160,'effect_radius':2}
    return result

class FullClassMetadataTests(unittest.TestCase):
    def test_metadata_contracts_accept_their_complete_synthetic_shape_only(self):
        r=receipt();contract.verify_controls(r,r['screenshots']);contract.verify_job_persistence(r)
        contract.verify_npc_classes(r,r['screenshots']);contract.verify_tank_guard(r,r['screenshots'])
        # No images or complete player inventory are supplied: metadata cannot pass the real full reader.
        with tempfile.TemporaryDirectory() as d:
            Path(d,'result.json').write_text(json.dumps(r))
            with self.assertRaises(ValueError):client.verify(Path(d),'a'*40)
    def test_owner_controls_reject_missing_flags_or_impossible_revision_order(self):
        for key in ('owner_authorized','advancement_stale_rejected','advancement_draft_preserved','advancement_resize_preserved',
                'advancement_explicit_reload','save_rejoin_verified','no_family_assignment'):
            r=receipt();r['world_settings'][key]=False
            with self.subTest(key=key),self.assertRaises(ValueError):contract.verify_controls(r,r['screenshots'])
        r=receipt();r['world_settings']['conflict_revision']=10
        with self.assertRaises(ValueError):contract.verify_controls(r,r['screenshots'])
    def test_preview_conflict_and_resize_frames_cannot_be_substituted(self):
        changes=(('settings_class_mage','native_class','sololeveling:combat_mage'),('class_advancement_conflict','apply_enabled',True),
            ('class_advancement_conflict','base_revision',11),('class_advancement_draft_wide','gui_scale',2),
            ('class_advancement_applied','candidate_chance',1003))
        for name,key,value in changes:
            r=receipt();r['screenshots'][name][key]=value
            with self.subTest(name=name,key=key),self.assertRaises(ValueError):contract.verify_controls(r,r['screenshots'])
    def test_saved_job_requires_both_actual_reopens_exact_archives_and_same_owner(self):
        for key in ('all_saved_class_archives_preserved','native_job_and_claim_saved','original_native_state_restored'):
            r=receipt();r['native_hunter_classes'][key]=False
            with self.subTest(key=key),self.assertRaises(ValueError):contract.verify_job_persistence(r)
        r=receipt();r['native_hunter_classes']['native_job_rejoin_fixture']['actual_world_rejoins']=1
        with self.assertRaises(ValueError):contract.verify_job_persistence(r)
        r=receipt();r['native_hunter_classes']['saved_player_uuid']=uid(2)
        with self.assertRaises(ValueError):contract.verify_job_persistence(r)
    def test_npc_beam_and_healer_class_cannot_replace_actual_earned_job_claims(self):
        for which in ('npc_combat','npc_squad'):
            r=receipt();r[which]['native_job_fixture']['native_unique_claim']=False
            with self.subTest(which=which),self.assertRaises(ValueError):contract.verify_npc_classes(r,r['screenshots'])
        r=receipt();r['npc_squad']['native_class']='sololeveling:combat_mage'
        with self.assertRaises(ValueError):contract.verify_npc_classes(r,r['screenshots'])
    def test_mage_requires_real_damage_fatigue_and_saved_replacement_identity(self):
        for key,value in (('target_health_after',200),('native_fatigue_after',0),('native_skill_uses',True),
                          ('actual_world_rejoined',False),('replacement_presence_uuid',uid(10))):
            r=receipt();r['native_class_npc'][key]=value
            with self.subTest(key=key),self.assertRaises(ValueError):contract.verify_npc_classes(r,r['screenshots'])
        r=receipt();r['screenshots']['npc_class_mage']['construct_uuid']=uid(99)
        with self.assertRaises(ValueError):contract.verify_npc_classes(r,r['screenshots'])
    def test_tank_guard_never_revives_retired_charge_and_bulwark_must_pay_once(self):
        for key,value in (('energy_after_guard',6),('retired_guard_denied',False),('native_fatigue_after',0),
                          ('native_skill_uses',2),('global_ready_at',25),('save_rejoin_verified',False)):
            r=receipt();r['native_tank_guard'][key]=value
            with self.subTest(key=key),self.assertRaises(ValueError):contract.verify_tank_guard(r,r['screenshots'])
    def test_tank_frame_requires_exact_live_dome_and_original_capture_window(self):
        for key,value in (('effect_uuid',uid(99)),('effect_style',1),('effect_age',9),('effect_lifetime',18),('effect_radius',6)):
            r=receipt();r['screenshots']['npc_tank_bulwark'][key]=value
            with self.subTest(key=key),self.assertRaises(ValueError):contract.verify_tank_guard(r,r['screenshots'])
    def test_current_checked_in_class_catalogue_rejects_historical_schema(self):
        self.assertEqual(client.CATALOG.get('character_system'),contract.MODEL)
        r=receipt();r['schema']=1
        with tempfile.TemporaryDirectory() as d:
            Path(d,'result.json').write_text(json.dumps(r))
            with self.assertRaisesRegex(ValueError,'current source'):client.verify(Path(d),'a'*40)
if __name__=='__main__':unittest.main()
