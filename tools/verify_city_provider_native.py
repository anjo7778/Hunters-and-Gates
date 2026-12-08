"""Verify the ordinary-server native provider component, not full city acceptance."""
import argparse
import json
import math
import re
from pathlib import Path

def verify(path,source=None,architecture=False,street_access=False):
    data=json.loads(Path(path).read_text(encoding="utf-8-sig"))
    if data.get("schema")!=1 or data.get("status")!="passed":
        raise ValueError("Native provider component did not pass: "+str(data.get("error",data.get("status"))))
    if source is not None and data.get("source")!=source:
        raise ValueError("Native provider evidence belongs to another source")
    checks=data.get("checks",[])
    wanted={"unselected_native_generator_not_adopted","native_planning_without_chunk_generation","native_full_road_blocks_and_clearance"}
    if architecture:
        wanted|={"native_architecture_material_library_identity"}
        for name in ("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01"):
            wanted|={"native_original_building_blocks_and_access_path_"+name,"native_villager_enters_and_reaches_upper_home_"+name}
    if street_access:
        if not architecture or data.get("street_access_mode") is not True:
            raise ValueError("Actual explicit architecture street-access mode is required")
        for name in ("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01"):
            wanted.add("native_villager_reaches_original_door_from_native_road_"+name)
    if len(checks)!=len(wanted) or {x.get("name") for x in checks}!=wanted:
        raise ValueError("Missing/duplicate native provider checks")
    road=next(x for x in checks if x["name"]=="native_full_road_blocks_and_clearance")
    if not 32<=road.get("paved_columns",0)<=256 or not 32<=road.get("clear_columns",0)<=256 or not road.get("materials"):
        raise ValueError("Missing real native pavement and clearance evidence")
    if road["materials"].get("roads:asphalt",0)<32:
        raise ValueError("The selected Roads palette did not physically generate native asphalt")
    planned=next(x for x in checks if x["name"]=="native_planning_without_chunk_generation")
    if not planned.get("lot","").endswith("/lot/-131/227") or not planned.get("district","").endswith("/district/-14/22"):
        raise ValueError("Native negative-coordinate identity is incorrect")
    if architecture:
        verify_architecture(checks)
    if street_access:verify_street_access(checks)
    return data


