"""Deterministic authoring/ownership checks; native mechanics stay in their existing suites."""
from pathlib import Path
from copy import deepcopy
import importlib.util
import json
import shutil
import sys
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
spec=importlib.util.spec_from_file_location('family_content',ROOT/'tools/family_content.py')
content=importlib.util.module_from_spec(spec);spec.loader.exec_module(content)

def copy_fixture(destination,sources=True):
    tool=destination/'tools/family_content.py';tool.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(ROOT/'tools/family_content.py',tool)
    research=ROOT/'tools/family_research.py'
    if research.is_file():shutil.copy2(research,tool.with_name(research.name))
    for path in content.OUTPUTS.values():
        target=destination/path;target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(ROOT/path,target)
    manifest=content.load(ROOT/'asset-library/manifest.json')
    for section in('assets','first_party_assets'):
        for asset in manifest[section]:
            target=destination/asset['path'];target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(ROOT/asset['path'],target)
    # Providers are validated from their real source sets. Include their family
    # siblings too, so game/client test package isolation is checked in fixtures.
    for source_set in sorted(set(content.SOURCE_SETS.values())):
        directory=ROOT/('addon/src/'+source_set+'/java/com/huntersandgates/families')
        for path in directory.rglob('*.java'):
            target=destination/path.relative_to(ROOT);target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(path,target)
    if sources:shutil.copytree(ROOT/'powers',destination/'powers')

class FamilyContentTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(prefix='hunters-family-content-');self.root=Path(self.temp.name)
        copy_fixture(self.root);content.generate(self.root,write=True)
    def tearDown(self):self.temp.cleanup()
    def change(self,family,name,callback):
        path=self.root/'powers/families'/family/(name+'.json');value=content.load(path);callback(value);path.write_bytes(content.encode(value))

    def test_migration_preserves_every_aggregate_byte_and_all_current_ids(self):
        with tempfile.TemporaryDirectory(prefix='hunters-family-migration-')as temporary:
            root=Path(temporary);copy_fixture(root,sources=False);before={key:(root/path).read_bytes()for key,path in content.OUTPUTS.items()}
            baseline=content.load(ROOT/'powers/baseline.json');current=json.loads(before['catalogue'])
            receipt=content.migrate(root,baseline['source_sha']);generated=content.assemble(root)
            self.assertEqual(receipt['families'],len(current['families']));self.assertEqual(receipt['abilities'],len(current['abilities']))
            self.assertGreaterEqual(receipt['abilities'],len(baseline['abilities']))
            for key,path in content.OUTPUTS.items():self.assertEqual(generated[path],before[key],path)
            with self.assertRaisesRegex(content.ContentError,'never overwrites'):content.migrate(root,baseline['source_sha'])

    def test_generation_is_deterministic_and_detects_derived_drift(self):
        first=content.assemble(self.root);self.assertEqual(first,content.assemble(self.root))
        target=self.root/content.OUTPUTS['catalogue'];target.write_bytes(target.read_bytes()+b' ')
        with self.assertRaisesRegex(content.ContentError,'output drift'):content.generate(self.root,check=True)
        content.generate(self.root,write=True);self.assertEqual(content.generate(self.root,check=True)['changed'],[])

    def test_sans_design_tracks_the_registered_catalogue_and_paid_active_roles(self):
        generated=content.assemble(self.root)
        catalogue=json.loads(generated[content.OUTPUTS['catalogue']])
        design=next(family for family in json.loads(generated[content.OUTPUTS['design']])['families']
                    if family['id']=='sans')
        registered=[ability['id']for ability in catalogue['abilities']if ability['family']=='sans']
        self.assertEqual(len(design['registered_ids']),len(set(design['registered_ids'])))
        self.assertCountEqual(design['registered_ids'],registered)
        techniques={item.get('registered_id'):item for item in design['additional_techniques']}
        for key in ('sans_karmic_retribution','sans_absolute_judgment'):
            self.assertIn('paid active',techniques[key]['role'],key)
            self.assertNotIn('passive',techniques[key]['role'],key)
            self.assertEqual(techniques[key]['status'],'registered_pending_full_family_acceptance')

    def test_all_six_lanes_and_sans_have_exactly_one_owner(self):
        baseline=content.load(self.root/'powers/baseline.json');lanes=content.load(self.root/'powers/lanes.json')
        owners=content.lane_inventory(baseline['families'],lanes)
        self.assertEqual(len(owners),74);self.assertEqual(owners['sans'],'lead')
        self.assertEqual([len(lanes['lanes'][key]['families'])for key in content.LANES],[1,13,12,12,9,15,12])
        lanes['lanes']['elemental']['families'].append('sans')
        with self.assertRaises(content.ContentError):content.lane_inventory(baseline['families'],lanes)

    def test_existing_native_names_and_mastery_ids_cannot_disappear(self):
        self.change('fire','abilities',lambda value:value['abilities'][0].update(name='Renamed saved skill'))
        with self.assertRaisesRegex(content.ContentError,'preserved native ability'):content.assemble(self.root)
        path=self.root/'powers/families/fire/abilities.json';path.write_bytes((ROOT/'powers/families/fire/abilities.json').read_bytes())
        self.change('fire','mastery',lambda value:value['challenges'].pop())
        with self.assertRaisesRegex(content.ContentError,'preserved mastery ID'):content.assemble(self.root)

    def test_duplicate_ability_ids_and_native_names_are_rejected(self):
        self.change('fire','abilities',lambda value:value['abilities'].append(deepcopy(value['abilities'][0])))
        with self.assertRaisesRegex(content.ContentError,'Duplicate ability ID'):content.assemble(self.root)
        path=self.root/'powers/families/fire/abilities.json';path.write_bytes((ROOT/'powers/families/fire/abilities.json').read_bytes())
        self.change('fire','abilities',lambda value:value['abilities'].append(dict(deepcopy(value['abilities'][0]),id='fire_duplicate_name')))
        with self.assertRaisesRegex(content.ContentError,'native skill name'):content.assemble(self.root)

    def test_cross_family_mastery_design_and_missing_sources_fail(self):
        other=content.source(self.root,'ice','abilities')['abilities'][0]['id']
        self.change('fire','mastery',lambda value:value['challenges'][0].update(abilities=[other]))
        with self.assertRaisesRegex(content.ContentError,'mastery reference'):content.assemble(self.root)
        path=self.root/'powers/families/fire/mastery.json';path.write_bytes((ROOT/'powers/families/fire/mastery.json').read_bytes())
        self.change('fire','design',lambda value:value['definition']['registered_ids'].append('missing_technique'))
        with self.assertRaisesRegex(content.ContentError,'design reference'):content.assemble(self.root)
        (self.root/'powers/families/ice/visuals.json').unlink()
        with self.assertRaisesRegex(content.ContentError,'Missing'):content.assemble(self.root)

    def test_provenance_permission_hashes_and_shared_references_are_required(self):
        self.change('sans','assets',lambda value:value['records']['assets'][0].update(license_verified=False))
        with self.assertRaisesRegex(content.ContentError,'Unverified asset permission'):content.assemble(self.root)
        path=self.root/'powers/families/sans/assets.json';path.write_bytes((ROOT/'powers/families/sans/assets.json').read_bytes())
        self.change('sans','assets',lambda value:value['records']['assets'][0].update(sha256='0'*64))
        with self.assertRaisesRegex(content.ContentError,'provenance hash'):content.assemble(self.root)
        path.write_bytes((ROOT/'powers/families/sans/assets.json').read_bytes())
        self.change('fire','assets',lambda value:value['shared_refs'].append('assets:unverified/source'))
        with self.assertRaisesRegex(content.ContentError,'shared asset reference'):content.assemble(self.root)

    def test_source_json_duplicate_keys_are_rejected(self):
        path=self.root/'powers/families/fire/family.json';text=path.read_text();path.write_text(text.replace('"schema": 1','"schema": 1, "schema": 1'),encoding='utf-8')
        with self.assertRaisesRegex(content.ContentError,'Duplicate JSON key'):content.assemble(self.root)
        path.write_bytes((ROOT/'powers/families/fire/family.json').read_bytes())
        self.change('fire','family',lambda value:value.update(unknown_future_field=True))
        with self.assertRaisesRegex(content.ContentError,'Unknown or missing source fields'):content.assemble(self.root)

    def test_worker_content_cannot_change_the_reviewed_awakening_pool(self):
        self.change('ice','family',lambda value:value['definition'].update(automatic_awakening=True))
        with self.assertRaisesRegex(content.ContentError,'Default acquisition'):content.assemble(self.root)

    def test_worker_changes_append_without_shared_order_numbers(self):
        old=content.load(self.root/'powers/baseline.json')['abilities'];old_ids=[ability['id']for ability in old]
        current=json.loads(content.assemble(self.root)[content.OUTPUTS['catalogue']])['abilities'];added=[]
        for family in('fire','ice'):
            def add(value,family=family):
                technique=deepcopy(value['abilities'][0]);technique.update(id=family+'_contribution_probe',name='Hunter '+family.title()+' Contribution Probe')
                value['abilities'].append(technique);added.append(technique)
            self.change(family,'abilities',add)
        generated=content.assemble(self.root);abilities=json.loads(generated[content.OUTPUTS['catalogue']])['abilities']
        self.assertEqual([a['id']for a in abilities[:len(old)]],old_ids)
        appended=[ability for ability in current if ability['id']not in set(old_ids)]+added
        self.assertEqual([a['id']for a in abilities[len(old):]],
                         [a['id']for a in sorted(appended,key=lambda ability:(ability['family'],ability['id']))])
        self.assertEqual(len(abilities),len(current)+len(added))
        content.generate(self.root,write=True,family='fire');self.assertEqual(content.generate(self.root,check=True,family='fire')['status'],'passed')

    def test_ownership_rejects_other_lanes_shared_outputs_and_runtime_data(self):
        valid=['powers/families/fire/abilities.json','addon/src/main/java/com/huntersandgates/families/fire/FireModule.java',
               'addon/src/gameTest/java/com/huntersandgates/families/fire/FireGameTests.java']
        self.assertEqual(content.allowed_paths(self.root,'elemental',valid)['status'],'passed')
        for path in('powers/families/sans/status.md',content.OUTPUTS['catalogue'],'tools/family_content.py',
                     'addon/src/main/java/com/huntersandgates/platform/PowerEngine.java','powers/families/fire/saves/world.dat','powers/families/fire/dependency.jar'):
            with self.subTest(path=path),self.assertRaises(content.ContentError):content.allowed_paths(self.root,'elemental',[path])

    def test_server_client_and_probe_indexes_stay_family_scoped(self):
        providers={
            'module_provider':('com.huntersandgates.families.fire.FireModule','main'),
            'client_module_provider':('com.huntersandgates.families.fire.client.FireClient','main'),
            'client_test_provider':('com.huntersandgates.families.fire.clienttest.FireProbe','clientTest'),
            'game_test_provider':('com.huntersandgates.families.fire.gametest.FireGameProbe','gameTest'),
        }
        for key,(name,source_set)in providers.items():
            self.change('fire','family',lambda value,key=key,name=name:value.update({key:name}))
            path=self.root/('addon/src/'+source_set+'/java/'+name.replace('.','/')+'.java');path.parent.mkdir(parents=True,exist_ok=True);path.write_text('package '+name.rsplit('.',1)[0]+'; // test source presence',encoding='utf-8')
        generated=content.assemble(self.root)
        for key,(name,_)in providers.items():
            self.assertIn(('scoped("fire", new '+name+'())').encode(),generated[content.PROVIDERS[key][0]])
            self.assertIn(b'family.equals(provider.familyId())',generated[content.PROVIDERS[key][0]])
        test_source=self.root/'addon/src/gameTest/java/com/huntersandgates/families/fire/gametest/FireGameProbe.java'
        original=test_source.read_text();test_source.write_text('package com.huntersandgates.families.fire;',encoding='utf-8')
        with self.assertRaisesRegex(content.ContentError,'production module collisions'):content.assemble(self.root)
        test_source.write_text(original,encoding='utf-8')
        self.change('fire','family',lambda value:value.update(module_provider='com.huntersandgates.families.ice.IceModule'))
        with self.assertRaisesRegex(content.ContentError,'family implementation package'):content.assemble(self.root)

    def test_six_source_only_git_branches_merge_and_assemble_the_exact_union(self):
        current=json.loads(content.assemble(self.root)[content.OUTPUTS['catalogue']])['abilities']
        result=content.smoke_contributions(self.root)
        self.assertEqual(result['status'],'passed');self.assertEqual(result['preserved_abilities'],len(current))
        self.assertEqual(len(result['source_only_commits']),6);self.assertEqual(result['added_smoke_abilities'],6)
        self.assertEqual(result['total_smoke_abilities'],result['preserved_abilities']+6)
        self.assertFalse(result['remote_access']);self.assertFalse(result['runtime_worlds_used'])
        for branch in result['source_only_commits']:
            self.assertEqual(len(branch['commit']),40)
            self.assertTrue(all(path.startswith('powers/families/'+branch['family']+'/')for path in branch['source_paths']))

if __name__=='__main__':unittest.main()
