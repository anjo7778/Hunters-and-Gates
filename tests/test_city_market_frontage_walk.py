"""Synthetic rejection controls for the evidence reader, never native gameplay receipts."""
import copy
from pathlib import Path
import sys
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from verify_city_market_frontage_walk import DIRECT_ROUTE,OPENING_ROUTE,POLICY,verify_market_frontage_walk
from verify_city_provider_preview import verify_market_frontage_identity


class MarketFrontageWalkEvidenceTests(unittest.TestCase):
    def sample(self):
        binding={"provider":"huntersgates:cityworld","version":"7.3.1/adapter-6-architecture-3-roads-2.0.0","configuration":"a"*64}
        cells=[[2,2],[2,3],[3,2],[3,3]]
        contacts=[{"footprint_chunk":[x,2],"road_chunk":[x,1],"side":"north","opening_columns":columns,
                   "road_lot_class":"me.daddychurchill.CityWorld.Plats.RoadLot","road_style":"ROAD",
                   "same_platmap":True,"native_road_lot":True} for x,columns in ((2,[6,7,8,14,15]),(3,[0,4,5,6,9,10,11]))]
        frontage={"schema":1,"policy":POLICY,"provider_binding":dict(binding,seed=9,dimension="minecraft:overworld"),
                  "native_vanilla_terrain":True,"footprint_chunks":cells,"contacts":contacts}
        checks=[{"step":"observed native residence bounds","schematic":"hg_market_lane_homes_01","full_footprint_chunks":4,
                 "footprint_columns":1024,"footprint_chunks":copy.deepcopy(cells)},
                {"step":"same-provider real disk-save and fresh native server rejoin"},
                {"step":"observed original HG architecture","provider":binding["version"],"configuration":binding["configuration"],"frontage_policy":POLICY},
                {"step":"native visitors walk from roads into all three actual shops","elapsed_ms":9_000}]
        rows=[]
        for index,(color,x) in enumerate((("blue",47),("green",39),("red",53))):
            awning="minecraft:"+color+"_terracotta";door=[x,64,36];goal=[x,64,37];start=[x+.5,64,23.5];end=[x+.5,64,37.5]
            checks.append({"step":"observed native individual storefront","block":awning,"door":door.copy(),"facing":"north","native_door_block":"minecraft:birch_door"})
            row={"awning":awning,"door":door,"facing":"north","goal":goal,"actor_uuid":f"{index+1:08x}-1111-4111-8111-111111111111",
                 "profession":"minecraft:nitwit","adult":True,"start":start,"source_road_chunk":[x//16,1],"start_road_block":"roads:asphalt",
                 "native_road_lot":True,"start_distance":13.0,"settle_ticks":3,"walk_ticks":56,"actor_ticks":56,"walk_start_tick":100,"end_tick":156,
                 "native_path":[[x,64,z] for z in range(23,38)],"native_path_end":goal.copy(),"end":end,
                 "body_box":[x+.2,64,37.2,x+.8,65.95,37.8],"whole_body_inside":True,"no_ai":False,"no_gravity":False,"no_physics":False,"on_ground":True,
                 "native_path_denials":0,"opening_contact":copy.deepcopy(contacts[0 if x<48 else 1]),"opening_crossing_index":34,"door_crossing_index":50,
                 "native_walk_trace":[{"server_tick":100+tick,"actor_tick":3+tick,"position":[x+.5,64,23.5+tick*.25]} for tick in range(57)]}
            rows.append(row)
        proof={"schema":1,"status":"passed","policy":POLICY,"source":"expected","terrain_mode":"vanilla","dimension":"minecraft:overworld","seed":9,
               "frontage":frontage,"settle_limit_ticks":200,"walk_limit_ticks":400,"start_distance_min":8,"start_distance_max":24,
               "directed_input":"vanilla_brain_and_path_navigation","rows":rows}
        return {"source":"expected","seed":9,"elapsed_ms":200_000,"terrain_mode":"vanilla","architecture_mode":"original_3",
                "requested_architecture_building":"hg_market_lane_homes_01","market_front_mode":"native_three_close_fronts_v3",
                "market_frontage_walk_mode":"native_three_shop_walks_v1","market_frontage_policy":POLICY,"provider_binding":binding,
                "market_frontage_walk":proof,"market_frontage_reopen":copy.deepcopy(frontage),"checks":checks}

    def verify(self,data):
        verify_market_frontage_identity(data)
        return verify_market_frontage_walk(data)

    def assert_bad(self,change):
        data=self.sample();change(data)
        with self.assertRaises(ValueError):self.verify(data)

    def opening_sample(self):
        data=self.sample();proof=data["market_frontage_walk"];proof["schema"]=2;proof["route_contract"]=OPENING_ROUTE
        for row in proof["rows"]:
            x=row["door"][0];row["initial_position"]=row["start"].copy();row["opening_waypoint"]=[x,64,33]
            row["selected_source_contact"]=copy.deepcopy(row["opening_contact"])
            row["native_input_count"]=2;row["native_path_queries"]=2;row["native_path_denial_events"]=[]
            row.pop("native_path");row.pop("native_path_end");row["route_legs"]=[]
            for index,(kind,first,last,target) in enumerate((("opening",0,40,row["opening_waypoint"]),("shop",40,56,row["goal"]))):
                begin=row["native_walk_trace"][first];end=row["native_walk_trace"][last];position=end["position"]
                path=[[x,64,z] for z in range(int(begin["position"][2]),target[2]+1)]
                row["route_legs"].append({"kind":kind,"actor_uuid":row["actor_uuid"],"target":target.copy(),"start_trace_index":first,"end_trace_index":last,
                    "start_tick":begin["server_tick"],"end_tick":end["server_tick"],"start_actor_tick":begin["actor_tick"],"end_actor_tick":end["actor_tick"],
                    "start":begin["position"].copy(),"end":position.copy(),"walk_ticks":last-first,"actor_ticks":last-first,
                    "native_path":path,"native_path_end":target.copy(),"navigation_accepted":True,"input_sequence":index+1,
                    "end_body_box":[x+.2,64,position[2]-.3,x+.8,65.95,position[2]+.3],"on_ground":True,"no_ai":False,"no_gravity":False,"no_physics":False})
        return data

    def assert_opening_bad(self,change):
        data=self.opening_sample();change(data)
        with self.assertRaises(ValueError):verify_market_frontage_walk(data,expected_route=OPENING_ROUTE)

    def test_two_issued_native_legs_share_one_physical_trace_and_original_bounds(self):
        data=self.opening_sample();proof=verify_market_frontage_walk(data,expected_route=OPENING_ROUTE)
        self.assertEqual([40,16],[leg["walk_ticks"] for leg in proof["rows"][0]["route_legs"]])
        self.assertEqual(56,proof["rows"][0]["walk_ticks"])

    def test_current_route_expectation_cannot_accept_archived_single_path_receipts(self):
        self.assertEqual(1,verify_market_frontage_walk(self.sample(),expected_route=DIRECT_ROUTE)["schema"])
        self.assertEqual(2,verify_market_frontage_walk(self.opening_sample())["schema"])
        with self.assertRaises(ValueError):verify_market_frontage_walk(self.sample(),expected_route=OPENING_ROUTE)
        with self.assertRaises(ValueError):verify_market_frontage_walk(self.opening_sample(),expected_route=DIRECT_ROUTE)
        self.assert_opening_bad(lambda d:d["market_frontage_walk"].pop("route_contract"))
        self.assert_opening_bad(lambda d:d["market_frontage_walk"].__setitem__("route_contract","unknown_route"))

    def test_missing_reordered_or_unissued_leg_cannot_claim_the_new_route(self):
        self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"].pop())
        self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"].reverse())
        for key,value in (("navigation_accepted",False),("input_sequence",1),("actor_uuid","22222222-1111-4111-8111-111111111111")):
            with self.subTest(key=key):self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][1].__setitem__(key,value))

    def test_unused_direct_path_does_not_replace_the_actually_issued_opening_path(self):
        self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__("native_path",self.sample()["market_frontage_walk"]["rows"][0]["native_path"]))
        self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][0].__setitem__("computed_path",[[47,64,23],[47,64,37]]))
        self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][0].__setitem__("native_path",[[47,64,z] for z in range(27,34)]))
        self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][0].__setitem__("native_path_end",[47,64,37]))

    def test_each_exact_path_is_bound_to_its_actual_leg_start_and_target(self):
        for index in (0,1):
            with self.subTest(leg=index):
                self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][index]["native_path"].__setitem__(0,[0,64,0]))
                self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][index]["native_path"].__setitem__(-1,[47,64,36]))
                self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][index].__setitem__("target",[47,64,36]))

    def test_waypoint_cannot_be_another_opening_an_edge_block_or_the_shop_goal(self):
        for waypoint in ([45,64,33],[47,64,32],[47,64,37],[47,65,33]):
            with self.subTest(waypoint=waypoint):self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__("opening_waypoint",waypoint))
        self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__("selected_source_contact",copy.deepcopy(d["market_frontage_walk"]["frontage"]["contacts"][1])))

    def test_initial_selection_cannot_be_diagonal_nearby_or_outside_original_bounds(self):
        for initial in ([46.5,64,23.5],[47.5,64,28.5],[47.5,64,5.5],[47.25,64,23.5]):
            with self.subTest(initial=initial):self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__("initial_position",initial))

    def test_handoff_must_follow_opening_and_precede_front_door_without_trace_gap(self):
        for index,key,value in ((0,"start_trace_index",1),(0,"end_trace_index",34),(0,"end_trace_index",50),
                                (1,"start_trace_index",41),(1,"end_trace_index",55),(0,"start_trace_index",False)):
            with self.subTest(leg=index,key=key,value=value):self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][index].__setitem__(key,value))

    def test_leg_clocks_and_actor_progress_cannot_reset_at_the_handoff(self):
        for key,value in (("start_tick",100),("start_actor_tick",3),("walk_ticks",56),("actor_ticks",56),("end_tick",156.0),("start",[47.5,64,23.5])):
            with self.subTest(key=key):self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][1].__setitem__(key,value))

    def test_handoff_requires_observed_ordinary_whole_body_beyond_the_opening(self):
        for key,value in (("end_body_box",[47.2,64,31.9,47.8,65.95,35.1]),("on_ground",False),("no_ai",True),("no_gravity",True),("no_physics",True)):
            with self.subTest(key=key):self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][0].__setitem__(key,value))
        self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0]["route_legs"][1].__setitem__("end_body_box",[47.1,64,37.1,47.9,65.95,37.9]))

    def test_query_and_input_counts_keep_the_original_cumulative_limit(self):
        for key,value in (("native_input_count",42),("native_path_queries",42),("native_input_count",1),("native_path_queries",3),("native_path_denials",1)):
            with self.subTest(key=key):self.assert_opening_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__(key,value))

    def test_bounded_denial_observations_are_bound_to_the_real_trace_and_active_leg(self):
        data=self.opening_sample();row=data["market_frontage_walk"]["rows"][0]
        row["native_path_queries"]=3;row["native_path_denials"]=1
        row["native_path_denial_events"]=[{"tick":20,"position":row["native_walk_trace"][20]["position"].copy(),
            "goal":row["opening_waypoint"].copy(),"reason":"no_complete_native_path_at_current_grounded_pose"}]
        verify_market_frontage_walk(data,expected_route=OPENING_ROUTE)
        for key,value in (("tick",21),("goal",row["goal"]),("position",[47.5,64,29.5]),("reason","unbounded_retry")):
            altered=copy.deepcopy(data);altered["market_frontage_walk"]["rows"][0]["native_path_denial_events"][0][key]=value
            with self.subTest(key=key):
                with self.assertRaises(ValueError):verify_market_frontage_walk(altered,expected_route=OPENING_ROUTE)

    def test_opening_handoff_and_both_native_legs_rotate_with_the_real_geometry(self):
        data=self.opening_sample();directions={"north":"east","east":"south","south":"west","west":"north"}
        rotate_chunk=lambda at:[5-at[1],at[0]]
        rotate_block=lambda at:[95-at[2],at[1],at[0]]
        rotate_point=lambda at:[96-at[2],at[1],at[0]]
        rotate_box=lambda box:[96-box[5],box[1],box[0],96-box[2],box[4],box[3]]
        def rotate_contact(row):
            row["footprint_chunk"]=rotate_chunk(row["footprint_chunk"]);row["road_chunk"]=rotate_chunk(row["road_chunk"])
            old=row["side"];row["side"]=directions[old]
            if old in ("east","west"):row["opening_columns"]=sorted(15-column for column in row["opening_columns"])
        for turn in range(4):
            with self.subTest(turn=turn):verify_market_frontage_walk(data,expected_route=OPENING_ROUTE)
            altered=copy.deepcopy(data);leg=altered["market_frontage_walk"]["rows"][0]["route_legs"][0]
            axis,plane,inward_positive=((2,32,True),(0,64,False),(2,64,False),(0,32,True))[turn]
            box=leg["end_body_box"];centre=leg["end"][axis]
            if inward_positive:box[axis]=plane-.1;box[axis+3]=2*centre-box[axis]
            else:box[axis+3]=plane+.1;box[axis]=2*centre-box[axis+3]
            with self.subTest(straddling_side=turn):
                with self.assertRaises(ValueError):verify_market_frontage_walk(altered,expected_route=OPENING_ROUTE)
            proof=data["market_frontage_walk"];front=proof["frontage"]
            front["footprint_chunks"]=[rotate_chunk(at) for at in front["footprint_chunks"]]
            data["checks"][0]["footprint_chunks"]=copy.deepcopy(front["footprint_chunks"])
            for contact in front["contacts"]:rotate_contact(contact)
            for photo in data["checks"]:
                if photo.get("step")=="observed native individual storefront":photo["door"]=rotate_block(photo["door"]);photo["facing"]=directions[photo["facing"]]
            for row in proof["rows"]:
                for key in ("door","goal","opening_waypoint"):row[key]=rotate_block(row[key])
                for key in ("initial_position","start","end"):row[key]=rotate_point(row[key])
                row["source_road_chunk"]=rotate_chunk(row["source_road_chunk"]);row["facing"]=directions[row["facing"]];row["body_box"]=rotate_box(row["body_box"])
                rotate_contact(row["opening_contact"]);rotate_contact(row["selected_source_contact"])
                for sample in row["native_walk_trace"]:sample["position"]=rotate_point(sample["position"])
                for leg in row["route_legs"]:
                    for key in ("target","native_path_end"):leg[key]=rotate_block(leg[key])
                    for key in ("start","end"):leg[key]=rotate_point(leg[key])
                    leg["native_path"]=[rotate_block(at) for at in leg["native_path"]];leg["end_body_box"]=rotate_box(leg["end_body_box"])
                positions=[sample["position"] for sample in row["native_walk_trace"]];road=tuple(row["source_road_chunk"]);cell=tuple(row["opening_contact"]["footprint_chunk"])
                cell_at=lambda at:(int(at[0]//16),int(at[2]//16))
                row["opening_crossing_index"]=next(i for i in range(1,len(positions)) if cell_at(positions[i-1])==road and cell_at(positions[i])==cell)
                dx,dz={"north":(0,-1),"south":(0,1),"east":(1,0),"west":(-1,0)}[row["facing"]];door=row["door"];outside=[door[0]+dx,door[1],door[2]+dz]
                row["door_crossing_index"]=next(i for i in range(1,len(positions)) if [int(v//1) for v in positions[i-1]]==outside and [int(v//1) for v in positions[i]]==door)
            data["market_frontage_reopen"]=copy.deepcopy(front)

    def test_three_attributed_native_door_arrivals_fit_original_bounds(self):
        self.assertEqual(3,len(self.verify(self.sample())["rows"]))

    def test_old_generation_identity_or_wrong_policy_cannot_certify_new_frontage(self):
        for key,value in (("version","7.3.1/adapter-5-architecture-3-roads-2.0.0"),("configuration",""),("provider","other:provider")):
            with self.subTest(key=key):self.assert_bad(lambda d:d["provider_binding"].__setitem__(key,value))
        self.assert_bad(lambda d:d.__setitem__("market_frontage_policy","another_policy"))
        self.assert_bad(lambda d:d["checks"][2].__setitem__("frontage_policy","another_policy"))

    def test_another_source_seed_dimension_or_terrain_cannot_substitute(self):
        for key,value in (("source","other"),("seed",24),("dimension","huntersgates:city_architecture_native_test"),("terrain_mode","tellus")):
            with self.subTest(key=key):self.assert_bad(lambda d:d["market_frontage_walk"].__setitem__(key,value))
        self.assert_bad(lambda d:d["market_frontage_walk"]["frontage"].__setitem__("native_vanilla_terrain",False))

    def test_three_views_alone_or_missing_third_shop_cannot_claim_walked_access(self):
        self.assert_bad(lambda d:d.pop("market_frontage_walk"))
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"].pop())
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"].__setitem__(2,copy.deepcopy(d["market_frontage_walk"]["rows"][0])))

    def test_incomplete_or_different_market_footprint_is_rejected(self):
        self.assert_bad(lambda d:d["market_frontage_walk"]["frontage"]["footprint_chunks"].pop())
        self.assert_bad(lambda d:d["market_frontage_walk"]["frontage"]["footprint_chunks"].__setitem__(3,[4,3]))
        self.assert_bad(lambda d:d["checks"][0].__setitem__("footprint_columns",768))

    def test_roundabout_center_remote_road_and_empty_opening_cannot_claim_frontage(self):
        for key,value in (("road_lot_class","me.daddychurchill.CityWorld.Plats.Urban.RoundaboutCenterLot"),
                          ("native_road_lot",False),("same_platmap",False),("road_chunk",[2,0]),("opening_columns",[]),("opening_columns",[7,7])):
            with self.subTest(key=key):self.assert_bad(lambda d:d["market_frontage_walk"]["frontage"]["contacts"][0].__setitem__(key,value))

    def test_changed_frontage_or_absent_actual_save_rejoin_is_rejected(self):
        self.assert_bad(lambda d:d.pop("market_frontage_reopen"))
        self.assert_bad(lambda d:d["market_frontage_reopen"]["contacts"][0].__setitem__("opening_columns",[6,7]))
        self.assert_bad(lambda d:d["checks"].pop(1))

    def test_different_actor_door_or_nonordinary_visitor_cannot_substitute(self):
        for key,value in (("adult",False),("profession","minecraft:none"),("door",[48,64,36]),("actor_uuid","invalid")):
            with self.subTest(key=key):self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__(key,value))
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][1].__setitem__("actor_uuid",d["market_frontage_walk"]["rows"][0]["actor_uuid"]))

    def test_ordinary_ai_gravity_physical_asphalt_and_admitted_road_are_required(self):
        for key,value in (("no_ai",True),("no_gravity",True),("no_physics",True),("on_ground",False),("native_road_lot",False),
                          ("start_road_block","minecraft:stone"),("source_road_chunk",[2,0]),("start_distance",25)):
            with self.subTest(key=key):self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__(key,value))

    def test_original_real_clock_bounds_cannot_be_extended(self):
        self.assert_bad(lambda d:d.__setitem__("elapsed_ms",900_001))
        self.assert_bad(lambda d:d["checks"][3].__setitem__("elapsed_ms",240_001))
        self.assert_bad(lambda d:d["checks"].pop(3))
        for key,value in (("settle_limit_ticks",201),("walk_limit_ticks",401),("start_distance_max",25),("start_distance_min",7)):
            with self.subTest(key=key):self.assert_bad(lambda d:d["market_frontage_walk"].__setitem__(key,value))
        for key,value in (("settle_ticks",201),("walk_ticks",401),("actor_ticks",0),("walk_ticks",True)):
            with self.subTest(key=key):self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__(key,value))

    def test_cached_path_to_another_goal_does_not_prove_arrival(self):
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__("native_path_end",[47,64,36]))
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0]["native_path"].__setitem__(-1,[47,64,36]))

    def test_near_door_endpoint_and_tiny_or_intersecting_body_are_rejected(self):
        for key,value in (("end",[47.5,64,36.5]),("whole_body_inside",False),("body_box",[47.49,64,37.49,47.51,64.1,37.51]),
                          ("body_box",[47.2,64,36.9,47.8,65.95,38.1])):
            with self.subTest(key=key):self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__(key,value))

    def test_missing_repeated_or_teleported_tick_samples_are_rejected(self):
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0]["native_walk_trace"].pop(20))
        for key,value in (("server_tick",120),("actor_tick",1),("position",[90.5,64,28.5]),("position",[float("nan"),64,28.5])):
            with self.subTest(key=key):self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0]["native_walk_trace"][21].__setitem__(key,value))

    def test_native_route_must_cross_its_actual_authored_opening(self):
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__("opening_crossing_index",33))
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0]["opening_contact"].__setitem__("opening_columns",[6,7,8]))
        def closed_column(data):
            front=data["market_frontage_walk"]["frontage"]
            front["contacts"][0]["opening_columns"]=[6,7,8]
            data["market_frontage_reopen"]=copy.deepcopy(front)
            for row in data["market_frontage_walk"]["rows"]:
                if row["source_road_chunk"]==[2,1]:row["opening_contact"]=copy.deepcopy(front["contacts"][0])
        self.assert_bad(closed_column)

    def test_inside_arrival_via_side_lobby_cannot_claim_actual_shop_front_door(self):
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].pop("door_crossing_index"))
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__("door_crossing_index",49))
        self.assert_bad(lambda d:d["market_frontage_walk"]["rows"][0].__setitem__("door_crossing_index",34))

    def test_later_valid_crossing_cannot_hide_an_earlier_unqualified_entry(self):
        def detour(data):
            trace=data["market_frontage_walk"]["rows"][0]["native_walk_trace"]
            for index,x,z in ((25,46.5,31),(26,45.5,32),(27,45.5,32.2),(28,45.5,31.8),
                              (29,46.5,31.5),(30,47.5,31.2),(31,47.5,31.4),(32,47.5,31.6)):
                trace[index]["position"]=[x,64,z]
        self.assert_bad(detour)

    def test_all_four_native_rotation_directions_use_actual_opening_and_door_planes(self):
        data=self.sample()
        rotate_chunk=lambda at:[5-at[1],at[0]]
        rotate_block=lambda at:[95-at[2],at[1],at[0]]
        rotate_point=lambda at:[96-at[2],at[1],at[0]]
        directions={"north":"east","east":"south","south":"west","west":"north"}
        def contact(row):
            row["footprint_chunk"]=rotate_chunk(row["footprint_chunk"]);row["road_chunk"]=rotate_chunk(row["road_chunk"])
            old=row["side"];row["side"]=directions[old]
            if old in ("east","west"):row["opening_columns"]=sorted(15-column for column in row["opening_columns"])
        for turn in range(4):
            with self.subTest(turn=turn):self.verify(data)
            proof=data["market_frontage_walk"];front=proof["frontage"]
            front["footprint_chunks"]=[rotate_chunk(at) for at in front["footprint_chunks"]]
            data["checks"][0]["footprint_chunks"]=copy.deepcopy(front["footprint_chunks"])
            for at in front["contacts"]:contact(at)
            for photo in data["checks"]:
                if photo.get("step")=="observed native individual storefront":photo["door"]=rotate_block(photo["door"]);photo["facing"]=directions[photo["facing"]]
            for row in proof["rows"]:
                for key in ("door","goal","native_path_end"):row[key]=rotate_block(row[key])
                for key in ("start","end"):row[key]=rotate_point(row[key])
                row["native_path"]=[rotate_block(at) for at in row["native_path"]]
                row["source_road_chunk"]=rotate_chunk(row["source_road_chunk"]);row["facing"]=directions[row["facing"]]
                box=row["body_box"];row["body_box"]=[96-box[5],box[1],box[0],96-box[2],box[4],box[3]]
                for sample in row["native_walk_trace"]:sample["position"]=rotate_point(sample["position"])
                contact(row["opening_contact"])
                # On negative-facing edges, an exact boundary remains in the outside voxel.
                positions=[sample["position"] for sample in row["native_walk_trace"]]
                road=tuple(row["source_road_chunk"]);cell=tuple(row["opening_contact"]["footprint_chunk"])
                def cell_at(at):return int(at[0]//16),int(at[2]//16)
                row["opening_crossing_index"]=next(i for i in range(1,len(positions)) if cell_at(positions[i-1])==road and cell_at(positions[i])==cell)
                dx,dz={"north":(0,-1),"south":(0,1),"east":(1,0),"west":(-1,0)}[row["facing"]]
                door=row["door"];outside=[door[0]+dx,door[1],door[2]+dz]
                row["door_crossing_index"]=next(i for i in range(1,len(positions)) if [int(v//1) for v in positions[i-1]]==outside and [int(v//1) for v in positions[i]]==door)
            data["market_frontage_reopen"]=copy.deepcopy(front)


if __name__=="__main__":unittest.main()