def verify_architecture(checks):
    records={x["name"]:x for x in checks}
    identity=records["native_architecture_material_library_identity"]
    if "adapter-5-architecture-3" not in identity.get("provider","") or not re.fullmatch(r"[0-9a-f]{64}",identity.get("configuration","")):
        raise ValueError("Missing actual native architecture policy identity")
    for name in ("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01"):
        building=records["native_original_building_blocks_and_access_path_"+name]
        if building.get("schematic") != name:
            raise ValueError("A different building cannot stand in for original HG architecture")
        entrance=building.get("entrance");sample=building.get("entrance_exterior_sample");facing=building.get("entrance_facing")
        directions={"north":(0,-1),"south":(0,1),"east":(1,0),"west":(-1,0)}
        if (facing not in directions or building.get("entrance_sky_visible") is not True
                or building.get("entrance_native_block")!="minecraft:birch_door"
                or any(not isinstance(at,list) or len(at)!=3 or any(type(v) is not int for v in at) for at in [entrance,sample])):
            raise ValueError("The actual native visit must begin at a real exterior door")
        dx,dz=directions[facing]
        if sample!=[entrance[0]+3*dx,entrance[1]+1,entrance[2]+3*dz]:
            raise ValueError("The native exterior-door sample is not outside its actual facing")
        materials=building.get("materials",{})
        for material_id,minimum in {"minecraft:polished_andesite_stairs":20,"minecraft:light_blue_bed":16 if name=="hg_market_lane_homes_01" else 12,"minecraft:barrel":6}.items():
            if type(materials.get(material_id)) is not int or not minimum<=materials[material_id]<=10000:
                raise ValueError("Missing actual original furniture/stair blocks")
        if type(building.get("native_path_nodes")) is not int or not 8<=building["native_path_nodes"]<=4096:
            raise ValueError("Missing native navigation path")
        if (not isinstance(building.get("goal"),list) or len(building["goal"])!=3
                or any(type(v) is not int for v in building["goal"])
                or building.get("native_path_end")!=building["goal"]):
            raise ValueError("Native path endpoint is not the actual upstairs goal")
        walk=records["native_villager_enters_and_reaches_upper_home_"+name]
        if (walk.get("no_ai") is not False or walk.get("landing_on_ground") is not True or type(walk.get("server_ticks")) is not int or not 1<=walk["server_ticks"]<=400
                or type(walk.get("actor_ticks")) is not int or not 10<=walk["actor_ticks"]<=1000):
            raise ValueError("Native walker did not tick with ordinary AI")
        if name=="hg_market_lane_homes_01":
            feet=walk.get("native_bed_feet")
            if (type(walk.get("native_intact_bed_pairs")) is not int or walk["native_intact_bed_pairs"]!=8 or not isinstance(feet,list) or len(feet)!=8
                    or any(not isinstance(at,list) or len(at)!=3 or any(type(v) is not int for v in at) for at in feet)
                    or len({tuple(at) for at in feet})!=8):
                raise ValueError("All eight actual native bed pairs must remain intact after walking")
        visitor=walk.get("native_visitor",{})
        if visitor.get("profession")!="minecraft:nitwit" or visitor.get("adult") is not True:
            raise ValueError("Missing genuine adult nonworking native visitor context")
        for field in ("start","end","goal"):
            values=walk.get(field)
            if not isinstance(values,list) or len(values)!=3 or any(type(v) not in (int,float) or not math.isfinite(v) for v in values):
                raise ValueError("Invalid actual native walker position")
        for key,endpoint in (("native_initial_path",building.get("landing_goal")),("native_room_path",building["goal"])):
            route=building.get(key)
            if (not isinstance(route,list) or not 1<=len(route)<=4096 or route[-1]!=endpoint
                    or any(not isinstance(at,list) or len(at)!=3 or any(type(v) is not int for v in at) for at in route)):
                raise ValueError("Missing exact native landing/room path")
        if building["native_path_nodes"]!=len(building["native_initial_path"])+len(building["native_room_path"]):
            raise ValueError("Native path node observations disagree")
        landing=walk.get("landing_arrival");landing_goal=building.get("landing_goal")
        if (not isinstance(landing,list) or len(landing)!=3 or any(type(v) not in (int,float) or not math.isfinite(v) for v in landing)
                or not isinstance(landing_goal,list) or len(landing_goal)!=3 or any(type(v) is not int for v in landing_goal)
                or landing[1]<landing_goal[1]-.1
                or sum((a-b)**2 for a,b in zip(landing,[landing_goal[0]+.5,landing_goal[1],landing_goal[2]+.5]))>=2.25):
            raise ValueError("Missing actual body arrival on the upstairs landing")
        start,end,goal=(walk[x] for x in ("start","end","goal"))
        if goal!=building["goal"]:
            raise ValueError("Native walker and planned route have different upstairs goals")
        if (end[1]<start[1]+4 or end[1]<goal[1]-.1 or landing[1]<start[1]+4 or sum((a-b)**2 for a,b in zip(start,end))<25
                or sum((a-b)**2 for a,b in zip(end,[goal[0]+.5,goal[1],goal[2]+.5]))>=2.25):
            raise ValueError("Native walker did not physically reach the upstairs goal")


