"""Synthetic verifier controls only; these never create native qualification."""
from pathlib import Path
from copy import deepcopy
import hashlib,importlib.util,json,sys,tempfile,unittest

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
            row={'native_connection_registered':True,'native_connection_current_listener':True,'native_actual_player_ticks':20,'native_source_arena_real_enclosure':True,'native_source_arena_feet_y':64,'schema':1,'status':'passed','stage':stage,'source':self.source,'run':self.host['run'],'owner':self.owner,
                 'pid':i+1,'process_started':f'2026-12-10T20:00:0{i}Z','world':str(self.output/'native-world'),'learned':'original-native-skill',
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
                 'development':'beginner','controlled_mastery_fixture':False,
                 'gravity_paid_native_mana':20,'gravity_paid_native_debit':20,'gravity_actual_body_displacement':1.2,'gravity_first_motion_after_native_ticks':7,
                 'gravity_source_and_control_released':True,'gravity_input_replay_rejected':True,'gravity_original_ai_and_flags_preserved':True,
                 'prison_paid_native_mana':100,'prison_paid_native_debit':100,'prison_native_counter_hit':True,
                 'prison_source_control_capacity_released':True,'prison_blocked_muzzle_rejected_without_payment':True,'prison_living_death_events':0,'prison_core_native_health_before':60,
                 'shortcut_paid_native_mana':20,'shortcut_paid_native_debit':20,'shortcut_actual_displacement':3,'shortcut_observer_saw_pre_movement_position':True,
                 'shortcut_source_and_capacity_released':True,'shortcut_original_world_preserved':True,'shortcut_input_replay_rejected':True,
                 'precision_paid_native_mana':40,'precision_paid_native_debit':40,'precision_actual_origin':{'x':0,'y':64,'z':0},
                 'precision_actual_destination':{'x':0,'y':64.005,'z':4.7},'precision_actual_aim_point':{'x':0,'y':64,'z':5},
                 'precision_actual_displacement':(4.7**2+.005**2)**.5,'precision_held_native_ticks':6,'precision_original_event':'03e6357d-2067-42af-8dfe-ef48b8700d9c',
                 'precision_actual_raw_before':'.Original,','precision_actual_raw_after':'.Original,','precision_actual_settings_before':13,'precision_actual_settings_after':13,
                 'precision_unopened_cancelled_release_without_effect':True,'precision_actual_aimed_supported_destination':True,'precision_exact_custody_capacity_cleanup':True,'precision_both_replays_rejected':True,
                 'evasion_preparation_only':True,'evasion_preparation_native_price':20,'evasion_preparation_kind':'STEP','evasion_retired_projectile_invalidates_snapshot':True,
                 'evasion_paid_native_mana':20,'evasion_paid_native_debit':20,'evasion_actual_displacement':1.25,'evasion_native_recovery_ticks':20,
                 'evasion_observer_saw_pre_movement_position':True,'evasion_real_arrow_passed_old_body':True,'evasion_source_and_capacity_released':True,
                 'evasion_disabled_real_arrow_health_lost':2,'evasion_disabled_no_free_defense_or_payment':True,
                 'evasion_native_walking_input_displacement':.2,'evasion_native_walking_direction_preserved':True,'evasion_changed_world_geometry_veto_without_effect':True,
                 'evasion_actual_excluded_native_arrow':'eaec965e-5d0e-4d61-83f0-3bc5c5f1c3eb','evasion_unreachable_original_arrow_excluded_without_effect':True,'evasion_excluded_arrow_mutation_invalidates_snapshot':True,
                 'evasion_actual_defense_tick_phase':'BEFORE_WORLD','evasion_original_learned_root':'sans_emergency_shortcut','evasion_original_alias_clock_preserved':True,
                 'manual_evasion_paid_native_mana':20,'manual_evasion_paid_native_debit':20,'manual_evasion_actual_displacement':1.25,
                 'manual_evasion_real_arrow_missed':True,'manual_evasion_automatic_disabled':True,'manual_evasion_source_capacity_released':True,'manual_evasion_input_replay_rejected':True}
            row.update(manual_settings_original_lease_without_cast=True,manual_settings_replay_and_unknown_rejected=True,manual_settings_exact_choices_restored=True,manual_settings_native_menu_uses_current_session=True,replacement_controls_fresh_nonce_before_settings=True)
            row['basic_resistance_absent_before_job']=True
            row['manifestation_pre_job_tap_refused']=True
            row.update(verdict_original_wheel_choice_without_entitlement=True,verdict_original_unearned_tap_rejected_without_effect=True,verdict_original_authority_choice_restored=True)
            row.update(focus_native_original_reticle_body=True,focus_native_replay_rejected=True,focus_native_clear_without_source_or_debit=True)
            self.rows[stage]=row;self.host['processes'].append({'stage':stage,'pid':i+1,'exit_code':0,'timed_out':False,'native_player_sha256':gate.digest(player)})
        self.save()
    def save(self):
        for stage,row in self.rows.items():gate.write(self.output/(stage+'-result.json'),row)
    def test_source_scene_needs_its_real_enclosed_physical_arena(self):self.rows['reopened']['native_source_arena_real_enclosure']=False;self.rejected()
    def test_manual_settings_need_actual_native_lease_and_no_cast(self):self.rows['adopted']['manual_settings_original_lease_without_cast']=False;self.rejected()
    def test_focus_requires_the_actual_native_reticle_body(self):self.rows['adopted']['focus_native_original_reticle_body']=False;self.rejected()
    def test_focus_replay_cannot_toggle_the_actual_selection(self):self.rows['reopened']['focus_native_replay_rejected']=False;self.rejected()
    def test_focus_clear_cannot_grant_a_paid_source_or_debit(self):self.rows['reopened']['focus_native_clear_without_source_or_debit']=False;self.rejected()
    def test_manual_settings_cannot_drop_unknown_field_or_replay_checks(self):self.rows['reopened']['manual_settings_replay_and_unknown_rejected']=False;self.rejected()
    def test_manual_settings_cannot_silently_reset_other_choices(self):self.rows['adopted']['manual_settings_exact_choices_restored']=False;self.rejected()
    def test_adopted_menu_cannot_use_retired_legacy_controls(self):self.rows['reopened']['manual_settings_native_menu_uses_current_session']=False;self.rejected()
    def test_authority_selection_cannot_stand_in_for_entitlement(self):self.rows['adopted']['verdict_original_wheel_choice_without_entitlement']=False;self.rejected()
    def test_unearned_verdict_requires_actual_no_effect_refusal(self):self.rows['adopted']['verdict_original_unearned_tap_rejected_without_effect']=False;self.rejected()
    def test_no_premature_resistance(self):self.rows['adopted']['basic_resistance_absent_before_job']=1;self.rejected()
    def test_no_premature_manifestation(self):self.rows['reopened']['manifestation_pre_job_tap_refused']=False;self.rejected()
    def test_authority_choice_must_be_restored_by_original_input(self):self.rows['reopened']['verdict_original_authority_choice_restored']=False;self.rejected()
    def test_new_body_custody_cannot_replace_fresh_controls_nonce(self):self.rows['reopened']['replacement_controls_fresh_nonce_before_settings']=False;self.rejected()
    def test_advanced_stationary_bone_fixture_must_naturally_settle(self):self.advanced();self.rows['reopened']['bone_naturally_stationary_ticks_before_cast']=0;self.rejected()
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
    def test_bone_payment_cannot_be_inferred_from_preparation(self):self.rows['adopted']['bone_paid_native_mana']=0;self.rejected()
    def test_bone_debit_must_match_its_actual_native_receipt(self):self.rows['reopened']['bone_paid_native_debit']=13;self.rejected()
    def test_bone_geometry_alone_is_not_actual_native_damage(self):self.rows['adopted']['bone_paid_damage_facts']=0;self.rejected()
    def test_bone_source_must_release_capacity_and_reject_replay(self):self.rows['adopted']['bone_input_replay_rejected']=False;self.rejected()
    def advanced(self):
        self.host['development']='advanced'
        for row in self.rows.values():row['gaster_persistent_requested_mode']='PURSUE'
        for row in self.rows.values():row.update(development='advanced',controlled_mastery_fixture=True,evasion_original_learned_root='sans_instinctive_dodge')
        for row in self.rows.values():
            row.update(earliest_damage_after_native_ticks=24,titan_actual_both_bodies=['62a11f7e-553f-4017-bd1a-1e68c208c83f','0c82b25c-873d-4a72-9a81-6cf98333c0c8'],
                titan_actual_off_axis_body='0c82b25c-873d-4a72-9a81-6cf98333c0c8',titan_actual_native_frame={'nodes':[dict(kind='TITAN',charge=24,phase='FIRING',age=24,origin=dict(x=0,y=65,z=0),end=dict(x=0,y=65,z=10))]},
                titan_actual_off_axis_bounds=dict(minX=1.2,maxX=1.8,minY=64,maxY=65.8,minZ=9,maxZ=9.6),titan_native_width=4,titan_native_weighted_points=3,
                titan_collateral_paid_native_facts=1,titan_collateral_actual_health_lost=40,titan_original_native_event='222b9255-697c-4589-b6af-0cf7c1f94a24',
                titan_actual_wide_hit_not_standard=True,titan_no_early_native_damage=True,titan_explicit_choices_restored_after_cleanup=True)

    def test_advanced_synthetic_control_does_not_claim_earned_mastery(self):
        self.advanced();self.save();self.assertEqual(gate.verify_results(self.output,self.host)['distinct_native_processes'],3)
    def test_titan_cannot_be_multiple_standard_heads(self):self.advanced();self.rows['adopted']['titan_actual_native_frame']['nodes'][0]['kind']='STANDARD';self.rejected()
    def test_titan_must_finish_all_native_charge_ticks(self):self.advanced();self.rows['adopted']['earliest_damage_after_native_ticks']=8;self.rejected()
    def test_titan_must_pay_full_shared_weight(self):self.advanced();self.rows['reopened']['titan_native_weighted_points']=1;self.rejected()
    def test_titan_needs_actual_distinct_native_bodies(self):self.advanced();self.rows['adopted']['titan_actual_both_bodies']*=0;self.rejected()
    def test_titan_wide_visual_alone_cannot_prove_native_damage(self):self.advanced();self.rows['adopted']['titan_collateral_actual_health_lost']=0;self.rejected()
    def test_titan_must_preserve_real_native_paid_facts(self):self.advanced();self.rows['adopted']['titan_collateral_paid_native_facts']=0;self.rejected()
    def test_titan_body_already_inside_standard_width_is_rejected(self):self.advanced();self.rows['adopted']['titan_actual_off_axis_bounds'].update(minX=-.3,maxX=.3);self.rejected()
    def test_actual_native_titan_surface_hit_does_not_require_body_center_inside(self):
        self.advanced()
        for row in self.rows.values():
            row['titan_actual_native_frame']['nodes'][0].update(origin=dict(x=2.10009765625,y=66.800048828125,z=.5),end=dict(x=.5,y=66.35009765625,z=10.5))
            row['titan_actual_off_axis_bounds']=dict(minX=1.699999988079071,maxX=2.300000011920929,minY=64.,maxY=65.95000004768372,minZ=10.199999988079071,maxZ=10.800000011920929)
        self.save();self.assertEqual(gate.verify_results(self.output,self.host)['distinct_native_processes'],3)
    def test_titan_must_prove_a_real_point_in_the_body_not_an_outside_marker(self):
        self.advanced();self.rows['adopted']['titan_actual_off_axis_bounds'].update(minY=60,maxY=60.2);self.rejected()
    def test_titan_cannot_claim_a_body_outside_its_own_width(self):self.advanced();self.rows['adopted']['titan_actual_off_axis_bounds'].update(minX=4.2,maxX=4.8);self.rejected()
    def test_titan_must_restore_only_its_explicit_type_count_choices(self):self.advanced();self.rows['reopened']['titan_explicit_choices_restored_after_cleanup']=False;self.rejected()
    def test_gravity_velocity_without_actual_native_displacement_cannot_pass(self):self.advanced();self.rows['adopted']['gravity_actual_body_displacement']=0;self.rejected()
    def test_gravity_payment_must_match_actual_native_debit(self):self.advanced();self.rows['adopted']['gravity_paid_native_debit']=19;self.rejected()
    def test_gravity_cannot_change_original_ai_or_native_gravity_flags(self):self.advanced();self.rows['reopened']['gravity_original_ai_and_flags_preserved']=False;self.rejected()
    def test_development_fixture_cannot_change_after_reopen(self):self.rows['reopened']['controlled_mastery_fixture']=True;self.rejected()
    def test_prison_core_visibility_alone_is_not_native_counterplay(self):self.advanced();self.rows['adopted']['prison_native_counter_hit']=False;self.rejected()
    def test_prison_break_must_release_its_original_control_and_capacity(self):self.advanced();self.rows['reopened']['prison_source_control_capacity_released']=False;self.rejected()
    def test_prison_cannot_be_an_xp_farming_mob_death(self):self.advanced();self.rows['adopted']['prison_living_death_events']=1;self.rejected()
    def test_prison_break_cannot_refund_its_actual_native_debit(self):self.advanced();self.rows['adopted']['prison_paid_native_debit']=99;self.rejected()
    def test_prison_positive_counterplay_does_not_replace_solid_muzzle_rejection(self):self.advanced();self.rows['adopted']['prison_blocked_muzzle_rejected_without_payment']=False;self.rejected()
    def test_excluded_actual_arrow_cannot_remove_snapshot_dependency(self):self.rows['adopted']['evasion_excluded_arrow_mutation_invalidates_snapshot']=False;self.rejected()
    def test_excluded_actual_arrow_cannot_grant_native_effects(self):self.rows['reopened']['evasion_unreachable_original_arrow_excluded_without_effect']=False;self.rejected()
    def test_projectile_defense_needs_actual_before_world_payment(self):self.rows['adopted']['evasion_actual_defense_tick_phase']='POST_READY_FALLBACK';self.rejected()
    def test_precision_without_real_native_debit_is_rejected(self):self.rows['adopted']['precision_paid_native_debit']=0;self.rejected()
    def test_precision_cancelled_input_cannot_move_or_pay(self):self.rows['adopted']['precision_unopened_cancelled_release_without_effect']=False;self.rejected()
    def test_precision_needs_real_held_input(self):self.rows['reopened']['precision_held_native_ticks']=0;self.rejected()
    def test_precision_cannot_use_an_expired_native_lease(self):self.rows['reopened']['precision_held_native_ticks']=40;self.rejected()
    def test_precision_completed_gesture_cannot_be_replayed(self):self.rows['adopted']['precision_both_replays_rejected']=False;self.rejected()
    def test_precision_cannot_leave_utility_capacity_held(self):self.rows['adopted']['precision_exact_custody_capacity_cleanup']=False;self.rejected()
    def test_precision_cannot_rewrite_native_skills(self):self.rows['reopened']['precision_actual_raw_after']='.Unearned,';self.rejected()
    def test_precision_cannot_rewrite_saved_choices(self):self.rows['reopened']['precision_actual_settings_after']=14;self.rejected()
    def test_precision_summary_must_match_actual_native_coordinates(self):self.rows['adopted']['precision_actual_destination']['x']=3;self.rejected()
    def test_precision_cannot_use_nonfinite_native_coordinates(self):self.rows['adopted']['precision_actual_aim_point']['z']=float('nan');self.rejected()
    def test_precision_cannot_relabel_quick_shortcut(self):self.rows['adopted']['precision_actual_destination']['z']=3;self.rejected()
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
    def test_complete_synthetic_learning_control_is_only_a_verifier_control(self):self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'learning')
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

