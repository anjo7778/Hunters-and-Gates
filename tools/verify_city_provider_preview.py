"""Fail closed on incomplete, stale or changed generator-preview evidence."""
import argparse
import hashlib
import json
import math
import re
from pathlib import Path

from verify_city_smoke import png_measurements
from verify_city_market_frontage_walk import DIRECT_ROUTE,OPENING_ROUTE,VERSIONS as MARKET_FRONTAGE_VERSIONS,verify_market_frontage_walk

MARKET_FRONTAGE_POLICY="hg_market_native_road_frontage_v1"


def verify_market_frontage_identity(result):
    binding=result.get("provider_binding",{})
    if (not isinstance(binding,dict) or result.get("architecture_mode") not in ("original_3","native_furnishings_1")
            or result.get("market_frontage_policy")!=MARKET_FRONTAGE_POLICY
            or binding.get("provider")!="huntersgates:cityworld"
            or binding.get("version") not in MARKET_FRONTAGE_VERSIONS
            or not isinstance(binding.get("configuration"),str)
            or not re.fullmatch(r"[0-9a-f]{64}",binding["configuration"])):
        raise ValueError("Missing exact market frontage generation identity")
    if result["architecture_mode"]=="original_3":
        observations=[x for x in result.get("checks",[]) if x.get("step")=="observed original HG architecture"]
        if len(observations)!=1 or any(observations[0].get(key)!=value for key,value in (
                ("provider",binding["version"]),("configuration",binding["configuration"]),("frontage_policy",MARKET_FRONTAGE_POLICY))):
            raise ValueError("Actual architecture observation and saved frontage identity disagree")
    return binding

def required_frame_names(result):
    mode = result.get("terrain_mode", "vanilla")
    if mode not in ("vanilla", "tellus"):
        raise ValueError("Unknown native terrain preview mode")
    profile = result.get("civilization_mode", "none")
    if profile not in ("none", "native_construction_2"):
        raise ValueError("Unknown native civilization preview mode")
    if profile != "none" and mode != "tellus":
        raise ValueError("Native construction preview requires actual Tellus terrain")
    frames = {"downtown", "residential-interior", "residential-street"}
    if mode == "tellus":
        frames.add("rural-terrain")
    if profile != "none":
        frames.add("creation-settings")
    market=result.get("market_front_mode","none")
    if market not in ("none","native_three_close_fronts_v3"):
        raise ValueError("Unknown native shop-front capture contract")
    if market=="native_three_close_fronts_v3":frames|={"market-shop-blue","market-shop-green","market-shop-red"}
    return frames


