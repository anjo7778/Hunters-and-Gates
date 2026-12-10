"""Verify actual generated household/service blocks and original stopped owners.

The unchanged full construction verifier remains mandatory. Reopen acceptance
also reads an immutable export of the stopped fresh world; that export is
evidence only and is never used to launch a server. This proves generated
fixtures, property/population ownership and persistence, not paid actions,
resident sleep, physical passenger journeys or complete city acceptance.
"""
from __future__ import annotations

import argparse
from datetime import datetime
import json
from pathlib import Path
import re

import verify_city_construction_native as construction
from verify_confirmed_cargo_restart import nbt, region_chunk
from verify_development_restart import bounded, digest, exact_uuid, require
from verify_residence_restart import LAYOUTS, block_state, chunk_key, identity

KINDS = ("APARTMENT", "HOUSE", "BUS_TERMINAL", "TRAINING_CENTER")
DIMENSIONS = {"APARTMENT": (32, 32), "HOUSE": (16, 16),
              "BUS_TERMINAL": (32, 48), "TRAINING_CENTER": (48, 48)}
TEMPLATE = "modern_furnished_v6_households"
SHA = re.compile(r"[0-9a-f]{64}")
RECORD_KEYS = {"schema", "plan_sha256", "mode", "pid", "process_started", "fresh_unready", "facilities"}
FACILITY_KEYS = {"facility", "kind", "template", "country", "city", "ready", "property_registered",
                 "native_chunks", "households", "fixtures"}
PROCESS_FIELDS = {"mode", "pid", "process_started", "fresh_unready"}
SOCIETY = "data/hunter_society.dat"
INFRASTRUCTURE = "data/huntersgates_infrastructure.dat"


def _object_pairs(pairs: list) -> dict:
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON evidence field: " + key)
        result[key] = value
    return result


def _json(value: bytes) -> dict:
    result = json.loads(value, object_pairs_hook=_object_pairs,
                        parse_constant=lambda value: (_ for _ in ()).throw(ValueError("Nonfinite JSON evidence")))
    require(type(result) is dict, "Native evidence must be a JSON object")
    return result


def _integer(value: object, low: int, high: int, label: str) -> int:
    require(type(value) is int and low <= value <= high, "Invalid " + label)
    return value


def _position(value: object) -> list:
    require(type(value) is list and len(value) == 3, "Invalid native fixture position")
    for number, low, high in zip(value, (-2_000_000, -64, -2_000_000), (2_000_000, 319, 2_000_000)):
        _integer(number, low, high, "native fixture coordinate")
    return value


def _moment(value: object) -> datetime:
    require(type(value) is str and 20 <= len(value) <= 40 and value.endswith("Z"), "Missing native process start")
    try:
        result = datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError as error:
        raise ValueError("Malformed native process start") from error
    require(result.tzinfo is not None, "Native process start lacks a timezone")
    return result


def _expected_households(facility: str, kind: str) -> list:
    count = 12 if kind == "APARTMENT" else 1 if kind == "HOUSE" else 0
    return sorted(({"id": identity("household:" + facility + ":" + str(unit)),
                    "members": [identity("civilian:" + facility + ":" + str(unit) + ":" + str(member))
                                for member in range(2)]} for unit in range(count)), key=lambda row: row["id"])


