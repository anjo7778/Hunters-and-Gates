#!/usr/bin/env python3
"""Collect bounded, exact-source automotive evidence using only Python's stdlib.

This collector accepts explicit successful raw runs. It never launches a build,
fetches a dependency, modifies the source checkout, or copies third-party JARs.
The selected three-model profile and expected native methods are intentionally
specific: changed qualification scope requires a reviewed collector update.
"""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import uuid
import xml.etree.ElementTree as ET
import zipfile


COMMON = [
    "nativeSeatSnapshotSurvivesDismountWithoutReleasingAnotherVehicle",
    "actualCivilianTripBoardsItsExistingViewAndSurvivesTheRoutineAndNativeReload",
    "fullCountrySnapshotFitsNativeWireAndPreservesInitialCheckpoints",
    "countryMutationPayloadsPreserveRevisionAndRejectUnboundedInput",
]
MTS_CASES = [
    "actualRegistryVariantsResolveExactlyAndEmitNativeDiscovery",
    "stagingIsUnpublishedAndRealNativeSeatsReleaseOnlyTheirOccupant",
    "nativeCargoAndVariantSurviveEscrowAndMissingPartsFailWithoutDroppingInventory",
    "nativeFactoryQuadAcceleratesSteersAndBrakesWithoutPositionWrites",
    "actualSenderAndSeatGuardNativeControlsCargoAndRevokedKeys",
    "originalRegistrationCollectsStoresAndRejectsCorruptRestoreWithoutProviderFallback",
    "nativeOriginalFleetItemsPreserveStagingPartsAndPassengerSeats",
    "nativeCargoItemImportPreservesFuelAndContentsWithoutDefaultRefill",
    "nativeModernFleetAcceleratesTurnsBothWaysAndBrakes",
    "nativePrivateCarFitsProductionCornersForBothTrafficSides",
    "nativeBusFitsProductionCornersForBothTrafficSides",
    "nativeVanFitsProductionCornersForBothTrafficSides",
    "nativeOriginalItemRegistersOnceAndResaleTransfersTheSameVehicle",
    "nativeCargoInOriginalVehicleBlocksResaleWithoutChangingCustodyOrFunds",
    "publicBusProcurementConsumesOneOriginalAndFiniteCityFunds",
    "nativePublicBusCompletesPaidRoundTripWithItsOriginalPassengerAndCustody",
]
EXPECTED = {
    "all": COMMON + MTS_CASES,
    "core": COMMON + MTS_CASES,
    "none": COMMON + [
        "missingMtsLeavesOriginalCustodyUnchangedAndDoesNotLoadItsClasses",
        "usedCarTransfersOriginalPartsAndFiniteGoldToNativeGuildWithoutCargoDuplication",
        "nativeRoadsideRecoveryPreservesOneCargoBearingVehicleAcrossPaymentClosureReloadAndCollection",
    ],
    "mtr": [
        "twoNativeFerryDepotsShareOneRouteAndEachReturnsWithoutOpposingTraffic",
        "actualNativeTrainRotationWaitsOver240SecondsThenReachesThePublicPlatform",
    ],
}
CORE_PACKS = {
    "mts", "mtsofficialpack", "oamp", "blue_seoul_vehicles", "gtcraft",
    "gtcraft_bodykit", "gtcraft_exterior", "gtcraft_interior", "gtcraft_parts", "gtcraft_rims",
    "iv_tcp_v3_civil", "iv_tcp_v3_parts", "iv_tcp_v3_service", "iv_tcp_v3_txs", "iv_tcp_v3_utility",
    "iv_tpp", "iv_tpp_v4_tests", "unucivil", "unucustom", "unudecor", "unuparts",
}
EXPERIMENTAL_PACKS = {"hypermotors", "blockyrageaftermarket", "blockyragecivil", "blockyrageother", "blockyragestock"}
CATALOG = "addon/src/main/java/com/huntersandgates/transport/vehicle/RoadVehicleCatalog.java"
ITEMS = "addon/src/main/java/com/huntersandgates/transport/vehicle/MtsVehicleItems.java"
STATIC_CANDIDATES = "docs/evidence/global-automotive/exact-mts-24.0.0/positive-stock-candidates.json"
PINS = ["profiles/global-automotive/catalog.json", "profiles/global-automotive/core-smoke-pins.json",
        "profiles/global-automotive/all-smoke-pins.json"]
NATIVE_FILES = ["mts-native-handling.json", "mts-native-fleet-handling.json",
                "mts-native-corners-kia_ray.json", "mts-native-corners-hyundai_new_county.json",
                "mts-native-corners-trin_econobox_van_paneled_root.json", "mts-native-road-roundtrip.json"]
MODEL_KEYS = {
    "SEDAN": '["blue_seoul_vehicles","kia_ray","_white"]',
    "BUS": '["blue_seoul_vehicles","hyundai_new_county",""]',
    "VAN": '["iv_tcp_v3_civil","trin_econobox_van_paneled_root","_purewhite_g"]',
}
SHA256 = re.compile(r"[0-9a-f]{64}\Z")
STRING = r'"(?:\\.|[^"\\])*"'


class EvidenceError(Exception):
    pass


def require(condition, message):
    if not condition:
        raise EvidenceError(message)


def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def file_hash(path: Path) -> dict:
    require(path.is_file() and not path.is_symlink(), f"Missing/nonregular raw artifact: {path}")
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return {"sha256": digest.hexdigest(), "size": path.stat().st_size}


