"""Parser controls only. Generated PNGs are not gameplay/render evidence."""
from pathlib import Path
import copy,importlib.util,struct,sys,tempfile,unittest,zlib

TOOLS=Path(__file__).resolve().parents[1]/'tools'
sys.path.insert(0,str(TOOLS))
import run_sans_rendered_client as rendered
import prepare_sans_x11_keys as xkeys

def chunk(kind,data):return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data)&0xffffffff)

def fixture(width=1280,height=720,uniform=False):
    header=struct.pack('>IIBBBBB',width,height,8,2,0,0,0)
    row=(bytes(width*3) if uniform else bytes(i%251 for i in range(width*3)))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',header)+chunk(b'IDAT',zlib.compress((b'\0'+row)*height))+chunk(b'IEND',b'')

class OriginalRenderedPngControls(unittest.TestCase):
    def check(self,data,valid=False):
        with tempfile.TemporaryDirectory() as directory:
            path=Path(directory)/'parser-fixture.png';path.write_bytes(data)
            if valid:self.assertRegex(rendered.png(path),r'^[0-9a-f]{64}$')
            else:
                with self.assertRaises(ValueError):rendered.png(path)

    def test_bounded_complete_parser_fixture(self):self.check(fixture(),True)
    def test_old_small_window_does_not_qualify_gui2(self):self.check(fixture(960,540))
    def test_uniform_empty_frame_is_rejected(self):self.check(fixture(uniform=True))
    def test_truncated_native_pixels_are_rejected(self):self.check(fixture()[:-20])
    def test_modified_crc_is_rejected(self):
        data=bytearray(fixture());data[29]^=1;self.check(data)
    def test_trailing_content_is_rejected(self):self.check(fixture()+b'copied evidence')
    def test_duplicate_header_is_rejected(self):
        data=fixture();self.check(data[:33]+data[8:33]+data[33:])
    def test_oversized_inflate_is_rejected_without_expansion(self):
        data=fixture();header=data[:33];pixels=zlib.compress(bytes(5*1024**2))
        self.check(header+chunk(b'IDAT',pixels)+chunk(b'IEND',b''))
    def test_empty_file_is_rejected(self):self.check(b'')
    def test_missing_file_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(ValueError):rendered.png(Path(directory)/'absent.png')

class OriginalXFunctionKeyControls(unittest.TestCase):
    def table(self):return '\n'.join(f'keycode {code} = {name}' for code,name in xkeys.EXPECTED.items())
    def test_complete_synthetic_layout_is_only_a_parser_control(self):self.assertEqual(len(xkeys.verify(self.table())),12)
    def test_missing_original_function_key_is_rejected(self):
        with self.assertRaises(ValueError):xkeys.verify('\n'.join(self.table().splitlines()[1:]))
    def test_wrong_key_symbol_is_rejected(self):
        with self.assertRaises(ValueError):xkeys.verify(self.table().replace('= F13','= XF86Tools'))
    def test_duplicate_native_keycode_is_rejected(self):
        with self.assertRaises(ValueError):xkeys.verify(self.table()+'\nkeycode 191 = F13')
    def test_out_of_range_native_keycode_is_rejected(self):
        with self.assertRaises(ValueError):xkeys.keymap('keycode 999 = F13')
    def test_error_output_cannot_be_a_keymap(self):
        with self.assertRaises(ValueError):xkeys.keymap('xmodmap: unable to open display')

class OriginalXClientCommandControls(unittest.TestCase):
    """Closed argv schema only; never executes Gradle, X11 or Minecraft."""
    source='0'*40
    owner='00000000-0000-0000-0000-000000000001'
    def fixture(self,variant='standard'):
        marker=dict(source=self.source,owner=self.owner,visual_variant=variant,native_development='advanced' if variant=='titan' else 'beginner')
        command=['./gradlew','--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true',
                 '-PsansRangedClientOwner='+self.owner,'-PsansRangedClientVariant='+variant,':runSansRangedClient']
        return command,marker
    def reject(self,change,variant='standard'):
        command,marker=self.fixture(variant);change(command,marker)
        with self.assertRaises((ValueError,KeyError,TypeError)):xkeys.client_command(command,marker,self.source,variant)
    def test_exact_standard_command_is_only_a_parser_control(self):
        command,marker=self.fixture();self.assertEqual(xkeys.client_command(command,marker,self.source,'standard'),command)
    def test_exact_titan_command_is_only_a_parser_control(self):
        command,marker=self.fixture('titan');self.assertEqual(xkeys.client_command(command,marker,self.source,'titan'),command)
    def test_old_command_without_explicit_variant_is_rejected(self):self.reject(lambda c,m:c.pop(7))
    def test_extra_arbitrary_task_is_rejected(self):self.reject(lambda c,m:c.append(':runClient'))
    def test_other_client_task_is_rejected(self):self.reject(lambda c,m:c.__setitem__(8,':runClient'))
    def test_other_executable_is_rejected(self):self.reject(lambda c,m:c.__setitem__(0,'python'))
    def test_other_gradle_path_is_rejected(self):self.reject(lambda c,m:c.__setitem__(0,'../gradlew'))
    def test_changed_heap_guard_is_rejected(self):self.reject(lambda c,m:c.__setitem__(3,'-Dorg.gradle.jvmargs=-Xmx16g'))
    def test_extra_jvm_argument_is_rejected(self):self.reject(lambda c,m:c.append('-Dsome.override=true'))
    def test_parallel_override_is_rejected(self):self.reject(lambda c,m:c.__setitem__(4,'-Dorg.gradle.parallel=true'))
    def test_changed_worker_guard_is_rejected(self):self.reject(lambda c,m:c.__setitem__(2,'--max-workers=8'))
    def test_daemon_cannot_replace_the_owned_launch(self):self.reject(lambda c,m:c.__setitem__(1,'--daemon'))
    def test_changed_pack_profile_is_rejected(self):self.reject(lambda c,m:c.__setitem__(5,'-PfullPackRuntime=false'))
    def test_another_owner_cannot_borrow_the_marker(self):self.reject(lambda c,m:c.__setitem__(6,'-PsansRangedClientOwner=00000000-0000-0000-0000-000000000002'))
    def test_another_variant_cannot_borrow_the_marker(self):self.reject(lambda c,m:c.__setitem__(7,'-PsansRangedClientVariant=titan'))
    def test_wrong_marker_variant_is_rejected(self):self.reject(lambda c,m:m.update(visual_variant='titan'))
    def test_wrong_marker_development_is_rejected(self):self.reject(lambda c,m:m.update(native_development='advanced'))
    def test_titan_requires_advanced_original_input(self):self.reject(lambda c,m:m.update(native_development='beginner'),'titan')
    def test_foreign_source_marker_is_rejected(self):self.reject(lambda c,m:m.update(source='1'*40))
    def test_noncanonical_owner_is_rejected(self):self.reject(lambda c,m:m.update(owner='00000000000000000000000000000001'))
    def test_unknown_variant_is_rejected(self):
        command,marker=self.fixture()
        with self.assertRaises(ValueError):xkeys.client_command(command,marker,self.source,'other')
    def test_invalid_source_is_rejected(self):
        command,marker=self.fixture()
        with self.assertRaises(ValueError):xkeys.client_command(command,marker,'not-a-source','standard')

