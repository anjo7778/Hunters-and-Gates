"""Verifier contract controls only; synthetic rows are not native gameplay evidence."""
from pathlib import Path
import copy,sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_city_provider_preview import verify_residence_bounds
class ResidenceBoundsTests(unittest.TestCase):
    def row(self):return {'step':'observed native residence bounds','schematic':'hg_terraced_row_homes_01','nominal_street_y':64,'minimum_surface_y':69,'maximum_surface_y':84,'scan_min_y':65,'scan_max_y':84,'full_footprint_chunks':4,'footprint_columns':1024}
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
if __name__=='__main__':unittest.main()