class SansOriginalNativeJobEvidenceTests(unittest.TestCase):
    """Synthetic gate negatives only; never create a real quest/certificate."""
    def setUp(self):
        self.base=SansNativeJourneyEvidenceTests('test_complete_synthetic_control_only');self.base.setUp();self.addCleanup(self.base.doCleanups)
        self.output=self.base.output;self.host=self.base.host;self.rows=self.base.rows;self.host['scenario']='native-job'
        ids=iter(str(__import__('uuid').UUID(int=n)) for n in range(100,110));enemies={name:[next(ids) for _ in range(count)] for name,count in [('GASTER',2),('BONES',2),('GRAVITY',1),('EVASION',1),('COMBINED',3),('GUARDIAN',1)]}
        for stage,row,process in zip(gate.STAGES,self.rows.values(),self.host['processes']):
            row['native_job_input_phase']='ORIGINAL_SERVER_PRE_TICK'
            log=self.output/(stage+'-console.log');log.write_bytes(('synthetic-native-job-'+stage).encode());process['log_sha256']=gate.digest(log)
            row.update(native_job_seed_original_level_owner=True,native_job_seed_original_point_investment=113,native_job_seed_real_stat_budget={'level':40,'strength':40,'agility':40,'perception':40,'vitality':93,'intelligence':100,'durability':40,'unspent_points':7},qualification_scenario='native-job',native_job_weaponless=True,native_job_completed_certificate_rejected_during_custody_retirement=True,native_job_actual_claim_after_fresh_custody=True,native_job_observations=[{'points':0}],native_job_original_entry=True,native_job_original_quest_defeated=True,
                       native_job_original_return_portal=True,native_job_no_premature_claim=True,native_job_original_quest_points=30,native_job_original_required_points=30,
                       native_job_actual_paid_hits=20,native_job_actual_paid_damage=1000,native_job_original_eligibility_reopened=True,native_job_six_real_chambers=True,
                       native_job_basic_resistance_after_claim=True,
                       native_job_durable_after_claim_no_replay=True,
                       native_job_original_selection_and_finish=True,native_job_no_authority_grant=True,native_job_actual_identity='huntersgates:soul_warden',native_job_actual_job=2,
                       native_job_actual_chambers=list(enemies),native_job_original_chamber_enemies=deepcopy(enemies))
        row=self.rows['reopened']
        root,upkeep,source=(str(__import__('uuid').UUID(int=n)) for n in (400,401,402))
        row.update(manifest_root=dict(event=root,source=source,tick=120,before=300,after=200,paid=100),
                   manifest_upkeep=dict(event=upkeep,source=source,tick=140,before=200,after=100,paid=100),
                   manifest_dismissed_without_refund=True,native_job_actual_root_mana_receipts=[dict(source_ability='sans_authority',actor=row['owner'],event=root,observed_native_server_tick=120,actual_paid_mana=100)])
        self.base.save()
    def rejected(self):
        self.base.save()
        with self.assertRaises((ValueError,KeyError)):gate.verify_results(self.output,self.host)
    def test_complete_synthetic_native_job_is_only_a_verifier_control(self):self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'native-job')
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
    def test_job_requires_basic_resistance(self):del self.rows['reopened']['native_job_basic_resistance_after_claim'];self.rejected()
    def test_job_requires_checkpoint_and_no_second_claim(self):self.rows['reopened']['native_job_durable_after_claim_no_replay']=False;self.rejected()
    def test_manifest_replay(self):self.rows['reopened']['manifest_upkeep']['event']=self.rows['reopened']['manifest_root']['event'];self.rejected()
    def test_manifest_replacement(self):self.rows['reopened']['manifest_upkeep']['source']=self.rows['reopened']['owner'];self.rejected()
    def test_manifest_late_payment(self):self.rows['reopened']['manifest_upkeep']['tick']+=1;self.rejected()
    def test_manifest_refund(self):self.rows['reopened']['manifest_dismissed_without_refund']=False;self.rejected()
    def test_manifest_unpaid(self):self.rows['reopened']['manifest_upkeep']['after']=200;self.rejected()
    def test_manifest_foreign_actor(self):self.rows['reopened']['native_job_actual_root_mana_receipts'][0]['actor']='other';self.rejected()
    def test_job_cannot_issue_last_judgment_authority(self):self.rows['reopened']['native_job_no_authority_grant']=False;self.rejected()
    def test_job_path_must_be_weaponless_without_deleting_owned_items(self):self.rows['adopted']['native_job_weaponless']=False;self.rejected()
    def test_job_inputs_must_use_the_original_native_pre_tick_phase(self):self.rows['adopted']['native_job_input_phase']='MANUAL_BODY_TICK';self.rejected()
    def test_real_certificate_cannot_bypass_retired_original_actor_custody(self):self.rows['reopened']['native_job_completed_certificate_rejected_during_custody_retirement']=False;self.rejected()
    def test_claim_requires_new_actual_native_custody_after_retirement(self):self.rows['reopened']['native_job_actual_claim_after_fresh_custody']=False;self.rejected()
    def test_level_field_without_original_automatic_stats_is_not_a_valid_profile(self):self.rows['seed']['native_job_seed_original_level_owner']=False;self.rejected()
    def test_stat_fixture_cannot_mint_available_points(self):self.rows['seed']['native_job_seed_real_stat_budget']['unspent_points']=120;self.rejected()