class OriginalAerialObservationControls(unittest.TestCase):
    """Synthetic schema/negative controls ONLY, never actual payment/physics evidence."""
    owner='00000000-0000-0000-0000-000000000001'
    def fixture(self):
        def vec(x=0,y=0,z=0):return dict(x=x,y=y,z=z)
        arrow='00000000-0000-0000-0000-000000000002'
        motion=dict(velocity=vec(y=.3332),grounded=False,gravity=.08,noGravity=False,noPhysics=False,invulnerable=False)
        moved=dict(nativeTick=102,kind='AERIAL_STEP',result='CURRENT',workBefore=200,workAfter=400,origin=vec(y=81),destination=vec(1.25,81),positionAfter=vec(1.25,81),moved=True,originalThreatSources=[arrow],motionBefore=copy.deepcopy(motion),motionAfter=copy.deepcopy(motion))
        baseline=dict(owner=self.owner,body=42,tick=100,level=10,job=0,points=7,learned='.Hunter Emergency Shortcut,',revision=13,quantity=1,blasterType='AUTO');prior=copy.deepcopy(baseline);prior['learned']='Hunter Emergency Shortcut,'
        return dict(native_between_actions_serializer_samples=[],visual_variant='standard',aerial_original_learned_root=dict(id='sans_emergency_shortcut',native_name='Hunter Emergency Shortcut',actual_learned=True,actual_native_available=True),
                    aerial_original_arrow=dict(uuid=arrow,position=vec(0,82,5),velocity=vec(0,0,-1.25),gravity=.05,no_gravity=False,native_tick=100),
                    aerial_movement=moved,captures={'aerial-dodge':dict(actual_movement=copy.deepcopy(moved),original_arrow_uuid=arrow,client_tick=120,actual_client_position=vec(1.25,81.4),actual_client_velocity=vec(y=.1),actual_client_on_ground=False,actual_client_gravity=.08,actual_client_no_gravity=False,actual_client_no_physics=False,actual_client_flying=False,actual_client_invulnerable=False,camera='THIRD_PERSON_BACK',native_screen='none')},
                    aerial_receipts=[dict(event='00000000-0000-0000-0000-000000000003',source_ability='sans_emergency_shortcut',actor=self.owner,paid=20,bank_before=100,bank_after=80,native_tick=1102,native_server_tick=102,native_world_tick_at_commit=1102,native_position_at_payment=vec(y=81),native_velocity_at_payment=vec(y=.3332))],
                    aerial_actual_glfw_jump=True,aerial_jump_press_client_tick=110,aerial_jump_release_client_tick=112,aerial_ground_y=80,aerial_health_before=20,
                    aerial_natural_landing=dict(position=vec(1.25,80),velocity=vec(y=-.0784),on_ground=True,gravity=.08,no_gravity=False,no_physics=False,flying=False,invulnerable=False,health=20,native_tick=110),
                    receipts=[dict(event='00000000-0000-0000-0000-000000000004')],
                    after_paid_visual_native_save_baseline=copy.deepcopy(prior),before_aerial=copy.deepcopy(baseline),after_aerial_native_save_baseline=copy.deepcopy(baseline),aerial_custody_actual_before=copy.deepcopy(baseline),aerial_custody_actual_after=copy.deepcopy(baseline))
    def check_rejected(self,change):
        data=self.fixture();change(data)
        with self.assertRaises((ValueError,KeyError,TypeError)):rendered.verify_aerial(data,self.owner)
    def change_move(self,data,change):
        change(data['aerial_movement']);data['captures']['aerial-dodge']['actual_movement']=copy.deepcopy(data['aerial_movement'])
    def test_complete_synthetic_observation_is_parser_only(self):
        self.assertTrue(rendered.verify_aerial(self.fixture(),self.owner)['actual_natural_landing'])
    def test_world_time_need_not_equal_restarted_server_counter(self):
        data=self.fixture();self.assertNotEqual(data['aerial_receipts'][0]['native_tick'],data['aerial_movement']['nativeTick']);rendered.verify_aerial(data,self.owner)
    def test_world_clock_cannot_replace_same_server_movement_tick(self):self.check_rejected(lambda d:d['aerial_receipts'][0].update(native_server_tick=1102))
    def test_native_receipt_world_time_must_match_actual_world_time(self):self.check_rejected(lambda d:d['aerial_receipts'][0].update(native_world_tick_at_commit=1103))
    def test_raw_native_custody_cannot_compare_a_stale_gaster_snapshot(self):
        data=self.fixture();self.assertNotEqual(data['after_paid_visual_native_save_baseline']['learned'],data['before_aerial']['learned']);rendered.verify_aerial(data,self.owner)
    def test_non_sentinel_between_action_skill_change_is_rejected(self):self.check_rejected(lambda d:d['before_aerial'].update(learned='.Unearned,'))
    def test_missing_actual_assertion_time_custody_sample_is_rejected(self):self.check_rejected(lambda d:d.pop('aerial_custody_actual_after'))
    def test_missing_paid_receipt_is_rejected(self):self.check_rejected(lambda d:d.update(aerial_receipts=[]))
    def test_duplicate_native_payment_is_rejected(self):self.check_rejected(lambda d:d['aerial_receipts'].append(copy.deepcopy(d['aerial_receipts'][0])))
    def test_wrong_native_alias_is_rejected(self):self.check_rejected(lambda d:d['aerial_receipts'][0].update(source_ability='shortcut'))
    def test_wrong_native_owner_is_rejected(self):self.check_rejected(lambda d:d['aerial_receipts'][0].update(actor='other'))
    def test_replayed_gaster_receipt_is_rejected(self):self.check_rejected(lambda d:d['aerial_receipts'][0].update(event=d['receipts'][0]['event']))
    def test_unmatched_debit_is_rejected(self):self.check_rejected(lambda d:d['aerial_receipts'][0].update(bank_after=100))
    def test_nonfinite_price_is_rejected(self):self.check_rejected(lambda d:d['aerial_receipts'][0].update(paid=float('nan')))
    def test_missing_real_arrow_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m.update(originalThreatSources=[])))
    def test_ground_step_is_not_aerial_evidence(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m.update(kind='STEP')))
    def test_failed_native_movement_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m.update(moved=False)))
    def test_added_vertical_lift_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m['destination'].update(y=82)))
    def test_velocity_reset_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m['motionAfter']['velocity'].update(y=0)))
    def test_no_gravity_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m['motionBefore'].update(noGravity=True)))
    def test_noclip_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m['motionAfter'].update(noPhysics=True)))
    def test_native_invulnerability_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m['motionAfter'].update(invulnerable=True)))
    def test_changed_native_gravity_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m['motionAfter'].update(gravity=.01)))
    def test_grounded_client_image_is_rejected(self):self.check_rejected(lambda d:d['captures']['aerial-dodge'].update(actual_client_on_ground=True))
    def test_unsynchronized_client_image_is_rejected(self):self.check_rejected(lambda d:d['captures']['aerial-dodge']['actual_client_position'].update(x=0))
    def test_missing_physical_jump_is_rejected(self):self.check_rejected(lambda d:d.update(aerial_actual_glfw_jump=False))
    def test_late_arrow_movement_is_rejected(self):self.check_rejected(lambda d:self.change_move(d,lambda m:m.update(nativeTick=120)))
    def test_nonfinite_body_position_is_rejected(self):self.check_rejected(lambda d:d['captures']['aerial-dodge']['actual_client_position'].update(y=float('inf')))
    def test_no_natural_landing_is_rejected(self):self.check_rejected(lambda d:d['aerial_natural_landing'].update(on_ground=False))
    def test_damage_during_dodge_is_rejected(self):self.check_rejected(lambda d:d['aerial_natural_landing'].update(health=19))
    def test_changed_saved_native_progression_is_rejected(self):self.check_rejected(lambda d:d['after_aerial_native_save_baseline'].update(job=1))
    def test_changed_blaster_type_between_actions_is_rejected(self):self.check_rejected(lambda d:d['before_aerial'].update(blasterType='TITAN'))
    def test_changed_blaster_type_during_aerial_is_rejected(self):self.check_rejected(lambda d:d['after_aerial_native_save_baseline'].update(blasterType='TITAN'))
    def test_titan_uses_its_original_learned_instinctive_alias(self):
        data=self.fixture();data['visual_variant']='titan';data['aerial_original_learned_root']=dict(id='sans_instinctive_dodge',native_name='Hunter Instinctive Dodge',actual_learned=True,actual_native_available=True)
        data['aerial_receipts'][0]['source_ability']='sans_instinctive_dodge'
        for key in ('after_paid_visual_native_save_baseline','before_aerial','after_aerial_native_save_baseline','aerial_custody_actual_before','aerial_custody_actual_after'):
            data[key]['learned']=data[key]['learned'].replace('Hunter Emergency Shortcut','Hunter Instinctive Dodge')
        self.assertTrue(rendered.verify_aerial(data,self.owner)['actual_paid_aerial_movement'])
    def test_titan_cannot_borrow_beginner_root(self):self.check_rejected(lambda d:d.update(visual_variant='titan'))
    def test_missing_original_learned_root_observation_is_rejected(self):self.check_rejected(lambda d:d.pop('aerial_original_learned_root'))
    def test_unavailable_original_root_is_rejected(self):self.check_rejected(lambda d:d['aerial_original_learned_root'].update(actual_native_available=False))
    def test_unlearned_original_root_is_rejected(self):self.check_rejected(lambda d:d['aerial_original_learned_root'].update(actual_learned=False))
    def test_wrong_original_native_name_is_rejected(self):self.check_rejected(lambda d:d['aerial_original_learned_root'].update(native_name='Other'))
    def test_forged_learned_observation_cannot_replace_raw_native_list(self):
        self.check_rejected(lambda d:d['before_aerial'].update(learned='.Other,'))



