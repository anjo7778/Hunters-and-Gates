"""Verify the ordinary-server native provider component, not full city acceptance."""
import argparse
import json
import math
import re
from pathlib import Path

MARKET_FRONTAGE_POLICY="hg_market_native_road_frontage_v1"
MARKET_FRONTAGE_CASES={
    "owned_market_manifest_verified",
    "no_road_rejected_without_mutation",
    "roundabout_center_rejected_without_mutation",
    "reserved_cell_rejected_without_mutation",
    "city_range_cell_rejected_without_mutation",
    "shape_refusal_rejected_without_mutation",
    "actual_road_places_complete_market",
    "invalid_candidate_does_not_hide_valid_candidate",
    "unowned_same_name_keeps_native_fallback",
    "constructor_accepts_complete_market",
    "constructor_rejects_replaced_market_slice",
    "constructor_rejects_replaced_frontage_road",
}

def verify(path,source=None,architecture=False,street_access=False,market_frontage=False):
    if market_frontage and not architecture:
        raise ValueError("Market frontage evidence requires explicit architecture mode")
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
        verify_architecture(checks,market_frontage)
    if street_access:verify_street_access(checks)
    if market_frontage:verify_market_frontage(data)
    return data


def verify_architecture(checks,market_frontage=False):
    records={x["name"]:x for x in checks}
    identity=records["native_architecture_material_library_identity"]
    if market_frontage:
        if (not isinstance(identity.get("provider"),str)
                or not re.fullmatch(r"7\.3\.1(?:\+hg\.(?:terrain\.1|civilization\.[12]))?/adapter-6-architecture-3-roads-2\.0\.0",identity["provider"])
                or identity.get("frontage_policy")!=MARKET_FRONTAGE_POLICY
                or not isinstance(identity.get("configuration"),str)
                or not re.fullmatch(r"[0-9a-f]{64}",identity["configuration"])):
            raise ValueError("Actual native identity does not select the pinned market frontage runtime and policy")
    elif "adapter-5-architecture-3" not in identity.get("provider","") or not re.fullmatch(r"[0-9a-f]{64}",identity.get("configuration","")):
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


