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
class OriginalOreReaderControls(unittest.TestCase):
    def generator(self):
        return {'WorldGenSettings':{'dimensions':{'minecraft:overworld':{'generator':{
            'type':'cityworld:hg_civilization','terrain_delegate':{'type':'tellus:earth',
            'settings':{'ore_distribution':1,'cave_generation':0},
            'biome_source':{'type':'tellus:earth','settings':{'ore_distribution':1,'cave_generation':0}}}}}}}}
    def test_actual_saved_settings_require_both_original_ore_flags(self):
        reader.verify_ore_settings(self.generator())
        for side in ('settings','biome_source'):
            for flag,value in (('ore_distribution',0),('ore_distribution',True),('cave_generation',1)):
                level=self.generator();delegate=level['WorldGenSettings']['dimensions']['minecraft:overworld']['generator']['terrain_delegate']
                settings=delegate['settings'] if side=='settings' else delegate['biome_source']['settings']
                settings[flag]=value
                with self.subTest(side=side,flag=flag,value=value),self.assertRaises(ValueError):reader.verify_ore_settings(level)
    def ore_row(self,live=1):
        raw=json.loads(original(10,20,live));raw['cells'][0]['block']='minecraft:iron_ore'
        return dict(initial_census=json.dumps(raw),final_census=json.dumps(raw))
    def test_surviving_original_ore_requires_the_actual_saved_block(self):
        chunk={'sections':[{'Y':4,'block_states':{'palette':[{'Name':'minecraft:iron_ore'}]}}]}
        self.assertEqual({'iron':1,'coal':0},reader.original_ores(self.ore_row(),chunk))
        chunk['sections'][0]['block_states']['palette'][0]['Name']='minecraft:stone'
        with self.assertRaises(ValueError):reader.original_ores(self.ore_row(),chunk)
    def test_retired_or_fixture_replaced_ore_provides_no_new_deposit_credit(self):
        row=self.ore_row();final=json.loads(row['final_census']);final['live']=0;row['final_census']=json.dumps(final)
        self.assertEqual({'iron':0,'coal':0},reader.original_ores(row,{'sections':[]}))
        self.assertEqual({'iron':0,'coal':0},reader.original_ores(self.ore_row(0),{'sections':[]}))
    def test_packed_saved_palette_reads_signed_longs_and_negative_sections(self):
        cell={'x':2,'y':-1,'z':3};index=(15<<8)|(3<<4)|2
        values=[0]*256;values[index//16]=1<<((index%16)*4)
        # Include a signed long without changing the queried nibble.
        values[0]=-(1<<63)
        chunk={'sections':[{'Y':-1,'block_states':{'palette':[{'Name':'minecraft:stone'},{'Name':'minecraft:coal_ore'}], 'data':values}}]}
        self.assertEqual('minecraft:coal_ore',reader.saved_block(chunk,cell))
        values.pop()
        with self.assertRaises(ValueError):reader.saved_block(chunk,cell)

class OriginalStairReaderControls(unittest.TestCase):
    def stair(self):
        value=json.loads(original(10,20));value.update(schema=3,policy=reader.STAIR_POLICY,
            access=[dict(x=2,y=69,z=2),dict(x=3,y=68,z=2)],target=dict(x=4,y=68,z=2),
            cells=[dict(x=3,y=67,z=2,block='minecraft:stone'),dict(x=2,y=68,z=2,block='minecraft:stone'),
                   dict(x=3,y=68,z=2,block='minecraft:stone'),dict(x=4,y=68,z=2,block='minecraft:iron_ore'),
                   dict(x=3,y=69,z=2,block='minecraft:dirt'),dict(x=4,y=69,z=2,block='minecraft:iron_ore'),
                   dict(x=3,y=70,z=2,block='minecraft:dirt'),dict(x=3,y=71,z=2,block='minecraft:iron_ore')],live=255)
        return value
    def row(self,value):return dict(initial_census=json.dumps(value),final_census=json.dumps(value))
    def chunk(self,value,changes=None):
        actual={(c['x'],c['y'],c['z']):c['block'] for c in value['cells']}
        actual.update({(p['x'],p['y']-1,p['z']):'minecraft:stone' for p in value['access']})
        actual.update(changes or {});palette=['minecraft:air']+sorted(set(actual.values())-{'minecraft:air'})
        data=[0]*256
        for (x,y,z),block in actual.items():
            self.assertEqual(4,y//16);index=((y&15)<<8)|(z<<4)|x
            data[index//16]|=palette.index(block)<<((index%16)*4)
        return {'sections':[{'Y':4,'block_states':{'palette':[{'Name':b} for b in palette],'data':data}}]}
    def test_stair_retains_exact_original_route_and_read_only_caps(self):
        value=self.stair();loaded,fingerprint=reader.census(json.dumps(value));retired=copy.deepcopy(value);retired['live']=62
        self.assertEqual(fingerprint,reader.census(json.dumps(retired))[1])
        self.assertEqual(4,sum(reader.mineable(loaded,c) for c in loaded['cells']))
        self.assertEqual(1,reader.original_stair(self.row(value),self.chunk(value)))
        self.assertEqual({'iron':1,'coal':0},reader.original_ores(self.row(value),self.chunk(value)))
    def test_stair_cannot_expand_original_depth_direction_mouth_or_ore(self):
        for defect in ('depth','jump','turn','target','mouth','outside','copper','policy','extra'):
            value=self.stair()
            if defect=='depth':value['access']*=4
            if defect=='jump':value['access'][1]['y']-=1
            if defect=='turn':value['access'][0]['z']+=1
            if defect=='target':value['target']['x']+=1
            if defect=='mouth':value['cells'][-1].update(x=2,y=70)
            if defect=='outside':value['cells'][-1]['x']=8
            if defect=='copper':value['cells'][-1]['block']='minecraft:copper_ore'
            if defect=='policy':value['policy']=reader.QUARRY_POLICY
            if defect=='extra':value['target']['renewable']=True
            with self.subTest(defect=defect),self.assertRaises(ValueError):reader.census(json.dumps(value))
    def test_stair_requires_actual_saved_support_roof_and_empty_clearance(self):
        value=self.stair()
        for position,block in [((3,67,2),'minecraft:air'),((3,71,2),'minecraft:stone'),((2,70,2),'minecraft:stone')]:
            with self.subTest(position=position),self.assertRaises(ValueError):
                reader.original_stair(self.row(value),self.chunk(value,{position:block}))
    def test_retired_original_replacement_never_qualifies_a_renewed_stair_route(self):
        value=self.stair();row=self.row(value);final=copy.deepcopy(value);final['live']&=~4;row['final_census']=json.dumps(final)
        self.assertEqual(0,reader.original_stair(row,self.chunk(value)))
        self.assertEqual(1,reader.original_stair(row,self.chunk(value,{(3,68,2):'minecraft:air'})))
        final['live']&=~8;row['final_census']=json.dumps(final)
        self.assertEqual(0,reader.original_stair(row,self.chunk(value,{(3,68,2):'minecraft:air',(4,68,2):'minecraft:air'})))

class OriginalStoneStairReaderControls(unittest.TestCase):
    def stone(self):
        value=OriginalStairReaderControls.stair(self);value.update(schema=4,policy=reader.STONE_STAIR_POLICY)
        target=value['target']
        for cell in value['cells']:
            if all(cell[k]==target[k] for k in ('x','y','z')):cell['block']='minecraft:stone'
        return value
    def chunk(self,value,changes=None):return OriginalStairReaderControls.chunk(self,value,changes)
    def row(self,value):return OriginalStairReaderControls.row(self,value)
    def test_stone_policy_keeps_only_original_clearance_mineable_and_ore_caps_read_only(self):
        value=self.stone();loaded,fingerprint=reader.census(json.dumps(value));retired=copy.deepcopy(value);retired['live']&=~1
        self.assertEqual(fingerprint,reader.census(json.dumps(retired))[1])
        self.assertEqual(4,sum(reader.mineable(loaded,c) for c in loaded['cells']))
        self.assertEqual(1,reader.original_stair(self.row(value),self.chunk(value)))
        self.assertEqual({'iron':0,'coal':0},reader.original_ores(self.row(value),self.chunk(value)))
        self.assertEqual({'faces':1,'resource_cells':2,'soil_cells':2},reader.original_quarry(self.row(value),self.chunk(value)))
    def test_old_ore_policy_cannot_be_relabelled_as_stone_authority_or_the_reverse(self):
        old=OriginalStairReaderControls.stair(self);before=json.dumps(old);reader.census(before)
        bad=copy.deepcopy(old);bad.update(schema=4,policy=reader.STONE_STAIR_POLICY)
        with self.assertRaises(ValueError):reader.census(json.dumps(bad))
        for schema,policy in ((3,reader.STAIR_POLICY),(4,reader.STAIR_POLICY),(1,reader.POLICY),(5,reader.STONE_STAIR_POLICY)):
            bad=self.stone();bad.update(schema=schema,policy=policy)
            with self.subTest(schema=schema,policy=policy),self.assertRaises(ValueError):reader.census(json.dumps(bad))
        self.assertEqual(before,json.dumps(old));reader.census(before)
    def test_retired_stone_support_never_qualifies_a_restored_route(self):
        value=self.stone();row=self.row(value);final=copy.deepcopy(value);final['live']&=~1;row['final_census']=json.dumps(final)
        self.assertEqual(0,reader.original_stair(row,self.chunk(value)))
        with self.assertRaises(ValueError):reader.original_stair(self.row(value),self.chunk(value,{(3,67,2):'minecraft:air'}))

if __name__=='__main__':unittest.main()