class OriginalInterActionSerializationControls(unittest.TestCase):
    """Synthetic negative parser controls, never original/native acceptance."""
    def fixture(self):
        prior=dict(owner='original',body=42,tick=278,mana=11000,maximum=11000,sources=0,level=10,job=0,points=7,revision=13,quantity=1,blasterType='AUTO',automaticDodge=True,learned='.Bone Barrage,Hunter Emergency Shortcut,')
        before=copy.deepcopy(prior);before.update(tick=282,learned=prior['learned'][1:])
        first=copy.deepcopy(prior);first['tick']=280
        last=copy.deepcopy(before);last['tick']=280
        return dict(native_between_actions_serializer_samples=[dict(originalOwner='net.solocraft.util.JobSkillManager.syncJobSkills',before=first,after=last)]),prior,before
    def reject(self,change):
        result,prior,before=self.fixture();change(result,prior,before)
        with self.assertRaises((ValueError,KeyError,TypeError)):rendered.verify_inter_action_native_format(result,prior,before)
    def tx(self,result):return result['native_between_actions_serializer_samples'][0]
    def test_observed_single_dot_removal_is_parser_only(self):
        result,prior,before=self.fixture();self.assertTrue(rendered.verify_inter_action_native_format(result,prior,before))
    def test_unchanged_raw_skills_need_no_transaction(self):
        result,prior,before=self.fixture();result['native_between_actions_serializer_samples']=[];before['learned']=prior['learned']
        self.assertTrue(rendered.verify_inter_action_native_format(result,prior,before))
    def test_existing_one_dot_restoration_remains_valid(self):
        result,prior,before=self.fixture();result['native_between_actions_serializer_samples']=[];prior['learned']=before['learned'];before['learned']='.'+prior['learned']
        self.assertTrue(rendered.verify_inter_action_native_format(result,prior,before))
    def test_removal_without_original_observation_is_rejected(self):self.reject(lambda r,p,b:r.update(native_between_actions_serializer_samples=[]))
    def test_wrong_native_serializer_is_rejected(self):self.reject(lambda r,p,b:self.tx(r).update(originalOwner='addon.fake'))
    def test_wrong_actual_body_is_rejected(self):self.reject(lambda r,p,b:[s.update(body=43) for s in (self.tx(r)['before'],self.tx(r)['after'])])
    def test_replayed_old_native_tick_is_rejected(self):self.reject(lambda r,p,b:[s.update(tick=240) for s in (self.tx(r)['before'],self.tx(r)['after'])])
    def test_future_native_tick_is_rejected(self):self.reject(lambda r,p,b:[s.update(tick=320) for s in (self.tx(r)['before'],self.tx(r)['after'])])
    def test_unscheduled_native_tick_is_rejected(self):self.reject(lambda r,p,b:[s.update(tick=281) for s in (self.tx(r)['before'],self.tx(r)['after'])])
    def test_mismatched_head_return_tick_is_rejected(self):self.reject(lambda r,p,b:self.tx(r)['after'].update(tick=281))
    def test_original_mana_mutation_is_rejected(self):self.reject(lambda r,p,b:self.tx(r)['after'].update(mana=11001))
    def test_original_setting_mutation_is_rejected(self):self.reject(lambda r,p,b:self.tx(r)['after'].update(automaticDodge=False))
    def test_progression_mutation_even_at_both_boundaries_is_rejected(self):self.reject(lambda r,p,b:[s.update(points=8) for s in (self.tx(r)['before'],self.tx(r)['after'])])
    def test_added_skill_is_rejected(self):self.reject(lambda r,p,b:self.tx(r)['after'].update(learned=b['learned']+'Granted,'))
    def test_reordered_skill_is_rejected(self):self.reject(lambda r,p,b:self.tx(r)['after'].update(learned='Hunter Emergency Shortcut,Bone Barrage,'))
    def test_unobserved_final_raw_rewrite_is_rejected(self):self.reject(lambda r,p,b:b.update(learned='Granted,'))
    def test_two_dot_removal_is_rejected(self):self.reject(lambda r,p,b:self.tx(r)['before'].update(learned='.'+p['learned']))
    def test_duplicate_transaction_is_rejected(self):self.reject(lambda r,p,b:r['native_between_actions_serializer_samples'].append(copy.deepcopy(self.tx(r))))
    def test_unbounded_observations_are_rejected(self):self.reject(lambda r,p,b:r.update(native_between_actions_serializer_samples=[self.tx(r)]*65))


