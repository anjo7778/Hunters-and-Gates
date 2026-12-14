"""Verify physical native construction evidence; this is not transport or full-city acceptance."""
from pathlib import Path
import argparse,hashlib,json,re,math
from uuid import UUID
OWNERS={'huntersgates_countries','huntersgates_physical_cities','huntersgates_city_provider','huntersgates_modern_world','huntersgates_infrastructure','huntersgates_road_network','huntersgates_road_construction','huntersgates_rail_infrastructure','huntersgates_waterway_survey'}
def verify(result:Path,world:Path,source:str,reopen=False,original:Path|None=None,traffic=False,corners=False):
    data=json.loads(result.read_text(encoding='utf-8'))
    geographic = data.get('schema') == 4
    if (type(data.get('schema')) is not int or data['schema'] not in (2,3,4)
            or data.get('geographic_candidate', False) is not geographic
            or data.get('status')!='passed' or data.get('source')!=source):raise ValueError('Missing, failed or stale native construction evidence')
    if data.get('mode','fresh')!=('reopen' if reopen else 'fresh'):raise ValueError('Wrong native persistence mode')
    if data.get('native_version')!='7.3.1+hg.civilization.2' or data.get('native_stop_completed') is not True:raise ValueError('Wrong native source or no successful native shutdown')
    if type(data.get('elapsed_ms')) is not int or not 0<data['elapsed_ms']<=1_200_000:raise ValueError('Missing bounded real elapsed time')
    if not (world/'level.dat').is_file():raise ValueError('No actual saved world')
    saved=data.get('saved_owner_sha256',{})
    if not {n+'.dat' for n in OWNERS}.issubset(saved):raise ValueError('A required original saved owner is missing')
    for name,sha in saved.items():
        if not re.fullmatch(r'huntersgates_[a-z_]+\.dat',name):raise ValueError('Invalid saved owner path')
        if hashlib.sha256((world/'data'/name).read_bytes()).hexdigest()!=sha:raise ValueError('Actual owner bytes differ from final native save')
    expected={'existing_owners_and_final_native_grades_active','facility_is_not_ready_from_metadata','actual_original_hospital_constructed_and_ready','original_native_water_columns_retained','native_fleet_assignments_reject_disconnected_country_hubs','actual_native_roads_surface_constructed'}
    if data['schema']==3:expected.add('original_native_deferred_terrain_completed_and_owned_blocks_preserved')
    if geographic:
        expected.update(_GEOGRAPHIC_NAMES)
        if data.get("traffic_mode") is not traffic or data.get("mode") != ("reopen" if reopen else "fresh"):
            raise ValueError("Geographic construction mode mismatch")
    if corners and not traffic:raise ValueError('Corner proof requires explicit traffic mode')
    if type(data.get('traffic_corners',False)) is not bool or data.get('traffic_corners',False)!=corners:raise ValueError('Wrong explicit native handling profile')
    if traffic:
        if data.get('traffic_mode') is not True:raise ValueError('Missing explicit generated-road traffic mode')
        expected.add('actual_native_bus_and_same_npc_traverse_generated_road')
    before_name='facility_ready_from_actual_previous_construction' if reopen else 'facility_is_not_ready_from_metadata'
    if reopen:
        expected.remove('facility_is_not_ready_from_metadata');expected.add(before_name);expected.add('real_reopen_restores_frozen_city_construction')
    checks=data.get('checks',[])
    if len(checks)!=len(expected) or {x.get('name') for x in checks}!=expected:raise ValueError('Missing or duplicate physical construction checks')
    water=next(x for x in checks if x['name']=='original_native_water_columns_retained')
    if water.get('height')!=384 or water.get('matching_blocks')!=384 or type(water.get('waterway_probes')) is not int or not 0<=water['waterway_probes']<=32768 or type(water.get('accepted_connections')) is not int or not 0<=water['accepted_connections']<=576 or not re.fullmatch('[0-9a-f]{64}',water.get('waterway_fingerprint','')):raise ValueError('Missing actual original native block-column proof')
    values={x['name']:x for x in checks};active=values['existing_owners_and_final_native_grades_active'];before=values[before_name];built=values['actual_original_hospital_constructed_and_ready']
    road=values['actual_native_roads_surface_constructed'];sample=road.get('sample')
    if (road.get('block')!='roads:asphalt' or type(road.get('layers')) is not int or road['layers']!=16
            or road.get('head_clear') is not True or road.get('policy')!='roads_2_0_layered_half_steps_v1'
            or not isinstance(sample,list) or len(sample)!=3 or any(type(n) is not int for n in sample)
            or abs(sample[0])>2_000_000 or abs(sample[2])>2_000_000 or not -64<=sample[1]<=319):raise ValueError('Missing actual full-layer native Roads block or driving clearance')
    if any(type(active.get(k)) is not int or active[k]<=0 for k in ['city_sites','admitted','facilities']) or not active['admitted']<=active['city_sites']<=288:raise ValueError('No actual finite original city/facility plan')
    for key in ['roads','rail','infrastructure']:
        if not re.fullmatch('[0-9a-f]{64}',active.get(key,'')):raise ValueError('Missing original physical plan identity')
    if not before.get('facility') or before['facility']!=built.get('facility') or type(before.get('required_chunks')) is not int or not 1<=before['required_chunks']<=100 or built.get('full_chunks')!=before['required_chunks']:raise ValueError('Actual completion does not match the originally unbuilt facility')
    if any(type(built.get(k)) is not int or built[k]<2 for k in ['beds','doors','rooms']) or not re.fullmatch('[0-9a-f]{64}',built.get('block_sha256','')):raise ValueError('Missing furnished physical hospital observation')
    if geographic:
        _geographic_checks(data, values, active, world)
    if traffic:_traffic(values['actual_native_bus_and_same_npc_traverse_generated_road'],active,corners)
    if data['schema']==3:
        _terrain(values['original_native_deferred_terrain_completed_and_owned_blocks_preserved'],world,reopen,road,before)
    if reopen:
        if original is None:raise ValueError('Reopen needs the immutable original successful fresh result')
        original_bytes=original.read_bytes();earlier=json.loads(original_bytes.decode('utf-8'))
        if data.get('previous_result_sha256')!=hashlib.sha256(original_bytes).hexdigest():raise ValueError('Reopen is not bound to the original result bytes')
        if earlier.get('source')!=source or earlier.get('status')!='passed' or earlier.get('native_stop_completed') is not True or earlier.get('mode')!='fresh':raise ValueError('Missing source-matched original fresh proof')
        old={x['name']:x for x in earlier.get('checks',[])}
        if geographic:
            fresh_names = expected - {before_name, "real_reopen_restores_frozen_city_construction"}
            fresh_names.add("facility_is_not_ready_from_metadata")
            if (earlier.get("geographic_candidate") is not True or earlier.get("traffic_mode") is not traffic
                    or earlier.get("provider_configuration_hash") != data["provider_configuration_hash"]
                    or set(old) != fresh_names or len(old) != len(earlier["checks"])
                    or type(earlier.get("elapsed_ms")) is not int or not 0 < earlier["elapsed_ms"] <= 1_200_000):
                raise ValueError("Incomplete or mismatched original geographic construction")
            for name in (*_GEOGRAPHIC_NAMES, "original_native_water_columns_retained"):
                _geographic_unchanged(old[name], values[name])
        if traffic:
            if earlier.get('traffic_mode') is not True or bool(earlier.get('traffic_corners',False))!=corners:raise ValueError('Original fresh world lacks the same explicit generated-road traffic profile')
            first=old.get('actual_native_bus_and_same_npc_traverse_generated_road',{});current=values['actual_native_bus_and_same_npc_traverse_generated_road']
            retired=[first.get('vehicle_uuid'),first.get('passenger_uuid'),*first.get('hitbox_uuids',[])]
            if current.get('previous_source_body_uuids')!=retired:raise ValueError('Reopen did not check the actual previously retired source bodies')
            if set(retired)&{current.get('vehicle_uuid'),current.get('passenger_uuid'),*current.get('hitbox_uuids',[])}:raise ValueError('Reopen cannot reuse a retired source body')
            for field in ['road_plan','route','references','course_end','native_chunks','pavement_sha256']+(['corner_points','native_marking_plan','native_marking_columns'] if corners else []):
                if first.get(field)!=current.get(field):raise ValueError('Generated native course changed across actual reopen: '+field)
        if old.get('existing_owners_and_final_native_grades_active')!=active or old.get('actual_original_hospital_constructed_and_ready')!=built or old.get('actual_native_roads_surface_constructed')!=road:raise ValueError('Actual construction or physical blocks changed across reopen')
        if data['schema']!=earlier.get('schema'):raise ValueError('Native proof profile changed across reopen')
        if data['schema']==3:
            terrain=values['original_native_deferred_terrain_completed_and_owned_blocks_preserved'];old_terrain=old.get(terrain['name'],{})
            if any(terrain.get(k)!=old_terrain.get(k) for k in ['chunk','road_chunk','samples','support_blocks','support_sha256','reference_sha256','policy','profile']):raise ValueError('Actual native reference terrain changed across reopen')
        restored=values['real_reopen_restores_frozen_city_construction']
        if restored.get('resurveyed_city_terrain') is not False or restored.get('same_facility')!=built['facility']:raise ValueError('Missing original saved readiness/no-resurvey observation')
    return data


