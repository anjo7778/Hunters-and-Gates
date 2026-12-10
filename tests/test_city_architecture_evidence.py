"""Synthetic verifier contracts only; these are not native-world receipts."""
from pathlib import Path
import importlib.util,json,sys,tempfile,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
import verify_city_provider_native as verifier

class CityArchitectureEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup)
        self.path=Path(self.temp.name)/"result.json"
    def sample(self):
        checks=[{"name":"unselected_native_generator_not_adopted"},
            {"name":"native_planning_without_chunk_generation","lot":"test/lot/-131/227","district":"test/district/-14/22"},
            {"name":"native_full_road_blocks_and_clearance","paved_columns":220,"clear_columns":150,"materials":{"roads:asphalt":320}},
            {"name":"native_architecture_material_library_identity","provider":"7.3.1/adapter-5-architecture-3-roads-2.0.0","configuration":"a"*64}]
        initial=[[0,64,0],[1,64,0],[2,65,0],[3,66,0],[4,67,0],[5,68,0],[6,69,0],[7,69,0]]
        room=[[7,69,0],[8,69,1],[9,69,2],[10,69,3],[10,69,4],[10,69,5],[10,69,6],[10,69,7],[10,69,8],[10,69,9],[10,69,10]]
        for name in ("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01"):
            checks+=[{"name":"native_original_building_blocks_and_access_path_"+name,"schematic":name,"materials":{"minecraft:polished_andesite_stairs":20,"minecraft:light_blue_bed":12,"minecraft:barrel":6},"native_path_nodes":len(initial)+len(room),"native_initial_path":initial,"native_room_path":room,"landing_goal":[7,69,0],"goal":[10,69,10],"native_path_end":[10,69,10]},
                     {"name":"native_villager_enters_and_reaches_upper_home_"+name,"server_ticks":100,"actor_ticks":98,"no_ai":False,"native_visitor":{"profession":"minecraft:nitwit","adult":True},"landing_on_ground":True,"landing_arrival":[7.5,69,.5],"start":[0.5,64,0.5],"end":[10.5,69,10.5],"goal":[10,69,10]}]
        for row in checks:
            if row["name"].startswith("native_original_building_blocks_and_access_path_"):
                row.update(entrance=[0,64,0],entrance_facing="north",entrance_exterior_sample=[0,65,-3],entrance_sky_visible=True,entrance_native_block="minecraft:birch_door")
        checks[-2]["materials"]["minecraft:light_blue_bed"]=16
        checks[-1]["native_intact_bed_pairs"]=8;checks[-1]["native_bed_feet"]=[[i,69,0] for i in range(8)]
        return {"schema":1,"status":"passed","source":"expected","checks":checks}
    def verify(self,data,architecture=True):
        self.path.write_text(json.dumps(data),encoding="utf-8")
        return verifier.verify(self.path,"expected",architecture)
    def test_five_attributed_native_buildings_are_required(self):
        self.assertEqual(14,len(self.verify(self.sample())["checks"]))
        data=self.sample();data["checks"].pop()
        with self.assertRaises(ValueError):self.verify(data)
    def test_earlier_two_building_receipt_cannot_certify_the_expanded_library(self):
        data=self.sample();data["checks"]=data["checks"][:8]
        with self.assertRaises(ValueError):self.verify(data)

    def test_internal_or_unobserved_door_cannot_claim_public_entrance(self):
        for key,value in (("entrance_sky_visible",False),("entrance_exterior_sample",[0,65,3]),("entrance_facing","up"),("entrance_native_block","minecraft:air")):
            data=self.sample();data["checks"][4][key]=value
            with self.assertRaises(ValueError):self.verify(data)

    def test_authored_beds_cannot_substitute_for_actual_post_walk_pairs(self):
        for value in (None,0,6,7,8.0,True):
            data=self.sample();data["checks"][-1]["native_intact_bed_pairs"]=value
            with self.assertRaises(ValueError):self.verify(data)
        data=self.sample();data["checks"][-1]["native_bed_feet"][-1]=data["checks"][-1]["native_bed_feet"][0]
        with self.assertRaises(ValueError):self.verify(data)
        data=self.sample();data["checks"][-2]["materials"]["minecraft:light_blue_bed"]=12
        with self.assertRaises(ValueError):self.verify(data)

    def test_previous_four_building_receipt_cannot_certify_fifth_layout(self):
        data=self.sample();data["checks"]=data["checks"][:12]
        with self.assertRaises(ValueError):self.verify(data)

    def test_prior_architecture_version_cannot_certify_expanded_library(self):
        data=self.sample();data["checks"][3]["provider"]="7.3.1/adapter-4-architecture-2-roads-2.0.0"
        with self.assertRaises(ValueError):self.verify(data)

    def test_new_buildings_require_their_own_actual_upstairs_arrival(self):
        for index in (9,11,13):
            data=self.sample();data["checks"][index]["end"]=[.5,64,.5]
            with self.assertRaises(ValueError):self.verify(data)

    def test_child_or_unattributed_visitor_cannot_claim_adult_navigation(self):
        for value in ({"profession":"minecraft:nitwit","adult":False},{"profession":"minecraft:none","adult":True},{}):
            data=self.sample();data["checks"][9]["native_visitor"]=value
            with self.assertRaises(ValueError):self.verify(data)

    def test_legacy_road_gate_cannot_silently_claim_architecture(self):
        data=self.sample();data["checks"]=data["checks"][:3]
        self.verify(data,False)
        with self.assertRaises(ValueError):self.verify(data)
    def test_failed_status_or_wrong_source_are_rejected(self):
        for key,value in (("status","failed"),("source","other")):
            data=self.sample();data[key]=value
            with self.assertRaises(ValueError):self.verify(data)
    def test_disabled_ai_still_body_or_no_upstairs_arrival_cannot_pass(self):
        for key,value in (("no_ai",True),("landing_on_ground",False),("actor_ticks",0),("end",[.5,64,.5]),("end",[10.5,66,10.5])):
            data=self.sample();data["checks"][5][key]=value
            with self.assertRaises(ValueError):self.verify(data)
    def test_donor_building_or_missing_stairs_cannot_substitute(self):
        data=self.sample();data["checks"][4]["schematic"]="another_building"
        with self.assertRaises(ValueError):self.verify(data)
        data=self.sample();data["checks"][6]["materials"]["minecraft:polished_andesite_stairs"]=0
        with self.assertRaises(ValueError):self.verify(data)
    def test_reachable_cached_path_to_another_goal_cannot_pass(self):
        data=self.sample();data["checks"][4]["native_path_end"]=[10,64,10]
        with self.assertRaises(ValueError):self.verify(data)
        data=self.sample();data["checks"][5]["goal"]=[11,69,10]
        with self.assertRaises(ValueError):self.verify(data)
    def test_room_arrival_without_actual_upstairs_landing_is_rejected(self):
        data=self.sample();data["checks"][5]["landing_arrival"]=[7.5,64,.5]
        with self.assertRaises(ValueError):self.verify(data)
        data=self.sample();data["checks"][4]["native_initial_path"][-1]=[7,64,0]
        with self.assertRaises(ValueError):self.verify(data)
    def test_missing_material_policy_and_duplicate_proof_are_rejected(self):
        data=self.sample();data["checks"][3]["configuration"]=""
        with self.assertRaises(ValueError):self.verify(data)
        data=self.sample();data["checks"][7]=data["checks"][5]
        with self.assertRaises(ValueError):self.verify(data)
if __name__=="__main__":unittest.main()
