"""Synthetic independent-reader controls, never native generation evidence."""
import copy,json,sys,unittest
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_native_natural_census as reader

SOURCE='a'*40;INPUTS='b'*64
def original(x,z,live=1):
    return json.dumps(dict(schema=1,policy=reader.POLICY,seed=9,geometry='c'*64,chunkX=x,chunkZ=z,
        cells=[dict(x=2,y=70,z=2,block='minecraft:stone')],live=live),separators=(',',':'))
def sample():
    chunks=[[10+i,20] for i in range(6)]
    observations=[dict(chunk=cp,initial_census=original(*cp),final_census=original(*cp,0 if i==0 else 1),matching_live_cells=1)
                  for i,cp in enumerate(chunks)]
    _,fingerprint=reader.census(original(10,20))
    return dict(schema=1,status='passed',source=SOURCE,phase='fresh',scope=reader.SCOPE,production_acceptance=False,
        normal_stop_completed=True,elapsed_ms=500,process_id=123,session='00000000-0000-0000-0000-000000000001',
        inputs_sha256=INPUTS,chunks=chunks,observations=observations,donor='f/0/1/government/0',
        ticket_limit=6,owned_ticket_chunks=copy.deepcopy(chunks),remaining_owned_ticket_count=0,
        mutation=dict(x=10,z=20,index=0,block='minecraft:stone',position=[162,70,322],original_census=original(10,20),
                      immutable_sha256=fingerprint,economic_state_unchanged=True,source='fixture_external_native_mutation_no_material_credit'))
class NativeNaturalCensusReaderControls(unittest.TestCase):
    def test_a_synthetic_protocol_example_is_explicitly_only_a_component(self):
        report=sample();reader.validate_report(report,SOURCE,INPUTS,'fresh')
        self.assertFalse(report['production_acceptance'])
    def test_no_completed_process_or_a_wrong_source_cannot_pass(self):
        for key,value in [('status','awaiting_native_stop'),('source','d'*40),('phase','reopen'),('process_id',True),
                          ('session',''),('normal_stop_completed',False),('elapsed_ms',1200001),('inputs_sha256','d'*64),
                          ('production_acceptance',True),('scope','regional_production_acceptance')]:
            with self.subTest(key=key):
                report=sample();report[key]=value
                with self.assertRaises((ValueError,KeyError,TypeError)):reader.validate_report(report,SOURCE,INPUTS,'fresh')
    def test_undeclared_duplicate_or_retained_fixture_tickets_are_rejected(self):
        for key,value in [('ticket_limit',7),('remaining_owned_ticket_count',1),
                          ('owned_ticket_chunks',[[999,999]]),('owned_ticket_chunks',[[10,20],[10,20]])]:
            report=sample();report[key]=value
            with self.assertRaises(ValueError):reader.validate_report(report,SOURCE,INPUTS,'fresh')
    def test_duplicate_expanded_or_mismatched_native_chunks_are_rejected(self):
        for mutation in ('duplicate','expanded','observation','empty'):
            report=sample()
            if mutation=='duplicate':report['chunks'][1]=report['chunks'][0]
            if mutation=='expanded':report['chunks'].append([99,99])
            if mutation=='observation':report['observations'][0]['chunk']=[99,99]
            if mutation=='empty':report['observations'].clear()
            with self.assertRaises(ValueError):reader.validate_report(report,SOURCE,INPUTS,'fresh')
    def test_restored_block_or_changed_immutable_census_cannot_revive_authority(self):
        for mutation in ('live','fingerprint','position','credit','source'):
            report=sample()
            if mutation=='live':report['observations'][0]['final_census']=original(10,20)
            if mutation=='fingerprint':report['mutation']['immutable_sha256']='d'*64
            if mutation=='position':report['mutation']['position'][1]+=1
            if mutation=='credit':report['mutation']['economic_state_unchanged']=False
            if mutation=='source':report['mutation']['source']='managed_mining_acceptance'
            with self.assertRaises(ValueError):reader.validate_report(report,SOURCE,INPUTS,'fresh')
    def test_mask_and_position_bounds_cannot_expand_original_natural_cells(self):
        for key,value in [('schema',2),('schema',True),('chunkX',10.0),('chunkX',True),('live',2),('live',-1),('live',True)]:
            root=json.loads(original(10,20));root[key]=value
            with self.assertRaises(ValueError):reader.census(json.dumps(root))
        root=json.loads(original(10,20));root['cells']*=33
        with self.assertRaises(ValueError):reader.census(json.dumps(root))
    def test_empty_is_not_missing_and_retirement_preserves_immutable_identity(self):
        initial,first=reader.census(original(10,20));retired,second=reader.census(original(10,20,0))
        self.assertEqual(first,second);self.assertNotEqual(initial['live'],retired['live'])
        empty=json.loads(original(10,20));empty['cells']=[];empty['live']=0
        self.assertEqual([],reader.census(json.dumps(empty))[0]['cells'])
        with self.assertRaises(ValueError):reader.census('')
    def test_native_profile_cannot_select_stale_stock_or_unrelated_compiler_outputs(self):
        descriptor=dict(schema=1,runtime_profile=reader.PROFILE,output_directories=copy.deepcopy(reader.EXPECTED_OUTPUTS),runtime_paths=[])
        reader.validate_profile_descriptor(descriptor)
        for name,replacement in [('gameTest',['classes/java/gameTest','resources/gameTest']),
                                 ('cityProvider',['classes/java/cityProvider-metadata','resources/cityProvider-metadata']),
                                 ('main',['../other/classes','resources/main'])]:
            changed=copy.deepcopy(descriptor);changed['output_directories'][name]=replacement
            with self.assertRaises(ValueError):reader.validate_profile_descriptor(changed)
        changed=copy.deepcopy(descriptor);changed['runtime_profile']='minimal-no-cities'
        with self.assertRaises(ValueError):reader.validate_profile_descriptor(changed)
    def test_actual_chunk_requires_one_exact_native_attachment(self):
        key='huntersgates:municipal_natural_deposit_census';value=original(10,20)
        self.assertEqual(value,reader.attachment({'neoforge:attachments':{key:value}}))
        for tree in ({},{'first':{key:value},'second':{key:value}},{key:True}):
            with self.assertRaises(ValueError):reader.attachment(tree)
if __name__=='__main__':unittest.main()
