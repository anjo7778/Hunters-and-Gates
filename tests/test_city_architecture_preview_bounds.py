"""Verifier contract controls only; synthetic rows are not native gameplay evidence."""
from pathlib import Path
import copy,sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_city_provider_preview import verify_residence_bounds,verify_residence_facade
class ResidenceBoundsTests(unittest.TestCase):
    def row(self):return {'step':'observed native residence bounds','schematic':'hg_terraced_row_homes_01','nominal_street_y':64,'minimum_surface_y':69,'maximum_surface_y':84,'scan_min_y':65,'scan_max_y':84,'full_footprint_chunks':4,'footprint_columns':1024,'footprint_chunks':[[0,0],[1,0],[0,1],[1,1]]}
    def check(self,row):verify_residence_bounds({'checks':[row]},'hg_terraced_row_homes_01')
    def test_raised_native_building_keeps_all_floors(self):self.check(self.row())
    def test_the_previous_street_plus14_cut_cannot_pass(self):
        r=self.row();r['scan_max_y']=78
        with self.assertRaises(ValueError):self.check(r)
    def test_lower_actual_floor_cannot_be_omitted(self):
        r=self.row();r.update(minimum_surface_y=60,scan_min_y=65)
        with self.assertRaises(ValueError):self.check(r)
    def test_unknown_partial_or_unbounded_footprint_cannot_pass(self):
        for key,value in [('full_footprint_chunks',0),('full_footprint_chunks',10),('full_footprint_chunks',True),('footprint_columns',512)]:
            r=self.row();r[key]=value
            with self.assertRaises(ValueError):self.check(r)
    def test_another_building_or_duplicate_observation_cannot_substitute(self):
        r=self.row();r['schematic']='another_building'
        with self.assertRaises(ValueError):self.check(r)
        with self.assertRaises(ValueError):verify_residence_bounds({'checks':[self.row(),self.row()]},'hg_terraced_row_homes_01')
    def test_invalid_reversed_or_nonphysical_height_cannot_pass(self):
        for key,value in [('minimum_surface_y',100),('maximum_surface_y',float('nan')),('scan_min_y',-65),('scan_max_y',321),('nominal_street_y',True)]:
            r=self.row();r[key]=value
            with self.assertRaises(ValueError):self.check(r)
class ResidenceFacadeTests(unittest.TestCase):
    def evidence(self):return {'checks':[{'step':'observed native residential facade','schematic':'hg_terraced_row_homes_01','native_hit':[17,75,7],'hit_block':'minecraft:bricks','camera_foot':[30.5,66,7.5],'look':[17.5,75,7.5]}],'frames':[{'name':'residential-street','player_position':[30.5,66,7.5]}]}
    def check(self,data):verify_residence_facade(data,'hg_terraced_row_homes_01',ResidenceBoundsTests().row())
    def test_real_contact_on_another_observed_piece_of_the_same_building(self):self.check(self.evidence())
    def test_foreground_or_below_building_contact_is_rejected(self):
        for point in ([-1,75,7],[17,65,7],[17,100,7]):
            d=self.evidence();d['checks'][0]['native_hit']=point
            with self.assertRaises(ValueError):self.check(d)
    def test_tree_or_other_building_cannot_substitute(self):
        for key,value in [('hit_block','minecraft:oak_leaves'),('hit_block','minecraft:oak_log'),('schematic','another_building')]:
            d=self.evidence();d['checks'][0][key]=value
            with self.assertRaises(ValueError):self.check(d)
    def test_final_parking_cannot_substitute_for_a_capture(self):
        d=self.evidence();d['checks'][0]['step']='observed reopened native residence parking'
        with self.assertRaises(ValueError):self.check(d)
    def test_explicit_separate_parking_does_not_duplicate_a_capture(self):
        d=self.evidence();p=copy.deepcopy(d['checks'][0]);p['step']='observed reopened native residence parking';d['checks'].append(p);self.check(d)
    def test_wrong_camera_or_duplicate_contact_cannot_pass(self):
        d=self.evidence();d['frames'][0]['player_position'][0]+=10
        with self.assertRaises(ValueError):self.check(d)
        d=self.evidence();d['checks'].append(copy.deepcopy(d['checks'][0]))
        with self.assertRaises(ValueError):self.check(d)
if __name__=='__main__':unittest.main()
