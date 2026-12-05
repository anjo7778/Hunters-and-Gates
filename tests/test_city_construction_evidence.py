"""Denial tests for the evidence reader; these fixtures never count as native gameplay proof."""
import hashlib,importlib.util,json,tempfile,unittest
from pathlib import Path
SPEC=importlib.util.spec_from_file_location('construction_verifier',Path(__file__).parents[1]/'tools/verify_city_construction_native.py');M=importlib.util.module_from_spec(SPEC);SPEC.loader.exec_module(M)
class ConstructionEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup);self.root=Path(self.temp.name);self.world=self.root/'world';(self.world/'data').mkdir(parents=True);(self.world/'level.dat').write_bytes(b'parser fixture')
        owners={}
        for owner in M.OWNERS:
            name=owner+'.dat';(self.world/'data'/name).write_bytes(owner.encode());owners[name]=hashlib.sha256(owner.encode()).hexdigest()
        self.result=self.root/'result.json';self.data=dict(schema=2,status='passed',mode='fresh',source='a'*40,native_version='7.3.1+hg.civilization.2',native_stop_completed=True,elapsed_ms=1000,saved_owner_sha256=owners,checks=[dict(name='existing_owners_and_final_native_grades_active',city_sites=32,admitted=19,facilities=100,roads='1'*64,rail='2'*64,infrastructure='3'*64),dict(name='facility_is_not_ready_from_metadata',facility='hospital-1',required_chunks=9),dict(name='actual_original_hospital_constructed_and_ready',facility='hospital-1',full_chunks=9,beds=8,doors=4,rooms=2,block_sha256='4'*64)])
        self.data['checks'].append(dict(name='original_native_water_columns_retained',matching_blocks=384,height=384,waterway_probes=20,accepted_connections=0,waterway_fingerprint='5'*64))
        self.data['checks'].append(dict(name='native_fleet_assignments_reject_disconnected_country_hubs',physical_movement_claim=False))
        self.data['checks'].append(dict(name='actual_native_roads_surface_constructed',sample=[471170,71,-150613],block='roads:asphalt',layers=16,head_clear=True,policy='roads_2_0_layered_half_steps_v1'))
    def verify(self,reopen=False,original=None):
        self.result.write_text(json.dumps(self.data));return M.verify(self.result,self.world,'a'*40,reopen,original)
    def test_complete_reader_fixture_and_missing_original_owner(self):
        self.verify();self.data['saved_owner_sha256'].pop('huntersgates_infrastructure.dat')
        with self.assertRaises(ValueError):self.verify()
    def test_awaiting_shutdown_or_stale_source_cannot_pass(self):
        for key,value in [('status','awaiting_native_stop'),('source','b'*40),('native_stop_completed',False)]:
            old=self.data[key];self.data[key]=value
            with self.assertRaises(ValueError):self.verify()
            self.data[key]=old
    def test_duplicate_check_and_metadata_only_are_denied(self):
        self.data['checks'][2]=self.data['checks'][1]
        with self.assertRaises(ValueError):self.verify()
    def test_mismatched_facility_or_unbuilt_sections_are_denied(self):
        self.data['checks'][2]['full_chunks']=8
        with self.assertRaises(ValueError):self.verify()
    def test_final_saved_owner_changes_are_denied(self):
        (self.world/'data/huntersgates_modern_world.dat').write_bytes(b'changed')
        with self.assertRaises(ValueError):self.verify()
    def test_owner_path_escape_is_denied(self):
        self.data['saved_owner_sha256']['../level.dat']='0'*64
        with self.assertRaises(ValueError):self.verify()
    def reopen_fixture(self):
        self.verify();original=self.root/'original.json';original.write_bytes(self.result.read_bytes())
        self.data['mode']='reopen';self.data['previous_result_sha256']=hashlib.sha256(original.read_bytes()).hexdigest()
        self.data['checks'][1]['name']='facility_ready_from_actual_previous_construction'
        self.data['checks'].append(dict(name='real_reopen_restores_frozen_city_construction',same_facility='hospital-1',resurveyed_city_terrain=False))
        return original
    def test_reopen_requires_exact_original_bytes_and_unchanged_actual_blocks(self):
        original=self.reopen_fixture();self.verify(True,original)
        self.data['checks'][2]['block_sha256']='6'*64
        with self.assertRaises(ValueError):self.verify(True,original)
    def test_reopen_cannot_substitute_resurveyed_terrain_or_another_fresh_receipt(self):
        original=self.reopen_fixture();self.data['checks'][-1]['resurveyed_city_terrain']=True
        with self.assertRaises(ValueError):self.verify(True,original)
        self.data['checks'][-1]['resurveyed_city_terrain']=False;original.write_bytes(original.read_bytes()+b' ')
        with self.assertRaises(ValueError):self.verify(True,original)
    def test_legacy_or_incomplete_pavement_cannot_claim_native_roads(self):
        road=self.data['checks'][-1]
        for key,value in [('block','minecraft:gray_concrete'),('layers',8),('head_clear',False),('sample',[0,999,0]),('policy','legacy')]:
            old=road[key];road[key]=value
            with self.assertRaises(ValueError):self.verify()
            road[key]=old
    def test_reopen_must_retain_original_actual_road_sample(self):
        original=self.reopen_fixture()
        road=next(x for x in self.data['checks'] if x['name']=='actual_native_roads_surface_constructed')
        road['sample'][0]+=1
        with self.assertRaises(ValueError):self.verify(True,original)
    def terrain_fixture(self):
        self.data['schema']=3
        chunk=[29480,-9414]
        for region in [self.world/'region',self.world/'dimensions/huntersgates/city_tellus_reference/region']:
            region.mkdir(parents=True,exist_ok=True);(region/f'r.{chunk[0]//32}.{chunk[1]//32}.mca').write_bytes(b'parser fixture only')
        sample=dict(calls=3,duplicates=0,wrong_owner=0,first_server_tick=10,last_server_tick=12)
        terrain=dict(name='original_native_deferred_terrain_completed_and_owned_blocks_preserved',profile='supported_native_deferred_stress_only',policy='tellus_native_deferred_guard_v1',
                     chunk=chunk,road_chunk=[471170//16,-150613//16],samples=[[chunk[0]*16+x,70,chunk[1]*16+z] for z in range(2,16,4) for x in range(2,16,4)],support_blocks=48,
                     support_sha256='6'*64,reference_sha256='6'*64,before_city_sha256='7'*64,before_reference_sha256='8'*64,
                     original_city_token=1,original_reference_token=2,original_protected_road_token=3,protected_hospital_jobs=9,
                     pending_jobs_retired=True,tokens_retired=True,same_native_configuration=True,city_callback=dict(sample),reference_callback=dict(sample),actual_save_reopen=False)
        self.data['checks'].append(terrain);return terrain
    def test_actual_deferred_proof_requires_reference_and_real_callback_cadence(self):
        terrain=self.terrain_fixture();self.verify()
        for key,value in [('duplicates',1),('wrong_owner',1),('calls',4),('calls',True),('first_server_tick',-1)]:
            old=terrain['city_callback'][key];terrain['city_callback'][key]=value
            with self.assertRaises(ValueError):self.verify()
            terrain['city_callback'][key]=old
        reference=self.world/'dimensions/huntersgates/city_tellus_reference/region'
        next(reference.iterdir()).unlink()
        with self.assertRaises(ValueError):self.verify()
    def test_actual_deferred_proof_rejects_unretired_jobs_or_other_chunks(self):
        terrain=self.terrain_fixture()
        for key,value in [('tokens_retired',False),('pending_jobs_retired',False),('original_city_token',0),('protected_hospital_jobs',0),('reference_sha256','9'*64),('road_chunk',[0,0]),('actual_save_reopen',True),('same_native_configuration',False),('profile','production_default')]:
            old=terrain[key];terrain[key]=value
            with self.assertRaises(ValueError):self.verify()
            terrain[key]=old
    def test_deferred_actual_reopen_requires_identical_native_support(self):
        terrain=self.terrain_fixture();original=self.reopen_fixture()
        terrain['actual_save_reopen']=True;terrain['protected_hospital_jobs']=0
        for key in ['original_city_token','original_reference_token','original_protected_road_token']:terrain[key]=0
        self.verify(True,original)
        terrain['samples'][0][1]+=1
        with self.assertRaises(ValueError):self.verify(True,original)
        terrain['samples'][0][1]-=1
        terrain['support_sha256']=terrain['reference_sha256']='9'*64
        with self.assertRaises(ValueError):self.verify(True,original)
if __name__=='__main__':unittest.main()
