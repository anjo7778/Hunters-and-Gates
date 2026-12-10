"""Independently check the original native population process evidence.

This is a reader, not a native fixture or a replacement acceptance gate. It
requires both normal processes, their stopped primary owners, the exact frozen
source/classes/runtime, typed physical premises, and the original household's
movement and funded wages. Synthetic checker tests are not native evidence.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
import tarfile
import uuid

from packlib import dependency_identity
from native_source_outputs import compiled_inventory
from verify_native_parking_commission import (
    CITY_FIELDS, checksum, digest, identity, integer, parse_json, read, read_nbt,
    require, tag, timestamp_micros,
)
from verify_native_parking_transport import BUILT_PROVIDER, binding_fingerprint
from verify_native_storefronts import column, column_text, tellus_position

ROOT = Path(__file__).resolve().parents[1]
SETS = ("main", "cityProvider", "cityStorefrontTest")
SOURCE_DIRS = SETS + ("nativeProofCommon",)
CONTRACTS = {"addon/build.gradle", "addon/gradle.properties", "addon/dependencies.lock.json",
             "addon/modern-city-dependencies.lock.json", "pack.lock.json"}
OWNERS = {"hunter_society", "huntersgates_city_provider", "huntersgates_infrastructure", "huntersgates_native_storefronts"}
DIRECTIONS = {"NORTH": (0, -1), "EAST": (1, 0), "SOUTH": (0, 1), "WEST": (-1, 0)}
WAGES = {"POLICE": 40, "ENGINEER": 45}
FIXTURE = ("declared_beds_civic_stations_and_workstations_in_original_native_interiors; "
           "original_residents_and_normal_lifecycle; survival_observers; morning_solar_scene")
REQUIRED = {
    "fresh": set("""cold_home_and_police_observation_requested_no_chunks
bounded_original_metadata_selected_real_house_store_and_eligible_government
original_native_structures_retained_with_declared_empty_cell_furniture
actual_permission_four_home_civic_and_workshop_commands permission_two_denied
exactly_one_original_household_and_two_funded_adults original_civic_and_workshop_accounts_without_assigned_employees
original_registration_replay_did_not_refill missing_bed_or_civic_station_held_readiness exact_restore_retained_original_owners
original_automatic_police_and_engineer_hiring original_home_body_publication same_original_bodies_started_real_local_walks
no_native_passenger_ticket_or_offscreen_arrival no_wage_before_actual_workplace_arrival
stopped_with_original_observed_inflight_commuter original_observed_cells_match_native_stop_cut""".split()),
    "reopen": set("""distinct_normal_process original_household_and_people_restored_before_fixture_loading
cold_original_employment_and_household_membership_retained cold_same_cycle_replayed_no_wages
cold_exact_home_civic_and_workshop_readiness same_original_people_republished_at_saved_actual_positions
cold_original_commute_resumed_with_actual_navigation original_police_and_engineer_reached_their_ready_workplaces
no_native_passenger_ticket_or_offscreen_arrival no_wage_before_actual_workplace_arrival
original_funded_employers_paid_after_actual_arrival original_observed_cells_match_native_stop_cut""".split()),
}
REQUIRED_COMPILED = {
    "main/com/huntersandgates/citylife/CityLifeState.class",
    "main/com/huntersandgates/citylife/CityLifeService.class",
    "main/com/huntersandgates/city/infrastructure/NativeBuildingUse.class",
    "main/com/huntersandgates/city/infrastructure/NativeStorefrontRegistration.class",
    "main/com/huntersandgates/city/infrastructure/NativeStorefrontObservation.class",
    "cityProvider/com/huntersandgates/cityprovider/CityWorldProvider.class",
    "cityStorefrontTest/com/huntersandgates/test/city/NativePopulationProof.class",
    "cityStorefrontTest/com/huntersandgates/test/city/NativePopulationMetadata.class",
    "cityStorefrontTest/com/huntersandgates/test/city/mixin/NativePopulationPublicationObservationMixin.class",
    "cityStorefrontTest/huntersgates.population-test.observation.mixins.json",
}


def sha(value: str) -> str:
    return hashlib.sha256(value.encode("utf-8")).hexdigest()


def fields(value, required, optional=()):
    require(type(value) is dict and set(required) <= value.keys() <= set(required) | set(optional),
            "Missing or unknown original population evidence fields")
    return value


def text(value, maximum=256, empty=False):
    require(type(value) is str and (empty or bool(value.strip())) and len(value.encode("utf-16-be")) // 2 <= maximum
            and not any(ord(c) < 32 or 127 <= ord(c) <= 159 for c in value), "Invalid bounded original text")
    return value


def number(value, minimum=0, maximum=2**63-1):
    require(type(value) in (int, float) and math.isfinite(value) and minimum <= value <= maximum,
            "Invalid finite native population observation")
    return value


def point(value, integral=False):
    require(type(value) is list and len(value) == 3, "Missing original native position")
    for i, n in enumerate(value):
        number(n, -64 if i == 1 else -2_000_000, 4095 if i == 1 else 2_000_000)
        require(not integral or type(n) is int, "Original cell coordinate is not an integer")
    return tuple(value)


def cell(value):
    fields(value, {"x", "y", "z"})
    return point([value[k] for k in ("x", "y", "z")], True)


def center(value):
    return value[0] + .5, value[1], value[2] + .5


def original_uuid(key):
    return str(uuid.UUID(bytes=hashlib.md5(("huntersgates:citylife:" + key).encode("utf-8")).digest(), version=3))


def indexed(rows, key, count):
    require(type(rows) is list and len(rows) == count and all(type(r) is dict and key in r for r in rows),
            "Missing bounded original owner rows")
    result = {r[key]: r for r in rows}
    require(len(result) == count, "Duplicated original population owner identity")
    return result


def relative(value):
    require(type(value) is str and value and "\\" not in value and ":" not in value
            and not PurePosixPath(value).is_absolute() and all(v not in ("", ".", "..") for v in value.split("/")),
            "Invalid source or compiled input path")
    return value


def source_inventory(repo, source):
    """Read the requested immutable git object, not the checker's newer HEAD."""
    require(type(source) is str and re.fullmatch(r"[a-f0-9]{40}", source), "Expected source must be a full commit")
    tree = subprocess.check_output(["git", "-C", str(repo), "rev-parse", source + "^{tree}"], text=True).strip()
    # Older immutable proofs predate this shared fixture directory. Include
    # only files that actually exist in the requested original Git object.
    shared = subprocess.check_output(["git", "-C", str(repo), "ls-tree", "-r", "--name-only", source,
                                      "addon/src/nativeProofCommon"], text=True).splitlines()
    paths = sorted(CONTRACTS) + ["addon/src/" + name for name in SETS] + shared
    hashes, contracts = {}, {}
    command = ["git", "-C", str(repo), "archive", "--format=tar", source, *paths]
    with subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.PIPE) as process:
        try:
            with tarfile.open(fileobj=process.stdout, mode="r|") as archive:
                for member in archive:
                    if member.isdir():
                        continue
                    name = relative(member.name)
                    require(member.isfile() and 0 <= member.size <= 64 * 1024 * 1024,
                            "Linked or unbounded source in the original git object")
                    require(name in CONTRACTS or name.startswith(tuple("addon/src/" + s + "/" for s in SOURCE_DIRS)),
                            "Source archive escaped the original profile")
                    value = archive.extractfile(member).read()
                    require(name not in hashes, "Repeated original source path")
                    hashes[name] = hashlib.sha256(value).hexdigest()
                    if name.endswith(".lock.json"):
                        contracts[name] = parse_json(value.decode("utf-8"))
            require(process.wait() == 0, "Cannot read exact original source commit")
        except BaseException:
            process.kill()
            process.wait()
            raise
    require(CONTRACTS <= hashes.keys(), "Incomplete frozen original source contracts")
    return tree, hashes, contracts


def pinned_runtime(contracts):
    pack = contracts["pack.lock.json"]
    mods = {dependency_identity(m): m for m in pack["mods"] + pack.get("external_runtime", [])}
    compared = ("filename", "url", "sha256", "size", "side", "fileID", "runtimeGroup", "sourceArtifact",
                "compatibilityPatch", "modId", "modVersion", "modrinthProjectID", "modrinthVersionID")
    for pin in contracts["addon/dependencies.lock.json"]["mods"]:
        key = dependency_identity(pin)
        prior = mods.get(key)
        require(prior is None or all(prior.get(k) == pin.get(k) for k in compared),
                "Frozen pack and addon dependency contracts conflict")
        mods[key] = pin
    rows = [p for key, p in mods.items() if key != ("curseforge", 269024) and p.get("runtimeGroup") not in {"food", "currency"}]
    rows += contracts["addon/modern-city-dependencies.lock.json"]["mods"]
    result = {p["filename"]: p for p in rows}
    require(len(result) == len(rows), "Duplicate original native runtime filename")
    return result