def read_bytes(path: Path, maximum=2 * 1024 * 1024) -> bytes:
    require(path.is_file() and not path.is_symlink(), f"Missing/nonregular input: {path}")
    require(path.stat().st_size <= maximum, f"Input exceeds {maximum}-byte bound: {path}")
    return path.read_bytes()


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, f"Duplicate JSON key: {key}")
        result[key] = value
    return result


def json_bytes(data: bytes):
    def invalid_constant(value):
        raise EvidenceError(f"Non-finite JSON constant: {value}")
    return json.loads(data, object_pairs_hook=unique_object, parse_constant=invalid_constant)


def read_json(path: Path, maximum=2 * 1024 * 1024):
    return json_bytes(read_bytes(path, maximum))


def number(value):
    return type(value) in (int, float) and math.isfinite(value)


def git(repo: Path, *args) -> bytes:
    return subprocess.check_output(["git", "-C", str(repo), *args], stderr=subprocess.PIPE)


def native_input(path: str) -> bool:
    return (path.startswith("addon/src/") and path.endswith((".java", ".json"))) or (
        path.startswith("profiles/global-automotive/") and path.count("/") == 2 and path.endswith(".json")) or path in {
            "addon/build.gradle", "addon/settings.gradle", "addon/gradle.properties"}


def tooling_input(path: str) -> bool:
    return path.startswith(("tools/", "profiles/global-automotive/"))


def committed_sources(repo: Path, source: str):
    require(re.fullmatch(r"[0-9a-f]{40}", source), "--source must be the complete lowercase commit SHA")
    require(git(repo, "rev-parse", "--verify", source + "^{commit}").decode().strip() == source,
            "Requested commit does not exist exactly in this repository")
    paths = git(repo, "ls-tree", "-r", "--name-only", "-z", source).decode().split("\0")
    needed = sorted({p for p in paths if native_input(p) or tooling_input(p) or p == STATIC_CANDIDATES})
    require(CATALOG in needed and ITEMS in needed, "The source has no reviewed native catalog/helpers")
    blobs = {}
    process = subprocess.Popen(["git", "-C", str(repo), "cat-file", "--batch"], stdin=subprocess.PIPE, stdout=subprocess.PIPE)
    try:
        for path in needed:
            require("\n" not in path and "\r" not in path, "Unsupported source filename")
            process.stdin.write(f"{source}:{path}\n".encode()); process.stdin.flush()
            header = process.stdout.readline().decode().strip().split()
            require(len(header) == 3 and header[1] == "blob", f"Not a committed source blob: {path}")
            size = int(header[2]); require(0 <= size <= 32 * 1024 * 1024, f"Source blob too large: {path}")
            content = process.stdout.read(size)
            require(len(content) == size and process.stdout.read(1) == b"\n", f"Truncated git blob: {path}")
            blobs[path] = content
    finally:
        process.stdin.close(); process.stdout.close()
        require(process.wait() == 0, "git cat-file failed")
    def digest(predicate):
        result = hashlib.sha256(); count = 0
        for path in needed:
            if predicate(path):
                result.update(path.encode() + b"\0" + blobs[path] + b"\0"); count += 1
        return result.hexdigest(), count
    native_digest, native_count = digest(native_input)
    tooling_digest, tooling_count = digest(tooling_input)
    return blobs, {
        "git_commit": source, "git_tree": git(repo, "rev-parse", source + "^{tree}").decode().strip(),
        "java_json_profiles_build_sha256": native_digest, "java_json_profiles_build_files": native_count,
        "tooling_profiles_sha256": tooling_digest, "tooling_profiles_files": tooling_count,
        "algorithm": "Sort committed repo-relative paths; SHA256(path UTF-8 + NUL + exact blob bytes + NUL). Native set: addon/src/**/*.java and *.json, top-level automotive profile JSON, addon/build.gradle/settings.gradle/gradle.properties. Tooling set: all tracked tools/ and profiles/global-automotive/ files.",
    }


