"""Synthetic reader controls only: no native-world completion is minted here."""
from pathlib import Path
import importlib.util,json,os,tempfile,unittest
ROOT=next(parent for parent in Path(__file__).resolve().parents if (parent/'addon/build.gradle').is_file())
def module(name,path):
    spec=importlib.util.spec_from_file_location(name,path);value=importlib.util.module_from_spec(spec);spec.loader.exec_module(value);return value
BASE=module('existing_building_reader_controls',ROOT/'tests/test_city_architecture_evidence.py')
READER=module('draft_street_reader',Path(os.environ.get('CITY_STREET_READER',ROOT/'tools/verify_city_provider_native.py')))
class StreetAccessEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup);self.path=Path(self.temp.name)/'result.json'
    def sample(self):
        data=BASE.CityArchitectureEvidenceTests().sample();data['street_access_mode']=True
        names=('hg_corner_apartments_01','hg_courtyard_apartments_01','hg_terraced_row_homes_01','hg_arcade_terrace_homes_01','hg_market_lane_homes_01')
        for i,name in enumerate(names):
            actor=f'00000000-0000-4000-8000-{i:012d}'
            home=data['checks'][5+i*2];home['start']=[-8.5,64,.5];home['actor_uuid']=actor
            data['checks'][4+i*2].update(entrance=[0,64,-1],entrance_exterior_sample=[0,65,-4])
            data['checks'].append(dict(name='native_villager_reaches_original_door_from_native_road_'+name,actor_uuid=actor,server_ticks=30,actor_ticks=28,start=list(home['start']),end=[.5,64,.5],goal=[0,64,0],door=[0,64,-1],path=[[x,64,0] for x in range(-9,1)],start_road_block='roads:asphalt',native_road_lot=True,native_road_id='test/lot/-1/0',door_block='minecraft:birch_door',body_box=[.2,64,.2,.8,65.95,.8],no_ai=False,no_gravity=False,on_ground=True))
        return data
    def verify(self,data,street=True):
        self.path.write_text(json.dumps(data));return READER.verify(self.path,'expected',True,street)
    def test_complete_controls_and_legacy_default(self):
        self.assertEqual(19,len(self.verify(self.sample())['checks']))
        self.assertEqual(14,len(self.verify(BASE.CityArchitectureEvidenceTests().sample(),False)['checks']))
    def test_missing_duplicate_or_unmarked_street_proofs_fail(self):
        for field in ('missing','duplicate','unmarked'):
            data=self.sample()
            if field=='missing':data['checks'].pop()
            elif field=='duplicate':data['checks'][-1]=data['checks'][-2]
            else:data['street_access_mode']=False
            with self.assertRaises(ValueError):self.verify(data)
    def test_real_road_door_and_ordinary_body_states_are_required(self):
        for key,value in (('start_road_block','minecraft:stone'),('native_road_lot',False),('door_block','minecraft:air'),('no_ai',True),('no_gravity',True),('on_ground',False),('native_road_id','test/lot/0/0')):
            data=self.sample();data['checks'][14][key]=value
            with self.assertRaises(ValueError):self.verify(data)
    def test_same_actor_must_reach_door_then_home(self):
        data=self.sample();data['checks'][5]['actor_uuid']='00000000-0000-4000-8000-000000000999'
        with self.assertRaises(ValueError):self.verify(data)
        data=self.sample();actor=data['checks'][14]['actor_uuid'];data['checks'][13]['actor_uuid']=actor;data['checks'][7]['actor_uuid']=actor
        with self.assertRaises(ValueError):self.verify(data)
    def test_native_tick_continuity_cannot_reset_between_legs(self):
        for key,value in (('server_ticks',100),('server_ticks',True),('actor_ticks',99),('actor_ticks',0)):
            data=self.sample();data['checks'][14][key]=value
            with self.assertRaises(ValueError):self.verify(data)
    def test_stationary_nonfinite_or_wrong_door_arrival_fails(self):
        for key,value in (('end',[-8.5,64,.5]),('start',[float('nan'),64,.5]),('door',[0,65,0]),('door',[0,64,-3]),('goal',[1000,64,0])):
            data=self.sample();data['checks'][14][key]=value
            with self.assertRaises(ValueError):self.verify(data)
    def test_the_complete_body_must_clear_the_doorway_plane(self):
        for end,box in (([.5,64,-.2],[.2,64,-.5,.8,65.95,.1]),([.5,64,.2],[.2,64,-.1,.8,65.95,.5])):
            data=self.sample();entry=data['checks'][14];entry['end']=end;entry['body_box']=box
            with self.assertRaises(ValueError):self.verify(data)
    def test_missing_or_inconsistent_native_body_box_fails(self):
        for box in (None,[0,0,0,0,0,0],[.2,64,.2,2,65.95,.8],[.2,64,.2,.8,float('nan'),.8]):
            data=self.sample();data['checks'][14]['body_box']=box
            with self.assertRaises(ValueError):self.verify(data)
    def test_native_path_must_start_at_real_road_and_end_at_door(self):
        for path in ([[0,64,0]],[[x,64,0] for x in range(1000,1008)],[[x,64,0] for x in range(-9,0)]):
            data=self.sample();data['checks'][14]['path']=path
            with self.assertRaises(ValueError):self.verify(data)
if __name__=='__main__':unittest.main()