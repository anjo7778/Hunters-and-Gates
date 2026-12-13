"""Synthetic verifier controls only; these never create native qualification."""
from pathlib import Path
from copy import deepcopy
import hashlib,importlib.util,json,math,sys,tempfile,unittest

TOOLS=Path(__file__).resolve().parents[1]/'tools'
sys.path.insert(0,str(TOOLS))
import run_sans_native_journey as gate

class SansNativeJourneyEvidenceTests(unittest.TestCase):
    def setUp(self):
        temporary=Path.cwd()/'work';temporary.mkdir(exist_ok=True)
        self.temp=tempfile.TemporaryDirectory(dir=temporary);self.addCleanup(self.temp.cleanup);self.output=Path(self.temp.name).resolve()
        self.owner='ce45d197-8531-4895-92ef-8155d541464b';self.source='a'*40
        self.host={'status':'passed','source':self.source,'run':'a9681f73-1270-41e5-a4c6-af49234bf2da','processes':[],'development':'beginner'};self.rows={}
        original=b'synthetic historical archive';archive=hashlib.sha256(original).hexdigest()
        path=self.output/'native-world/data'/('huntersgates_sans_legacy_'+self.owner+'.dat');path.parent.mkdir(parents=True);path.write_bytes(original)
        for i,stage in enumerate(gate.STAGES):
            player=self.output/'player-files'/stage/(self.owner+'.dat');player.parent.mkdir(parents=True);player.write_bytes(('synthetic-player-'+stage).encode())
            row={'seed_original_periodic_learning_settled':True,'seed_original_learning_native_ticks':40,'native_connection_registered':True,'native_connection_current_listener':True,'native_actual_player_ticks':40,'native_source_arena_real_enclosure':True,'native_source_arena_feet_y':64,'schema':1,'status':'passed','stage':stage,'source':self.source,'run':self.host['run'],'owner':self.owner,
                 'pid':i+1,'process_started':f'2026-12-10T20:00:0{i}Z','world':str(self.output/'native-world'),'learned':'original-native-skill',
                 'native_paid_aim':{'source':'gaster_blaster','gesture':'AIM','event':f'722c1372-71ba-449e-932a-1300b5fe45a{i}','native_tick':15,'generation':1},
                 'native_paid_bone_pose':{'source':'bone_barrage','gesture':'FAN','event':f'9be185f7-031f-4f69-ba4b-1300b5fe45a{i}','native_tick':70,'generation':2},
                 'initial_ready_tick':12,'replacement_ready_tick':90,'archive_sha256':archive,'paid_native_mana':20,'paid_native_debit':20,
                 'native_cooldown_at_commit':40,'paid_damage_facts':1,'actual_health_lost':12,'earliest_damage_after_native_ticks':8,
                 'settings_only_native_wheel':True,'settings_revision_before':0,'settings_revision_after':1,
                 'controls_session':str(__import__('uuid').UUID(int=i+1)),
                 'gaster_retained_preparation_only':True,'gaster_retained_points':1,'gaster_retained_next_volley_price':39,'gaster_retained_maintenance_price':20,
                 'gaster_persistent_paused_native_idle_frame':True,'gaster_persistent_actual_dismiss_input':True,'gaster_persistent_low_mp_retired_without_payment':True,'gaster_persistent_low_mp_fixture_native_debit':200,'gaster_persistent_low_mp_bank':159,'gaster_persistent_low_mp_protected_reserve':160,
                 'gaster_persistent_shared_upkeep_forecast_only':True,'gaster_persistent_forecast_due_second':20,'gaster_persistent_native_recovery_wait_ticks':1,
                 'gaster_persistent_entry_price':39,'gaster_persistent_upkeep_debit':80,'gaster_persistent_firing_debit':78,'gaster_persistent_actual_debit':197,
                 'gaster_persistent_continued_native_hits':2,'gaster_persistent_elapsed_native_ticks':95,'gaster_persistent_min_charge_ticks':8,'gaster_persistent_requested_mode':'STATION',
                 'gaster_persistent_pause_paid_finish_only':True,'gaster_persistent_manual_mode_and_paid_recall':True,'gaster_persistent_one_root_receipt':True,
                 'gaster_persistent_shared_capacity_retained':True,'gaster_persistent_exact_cleanup':True,'gaster_persistent_no_free_resurrection':True,
                 'bone_naturally_stationary_ticks_before_cast':8,'bone_natural_settling_ticks':8,'bone_natural_setup_no_motion_or_payment':True,
                 'bone_preparation_only':True,'bone_preparation_native_price':10,'bone_preparation_points':4,
                 'bone_paid_native_mana':12,'bone_paid_native_debit':12,'bone_paid_damage_facts':1,'bone_actual_health_lost':6,
                 'bone_earliest_damage_after_native_ticks':18,'bone_source_expired_and_capacity_released':True,'bone_input_replay_rejected':True,
                 'development':'beginner','controlled_mastery_fixture':True,
                 'qualification_path':'post_job_migration','controlled_native_job_fixture':True,'native_job_setup':'synthetic_prerequisites_native_selector','native_job_identity':'huntersgates:soul_warden','native_job_custody':True,
                 'gravity_paid_native_mana':20,'gravity_paid_native_debit':20,'gravity_actual_body_displacement':1.2,'gravity_first_motion_after_native_ticks':7,
                 'gravity_source_and_control_released':True,'gravity_input_replay_rejected':True,'gravity_original_ai_and_flags_preserved':True,
                 'prison_paid_native_mana':100,'prison_paid_native_debit':100,'prison_native_counter_hit':True,
                 'prison_source_control_capacity_released':True,'prison_blocked_muzzle_rejected_without_payment':True,'prison_living_death_events':0,'prison_core_native_health_before':60,
                 'shortcut_paid_native_mana':20,'shortcut_paid_native_debit':20,'shortcut_actual_displacement':3,'shortcut_observer_saw_pre_movement_position':True,
                 'shortcut_source_and_capacity_released':True,'shortcut_original_world_preserved':True,'shortcut_input_replay_rejected':True,
                 'evasion_preparation_only':True,'evasion_preparation_native_price':20,'evasion_preparation_kind':'STEP','evasion_retired_projectile_invalidates_snapshot':True,
                 'evasion_paid_native_mana':20,'evasion_paid_native_debit':20,'evasion_actual_displacement':1.25,'evasion_native_recovery_ticks':20,
                 'evasion_observer_saw_pre_movement_position':True,'evasion_real_arrow_passed_old_body':True,'evasion_source_and_capacity_released':True,
                 'evasion_disabled_real_arrow_health_lost':2,'evasion_disabled_no_free_defense_or_payment':True,
                 'evasion_native_walking_input_displacement':.2,'evasion_native_walking_direction_preserved':True,'evasion_changed_world_geometry_veto_without_effect':True,
                 'evasion_original_learned_root':'sans_emergency_shortcut','evasion_original_alias_clock_preserved':True,
                 'manual_evasion_paid_native_mana':20,'manual_evasion_paid_native_debit':20,'manual_evasion_actual_displacement':1.25,
                 'manual_evasion_real_arrow_missed':True,'manual_evasion_automatic_disabled':True,'manual_evasion_source_capacity_released':True,'manual_evasion_input_replay_rejected':True}
            row.update(manual_settings_original_lease_without_cast=True,manual_settings_replay_and_unknown_rejected=True,manual_settings_exact_choices_restored=True,manual_settings_native_menu_uses_current_session=True,replacement_controls_fresh_nonce_before_settings=True)
            self.rows[stage]=row;self.host['processes'].append({'stage':stage,'pid':i+1,'exit_code':0,'timed_out':False,'native_player_sha256':gate.digest(player)})
        self.save()
    def save(self):
        for stage,row in self.rows.items():gate.write(self.output/(stage+'-result.json'),row)
    def test_native_job_identity_cannot_be_replaced_by_a_family(self):self.rows['adopted']['native_job_identity']='sans';self.rejected()
    def test_native_claim_custody_must_persist_after_actual_reopen(self):self.rows['reopened']['native_job_custody']=False;self.rejected()
    def test_synthetic_native_job_prerequisites_cannot_be_presented_as_earned(self):self.rows['seed']['controlled_native_job_fixture']=False;self.rejected()
    def test_source_scene_needs_its_real_enclosed_physical_arena(self):self.rows['reopened']['native_source_arena_real_enclosure']=False;self.rejected()
    def test_manual_settings_need_actual_native_lease_and_no_cast(self):self.rows['adopted']['manual_settings_original_lease_without_cast']=False;self.rejected()
    def test_manual_settings_cannot_drop_unknown_field_or_replay_checks(self):self.rows['reopened']['manual_settings_replay_and_unknown_rejected']=False;self.rejected()
    def test_manual_settings_cannot_silently_reset_other_choices(self):self.rows['adopted']['manual_settings_exact_choices_restored']=False;self.rejected()
    def test_adopted_menu_cannot_use_retired_legacy_controls(self):self.rows['reopened']['manual_settings_native_menu_uses_current_session']=False;self.rejected()
    def test_new_body_custody_cannot_replace_fresh_controls_nonce(self):self.rows['reopened']['replacement_controls_fresh_nonce_before_settings']=False;self.rejected()
    def test_advanced_stationary_bone_fixture_must_naturally_settle(self):self.advanced();self.rows['reopened']['bone_naturally_stationary_ticks_before_cast']=0;self.rejected()
    def test_beginner_stationary_bone_fixture_must_naturally_settle(self):self.rows['adopted']['bone_naturally_stationary_ticks_before_cast']=0;self.rejected()
    def test_low_mp_source_must_retire_without_payment_or_free_work(self):self.rows['reopened']['gaster_persistent_low_mp_retired_without_payment']=False;self.rejected()
    def test_nominal_low_mp_flag_cannot_substitute_for_actual_low_native_bank(self):self.rows['reopened']['gaster_persistent_low_mp_bank']=160;self.rejected()
    def test_other_workloads_must_protect_actual_source_upkeep(self):self.rows['adopted']['gaster_persistent_shared_upkeep_forecast_only']=False;self.rejected()
    def test_retained_preparation_is_required(self):self.rows['adopted']['gaster_retained_preparation_only']=False;self.rejected()
    def test_entry_debit_cannot_substitute_for_continuing_firing(self):self.rows['adopted']['gaster_persistent_firing_debit']=0;self.rejected()
    def test_ongoing_upkeep_cannot_be_free(self):self.rows['reopened']['gaster_persistent_upkeep_debit']=0;self.rejected()
    def test_each_sustained_charge_needs_native_elapsed_ticks(self):self.rows['adopted']['gaster_persistent_min_charge_ticks']=7;self.rejected()
    def test_sustained_real_damage_beyond_entry_is_required(self):self.rows['reopened']['gaster_persistent_continued_native_hits']=0;self.rejected()
    def test_manual_persistent_choice_cannot_silently_change(self):self.rows['adopted']['gaster_persistent_requested_mode']='FOLLOW';self.rejected()
    def test_sustained_source_cannot_resurrect_after_dismissal(self):self.rows['reopened']['gaster_persistent_no_free_resurrection']=False;self.rejected()
    def test_paid_evasion_requires_actual_native_debit(self):self.rows['adopted']['evasion_paid_native_debit']=0;self.rejected()
    def test_predicted_route_is_not_actual_evasion(self):self.rows['adopted']['evasion_actual_displacement']=0;self.rejected()
    def test_actual_projectile_miss_and_negative_hit_are_required(self):self.rows['reopened']['evasion_disabled_real_arrow_health_lost']=0;self.rejected()
    def test_actual_native_evasion_source_must_release(self):self.rows['reopened']['evasion_source_and_capacity_released']=False;self.rejected()
    def test_native_walking_packet_must_actually_move_the_original_body(self):self.rows['adopted']['evasion_native_walking_input_displacement']=0;self.rejected()
    def test_paid_evasion_must_not_reverse_native_walking_input(self):self.rows['reopened']['evasion_native_walking_direction_preserved']=False;self.rejected()
    def test_native_manual_key_requires_an_actual_matching_debit(self):self.rows['adopted']['manual_evasion_paid_native_debit']=0;self.rejected()
    def test_legacy_alias_requires_preserved_native_group_clock(self):self.rows['reopened']['evasion_original_alias_clock_preserved']=False;self.rejected()
    def test_manual_key_must_work_with_auto_disabled_and_reject_replay(self):self.rows['adopted']['manual_evasion_input_replay_rejected']=False;self.rejected()
    def test_unchanged_identity_cannot_bypass_changed_native_world_geometry(self):self.rows['reopened']['evasion_changed_world_geometry_veto_without_effect']=False;self.rejected()
    def rejected(self):
        self.save()
        with self.assertRaises((ValueError,KeyError)):gate.verify_results(self.output,self.host)
    def test_complete_synthetic_control_only(self):self.assertEqual(gate.verify_results(self.output,self.host)['distinct_native_processes'],3)
    def test_failed_or_timed_out_native_process_cannot_pass(self):
        self.host['processes'][1]['timed_out']=True;self.rejected()
    def test_reordered_processes_cannot_pass(self):self.host['processes'].reverse();self.rejected()
    def test_different_source_cannot_pass(self):self.rows['reopened']['source']='b'*40;self.rejected()
    def test_same_jvm_cannot_be_called_a_restart(self):
        for stage in gate.STAGES:self.rows[stage].update(pid=1,process_started='2026-12-10T20:00:00Z')
        for p in self.host['processes']:p['pid']=1
        self.rejected()
    def test_ready_metadata_without_actual_new_body_proof_cannot_pass(self):
        self.rows['reopened']['replacement_ready_tick']=self.rows['reopened']['initial_ready_tick'];self.rejected()
    def test_unpaid_or_early_effect_cannot_pass(self):
        self.rows['adopted']['earliest_damage_after_native_ticks']=7;self.rejected()
    def test_debit_must_equal_the_native_receipt(self):self.rows['adopted']['paid_native_debit']=19;self.rejected()
    def test_settings_wheel_must_have_its_own_native_revision(self):self.rows['adopted']['settings_revision_after']=0;self.rejected()
    def test_native_control_session_must_rotate_after_reopen(self):self.rows['reopened']['controls_session']=self.rows['adopted']['controls_session'];self.rejected()
    def test_bone_preparation_without_actual_pricing_cannot_pass(self):self.rows['adopted']['bone_preparation_native_price']=0;self.rejected()
    def test_paid_controller_without_a_pose_is_insufficient(self):
        del self.rows['adopted']['native_paid_aim'];self.rejected()
    def test_bone_cannot_present_the_blaster_gesture(self):
        self.rows['reopened']['native_paid_bone_pose']['gesture']='AIM';self.rejected()
    def test_reopen_cannot_reuse_paid_pose_identity(self):
        self.rows['reopened']['native_paid_aim']['event']=self.rows['adopted']['native_paid_aim']['event'];self.rejected()
    def test_same_tick_cannot_cover_two_separate_full_casts(self):
        self.rows['adopted']['native_paid_bone_pose']['native_tick']=15;self.rejected()
    def test_pose_generation_cannot_be_a_boolean(self):
        self.rows['adopted']['native_paid_aim']['generation']=True;self.rejected()
    def test_bone_payment_cannot_be_inferred_from_preparation(self):self.rows['adopted']['bone_paid_native_mana']=0;self.rejected()
    def test_bone_debit_must_match_its_actual_native_receipt(self):self.rows['reopened']['bone_paid_native_debit']=13;self.rejected()
    def test_bone_geometry_alone_is_not_actual_native_damage(self):self.rows['adopted']['bone_paid_damage_facts']=0;self.rejected()
    def test_bone_source_must_release_capacity_and_reject_replay(self):self.rows['adopted']['bone_input_replay_rejected']=False;self.rejected()
    def advanced(self):
        self.host['development']='advanced'
        for row in self.rows.values():row['gaster_persistent_requested_mode']='PURSUE'
        for row in self.rows.values():row.update(development='advanced',controlled_mastery_fixture=True,evasion_original_learned_root='sans_instinctive_dodge')
    def test_advanced_synthetic_control_does_not_claim_earned_mastery(self):
        self.advanced();self.save();self.assertEqual(gate.verify_results(self.output,self.host)['distinct_native_processes'],3)
    def test_gravity_velocity_without_actual_native_displacement_cannot_pass(self):self.advanced();self.rows['adopted']['gravity_actual_body_displacement']=0;self.rejected()
    def test_gravity_payment_must_match_actual_native_debit(self):self.advanced();self.rows['adopted']['gravity_paid_native_debit']=19;self.rejected()
    def test_gravity_cannot_change_original_ai_or_native_gravity_flags(self):self.advanced();self.rows['reopened']['gravity_original_ai_and_flags_preserved']=False;self.rejected()
    def test_development_fixture_cannot_change_after_reopen(self):self.rows['reopened']['controlled_mastery_fixture']=False;self.rejected()
    def test_prison_core_visibility_alone_is_not_native_counterplay(self):self.advanced();self.rows['adopted']['prison_native_counter_hit']=False;self.rejected()
    def test_prison_break_must_release_its_original_control_and_capacity(self):self.advanced();self.rows['reopened']['prison_source_control_capacity_released']=False;self.rejected()
    def test_prison_cannot_be_an_xp_farming_mob_death(self):self.advanced();self.rows['adopted']['prison_living_death_events']=1;self.rejected()
    def test_prison_break_cannot_refund_its_actual_native_debit(self):self.advanced();self.rows['adopted']['prison_paid_native_debit']=99;self.rejected()
    def test_prison_positive_counterplay_does_not_replace_solid_muzzle_rejection(self):self.advanced();self.rows['adopted']['prison_blocked_muzzle_rejected_without_payment']=False;self.rejected()
    def test_shortcut_pose_change_without_native_debit_cannot_pass(self):self.rows['adopted']['shortcut_paid_native_debit']=0;self.rejected()
    def test_shortcut_cannot_move_before_original_native_commit_observers(self):self.rows['adopted']['shortcut_observer_saw_pre_movement_position']=False;self.rejected()
    def test_shortcut_cannot_switch_world_or_keep_a_source(self):self.rows['reopened']['shortcut_original_world_preserved']=False;self.rejected()
    def test_evasion_geometry_alone_does_not_prove_actual_native_preparation(self):self.rows['adopted']['evasion_preparation_native_price']=0;self.rejected()
    def test_retired_projectile_cannot_retain_an_evasion_snapshot(self):self.rows['reopened']['evasion_retired_projectile_invalidates_snapshot']=False;self.rejected()
    def test_native_learned_history_cannot_change(self):self.rows['reopened']['learned']='substituted-native-skill';self.rejected()
    def test_changed_native_player_file_cannot_pass(self):
        (self.output/'player-files/reopened'/(self.owner+'.dat')).write_bytes(b'changed');self.rejected()
    def test_changed_original_archive_cannot_pass(self):
        (self.output/'native-world/data'/('huntersgates_sans_legacy_'+self.owner+'.dat')).write_bytes(b'changed');self.rejected()