def verify_inputs(directory, repo, build, built_runtime, source, runtime_directory=None):
    manifest = read(directory / "population-source.json")
    fields(manifest, {"schema", "source", "storefront_only", "population_proof", "sources", "compiled", "runtime"}, {"output_directories", "population_daily_schedule"})
    require("population_daily_schedule" not in manifest or manifest["population_daily_schedule"] is True, "Invalid source-bound daily schedule mode")
    require(type(manifest["schema"]) is int and manifest["schema"] in (1, 2) and manifest["source"] == source
            and manifest["storefront_only"] is True and manifest["population_proof"] is True,
            "Foreign source or population runtime profile")
    tree, expected, contracts = source_inventory(repo, source)
    require(manifest["sources"] == expected, "Population source inventory differs from its exact frozen git object")
    current = set(CONTRACTS)
    for name in SOURCE_DIRS:
        current |= {p.relative_to(repo).as_posix() for p in (repo / "addon/src" / name).rglob("*") if p.is_file()}
    require(current == set(expected), "Retained native source gained or lost an original compilation input")
    for name, value in expected.items():
        require(digest(repo / name) == value, "Retained native source changed: " + name)
    compiled = compiled_inventory(build, manifest, SETS)
    if "addon/src/cityStorefrontTest/java/com/huntersandgates/test/city/NativeWorkforcePathTrace.java" in expected:
        require("cityStorefrontTest/com/huntersandgates/test/city/NativeWorkforcePathTrace.class" in compiled,
                "Source-bound native daily diagnostic was not compiled")
    if "addon/src/nativeProofCommon/java/com/huntersandgates/test/city/NativeHomeFurniture.java" in expected:
        require("cityStorefrontTest/com/huntersandgates/test/city/NativeHomeFurniture.class" in compiled,
                "Shared original native-home fixture was not compiled")
    require(REQUIRED_COMPILED <= compiled.keys() and compiled == manifest["compiled"],
            "Native population classes/resources changed, were omitted, or were not compiled")
    pins = pinned_runtime(contracts)
    expected_runtime = {name: p["sha256"] for name, p in pins.items()}
    require(built_runtime.name == Path(BUILT_PROVIDER).name and built_runtime.name not in expected_runtime,
            "Unexpected built original Society runtime")
    expected_runtime[built_runtime.name] = digest(built_runtime)
    require(manifest["runtime"] == expected_runtime and "Tellus-neoforge-1.21.1-0.8.4.jar" in expected_runtime,
            "Population runtime differs from the exact frozen native/Tellus profile")
    # A shared cache directory is allowed only after resolving its directory;
    # the individual artifacts still must be regular, exact original files.
    runtime_directory = (runtime_directory or repo / "addon/.runtime-libs").resolve()
    for name, pin in pins.items():
        require(Path(name).name == name and checksum(pin["sha256"]), "Invalid original runtime artifact")
        artifact = runtime_directory / name
        require(digest(artifact) == pin["sha256"] and artifact.stat().st_size == pin["size"],
                "Pinned runtime bytes changed: " + name)
    for name, expected_hash in contracts["pack.lock.json"].get("overrides", {}).items():
        # The exact preparer copies these pinned source bytes. NeoForge itself
        # rewrites fml.toml during a normal run, so post-stop byte equality is
        # not an original profile requirement and cannot be invented here.
        require(relative(name).startswith("overrides/") and digest(repo / name) == expected_hash,
                "Declared original configuration source differs from its frozen pin")
    return {"source_tree": tree, "manifest_sha256": digest(directory / "population-source.json"),
            "sources": len(expected), "compiled": len(compiled), "runtime": len(expected_runtime)}


def reports(directory, source):
    require(type(source) is str and re.fullmatch(r"[a-f0-9]{40}", source), "Expected source must be a full commit")
    phases = {}
    for phase in ("fresh", "reopen"):
        path = directory / f"population-{phase}.json"
        row = read(path)
        require(row.get("status") == "passed", "Native population " + phase + " did not pass: " + str(row.get("failure", "missing passing outcome")))
        stopped = read(directory / f"population-{phase}-stopped.json")
        require(type(row.get("schema")) is int and row["schema"] == 1 and row.get("source") == source
                and row.get("phase") == phase and identity(row.get("session")) and integer(row.get("process_id"), 1)
                and row.get("fixture") == FIXTURE and "failure" not in row
                and all(checksum(row.get(k)) for k in ("infrastructure", "infrastructure_primary_sha256", "registry_primary_sha256")),
                "Incomplete or foreign native population process: " + phase)
        timestamp_micros(row.get("observed_utc"))
        checks = row.get("checks")
        require(type(checks) is list and all(type(v) is str for v in checks) and len(set(checks)) == len(checks)
                and REQUIRED[phase] <= set(checks), "Missing original live population controls: " + phase)
        fields(stopped, {"schema", "status", "source", "session", "process_id", "city_json", "owners_sha256", "report_sha256"}, {"normal_stop_completed", "level_dat_sha256"})
        require("normal_stop_completed" not in stopped or stopped["normal_stop_completed"] is True, "Unsuccessful native daily stop")
        require("daily_schedule" not in row or stopped.get("normal_stop_completed") is True, "Daily fixture lacks successful native stopServer return")
        require("daily_schedule" not in row or checksum(stopped.get("level_dat_sha256")), "Daily fixture lacks original saved native clock bytes")
        require(type(stopped["schema"]) is int and stopped["schema"] == 1 and stopped["status"] == "passed"
                and stopped["source"] == source and stopped["session"] == row["session"]
                and type(stopped["process_id"]) is int and stopped["process_id"] == row["process_id"]
                and stopped["report_sha256"] == digest(path) and type(stopped["owners_sha256"]) is dict
                and set(stopped["owners_sha256"]) == OWNERS and all(checksum(v) for v in stopped["owners_sha256"].values()),
                "Missing completed normal stop or substituted original population report")
        chunks = row.get("chunks")
        require(type(chunks) is list and 1 <= len(chunks) <= 196
                and all(type(c) is list and len(c) == 2 and all(integer(v, -124999, 124999) for v in c) for c in chunks)
                and len({tuple(c) for c in chunks}) == len(chunks), "Invalid original 196-chunk scene bound")
        require(all(type(row.get(k)) is str and re.fullmatch("native-building/[a-f0-9]{64}", row[k]) for k in ("home_id", "police_id"))
                and row["home_id"] != row["police_id"] and type(row.get("workshop_id")) is str
                and re.fullmatch("native-storefront/[a-f0-9]{64}", row["workshop_id"]), "Missing distinct original typed premises")
        phases[phase] = row, stopped
    fresh, _ = phases["fresh"]
    reopen, _ = phases["reopen"]
    require(fresh["session"] != reopen["session"] and fresh["process_id"] != reopen["process_id"]
            and timestamp_micros(reopen["observed_utc"]) > timestamp_micros(fresh["observed_utc"])
            and all(fresh[k] == reopen[k] for k in ("infrastructure", "infrastructure_primary_sha256", "registry_primary_sha256",
                                                  "home_id", "police_id", "workshop_id", "chunks")),
            "Population reopen is not a distinct later process in the unchanged original scene")
    return phases


def fixture(row, blocks):
    fields(row, {"position", "block", "physical"})
    packed, block, fingerprint = tag(row, "position", 4), tag(row, "block", 8), tag(row, "physical", 8)
    position = tellus_position(packed)
    require(block in blocks and checksum(fingerprint) and -63 <= position[1] <= 313
            and abs(position[0]) <= 2_000_000 and abs(position[2]) <= 2_000_000, "Invalid original native fixture")
    return {"packed": packed, "position": position, "block": block, "canonical": f"{packed}|{block}|{fingerprint}\n"}


