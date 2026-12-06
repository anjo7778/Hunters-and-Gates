"""Independently verify three native shop arrivals; synthetic controls are not gameplay receipts."""
import math
import re

POLICY="hg_market_native_road_frontage_v1"
VERSIONS={native+"/adapter-6-architecture-3-roads-2.0.0" for native in ("7.3.1","7.3.1+hg.terrain.1","7.3.1+hg.civilization.1","7.3.1+hg.civilization.2")}
MARKET="hg_market_lane_homes_01"
DIRECT_ROUTE="native_direct_shop_v1"
OPENING_ROUTE="native_opening_then_shop_v2"
DIRECTIONS={"north":(0,-1),"south":(0,1),"east":(1,0),"west":(-1,0)}
AWNINGS={"minecraft:"+color+"_terracotta" for color in ("blue","green","red")}
ROAD_CLASSES={"me.daddychurchill.CityWorld.Plats."+name for name in (
    "RoadLot","Floating.FloatingRoadLot","SnowDunes.SnowDunesRoadLot","SandDunes.SandDunesRoadLot",
    "Flooded.FloodedRoadLot","Astral.AstralRoadLot","Nature.RoadThroughVaultLot","Nature.RoadThroughBunkerLot")}


def point(value,size=3,integer=False):
    if (not isinstance(value,list) or len(value)!=size
            or any(type(v) not in ((int,) if integer else (int,float)) or abs(v)>64_000_000 or not math.isfinite(v) for v in value)):
        raise ValueError("Invalid observed native coordinate")
    return tuple(value)


def chunk(position):
    return math.floor(position[0])//16,math.floor(position[2])//16


def integer(value,low,high):
    return type(value) is int and low<=value<=high


