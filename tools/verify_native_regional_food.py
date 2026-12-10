"""Verify the separate generated-world regional Food acceptance receipts.

Checker tests are negative controls, never native delivery evidence. This
qualification requires original compiled inputs, actual native owner NBT,
physical movement observations and two distinct normal dedicated processes.
It requires an original native household, normal hiring, observed local
commuting and actual original wages. Finite initial beds may furnish only
empty supported cells in the original native HouseLot; no employee is assigned.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path, PurePosixPath
import re
import struct
import uuid

import verify_native_parking_transport as parking
import verify_native_population as population
import verify_native_storefronts as storefronts
from native_source_outputs import compiled_inventory
from verify_native_parking_commission import parse_json, read_nbt, tag

ROOT = Path(__file__).resolve().parents[1]
DIGEST = re.compile(r"[a-f0-9]{64}")
PARKING = re.compile(r"native-parking/[a-f0-9]{64}")
SETS = ("main", "cityProvider", "cityRegionalFoodTest")
SOURCE_DIRS = SETS + ("nativeProofCommon",)
GOODS = {"minecraft:bread": "BREAD", "minecraft:apple": "APPLE", "minecraft:baked_potato": "BAKED_POTATO",
         "minecraft:cooked_beef": "COOKED_BEEF", "minecraft:paper": "PRESS_PAPER", "minecraft:book": "PRESS_BOOK"}
MODES = {"food": frozenset(k for k in GOODS if k not in ("minecraft:paper", "minecraft:book")),
         "paper": frozenset(("minecraft:paper",)), "book": frozenset(("minecraft:book",))}
HOME = re.compile(r"native-building/[a-f0-9]{64}")
EMPLOYEE_SCOPE = "declared_finite_beds_in_original_native_home; autonomous_original_household_hiring_commute_and_wages"
FIXED_OWNERS = {"data/huntersgates_food_economy.dat", "data/hunter_society.dat", "data/huntersgates_infrastructure.dat",
                "data/huntersgates_native_storefronts.dat", "data/huntersgates_city_provider.dat"}
REQUIRED = {
    "fresh": {"actual_native_home_registered_without_declared_employee_fields", "original_native_household_autonomously_hired_and_physically_commuted",
              "cold_observation_requested_no_chunks_or_tickets", "actual_generated_parking_and_storefront_commissioned",
              "normal_nineteen_site_food_queue_physically_commissioned", "original_citylife_employee_materialized_and_paid_by_native_runtime",
              "explicit_native_regional_enrollment", "native_delivery_1_original_primaries_verified",
              "native_delivery_2_original_primaries_verified", "actual_destination_parking_headroom_closure",
              "original_freight_held_at_real_endpoint_closure", "original_receiver_cell_saved_before_stop",
              "native_endpoints_observed_before_scene_allocation", "all_probe_chunks_retained_in_frozen_scene"},
    "reopen": {"original_owner_bytes_verified_before_native_load", "distinct_normal_process",
               "same_original_cargo_ticket_fare_and_vehicle_after_native_reopen", "original_physical_closure_held_after_native_reopen",
               "exact_original_headroom_restoration", "same_original_ticket_completed_after_exact_physical_restore",
               "original_receiver_republished_at_saved_cell"},
}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def read(path: Path) -> dict:
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= 8 * 1024 * 1024,
            "Missing, linked or unbounded regional evidence: " + str(path))
    value = parse_json(path.read_text(encoding="utf-8"))
    require(type(value) is dict, "Regional evidence must be an object")
    return value


def relative(value: str) -> str:
    require(type(value) is str and value and "\\" not in value and ":" not in value
            and not PurePosixPath(value).is_absolute() and all(x not in ("", ".", "..") for x in value.split("/")),
            "Invalid original checkpoint path")
    return value


def original(root: Path, value: str) -> Path:
    target = root / relative(value)
    require(target.resolve().is_relative_to(root.resolve()), "Native evidence escaped its original directory")
    for node in (target, *target.parents):
        require(not node.is_symlink(), "Native evidence cannot be a linked substitute")
        if node == root:
            break
    return target


def exact_uuid(value: object) -> str:
    require(type(value) is str and str(uuid.UUID(value)) == value, "Missing canonical native UUID")
    return value


def number(value: object, minimum: float = 0, maximum: float = 2**63 - 1) -> float:
    require(type(value) in (int, float) and math.isfinite(value) and minimum <= value <= maximum, "Invalid native observation number")
    return value


def vector(value: object) -> tuple[float, float, float]:
    require(type(value) is list and len(value) == 3, "Missing exact native position")
    return tuple(number(n, -30_000_000, 30_000_000) for n in value)


def commodity_mode(row: dict) -> str:
    # Older food-only reports have no mode. They cannot qualify a non-food
    # receipt because every manifest is independently checked against the mode.
    mode = row.get("commodity_mode", "food")
    require(type(mode) is str and mode in MODES, "Unknown declared regional commodity mode")
    return mode


def same_json(left: object, right: object) -> bool:
    # Python treats True == 1. Native receipt versions, quantities, money and
    # coordinates must keep their actual JSON scalar types as well as values.
    return json.dumps(left, sort_keys=True, separators=(",", ":")) == json.dumps(right, sort_keys=True, separators=(",", ":"))


def prepared_discovery_anchor(manifest: dict) -> list:
    anchor = manifest.get("discovery_anchor", [4096, 0, 0])
    require(type(anchor) is list and len(anchor) == 3 and all(type(n) is int for n in anchor)
            and anchor[1] == 0 and abs(anchor[0]) <= 1_000_000 and abs(anchor[2]) <= 1_000_000,
            "Invalid declared regional discovery anchor")
    return anchor


def verify_scene_anchor(manifest: dict, fresh: dict) -> None:
    anchor = prepared_discovery_anchor(manifest)
    if "discovery_anchor" in manifest:
        require(fresh.get("observations", {}).get("metadata_scene_selection", {}).get("discovery_anchor") == anchor,
                "Observed regional scene differs from its immutable prepared discovery anchor")


def verify_inputs(directory: Path, expected_source: str, mode: str = "food", *, build=None, built_runtime=None, runtime_directory=None) -> str:
    tree = parking.exact_source(expected_source)
    manifest = read(directory / "regional-food-source.json")
    require(type(manifest.get("schema")) is int and manifest["schema"] in (1, 2) and manifest.get("source") == expected_source, "Native prepared source is not exact")
    require(manifest.get("metadata_only", False) is False, "Metadata-only diagnostics cannot qualify regional acceptance")
    require(commodity_mode(manifest) == mode, "Prepared native commodity mode differs from its observed process")
    prepared_discovery_anchor(manifest)
    sources = manifest.get("sources")
    require(type(sources) is dict and 10 <= len(sources) <= 20_000, "Missing original regional source inventory")
    mandatory = {"addon/build.gradle", "addon/dependencies.lock.json", "addon/modern-city-dependencies.lock.json", "pack.lock.json",
                 "tools/verify_native_regional_food.py", "tools/verify_native_parking_transport.py", "tools/verify_native_parking_commission.py",
                 "tools/verify_native_population.py", "tools/verify_native_storefronts.py"}
    require(mandatory <= sources.keys(), "Prepared native inventory omitted an original verifier or dependency contract")
    if manifest["schema"] == 2:
        inventory = {"addon/build.gradle", "addon/gradle.properties", "addon/dependencies.lock.json",
                     "addon/modern-city-dependencies.lock.json", "pack.lock.json"}
        inventory |= {"tools/" + name for name in ("verify_native_regional_food.py", "verify_native_parking_transport.py",
                      "verify_native_parking_commission.py", "native_parking_profiles.py", "packaged_parking_runtime.py",
                      "packlib.py", "native_source_outputs.py", "verify_native_population.py", "verify_native_storefronts.py")}
        for name in SOURCE_DIRS:
            inventory |= {p.relative_to(ROOT).as_posix() for p in (ROOT / "addon/src" / name).rglob("*") if p.is_file()}
        require(set(sources) == inventory, "Original regional source inventory gained or lost a compilation or reader input")
    for name, expected in sources.items():
        require(DIGEST.fullmatch(expected) and parking.digest(original(ROOT, name)) == expected, "Native source changed: " + name)
    compiled = manifest.get("compiled")
    require(type(compiled) is dict and 10 <= len(compiled) <= 40_000, "Missing exact native compiled output")
    required = {
        "main/com/huntersandgates/food/NativeRegionalFoodFreight.class",
        "main/com/huntersandgates/food/FoodRuntime.class",
        "main/com/huntersandgates/transport/vehicle/RoadTrafficServer.class",
        "main/com/huntersandgates/citylife/CityLifeService.class",
        "cityProvider/com/huntersandgates/cityprovider/CityWorldProvider.class",
        "cityRegionalFoodTest/com/huntersandgates/test/city/NativeRegionalFoodProof.class",
        "cityRegionalFoodTest/com/huntersandgates/test/city/NativeRegionalFoodJourney.class",
        "cityRegionalFoodTest/com/huntersandgates/test/city/RegionalFoodEmployeeFixture.class",
        "cityRegionalFoodTest/com/huntersandgates/test/city/NativeHomeFurniture.class",
        "cityRegionalFoodTest/com/huntersandgates/test/city/mixin/NativeFoodCommissionObservationMixin.class",
        "cityRegionalFoodTest/com/huntersandgates/test/city/mixin/NativeRegionalCarrierObservationMixin.class",
        "cityRegionalFoodTest/huntersgates.regional-food-test.observation.mixins.json",
    }
    if mode != "food":
        required.update({"main/com/huntersandgates/food/economy/FoodFiniteGoodsSource.class",
                         "main/com/huntersandgates/citylife/FiniteGoodsSupplyCoordinator.class"})
    require(required <= compiled.keys(), "The complete original native path was not compiled")
    require(compiled_inventory(build or ROOT / "addon/build", manifest, SETS) == compiled,
            "Native regional compiled classes/resources changed, were added, or were omitted")
    ordinary, provider = parking.runtime_pins()
    runtime = manifest.get("runtime")
    require(type(runtime) is dict, "Missing original native dependency inventory")
    expected = {name: pin["sha256"] for name, pin in (ordinary | provider).items()}
    built = built_runtime or ROOT / parking.BUILT_PROVIDER
    require(built.name == Path(parking.BUILT_PROVIDER).name and built.name not in expected,
            "Unexpected built original Society runtime")
    expected[built.name] = parking.digest(built)
    require(runtime == expected, "Regional acceptance must use the exact original pinned baseline and provider")
    runtime_directory = (runtime_directory or ROOT / "addon/.runtime-libs").resolve()
    for name, checksum in expected.items():
        require(Path(name).name == name, "Invalid original runtime filename")
        actual = built if name == built.name else runtime_directory / name
        require(parking.digest(actual) == checksum, "Original runtime artifact changed: " + name)
    return tree


def java_name_uuid(value: str) -> str:
    return str(uuid.UUID(bytes=hashlib.md5(value.encode("utf-8")).digest(), version=3))


def freight(row: dict, origin: str, destination: str) -> tuple[str, str]:
    require(PARKING.fullmatch(origin) and PARKING.fullmatch(destination) and origin != destination, "Missing distinct native parking identities")
    sequence = row.get("sequence")
    require(type(sequence) is int and 0 < sequence < 2**63, "Invalid original Food sequence")
    require(row.get("shipment") == "shipment:" + str(sequence), "Changed original Food shipment identity")
    position = row.get("position")
    require(type(position) is dict and position.get("dimension") == "minecraft:overworld", "Missing original Food destination position")
    data = bytearray()

    def utf(value: str) -> None:
        require(type(value) is str and value.isascii(), "Native freight canonical inputs must retain their original ASCII identities")
        encoded = value.encode("utf-8")
        require(len(encoded) <= 65535, "Unbounded original manifest")
        data.extend(struct.pack(">H", len(encoded)));data.extend(encoded)

    utf("food_freight_v1/");data.extend(struct.pack(">q", sequence))
    for key in ("source", "destination", "commodity"):
        utf(row[key])
    require(type(row.get("quantity")) is int and 1 <= row["quantity"] <= 8, "Wrong finite native cargo amount")
    require(type(row.get("invoice")) is int and 1 <= row["invoice"] <= row["quantity"] * 100_000, "Wrong finite native invoice")
    data.extend(struct.pack(">iq", row["quantity"], row["invoice"]))
    utf(position["dimension"])
    for key in ("x", "y", "z"):
        require(type(position.get(key)) is int, "Missing exact manifest coordinate")
        data.extend(struct.pack(">i", position[key]))
    utf(origin);utf(destination)
    payer = java_name_uuid("huntersgates:citylife:business:" + row["destination"])
    cargo = f"food_freight_v1/{sequence}/{payer}/{hashlib.sha256(data).hexdigest()}"
    return cargo, java_name_uuid("huntersgates:transport:" + cargo)


def motion(row: dict, entity: str, maximum_step: float) -> float:
    require(type(row) is dict and exact_uuid(row.get("entity")) == entity, "Missing original native body motion")
    observations = number(row.get("observations"), 1, 4000)
    maximum = number(row.get("maximum_step"), 0, maximum_step)
    require(maximum < maximum_step, "Native motion contains an unexplained relocation")
    travelled = number(row.get("travelled"), 0, maximum_step * observations)
    require(travelled + 1e-7 >= math.dist(vector(row.get("start")), vector(row.get("end"))), "Native path is shorter than its actual displacement")
    return travelled


def verify_journey(row: dict, report: dict, complete: bool) -> str:
    require(type(row) is dict and row.get("complete") is complete, "Wrong original physical-delivery outcome")
    mode = commodity_mode(report)
    require(row.get("commodity") in MODES[mode], "Cargo differs from the explicitly declared regional commodity")
    require(row.get("intake_contract", "food") == ("food" if mode == "food" else "finite_goods_v1"),
            "The physical journey used the wrong original intake contract")
    require(row.get("destination") == report["store"] and row.get("receiver") == report["receiver"], "Original receiving owner changed")
    cargo, ticket = freight(row, report["origin"], report["destination_parking"])
    require(exact_uuid(row.get("ticket")) == ticket, "Paid ticket is not the canonical original Food manifest")
    driver, receiver, entity = (exact_uuid(row.get(k)) for k in ("courier", "receiver", "entity"))
    require(len({driver, receiver, entity}) == 3, "Native source, receiver and carrier must be distinct original bodies")
    exact_uuid(row.get("vehicle"));number(row.get("fare"), 1, 1000)
    observed = number(row.get("observed_ticks"), 1, 4000)
    guard = row.get("walk_search_guard", {})
    require(guard.get("body_search_radius") == 40 and guard.get("target_search_radius") == 8
            and guard.get("scene_chunks") == 144 and guard.get("adaptive_loading") is False
            and 1 <= number(guard.get("observations"), 1, 4000) <= observed,
            "Original pedestrian search was not observed within the frozen scene on native movement ticks")
    road_guard = row.get("road_search_guard", {})
    require(road_guard.get("loaded_ahead_radius") == 4 and road_guard.get("scene_chunks") == 144
            and road_guard.get("adaptive_loading") is False
            and 1 <= number(road_guard.get("observations"), 1, 4000) <= observed,
            "Original carrier loaded-ahead search escaped the frozen native scene")
    driver_distance = motion(row.get("driver_motion"), driver, 1)
    receiver_distance = motion(row.get("receiver_motion"), receiver, 1)
    truck_distance = motion(row.get("truck_motion"), entity, 2)
    require(driver_distance > 0 and truck_distance > 0, "Regional evidence requires actual first-mile and vehicle motion")
    ticks = row.get("ticks");require(type(ticks) is dict, "Missing native causal observations")
    for name, value in ticks.items():
        require(type(value) is int and -1 <= value < 2**63, "Invalid physical observation tick: " + name)
    require(ticks["admitted"] < ticks["origin_terminal"] <= ticks["truck_started"], "Truck custody preceded the actual source terminal handoff")
    handoffs = row.get("handoffs", {});loading = handoffs.get("loading");arrival = handoffs.get("arrival")
    require(type(loading) is dict and (type(arrival) is dict if complete else arrival is None), "Missing actual native callback observations")
    for leg, handoff, terminal in (("loading", loading, report["origin"]), ("arrival", arrival, report["destination_parking"])):
        if handoff is None:
            continue
        require(handoff.get("leg") == leg and handoff.get("ticket") == ticket and handoff.get("cargo") == cargo
                and handoff.get("vehicle") == row["vehicle"] and handoff.get("entity") == entity
                and handoff.get("terminal") == terminal, "Actual handoff body, manifest or endpoint was replaced")
        generation = handoff.get("generation")
        require(type(generation) is int and generation > 0 and handoff.get("native_registered_generation") == generation,
                "Original handoff lacks matching live and native registered generation")
        require(abs(number(handoff.get("h_speed"), -1, 1)) < .08
                and number(handoff.get("berth_distance"), 0, 4) <= 4
                and abs(math.dist(vector(handoff.get("position")), vector(handoff.get("berth"))) - handoff["berth_distance"]) < 1e-6,
                "Original carrier handoff occurred while moving or outside its actual berth")
    require(ticks["origin_terminal"] <= loading["tick"] <= ticks["truck_started"], "Cargo loading observation is outside the actual source handoff")
    if complete:
        require(loading["generation"] == arrival["generation"] and ticks["truck_started"] < arrival["tick"] <= ticks["truck_arrived"],
                "Actual arrival callback changed native generation or causal order")
        require(ticks["driver_returned"] > ticks["origin_terminal"] and receiver_distance > 0, "Native workers did not complete their actual legs")
        require(ticks["truck_started"] < ticks["truck_arrived"] <= ticks["receiver_terminal"] < ticks["receiver_store"]
                <= ticks["ready_primary_observed"] <= ticks["receiver_primary_observed"] <= ticks["source_ack_primary_observed"]
                <= ticks["ticket_retirement_primary_observed"], "Original handoffs, receipt, acknowledgement and ticket retirement lost causal order")
        require(truck_distance >= number(row.get("road_distance"), 24, 128) - 12, "Original truck did not physically traverse its original road")
    else:
        require(ticks["truck_arrived"] == ticks["receiver_terminal"] == ticks["receiver_store"] == -1
                and ticks["receiver_primary_observed"] == ticks["source_ack_primary_observed"] == ticks["ticket_retirement_primary_observed"] == -1,
                "Physically closed cargo acquired an arrival, receipt or retirement")
    return cargo


def verify_metadata_discovery(observation):
    meta=observation.get("metadata_scene_selection")
    require(type(meta) is dict and meta.get("cached_city_selection_mode") in {
        "observed_cached_pair_hypothesis", "observed_source_shop_nominate_existing_bounded_find_calls"},
        "Missing exact original metadata nomination scope")
    require(type(meta.get("parking_query_count")) is int and type(meta.get("storefront_query_count")) is int
            and meta.get("parking_query_count")==meta.get("storefront_query_count")==1
            and meta.get("original_bounded_find_pair_observed") is True
            and meta.get("nearest_city_radius")==4096 and meta.get("lot_search_radius")==512
            and meta.get("maximum_parking_lots")==meta.get("maximum_storefront_lots")==16
            and meta.get("maximum_candidate_cases")==64 and meta.get("maximum_additional_metadata_queries")==1024
            and meta.get("complete_metadata_deadline_ms")==120000,
            "A cached nomination cannot invent a pair or change original find/search/deadline bounds")
    for key,maximum in (("additional_metadata_queries",1024),("metadata_elapsed_ms",120000),
                        ("parking_query_budget_ms",60000),("storefront_query_budget_ms",60000)):
        require(type(meta.get(key)) is int and 0<meta[key]<=maximum,"Original native discovery budget changed: "+key)
    def chunk(value):
        require(type(value) is list and len(value)==2 and all(type(v) is int and abs(v)<=125000 for v in value),"Invalid original metadata chunk")
        return tuple(value)
    parking=meta.get("parking_chunks");shops=meta.get("storefront_chunks")
    require(type(parking) is list and 2<=len(parking)<=16 and type(shops) is list and 1<=len(shops)<=16,
            "Both original bounded find calls must actually return the distinct parking pair and shop")
    require(len({chunk(c) for c in parking})==len(parking) and len({chunk(c) for c in shops})==len(shops),
            "Original native find results duplicated a lot")
    rank=meta.get("selected_cached_site_rank");ranked=meta.get("ranked_cached_accepted_sites")
    require(type(rank) is int and type(ranked) is list and 0<=rank<len(ranked)
            and ranked[rank].get("rank")==rank and ranked[rank].get("site")==meta.get("selected_cached_site"),
            "Native find calls used an invented or unobserved cached city")
    if meta["cached_city_selection_mode"]=="observed_cached_pair_hypothesis":
        choices=meta.get("cached_city_survey_hypotheses")
        require(type(choices) is list and 1<=len(choices)<=64 and choices[0].get("site_rank")==rank,
                "Cached pair nomination lacks its actual original bounded hypothesis")
        return
    nomination=meta.get("cached_city_find_nomination")
    require(type(nomination) is dict and nomination.get("site_rank")==rank
            and nomination.get("distinct_parking_pair_observed") is False and nomination.get("physical_scene_approved") is False
            and meta.get("cached_city_survey_hypotheses")==[],
            "Partial cached source/shop nomination falsely approved a pair or physical scene")
    source,store=chunk(nomination.get("source")),chunk(nomination.get("store"));require(source!=store,"A source parking cannot impersonate its original shop")
    rows=meta.get("original_lot_metadata_observations")
    require(type(rows) is list and 3<=len(rows)<=1024,"Missing original source/road/shop metadata reads")
    require(any(r.get("chunk")==list(source) and r.get("known") is True and r.get("native_type")=="ParkingLot" and r.get("schematic") is False for r in rows)
            and any(r.get("chunk")==list(store) and r.get("known") is True and r.get("native_type")=="StoreBuildingLot" and r.get("shop") is True for r in rows)
            and any(r.get("known") is True and r.get("road") is True and sum(abs(a-b) for a,b in zip(chunk(r.get("chunk")),source))==1 for r in rows),
            "Fallback nomination lacks an actually observed original source, adjacent road and SHOP")
    # New ranking hints remain optional for original older receipts. If
    # supplied, recompute them from actual observed chunks: no hint can claim
    # physical approval or change the original pair/find/walk requirements.
    hint_keys={"source_shop_walk_lower_bound_squared","source_shop_within_existing_walk_lower_bound"}
    if hint_keys.intersection(nomination):
        gap=[max(0,(abs(a-b)-1)*16) for a,b in zip(source,store)]
        lower=sum(v*v for v in gap)
        require(hint_keys.issubset(nomination)
                and type(nomination["source_shop_walk_lower_bound_squared"]) is int
                and nomination["source_shop_walk_lower_bound_squared"]==lower
                and type(nomination["source_shop_within_existing_walk_lower_bound"]) is bool
                and nomination["source_shop_within_existing_walk_lower_bound"]==(lower<=24*24),
                "Original source/SHOP walking hint was invented or changed the existing lower bound")


def verify_scene_admissions(observation: dict, final_chunks: list, allocation: dict) -> None:
    """Validate retained physical admission history, not unvisited hypotheses.

    Older reports used a single west-side layout and have no admission policy.
    A new trace cannot omit its policy or turn a rejected, already visited area
    back into available chunks. Repeated endpoint pairs may share an origin;
    the original64 cap applies to distinct origins, not pair attempts.
    """
    names = {"district_origin_policy", "distinct_district_origins_considered", "scene_admission_attempts"}
    if not names.intersection(observation):
        return
    require(names <= observation.keys(), "Regional scene admission omitted its original policy or retained history")
    policy = observation["district_origin_policy"]
    require(type(policy) is dict and same_json(policy, {
        "translations": ["east_legacy", "west", "south"],
        "maximum_distinct_origins": 64, "normal_plan_rotated": False,
        "transfer_authority": "original FoodRegionalTransfer selection; legacy point retained when legal",
        "protected_native_volumes_unchanged": True,
    }), "Regional district selection changed its original layout, transfer authority or protected volumes")
    considered = observation["distinct_district_origins_considered"]
    require(type(considered) is int and 1 <= considered <= 64, "Regional scene exceeded its original distinct-origin bound")

    def chunks(value: object) -> set[tuple[int, int]]:
        require(type(value) is list and 1 <= len(value) <= 144
                and all(type(p) is list and len(p) == 2 and all(type(n) is int for n in p) for p in value),
                "Malformed bounded regional admission chunk list")
        result = {tuple(p) for p in value}
        require(len(result) == len(value), "Regional scene admission repeated a charged chunk")
        return result

    final = chunks(final_chunks)
    probes = chunks(allocation.get("probe_chunks"))
    require(probes <= final and type(allocation.get("required_chunks_before_padding")) is int
            and allocation["required_chunks_before_padding"] == len(probes),
            "Regional scene padding obscured the exact retained loaded/query union")
    attempts = observation["scene_admission_attempts"]
    measured = allocation.get("measured_cases")
    require(type(attempts) is list and type(measured) is int and 1 <= len(attempts) <= measured,
            "Missing or invented original physical scene admissions")
    seen_origins = set()
    previous = None
    for index, attempt in enumerate(attempts):
        require(type(attempt) is dict and set(attempt) == {
            "origin", "retained_chunks_before", "declared_chunks", "required_total", "status"},
            "Incomplete original physical scene admission")
        origin = attempt["origin"]
        require(type(origin) is list and len(origin) == 3 and all(type(n) is int for n in origin),
                "Regional scene admission lost its exact original district origin")
        vector(origin)
        seen_origins.add(tuple(origin))
        require(len(seen_origins) <= considered, "Visited regional origins exceed the declared original candidate count")
        declared = chunks(attempt["declared_chunks"])
        retained = attempt["retained_chunks_before"]
        require(type(retained) is int and 1 <= retained <= len(declared)
                and type(attempt["required_total"]) is int and attempt["required_total"] == len(declared)
                and declared <= probes and declared <= final,
                "Regional physical admission escaped or miscounted its retained scene")
        if previous is not None:
            require(previous <= declared and retained == len(previous),
                    "A failed regional scene was recycled or its already loaded chunks were forgotten")
        expected_status = "original_physical_admission_accepted" if index == len(attempts)-1 else "original_physical_admission_rejected"
        require(attempt["status"] == expected_status,
                "A passing regional report used an unfinished admission or continued after acceptance")
        previous = declared
    require(same_json(attempts[-1]["origin"], observation.get("full_food_plan", {}).get("origin")),
            "The commissioned full Food layout differs from the physically accepted scene")


def verify_reports(fresh: dict, reopen: dict | None, expected_source: str) -> None:
    mode = commodity_mode(fresh)
    for phase, row in (("fresh", fresh), ("reopen", reopen)):
        if row is None:
            continue
        require(row.get("metadata_only", False) is False, "Metadata-only diagnostics cannot qualify regional acceptance")
        require(row.get("schema") == 1 and row.get("phase") == phase and row.get("status") == "passed"
                and row.get("failure") is None and row.get("source") == expected_source, "Missing successful exact native regional process")
        require(commodity_mode(row) == mode, "Regional commodity mode changed across the separate native processes")
        if "commodity_mode" in row:
            require(row.get("restart_scope") == "normal_stop" and row.get("renewable_input_harvest_qualified") is False
                    and row.get("abrupt_crash_livestock_consumption_qualified") is False,
                    "Journey receipts cannot qualify unobserved renewable harvests or abrupt-crash livestock consumption")
        exact_uuid(row.get("run_id"));exact_uuid(row.get("session"));exact_uuid(row.get("receiver"))
        require(type(row.get("process_id")) is int and row["process_id"] > 0, "Missing actual native process identity")
        require(REQUIRED[phase] <= set(row.get("checks", [])), "A required native regional observation is missing")
        require(row.get("maximum_chunks") == 144 and row.get("maximum_parking_observations") == 64
                and type(row.get("chunks")) is list and len(row["chunks"]) == len({tuple(c) for c in row["chunks"]}) == 144,
                "The explicit complete-district fixture escaped its original bound")
    observation = fresh.get("observations", {})
    verify_metadata_discovery(observation)
    if "commodity_mode" in fresh:
        attempts = observation.get("storefront_attempts")
        require(type(attempts) is list and 1 <= len(attempts) <= 144, "Missing actual bounded storefront observation attempts")
        accepted = retained = 0
        seen = set()
        for attempt in attempts:
            require(type(attempt) is dict and type(attempt.get("present")) is bool and type(attempt.get("retained")) is bool
                    and type(attempt.get("lot")) is str and attempt["lot"], "Invalid native storefront attempt receipt")
            chunk = attempt.get("chunk")
            require(type(chunk) is list and len(chunk) == 2 and all(type(n) is int for n in chunk)
                    and chunk in fresh["chunks"] and tuple(chunk) not in seen, "Storefront observation repeated or escaped its charged scene")
            seen.add(tuple(chunk))
            should_retain = attempt["present"] and retained < 16
            require(attempt["retained"] is should_retain, "The original first16 accepted-door retention policy changed")
            accepted += attempt["present"];retained += attempt["retained"]
        require(type(observation.get("storefront_accepted")) is int and type(observation.get("storefront_retained")) is int
                and observation["storefront_accepted"] == accepted and observation["storefront_retained"] == retained,
                "Native storefront attempted, accepted and retained counts disagree")
    allocation = observation.get("scene_allocation", {});probes = allocation.get("probe_chunks")
    require(type(probes) is list and probes and all(type(p) is list and len(p) == 2 and all(type(n) is int for n in p) for p in probes)
            and len(probes) == len({tuple(p) for p in probes})
            and {tuple(p) for p in probes} <= {tuple(p) for p in fresh["chunks"]},
            "Every physical probe must remain charged to the frozen regional scene")
    required = allocation.get("required_chunks_before_padding")
    require(type(required) is int and len(probes) <= required <= 144
            and allocation.get("final_chunks") == allocation.get("maximum_chunks") == 144
            and type(allocation.get("measured_cases")) is int and allocation["measured_cases"] > 0
            and allocation.get("frozen_before_commission") is True and allocation.get("adaptive_loading_during_movement") is False
            and allocation.get("body_search_radius") == 40 and allocation.get("target_search_radius") == 8
            and type(allocation.get("query_observations")) is int and allocation["query_observations"] > 0,
            "The measured complete-district scene was not frozen within the original navigation and chunk bounds")
    verify_scene_admissions(observation, fresh["chunks"], allocation)
    require(observation.get("full_food_plan", {}).get("sites") == 19 and observation["full_food_plan"]["placements"] > 1000,
            "Warehouse-only construction cannot qualify the normal Food district")
    native = observation.get("original_pre_bootstrap_approval", {})
    require(native.get("approved") is True and native.get("commissioned") is False and native.get("bootstrap_absent") is True
            and native.get("fingerprint") == observation["full_food_plan"]["fingerprint"]
            and native.get("sites") == 19 and native.get("placements") == native.get("queue_cursor") == observation["full_food_plan"]["placements"],
            "Full normal construction needs the actual original pre-bootstrap physical approval")
    verify_employee_qualification(fresh)
    deliveries = fresh.get("deliveries")
    require(type(deliveries) is list and len(deliveries) == 2, "Fresh phase requires two genuine completed regional deliveries")
    for row in deliveries:
        verify_journey(row, fresh, True)
    unfinished = fresh.get("unfinished_journey");cargo = verify_journey(unfinished, fresh, False)
    require(len({row["sequence"] for row in [*deliveries, unfinished]}) == 3
            and deliveries[0]["sequence"] < deliveries[1]["sequence"] < unfinished["sequence"], "Repeated demand reused a retired Food sequence")
    closure = fresh.get("closure", {});held = closure.get("held", {})
    require(closure.get("original") == "minecraft:air" and closure.get("closed") == "minecraft:chest"
            and closure.get("fresh_hold_ticks") == 40 and held.get("cargo") == cargo
            and held.get("ticket") == unfinished["ticket"] and held.get("entity") == unfinished["entity"]
            and held.get("vehicle") == unfinished["vehicle"] and held.get("fare") == unfinished["fare"],
            "Physical closure lacks the original cargo, fare or vehicle custody")
    receiver = closure.get("receiver", {});cell = receiver.get("saved_cell")
    require(receiver.get("entity") == fresh["receiver"] and receiver.get("loaded_bodies") == 1
            and type(cell) is list and len(cell) == 3 and all(type(n) is int for n in cell)
            and [math.floor(n) for n in vector(receiver.get("observed_position"))] == cell
            and receiver["observed_position"] == unfinished["receiver_motion"]["end"]
            and unfinished["ticks"]["driver_returned"] > unfinished["ticks"]["origin_terminal"],
            "Cold closure lacks the original receiver cell or a physically returned source driver")
    if reopen is None:
        return
    require(fresh["run_id"] == reopen["run_id"] and fresh["session"] != reopen["session"]
            and fresh["process_id"] != reopen["process_id"], "Same-process reconstruction cannot qualify native restart")
    for key in ("chunks", "infrastructure", "origin", "destination_parking", "store", "home", "receiver", "owner", "observer", "original_native_scenes"):
        require(fresh.get(key) == reopen.get(key), "Original native scene or owner changed across restart: " + key)
    require(reopen.get("closure", {}).get("held") == held and reopen["closure"].get("reopen_hold_ticks") == 40,
            "Cold native closure lost its exact ticket, paid fare or original vehicle")
    publication = reopen.get("observations", {}).get("original_receiver_publication", {})
    expected = [cell[0] + .5, cell[1], cell[2] + .5]
    require(publication.get("entity") == fresh["receiver"] and publication.get("saved_cell") == cell
            and publication.get("spawn_cell") == cell and publication.get("loaded_bodies") == 1
            and publication.get("reserved") is True and math.dist(vector(publication.get("first")), expected) < 1e-9,
            "Cold receiver publication changed the original UUID or used an endpoint fallback")
    observations = number(publication.get("observations_after_publication"), 1, 4000)
    travelled = number(publication.get("travelled_after_publication"), 0, observations)
    require(number(publication.get("maximum_step_after_publication"), 0, 1) < 1
            and travelled + 1e-7 >= math.dist(vector(publication.get("first")), vector(publication.get("end"))),
            "Original receiver was relocated after publication instead of walking")
    final = reopen.get("deliveries")
    require(type(final) is list and len(final) == 3 and final[:2] == deliveries, "Reopen lost the two earlier physical deliveries")
    verify_journey(final[2], reopen, True)
    for key in ("sequence", "shipment", "ticket", "quantity", "commodity", "invoice", "fare", "vehicle", "entity", "courier", "receiver", "position"):
        require(final[2][key] == unfinished[key], "Restored cargo was replaced or paid again: " + key)


def employee_vector(value):
    require(type(value) is list and len(value) == 3 and all(type(v) in (int, float) and math.isfinite(v) for v in value)
            and abs(value[0]) <= 2_000_000 and -64 <= value[1] <= 320 and abs(value[2]) <= 2_000_000,
            "Missing original native employee position")
    return value


def verify_employee_qualification(report):
    observation = report.get("observations", {})
    require(observation.get("employee_scope") == EMPLOYEE_SCOPE
            and number(observation.get("employee_paid_wages"), 1) > 0,
            "Original native household/hiring scope or actual paid work is missing")
    require(type(report.get("home")) is str and HOME.fullmatch(report["home"]),
            "A declared property absent from the original native receipts cannot supply the receiver")
    attempts = observation.get("native_home_attempts")
    require(type(attempts) is list and 1 <= len(attempts) <= 16 and report.get("home_lot_attempts") == len(attempts)
            and type(report.get("home_observer_calls")) is int and report["home_observer_calls"] >= len(attempts),
            "Missing bounded original native home observations")
    seen = set()
    for index, attempt in enumerate(attempts):
        require(type(attempt) is dict and type(attempt.get("chunk")) is list and len(attempt["chunk"]) == 2
                and all(type(v) is int for v in attempt["chunk"]) and attempt["chunk"] in report["chunks"]
                and tuple(attempt["chunk"]) not in seen and attempt.get("type") == "HouseLot"
                and type(attempt.get("native_observed")) is bool,
                "Original home observation duplicated or escaped its frozen native scene")
        seen.add(tuple(attempt["chunk"]))
        require(attempt["native_observed"] is (index == len(attempts)-1)
                and (attempt.get("selected") == report["home"] if attempt["native_observed"] else "selected" not in attempt),
                "Original home selection did not retain its first qualified physical residence")
    fixtures = observation.get("declared_native_home_furniture")
    require(type(fixtures) is list and len(fixtures) in (0, 2, 4), "More than two finite initial beds were furnished")
    positions = set()
    for fixture in fixtures:
        at = employee_vector(fixture.get("position"));cell = tuple(at)
        require(all(type(v) is int for v in at) and cell not in positions
                and [at[0]//16, at[2]//16] == attempts[-1]["chunk"]
                and fixture.get("before") == "Block{minecraft:air}"
                and type(fixture.get("after")) is str and fixture["after"].startswith("Block{minecraft:red_bed}["),
                "Initial beds replaced original native structure, left the home or were duplicated")
        positions.add(cell)
    q = observation.get("original_employee_qualification")
    require(type(q) is dict and q.get("schema") == 1 and q.get("person") == report["receiver"]
            and q.get("home") == report["home"] and q.get("workplace") == report["store"],
            "Receiver is not the measured original native household employee")
    exact_uuid(q.get("household"));home, store = (employee_vector(q.get(k)) for k in ("home_entrance", "store_entrance"))
    require(9 < math.dist(home, store)**2 <= 48**2, "Original home/store endpoints changed or escaped the declared observer envelope")
    frames = q.get("native_frames");until = q.get("observed_until")
    require(type(frames) is int and 1 <= frames <= 4000 and type(until) is int and until >= 0,
            "Missing actual bounded native commuter frames")
    travelled = number(q.get("travelled"), 3, 6000);maximum = number(q.get("maximum_step"), 0, 1.5)
    require(travelled > 3 and maximum < 1.5 and travelled <= maximum * frames + 1e-8,
            "Unobserved or relocated original employee cannot qualify actual walking")
    require(type(q.get("initial_gold")) is int and q["initial_gold"] == 200
            and type(q.get("paid_gold")) is int and q["paid_gold"] >= 0
            and type(q.get("observed_wage")) is int and 0 < q["observed_wage"] <= observation["employee_paid_wages"]
            and type(q.get("wage_cycle")) is int and q["wage_cycle"] >= 0,
            "Initial household grant or unpaid attempt replaced an observed original wage transfer")
    samples = q.get("samples")
    require(type(samples) is list and 2 <= len(samples) <= 202, "Missing bounded original commute samples")
    prior = None;arrival = None;sampled_distance = 0.
    for sample in samples:
        require(type(sample) is dict and type(sample.get("tick")) is int and sample["tick"] >= 0
                and type(sample.get("funded_current_cycle")) is bool, "Missing original employee clock/payment observation")
        at = employee_vector(sample.get("position"))
        if prior is not None:
            elapsed = sample["tick"] - prior["tick"];distance = math.dist(at, prior["position"])
            require(elapsed > 0 and distance <= maximum * elapsed + 1e-8,
                    "Original employee samples contain a relocation or reordered clock")
            if arrival is None:sampled_distance += distance
        if arrival is None and sample.get("routine") == "WORKING":
            require(sample.get("location") == report["store"] and sample.get("destination") == ""
                    and sample["funded_current_cycle"] is True
                    and math.dist(at, [store[0]+.5, store[1], store[2]+.5]) <= 3,
                    "Original employee did not physically arrive before funded work")
            arrival = sample
        prior = sample
    require(samples[0].get("location") == report["home"] and samples[0].get("funded_current_cycle") is False
            and samples[0].get("gold") == q["initial_gold"]
            and math.dist(samples[0]["position"], [home[0]+.5, home[1], home[2]+.5]) <= 2.5
            and frames == until - samples[0]["tick"] + 1 and 0 <= until - samples[-1]["tick"] <= 19
            and arrival is not None and sampled_distance <= travelled + 1e-8,
            "Original home publication, continuous body observation, arrival or measured walk was not retained")
    return q


def verify_employee_owners(city, native_home, report, fresh):
    q = fresh["observations"]["original_employee_qualification"]
    identity = lambda key: str(uuid.UUID(bytes=hashlib.md5(("huntersgates:citylife:"+key).encode()).digest(), version=3))
    household = identity("household:"+report["home"]+":0")
    members = [identity("civilian:"+report["home"]+":0:"+str(i)) for i in range(2)]
    families = city.get("households");people = city.get("civilians");properties = city.get("properties")
    require(type(families) is list and len(families) == 1 and families[0].get("id") == household
            and families[0].get("home") == report["home"] and families[0].get("members") == members
            and q["household"] == household and report["receiver"] in members,
            "Original native household was refounded, duplicated or replaced by a declared family")
    require(type(people) is list and len(people) == 2 and {p.get("id") for p in people} == set(members)
            and all(p.get("home") == report["home"] and p.get("household") == household
                    and p.get("country") == native_home["country"] and p.get("city") == native_home["city"] for p in people),
            "Original native residents or founding membership changed")
    expected = {report[k] for k in ("origin", "destination_parking", "home", "store")}
    require(type(properties) is list and len(properties) == 4 and {p.get("id") for p in properties} == expected,
            "CityLife contains a property absent from its exact native receipts")
    receiver = next(p for p in people if p["id"] == report["receiver"])
    business = [b for b in city["businesses"] if b.get("facility") == report["store"]]
    require(len(business) == 1 and receiver.get("workplace") == report["store"] and receiver.get("job") == "CLERK"
            and report["receiver"] in business[0].get("employees", [])
            and type(receiver.get("lastWageCycle")) is int and receiver["lastWageCycle"] >= q["wage_cycle"]
            and type(receiver.get("lastPaidCycle")) is int and receiver["lastPaidCycle"] >= receiver["lastWageCycle"]
            and business[0].get("totalWages", 0) >= q["observed_wage"],
            "Original autonomous employment or successful original payroll receipt did not survive")
    require(list(native_home["entrance"]) == q["home_entrance"] and native_home["id"] == report["home"]
            and all(tuple(f["position"]) in {tuple(v["position"]) for v in native_home["fixtures"]}
                    for f in fresh["observations"]["declared_native_home_furniture"]),
            "Reported home or finite initial beds differ from the actual original typed receipt")


def verify_native_employee_checkpoint(folder, city, report, fresh):
    registry = tag(read_nbt(folder / "data/huntersgates_native_storefronts.dat"), "data", 10)
    root = tag(read_nbt(folder / "data/huntersgates_infrastructure.dat"), "data", 10)
    provider_owner = tag(read_nbt(folder / "data/huntersgates_city_provider.dat"), "data", 10)
    binding = tag(registry, "binding", 10)
    values = {k: tag(binding, k, 3 if k == "schema" else 4 if k == "seed" else 8) for k in binding}
    require(set(values) == {"schema", "provider", "version", "seed", "dimension", "configuration"}
            and values["schema"] == 1 and values["seed"] == 9 and values["provider"] == "huntersgates:cityworld"
            and values["dimension"] == "minecraft:overworld" and binding == provider_owner == tag(root, "binding", 10)
            and tag(root, "committed", 1) == 1 and tag(root, "fingerprint", 8) == report["infrastructure"]
            and tag(registry, "schema", 3) == 3 and tag(registry, "infrastructure", 8) == report["infrastructure"],
            "Original receiver residence lost its generation, parking or committed storefront owner")
    provider = population.binding_fingerprint(values);entries = tag(registry, "storefronts", 9)
    require(len(entries) == 2 and all(v.kind == 10 for v in entries), "Exactly one original native home and shop must survive")
    rows = [population.endpoint(v.value, provider) if "use" in v.value else storefronts.storefront(v.value, provider) for v in entries]
    require([r["id"] for r in rows] == sorted({report["home"], report["store"]})
            and len({tuple(r["chunk"]) for r in rows}) == 2 and len({(r["country"], r["city"]) for r in rows}) == 1
            and all(list(r["chunk"]) in report["chunks"] for r in rows), "Original receiver premises were duplicated, moved or substituted")
    canonical = f"native_storefront_manifest_v3\n{report['infrastructure']}\n{provider}\n" + "".join(r["commissioner"]+"\n"+r["canonical"] for r in rows)
    require(hashlib.sha256(canonical.encode()).hexdigest() == tag(registry, "fingerprint", 8), "Original receiver native receipt bytes changed")
    native_home = next(r for r in rows if r["id"] == report["home"])
    require(native_home.get("kind") == "HOUSE", "A foreign original property replaced the receiver's physical home")
    home_entry = next(v.value for v in entries if "use" in v.value)
    selected = fresh["observations"]["native_home_attempts"][-1]
    require(selected["lot"] == tag(home_entry, "lot", 8) and selected["chunk"] == list(native_home["chunk"]),
            "Selected HouseLot metadata differs from the actual original home receipt")
    shop_entry = next(v.value for v in entries if "use" not in v.value)
    x, y, z = storefronts.tellus_position(tag(shop_entry, "door", 4));dx, dz = population.DIRECTIONS[tag(shop_entry, "outward", 8)]
    require(fresh["observations"]["original_employee_qualification"]["store_entrance"] == [x+dx, y, z+dz],
            "Observed commute destination differs from its actual original store receipt")
    verify_employee_owners(city, native_home, report, fresh)


def verify_intake_owners(food: dict, city: dict, report: dict) -> None:
    """Check actual decoded original owners, not a receipt in the probe alone."""
    mode = commodity_mode(report)
    business = [b for b in city["businesses"] if b.get("facility") == report["store"]]
    require(len(business) == 1 and report["receiver"] in business[0]["employees"],
            "Original destination employee was replaced in the actual primary")
    last = report["deliveries"][-1]
    require(last.get("commodity") in MODES[mode], "Original receipt commodity differs from the declared fixture")
    good = GOODS[last["commodity"]]
    expected = {"sequence": last["sequence"], "source": last["source"], "destination": last["destination"],
                "commodity": last["commodity"], "quantity": last["quantity"], "payment": last["invoice"],
                "position": last["position"]}
    if mode == "food":
        receipt = {"shipmentSequence": last["sequence"], "source": last["source"], "destination": last["destination"],
                   "good": good, "quantity": last["quantity"], "payment": last["invoice"]}
        require(same_json(business[0].get("lastFoodIntake"), receipt), "Original receiver primary lacks the exact food receipt")
        acknowledged = food.get("citySupplyAcknowledgements", {}).get(report["store"])
    else:
        supplier = {"version": 1, "owner": "FOOD_ECONOMY", "source": last["source"]}
        receipt = {"version": 1, "sequence": last["sequence"], "supplier": supplier, "destination": last["destination"],
                   "good": good, "commodity": last["commodity"], "quantity": last["quantity"], "payment": last["invoice"]}
        require(same_json(business[0].get("finiteGoodsIntakes", {}).get(good), receipt),
                "Original receiver primary lacks the exact typed finite-goods receipt")
        matching = [r for b in city["businesses"] for r in b.get("finiteGoodsIntakes", {}).values()
                    if same_json(r.get("supplier"), supplier)]
        require(all(type(r.get("sequence")) is int and 0 < r["sequence"] <= last["sequence"] for r in matching)
                and sum(r["sequence"] == last["sequence"] for r in matching) == 1,
                "The source-wide original finite-goods watermark is conflicting or duplicated")
        acknowledged = food.get("cityGoodsAcknowledgements", {}).get(last["source"])
    require(same_json(acknowledged, expected), "Original source primary lacks the complete exact supplier acknowledgement")


def verify_native_checkpoint(directory: Path, report: dict, final: bool) -> None:
    phase = report["phase"];stopped = read(directory / f"regional-food-{phase}-stopped.json")
    require(stopped.get("status") == "passed" and stopped.get("source") == report["source"]
            and stopped.get("process_id") == report["process_id"] and stopped.get("session") == report["session"]
            and stopped.get("report_sha256") == parking.digest(directory / f"regional-food-{phase}.json"), "Native stop does not bind its actual process observations")
    copies = stopped.get("checkpoint_copies_sha256", {});owners = stopped.get("owners_sha256", {})
    require(set(copies) == FIXED_OWNERS and FIXED_OWNERS <= owners.keys(), "Missing original Food, Society or infrastructure primary")
    for name, checksum in copies.items():
        require(DIGEST.fullmatch(checksum) and owners[name] == checksum
                and parking.digest(original(directory / "checkpoints" / phase, name)) == checksum, "Copied original checkpoint bytes differ")
    food_root = tag(read_nbt(directory / "checkpoints" / phase / "data/huntersgates_food_economy.dat", 16*1024*1024), "data", 10)
    food = parse_json(tag(food_root, "economy", 7).decode("utf-8"))
    require(tag(food_root, "enabled", 1) == 1 and food.get("schema") == 2, "Actual original Food primary lacks enabled regional attachments")
    districts = [v.value for v in tag(food_root, "districts", 9)]
    district = [d for d in districts if tag(d, "id", 8) == "regional_native"]
    require(len(district) == 1 and tag(district[0], "commissioned", 1) == 1, "Actual Food primary lacks the normally commissioned district")
    society = tag(read_nbt(directory / "checkpoints" / phase / "data/hunter_society.dat", 128*1024*1024), "data", 10)
    services = tag(society, "huntersgates_society_services", 10)
    city = parse_json(tag(services, "citylife", 7).decode("utf-8"))
    verify_intake_owners(food, city, report)
    fresh = report if phase == "fresh" else read(directory / "regional-food-fresh.json")
    verify_native_employee_checkpoint(directory / "checkpoints" / phase, city, report, fresh)
    trips = [t.value for t in tag(tag(services, "transport", 10), "trips", 9)]
    original_cargo = {freight(j, report["origin"], report["destination_parking"])[0] for j in report["deliveries"]}
    require(not any(tag(t, "cargo", 8) in original_cargo for t in trips), "An acknowledged ticket was not safely retired from the original Society primary")
    if not final:
        receiver = [c for c in city["civilians"] if c.get("id") == report["receiver"]]
        cell = report["closure"]["receiver"]["saved_cell"]
        require(len(receiver) == 1 and receiver[0].get("position") == dict(zip(("x", "y", "z"), cell)),
                "Original CityLife primary did not retain the receiver's observed native cell")
        pending = report["unfinished_journey"];reserved = food.get("shipments", {}).get(pending["shipment"], {})
        attached = reserved.get("regional", {});held = report["closure"]["held"]
        require(reserved.get("quantity") == pending["quantity"] and reserved.get("item") == pending["commodity"]
                and reserved.get("escrow") == 0 and attached.get("phase") == "CARRIER"
                and attached.get("receiver") == report["receiver"] and attached.get("carrier", {}).get("trip") == held["ticket"],
                "Original Food primary lost the exact physical carrier custody during closure")
        matching = [t for t in trips if tag(t, "cargo", 8) == held["cargo"]]
        require(len(matching) == 1 and tag(matching[0], "paid", 4) == held["fare"]
                and tag(matching[0], "elapsed", 4) == held["elapsed"] and tag(matching[0], "physical", 1) == 1,
                "Original Society primary lost or duplicated closed native freight")


def verify(directory: Path, expected_source: str, complete: bool = True, *, build=None, built_runtime=None, runtime_directory=None) -> dict:
    require(directory.is_dir() and not directory.is_symlink(), "Missing original regional fixture directory")
    fresh = read(directory / "regional-food-fresh.json")
    mode = commodity_mode(fresh)
    tree = verify_inputs(directory, expected_source, mode, build=build, built_runtime=built_runtime, runtime_directory=runtime_directory)
    reopen = read(directory / "regional-food-reopen.json") if complete else None
    verify_reports(fresh, reopen, expected_source)
    verify_scene_anchor(read(directory / "regional-food-source.json"), fresh)
    verify_native_checkpoint(directory, fresh, False)
    if reopen is not None:
        prior = read(directory / "regional-food-fresh-stopped.json")
        require(reopen["startup_owner_sha256"] == prior["owners_sha256"], "Cold startup did not verify every exact original owner before native load")
        verify_native_checkpoint(directory, reopen, True)
    return {"schema": 1, "status": "passed", "source": expected_source, "source_tree": tree,
            "commodity_mode": mode, "intake_contract": "food" if mode == "food" else "finite_goods_v1",
            "completed_native_deliveries": 3 if complete else 2, "separate_process_reopen": complete,
            "normal_food_premises": 19, "maximum_chunks": 144,
            "renewable_input_harvest_qualified": False, "abrupt_crash_livestock_consumption_qualified": False,
            "employee_scope": "original native household; autonomous hiring, observed local commute and funded original wages"}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--fresh-only", action="store_true")
    parser.add_argument("--build", type=Path, help="Original isolated Gradle build directory")
    parser.add_argument("--built-runtime", type=Path, help="Original built Society provider JAR")
    parser.add_argument("--runtime-directory", type=Path, help="Exact pinned runtime artifact directory")
    args = parser.parse_args()
    print(json.dumps(verify(args.directory, args.expected_source, not args.fresh_only, build=args.build,
                            built_runtime=args.built_runtime, runtime_directory=args.runtime_directory), indent=2))


if __name__ == "__main__":
    main()