_GEOGRAPHIC_NAMES = (
    "validated_offline_geographic_country_and_city_footprints",
    "validated_complete_original_native_coastal_water_admission",
    "actual_original_native_core_and_apron_shaping",
    "actual_complete_original_cityworld_building_constructed",
    "actual_original_rail_road_crossing_constructed",
)


def _geographic_captures(world, grade, source):
    # Reopen keeps the original fresh NOISE captures. Normal FULL chunk reads
    # must not manufacture a second generation call for an already built city.
    path = world.parent / "native-geographic-shaping-fresh-diagnostic.json"
    if not path.is_file() or path.stat().st_size > 512 * 1024:
        raise ValueError("Missing bounded original physical shaping capture")
    raw = json.loads(path.read_bytes())
    if (not isinstance(raw, dict) or raw.get("source") != source or raw.get("reopen") is not False
            or raw.get("scope") != "PASSIVE_FOUR_CHUNK_DIAGNOSTIC_ONLY_NO_ADMISSION"
            or not isinstance(raw.get("captures"), list) or len(raw["captures"]) != 4):
        raise ValueError("Wrong source or phase for physical shaping captures")
    for sample, saved in zip(raw["captures"], grade["chunks"]):
        expected = {key: saved[key] for key in ("country", "city", "zone", "grade")}
        expected.update(zip(("x", "z"), saved["chunk"]))
        if not isinstance(sample, dict) or sample.get("target") != expected:
            raise ValueError("Physical shaping capture belongs to another chunk")
        capture = sample.get("capture")
        for key, field in (("before", "before"), ("after", "shaped")):
            state = capture.get(key) if isinstance(capture, dict) else None
            if not isinstance(state, dict) or not state.get("status"):
                raise ValueError("Missing physical native shaping phase")
            for layer in ("heightmap", "physicalTop"):
                columns = state.get(layer)
                if columns != saved[field] or any(type(y) is not int for y in columns):
                    raise ValueError(f"Native {key} {layer} differs from original shaping columns")