class SansNativeMeleeEvidenceTests(unittest.TestCase):
    """Synthetic rejection controls only; native attacks are required on CI."""
    def setUp(self):
        self.base=SansNativeJourneyEvidenceTests('test_complete_synthetic_control_only');self.base.setUp();self.addCleanup(self.base.doCleanups)
        self.output=self.base.output;self.host=self.base.host;self.rows=self.base.rows;self.host['scenario']='melee'
        skills=['Bone Barrage','Hunter Shortcut','Gaster Blaster','Hunter Emergency Shortcut','Hunter Soul Grip'];serialized=','.join(skills)+','
        resources={'level':10,'points':7,'job':0,'mp':800,'maximum':1100}
        self.rows['seed']['native_seed_skill_canonicalization']={'original_owner':'JobSkillManager.syncJobSkills',
                'before_format':'.'+serialized,'after_format':serialized,'before_skills':skills.copy(),'after_skills':skills.copy(),
                'before_resources':resources.copy(),'after_resources':resources.copy(),
                'post_join_format':'.'+serialized,'saved_format':'.'+serialized,'post_join_skills':skills.copy()}
        for index,(stage,row,process) in enumerate(zip(gate.STAGES,self.rows.values(),self.host['processes'])):
            row['learned']='.'+serialized
            first=dict(owner=row['owner'],body=400+index,world='minecraft:overworld',nativeTick=80,playerTick=0,
                       learned=serialized if stage=='seed' else '.'+serialized,level=10,job=0,points=7,mana=800,maximum=1100,sources=0,revision=0)
            joined=dict(first,learned='.'+serialized)
            saved=dict(joined,nativeTick=180,playerTick=100)
            row.update(melee_native_before_join=first,melee_original_join_serialization=dict(originalOwner='net.minecraft.server.players.PlayerList.placeNewPlayer',before=first.copy(),after=joined,invocation=1),
                       melee_original_skill_serializations=[],melee_native_before_save=saved,melee_native_after_save_and_close=saved.copy())
            enemy=str(__import__('uuid').UUID(int=900+index));log=self.output/(stage+'-console.log');log.write_bytes(('synthetic-melee-'+stage).encode());process['log_sha256']=gate.digest(log)
            row.update(melee_actual_defense_tick_phase='BEFORE_WORLD',qualification_scenario='melee',melee_original_enemy=enemy,melee_paid_native_mana=20,melee_paid_native_debit=20,melee_actual_displacement=1.25,
                       melee_default_runtime_present_before_payment=True,ordinary_mastery_no_optional_observer=True,ordinary_mastery_actual_health_lost=12,ordinary_mastery_paid_native_mana=20,
                       ordinary_mastery_before_tick=-1,ordinary_mastery_after_tick=100,ordinary_mastery_original_evidence_changed=True,
                       ordinary_karma_before=0,ordinary_karma_after=1.2,ordinary_karma_original_confirmed_damage_only=True,
                       hostile_karma_actual_native_hit=True,hostile_karma_after=.3,hostile_karma_paid_outgoing_after=0,hostile_karma_fabricated_entry_rejected=True,
                       legacy_native_chance_dodge_retired=True,legacy_native_chance_dodge_actual_calls=1,legacy_native_chance_dodge_caller_entry_rejected=True,
                       melee_root_motion_native_tick=100,melee_root_motion_original_body=enemy,melee_root_motion_per_tick=[.1,.2,.3,.4],melee_root_motion_original_observation=True,
                       melee_full_observed_contact_ticks=4,melee_original_observation_scope_retired=True,
                       melee_original_attack_clock=3,melee_original_recovery=20,melee_actual_native_enemy_ticks=10,melee_positive_no_native_health_loss=True,
                       melee_disabled_actual_health_lost=3,melee_disabled_original_incoming_events=1,melee_original_automatic_preference_restored=True,
                       melee_disabled_no_payment_or_free_defense=True,melee_original_ai_physics_and_damage_preserved=True,
                       melee_ordinary_native_sync_unmodified=True,melee_paid_sync_scope_retired=True,melee_paid_step_no_owner_velocity_packet=True,
                       melee_native_relative_step_packet={'teleport_id':3,'relative_axes':['X','Y','Z'],'wire_delta':{'x':1.25,'y':0,'z':0},'actual_delta':{'x':1.25,'y':0,'z':0},'original_native_acknowledged':True},
                       melee_actual_paid_movement={'nativeTick':100,'kind':'STEP','origin':{'x':.5,'y':64,'z':.5},'positionAfter':{'x':1.75,'y':64,'z':.5},'moved':True,'result':'CURRENT','originalThreatSources':[enemy]})
        self.base.save()
    def rejected(self):
        self.base.save()
        with self.assertRaises(ValueError):gate.verify_results(self.output,self.host)
    def observed_raw_removal(self):
        row=self.rows['adopted'];raw=row['learned'];a=dict(row['melee_native_before_save'],nativeTick=160,playerTick=80)
        b=dict(a,learned=raw[1:]);row['melee_original_skill_serializations']=[dict(originalOwner='net.solocraft.util.JobSkillManager.syncJobSkills',before=a,after=b,invocation=2)]
        row['melee_native_before_save']['learned']=raw[1:];row['melee_native_after_save_and_close']['learned']=raw[1:]
        reopened=self.rows['reopened'];reopened['learned']=raw[1:];reopened['melee_native_before_join']['learned']=raw[1:];reopened['melee_original_join_serialization']['before']['learned']=raw[1:]
        return row
    def test_observed_native_raw_removal_and_exact_next_load(self):
        self.observed_raw_removal();self.base.save();self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'melee')
    def test_unobserved_native_raw_removal_is_rejected(self):self.observed_raw_removal()['melee_original_skill_serializations']=[];self.rejected()
    def test_formatter_caller_string_is_rejected(self):self.observed_raw_removal()['melee_original_skill_serializations'][0]['originalOwner']='caller';self.rejected()
    def test_formatter_foreign_body_is_rejected(self):self.observed_raw_removal()['melee_original_skill_serializations'][0]['after']['body']=999;self.rejected()
    def test_formatter_resource_change_is_rejected(self):self.observed_raw_removal()['melee_original_skill_serializations'][0]['after']['mana']+=1;self.rejected()
    def test_formatter_skill_grant_is_rejected(self):self.observed_raw_removal()['melee_original_skill_serializations'][0]['after']['learned']+='Foreign,';self.rejected()
    def test_formatter_skill_reordering_is_rejected(self):
        row=self.observed_raw_removal();row['melee_original_skill_serializations'][0]['after']['learned']='Hunter Shortcut,Bone Barrage,';self.rejected()
    def test_formatter_point_change_is_rejected(self):self.observed_raw_removal()['melee_original_skill_serializations'][0]['after']['points']=8;self.rejected()
    def test_formatter_future_clock_is_rejected(self):
        row=self.observed_raw_removal();tx=row['melee_original_skill_serializations'][0];tx['before']['nativeTick']=tx['after']['nativeTick']=200;self.rejected()
    def test_formatter_future_player_clock_is_rejected(self):
        tx=self.observed_raw_removal()['melee_original_skill_serializations'][0];tx['before']['playerTick']=tx['after']['playerTick']=101;self.rejected()
    def test_formatter_multiple_sentinels_are_rejected(self):self.observed_raw_removal()['melee_original_skill_serializations'][0]['before']['learned']='..Foreign,';self.rejected()
    def test_save_close_raw_change_is_rejected(self):self.rows['adopted']['melee_native_after_save_and_close']['learned']='foreign';self.rejected()
    def test_next_load_cannot_normalize_predecessor_bytes(self):
        self.observed_raw_removal();self.rows['reopened']['melee_native_before_join']['learned']=self.rows['seed']['learned'];self.rejected()
    def test_missing_actual_join_evidence_is_rejected(self):self.rows['adopted']['melee_original_join_serialization']['originalOwner']='caller';self.rejected()
    def test_native_loaded_baseline_cannot_be_replaced_with_later_raw(self):
        row=self.observed_raw_removal();row['learned']=row['melee_native_before_save']['learned'];self.rejected()
    def test_replayed_formatter_clock_is_rejected(self):
        row=self.observed_raw_removal();row['melee_original_skill_serializations']*=2;self.rejected()
    def test_two_actual_original_join_calls_at_same_native_clock_are_distinct(self):
        row=self.rows['adopted'];join=row['melee_original_join_serialization'];join['invocation']=3
        a=join['before'].copy();b=dict(a,learned=a['learned'][1:])
        row['melee_original_skill_serializations']=[dict(originalOwner='net.solocraft.util.JobSkillManager.syncJobSkills',before=a.copy(),after=b.copy(),invocation=i) for i in (1,2)]
        self.base.save();self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'melee')
    def test_original_join_invocation_cannot_be_reused_as_formatter(self):self.observed_raw_removal()['melee_original_skill_serializations'][0]['invocation']=1;self.rejected()
    def test_nonpositive_original_formatter_order_is_rejected(self):self.observed_raw_removal()['melee_original_skill_serializations'][0]['invocation']=0;self.rejected()
    def test_inside_join_formatter_cannot_explain_later_changed_raw(self):
        row=self.observed_raw_removal();tx=row['melee_original_skill_serializations'][0];join=row['melee_original_join_serialization'];join['invocation']=3;tx['invocation']=1
        tx['before']['nativeTick']=tx['after']['nativeTick']=join['before']['nativeTick'];tx['before']['playerTick']=tx['after']['playerTick']=join['before']['playerTick'];self.rejected()
    def test_complete_synthetic_melee_is_only_a_verifier_control(self):self.assertEqual(gate.verify_results(self.output,self.host)['scenario'],'melee')
    def test_seed_formatting_cannot_come_from_a_caller_string_rewrite(self):self.rows['seed']['native_seed_skill_canonicalization']['original_owner']='caller';self.rejected()
    def test_seed_formatting_cannot_add_or_remove_a_native_skill(self):self.rows['seed']['native_seed_skill_canonicalization']['after_skills'].append('unearned');self.rejected()
    def test_seed_formatting_cannot_change_native_resources(self):self.rows['seed']['native_seed_skill_canonicalization']['after_resources']['points']=8;self.rejected()
    def test_seed_formatting_cannot_change_more_than_the_original_sentinel(self):self.rows['seed']['native_seed_skill_canonicalization']['before_format']='foreign';self.rejected()
    def test_seed_native_login_cannot_change_exact_skill_bytes(self):self.rows['seed']['native_seed_skill_canonicalization']['post_join_format']='foreign';self.rejected()
    def test_seed_saved_bytes_cannot_borrow_an_earlier_serializer_snapshot(self):self.rows['seed']['native_seed_skill_canonicalization']['saved_format']=self.rows['seed']['native_seed_skill_canonicalization']['after_format'];self.rejected()
    def test_old_arrow_scene_cannot_replace_actual_melee(self):self.rows['adopted']['qualification_scenario']='combat';self.rejected()
    def test_melee_defense_needs_actual_before_world_payment(self):self.rows['reopened']['melee_actual_defense_tick_phase']='POST_READY_FALLBACK';self.rejected()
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
    def test_adopted_defense_cannot_retain_free_native_chance_immunity(self):self.rows['adopted']['legacy_native_chance_dodge_retired']=False;self.rejected()
    def test_retirement_requires_an_actual_original_native_call(self):self.rows['reopened']['legacy_native_chance_dodge_actual_calls']=0;self.rejected()
    def test_direct_call_cannot_fabricate_native_retirement(self):self.rows['adopted']['legacy_native_chance_dodge_caller_entry_rejected']=False;self.rejected()
    def test_mastery_proof_cannot_install_the_optional_observer(self):self.rows['reopened']['ordinary_mastery_no_optional_observer']=False;self.rejected()
    def test_mastery_tick_alone_cannot_substitute_for_existing_evidence(self):self.rows['adopted']['ordinary_mastery_original_evidence_changed']=False;self.rejected()
    def test_mastery_proof_requires_actual_paid_useful_damage(self):self.rows['reopened']['ordinary_mastery_actual_health_lost']=0;self.rejected()
    def test_mastery_proof_requires_new_native_outcome_tick(self):self.rows['adopted']['ordinary_mastery_after_tick']=-1;self.rejected()
    def test_absolute_sync_cannot_claim_preserved_client_momentum(self):self.rows['adopted']['melee_native_relative_step_packet']['relative_axes']=[];self.rejected()
    def test_relative_zero_offsets_cannot_claim_real_client_displacement(self):self.rows['reopened']['melee_native_relative_step_packet']['wire_delta']['x']=0;self.rejected()
    def test_copied_other_motion_packet_cannot_qualify(self):self.rows['adopted']['melee_native_relative_step_packet']['wire_delta']['x']=2.5;self.rejected()
    def test_sync_must_keep_original_native_ack(self):self.rows['reopened']['melee_native_relative_step_packet']['original_native_acknowledged']=False;self.rejected()
    def test_ordinary_native_teleports_cannot_be_rewritten(self):self.rows['adopted']['melee_ordinary_native_sync_unmodified']=False;self.rejected()
    def test_nonfinite_motion_cannot_qualify(self):self.rows['adopted']['melee_actual_paid_movement']['positionAfter']['x']=float('nan');self.rejected()
    def test_paid_sync_cannot_leak_into_the_next_native_teleport(self):self.rows['reopened']['melee_paid_sync_scope_retired']=False;self.rejected()
    def test_step_must_not_overwrite_owner_velocity_after_relative_sync(self):self.rows['adopted']['melee_paid_step_no_owner_velocity_packet']=False;self.rejected()
    def test_native_karma_must_have_actual_confirmed_damage(self):self.rows['adopted']['ordinary_karma_original_confirmed_damage_only']=False;self.rejected()
    def test_evasion_cannot_fabricate_paid_damage_karma(self):self.rows['adopted']['ordinary_karma_before']=2;self.rejected()
    def test_karma_cannot_exceed_actual_paid_health_lost(self):self.rows['reopened']['ordinary_karma_after']=3;self.rejected()
    def test_native_karma_cannot_be_nonfinite(self):self.rows['reopened']['ordinary_karma_after']=float('inf');self.rejected()
    def test_hostile_action_requires_original_native_damage(self):self.rows['adopted']['hostile_karma_actual_native_hit']=False;self.rejected()
    def test_hostile_action_cannot_be_paid_outgoing_damage(self):self.rows['adopted']['hostile_karma_paid_outgoing_after']=1;self.rejected()
    def test_hostile_action_rejects_caller_created_entry(self):self.rows['adopted']['hostile_karma_fabricated_entry_rejected']=False;self.rejected()
    def test_hostile_action_cannot_exceed_real_incoming_damage(self):self.rows['reopened']['hostile_karma_after']=2;self.rejected()
    def test_hostile_action_cannot_be_nonfinite(self):self.rows['reopened']['hostile_karma_after']=float('nan');self.rejected()
    def test_melee_root_motion_requires_original_native_observation(self):self.rows['adopted']['melee_root_motion_original_observation']=False;self.rejected()
    def test_zero_velocity_cannot_stand_in_for_authored_native_movement(self):self.rows['reopened']['melee_root_motion_per_tick']=[0,0,0,0];self.rejected()
    def test_native_root_motion_cannot_be_copied_from_another_body(self):self.rows['adopted']['melee_root_motion_original_body']=self.base.owner;self.rejected()
    def test_native_root_motion_must_match_the_actual_paid_native_tick(self):self.rows['reopened']['melee_root_motion_native_tick']=99;self.rejected()
    def test_first_contact_only_cannot_qualify_the_whole_swing(self):self.rows['adopted']['melee_full_observed_contact_ticks']=3;self.rejected()
    def test_automatic_observation_cannot_leak_beyond_its_original_cast(self):self.rows['reopened']['melee_original_observation_scope_retired']=False;self.rejected()
    def test_root_motion_cannot_expand_the_existing_eight_tick_boundary(self):self.rows['adopted']['melee_root_motion_per_tick']=[.1]*9;self.rejected()

if __name__=='__main__':unittest.main()
