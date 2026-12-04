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
        self.result=self.root/'result.json';self.data=dict(schema=1,status='passed',source='a'*40,native_version='7.3.1+hg.civilization.2',native_stop_completed=True,elapsed_ms=1000,saved_owner_sha256=owners,checks=[dict(name='existing_owners_and_final_native_grades_active',city_sites=32,admitted=19,facilities=100,roads='1'*64,rail='2'*64,infrastructure='3'*64),dict(name='facility_is_not_ready_from_metadata',facility='hospital-1',required_chunks=9),dict(name='actual_original_hospital_constructed_and_ready',facility='hospital-1',full_chunks=9,beds=8,doors=4,rooms=2,block_sha256='4'*64)])
        self.data['checks'].append(dict(name='original_native_water_columns_retained',matching_blocks=384,height=384,waterway_probes=20,accepted_connections=0,waterway_fingerprint='5'*64))
        self.data['checks'].append(dict(name='native_fleet_assignments_reject_disconnected_country_hubs',physical_movement_claim=False))
    def verify(self):
        self.result.write_text(json.dumps(self.data));return M.verify(self.result,self.world,'a'*40)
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
if __name__=='__main__':unittest.main()