def functional_record(data: dict, reopen: bool) -> dict:
    row = data.get("functional_buildings")
    require(type(row) is dict and set(row) == RECORD_KEYS and type(row["schema"]) is int and row["schema"] == 1,
            "Missing exact functional-building schema")
    require(type(row["plan_sha256"]) is str and SHA.fullmatch(row["plan_sha256"]), "Missing functional plan identity")
    active = [item for item in data.get("checks", []) if item.get("name") == "existing_owners_and_final_native_grades_active"]
    require(len(active) == 1 and active[0].get("infrastructure") == row["plan_sha256"], "Functional plan differs from original construction owner")
    require(row["mode"] == ("reopen" if reopen else "fresh") and row["fresh_unready"] is (not reopen),
            "Wrong functional persistence mode or original unready observation")
    _integer(row["pid"], 1, 2**63 - 1, "native process ID")
    _moment(row["process_started"])
    facilities = row["facilities"]
    require(type(facilities) is list and len(facilities) == len(KINDS), "Exactly four ordered generated facilities are required")
    seen = set()
    for expected_kind, facility in zip(KINDS, facilities):
        require(type(facility) is dict and set(facility) == FACILITY_KEYS and facility["kind"] == expected_kind,
                "Missing, reordered or unknown functional facility")
        country = _integer(facility["country"], 0, 31, "facility country")
        city = _integer(facility["city"], 0, 8, "facility city")
        key = facility["facility"]
        require(type(key) is str and re.fullmatch(r"f/" + str(country) + "/" + str(city) + "/" + expected_kind.lower() + r"/[0-9]{1,2}", key),
                "Facility does not retain its original typed site identity")
        require(key not in seen and (expected_kind != "HOUSE" or key.endswith("/1")), "Duplicate facility or wrong occupied house")
        seen.add(key)
        require(facility["template"] == (TEMPLATE if expected_kind in KINDS[:2] else "modern_furnished_v4"),
                "Generated facility template policy changed")
        require(facility["ready"] is True and facility["property_registered"] is True, "Metadata-only facility cannot claim readiness or property registration")
        chunks = facility["native_chunks"]
        require(type(chunks) is list and 1 <= len(chunks) <= 16, "Missing bounded original facility chunks")
        for chunk in chunks:
            require(type(chunk) is list and len(chunk) == 2, "Invalid native chunk coordinate")
            for number in chunk:
                _integer(number, -125_000, 125_000, "native chunk coordinate")
        require(len({tuple(chunk) for chunk in chunks}) == len(chunks), "Duplicate native facility chunk")
        households = facility["households"]
        require(households == _expected_households(key, expected_kind), "Original household UUIDs, member order or population changed")
        for family in households:
            require(type(family) is dict and set(family) == {"id", "members"}, "Unknown household observation fields")
            exact_uuid(family["id"])
            for member in family["members"]:
                exact_uuid(member)
        fixtures = facility["fixtures"]
        count = 60 if expected_kind == "APARTMENT" else 5 if expected_kind == "HOUSE" else 1
        require(type(fixtures) is list and len(fixtures) == count, "Incomplete generated fixture inventory")
        for fixture in fixtures:
            require(type(fixture) is dict and set(fixture) == {"kind", "position", "block", "properties"}, "Unknown native fixture observation")
            _position(fixture["position"])
            require(type(fixture["properties"]) is dict and all(type(k) is type(v) is str for k, v in fixture["properties"].items()),
                    "Malformed native block properties")
        require(len({tuple(fixture["position"]) for fixture in fixtures}) == len(fixtures), "Duplicate native fixture cell")
    return row


def _fixture(kind: str, position: list) -> dict:
    if kind in ("bed_head", "bed_foot"):
        block = "minecraft:light_blue_bed"
        properties = {"facing": "south", "occupied": "false", "part": kind.removeprefix("bed_")}
    elif kind == "barrel":
        block = "minecraft:barrel"
        properties = {"facing": "up", "open": "false"}
    else:
        block = "minecraft:lectern"
        properties = {"facing": "north", "has_book": "false", "powered": "false"}
    return {"kind": kind, "position": position, "block": block, "properties": properties}


def expected_fixtures(facility: dict) -> list:
    """Expected authored cells are derived from the saved original reservation."""
    x, y, z = facility["min_x"], facility["y"] + 1, facility["min_z"]
    kind = facility["kind"]
    result = []
    layouts = [(floor, layout[4], layout[5], layout[6], layout[7]) for floor in range(3) for layout in LAYOUTS]
    if kind == "HOUSE":
        layouts = [(0, 5, 7, 5, 10)]
    if kind in KINDS[:2]:
        for floor, bed_x, head_z, storage_x, storage_z in layouts:
            for offset in (0, 3):
                result.append(_fixture("bed_head", [x + bed_x + offset, y + 5 * floor, z + head_z]))
                result.append(_fixture("bed_foot", [x + bed_x + offset, y + 5 * floor, z + head_z - 1]))
            result.append(_fixture("barrel", [x + storage_x, y + 5 * floor, z + storage_z]))
    elif kind == "BUS_TERMINAL":
        result.append(_fixture("lectern", [x + 5, y, z + 9]))
    else:
        observation = [room for room in facility["rooms"] if room.get("kind") == "observation"]
        cell = (DIMENSIONS[kind][0] - 6) // 4
        expected_room = {"kind": "observation", "min_x": x + 3 + cell, "min_y": y, "min_z": z + 13,
                         "max_x": x + 3 + 2 * cell - 2, "max_y": y + 3, "max_z": z + 19}
        require(observation == [expected_room], "Saved training observation room changed")
        result.append(_fixture("lectern", [expected_room["min_x"], y, expected_room["min_z"]]))
    return result


