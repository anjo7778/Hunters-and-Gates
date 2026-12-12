"""Synthetic validator inputs only. These dictionaries are never runtime acceptance receipts."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from family_evidence import (catalog_at, verify_gameplay, NATIVE_ADMISSION_DENIALS,
    MONARCH_QUALIFICATION_ROOTS, PLAYER_ONLY_ADDITIONS, npc_only_capabilities)
from hunter_class_contract import MODEL, CLASS_SKILLS, JOB_VESSELS, ADOPTED_ONLY_PLAYER_SKILLS, inventory
from monarch_evidence_fixtures import lineages, materials, routes


def synthetic_class_receipt(catalog,with_npcs=True):
    active,retired=inventory(catalog)
    families={f['id'] for f in catalog['families'] if f['enabled']}
    abilities={a['id']:a for a in catalog['abilities'] if a['family'] in families}
    npc_only=npc_only_capabilities(catalog)
    denied={key:reason for key,reason in NATIVE_ADMISSION_DENIALS.items() if key in active}
    result={'schema':2,'character_system':MODEL,'source_commit':'test','catalog_sha256':'catalog-test',
        'players':{},'npcs':{},'class_admission':{'players':{},'npcs':{}},
        'retired_class_denied':{'players':{},'npcs':{}},'player_native_qualification_denied':denied,
        'npc_only_capabilities':npc_only,'player_lineage_fixtures':lineages(catalog),
        'npc_lineage_fixtures':lineages(catalog) if with_npcs else {},
        'player_material_fixtures':materials(catalog),'npc_material_fixtures':materials(catalog,npc=True) if with_npcs else {},
        'player_route_fixtures':routes(catalog),'npc_route_fixtures':routes(catalog) if with_npcs else {},
        'npc_authority_denied':[f['id'] for f in catalog['families'] if f['enabled'] and f.get('authority_eligible',False)] if with_npcs else []}
    result['player_monarch_qualification_fixtures']={key:{'setup':'synthetic_earned_state',
        'progression_playthrough':False,'monarch_id':job,'native_selection_committed':True,
        'native_unique_claim':True,'restores_original_native_state':True}
        for key,job in MONARCH_QUALIFICATION_ROOTS.items() if key in abilities}
    for scope,enabled in (('players',True),('npcs',with_npcs)):
        if not enabled:continue
        eligible=set(abilities) if scope=='players' else {key for key,a in abilities.items()
            if a.get('tier','awakening')!='authority' and key not in PLAYER_ONLY_ADDITIONS}
        positive=(set(active)&eligible)-(set(denied)|set(npc_only) if scope=='players' else set())
        result[scope]={family:sorted(key for key in positive if abilities[key]['family']==family) for family in families}
        for key in positive:
            expected=active[key];job=expected['native_job']
            result['class_admission'][scope][key]={'kind':expected['kind'],
                'native_class':expected['native_class'] or 'sololeveling:fighter',
                'native_job':job,'native_vessel':JOB_VESSELS.get(job,''),'native_claim_confirmed':bool(job),
                'owner_uuid':'00000000-0000-0000-0000-000000000001','progression_playthrough':False}
        for key in retired&eligible:
            result['retired_class_denied'][scope][key]={'native_class':'sololeveling:fighter','native_job':'',
                'registered_runtime_denied':True,'resource_unchanged':True,'cooldown_unchanged':True,
                'native_state_unchanged':True,'no_effects':True}
    return result


class NativeClassCatalogueEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.catalog=catalog_at(Path(__file__).resolve().parents[1])
        self.evidence=synthetic_class_receipt(self.catalog)

    def verify(self,value=None,with_npcs=True):
        return verify_gameplay(self.catalog,self.evidence if value is None else value,'test','catalog-test',with_npcs=with_npcs)

    def rejected(self,mutate):
        changed=deepcopy(self.evidence);mutate(changed)
        with self.assertRaises(ValueError):self.verify(changed)

    def test_complete_inventory_requires_positive_gameplay_and_all_retired_denials(self):
        active,retired=inventory(self.catalog)
        self.assertEqual(ADOPTED_ONLY_PLAYER_SKILLS,{'sans_awakened_eye','sans_sovereign_break_free'})
        self.assertTrue(ADOPTED_ONLY_PLAYER_SKILLS<=set(active))
        self.assertEqual(len(set(active)-ADOPTED_ONLY_PLAYER_SKILLS),167)
        self.assertEqual(len(active),169)
        self.assertEqual(len(retired),176)
        self.assertEqual(sum(map(len,CLASS_SKILLS.values())),19)
        proof=self.verify()
        self.assertEqual(proof['families'],74)
        self.assertEqual(proof['player_retired_denied'],176)
        self.assertEqual(proof['player_abilities'],160)
        self.assertEqual(proof['player_native_qualification_denied'],7)
        self.assertGreater(proof['npc_retired_denied'],0)
        self.assertEqual(proof['character_system'],MODEL)

    def test_adopted_only_utilities_cannot_be_reported_as_legacy_positive_or_retired(self):
        for key in ADOPTED_ONLY_PLAYER_SKILLS:
            with self.subTest(key=key):
                changed=deepcopy(self.evidence)
                changed['player_native_qualification_denied'].pop(key)
                changed['players']['sans'].append(key)
                changed['class_admission']['players'][key]=deepcopy(changed['class_admission']['players']['bone_barrage'])
                with self.assertRaisesRegex(ValueError,'adopted-only utility'):
                    self.verify(changed)
                self.rejected(lambda e:e['player_native_qualification_denied'].update({key:'native true Authority qualification unavailable'}))
                self.rejected(lambda e:e['npcs']['sans'].append(key))
                self.rejected(lambda e:e['retired_class_denied']['players'].update({key:deepcopy(e['retired_class_denied']['players']['arc_lightning'])}))

    def test_current_class_catalogue_rejects_legacy_or_stale_receipts(self):
        for mutate in (lambda e:e.update(schema=1),lambda e:e.pop('character_system'),
                lambda e:e.update(character_system='another_model'),lambda e:e.update(source_commit='old'),
                lambda e:e.update(catalog_sha256='old')):
            with self.subTest(mutation=mutate):self.rejected(mutate)

    def test_ordinary_class_techniques_cannot_be_silently_retired_or_borrow_another_class(self):
        self.rejected(lambda e:e['players']['fire'].remove('fire_1'))
        self.rejected(lambda e:e['class_admission']['players']['fire_1'].update(native_class='sololeveling:fighter'))
        self.rejected(lambda e:e['class_admission']['players']['fire_1'].update(kind='guarded_native_job',native_job='frost'))
        self.rejected(lambda e:e['retired_class_denied']['players'].update(fire_1=next(iter(e['retired_class_denied']['players'].values()))))

    def test_native_shadow_route_requires_shadow_without_granting_other_sans_techniques(self):
        from hunter_class_contract import verify_admission
        active,retired=inventory(self.catalog)
        key='sans_dimensional_shortcut'
        self.assertEqual(active[key]['native_job'],'shadow')
        self.assertEqual(active['sans_bone_spikes']['native_job'],'judgment')
        proof={'kind':'guarded_native_job','native_class':'sololeveling:fighter',
            'native_job':'shadow','native_vessel':'sololeveling:ashborn','native_claim_confirmed':True,
            'owner_uuid':'00000000-0000-0000-0000-000000000001','progression_playthrough':False}
        verify_admission({key:proof},{key},active)
        for changes in ({'native_job':'judgment','native_vessel':'huntersgates:soul_warden'},
                        {'native_claim_confirmed':False}):
            with self.subTest(changes=changes),self.assertRaises(ValueError):
                verify_admission({key:{**proof,**changes}},{key},active)

    def test_advanced_techniques_require_the_exact_native_job_vessel_and_claim(self):
        for fields in ({'native_job':'iron_body'},{'native_vessel':'huntersgates:iron_body'},
                {'native_claim_confirmed':False},{'native_claim_confirmed':1},
                {'native_job':'','native_vessel':'','native_claim_confirmed':False},
                {'progression_playthrough':True}):
            with self.subTest(fields=fields):self.rejected(lambda e:e['class_admission']['players']['monarch_frost_domain'].update(fields))

    def test_retirement_is_actual_no_effect_no_payment_rejection_for_every_identifier(self):
        key=next(iter(self.evidence['retired_class_denied']['players']))
        for field in ('registered_runtime_denied','resource_unchanged','cooldown_unchanged','native_state_unchanged','no_effects'):
            for invalid in (False,1,None):
                with self.subTest(field=field,invalid=invalid):self.rejected(lambda e:e['retired_class_denied']['players'][key].update({field:invalid}))
        self.rejected(lambda e:e['retired_class_denied']['players'].pop(key))
        family=next(a['family'] for a in self.catalog['abilities'] if a['id']==key)
        self.rejected(lambda e:e['players'][family].append(key))

    def test_original_native_qualification_and_material_lineage_route_gates_remain_required(self):
        for key in ('player_monarch_qualification_fixtures','player_lineage_fixtures','npc_lineage_fixtures',
                'player_material_fixtures','npc_material_fixtures','player_route_fixtures','npc_route_fixtures',
                'npc_only_capabilities','npc_authority_denied'):
            with self.subTest(key=key):self.rejected(lambda e:e.pop(key))
        key=next(iter(self.evidence['player_native_qualification_denied']))
        self.rejected(lambda e:e['player_native_qualification_denied'].update({key:'generic retired skill'}))

    def test_every_family_actor_scope_and_exact_owner_remain_required(self):
        self.rejected(lambda e:e['npcs'].pop('fire'))
        self.rejected(lambda e:e['players']['fire'].append(e['players']['fire'][0]))
        for invalid in ('','00000000-0000-0000-0000-000000000000','not-a-uuid',None):
            with self.subTest(owner=invalid):self.rejected(lambda e:e['class_admission']['players']['fire_1'].update(owner_uuid=invalid))

    def test_absence_scope_requires_all_player_cases_and_explicitly_empty_npc_evidence(self):
        evidence=synthetic_class_receipt(self.catalog,with_npcs=False)
        self.assertEqual(self.verify(evidence,with_npcs=False)['mode'],'without_optional_society')
        evidence['class_admission']['npcs']=deepcopy(self.evidence['class_admission']['npcs'])
        with self.assertRaises(ValueError):self.verify(evidence,with_npcs=False)


if __name__=='__main__':unittest.main()
