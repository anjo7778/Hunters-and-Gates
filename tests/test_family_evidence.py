from pathlib import Path
from copy import deepcopy
import sys
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from family_evidence import (catalog_at,verify_gameplay,PLAYER_ONLY_ADDITIONS,NATIVE_QUALIFICATION_DENIALS,
                             MONARCH_QUALIFICATION_ROOTS,NPC_ONLY_CAPABILITIES,npc_only_capabilities)
from monarch_evidence_fixtures import lineages,materials,routes
from hunter_class_contract import ADOPTED_ONLY_PLAYER_SKILLS


class FamilyEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.catalog=catalog_at(Path(__file__).resolve().parents[1])
        # Retain the historical schema-one rejection/upgrade contract. Current
        # class receipts have a separate strict schema-two test inventory.
        self.catalog.pop('character_system',None)
        # These two new version-one utilities never existed in the historical
        # full-kit contract. Every prior registered ID remains in this fixture.
        self.catalog['abilities']=[a for a in self.catalog['abilities'] if a['id'] not in ADOPTED_ONLY_PLAYER_SKILLS]
        families=[f["id"] for f in self.catalog["families"] if f["enabled"]]
        eligible=[f['id'] for f in self.catalog['families'] if f['enabled'] and f.get('authority_eligible',False)]
        self.evidence={"schema":1,"source_commit":"test","players":{},"npcs":{},"npc_authority_denied":eligible}
        self.evidence['npc_only_capabilities'] = npc_only_capabilities(self.catalog)
        self.evidence['player_lineage_fixtures']=lineages(self.catalog)
        self.evidence['npc_lineage_fixtures']=lineages(self.catalog)
        self.evidence['player_material_fixtures']=materials(self.catalog)
        self.evidence['npc_material_fixtures']=materials(self.catalog,npc=True)
        self.evidence['player_route_fixtures']=routes(self.catalog)
        self.evidence['npc_route_fixtures']=routes(self.catalog)
        self.evidence['player_monarch_qualification_fixtures'] = {
            key: {'setup': 'synthetic_earned_state', 'progression_playthrough': False, 'monarch_id': monarch,
                  'native_selection_committed': True, 'native_unique_claim': True, 'restores_original_native_state': True}
            for key, monarch in MONARCH_QUALIFICATION_ROOTS.items()
            if key in {a['id'] for a in self.catalog['abilities']}}
        for family in families:
            kit=[a for a in self.catalog["abilities"] if a["family"]==family]
            self.evidence["players"][family]=[a["id"] for a in kit if a['id'] not in NPC_ONLY_CAPABILITIES]
            self.evidence["npcs"][family]=[a["id"] for a in kit if a.get("tier","awakening")!="authority" and a["id"] not in PLAYER_ONLY_ADDITIONS]

    def test_complete_exact_kit_matrix_is_required(self):
        self.assertEqual(verify_gameplay(self.catalog,self.evidence,"test")["families"],74)
        for mutation in (lambda e:e["players"]["fire"].pop(),lambda e:e["npcs"].pop("fire"),lambda e:e["npc_authority_denied"].remove("sans"),lambda e:e["npcs"]["fire"].append("sans_authority")):
            e=deepcopy(self.evidence);mutation(e)
            with self.assertRaises(ValueError):verify_gameplay(self.catalog,e,"test")

    def test_current_adopted_utilities_cannot_be_added_as_historical_positive_gameplay(self):
        from family_evidence import NATIVE_ADOPTED_MODE_DENIALS
        catalog=deepcopy(self.catalog);evidence=deepcopy(self.evidence)
        for key in ADOPTED_ONLY_PLAYER_SKILLS:
            catalog['abilities'].append({'id':key,'family':'sans','tier':'awakening'})
            evidence['players']['sans'].append(key)
        with self.assertRaisesRegex(ValueError,'adopted-only utility'):
            verify_gameplay(catalog,evidence,'test')
        evidence['players']['sans']=[key for key in evidence['players']['sans'] if key not in ADOPTED_ONLY_PLAYER_SKILLS]
        evidence['player_native_qualification_denied']=dict(NATIVE_ADOPTED_MODE_DENIALS)
        self.assertEqual(verify_gameplay(catalog,evidence,'test')['player_native_qualification_denied'],2)

    def test_monarch_casts_require_exact_native_qualification_without_claiming_a_playthrough(self):
        key = 'monarch_frost_domain'
        for mutate in (
            lambda e:e.pop('player_monarch_qualification_fixtures'),
            lambda e:e['player_monarch_qualification_fixtures'].pop(key),
            lambda e:e['player_monarch_qualification_fixtures'][key].update(monarch_id='iron_body'),
            lambda e:e['player_monarch_qualification_fixtures'][key].update(progression_playthrough=True),
            lambda e:e['player_monarch_qualification_fixtures'][key].update(native_selection_committed=False),
            lambda e:e['player_monarch_qualification_fixtures'][key].update(native_unique_claim=1),
            lambda e:e['player_monarch_qualification_fixtures'][key].update(restores_original_native_state=False),
        ):
            changed = deepcopy(self.evidence);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):verify_gameplay(self.catalog,changed,'test')

    def test_old_commit_evidence_is_rejected(self):
        with self.assertRaisesRegex(ValueError,"current source"):verify_gameplay(self.catalog,self.evidence,"other")
        with self.assertRaisesRegex(ValueError,"different kit definitions"):verify_gameplay(self.catalog,self.evidence,"test","changed-catalog")

    def test_absent_society_requires_every_current_player_skill_from_its_own_fixture(self):
        evidence=deepcopy(self.evidence)
        evidence.update(npcs={},npc_authority_denied=[],npc_lineage_fixtures={},npc_material_fixtures={},npc_route_fixtures={})
        self.assertEqual(verify_gameplay(self.catalog,evidence,"test",with_npcs=False)["player_abilities"],len(self.catalog['abilities'])-len(evidence['npc_only_capabilities']))
        for mutation in (lambda e:e['players']['fire'].pop(),lambda e:e['players']['fire'].append(e['players']['fire'][0]),
                         lambda e:e['players'].pop('sans'),lambda e:e.update(npcs={'sans':[]})):
            changed=deepcopy(evidence);mutation(changed)
            with self.subTest(changed=changed.keys()),self.assertRaises(ValueError):
                verify_gameplay(self.catalog,changed,"test",with_npcs=False)
        with self.assertRaises(ValueError):verify_gameplay(self.catalog,evidence,"other",with_npcs=False)

    def test_new_sans_player_only_casts_remain_mandatory_for_players(self):
        new_ids = {"sans_skeletal_reconstruction", "sans_soul_dominion",
                   "sans_blastermination", "sans_skeletal_cataclysm"}
        self.assertTrue(new_ids <= PLAYER_ONLY_ADDITIONS)
        self.assertTrue(new_ids <= set(self.evidence["players"]["sans"]))
        self.assertFalse(new_ids & set(self.evidence["npcs"]["sans"]))
        for ability in new_ids:
            missing = deepcopy(self.evidence)
            missing["players"]["sans"].remove(ability)
            with self.assertRaisesRegex(ValueError, "Incomplete native gameplay coverage for sans"):
                verify_gameplay(self.catalog, missing, "test")
            denied = deepcopy(self.evidence)
            denied["npcs"]["sans"].append(ability)
            with self.assertRaisesRegex(ValueError, "Incomplete native gameplay coverage for sans"):
                verify_gameplay(self.catalog, denied, "test")
        # Ordinary NPC coverage and the legacy Authority denial are unchanged.
        missing = deepcopy(self.evidence)
        missing["npcs"]["sans"].remove("sans_blue_bones")
        with self.assertRaisesRegex(ValueError, "Incomplete native gameplay coverage for sans"):
            verify_gameplay(self.catalog, missing, "test")

    def test_osteoforge_requires_player_gameplay_and_rejects_npc_evidence(self):
        self.assertIn("sans_osteoforge", PLAYER_ONLY_ADDITIONS)
        self.assertIn("sans_osteoforge", self.evidence["players"]["sans"])
        self.assertNotIn("sans_osteoforge", self.evidence["npcs"]["sans"])
        missing = deepcopy(self.evidence)
        missing["players"]["sans"].remove("sans_osteoforge")
        with self.assertRaisesRegex(ValueError, "Incomplete native gameplay coverage for sans"):
            verify_gameplay(self.catalog, missing, "test")
        invalid = deepcopy(self.evidence)
        invalid["npcs"]["sans"].append("sans_osteoforge")
        with self.assertRaisesRegex(ValueError, "Incomplete native gameplay coverage for sans"):
            verify_gameplay(self.catalog, invalid, "test")

    def test_only_exact_native_qualification_gates_can_supply_negative_coverage(self):
        catalog=deepcopy(self.catalog);evidence=deepcopy(self.evidence)
        present={a['id'] for a in catalog['abilities']}
        for ability in NATIVE_QUALIFICATION_DENIALS:
            if ability not in present:catalog['abilities'].append({'id':ability,'family':'sans','tier':'authority'})
            evidence['players']['sans']=[a for a in evidence['players']['sans'] if a!=ability]
        evidence['player_native_qualification_denied']=dict(NATIVE_QUALIFICATION_DENIALS)
        result=verify_gameplay(catalog,evidence,'test')
        self.assertEqual(result['player_native_qualification_denied'],4)
        self.assertEqual(result['player_abilities'],len(catalog['abilities'])-4-len(evidence['npc_only_capabilities']))
        for mutate in (
            lambda e:e['player_native_qualification_denied'].update(bone_barrage='native true Authority qualification unavailable'),
            lambda e:e['player_native_qualification_denied'].pop('sans_final_judgment'),
            lambda e:e['players']['sans'].append('sans_final_judgment'),
            lambda e:e['player_native_qualification_denied'].update(sans_final_judgment='skip'),
        ):
            changed=deepcopy(evidence);mutate(changed)
            with self.assertRaises(ValueError):verify_gameplay(catalog,changed,'test')

    def test_generic_matrix_may_report_the_actual_missing_native_route(self):
        catalog=deepcopy(self.catalog);evidence=deepcopy(self.evidence);key='sans_dimensional_shortcut'
        if key not in {a['id'] for a in catalog['abilities']}:catalog['abilities'].append({'id':key,'family':'sans','tier':'master'})
        evidence['players']['sans']=[a for a in evidence['players']['sans'] if a!=key]
        evidence['player_native_qualification_denied']={key:'native discovered route unavailable in fixture'}
        self.assertEqual(verify_gameplay(catalog,evidence,'test')['player_native_qualification_denied'],1)
        evidence['player_native_qualification_denied'][key]='native true Authority qualification unavailable'
        with self.assertRaises(ValueError):verify_gameplay(catalog,evidence,'test')

    def test_shadow_adapters_require_positive_npc_casts_and_no_player_substitute(self):
        catalog=deepcopy(self.catalog);evidence=deepcopy(self.evidence)
        present={ability['id'] for ability in catalog['abilities']}
        for key in NPC_ONLY_CAPABILITIES:
            if key not in present:
                catalog['abilities'].append({'id':key,'family':'necromancy','tier':'master'})
                evidence['npcs']['necromancy'].append(key)
        evidence['npc_only_capabilities']=npc_only_capabilities(catalog)
        self.assertEqual(verify_gameplay(catalog,evidence,'test')['npc_only_capabilities'],2)
        key='monarch_shadow_retinue'
        for mutate in (
            lambda e:e.pop('npc_only_capabilities'),
            lambda e:e['npc_only_capabilities'].pop(key),
            lambda e:e['npc_only_capabilities'][key].update(actor_scope='player_and_npc'),
            lambda e:e['npc_only_capabilities'][key].update(native_player_owner='huntersgates:shadow'),
            lambda e:e['npc_only_capabilities'][key].update(native_selection_committed=True),
            lambda e:e['npc_only_capabilities'].update(monarch_frost_domain=NPC_ONLY_CAPABILITIES[key]),
            lambda e:e['npcs']['necromancy'].remove(key),
            lambda e:e['npcs']['necromancy'].append(key),
            lambda e:e['players']['necromancy'].append(key),
            lambda e:e.update(player_native_qualification_denied={key:'native true Authority qualification unavailable'}),
            lambda e:e['player_monarch_qualification_fixtures'].update({key:{'monarch_id':'shadow'}}),
        ):
            changed=deepcopy(evidence);mutate(changed)
            with self.subTest(changed=changed),self.assertRaises(ValueError):verify_gameplay(catalog,changed,'test')

    def test_absent_society_declares_shadow_scope_without_claiming_execution(self):
        catalog=deepcopy(self.catalog);evidence=deepcopy(self.evidence)
        present={ability['id'] for ability in catalog['abilities']}
        for key in NPC_ONLY_CAPABILITIES:
            if key not in present:catalog['abilities'].append({'id':key,'family':'necromancy','tier':'master'})
        evidence.update(npcs={},npc_authority_denied=[],npc_lineage_fixtures={},npc_material_fixtures={},npc_route_fixtures={},npc_only_capabilities=npc_only_capabilities(catalog))
        receipt=verify_gameplay(catalog,evidence,'test',with_npcs=False)
        self.assertEqual(receipt['npc_only_capabilities'],2)
        self.assertNotIn('npc_abilities',receipt)
        evidence['players']['necromancy'].append('monarch_shadow_manifestation')
        with self.assertRaises(ValueError):verify_gameplay(catalog,evidence,'test',with_npcs=False)
