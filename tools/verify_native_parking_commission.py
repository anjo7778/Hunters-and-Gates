"""Verify original native PREPARED/economic cuts and committed recovery.

This reader never changes a world or treats an interrupted process as a paid
journey pass. It checks original retained owner bytes and the native halt logs.
"""
from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timezone
import gzip
import hashlib
import io
import json
from pathlib import Path
import re
import struct
import uuid

import native_parking_profiles as parking_profiles

PHASES = ("start", "prepared", "economics", "recovered")
FILES = {phase: "city-parking-commission-" + phase + ".json" for phase in PHASES}
LAUNCH_FILES = {phase: "city-parking-commission-launch-" + phase + ".json" for phase in ("economics", "recovered")}
CUT_CODES = {"prepared": 86, "economics": 87}
CUT_BOUNDARIES = {"prepared": "durableInfrastructure:RETURN/PREPARED", "economics": "durableSociety:RETURN"}
INFRASTRUCTURE = "data/huntersgates_infrastructure.dat"
SOCIETY = "data/hunter_society.dat"
HEX = re.compile(r"[a-f0-9]{64}")
SOURCE = re.compile(r"[a-f0-9]{40}")
ENDPOINT = re.compile(r"native-parking/[a-f0-9]{64}")
MAX_RECEIPT = 4 * 1024 * 1024
CLOCK_FIELDS = ("game_time", "day_time", "native_rate_bits", "native_fraction_bits")
# PrimaryLevelData's untouched NeoForge clock uses -1.0f for vanilla 1:1
# progression. Commissioning cuts precede the explicit Living Time enable.
VANILLA_RATE_BITS = -1082130432
CITY_FIELDS = set(("schema infrastructure initialCapital externalInflow externalOutflow facilityCursor personCursor "
                   "incidentCursor density businessCursor parcelCursor hunterCursor properties civilians households "
                   "businesses incidents reports trainingSessions repairs parcels hunterJourneys publicFunds recovery").split())


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, minimum=0, maximum=2**63-1):
    return type(value) is int and minimum <= value <= maximum


def identity(value):
    try:
        parsed = uuid.UUID(value)
        return type(value) is str and str(parsed) == value and parsed.int != 0
    except (TypeError, ValueError, AttributeError):
        return False


def checksum(value):
    return type(value) is str and bool(HEX.fullmatch(value))


def regular(path):
    require(path.is_file() and not any(parent.is_symlink() for parent in (path, *path.parents)),
            "Missing or linked original commissioning evidence: " + str(path))
    return path


def digest(path):
    with regular(path).open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def text_digest(value):
    require(type(value) is str and 0 < len(value.encode("utf-8")) <= MAX_RECEIPT,
            "Missing bounded canonical original CityLife payload")
    return hashlib.sha256(value.encode("utf-8")).hexdigest()