def verify_frontage(frontage,result):
    if not isinstance(frontage,dict) or type(frontage.get("schema")) is not int or frontage["schema"]!=1 or frontage.get("policy")!=POLICY:
        raise ValueError("Missing native market frontage observation")
    binding=frontage.get("provider_binding",{})
    expected=result.get("provider_binding",{})
    if (not isinstance(binding,dict) or frontage.get("native_vanilla_terrain") is not True
            or any(binding.get(key)!=expected.get(key) for key in ("provider","version","configuration"))
            or binding.get("provider")!="huntersgates:cityworld"
            or binding.get("version") not in VERSIONS
            or not isinstance(binding.get("configuration"),str)
            or not re.fullmatch(r"[0-9a-f]{64}",binding["configuration"])
            or type(binding.get("seed")) is not int or binding["seed"]!=result.get("seed")
            or binding.get("dimension")!="minecraft:overworld"):
        raise ValueError("Frontage observation is not bound to the actual saved vanilla world")
    values=frontage.get("footprint_chunks")
    if not isinstance(values,list) or len(values)!=4:
        raise ValueError("Market requires its complete four native slices")
    cells={point(value,2,True) for value in values}
    if (len(cells)!=4 or any(max(at[axis] for at in cells)-min(at[axis] for at in cells)!=1 for axis in (0,1))
            or len({(x//10,z//10) for x,z in cells})!=1):
        raise ValueError("Market slices do not form one complete native two-by-two footprint")
    bounds=[row for row in result.get("checks",[]) if row.get("step")=="observed native residence bounds"]
    if (len(bounds)!=1 or bounds[0].get("schematic")!=MARKET or bounds[0].get("full_footprint_chunks")!=4
            or bounds[0].get("footprint_columns")!=1024
            or {point(at,2,True) for at in bounds[0].get("footprint_chunks",[])}!=cells):
        raise ValueError("Walked market and actual captured residence footprint disagree")
    contacts=frontage.get("contacts")
    if not isinstance(contacts,list) or not 1<=len(contacts)<=8:
        raise ValueError("Missing bounded native RoadLot opening contacts")
    seen=set()
    for row in contacts:
        if not isinstance(row,dict):raise ValueError("Invalid native frontage contact")
        source=point(row.get("footprint_chunk"),2,True);road=point(row.get("road_chunk"),2,True)
        side=row.get("side")
        if side not in DIRECTIONS:raise ValueError("Invalid native opening side")
        dx,dz=DIRECTIONS[side];columns=row.get("opening_columns")
        key=(source,side)
        if (source not in cells or road in cells or road!=(source[0]+dx,source[1]+dz)
                or (source[0]//10,source[1]//10)!=(road[0]//10,road[1]//10)
                or row.get("same_platmap") is not True or row.get("native_road_lot") is not True
                or row.get("road_lot_class") not in ROAD_CLASSES or row.get("road_style") not in ("ROAD","ROUNDABOUT")
                or key in seen or not isinstance(columns,list) or not 1<=len(columns)<=16
                or any(not integer(v,0,15) for v in columns) or columns!=sorted(set(columns))):
            raise ValueError("Frontage must be an authored opening beside an actual same-map RoadLot")
        seen.add(key)
    return cells,contacts


def verify_trace(row,cells,contacts,start,end,walk_ticks,actor_ticks):
    trace=row.get("native_walk_trace")
    if not isinstance(trace,list) or len(trace)!=walk_ticks+1:
        raise ValueError("Missing every actual native server-tick walk sample")
    first_tick=row.get("walk_start_tick");end_tick=row.get("end_tick")
    if (not integer(first_tick,0,2**31-1) or not integer(end_tick,0,2**31-1)
            or end_tick-first_tick!=walk_ticks):
        raise ValueError("Actual server walk ticks exceed or disagree with their original bound")
    previous=None;positions=[];first_actor=None
    for index,sample in enumerate(trace):
        if not isinstance(sample,dict) or not integer(sample.get("server_tick"),0,2**31-1) or sample["server_tick"]!=first_tick+index:
            raise ValueError("Walk trace skipped or repeated a real server tick")
        if not integer(sample.get("actor_tick"),0,2**31-1):raise ValueError("Missing native actor tick observation")
        at=point(sample.get("position"));positions.append(at)
        if first_actor is None:first_actor=sample["actor_tick"]
        if previous is not None:
            if (not 0<=sample["actor_tick"]-previous["actor_tick"]<=1
                    or sum((a-b)**2 for a,b in zip(at,positions[-2]))>4):
                raise ValueError("Actor trace is discontinuous or does not represent ordinary ticked walking")
        previous=sample
    if positions[0]!=start or positions[-1]!=end or trace[-1]["actor_tick"]-first_actor!=actor_ticks:
        raise ValueError("Actual start, arrival and actor ticks disagree with the walk trace")
    index=row.get("opening_crossing_index");contact=row.get("opening_contact")
    if not integer(index,1,len(trace)-1) or not isinstance(contact,dict) or contact not in contacts:
        raise ValueError("Missing actual crossing of an admitted native opening")
    entries=[i for i in range(1,len(positions)) if chunk(positions[i-1]) not in cells and chunk(positions[i]) in cells]
    if entries!=[index] or any(chunk(at) not in cells for at in positions[index:]):
        raise ValueError("Visitor entered by an unqualified edge or left and reentered the market footprint")
    before,after=positions[index-1:index+1]
    road=point(contact["road_chunk"],2,True);cell=point(contact["footprint_chunk"],2,True)
    if chunk(before)!=road or chunk(after)!=cell or point(row.get("source_road_chunk"),2,True)!=road:
        raise ValueError("Actor did not cross from its actual source road into the admitted market slice")
    side=contact["side"];axis=2 if side in ("north","south") else 0
    plane=16*(cell[1] if side=="north" else cell[1]+1 if side=="south" else cell[0] if side=="west" else cell[0]+1)
    delta=after[axis]-before[axis]
    if delta==0:raise ValueError("Actor did not cross the frontage plane")
    fraction=(plane-before[axis])/delta
    tangent=0 if axis==2 else 2
    crossing=before[tangent]+fraction*(after[tangent]-before[tangent])
    column=math.floor(crossing)-16*cell[0 if tangent==0 else 1]
    if not 0<=fraction<=1 or column not in contact["opening_columns"]:
        raise ValueError("Actual actor crossed an unqualified edge instead of the authored opening")
    door_index=row.get("door_crossing_index");door=point(row.get("door"),integer=True)
    dx,dz=DIRECTIONS[row["facing"]]
    if not integer(door_index,index+1,len(trace)-1):raise ValueError("Actual front-door entry must follow the road opening crossing")
    before,after=positions[door_index-1:door_index+1]
    if (tuple(math.floor(v) for v in before)!=(door[0]+dx,door[1],door[2]+dz)
            or tuple(math.floor(v) for v in after)!=door):
        raise ValueError("Visitor used another route instead of crossing the actual shop front door")
    axis=0 if dx else 2;tangent=2 if dx else 0
    plane=door[axis]+(1 if dx+dz>0 else 0)
    delta=after[axis]-before[axis]
    if delta==0:raise ValueError("Visitor never crossed the actual front-door plane")
    fraction=(plane-before[axis])/delta
    crossing=before[tangent]+fraction*(after[tangent]-before[tangent])
    if not 0<=fraction<=1 or math.floor(crossing)!=door[tangent]:
        raise ValueError("Visitor bypassed the actual shop front-door opening")


def verify_opening_route(row,start,end,ticks):
    """Bind the two actually issued goals to the one independently checked physical trace."""
    if "native_path" in row or "native_path_end" in row:
        raise ValueError("An unused direct path cannot substitute for the two issued native legs")
    contact=row.get("selected_source_contact")
    if not isinstance(contact,dict) or contact!=row.get("opening_contact"):
        raise ValueError("The selected opening and the actual crossing disagree")
    cell=point(contact["footprint_chunk"],2,True);side=contact["side"]
    axis=2 if side in ("north","south") else 0;tangent=0 if axis==2 else 2
    plane=16*(cell[1] if side=="north" else cell[1]+1 if side=="south" else cell[0] if side=="west" else cell[0]+1)
    waypoint=point(row.get("opening_waypoint"),integer=True);goal=point(row.get("goal"),integer=True)
    column=waypoint[tangent]-16*cell[0 if tangent==0 else 1]
    expected_normal=plane+1 if side in ("north","west") else plane-2
    if (chunk(waypoint)!=cell or waypoint[axis]!=expected_normal or waypoint[1]!=goal[1]
            or column not in contact["opening_columns"] or waypoint==goal):
        raise ValueError("Native opening waypoint is not the clear second footprint block of the selected opening")
    initial=point(row.get("initial_position"));door=point(row.get("door"),integer=True)
    initial_distance=math.hypot(initial[0]-door[0]-.5,initial[2]-door[2]-.5)
    if (chunk(initial)!=tuple(contact["road_chunk"]) or not 8<=initial_distance<=24
            or initial[0]%1!=.5 or initial[2]%1!=.5 or initial[1]%1!=0
            or math.floor(initial[tangent])!=waypoint[tangent] or math.floor(start[tangent])!=waypoint[tangent]
            or abs(math.floor(initial[axis])-waypoint[axis])<7):
        raise ValueError("Initial native approach is not perpendicular asphalt within the original door-distance bound")
    inputs=row.get("native_input_count");queries=row.get("native_path_queries")
    if not integer(inputs,2,41) or not integer(queries,inputs,41):
        raise ValueError("Two native goals must retain the cumulative 41-query/input bound")
    legs=row.get("route_legs");trace=row["native_walk_trace"]
    if (not isinstance(legs,list) or len(legs)!=2 or any(not isinstance(leg,dict) for leg in legs)
            or [leg.get("kind") for leg in legs]!=["opening","shop"]):
        raise ValueError("Missing the ordered opening and shop native legs")
    handoff=legs[0].get("end_trace_index")
    if (not integer(handoff,10,ticks-1) or not row["opening_crossing_index"]<handoff<row["door_crossing_index"]
            or legs[0].get("start_trace_index")!=0 or legs[1].get("start_trace_index")!=handoff
            or legs[1].get("end_trace_index")!=ticks):
        raise ValueError("The opening handoff does not follow crossing and precede the actual front-door entry")
    if not integer(legs[0].get("input_sequence"),1,1) or not integer(legs[1].get("input_sequence"),2,inputs):
        raise ValueError("Each native leg must identify its own actual issued input")
    for index,leg in enumerate(legs):
        first=0 if index==0 else handoff;last=handoff if index==0 else ticks
        first_sample,last_sample=trace[first],trace[last]
        leg_start=point(leg.get("start"));leg_end=point(leg.get("end"));target=waypoint if index==0 else goal
        if (leg.get("actor_uuid")!=row["actor_uuid"] or leg.get("navigation_accepted") is not True or "computed_path" in leg
                or point(leg.get("target"),integer=True)!=target
                or any(not integer(leg.get(key),0,ticks) for key in ("start_trace_index","end_trace_index"))
                or any(not integer(leg.get(key),0,2**31-1) for key in ("start_tick","end_tick","start_actor_tick","end_actor_tick"))
                or leg_start!=point(first_sample["position"]) or leg_end!=point(last_sample["position"])
                or leg.get("start_tick")!=first_sample["server_tick"] or leg.get("end_tick")!=last_sample["server_tick"]
                or leg.get("start_actor_tick")!=first_sample["actor_tick"] or leg.get("end_actor_tick")!=last_sample["actor_tick"]
                or not integer(leg.get("walk_ticks"),1,400) or leg["walk_ticks"]!=last-first
                or not integer(leg.get("actor_ticks"),1,last-first) or leg["actor_ticks"]!=last_sample["actor_tick"]-first_sample["actor_tick"]):
            raise ValueError("Native leg identity, issued goal, ticks and trace boundaries disagree")
        path=leg.get("native_path")
        if (not isinstance(path,list) or not (8 if index==0 else 2)<=len(path)<=4096
                or any(len(point(at,integer=True))!=3 for at in path)
                or point(leg.get("native_path_end"),integer=True)!=target or tuple(path[-1])!=target
                or sum((leg_start[i]-path[0][i]-(.5 if i!=1 else 0))**2 for i in range(3))>4):
            raise ValueError("Missing the actually issued exact native path for this leg")
        box=point(leg.get("end_body_box"),6)
        if (leg.get("on_ground") is not True or any(leg.get(key) is not False for key in ("no_ai","no_gravity","no_physics"))
                or any(box[i]>=box[i+3] for i in range(3)) or box[3]-box[0]<.5 or box[5]-box[2]<.5 or box[4]-box[1]<1.5
                or abs((box[0]+box[3])/2-leg_end[0])>1e-6 or abs(box[1]-leg_end[1])>1e-6
                or abs((box[2]+box[5])/2-leg_end[2])>1e-6 or tuple(math.floor(v) for v in leg_end)!=target):
            raise ValueError("Native leg did not end with its ordinary whole body at its actual target")
        if index==0:
            beyond=box[axis]>=plane if side in ("north","west") else box[axis+3]<=plane
            if not beyond:raise ValueError("Opening waypoint handoff occurred while the body still straddled the frontage plane")
        elif box!=point(row["body_box"],6) or leg_end!=end:
            raise ValueError("The shop leg and final physical arrival disagree")
    events=row.get("native_path_denial_events")
    if not isinstance(events,list) or len(events)!=row["native_path_denials"]:
        raise ValueError("Native path denial count lacks its actual bounded observations")
    missing=0;previous=-10
    for event in events:
        if not isinstance(event,dict) or not integer(event.get("tick"),10,ticks):raise ValueError("Invalid native path denial observation")
        tick=event["tick"];target=waypoint if tick<handoff else goal;reason=event.get("reason")
        if (tick-previous<10 or point(event.get("position"))!=point(trace[tick]["position"])
                or point(event.get("goal"),integer=True)!=target
                or reason not in ("no_complete_native_path_at_current_grounded_pose","native_navigation_declined_its_computed_path")):
            raise ValueError("Native denial does not belong to its actual trace, leg goal or original input interval")
        missing+=reason=="no_complete_native_path_at_current_grounded_pose";previous=tick
    if queries-inputs!=missing:
        raise ValueError("Native query/input counts do not account for the observed incomplete paths")


def verify_market_frontage_walk(result,expected_route=None):
    proof=result.get("market_frontage_walk")
    schema=proof.get("schema") if isinstance(proof,dict) else None
    if type(schema) is not int or schema not in (1,2):raise ValueError("Unknown native market walk schema")
    route=DIRECT_ROUTE if schema==1 else OPENING_ROUTE
    if (proof.get("route_contract",DIRECT_ROUTE)!=route or expected_route not in (None,DIRECT_ROUTE,OPENING_ROUTE)
            or expected_route is not None and expected_route!=route):
        raise ValueError("Native market walk does not match the requested route contract")
    if (result.get("market_frontage_walk_mode")!="native_three_shop_walks_v1"
            or result.get("market_frontage_policy")!=POLICY or result.get("terrain_mode")!="vanilla"
            or result.get("architecture_mode")!="original_3" or result.get("requested_architecture_building")!=MARKET
            or result.get("market_front_mode")!="native_three_close_fronts_v3"
            or not integer(result.get("elapsed_ms"),1,900_000) or not isinstance(proof,dict)
            or proof.get("status")!="passed" or proof.get("policy")!=POLICY
            or not isinstance(result.get("source"),str) or not 1<=len(result["source"])<=80
            or proof.get("source")!=result.get("source") or proof.get("terrain_mode")!="vanilla"
            or proof.get("dimension")!="minecraft:overworld" or type(proof.get("seed")) is not int
            or proof["seed"]!=result.get("seed") or proof.get("directed_input")!="vanilla_brain_and_path_navigation"):
        raise ValueError("Missing current normal-terrain three-shop walk within the original preview deadline")
    for key,value in (("settle_limit_ticks",200),("walk_limit_ticks",400),("start_distance_min",8),("start_distance_max",24)):
        if type(proof.get(key)) is not int or proof[key]!=value:
            raise ValueError("Native walking or settlement bounds changed")
    phases=[row for row in result.get("checks",[]) if row.get("step")=="native visitors walk from roads into all three actual shops"]
    if len(phases)!=1 or not integer(phases[0].get("elapsed_ms"),1,240_000):
        raise ValueError("Three-shop walking lacks its single original four-minute phase receipt")
    cells,contacts=verify_frontage(proof.get("frontage"),result)
    if result.get("market_frontage_reopen")!=proof["frontage"]:
        raise ValueError("Saved market lost its exact native frontage on fresh-server reopen")
    rejoin=[row for row in result.get("checks",[]) if row.get("step")=="same-provider real disk-save and fresh native server rejoin"]
    if len(rejoin)!=1:raise ValueError("Three-shop proof requires the original actual disk-save and fresh-server rejoin")
    photos=[row for row in result.get("checks",[]) if row.get("step")=="observed native individual storefront"]
    if len(photos)!=3 or {row.get("block") for row in photos}!=AWNINGS:
        raise ValueError("Each walked door must be one of the three actual photographed storefronts")
    photos={row["block"]:row for row in photos};rows=proof.get("rows")
    if not isinstance(rows,list) or len(rows)!=3 or any(not isinstance(row,dict) for row in rows) or {row.get("awning") for row in rows}!=AWNINGS:
        raise ValueError("Missing or repeated actual shop arrival")
    actors=set();doors=set()
    for row in rows:
        photo=photos[row["awning"]];door=point(row.get("door"),integer=True);goal=point(row.get("goal"),integer=True)
        facing=row.get("facing");actor=row.get("actor_uuid")
        if (facing not in DIRECTIONS or row.get("door")!=photo.get("door") or facing!=photo.get("facing")
                or photo.get("native_door_block")!="minecraft:birch_door" or chunk(door) not in cells
                or door in doors or not isinstance(actor,str) or not re.fullmatch(r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}",actor)
                or actor in actors or row.get("profession")!="minecraft:nitwit" or row.get("adult") is not True):
            raise ValueError("Actual distinct shop door and ordinary adult visitor identities are required")
        actors.add(actor);doors.add(door);dx,dz=DIRECTIONS[facing]
        if goal!=(door[0]-dx,door[1],door[2]-dz):raise ValueError("Native goal is not immediately inside the actual door")
        start=point(row.get("start"));end=point(row.get("end"));box=point(row.get("body_box"),6)
        road=point(row.get("source_road_chunk"),2,True)
        distance=math.hypot(start[0]-door[0]-.5,start[2]-door[2]-.5)
        observed_distance=row.get("start_distance")
        if (chunk(start)!=road or road not in {tuple(contact["road_chunk"]) for contact in contacts}
                or row.get("start_road_block")!="roads:asphalt" or row.get("native_road_lot") is not True
                or not 8<=distance<=24 or type(observed_distance) not in (int,float)
                or not math.isfinite(observed_distance) or abs(observed_distance-distance)>1e-6):
            raise ValueError("Visitor did not start on the admitted actual asphalt within the original distance bound")
        settle=row.get("settle_ticks");ticks=row.get("walk_ticks");actor_ticks=row.get("actor_ticks")
        if (not integer(settle,1,200) or not integer(ticks,1,400) or not integer(actor_ticks,10,ticks)
                or row.get("no_ai") is not False or row.get("no_gravity") is not False or row.get("no_physics") is not False or row.get("on_ground") is not True
                or row.get("whole_body_inside") is not True or not integer(row.get("native_path_denials"),0,41)):
            raise ValueError("Visitor did not arrive with ordinary native AI, gravity and elapsed ticks")
        if (any(box[i]>=box[i+3] for i in range(3)) or box[3]-box[0]<.5 or box[5]-box[2]<.5 or box[4]-box[1]<1.5
                or abs((box[0]+box[3])/2-end[0])>1e-6 or abs(box[1]-end[1])>1e-6
                or abs((box[2]+box[5])/2-end[2])>1e-6 or tuple(math.floor(v) for v in end)!=goal):
            raise ValueError("Missing actual complete adult body arrival inside the shop")
        inward_x,inward_z=goal[0]-door[0],goal[2]-door[2]
        crossed=box[3]<=door[0] if inward_x<0 else box[0]>=door[0]+1 if inward_x>0 else box[5]<=door[2] if inward_z<0 else box[2]>=door[2]+1
        if not crossed:raise ValueError("Visitor body still intersects the actual doorway plane")
        if route==DIRECT_ROUTE:
            path=row.get("native_path")
            if (not isinstance(path,list) or not 8<=len(path)<=4096 or point(row.get("native_path_end"),integer=True)!=goal
                    or any(len(point(at,integer=True))!=3 for at in path) or tuple(path[-1])!=goal
                    or sum((start[i]-path[0][i]-(.5 if i!=1 else 0))**2 for i in range(3))>4):
                raise ValueError("Missing the original native path from the actual road to this shop")
        verify_trace(row,cells,contacts,start,end,ticks,actor_ticks)
        if route==OPENING_ROUTE:verify_opening_route(row,start,end,ticks)
    return proof
