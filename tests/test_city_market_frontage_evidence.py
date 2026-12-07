"""Synthetic admission-reader controls; these fixtures are not native-world receipts."""
from pathlib import Path
import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[1]


def module(name,path):
    spec=importlib.util.spec_from_file_location(name,path)
    value=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(value)
    return value


BASE=module("market_historical_architecture_controls",ROOT/"tests/test_city_architecture_evidence.py")
STREET=module("market_historical_street_controls",ROOT/"tests/test_city_street_access_evidence.py")
READER=module("market_frontage_reader",ROOT/"tools/verify_city_provider_native.py")
POLICY="hg_market_native_road_frontage_v1"
CASE_NAMES=(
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
)


class MarketFrontageEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path=Path(self.temp.name)/"result.json"

    def sample(self,street=False):
        data=STREET.StreetAccessEvidenceTests().sample() if street else BASE.CityArchitectureEvidenceTests().sample()
        data["checks"][3].update(provider="7.3.1/adapter-6-architecture-3-roads-2.0.0",frontage_policy=POLICY)
        data["market_frontage"]={"schema":1,"policy":POLICY,"checks":[
            {"name":name,"status":"passed"} for name in CASE_NAMES
        ]}
        self.case(data,CASE_NAMES[0]).update(
            schematic="hg_market_lane_homes_01",family="LOWRISE",size=[32,18,32],
            nbt_sha256="6d4d52e1894ffac6aed68c543f4794f03ede4f20dadf610253866612a893647e",
            sidecar_sha256="6f2f266403776d86a973655e7078e7515b4fdf51b466ac6f6a298a996cef7091",
            native_public_api="PlatMap.placeSpecificClip(CityWorldGenerator,Odds,Clipboard)",fixture_seed=9)
        for name in CASE_NAMES[1:6]:
            self.case(data,name).update(returned=False,otherwise_buildable=True,candidate_nw_chunk=[-19,-19],
                map_cells_compared=100,unchanged_cells=100,map_before_sha256="a"*64,map_after_sha256="a"*64,
                nature_before=.04,nature_after=.04,natural_cells_before=4,natural_cells_after=4)
        self.case(data,CASE_NAMES[1]).update(actual_road_lots=0,roundabout_centers=0)
        self.case(data,CASE_NAMES[2]).update(actual_road_lots=0,roundabout_centers=1)
        for name,reason in zip(CASE_NAMES[3:6],("native ReservedSites","native inCityRange",
                "ShapeProvider_Normal with one controlled refusesLotAt result")):
            self.case(data,name).update(refused_cells=1,refused_chunk=[-18,-18],refusal=reason)
        for name in CASE_NAMES[6:]:
            competing=name==CASE_NAMES[7]
            unowned=name==CASE_NAMES[8]
            self.case(data,name).update(self.placement([-15,-19] if competing else [-19,-19],
                road=not unowned,natural_before=8 if competing else 4,clipboard="cafe0002" if unowned else "cafe0001"))
        self.case(data,CASE_NAMES[7]).update(control_seed=3,control_selected_chunk=[-19,-19],refused_candidate_chunk=[-19,-19])
        self.case(data,CASE_NAMES[8]).update(control_seed=4,same_name=True,same_asset_bytes=True,
            actual_road_lots=0,source_outside_owned_library=True)
        self.case(data,CASE_NAMES[9])["published"]=True
        for name,target,message in ((CASE_NAMES[10],[-19,-19],"Native market footprint changed before plan publication"),
                (CASE_NAMES[11],[-19,-20],"Native market has no authored opening to an adjacent RoadLot")):
            self.case(data,name).update(published=False,native_population_returned_after_exception=True,
                placement_observation_stage="before_native_validation_sabotage",replacement_chunk=target,
                rejection="java.lang.IllegalStateException: "+message+" at -19,-19")
        return data

    def placement(self,candidate,road=True,natural_before=4,clipboard="cafe0001"):
        x,z=candidate
        pieces=[{"chunk":[x+dx,z+dz],"native_class":"ClipboardLot","lot_identity":f"{1+dx*2+dz:x}",
                 "clipboard_identity":clipboard} for dx in range(2) for dz in range(2)]
        contacts=[{"market_chunk":[x,z],"road_chunk":[x,z-1],"road_class":"RoadLot","side":"NORTH","open_columns":[5,6]}] if road else []
        return dict(returned=True,placed_slices=4,changed_cells=4,unchanged_other_cells=96,candidate_nw_chunk=candidate,
            map_cells_compared=100,map_before_sha256="a"*64,map_after_sha256="b"*64,pieces=pieces,clipboard_identity=clipboard,
            natural_cells_before=natural_before,natural_cells_after=natural_before-4,nature_before=natural_before/100,
            nature_after=(natural_before-4)/100,road_opening_contacts=len(contacts),contacts=contacts)

    def case(self,data,name):
        return next(row for row in data["market_frontage"]["checks"] if row["name"]==name)

    def verify(self,data,architecture=True,street=False,market=True):
        self.path.write_text(json.dumps(data),encoding="utf-8")
        return READER.verify(self.path,"expected",architecture,street,market)

    def test_separate_admission_cases_keep_fourteen_and_nineteen_component_checks(self):
        for street,count in ((False,14),(True,19)):
            with self.subTest(street=street):
                result=self.verify(self.sample(street),street=street)
                self.assertEqual(count,len(result["checks"]))
                self.assertEqual(12,len(result["market_frontage"]["checks"]))

    def test_historical_default_still_requires_adapter_five(self):
        historical=BASE.CityArchitectureEvidenceTests().sample()
        self.assertEqual(14,len(self.verify(historical,market=False)["checks"]))
        historical_street=STREET.StreetAccessEvidenceTests().sample()
        self.assertEqual(19,len(self.verify(historical_street,street=True,market=False)["checks"]))
        with self.assertRaises(ValueError):
            self.verify(historical)
        with self.assertRaises(ValueError):
            self.verify(self.sample(),market=False)
        # A historical reader must not reinterpret unrelated additional fields as admission proof.
        historical["market_frontage"]={"schema":999,"policy":"unrelated"}
        self.verify(historical,market=False)

    def test_frontage_flag_requires_explicit_architecture(self):
        with self.assertRaisesRegex(ValueError,"explicit architecture"):
            self.verify(self.sample(),architecture=False)

    def test_all_supported_pinned_native_runtime_identities_are_explicit(self):
        for version in ("7.3.1","7.3.1+hg.terrain.1","7.3.1+hg.civilization.1","7.3.1+hg.civilization.2"):
            with self.subTest(version=version):
                data=self.sample()
                data["checks"][3]["provider"]=version+"/adapter-6-architecture-3-roads-2.0.0"
                self.verify(data)

    def test_wrong_or_disguised_runtime_cannot_claim_new_admission(self):
        for provider in (
                "7.3.1/adapter-5-architecture-3-roads-2.0.0",
                "7.3.1/adapter-6-architecture-2-roads-2.0.0",
                "7.3.1/adapter-6-architecture-3-roads-3.0.0",
                "7.3.2/adapter-6-architecture-3-roads-2.0.0",
                "7.3.1+hg.civilization.3/adapter-6-architecture-3-roads-2.0.0",
                "other/7.3.1/adapter-6-architecture-3-roads-2.0.0",
                "7.3.1/adapter-6-architecture-3-roads-2.0.0/adapter-5-architecture-3",
                "",None,[],True):
            with self.subTest(provider=provider):
                data=self.sample()
                data["checks"][3]["provider"]=provider
                with self.assertRaises(ValueError):
                    self.verify(data)

    def test_policy_must_match_on_actual_identity_and_separate_receipt(self):
        for location,key in (("identity","frontage_policy"),("receipt","policy")):
            for value in (None,"hg_market_native_road_frontage_v0","hg_market_native_road_frontage_v1-extra",True):
                with self.subTest(location=location,value=value):
                    data=self.sample()
                    row=data["checks"][3] if location=="identity" else data["market_frontage"]
                    row[key]=value
                    with self.assertRaises(ValueError):
                        self.verify(data)

    def test_missing_or_unknown_admission_schema_is_rejected(self):
        for evidence in (None,[],{}, {"schema":True,"policy":POLICY,"checks":[]},
                         {"schema":2,"policy":POLICY,"checks":[]}):
            with self.subTest(evidence=evidence):
                data=self.sample()
                data["market_frontage"]=evidence
                with self.assertRaises(ValueError):
                    self.verify(data)

    def test_twelve_unique_successful_named_cases_are_required(self):
        for failure in ("missing","duplicate","unknown","failed","invalid"):
            with self.subTest(failure=failure):
                data=self.sample()
                cases=data["market_frontage"]["checks"]
                if failure=="missing":cases.pop()
                elif failure=="duplicate":cases[-1]=dict(cases[0])
                elif failure=="unknown":cases[-1]["name"]="unobserved_admission"
                elif failure=="failed":cases[-1]["status"]="failed"
                else:cases[-1]=[]
                with self.assertRaises(ValueError):
                    self.verify(data)

    def test_admission_does_not_replace_existing_building_and_navigation_checks(self):
        for failure in ("missing_component","missing_bed_pairs","wrong_door"):
            with self.subTest(failure=failure):
                data=self.sample()
                if failure=="missing_component":data["checks"].pop()
                elif failure=="missing_bed_pairs":data["checks"][-1]["native_intact_bed_pairs"]=7
                else:data["checks"][4]["entrance_native_block"]="minecraft:air"
                with self.assertRaises(ValueError):
                    self.verify(data)

    def test_changed_asset_bytes_metadata_or_public_api_cannot_claim_owned_market(self):
        for key,value in (("schematic","another_market"),("family","NATURE"),("size",[32,17,32]),
                ("nbt_sha256","a"*64),("sidecar_sha256","b"*64),("fixture_seed",10),
                ("native_public_api","replacement_matcher")):
            with self.subTest(key=key):
                data=self.sample()
                self.case(data,CASE_NAMES[0])[key]=value
                with self.assertRaises(ValueError):self.verify(data)

    def test_refusal_must_not_mutate_any_native_map_cell_or_counter(self):
        mutations=(("returned",True),("otherwise_buildable",False),("map_cells_compared",99),
            ("unchanged_cells",99),("map_after_sha256","b"*64),("map_before_sha256",""),
            ("natural_cells_after",3),("nature_after",.03),("nature_after",float("nan")),
            ("nature_before",True),("unchanged_cells",100.0))
        for name in CASE_NAMES[1:6]:
            for key,value in mutations:
                with self.subTest(name=name,key=key):
                    data=self.sample()
                    self.case(data,name)[key]=value
                    with self.assertRaises(ValueError):self.verify(data)

    def test_no_road_and_roundabout_controls_must_observe_the_actual_native_types(self):
        for name,key,value in ((CASE_NAMES[1],"actual_road_lots",1),(CASE_NAMES[1],"roundabout_centers",1),
                (CASE_NAMES[2],"actual_road_lots",1),(CASE_NAMES[2],"roundabout_centers",0)):
            with self.subTest(name=name,key=key):
                data=self.sample()
                self.case(data,name)[key]=value
                with self.assertRaises(ValueError):self.verify(data)

    def test_single_native_refusal_cannot_be_outside_the_candidate(self):
        for name in CASE_NAMES[3:6]:
            for key,value in (("refused_cells",0),("refused_cells",2),("refused_cells",True),
                    ("refused_chunk",[-19,-20]),("refusal","an unrelated refusal")):
                with self.subTest(name=name,key=key):
                    data=self.sample()
                    self.case(data,name)[key]=value
                    with self.assertRaises(ValueError):self.verify(data)

    def test_success_must_replace_exactly_four_cells_and_keep_the_other_ninety_six(self):
        for key,value in (("returned",False),("placed_slices",3),("placed_slices",True),("changed_cells",5),
                ("unchanged_other_cells",95),("map_cells_compared",99),("map_after_sha256","a"*64),
                ("natural_cells_after",1),("nature_after",.04)):
            with self.subTest(key=key):
                data=self.sample()
                self.case(data,CASE_NAMES[6])[key]=value
                with self.assertRaises(ValueError):self.verify(data)

    def test_missing_duplicate_or_foreign_native_slice_cannot_claim_complete_footprint(self):
        for failure in ("missing","duplicate","outside","foreign_clipboard","wrong_class","missing_identity"):
            with self.subTest(failure=failure):
                data=self.sample()
                pieces=self.case(data,CASE_NAMES[6])["pieces"]
                if failure=="missing":pieces.pop()
                elif failure=="duplicate":pieces[-1]=dict(pieces[0])
                elif failure=="outside":pieces[-1]["chunk"]=[-15,-15]
                elif failure=="foreign_clipboard":pieces[-1]["clipboard_identity"]="1234"
                elif failure=="wrong_class":pieces[-1]["native_class"]="ConcreteLot"
                else:pieces[-1].pop("lot_identity")
                with self.assertRaises(ValueError):self.verify(data)

    def test_road_contact_must_be_an_actual_adjacent_road_on_the_authored_side(self):
        for key,value in (("road_class","RoundaboutCenterLot"),("road_class","ConcreteLot"),
                ("market_chunk",[-15,-15]),("road_chunk",[-19,-22]),("road_chunk",[-19,-18]),
                ("side","SOUTH"),("side","UP"),("open_columns",[]),("open_columns",[16]),
                ("open_columns",[5,5]),("open_columns",[True])):
            with self.subTest(key=key,value=value):
                data=self.sample()
                self.case(data,CASE_NAMES[6])["contacts"][0][key]=value
                with self.assertRaises(ValueError):self.verify(data)

    def test_contact_count_and_actual_observations_cannot_disagree_or_duplicate(self):
        for failure in ("none","extra_count","duplicate"):
            with self.subTest(failure=failure):
                data=self.sample()
                row=self.case(data,CASE_NAMES[6])
                if failure=="none":row.update(road_opening_contacts=0,contacts=[])
                elif failure=="extra_count":row["road_opening_contacts"]=2
                else:
                    row["contacts"].append(dict(row["contacts"][0]))
                    row["road_opening_contacts"]=2
                with self.assertRaises(ValueError):self.verify(data)

    def test_invalid_selection_must_not_hide_the_other_native_candidate(self):
        data=self.sample()
        self.case(data,CASE_NAMES[7]).update(self.placement([-19,-19],natural_before=8))
        with self.assertRaises(ValueError):self.verify(data)
        for key,value in (("control_selected_chunk",[-15,-19]),("refused_candidate_chunk",[-15,-19]),("control_seed",32)):
            with self.subTest(key=key):
                data=self.sample()
                self.case(data,CASE_NAMES[7])[key]=value
                with self.assertRaises(ValueError):self.verify(data)

    def test_unowned_same_name_must_keep_real_native_no_road_fallback(self):
        for key,value in (("same_name",False),("same_asset_bytes",False),("source_outside_owned_library",False),
                ("actual_road_lots",1),("control_seed",64),("returned",False)):
            with self.subTest(key=key):
                data=self.sample()
                self.case(data,CASE_NAMES[8])[key]=value
                with self.assertRaises(ValueError):self.verify(data)
        data=self.sample()
        self.case(data,CASE_NAMES[8]).update(self.placement([-19,-19],clipboard="cafe0002"))
        with self.assertRaises(ValueError):self.verify(data)

    def test_constructor_sabotage_must_fail_after_the_native_catch_returns(self):
        for name in CASE_NAMES[10:]:
            for key,value in (("published",True),("native_population_returned_after_exception",False),
                    ("placement_observation_stage","after_constructor"),("replacement_chunk",[-15,-15]),
                    ("rejection","java.lang.IllegalStateException: unrelated native startup failure")):
                with self.subTest(name=name,key=key):
                    data=self.sample()
                    self.case(data,name)[key]=value
                    with self.assertRaises(ValueError):self.verify(data)

    def test_valid_constructor_control_must_publish(self):
        data=self.sample()
        self.case(data,CASE_NAMES[9])["published"]=False
        with self.assertRaises(ValueError):self.verify(data)

    def test_owned_cases_require_the_same_loaded_clipboard(self):
        data=self.sample()
        self.case(data,CASE_NAMES[6]).update(self.placement([-19,-19],clipboard="abcd"))
        with self.assertRaises(ValueError):self.verify(data)

    def test_cli_requires_architecture_and_reports_separate_admission_count(self):
        self.path.write_text(json.dumps(self.sample()),encoding="utf-8")
        command=[sys.executable,"-B",str(ROOT/"tools/verify_city_provider_native.py"),str(self.path),"--source","expected","--market-frontage"]
        missing=subprocess.run(command,capture_output=True,text=True,check=False)
        self.assertNotEqual(0,missing.returncode)
        self.assertIn("explicit architecture",missing.stderr)
        complete=subprocess.run(command+["--architecture"],capture_output=True,text=True,check=False)
        self.assertEqual(0,complete.returncode,complete.stderr)
        self.assertIn("14 real native provider component checks and 12 market frontage admission checks",complete.stdout)


if __name__=="__main__":
    unittest.main()