class SansNativeLifecycleEvidenceTests(unittest.TestCase):
    """Synthetic rejection controls only; never create native lifecycle proof."""
    def setUp(self):
        self.base=SansNativeJourneyEvidenceTests('test_complete_synthetic_control_only');self.base.setUp();self.addCleanup(self.base.doCleanups)
        self.base.advanced();self.output=self.base.output;self.host=self.base.host;self.rows=self.base.rows;self.host['scenario']='lifecycle'
        for i,(stage,row,process) in enumerate(zip(gate.STAGES,self.rows.values(),self.host['processes'])):
            log=self.output/(stage+'-console.log');log.write_bytes(('synthetic-lifecycle-'+stage).encode());process['log_sha256']=gate.digest(log)
            row.update(qualification_scenario='lifecycle',gaster_lifecycle_native_entry_price=116,gaster_lifecycle_entry_native_debit=116,
                gaster_lifecycle_native_cooldown_at_entry=240,gaster_lifecycle_no_source_before_entry=True,
                gaster_lifecycle_source=str(__import__('uuid').UUID(int=20+i)),gaster_lifecycle_last_live_elapsed_native_ticks=1023,
                gaster_lifecycle_last_live_source_age=1023,gaster_lifecycle_expired_elapsed_native_ticks=1024,
                gaster_lifecycle_upkeep_payments=51,gaster_lifecycle_actual_upkeep_mana=3060,gaster_lifecycle_paid_charge_hits=1,
                gaster_lifecycle_exact_finite_expiry=True,gaster_lifecycle_no_post_expiry_debits=True,
                gaster_lifecycle_death_elapsed_native_ticks=1,gaster_lifecycle_death_during_paid_charge=True,
                gaster_lifecycle_old_session_cannot_recast=True,gaster_lifecycle_actual_death_source_cleanup=True,
                gaster_lifecycle_new_body_fresh_custody=True,gaster_lifecycle_unfinished_charge_revoked=True)
        self.base.save()
    def rejected(self):
        self.base.save()
        with self.assertRaises((ValueError,KeyError)):gate.verify_results(self.output,self.host)
    def test_complete_synthetic_lifecycle_is_only_a_verifier_control(self):self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'lifecycle')
    def test_lifecycle_cannot_replace_combat_evidence(self):self.host['scenario']='combat';self.rejected()
    def test_wrong_native_entry_debit_cannot_qualify_a_lifetime(self):self.rows['adopted']['gaster_lifecycle_entry_native_debit']=0;self.rejected()
    def test_early_source_loss_cannot_qualify_finite_lifetime(self):self.rows['adopted']['gaster_lifecycle_last_live_elapsed_native_ticks']=200;self.rejected()
    def test_unbounded_lifetime_cannot_qualify_expiry(self):self.rows['adopted']['gaster_lifecycle_expired_elapsed_native_ticks']=1100;self.rejected()
    def test_upkeep_count_cannot_omit_actual_paid_cycles(self):self.rows['adopted']['gaster_lifecycle_upkeep_payments']=50;self.rejected()
    def test_an_inert_paid_shell_is_not_a_real_gaster_charge(self):self.rows['adopted']['gaster_lifecycle_paid_charge_hits']=0;self.rejected()
    def test_saved_source_cannot_resurrect_across_original_world_reopen(self):self.rows['reopened']['gaster_lifecycle_source']=self.rows['adopted']['gaster_lifecycle_source'];self.rejected()
    def test_death_must_revoke_the_original_unfinished_paid_charge(self):self.rows['reopened']['gaster_lifecycle_unfinished_charge_revoked']=False;self.rejected()
    def test_death_after_a_completed_charge_is_not_interruption_proof(self):self.rows['reopened']['gaster_lifecycle_death_elapsed_native_ticks']=8;self.rejected()
    def test_new_body_must_repeat_original_disk_custody(self):self.rows['reopened']['gaster_lifecycle_new_body_fresh_custody']=False;self.rejected()



class SansNativeGravityEvidenceTests(unittest.TestCase):
    """Synthetic gravity evidence controls; no native effects or qualification."""
    def setUp(self):
        self.base=SansNativeJourneyEvidenceTests('test_complete_synthetic_control_only');self.base.setUp();self.addCleanup(self.base.doCleanups)
        self.base.advanced();self.output=self.base.output;self.host=self.base.host;self.rows=self.base.rows;self.host['scenario']='gravity'
        for stage,row,process in zip(gate.STAGES,self.rows.values(),self.host['processes']):
            log=self.output/(stage+'-console.log');log.write_bytes(('synthetic-gravity-'+stage).encode());process['log_sha256']=gate.digest(log)
            actions=[]
            for i,action in enumerate(('WELL','CRUSH','REPULSION','GRIP')):
                actions.append({'action':action,'native_entry_price':47,'native_debit':47,'original_target':str(__import__('uuid').UUID(int=60+i)),
                    'first_motion_after_native_ticks':7,'actual_displacement':1.2,'samples':[{'synthetic_control_only':True}],
                    'original_flags_preserved':True,'source_control_capacity_released':True,'native_input_replay_rejected':True,
                    'actual_health_lost':12,'paid_native_damage_facts':1,'actual_lift_and_slam_before_damage':True,'peak_lift':1.3,
                    'directional_displacement':1.2,'no_hidden_damage':True})
            row.update(qualification_scenario='gravity',native_gravity_full_resistance_rejected_without_payment=True,native_gravity_all_four_actions=True,native_gravity_actions=actions)
        self.base.save()
    def rejected(self):
        self.base.save()
        with self.assertRaises((ValueError,KeyError)):gate.verify_results(self.output,self.host)
    def test_complete_synthetic_gravity_is_only_a_verifier_control(self):self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'gravity')
    def test_actual_full_native_resistance_must_reject_without_payment(self):self.rows['reopened']['native_gravity_full_resistance_rejected_without_payment']=False;self.rejected()
    def test_gravity_cannot_replace_combat(self):self.host['scenario']='combat';self.rejected()
    def test_missing_deliberate_action_cannot_pass(self):self.rows['adopted']['native_gravity_actions'].pop();self.rejected()
    def test_each_action_needs_real_native_debit(self):self.rows['reopened']['native_gravity_actions'][2]['native_debit']=0;self.rejected()
    def test_predicted_force_is_not_actual_body_translation(self):self.rows['adopted']['native_gravity_actions'][3]['actual_displacement']=0;self.rejected()
    def test_charge_cannot_be_skipped_for_gravity(self):self.rows['reopened']['native_gravity_actions'][0]['first_motion_after_native_ticks']=5;self.rejected()
    def test_crush_needs_real_lift_and_slam(self):self.rows['adopted']['native_gravity_actions'][1]['actual_lift_and_slam_before_damage']=False;self.rejected()
    def test_crush_needs_original_paid_native_damage_fact(self):self.rows['reopened']['native_gravity_actions'][1]['paid_native_damage_facts']=0;self.rejected()
    def test_force_must_honor_deliberate_direction(self):self.rows['adopted']['native_gravity_actions'][3]['directional_displacement']=0;self.rejected()
    def test_gravity_cannot_install_hidden_damage(self):self.rows['reopened']['native_gravity_actions'][2]['no_hidden_damage']=False;self.rejected()
    def test_all_source_control_and_shared_capacity_must_release(self):self.rows['adopted']['native_gravity_actions'][0]['source_control_capacity_released']=False;self.rejected()