class OriginalSettingsSerializationControls(unittest.TestCase):
    """Synthetic parser controls only, never native/settings acceptance."""
    def fixture(self):
        prior=dict(owner='original',body=42,tick=93,mana=11000,maximum=11000,sources=0,level=10,job=0,points=7,revision=12,quantity=0,blasterType='AUTO',automaticDodge=True,learned='.Bone Barrage,Hunter Emergency Shortcut,')
        after=dict(prior,tick=282,revision=13,quantity=1,learned=prior['learned'][1:])
        first=dict(prior,tick=120);last=dict(first,learned=after['learned'])
        return dict(native_settings_serializer_samples=[dict(originalOwner='net.solocraft.util.JobSkillManager.syncJobSkills',before=first,after=last)]),prior,after
    def tx(self,d):return d['native_settings_serializer_samples'][0]
    def reject(self,change):
        d,p,a=self.fixture();change(d,p,a)
        with self.assertRaises((ValueError,TypeError,KeyError)):rendered.verify_settings_native_format(d,p,a)
    def test_original_observed_raw_removal_is_parser_only(self):
        d,p,a=self.fixture();self.assertTrue(rendered.verify_settings_native_format(d,p,a))
    def test_unchanged_raw_without_serializer_is_parser_only(self):
        d,p,a=self.fixture();d['native_settings_serializer_samples']=[];a['learned']=p['learned'];self.assertTrue(rendered.verify_settings_native_format(d,p,a))
    def test_identical_actual_endpoints_survive_intermediate_native_removal(self):
        d,p,a=self.fixture();a['learned']=p['learned'];self.assertTrue(rendered.verify_settings_native_format(d,p,a))
    def test_repeated_original_removals_with_identical_endpoints_are_parser_only(self):
        d,p,a=self.fixture();a['learned']=p['learned'];second=copy.deepcopy(self.tx(d));second['before']['tick']=second['after']['tick']=160
        d['native_settings_serializer_samples'].append(second);self.assertTrue(rendered.verify_settings_native_format(d,p,a))
    def test_missing_original_observation_is_rejected(self):self.reject(lambda d,p,a:d.update(native_settings_serializer_samples=[]))
    def test_unrelated_native_method_is_rejected(self):self.reject(lambda d,p,a:self.tx(d).update(originalOwner='addon.fake'))
    def test_wrong_actual_original_body_is_rejected(self):self.reject(lambda d,p,a:[s.update(body=43) for s in (self.tx(d)['before'],self.tx(d)['after'])])
    def test_mana_change_inside_callback_is_rejected(self):self.reject(lambda d,p,a:self.tx(d)['after'].update(mana=11001))
    def test_setting_change_inside_callback_is_rejected(self):self.reject(lambda d,p,a:self.tx(d)['after'].update(revision=13))
    def test_native_points_change_even_at_both_ends_is_rejected(self):self.reject(lambda d,p,a:[s.update(points=8) for s in (self.tx(d)['before'],self.tx(d)['after'])])
    def test_unscheduled_native_tick_is_rejected(self):self.reject(lambda d,p,a:[s.update(tick=121) for s in (self.tx(d)['before'],self.tx(d)['after'])])
    def test_mismatched_head_return_tick_is_rejected(self):self.reject(lambda d,p,a:self.tx(d)['after'].update(tick=121))
    def test_old_transaction_cannot_explain_new_change(self):self.reject(lambda d,p,a:[s.update(tick=80) for s in (self.tx(d)['before'],self.tx(d)['after'])])
    def test_future_transaction_cannot_explain_prior_change(self):self.reject(lambda d,p,a:[s.update(tick=320) for s in (self.tx(d)['before'],self.tx(d)['after'])])
    def test_added_skill_is_rejected(self):self.reject(lambda d,p,a:self.tx(d)['after'].update(learned=a['learned']+'Unearned,'))
    def test_reordered_skills_are_rejected(self):self.reject(lambda d,p,a:self.tx(d)['after'].update(learned='Hunter Emergency Shortcut,Bone Barrage,'))
    def test_two_dot_removal_is_rejected(self):self.reject(lambda d,p,a:self.tx(d)['before'].update(learned='.'+p['learned']))
    def test_dot_restoration_cannot_be_invented_in_same_body(self):self.reject(lambda d,p,a:self.tx(d)['after'].update(learned='.'+p['learned']))
    def test_unobserved_final_raw_change_is_rejected(self):self.reject(lambda d,p,a:a.update(learned='Unearned,'))
    def test_noncontinuous_raw_chain_is_rejected(self):self.reject(lambda d,p,a:self.tx(d)['before'].update(learned='.Other,'))
    def test_duplicate_original_transaction_is_rejected(self):self.reject(lambda d,p,a:d['native_settings_serializer_samples'].append(copy.deepcopy(self.tx(d))))
    def test_unbounded_original_observations_are_rejected(self):self.reject(lambda d,p,a:d.update(native_settings_serializer_samples=[self.tx(d)]*65))