def verify_street_access(checks):
    records={record["name"]:record for record in checks};seen=set()
    for name in ("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01"):
        entry=records["native_villager_reaches_original_door_from_native_road_"+name]
        home=records["native_villager_enters_and_reaches_upper_home_"+name]
        building=records["native_original_building_blocks_and_access_path_"+name]
        if entry.get("door")!=building.get("entrance"):
            raise ValueError("The actual street door and upstairs entrance must be the same exterior door")
        actor=entry.get("actor_uuid")
        if not isinstance(actor,str) or not re.fullmatch(r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}",actor) or actor in seen or home.get("actor_uuid")!=actor:
            raise ValueError("Each street and upper-home journey needs the same actual distinct native actor")
        seen.add(actor)
        if (entry.get("start_road_block")!="roads:asphalt" or entry.get("native_road_lot") is not True
                or entry.get("door_block")!="minecraft:birch_door" or entry.get("no_ai") is not False
                or entry.get("no_gravity") is not False or entry.get("on_ground") is not True):
            raise ValueError("Missing physical native pavement, door or ordinary walker state")
        for key in ("server_ticks","actor_ticks"):
            if type(entry.get(key)) is not int or not 1<=entry[key]<home[key] or home[key]>1000:
                raise ValueError("Street and upper-home elapsed native ticks disagree")
        for key in ("start","end","goal","door"):
            at=entry.get(key)
            if not isinstance(at,list) or len(at)!=3 or any(type(v) not in (float,int) or not math.isfinite(v) for v in at):
                raise ValueError("Invalid physical street/door position")
        start,end,goal,door=(entry[key] for key in ("start","end","goal","door"))
        if any(type(v) is not int for v in goal+door) or door[1]!=goal[1] or abs(door[0]-goal[0])+abs(door[2]-goal[2])!=1:
            raise ValueError("The goal must stand just inside the actual ground-floor door")
        box=entry.get("body_box")
        if (not isinstance(box,list) or len(box)!=6 or any(type(v) not in (int,float) or not math.isfinite(v) for v in box)
                or any(box[axis]>=box[axis+3] for axis in range(3))
                or abs((box[0]+box[3])/2-end[0])>1e-6 or abs(box[1]-end[1])>1e-6 or abs((box[2]+box[5])/2-end[2])>1e-6
                or [math.floor(v) for v in end]!=goal):
            raise ValueError("Missing actual complete-body arrival inside the doorway")
        dx,dz=goal[0]-door[0],goal[2]-door[2]
        crossed=(box[3]<=door[0] if dx<0 else box[0]>=door[0]+1 if dx>0 else box[5]<=door[2] if dz<0 else box[2]>=door[2]+1)
        if not crossed:raise ValueError("The actual native body still intersects the doorway plane")
        source=f"/lot/{math.floor(start[0])//16}/{math.floor(start[2])//16}"
        if not isinstance(entry.get("native_road_id"),str) or not entry["native_road_id"].endswith(source):
            raise ValueError("The physical road source and native lot identity disagree")
        horizontal=(start[0]-(door[0]+.5))**2+(start[2]-(door[2]+.5))**2
        if (not 64<=horizontal<=576 or home["start"]!=start
                or sum((a-b)**2 for a,b in zip(end,[goal[0]+.5,goal[1],goal[2]+.5]))>=2.25):
            raise ValueError("Missing actual bounded street-to-door body arrival")
        route=entry.get("path")
        if (not isinstance(route,list) or not 8<=len(route)<=4096 or route[-1]!=goal
                or any(not isinstance(at,list) or len(at)!=3 or any(type(v) is not int for v in at) for at in route)
                or sum((a-b)**2 for a,b in zip(start,[route[0][0]+.5,route[0][1],route[0][2]+.5]))>4):
            raise ValueError("Missing exact original native street path")

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("result",type=Path);p.add_argument("--source");p.add_argument("--architecture",action="store_true");p.add_argument("--street-access",action="store_true");a=p.parse_args();d=verify(a.result,a.source,a.architecture,a.street_access)
    print("Verified",len(d["checks"]),"real native provider component checks; full integration remains separate")
if __name__=="__main__":main()
