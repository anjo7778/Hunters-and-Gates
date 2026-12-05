"""Palette parser controls are not native Minecraft acceptance."""
from pathlib import Path
import copy,hashlib,importlib.util,json,sys,tempfile,unittest
ROOT=Path(__file__).resolve().parents[1];sys.path.insert(0,str(ROOT/'tools'))
S=importlib.util.spec_from_file_location('palette_reader',ROOT/'tools/verify_city_furniture_palette.py');M=importlib.util.module_from_spec(S);S.loader.exec_module(M)
class PaletteEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup);self.root=Path(self.temp.name);self.manifest=ROOT/'addon/src/cityFurnishingsNeutral/resources/data/huntersgates_city_architecture/furniture-palette.json';e=json.loads(self.manifest.read_text(encoding='utf-8'))
        self.o=dict(name='actual_pinned_native_furniture_and_resolved_pools',furniture_palette='neutral_1',palette_resource_sha256=hashlib.sha256(self.manifest.read_bytes()).hexdigest(),binary_sha256=M.PIN,pools={'cityworld:furniture/'+k:len(v) for k,v in e['pools'].items()});self.data=dict(status='passed',native_stop_completed=True,source='a'*40,checks=[self.o]);self.path=self.root/'result.json'
    def verify(self):
        self.path.write_text(json.dumps(self.data),encoding='utf-8');return M.verify(self.path,self.manifest,'a'*40)
    def test_narrow_native_palette_identity(self):
        d=self.verify();self.assertEqual(d['resolved_tag_entries'],42);self.assertTrue(d['original_native_or_preview_reader_still_required'])
    def test_wrong_source_or_incomplete_native_result_denied(self):
        self.data['source']='b'*40
        with self.assertRaises(ValueError):self.verify()
    def test_wrong_or_unobserved_palette_bytes_denied(self):
        self.o['palette_resource_sha256']='0'*64
        with self.assertRaises(ValueError):self.verify()
    def test_original_profile_cannot_claim_neutral_palette(self):
        self.o['furniture_palette']='original'
        with self.assertRaises(ValueError):self.verify()
    def test_actual_loaded_pool_counts_must_match(self):
        self.o['pools']['cityworld:furniture/chair']+=1
        with self.assertRaises(ValueError):self.verify()
    def test_duplicate_palette_observation_denied(self):
        self.data['checks'].append(copy.deepcopy(self.o))
        with self.assertRaises(ValueError):self.verify()
    def test_unfinished_result_denied(self):
        self.data['status']='in_progress'
        with self.assertRaises(ValueError):self.verify()
    def test_actual_client_palette_identity_uses_its_own_observation(self):
        self.data.update(status='PREVIEW_COMPLETE',architecture_mode='native_furnishings_1');self.o['step']='observed pinned native furniture preview profile';self.o.pop('name');self.assertEqual(self.verify()['kind'],'client')
    def test_original_profile_requires_its_actual_pool_baseline_and_no_neutral_manifest(self):
        e=json.loads(self.manifest.read_text(encoding='utf-8'));self.o.update(furniture_palette='original',palette_resource_sha256='',pools={'cityworld:furniture/'+k:v for k,v in e['original_pool_counts'].items()});self.path.write_text(json.dumps(self.data),encoding='utf-8');self.assertEqual(M.verify(self.path,self.manifest,'a'*40,'original')['policy'],'original')
    def test_optional_role_adapter_cannot_leak_into_neutral_one(self):
        self.o['room_role_adapter']='0.1.0'
        with self.assertRaises(ValueError):self.verify()
    def test_optional_role_pools_cannot_leak_into_neutral_one(self):
        self.o['room_role_pools']={'living_table':2}
        with self.assertRaises(ValueError):self.verify()
if __name__=='__main__':unittest.main()