class OriginalCaptureIoControls(unittest.TestCase):
    """File-timing parser controls only; never a native image or visual claim."""
    def fixture(self):return dict(pending_original_pngs=[],captures={name:dict(capture_io='BOUNDED_ASYNC_PNG',framebuffer_readback_nanos=2_000_000,png_write_nanos=300_000_000) for name in rendered.CAPTURES})
    def reject(self,change):
        data=self.fixture();change(data)
        with self.assertRaises((ValueError,KeyError,TypeError)):rendered.verify_capture_io(data)
    def row(self,data):return data['captures']['gaster-charging']
    def test_async_timing_is_only_a_parser_control(self):self.assertTrue(rendered.verify_capture_io(self.fixture()))
    def test_pending_original_png_cannot_be_ignored(self):self.reject(lambda d:d.update(pending_original_pngs=['gaster-firing']))
    def test_async_worker_cannot_omit_a_required_image(self):self.reject(lambda d:d['captures'].pop('gaster-firing'))
    def test_render_thread_encoding_cannot_impersonate_async(self):self.reject(lambda d:self.row(d).update(capture_io='SYNC_PNG'))
    def test_negative_original_readback_time_is_rejected(self):self.reject(lambda d:self.row(d).update(framebuffer_readback_nanos=-1))
    def test_nonfinite_original_file_write_time_is_rejected(self):self.reject(lambda d:self.row(d).update(png_write_nanos=float('nan')))
    def test_original_step_timeout_is_unchanged(self):self.reject(lambda d:self.row(d).update(png_write_nanos=90_000_000_000))

