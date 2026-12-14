"""Strict component parser controls. Synthetic fixtures are never native Minecraft evidence."""
import copy
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

SPEC=importlib.util.spec_from_file_location('geographic_construction_reader',Path(__file__).parents[1]/'tools/verify_city_construction_native.py')
M=importlib.util.module_from_spec(SPEC);SPEC.loader.exec_module(M)

class GeographicComponentTests(unittest.TestCase):
    def capital_fixture(self):
        return {k:dict(id=f"f/0/0/{k.lower()}/0", x=128+i*64, z=8, ground_y=71, road_y=71)
                for i,k in enumerate(["ASSOCIATION","HOSPITAL","GOVERNMENT","RAIL_STATION"])}

    def test_capital_reservation_thresholds(self):
        active=dict(city_sites=5,capital_reservations=self.capital_fixture(),shared_spawn=[1,71,0])
        M._national_reservations(active,self.policy)
        for row in (dict(id="f/0/2/hospital/0"),dict(road_y=72),dict(x=True),dict(z=8,x=128)):
            copy_active=copy.deepcopy(active)
            copy_active["capital_reservations"]["HOSPITAL"].update(row)
            with self.assertRaises(ValueError):
                M._national_reservations(copy_active,self.policy)
        for altered in [dict(shared_spawn=[0,400,0]),dict(city_sites=4),dict(capital_reservations={})]:
            with self.assertRaises(ValueError):
                M._national_reservations(dict(active,**altered),self.policy)
        with self.assertRaises(ValueError):
            M._national_reservations(active,dict(self.policy,admitted_city_footprints=[dict(country=0,city=1)]))
        M._national_reservations(dict(city_sites=32),dict(countries=list(range(8))))

    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup)
        self.world=Path(self.temp.name);(self.world/'region').mkdir()
        (self.world/'region/r.0.0.mca').write_bytes(b'PARSER FIXTURE ONLY')
        self.active=dict(roads='b'*64,rail='c'*64,admitted=1)
        self.building=dict(native_class='me.daddychurchill.CityWorld.Plats.Urban.OfficeBuildingLot',country=0,city=0,ground_y=71,
            chunks=[[0,0]],full_chunks=1,min_y=-64,max_y_exclusive=320,inspected_blocks=98304,
            above_ground_structural_blocks=128,glass_blocks=4,door_blocks=2,block_sha256='a'*64)
        self.crossing=dict(road_sample=[4,71,4],rail_y=100,road_plan='b'*64,rail_plan='c'*64,asphalt_layers=16,
            driving_clearance=7,rail_clearance=7,support_pier_in_road=False,block_sha256='d'*64)
        self.policy=dict(catalogue_sha256=M._GEOGRAPHIC_CATALOGUE_SHA,catalogue_entries=242,projection='mercator',world_scale=30,
            countries=[dict(country=0,code='KOR',catalogue_sha256=M._GEOGRAPHIC_CATALOGUE_SHA)],
            admitted_city_footprints=[dict(country=0,city=0,bounds=[-64,-64,64,64])],
            provider_configuration_hash='e'*64,geometry_sha256='f'*64,terrain_sha256='0'*64)
    def policy_valid(self):M._geographic_policy(self.policy,self.active,'e'*64)
    def test_complete_component_parser_fixtures(self):
        self.policy_valid();M._geographic_building(self.building,self.world)
        M._geographic_crossing(self.crossing,self.world,self.active);M._geographic_building_site(self.building,self.policy)
    def test_whole_geographic_schema_still_cannot_pass_without_remaining_mandatory_evidence(self):
        result=self.world/'result.json';result.write_text(json.dumps(dict(schema=4,status='passed',source='a'*40)))
        with self.assertRaisesRegex(ValueError,'Missing, failed or stale'):
            M.verify(result,self.world,'a'*40)
    def test_native_building_metadata_partial_volume_and_boolean_counts_denied(self):
        for key,value in [('native_class','metadata'),('above_ground_structural_blocks',127),('glass_blocks',0),('door_blocks',0),
                          ('inspected_blocks',98303),('full_chunks',True),('min_y',0)]:
            record=copy.deepcopy(self.building);record[key]=value
            with self.subTest(key=key),self.assertRaises(ValueError):M._geographic_building(record,self.world)
    def test_building_duplicate_remote_and_noncanonical_chunks_denied(self):
        for value in [[[0,0],[0,0]],[[True,0]],[[125000,0]],[[1,0],[0,0]]]:
            record=copy.deepcopy(self.building);record['chunks']=value
            with self.subTest(chunks=value),self.assertRaises(ValueError):M._geographic_building(record,self.world)
    def test_actual_native_region_required(self):
        (self.world/'region/r.0.0.mca').unlink()
        with self.assertRaises(ValueError):M._geographic_building(self.building,self.world)
        with self.assertRaises(ValueError):M._geographic_crossing(self.crossing,self.world,self.active)
    def test_foreign_or_obstructed_rail_road_crossing_denied(self):
        for key,value in [('rail_plan','e'*64),('road_plan','e'*64),('asphalt_layers',8),('driving_clearance',6),
                          ('rail_clearance',6),('support_pier_in_road',True),('rail_y',78),('rail_y',True)]:
            record=copy.deepcopy(self.crossing);record[key]=value
            with self.subTest(key=key),self.assertRaises(ValueError):M._geographic_crossing(record,self.world,self.active)
    def test_real_reopen_cannot_substitute_another_block_hash(self):
        M._geographic_unchanged(self.building,copy.deepcopy(self.building))
        other=copy.deepcopy(self.building);other['block_sha256']='e'*64
        with self.assertRaises(ValueError):M._geographic_unchanged(self.building,other)
    def test_stale_catalogue_projection_or_provider_denied(self):
        for key,value in [('catalogue_sha256','a'*64),('catalogue_entries',241),('catalogue_entries',True),('projection','unknown'),
                          ('world_scale',True),('world_scale',float('nan')),('world_scale',0),('provider_configuration_hash','a'*64),('terrain_sha256','')]:
            original=self.policy;self.policy=copy.deepcopy(original);self.policy[key]=value
            try:
                with self.subTest(key=key),self.assertRaises(ValueError):self.policy_valid()
            finally:self.policy=original
    def test_duplicate_or_foreign_saved_country_denied(self):
        for countries in [[self.policy['countries'][0]]*2,[dict(country=True,code='KOR',catalogue_sha256=M._GEOGRAPHIC_CATALOGUE_SHA)],
                          [dict(country=0,code='KOR',catalogue_sha256='a'*64)],[]]:
            original=self.policy['countries'];self.policy['countries']=countries
            try:
                with self.assertRaises(ValueError):self.policy_valid()
            finally:self.policy['countries']=original
    def test_missing_duplicate_or_invalid_whole_city_footprint_denied(self):
        first=self.policy['admitted_city_footprints'][0]
        for rows in [[],[first,first],[dict(first,country=1)],[dict(first,city=True)],[dict(first,bounds=[-64,-64,64,63])],
                     [dict(first,bounds=[-64,-64,True,64])],[dict(first,bounds=[-3000,-3000,3000,3000])]]:
            original=self.policy['admitted_city_footprints'];self.policy['admitted_city_footprints']=rows
            try:
                with self.assertRaises(ValueError):self.policy_valid()
            finally:self.policy['admitted_city_footprints']=original
    def test_full_building_must_fit_the_original_admitted_country_city(self):
        for field,value in [('country',1),('city',1),('chunks',[[4,0]])]:
            record=copy.deepcopy(self.building);record[field]=value
            with self.subTest(field=field),self.assertRaises(ValueError):M._geographic_building_site(record,self.policy)

    def water_fixture(self):
        self.active['infrastructure']='1'*64
        return dict(scope='original_native_raw_water_only',physical_ready_claim=False,operational_route_claim=False,
                    infrastructure='1'*64,policy='complete_water_footprint_v1',harbors=1,offshore_estates=0,rechecked_columns=2048,
                    footprints=[dict(kind='harbor',facility='f/0/0/port/0',country=0,city=0,bounds=[64,0,127,31],water_y=64,minimum_depth=4,clearance=7,columns=2048,sha256='2'*64)])
    def test_complete_raw_water_fixture_is_separate_from_physical_infrastructure(self):
        record=self.water_fixture();M._geographic_water(record,self.active,self.policy)
        for field in ['physical_ready_claim','operational_route_claim']:
            changed=copy.deepcopy(record);changed[field]=True
            with self.assertRaises(ValueError):M._geographic_water(changed,self.active,self.policy)
    def test_zero_or_duplicate_waterfronts_are_not_native_coastal_coverage(self):
        record=self.water_fixture()
        for field,value in [('harbors',0),('harbors',True),('footprints',[]),('footprints',record['footprints']*2),('rechecked_columns',2047)]:
            changed=copy.deepcopy(record);changed[field]=value
            with self.subTest(field=field),self.assertRaises(ValueError):M._geographic_water(changed,self.active,self.policy)
    def test_full_water_envelope_rejects_cropping_shallow_or_foreign_native_owners(self):
        record=self.water_fixture()
        for field,value in [('bounds',[64,0,126,31]),('minimum_depth',3),('clearance',6),('columns',True),('columns',9),('sha256',''),('facility','f/1/0/port/0'),('country',1)]:
            changed=copy.deepcopy(record);changed['footprints'][0][field]=value
            with self.subTest(field=field),self.assertRaises(ValueError):M._geographic_water(changed,self.active,self.policy)
        record['infrastructure']='9'*64
        with self.assertRaises(ValueError):M._geographic_water(record,self.active,self.policy)
    def test_offshore_estate_requires_its_own_complete_native_landing_envelope(self):
        record=self.water_fixture();estate=dict(kind='offshore_estate',facility='f/0/0/island_estate/0',country=0,city=0,bounds=[128,0,191,63],water_y=64,minimum_depth=5,clearance=7,columns=4096,sha256='3'*64)
        record['footprints'].insert(0,estate);record['offshore_estates']=1;record['rechecked_columns']=6144
        M._geographic_water(record,self.active,self.policy)
        estate['minimum_depth']=4
        with self.assertRaises(ValueError):M._geographic_water(record,self.active,self.policy)

    def grade_fixture(self):
        rows=[]
        for zone,x,z in [('core',0,0),('core',0,1),('apron',5,0),('apron',5,1)]:
            rows.append(dict(chunk=[x,z],zone=zone,country=0,city=0,grade=71,before=[70 if zone=='core' else 80]*256,shaped=[71 if zone=='core' else 77]*256,final_block_sha256='3'*64))
        return dict(scope='four_original_native_chunks_only',columns=1024,min_y=-64,max_y_exclusive=320,inspected_blocks=1024*384,changed_columns=1024,intermediate_apron_columns=512,chunks=rows)
    def test_complete_native_grade_component_fixture(self):
        M._geographic_grade(self.grade_fixture(),self.world,self.policy)
    def test_native_grade_cannot_escape_cut_fill_envelope_or_use_partial_columns(self):
        original=self.grade_fixture()
        for field,value in [('before',[70]*255),('shaped',[81]*256),('shaped',[True]*256),('grade',True),('final_block_sha256',''),('country',1)]:
            record=copy.deepcopy(original);record['chunks'][2][field]=value
            with self.subTest(field=field),self.assertRaises(ValueError):M._geographic_grade(record,self.world,self.policy)
        record=copy.deepcopy(original);record['chunks'][0]['shaped']=[70]*256
        with self.assertRaises(ValueError):M._geographic_grade(record,self.world,self.policy)
    def test_native_grade_requires_actual_distinct_adjacent_pairs_and_intermediate_apron(self):
        original=self.grade_fixture()
        for chunks in [original['chunks'][:3],[original['chunks'][0]]*4]:
            record=copy.deepcopy(original);record['chunks']=chunks
            with self.assertRaises(ValueError):M._geographic_grade(record,self.world,self.policy)
        record=copy.deepcopy(original);record['chunks'][0]['chunk']=[4,0]
        with self.assertRaises(ValueError):M._geographic_grade(record,self.world,self.policy)
        for value in [[7,0],[True,0]]:
            record=copy.deepcopy(original);record['chunks'][3]['chunk']=value
            with self.assertRaises(ValueError):M._geographic_grade(record,self.world,self.policy)
        record=copy.deepcopy(original)
        for row in record['chunks'][2:]:row['shaped']=[71]*256
        record['intermediate_apron_columns']=0
        with self.assertRaises(ValueError):M._geographic_grade(record,self.world,self.policy)
    def test_native_grade_totals_and_same_world_hash_cannot_be_fabricated(self):
        original=self.grade_fixture()
        for field,value in [('columns',True),('changed_columns',1023),('intermediate_apron_columns',True),('min_y',0),('inspected_blocks',1024)]:
            record=copy.deepcopy(original);record[field]=value
            with self.subTest(field=field),self.assertRaises(ValueError):M._geographic_grade(record,self.world,self.policy)
        record=copy.deepcopy(original);record['chunks'][2]['final_block_sha256']='4'*64
        with self.assertRaises(ValueError):M._geographic_unchanged(original,record)

    def combined_report(self):
        # Reuse the legacy construction fixture, including original saved owner
        # byte comparisons, then require all five geographic observations.
        spec=importlib.util.spec_from_file_location("construction_cases",Path(__file__).with_name("test_city_construction_evidence.py"))
        cases=importlib.util.module_from_spec(spec)
        spec.loader.exec_module(cases)
        case=cases.ConstructionEvidenceTests()
        case.setUp()
        self.addCleanup(case.doCleanups)
        data=case.data
        data.update(schema=4,geographic_candidate=True,traffic_mode=False,traffic_corners=False,
                    provider_configuration_hash=self.policy["provider_configuration_hash"])
        (case.world/"region").mkdir()
        (case.world/"region/r.0.0.mca").write_bytes(b"parser fixture only")
        water=self.water_fixture()
        data["checks"][0].update(self.active,city_sites=5,capital_reservations=self.capital_fixture(),shared_spawn=[1,71,0])
        grade=self.grade_fixture()
        for name,item in zip(M._GEOGRAPHIC_NAMES,[self.policy,water,grade,self.building,self.crossing]):
            data["checks"].append(dict(item,name=name))
        captures=[]
        for chunk in grade["chunks"]:
            x,z=chunk["chunk"]
            target=dict(x=x,z=z,**{k:chunk[k] for k in ["country","city","zone","grade"]})
            phases={}
            for when,field in [("before","before"),("after","shaped")]:
                phases[when]=dict(status="minecraft:biomes",heightmap=list(chunk[field]),physicalTop=list(chunk[field]))
            captures.append(dict(target=target,capture=phases))
        path=case.world.parent/"native-geographic-shaping-fresh-diagnostic.json"
        capture=dict(scope="PASSIVE_FOUR_CHUNK_DIAGNOSTIC_ONLY_NO_ADMISSION",source=data["source"],
                     reopen=False,captures=captures)
        path.write_text(json.dumps(capture))
        return case,path,capture

    def test_schema_four_requires_all_independent_geographic_checks(self):
        case,_,_=self.combined_report()
        case.verify()
        for i in range(6,11):
            record=case.data["checks"].pop(i)
            with self.subTest(missing=record["name"]),self.assertRaises(ValueError):
                case.verify()
            case.data["checks"].insert(i,record)
        for i,field,value in [(6,"world_scale",False),(7,"harbors",0),(8,"changed_columns",0),
                              (9,"full_chunks",True),(10,"rail_clearance",0)]:
            record=case.data["checks"][i]
            saved=record[field]
            record[field]=value
            with self.subTest(invalid=field),self.assertRaises(ValueError):
                case.verify()
            record[field]=saved
        case.data["geographic_candidate"]=False
        with self.assertRaises(ValueError):
            case.verify()

    def test_physical_column_or_source_disagreement_is_fatal(self):
        case,path,original=self.combined_report()
        for i in range(4):
            for when in ("before","after"):
                for layer in ("physicalTop","heightmap"):
                    changed=copy.deepcopy(original)
                    changed["captures"][i]["capture"][when][layer][255]=-65
                    path.write_text(json.dumps(changed))
                    with self.subTest(chunk=i,phase=when,layer=layer),self.assertRaisesRegex(ValueError,"differs"):
                        case.verify()
        for bad in (dict(original,source="1"*40),dict(original,reopen=True),
                    dict(original,captures=original["captures"][:-1])):
            path.write_text(json.dumps(bad))
            with self.assertRaises(ValueError):
                case.verify()
        path.unlink()
        with self.assertRaises(ValueError):
            case.verify()

    def test_reopen_must_match_fresh_geographic_owners_and_original_blocks(self):
        case,_,_=self.combined_report()
        original=case.reopen_fixture()
        case.verify(True,original)
        for i,field in [(6,"geometry_sha256"),(9,"block_sha256"),(10,"block_sha256")]:
            record=case.data["checks"][i]
            saved=record[field]
            record[field]="7"*64
            with self.subTest(changed=field),self.assertRaises(ValueError):
                case.verify(True,original)
            record[field]=saved
        case.data["checks"][8]["chunks"][0]["final_block_sha256"]="8"*64
        with self.assertRaises(ValueError):
            case.verify(True,original)


if __name__=='__main__':unittest.main()
