"""Reject incomplete generated-road evidence; these documents are parser fixtures, not native proof."""
import copy,importlib.util,unittest
from pathlib import Path
P=Path(__file__).parents[1]/'tools/verify_city_construction_native.py'
S=importlib.util.spec_from_file_location('traffic_reader',P);M=importlib.util.module_from_spec(S);S.loader.exec_module(M)
class TrafficEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.active={'roads':'1'*64}
        self.sample=dict(road_plan='1'*64,route='1'*32+'-550e8400-e29b-41d4-a716-446655440000',pavement_sha256='2'*64,
            vehicle_uuid='550e8400-e29b-41d4-a716-446655440001',passenger_uuid='550e8400-e29b-41d4-a716-446655440002',
            same_passenger_aboard=True,ordinary_ai_and_gravity=True,source_bodies_removed=True,owned_chunk_tickets_released=True,
            generation_wall_ms=45000,settlement_wall_ms=150,previous_source_body_uuids=[],previous_source_bodies_absent=True,source_hitboxes_removed=True,hitbox_uuids=['550e8400-e29b-41d4-a716-446655440003'],preparation_ticks=10,ticks=400,actor_ticks=400,native_game_ticks=400,parked_ticks=20,course_end=128,
            travelled=120,displacement=118,projected_progress=120,maximum_step=.55,final_speed=0,
            native_chunks=[[0,0],[1,0]],references=['point/0/0/0','point/1/128/0','cell/0/0'])
    def verify(self,data=None):M._traffic(self.sample if data is None else data,self.active)
    def test_complete_parser_example(self):self.verify()
    def deny(self,key,value):
        data=copy.deepcopy(self.sample);data[key]=value
        with self.assertRaises(ValueError):self.verify(data)
    def test_original_plan_and_actual_native_bodies_required(self):
        for key,value in [('road_plan','3'*64),('route','3'*32+'-550e8400-e29b-41d4-a716-446655440000'),('pavement_sha256',''),('vehicle_uuid','fake'),('passenger_uuid',self.sample['vehicle_uuid'])]:self.deny(key,value)
    def test_no_ai_or_missing_same_passenger_is_denied(self):
        for key in ['ordinary_ai_and_gravity','same_passenger_aboard']:self.deny(key,False)
    def test_unretired_bodies_and_leaked_tickets_are_denied(self):
        for key in ['source_bodies_removed','source_hitboxes_removed','owned_chunk_tickets_released','previous_source_bodies_absent']:self.deny(key,False)
    def test_native_time_and_body_tick_continuity_is_required(self):
        for key,value in [('ticks',1751),('actor_ticks',399),('native_game_ticks',401),('parked_ticks',19),('preparation_ticks',6001),('generation_wall_ms',1200001),('settlement_wall_ms',30001)]:self.deny(key,value)
    def test_stationary_teleported_or_unbraked_bodies_are_denied(self):
        for key,value in [('travelled',0),('displacement',0),('maximum_step',2),('final_speed',.1),('projected_progress',20),('displacement',121)]:self.deny(key,value)
    def test_nonfinite_and_boolean_motion_cannot_pass(self):
        for key in ['course_end','travelled','displacement','projected_progress','maximum_step','final_speed']:
            for value in [float('nan'),float('inf'),True]:self.deny(key,value)
    def test_fake_or_duplicate_chunk_and_route_references_are_denied(self):
        for key,value in [('native_chunks',[[0,0],[0,0]]),('native_chunks',[[True,0]]),('references',[]),('references',['same','same'])]:self.deny(key,value)
if __name__=='__main__':unittest.main()