class OriginalTitanVisualControls(unittest.TestCase):
    """Synthetic negative schema controls only; never Titan gameplay or images."""
    def fixture(self,titan=True):
        variant='titan' if titan else 'standard';kind='TITAN' if titan else 'STANDARD';charge=24 if titan else 8
        prior=dict(owner='original',body=42,tick=100,mana=11000,maximum=11000,sources=0,level=50,job=0,points=7,learned='.Gaster,',quantity=1,revision=13,blasterType='STANDARD',automaticDodge=True)
        after=copy.deepcopy(prior);after['revision']=14;after['blasterType']='TITAN'
        marker=dict(visual_variant=variant,native_development='advanced' if titan else 'beginner',original_native_titan_entry_price=116)
        result=dict(native_settings_serializer_samples=[],visual_variant=variant,receipts=[dict(paid=116 if titan else 39)],captures={},
                    titan_type_edit=dict(actual_before=prior,actual_after=after,actual_native_ui_clicks=1,actual_native_type='TITAN'))
        for name,phase,age in [('gaster-charging','CHARGING',charge-1),('gaster-firing','FIRING',charge)]:
            result['captures'][name]=dict(native_screen='none',original_render_admitted=True,actual_beam_width=4 if titan else 1,
                    actual_frame=dict(nodes=[dict(kind=kind,phase=phase,charge=charge,age=age)]))
        return result,marker
    def reject(self,change):
        result,marker=self.fixture();change(result,marker)
        with self.assertRaises((ValueError,KeyError,TypeError)):rendered.verify_gaster_frames(result,marker)
    def node(self,result,name='gaster-firing'):return result['captures'][name]['actual_frame']['nodes'][0]
    def test_explicit_synthetic_titan_schema_is_only_a_parser_control(self):
        result,marker=self.fixture();self.assertTrue(rendered.verify_gaster_frames(result,marker))
    def test_original_standard_remains_required_with_its_own_type(self):
        result,marker=self.fixture(False);self.assertTrue(rendered.verify_gaster_frames(result,marker))
    def test_standard_node_cannot_impersonate_titan(self):self.reject(lambda r,m:self.node(r).update(kind='STANDARD'))
    def test_standard_width_cannot_impersonate_titan(self):self.reject(lambda r,m:r['captures']['gaster-firing'].update(actual_beam_width=1))
    def test_shortened_titan_charge_is_rejected(self):self.reject(lambda r,m:self.node(r).update(charge=8))
    def test_early_titan_fire_is_rejected(self):self.reject(lambda r,m:self.node(r).update(age=23))
    def test_firing_age_cannot_be_relabelled_as_charging(self):self.reject(lambda r,m:self.node(r,'gaster-charging').update(age=24))
    def test_standard_price_cannot_fund_titan_visual_evidence(self):self.reject(lambda r,m:r['receipts'][0].update(paid=39))
    def test_missing_payment_is_rejected(self):self.reject(lambda r,m:r.update(receipts=[]))
    def test_wrong_original_native_development_is_rejected(self):self.reject(lambda r,m:m.update(native_development='beginner'))
    def test_wrong_actual_selected_type_is_rejected(self):self.reject(lambda r,m:r['titan_type_edit'].update(actual_native_type='STANDARD'))
    def test_missing_actual_type_acknowledgement_is_rejected(self):self.reject(lambda r,m:r.pop('titan_type_edit'))
    def test_unacknowledged_type_revision_is_rejected(self):self.reject(lambda r,m:r['titan_type_edit']['actual_after'].update(revision=13))
    def test_type_edit_cannot_grant_skill_points(self):self.reject(lambda r,m:r['titan_type_edit']['actual_after'].update(points=99))
    def test_type_edit_cannot_rewrite_raw_native_skills(self):self.reject(lambda r,m:r['titan_type_edit']['actual_after'].update(learned='Gaster,'))
    def test_type_edit_cannot_grant_native_mana(self):self.reject(lambda r,m:r['titan_type_edit']['actual_after'].update(mana=11001))
    def test_type_edit_cannot_substitute_another_body(self):self.reject(lambda r,m:r['titan_type_edit']['actual_after'].update(body=43))
    def test_unknown_visual_variant_is_rejected(self):self.reject(lambda r,m:m.update(visual_variant='other'))
    def test_changed_declared_client_variant_is_rejected(self):self.reject(lambda r,m:r.update(visual_variant='standard'))
    def test_unbounded_native_type_cycle_is_rejected(self):self.reject(lambda r,m:r['titan_type_edit'].update(actual_native_ui_clicks=5))
    def test_boolean_cannot_be_a_native_click_count(self):self.reject(lambda r,m:r['titan_type_edit'].update(actual_native_ui_clicks=True))
    def test_actual_saved_type_must_also_be_titan(self):self.reject(lambda r,m:r['titan_type_edit']['actual_after'].update(blasterType='STANDARD'))
    def test_type_selection_cannot_change_dodge_preference(self):self.reject(lambda r,m:r['titan_type_edit']['actual_after'].update(automaticDodge=False))

