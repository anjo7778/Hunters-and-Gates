from pathlib import Path
from copy import deepcopy
import json
import sys
import tempfile
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_client_smoke import verify,verify_family_probes,formation_steps,verify_native_qualification_denials,verify_qualification_fixtures


class FamilyClientProbeTests(unittest.TestCase):
    def test_focused_gallery_cannot_substitute_for_complete_client_acceptance(self):
        with tempfile.TemporaryDirectory() as directory:
            evidence=Path(directory)
            for status in ('focused_passed','passed'):
                receipt={'schema':1,'status':status,'source_commit':'current',
                         'verification_scope':'focused_gallery','gallery_selection':['sans_blaster_shield']}
                (evidence/'result.json').write_text(json.dumps(receipt),encoding='utf-8')
                with self.subTest(status=status),self.assertRaisesRegex(ValueError,'Focused gallery evidence'):
                    verify(evidence,expected='current')

    def test_new_family_extensions_require_independently_discovered_client_assertions(self):
        catalog={'abilities':[{'id':'water_contract_probe','operators':[{'type':'extension'}]}]}
        verify_family_probes(catalog,{'family_probe_checks':{'water_contract_probe':['actual nine-node production renderer observed']}})
        for checks in (None,[],[''],['x'*257],['observed']*33,True):
            with self.subTest(checks=checks),self.assertRaises(ValueError):
                verify_family_probes(catalog,{'family_probe_checks':{'water_contract_probe':checks}})
        with self.assertRaises(ValueError):verify_family_probes(catalog,{})

    def test_existing_native_operators_do_not_require_synthetic_provider_assertions(self):
        verify_family_probes({'abilities':[{'id':'old','operators':[{'type':'beam'}]}]}, {})

    def test_custom_node_data_does_not_require_an_unrelated_legacy_formation_renderer(self):
        beam={'type':'beam','node_count':9}
        ability={'operators':[beam,{'type':'extension','node_count':9},
                              {'type':'field','node_count':9},{'type':'formation','behavior':'armament','node_count':9}]}
        self.assertEqual(formation_steps(ability),[beam])

    def test_unavailable_native_root_requires_actual_denial_and_rendered_screen(self):
        key='sans_final_judgment';reason='native true Authority qualification unavailable';name='probe_'+key+'_native_gate'
        catalog={'abilities':[{'id':key,'family':'sans'},{'id':'bone_barrage','family':'sans'}]}
        evidence={'family_native_qualification_denied':{key:{'reason':reason,'native_dispatch_recognized':True,
            'committed_casts':0,'mana_before':100,'mana_after':100,'cooldown_started':False,
            'native_qualification_available':False,'native_state_preserved':True,'screen_capture':name}},
            'screenshots':{name:{'source_ability':key,'render_frame':42,'family_screen':{
                'ability':key,'reason':reason,'committed_casts':0,'native_qualification_available':False,'drawn_frames':3}}}}
        self.assertEqual(verify_native_qualification_denials(catalog,evidence),{key})
        for mutate in (
            lambda e:e['family_native_qualification_denied'][key].update(committed_casts=1),
            lambda e:e['family_native_qualification_denied'][key].update(mana_after=99),
            lambda e:e['family_native_qualification_denied'][key].update(native_state_preserved=False),
            lambda e:e['family_native_qualification_denied'][key].update(cooldown_started=True),
            lambda e:e['family_native_qualification_denied'][key].update(reason='skip'),
            lambda e:e['family_native_qualification_denied'].update(bone_barrage=e['family_native_qualification_denied'][key]),
            lambda e:e['screenshots'][name]['family_screen'].update(drawn_frames=0),
            lambda e:e['screenshots'][name].update(source_ability='bone_barrage'),
            lambda e:e.update(family_native_casts=[key]),
            lambda e:e.update(family_render_audit={key:['sans:beam_firing']}),
        ):
            changed=deepcopy(evidence);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):verify_native_qualification_denials(catalog,changed)

    def test_ordinary_skill_cannot_be_declared_an_unavailable_native_gate(self):
        with self.assertRaises(ValueError):
            verify_native_qualification_denials({'abilities':[{'id':'bone_barrage','family':'sans'}]},
                {'family_native_qualification_denied':{'bone_barrage':{}}})

    def test_new_transcendent_render_fixture_cannot_claim_earned_progression_or_future_native_permission(self):
        catalog={'abilities':[{'id':'sans_causality_lock'},{'id':'sans_gaster_constellation'},{'id':'sans_final_judgment'}]}
        receipt={'setup':'synthetic_earned_state','progression_playthrough':False,'new_transcendent_qualified':True,
                 'master_certificates':6,'transcendence_trial_certified':True,'true_authority_qualified':False,
                 'god_qualified':False,'native_state_preserved':True}
        valid={'family_qualification_fixtures':{key:dict(receipt) for key in ('sans_causality_lock','sans_gaster_constellation')}}
        verify_qualification_fixtures(catalog,valid)
        for mutate in (
            lambda e:e['family_qualification_fixtures'].pop('sans_causality_lock'),
            lambda e:e['family_qualification_fixtures'].update(sans_final_judgment=dict(receipt)),
            lambda e:e['family_qualification_fixtures']['sans_causality_lock'].update(progression_playthrough=True),
            lambda e:e['family_qualification_fixtures']['sans_causality_lock'].update(new_transcendent_qualified=False),
            lambda e:e['family_qualification_fixtures']['sans_causality_lock'].update(master_certificates=5),
            lambda e:e['family_qualification_fixtures']['sans_causality_lock'].update(transcendence_trial_certified=False),
            lambda e:e['family_qualification_fixtures']['sans_causality_lock'].update(true_authority_qualified=True),
            lambda e:e['family_qualification_fixtures']['sans_causality_lock'].update(god_qualified=True),
            lambda e:e['family_qualification_fixtures']['sans_causality_lock'].update(native_state_preserved=False),
            lambda e:e['family_qualification_fixtures']['sans_causality_lock'].update(new_transcendent_qualified=1),
        ):
            changed=deepcopy(valid);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):verify_qualification_fixtures(catalog,changed)
        verify_qualification_fixtures({'abilities':[{'id':'bone_barrage'}]}, {})


    def test_retirement_keeps_every_other_registered_sans_root_in_positive_or_native_denial_coverage(self):
        from verify_client_smoke import CATALOG, GALLERY, LEGACY, RETIRED_ABILITIES
        sans = {ability['id'] for ability in CATALOG['abilities'] if ability['family'] == 'sans'}
        active = {key for key, ability in GALLERY.items() if ability['family'] == 'sans'}
        self.assertEqual(RETIRED_ABILITIES, {'sans_gaster_colossus'})
        self.assertEqual(active | (LEGACY & sans) | RETIRED_ABILITIES, sans)
        self.assertEqual(len(sans - RETIRED_ABILITIES), len(sans) - 1)