def unique_pairs(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON evidence field: " + key)
        result[key] = value
    return result


def parse_json(text):
    def invalid_number(value):
        raise ValueError("Non-finite evidence number: " + value)
    return json.loads(text, object_pairs_hook=unique_pairs, parse_constant=invalid_number)


def read(path):
    regular(path)
    require(0 < path.stat().st_size <= MAX_RECEIPT, "Unbounded commissioning receipt")
    result = parse_json(path.read_text(encoding="utf-8"))
    require(type(result) is dict, "Commissioning receipt is not an object")
    return result


def timestamp_micros(value):
    require(type(value) is str, "Missing original process timestamp")
    stamp = datetime.fromisoformat(value.replace("Z", "+00:00"))
    require(stamp.utcoffset() is not None, "Original process timestamp lacks its timezone")
    delta = stamp.astimezone(timezone.utc) - datetime(1970, 1, 1, tzinfo=timezone.utc)
    return (delta.days * 86400 + delta.seconds) * 1_000_000 + delta.microseconds


def header(row, phase, source, run_id):
    require(type(row) is dict and integer(row.get("schema"), 1, 1)
            and row.get("source") == source and row.get("run_id") == run_id
            and row.get("phase") == ("prepared" if phase == "start" else phase)
            and row.get("status") == {"start": "armed", "prepared": "interrupted", "economics": "interrupted", "recovered": "recovered"}[phase]
            and row.get("world_relative") == "world" and checksum(row.get("manifest"))
            and identity(row.get("session")) and integer(row.get("process_id"), 1),
            "Foreign, successful-instead-of-cut or incomplete original commissioning phase: " + phase)
    try:
        stamp = datetime.fromisoformat(row["captured_utc"].replace("Z", "+00:00"))
        require(stamp.utcoffset() is not None, "Commissioning timestamp lacks its timezone")
    except (KeyError, TypeError, AttributeError):
        raise ValueError("Missing actual commissioning process timestamp")
    require(integer(row.get("game_time")) and integer(row.get("day_time"))
            and integer(row.get("native_rate_bits"), VANILLA_RATE_BITS, VANILLA_RATE_BITS)
            and integer(row.get("native_fraction_bits"), 0, 0),
            "Missing original pre-tick native clock at commissioning boundary")
    for field in ("society_sha256", "level_sha256", "player_sha256"):
        require(checksum(row.get(field)), "Missing actual commissioning owner bytes: " + field)


def public_owner(country):
    raw = hashlib.md5(("huntersgates:citylife:government:" + str(country)).encode("utf-8")).digest()
    return str(uuid.UUID(bytes=raw, version=3))


def economies(start):
    """Derive the exact authorized bootstrap independently of summary flags."""
    before_text, expected_text = start.get("citylife_before"), start.get("citylife_expected")
    require(text_digest(before_text) == start.get("citylife_before_sha256")
            and text_digest(expected_text) == start.get("citylife_expected_sha256"),
            "Original canonical CityLife handoff digest changed")
    before, expected = parse_json(before_text), parse_json(expected_text)
    require(type(before) is dict and type(expected) is dict and set(before) == set(expected) == CITY_FIELDS
            and integer(before.get("schema"), 1, 1) and integer(expected.get("schema"), 1, 1),
            "Unknown original CityLife save schema")
    require(before["infrastructure"] == "" and integer(before["initialCapital"], 0, 0)
            and before["properties"] == before["publicFunds"] == []
            and all(before[key] == [] for key in ("businesses", "households", "civilians", "parcels")),
            "Prepared commissioning did not start from the original uncommissioned economic owner")
    permitted = {"infrastructure", "initialCapital", "properties", "publicFunds"}
    require(all(before[key] == expected[key] for key in CITY_FIELDS - permitted)
            and expected["infrastructure"] == start["manifest"],
            "Commissioning changed unrelated original economics, calendars or ownership records")
    properties = expected["properties"]
    require(type(properties) is list and len(properties) == 2 and all(type(row) is dict for row in properties),
            "Commissioning did not register exactly two original public parking properties")
    ids, countries = [], set()
    keys = set("id kind address country city price nightlyRent owner listed locked rentalUntil guests grade equipment version".split())
    for prop in properties:
        require(set(prop) == keys and type(prop["id"]) is str and ENDPOINT.fullmatch(prop["id"])
                and prop["kind"] == "PARKING" and integer(prop["country"], 0, 31) and integer(prop["city"], 0, 8)
                and type(prop["address"]) is str and 0 < len(prop["address"]) <= 160
                and prop["owner"] == {"kind": "PUBLIC", "id": public_owner(prop["country"])}
                and prop["listed"] is False and prop["locked"] is False and prop["rentalUntil"] == -1
                and prop["guests"] == prop["equipment"] == [] and prop["grade"] == "E"
                and all(integer(prop[key], 0, 0) for key in ("price", "nightlyRent", "version")),
                "Actual commissioning substituted a private, purchasable or altered property")
        ids.append(prop["id"]); countries.add(prop["country"])
    require(len(set(ids)) == 2 and set(ids) == {start.get("origin"), start.get("destination")},
            "Original reviewed endpoint identities changed or duplicated")
    funds = expected["publicFunds"]
    require(type(funds) is list and len(funds) == len(countries)
            and all(type(row) is dict and set(row) == {"country", "amount"}
                    and integer(row["country"], 0, 31) and integer(row["amount"], 1_000_000, 1_000_000) for row in funds)
            and {row["country"] for row in funds} == countries
            and integer(expected["initialCapital"], 1_000_000 * len(countries), 1_000_000 * len(countries)),
            "Original one-million-per-country bootstrap was missing or duplicated")
    baseline = {"initial_capital": 0, "property_count": 0, "property_ids": [], "public_funds": {}}
    commissioned = {"initial_capital": expected["initialCapital"], "property_count": 2,
                    "property_ids": sorted(ids), "public_funds": {str(country): 1_000_000 for country in sorted(countries)}}
    require(start.get("before_economy") == baseline and start.get("expected_economy") == commissioned,
            "Commissioning summaries do not match the actual original canonical payloads")
    return before, expected, baseline, commissioned


def validate(records, hashes, source, run_id, through="recovered", fresh=None, reopen=None):
    require(type(source) is str and SOURCE.fullmatch(source) and identity(run_id)
            and through in PHASES[1:], "Invalid exact commissioning source, run or boundary")
    phases = PHASES[:PHASES.index(through)+1]
    require(type(records) is dict and set(records) == set(phases) and type(hashes) is dict
            and set(hashes) == set(phases) and all(checksum(value) for value in hashes.values()),
            "Missing actual ordered native commissioning receipt chain")
    for phase in phases: header(records[phase], phase, source, run_id)
    start = records["start"]
    require(identity(start.get("actor")) and integer(start.get("player_balance"), 0, 0),
            "Original authenticated pre-funding actor is missing")
    chunks = start.get("chunks")
    require(type(chunks) is list and len(chunks) == 49
            and all(type(row) is list and len(row) == 2 and all(integer(v, -1_875_000, 1_875_000) for v in row) for row in chunks)
            and len({tuple(row) for row in chunks}) == 49, "Original 49 generated chunk identities changed")
    _, _, baseline, expected = economies(start)
    for index, phase in enumerate(phases[1:], 1):
        row = records[phase]
        require(row["manifest"] == start["manifest"] and row.get("commissioner") == start["actor"]
                and row.get("committed") is (phase == "recovered")
                and row.get("economy") == (baseline if phase == "prepared" else expected)
                and row.get("citylife_sha256") == start["citylife_before_sha256" if phase == "prepared" else "citylife_expected_sha256"]
                and checksum(row.get("infrastructure_sha256")),
                "Durable commissioning phase, original public economics or actor changed: " + phase)
        require(row.get("predecessor_sha256") == hashes[phases[index-1]] and row.get("start_sha256") == hashes["start"],
                "Commissioning did not consume the exact previous actual process receipt")
        require(all(row[key] == start[key] for key in (*CLOCK_FIELDS, "player_sha256")),
                "Original pre-tick player/native clock changed across commissioning cuts")
        if phase == "prepared":
            require(row["level_sha256"] == start["level_sha256"],
                    "Original level checkpoint changed before the actual PREPARED cut")
        if phase in CUT_CODES:
            require(integer(row.get("exit_code"), CUT_CODES[phase], CUT_CODES[phase])
                    and row.get("boundary") == CUT_BOUNDARIES[phase], "Wrong actual native pre-COMMITTED halt boundary")
        if phase != "prepared":
            prior = records[phases[index-1]]
            require(row.get("input_infrastructure_sha256") == prior["infrastructure_sha256"]
                    and row.get("input_society_sha256") == prior["society_sha256"]
                    and row.get("input_level_sha256") == prior["level_sha256"]
                    and row.get("input_player_sha256") == prior["player_sha256"]
                    and checksum(row.get("launch_sha256")) and checksum(row.get("startup_level_sha256"))
                    and row["level_sha256"] == row["startup_level_sha256"],
                    "Recovery did not read the exact previous durable native owner files")
    first = records["prepared"]
    require((start["session"], start["process_id"]) == (first["session"], first["process_id"])
            and start["society_sha256"] == first["society_sha256"],
            "Actual arm and PREPARED boundary are not the same unchanged process/economic save")
    cuts = [records[phase] for phase in phases[1:]]
    require(len({row["process_id"] for row in cuts}) == len(cuts) and len({row["session"] for row in cuts}) == len(cuts),
            "Native commissioning boundaries did not run in distinct real processes")
    if "economics" in records:
        require(records["economics"]["infrastructure_sha256"] == first["infrastructure_sha256"],
                "Economic durable cut changed PREPARED infrastructure before COMMITTED")
    if through == "recovered":
        row = records["recovered"]
        require(row.get("prepared_sha256") == hashes["prepared"] and row.get("economics_sha256") == hashes["economics"]
                and row["infrastructure_sha256"] != first["infrastructure_sha256"],
                "Committed recovery lacks the exact two prior cuts or original committed state change")
        if fresh is not None:
            summary = {"receipt_file": FILES["recovered"], "receipt_sha256": hashes["recovered"],
                       "start_sha256": hashes["start"], "prepared_sha256": hashes["prepared"], "economics_sha256": hashes["economics"],
                       "process_id": row["process_id"], "session": row["session"], "manifest": row["manifest"],
                       "citylife_sha256": row["citylife_sha256"], "initial_capital": expected["initial_capital"]}
            require(type(fresh) is dict and fresh.get("commissioning_recovery") == summary
                    and fresh.get("process_id") == row["process_id"] and fresh.get("chunks") == chunks
                    and fresh.get("infrastructure", {}).get("fingerprint") == start["manifest"]
                    and fresh.get("infrastructure", {}).get("commissioner") == start["actor"]
                    and fresh.get("custody", {}).get("saved", {}).get("actor") == start["actor"],
                    "Paid fresh process did not use its original exact recovered commissioning handoff")
            if reopen is not None:
                require(type(reopen) is dict and reopen.get("commissioning_recovery") == summary
                        and reopen.get("process_id") not in {row["process_id"] for row in cuts},
                        "Ordinary paid reopen lost the original commissioning history or reused a cut process")
    return {"source": source, "run_id": run_id, "through": through, "manifest": start["manifest"],
            "actor": start["actor"], "initial_capital": expected["initial_capital"]}


@dataclass(frozen=True)
class NbtTag:
    kind: int
    value: object


def read_nbt(path, limit=128 * 1024 * 1024, exact_types=False):
    """Bounded, read-only NBT decoder for original retained save payloads."""
    with gzip.open(regular(path), "rb") as stream:
        raw = stream.read(limit+1)
    return decode_nbt(raw, limit, exact_types)


def decode_nbt(raw, limit, exact_types=False):
    """Use the same bounded decoder for already inflated region payloads."""
    require(0 < len(raw) <= limit, "Unbounded original NBT evidence")
    stream = io.BytesIO(raw)
    budget = [1_000_000]
    def take(count):
        require(0 <= count <= limit, "Invalid original NBT byte length")
        value = stream.read(count); require(len(value) == count, "Truncated original NBT evidence"); return value
    def number(pattern): return struct.unpack(">"+pattern, take(struct.calcsize(pattern)))[0]
    def string():
        # DataInput's modified UTF-8 encodes NUL and UTF-16 surrogates. Names
        # inspected below are ASCII; unrelated original strings remain intact.
        return take(number("H")).replace(b"\xc0\x80", b"\0").decode("utf-8", "surrogatepass")
    def value(kind, depth):
        budget[0] -= 1
        require(budget[0] >= 0 and depth <= 64 and 1 <= kind <= 12, "Unbounded or unknown original NBT tag")
        if exact_types and kind in (5, 6): return take(4 if kind == 5 else 8)
        if kind in (1, 2, 3, 4, 5, 6): return number({1:"b", 2:"h", 3:"i", 4:"q", 5:"f", 6:"d"}[kind])
        if kind == 7: return take(number("i"))
        if kind == 8: return string()
        if kind == 9:
            element, count = number("B"), number("i")
            require(0 <= count <= budget[0] and (count == 0 or 1 <= element <= 12), "Invalid native NBT list")
            entries = [NbtTag(element, value(element, depth+1)) for _ in range(count)]
            return (element, entries) if exact_types else entries
        if kind == 10:
            result = {}
            while (child := number("B")) != 0:
                key = string(); require(key not in result, "Duplicate original NBT owner field")
                result[key] = NbtTag(child, value(child, depth+1))
            return result
        count = number("i"); width = 4 if kind == 11 else 8
        require(0 <= count <= min(limit // width, budget[0]), "Unbounded native NBT array")
        budget[0] -= count
        return tuple(struct.unpack(">"+("i" if kind == 11 else "q")*count, take(count*width)))
    require(number("B") == 10, "Original native owner is not a compound root")
    name = string(); result = value(10, 0)
    require(not stream.read(1), "Trailing original NBT evidence bytes")
    return (name, result) if exact_types else result


def tag(compound, name, kind):
    require(type(compound) is dict and name in compound and compound[name].kind == kind,
            "Missing exact original native owner tag: " + name)
    return compound[name].value


def verify_startup_level(previous, startup, launch_utc, observed_utc):
    """Permit only Main's original pre-spin LONG LastPlayed write.

    Float/double bits, empty-list element types and the root name remain part
    of the comparison. No tag is rewritten in either original evidence file.
    """
    before_name, before = read_nbt(previous, exact_types=True)
    after_name, after = read_nbt(startup, exact_types=True)
    before_data, after_data = tag(before, "Data", 10), tag(after, "Data", 10)
    before_played, after_played = tag(before_data, "LastPlayed", 4), tag(after_data, "LastPlayed", 4)
    require(integer(before_played) and integer(after_played) and after_played > before_played,
            "Native startup did not retain the original advancing LONG LastPlayed timestamp")
    require(timestamp_micros(launch_utc) <= after_played * 1000 <= timestamp_micros(observed_utc),
            "Native LastPlayed timestamp falls outside its actual launch/startup observation")
    before_data = {key: value for key, value in before_data.items() if key != "LastPlayed"}
    after_data = {key: value for key, value in after_data.items() if key != "LastPlayed"}
    before = {**before, "Data": NbtTag(10, before_data)}
    after = {**after, "Data": NbtTag(10, after_data)}
    require(before_name == after_name and before == after,
            "Native startup changed an original typed level.dat field besides Data.LastPlayed")


def owner_paths(start, receipt, phase):
    paths = {SOCIETY: receipt["society_sha256"], "level.dat": receipt["level_sha256"],
             "playerdata/"+start["actor"]+".dat": receipt["player_sha256"]}
    if phase != "start": paths[INFRASTRUCTURE] = receipt["infrastructure_sha256"]
    return paths


def verify_launch(directory, source, phase, live_boundary=False):
    """Bind the host's raw pre-launch observation to the preceding real cut."""
    require(phase in LAUNCH_FILES, "Unknown original commissioning relaunch")
    prior_phase = "prepared" if phase == "economics" else "economics"
    start = read(directory/FILES["start"])
    prior = read(directory/FILES[prior_phase])
    launch = read(directory/LAUNCH_FILES[phase])
    keys = set(("schema status phase source run_id world_relative manifest actor predecessor_sha256 "
                "captured_utc host_process_id level_sha256 player_sha256 society_sha256 infrastructure_sha256").split())
    require(set(launch) == keys and integer(launch.get("schema"), 1, 1) and launch.get("status") == "verified"
            and launch.get("phase") == phase and launch.get("source") == source == start.get("source") == prior.get("source")
            and launch.get("run_id") == start.get("run_id") == prior.get("run_id")
            and launch.get("world_relative") == "world" and launch.get("manifest") == start.get("manifest") == prior.get("manifest")
            and launch.get("actor") == start.get("actor") and integer(launch.get("host_process_id"), 1)
            and launch.get("predecessor_sha256") == digest(directory/FILES[prior_phase]),
            "Missing exact host pre-launch native checkpoint observation")
    require(timestamp_micros(launch.get("captured_utc")) >= timestamp_micros(prior.get("captured_utc")),
            "Host launch observation predates its original native cut")
    for field in ("level_sha256", "player_sha256", "society_sha256", "infrastructure_sha256"):
        require(checksum(launch.get(field)) and launch[field] == prior.get(field),
                "Host pre-launch checkpoint differs from the preceding raw owner: " + field)
    if live_boundary:
        for relative, expected in owner_paths(start, prior, prior_phase).items():
            require(digest(directory/"world"/relative) == expected,
                    "Original native owner changed after the raw pre-launch observation: " + relative)
    return launch


def native_evidence(native):
    """Recompute provider, measured endpoint and frozen plan identities from NBT."""
    binding_tag = tag(native, "binding", 10)
    require(set(binding_tag) == {"schema", "provider", "version", "seed", "dimension", "configuration"}
            and tag(binding_tag, "schema", 3) == 1, "Unknown actual native provider checkpoint schema")
    binding = {key: tag(binding_tag, key, 4 if key == "seed" else 8)
               for key in ("provider", "version", "seed", "dimension", "configuration")}
    require(binding["provider"] == "huntersgates:cityworld" and binding["seed"] == 9
            and binding["dimension"] == "minecraft:overworld" and checksum(binding["configuration"])
            and 0 < len(binding["version"]) <= 80, "Original native endpoint provider binding changed")
    identity_bytes = bytearray()
    def framed(value):
        raw = value.encode("utf-8"); identity_bytes.extend(struct.pack(">i", len(raw))); identity_bytes.extend(raw)
    framed("huntersgates:native_road_navigation:v1"); identity_bytes.extend(struct.pack(">i", 1))
    framed(binding["provider"]); framed(binding["version"]); identity_bytes.extend(struct.pack(">q", binding["seed"]))
    framed(binding["dimension"]); framed(binding["configuration"])
    provider = hashlib.sha256(identity_bytes).hexdigest()
    endpoints, canonical = [], []
    for raw in tag(native, "endpoints", 9):
        require(raw.kind == 10, "Actual native endpoint is not a typed original compound")
        row = raw.value
        require(set(row) == set("provider lot district chunk_x chunk_z hint country city connector berth".split())
                and tag(row, "provider", 8) == provider, "Original endpoint lost its exact bound provider identity")
        lot, district = tag(row, "lot", 8), tag(row, "district", 8)
        x, z, hint, country, city = (tag(row, key, 3) for key in ("chunk_x", "chunk_z", "hint", "country", "city"))
        require(abs(x) <= 124_999 and abs(z) <= 124_999 and -64 <= hint <= 319 and 0 <= country <= 31 and 0 <= city <= 8
                and lot == f"huntersgates:cityworld/minecraft:overworld/9/lot/{x}/{z}"
                and 0 < len(district) <= 128 and not any(ord(c) < 32 for c in district),
                "Actual native lot identity or district is invalid")
        columns = {}
        for key, minimum, maximum in (("connector", 2, 33), ("berth", 49, 49)):
            values = tag(row, key, 9)
            require(minimum <= len(values) <= maximum, "Actual native endpoint lost its bounded complete footprint")
            observed = []
            for value in values:
                require(value.kind == 10 and set(value.value) == {"x", "z", "surface16", "physical"},
                        "Unknown original physical endpoint column")
                column = value.value
                cx, cz, height = (tag(column, k, 3) for k in ("x", "z", "surface16"))
                physical = tag(column, "physical", 8)
                require(abs(cx) <= 2_000_000 and abs(cz) <= 2_000_000 and -1008 <= height <= 5088 and checksum(physical),
                        "Original native endpoint column is unbounded or unproven")
                observed.append((cx, cz, height, physical))
            columns[key] = observed
        connector, berth = columns["connector"], columns["berth"]
        service, center = connector[0], connector[-1]
        require(len({column[:2] for column in connector}) == len(connector)
                and all(abs(a[0]-b[0])+abs(a[1]-b[1]) == 1 and abs(a[2]-b[2]) <= 8 for a, b in zip(connector, connector[1:]))
                and (service[0]//16, service[1]//16) == (x, z)
                and abs(center[0]//16-x)+abs(center[1]//16-z) == 1,
                "Original pedestrian connector is not contiguous from its parking lot to an adjacent road")
        expected_points = [(cx, cz) for cz in range(center[1]-3, center[1]+4) for cx in range(center[0]-3, center[0]+4)]
        require([column[:2] for column in berth] == expected_points
                and all(abs(column[2]-center[2]) <= 8 for column in berth) and berth[24][2] == center[2],
                "Original road berth is incomplete or no longer matches its pedestrian connector")
        java_length = lambda value: len(value.encode("utf-16-be", "surrogatepass"))//2
        text = (f"native_parking_endpoint_v1\n{provider}\n{java_length(lot)}:{lot}\n{java_length(district)}:{district}\n"
                f"{x}|{z}|{hint}|{country}|{city}\npedestrian\n")
        for section in ("connector", "berth"):
            if section == "berth": text += "berth\n"
            text += "".join(f"{cx}|{cz}|{height}|{physical}\n" for cx, cz, height, physical in columns[section])
        fingerprint = hashlib.sha256(text.encode("utf-8")).hexdigest()
        endpoints.append({"id": "native-parking/"+fingerprint, "lot_id": lot, "native_type": "ParkingLot",
                          "country": country, "city": city, "chunk": [x, z], "evidence": fingerprint,
                          "service": [service[0]+.5, service[2]/16.0, service[1]+.5],
                          "berth": [center[0]+.5, center[2]/16.0, center[1]+.5]})
        canonical.append(text)
    ids = [endpoint["id"] for endpoint in endpoints]
    require(len(ids) == len(set(ids)) == 2 and ids == sorted(ids), "Original native manifest endpoint ordering or identity changed")
    identity_text = f"huntersgates:native_infrastructure:v1\n9\n{tag(native, 'geometry', 8)}\n{provider}\n" + "".join(canonical)
    require(hashlib.sha256(identity_text.encode("utf-8")).hexdigest() == tag(native, "fingerprint", 8),
            "Actual frozen native manifest no longer hashes its original measured endpoint footprints")
    return {"binding": binding, "endpoints": endpoints}


def verify_owner_bytes(folder, start, receipt, phase):
    for relative, expected in owner_paths(start, receipt, phase).items():
        require(digest(folder/relative) == expected, "Original commissioning owner bytes changed at " + phase + ": " + relative)
    city = tag(tag(tag(read_nbt(folder/SOCIETY), "data", 10), "huntersgates_society_services", 10), "citylife", 7)
    original = start["citylife_before" if phase in ("start", "prepared") else "citylife_expected"].encode("utf-8")
    require(city == original, "Actual saved Society owner does not contain the exact original canonical CityLife economics")
    if phase == "start":
        require(not (folder/INFRASTRUCTURE).exists(), "Start snapshot already contained a physical infrastructure owner")
        return None
    native = tag(read_nbt(folder/INFRASTRUCTURE, 4*1024*1024), "data", 10)
    require(set(native) == set("schema source seed geometry fingerprint binding commissioner committed endpoints".split())
            and tag(native, "schema", 3) == 3 and tag(native, "source", 8) == "native_parking_endpoint_v1"
            and tag(native, "seed", 4) == 9 and checksum(tag(native, "geometry", 8))
            and tag(native, "fingerprint", 8) == start["manifest"] and tag(native, "commissioner", 8) == start["actor"]
            and tag(native, "committed", 1) == (1 if phase == "recovered" else 0)
            and len(tag(native, "endpoints", 9)) == 2, "Actual native infrastructure schema, manifest, actor or transaction phase changed")
    evidence = native_evidence(native)
    expected = parse_json(start["citylife_expected"])
    require({row["id"] for row in evidence["endpoints"]} == {row["id"] for row in expected["properties"]}
            == {start["origin"], start["destination"]}, "Saved native endpoints do not own the original commissioned public properties")
    for endpoint in evidence["endpoints"]:
        property_row = next(row for row in expected["properties"] if row["id"] == endpoint["id"])
        require((property_row["country"], property_row["city"]) == (endpoint["country"], endpoint["city"])
                and property_row["address"] == f"Public native parking at {endpoint['chunk'][0]}, {endpoint['chunk'][1]}, district {endpoint['city']}",
                "Original CityLife public property address or political owner differs from the native lot")
    return {key: value for key, value in native.items() if key != "committed"}


def verify_cut_log(log, phase, receipt, receipt_hash, host_exit, timed_out):
    require(phase in CUT_CODES and timed_out is False and host_exit == 1,
            "An actual cut requires the Gradle failure from its native halted child, without timeout")
    regular(log); require(log.stat().st_size <= 64*1024*1024, "Unbounded actual commissioning host log")
    text = log.read_text(encoding="utf-8", errors="replace")
    code = CUT_CODES[phase]
    marker = (f"HG_NATIVE_PARKING_COMMISSION_CUT phase={phase} exit_code={code} source={receipt['source']} "
              f"run_id={receipt['run_id']} session={receipt['session']} pid={receipt['process_id']} "
              f"manifest={receipt['manifest']} receipt_sha256={receipt_hash}")
    actual = [line.strip() for line in text.splitlines() if "HG_NATIVE_PARKING_COMMISSION_CUT" in line]
    require(actual == [marker] and re.search(r"finished with non-zero exit value " + str(code) + r"\b", text),
            "Host log lacks the exact sole native halt marker and actual child exit status")


def verify_files(directory, source, through="recovered", fresh=None, reopen=None, live_boundary=False):
    manifest = read(directory/"city-parking-source.json")
    phases = PHASES[:PHASES.index(through)+1]
    records = {phase: read(directory/FILES[phase]) for phase in phases}
    hashes = {phase: digest(directory/FILES[phase]) for phase in phases}
    result = validate(records, hashes, source, manifest.get("run_id"), through, fresh, reopen)
    original_native = None
    for phase in phases:
        native = verify_owner_bytes(directory/"commission-native-owners"/phase, records["start"], records[phase], phase)
        if phase in LAUNCH_FILES:
            receipt = records[phase]
            launch = verify_launch(directory, source, phase)
            startup = directory/"commission-native-owners"/(phase+"-startup")
            require(digest(directory/LAUNCH_FILES[phase]) == receipt["launch_sha256"]
                    and digest(startup/"level.dat_old") == receipt["input_level_sha256"] == launch["level_sha256"]
                    and digest(startup/"level.dat") == receipt["startup_level_sha256"] == receipt["level_sha256"],
                    "Actual startup primary/backup level bytes or their host handoff changed")
            verify_startup_level(startup/"level.dat_old", startup/"level.dat", launch["captured_utc"], receipt["captured_utc"])
        if native is not None:
            require(original_native is None or native == original_native,
                    "Original physical native endpoint/binding contents changed between real commissioning processes")
            original_native = native
    if live_boundary:
        verify_owner_bytes(directory/"world", records["start"], records[through], through)
        if through in LAUNCH_FILES:
            require(digest(directory/"world/level.dat_old") == records[through]["input_level_sha256"],
                    "Original startup backup level bytes changed before the next process")
    if fresh is not None and original_native is not None:
        evidence = native_evidence(original_native)
        require(fresh.get("binding") == evidence["binding"]
                and fresh.get("infrastructure", {}).get("endpoints") == evidence["endpoints"],
                "Paid endpoint receipt differs from independently decoded original native provider/physical manifest")
    return result


def verify_host(directory, source, fresh, reopen, require_passed=True, *, runtime_profile=parking_profiles.LOOSE):
    parking_profiles.selected(runtime_profile)
    host = read(directory/"city-parking-host.json")
    manifest = read(directory/"city-parking-source.json")
    statuses = ("passed",) if require_passed else ("running", "verifying", "passed")
    require(integer(host.get("schema"), 1, 1) and host.get("status") in statuses and "failure" not in host
            and host.get("source") == source and host.get("source_tree") == manifest.get("source_tree")
            and host.get("runtime_profile", parking_profiles.LOOSE) == runtime_profile
            and manifest.get("runtime_profile", parking_profiles.LOOSE) == runtime_profile,
            "Original four-process native parking host did not complete on the exact source")
    rows = host.get("processes")
    phases = ("prepared", "economics", "fresh", "reopen")
    tasks = parking_profiles.TASKS[runtime_profile]
    require(type(rows) is list and len(rows) == 4 and all(type(row) is dict for row in rows)
            and [row.get("phase") for row in rows] == list(phases), "Every actual original parking process must run in the required order")
    native = [read(directory/FILES["prepared"]), read(directory/FILES["economics"]), fresh, reopen]
    require(len({row["process_id"] for row in native}) == 4, "The paid-native proof did not use four distinct actual JVM processes")
    command_prefix = None
    for row, phase, task, report in zip(rows, phases, tasks, native):
        command = row.get("command")
        require(type(command) is list and len(command) >= 2 and all(type(value) is str for value in command)
                and command[-1] == task and all(flag in command for flag in ("--no-daemon", "--console=plain", "--max-workers=2",
                    "-PfullPackRuntime=true", "-PcityRuntime=true", "-PtransportRuntime=true", parking_profiles.FLAGS[runtime_profile]))
                and all(flag not in command for profile, flag in parking_profiles.FLAGS.items() if profile != runtime_profile)
                and "-PcityPreviewRun="+str(host.get("run_label")) in command,
                "Host did not launch the original isolated native parking profile: " + phase)
        require(command_prefix is None or command[:-1] == command_prefix, "Native parking runtime flags or launcher changed between processes")
        command_prefix = command[:-1]
        require(row.get("native_process_id") == report["process_id"] and row.get("native_session") == report["session"]
                and row.get("run_id") == manifest.get("run_id") and integer(row.get("gradle_process_id"), 1)
                and row.get("timed_out") is False and type(row.get("wall_seconds")) in (float, int)
                and 0 < row["wall_seconds"] <= 1200, "Missing exact process identity or preserved native time bound")
        log = directory/("host-"+phase+".log")
        require(digest(log) == row.get("log_sha256"), "Actual native host log changed: " + phase)
        if phase in CUT_CODES:
            checksum_value = digest(directory/FILES[phase])
            require(row.get("native_receipt_sha256") == checksum_value,
                    "Host did not retain the exact actual cut receipt")
            verify_cut_log(log, phase, report, checksum_value, row.get("exit_code"), row.get("timed_out"))
        else:
            require(integer(row.get("exit_code"), 0, 0) and row.get("stopped_report_sha256") == digest(directory/("city-parking-"+phase+"-stopped.json")),
                    "Normal paid process did not succeed and reach its actual ServerStopped boundary")
        if phase in ("economics", "fresh"):
            recovery_phase = "economics" if phase == "economics" else "recovered"
            recovery = read(directory/FILES[recovery_phase])
            verify_launch(directory, source, recovery_phase)
            require(row.get("launch_receipt_sha256") == digest(directory/LAUNCH_FILES[recovery_phase]) == recovery.get("launch_sha256"),
                    "Host did not launch from the exact raw native checkpoint handoff")
    return host