def verify_terrain(result):
    checks = result.get("checks", [])
    origins = [x for x in checks if x.get("step") == "validated native geographic city origin"]
    ground = [x for x in checks if x.get("step") == "observed native geographic ground"]
    if len(origins) != 1 or len(ground) != 1:
        raise ValueError("Missing/duplicate native geographic origin or physical rural proof")
    origin = origins[0]
    coords, spawn = origin.get("origin"), origin.get("spawn")
    construction = result.get("civilization_mode", "none") == "native_construction_2"
    codec = "cityworld:hg_civilization" if construction else "cityworld:hg_terrain"
    version = "hg.civilization.2" if construction else "hg.terrain.1"
    if (origin.get("codec") != codec or origin.get("terrain_delegate") != "tellus:earth"
            or version not in origin.get("provider_version", "")
            or not isinstance(coords, list) or len(coords) != 2
            or not isinstance(spawn, list) or len(spawn) != 3
            or not all(type(x) is int for x in coords + spawn)
            or [spawn[0], spawn[2]] != coords or not -64 <= spawn[1] <= 319):
        raise ValueError("Native geographic codec, spawn and country origin do not agree")
    rural = ground[0]
    if (type(rural.get("supported_columns")) is not int or not 8 <= rural["supported_columns"] <= 16
            or not isinstance(rural.get("samples"), list) or len(rural["samples"]) != 16):
        raise ValueError("Missing actual supported rural columns")
    if construction:
        chunk=rural.get("chunk")
        if (rural.get("outside_city_and_infrastructure") is not True or not isinstance(chunk,list) or len(chunk)!=2
                or any(type(v) is not int or abs(v)>125000 for v in chunk)):
            raise ValueError("Native countryside must be outside existing city/infrastructure reservations")
        if any([p.get("x",0)//16,p.get("z",0)//16]!=chunk for p in rural["samples"]):
            raise ValueError("Native countryside sample does not belong to its actual FULL chunk")
    for sample in rural["samples"]:
        if (any(type(sample.get(key)) is not int for key in ("x", "y", "z"))
                or not -64 <= sample["y"] <= 320 or not isinstance(sample.get("block"), str)
                or ":" not in sample["block"] or type(sample.get("dry_support")) is not bool):
            raise ValueError("Invalid actual geographic column observation")
    if sum(sample["dry_support"] for sample in rural["samples"]) != rural["supported_columns"]:
        raise ValueError("Actual rural column observations disagree with supported count")
    if construction:
        natural=rural.get("natural_columns")
        if (type(natural) is not int or not 8<=natural<=rural['supported_columns']
                or any(type(sample.get('natural_support')) is not bool or sample['natural_support'] and not sample['dry_support'] for sample in rural['samples'])
                or sum(sample['natural_support'] for sample in rural['samples'])!=natural):
            raise ValueError('Native countryside lacks actual dry natural-soil coverage')
        cover=rural.get('native_cover_samples')
        if (not isinstance(cover,list) or len(cover)!=4 or any(type(v) is not int or not 0<=v<=100 for v in cover)
                or cover[0] not in (10,20,30,40,100) or sum(v in (10,20,30,40,100) for v in cover)<3):
            raise ValueError('Native countryside lacks its actual original public land-cover observations')


def verify_creation(result):
    checks = result.get("checks", [])
    applied = [x for x in checks if x.get("step") == "applied actual native creation controls"]
    saved = [x for x in checks if x.get("step") == "native creation handoff reached saved authoritative owners"]
    if len(applied) != 1 or len(saved) != 1:
        raise ValueError("Missing/duplicate actual country creation Apply or saved handoff")
    a, s = applied[0], saved[0]
    if (a.get("preset") != "huntersgates:modern_civilization" or a.get("countries") != 4
            or a.get("physical_cities") is not True or a.get("city_toggle_editable") is not False
            or s.get("countries") != 4 or s.get("size") != 4096 or s.get("regional_cities") != 3
            or s.get("infrastructure") is not True or s.get("settlement_layout") != "CITIES"
            or s.get("capital_radius") != 512 or s.get("regional_radius") != 320):
        raise ValueError("Selected native creation settings disagree with the saved authoritative world")
    roofs=[x for x in checks if x.get("step")=="observed native skyline camera clearance"]
    if len(roofs)!=1:
        raise ValueError("Missing/duplicate actual FULL-chunk skyline roof survey")
    roof=roofs[0]
    if (roof.get("policy")!='oblique_roof_street_fit_v1' or roof.get("all_roof_columns_full") is not True
            or type(roof.get("roof_columns")) is not int or roof['roof_columns']!=25
            or any(type(roof.get(k)) is not int or not -64<roof[k]<320 for k in ['camera_column_roof_y','max_observed_city_roof_y'])
            or roof['max_observed_city_roof_y']<roof['camera_column_roof_y']
            or any(type(roof.get(k)) not in (int,float) or not math.isfinite(roof[k]) for k in ['pavement_y','camera_y','camera_eye_y','look_y','center_distance'])
            or not roof['camera_column_roof_y']+16<=roof['camera_y']<=312
            or not 24<=roof['camera_y']-roof['pavement_y']<=96
            or not .5<=roof['camera_eye_y']-roof['camera_y']<=3
            or not roof['pavement_y']<=roof['look_y']<=roof['max_observed_city_roof_y']
            or not 64<=roof['center_distance']<=144):
        raise ValueError("Native skyline camera must clear its actual column and show street-level context")
    aim=math.atan2(roof['look_y']-roof['camera_eye_y'],roof['center_distance'])
    for height in [roof['pavement_y'],roof['max_observed_city_roof_y']]:
        if abs(math.atan2(height-roof['camera_eye_y'],roof['center_distance'])-aim)>math.radians(32)+1e-6:
            raise ValueError('Native skyline framing cannot fit both original pavement and observed rooftops')



def verify_native_city_frame(frame):
    if frame["name"] == "creation-settings":
        return
    distance = frame.get("native_view_distance")
    required = frame.get("required_view_chunk_count")
    loaded = frame.get("loaded_view_chunk_count")
    if (frame.get("readiness_sample") != "after_level_before_framebuffer_readback"
            or frame.get("native_render_complete") is not True
            or type(frame.get("rendered_sections")) is not int or frame["rendered_sections"] < 1
            or type(distance) is not int or not 10 <= distance <= 32
            or type(required) is not int or not (2 * (distance // 2) + 1) ** 2 <= required <= (2 * distance + 3) ** 2 + 9
            or type(loaded) is not int or loaded != required):
        raise ValueError("Native city frame lacks its completed full visible chunk view")


def verify(root, source=None, seed=None, terrain=None, architecture=False, civilization=False, furnishings=False, market_frontage=False, market_walk=False,market_walk_route=None):
    if market_walk_route is not None and not market_walk:
        raise ValueError("An expected market route requires the explicit three-shop walking contract")
    root=Path(root).resolve()
    result=json.loads((root/"result.json").read_text(encoding="utf-8"))
    if result.get("diagnostic_reopen") is True:
        raise ValueError("Existing-world diagnostic cannot count as a fresh full preview")
    if result.get("schema")!=2:
        raise ValueError("Preview schema lacks actual provider rejoin proof")
    if result.get("status")!="PREVIEW_COMPLETE":
        raise ValueError("Generator preview did not complete: "+str(result.get("error",result.get("phase"))))
    if source is not None and result.get("source")!=source:
        raise ValueError("Preview source does not match requested commit")
    if seed is not None and result.get("seed")!=seed:
        raise ValueError("Preview seed does not match requested seed")
    names=required_frame_names(result)
    if civilization and result.get("civilization_mode") != "native_construction_2":
        raise ValueError("Native construction was not loaded")
    if result.get("civilization_mode") == "native_construction_2":
        verify_creation(result)
    if terrain is not None and result.get("terrain_mode", "vanilla") != terrain:
        raise ValueError("Native terrain mode does not match requested preview")
    if result.get("terrain_mode") == "tellus":
        verify_terrain(result)
    frames=result.get("frames",[])
    if len(frames)!=len(names) or {f["name"] for f in frames}!=names:
        raise ValueError("Missing/duplicate required native preview frames")
    hashes=set()
    for frame in frames:
        path=(root/frame["file"]).resolve()
        if path.parent!=root or path.suffix!=".png":
            raise ValueError("Preview frame escapes evidence directory")
        if path.is_symlink() or not 100 <= path.stat().st_size <= 32_000_000:
            raise ValueError("Missing, oversized or nonregular native framebuffer")
        data=path.read_bytes()
        if result.get("civilization_mode") == "native_construction_2":
            verify_native_city_frame(frame)
        if not data.startswith(b"\x89PNG\r\n\x1a\n") or hashlib.sha256(data).hexdigest()!=frame["sha256"]:
            raise ValueError("Preview frame changed or is not a PNG")
        width,height,actual_colors=png_measurements(data)
        if actual_colors<40 or frame.get("colors",0)<40:
            raise ValueError("Preview scene lacks framebuffer detail")
        hashes.add(frame["sha256"])
    if len(hashes)!=len(names):
        raise ValueError("Repeated frame substituted for different scenes")
    mode=result.get("architecture_mode","legacy")
    if mode not in ("legacy","original_3","native_furnishings_1"):
        raise ValueError("Unknown native architecture mode")
    if furnishings != (mode=="native_furnishings_1"):
        raise ValueError("Native furnishings must use their explicit separate preview contract")
    if mode=="native_furnishings_1":
        verify_native_furnishings(result)
    if architecture and mode not in ("original_3","native_furnishings_1"):
        raise ValueError("Original architecture was not loaded")
    if market_frontage:verify_market_frontage_identity(result)
    if market_walk:
        if not market_frontage:raise ValueError("Three-shop walking requires the explicit new frontage identity")
        verify_market_frontage_walk(result,expected_route=market_walk_route)
    if mode=="original_3":
        observations=[x for x in result.get("checks",[]) if x.get("step")=="observed original HG architecture"]
        if len(observations)!=1:
            raise ValueError("Missing/duplicate original native architecture observation")
        observed=observations[0]
        bounds=verify_residence_bounds(result,observed.get("schematic"))
        verify_residence_facade(result,observed.get("schematic"),bounds)
        if observed.get("schematic")=="hg_market_lane_homes_01":verify_market_shop_views(result,bounds)
        requested=result.get("requested_architecture_building","")
        if requested:
            origins=[x for x in result.get("checks",[]) if x.get("step")=="focused original native architecture origin"]
            if len(origins)!=1 or origins[0].get("requested")!=requested or origins[0].get("actual")!=requested or origins[0].get("native_type")!="ClipboardLot" or origins[0].get("max_blocks")!=4096 or origins[0].get("budget_ms")!=120000:
                raise ValueError("Missing exact named native lot within the original discovery envelope")
            for field in ("center","search_origin"):
                if not isinstance(origins[0].get(field),list) or len(origins[0][field])!=3 or any(type(v) is not int for v in origins[0][field]):
                    raise ValueError("Invalid named native architecture discovery position")
            if any(abs(origins[0]["center"][axis]-origins[0]["search_origin"][axis])>4112 for axis in (0,2)):
                raise ValueError("Named native architecture exceeds the original discovery envelope")
        if (observed.get("schematic") not in ("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01")
                or ("adapter-6-architecture-3" if market_frontage else "adapter-5-architecture-3") not in observed.get("provider","")
                or result.get("requested_architecture_building","") not in ("",observed.get("schematic"))
                or type(observed.get("blocks",{}).get("minecraft:light_blue_bed")) is not int
                or observed["blocks"]["minecraft:light_blue_bed"]<12):
            raise ValueError("Original architecture preview lacks actual original beds or native identity")
    rooms=[x for x in result.get("checks",[]) if x.get("step")=="observed original residence furniture"]
    if len(rooms)!=1 or not rooms[0].get("blocks"):
        raise ValueError("Missing actual native furniture-block observation")
    if sum(x.get("step")=="same-provider real disk-save and fresh native server rejoin" for x in result.get("checks",[]))!=1:
        raise ValueError("Missing actual provider disk-save and fresh-server rejoin proof")
    return result

def verify_native_furnishings(result):
    checks=result.get('checks',[])
    def one(step):
        rows=[x for x in checks if x.get('step')==step]
        if len(rows)!=1:raise ValueError('Missing/duplicate native furniture observation: '+step)
        return rows[0]
    profile=one('observed pinned native furniture preview profile')
    if (profile.get('version')!='3.4.1' or profile.get('binary_sha256')!='819fda8059b210e9de8b9275c8b8e0d931054af5a5ad47771c72d9fd4ab85e88'
            or not isinstance(profile.get('configuration'),str) or len(profile['configuration'])!=64
            or any(c not in '0123456789abcdef' for c in profile['configuration'])):raise ValueError('Wrong native furniture binary or binding')
    pools=profile.get('pools')
    if not isinstance(pools,dict) or len(pools)<8 or any(not k.startswith('cityworld:furniture/') or type(v) is not int or v<=0 for k,v in pools.items()):raise ValueError('Missing actual resolved native furniture pools')
    if result.get('requested_architecture_building',''):raise ValueError('Original schematic cannot substitute for a native furnished house')
    before=one('observed native furniture interior');after=one('observed reopened native furniture interior')
    for row in [before,after]:
        chunk=row.get('chunk');blocks=row.get('blocks');point=row.get('visible_furniture')
        if (row.get('native_type')!='HouseLot' or not isinstance(chunk,list) or len(chunk)!=2 or any(type(v) is not int for v in chunk)
                or not isinstance(blocks,dict) or len(blocks)<3 or any(not k.startswith('mcwfurnitures:') or type(v) is not int or v<=0 for k,v in blocks.items())
                or not isinstance(point,list) or len(point)!=3 or any(type(v) is not int for v in point) or [point[0]//16,point[2]//16]!=chunk
                or not -64<=point[1]<=319 or row.get('visible_block') not in blocks):raise ValueError('No actual multi-furnished native house or visible furniture contact')
        camera=row.get('camera_foot')
        if (not isinstance(camera,list) or len(camera)!=3 or any(type(v) not in (int,float) or not math.isfinite(v) for v in camera)
                or not 4<=sum((point[i]+.5-camera[i]-(1.62 if i==1 else 0))**2 for i in range(3))<=49):raise ValueError('Invalid actual native furniture camera')
    for key in ['chunk','blocks','native_type']:
        if before[key]!=after[key]:raise ValueError('Native furniture changed across actual reopen')
    bounds=verify_residence_bounds(result,'');verify_residence_facade(result,'',bounds)
    if bounds['footprint_chunks']!=[before['chunk']]:raise ValueError('Native furniture census is not the observed native house footprint')
    frames=[x for x in result.get('frames',[]) if x.get('name')=='residential-interior']
    if len(frames)!=1 or not isinstance(frames[0].get('player_position'),list) or len(frames[0]['player_position'])!=3 or sum((a-b)**2 for a,b in zip(frames[0]['player_position'],before['camera_foot']))>.25:raise ValueError('Actual interior frame is not at the observed native furniture view')
    frame=frames[0];views=frame.get('native_furniture_views');camera=frame.get('camera_position')
    if (not isinstance(views,list) or len(views)<3 or views!=before.get('visible_items')
            or len({x.get('block') for x in views if isinstance(x,dict)})<3
            or not isinstance(camera,list) or len(camera)!=3 or any(type(v) not in (int,float) or not math.isfinite(v) for v in camera)
            or any(type(frame.get(k)) not in (int,float) or not math.isfinite(frame[k]) for k in ['native_camera_yaw','native_camera_pitch','native_fov'])
            or abs(frame['native_camera_pitch'])>25 or not 60<=frame['native_fov']<=110):raise ValueError('Missing actual wide client view of three native furniture types')
    if abs(camera[0]-before['camera_foot'][0])>.1 or abs(camera[2]-before['camera_foot'][2])>.1 or not .5<=camera[1]-before['camera_foot'][1]<=3:raise ValueError('Native camera is not at the observed furniture viewpoint')
    yaw,pitch=math.radians(frame['native_camera_yaw']),math.radians(frame['native_camera_pitch'])
    direction=(-math.sin(yaw)*math.cos(pitch),-math.sin(pitch),math.cos(yaw)*math.cos(pitch));seen=set()
    for row in views:
        position=row.get('position') if isinstance(row,dict) else None
        if (not isinstance(position,list) or len(position)!=3 or any(type(v) is not int for v in position)
                or tuple(position) in seen or [position[0]//16,position[2]//16]!=before['chunk']
                or row.get('block') not in before['blocks']):raise ValueError('Native client cannot substitute other, repeated or vanilla furniture')
        contact=row.get('contact')
        if (not isinstance(contact,list) or len(contact)!=3 or any(type(v) not in (int,float) or not math.isfinite(v) for v in contact)
                or any(not position[i]-1<=contact[i]<=position[i]+(3 if i==1 else 2) for i in range(3))):raise ValueError('Missing bounded native collision-shape contact')
        seen.add(tuple(position));delta=[contact[i]-camera[i] for i in range(3)];distance=math.sqrt(sum(v*v for v in delta))
        if not 2<=distance<=7 or sum(delta[i]*direction[i] for i in range(3))/distance<math.cos(math.radians(25))-.001:raise ValueError('Native furniture lies outside the actual rendered view')



def verify_residence_bounds(result, schematic):
    records=[x for x in result.get("checks",[]) if x.get("step")=="observed native residence bounds"]
    if len(records)!=1 or records[0].get("schematic")!=schematic:
        raise ValueError("Missing exact actual residence height observation")
    row=records[0]
    fields=("nominal_street_y","minimum_surface_y","maximum_surface_y","scan_min_y","scan_max_y")
    if any(type(row.get(key)) is not int or not -64<=row[key]<=320 for key in fields):
        raise ValueError("Invalid actual native residence height bounds")
    if (row["minimum_surface_y"]>row["maximum_surface_y"] or row["scan_min_y"]>min(row["nominal_street_y"]+1,row["minimum_surface_y"])
            or row["scan_max_y"]<max(row["maximum_surface_y"],row["nominal_street_y"]+14)
            or row["scan_max_y"]<row["scan_min_y"]):
        raise ValueError("Native residence census omits its actual full height")
    chunks=row.get("full_footprint_chunks")
    if type(chunks) is not int or not 1<=chunks<=9 or type(row.get("footprint_columns")) is not int or row["footprint_columns"]!=chunks*256:
        raise ValueError("Missing bounded actual FULL residence footprint")
    coords=row.get("footprint_chunks")
    if (not isinstance(coords,list) or len(coords)!=chunks or any(not isinstance(at,list) or len(at)!=2 or any(type(v) is not int for v in at) for at in coords)
            or len({tuple(at) for at in coords})!=chunks or any(max(at[axis] for at in coords)-min(at[axis] for at in coords)>2 for axis in (0,1))):
        raise ValueError("Missing exact bounded residence chunk coordinates")
    return row


def verify_residence_facade(result, schematic, bounds):
    rows=[x for x in result.get("checks",[]) if x.get("step")=="observed native residential facade"]
    if len(rows)!=1 or rows[0].get("schematic")!=schematic:
        raise ValueError("Missing actual native facade contact")
    row=rows[0];hit=row.get("native_hit")
    if (not isinstance(hit,list) or len(hit)!=3 or any(type(v) is not int for v in hit) or [hit[0]//16,hit[2]//16] not in bounds["footprint_chunks"]
            or not bounds["minimum_surface_y"]<=hit[1]<=bounds["maximum_surface_y"]):
        raise ValueError("Native facade contact is outside the observed building")
    block=row.get("hit_block","")
    if not isinstance(block,str) or ":" not in block or block.endswith(("_leaves","_log","_wood")):
        raise ValueError("Unrelated foreground cannot substitute for the native facade")
    for field in ("camera_foot","look"):
        values=row.get(field)
        if not isinstance(values,list) or len(values)!=3 or any(type(v) not in (int,float) or not math.isfinite(v) for v in values):
            raise ValueError("Invalid actual facade view position")
    frames=[x for x in result.get("frames",[]) if x.get("name")=="residential-street"]
    if len(frames)!=1 or not isinstance(frames[0].get("player_position"),list) or len(frames[0]["player_position"])!=3 or sum((a-b)**2 for a,b in zip(frames[0]["player_position"],row["camera_foot"]))>.25:
        raise ValueError("Facade observation is not the actual street-frame camera")


def verify_primary_market_storefront(result,bounds):
    """Require three native front contacts at the actual captured camera; no image synthesis."""
    rows=[x for x in result.get("checks",[]) if x.get("step")=="observed native primary storefronts"]
    frames=[x for x in result.get("frames",[]) if x.get("name")=="residential-street"]
    if len(rows)!=1 or len(frames)!=1:
        raise ValueError("Missing/duplicate actual primary storefront observation or frame")
    row,frame=rows[0],frames[0]
    if row.get("policy")!="native_three_awnings_v2" or row.get("schematic")!="hg_market_lane_homes_01":
        raise ValueError("Unrecognized native primary storefront policy or building")
    def point(value,integer=False):
        if (not isinstance(value,list) or len(value)!=3
                or any(type(v) not in ((int,) if integer else (int,float)) or not math.isfinite(v) for v in value)):
            raise ValueError("Invalid actual storefront coordinate")
        return tuple(value)
    foot=point(row.get("camera_foot"));look=point(row.get("look"));actual=point(frame.get("player_position"));eye=point(frame.get("camera_position"))
    if (sum((a-b)**2 for a,b in zip(foot,actual))>.25
            or sum((eye[i]-actual[i])**2 for i in (0,2))>.01 or not .5<=eye[1]-actual[1]<=3):
        raise ValueError("Primary storefront proof is not from the actual captured camera")
    facades=[x for x in result.get("checks",[]) if x.get("step")=="observed native residential facade"]
    if len(facades)!=1 or point(facades[0].get("camera_foot"))!=foot or point(facades[0].get("look"))!=look:
        raise ValueError("Primary storefront and real facade camera disagree")
    cells={tuple(at) for at in bounds["footprint_chunks"]}
    def in_building(at):return (math.floor(at[0])//16,math.floor(at[2])//16) in cells and bounds["minimum_surface_y"]<=at[1]<=bounds["maximum_surface_y"]+1
    fronts=row.get("fronts")
    wanted={"minecraft:green_terracotta","minecraft:blue_terracotta","minecraft:red_terracotta"}
    if not isinstance(fronts,list) or len(fronts)!=3 or any(not isinstance(x,dict) for x in fronts) or {x.get("block") for x in fronts}!=wanted:
        raise ValueError("All three different actual shop fronts are required")
    forward=[look[i]-eye[i] for i in range(3)];length=math.sqrt(sum(v*v for v in forward))
    if length<=0:raise ValueError("Invalid native storefront look vector")
    doors=set();facings=set();directions={"north":(0,-1),"south":(0,1),"east":(1,0),"west":(-1,0)}
    for front in fronts:
        hit=point(front.get("native_hit"),True);target=point(front.get("target_contact"));door=point(front.get("door"),True)
        if front.get("native_hit_block")!=front["block"] or not all(in_building(at) for at in [hit,target,door]):
            raise ValueError("A foreground or another building cannot supply a native shop front")
        if type(front.get("awning_block_count")) is not int or not 1<=front["awning_block_count"]<=128:
            raise ValueError("Unbounded or missing actual native awning")
        facing=front.get("facing")
        if facing not in directions or door in doors or not bounds["minimum_surface_y"]<=door[1]<=bounds["minimum_surface_y"]+2:
            raise ValueError("Separate actual ground-floor shop doors are required")
        dx,dz=directions[facing]
        normal=(foot[0]-door[0]-.5)*dx+(foot[2]-door[2]-.5)*dz
        distance=math.hypot(foot[0]-door[0]-.5,foot[2]-door[2]-.5)
        if normal<=4 or distance<=0 or normal/distance<math.cos(math.radians(60))-1e-8:
            raise ValueError("Rear or glancing views cannot substitute for clear primary storefronts")
        vector=[target[i]-eye[i] for i in range(3)];norm=math.sqrt(sum(v*v for v in vector))
        if norm<=0 or sum(a*b for a,b in zip(vector,forward))/(norm*length)<math.cos(math.radians(40))-1e-8:
            raise ValueError("A required shop front lies outside the captured native view")
        doors.add(door);facings.add(facing)
    if len(facings)!=1:raise ValueError("Native primary shop doors disagree about their frontage")


def verify_market_shop_views(result,bounds):
    """Three separate genuine forecourt views, additional to all original city scenes."""
    policy="native_three_close_fronts_v3"
    if result.get("market_front_mode")!=policy:raise ValueError("The three actual storefront close views are required")
    rows=[x for x in result.get("checks",[]) if x.get("step")=="observed native individual storefront"]
    wanted={"market-shop-"+color:"minecraft:"+color+"_terracotta" for color in ("blue","green","red")}
    if len(rows)!=3 or {x.get("frame_name") for x in rows}!=set(wanted):raise ValueError("Missing/duplicate individual native shop views")
    cells={tuple(at) for at in bounds["footprint_chunks"]};directions={"north":(0,-1),"south":(0,1),"east":(1,0),"west":(-1,0)};doors=set()
    def point(value,integer=False):
        if not isinstance(value,list) or len(value)!=3 or any(type(v) not in ((int,) if integer else (int,float)) or not math.isfinite(v) for v in value):raise ValueError("Invalid native close-view coordinate")
        return tuple(value)
    def inside(at):return (math.floor(at[0])//16,math.floor(at[2])//16) in cells
    for row in rows:
        name=row["frame_name"];frames=[x for x in result.get("frames",[]) if x.get("name")==name]
        if len(frames)!=1 or row.get("policy")!=policy or row.get("schematic")!="hg_market_lane_homes_01" or row.get("block")!=wanted[name] or row.get("native_hit_block")!=wanted[name]:raise ValueError("Each real shop must have its own correctly attributed native image")
        frame=frames[0];foot=point(row.get("camera_foot"));actual=point(frame.get("player_position"));eye=point(frame.get("camera_position"));look=point(row.get("look"));door=point(row.get("door"),True);hit=point(row.get("native_hit"),True);door_hit=point(row.get("native_door_hit"),True)
        if (not all(inside(at) for at in [foot,door,hit]) or not bounds["minimum_surface_y"]-1<=foot[1]<=bounds["minimum_surface_y"]+1
                or not bounds["minimum_surface_y"]<=door[1]<=bounds["minimum_surface_y"]+2 or door in doors
                or row.get("native_door_block")!="minecraft:birch_door" or door_hit!=door):raise ValueError("The actual distinct shop door and authored forecourt must be observed")
        if (row.get("camera_surface")!="actual_original_paved_forecourt" or row.get("native_support") not in {"minecraft:smooth_stone","minecraft:polished_andesite"}
                or row.get("native_sky_visible") is not True or row.get("native_body_collision_free") is not True):raise ValueError("A fabricated, indoor or unsupported close camera cannot pass")
        if sum((a-b)**2 for a,b in zip(foot,actual))>.25 or sum((eye[i]-actual[i])**2 for i in (0,2))>.01 or not .5<=eye[1]-actual[1]<=3:raise ValueError("Close-view evidence is not from the captured native camera")
        facing=row.get("facing");dx,dz=directions.get(facing,(0,0));distance=math.hypot(foot[0]-door[0]-.5,foot[2]-door[2]-.5)
        if facing not in directions or not 2.5<=distance<=8 or ((foot[0]-door[0]-.5)*dx+(foot[2]-door[2]-.5)*dz)/distance<math.cos(math.radians(45))-1e-8:raise ValueError("A rear, distant or glancing camera cannot certify a clear close storefront")
        if type(row.get("awning_block_count")) is not int or not 1<=row["awning_block_count"]<=128:raise ValueError("Missing actual bounded native awning")
        forward=[look[i]-eye[i] for i in range(3)];length=math.sqrt(sum(v*v for v in forward))
        if length<=0:raise ValueError("Invalid native close-view direction")
        expected_yaw=math.degrees(math.atan2(-forward[0],forward[2]));expected_pitch=-math.degrees(math.atan2(forward[1],math.hypot(forward[0],forward[2])))
        if (any(type(frame.get(k)) not in (int,float) or not math.isfinite(frame[k]) for k in ["yaw","pitch"])
                or abs((frame["yaw"]-expected_yaw+180)%360-180)>2 or abs(frame["pitch"]-expected_pitch)>2):raise ValueError("Native close image does not face its observed real shop")
        target=point(row.get("awning_target_block"),True);awning=point(row.get("awning_contact"));door_contact=point(row.get("door_contact"));box=row.get("native_door_box")
        if not inside(target) or awning!=tuple(v+.5 for v in target):raise ValueError("The awning ray must end at its actual native target block")
        if (not isinstance(box,list) or len(box)!=6 or any(type(v) not in (int,float) or not math.isfinite(v) for v in box)
                or any(not door[i]<=box[i]<box[i+3]<=door[i]+1 for i in range(3))
                or any(abs(door_contact[i]-(box[i]+box[i+3])/2)>1e-7 for i in range(3))):raise ValueError("The door ray must end on its actual bounded native collision surface")
        for field in ["awning_contact","door_contact"]:
            contact=point(row.get(field));vector=[contact[i]-eye[i] for i in range(3)];norm=math.sqrt(sum(v*v for v in vector))
            if (not inside(contact) or not bounds["minimum_surface_y"]<=contact[1]<=bounds["maximum_surface_y"]+1 or norm<=0
                    or sum(a*b for a,b in zip(vector,forward))/(norm*length)<math.cos(math.radians(40))-1e-8):raise ValueError("Both actual door and awning must lie within the native close frame")
        doors.add(door)


def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("evidence",type=Path);p.add_argument("--source");p.add_argument("--seed",type=int);p.add_argument("--terrain",choices=["vanilla","tellus"]);p.add_argument("--architecture",action="store_true");p.add_argument("--civilization",action="store_true");p.add_argument("--furnishings",action="store_true");p.add_argument("--market-frontage",action="store_true");p.add_argument("--market-walk",action="store_true");p.add_argument("--market-walk-route",choices=[DIRECT_ROUTE,OPENING_ROUTE]);a=p.parse_args()
    result=verify(a.evidence,a.source,a.seed,a.terrain,a.architecture,a.civilization,a.furnishings,a.market_frontage,a.market_walk,a.market_walk_route)
    print("Verified generator PREVIEW ONLY:",len(result["frames"]),"native frames; final integration/visual acceptance still separate")
if __name__=="__main__":main()
