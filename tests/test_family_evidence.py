from pathlib import Path
from copy import deepcopy
import sys
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from family_evidence import catalog_at,verify_gameplay,PLAYER_ONLY_ADDITIONS,NATIVE_QUALIFICATION_DENIALS,RETIRED_ABILITIES,RETIRED_REASON


class FamilyEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.catalog=catalog_at(Path(__file__).resolve().parents[1])
        families=[f["id"] for f in self.catalog["families"] if f["enabled"]]
        eligible=[f['id'] for f in self.catalog['families'] if f['enabled'] and f.get('authority_eligible',False)]
        self.evidence={"schema":1,"source_commit":"test","players":{},"npcs":{},"npc_authority_denied":eligible,"player_retired_denied":{key:RETIRED_REASON for key in RETIRED_ABILITIES}}
        for family in families:
            kit=[a for a in self.catalog["abilities"] if a["family"]==family]
            self.evidence["players"][family]=[a["id"] for a in kit if a["id"] not in RETIRED_ABILITIES]
            self.evidence["npcs"][family]=[a["id"] for a in kit if a.get("tier","awakening")!="authority" and a["id"] not in PLAYER_ONLY_ADDITIONS]

    def test_complete_exact_kit_matrix_is_required(self):
        self.assertEqual(verify_gameplay(self.catalog,self.evidence,"test")["families"],74)
        for mutation in (lambda e:e["players"]["fire"].pop(),lambda e:e["npcs"].pop("fire"),lambda e:e["npc_authority_denied"].remove("sans"),lambda e:e["npcs"]["fire"].append("sans_authority")):
            e=deepcopy(self.evidence);mutation(e)
            with self.assertRaises(ValueError):verify_gameplay(self.catalog,e,"test")

    def test_retired_summon_requires_native_refusal_instead_of_positive_gameplay_or_silent_omission(self):
        self.assertEqual(RETIRED_ABILITIES, {"sans_gaster_colossus"})
        for mutate in (
            lambda e:e.pop("player_retired_denied"),
            lambda e:e["player_retired_denied"].pop("sans_gaster_colossus"),
            lambda e:e["player_retired_denied"].update(sans_gaster_colossus="skip"),
            lambda e:e["player_retired_denied"].update(sans_soul_drain=RETIRED_REASON),
            lambda e:e["players"]["sans"].append("sans_gaster_colossus"),
            lambda e:e["players"]["sans"].remove("sans_soul_drain"),
            lambda e:e["players"]["sans"].remove("sans_causality_lock"),
            lambda e:e["npcs"]["sans"].append("sans_gaster_colossus"),
        ):
            changed=deepcopy(self.evidence);mutate(changed)
            with self.assertRaises(ValueError):verify_gameplay(self.catalog,changed,"test")
        self.assertEqual(verify_gameplay(self.catalog,self.evidence,"test")["player_retired_denied"],1)

    def test_old_commit_evidence_is_rejected(self):
        with self.assertRaisesRegex(ValueError,"current source"):verify_gameplay(self.catalog,self.evidence,"other")
        with self.assertRaisesRegex(ValueError,"different kit definitions"):verify_gameplay(self.catalog,self.evidence,"test","changed-catalog")

    def test_absent_society_requires_every_current_player_skill_from_its_own_fixture(self):
        evidence=deepcopy(self.evidence)
        evidence.update(npcs={},npc_authority_denied=[])
        self.assertEqual(verify_gameplay(self.catalog,evidence,"test",with_npcs=False)["player_abilities"],len(self.catalog['abilities'])-len(RETIRED_ABILITIES))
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
        self.assertEqual(result['player_abilities'],len(catalog['abilities'])-4-len(RETIRED_ABILITIES))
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