def _index(value: object, key: str, maximum: int, label: str) -> dict:
    require(type(value) is list and len(value) <= maximum, "Missing or oversized " + label)
    result = {}
    for item in value:
        require(type(item) is dict and type(item.get(key)) is str and item[key] not in result, "Malformed or duplicate " + label)
        result[item[key]] = item
    return result


def _native_path(world: Path, relative: str) -> Path:
    require(world.is_dir() and not world.is_symlink(), "Missing or linked original native world")
    target = world / relative
    require(not any(part.is_symlink() for part in (target, *target.parents) if part != world.parent), "Linked native evidence path")
    return target


def verify_native(world: Path, data: dict, record: dict) -> dict:
    society_path = _native_path(world, SOCIETY)
    require(type(data.get("functional_society_sha256")) is str and SHA.fullmatch(data["functional_society_sha256"])
            and digest(society_path) == data["functional_society_sha256"], "Actual stopped Society owner hash differs")
    society = nbt(society_path).get("data", {}).get("huntersgates_society_services", {})
    payload = society.get("citylife")
    require(type(payload) is bytes and 0 < len(payload) <= 32 * 1024 * 1024, "Missing bounded original Society citylife bytes")
    city = _json(payload)
    require(type(city.get("schema")) is int and city["schema"] == 1 and city.get("infrastructure") == record["plan_sha256"],
            "Native Society belongs to a different infrastructure plan")
    owner = nbt(_native_path(world, INFRASTRUCTURE)).get("data", {})
    require(type(owner) is dict and type(owner.get("schema")) is int and owner["schema"] == 2
            and owner.get("fingerprint") == record["plan_sha256"], "Native infrastructure owner differs from the observed plan")
    facilities = _index(owner.get("facilities"), "id", 288 * 48, "native facilities")
    completed = owner.get("completed")
    require(type(completed) is list and len(completed) <= 2_000_000
            and all(type(key) is int and -(2**63) <= key < 2**63 for key in completed)
            and len(set(completed)) == len(completed), "Malformed native construction completion receipts")
    completed = set(completed)
    properties = _index(city.get("properties"), "id", 16_384, "native properties")
    households = _index(city.get("households"), "id", 4_096, "native households")
    civilians = _index(city.get("civilians"), "id", 8_192, "native civilians")
    chunks = {}
    for row in record["facilities"]:
        facility = facilities.get(row["facility"])
        require(type(facility) is dict and all(facility.get(key) == row[field] for key, field in
                (("id", "facility"), ("kind", "kind"), ("country", "country"), ("city", "city"), ("template", "template"))),
                "Saved native facility identity differs from its observation")
        for key in ("min_x", "max_x", "min_z", "max_z"):
            _integer(facility.get(key), -2_000_000, 2_000_000, "saved facility footprint")
        _integer(facility.get("y"), 0, 255, "saved facility ground")
        width, depth = DIMENSIONS[row["kind"]]
        require(facility["max_x"] - facility["min_x"] + 1 == width and facility["max_z"] - facility["min_z"] + 1 == depth,
                "Saved original facility dimensions changed")
        require(facility.get("facing") in ("NORTH", "SOUTH", "EAST", "WEST") and type(facility.get("rooms")) is list
                and len(facility["rooms"]) <= 32 and all(type(room) is dict for room in facility["rooms"]), "Invalid saved facility orientation or rooms")
        required = [[x, z] for z in range(facility["min_z"] // 16, facility["max_z"] // 16 + 1)
                    for x in range(facility["min_x"] // 16, facility["max_x"] // 16 + 1)]
        require(row["native_chunks"] == required and all(chunk_key(x, z) in completed for x, z in required),
                "Native saved completion does not cover the exact original footprint")
        for x, z in required:
            key = (x, z)
            if key not in chunks:
                path = _native_path(world, f"region/r.{x // 32}.{z // 32}.mca")
                chunk = region_chunk(path, x, z)
                require(type(chunk) is dict and type(chunk.get("xPos")) is type(chunk.get("zPos")) is int
                        and chunk["xPos"] == x and chunk["zPos"] == z and chunk.get("Status") == "minecraft:full",
                        "Missing original FULL chunk or wrong native chunk coordinates")
                chunks[key] = chunk
        require(row["fixtures"] == expected_fixtures(facility), "Observed fixture cells differ from the original authored layout")
        for fixture in row["fixtures"]:
            pos = fixture["position"]
            chunk = chunks[(pos[0] // 16, pos[2] // 16)]
            actual = block_state(chunk, pos)
            require(actual.get("Name") == fixture["block"] and actual.get("Properties", {}) == fixture["properties"],
                    "Actual native palette state differs from the generated fixture")
            if fixture["kind"] not in ("barrel", "lectern"):
                continue
            entities = chunk.get("block_entities")
            require(type(entities) is list and len(entities) <= 65_536 and all(type(entity) is dict for entity in entities), "Malformed native block entities")
            matches = [entity for entity in entities if [entity.get(k) for k in ("x", "y", "z")] == pos]
            require(len(matches) == 1 and matches[0].get("id") == fixture["block"] and matches[0].get("keepPacked", 0) == 0,
                    "Missing or duplicate original native block entity")
            if fixture["kind"] == "barrel":
                require(matches[0].get("Items", []) == [] and "LootTable" not in matches[0]
                        and "LootTableSeed" not in matches[0] and not matches[0].get("components"),
                        "Generated barrel contains contents, deferred loot or item components")
        prop = properties.get(row["facility"])
        require(type(prop) is dict and all(prop.get(key) == row[field] for key, field in
                (("id", "facility"), ("kind", "kind"), ("country", "country"), ("city", "city"))),
                "Native Society property does not match its generated facility")
        families = sorted(({"id": family["id"], "members": family.get("members")} for family in households.values()
                           if family.get("home") == row["facility"]), key=lambda family: family["id"])
        require(families == row["households"], "Actual saved households differ from their original generated members")
        members = set()
        for family in families:
            for member in family["members"]:
                person = civilians.get(member)
                require(type(person) is dict and person.get("home") == row["facility"] and person.get("household") == family["id"]
                        and person.get("country") == row["country"] and person.get("city") == row["city"], "Actual native civilian lost its household or home")
                members.add(member)
        require({person["id"] for person in civilians.values() if person.get("home") == row["facility"]} == members,
                "Native residence has duplicated or unowned population")
        if families:
            guests = prop.get("guests")
            require(type(guests) is list and len(guests) == len(members) and set(guests) == members
                    and prop.get("owner") == {"kind": "CIVILIAN", "id": identity("civilian:" + row["facility"] + ":0:0")}
                    and prop.get("listed") is False, "Original household property custody changed")
    return {"facilities": 4, "households": 13, "civilians": 26, "fixtures": 67, "native_chunks": len(chunks)}


def verify(result: Path, world: Path, source: str, reopen: bool = False,
           original: Path | None = None, original_world: Path | None = None) -> dict:
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source), "Exact source commit is required")
    data = _json(bounded(result))
    require(construction.verify(result, world, source, reopen, original) == data, "Construction evidence changed while reading")
    row = functional_record(data, reopen)
    summary = verify_native(world, data, row)
    if reopen:
        require(original is not None and original_world is not None and original_world.resolve() != world.resolve(),
                "Reopen requires a distinct immutable stopped fresh evidence world")
        before = _json(bounded(original))
        require(construction.verify(original, original_world, source) == before, "Fresh construction evidence changed while reading")
        first = functional_record(before, False)
        verify_native(original_world, before, first)
        require({key: value for key, value in first.items() if key not in PROCESS_FIELDS}
                == {key: value for key, value in row.items() if key not in PROCESS_FIELDS}, "Functional building identities or saved fixtures changed across reopen")
        require((first["pid"], first["process_started"]) != (row["pid"], row["process_started"])
                and _moment(row["process_started"]) > _moment(first["process_started"]), "Reopen did not use a distinct later native process")
    else:
        require(original is None and original_world is None, "Fresh proof cannot borrow another world")
    return {"status": "passed", "mode": row["mode"], "source": source, **summary,
            "scope": "Actual generated fixtures and original Society ownership; no paid-action or physical-journey claim"}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("result", type=Path)
    parser.add_argument("--world", type=Path, required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--reopen", action="store_true")
    parser.add_argument("--original", type=Path)
    parser.add_argument("--original-world", type=Path)
    args = parser.parse_args()
    print(json.dumps(verify(args.result, args.world, args.source, args.reopen, args.original, args.original_world), indent=2))


if __name__ == "__main__":
    main()
