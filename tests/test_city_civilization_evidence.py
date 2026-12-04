"""Parser denial contracts only; fixtures here are never native acceptance evidence."""
import hashlib,importlib.util,json,tempfile,unittest
from pathlib import Path
SPEC=importlib.util.spec_from_file_location('city_civilization_verifier',Path(__file__).parents[1]/'tools/verify_city_civilization_native.py');MODULE=importlib.util.module_from_spec(SPEC);SPEC.loader.exec_module(MODULE)
class NativeCityEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup);self.root=Path(self.temp.name);self.world=self.root/'world';(self.world/'data').mkdir(parents=True);(self.world/'level.dat').write_bytes(b'parser fixture only')
        self.result=self.root/'result.json';self.data=dict(schema=1,status='passed',mode='fresh',source='a'*40,native_stop_completed=True,native_version='7.3.1+hg.civilization.1',elapsed_ms=1234,geometry='1'*64,survey='2'*64,configuration='3'*64,physical_sha256='4'*64)
        for name in MODULE.OWNERS:
            (self.world/'data'/f'{name}.dat').write_bytes(name.encode());self.data[name+'_sha256']=hashlib.sha256(name.encode()).hexdigest()
        self.data['checks']=[dict(name='hg_saved_sites_bound_before_native_planning',logical_sites=32,admitted_sites=4,loaded_chunks=0,native_platmaps=0,geometry='1'*64,survey='2'*64),dict(name='actual_detached_native_terrain_survey',coordinates=100,native_height_calls=200),dict(name='actual_saved_native_checkpoint_and_provider',schema=4,provider='huntersgates:country-aligned-cityworld/v1/native-7.3.1+hg.civilization.1',configuration='3'*64)]
        self.data['checks'] += [dict(name=f'actual_native_chunk_{i}',chunk=[i%3-20,i//3+5],ground_y=77,logical_native_y=64,metadata_y=77,native_type='fixture',native_road=True,ground_support_blocks=256,first_floor_support_blocks=0,metadata_api_ready=True) for i in range(9)]
        self.data['checks'].append(dict(name='actual_native_road_surfaces_match_saved_grade',road_chunks=9))
        self.data['checks'].append(dict(name='actual_generated_city_blocks_persist',sha256='4'*64))
        self.data['checks'] += [dict(name='unbound_and_conflicting_native_policy_denied',random_height_calls=0),dict(name='frozen_native_policy_and_negative_coordinates',random_height_calls=0)]
    def verify(self,reopen=False):
        self.result.write_text(json.dumps(self.data),encoding='utf-8');return MODULE.verify(self.result,self.world,'a'*40,reopen)
    def test_complete_parser_fixture_is_accepted_and_missing_chunk_is_denied(self):
        self.verify();self.data['checks'].pop(4)
        with self.assertRaises(ValueError):self.verify()
    def test_failed_stale_and_wrong_mode_are_denied(self):
        for key,value in [('status','failed'),('source','b'*40),('mode','reopen')]:
            old=self.data[key];self.data[key]=value
            with self.assertRaises(ValueError):self.verify()
            self.data[key]=old
    def test_finally_or_pending_stop_is_not_successful_native_shutdown(self):
        self.data['native_stop_completed']=False
        with self.assertRaises(ValueError):self.verify()
    def test_duplicate_actual_chunks_cannot_substitute_for_nine_adjacent_chunks(self):
        self.data['checks'][4]['chunk']=self.data['checks'][3]['chunk']
        with self.assertRaises(ValueError):self.verify()
    def test_unshifted_native_metadata_is_denied(self):
        self.data['checks'][3]['metadata_y']=64
        with self.assertRaises(ValueError):self.verify()
    def test_actual_disk_owner_change_is_denied(self):
        (self.world/'data'/'huntersgates_physical_cities.dat').write_bytes(b'changed original owner')
        with self.assertRaises(ValueError):self.verify()
    def test_reopen_requires_explicit_no_resurvey_observation(self):
        self.data['mode']='reopen'
        with self.assertRaises(ValueError):self.verify(True)
        self.data['checks'][1]={'name':'real_reopen_restores_without_terrain_resurvey'};self.verify(True)
if __name__=='__main__':unittest.main()
