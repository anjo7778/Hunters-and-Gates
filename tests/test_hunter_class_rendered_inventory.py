"""Synthetic inventory validator inputs only; never PNG/gameplay/acceptance receipts."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from family_evidence import catalog_at
from hunter_class_contract import ADOPTED_ONLY_PLAYER_SKILLS
from hunter_class_rendered_contract import verify, LEGACY_ACTIVE
from test_hunter_class_family_evidence import synthetic_class_receipt


class NativeClassRenderedInventoryTests(unittest.TestCase):
    def setUp(self):
        self.catalog=catalog_at(Path(__file__).resolve().parents[1])
        native=synthetic_class_receipt(self.catalog,with_npcs=False)
        casts=sorted(set(native['class_admission']['players'])-LEGACY_ACTIVE)
        self.result={'schema':2,'status':'passed','verification_scope':'full',
            'character_system':native['character_system'],'source_commit':'a'*40,'catalog_sha256':'test-only',
            'class_admission':native['class_admission']['players'],
            'retired_class_denied':native['retired_class_denied']['players'],
            'family_native_qualification_denied':{k:{'reason':v} for k,v in native['player_native_qualification_denied'].items()},
            'family_native_casts':casts,'family_gameplay':{key:{} for key in casts},'screenshots':{}}

    def verify(self,result=None):return verify(self.catalog,self.result if result is None else result,'a'*40,'test-only')

    def reject(self,mutate):
        changed=deepcopy(self.result);mutate(changed)
        with self.assertRaises(ValueError):self.verify(changed)

    def test_inventory_fragment_requires_all_admissions_and_retirements(self):
        # Counts only: this deliberately has no PNGs or gameplay and cannot pass
        # the complete rendered reader, which must validate both independently.
        value=self.verify()
        self.assertEqual((value['player_admission'],value['retired_denied'],value['gallery_paid_gameplay']),(160,176,156))
        self.assertEqual(value['native_qualification_denied'],7)
        for field in ('class_admission','retired_class_denied','family_gameplay'):
            self.reject(lambda r:r[field].pop(next(iter(r[field]))))

    def test_legacy_schema_and_wrong_source_scope_catalogue_are_rejected(self):
        for key,bad in (('schema',1),('schema',True),('status','failed'),('verification_scope','focused_gallery'),
                        ('character_system','superhero_families'),('source_commit','b'*40),('catalog_sha256','other')):
            with self.subTest(key=key,bad=bad):self.reject(lambda r:r.update({key:bad}))

    def test_class_job_claims_and_exact_owner_cannot_be_substituted(self):
        for key,field,bad in (('fire_1','native_class','sololeveling:fighter'),
                              ('monarch_creation_workshop','native_job','void'),
                              ('monarch_creation_workshop','native_vessel','sololeveling:ashborn'),
                              ('monarch_creation_workshop','native_claim_confirmed',False),
                              ('fire_1','owner_uuid','00000000-0000-0000-0000-000000000000'),
                              ('fire_1','progression_playthrough',True)):
            with self.subTest(key=key,field=field):self.reject(lambda r:r['class_admission'][key].update({field:bad}))
        self.reject(lambda r:r['class_admission']['fire_1'].update(owner_uuid='00000000-0000-0000-0000-000000000002'))

    def test_retired_denials_require_every_actual_unchanged_state_observation(self):
        for flag in ('registered_runtime_denied','resource_unchanged','cooldown_unchanged','native_state_unchanged','no_effects'):
            for bad in (False,1,'true',None):
                with self.subTest(flag=flag,bad=bad):self.reject(lambda r:r['retired_class_denied']['arc_lightning'].update({flag:bad}))
        self.reject(lambda r:r['retired_class_denied']['arc_lightning'].update(native_job='judgment'))

    def test_paid_inventory_cannot_skip_duplicate_or_revive_retired_gameplay(self):
        self.reject(lambda r:r['family_native_casts'].pop())
        self.reject(lambda r:r['family_native_casts'].append(r['family_native_casts'][0]))
        self.reject(lambda r:r['family_native_casts'].append('arc_lightning'))
        self.reject(lambda r:r['family_gameplay'].update(arc_lightning={}))
        self.reject(lambda r:r['class_admission'].pop('bone_barrage'))

    def test_only_original_native_qualification_denials_are_allowed(self):
        self.reject(lambda r:r['family_native_qualification_denied'].update(fire_1={'reason':'missing class'}))
        self.reject(lambda r:r['family_native_qualification_denied']['sans_gaster_armageddon'].update(reason='unsupported'))

    def test_adopted_only_roots_require_denials_even_with_a_claimed_legacy_job(self):
        for key in ADOPTED_ONLY_PLAYER_SKILLS:
            with self.subTest(key=key):
                changed=deepcopy(self.result)
                changed['family_native_qualification_denied'].pop(key)
                changed['class_admission'][key]=deepcopy(changed['class_admission']['bone_barrage'])
                changed['family_native_casts'].append(key)
                changed['family_gameplay'][key]={'mana_before':1000,'mana_after':900}
                with self.assertRaisesRegex(ValueError,'adopted-only utility'):
                    self.verify(changed)
                self.reject(lambda r:r['family_native_qualification_denied'][key].update(reason='retired skill'))

    def test_retired_techniques_cannot_claim_successful_gallery_frames(self):
        for prefix in ('family_','firing_','active_','flight_'):
            with self.subTest(prefix=prefix):self.reject(lambda r:r['screenshots'].update({prefix+'arc_lightning':{}}))


if __name__=='__main__':unittest.main()