def qualifier(row):
    beds = {"minecraft:" + c + "_bed" for c in ("white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black").split()}
    require(tag(row, "version", 3) == 1, "Unsupported original building use version")
    if "kind" not in row:
        fields(row, {"version", "crafting", "furnace", "anvil"})
        fixtures = [fixture(tag(row, k, 10), allowed) for k, allowed in (
            ("crafting", {"minecraft:crafting_table"}), ("furnace", {"minecraft:furnace"}),
            ("anvil", {"minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil"}))]
        return "WORKSHOP", "native_storefront_workshop_v1", "StoreBuildingLot", "", fixtures, "native_workshop_stations_v1\n" + "".join(f["canonical"] for f in fixtures)
    kind, native_type = tag(row, "kind", 8), tag(row, "native_type", 8)
    interior = text(tag(row, "interior", 8), empty=True)
    length = len(interior.encode("utf-16-be")) // 2
    if kind == "HOUSE":
        fields(row, {"version", "kind", "native_type", "interior", "beds"})
        entries = tag(row, "beds", 9)
        require(native_type == "HouseLot" and len(entries) == 2 and all(v.kind == 10 for v in entries),
                "Original home needs exactly two complete native beds")
        fixtures, canonical, heads = [], f"native_home_use_v1\n{length}:{interior}\n", []
        for entry in entries:
            fields(entry.value, {"head", "foot", "facing"})
            head, foot = (fixture(tag(entry.value, k, 10), beds) for k in ("head", "foot"))
            facing = tag(entry.value, "facing", 8)
            require(facing in DIRECTIONS and head["block"] == foot["block"], "Incomplete original bed pair")
            dx, dz = DIRECTIONS[facing]
            require(head["position"] == (foot["position"][0] + dx, foot["position"][1], foot["position"][2] + dz),
                    "Bed head and foot are not their original adjacent pair")
            heads.append(head["packed"]); fixtures += [head, foot]
            canonical += facing.lower() + "\n" + head["canonical"] + foot["canonical"]
        require(heads == sorted(set(heads)), "Original home bed order changed")
        return kind, "native_home_v1", native_type, interior, fixtures, canonical
    fields(row, {"version", "kind", "native_type", "interior", "lectern", "bell"})
    require(kind == "POLICE" and native_type == "GovernmentBuildingLot" and interior in {"City hall", "Courthouse"},
            "Original civic police use cannot claim a School or invented PoliceLot")
    fixtures = [fixture(tag(row, k, 10), {"minecraft:" + k}) for k in ("lectern", "bell")]
    return kind, "native_police_v1", native_type, interior, fixtures, f"native_police_use_v1\n{length}:{interior}\n" + "".join(f["canonical"] for f in fixtures)


