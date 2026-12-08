"""Corner documents are parser controls only, never native handling evidence."""
import copy,importlib.util,math,runpy,unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
P=ROOT/'tools/verify_city_construction_native.py'
S=importlib.util.spec_from_file_location('corner_reader',P);M=importlib.util.module_from_spec(S);S.loader.exec_module(M)
class CornerEvidenceTests(unittest.TestCase):
    def setUp(self):
        B=runpy.run_path(str(ROOT/'tests/test_city_construction_traffic_evidence.py'))['TrafficEvidenceTests'];base=B();base.setUp();self.active=base.active;self.data=base.sample;self.active['road_furniture']='4'*64;self.data.update(native_marking_plan='4'*64,native_marking_columns=8,foreign_surface_denied=True,foreign_surface_restored=True,native_control_checks=100,native_control_stop_ticks=0)
        positions=[[x+.5,65,2.5] for x in range(2,65)]+[[64.5,65,z+.5] for z in range(3,57)]
        positions += [positions[-1]]*20
        trace=[dict(tick=i,game_tick=100+i,actor_tick=40+i,position=p,yaw=-90 if i<63 else 0,progress=p[0]-.5 if i<63 else 64+p[2]-.5) for i,p in enumerate(positions)]
        steps=[math.dist(a,b) for a,b in zip(positions,positions[1:])];ticks=len(trace)-1
        self.data.update(course_end=120,projected_progress=120,ticks=ticks,actor_ticks=ticks,native_game_ticks=ticks,travelled=sum(steps),displacement=math.dist(positions[0],positions[-1]),maximum_step=max(steps),corner_points=[[0,0],[64,0],[64,64]],actual_corner_motion=trace,native_chunks=[[x,z] for x in range(5) for z in range(5)],references=['cell/0/0','point/0/0/0','point/1/64/0','point/2/64/64'])
    def verify(self):M._traffic(self.data,self.active,True)
    def test_complete_corner_parser_document(self):self.verify()
    def deny(self,mutate):
        mutate(self.data)
        with self.assertRaises(ValueError):self.verify()
    def test_straight_or_mismatched_original_route_is_denied(self):
        self.deny(lambda d:d.update(corner_points=[[0,0],[64,0],[128,0]]))
    def test_unbounded_or_short_corner_geometry_is_denied(self):
        self.deny(lambda d:d.update(corner_points=[[0,0],[8,0],[8,120]]))
    def test_missing_or_skipped_native_ticks_are_denied(self):
        self.deny(lambda d:d['actual_corner_motion'].pop(2))
    def test_no_actual_body_turn_is_denied(self):
        self.deny(lambda d:d['actual_corner_motion'][-1].update(yaw=-90))
    def test_improper_actual_finish_is_denied(self):
        self.deny(lambda d:d['actual_corner_motion'][-1].update(progress=80))
    def test_manufactured_body_summary_is_denied(self):
        self.deny(lambda d:d.update(travelled=d['travelled']+1))
    def test_native_relocation_is_denied(self):
        self.deny(lambda d:d['actual_corner_motion'][2].update(position=[50,65,2.5]))
    def test_uncharted_native_body_chunk_is_denied(self):
        self.deny(lambda d:d.update(native_chunks=[[0,0]]))
    def test_saved_points_must_equal_native_route(self):
        self.deny(lambda d:d['references'].__setitem__(2,'point/1/65/0'))
    def test_boolean_native_coordinate_is_denied(self):
        self.deny(lambda d:d['actual_corner_motion'][2].update(position=[True,65,2.5]))
    def test_foreign_paint_or_missing_restoration_is_denied(self):
        self.deny(lambda d:d.update(foreign_surface_denied=False))
    def test_native_marking_identity_is_required(self):
        self.deny(lambda d:d.update(native_marking_plan='5'*64))
    def test_real_crossing_and_native_controls_are_required(self):
        self.deny(lambda d:d.update(native_control_checks=0))
if __name__=='__main__':unittest.main()