def parse_qualification(blobs):
    code = blobs[CATALOG].decode()
    constants = {name: json.loads(value) for name, value in re.findall(r'public static final String (\w+)\s*=\s*(' + STRING + r')\s*;', code)}
    constants.update({name: int(value.replace("_", "")) for name, value in re.findall(
        r'(?:private|public) static final int (\w+)\s*=\s*([\d_]+)\s*;', code)})
    def token(value):
        value = value.strip()
        if value.startswith('"'): return json.loads(value)
        require(value in constants, f"Unreviewed Java constant expression: {value}")
        return constants[value]
    pack_pins = {}
    for name, pack, size, digest in re.findall(r'public static final PackPin (\w+)\s*=\s*new PackPin\(\s*([^,]+),\s*([\d_]+),\s*([^\)]+)\);', code):
        pack_pins[name] = {"packId": token(pack), "size": int(size.replace("_", "")), "sha256": token(digest)}
    require(len(pack_pins) == 3, "Expected the three reviewed physical content-pack sources")
    expression = re.search(r'public static final String PROFILE\s*=\s*digest\((.*?)\);', code, re.S)
    require(expression is not None, "Missing qualification profile digest")
    expr = expression.group(1); parts = []; position = 0
    expression_token = re.compile(r'\s*(' + STRING + r'|[A-Z][A-Z_0-9]*(?:\.sha256\(\))?)\s*(\+|$)')
    while position < len(expr):
        match = expression_token.match(expr, position)
        require(match is not None, "Unsupported profile digest expression; review collector instead of guessing")
        term = match.group(1)
        parts.append(pack_pins[term[:-9]]["sha256"] if term.endswith(".sha256()") else str(token(term)))
        position = match.end()
    profile_text = "".join(parts)
    require(profile_text.startswith("huntersgates:native-road:3\n"), "Final qualification must be the reviewed profile v3")
    require(constants.get("QUALIFIED_GRADE_BASIS_POINTS") == 1250, "Final catalog grade must match the 1250-basis-point trials")
    entries = {}
    pattern = (r'public static final Entry (\w+)\s*=\s*entry\((\w+),\s*List\.of\(([^)]*)\),\s*'
               + '(' + STRING + r'),\s*(' + STRING + r'),\s*(' + STRING + r'),\s*([\d_]+),\s*(\d+),\s*'
               + r'Set\.of\(([^)]*)\),\s*([\d_]+)\);')
    for name, primary, sources, system, variant, display, price, seats, roles, width in re.findall(pattern, code, re.S):
        require(primary in pack_pins, "Unknown model source pin")
        key_tuple = [pack_pins[primary]["packId"], json.loads(system), json.loads(variant)]
        key = json.dumps(key_tuple, separators=(",", ":"), ensure_ascii=False)
        required_pins = [pack_pins[value.strip()] for value in sources.split(",")]
        entries[name] = {
            "native_key": key, "native_identity": key_tuple, "model": "huntersgates_mts:" + sha(key.encode()),
            "display_name": json.loads(display), "price": int(price.replace("_", "")), "passenger_seats": int(seats),
            "source_packs": required_pins, "width_reservation_milliblocks": int(width.replace("_", "")),
            "maximum_grade_basis_points": 1250, "roles": re.findall(r'RegionalVehicleSelector\.Role\.(\w+)', roles),
        }
    require({name: row["native_key"] for name, row in entries.items()} == MODEL_KEYS, "Catalog model scope differs from the exact reviewed three tuples")
    helper = blobs[ITEMS].decode().split("private static Map<String, Profile> profiles() {", 1)[1].split("return Map.copyOf(result);", 1)[0]
    slot_maps = {name: {} for name in re.findall(r'Map<Integer, String> (\w+) = new LinkedHashMap<>\(\);', helper)}
    for name, index, identity in re.findall(r'(\w+)\.put\((\d+),\s*(' + STRING + r')\);', helper):
        require(int(index) not in slot_maps[name], "Duplicate reviewed part slot")
        slot_maps[name][int(index)] = json.loads(identity)
    for name, first, last, identity in re.findall(r'putSlots\((\w+),\s*(\d+),\s*(\d+),\s*(' + STRING + r')\);', helper):
        for index in range(int(first), int(last) + 1):
            require(index not in slot_maps[name], "Duplicate reviewed part range")
            slot_maps[name][index] = json.loads(identity)
    matched = set()
    for name, slots, wheels, seats, cargo_slot, cargo_part in re.findall(
            r'result\.put\(RoadVehicleCatalog\.(\w+)\.nativeKey\(\),\s*new Profile\(Map\.copyOf\((\w+)\),\s*(\d+),\s*(\d+),\s*(-?\d+),\s*(' + STRING + r')\)\);', helper):
        require(name in entries and int(seats) == entries[name]["passenger_seats"], "Profile/catalog seating mismatch")
        row = entries[name]; row["factory_parts"] = [{"slot": n, "native_identity": identity.split(":")} for n, identity in sorted(slot_maps[slots].items())]
        row["wheels"] = int(wheels); row["optional_cargo"] = None; matched.add(name)
        if int(cargo_slot) >= 0:
            require(name == "VAN" and int(cargo_slot) == 19 and json.loads(cargo_part) == "iv_tpp:trin_crate1:", "Unexpected optional loadout scope")
            row["optional_cargo"] = {"slot": 19, "native_identity": ["iv_tpp", "trin_crate1", ""], "inventory_slots": 27,
                                     "factory_default": False, "requires_actual_original_part": True}
        for part in row["factory_parts"]:
            require(len(part["native_identity"]) == 3, "Part identity is not canonical")
            require(part["native_identity"][0] in {p["packId"] for p in row["source_packs"]} | {"mts"}, "A factory part source is unpinned")
    require(matched == set(entries), "Incomplete reviewed factory profiles")
    return {"profile_version": 3, "profile_id": sha(profile_text.encode()), "profile_digest_input": profile_text,
            "engine_sha256": constants["ENGINE_SHA"], "models": entries, "pack_pins": list(pack_pins.values())}


def parse_xml(path: Path):
    data = read_bytes(path, 4 * 1024 * 1024)
    require(b"<!DOCTYPE" not in data and b"<!ENTITY" not in data, f"Unexpected XML entity declaration: {path}")
    root = ET.fromstring(data); cases = list(root.iter("testcase"))
    require(cases, f"Empty XML is not passing evidence: {path}")
    require(not any(case.find(tag) is not None for case in cases for tag in ("failure", "error", "skipped")), f"Failed/skipped test in {path}")
    for suite in root.iter("testsuite"):
        for field in ("failures", "errors", "skipped"):
            require(int(suite.get(field, "0")) == 0, f"Nonzero XML {field}: {path}")
    return cases