def _national_reservations(active, policy):
    if len(policy["countries"]) != 1 or active["city_sites"] != 5:
        if "capital_reservations" in active or "shared_spawn" in active:
            raise ValueError("Unexpected national observations in another profile")
        return
    if not any(item["country"] == 0 and item["city"] == 0 for item in policy["admitted_city_footprints"]):
        raise ValueError("No admitted capital")
    kinds = {"HOSPITAL","GOVERNMENT","RAIL_STATION","ASSOCIATION"}
    rows = active.get("capital_reservations")
    spawn = active.get("shared_spawn")
    if not isinstance(rows, dict) or set(rows) != kinds or not isinstance(spawn, list) or len(spawn) != 3:
        raise ValueError("Missing capital reservations or spawn observation")
    if any(not _geographic_integer(n,-2000000,2000000) for n in spawn) or not -64 <= spawn[1] < 320:
        raise ValueError("Spawn observation is outside the world")
    entrances = set()
    for kind, row in rows.items():
        if (not isinstance(row,dict) or row.get("id") != f"f/0/0/{kind.lower()}/0"
                or any(not _geographic_integer(row.get(k),-2000000,2000000) for k in ("x","z"))
                or not _geographic_integer(row.get("ground_y"),-64,319)
                or type(row.get("road_y")) is not int or row["ground_y"] != row["road_y"]):
            raise ValueError("Wrong capital service identity or road threshold")
        entrances.add((row["x"],row["z"]))
    if len(entrances) != len(rows):
        raise ValueError("Duplicate capital service entrance")


def _geographic_checks(data, values, active, world):
    policy, water, grade, building, crossing = (values[name] for name in _GEOGRAPHIC_NAMES)
    _geographic_policy(policy, active, data.get("provider_configuration_hash"))
    _geographic_water(water, active, policy)
    _geographic_grade(grade, world, policy)
    _geographic_captures(world, grade, data["source"])
    _geographic_building(building, world)
    _geographic_building_site(building, policy)
    _national_reservations(active,policy)
    _geographic_crossing(crossing, world, active)
    countries = policy["countries"]
    per_country, residue = divmod(active["city_sites"], len(countries))
    if (residue or not 1 <= per_country <= 9
            or [row["country"] for row in countries] != list(range(len(countries)))
            or any(row["city"] >= per_country for row in policy["admitted_city_footprints"])):
        raise ValueError("Admitted locations disagree with the original planned sites")


_GEOGRAPHIC_BUILDING_CLASSES={"me.daddychurchill.CityWorld.Plats.Urban."+name for name in ("OfficeBuildingLot","StoreBuildingLot","LibraryBuildingLot")}
def _geographic_integer(value,low,high):
    return type(value) is int and low<=value<=high
def _geographic_sha(value):
    return type(value) is str and re.fullmatch("[0-9a-f]{64}",value) is not None
def _geographic_saved_region(world,x,z):
    if not (world/"region"/f"r.{x//32}.{z//32}.mca").is_file():raise ValueError("No actual saved native region for structural observation")