def verify_market_frontage(data):
    evidence=data.get("market_frontage")
    if (not isinstance(evidence,dict) or type(evidence.get("schema")) is not int or evidence["schema"]!=1
            or evidence.get("policy")!=MARKET_FRONTAGE_POLICY):
        raise ValueError("Missing exact market frontage admission evidence and policy")
    checks=evidence.get("checks")
    if (not isinstance(checks,list) or len(checks)!=len(MARKET_FRONTAGE_CASES)
            or any(not isinstance(check,dict) or not isinstance(check.get("name"),str) or check.get("status")!="passed" for check in checks)
            or {check["name"] for check in checks}!=MARKET_FRONTAGE_CASES):
        raise ValueError("Missing, duplicate or unsuccessful market frontage admission cases")
    records={check["name"]:check for check in checks}
    owned=records["owned_market_manifest_verified"]
    if (owned.get("schematic")!="hg_market_lane_homes_01" or owned.get("family")!="LOWRISE"
            or owned.get("size")!=[32,18,32] or any(type(v) is not int for v in owned["size"])
            or owned.get("nbt_sha256")!="6d4d52e1894ffac6aed68c543f4794f03ede4f20dadf610253866612a893647e"
            or owned.get("sidecar_sha256")!="6f2f266403776d86a973655e7078e7515b4fdf51b466ac6f6a298a996cef7091"
            or owned.get("native_public_api")!="PlatMap.placeSpecificClip(CityWorldGenerator,Odds,Clipboard)"):
        raise ValueError("Admission controls must load the exact original native market and sidecar")
    _frontage_int(owned,"fixture_seed",9,9)

    rejected_names=("no_road_rejected_without_mutation","roundabout_center_rejected_without_mutation",
                    "reserved_cell_rejected_without_mutation","city_range_cell_rejected_without_mutation",
                    "shape_refusal_rejected_without_mutation")
    first=None
    for name in rejected_names:
        row=records[name]
        if row.get("returned") is not False or row.get("otherwise_buildable") is not True:
            raise ValueError("A market refusal needs an otherwise buildable candidate and actual false result")
        candidate=_frontage_candidate(row)
        if first is None:first=candidate
        elif candidate!=first:raise ValueError("Single-candidate refusal controls must use the same native footprint")
        _frontage_int(row,"unchanged_cells",100,100)
        _frontage_snapshot(row,changed=False,natural_before=4)
    for name,centers in ((rejected_names[0],0),(rejected_names[1],1)):
        _frontage_int(records[name],"actual_road_lots",0,0)
        _frontage_int(records[name],"roundabout_centers",centers,centers)
    for name,reason in ((rejected_names[2],"native ReservedSites"),(rejected_names[3],"native inCityRange"),
                        (rejected_names[4],"ShapeProvider_Normal with one controlled refusesLotAt result")):
        row=records[name]
        _frontage_int(row,"refused_cells",1,1)
        if _frontage_chunk(row.get("refused_chunk"))!=(first[0]+1,first[1]+1) or row.get("refusal")!=reason:
            raise ValueError("The configured native refusal must affect exactly the candidate's far corner")

    placed_names=("actual_road_places_complete_market","invalid_candidate_does_not_hide_valid_candidate",
                  "unowned_same_name_keeps_native_fallback","constructor_accepts_complete_market",
                  "constructor_rejects_replaced_market_slice","constructor_rejects_replaced_frontage_road")
    owned_clipboard=None
    for name in placed_names:
        row=records[name]
        unowned=name=="unowned_same_name_keeps_native_fallback"
        competing=name=="invalid_candidate_does_not_hide_valid_candidate"
        candidate=_frontage_placement(row,needs_road=not unowned,natural_before=8 if competing else 4)
        if not competing and candidate!=first:
            raise ValueError("Native placement controls disagree about their arranged candidate")
        if not unowned:
            if owned_clipboard is None:owned_clipboard=row["clipboard_identity"]
            elif row["clipboard_identity"]!=owned_clipboard:
                raise ValueError("Owned placement controls must use the same loaded native market")

    competing=records["invalid_candidate_does_not_hide_valid_candidate"]
    _frontage_int(competing,"control_seed",0,31)
    second=_frontage_candidate(competing)
    if (_frontage_chunk(competing.get("control_selected_chunk"))!=first
            or _frontage_chunk(competing.get("refused_candidate_chunk"))!=first
            or tuple(value//10 for value in second)!=tuple(value//10 for value in first)
            or max(abs(second[0]-first[0]),abs(second[1]-first[1]))<4):
        raise ValueError("The rejected native selection must leave a separate valid candidate in the same map")
    unowned=records["unowned_same_name_keeps_native_fallback"]
    _frontage_int(unowned,"control_seed",0,63)
    _frontage_int(unowned,"actual_road_lots",0,0)
    if any(unowned.get(key) is not True for key in ("same_name","same_asset_bytes","source_outside_owned_library")):
        raise ValueError("The native fallback control must be the same asset loaded from an unowned source")

    if records["constructor_accepts_complete_market"].get("published") is not True:
        raise ValueError("The intact native constructor control must actually publish its complete market")
    for name,target,message in (
            ("constructor_rejects_replaced_market_slice",first,"Native market footprint changed before plan publication"),
            ("constructor_rejects_replaced_frontage_road",(first[0],first[1]-1),"Native market has no authored opening to an adjacent RoadLot")):
        row=records[name]
        expected=f"java.lang.IllegalStateException: {message} at {first[0]},{first[1]}"
        if (row.get("published") is not False or row.get("native_population_returned_after_exception") is not True
                or row.get("placement_observation_stage")!="before_native_validation_sabotage"
                or _frontage_chunk(row.get("replacement_chunk"))!=target or row.get("rejection")!=expected):
            raise ValueError("A sabotaged market must fail at the final native constructor guard after its caught exception")


def _frontage_int(row,key,minimum,maximum):
    value=row.get(key)
    if type(value) is not int or not minimum<=value<=maximum:
        raise ValueError("Invalid native market admission count: "+key)
    return value


def _frontage_chunk(value):
    if not isinstance(value,list) or len(value)!=2 or any(type(v) is not int for v in value):
        raise ValueError("A native market admission chunk must have two exact integer coordinates")
    return tuple(value)


def _frontage_candidate(row):
    candidate=_frontage_chunk(row.get("candidate_nw_chunk"))
    # The receipt's fixture searches 64 native maps, each ten chunks wide; footprints stay inside them.
    if any(not -4<=value//10<=3 or not 1<=value%10<=7 for value in candidate):
        raise ValueError("Native market candidate is outside its bounded detached map search")
    return candidate


def _frontage_snapshot(row,changed,natural_before):
    _frontage_int(row,"map_cells_compared",100,100)
    for key in ("map_before_sha256","map_after_sha256"):
        if not isinstance(row.get(key),str) or not re.fullmatch(r"[0-9a-f]{64}",row[key]):
            raise ValueError("Missing complete native map reference fingerprint")
    if (row["map_before_sha256"]==row["map_after_sha256"])==changed:
        raise ValueError("Native map fingerprints disagree with the claimed admission outcome")
    before=_frontage_int(row,"natural_cells_before",natural_before,natural_before)
    after=_frontage_int(row,"natural_cells_after",natural_before-(4 if changed else 0),natural_before-(4 if changed else 0))
    for key,count in (("nature_before",before),("nature_after",after)):
        value=row.get(key)
        if (type(value) not in (int,float) or not 0<=value<=1 or not math.isfinite(value)
                or abs(value-count/100)>0.000001):
            raise ValueError("Native nature fraction disagrees with the observed natural cells")
    if (changed and abs((row["nature_before"]-row["nature_after"])-.04)>=.000001
            or not changed and row["nature_before"]!=row["nature_after"]):
        raise ValueError("Native market admission changed an unexpected nature count")


def _frontage_placement(row,needs_road,natural_before):
    if row.get("returned") is not True:
        raise ValueError("The admitted native market must return actual placement success")
    candidate=_frontage_candidate(row)
    _frontage_int(row,"placed_slices",4,4)
    _frontage_int(row,"changed_cells",4,4)
    _frontage_int(row,"unchanged_other_cells",96,96)
    _frontage_snapshot(row,changed=True,natural_before=natural_before)
    clipboard=row.get("clipboard_identity")
    if not isinstance(clipboard,str) or not re.fullmatch(r"[0-9a-f]{1,8}",clipboard):
        raise ValueError("Missing actual native clipboard identity")
    pieces=row.get("pieces")
    if not isinstance(pieces,list) or len(pieces)!=4:
        raise ValueError("The native market must contain all four actual ClipboardLot slices")
    footprint={(candidate[0]+dx,candidate[1]+dz) for dx in range(2) for dz in range(2)}
    observed=[]
    for piece in pieces:
        if (not isinstance(piece,dict) or piece.get("native_class")!="ClipboardLot"
                or piece.get("clipboard_identity")!=clipboard or not isinstance(piece.get("lot_identity"),str)
                or not re.fullmatch(r"[0-9a-f]{1,8}",piece["lot_identity"])):
            raise ValueError("Every actual market slice must belong to the selected native clipboard")
        observed.append(_frontage_chunk(piece.get("chunk")))
    if set(observed)!=footprint:
        raise ValueError("Actual market slices do not form the complete selected two-by-two footprint")
    count=_frontage_int(row,"road_opening_contacts",1 if needs_road else 0,8 if needs_road else 0)
    contacts=row.get("contacts")
    if not isinstance(contacts,list) or len(contacts)!=count:
        raise ValueError("Native road opening count disagrees with its actual contacts")
    directions={"NORTH":(0,-1),"SOUTH":(0,1),"EAST":(1,0),"WEST":(-1,0)}
    seen=set()
    for contact in contacts:
        if (not isinstance(contact,dict) or contact.get("road_class")!="RoadLot"
                or not isinstance(contact.get("side"),str) or contact["side"] not in directions):
            raise ValueError("Market frontage requires an actual native RoadLot, not a roundabout center")
        market=_frontage_chunk(contact.get("market_chunk"));road=_frontage_chunk(contact.get("road_chunk"))
        dx,dz=directions[contact["side"]]
        key=(market,road,contact["side"])
        if (market not in footprint or road in footprint or road!=(market[0]+dx,market[1]+dz)
                or tuple(value//10 for value in road)!=tuple(value//10 for value in candidate) or key in seen):
            raise ValueError("Native road opening is duplicated or does not adjoin the actual market edge")
        seen.add(key)
        columns=contact.get("open_columns")
        if (not isinstance(columns,list) or not 1<=len(columns)<=16
                or any(type(v) is not int or not 0<=v<16 for v in columns) or columns!=sorted(set(columns))):
            raise ValueError("Native frontage lacks exact distinct open columns on its chunk edge")
    return candidate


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
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("result",type=Path);p.add_argument("--source");p.add_argument("--architecture",action="store_true");p.add_argument("--street-access",action="store_true");p.add_argument("--market-frontage",action="store_true");a=p.parse_args();d=verify(a.result,a.source,a.architecture,a.street_access,a.market_frontage)
    extra=" and 12 market frontage admission checks" if a.market_frontage else ""
    print("Verified",len(d["checks"]),"real native provider component checks"+extra+"; full integration remains separate")
if __name__=="__main__":main()