def verify_receipt(directory: Path, source: str, fingerprints, required_task: str):
    receipt = read_json(directory / "source.json")
    require(receipt.get("source") == source and receipt.get("source_unchanged") is True, f"Wrong/changed source: {directory}")
    for field in ("gradle_exit_code", "verified_exit_code"):
        require(type(receipt.get(field)) is int and receipt[field] == 0, f"Run is not successful ({field}): {directory}")
    require(receipt.get("timed_out") is False, f"Missing/failed deadline receipt: {directory}")
    require(receipt.get("java_resource_source_sha256_before") == fingerprints["java_json_profiles_build_sha256"]
            == receipt.get("java_resource_source_sha256_after"), f"Receipt differs from actual committed source contents: {directory}")
    require(required_task in receipt.get("tasks", []), f"Receipt did not run {required_task}: {directory}")
    return receipt


def verify_log(path: Path):
    require(path.stat().st_size <= 128 * 1024 * 1024, f"Unbounded raw log: {path}")
    text = read_bytes(path, 128 * 1024 * 1024).decode(errors="replace")
    require(not re.search(r"HG_NATIVE_FAILURE\s+\w+|---- Minecraft Crash Report ----", text), f"Native failure/crash in accepted run: {path}")
    return file_hash(path)


def verify_registry(directory, label, source, qualification):
    path = directory / "mts-native-registry.json"; data = read_json(path, 64 * 1024 * 1024)
    require(data.get("source") == source and data.get("cohort") == label and data.get("cohort_isolation_verified") is True, "Registry source/cohort/isolation mismatch")
    require(data.get("engine_sha256") == qualification["engine_sha256"] and data.get("engine_size") == 6131756, "Registry engine pin mismatch")
    expected_packs = CORE_PACKS | (EXPERIMENTAL_PACKS if label == "all" else set())
    require(set(data.get("native_pack_ids", [])) == expected_packs and len(data["native_pack_ids"]) == len(expected_packs), "Native pack discovery violates cohort isolation")
    vehicles = data.get("vehicles", []); require(len(vehicles) == data.get("vehicle_variant_count") > 0, "Registry count mismatch")
    identities = {}; packs = {pack: {"models": set(), "variants": 0, "road_candidates": 0} for pack in expected_packs}
    for vehicle in vehicles:
        identity = tuple(vehicle.get(key) for key in ("pack_id", "system_name", "sub_name"))
        require(all(isinstance(x, str) for x in identity) and identity not in identities, "Missing/duplicate exact registry variant")
        require(identity[0] in expected_packs and vehicle.get("native_driving_qualified") is False, "Discovery report cannot approve vehicle driving")
        identities[identity] = vehicle; p = packs[identity[0]]; p["models"].add(identity[1]); p["variants"] += 1
        require(type(vehicle.get("road_candidate")) is bool, "Unspecified road-candidate semantics")
        p["road_candidates"] += vehicle["road_candidate"]
    require(sum(p["road_candidates"] for p in packs.values()) == data.get("road_candidate_count"), "Registry candidate count mismatch")
    for entry in qualification["models"].values():
        require(tuple(entry["native_identity"]) in identities, "A qualified tuple is absent from this actual registry")
        actual = identities[tuple(entry["native_identity"])]["part_slots"]
        reviewed = {p["slot"]: p["native_identity"] for p in entry["factory_parts"]}
        for slot, definition in enumerate(actual):
            default = definition.get("default_part")
            if slot in reviewed:
                pack, system, variant = reviewed[slot]
                require(default in {f"{pack}:{system}{variant}", f"{pack}:{system}:{variant}"}, "Actual factory default differs from the reviewed canonical part")
            else: require(default is None, "Unreviewed actual factory part")
        require(sum(actual[slot].get("controller") is True for slot in reviewed) == 1, "Missing/extra native controller")
    summary = {k: data[k] for k in ("schema", "scope", "source", "cohort", "cohort_isolation_verified", "engine_sha256", "engine_size",
                                    "vehicle_variant_count", "road_candidate_count", "native_pack_ids", "native_pack_fault_map_raw", "native_pack_fault_map_semantics")}
    summary["native_driving_qualified_variants_in_discovery"] = 0
    summary["raw_registry"] = file_hash(path)
    summary["packs"] = [{"pack_id": pack, "vehicle_models": len(row["models"]), "vehicle_variants": row["variants"],
                          "road_candidate_variants": row["road_candidates"]} for pack, row in sorted(packs.items())]
    return summary, set(identities)


def pin_set(pins):
    return {(row["packId"], row["size"], row["sha256"]) for row in pins}


