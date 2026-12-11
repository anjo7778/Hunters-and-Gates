"""Synthetic full-reader parser tests; never executed-game acceptance evidence."""
import copy,hashlib,json,unittest
import test_client_evidence as historical
import test_hunter_class_full_evidence as metadata
from test_hunter_class_family_evidence import synthetic_class_receipt
import verify_client_smoke as client
from hunter_class_full_evidence import CLASS_CHECKS,REPLACED_CHECKS
from hunter_class_contract import ADOPTED_ONLY_PLAYER_SKILLS


class FullClassReaderTests(unittest.TestCase):
    def setUp(self):
        fixture=historical.ClientEvidenceTests('test_current_complete_evidence_passes_but_wrong_source_fails')
        fixture.setUp();self.addCleanup(fixture.doCleanups)
        for change in reversed(fixture._historical_patches):change.stop()
        self.evidence=fixture.evidence;self.result=fixture.result
        result=self.result;shots=result['screenshots'];diagnostics=result['capture_diagnostics']
        inventory=synthetic_class_receipt(client.CATALOG,with_npcs=False)
        result.update(schema=2,verification_scope='full',character_system=client.CLASS_MODEL,
            class_admission=inventory['class_admission']['players'],
            retired_class_denied=inventory['retired_class_denied']['players'])
        owner=next(iter(result['class_admission'].values()))['owner_uuid']
        denied=inventory['player_native_qualification_denied']
        gallery=set(client.GALLERY)-set(denied)
        result['family_native_casts']=sorted(gallery)
        result['family_gameplay']={key:value for key,value in result['family_gameplay'].items() if key in gallery}
        result['family_render_audit']={key:value for key,value in result['family_render_audit'].items() if key not in client.CLASS_RETIRED and key not in denied}
        for name in list(shots):
            if name in client.HISTORICAL_CAPTURE_CONTRACT['REQUIRED']-client.REQUIRED or any(name==prefix+key for key in denied for prefix in ('family_','firing_','active_','flight_')):
                shots.pop(name);diagnostics.pop(name,None)
        result['family_native_qualification_denied']={}
        for key,reason in denied.items():
            name='probe_'+key+'_native_gate'
            result['family_native_qualification_denied'][key]={'reason':reason,'native_dispatch_recognized':True,
                'committed_casts':0,'cooldown_started':False,'native_qualification_available':False,
                'native_state_preserved':True,'screen_capture':name,'mana_before':1000,'mana_after':1000}
            if key in ADOPTED_ONLY_PLAYER_SKILLS:
                result['family_native_qualification_denied'][key].update(world_sans_ranged_version=0,
                    automatic_learning_available=False,no_effects=True)
            shots[name]={'construct_kind':-2,'source_ability':key,'render_frame':100,
                'family_screen':{'ability':key,'reason':reason,'native_qualification_available':False,'committed_casts':0,'drawn_frames':3}}
        fields=metadata.receipt()
        for key in ('world_settings','native_hunter_classes','native_class_npc','native_tank_guard'):
            result[key]=fields[key]
        result['native_hunter_classes']['saved_player_uuid']=owner
        for key in ('npc_combat','npc_squad'):result[key].update(fields[key])
        for name,frame in fields['screenshots'].items():shots[name]=frame
        for name in ('class_fighter_overpower','class_fighter_strike','class_tank_bulwark'):shots[name]={}
        result['checks']=[value for value in result['checks'] if value not in REPLACED_CHECKS]+sorted(CLASS_CHECKS)
        for name,page in client.NATIVE_COMBAT_FRAMES.items():
            shots[name]['native_skill_badges']={'1':'huntersgates:reinforcement_1'} if page==1 else {'16':'huntersgates:super_strength_2'}
        for index,(name,frame) in enumerate(shots.items()):
            if 'filename' not in frame:
                data=historical.png_fixture(60+index%4)
                (self.evidence/(name+'.png')).write_bytes(data)
                frame.update(filename=name+'.png',width=640,height=360,sampled_colors=120,sha256=hashlib.sha256(data).hexdigest())
                frame.setdefault('construct_kind',-1);frame.setdefault('construct_age',0);frame.setdefault('world_frame',100)
                if name in client.FLAT_DASHBOARDS:frame.update(dashboard_contrast_cells=24,dashboard_contrast_rows=6,dashboard_contrast_columns=8)
                diagnostics[name]={'construct_kind':frame['construct_kind'],'frames_considered':3,'frame_limit':20000,
                    'saturated':False,'captured':True,'first_rejection_counts':{'WORLD_SETTLING':2},'last_rejection':'WORLD_SETTLING',
                    'minimum_construct_age':0,'max_construct_age':frame['construct_age'],'max_source_client_age':-1,
                    'max_source_server_age':-1,'max_visible_source_client_age':-1,'source_draw_frames':0,'source_visible_frames':0}
        self.save()

    def save(self):
        (self.evidence/'result.json').write_text(json.dumps(self.result),encoding='utf-8')

    def test_complete_class_shape_reaches_all_original_full_reader_gates(self):
        self.assertEqual(client.verify(self.evidence,'abc123')['status'],'passed')

    def test_class_metadata_cannot_replace_actual_image_bytes(self):
        (self.evidence/'class_advancement_conflict.png').write_bytes(b'not a framebuffer')
        with self.assertRaisesRegex(ValueError,'screenshot'):client.verify(self.evidence,'abc123')

    def test_class_conversion_keeps_original_paid_gameplay_and_performance_gates(self):
        original=copy.deepcopy(self.result)
        for mutate in (lambda r:r['family_gameplay']['fire_1'].update(mana_after=1000),
                       lambda r:r['formation_performance'][next(iter(r['formation_performance']))].update(controller_leaks=1),
                       lambda r:r['screenshots']['native_combat_hud_page1'].update(native_scoped_font=False)):
            self.result=copy.deepcopy(original);mutate(self.result);self.save()
            with self.assertRaises(ValueError):client.verify(self.evidence,'abc123')

    def test_adopted_utility_negative_cannot_skip_its_actual_mode_or_screen(self):
        original=copy.deepcopy(self.result)
        for key in ADOPTED_ONLY_PLAYER_SKILLS:
            for mutate in (
                lambda r:r['family_native_qualification_denied'][key].update(world_sans_ranged_version=1),
                lambda r:r['family_native_qualification_denied'][key].update(automatic_learning_available=True),
                lambda r:r['family_native_qualification_denied'][key].update(no_effects=False),
                lambda r:r['screenshots'].pop('probe_'+key+'_native_gate'),
            ):
                with self.subTest(key=key,mutation=mutate):
                    self.result=copy.deepcopy(original);mutate(self.result);self.save()
                    with self.assertRaises(ValueError):client.verify(self.evidence,'abc123')

if __name__=='__main__':unittest.main()
