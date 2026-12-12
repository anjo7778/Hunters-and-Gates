from pathlib import Path
from copy import deepcopy
import json
import sys
import tempfile
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_client_smoke import (verify,verify_family_probes,formation_steps,verify_native_qualification_denials,
                                 verify_qualification_fixtures,verify_npc_monarch_gallery)
from family_evidence import (verify_lineage_fixtures,verify_material_fixtures,verify_route_fixtures,
                             NATIVE_ADOPTED_MODE_DENIALS)
from monarch_evidence_fixtures import add_npc_gallery,lineages,materials,routes


class FamilyClientProbeTests(unittest.TestCase):
    def test_frost_and_iron_baseline_stays_unearned_while_advanced_setup_is_explicit(self):
        catalog={'abilities':[{'id':key} for key in ('monarch_frost_domain','monarch_frost_manifestation',
                                                   'monarch_iron_rebuke','monarch_iron_manifestation')]}
        self.assertEqual(lineages(catalog),{})
        verify_lineage_fixtures(catalog,{})
        advanced=lineages(catalog,advanced=True)
        verify_lineage_fixtures(catalog,advanced,advanced=True)
        with self.assertRaises(ValueError):verify_lineage_fixtures(catalog,advanced)
        with self.assertRaises(ValueError):verify_lineage_fixtures(catalog,{},advanced=True)
        for mutate in (
            lambda e:e['monarch_frost_domain']['certificate_ids'].pop(),
            lambda e:e['monarch_iron_rebuke'].update(progression_playthrough=True),
            lambda e:e['monarch_iron_manifestation'].update(authenticated_identity=False),
            lambda e:e['monarch_frost_manifestation'].update(original_portfolio_restored_on_close=False),
        ):
            changed=deepcopy(advanced);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):
                verify_lineage_fixtures(catalog,changed,advanced=True)

    def test_void_placement_receipt_cannot_claim_a_route_travel_playthrough(self):
        catalog={'abilities':[{'id':'monarch_void_route'}]};valid=routes(catalog)
        verify_route_fixtures(catalog,valid)
        for mutate in (
            lambda e:e.clear(),
            lambda e:e['monarch_void_route'].update(travel_playthrough=True),
            lambda e:e['monarch_void_route'].update(recorded_current_position=False),
            lambda e:e['monarch_void_route'].update(new_owned_endpoints=2),
            lambda e:e['monarch_void_route'].update(prior_owned_routes_restored_on_close=False),
        ):
            changed=deepcopy(valid);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):verify_route_fixtures(catalog,changed)

    def test_creation_material_receipt_requires_exact_original_owner_and_real_debit(self):
        catalog={'abilities':[{'id':'monarch_creation_workshop'},{'id':'monarch_creation_construct'}]}
        for npc in (False,True):
            valid=materials(catalog,npc);verify_material_fixtures(catalog,valid,npc=npc)
            for mutate in (
                lambda e:e.pop('monarch_creation_construct'),
                lambda e:e['monarch_creation_workshop'].update(spent_iron_ingots=0),
                lambda e:e['monarch_creation_workshop'].update(remaining_iron_ingots=3),
                lambda e:e['monarch_creation_workshop'].update(initial_iron_ingots=64),
                lambda e:e['monarch_creation_workshop'].update(natural_procurement_playthrough=True),
                lambda e:e['monarch_creation_workshop'].update(no_refill_during_cast=False),
                lambda e:e['monarch_creation_workshop'].update(native_inventory_owner='player_inventory' if npc else 'hunter_commerce'),
            ):
                changed=deepcopy(valid);mutate(changed)
                with self.subTest(npc=npc,changed=changed),self.assertRaises(ValueError):verify_material_fixtures(catalog,changed,npc=npc)

    def test_shadow_gallery_requires_a_paid_saved_npc_and_its_own_visible_body(self):
        catalog={'abilities':[
            {'id':'monarch_shadow_retinue','operators':[{'type':'summon'}]},
            {'id':'monarch_shadow_manifestation','operators':[{'type':'transformation','scale':1.2}]}]}
        valid=add_npc_gallery(catalog,{})
        self.assertEqual(verify_npc_monarch_gallery(catalog,valid),{'monarch_shadow_retinue','monarch_shadow_manifestation'})
        key='monarch_shadow_retinue';frame='npc_family_'+key
        for mutate in (
            lambda e:e['family_npc_native_casts'].pop(),
            lambda e:e['family_npc_native_casts'].append(key),
            lambda e:e.update(family_native_casts=[key]),
            lambda e:e.update(family_gameplay={key:{'mana_before':100,'mana_after':90}}),
            lambda e:e.update(family_native_qualification_denied={key:{}}),
            lambda e:e['family_npc_qualification_fixtures'][key].update(progression_playthrough=True),
            lambda e:e['family_npc_qualification_fixtures'][key].update(eligible_hostile_defeat_recorded=False),
            lambda e:e['family_npc_qualification_fixtures'][key].update(saved_retainer_count=0),
            lambda e:e['family_npc_gameplay'][key].update(native_fatigue_after=0),
            lambda e:e['family_npc_gameplay'][key].update(native_skill_uses=2),
            lambda e:e['family_npc_gameplay'][key].update(native_unique_claim=False),
            lambda e:e['family_npc_gameplay'][key].update(fixture_profile_and_claim_removed=False),
            lambda e:e['family_npc_gameplay'][key].update(target_health_after=500),
            lambda e:e['family_npc_gameplay'][key].update(caster_entity_uuid=e['family_npc_gameplay'][key]['native_hunter_uuid']),
            lambda e:e['screenshots'][frame].update(actor_scope='player'),
            lambda e:e['screenshots'][frame].update(native_actor_visible=False),
            lambda e:e['screenshots'][frame].update(visible_retainer_types=[]),
            lambda e:e['screenshots']['npc_family_monarch_shadow_manifestation'].update(client_actor_scale=1),
        ):
            changed=deepcopy(valid);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):verify_npc_monarch_gallery(catalog,changed)

    def test_lineage_fixture_cannot_claim_natural_certificates_or_another_monarchs_ownership(self):
        catalog={'abilities':[{'id':'monarch_evolution_pack'},{'id':'monarch_judgment_domain'}]}
        valid=lineages(catalog);verify_lineage_fixtures(catalog,valid)
        for mutate in (
            lambda e:e.pop('monarch_evolution_pack'),
            lambda e:e['monarch_evolution_pack'].update(progression_playthrough=True),
            lambda e:e['monarch_evolution_pack'].update(authenticated_identity=False),
            lambda e:e['monarch_evolution_pack'].update(monarch_id='destruction'),
            lambda e:e['monarch_evolution_pack']['certificate_ids'].pop(),
            lambda e:e['monarch_evolution_pack']['certificate_ids'].append('monarch_judgment_guard'),
            lambda e:e['monarch_evolution_pack'].update(original_portfolio_restored_on_close=1),
        ):
            changed=deepcopy(valid);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):verify_lineage_fixtures(catalog,changed)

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

    def test_adopted_only_utilities_need_two_actual_legacy_denials_with_no_positive_substitute(self):
        catalog={'abilities':[{'id':key,'family':'sans','operators':[{'type':'extension'}]}
                              for key in NATIVE_ADOPTED_MODE_DENIALS]}
        valid={'family_native_qualification_denied':{},'screenshots':{}}
        for key,reason in NATIVE_ADOPTED_MODE_DENIALS.items():
            name='probe_'+key+'_native_gate'
            valid['family_native_qualification_denied'][key]={'reason':reason,'native_dispatch_recognized':True,
                'committed_casts':0,'mana_before':100,'mana_after':100,'cooldown_started':False,
                'native_qualification_available':False,'native_state_preserved':True,'screen_capture':name,
                'world_sans_ranged_version':0,'automatic_learning_available':False,'no_effects':True}
            valid['screenshots'][name]={'source_ability':key,'render_frame':42,'family_screen':{
                'ability':key,'reason':reason,'committed_casts':0,'native_qualification_available':False,'drawn_frames':3}}
        self.assertEqual(verify_native_qualification_denials(catalog,valid),set(NATIVE_ADOPTED_MODE_DENIALS))
        with self.assertRaisesRegex(ValueError,'adopted-only utility'):
            verify_native_qualification_denials(catalog,{'family_native_casts':list(NATIVE_ADOPTED_MODE_DENIALS)})
        for key in NATIVE_ADOPTED_MODE_DENIALS:
            name='probe_'+key+'_native_gate'
            for mutate in (
                lambda e:e['family_native_qualification_denied'].pop(key),
                lambda e:e['family_native_qualification_denied'][key].update(world_sans_ranged_version=1),
                lambda e:e['family_native_qualification_denied'][key].update(world_sans_ranged_version=False),
                lambda e:e['family_native_qualification_denied'][key].update(automatic_learning_available=True),
                lambda e:e['family_native_qualification_denied'][key].update(no_effects=False),
                lambda e:e['family_native_qualification_denied'][key].update(committed_casts=1),
                lambda e:e['family_native_qualification_denied'][key].update(mana_after=99),
                lambda e:e['family_native_qualification_denied'][key].update(cooldown_started=True),
                lambda e:e['screenshots'].pop(name),
                lambda e:e['screenshots'][name]['family_screen'].update(drawn_frames=0),
                lambda e:e.update(family_native_casts=[key]),
                lambda e:e.update(family_gameplay={key:{'mana_before':100,'mana_after':90}}),
                lambda e:e.update(family_render_audit={key:['sans:effect_4']}),
            ):
                changed=deepcopy(valid);mutate(changed)
                with self.subTest(key=key,mutation=mutate),self.assertRaises(ValueError):
                    verify_native_qualification_denials(catalog,changed)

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

    def test_rendered_monarchs_need_the_exact_positive_native_qualification_receipts(self):
        catalog={'abilities':[{'id':'monarch_frost_domain'},{'id':'monarch_iron_manifestation'}]}
        valid={'family_qualification_fixtures':{key:{'setup':'synthetic_earned_state','progression_playthrough':False,
            'monarch_id':identity,'native_selection_committed':True,'native_unique_claim':True,
            'restores_original_native_state':True} for key,identity in (
                ('monarch_frost_domain','frost'),('monarch_iron_manifestation','iron_body'))}}
        verify_qualification_fixtures(catalog,valid)
        for mutate in (
            lambda e:e['family_qualification_fixtures'].pop('monarch_frost_domain'),
            lambda e:e['family_qualification_fixtures']['monarch_frost_domain'].update(native_unique_claim=False),
            lambda e:e['family_qualification_fixtures']['monarch_iron_manifestation'].update(native_selection_committed=False),
            lambda e:e['family_qualification_fixtures']['monarch_iron_manifestation'].update(progression_playthrough=True),
            lambda e:e['family_qualification_fixtures']['monarch_frost_domain'].update(monarch_id='shadow'),
            lambda e:e['family_qualification_fixtures']['monarch_frost_domain'].update(restores_original_native_state=1),
        ):
            changed=deepcopy(valid);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):verify_qualification_fixtures(catalog,changed)
