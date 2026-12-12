"""Synthetic full-reader parser tests; never executed-game acceptance evidence."""
import copy,hashlib,json,tempfile,unittest
from pathlib import Path
import test_client_evidence as historical
import test_hunter_class_full_evidence as metadata
from test_hunter_class_family_evidence import synthetic_class_receipt
import verify_client_smoke as client
import verify_history_client as history
from hunter_class_full_evidence import CLASS_CHECKS,REPLACED_CHECKS
from hunter_class_contract import ADOPTED_ONLY_PLAYER_SKILLS


def add_history_receipt(evidence, result):
    """Synthetic history metadata and PNG bytes for the additive reader only."""
    result['world_history'] = dict.fromkeys(history.FLAGS, True)
    result['world_history']['publications_archived'] = 18
    result.setdefault('checks', []).extend(sorted(history.CHECKS - set(result.get('checks', []))))
    shots = result.setdefault('screenshots', {})
    for index, (name, (page, group)) in enumerate(history.FRAMES.items()):
        data = historical.png_fixture(60 + index)
        (evidence / (name + '.png')).write_bytes(data)
        shots[name] = dict(screen='huntersgates_history', status='READY', construct_kind=-2,
            page=page, filter=group, rows=8, total=20, ceiling=20, filename=name + '.png',
            sha256=hashlib.sha256(data).hexdigest(), width=640, height=360,
            sampled_colors=120, dashboard_contrast_cells=24, dashboard_contrast_rows=6,
            dashboard_contrast_columns=8)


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
        add_history_receipt(self.evidence, self.result); self.save()
        self.assertEqual(client.verify(self.evidence,'abc123')['status'],'passed')
        self.assertEqual(history.verify(self.evidence,'abc123')['publications_archived'],18)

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


class HistorySchemaReaderTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.evidence = Path(temporary.name)
        self.result = dict(schema=2, status='passed', source_commit='abc123',
            verification_scope='full', character_system=client.CLASS_MODEL)
        add_history_receipt(self.evidence, self.result)

    def verify(self, result=None):
        (self.evidence / 'result.json').write_text(json.dumps(self.result if result is None else result), encoding='utf-8')
        return history.verify(self.evidence, 'abc123')

    def test_current_and_retained_history_reports_keep_their_original_proof(self):
        self.assertEqual(self.verify()['publications_archived'], 18)
        self.result['schema'] = 1; self.result.pop('character_system')
        self.assertEqual(self.verify()['publications_archived'], 18)
        self.result.pop('verification_scope')
        self.assertEqual(self.verify()['publications_archived'], 18)
        self.result['world_history']['save_rejoin_verified'] = False
        with self.assertRaises(ValueError): self.verify()

    def test_unknown_and_malformed_history_schema_is_rejected(self):
        for value in (None, True, False, 1.0, 2.0, '1', '2', 0, 3, [], {}):
            result = copy.deepcopy(self.result); result['schema'] = value
            with self.subTest(schema=value), self.assertRaises(ValueError): self.verify(result)
        result = copy.deepcopy(self.result); result.pop('schema')
        with self.assertRaises(ValueError): self.verify(result)
        for result in ([], 'not a report'):
            with self.subTest(report=result), self.assertRaises(ValueError): self.verify(result)
        (self.evidence / 'result.json').write_text('null', encoding='utf-8')
        with self.assertRaises(ValueError): history.verify(self.evidence, 'abc123')

    def test_history_requires_current_model_full_scope_success_and_exact_source(self):
        for key in ('character_system', 'verification_scope'):
            result = copy.deepcopy(self.result); result.pop(key)
            with self.subTest(missing=key), self.assertRaises(ValueError): self.verify(result)
        for key, value in (('character_system', None), ('character_system', 'unknown_model'),
                ('character_system', []), ('verification_scope', 'focused_gallery'),
                ('verification_scope', None), ('status', 'running'), ('status', 'failed'),
                ('source_commit', 'other'), ('schema', 1)):
            result = copy.deepcopy(self.result); result[key] = value
            with self.subTest(key=key, value=value), self.assertRaises(ValueError): self.verify(result)
        for value in (None, 'unknown_model'):
            result = copy.deepcopy(self.result); result.update(schema=1, character_system=value)
            with self.subTest(legacy_model=value), self.assertRaises(ValueError): self.verify(result)

    def test_each_original_history_action_and_privacy_rejoin_observation_remains_required(self):
        for flag in history.FLAGS:
            result = copy.deepcopy(self.result); result['world_history'][flag] = False
            with self.subTest(flag=flag), self.assertRaises(ValueError): self.verify(result)
        for check in history.CHECKS:
            result = copy.deepcopy(self.result); result['checks'].remove(check)
            with self.subTest(check=check), self.assertRaises(ValueError): self.verify(result)
        result = copy.deepcopy(self.result); result['world_history']['publications_archived'] = 17
        with self.assertRaises(ValueError): self.verify(result)

    def test_history_frames_keep_their_original_identity_bounds_and_contrast(self):
        for name in history.FRAMES:
            for key, value in (('screen', 'other'), ('status', 'PENDING'), ('construct_kind', -1),
                    ('page', 99), ('filter', 'OTHER'), ('rows', 0), ('total', 17), ('ceiling', 32769),
                    ('filename', '../other.png'), ('sha256', '0' * 64), ('width', 639),
                    ('sampled_colors', 4), ('dashboard_contrast_cells', 5)):
                result = copy.deepcopy(self.result); result['screenshots'][name][key] = value
                with self.subTest(frame=name, key=key), self.assertRaises(ValueError): self.verify(result)

    def test_history_requires_original_png_bytes(self):
        for name in history.FRAMES:
            path = self.evidence / (name + '.png'); original = path.read_bytes()
            path.write_bytes(b'not a framebuffer')
            with self.subTest(frame=name), self.assertRaises(ValueError): self.verify()
            path.write_bytes(original)
        name = next(iter(history.FRAMES)); (self.evidence / (name + '.png')).unlink()
        with self.assertRaises(FileNotFoundError): self.verify()

    def test_history_frozen_prefix_and_reopened_counts_cannot_change(self):
        for name, key, value in (('history_archive_first', 'total', 19),
                ('history_archive_second', 'total', 19), ('history_archive_second', 'ceiling', 21),
                ('history_archive_hunters', 'ceiling', 21), ('history_archive_rejoined', 'total', 19),
                ('history_archive_phone_first', 'total', 19), ('history_archive_phone_rejoined', 'total', 19)):
            result = copy.deepcopy(self.result); result['screenshots'][name][key] = value
            with self.subTest(frame=name, key=key), self.assertRaisesRegex(ValueError, 'prefix'):
                self.verify(result)

if __name__=='__main__':unittest.main()