def verify_motion(directory, qualification):
    reports = {name: read_json(directory / name) for name in NATIVE_FILES}
    for name, report in reports.items():
        require(report.get("engine_sha256") == qualification["engine_sha256"], f"Wrong engine in {name}")
    fleet = reports["mts-native-fleet-handling.json"]
    require(fleet.get("schema", 0) >= 3 and fleet.get("result") == "passed" and not fleet.get("failure"), "Fleet handling did not complete")
    expected = {entry["native_key"]: entry for entry in qualification["models"].values()}
    models = fleet.get("models", []); require(len(models) == 3 and {m.get("native_key") for m in models} == set(expected), "Fleet handling must contain exactly the reviewed three originals")
    require(pin_set(fleet["source_packs"]) == pin_set(qualification["pack_pins"]), "Fleet source pin mismatch")
    measured = {}
    for model in models:
        entry = expected[model["native_key"]]
        require(model.get("phase") == 5 and model.get("is_creative") is False and model.get("observed_airborne_before_ground_contact") is True, "Incomplete native physical trial")
        require(0 < model["fuel_end"] < model["fuel_start"] and model["max_ascent"] > 3.5 and model["max_speed"] > .05, "Missing finite native fuel/ascent/motion evidence")
        require(model["grade_basis_points"] == 1250 and model["physical_collision_box_count"] > 0, "Wrong grade/collision contract")
        require(all(number(model["dimensions"][n]) and model["dimensions"][n] > 0 for n in ("width", "height", "length")), "Invalid physical dimensions")
        require(model["dimensions"]["width"] * 1000 <= entry["width_reservation_milliblocks"], "Physical model exceeds declared road width")
        require(model.get("engines") and all(e["total_fuel_consumption"] > 0 for e in model["engines"]), "Nonpositive native engine consumption")
        require(pin_set(model["source_packs"]) == pin_set(entry["source_packs"]) and len(model.get("trace", [])) > 2, "Incomplete per-model handling evidence")
        measured[model["native_key"]] = {key: value for key, value in model.items() if key != "trace"}
        corners = reports["mts-native-corners-" + entry["native_identity"][1] + ".json"]
        require(corners.get("native_key") == entry["native_key"] and pin_set(corners["source_packs"]) == pin_set(entry["source_packs"]), "Corner identity/source mismatch")
        require(len(corners.get("runs", [])) == 2 and {r["lane_offset"] for r in corners["runs"]} == {-2, 2}, "Both traffic sides were not exercised")
        require(all(r["route_distance"] > 0 and r["ticks"] > 0 and len(r.get("trace", [])) > 2 for r in corners["runs"]), "Empty corner trace")
    quad = reports["mts-native-handling.json"]
    require(quad.get("native_key") == '["mtsofficialpack","quad","_white"]' and quad.get("ticks") == 160
            and quad.get("max_speed", 0) > .05 and len(quad.get("trace", [])) > 2, "Missing baseline native adapter motion")
    trip = reports["mts-native-road-roundtrip.json"]
    require(trip.get("schema", 0) >= 2 and trip.get("result") == "passed" and not trip.get("failure"), "Production bus round trip failed")
    require(trip.get("native_key") == MODEL_KEYS["BUS"] and trip.get("pack_sha256") == qualification["models"]["BUS"]["source_packs"][0]["sha256"], "Round-trip original/source mismatch")
    require(trip.get("route_grade_basis_points") == [1250, 1250] and trip.get("corner_rise_blocks") == 4, "Production round trip did not exercise the approved grade")
    for key in ("registration", "body_uuid", "native_uuid"): uuid.UUID(trip[key])
    arrivals = trip.get("arrivals", []); require(len(arrivals) == 2 and [r["leg"] for r in arrivals] == [0, 1], "Both paid arrivals are required")
    require(trip.get("observations") and trip["fuel_start"] > trip["fuel_end"] > 0, "Missing observed native bus travel/fuel")
    start = trip["accounting_start"]; previous_fuel = trip["fuel_start"]
    for index, arrival in enumerate(arrivals, 1):
        grade = arrival["grade"]; account = arrival["accounting"]
        require(grade["basis_points"] == 1250 and grade["ascent"] > 3.5
                and abs(grade["saved_native_y"] - trip["starting_surface_y"]) <= 1, "Native grade/ascent/return-height assertion is absent")
        require(0 < arrival["fuel"] < previous_fuel and 0 < arrival["ticks"] < 1300, "Bus fuel/deadline proof is invalid")
        previous_fuel = arrival["fuel"]
        paid = start["rider_gold"] - account["rider_gold"]
        earned = account["combined_public_funds"] - start["combined_public_funds"]
        require(paid == earned == 7 * index and account["ticket_refundable"] == 0 and account["ticket_status"] == "ARRIVED", "Fare conservation is invalid")
        require(account["public_balance"] + account["transport_revenue_buffer"] == account["combined_public_funds"], "Treasury/buffer sum mismatch")
    require(previous_fuel == trip["fuel_end"] and trip["accounting_end"] == arrivals[-1]["accounting"], "Final bus summary differs from its actual arrival")
    return reports, measured