def _geographic_building(record,world):
    if record.get("native_class") not in _GEOGRAPHIC_BUILDING_CLASSES:raise ValueError("Not an admitted original native building class")
    if not _geographic_integer(record.get("country"),0,31) or not _geographic_integer(record.get("city"),0,8) or not _geographic_integer(record.get("ground_y"),0,255):raise ValueError("Missing original native building site/grade")
    chunks=record.get("chunks")
    if not isinstance(chunks,list) or not 1<=len(chunks)<=16 or any(not isinstance(c,list) or len(c)!=2 or any(not _geographic_integer(v,-125000,124999) for v in c) for c in chunks):raise ValueError("Invalid complete original building footprint")
    if len({tuple(c) for c in chunks})!=len(chunks) or chunks!=sorted(chunks,key=lambda c:(c[1],c[0])):raise ValueError("Duplicate or noncanonical native building chunks")
    if record.get("min_y")!=-64 or record.get("max_y_exclusive")!=320 or type(record.get("full_chunks")) is not int or record["full_chunks"]!=len(chunks):raise ValueError("Incomplete original world height/chunk observation")
    total=len(chunks)*256*384
    if type(record.get("inspected_blocks")) is not int or record["inspected_blocks"]!=total:raise ValueError("Not every original building column/block was observed")
    for key,minimum in [("above_ground_structural_blocks",128),("glass_blocks",4),("door_blocks",2)]:
        if not _geographic_integer(record.get(key),minimum,total):raise ValueError("No actual complete native structure/window/entrance observation")
    if not _geographic_sha(record.get("block_sha256")):raise ValueError("Missing actual native building block digest")
    for x,z in chunks:_geographic_saved_region(world,x,z)