def endpoint(row, provider):
    common = set("provider lot district chunk_x chunk_z hint country city door outward facade inside connector commissioner committed".split())
    building = "use" in row
    fields(row, common | ({"use"} if building else {"scale", "trade", "workshop"}) | ({"plaza"} if "plaza" in row else set()))
    require(tag(row, "provider", 8) == provider and tag(row, "committed", 1) == 1
            and identity(tag(row, "commissioner", 8)) and checksum(tag(row, "facade", 8)),
            "Missing exact committed original building receipt")
    kind, policy, native_type, interior, fixtures, use_text = qualifier(tag(row, "use" if building else "workshop", 10))
    require(building == (kind != "WORKSHOP"), "Native retail and nonretail uses were mixed")
    x, z, hint, country, city = (tag(row, k, 3) for k in ("chunk_x", "chunk_z", "hint", "country", "city"))
    lot, district, direction = (tag(row, k, 8) for k in ("lot", "district", "outward"))
    text(district, 128)
    require(abs(x) <= 124999 and abs(z) <= 124999 and -64 <= hint <= 319 and 0 <= country <= 31 and 0 <= city <= 8
            and lot == f"huntersgates:cityworld/minecraft:overworld/9/lot/{x}/{z}" and direction in DIRECTIONS,
            "Foreign original provider lot or building classification")
    extra = native_type
    if not building:
        scale, trade = tag(row, "scale", 8), tag(row, "trade", 8)
        require(re.fullmatch("[A-Z][A-Z_]{0,31}", scale) and re.fullmatch("[A-Z][A-Z_]{0,47}", trade), "Missing original workshop retail metadata")
        extra = scale + "|" + trade
    packed = tag(row, "door", 4)
    dx, dy, dz = tellus_position(packed)
    ox, oz = DIRECTIONS[direction]
    inside = column(tag(row, "inside", 10))
    entries = tag(row, "connector", 9)
    require(1 <= len(entries) <= 33 and all(v.kind == 10 for v in entries), "Missing original pedestrian connector")
    connector = [column(v.value) for v in entries]
    require((dx // 16, dz // 16) == (x, z) and -63 <= dy <= 313 and hint + 1 <= dy <= hint + 8
            and inside[:3] == (dx - ox, dz - oz, dy * 16) and ((dx - ox) // 16, (dz - oz) // 16) == (x, z)
            and connector[0][:3] == (dx + ox, dz + oz, dy * 16)
            and len({c[:2] for c in connector}) == len(connector)
            and all(abs(a[0] - b[0]) + abs(a[1] - b[1]) == 1 and abs(a[2] - b[2]) <= 16 for a, b in zip(connector, connector[1:]))
            and ("plaza" in row or all(abs(c[0] // 16 - x) + abs(c[1] // 16 - z) <= 1 for c in connector)
                 and abs(connector[-1][0] // 16 - x) + abs(connector[-1][1] // 16 - z) == 1),
            "Original building doorway/road connector is disconnected")
    plaza, plaza_text = None, ""
    if "plaza" in row:
        require(not building and kind == "WORKSHOP", "Plaza policy cannot reclassify a native home or civic building")
        plaza, plaza_text = plaza_access(tag(row, "plaza", 10), lot, (x, z), connector)
        policy = "native_storefront_workshop_plaza_v" + str(plaza["version"])
    positions = {f["position"] for f in fixtures}
    require(len(positions) == len(fixtures) and all((a // 16, c // 16) == (x, z) and b == dy
            and (a, b, c) not in {(dx, dy, dz), (dx - ox, dy, dz - oz)} and (a, c) not in {v[:2] for v in connector}
            for a, b, c in positions), "Native furniture overlaps or leaves the original ground floor")
    length = lambda value: len(value.encode("utf-16-be")) // 2
    canonical = (f"{policy}\n{provider}\n{length(lot)}:{lot}\n{length(district)}:{district}\n"
                 f"{x}|{z}|{hint}|{country}|{city}|{extra}|{packed}|{direction.lower()}|{tag(row, 'facade', 8)}\n"
                 + column_text(inside) + "".join(column_text(c) for c in connector) + use_text + plaza_text)
    return {"id": ("native-building/" if building else "native-storefront/") + sha(f"{provider}\n{length(lot)}:{lot}"),
            "kind": kind, "type": native_type, "interior": interior, "country": country, "city": city,
            "chunk": (x, z), "hint": hint, "door": (dx, dy, dz), "entrance": (dx + ox, dy, dz + oz),
            "fixtures": fixtures, "canonical": canonical, "commissioner": tag(row, "commissioner", 8), "plaza": plaza, "connector": connector}


def plaza_access(value, own_id, own, connector):
    """Independent exact manifest reconstruction, never physical admission."""
    fields(value, {"version", "lots", "road"})
    version = tag(value, "version", 3)
    require(version in (1, 2), "Unsupported plaza access policy")
    entries = tag(value, "lots", 9)
    require(1 <= len(entries) <= 2 and all(v.kind == 10 for v in entries), "Plaza access exceeds its two original lots")
    prefix = own_id.rsplit("/lot/", 1)[0] + "/lot/"
    def ref(row):
        fields(row, {"x", "z", "id"})
        x, z, identity = tag(row, "x", 3), tag(row, "z", 3), tag(row, "id", 8)
        require(abs(x) <= 124999 and abs(z) <= 124999 and (x, z) != own
                and identity == f"{prefix}{x}/{z}", "Plaza access changed its original lot identity")
        return (x, z), identity
    lots = [ref(v.value) for v in entries]
    road = ref(tag(value, "road", 10))
    cells = [r[0] for r in lots]
    require(cells == sorted(set(cells)) and road[0] not in cells, "Duplicate, unsorted or substituted plaza/road lot")
    traversed = {(c[0] // 16, c[1] // 16) for c in connector[:-1]} - {own}
    require(traversed == set(cells) and (connector[-1][0] // 16, connector[-1][1] // 16) == road[0]
            and all((c[0] // 16, c[1] // 16) in {own, *cells} for c in connector[:-1]),
            "Plaza connector omitted a traversed lot, crosses undeclared land or lacks its actual road endpoint")
    length = lambda text: len(text.encode("utf-16-be")) // 2
    line = lambda r: f"{r[0][0]}|{r[0][1]}|{length(r[1])}:{r[1]}\n"
    return {"version": version, "lots": lots, "road": road}, f"native_plaza_access_v{version}\n" + "".join(line(r) for r in lots) + "road\n" + line(road)


def premises(folder, report):
    root = tag(read_nbt(folder / "huntersgates_infrastructure.dat"), "data", 10)
    provider_owner = tag(read_nbt(folder / "huntersgates_city_provider.dat"), "data", 10)
    fields(root, {"schema", "source", "seed", "geometry", "fingerprint", "binding", "commissioner", "committed", "endpoints"})
    binding = tag(root, "binding", 10)
    fields(binding, {"schema", "provider", "version", "seed", "dimension", "configuration"})
    values = {k: tag(binding, k, 3 if k == "schema" else 4 if k == "seed" else 8) for k in binding}
    require(binding == provider_owner and values["schema"] == 1 and values["seed"] == 9
            and values["provider"] == "huntersgates:cityworld" and values["dimension"] == "minecraft:overworld"
            and checksum(values["configuration"]) and 0 < len(values["version"]) <= 80,
            "Population changed its original CityWorld generation binding")
    provider = binding_fingerprint(values)
    require(tag(root, "schema", 3) == 4 and tag(root, "source", 8) == "native_storefront_base_v1"
            and tag(root, "seed", 4) == 9 and tag(root, "committed", 1) == 1
            and identity(tag(root, "commissioner", 8)) and not tag(root, "endpoints", 9)
            and checksum(tag(root, "geometry", 8)) and tag(root, "fingerprint", 8) == report["infrastructure"]
            and sha(f"native_storefront_base_v1\n9\n{tag(root, 'geometry', 8)}\n{provider}\n") == report["infrastructure"]
            and digest(folder / "huntersgates_infrastructure.dat") == report["infrastructure_primary_sha256"],
            "Population substituted its original empty parking-free infrastructure root")
    registry = tag(read_nbt(folder / "huntersgates_native_storefronts.dat"), "data", 10)
    fields(registry, {"schema", "binding", "infrastructure", "fingerprint", "storefronts"})
    require(tag(registry, "schema", 3) in (3, 4) and tag(registry, "binding", 10) == binding
            and tag(registry, "infrastructure", 8) == report["infrastructure"]
            and digest(folder / "huntersgates_native_storefronts.dat") == report["registry_primary_sha256"],
            "Population registry lost its original typed physical owner")
    entries = tag(registry, "storefronts", 9)
    require(len(entries) == 3 and all(v.kind == 10 for v in entries), "Population needs exactly three original physical premises")
    rows = [endpoint(v.value, provider) for v in entries]
    ids = [r["id"] for r in rows]
    require(ids == sorted(set(ids)) and len({r["chunk"] for r in rows}) == 3
            and len({(r["country"], r["city"]) for r in rows}) == 1
            and len({r["commissioner"] for r in rows}) == 1
            and all(list(r["chunk"]) in report["chunks"] for r in rows),
            "Original home, civic use and workshop were duplicated or moved to a different scene")
    schema = 4 if any(r["plaza"] is not None for r in rows) else 3
    require(tag(registry, "schema", 3) == schema, "Registry schema does not bind its actual plaza policy")
    canonical = f"native_storefront_manifest_v{schema}\n{report['infrastructure']}\n{provider}\n" + "".join(r["commissioner"] + "\n" + r["canonical"] for r in rows)
    require(sha(canonical) == tag(registry, "fingerprint", 8), "Original physical population manifest was changed")
    result = {r["kind"]: r for r in rows}
    require(set(result) == {"HOUSE", "POLICE", "WORKSHOP"}
            and all(result[k]["id"] == report[name] for k, name in (("HOUSE", "home_id"), ("POLICE", "police_id"), ("WORKSHOP", "workshop_id"))),
            "Reported premises do not match the three committed original uses")
    return result


def plaza_obstruction_control(report, endpoint, fresh):
    plaza = endpoint["plaza"]
    if plaza is None or not fresh:
        require("plaza_obstruction_control" not in report, "Unexpected or repeated original plaza obstruction control")
        return
    value = report.get("plaza_obstruction_control")
    fields(value, {"position", "before_block", "test_block", "loaded_chunks_before", "loaded_chunks_after",
                   "matches_before", "matches_blocked", "matches_restored", "block_restored_exactly",
                   "forced_chunks_unchanged", "economic_owners_empty_before_and_after"})
    cells = {cell for cell, _ in plaza["lots"]}
    column = next(c for c in endpoint["connector"] if (c[0] // 16, c[1] // 16) in cells)
    require(point(value["position"], True) == (column[0], (column[2]+15)//16+1, column[1])
            and value["before_block"] in {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
            and value["test_block"] == "minecraft:stone" and value["matches_before"] is True
            and value["matches_blocked"] is False and value["matches_restored"] is True
            and value["block_restored_exactly"] is True and value["forced_chunks_unchanged"] is True
            and value["economic_owners_empty_before_and_after"] is True
            and integer(value["loaded_chunks_before"], 1, 1000000)
            and type(value["loaded_chunks_after"]) is int and value["loaded_chunks_after"] == value["loaded_chunks_before"]
            and "original_plaza_obstruction_rejected_and_exactly_restored_before_registration" in report.get("checks", []),
            "Original plaza obstruction was not actually rejected and exactly restored before registration")


def geometry(report, endpoints, fresh):
    plaza_obstruction_control(report, endpoints["WORKSHOP"], fresh)
    plaza = endpoints["WORKSHOP"]["plaza"]
    if plaza is None:
        require("observed_plaza_access" not in report, "Unexpected plaza access observation")
    else:
        observed = report.get("observed_plaza_access")
        refs = plaza["lots"] + [plaza["road"]]
        require(type(observed) is list and len(observed) == len(refs), "Missing original plaza/road metadata observations")
        for row, (cell, identity) in zip(observed, refs):
            fields(row, {"chunk", "id", "type", "road", "schematic", "interior", "retail"})
            is_road = cell == plaza["road"][0]
            require(row["chunk"] == list(cell) and row["id"] == identity and row["road"] is is_road
                    and row["schematic"] == "" and row["retail"] == ""
                    and (row["type"] == "ConcreteLot" and row["interior"] == "" if not is_road else row["type"] == "RoadLot")
                    and list(cell) in report["chunks"] and all(endpoint["chunk"] != cell for endpoint in endpoints.values()),
                    "Plaza route changed its native type, frozen scene, original identity or property boundary")
    doors = indexed(report.get("observed_native_doors"), "kind", 3)
    require(set(doors) == set(endpoints), "Missing actual native doorway observations")
    home = endpoints["HOUSE"]
    for kind, endpoint_row in endpoints.items():
        door = doors[kind]
        fields(door, {"kind", "position", "site", "actual_home_distance_squared"})
        distance = sum((a - b)**2 for a, b in zip(home["door"], endpoint_row["door"]))
        require(point(door["position"], True) == endpoint_row["door"] and distance <= 96**2
                and number(door["actual_home_distance_squared"], 0, 96**2) == distance
                and door["site"] == f"SiteKey[countryId={home['country']}, cityId={home['city']}]",
                "Original observed doors do not share the unchanged 96m local employment geography")
    if not fresh:
        require(report.get("declared_furniture") == [], "Cold replay placed or replaced native furniture")
        return
    inventory = report.get("native_metadata")
    require(type(inventory) is list and 3 <= len(inventory) <= 512, "Missing bounded original metadata inventory")
    metadata = {}
    for row in inventory:
        fields(row, {"chunk", "type", "interior", "street_level", "nature", "context", "family", "schematic", "road"})
        chunk = row["chunk"]
        require(type(chunk) is list and len(chunk) == 2 and all(integer(v, -124999, 124999) for v in chunk)
                and tuple(chunk) not in metadata and type(row["road"]) is bool
                and integer(row["street_level"], -64, 319), "Duplicated or malformed native lot metadata")
        number(row["nature"], 0, 1)
        for k in ("type", "interior", "context", "family", "schematic"):
            text(row[k], 256, True)
        metadata[tuple(chunk)] = row
    for kind, endpoint_row in endpoints.items():
        actual = metadata.get(endpoint_row["chunk"], {})
        require(actual.get("type") == endpoint_row["type"] and actual.get("street_level") == endpoint_row["hint"]
                and actual.get("schematic") == "" and actual.get("road") is False
                and (kind == "WORKSHOP" or actual.get("interior") == endpoint_row["interior"]),
                "Physical premises were not selected from their original qualified native metadata")
    bounds = report.get("metadata_bounds")
    required = {"basis", "home_chunk", "police_chunk", "workshop_chunk", "declared_rectangle", "declared_chunks", "actual_door_distance_limit"}
    required |= {f"home_{kind}_{metric}_distance_squared" for kind in ("police", "workshop") for metric in ("minimum", "center")}
    fields(bounds, required)
    points = [bounds[key+"_chunk"] for key in ("home", "police", "workshop")]
    require(all(type(p) is list and len(p) == 2 and tuple(p) in metadata for p in points),
            "Original declared population anchors lack native metadata")
    require(metadata[tuple(points[1])]["type"] == "GovernmentBuildingLot"
            and metadata[tuple(points[1])]["interior"] in {"City hall", "Courthouse"}
            and metadata[tuple(points[1])]["schematic"] == "" and metadata[tuple(points[1])]["road"] is False,
            "Original civic search anchor is not an eligible native government lot")
    require(tuple(tuple(p) for p in points) == original_cluster(metadata),
            "The preloaded population rectangle was not chosen by the original bounded metadata ranking")
    rectangle = [min(p[0] for p in points)-3, min(p[1] for p in points)-3,
                 max(p[0] for p in points)+3, max(p[1] for p in points)+3]
    x1, z1, x2, z2 = rectangle
    require(bounds["basis"] == "Original inclusive lot footprints only; actual doors remain unqualified"
            and bounds["declared_rectangle"] == rectangle and bounds["actual_door_distance_limit"] == 96
            and type(bounds["actual_door_distance_limit"]) is int and bounds["declared_chunks"] == len(report["chunks"])
            and report["chunks"] == [[x, z] for z in range(z1, z2+1) for x in range(x1, x2+1)],
            "The original bounded population scene was widened, replaced or adaptively loaded")
    require(bounds["home_chunk"] == list(home["chunk"]), "Original source home chunk changed")
    for key, kind in (("police", "POLICE"), ("workshop", "WORKSHOP")):
        target = bounds[key+"_chunk"]
        delta = [abs(a-b) for a, b in zip(home["chunk"], target)]
        require((key == "police" or report.get("workshop_selection") is not None or target == list(endpoints[kind]["chunk"]))
                and bounds[f"home_{key}_minimum_distance_squared"] == sum(max(0, 16*d-15)**2 for d in delta)
                and bounds[f"home_{key}_center_distance_squared"] == 256*sum(d*d for d in delta),
                "Original metadata distances were substituted for physical doorway qualification")
    workshop = report.get("workshop_selection")
    if workshop is not None:
        workshop_selection(workshop, bounds, metadata, endpoints, report["chunks"])
    selection = report.get("civic_selection")
    if selection is None:
        require(bounds["police_chunk"] == list(endpoints["POLICE"]["chunk"]),
                "A different civic endpoint lacks bounded original selection evidence")
    else:
        civic_selection(selection, bounds, metadata, endpoints, report["chunks"])
    require(integer(report.get("metadata_elapsed_ms"), 0, 90_000), "Population metadata exceeded its original 90s query budget")
    furniture = report.get("declared_furniture")
    require(type(furniture) is list and len(furniture) <= 9, "Unbounded or missing declared native furniture")
    seen = set()
    for row in furniture:
        fields(row, {"use", "position", "before", "after"})
        at = point(row["position"], True)
        key = row["use"], at
        require(row["use"] in endpoints and key not in seen and row["before"] in {"Block{minecraft:air}", "Block{minecraft:cave_air}", "Block{minecraft:void_air}"},
                "Fixture replaced an existing native building block or duplicated furniture")
        known = {f["position"]: f["block"] for f in endpoints[row["use"]]["fixtures"]}
        require(at in known and type(row["after"]) is str and row["after"].startswith("Block{" + known[at] + "}"),
                "Declared furnishing does not match its committed original physical qualifier")
        seen.add(key)


def original_cluster(metadata):
    """Independently retain the first minimum in original metadata order."""
    homes = [p for p, r in metadata.items() if r["type"] == "HouseLot" and r["schematic"] == ""]
    governments = [p for p, r in metadata.items() if r["type"] == "GovernmentBuildingLot"
                   and r["interior"] in {"City hall", "Courthouse"} and r["schematic"] == ""]
    stores = [p for p, r in metadata.items() if r["type"] == "StoreBuildingLot" and r["schematic"] == ""]
    near = lambda a, b: a != b and sum(max(0, 16*abs(x-y)-15)**2 for x, y in zip(a, b)) <= 96**2
    score = lambda a, b: sum((x-y)**2 for x, y in zip(a, b))
    best, best_score = None, None
    for home in homes:
        for government in governments:
            if not near(home, government):
                continue
            for store in stores:
                if not near(home, store):
                    continue
                points = (home, government, store)
                size = ((max(p[0] for p in points)-min(p[0] for p in points)+7)
                        * (max(p[1] for p in points)-min(p[1] for p in points)+7))
                candidate_score = score(home, government)+score(home, store)
                if size <= 196 and (best_score is None or candidate_score < best_score):
                    best, best_score = points, candidate_score
    return best


def workshop_selection(selection, bounds, metadata, endpoints, chunks):
    fields(selection, {"initial_workshop_chunk", "selected_workshop_chunk", "declared_rectangle", "candidate_limit",
                       "loaded_chunks_before", "loaded_chunks_after", "forced_chunks_unchanged", "candidates"})
    require(selection["initial_workshop_chunk"] == bounds["workshop_chunk"]
            and selection["selected_workshop_chunk"] == list(endpoints["WORKSHOP"]["chunk"])
            and selection["declared_rectangle"] == bounds["declared_rectangle"]
            and integer(selection["candidate_limit"], 16, 16)
            and integer(selection["loaded_chunks_before"], len(chunks))
            and selection["loaded_chunks_after"] == selection["loaded_chunks_before"]
            and selection["forced_chunks_unchanged"] is True,
            "Workshop search changed the original scene, identity or loaded chunk ownership")
    home = endpoints["HOUSE"]
    x1, z1, x2, z2 = bounds["declared_rectangle"]
    center_distance = lambda p: sum((a-b)**2 for a, b in zip(home["chunk"], p))
    eligible = [p for p, row in metadata.items()
                if row["type"] == "StoreBuildingLot" and row["schematic"] == "" and row["road"] is False
                and x1 < p[0] < x2 and z1 < p[1] < z2 and p != home["chunk"]
                and sum(max(0, 16*abs(a-b)-15)**2 for a, b in zip(home["chunk"], p)) <= 96**2]
    eligible.sort(key=lambda p: (center_distance(p), p[0], p[1]))
    eligible = eligible[:16]
    candidates = selection["candidates"]
    require(type(candidates) is list and 1 <= len(candidates) <= len(eligible)
            and [row.get("chunk") for row in candidates] == [list(p) for p in eligible[:len(candidates)]],
            "Workshop selection skipped or invented candidates outside the original bounded metadata")
    for index, row in enumerate(candidates):
        outcome = row.get("outcome")
        require(outcome in {"physical_admission_failed", "bounded_home_admission_failed", "selected"},
                "Unknown original workshop candidate result")
        expected = {"chunk", "type", "interior", "outcome"}
        if outcome != "physical_admission_failed": expected.add("door")
        if outcome == "selected": expected |= {"home_door", "actual_home_distance_squared", "same_city"}
        fields(row, expected)
        candidate = tuple(row["chunk"])
        require(row["type"] == metadata[candidate]["type"] and row["interior"] == metadata[candidate]["interior"],
                "Workshop candidate replaced original native metadata")
        if outcome != "physical_admission_failed":
            door = point(row["door"], True)
            require((door[0] // 16, door[2] // 16) == candidate
                    and metadata[candidate]["street_level"] + 1 <= door[1] <= metadata[candidate]["street_level"] + 8,
                    "Workshop candidate doorway left its original ground-floor lot")
        if outcome == "selected":
            distance = sum((a-b)**2 for a, b in zip(home["door"], door))
            require(index == len(candidates)-1 and candidate == endpoints["WORKSHOP"]["chunk"]
                    and door == endpoints["WORKSHOP"]["door"] and point(row["home_door"], True) == home["door"]
                    and row["same_city"] is True and row["actual_home_distance_squared"] == distance <= 96**2,
                    "Unqualified home/workshop geography was selected")
    require(candidates[-1]["outcome"] == "selected", "No original physical workshop candidate was selected")


def civic_selection(selection, bounds, metadata, endpoints, chunks):
    fields(selection, {"initial_police_chunk", "selected_police_chunk", "declared_rectangle", "candidate_limit",
                       "loaded_chunks_before", "loaded_chunks_after", "forced_chunks_unchanged", "candidates"})
    require(selection["initial_police_chunk"] == bounds["police_chunk"]
            and selection["selected_police_chunk"] == list(endpoints["POLICE"]["chunk"])
            and selection["declared_rectangle"] == bounds["declared_rectangle"]
            and integer(selection["candidate_limit"], 16, 16)
            and integer(selection["loaded_chunks_before"], len(chunks))
            and selection["loaded_chunks_after"] == selection["loaded_chunks_before"]
            and selection["forced_chunks_unchanged"] is True,
            "Civic search changed the original scene, identity or loaded chunk ownership")
    home = endpoints["HOUSE"]
    x1, z1, x2, z2 = bounds["declared_rectangle"]
    center_distance = lambda p: sum((a-b)**2 for a, b in zip(home["chunk"], p))
    eligible = [p for p, row in metadata.items()
                if row["type"] == "GovernmentBuildingLot" and row["interior"] in {"City hall", "Courthouse"}
                and row["schematic"] == "" and row["road"] is False
                and x1 < p[0] < x2 and z1 < p[1] < z2 and p != home["chunk"]
                and sum(max(0, 16*abs(a-b)-15)**2 for a, b in zip(home["chunk"], p)) <= 96**2]
    eligible.sort(key=lambda p: (center_distance(p), p[0], p[1]))
    eligible = eligible[:16]
    candidates = selection["candidates"]
    require(type(candidates) is list and 1 <= len(candidates) <= len(eligible)
            and [row.get("chunk") for row in candidates] == [list(p) for p in eligible[:len(candidates)]],
            "Civic selection skipped or invented candidates outside the original bounded metadata")
    for index, row in enumerate(candidates):
        outcome = row.get("outcome")
        require(outcome in {"native_road_missing", "physical_admission_failed", "local_geography_rejected", "selected"},
                "Unknown original civic candidate result")
        expected = {"chunk", "type", "interior", "adjacent_native_roads", "outcome"}
        if outcome in {"local_geography_rejected", "selected"}:
            expected |= {"door", "actual_home_distance_squared", "same_city"}
        fields(row, expected)
        candidate = tuple(row["chunk"])
        require(row["type"] == metadata[candidate]["type"] and row["interior"] == metadata[candidate]["interior"],
                "Civic candidate replaced original government metadata")
        roads = row["adjacent_native_roads"]
        require(type(roads) is list and len(roads) <= 4
                and all(type(p) is list and len(p) == 2 and p in chunks
                        and sum(abs(a-b) for a, b in zip(candidate, p)) == 1 for p in roads)
                and len({tuple(p) for p in roads}) == len(roads)
                and (not roads if outcome == "native_road_missing" else bool(roads)),
                "Civic candidate lacks its loaded cardinal original road role")
        if outcome in {"local_geography_rejected", "selected"}:
            door = point(row["door"], True)
            distance = sum((a-b)**2 for a, b in zip(home["door"], door))
            require(row["actual_home_distance_squared"] == distance and type(row["same_city"]) is bool,
                    "Civic physical doorway distance was changed")
            if outcome == "selected":
                require(index == len(candidates)-1 and candidate == endpoints["POLICE"]["chunk"]
                        and door == endpoints["POLICE"]["door"] and row["same_city"] and distance <= 96**2,
                        "Unqualified civic geography was selected")
            else:
                require(not row["same_city"] or distance > 96**2, "A qualified civic candidate was falsely rejected")
    require(candidates[-1]["outcome"] == "selected", "No original physical civic candidate was selected")


def city_state(raw, report, endpoints, daily_phase=None):
    require(daily_phase is None or daily_phase in {'home','nextwork'}
            and report.get('phase')==daily_phase
            and report.get('fixture')=='original_native_population_daily_schedule_no_fixture_time_writes',
            'Unknown or substituted daily owner phase')
    salary_count=2 if daily_phase=='nextwork' else 1
    require(type(raw) is str and 0 < len(raw.encode("utf-8")) <= 32 * 1024 * 1024, "Missing bounded original CityLife payload")
    city = parse_json(raw)
    fields(city, CITY_FIELDS)
    require(type(city["schema"]) is int and city["schema"] == 1 and city["infrastructure"] == report["infrastructure"]
            and city["initialCapital"] == 1_000_000 and city["externalInflow"] == city["externalOutflow"] == 0
            and all(integer(city[k]) for k in ("initialCapital", "externalInflow", "externalOutflow")),
            "Population created another economy, external funding, or native owner")
    for k in ("facilityCursor", "personCursor", "incidentCursor", "businessCursor", "parcelCursor", "hunterCursor"):
        require(integer(city[k], 0, 16_384), "Invalid original simulation cursor")
    require(integer(city["density"], 1, 64), "Original publication density is disabled or widened")
    for key in ("incidents", "reports", "trainingSessions", "recovery", "repairs", "parcels", "hunterJourneys"):
        require(city[key] == [], "Population proof contains an unrelated service owner or native travel claim")
    home = endpoints["HOUSE"]
    members = [original_uuid(f"civilian:{home['id']}:0:{i}") for i in range(2)]
    household_id = original_uuid("household:" + home["id"] + ":0")
    households = indexed(city["households"], "id", 1)
    require(households == {household_id: {"id": household_id, "home": home["id"], "members": members}},
            "The original household was refounded, substituted, or duplicated")
    properties = indexed(city["properties"], "id", 3)
    businesses = indexed(city["businesses"], "facility", 2)
    people = indexed(city["civilians"], "id", 2)
    require(set(people) == set(members) and set(properties) == {v["id"] for v in endpoints.values()}
            and set(businesses) == {endpoints[k]["id"] for k in ("POLICE", "WORKSHOP")}, "Original residents or employers changed")
    for kind, endpoint_row in endpoints.items():
        p = properties[endpoint_row["id"]]
        fields(p, set("id kind address country city price nightlyRent owner listed locked rentalUntil guests grade equipment version".split()))
        text(p["address"], 160)
        require(all(integer(p[k], -1 if k == "rentalUntil" else 0) for k in ("price", "nightlyRent", "rentalUntil", "version")),
                "Original property uses invalid numeric ownership fields")
        require(p["kind"] == kind and type(p["country"]) is int and p["country"] == endpoint_row["country"]
                and type(p["city"]) is int and p["city"] == endpoint_row["city"] and p["rentalUntil"] == -1
                and p["grade"] == "E" and p["equipment"] == [] and p["version"] == 0 and p["listed"] is False
                and p["locked"] is (kind == "HOUSE") and p["price"] == (12000 if kind == "HOUSE" else 0)
                and p["nightlyRent"] == (60 if kind == "HOUSE" else 0)
                and p["guests"] == (members if kind == "HOUSE" else [])
                and p["owner"] == {"kind": "CIVILIAN" if kind == "HOUSE" else "PUBLIC",
                                   "id": members[0] if kind == "HOUSE" else original_uuid("government:" + str(home["country"]))},
                "Original population property founding or ownership changed")
    jobs = set()
    for person in people.values():
        fields(person, set("id household name home country city adultAge job workplace location destination gold lastPaidCycle lastNeedsCycle lastRoutineSlot nextTravelTick routine health recoveryUntil position".split()), {"lastWageCycle"})
        value = uuid.UUID(person["id"]).int
        java_hash = ((value >> 96) ^ (value >> 64) ^ (value >> 32) ^ value) & 0xffffffff
        if java_hash >= 2**31:
            java_hash -= 2**32
        seed = java_hash % 100_000
        names = "Alex Morgan Sam Taylor Jordan Avery Riley Robin Casey Jamie Drew Quinn Reese Cameron Skyler Rowan".split()
        surnames = "Park Silva Walker Kim Rivera Chen Singh Lee Brown Mori Stone Reed Khan Costa Woods Lin".split()
        require(person["household"] == household_id and person["home"] == home["id"]
                and type(person["country"]) is int and person["country"] == home["country"]
                and type(person["city"]) is int and person["city"] == home["city"] and type(person["adultAge"]) is int
                and person["adultAge"] == 21 + seed % 45 and person["name"] == names[seed % 16] + " " + surnames[(seed // 13) % 16]
                and seed % 11 != 0 and person["job"] in WAGES and integer(person["health"], 1, 20),
                "The original funded adult was substituted or reclassified from a student")
        kind = "POLICE" if person["job"] == "POLICE" else "WORKSHOP"
        require(person["workplace"] == endpoints[kind]["id"], "Original eligible employer/job identity changed")
        cell(person["position"])
        for key in ("lastPaidCycle", "lastNeedsCycle", "lastRoutineSlot", "recoveryUntil"):
            require(integer(person[key], -1), "Invalid original resident cycle")
        require(integer(person["nextTravelTick"]) and integer(person["gold"], 0, 10**15), "Invalid original resident cash/timing")
        if 'lastWageCycle' in person:
            require(integer(person['lastWageCycle']) and person['lastWageCycle']==person['lastPaidCycle'],
                    'Reported successful wage receipt differs from the original observed paid cycle')
        paid = person["lastPaidCycle"] >= 0
        if daily_phase:
            target=home['id'] if daily_phase=='home' else person['workplace']
            require(paid and person['destination']=='' and person['location']==target
                    and person['routine']==('HOME' if daily_phase=='home' else 'WORKING')
                    and person['gold']==200+salary_count*WAGES[person['job']],
                    'Daily owner lacks its exact home/work arrival and one conserved salary per observed workday')
        else:
            require(person["gold"] == 200 + (WAGES[person["job"]] if paid else 0)
                    and ((paid and person["destination"] == "" and person["location"] == person["workplace"] and person["routine"] == "WORKING")
                         or (not paid and person["destination"] == person["workplace"] and person["location"] == home["id"] and person["routine"] == "COMMUTING")),
                    "Original wage/commute state includes a refill, offscreen arrival, or unearned salary")
        jobs.add(person["job"])
    require(jobs == set(WAGES), "Original automatic employment did not retain both civic and engineer jobs")
    stock_cost = 0
    for business in businesses.values():
        fields(business, set("facility country job cash employees stock lastRestockCycle totalSales totalWages".split()))
        employee = [p for p in people.values() if p["workplace"] == business["facility"]]
        require(len(employee) == 1 and business["employees"] == [employee[0]["id"]] and business["job"] == employee[0]["job"]
                and type(business["country"]) is int and business["country"] == home["country"] and integer(business["cash"], 0, 10**15)
                and integer(business["totalWages"]) and type(business["totalSales"]) is int and business["totalSales"] == 0
                and integer(business["lastRestockCycle"], -1), "Original employer roster or funds were duplicated or substituted")
        stock = business["stock"]
        require(type(stock) is dict, "Original business stock is not an owner map")
        cost = 0
        if business["job"] == "ENGINEER":
            require(set(stock) == {"IRON_INGOT", "STICK"} and all(integer(v, 0, 32) and v % 8 == 0 for v in stock.values())
                    and stock["IRON_INGOT"] == stock["STICK"], "Original isolated workshop restock was replaced or consumed")
            cost = 4 * stock["IRON_INGOT"] + stock["STICK"]
        else:
            require(stock == {}, "Civic employer gained an invented stock owner")
        earned = salary_count*WAGES[employee[0]["job"]] if employee[0]["lastPaidCycle"] >= 0 else 0
        require(business["totalWages"] == earned and business["cash"] + earned + cost == 5000,
                "Original employer did not fund its exact observed salaries from its original account")
        stock_cost += cost
    require(city["publicFunds"] == [{"country": home["country"], "amount": 989600 + stock_cost}],
            "Original treasury does not conserve both founding grants, employer capital and legacy restock payments")
    require(all(type(v) is int for v in city["publicFunds"][0].values()), "Original treasury fields must remain exact integers")
    total = sum(p["gold"] for p in people.values()) + sum(b["cash"] for b in businesses.values()) + sum(f["amount"] for f in city["publicFunds"])
    require(total + city["externalOutflow"] - city["externalInflow"] == city["initialCapital"], "Original population money is not conserved")
    return {"raw": city, "people": people, "properties": properties, "businesses": businesses, "household": households, "total": total}


def owners(directory, phases, final_phase="reopen", daily_schedule=False):
    require(final_phase in {"reopen", "home", "nextwork"} and final_phase in phases, "Missing actual final population phase")
    result, endpoints = {}, None
    for phase, (report, stopped) in phases.items():
        folder = directory / "population-original-owners" / phase
        for name, expected in stopped["owners_sha256"].items():
            require(digest(folder / (name + ".dat")) == expected, "Original stopped owner bytes changed: " + phase + "/" + name)
        current = premises(folder, report)
        require(endpoints is None or endpoints == current, "Separate process changed original physical premise receipts")
        endpoints = current
        geometry(report, endpoints, phase == "fresh")
        society = tag(read_nbt(folder / "hunter_society.dat"), "data", 10)
        raw = tag(tag(society, "huntersgates_society_services", 10), "citylife", 7).decode("utf-8")
        require(raw == stopped["city_json"], "Stopped JSON is not the actual original primary Society CityLife bytes")
        daily_phase=phase if daily_schedule is True and phase in {'home','nextwork'} else None
        live = city_state(report.get("city_json"), report, endpoints, daily_phase)
        saved = city_state(raw, report, endpoints, daily_phase)
        require(type(report.get("initial_capital")) is int and report["initial_capital"] == 1_000_000
                and type(report.get("total_gold")) is int and report["total_gold"] == live["total"], "Reported original money totals differ from their owners")
        result[phase] = live, saved
    for name in OWNERS - {"hunter_society"}:
        require(phases["fresh"][1]["owners_sha256"][name] == phases["reopen"][1]["owners_sha256"][name],
                "Cold process changed an immutable original physical owner")
    for name, expected in phases[final_phase][1]["owners_sha256"].items():
        require(digest(directory / "world/data" / (name + ".dat")) == expected, "Final stopped world lost an original population owner")
    reference = result["fresh"][0]
    immutable_person = set("id household name home country city adultAge job workplace".split())
    for live, saved in result.values():
        for state in (live, saved):
            require(state["properties"] == reference["properties"] and state["household"] == reference["household"],
                    "Reopen or shutdown replaced original property or household ownership")
            for person_id, first in reference["people"].items():
                require(all(state["people"][person_id][k] == first[k] for k in immutable_person),
                        "Reopen or shutdown substituted a resident, job, home or employer")
        for person_id, first in live["people"].items():
            last = saved["people"][person_id]
            require(all(first[k] == last[k] for k in ("gold", "lastPaidCycle", "location", "destination", "routine")),
                    "Shutdown introduced an unobserved salary or commute completion")
        require(live["businesses"] == saved["businesses"] and live["raw"]["publicFunds"] == saved["raw"]["publicFunds"],
                "Shutdown altered an original employer or treasury without a live observation")
    return result, endpoints


def at_premises(position, endpoint_row):
    x, y, z = position
    cx, cz = endpoint_row["chunk"]
    return (math.dist(position, center(endpoint_row["entrance"])) <= 1.4
            or (math.floor(x) // 16, math.floor(z) // 16) == (cx, cz)
            and endpoint_row["door"][1] - 1 <= y <= endpoint_row["door"][1] + 3)


def sample(row, person, endpoints):
    required = set("tick position location destination routine paid_cycle walk_target potential_job_site job_site navigation_done no_ai health".split())
    fields(row, required, {"native_path_target"})
    require(integer(row["tick"]) and integer(row["paid_cycle"], -1)
            and type(row["navigation_done"]) is bool and row["no_ai"] is False,
            "Malformed native movement sample or disabled original AI")
    position = point(row["position"])
    number(row["health"], .000001, 20)
    text(row["potential_job_site"], 512, True); text(row["job_site"], 512, True)
    target = row["walk_target"]
    require(type(target) is dict, "Missing native WALK_TARGET observation")
    if target:
        fields(target, {"position", "speed", "close_enough"})
        point(target["position"], True); number(target["speed"], .000001, 2)
        require(integer(target["close_enough"], 0, 96), "Unbounded native walking target")
    if row.get("native_path_target") is not None:
        point(row["native_path_target"], True)
    if row["destination"]:
        require(row["destination"] == person["workplace"] and row["location"] == person["home"]
                and row["routine"] == "COMMUTING" and row["paid_cycle"] == -1,
                "Pending native commute changed location or received a premature wage")
    else:
        employer = endpoints["POLICE" if person["job"] == "POLICE" else "WORKSHOP"]
        require(row["location"] == person["workplace"] and row["routine"] == "WORKING" and row["paid_cycle"] >= 0
                and at_premises(position, employer), "Sampled original worker has no physical workplace arrival")
    return position


def walks(phases, states, endpoints):
    seen_witnesses = set()
    results = {}
    fresh_saved = states["fresh"][1]
    scene = {tuple(c) for c in phases["fresh"][0]["chunks"]}
    for phase, (report, _) in phases.items():
        live, saved = states[phase]
        entries = indexed(report.get("walks"), "person", 2)
        require(set(entries) == set(live["people"]), "Native observations substituted an original resident")
        for person_id, row in entries.items():
            fields(row, set("person body_witness workplace job first_position last_position actual_distance pending_observed paid first_tick paid_tick samples publication_count publications body_observations maximum_step arrival checkpoint_cut".split()))
            person = live["people"][person_id]
            previous = fresh_saved["people"][person_id] if phase == "reopen" else None
            previously_paid = previous is not None and previous["lastPaidCycle"] >= 0
            employer = endpoints["POLICE" if person["job"] == "POLICE" else "WORKSHOP"]
            require(identity(row["body_witness"]) and row["body_witness"] not in seen_witnesses
                    and row["body_witness"] not in live["people"] and row["workplace"] == person["workplace"]
                    and row["job"] == person["job"] and type(row["paid"]) is bool and type(row["pending_observed"]) is bool
                    and row["paid"] is (person["lastPaidCycle"] >= 0) and integer(row["first_tick"])
                    and integer(row["paid_tick"]), "Original native worker body or employment witness changed")
            seen_witnesses.add(row["body_witness"])
            first, last = point(row["first_position"]), point(row["last_position"])
            distance, maximum = number(row["actual_distance"]), number(row["maximum_step"], 0, 3)
            require(maximum < 3, "Original native worker contains an unexplained per-tick relocation")
            observations = row["body_observations"]
            require(type(observations) is list and 1 <= len(observations) <= 12_000,
                    "Missing bounded actual loaded-body observations")
            previous_tick, first_seen = None, None
            observed_ticks = []
            for observation in observations:
                fields(observation, {"tick", "entity", "loaded_bodies"})
                tick = observation["tick"]
                require(integer(tick) and (previous_tick is None or tick == previous_tick + 1)
                        and integer(observation["loaded_bodies"], 0, 1), "Native body count duplicated a UUID or skipped observation ticks")
                if observation["entity"]:
                    require(observation["entity"] == person_id and observation["loaded_bodies"] == 1,
                            "Observed native body UUID does not belong to its original resident")
                    if first_seen is None:
                        first_seen = tick
                    observed_ticks.append(tick)
                else:
                    require(observation["loaded_bodies"] == 0 and first_seen is None,
                            "Original body disappeared after publication or was hidden behind another lookup")
                previous_tick = tick
            require(first_seen == row["first_tick"] and observed_ticks and observed_ticks[-1] - first_seen < 12_000,
                    "Original body observations omit the first publication or exceed the original commute bound")
            require(type(row["publication_count"]) is int and row["publication_count"] == 1
                    and type(row["publications"]) is list and len(row["publications"]) == 1,
                    "Missing exact original publication receipt or repeated native body publication")
            publication = row["publications"][0]
            fields(publication, {"person", "entity", "tick", "saved_cell", "spawn_cell", "position", "loaded_bodies"})
            spawn, published = point(publication["spawn_cell"], True), point(publication["position"])
            require(publication["person"] == publication["entity"] == person_id
                    and type(publication["loaded_bodies"]) is int and publication["loaded_bodies"] == 1
                    and integer(publication["tick"]) and 0 <= first_seen - publication["tick"] <= 1
                    and published == center(spawn), "Native publication did not retain its exact original UUID and cell center")
            if phase == "reopen":
                expected = cell(previous["position"])
                require(point(publication["saved_cell"], True) == spawn == expected and math.dist(first, published) < 1.5,
                        "Cold original resident was not published at its exact primary saved observed cell")
                require(first_seen > results["fresh"][person_id]["last_tick"], "Reopen reset the original native game clock")
            else:
                require(publication["saved_cell"] == [] or point(publication["saved_cell"], True) == spawn,
                        "Fresh native publication changed an existing observed cell")
                require((math.floor(first[0]) // 16, math.floor(first[2]) // 16) == endpoints["HOUSE"]["chunk"]
                        or math.dist(first, center(endpoints["HOUSE"]["door"])) <= 4,
                        "Original resident first appeared away from its founded native home")
                require(distance > 3 and row["pending_observed"] is True, "Fresh native workers did not begin actual local commutes")
            cut = row["checkpoint_cut"]
            fields(cut, {"tick", "entity", "saved_cell", "position", "loaded_bodies"})
            require(type(cut["tick"]) is int and cut["tick"] == observed_ticks[-1] and cut["entity"] == person_id
                    and type(cut["loaded_bodies"]) is int and cut["loaded_bodies"] == 1 and point(cut["position"]) == last
                    and point(cut["saved_cell"], True) == cell(person["position"]) == cell(saved["people"][person_id]["position"])
                    == tuple(math.floor(v) for v in last),
                    "Original saved cell and stopped primary lack an observed coherent native stop cut")
            samples = row["samples"]
            sample_ticks = [first_seen] + [t for t in observed_ticks if t > first_seen and t % 20 == 0]
            require(type(samples) is list and 1 <= len(samples) <= 128 and [s.get("tick") for s in samples] == sample_ticks[:128],
                    "Native movement samples omitted their original first/20-tick observations")
            path = [(first_seen, first)]
            navigation_observed = False
            for sample_row in samples:
                position = sample(sample_row, person, endpoints)
                require((math.floor(position[0]) // 16, math.floor(position[2]) // 16) in scene,
                        "Actual worker movement escaped its frozen original native scene")
                tick = sample_row["tick"]
                if tick == first_seen:
                    require(position == first, "First native sample changed the observed original position")
                elif tick > path[-1][0]:
                    path.append((tick, position))
                if sample_row["destination"] and (sample_row["walk_target"] or sample_row.get("native_path_target") is not None or not sample_row["navigation_done"]):
                    navigation_observed = True
                if previously_paid:
                    require(sample_row["paid_cycle"] == previous["lastPaidCycle"] and sample_row["destination"] == "",
                            "Already-paid original worker replayed wages or a completed commute after cold load")
            last_tick = observed_ticks[-1]
            if path[-1][0] == last_tick:
                require(path[-1][1] == last, "Last sample differs from the original body's final observed position")
            else:
                path.append((last_tick, last))
            sampled_distance = 0.0
            for (ta, a), (tb, b) in zip(path, path[1:]):
                step = math.dist(a, b)
                require(step <= maximum * (tb - ta) + 1e-6, "Sampled native movement exceeds its observed per-tick maximum")
                sampled_distance += step
            require(distance + 1e-6 >= sampled_distance and distance <= maximum * (last_tick - first_seen) + 1e-6,
                    "Reported actual walking distance credits publication, exceeds native motion, or omits displacement")
            if not previously_paid:
                require(row["pending_observed"] is True and navigation_observed,
                        "Original unpaid commute has no observed native navigation")
            if previously_paid:
                require(row["paid"] is True and row["paid_tick"] == 0 and row["arrival"] == {}
                        and person["lastPaidCycle"] == previous["lastPaidCycle"] and person["gold"] == previous["gold"]
                        and live["businesses"][person["workplace"]]["totalWages"] == fresh_saved["businesses"][person["workplace"]]["totalWages"],
                        "Cold restore paid the already-paid worker a second salary")
            elif row["paid"]:
                arrival = row["arrival"]
                fields(arrival, set("tick entity position workplace ready loaded_bodies location destination routine paid_cycle employer_total_wages".split()))
                arrival_position = point(arrival["position"])
                require(first_seen < row["paid_tick"] <= last_tick and arrival["tick"] == row["paid_tick"]
                        and type(arrival["tick"]) is int and arrival["entity"] == person_id and arrival["workplace"] == person["workplace"]
                        and arrival["ready"] is True and type(arrival["loaded_bodies"]) is int and arrival["loaded_bodies"] == 1
                        and arrival["location"] == person["workplace"] and arrival["destination"] == "" and arrival["routine"] == "WORKING"
                        and arrival["paid_cycle"] == person["lastPaidCycle"] and type(arrival["paid_cycle"]) is int
                        and arrival["employer_total_wages"] == WAGES[person["job"]] and type(arrival["employer_total_wages"]) is int
                        and at_premises(arrival_position, employer) and distance > (3 if phase == "fresh" else 1),
                        "Original funded wage lacks that body's actual ready-workplace arrival")
                for sample_row in samples:
                    require((sample_row["tick"] < row["paid_tick"] and sample_row["paid_cycle"] == -1)
                            or (sample_row["tick"] >= row["paid_tick"] and sample_row["paid_cycle"] == person["lastPaidCycle"]),
                            "Native wage was observed before its actual paid-arrival tick")
                require(math.dist(first, arrival_position) <= maximum * (row["paid_tick"] - first_seen) + 1e-6
                        and math.dist(arrival_position, last) <= maximum * (last_tick - row["paid_tick"]) + 1e-6,
                        "Paid-arrival position is discontinuous with the same native body")
            else:
                require(phase == "fresh" and row["paid_tick"] == 0 and row["arrival"] == {},
                        "Incomplete cold commute or fabricated unpaid arrival receipt")
            if phase == "reopen":
                require(row["paid"] is True and at_premises(last, employer), "Cold original worker did not finish at its ready workplace")
            entries[person_id] = {"last_tick": last_tick, "distance": distance, "paid": row["paid"], "row": row}
        results[phase] = entries
        spans = {(v["row"]["body_observations"][0]["tick"], v["last_tick"]) for v in entries.values()}
        require(len(spans) == 1, "The two original workers were not observed in the same native process ticks")
    require(any(p["destination"] and math.dist(point(results["fresh"][pid]["row"]["last_position"]),
                center(endpoints["POLICE" if p["job"] == "POLICE" else "WORKSHOP"]["entrance"])) > 6
                for pid, p in states["fresh"][0]["people"].items()),
            "Fresh process did not stop with an observed original in-flight commuter")
    return results


def verify(directory, source, repo=ROOT, build=None, built_runtime=None, runtime_directory=None):
    phases = reports(directory, source)
    inputs = verify_inputs(directory, repo, build or repo / "addon/build", built_runtime or repo / BUILT_PROVIDER,
                           source, runtime_directory)
    states, endpoints = owners(directory, phases)
    movement = walks(phases, states, endpoints)
    return {"status": "verified", "source": source, **inputs,
            "scope": "one original native household, exact saved-cell republication, two observed local commutes and funded original wages across separate normal processes",
            "people": sorted(states["fresh"][0]["people"]),
            "processes": {phase: {"session": row["session"], "process_id": row["process_id"]} for phase, (row, _) in phases.items()},
            "observed_walking_distance": {phase: {pid: entry["distance"] for pid, entry in entries.items()} for phase, entries in movement.items()},
            "initial_capital": 1_000_000, "total_gold": states["reopen"][1]["total"],
            "limits": "The exact compiled native probe supplies per-tick maxima and visible-body counts; sparse position samples are independently cross-checked, not a reconstructed every-tick trajectory. Hidden-section UUID exclusion belongs to the original publication guard and its separate native controls. Workshop legacy restock is conserved, not qualified as physical production."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--repo", type=Path, default=ROOT)
    parser.add_argument("--build", type=Path)
    parser.add_argument("--built-runtime", type=Path)
    parser.add_argument("--runtime-directory", type=Path)
    args = parser.parse_args()
    try:
        result = verify(args.directory, args.expected_source, args.repo, args.build, args.built_runtime, args.runtime_directory)
    except (ValueError, OSError, KeyError, TypeError, UnicodeError, subprocess.CalledProcessError) as failure:
        print(json.dumps({"status": "rejected", "reason": str(failure)}, sort_keys=True))
        return 1
    print(json.dumps(result, sort_keys=True))
    return 0


if __name__ == "__main__":
    sys.exit(main())
