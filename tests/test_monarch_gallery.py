from copy import deepcopy
from pathlib import Path
import hashlib
import json
import sys
import tempfile
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_monarch_gallery as gate
from family_evidence import npc_only_capabilities
from monarch_evidence_fixtures import lineages,materials,routes,add_npc_gallery,add_field_outcomes,add_monarch_forms,add_monarch_development
from monarch_development_evidence import MONARCH_DEVELOPMENT_FRAMES
from test_client_evidence import png_fixture


class MonarchFocusedGalleryTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup);self.root=Path(self.temp.name)
        self.ids={'monarch_destruction_breath','monarch_plague_domain','monarch_creation_workshop','monarch_void_route','monarch_void_manifestation',
                  'monarch_shadow_retinue','monarch_shadow_manifestation'}
        catalog={'abilities':[a for a in gate.CATALOG['abilities'] if a['id'] in self.ids]}
        players=self.ids-set(gate.NPC_ONLY_CAPABILITIES)
        self.result={'schema':1,'status':'focused_passed','verification_scope':'focused_gallery','source_commit':'test',
                     'catalog_sha256':gate.CATALOG_SHA,'gallery_selection':sorted(self.ids),'family_native_casts':sorted(players),
                     'family_gameplay':{key:{'mana_before':1000,'mana_after':900,'evolution_eligible':True,'base_scale':1} for key in players},
                     'family_qualification_fixtures':{key:{'setup':'synthetic_earned_state','progression_playthrough':False,
                          'monarch_id':gate.MONARCH_QUALIFICATION_ROOTS[key],'native_selection_committed':True,
                          'native_unique_claim':True,'restores_original_native_state':True} for key in players},
                     'family_lineage_fixtures':lineages(catalog),'family_material_fixtures':materials(catalog),
                     'family_route_fixtures':routes(catalog),'family_probe_checks':{'monarch_destruction_breath':['synthetic validator fixture']},
                     'family_render_audit':{a['id']:[a['family']+':effect_4'] for a in catalog['abilities']},'screenshots':{}}
        add_npc_gallery(catalog,self.result);self.result['npc_only_capabilities']=npc_only_capabilities(gate.CATALOG)
        add_field_outcomes(self.result)
        add_monarch_forms(catalog,self.result,focused=True)
        data=png_fixture()
        for ability in catalog['abilities']:
            key=ability['id'];name=('npc_family_' if key in gate.NPC_ONLY_CAPABILITIES else 'family_')+key
            (self.root/(name+'.png')).write_bytes(data)
            self.result['screenshots'].setdefault(name,{}).update(filename=name+'.png',width=640,height=360,
                    sampled_colors=120,world_frame=30,render_frame=40,sha256=hashlib.sha256(data).hexdigest())
            if key in players:self.result['screenshots'][name]['client_actor_scale']=1
        self.save()

    def save(self):
        (self.root/'result.json').write_text(json.dumps(self.result),encoding='utf-8')

    def test_exact_mixed_actor_diagnostic_never_claims_full_client_or_progression_acceptance(self):
        result=gate.verify(self.root,'test',self.ids)
        self.assertEqual((result['player_native_casts'],result['npc_native_casts']),(5,2))
        self.assertFalse(result['complete_client_acceptance']);self.assertFalse(result['progression_playthrough'])
        with self.assertRaises(ValueError):gate.verify(self.root,'other',self.ids)
        with self.assertRaises(ValueError):gate.verify(self.root,'test')

    def test_missing_or_wrong_actor_cast_and_qualification_cannot_pass(self):
        good=deepcopy(self.result)
        for mutate in (
            lambda e:e.update(status='passed'),
            lambda e:e.update(verification_scope='full'),
            lambda e:e['gallery_selection'].pop(),
            lambda e:e['family_native_casts'].append('monarch_shadow_retinue'),
            lambda e:e['family_npc_native_casts'].remove('monarch_shadow_retinue'),
            lambda e:e['family_qualification_fixtures']['monarch_void_route'].update(native_unique_claim=False),
            lambda e:e['family_lineage_fixtures']['monarch_destruction_breath']['certificate_ids'].pop(),
            lambda e:e['family_material_fixtures']['monarch_creation_workshop'].update(spent_iron_ingots=0),
            lambda e:e['family_route_fixtures']['monarch_void_route'].update(travel_playthrough=True),
            lambda e:e['family_gameplay']['monarch_plague_domain'].update(actual_poison_infection=False),
            lambda e:e['family_gameplay']['monarch_creation_workshop'].update(item_damage_after=100),
        ):
            self.result=deepcopy(good);mutate(self.result);self.save()
            with self.subTest(result=self.result),self.assertRaises(ValueError):gate.verify(self.root,'test',self.ids)

    def test_source_matched_real_frame_and_hash_remain_required(self):
        good=deepcopy(self.result);name='npc_family_monarch_shadow_retinue'
        for changes in ({'native_actor_visible':False},{'filename':'../unexpected.png'},{'sha256':'0'*64},
                        {'sampled_colors':1},{'world_frame':0}):
            self.result=deepcopy(good);self.result['screenshots'][name].update(changes);self.save()
            with self.subTest(changes=changes),self.assertRaises(ValueError):gate.verify(self.root,'test',self.ids)

    def test_clean_actor_view_and_exact_current_form_are_required(self):
        good=deepcopy(self.result)
        for mutate in (
            lambda e:e['screenshots']['family_monarch_void_manifestation'].update(monarch_form_mode=''),
            lambda e:e['screenshots']['family_monarch_void_manifestation'].update(monarch_form_in_frame=False),
            lambda e:e['family_render_audit']['monarch_void_manifestation'].remove('dimensional_manipulation:form_monarch_void'),
            lambda e:e['screenshots']['npc_family_monarch_shadow_manifestation'].update(monarch_form_mode='monarch_void'),
            lambda e:e['screenshots']['npc_family_monarch_shadow_retinue'].update(gui_hidden=False),
            lambda e:e['screenshots']['npc_family_monarch_shadow_retinue'].update(camera_focus_uuid='observer'),
            lambda e:e['screenshots']['npc_family_monarch_shadow_retinue'].update(focused_camera_type='THIRD_PERSON_BACK'),
            lambda e:e['screenshots']['npc_family_monarch_shadow_retinue'].update(native_actor_center_dot=.5),
        ):
            self.result=deepcopy(good);mutate(self.result);self.save()
            with self.subTest(result=self.result),self.assertRaises(ValueError):gate.verify(self.root,'test',self.ids)


class MonarchDevelopmentGalleryTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup);self.root=Path(self.temp.name)
        self.ids={'monarch_frost_domain','monarch_frost_manifestation','monarch_iron_rebuke','monarch_iron_manifestation'}
        self.catalog={'abilities':[a for a in gate.CATALOG['abilities'] if a['id'] in self.ids]}
        self.result={'schema':1,'status':'focused_passed','verification_scope':'focused_gallery','source_commit':'test',
                     'catalog_sha256':gate.CATALOG_SHA,'gallery_selection':sorted(self.ids),'family_native_casts':sorted(self.ids),
                     'family_gameplay':{key:{'mana_before':1000,'mana_after':900,'evolution_eligible':True,'base_scale':1} for key in self.ids},
                     'family_qualification_fixtures':{key:{'setup':'synthetic_earned_state','progression_playthrough':False,
                          'monarch_id':gate.MONARCH_QUALIFICATION_ROOTS[key],'native_selection_committed':True,
                          'native_unique_claim':True,'restores_original_native_state':True} for key in self.ids},
                     'family_lineage_fixtures':lineages(self.catalog,advanced=True),'family_material_fixtures':{},
                     'family_route_fixtures':{},'family_render_audit':{},'screenshots':{}}
        add_npc_gallery(self.catalog,self.result)
        self.result['npc_only_capabilities']=npc_only_capabilities(gate.CATALOG)
        add_monarch_forms(self.catalog,self.result,focused=True)
        add_monarch_development(self.catalog,self.result,focused=True)
        data=png_fixture()
        for name,frame in self.result['screenshots'].items():
            (self.root/(name+'.png')).write_bytes(data)
            frame.update(filename=name+'.png',width=640,height=360,sampled_colors=120,
                         world_frame=30,render_frame=40,sha256=hashlib.sha256(data).hexdigest())
        for ability in self.catalog['abilities']:
            key=ability['id'];frame=self.result['screenshots']['family_'+key]
            frame['client_actor_scale']=next((s['scale'] for s in ability['operators'] if s['type']=='transformation' and 'scale' in s),1)
            self.result['family_render_audit'].setdefault(key,[]).append(ability['family']+':effect_4')
        self.save()

    def save(self):
        (self.root/'result.json').write_text(json.dumps(self.result),encoding='utf-8')

    def test_real_development_frames_remain_separate_from_natural_earning_claims(self):
        receipt=gate.verify(self.root,'test',self.ids)
        self.assertEqual((receipt['verified_ability_frames'],receipt['verified_development_frames']),(4,3))
        self.assertFalse(receipt['progression_playthrough'])
        self.assertFalse(receipt['complete_client_acceptance'])

    def test_development_cannot_substitute_certificates_other_bodies_or_unpaid_effects(self):
        good=deepcopy(self.result)
        frost=MONARCH_DEVELOPMENT_FRAMES['monarch_frost_domain'];iron=MONARCH_DEVELOPMENT_FRAMES['monarch_iron_rebuke']
        for mutate in (
            lambda e:e['family_lineage_fixtures'].pop('monarch_frost_domain'),
            lambda e:e['family_lineage_fixtures']['monarch_iron_rebuke'].update(progression_playthrough=True),
            lambda e:e['screenshots'][frost]['family_phase'].update(server_paid_bodies=False),
            lambda e:e['screenshots'][frost]['family_phase'].update(synced_body_count=4),
            lambda e:e['screenshots'][frost]['family_phase']['synced_body_uuids'].pop(),
            lambda e:e['screenshots'][frost]['family_phase']['body_health'].__setitem__(0,0),
            lambda e:e['screenshots'][frost]['family_phase'].update(body_kind='unrelated_mob'),
            lambda e:e['screenshots'][frost]['family_phase'].update(render_marker='ice:effect_4'),
            lambda e:e['screenshots'][frost]['family_phase'].update(render_marker_in_frame=False),
            lambda e:e['screenshots'][frost]['family_phase'].update(gui_hidden=False),
            lambda e:e['screenshots'][iron]['family_phase'].update(native_prevented_damage=0),
            lambda e:e['screenshots'][iron]['family_phase'].update(native_melee_damage=0),
            lambda e:e['screenshots'][iron]['family_phase'].update(velocity_change_squared=0),
            lambda e:e['screenshots'][iron]['family_phase'].update(ticks_after_guard=60),
            lambda e:e['screenshots'][iron]['family_phase'].update(synced_counter_uuid=e['screenshots'][iron]['family_phase']['aggressor_uuid']),
            lambda e:e['screenshots'][iron]['family_phase'].update(demonstrated_specialization='monarch_iron_breach_counter'),
            lambda e:e['screenshots'][iron].update(source_ability='monarch_iron_manifestation'),
            lambda e:e['family_probe_checks'].pop('monarch_iron_rebuke'),
        ):
            self.result=deepcopy(good);mutate(self.result);self.save()
            with self.subTest(mutate=mutate),self.assertRaises(ValueError):gate.verify(self.root,'test',self.ids)

    def test_development_frame_files_and_hashes_are_verified_too(self):
        good=deepcopy(self.result)
        name=MONARCH_DEVELOPMENT_FRAMES['monarch_frost_manifestation']
        for changes in ({'filename':'../unexpected.png'},{'sha256':'0'*64},{'world_frame':0},{'close_caster_view':False}):
            self.result=deepcopy(good);self.result['screenshots'][name].update(changes);self.save()
            with self.subTest(changes=changes),self.assertRaises(ValueError):gate.verify(self.root,'test',self.ids)
        self.result=deepcopy(good);self.save();(self.root/(name+'.png')).unlink()
        with self.assertRaises(FileNotFoundError):gate.verify(self.root,'test',self.ids)

    def test_iron_follow_up_requires_real_input_release_bounded_motion_and_native_reach(self):
        good=deepcopy(self.result)
        name=MONARCH_DEVELOPMENT_FRAMES['monarch_iron_rebuke']
        mutations=(
            lambda value:value.pop('mode'),
            lambda value:value.update(unexpected=True),
            lambda value:value.update(mode='teleport'),
            lambda value:value.update(key_down_observed=False),
            lambda value:value.update(key_down_observed=1),
            lambda value:value.update(released_before_melee=False),
            lambda value:value.update(native_reachable=False),
            lambda value:value.update(forward_travel=0),
            lambda value:value.update(forward_travel=.01),
            lambda value:value.update(forward_travel=65),
            lambda value:value.update(forward_travel=float('nan')),
            lambda value:value.update(native_interaction_range=0),
            lambda value:value.update(native_interaction_range=True),
            lambda value:value.update(native_interaction_range=float('inf')),
            lambda value:value.update(native_interaction_range=65),
            lambda value:value.update(guard_actor_position=[0,0]),
            lambda value:value.update(guard_actor_position=[False,81,.5]),
            lambda value:value.update(melee_actor_position=[float('nan'),81,2]),
            lambda value:value.update(melee_actor_position=[30_000_001,81,2]),
            lambda value:value.update(guard_aggressor_position=[.5,81,6]),
            lambda value:value.update(melee_aggressor_position=[.5,81,8]),
        )
        for mutate in mutations:
            self.result=deepcopy(good)
            mutate(self.result['screenshots'][name]['family_phase']['native_follow_up'])
            self.save()
            with self.subTest(mutate=mutate),self.assertRaises(ValueError):gate.verify(self.root,'test',self.ids)
        self.result=deepcopy(good)
        self.result['screenshots'][name]['family_phase'].pop('native_follow_up')
        self.save()
        with self.assertRaises(ValueError):gate.verify(self.root,'test',self.ids)
        # Native reach uses the target's box, so valid body-origin separation can exceed it.
        self.result=deepcopy(good)
        follow=self.result['screenshots'][name]['family_phase']['native_follow_up']
        follow['melee_aggressor_position']=[.5,81,5.2]
        self.save()
        self.assertEqual(gate.verify(self.root,'test',self.ids)['verified_development_frames'],3)
