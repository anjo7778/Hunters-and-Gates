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

class OriginalAerialObservationControls(unittest.TestCase):
    """Synthetic schema/negative controls ONLY, never actual payment/physics evidence."""
    owner='00000000-0000-0000-0000-000000000001'
    def fixture(self):
        def vec(x=0,y=0,z=0):return dict(x=x,y=y,z=z)
        arrow='00000000-0000-0000-0000-000000000002'
        motion=dict(velocity=vec(y=.3332),grounded=False,gravity=.08,noGravity=False,noPhysics=False,invulnerable=False)
        moved=dict(nativeTick=102,kind='AERIAL_STEP',result='CURRENT',workBefore=200,workAfter=400,origin=vec(y=81),destination=vec(1.25,81),positionAfter=vec(1.25,81),moved=True,originalThreatSources=[arrow],motionBefore=copy.deepcopy(motion),motionAfter=copy.deepcopy(motion))
        baseline=dict(owner=self.owner,body=42,level=10,job=0,points=7,learned='.Emergency,',revision=13,quantity=1);prior=copy.deepcopy(baseline);prior['learned']='Emergency,'
        return dict(aerial_original_arrow=dict(uuid=arrow,position=vec(0,82,5),velocity=vec(0,0,-1.25),gravity=.05,no_gravity=False,native_tick=100),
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

if __name__=='__main__':unittest.main()