def pairs(values, name):
    result = {}
    for value in values:
        require("=" in value, f"{name} needs LABEL=PATH")
        label, path = value.split("=", 1)
        require(label and label not in result, f"Duplicate/empty {name} label")
        result[label] = Path(path).expanduser().resolve()
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--repo", type=Path, required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--run", action="append", default=[], metavar="LABEL=DIR", help="Required labels: all, core, none, mtr")
    parser.add_argument("--junit-run", type=Path, required=True, help="Successful same-source build directory with source.json, junit/, jar-validation.json")
    parser.add_argument("--tooling-run", type=Path, required=True, help="Successful same-source Python/JDK tooling directory")
    parser.add_argument("--console-log", action="append", default=[], metavar="LABEL=FILE", help="Required labels: all, core, none, mtr, build")
    parser.add_argument("--output", type=Path, required=True, help="Must not already exist; publication is atomic after all checks")
    parser.add_argument("--verify-only", action="store_true", help="Validate everything without creating the output directory")
    args = parser.parse_args()
    repo = args.repo.resolve(); runs = pairs(args.run, "--run"); logs = pairs(args.console_log, "--console-log")
    require(set(runs) == set(EXPECTED), "Provide exactly all/core/none/mtr run directories")
    require(set(logs) == set(EXPECTED) | {"build"}, "Provide exactly all/core/none/mtr/build console logs")
    require(len(set(runs.values())) == len(runs), "A raw run cannot stand in for multiple cohorts")
    require(not args.output.exists(), "Output exists; choose a new evidence directory instead of overwriting")
    blobs, fingerprints = committed_sources(repo, args.source)
    qualification = parse_qualification(blobs)
    declarations = set()
    for path, data in blobs.items():
        if path.startswith("addon/src/gameTest/") and path.endswith(".java"):
            declarations.update(re.findall(r'public\s+static\s+void\s+(\w+)\s*\(\s*GameTestHelper\b', data.decode()))
    require(set(sum(EXPECTED.values(), [])) <= declarations, "Expected native methods are missing from this exact source")
    pins = {name: json_bytes(blobs[name]) for name in PINS}
    for name in PINS[1:]:
        indexed = {row["sha256"]: row for row in pins[name]["packs"]}
        require(qualification["engine_sha256"] in indexed and indexed[qualification["engine_sha256"]]["size"] == 6131756, "Engine differs from dependency pins")
        for pin in qualification["pack_pins"]:
            require(pin["sha256"] in indexed and indexed[pin["sha256"]]["size"] == pin["size"], "Qualified pack differs from cohort pins")
    copies = {}; generated = {}; run_summaries = []; identities = {}; measurements = {}
    def retain(source_path, destination):
        content = read_bytes(source_path)
        require(destination not in copies, "Duplicate evidence destination")
        copies[destination] = content
    for label in ("all", "core", "none", "mtr"):
        directory = runs[label]; receipt = verify_receipt(directory, args.source, fingerprints, ":runGameTestServer")
        cohort = "none" if label == "mtr" else label
        require(receipt.get("cohort") == cohort, f"Wrong cohort for {label}")
        cases = parse_xml(directory / "gametest-results.xml"); names = [case.get("name", "").lower() for case in cases]
        expected = {name.lower() for name in EXPECTED[label]}
        require(len(names) == len(expected) and set(names) == expected, f"Exact expected case set not satisfied for {label}: {sorted(names)}")
        result = receipt.get("native_result") or {}
        require(result.get("cases") == len(cases) and Counter(result.get("names", [])) == Counter(names), f"Receipt/XML disagreement for {label}")
        for field in ("failed_or_skipped", "missing_requested_cases", "unexpected_cases", "observed_failure_names", "crash_reports"):
            require(result.get(field) == [], f"Missing/failed native check {label}/{field}")
        require(not list(directory.glob("crash-reports/*.txt")), f"Crash artifacts cannot be accepted: {label}")
        require(expected <= {name.lower() for name in receipt["filter"].split("|")}, "Receipt selector did not request every expected case")
        raw = []
        for relative in ("source.json", "gametest-results.xml", "logs/latest.log"):
            raw.append({"path": relative, **file_hash(directory / relative)})
        verify_log(directory / "logs/latest.log")
        raw.append({"path": str(logs[label]), "role": "full_gradle_native_console", **verify_log(logs[label])})
        retain(directory / "source.json", label + "/source.json")
        retain(directory / "gametest-results.xml", label + "/gametest-results.xml")
        summary = {"label": label, "cohort": cohort, "raw_directory": str(directory), "cases_passed": len(cases),
                   "failed": 0, "skipped": 0, "expected_methods": EXPECTED[label], "source_fingerprint": fingerprints["java_json_profiles_build_sha256"],
                   "raw_artifacts": raw}
        if label in ("all", "core"):
            require(result.get("cohort_isolation_verified") is True, "Native receipt did not verify cohort isolation")
            registry, identities[label] = verify_registry(directory, label, args.source, qualification)
            generated[label + "/registry-summary.json"] = registry
            raw.append({"path": "mts-native-registry.json", **file_hash(directory / "mts-native-registry.json")})
            reports, measurements[label] = verify_motion(directory, qualification)
            for name in NATIVE_FILES:
                retain(directory / name, label + "/" + name); raw.append({"path": name, **file_hash(directory / name)})
            summary.update(vehicle_variants_observed=registry["vehicle_variant_count"], road_candidates_observed=registry["road_candidate_count"],
                           cohort_isolation_verified=True)
        else:
            require(not list(directory.glob("mts-native-*.json")), f"Unexpected MTS artifact in the explicit absent-provider run: {label}")
        run_summaries.append(summary)
    require(identities["core"] <= identities["all"], "Core actual registry is not contained in all-cohort discovery")
    build = args.junit_run.resolve(); build_receipt = verify_receipt(build, args.source, fingerprints, ":test")
    require(":jar" in build_receipt["tasks"] and ":compileGameTestJava" in build_receipt["tasks"], "Final build receipt lacks test compilation/JAR tasks")
    junit_paths = sorted((build / "junit").glob("TEST-*.xml")); require(junit_paths and len(junit_paths) <= 5000, "Missing/unbounded JUnit files")
    junit_rows = []; junit_names = []; junit_digest = hashlib.sha256()
    for path in junit_paths:
        cases = parse_xml(path); metadata = file_hash(path)
        junit_rows.append({"path": "junit/" + path.name, "cases": len(cases), **metadata})
        junit_names.extend((case.get("classname", ""), case.get("name", "")) for case in cases)
        junit_digest.update(path.name.encode() + b"\0" + path.read_bytes() + b"\0")
    require(len(junit_names) == len(set(junit_names)), "Duplicated JUnit testcase identities")
    junit_result = build_receipt.get("junit_result") or {}
    require(junit_result.get("cases") == len(junit_names) > 0 and junit_result.get("failed") == [] and junit_result.get("skipped") == 0, "Actual JUnit results disagree with successful receipt")
    jar_validation = read_json(build / "jar-validation.json")
    require(jar_validation.get("source") == args.source and len(jar_validation.get("artifacts", [])) == 1, "Missing exact-source addon JAR validation")
    artifact = jar_validation["artifacts"][0]; jar = Path(artifact["path"]).resolve()
    require(jar.is_relative_to(build / "artifacts")
            and Path(artifact.get("original_build_path", "")).resolve().is_relative_to(repo / "addon/build/libs")
            and file_hash(jar) == {key: artifact[key] for key in ("sha256", "size")},
            "Preserved source-bound addon JAR no longer matches its build receipt")
    require(artifact.get("required_classes_and_mod_metadata") is True and artifact.get("test_classes_or_vendor_runtime_bundled") is False, "Invalid addon JAR contents receipt")
    with zipfile.ZipFile(jar) as archive:
        names = archive.namelist()
        for name in ("com/huntersandgates/transport/vehicle/MtsRoadBackend.class", "com/huntersandgates/transport/vehicle/MtsVehicleItems.class",
                     "com/huntersandgates/transport/vehicle/RoadVehicleCatalog.class", "META-INF/neoforge.mods.toml"):
            require(name in names, f"Addon JAR lacks {name}")
        require(not any(name.startswith(("minecrafttransportsimulator/", "mcinterface1211/", "com/huntersandgates/test/")) for name in names), "Addon bundles vendor runtime/test classes")
    generated["build/junit-summary.json"] = {"source": args.source, "cases": len(junit_names), "files": len(junit_paths), "failed": 0, "skipped": 0,
        "aggregate_sha256": junit_digest.hexdigest(), "aggregate_algorithm": "Sorted XML filename + NUL + exact XML bytes + NUL", "reports": junit_rows}
    retain(build / "source.json", "build/source.json"); retain(build / "jar-validation.json", "build/jar-validation.json")
    build_summary = {"raw_directory": str(build), "junit_cases_passed": len(junit_names), "junit_xml_files": len(junit_paths),
                     "junit_aggregate_sha256": junit_digest.hexdigest(), "addon_artifact": artifact,
                     "raw_console_log": {"path": str(logs["build"]), **verify_log(logs["build"])}}
    tooling = args.tooling_run.resolve(); tool = read_json(tooling / "source.json")
    require(tool.get("source") == args.source and tool.get("source_unchanged") is True and tool.get("passed") is True, "Tooling receipt is not successful on the exact source")
    require(tool.get("source_sha256_before") == fingerprints["tooling_profiles_sha256"] == tool.get("source_sha256_after"), "Tooling receipt differs from committed tool/profile inputs")
    require(tool.get("patterns") == ["test_mts_*.py", "test_fetch_automotive_dependencies.py"]
            and tool.get("cases") == 22
            and all(tool.get(key) == 0 for key in ("failures", "errors", "skipped")),
            "Tooling did not complete the reviewed 22-case acquisition/pinning/API suite without skips")
    tool_log = read_bytes(tooling / "unittest.log", 8 * 1024 * 1024).decode()
    counts = re.findall(r'^Ran (\d+) tests? in ', tool_log, re.M)
    require(counts == [str(tool["cases"])] and tool_log.rstrip().endswith("OK") and "... skipped " not in tool_log, "Tooling log does not corroborate its receipt")
    retain(tooling / "source.json", "tooling/source.json")
    tooling_summary = {"cases_passed": tool["cases"], "source_fingerprint": fingerprints["tooling_profiles_sha256"],
                       "raw_directory": str(tooling), "raw_log": {"path": "unittest.log", **file_hash(tooling / "unittest.log")}}
    current = {"schema": 1, "source": args.source, "profile_version": qualification["profile_version"], "profile_id": qualification["profile_id"],
               "scope": "Exactly three native identity tuples and reviewed installed loadouts; actual server physics, finite original custody and paid production bus travel. No rendered-client or whole-pack approval.",
               "engine_sha256": qualification["engine_sha256"], "source_fingerprint": fingerprints["java_json_profiles_build_sha256"],
               "native_driving_qualified_tuple_count": 3, "models": []}
    corner_methods = {"SEDAN": "nativePrivateCarFitsProductionCornersForBothTrafficSides", "BUS": "nativeBusFitsProductionCornersForBothTrafficSides", "VAN": "nativeVanFitsProductionCornersForBothTrafficSides"}
    for name, entry in qualification["models"].items():
        row = dict(entry); row["qualified_traffic_sides"] = ["LEFT", "RIGHT"]
        row["observed_handling"] = {label: measurements[label][entry["native_key"]] for label in ("all", "core")}
        row["evidence"] = [{"cohort": label, "xml": label + "/gametest-results.xml", "staging_seats_case": "nativeOriginalFleetItemsPreserveStagingPartsAndPassengerSeats",
                            "handling_case": "nativeModernFleetAcceleratesTurnsBothWaysAndBrakes", "handling_artifact": label + "/mts-native-fleet-handling.json",
                            "corner_case": corner_methods[name], "corner_artifact": label + "/mts-native-corners-" + entry["native_identity"][1] + ".json"} for label in ("all", "core")]
        if name == "BUS": row["production_roundtrip_evidence"] = [{"case": "nativePublicBusCompletesPaidRoundTripWithItsOriginalPassengerAndCustody", "artifact": label + "/mts-native-road-roundtrip.json"} for label in ("all", "core")]
        if name == "VAN":
            row["optional_cargo"]["evidence_cases"] = ["nativeCargoItemImportPreservesFuelAndContentsWithoutDefaultRefill", "nativeCargoInOriginalVehicleBlocksResaleWithoutChangingCustodyOrFunds"]
            row["optional_cargo"]["scope"] = "Actual supplied native installation, 27-slot capacity, saved original fuel/cargo custody and resale refusal. Recorded handling traces use the factory vehicle loadout."
        current["models"].append(row)
    generated["qualification.json"] = current
    for path in PINS + [STATIC_CANDIDATES]: copies["inputs/" + Path(path).name] = blobs[path]
    copies["inputs/RoadVehicleCatalog.java"] = blobs[CATALOG]
    copies["inputs/MtsVehicleItems.java"] = blobs[ITEMS]
    generated["expected-cases.json"] = EXPECTED
    collector = Path(__file__).resolve(); copies["collect_native_automotive_evidence.py"] = collector.read_bytes()
    manifest = {"schema": 1, "source": args.source, "source_fingerprints": fingerprints,
                "scope": "Source-bound final candidate evidence for the exact three-model profile and retained transport regressions",
                "qualification": "qualification.json", "qualification_profile_id": qualification["profile_id"], "runs": run_summaries,
                "build": build_summary, "tooling": tooling_summary,
                "raw_artifacts_not_copied": "Full native registry, native/Gradle logs, all JUnit XML and addon JAR are hashed and referenced; no third-party binaries are included.",
                "collector_sha256": sha(collector.read_bytes()), "collection_arguments": {"repo": str(repo), "source": args.source,
                    "runs": {label: str(path) for label, path in runs.items()}, "junit_run": str(build), "tooling_run": str(tooling),
                    "console_logs": {label: str(path) for label, path in logs.items()}}}
    for name, value in generated.items(): copies[name] = (json.dumps(value, indent=2, sort_keys=True, allow_nan=False) + "\n").encode()
    native_total = sum(row["cases_passed"] for row in run_summaries)
    readme = f'''# Exact-source native automotive qualification

Source: `{args.source}`. Qualification profile v3: `{qualification['profile_id']}`.

This bundle was generated only after all explicit raw receipts, actual XML,
committed source fingerprints and required native artifacts passed validation.

| Runtime | Actual passing native cases | Failures/skips |
| --- | ---: | ---: |
''' + "".join(f"| {row['label']} | {row['cases_passed']} | 0 / 0 |\n" for row in run_summaries) + f'''
There are **{native_total} native case executions**, **{len(junit_names)} JUnit
cases** across {len(junit_paths)} XML files, and **{tool['cases']} tooling cases**.
Core and all discovery are independently isolated. Registry counts remain
discovery observations: `qualification.json` authorizes only the three exact
native tuples and reviewed installed loadouts described there.

The paid production bus test covers actual graded outbound/return travel,
original passenger identity, native UUID/parts/fuel custody, and conservation
of each fare across the treasury and transient revenue account. Both traffic
sides and 1:8 ascent/descent are covered by the separate native handling trials.
The optional supplied Trin crate's installation/custody scope is explicit in
the qualification record. No rendered-client or complete-pack acceptance is
implied, and historical discovery/review records were not overwritten.

The focused existing-MTR regression covers native ferry return dispatch and
train rotation after more than 240,000 ms of native timetable clock, advanced
by the actual Minecraft-owned 50 ms quanta. It is not a claim about elapsed
wall-clock test duration or complete rendered rail/ferry/air acceptance.

`manifest.json` hashes the full raw logs, registry, JUnit reports and built
addon artifact. Bounded actual XML, source receipts, traces, dependency pins,
qualification source metadata and compact registry summaries are retained.
The raw dependency-pin files preserve their original historical smoke labels;
the current-source acceptance authority is the separate qualification record.

Reproduce using the included collector with the explicit paths recorded in
`manifest.json` under `collection_arguments`. No latest-run guessing is used.
'''
    copies["README.md"] = readme.encode()
    total = sum(len(content) for content in copies.values())
    require(total <= 12 * 1024 * 1024 and all(len(content) <= 2 * 1024 * 1024 for content in copies.values()), "Bounded evidence output would be too large")
    manifest["retained_artifacts"] = [{"path": name, "sha256": sha(content), "size": len(content)} for name, content in sorted(copies.items())]
    copies["manifest.json"] = (json.dumps(manifest, indent=2, sort_keys=True, allow_nan=False) + "\n").encode()
    summary = {"source": args.source, "native_cases": native_total, "junit_cases": len(junit_names), "tooling_cases": tool["cases"],
               "qualified_native_tuples": 3, "retained_bytes": sum(map(len, copies.values())), "verified": True}
    if not args.verify_only:
        output = args.output.resolve(); output.parent.mkdir(parents=True, exist_ok=True)
        stage = Path(tempfile.mkdtemp(prefix=".automotive-evidence-", dir=output.parent))
        try:
            for name, content in copies.items():
                destination = stage / name; destination.parent.mkdir(parents=True, exist_ok=True); destination.write_bytes(content)
            require(not output.exists(), "Output appeared during collection; refusing overwrite")
            stage.rename(output)
        finally:
            if stage.exists(): shutil.rmtree(stage)
        summary["output"] = str(output)
    print(json.dumps(summary, sort_keys=True))


if __name__ == "__main__":
    try:
        main()
    except (EvidenceError, OSError, ValueError, KeyError, TypeError, ET.ParseError, subprocess.CalledProcessError) as error:
        print(f"Evidence collection refused: {error}", file=sys.stderr)
        sys.exit(1)