def _geographic_crossing(record,world,active):
    point=record.get("road_sample")
    if not isinstance(point,list) or len(point)!=3 or not _geographic_integer(point[0],-2000000,2000000) or not _geographic_integer(point[2],-2000000,2000000) or not _geographic_integer(point[1],-64,300):raise ValueError("Invalid actual crossing sample")
    if not _geographic_integer(record.get("rail_y"),point[1]+12,313):raise ValueError("No separated native elevated track deck")
    for key in ["road_plan","rail_plan"]:
        if not _geographic_sha(record.get(key)) or record[key]!=active["roads" if key=="road_plan" else "rail"]:raise ValueError("Crossing is not owned by the same active native plans")
    for key,value in [("asphalt_layers",16),("driving_clearance",7),("rail_clearance",7)]:
        if type(record.get(key)) is not int or record[key]!=value:raise ValueError("Native crossing paving/clearance is incomplete")
    if record.get("support_pier_in_road") is not False or not _geographic_sha(record.get("block_sha256")):raise ValueError("Actual driving volume contains a pier or lacks its native block digest")
    _geographic_saved_region(world,point[0]//16,point[2]//16)
def _geographic_unchanged(first,current):
    if first!=current:raise ValueError("Actual same-world native structure changed after new-process reopening")

_GEOGRAPHIC_CATALOGUE_SHA='ab3398b47c889282ccce59f498f0a22f1930f2321f425225e5a2218f4cb763f7'

def _geographic_policy(record,active,configuration_hash):
    if record.get('catalogue_sha256')!=_GEOGRAPHIC_CATALOGUE_SHA or type(record.get('catalogue_entries')) is not int or record['catalogue_entries']!=242:
        raise ValueError('Missing exact offline geographic catalogue')
    if record.get('projection') not in ('legacy','mercator') or type(record.get('world_scale')) not in (int,float) or not math.isfinite(record['world_scale']) or not 0<record['world_scale']<=100000:
        raise ValueError('Missing actual original Tellus projection')
    if not _geographic_sha(configuration_hash) or record.get('provider_configuration_hash')!=configuration_hash:
        raise ValueError('Geographic observation belongs to another native provider')
    if not all(_geographic_sha(record.get(k)) for k in ('geometry_sha256','terrain_sha256')):
        raise ValueError('Missing exact original city geometry/terrain identity')
    countries=record.get('countries');footprints=record.get('admitted_city_footprints')
    if not isinstance(countries,list) or not 1<=len(countries)<=32 or any(not isinstance(row,dict) for row in countries):
        raise ValueError('Missing bounded geographic country selection')
    ids=[];codes=[]
    for row in countries:
        if not _geographic_integer(row.get('country'),0,31) or row.get('catalogue_sha256')!=_GEOGRAPHIC_CATALOGUE_SHA or not isinstance(row.get('code'),str) or re.fullmatch('[A-Z0-9]{3}',row['code']) is None:
            raise ValueError('Invalid original saved country reference')
        ids.append(row['country']);codes.append(row['code'])
    if ids!=sorted(set(ids)) or len(set(codes))!=len(codes):raise ValueError('Duplicate/noncanonical geographic countries')
    if not isinstance(footprints,list) or not _geographic_integer(active.get('admitted'),1,288) or len(footprints)!=active['admitted']:
        raise ValueError('Geographic record omits admitted city footprints')
    keys=[]
    for row in footprints:
        if not isinstance(row,dict) or not _geographic_integer(row.get('country'),0,31) or row['country'] not in ids or not _geographic_integer(row.get('city'),0,8):
            raise ValueError('City does not belong to its saved geographic country')
        bounds=row.get('bounds')
        if not isinstance(bounds,list) or len(bounds)!=4 or any(not _geographic_integer(v,-2000000,2000000) for v in bounds):raise ValueError('Invalid whole native city footprint')
        width=bounds[2]-bounds[0]
        if width!=bounds[3]-bounds[1] or not 32<=width<=4096 or width%2:raise ValueError('Invalid finite native city radius')
        keys.append((row['country'],row['city']))
    if keys!=sorted(set(keys)):raise ValueError('Duplicate/noncanonical whole native city footprints')

def _geographic_water(record,active,geography):
    if record.get('scope')!='original_native_raw_water_only' or record.get('physical_ready_claim') is not False or record.get('operational_route_claim') is not False:
        raise ValueError('Raw vessel envelopes cannot claim physical or operational infrastructure')
    if record.get('policy')!='complete_water_footprint_v1' or not _geographic_sha(record.get('infrastructure')) or record['infrastructure']!=active.get('infrastructure'):
        raise ValueError('Raw vessel proof belongs to another infrastructure owner')
    harbors=record.get('harbors');estates=record.get('offshore_estates');rows=record.get('footprints')
    if not _geographic_integer(harbors,1,288) or not _geographic_integer(estates,0,64) or not isinstance(rows,list) or len(rows)!=harbors+estates:
        raise ValueError('Missing positive native harbor coverage or complete vessel envelopes')
    sites={(row['country'],row['city']) for row in geography['admitted_city_footprints']}
    ids=[];categories=[];total=0
    for row in rows:
        if not isinstance(row,dict) or not _geographic_integer(row.get('country'),0,31) or not _geographic_integer(row.get('city'),0,8) or (row['country'],row['city']) not in sites:
            raise ValueError('Waterfront belongs to an unadmitted native city')
        kind=row.get('kind')
        if kind not in ('harbor','offshore_estate'):raise ValueError('Unsupported native vessel category')
        width,depth,minimum,ceiling=(64,32,4,128) if kind=='harbor' else (64,64,5,96)
        facility_kind='port' if kind=='harbor' else 'island_estate'
        if row.get('facility')!=f"f/{row['country']}/{row['city']}/{facility_kind}/0":raise ValueError('Waterfront lacks its exact canonical facility identity')
        bounds=row.get('bounds')
        if not isinstance(bounds,list) or len(bounds)!=4 or any(not _geographic_integer(v,-2000000,2000000) for v in bounds) or bounds[2]-bounds[0]+1!=width or bounds[3]-bounds[1]+1!=depth:
            raise ValueError('The full native vessel footprint was cropped or changed')
        if not _geographic_integer(row.get('water_y'),63,ceiling) or type(row.get('minimum_depth')) is not int or row['minimum_depth']!=minimum or type(row.get('clearance')) is not int or row['clearance']!=7:
            raise ValueError('Native vessel depth or full-body air clearance is incomplete')
        if type(row.get('columns')) is not int or row['columns']!=width*depth or not _geographic_sha(row.get('sha256')):
            raise ValueError('Missing complete original raw native column replay')
        ids.append(row['facility']);categories.append(kind);total+=row['columns']
    if ids!=sorted(set(ids)) or categories.count('harbor')!=harbors or categories.count('offshore_estate')!=estates:
        raise ValueError('Duplicate, noncanonical or miscounted waterfront observations')
    if type(record.get('rechecked_columns')) is not int or record['rechecked_columns']!=total:
        raise ValueError('Native replay did not account for every vessel column')

def _geographic_grade(record,world,geography):
    if record.get('scope')!='four_original_native_chunks_only' or type(record.get('columns')) is not int or record['columns']!=1024:
        raise ValueError('Missing the four complete original shaping chunks')
    if record.get('min_y')!=-64 or record.get('max_y_exclusive')!=320 or type(record.get('inspected_blocks')) is not int or record['inspected_blocks']!=1024*384:
        raise ValueError('Missing complete final native terrain block observation')
    rows=record.get('chunks')
    if not isinstance(rows,list) or len(rows)!=4 or any(not isinstance(row,dict) for row in rows):raise ValueError('Missing bounded original shaping phases')
    sites={(row['country'],row['city']):row['bounds'] for row in geography['admitted_city_footprints']}
    keys=[];identities=[];grades=[];changed=0;transition=0
    for index,row in enumerate(rows):
        cp=row.get('chunk');zone='core' if index<2 else 'apron'
        if not isinstance(cp,list) or len(cp)!=2 or any(not _geographic_integer(v,-125000,124999) for v in cp) or row.get('zone')!=zone:
            raise ValueError('Wrong original shaping chunk/zone')
        if not _geographic_integer(row.get('country'),0,31) or not _geographic_integer(row.get('city'),0,8) or (row['country'],row['city']) not in sites:
            raise ValueError('Shaping observation belongs to a foreign native city')
        if zone=='core':
            box=sites[(row['country'],row['city'])]
            if not box[0]<=cp[0]*16<=cp[0]*16+15<=box[2] or not box[1]<=cp[1]*16<=cp[1]*16+15<=box[3]:
                raise ValueError('Actual core shaping escaped the original admitted city footprint')
        grade=row.get('grade');before=row.get('before');shaped=row.get('shaped')
        if not _geographic_integer(grade,0,255) or not isinstance(before,list) or not isinstance(shaped,list) or len(before)!=256 or len(shaped)!=256:
            raise ValueError('Incomplete actual native shaping columns')
        for a,b in zip(before,shaped):
            if not _geographic_integer(a,-64,319) or not _geographic_integer(b,min(a,grade),max(a,grade)):
                raise ValueError('Actual shaping escaped its original raw-to-grade envelope')
            if zone=='core' and b!=grade:raise ValueError('Original dry city core did not reach its native grade')
            changed+=a!=b;transition+=zone=='apron' and b!=a and b!=grade
        if not _geographic_sha(row.get('final_block_sha256')):raise ValueError('Missing actual FULL terrain block digest')
        _geographic_saved_region(world,*cp);keys.append(tuple(cp));identities.append((row['country'],row['city']));grades.append(grade)
    if len(set(keys))!=4 or len(set(identities))!=1 or len(set(grades))!=1:
        raise ValueError('Duplicate or mismatched native shaping identity')
    for first,second in [(keys[0],keys[1]),(keys[2],keys[3])]:
        if abs(first[0]-second[0])+abs(first[1]-second[1])!=1:raise ValueError('Native shaping pairs do not share an actual chunk boundary')
    if changed<=0 or transition<=0 or type(record.get('changed_columns')) is not int or record['changed_columns']!=changed or type(record.get('intermediate_apron_columns')) is not int or record['intermediate_apron_columns']!=transition:
        raise ValueError('No complete actual cut/fill and intermediate native apron transition')

def _geographic_building_site(building,policy):
    matches=[row['bounds'] for row in policy['admitted_city_footprints'] if (row['country'],row['city'])==(building['country'],building['city'])]
    if len(matches)!=1:raise ValueError('Observed building has no original admitted geographic site')
    x0,z0,x1,z1=matches[0]
    if any(x*16<x0 or z*16<z0 or x*16+15>x1 or z*16+15>z1 for x,z in building['chunks']):
        raise ValueError('A full original building chunk leaves its admitted geographic city')


def _terrain(terrain,world,reopen,road,before):
    if (terrain.get('profile')!='supported_native_deferred_stress_only' or terrain.get('policy')!='tellus_native_deferred_guard_v1'
            or any(terrain.get(k) is not True for k in ['pending_jobs_retired','tokens_retired','same_native_configuration'])
            or terrain.get('actual_save_reopen') is not reopen):raise ValueError('Missing actual native job retirement/explicit stress scope')
    for field in ['chunk','road_chunk']:
        value=terrain.get(field)
        if not isinstance(value,list) or len(value)!=2 or any(type(n) is not int or abs(n)>125000 for n in value):raise ValueError('Invalid actual native chunk coordinate')
    if terrain['road_chunk']!=[road['sample'][0]//16,road['sample'][2]//16]:raise ValueError('Protected callback job belongs to another road')
    samples=terrain.get('samples')
    if (not isinstance(samples,list) or len(samples)!=16 or terrain.get('support_blocks')!=48
            or any(not isinstance(p,list) or len(p)!=3 or any(type(n) is not int for n in p) or not -62<=p[1]<=318
                   or [p[0]//16,p[2]//16]!=terrain['chunk'] for p in samples)
            or len({tuple(p) for p in samples})!=16):raise ValueError('Missing finite actual full-chunk support samples')
    for field in ['support_sha256','reference_sha256','before_city_sha256','before_reference_sha256']:
        if not re.fullmatch('[0-9a-f]{64}',terrain.get(field,'')):raise ValueError('Missing actual native terrain block digest')
    if terrain['support_sha256']!=terrain['reference_sha256']:raise ValueError('Native terrain differs from actual unwrapped reference')
    for name in ['original_city_token','original_reference_token','original_protected_road_token']:
        token=terrain.get(name)
        if type(token) is not int or (token!=0 if reopen else token<=0):raise ValueError('No original native queued token / unexpected reopened regeneration')
    if type(terrain.get('protected_hospital_jobs')) is not int or terrain['protected_hospital_jobs']!=(0 if reopen else before['required_chunks']):raise ValueError('Missing native hospital job retirement')
    for name in ['city_callback','reference_callback']:
        tick=terrain.get(name,{})
        if (any(type(tick.get(k)) is not int for k in ['calls','duplicates','wrong_owner','first_server_tick','last_server_tick'])
                or tick['calls']<2 or tick['duplicates']!=0 or tick['wrong_owner']!=0 or tick['first_server_tick']<0
                or tick['calls']>tick['last_server_tick']-tick['first_server_tick']+1):raise ValueError('Native callback ownership or real server tick cadence failed')
    chunk=terrain['chunk'];name=f'r.{chunk[0]//32}.{chunk[1]//32}.mca'
    if not (world/'region'/name).is_file() or not (world/'dimensions/huntersgates/city_tellus_reference/region'/name).is_file():raise ValueError('No actual saved native terrain/reference region pair')

def _traffic(record,active,corners=False):
    if record.get('road_plan')!=active['roads'] or not re.fullmatch('[0-9a-f]{64}',record.get('pavement_sha256','')):raise ValueError('Missing original road owner or actual pavement fingerprint')
    route=record.get('route','')
    if not route.startswith(active['roads'][:32]+'-'):raise ValueError('Traffic route belongs to another original road plan')
    try:
        vehicle=UUID(record.get('vehicle_uuid',''));passenger=UUID(record.get('passenger_uuid',''));UUID(route[33:])
    except (ValueError,TypeError,AttributeError):raise ValueError('Missing actual vehicle/passenger/route identities')
    if vehicle==passenger:raise ValueError('Vehicle and passenger must be different actual native bodies')
    for key in ['same_passenger_aboard','ordinary_ai_and_gravity','source_bodies_removed','source_hitboxes_removed','owned_chunk_tickets_released']:
        if record.get(key) is not True:raise ValueError('Incomplete native body/custody/cleanup proof: '+key)
    hitboxes=record.get('hitbox_uuids',[])
    try:ids=[UUID(x) for x in hitboxes]
    except (ValueError,TypeError,AttributeError):raise ValueError('Invalid native collision-body identity')
    if not 1<=len(ids)<=16 or len(set(ids))!=len(ids) or vehicle in ids or passenger in ids:raise ValueError('Missing distinct actual native collision bodies')
    for key,high in [('generation_wall_ms',1_200_000),('settlement_wall_ms',30_000)]:
        if type(record.get(key)) is not int or not 0<=record[key]<=high:raise ValueError('Missing original bounded native generation/settlement timing')
    previous=record.get('previous_source_body_uuids')
    if not isinstance(previous,list) or record.get('previous_source_bodies_absent') is not True:raise ValueError('Missing source-body persistence cleanup observation')
    try:retired=[UUID(x) for x in previous]
    except (ValueError,TypeError,AttributeError):raise ValueError('Invalid retired native source identity')
    if len(retired)>18 or len(set(retired))!=len(retired):raise ValueError('Invalid retired native source list')
    for key,low,high in [('preparation_ticks',1,6000),('ticks',20,1750),('actor_ticks',20,1755),('native_game_ticks',20,1755),('parked_ticks',20,1750)]:
        if type(record.get(key)) is not int or not low<=record[key]<=high:raise ValueError('Invalid bounded native traffic timing: '+key)
    if record['actor_ticks']<record['ticks'] or record['native_game_ticks']!=record['ticks'] or record['parked_ticks']>record['ticks']:raise ValueError('Traffic must retain actual body and game tick continuity')
    for key in ['course_end','travelled','displacement','projected_progress','maximum_step','final_speed']:
        if type(record.get(key)) not in (int,float) or not math.isfinite(record[key]):raise ValueError('Missing finite actual traffic observation: '+key)
    low,high=(120,248) if corners else (88,128)
    if not low<=record['course_end']<=high or not 64<=record['projected_progress']<=record['course_end']+4:raise ValueError('Native bus did not complete its explicit bounded native course')
    if not 60<=record['displacement']<=record['travelled']+1e-6 or not record['travelled']<=2*record['ticks'] or not 0<record['maximum_step']<2 or not abs(record['final_speed'])<.02:raise ValueError('Stationary, relocated or unbraked native traffic is not accepted')
    chunks=record.get('native_chunks',[])
    if not isinstance(chunks,list) or not 1<=len(chunks)<=64 or any(not isinstance(c,list) or len(c)!=2 or any(type(n) is not int for n in c) for c in chunks) or len({tuple(c) for c in chunks})!=len(chunks):raise ValueError('Missing bounded unique actual native course chunks')
    refs=record.get('references',[])
    if not isinstance(refs,list) or not 2<=len(refs)<=256 or any(not isinstance(x,str) or not x or len(x)>128 for x in refs) or len(set(refs))!=len(refs):raise ValueError('Missing original bounded route references')

    if corners:_traffic_corners(record,active)

def _traffic_corners(record,active):
    if not re.fullmatch('[0-9a-f]{64}',active.get('road_furniture','')) or record.get('native_marking_plan')!=active['road_furniture']:raise ValueError('Native crossing paint must belong to the original active road-furniture plan')
    if type(record.get('native_marking_columns')) is not int or not 1<=record['native_marking_columns']<=768:raise ValueError('The corner course lacks actual original marked pavement')
    if record.get('foreign_surface_denied') is not True or record.get('foreign_surface_restored') is not True:raise ValueError('Foreign paint must be denied and the original native course restored')
    if type(record.get('native_control_checks')) is not int or not 1<=record['native_control_checks']<=record['ticks'] or type(record.get('native_control_stop_ticks')) is not int or not 0<=record['native_control_stop_ticks']<=record['native_control_checks']:raise ValueError('Native crossing controls were not consulted within the real handling ticks')
    points=record.get('corner_points')
    if not isinstance(points,list) or len(points)!=3 or any(not isinstance(p,list) or len(p)!=2 or any(type(x) is not int or abs(x)>2_000_000 for x in p) for p in points):raise ValueError('A native corner needs three exact original road points')
    a,b,c=points;u=[b[i]-a[i] for i in range(2)];v=[c[i]-b[i] for i in range(2)]
    first=sum(abs(x) for x in u);last=sum(abs(x) for x in v)
    if first<32 or last<40 or not 128<=first+last<=256 or sum(u[i]*v[i] for i in range(2))!=0 or any(all(x!=0 for x in d) for d in (u,v)):raise ValueError('Original corner geometry is not the bounded native right-angle course')
    if record['course_end']!=first+last-8:raise ValueError('Native corner course stopped before the original final approach')
    original=[f'point/{i}/{p[0]}/{p[1]}' for i,p in enumerate(points)]
    if [x for x in record['references'] if x.startswith('point/')]!=original:raise ValueError('Corner points do not match the original saved route')
    trace=record.get('actual_corner_motion')
    if not isinstance(trace,list) or len(trace)!=record['ticks']+1 or not 21<=len(trace)<=1751:raise ValueError('Every actual native bus tick is required')
    travelled=0;maximum=0;near=False
    for index,row in enumerate(trace):
        if not isinstance(row,dict) or row.get('tick')!=index or type(row.get('tick')) is not int or any(type(row.get(k)) is not int for k in ('game_tick','actor_tick')):raise ValueError('Missing real native corner tick identity')
        position=row.get('position')
        if not isinstance(position,list) or len(position)!=3 or any(type(x) not in (int,float) or not math.isfinite(x) for x in position) or not -64<=position[1]<=320:raise ValueError('Missing finite native corner body position')
        if any(type(row.get(k)) not in (int,float) or not math.isfinite(row[k]) for k in ('yaw','progress')):raise ValueError('Missing actual native heading/progress')
        if row['game_tick']!=trace[0]['game_tick']+index:raise ValueError('Native corner trace must not skip or manufacture a world tick')
        if index:
            previous=trace[index-1]
            if not 1<=row['actor_tick']-previous['actor_tick']<=2:raise ValueError('Native body ticks must continue throughout the turn')
            step=math.dist(position,previous['position'])
            if step>=2:raise ValueError('Relocation cannot stand in for native turning')
            travelled+=step;maximum=max(maximum,step)
        if [math.floor(position[0])>>4,math.floor(position[2])>>4] not in record['native_chunks']:raise ValueError('A turn observation escaped its actual loaded native course')
        near=near or math.hypot(position[0]-b[0]-.5,position[2]-b[1]-.5)<=6
    if not near or trace[-1]['progress']<max(first+24,record['course_end']-12):raise ValueError('The actual body did not traverse the native corner')
    if abs(travelled-record['travelled'])>1e-5 or abs(maximum-record['maximum_step'])>1e-5 or abs(math.dist(trace[0]['position'],trace[-1]['position'])-record['displacement'])>1e-5:raise ValueError('Native turn summary differs from actual body observations')
    if trace[-1]['actor_tick']-trace[0]['actor_tick']!=record['actor_ticks']:raise ValueError('Corner body tick summary differs from native observations')
    for row,direction in ((trace[0],u),(trace[-1],v)):
        expected=-math.degrees(math.atan2(direction[0],direction[1]));error=(row['yaw']-expected+180)%360-180
        if abs(error)>20:raise ValueError('Native bus heading did not follow both actual road legs')
    if abs((trace[-1]['yaw']-trace[0]['yaw']+180)%360-180)<60:raise ValueError('A straight or sliding body is not a native turn')

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('result',type=Path);p.add_argument('--world',type=Path,required=True);p.add_argument('--source',required=True);p.add_argument('--reopen',action='store_true');p.add_argument('--original',type=Path);p.add_argument('--traffic',action='store_true');p.add_argument('--traffic-corners',action='store_true');a=p.parse_args()
    data=verify(a.result,a.world,a.source,a.reopen,a.original,a.traffic,a.traffic_corners);print('Verified',len(data['checks']),'native construction component checks; full transport/city acceptance remains separate')
if __name__=='__main__':main()