class SansNativeLearningEvidenceTests(unittest.TestCase):
    """Synthetic rejection controls only, never native learning evidence."""
    def setUp(self):
        self.base=SansNativeJourneyEvidenceTests('test_complete_synthetic_control_only');self.base.setUp();self.addCleanup(self.base.doCleanups)
        self.output=self.base.output;self.host=self.base.host;self.rows=self.base.rows;self.host['scenario']='learning'
        original='.Bone Barrage,Hunter Shortcut,Gaster Blaster,';complete=original+'Hunter Soul Grip,Hunter Emergency Shortcut,'
        for stage,row,process in zip(gate.STAGES,self.rows.values(),self.host['processes']):
            log=self.output/(stage+'-console.log');log.write_bytes(('synthetic-learning-'+stage).encode());process['log_sha256']=gate.digest(log)
            row.update(qualification_scenario='learning',learning_before=complete if stage=='reopened' else original,learning_after=original if stage=='seed' else complete,
                       learning_seed_uses_original_owner_only=True,learning_original_periodic_owner=True,learning_original_skills_preserved=True,
                       learning_only_five_consolidated_roots=True,learning_baseline_usable_before_job=True,learning_native_job_still_locked=True,
                       learning_actual_skill_points=7,learning_actual_level=10,learning_elapsed_native_ticks=20,
                       learning_native_denial='Complete the native Job Change quest, level and points requirements before entering.')
        self.base.save()
    def rejected(self):
        self.base.save()
        with self.assertRaises((ValueError,KeyError)):gate.verify_results(self.output,self.host)
    def test_historical_standalone_learning_control_cannot_qualify_current_native_classes(self):self.rejected()
    def test_learning_cannot_replace_original_combat_evidence(self):self.host['scenario']='combat';self.rejected()
    def test_seed_cannot_pregrant_the_missing_roots(self):self.rows['seed']['learning_after']+='Hunter Soul Grip,';self.rejected()
    def test_only_original_periodic_owner_can_supply_missing_roots(self):self.rows['adopted']['learning_original_periodic_owner']=False;self.rejected()
    def test_learning_cannot_issue_a_native_job(self):self.rows['adopted']['learning_native_job_still_locked']=False;self.rejected()
    def test_native_points_must_stay_owned(self):self.rows['reopened']['learning_actual_skill_points']=8;self.rejected()
    def test_learning_requires_all_five_usable_baseline_roots(self):self.rows['adopted']['learning_after']=self.rows['adopted']['learning_before'];self.rejected()
    def test_retired_aliases_are_not_new_baseline_skills(self):self.rows['adopted']['learning_after']+='Hunter Colossus,';self.rejected()
    def test_new_learning_must_survive_original_reopen(self):self.rows['reopened']['learning_before']=self.rows['adopted']['learning_before'];self.rejected()
    def test_mastery_fixture_cannot_replace_normal_learning(self):self.rows['adopted']['controlled_mastery_fixture']=True;self.rejected()
    def test_native_player_list_membership_is_not_an_original_network_tick(self):self.rows['adopted']['native_connection_registered']=False;self.rejected()
    def test_registered_connection_must_tick_the_actual_native_player(self):self.rows['reopened']['native_actual_player_ticks']=0;self.rejected()
    def test_native_learning_requires_exact_original_player_bytes(self):
        p=self.output/'player-files'/'adopted'/(self.rows['adopted']['owner']+'.dat');p.write_bytes(b'substituted');self.rejected()

class SansPostJobLearningEvidenceTests(unittest.TestCase):
    """Current controlled native-class proof retains every unrelated skill."""
    def setUp(self):
        self.base=SansNativeJourneyEvidenceTests('test_complete_synthetic_control_only');self.base.setUp();self.addCleanup(self.base.doCleanups)
        self.output=self.base.output;self.host=self.base.host;self.rows=self.base.rows;self.host['scenario']='post-job-learning'
        original='.Bone Barrage,Hunter Shortcut,Gaster Blaster,Existing Fighter Technique,'
        complete=original+'Hunter Soul Grip,Hunter Emergency Shortcut,Soul Levitation,Awakened Eye of Judgment,Sovereign Break-Free,'
        for stage,row,process in zip(gate.STAGES,self.rows.values(),self.host['processes']):
            log=self.output/(stage+'-console.log');log.write_bytes(('synthetic-current-learning-'+stage).encode());process['log_sha256']=gate.digest(log)
            row.update(qualification_scenario='post-job-learning',learning_before=complete if stage=='reopened' else original,
                       learning_after=original if stage=='seed' else complete,learning_seed_uses_original_owner_only=True,
                       learning_original_periodic_owner=True,learning_original_skills_preserved=True,learning_only_consolidated_additions=True,
                       learning_baseline_usable_after_job=True,learning_native_job_retained=True,learning_no_trial_or_authority_grant=True,
                       learning_flight_root='sans_soul_levitation',learning_flight_name='Soul Levitation',
                       learning_flight_completed_native_job=True,learning_flight_original_periodic_owner=True,
                       learning_utility_roots=deepcopy(gate.COMPLETED_JOB_UTILITIES),
                       learning_utilities_completed_native_job=True,learning_utilities_original_periodic_owner=True,
                       learning_actual_skill_points=7,learning_actual_level=40,learning_elapsed_native_ticks=20)
        self.base.save()
    def rejected(self):
        self.base.save()
        with self.assertRaises((ValueError,KeyError)):gate.verify_results(self.output,self.host)
    def test_complete_synthetic_current_path_is_only_a_verifier_control(self):self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'post-job-learning')
    def test_cannot_erase_existing_class_skill(self):self.rows['adopted']['learning_after']=self.rows['adopted']['learning_after'].replace('Existing Fighter Technique,','');self.rejected()
    def test_cannot_learn_retired_alias(self):self.rows['adopted']['learning_after']+='Hunter Colossus,';self.rejected()
    def test_seed_cannot_pregrant_missing_root(self):self.rows['seed']['learning_after']+='Hunter Soul Grip,';self.rejected()
    def test_seed_must_record_the_settled_original_learning_cadence(self):self.rows['seed']['seed_original_learning_native_ticks']=1;self.rejected()
    def test_seed_cannot_report_the_prelogin_list_as_migration_input(self):self.rows['seed']['learning_before']=self.rows['seed']['learning_after']='.Hunter Sans Authority,';self.rejected()
    def test_reopen_must_retain_actual_new_learning(self):self.rows['reopened']['learning_before']=self.rows['seed']['learning_after'];self.rejected()
    def test_native_job_claim_must_remain_authorized(self):self.rows['reopened']['native_job_custody']=False;self.rejected()
    def test_learning_is_not_first_job_acquisition(self):self.rows['adopted']['learning_native_job_retained']=False;self.rejected()
    def test_learning_cannot_grant_authority(self):self.rows['adopted']['learning_no_trial_or_authority_grant']=False;self.rejected()
    def test_original_periodic_owner_must_do_the_learning(self):self.rows['adopted']['learning_original_periodic_owner']=False;self.rejected()
    def test_unchanged_native_level_and_points(self):self.rows['reopened']['learning_actual_skill_points']=8;self.rejected()
    def test_learning_cannot_seed_the_new_completed_job_flight_name(self):
        self.rows['seed']['learning_before']+='Soul Levitation,';self.rows['seed']['learning_after']+='Soul Levitation,';self.rejected()
    def test_historical_payment_fixture_is_not_periodic_flight_learning(self):self.rows['seed']['controlled_historical_flight_name']=True;self.rejected()
    def test_canonical_flight_requires_actual_completed_native_job(self):self.rows['adopted']['learning_flight_completed_native_job']=False;self.rejected()
    def test_flight_addition_requires_original_periodic_learning(self):self.rows['reopened']['learning_flight_original_periodic_owner']=False;self.rejected()
    def test_a_different_root_cannot_substitute_for_canonical_flight(self):self.rows['adopted']['learning_flight_root']='sans_colossus';self.rejected()
    def test_completed_job_flight_does_not_allow_an_unearned_later_root(self):self.rows['adopted']['learning_after']+='Final Verdict,';self.rejected()
    def test_learning_cannot_seed_completed_job_utility_names(self):
        self.rows['seed']['learning_before']+='Awakened Eye of Judgment,';self.rows['seed']['learning_after']+='Awakened Eye of Judgment,';self.rejected()
    def test_historical_utility_names_do_not_prove_periodic_learning(self):self.rows['seed']['controlled_historical_utility_names']=True;self.rejected()
    def test_utility_learning_requires_the_completed_native_job(self):self.rows['adopted']['learning_utilities_completed_native_job']=False;self.rejected()
    def test_utility_learning_requires_its_original_periodic_owner(self):self.rows['reopened']['learning_utilities_original_periodic_owner']=False;self.rejected()
    def test_utility_learning_requires_both_exact_canonical_roots(self):self.rows['adopted']['learning_utility_roots'].pop('sans_awakened_eye');self.rejected()
    def test_utility_learning_must_actually_add_the_second_root(self):
        self.rows['adopted']['learning_after']=self.rows['adopted']['learning_after'].replace('Sovereign Break-Free,','');self.rejected()
    def test_unknown_original_archive_bytes_fail_closed(self):
        (self.output/'native-world/data'/('huntersgates_sans_legacy_'+self.rows['seed']['owner']+'.dat')).write_bytes(b'changed');self.rejected()