class OriginalDodgeSettingControls(unittest.TestCase):
    """Synthetic custody controls only; no native edit, grant or gameplay."""
    def fixture(self,enabled=False,titan=False):
        before=dict(owner='original',body=42,tick=100,mana=11000,maximum=11000,sources=0,level=50,job=0,points=7,
                    learned='.Gaster,Emergency,',quantity=0,revision=21,blasterType='AUTO',automaticDodge=enabled)
        after=copy.deepcopy(before);after.update(automaticDodge=True,revision=21+(0 if enabled else 1))
        data=dict(native_settings_serializer_samples=[],automatic_dodge_choice_preflight=copy.deepcopy(before),automatic_dodge_setting_edit=dict(actual_before=before,actual_after=after,actual_native_ui_clicks=0 if enabled else 1,no_setting_edit=enabled))
        for name in ('before_settings','after_settings','after_paid_visual_native_save_baseline','before_aerial','after_aerial_native_save_baseline','reopened'):
            data[name]=copy.deepcopy(after)
        if titan:
            data['titan_type_edit']=dict(actual_before=copy.deepcopy(after));data['before_settings'].update(revision=after['revision']+2,blasterType='TITAN')
        return data
    def reject(self,change):
        data=self.fixture();change(data)
        with self.assertRaises((ValueError,KeyError,TypeError)):rendered.verify_dodge_setting(data)
    def test_disabled_original_choice_needs_one_acknowledged_click(self):self.assertTrue(rendered.verify_dodge_setting(self.fixture()))
    def test_enabled_original_choice_needs_no_click(self):self.assertTrue(rendered.verify_dodge_setting(self.fixture(True)))
    def test_titan_baseline_precedes_its_separate_native_type_edit(self):self.assertTrue(rendered.verify_dodge_setting(self.fixture(titan=True)))
    def test_missing_choice_evidence_is_rejected(self):self.reject(lambda d:d.pop('automatic_dodge_setting_edit'))
    def test_unacknowledged_choice_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_after'].update(revision=21))
    def test_extra_toggle_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit'].update(actual_native_ui_clicks=2))
    def test_boolean_click_count_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit'].update(actual_native_ui_clicks=True))
    def test_disabled_choice_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_after'].update(automaticDodge=False))
    def test_mana_grant_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_after'].update(mana=12000))
    def test_root_grant_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_after'].update(learned='.Unearned,'))
    def test_points_grant_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_after'].update(points=99))
    def test_body_substitution_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_after'].update(body=43))
    def test_quantity_edit_in_choice_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_after'].update(quantity=1))
    def test_unrelated_type_edit_is_rejected(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_after'].update(blasterType='TITAN'))
    def test_stale_pre_quantity_baseline_is_rejected(self):self.reject(lambda d:d['before_settings'].update(revision=21))
    def test_native_reopen_must_preserve_enabled_choice(self):self.reject(lambda d:d['reopened'].update(automaticDodge=False))
    def test_native_no_edit_formatter_change_is_not_an_actual_setting_transaction(self):
        data=self.fixture(True);data['automatic_dodge_choice_preflight']['learned']='Gaster,Emergency,'
        self.assertTrue(rendered.verify_dodge_setting(data))
    def test_real_edit_cannot_hide_raw_formatter_changes(self):self.reject(lambda d:d['automatic_dodge_setting_edit']['actual_before'].update(learned='Gaster,Emergency,'))
    def test_no_edit_cannot_hide_a_skill_grant(self):
        data=self.fixture(True);data['automatic_dodge_choice_preflight']['learned']='.Other,'
        with self.assertRaises(ValueError):rendered.verify_dodge_setting(data)
    def test_no_edit_cannot_hide_a_points_grant(self):
        data=self.fixture(True);data['automatic_dodge_choice_preflight']['points']=99
        with self.assertRaises(ValueError):rendered.verify_dodge_setting(data)

class OriginalHudObservationControls(unittest.TestCase):
    """Synthetic display schema only; no actual GUI, native input or pixels."""
    owner='00000000-0000-0000-0000-000000000001'
    def fixture(self,titan=False):
        before=dict(enabled=False,autoHide=True,x=1,y=.4,scale=1,opacity=.8);after=dict(before,enabled=True,x=.8,y=.5)
        custody=dict(owner=self.owner,body=42,tick=100,mana=11000,maximum=11000,sources=0,level=50,job=0,points=7,learned='.Original,',revision=13,quantity=0,blasterType='AUTO',automaticDodge=True)
        source='00000000-0000-0000-0000-000000000002';nonce='00000000-0000-0000-0000-000000000003';fresh='00000000-0000-0000-0000-000000000004';sha='0'*64
        return dict(native_settings_serializer_samples=[],visual_variant='titan' if titan else 'standard',first_nonce=nonce,reopened_nonce=fresh,
                    hud_layout_edit=dict(before=before,after=after,saved_sha256=sha,actual_native_drag=True),hud_reopened_layout=copy.deepcopy(after),hud_reopened_sha256=sha,
                    hud_native_custody_before=custody,hud_native_custody_after=copy.deepcopy(custody),hud_idle_auto_hidden=True,
                    hud_idle_original_packet=dict(owner=self.owner,session=nonce,snapshot=dict(activity=False)),hud_reopened_original_packet=dict(owner=self.owner,session=fresh),
                    captures={'hud-editor':dict(actual_local_layout=copy.deepcopy(after),saved_sha256=sha),'gaster-firing':dict(actual_source_uuid=source),
                              'hud-combat':dict(native_screen='none',actual_paid_source=source,actual_original_frame=dict(nodes=[dict(kind='TITAN' if titan else 'STANDARD')]),
                                  actual_hud_draw=dict(owner=self.owner,session=nonce,nativeTick=100,blasters=3 if titan else 1,blasterLimit=3 if titan else 1,bones=0,boneLimit=16 if titan else 4,
                                                       x=350,y=130,width=188,height=100,scale=1,opacity=.8,autoHide=True,activity=True))})
    def reject(self,change):
        data=self.fixture();change(data)
        with self.assertRaises((ValueError,KeyError,TypeError)):rendered.verify_hud(data,self.owner)
    def draw(self,d):return d['captures']['hud-combat']['actual_hud_draw']
    def test_standard_synthetic_display_schema_is_only_a_parser_control(self):self.assertTrue(rendered.verify_hud(self.fixture(),self.owner))
    def test_titan_must_display_its_three_actual_points(self):self.assertTrue(rendered.verify_hud(self.fixture(True),self.owner))
    def test_missing_real_drag_is_rejected(self):self.reject(lambda d:d['hud_layout_edit'].update(actual_native_drag=False))
    def test_nonfinite_layout_is_rejected(self):self.reject(lambda d:d['hud_layout_edit']['after'].update(x=float('nan')))
    def test_boolean_cannot_be_a_layout_coordinate(self):self.reject(lambda d:d['hud_layout_edit']['after'].update(x=False))
    def test_disabled_display_cannot_qualify(self):self.reject(lambda d:d['hud_layout_edit']['after'].update(enabled=False))
    def test_layout_cannot_grant_native_mana(self):self.reject(lambda d:d['hud_native_custody_after'].update(mana=12000))
    def test_layout_cannot_grant_native_points(self):self.reject(lambda d:d['hud_native_custody_after'].update(points=99))
    def test_layout_cannot_change_native_settings_revision(self):self.reject(lambda d:d['hud_native_custody_after'].update(revision=14))
    def test_unobserved_local_display_raw_removal_is_rejected(self):self.reject(lambda d:d['hud_native_custody_after'].update(learned='Original,'))
    def test_original_idle_formatter_requires_actual_transaction(self):
        data=self.fixture();prior=data['hud_native_custody_before'];after=data['hud_native_custody_after'];after.update(tick=122,learned='Original,')
        first=dict(prior,tick=120);last=dict(after,tick=120)
        data['native_settings_serializer_samples']=[dict(originalOwner='net.solocraft.util.JobSkillManager.syncJobSkills',before=first,after=last)]
        self.assertTrue(rendered.verify_hud(data,self.owner))
    def test_local_display_cannot_add_a_skill(self):self.reject(lambda d:d['hud_native_custody_after'].update(learned='.Original,Unearned,'))
    def test_local_display_cannot_remove_a_skill(self):self.reject(lambda d:d['hud_native_custody_after'].update(learned=''))
    def test_local_display_cannot_add_multiple_sentinels(self):self.reject(lambda d:d['hud_native_custody_after'].update(learned='...Original,'))
    def test_changed_saved_layout_is_rejected(self):self.reject(lambda d:d['hud_reopened_layout'].update(x=.6))
    def test_changed_saved_file_is_rejected(self):self.reject(lambda d:d.update(hud_reopened_sha256='1'*64))
    def test_borrowed_owner_display_is_rejected(self):self.reject(lambda d:self.draw(d).update(owner='other'))
    def test_old_native_input_epoch_is_rejected_on_reopen(self):self.reject(lambda d:d['hud_reopened_original_packet'].update(session=d['first_nonce']))
    def test_hidden_combat_display_is_rejected(self):self.reject(lambda d:self.draw(d).update(activity=False))
    def test_missing_idle_auto_hide_is_rejected(self):self.reject(lambda d:d.update(hud_idle_auto_hidden=False))
    def test_wrong_weighted_capacity_is_rejected(self):self.reject(lambda d:self.draw(d).update(blasters=3))
    def test_offscreen_display_is_rejected(self):self.reject(lambda d:self.draw(d).update(x=600))
    def test_oversized_display_is_rejected(self):self.reject(lambda d:self.draw(d).update(width=10000))
    def test_other_paid_source_cannot_impersonate_the_display_source(self):self.reject(lambda d:d['captures']['hud-combat'].update(actual_paid_source='other'))
    def test_wrong_actual_frame_type_is_rejected(self):self.reject(lambda d:d['captures']['hud-combat']['actual_original_frame']['nodes'][0].update(kind='TITAN'))
    def test_missing_editor_image_cannot_be_replaced_by_saved_data(self):self.reject(lambda d:d['captures'].pop('hud-editor'))

class ActualNativeSaveBoundaryControls(unittest.TestCase):
    """Synthetic custody parser controls only; no native save/reopen proof."""
    def fixture(self):
        action=dict(owner='same',body=1,tick=288,mana=11000,maximum=11000,sources=0,level=50,job=0,points=7,learned='.Original,Other,',revision=24,quantity=1,blasterType='TITAN',automaticDodge=True)
        saved=dict(action,tick=320,learned='Original,Other,');reopened=dict(saved,body=2,tick=81)
        return dict(after_aerial_native_save_baseline=action,actual_native_before_save=saved,reopened=reopened,
                    reopened_expected_before_save=copy.deepcopy(saved),reopened_actual_before_assertion=copy.deepcopy(reopened),
                    native_idle_before_save_samples=[dict(originalOwner='net.solocraft.util.JobSkillManager.syncJobSkills',before=dict(action,tick=320),after=saved)],native_before_save_poll=dict(saved,tick=322))
    def reject(self,change):
        data=self.fixture();change(data)
        with self.assertRaises((ValueError,KeyError,TypeError)):rendered.verify_native_save_boundary(data)
    def test_association_regen_is_body_bound_ordered_and_contiguous(self):
        d=self.fixture()
        d.update(visual_variant='association',native_association_recovery=[
            dict(owner='same',body=1,tick=289,observation=2,before=10999,after=11000)])
        d['after_aerial_native_save_baseline'].update(mana=10999,observation=1)
        d['native_idle_before_save_samples'][0]['before']['observation']=3
        d['actual_native_before_save']['observation']=4
        d['reopened_expected_before_save']['observation']=4
        self.assertTrue(rendered.verify_native_save_boundary(d))
        for field,value in [('body',2),('tick',321),('before',10998),('after',11001),('owner','other'),('observation',1)]:
            broken=copy.deepcopy(d)
            broken['native_association_recovery'][0][field]=value
            with self.assertRaises(ValueError):rendered.verify_native_save_boundary(broken)
        for variant in ('standard','titan'):
            with self.assertRaises(ValueError):rendered.verify_native_save_boundary(dict(d,visual_variant=variant))
    def test_explicit_original_idle_formatter_and_exact_raw_reopen(self):self.assertTrue(rendered.verify_native_save_boundary(self.fixture()))
    def test_action_time_sample_cannot_be_relabelled_as_save_time(self):self.reject(lambda d:d.update(actual_native_before_save=d['after_aerial_native_save_baseline']))
    def test_idle_cannot_grant_resources(self):self.reject(lambda d:d['native_idle_before_save_samples'][0]['before'].update(mana=12000))
    def test_idle_cannot_grant_skills(self):self.reject(lambda d:d['native_idle_before_save_samples'][0]['before'].update(learned='.Original,Other,Grant,'))
    def test_idle_cannot_reorder_skills(self):self.reject(lambda d:d['native_idle_before_save_samples'][0]['before'].update(learned='.Other,Original,'))
    def test_unrelated_serializer_cannot_supply_the_original_boundary(self):self.reject(lambda d:d['native_idle_before_save_samples'][0].update(originalOwner='addon.fake'))
    def test_late_native_return_cannot_be_relabelled_as_pre_disconnect(self):self.reject(lambda d:d['native_before_save_poll'].update(tick=330))
    def test_missing_original_idle_samples(self):self.reject(lambda d:d.update(native_idle_before_save_samples=[]))
    def test_reopen_raw_format_must_be_exact(self):
        def change(d):d['reopened']['learned']='.Original,Other,';d['reopened_actual_before_assertion']=copy.deepcopy(d['reopened'])
        self.reject(change)
    def test_late_actual_sample_cannot_replace_assertion_sample(self):self.reject(lambda d:d['reopened_actual_before_assertion'].update(tick=180))
    def test_same_body_is_not_a_native_reopen(self):
        def change(d):d['reopened']['body']=1;d['reopened_actual_before_assertion']=copy.deepcopy(d['reopened'])
        self.reject(change)
    def test_insufficient_original_formatter_interval(self):
        def change(d):d['actual_native_before_save']['tick']=319;d['reopened_expected_before_save']=copy.deepcopy(d['actual_native_before_save'])
        self.reject(change)
    def test_unbounded_observation_series(self):self.reject(lambda d:d.update(native_idle_before_save_samples=d['native_idle_before_save_samples']*65))

if __name__=='__main__':unittest.main()
