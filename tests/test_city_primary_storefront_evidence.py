"""Synthetic strict-reader controls only; no native generation/visibility is claimed."""
from pathlib import Path
import copy,sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_city_provider_preview import verify_primary_market_storefront
class PrimaryMarketStorefrontTests(unittest.TestCase):
    def bounds(self):return {'footprint_chunks':[[0,0],[1,0],[0,1],[1,1]],'minimum_surface_y':69,'maximum_surface_y':84}
    def sample(self):
        fronts=[{'block':'minecraft:'+color+'_terracotta','native_hit_block':'minecraft:'+color+'_terracotta','native_hit':[x,73,2],'target_contact':[x+.5,73.5,2.5],'door':[x,70,4],'facing':'north','awning_block_count':14} for color,x in [('green',7),('blue',15),('red',23)]]
        return {'checks':[{'step':'observed native primary storefronts','policy':'native_three_awnings_v2','schematic':'hg_market_lane_homes_01','camera_foot':[15.5,70,-20.5],'look':[15.5,73.5,2.5],'fronts':fronts},{'step':'observed native residential facade','camera_foot':[15.5,70,-20.5],'look':[15.5,73.5,2.5]}],'frames':[{'name':'residential-street','player_position':[15.5,70,-20.5],'camera_position':[15.5,71.62,-20.5]}]}
    def verify(self,data):verify_primary_market_storefront(data,self.bounds())
    def test_three_actual_fronts_at_the_captured_camera(self):self.verify(self.sample())
    def test_missing_or_duplicate_observation_is_rejected(self):
        for count in (0,2):
            d=self.sample();d['checks']=[d['checks'][0]]*count+[d['checks'][1]]
            with self.assertRaises(ValueError):self.verify(d)
    def test_missing_duplicate_or_substitute_front_is_rejected(self):
        for mode in ('missing','duplicate','substitute'):
            d=self.sample();fronts=d['checks'][0]['fronts']
            if mode=='missing':fronts.pop()
            elif mode=='duplicate':fronts[-1]=copy.deepcopy(fronts[0])
            else:fronts[-1]['block']='minecraft:white_concrete'
            with self.assertRaises(ValueError):self.verify(d)
    def test_behind_the_doors_is_not_a_front_view(self):
        d=self.sample()
        for row in d['checks']:row['camera_foot']=[15.5,70,20.5]
        d['frames'][0].update(player_position=[15.5,70,20.5],camera_position=[15.5,71.62,20.5])
        with self.assertRaises(ValueError):self.verify(d)
    def test_glancing_front_contacts_do_not_certify_clear_storefronts(self):
        d=self.sample()
        for row in d['checks']:row['camera_foot']=[60.5,70,-1.5]
        d['frames'][0].update(player_position=[60.5,70,-1.5],camera_position=[60.5,71.62,-1.5])
        with self.assertRaises(ValueError):self.verify(d)
    def test_wrong_native_hit_or_other_building_is_rejected(self):
        for key,value in [('native_hit_block','minecraft:white_concrete'),('native_hit',[65,73,2]),('door',[7,80,4]),('target_contact',[7.5,float('nan'),2.5])]:
            d=self.sample();d['checks'][0]['fronts'][0][key]=value
            with self.assertRaises(ValueError):self.verify(d)
    def test_three_different_doors_and_same_frontage_are_required(self):
        for key,value in [('door',[15,70,4]),('facing','south'),('facing','up'),('awning_block_count',True)]:
            d=self.sample();d['checks'][0]['fronts'][0][key]=value
            with self.assertRaises(ValueError):self.verify(d)
    def test_out_of_frame_front_cannot_pass(self):
        d=self.sample();d['checks'][0]['fronts'][0]['target_contact']=[0.5,73.5,0.5];d['checks'][0]['look']=[30,73.5,0];d['checks'][1]['look']=[30,73.5,0]
        with self.assertRaises(ValueError):self.verify(d)
    def test_different_camera_or_fake_eye_is_rejected(self):
        for key,value in [('player_position',[20,70,-20.5]),('camera_position',[15.5,80,-20.5])]:
            d=self.sample();d['frames'][0][key]=value
            with self.assertRaises(ValueError):self.verify(d)
    def test_reopened_parking_does_not_substitute_for_the_frame(self):
        d=self.sample();d['checks'][0]['step']='observed reopened native primary storefront parking'
        with self.assertRaises(ValueError):self.verify(d)
if __name__=='__main__':unittest.main()