class SansOriginalNativeJobEvidenceTests(unittest.TestCase):
    """Synthetic gate negatives only; never create a real quest/certificate."""
    def setUp(self):
        self.base=SansNativeJourneyEvidenceTests('test_complete_synthetic_control_only');self.base.setUp();self.addCleanup(self.base.doCleanups)
        self.output=self.base.output;self.host=self.base.host;self.rows=self.base.rows;self.host['scenario']='native-job'
        ids=iter(str(__import__('uuid').UUID(int=n)) for n in range(100,110));enemies={name:[next(ids) for _ in range(count)] for name,count in [('GASTER',2),('BONES',2),('GRAVITY',1),('EVASION',1),('COMBINED',3),('GUARDIAN',1)]}
        for stage,row,process in zip(gate.STAGES,self.rows.values(),self.host['processes']):
            log=self.output/(stage+'-console.log');log.write_bytes(('synthetic-native-job-'+stage).encode());process['log_sha256']=gate.digest(log)
            row.update(native_job_seed_original_level_owner=True,native_job_seed_original_point_investment=113,native_job_seed_real_stat_budget={'level':40,'strength':40,'agility':40,'perception':40,'vitality':93,'intelligence':100,'durability':40,'unspent_points':7},qualification_scenario='native-job',native_job_weaponless=True,native_job_completed_certificate_rejected_during_custody_retirement=True,native_job_actual_claim_after_fresh_custody=True,native_job_observations=[{'points':0}],native_job_original_entry=True,native_job_original_quest_defeated=True,
                       native_job_original_return_portal=True,native_job_no_premature_claim=True,native_job_original_quest_points=30,native_job_original_required_points=30,
                       native_job_actual_paid_hits=20,native_job_actual_paid_damage=1000,native_job_original_eligibility_reopened=True,native_job_six_real_chambers=True,
                       native_job_original_selection_and_finish=True,native_job_no_authority_grant=True,native_job_actual_identity='huntersgates:soul_warden',native_job_actual_job=2,
                       native_job_actual_chambers=list(enemies),native_job_original_chamber_enemies=deepcopy(enemies))
            row.update(controlled_mastery_fixture=False,controlled_native_job_fixture=False,qualification_path='native_class_first_job',
                       native_job_setup='controlled_native_class_level_resources_only',native_job_prejob_class='sololeveling:combat_mage',
                       native_job_prejob_has_no_sans_custody=True,native_job_original_enemy_ids=[enemies['GASTER'][0]],
                       native_job_original_body_capture_controller='first_current_native_ticking_body_never_rebind',
                       native_job_original_body_captures=[{'target':enemies['GASTER'][0],'actor':row['owner'],'world':'sololeveling:job_change',
                           'native_tick':86,'body_native_ticks':1,'native_entity_id':67,'current_loaded_original_body':True,
                           'entity_ticking_chunk':True,'native_active_attempt':True,'alive':True,'removed':False}],
                       native_job_original_class_paid_outcomes=[{'event':str(__import__('uuid').UUID(int=500)),'target':enemies['GASTER'][0],'ability':'ice_1','actual':10,'native_tick':100}],
                       native_job_trial_loan_original_class='sololeveling:combat_mage',native_job_completed_native_proof=True,native_job_temporary_loan_revoked=True,
                       native_job_preclaim_learned=['Flame Weaving'],native_job_postclaim_learned=['Flame Weaving','Soul Levitation','Awakened Eye of Judgment','Sovereign Break-Free'],
                       native_job_flight_root='sans_soul_levitation',native_job_flight_original_periodic_owner=True,
                       native_job_utility_roots=deepcopy(gate.COMPLETED_JOB_UTILITIES),
                       native_job_utilities_completed_native_job=True,native_job_utilities_original_periodic_owner=True,
                       native_job_seed_recovery_owner='original_native_mana_regen',native_job_seed_artificial_recovery_suppression=False,
                       native_job_seed_mana_refresh_remaining=0,native_job_input_controller='loaded_local_walk_retained_native_doorway_visible_cast',
                       native_job_walk_start_controller='actual_supported_pose_to_clear_first_center',
                       native_job_walk_start_plans=[{'native_tick':85,'origin':{'x':4124.548504059881,'y':98,'z':4108.0083321820075},
                           'start_block':'4124, 98, 4108','current_center_weight':201,'maximum_start_candidates':5,
                           'maximum_inspected_cells':625,'maximum_axis_distance':12,'maximum_connector_samples':9,
                           'inspected_cells':20,'route_cells':5,'original_target':enemies['GASTER'][0],
                           'original_target_current':True,'original_target_is_return_portal':False,'original_selection_pending':False,
                           'accepted_start_centers':[{'x':4124.5,'y':98,'z':4107.5}],'normal_mining_fallback':False,
                           'first_waypoint':{'x':4124.5,'y':98,'z':4107.5},'first_connector_verified':True,'goal':'4124, 98, 4109'}],
                       native_job_mining_preemption='current_original_visible_hostile_before_continuation',
                       native_job_original_mining_interruptions=[{'native_tick':86,'elapsed_native_ticks':100,'input':'ABORT_DESTROY_BLOCK',
                           'target':enemies['GASTER'][0],'target_native_visible':True,'original_body_current':True,'target_distance_squared':1.05,
                           'original_mining_block':'4124, 98, 4108','original_block_before':'Block{minecraft:iron_bars}',
                           'original_block_after':'Block{minecraft:iron_bars}','health_before':4.48,'health_after':4.48,'mana_before':1000,'mana_after':1000,
                           'position_before':{'x':4124.5,'y':98,'z':4108.1},'position_after':{'x':4124.5,'y':98,'z':4108.1},
                           'mining_active_after':False,'doorway_active_after':False}],
                       native_job_live_enemy_scan_limit=64,native_job_cumulative_enemy_record_limit=256,native_job_class_shot_spacing=12,
                       native_job_input_strategy='paid_opening_melee_control_once_per_attacking_ranged_then_free_native_basic',
                       native_job_ranged_supplement_controller='one_paid_input_per_original_attacking_ranged_body',
                       native_job_ranged_supplement_limit_per_body=1,native_job_ranged_supplement_maximum_distance=18,
                       native_job_projectile_budget_controller='original_ready_effective_domain_quote',native_job_retreat_controller='current_supported_continuous_tangent',
                       native_job_crowd_escape_controller='original_supported_input_increases_observed_clearance',
                       native_job_crowd_passage_controller='null_greedy_fixed_floor_eight_tick_native_prefix',native_job_crowd_passage_inputs=[],
                       native_job_crowd_escape_inputs=[{'native_tick':105,'input':'ServerboundMovePlayerPacket.PosRot','native_step':.28,
                           'maximum_directions':16,'maximum_supported_steps':8,'origin':{'x':0,'y':64,'z':0},
                           'requested':{'x':-.28,'y':64,'z':0},'actual':{'x':-.28,'y':64,'z':0},
                           'heading':{'x':-1,'y':0,'z':0},'previous_heading':{'x':0,'y':0,'z':0},
                           'bodies':[{'id':enemies['GASTER'][0],'position':{'x':1,'y':64,'z':0},'visible':True,'current':True,'alive':True}],
                           'nearest_original_enemy_squared_before':1,'nearest_original_enemy_squared_requested':1.6384,'nearest_original_enemy_squared_after':1.6384,
                           'actual_travel':.28,'native_moved':True,'planned_travel':2.24,'planned_clearance_squared':10.4976,
                           'loaded_supported_request':True,'loaded_supported_actual':True,'actual_block_collision':False,
                           'health_before':10,'health_after':10,'mana_before':3000,'mana_after':3000}],
                       native_job_basic_slot_setup={'skill':'Flame Weaving','slot':1,'raw_learned_index':1,'already_equipped':False,
                           'learned_before':['Flame Weaving'],'learned_after':['Flame Weaving'],'slots_before':['']*16,'slots_after':['Flame Weaving']+['']*15,
                           'mana_before':1000,'mana_after':1000,'input_owner':'native_equip_buttons_and_use_skill_message'},
                       native_job_original_basic_inputs=[{'native_tick':100,'skill':'Flame Weaving','native_slot':1,'target':enemies['GASTER'][0],
                           'target_health':10,'target_current_ray':True,'target_first_observed_body':enemies['GASTER'][0],'target_native_invulnerable_time':0,
                           'target_native_fire_immune':False,'mana_before':1000,'mana_after':1000,
                           'native_cooldown_after':9,'native_recovery_before':0,'native_recovery_after':40,'addon_paid_hits_before':1,'addon_paid_hits_after':1,
                           'native_quote':0,'native_mode_before':False,'native_mode_after':False,'native_page_before':1,'native_page_after':1}],
                       native_job_offensive_target_controller='retained_unobstructed_ranged_then_observed_frontline',
                       native_job_original_focus_inputs=[{'native_tick':87,'target':enemies['GASTER'][0],'target_type':'synthetic native ranged actor',
                           'target_health':20,'target_native_ranged':True,'target_native_target_owner':True,'target_current_ray':True,
                           'target_first_observed_body':enemies['GASTER'][0],'previous':'none','previous_eligible':False,'previous_native_ranged':False,
                           'previous_terrain_visible':False,'previous_first_observed_body':'none','visible_ranged_count':1,'terrain_visible_ranged_count':1,
                           'reason':'unobstructed_ranged','movement_threat':enemies['GASTER'][0]}],
                       native_job_domain_input_controller='observed_effective_domains_full_lifetime_nonoverlap',
                       native_job_original_domain_inputs=[{'native_tick':90+i*120,'world_tick':90+i*120,'world':'sololeveling:job_change','ability':ability,
                           'nearby_original_body':enemies['GASTER'][0],'nearby_distance_squared':4,'previous_paid_until':0 if i==0 else 210,'paid_until':210+i*120,
                           'nearby_native_fire_immune':False,'original_rotation':i%2,'native_cooldown_before':0,
                           'duration_ticks':120,'pulse_ticks':20,'mana_before':1000,'mana_after':560,'native_quote':440,'native_cooldown_after':160,
                           'native_receipt':str(__import__('uuid').UUID(int=501+i)),'receipt_actor':row['owner'],'receipt_paid':440}
                           for i,ability in enumerate(['ice_2','fire_2'])],
                       native_job_walk_decision_observations=[],
                       native_job_retained_retreat_inputs=[{'native_tick':89+i*8,'origin':{'x':i*2.24,'y':64,'z':0},'supported_goal':{'x':(i+1)*2.24,'y':64,'z':0},
                           'travel':2.24,'nearest_original_enemy_squared':9,'heading':{'x':1,'y':0,'z':0},'previous_heading':{'x':i,'y':0,'z':0},
                           'continued_tangent':bool(i),'native_step':.28,'maximum_directions':16,'maximum_supported_steps':8,'observed_original_bodies':1}for i in range(2)],
                       native_job_original_class_cast_inputs=[{'native_tick':88,'ability':'ice_1','target':enemies['GASTER'][0],
                           'input_reason':'opening_paid_control','native_basic_cooldown_before':0,
                           'target_distance_squared':4,'target_native_rooted':False,'target_native_slowed':False,'target_native_fire_immune':False,
                           'target_native_invulnerable_time':0,'mana_before':1000,'mana_after':960,'native_cooldown_after':100,
                           'native_quote':40,'native_receipt':str(__import__('uuid').UUID(int=503)),'receipt_actor':row['owner'],'receipt_paid':40,
                           'domain_budget':{'ability':'ice_2','learned':True,'ready':True,'nativeQuote':440,'nativeCooldown':0,'world':'sololeveling:job_change','worldTick':88,'priorPaidUntil':0,'reserve':440,
                               'observedBody':enemies['GASTER'][0],'observedFireImmune':False,'originalRotation':0},
                           'target_native_ranged':True,'target_native_target_owner':True,'target_health':20,'target_current_ray':True,
                           'target_first_observed_body':enemies['GASTER'][0],'movement_threat':enemies['GASTER'][0]}])
            if stage=='adopted':row.pop('initial_ready_tick');row.pop('archive_sha256')
        self.base.save()
    def rejected(self):
        self.base.save()
        with self.assertRaises((ValueError,KeyError)):gate.verify_results(self.output,self.host)
    def test_complete_current_class_synthetic_control_only(self):self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_mining_abort_cannot_claim_an_unobserved_original_opponent(self):
        self.rows['adopted']['native_job_original_mining_interruptions'][0]['target']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_mining_abort_cannot_claim_a_noncurrent_opponent(self):
        self.rows['adopted']['native_job_original_mining_interruptions'][0]['original_body_current']=False;self.rejected()
    def test_mining_abort_cannot_claim_an_invisible_opponent(self):
        self.rows['adopted']['native_job_original_mining_interruptions'][0]['target_native_visible']=False;self.rejected()
    def test_mining_abort_cannot_remove_the_bar(self):
        self.rows['adopted']['native_job_original_mining_interruptions'][0]['original_block_after']='Block{minecraft:air}';self.rejected()
    def test_mining_abort_cannot_heal_the_original_actor(self):
        self.rows['adopted']['native_job_original_mining_interruptions'][0]['health_after']=66.5;self.rejected()
    def test_mining_abort_cannot_move_the_original_actor(self):
        self.rows['adopted']['native_job_original_mining_interruptions'][0]['position_after']['z']+=1;self.rejected()
    def test_mining_abort_cannot_refill_native_mana(self):
        self.rows['adopted']['native_job_original_mining_interruptions'][0]['mana_after']=11000;self.rejected()
    def test_mining_abort_cannot_leave_the_old_doorway_in_control(self):
        self.rows['adopted']['native_job_original_mining_interruptions'][0]['doorway_active_after']=True;self.rejected()
    def test_mining_abort_cannot_be_replayed_as_another_input(self):
        self.rows['adopted']['native_job_original_mining_interruptions']*=2;self.rejected()
    def test_no_mining_interruptions_are_required_if_no_live_threat_reaches_a_retained_doorway(self):
        self.rows['adopted']['native_job_original_mining_interruptions']=[];self.base.save()
        self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_historical_standalone_job_control_cannot_qualify_current_native_classes(self):self.rows['adopted']['qualification_path']='post_job_migration';self.rejected()
    def test_old_combat_cannot_replace_original_native_job(self):self.rows['adopted']['qualification_scenario']='combat';self.rejected()
    def test_preseeded_native_points_cannot_pass(self):self.rows['adopted']['native_job_observations'][0]['points']=30;self.rejected()
    def test_native_quest_requires_original_entry(self):self.rows['adopted']['native_job_original_entry']=False;self.rejected()
    def test_native_quest_requires_actual_paid_damage(self):self.rows['adopted']['native_job_actual_paid_damage']=0;self.rejected()
    def test_native_points_must_reach_original_required_count(self):self.rows['adopted']['native_job_original_quest_points']=29;self.rejected()
    def test_reopen_must_retain_actual_original_eligibility(self):self.rows['reopened']['native_job_original_eligibility_reopened']=False;self.rejected()
    def test_every_replacement_chamber_is_required(self):self.rows['reopened']['native_job_actual_chambers'].pop();self.rejected()
    def test_copied_chamber_enemy_cannot_certify_a_second_room(self):
        self.rows['reopened']['native_job_original_chamber_enemies']['GUARDIAN'][0]=self.rows['reopened']['native_job_original_chamber_enemies']['GRAVITY'][0];self.rejected()
    def test_actual_original_native_selection_is_required(self):self.rows['reopened']['native_job_actual_job']=0;self.rejected()
    def test_job_cannot_issue_last_judgment_authority(self):self.rows['reopened']['native_job_no_authority_grant']=False;self.rejected()
    def test_job_path_must_be_weaponless_without_deleting_owned_items(self):self.rows['adopted']['native_job_weaponless']=False;self.rejected()
    def test_real_certificate_cannot_bypass_retired_original_actor_custody(self):self.rows['reopened']['native_job_completed_certificate_rejected_during_custody_retirement']=False;self.rejected()
    def test_claim_requires_new_actual_native_custody_after_retirement(self):self.rows['reopened']['native_job_actual_claim_after_fresh_custody']=False;self.rejected()
    def test_level_field_without_original_automatic_stats_is_not_a_valid_profile(self):self.rows['seed']['native_job_seed_original_level_owner']=False;self.rejected()
    def test_stat_fixture_cannot_mint_available_points(self):self.rows['seed']['native_job_seed_real_stat_budget']['unspent_points']=120;self.rejected()
    def test_prejob_sans_custody_cannot_replace_an_original_native_class(self):self.rows['adopted']['initial_ready_tick']=2;self.rejected()
    def test_prejob_sans_cast_cannot_replace_paid_mage_outcome(self):self.rows['adopted']['native_job_original_class_paid_outcomes'][0]['ability']='gaster_blaster';self.rejected()
    def test_copied_class_outcome_cannot_replace_original_quest_body(self):self.rows['adopted']['native_job_original_class_paid_outcomes'][0]['target']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_original_class_must_survive_temporary_trial_loan(self):self.rows['reopened']['native_job_trial_loan_original_class']='sololeveling:fighter';self.rejected()
    def test_returned_native_claim_requires_released_loan(self):self.rows['reopened']['native_job_temporary_loan_revoked']=False;self.rejected()
    def test_paid_source_counts_require_native_outcomes(self):self.rows['adopted']['native_job_original_class_paid_outcomes']=[];self.rejected()
    def test_native_job_cannot_disable_original_recovery_for_the_entire_challenge(self):self.rows['seed']['native_job_seed_mana_refresh_remaining']=12000;self.rejected()
    def test_native_job_cannot_replace_recovery_with_a_fixture_resource_owner(self):self.rows['seed']['native_job_seed_recovery_owner']='fixture_refill';self.rejected()
    def test_native_job_cannot_hide_created_recovery_suppression(self):self.rows['seed']['native_job_seed_artificial_recovery_suppression']=True;self.rejected()
    def test_two_phase_original_identity_history_is_distinct_from_a_live_scan(self):
        self.rows['adopted']['native_job_original_enemy_ids']+=[str(__import__('uuid').UUID(int=n))for n in range(1000,1105)]
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_cumulative_original_identity_history_still_has_a_finite_limit(self):
        self.rows['adopted']['native_job_original_enemy_ids']+=[str(__import__('uuid').UUID(int=n))for n in range(1000,1256)];self.rejected()
    def test_cumulative_budget_cannot_expand_the_original_live_scan(self):self.rows['adopted']['native_job_live_enemy_scan_limit']=256;self.rejected()
    def test_projectile_stagger_cannot_bypass_observed_native_hurt_window(self):self.rows['adopted']['native_job_original_class_cast_inputs'][0]['target_native_invulnerable_time']=11;self.rejected()
    def test_overlapping_paid_projectile_inputs_are_not_staggered(self):
        cast=deepcopy(self.rows['adopted']['native_job_original_class_cast_inputs'][0]);cast['native_tick']+=1;self.rows['adopted']['native_job_original_class_cast_inputs'].append(cast);self.rejected()
    def test_staggering_cannot_refund_a_real_native_payment(self):self.rows['adopted']['native_job_original_class_cast_inputs'][0]['mana_after']=1000;self.rejected()
    def test_focus_cannot_replace_an_observed_archer_with_fresh_melee(self):self.rows['adopted']['native_job_original_focus_inputs'][0]['target_native_ranged']=False;self.rejected()
    def test_visible_retained_archer_cannot_be_discarded(self):
        choice=self.rows['adopted']['native_job_original_focus_inputs'][0];choice.update(previous=self.rows['adopted']['native_job_original_enemy_ids'][0],previous_eligible=True,previous_native_ranged=True);self.rejected()
    def test_aim_cannot_claim_an_obstructed_original_target(self):self.rows['adopted']['native_job_original_focus_inputs'][0]['target_current_ray']=False;self.rejected()
    def test_paid_shot_cannot_drop_its_current_center_ray_guard(self):self.rows['adopted']['native_job_original_class_cast_inputs'][0]['target_current_ray']=False;self.rejected()
    def test_focus_cannot_use_a_copied_native_target(self):self.rows['adopted']['native_job_original_focus_inputs'][0]['target']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_focus_cannot_change_the_original_live_observation_limit(self):self.rows['adopted']['native_job_original_focus_inputs'][0]['visible_ranged_count']=65;self.rejected()
    def test_paid_cast_must_use_its_current_focus(self):self.rows['adopted']['native_job_original_focus_inputs'][0]['native_tick']=89;self.rejected()
    def test_movement_cannot_depend_on_a_copied_threat(self):self.rows['adopted']['native_job_original_class_cast_inputs'][0]['movement_threat']=str(__import__('uuid').UUID(int=999));self.rejected()
    def intercepted_frontline(self):
        row=self.rows['adopted'];choice=row['native_job_original_focus_inputs'][0]
        archer=str(__import__('uuid').UUID(int=800));fresh=str(__import__('uuid').UUID(int=801));row['native_job_original_enemy_ids'] += [archer,fresh]
        choice.update(target_native_ranged=False,previous=archer,previous_native_ranged=True,previous_eligible=False,
                      previous_terrain_visible=True,previous_first_observed_body=choice['target'],visible_ranged_count=0,terrain_visible_ranged_count=1,
                      reason='intercepted_ranged_frontline',nearest_visible_distance=1.1,frontline_band=1.5,
                      frontline_candidates=[{'id':choice['target'],'health':20,'distance':2},{'id':fresh,'health':40,'distance':1.1}])
        row['native_job_original_class_cast_inputs'][0]['target_native_ranged']=False
        return choice
    def test_observed_living_interception_can_choose_a_low_health_visible_frontline(self):
        self.intercepted_frontline();self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_first_observed_original_body_must_be_the_selected_focus(self):
        choice=self.intercepted_frontline();choice['target_first_observed_body']=choice['previous'];self.rejected()
    def test_paid_projectile_cannot_aim_through_a_different_original_body(self):
        choice=self.intercepted_frontline();self.rows['adopted']['native_job_original_class_cast_inputs'][0]['target_first_observed_body']=choice['previous'];self.rejected()
    def test_native_basic_cannot_aim_through_a_different_original_body(self):
        choice=self.intercepted_frontline();self.rows['adopted']['native_job_original_basic_inputs'][0]['target_first_observed_body']=choice['previous'];self.rejected()
    def test_frontline_exception_requires_a_real_intercepting_original(self):
        choice=self.intercepted_frontline();choice['previous_first_observed_body']=choice['previous'];self.rejected()
    def test_frontline_exception_cannot_invent_an_unseen_archer_ray(self):
        self.intercepted_frontline()['previous_terrain_visible']=False;self.rejected()
    def test_frontline_exception_cannot_bypass_a_genuinely_retained_archer(self):
        self.intercepted_frontline()['previous_eligible']=True;self.rejected()
    def test_frontline_finishing_choice_cannot_replace_a_lower_health_neighbor(self):
        self.intercepted_frontline()['frontline_candidates'][1]['health']=1;self.rejected()
    def test_frontline_finishing_choice_cannot_reach_outside_the_local_visible_band(self):
        self.intercepted_frontline()['frontline_candidates'][0]['distance']=8;self.rejected()
    def test_frontline_comparison_cannot_copy_an_original_identity(self):
        choice=self.intercepted_frontline();choice['frontline_candidates'][1]['id']=choice['target'];self.rejected()
    def test_native_paid_projectile_needs_its_own_exact_debit_receipt(self):
        self.rows['adopted']['native_job_original_class_cast_inputs'][0]['receipt_paid']=0;self.rejected()
    def test_native_paid_projectile_cannot_import_another_actor_receipt(self):
        self.rows['adopted']['native_job_original_class_cast_inputs'][0]['receipt_actor']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_effective_domains_still_need_multiple_actual_paid_inputs(self):
        self.rows['adopted']['native_job_original_domain_inputs'].pop();self.rejected()
    def test_short_domain_start_stagger_still_overlaps_world_time_pulses(self):
        domain=self.rows['adopted']['native_job_original_domain_inputs'][1];domain.update(native_tick=102,world_tick=102,paid_until=222);self.rejected()
    def test_domain_cannot_forget_its_previous_paid_lifetime(self):
        self.rows['adopted']['native_job_original_domain_inputs'][1]['previous_paid_until']=0;self.rejected()
    def test_domain_input_cannot_shorten_the_original_duration(self):
        self.rows['adopted']['native_job_original_domain_inputs'][0]['duration_ticks']=20;self.rejected()
    def test_domain_input_cannot_retime_the_native_pulse_clock(self):
        self.rows['adopted']['native_job_original_domain_inputs'][0]['pulse_ticks']=10;self.rejected()
    def test_domain_handled_but_refused_input_is_not_a_paid_source(self):
        self.rows['adopted']['native_job_original_domain_inputs'][0]['mana_after']=1000;self.rejected()
    def test_domain_cannot_reset_the_original_cooldown(self):
        self.rows['adopted']['native_job_original_domain_inputs'][0]['native_cooldown_after']=0;self.rejected()
    def test_domain_cannot_reuse_a_projectile_payment_receipt(self):
        row=self.rows['adopted'];row['native_job_original_domain_inputs'][0]['native_receipt']=row['native_job_original_class_cast_inputs'][0]['native_receipt'];self.rejected()
    def test_domain_cannot_import_another_actor_payment(self):
        self.rows['adopted']['native_job_original_domain_inputs'][0]['receipt_actor']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_domain_requires_a_current_nearby_original_body(self):
        self.rows['adopted']['native_job_original_domain_inputs'][0]['nearby_distance_squared']=25;self.rejected()
    def test_domain_may_wait_longer_without_shortening_native_work(self):
        domain=self.rows['adopted']['native_job_original_domain_inputs'][1];domain.update(native_tick=220,world_tick=220,paid_until=340)
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_fire_immune_original_requires_ice_and_its_full_native_cooldown(self):
        domain=self.rows['adopted']['native_job_original_domain_inputs'][1]
        domain.update(ability='ice_2',nearby_native_fire_immune=True,native_tick=250,world_tick=250,paid_until=370)
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_domain_cannot_buy_fire_against_its_observed_fire_immune_body(self):
        self.rows['adopted']['native_job_original_domain_inputs'][1]['nearby_native_fire_immune']=True;self.rejected()
    def test_repeated_effective_ice_cannot_bypass_its_longer_original_cooldown(self):
        self.rows['adopted']['native_job_original_domain_inputs'][1].update(ability='ice_2',nearby_native_fire_immune=True);self.rejected()
    def test_domain_cannot_claim_a_paid_input_while_its_native_cooldown_is_active(self):
        self.rows['adopted']['native_job_original_domain_inputs'][1]['native_cooldown_before']=1;self.rejected()
    def test_native_stone_spear_uses_the_same_actual_paid_cast_guards(self):
        self.rows['adopted']['native_job_original_class_cast_inputs'][0]['ability']='earth_1';self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_native_basic_selection_cannot_grant_missing_learning(self):self.rows['adopted']['native_job_basic_slot_setup']['learned_before']=[];self.rejected()
    def test_native_basic_selection_cannot_overwrite_an_occupied_slot(self):self.rows['adopted']['native_job_basic_slot_setup']['slots_before'][0]='Unrelated native skill';self.rejected()
    def test_native_basic_selection_preserves_every_other_slot(self):self.rows['adopted']['native_job_basic_slot_setup']['slots_after'][1]='Changed native skill';self.rejected()
    def test_native_basic_selection_requires_a_real_learned_list_index(self):self.rows['adopted']['native_job_basic_slot_setup']['raw_learned_index']=0;self.rejected()
    def test_native_basic_selection_cannot_refill_mana(self):self.rows['adopted']['native_job_basic_slot_setup']['mana_after']=1001;self.rejected()
    def test_native_basic_keeps_the_full_original_recovery_clock(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['native_recovery_after']=0;self.rejected()
    def test_native_basic_keeps_its_original_cooldown(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['native_cooldown_after']=0;self.rejected()
    def test_native_basic_cannot_refill_the_original_mana_bank(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['mana_after']=1001;self.rejected()
    def test_native_basic_cannot_mint_a_paid_addon_outcome(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['addon_paid_hits_after']=2;self.rejected()
    def test_native_basic_cannot_replace_required_actual_paid_damage(self):self.rows['adopted']['native_job_original_class_paid_outcomes'][0]['ability']='Flame Weaving';self.rejected()
    def test_native_basic_cannot_leave_a_temporary_page_change(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['native_page_after']=2;self.rejected()
    def test_native_basic_cannot_leave_a_temporary_mode_change(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['native_mode_after']=True;self.rejected()
    def test_native_basic_shares_paid_projectile_input_spacing(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['native_tick']=89;self.rejected()
    def test_native_basic_cannot_cast_through_the_observed_native_hurt_window(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['target_native_invulnerable_time']=11;self.rejected()
    def test_native_basic_cannot_use_a_different_original_focus(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['target']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_native_basic_cannot_substitute_a_paid_mana_quote(self):self.rows['adopted']['native_job_original_basic_inputs'][0]['native_quote']=1;self.rejected()
    def test_native_basic_remains_available_at_zero_mana_without_a_refill(self):
        self.rows['adopted']['native_job_original_basic_inputs'][0].update(mana_before=0,mana_after=0)
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_original_native_weaving_remains_available_against_fire_immune_bodies(self):
        self.rows['adopted']['native_job_original_basic_inputs'][0]['target_native_fire_immune']=True
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_paid_fallback_cannot_claim_another_opening_after_the_native_basic(self):
        cast=deepcopy(self.rows['adopted']['native_job_original_class_cast_inputs'][0]);cast.update(native_tick=112,native_receipt=str(__import__('uuid').UUID(int=504)))
        self.rows['adopted']['native_job_original_class_cast_inputs'].append(cast);self.rejected()
    def test_paid_fallback_cannot_starve_a_ready_free_basic(self):
        cast=self.rows['adopted']['native_job_original_class_cast_inputs'][0];cast['input_reason']='native_basic_cooldown';self.rejected()
    def emergency_control(self):
        self.intercepted_frontline();row=self.rows['adopted']
        cast=deepcopy(row['native_job_original_class_cast_inputs'][0])
        cast.update(native_tick=112,input_reason='observed_close_uncontrolled_melee',ability='wind_1',
                    native_receipt=str(__import__('uuid').UUID(int=504)))
        cast['domain_budget'].update(ability='fire_2',originalRotation=1,worldTick=112,priorPaidUntil=210,ready=False,reserve=0)
        row['native_job_original_class_cast_inputs'].append(cast);return cast
    def test_real_close_uncontrolled_melee_can_receive_paid_control_before_a_ready_basic(self):
        cast=self.emergency_control();self.assertEqual(0,cast['native_basic_cooldown_before'])
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_paid_emergency_cannot_target_a_distant_body(self):self.emergency_control()['target_distance_squared']=16;self.rejected()
    def test_paid_emergency_cannot_target_an_existing_root(self):self.emergency_control()['target_native_rooted']=True;self.rejected()
    def test_paid_emergency_cannot_target_an_existing_slow(self):self.emergency_control()['target_native_slowed']=True;self.rejected()
    def test_paid_emergency_requires_the_actual_melee_target_to_be_attacking_owner(self):self.emergency_control()['target_native_target_owner']=False;self.rejected()
    def test_paid_emergency_cannot_replace_control_with_a_fire_attack(self):self.emergency_control()['ability']='fire_1';self.rejected()
    def test_paid_emergency_still_shares_the_original_twelve_tick_window(self):self.emergency_control()['native_tick']=111;self.rejected()
    def test_paid_emergency_fire_immune_domain_reserve_remains_exact(self):
        cast=self.emergency_control();cast['domain_budget'].update(ability='ice_2',observedFireImmune=True)
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def ranged_supplement(self):
        row=self.rows['adopted'];cast=deepcopy(row['native_job_original_class_cast_inputs'][0])
        cast.update(native_tick=112,input_reason='observed_attacking_ranged_once',ability='wind_1',
                    target_distance_squared=121,native_receipt=str(__import__('uuid').UUID(int=504)),
                    mana_before=2200,mana_after=1760,native_quote=440,receipt_paid=440)
        cast['domain_budget'].update(ability='fire_2',originalRotation=1,worldTick=112,priorPaidUntil=210,ready=False,reserve=0)
        cast['ranged_supplement']={'original_target':cast['target'],'original_actor':row['owner'],
                'original_world':cast['domain_budget']['world'],'first_observed_tick':86,
                'original_native_entity_id':67,'current_native_entity_id':67,
                'same_original_body_actor_world':True,'current_loaded_original_body':True,'native_active_attempt':True,
                'previous_supplements':0,'supplements_after':1,'maximum_per_original_body':1,'maximum_distance':18,
                'native_projectile_cooldown_before':0}
        row['native_job_original_class_cast_inputs'].append(cast);return cast
    def test_one_observed_attacking_ranged_body_can_receive_a_genuine_paid_supplement(self):
        self.ranged_supplement();self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_ranged_supplement_keeps_the_existing_eighteen_block_boundary(self):
        self.ranged_supplement()['target_distance_squared']=18*18
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_ranged_supplement_cannot_target_a_nonattacking_body(self):self.ranged_supplement()['target_native_target_owner']=False;self.rejected()
    def test_ranged_supplement_cannot_relabel_a_melee_body(self):self.ranged_supplement()['target_native_ranged']=False;self.rejected()
    def test_ranged_supplement_cannot_widen_the_original_combat_radius(self):self.ranged_supplement()['target_distance_squared']=324.001;self.rejected()
    def test_ranged_supplement_cannot_shoot_through_an_original_intercepting_body(self):
        self.ranged_supplement()['target_first_observed_body']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_matching_uuid_cannot_replace_the_original_body_reference(self):
        self.ranged_supplement()['ranged_supplement']['same_original_body_actor_world']=False;self.rejected()
    def test_native_template_body_cannot_bind_before_its_first_native_tick(self):
        self.rows['adopted']['native_job_original_body_captures'][0]['body_native_ticks']=0;self.rejected()
    def test_first_body_capture_requires_the_current_ticking_native_attempt(self):
        capture=self.rows['adopted']['native_job_original_body_captures'][0]
        for key in('current_loaded_original_body','entity_ticking_chunk','native_active_attempt','alive'):
            with self.subTest(key=key):
                capture[key]=False;self.rejected();capture[key]=True
    def test_later_same_uuid_body_cannot_rebind_a_retained_capture(self):
        row=self.rows['adopted'];replacement=deepcopy(row['native_job_original_body_captures'][0])
        replacement.update(native_tick=100,native_entity_id=68)
        row['native_job_original_body_captures'].append(replacement);self.rejected()
    def test_supplement_cannot_copy_uuid_onto_a_replacement_native_entity(self):
        self.ranged_supplement()['ranged_supplement']['current_native_entity_id']=68;self.rejected()
    def test_supplement_cannot_relabel_both_ids_to_a_replacement_native_entity(self):
        self.ranged_supplement()['ranged_supplement'].update(original_native_entity_id=68,current_native_entity_id=68);self.rejected()
    def test_ranged_supplement_requires_the_original_loaded_body(self):
        self.ranged_supplement()['ranged_supplement']['current_loaded_original_body']=False;self.rejected()
    def test_ranged_supplement_requires_the_current_native_attempt(self):
        self.ranged_supplement()['ranged_supplement']['native_active_attempt']=False;self.rejected()
    def test_ranged_supplement_cannot_copy_another_actor_or_world(self):
        for key,value in [('original_actor',str(__import__('uuid').UUID(int=999))),('original_world','minecraft:overworld')]:
            with self.subTest(key=key):
                cast=self.ranged_supplement();cast['ranged_supplement'][key]=value;self.rejected()
                self.rows['adopted']['native_job_original_class_cast_inputs'].pop()
    def test_ranged_supplement_cannot_invent_its_first_body_after_original_focus(self):
        self.ranged_supplement()['ranged_supplement']['first_observed_tick']=88;self.rejected()
    def test_ranged_supplement_cannot_spend_an_active_native_projectile_cooldown(self):
        self.ranged_supplement()['ranged_supplement']['native_projectile_cooldown_before']=1;self.rejected()
    def test_ranged_supplement_keeps_the_original_native_hurt_window(self):self.ranged_supplement()['target_native_invulnerable_time']=11;self.rejected()
    def test_ranged_supplement_keeps_the_original_shared_input_spacing(self):self.ranged_supplement()['native_tick']=111;self.rejected()
    def test_ranged_supplement_cannot_invent_a_free_paid_receipt(self):
        self.ranged_supplement().update(native_quote=0,receipt_paid=0,mana_after=1000);self.rejected()
    def test_supplement_during_active_field_must_leave_two_more_pairs_of_casts(self):
        cast=self.ranged_supplement();cast.update(mana_before=2199,mana_after=1759)
        self.rejected()
    def test_close_control_cannot_consume_last_area_quote_during_cooldown(self):
        cast=self.emergency_control();cast.update(mana_before=479,mana_after=439)
        self.rejected()
    def test_ranged_supplement_cannot_spend_the_ready_original_domain_quote(self):
        cast=self.ranged_supplement();cast.update(native_tick=330,mana_before=500,mana_after=60)
        cast['domain_budget'].update(ability='ice_2',originalRotation=0,worldTick=330,priorPaidUntil=330,ready=True,reserve=440)
        self.rejected()
    def test_ranged_supplement_cannot_repeat_after_the_native_cooldown(self):
        first=self.ranged_supplement();repeat=deepcopy(first)
        repeat.update(native_tick=224,native_receipt=str(__import__('uuid').UUID(int=505)))
        repeat['domain_budget'].update(ability='ice_2',originalRotation=0,worldTick=224,priorPaidUntil=330,nativeCooldown=26)
        self.rows['adopted']['native_job_original_class_cast_inputs'].append(repeat);self.rejected()
    def test_each_distinct_original_attacking_ranged_body_keeps_its_own_single_supplement(self):
        first=self.ranged_supplement();row=self.rows['adopted'];other=str(__import__('uuid').UUID(int=999))
        row['native_job_original_enemy_ids'].append(other)
        focus=deepcopy(row['native_job_original_focus_inputs'][-1]);focus.update(native_tick=200,target=other,
                target_first_observed_body=other,previous=first['target'],previous_native_ranged=True)
        row['native_job_original_focus_inputs'].append(focus)
        second=deepcopy(first);second.update(native_tick=224,target=other,target_first_observed_body=other,
                native_receipt=str(__import__('uuid').UUID(int=505)))
        second['domain_budget'].update(ability='ice_2',originalRotation=0,worldTick=224,priorPaidUntil=330,nativeCooldown=26)
        second['ranged_supplement'].update(original_target=other,first_observed_tick=199)
        capture=deepcopy(row['native_job_original_body_captures'][0]);capture.update(target=other,native_tick=199,native_entity_id=68)
        row['native_job_original_body_captures'].append(capture)
        second['ranged_supplement'].update(original_native_entity_id=68,current_native_entity_id=68)
        row['native_job_original_class_cast_inputs'].append(second)
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_ranged_supplement_cannot_change_its_one_body_limit(self):
        self.ranged_supplement()['ranged_supplement']['maximum_per_original_body']=2;self.rejected()
    def test_original_melee_reason_cannot_borrow_the_new_ranged_exception(self):
        self.ranged_supplement()['input_reason']='observed_close_uncontrolled_melee';self.rejected()
    def test_old_implicit_ranged_exclusion_is_not_current_policy_evidence(self):
        self.rows['adopted']['native_job_input_strategy']='paid_opening_observed_emergency_control_then_free_native_basic';self.rejected()
    def test_native_basic_can_reuse_its_original_existing_slot(self):
        setup=self.rows['adopted']['native_job_basic_slot_setup'];setup['slots_before'][0]='Flame Weaving';setup['already_equipped']=True
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_optional_projectile_cannot_spend_the_ready_domain_budget(self):
        cast=self.rows['adopted']['native_job_original_class_cast_inputs'][0];cast.update(mana_before=440,mana_after=400);self.rejected()
    def test_projectile_budget_cannot_claim_no_reserve_for_a_ready_domain(self):self.rows['adopted']['native_job_original_class_cast_inputs'][0]['domain_budget']['reserve']=0;self.rejected()
    def test_projectile_budget_cannot_hide_native_domain_readiness(self):self.rows['adopted']['native_job_original_class_cast_inputs'][0]['domain_budget']['ready']=False;self.rejected()
    def test_projectile_reserve_cannot_invent_a_free_native_domain_quote(self):self.rows['adopted']['native_job_original_class_cast_inputs'][0]['domain_budget']['nativeQuote']=0;self.rejected()
    def test_projectile_budget_must_track_the_original_next_domain(self):self.rows['adopted']['native_job_original_class_cast_inputs'][0]['domain_budget']['ability']='fire_2';self.rejected()
    def test_projectile_budget_cannot_copy_a_different_original_observed_body(self):
        self.rows['adopted']['native_job_original_class_cast_inputs'][0]['domain_budget']['observedBody']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_projectile_fire_cannot_ignore_observed_native_fire_immunity(self):
        self.rows['adopted']['native_job_original_class_cast_inputs'][0].update(ability='fire_1',target_native_fire_immune=True);self.rejected()
    def test_existing_native_domain_cooldown_can_make_its_input_unready(self):
        self.rows['adopted']['native_job_original_class_cast_inputs'][0]['domain_budget'].update(nativeCooldown=1,ready=False,reserve=0)
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_refused_retreat_cannot_fall_back_to_a_strafe(self):
        origin=dict(x=4128.486419980428,y=98.0,z=4107.679270210935)
        packet=dict(native_tick=1609,origin=origin,requested=origin)
        decision=dict(native_tick=1609,origin=origin,planner='retained_retreat',selected_travel=0,ordinary_input=packet)
        row=self.rows['adopted']
        row['native_job_walk_decision_observations']=[decision]
        gate.verify_retreat_holds(row)
        packet['requested']=dict(x=4128.231056276217,y=98.0,z=4107.56442519114)
        self.rejected()
    def test_missing_walk_observations_cannot_pass(self):
        del self.rows['adopted']['native_job_walk_decision_observations']
        self.rejected()
    def test_continuous_tangent_cannot_enlarge_original_geometry_search(self):self.rows['adopted']['native_job_retained_retreat_inputs'][0]['maximum_directions']=32;self.rejected()
    def walk_start(self):return self.rows['adopted']['native_job_walk_start_plans'][0]
    def test_start_path_cannot_force_the_blocked_current_cell_center(self):
        plan=self.walk_start();plan['accepted_start_centers']=[{'x':4124.5,'y':98,'z':4108.5}];plan['first_waypoint']=plan['accepted_start_centers'][0];self.rejected()
    def test_start_path_requires_the_full_native_connector(self):self.walk_start()['first_connector_verified']=False;self.rejected()
    def test_start_path_requires_the_actual_current_target(self):self.walk_start()['original_target_current']=False;self.rejected()
    def test_start_path_cannot_substitute_an_unknown_target(self):self.walk_start()['original_target']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_start_path_accepts_the_original_return_portal_after_earned_selection(self):
        self.walk_start().update(original_target=str(__import__('uuid').UUID(int=999)),original_target_is_return_portal=True,original_selection_pending=True)
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_start_path_cannot_invent_a_premature_return_portal(self):
        self.walk_start().update(original_target=str(__import__('uuid').UUID(int=999)),original_target_is_return_portal=True,original_selection_pending=False);self.rejected()
    def test_start_path_cannot_invent_a_first_waypoint_outside_its_verified_seeds(self):self.walk_start()['first_waypoint']={'x':4123.5,'y':98,'z':4108.5};self.rejected()
    def test_start_path_cannot_increase_original_search_budget(self):self.walk_start()['maximum_inspected_cells']=626;self.rejected()
    def test_start_path_cannot_teleport_to_another_height(self):
        plan=self.walk_start();plan['accepted_start_centers'][0]['y']+=1;plan['first_waypoint']['y']+=1;self.rejected()
    def test_start_path_cannot_seed_an_unreachable_distant_center(self):
        plan=self.walk_start();plan['accepted_start_centers']=[{'x':4126.5,'y':98,'z':4108.5}];plan['first_waypoint']=plan['accepted_start_centers'][0];self.rejected()
    def test_no_reachable_start_preserves_the_normal_mining_fallback(self):
        plan=self.walk_start();plan.update(accepted_start_centers=[],route_cells=0,normal_mining_fallback=True,inspected_cells=5)
        for key in('first_waypoint','first_connector_verified','goal'):plan.pop(key)
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_continuous_tangent_cannot_enlarge_the_actual_input_step(self):self.rows['adopted']['native_job_retained_retreat_inputs'][0]['native_step']=1;self.rejected()
    def test_steering_cannot_hide_an_unchecked_hostile_endpoint(self):self.rows['adopted']['native_job_retained_retreat_inputs'][0]['nearest_original_enemy_squared']=3.99;self.rejected()
    def test_continued_tangent_requires_its_actual_prior_direction(self):self.rows['adopted']['native_job_retained_retreat_inputs'][1]['previous_heading']={'x':0,'y':0,'z':0};self.rejected()
    def test_a_reversal_is_not_a_continued_tangent(self):
        move=self.rows['adopted']['native_job_retained_retreat_inputs'][1];move.update(heading={'x':-1,'y':0,'z':0},supported_goal={'x':0,'y':64,'z':0});self.rejected()
    def test_continuous_tangent_cannot_claim_uninspected_original_bodies(self):self.rows['adopted']['native_job_retained_retreat_inputs'][0]['observed_original_bodies']=65;self.rejected()
    def crowd(self):return self.rows['adopted']['native_job_crowd_escape_inputs'][0]
    def test_crowded_escape_can_improve_clearance_without_claiming_two_block_safety(self):
        self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_crowded_escape_does_not_require_invented_steps_when_no_crowd_occurs(self):
        self.rows['adopted']['native_job_crowd_escape_inputs']=[];self.base.save();self.assertEqual('passed',gate.verify_results(self.output,self.host)['status'])
    def test_crowded_escape_cannot_enlarge_ordinary_input_speed(self):self.crowd()['native_step']=1;self.rejected()
    def test_crowded_escape_cannot_enlarge_the_existing_direction_budget(self):self.crowd()['maximum_directions']=32;self.rejected()
    def test_crowded_escape_cannot_claim_requested_movement_as_actual(self):self.crowd()['actual']['x']=0;self.rejected()
    def test_crowded_escape_cannot_hide_upward_teleportation(self):self.crowd()['actual']['y']+=1;self.rejected()
    def test_crowded_escape_cannot_claim_fabricated_clearance(self):self.crowd()['nearest_original_enemy_squared_after']=9;self.rejected()
    def test_crowded_escape_cannot_approach_its_current_original_enemy(self):
        self.crowd().update(requested={'x':.28,'y':64,'z':0},actual={'x':.28,'y':64,'z':0},heading={'x':1,'y':0,'z':0},
                           nearest_original_enemy_squared_requested=.5184,nearest_original_enemy_squared_after=.5184);self.rejected()
    def test_crowded_escape_cannot_heal_the_original_body(self):self.crowd()['health_after']+=1;self.rejected()
    def test_crowded_escape_cannot_refill_native_mana(self):self.crowd()['mana_after']+=1;self.rejected()
    def test_crowded_escape_cannot_ignore_actual_block_collision(self):self.crowd()['actual_block_collision']=True;self.rejected()
    def test_crowded_escape_requires_actual_supported_floor(self):self.crowd()['loaded_supported_actual']=False;self.rejected()
    def test_crowded_escape_cannot_use_an_unobserved_body(self):self.crowd()['bodies'][0]['id']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_crowded_escape_cannot_use_a_retired_body(self):self.crowd()['bodies'][0]['current']=False;self.rejected()
    def test_crowded_escape_cannot_use_an_invisible_body(self):self.crowd()['bodies'][0]['visible']=False;self.rejected()
    def test_crowded_escape_cannot_duplicate_a_body(self):self.crowd()['bodies']*=2;self.rejected()
    def test_crowded_escape_cannot_replay_a_recorded_input(self):self.rows['adopted']['native_job_crowd_escape_inputs']*=2;self.rejected()
    def test_crowded_escape_cannot_hide_a_nonfinite_position(self):self.crowd()['origin']['x']=float('nan');self.rejected()
    def test_first_job_temporary_loan_cannot_pregrant_flight(self):self.rows['reopened']['native_job_preclaim_learned'].append('Soul Levitation');self.rejected()
    def test_first_job_new_flight_cannot_erase_original_native_learning(self):self.rows['reopened']['native_job_postclaim_learned'].remove('Flame Weaving');self.rejected()
    def test_first_job_new_flight_cannot_grant_a_later_attack(self):self.rows['reopened']['native_job_postclaim_learned'].append('Final Verdict');self.rejected()
    def test_first_job_cannot_pregrant_a_completed_job_utility(self):self.rows['reopened']['native_job_preclaim_learned'].append('Awakened Eye of Judgment');self.rejected()
    def test_first_job_utilities_cannot_skip_original_periodic_learning(self):self.rows['reopened']['native_job_utilities_original_periodic_owner']=False;self.rejected()
    def test_first_job_utilities_require_the_exact_new_roots(self):self.rows['reopened']['native_job_utility_roots']['sans_awakened_eye']='Final Verdict';self.rejected()
    def test_first_job_must_actually_learn_both_completed_job_utilities(self):self.rows['reopened']['native_job_postclaim_learned'].remove('Sovereign Break-Free');self.rejected()

class NativeJobPassageEvidenceTests(unittest.TestCase):
    """Frozen data and counterfeit host controls; no accepted native movement."""
    def setUp(self):
        self.fixture=json.loads((TOOLS.parent/'tests/fixtures/alpha2_first_job_crowd_19a8cf7.json').read_text())
        self.bodies=[dict(b,visible=True,current=True,alive=True)for b in self.fixture['bodies']]
        self.enemies={b['id']for b in self.bodies}
        self.row={'native_job_crowd_passage_controller':'null_greedy_fixed_floor_eight_tick_native_prefix',
                  'native_job_crowd_escape_inputs':[],'native_job_crowd_passage_inputs':self.moves()}
    @staticmethod
    def d2(a,b):return sum((a[k]-b[k])**2 for k in('x','y','z'))
    def distance(self,p,bodies):return min(math.sqrt(self.d2(p,b['position']))for b in bodies)
    def segment(self,a,b,bodies):
        vector=[b[k]-a[k]for k in('x','y','z')];length=sum(x*x for x in vector);values=[]
        for body in bodies:
            target=body['position'];t=0 if length==0 else max(0,min(1,sum((target[k]-a[k])*v for k,v in zip(('x','y','z'),vector))/length))
            values.append(math.sqrt(sum((target[k]-a[k]-t*v)**2 for k,v in zip(('x','y','z'),vector))))
        return min(values)
    def refresh(self,move):
        at=lambda n:{k:move['route_origin'][k]+n*move['native_step']*move['heading'][k]for k in('x','y','z')}
        points=[move['origin']]+[at(n)for n in range(move['completed_inputs']+1,move['route_steps']+1)];bodies=move['bodies']
        move.update(current_suffix_minimum_distance=min(self.segment(a,b,bodies)for a,b in zip(points,points[1:])),
                    current_endpoint_distance=self.distance(move['endpoint'],bodies),actual_distance=self.distance(move['actual'],bodies),
                    actual_segment_minimum_distance=self.segment(move['origin'],move['actual'],bodies),actual_travel=math.sqrt(self.d2(move['origin'],move['actual'])))
    def moves(self,origin=None,headings=None,chosen=1,start=100,route_id=1):
        origin=origin or self.fixture['modeled_second_after_packet'];headings=headings or self.fixture['modeled_headings'];heading=headings[chosen]
        at=lambda n:{k:origin[k]+n*.28*heading[k]for k in('x','y','z')};initial=self.distance(origin,self.bodies);moves=[]
        for i in range(8):
            move=dict(native_tick=start+i,input='ServerboundMovePlayerPacket.PosRot',route_id=route_id,admitted=i==0,
                      started_at=start,expires_at=start+8,route_origin=deepcopy(origin),heading=deepcopy(heading),native_step=.28,
                      route_steps=8,completed_inputs=i,initial_distance=initial,minimum_distance=max(0,initial-.28),required_distance=initial+.28,
                      origin=at(i),requested=at(i+1),actual=at(i+1),endpoint=at(8),greedy_inspected=16 if i==0 else 0,
                      segment_inspections=32 if i==0 else 8-i,maximum_segment_inspections=128,full_remaining_native_geometry_verified=True,
                      health_before=10,health_after=10,mana_before=20,mana_after=20,bodies=deepcopy(self.bodies),
                      null_greedy_candidates=[dict(heading=deepcopy(h),native_supported_first_step=True)for h in headings]if i==0 else [],
                      exact_requested_step=True,loaded_supported_actual=True,actual_block_collision=False,route_continues=i<7)
            self.refresh(move);moves.append(move)
        return moves
    def verify(self):gate.verify_crowd_passage_inputs(self.row,self.enemies)
    def test_frozen_route_certificate_retains_all_eight_inputs(self):self.verify()
    def test_an_available_original_greedy_step_prevents_admission(self):
        self.row['native_job_crowd_passage_inputs']=self.moves(self.fixture['recorded_origin'],[x['heading']for x in self.fixture['original_candidate_directions']],12)[:1]
        with self.assertRaisesRegex(ValueError,'supported greedy improvement'):self.verify()
    def test_continuation_cannot_reset_its_distance_floor(self):
        self.row['native_job_crowd_passage_inputs'][1]['minimum_distance']=0
        with self.assertRaises(ValueError):self.verify()
    def test_live_body_entering_suffix_cannot_be_hidden_by_a_better_endpoint(self):
        move=self.row['native_job_crowd_passage_inputs'][1]
        move['bodies'][0]['position']=deepcopy(self.row['native_job_crowd_passage_inputs'][3]['requested']);self.refresh(move)
        with self.assertRaisesRegex(ValueError,'whole live native suffix'):self.verify()
    def test_every_next_packet_requires_native_loaded_support_and_collision(self):
        original=deepcopy(self.row)
        for key,value in [('full_remaining_native_geometry_verified',False),('loaded_supported_actual',False),('actual_block_collision',True)]:
            with self.subTest(key=key):
                self.row=deepcopy(original);self.row['native_job_crowd_passage_inputs'][2][key]=value
                with self.assertRaises(ValueError):self.verify()
    def test_expiry_segment_work_and_pose_cannot_expand(self):
        original=deepcopy(self.row)
        for change in ('expiry','segments','pose'):
            with self.subTest(change=change):
                self.row=deepcopy(original);move=self.row['native_job_crowd_passage_inputs'][1]
                if change=='expiry':move['expires_at']+=1
                elif change=='segments':move['segment_inspections']=129
                else:move['origin']['x']+=.01
                with self.assertRaises(ValueError):self.verify()
    def test_unfinished_passage_cannot_renew_a_lower_baseline(self):
        first=self.row['native_job_crowd_passage_inputs'][0]
        self.row['native_job_crowd_passage_inputs']=[first]+self.moves(first['actual'],start=102,route_id=2)[:1]
        with self.assertRaisesRegex(ValueError,'ratchet'):self.verify()
    def test_refused_native_step_cannot_advance_the_route(self):
        first=self.row['native_job_crowd_passage_inputs'][0];first.update(actual=deepcopy(first['origin']),exact_requested_step=False,route_continues=False);self.refresh(first)
        with self.assertRaisesRegex(ValueError,'Continuation retains'):self.verify()
    def test_current_body_set_and_resources_remain_owned(self):
        original=deepcopy(self.row)
        for change in ('body','health','mana'):
            with self.subTest(change=change):
                self.row=deepcopy(original);move=self.row['native_job_crowd_passage_inputs'][1]
                if change=='body':move['bodies'].pop();self.refresh(move)
                else:move[change+'_after']+=1
                with self.assertRaises(ValueError):self.verify()

class NativeJobSingleStepPassageEvidenceTests(unittest.TestCase):
    """Declared four-body model and counterfeit receipts; no native acceptance."""
    d2=staticmethod(NativeJobPassageEvidenceTests.d2)
    distance=NativeJobPassageEvidenceTests.distance
    segment=NativeJobPassageEvidenceTests.segment
    refresh=NativeJobPassageEvidenceTests.refresh
    verify=NativeJobPassageEvidenceTests.verify
    def setUp(self):
        origin={'x':.12,'y':64,'z':.12};step=.28
        self.bodies=[dict(id=str(__import__('uuid').UUID(int=8100+i)),position={'x':x,'y':64,'z':z},visible=True,current=True,alive=True)
                     for i,(x,z)in enumerate(((.7,0),(0,.7),(-.7,0),(0,-.7)))]
        self.enemies={b['id']for b in self.bodies};initial=self.distance(origin,self.bodies);directions=[];spent=0
        headings=[{'x':math.cos(i*math.pi/8),'y':0,'z':-math.sin(i*math.pi/8)}for i in range(16)]
        for i,heading in enumerate(headings):
            clearance=initial*initial;accepted=0;evaluated=[]
            for n in range(1,9):
                at={k:origin[k]+n*step*heading[k]for k in heading};next_clearance=min(self.d2(at,b['position'])for b in self.bodies)
                rejected=next_clearance<=clearance+1e-7
                evaluated.append(dict(step=n,supported=True,clearance_squared=next_clearance,previous_clearance_squared=clearance,clearance_guard_rejected=rejected))
                spent+=1
                if rejected:break
                accepted=n;clearance=next_clearance
            directions.append(dict(direction=i,heading=heading,inspected_steps=len(evaluated),accepted_prefix_travel=accepted*step,
                                   stopped_by='no_clearance_gain',evaluated_steps=evaluated,
                                   score=4*accepted*step+min(clearance-initial*initial,16)if accepted else 'unevaluated'))
        selected=max((c for c in directions if c['score']!='unevaluated'),key=lambda c:c['score'])['direction']
        self.assertEqual((spent,selected),(17,6));self.assertEqual(max(c['accepted_prefix_travel']for c in directions),step)
        retained={k:origin[k]+step*headings[selected][k]for k in origin};inspected=spent;chosen=None
        for heading in headings:
            previous=origin;minimum=initial
            for n in range(1,9):
                inspected+=1;at={k:origin[k]+n*step*heading[k]for k in origin};minimum=min(minimum,self.segment(previous,at,self.bodies))
                if minimum+1e-7<max(0,initial-step):break
                if n>=2 and self.distance(at,self.bodies)>=initial+step and self.distance(at,self.bodies)>self.distance(retained,self.bodies)+1e-7:
                    chosen=(heading,n);break
                previous=at
            if chosen:break
        self.assertIsNotNone(chosen);heading,count=chosen;self.assertLessEqual(inspected,128)
        at=lambda n:{k:origin[k]+n*step*heading[k]for k in origin};moves=[]
        proof=dict(selected_direction=selected,previous_heading={'x':0,'y':0,'z':0},candidate_directions=directions)
        for i in range(count):
            move=dict(native_tick=100+i,input='ServerboundMovePlayerPacket.PosRot',route_id=1,admitted=i==0,
                      admission_reason='single_step_dead_end',single_step_greedy=deepcopy(proof)if i==0 else {},
                      started_at=100,expires_at=108,route_origin=deepcopy(origin),heading=deepcopy(heading),native_step=step,
                      route_steps=count,completed_inputs=i,initial_distance=initial,minimum_distance=max(0,initial-step),required_distance=initial+step,
                      origin=at(i),requested=at(i+1),actual=at(i+1),endpoint=at(count),greedy_inspected=spent if i==0 else 0,
                      segment_inspections=inspected if i==0 else count-i,maximum_segment_inspections=128,full_remaining_native_geometry_verified=True,
                      health_before=10,health_after=10,mana_before=20,mana_after=20,bodies=deepcopy(self.bodies),null_greedy_candidates=[],
                      exact_requested_step=True,loaded_supported_actual=True,actual_block_collision=False,route_continues=i+1<count)
            self.refresh(move);moves.append(move)
        self.row={'native_job_crowd_passage_controller':'null_or_single_step_fixed_floor_eight_tick_native_prefix',
                  'native_job_crowd_escape_inputs':[],'native_job_crowd_passage_inputs':moves}
    def first(self):return self.row['native_job_crowd_passage_inputs'][0]
    def proof(self):return self.first()['single_step_greedy']
    def rejected(self):
        with self.assertRaises(ValueError):self.verify()
    def test_declared_complete_one_step_model_keeps_original_suffix_contract(self):self.verify()
    def test_new_policy_keeps_legacy_null_greedy_receipts_valid(self):
        old=NativeJobPassageEvidenceTests();old.setUp()
        old.row['native_job_crowd_passage_controller']=self.row['native_job_crowd_passage_controller']
        for move in old.row['native_job_crowd_passage_inputs']:move.update(admission_reason='null_greedy',single_step_greedy={})
        old.verify()
    def test_single_step_admission_cannot_use_legacy_null_policy(self):
        self.row['native_job_crowd_passage_controller']='null_greedy_fixed_floor_eight_tick_native_prefix';self.rejected()
    def test_single_step_admission_must_declare_exact_reason(self):self.first().pop('admission_reason');self.rejected()
    def test_single_step_admission_cannot_fabricate_null_candidates(self):
        self.first()['null_greedy_candidates']=[dict(heading=c['heading'],native_supported_first_step=True)for c in self.proof()['candidate_directions']];self.rejected()
    def test_incomplete_or_duplicate_heading_proof_is_rejected(self):
        original=deepcopy(self.row)
        for duplicate in(False,True):
            with self.subTest(duplicate=duplicate):
                self.row=deepcopy(original);rays=self.proof()['candidate_directions']
                if duplicate:rays[0]['heading']=deepcopy(rays[1]['heading'])
                else:rays.pop()
                self.rejected()
    def test_actual_spent_count_cannot_reset_or_exceed_shared_budget(self):
        original=deepcopy(self.row)
        for key,value in(('greedy_inspected',16),('segment_inspections',129),('segment_inspections',self.first()['route_steps']+16)):
            with self.subTest(key=key,value=value):self.row=deepcopy(original);self.first()[key]=value;self.rejected()
    def test_supported_endpoint_cannot_excuse_unverified_swept_suffix(self):self.first()['full_remaining_native_geometry_verified']=False;self.rejected()
    def test_support_refusal_preserves_unevaluated_clearance_guard(self):
        ray=self.proof()['candidate_directions'][0];ray['evaluated_steps'][0].update(supported=False,clearance_guard_rejected='unevaluated');ray['stopped_by']='loaded_support_or_collision'
        self.verify();ray['evaluated_steps'][0]['clearance_guard_rejected']=True;self.rejected()
    def test_a_continuing_greedy_prefix_cannot_be_hidden(self):
        ray=self.proof()['candidate_directions'][6];ray['accepted_prefix_travel']=.56;self.rejected()
    def test_stale_or_fabricated_body_geometry_cannot_qualify_prefix(self):
        self.proof()['candidate_directions'][6]['evaluated_steps'][0]['clearance_squared']+=.01;self.rejected()
    def test_original_score_and_strict_winner_cannot_be_replaced(self):
        original=deepcopy(self.row)
        for change in('score','selected','previous'):
            with self.subTest(change=change):
                self.row=deepcopy(original)
                if change=='score':self.proof()['candidate_directions'][6]['score']+=.01
                elif change=='selected':self.proof()['selected_direction']=0
                else:self.proof()['previous_heading']={'x':1,'y':0,'z':0}
                self.rejected()
    def test_one_step_passage_cannot_replace_one_step_greedy(self):
        move=self.first();self.row['native_job_crowd_passage_inputs']=[move]
        move.update(route_steps=1,endpoint=deepcopy(move['requested']),route_continues=False);self.refresh(move);self.rejected()
    def test_continuation_cannot_change_reason_or_repeat_admission_proof(self):
        original=deepcopy(self.row)
        for change in('reason','proof'):
            with self.subTest(change=change):
                self.row=deepcopy(original);move=self.row['native_job_crowd_passage_inputs'][1]
                if change=='reason':move['admission_reason']='null_greedy'
                else:move['single_step_greedy']=deepcopy(self.proof())
                self.rejected()
    def test_one_actual_input_cannot_be_owned_by_both_observers(self):
        self.row['native_job_crowd_escape_inputs']=[{'native_tick':self.first()['native_tick']}];self.rejected()
    def test_new_admission_preserves_expiry_floor_current_bodies_and_resources(self):
        original=deepcopy(self.row)
        for change in('expiry','floor','body','health','mana'):
            with self.subTest(change=change):
                self.row=deepcopy(original);move=self.row['native_job_crowd_passage_inputs'][1]
                if change=='expiry':move['expires_at']+=1
                elif change=='floor':move['minimum_distance']=0
                elif change=='body':move['bodies'][0]['current']=False
                else:move[change+'_after']+=1
                self.rejected()

class SansNativeMeleeEvidenceTests(unittest.TestCase):
    """Synthetic rejection controls only; native attacks are required on CI."""
    def setUp(self):
        self.base=SansNativeJourneyEvidenceTests('test_complete_synthetic_control_only');self.base.setUp();self.addCleanup(self.base.doCleanups)
        self.output=self.base.output;self.host=self.base.host;self.rows=self.base.rows;self.host['scenario']='melee'
        for index,(stage,row,process) in enumerate(zip(gate.STAGES,self.rows.values(),self.host['processes'])):
            enemy=str(__import__('uuid').UUID(int=900+index));log=self.output/(stage+'-console.log');log.write_bytes(('synthetic-melee-'+stage).encode());process['log_sha256']=gate.digest(log)
            row.update(qualification_scenario='melee',melee_original_enemy=enemy,melee_paid_native_mana=20,melee_paid_native_debit=20,melee_actual_displacement=1.25,
                       melee_default_runtime_present_before_payment=True,ordinary_mastery_no_optional_observer=True,ordinary_mastery_actual_health_lost=12,ordinary_mastery_paid_native_mana=20,
                       ordinary_mastery_before_tick=-1,ordinary_mastery_after_tick=100,ordinary_mastery_original_evidence_changed=True,
                       melee_enemy_ticks_after_payment=8,melee_server_ticks_after_payment=8,melee_positive_incoming=0,
                       melee_original_attack_clock=3,melee_original_recovery=20,melee_actual_native_enemy_ticks=10,melee_positive_no_native_health_loss=True,
                       melee_disabled_actual_health_lost=3,melee_disabled_original_incoming_events=1,melee_original_automatic_preference_restored=True,
                       melee_disabled_no_payment_or_free_defense=True,melee_original_ai_physics_and_damage_preserved=True,
                       melee_actual_paid_movement={'moved':True,'result':'CURRENT','originalThreatSources':[enemy]})
            source=str(__import__('uuid').UUID(int=10000+index))
            row.update(ordinary_mastery_input_controller='native_white_barrage_settings',ordinary_mastery_selected_pattern='BARRAGE',ordinary_mastery_selected_color='WHITE',
                       ordinary_mastery_settings_preserved_native_owners=True,ordinary_mastery_original_settings_restored=True,
                       ordinary_mastery_original_source=source,ordinary_mastery_original_cast_tick=90,
                       ordinary_mastery_actual_bone_frames=[{'native_tick':native_tick,'source':source,'original_target':enemy,'revision':i+1,
                           'nodes':[{'id':0,'kind':'STANDARD','color':'WHITE','charging':i==0,'base':{'x':0,'y':64,'z':1},'tip':{'x':0,'y':64,'z':2.25}}]}
                           for i,native_tick in enumerate((92,98))])
        self.base.save()
    def rejected(self):
        self.base.save()
        with self.assertRaises(ValueError):gate.verify_results(self.output,self.host)
    def test_complete_synthetic_melee_is_only_a_verifier_control(self):self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'melee')
    def test_late_contact_needs_eight_enemy_ticks(self):self.rows['adopted']['melee_enemy_ticks_after_payment']=7;self.rejected()
    def test_elapsed_server_ticks_cannot_replace_hostile_motion(self):self.rows['reopened']['melee_server_ticks_after_payment']=7;self.rejected()
    def test_recovered_health_cannot_hide_prior_contact(self):self.rows['adopted']['melee_positive_incoming']=1;self.rejected()
    def test_old_arrow_scene_cannot_replace_actual_melee(self):self.rows['adopted']['qualification_scenario']='combat';self.rejected()
    def test_future_clock_outside_the_observed_window_cannot_qualify(self):self.rows['adopted']['melee_original_attack_clock']=20;self.rejected()
    def test_observation_without_real_native_debit_cannot_qualify(self):self.rows['adopted']['melee_paid_native_debit']=0;self.rejected()
    def test_paid_escape_must_really_move(self):self.rows['reopened']['melee_actual_displacement']=0;self.rejected()
    def test_copied_other_original_enemy_cannot_qualify_the_movement(self):self.rows['adopted']['melee_actual_paid_movement']['originalThreatSources']=[];self.rejected()
    def test_frozen_opponent_cannot_supply_the_negative_control(self):self.rows['adopted']['melee_actual_native_enemy_ticks']=0;self.rejected()
    def test_disabled_defense_must_take_actual_native_damage(self):self.rows['reopened']['melee_disabled_actual_health_lost']=0;self.rejected()
    def test_hp_change_without_original_enemy_event_is_not_enough(self):self.rows['reopened']['melee_disabled_original_incoming_events']=0;self.rejected()
    def test_defense_toggle_must_preserve_original_saved_choice(self):self.rows['adopted']['melee_original_automatic_preference_restored']=False;self.rejected()
    def test_native_ai_and_physics_cannot_be_disabled(self):self.rows['reopened']['melee_original_ai_physics_and_damage_preserved']=False;self.rejected()
    def test_default_defense_cannot_depend_on_a_prior_manual_cast(self):self.rows['adopted']['melee_default_runtime_present_before_payment']=False;self.rejected()
    def test_mastery_proof_cannot_install_the_optional_observer(self):self.rows['reopened']['ordinary_mastery_no_optional_observer']=False;self.rejected()
    def test_mastery_tick_alone_cannot_substitute_for_existing_evidence(self):self.rows['adopted']['ordinary_mastery_original_evidence_changed']=False;self.rejected()
    def test_mastery_proof_requires_actual_paid_useful_damage(self):self.rows['reopened']['ordinary_mastery_actual_health_lost']=0;self.rejected()
    def test_mastery_proof_requires_new_native_outcome_tick(self):self.rows['adopted']['ordinary_mastery_after_tick']=-1;self.rejected()
    def test_mastery_component_requires_explicit_original_white_input(self):self.rows['adopted']['ordinary_mastery_selected_color']='AUTO';self.rejected()
    def test_mastery_input_cannot_leave_an_unrelated_preference_change(self):self.rows['reopened']['ordinary_mastery_original_settings_restored']=False;self.rejected()
    def test_mastery_display_cannot_replace_the_original_paid_source(self):self.rows['adopted']['ordinary_mastery_actual_bone_frames'][0]['source']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_mastery_display_cannot_copy_a_different_native_target(self):self.rows['reopened']['ordinary_mastery_actual_bone_frames'][0]['original_target']=str(__import__('uuid').UUID(int=999));self.rejected()
    def test_mastery_component_requires_an_actual_primitive_frame(self):self.rows['adopted']['ordinary_mastery_actual_bone_frames']=[];self.rejected()
    def test_mastery_frame_cannot_fire_before_original_charge(self):self.rows['reopened']['ordinary_mastery_actual_bone_frames'][0]['nodes'][0]['charging']=False;self.rejected()
    def test_mastery_frame_cannot_hide_a_motion_conditional_color(self):self.rows['adopted']['ordinary_mastery_actual_bone_frames'][0]['nodes'][0]['color']='ORANGE';self.rejected()

if __name__=='__main__':unittest.main()
