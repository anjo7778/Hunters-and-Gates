"""Strict two-process evidence for normal saved retry of confirmed original work cargo.

This reader requires actual Society NBT, source-barrel region data, saved playerdata
and the final native ItemEntity. It certifies neither walking nor crash atomicity.
"""
from __future__ import annotations
import argparse
from datetime import datetime
import json
import math
import os
from pathlib import Path
import struct
import uuid
import zlib
from verify_development_restart import (ROOT, SHA, bounded, digest, exact_uuid, hashes,
                                        integer, require, verify_manifest as original_manifest)

STAGES = ("checkpoint", "resume")
OBSERVER_PROPERTIES = ["-Dhuntersgates.developmentRestart=false", "-Dhuntersgates.workshopRestart=false",
                       "-Dhuntersgates.repairRestart=false", "-Dhuntersgates.confirmedCargoRestart=true"]
PHASE_TICKS = 160
DEATH_TICKS = 30
NATIVE_SCHEMA = 2
NBT_LIMIT = 64 * 1024 * 1024
REGION_LIMIT = 64 * 1024 * 1024
OWNER_FILES = {"society_file": "data/hunter_society.dat", "infrastructure_file": "data/huntersgates_infrastructure.dat"}


def verify_manifest(path: Path, repository: Path | None = None) -> dict:
    result = original_manifest(path, repository)
    row = json.loads(bounded(path, 16 * 1024 * 1024))
    for suffix in ("CityWorkCargoRecovery.java", "CityLifeState.java", "CityLifeCodec.java",
                   "NativeSocietyConfirmedCargoDeathGameTests.java", "NativeSocietyWorkCargoRecoveryGameTests.java",
                   "NativeSocietyConfirmedCargoRestartGameTests.java", "ConfirmedCargoRestartServer.java",
                   "run_confirmed_cargo_restart.py", "verify_confirmed_cargo_restart.py",
                   "test_confirmed_cargo_restart_evidence.py"):
        require(any(key.endswith("/" + suffix) for key in row["source_files"]), "Source manifest omits " + suffix)
    for suffix in ("NativeSocietyConfirmedCargoRestartGameTests.class", "ConfirmedCargoRestartServer.class",
                   "CityLifeState$ConfirmedWorkCargoDeath.class"):
        require(any(key.endswith("/" + suffix) for key in row["compiled_files"]), "New native gate was not compiled: " + suffix)
    return result


def vector(value: object) -> list:
    require(type(value) is list and len(value) == 3 and all(type(n) in (int, float) and math.isfinite(n) for n in value), "Invalid actual native XYZ")
    require(-2_000_000 <= value[0] < 2_000_001 and -64 <= value[1] < 4096 and -2_000_000 <= value[2] < 2_000_001, "Original native pose out of bounds")
    return value


def finance(value: object) -> dict:
    require(type(value) is dict and {"initialCapital", "externalInflow", "externalOutflow", "publicFunds", "people", "companies"} <= set(value)
            and set(value) <= {"initialCapital", "externalInflow", "externalOutflow", "publicFunds", "people", "companies", "development", "housingDevelopment", "housing"}, "Missing original account boundary")
    for key in ("initialCapital", "externalInflow", "externalOutflow"):
        integer(value, key, 0, 2**63 - 1)
    # Preserve CityLifeCodec's original bounded record array and its order.
    # An object keyed by country is not the native owner schema.
    funds = value["publicFunds"]
    require(type(funds) is list and 1 <= len(funds) <= 32, "Missing or unbounded original public funds")
    countries = set()
    for row in funds:
        require(type(row) is dict and set(row) == {"country", "amount"}, "Malformed original public fund record")
        country = integer(row, "country", 0, 31)
        integer(row, "amount", 0, 1_000_000_000_000_000)
        require(country not in countries, "Duplicate original public fund country")
        countries.add(country)
    require(type(value["people"]) is dict and value["people"], "Missing original account owner: people")
    for owner, amount in value["people"].items():
        require(type(owner) is str and type(amount) is int and 0 <= amount <= 2**63 - 1, "Invalid original account")
        exact_uuid(owner)
    require(type(value["companies"]) is dict and value["companies"], "Missing original provider accounts")
    for company, accounts in value["companies"].items():
        require(type(company) is str and type(accounts) is dict and set(accounts) == {"cash", "totalSales", "totalWages"}, "Malformed provider account")
        for key in accounts: integer(accounts, key, 0, 2**63 - 1)
    for key in ("development", "housingDevelopment"):
        if key in value: integer(value, key, 0, 2**63 - 1)
    return value


def records(value: object) -> list:
    require(type(value) is list and len(value) == 3, "Three immutable original door/support records required")
    for row in value:
        require(type(row) is dict and set(row) == {"position", "block", "properties"}, "Malformed retained block record")
        require(all(type(n) is int for n in vector(row["position"])) and type(row["properties"]) is dict, "Malformed original cell")
    x, y, z = value[0]["position"]
    require([r["position"] for r in value] == [[x, y, z], [x, y + 1, z], [x, y - 1, z]], "Original immutable dependency order changed")
    require([r["block"] for r in value] == ["minecraft:iron_door", "minecraft:iron_door", "minecraft:smooth_quartz"], "Wrong original finite material")
    require(value[0]["properties"].get("half") == "lower" and value[1]["properties"].get("half") == "upper" and value[2]["properties"] == {}, "Wrong original pair/support identity")
    return value


def proof(base: dict) -> dict:
    return {"kind": "REPAIR", "owner": base["job"], "supplier": base["supplier"], "item": base["item"], "count": 1,
            "cursor": 2, "dimension": base["dimension"], **dict(zip(("x", "y", "z"), base["pose"]))}


def state(value: object, base: dict, cut: str) -> dict:
    require(type(value) is dict, "Missing actual original state")
    for key in ("job", "worker"): require(exact_uuid(value.get(key)) == base[key], "Logical owner replaced: " + key)
    for key, expected in (("cursor", 0), ("restored", 0), ("support_index", 2)):
        integer(value, key, expected, expected)
    require(value.get("paid_ahead") == [] and finance(value.get("finances")) == base["finances"], "Unpaid progress or money changed")
    integer(value, "money", base["money"], base["money"]); integer(value, "tick", 0, 2**63 - 1)
    held = cut != "completed"
    integer(value, "cargo", 1 if held else 0, 1 if held else 0)
    require(value.get("cargo_item") == (base["item"] if held else "") and value.get("cargo_index") == (2 if held else -1)
            and value.get("repair_worker") == (base["worker"] if held else ""), "Original cargo was duplicated, lost or rebound")
    confirmation = value.get("confirmation")
    if cut in ("saved", "loaded"):
        require(type(confirmation) is dict and type(confirmation.get("count")) is int and type(confirmation.get("cursor")) is int,
                "Confirmed native quantities require exact integer types")
    require(confirmation == (proof(base) if cut in ("saved", "loaded") else None), "Exact confirmed death metadata changed")
    if cut == "alive":
        integer(value, "health", 20, 20); require(value.get("body_registered") is True, "Original live body was never registered")
    else:
        integer(value, "health", 0, 0); require(value.get("routine") == "DECEASED" and value.get("body_registered") is False, "Deceased native body was replaced or still present")
    require(value.get("source_empty") is (None if cut == "loaded" else True), "Native source material is not unchanged")
    items = value.get("native_items"); require(type(items) is list and len(items) == (0 if held else 1), "Wrong accepted native material count")
    if items:
        item = items[0]; exact_uuid(item.get("uuid")); vector(item.get("position"))
        require(item.get("item") == base["item"] and type(item.get("count")) is int and item["count"] == 1, "Accepted native item is not the exact original input")
    return value


def verify_publication_ownership(resume: dict, event: dict) -> dict:
    """Every post-publication tick must retain the exact installed item.

    HIDDEN is a valid native section state, not proof of an uninstalled item.
    The final state still requires actual visible, loaded, ticking ownership.
    """
    rows = resume.get("publication_ownership")
    require(type(rows) is list and 1 <= len(rows) < PHASE_TICKS, "Missing bounded native publication ownership")
    fields = {"tick", "uuid", "item", "count", "position", "level_matches", "alive", "removed", "added", "always_ticking",
              "known_uuid", "section_count", "exact_section_member", "section_status", "section_accessible", "visible_same",
              "visible_absent", "entities_loaded", "position_ticking", "event_canceled"}
    previous = None
    for row in rows:
        require(type(row) is dict and set(row) == fields, "Incomplete native publication ownership operands")
        tick = integer(row, "tick", event["tick"], resume["saved_time"])
        require(event["tick"] <= tick <= event["tick"] + 1 if previous is None else tick == previous + 1,
                "Native publication ownership observations omit or repeat an ordinary tick")
        previous = tick
        require(exact_uuid(row["uuid"]) == event["uuid"] and row["item"] == event["item"], "Original native publication identity changed")
        integer(row, "count", 1, 1); integer(row, "section_count", 1, 1); vector(row["position"])
        for key in ("level_matches", "alive", "added", "known_uuid", "exact_section_member"):
            require(row[key] is True, "The released item is no longer installed in its actual native section: " + key)
        for key in ("removed", "always_ticking", "event_canceled"):
            require(row[key] is False, "Invalid native publication state: " + key)
        require(row["section_status"] in ("HIDDEN", "TRACKED", "TICKING"), "Missing actual native section visibility")
        accessible = row["section_status"] != "HIDDEN"
        require(row["section_accessible"] is accessible and row["visible_same"] is accessible
                and row["visible_absent"] is (not accessible), "Native UUID lookup disagrees with section visibility")
        for key in ("entities_loaded", "position_ticking"):
            require(type(row[key]) is bool, "Native chunk readiness must be an actual boolean: " + key)
    final = rows[-1]
    require(final["tick"] == resume["saved_time"] and final["section_status"] == "TICKING"
            and final["entities_loaded"] is True and final["position_ticking"] is True,
            "Normal saved stop requires the same visible item in its loaded ticking native section")
    require(final["position"] == resume["stopped_state"]["native_items"][0]["position"], "Saved item pose differs from its final native ownership observation")
    return {"observed_ticks": len(rows), "hidden_ticks": sum(row["section_status"] == "HIDDEN" for row in rows)}


def verify_pair(checkpoint: dict, resume: dict, host: dict) -> dict:
    require(type(checkpoint) is dict and type(resume) is dict and type(host) is dict, "Missing both normal process receipts")
    schema = checkpoint.get("schema")
    require(type(schema) is int and schema in (1, NATIVE_SCHEMA) and type(resume.get("schema")) is int and resume.get("schema") == schema,
            "Both native phases must use the same supported evidence schema")
    run = exact_uuid(host.get("run")); base = checkpoint.get("baseline")
    require(type(base) is dict and set(base) == {"job", "worker", "supplier", "item", "cargo_index", "pose", "dimension", "finances", "money", "records", "plan", "work_cycle"}, "Malformed original finite baseline")
    exact_uuid(base["job"]); exact_uuid(base["worker"]); vector(base["pose"]); finance(base["finances"]); records(base["records"])
    require(type(base["supplier"]) is str and 0 < len(base["supplier"]) <= 128 and base["item"] == "minecraft:smooth_quartz"
            and base["cargo_index"] == 2 and base["dimension"] == "minecraft:overworld" and SHA.fullmatch(str(base["plan"])), "Wrong original cargo authority")
    integer(base, "money", 1, 2**63 - 1); integer(base, "work_cycle", 0, 2**63 - 1)
    require(resume.get("baseline") == base, "Original baseline changed between JVMs")
    require(host.get("observer_properties") == OBSERVER_PROPERTIES and host.get("phase_tick_limit") == PHASE_TICKS,
            "Only the explicit sole observer and unchanged tick bounds qualify")
    require(host.get("schema") == 1 and host.get("source_mode") == "exact_committed" and type(host.get("source")) is str
            and len(host["source"]) == 40 and all(c in "0123456789abcdef" for c in host["source"]), "Missing frozen committed source")
    paths = []
    for stage, row, status in (("checkpoint", checkpoint, "checkpoint_saved"), ("resume", resume, "passed")):
        require(row.get("schema") == schema and row.get("stage") == stage and row.get("run") == run and row.get("status") == status
                and row.get("native_stop_returned") is True, "Missing successful ordinary saved stop: " + stage)
        integer(row, "pid", 1, 2**63 - 1); integer(row, "tick_rate", 20, 20); integer(row, "native_seed", 606, 606)
        integer(row, "phase_tick_limit", PHASE_TICKS, PHASE_TICKS); integer(row, "death_interval", DEATH_TICKS, DEATH_TICKS)
        start = integer(row, "prepared_tick", 0, 2**63 - 1); stop = integer(row, "saved_time", start, start + PHASE_TICKS - 1)
        integer(row, "boot_time", 0, start); require(type(row.get("world")) is str and Path(row["world"]).name == "native-world", "Wrong native world")
        paths.append(row["world"]); exact_uuid(row.get("observer"))
        require(row.get("original_records") == base["records"] and SHA.fullmatch(str(row.get("witness_sha256", ""))), "Missing immutable original witness")
        require(host.get(stage + "_pid") == row["pid"] and type(host.get(stage + "_exit")) is int and host[stage + "_exit"] == 0
                and host.get(stage + "_timed_out") is False, "Actual process did not finish normally: " + stage)
        require(type(row.get("process_started")) is str and type(row.get("finished")) is str, "Missing actual process chronology")
        require(datetime.fromisoformat(row["process_started"].replace("Z", "+00:00")) <= datetime.fromisoformat(row["finished"].replace("Z", "+00:00")), "Reversed process chronology")
        owners = hashes(row.get("owner_sha256"), 5); require(len(owners) <= 256 and "level.dat" in owners, "Missing actual native owner files")
        for key, actual in OWNER_FILES.items():
            require(row.get(key) == actual and actual in owners, "Missing exact original native SavedData owner: " + key)
        require("playerdata/" + row["observer"] + ".dat" in owners and any(k.startswith("region/") for k in owners), "Missing actual player/source regions")
        chunks = row.get("chunks"); require(type(chunks) is list and len(chunks) == 9 and len({tuple(p) for p in chunks if type(p) is list and len(p) == 2}) == 9, "Exact nine original retained chunks required")
        require(all(type(n) is int for p in chunks for n in p), "Malformed original chunk")
        require(len({p[0] for p in chunks}) == len({p[1] for p in chunks}) == 3, "Original bounded source/drop area changed")
        require(type(row.get("source_barrel_position")) is list and all(type(n) is int for n in vector(row["source_barrel_position"])), "Missing original source barrel")
    require(paths[0] == paths[1] and checkpoint["pid"] != resume["pid"] and checkpoint["process_started"] != resume["process_started"], "This is not a new JVM reopening the same world")
    require(datetime.fromisoformat(resume["process_started"].replace("Z", "+00:00")) >= datetime.fromisoformat(checkpoint["finished"].replace("Z", "+00:00")), "Resume predates actual saved stop")
    require(resume["boot_time"] == checkpoint["saved_time"] and resume["prepared_tick"] == resume["boot_time"], "Native saved clock was changed on resume")
    require(resume.get("previous_witness_sha256") == checkpoint["witness_sha256"] and host.get("before_resume_owner_sha256") == checkpoint["owner_sha256"], "Same stopped owner bytes were not retained")
    require(resume["chunks"] == checkpoint["chunks"] and resume["source_barrel_position"] == checkpoint["source_barrel_position"] and resume["observer"] == checkpoint["observer"], "Original native geometry/player identity changed")
    for key in ("exact_saved_services_loaded", "exact_saved_infrastructure_loaded", "original_forced_chunks_loaded", "native_playerdata_loaded", "original_body_absent", "exact_native_barrel_loaded", "native_entity_chunks_ready"):
        require(resume.get(key) is True, "Missing observed native resume condition: " + key)
    integer(resume, "resume_fixture_constructions", 0, 0); integer(resume, "resume_chunk_tickets_added", 0, 0)
    alive = state(checkpoint.get("before_kill"), base, "alive"); saved = state(checkpoint.get("stopped_state"), base, "saved")
    loaded = state(resume.get("initial_state"), base, "loaded"); completed = state(resume.get("stopped_state"), base, "completed")
    require(checkpoint.get("actual_pending_before_confirmation") is True and checkpoint.get("guarded_denial") is True and checkpoint.get("body_retired_before_stop") is True, "A negative or unregistered death cannot qualify")
    integer(checkpoint, "denied_publications", 1, PHASE_TICKS)
    denied = checkpoint.get("denied_candidates"); require(type(denied) is list and len(denied) == checkpoint["denied_publications"] and len(set(denied)) == len(denied), "Missing actual denied candidate identities")
    for item in denied: exact_uuid(item)
    require(checkpoint.get("publications") == [] and saved["tick"] == checkpoint["saved_time"] and loaded["tick"] == resume["boot_time"]
            and completed["tick"] == resume["saved_time"] and alive["tick"] == checkpoint.get("killed_tick")
            and saved["tick"] - alive["tick"] >= DEATH_TICKS and resume.get("killed_tick") == checkpoint["killed_tick"], "Actual death/reopen timing is incomplete")
    require(0 <= alive["tick"] - checkpoint["prepared_tick"] <= 120, "Original readiness bound changed")
    rows = resume.get("publications"); require(type(rows) is list and len(rows) == 1, "Exactly one ordinary native retry must be observed")
    event = rows[0]; require(type(event) is dict and exact_uuid(event.get("uuid")) == completed["native_items"][0]["uuid"]
                            and event["uuid"] not in denied and event.get("position") == base["pose"] and event.get("item") == base["item"]
                            and type(event.get("count")) is int and event["count"] == 1, "New native item lacks its original exact custody/pose")
    for key in ("guarded", "proof_reserved", "cargo_reserved", "worker_retained", "previously_invisible"): require(event.get(key) is True, "Native publication custody guard missing: " + key)
    require(event.get("event_canceled") is False, "Resume publication remains denied")
    integer(event, "tick", resume["boot_time"] + 1, resume["saved_time"] - DEATH_TICKS)
    integer(resume, "accepted_tick", event["tick"], event["tick"])
    integer(resume, "no_replay_ticks", DEATH_TICKS, PHASE_TICKS - 1)
    require(resume["saved_time"] - resume["accepted_tick"] == resume["no_replay_ticks"], "No ordinary replay observation after successful publication")
    if schema == NATIVE_SCHEMA:
        require(checkpoint.get("publication_ownership") == [], "Denied checkpoint cannot claim a released native item")
        verify_publication_ownership(resume, event)
    return {"run": run, "source": host["source"], "new_jvm": True, "same_world": True, "confirmed_original_input": base["item"],
            "denied_attempts": checkpoint["denied_publications"], "accepted_items": 1, "normal_saved_stop": True,
            "money": base["money"], "repair_progress": 0, "crash_atomicity": False, "walking": False}


class Nbt:
    """Bounded read-only native NBT decoder; no world or evidence writes."""
    def __init__(self, data: bytes):
        require(0 < len(data) <= NBT_LIMIT, "Empty/oversized native NBT"); self.data = data; self.offset = 0; self.nodes = 0
    def take(self, size: int) -> bytes:
        require(type(size) is int and 0 <= size <= len(self.data) - self.offset, "Truncated native NBT")
        value = self.data[self.offset:self.offset + size]; self.offset += size; return value
    def number(self, fmt: str): return struct.unpack(">" + fmt, self.take(struct.calcsize(">" + fmt)))[0]
    def string(self) -> str: return self.take(self.number("H")).decode("utf-8", "strict")
    def tag(self, kind: int, depth: int = 0):
        self.nodes += 1; require(self.nodes <= 2_000_000 and depth <= 64, "Native NBT structure exceeds original evidence budget")
        if kind in (1, 2, 3, 4, 5, 6): return self.number({1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[kind])
        if kind == 8: return self.string()
        if kind == 10:
            result = {}
            while (element := self.number("B")) != 0:
                name = self.string(); require(name not in result, "Ambiguous duplicate native NBT field"); result[name] = self.tag(element, depth + 1)
            return result
        if kind in (7, 9, 11, 12):
            element = self.number("B") if kind == 9 else None; size = self.number("i")
            require(0 <= size <= (NBT_LIMIT if kind == 7 else 2_000_000), "Native NBT array is outside budget")
            if kind == 7: return self.take(size)
            if kind == 9:
                require(element != 0 or size == 0, "Invalid native list type"); return [self.tag(element, depth + 1) for _ in range(size)]
            return [self.number("i" if kind == 11 else "q") for _ in range(size)]
        raise ValueError("Unsupported native NBT kind: " + str(kind))
    def root(self) -> dict:
        require(self.number("B") == 10, "Native NBT root is not a compound"); self.string(); result = self.tag(10)
        require(self.offset == len(self.data), "Trailing bytes in native NBT"); return result


def inflate(payload: bytes, window: int) -> bytes:
    stream = zlib.decompressobj(window); result = stream.decompress(payload, NBT_LIMIT + 1)
    require(len(result) <= NBT_LIMIT and stream.eof and not stream.unused_data and not stream.unconsumed_tail, "Invalid/oversized compressed native evidence")
    return result


def nbt(path: Path) -> dict: return Nbt(inflate(bounded(path, NBT_LIMIT), 31)).root()


def region_chunk(path: Path, x: int, z: int) -> dict | None:
    # Native RegionFile opens a missing region with CREATE and zero offsets.
    # With no stored chunks, clear/close leave that regular file at zero bytes.
    # This is an empty MCA region, never an empty NBT payload or a short header.
    if path.is_file() and not path.is_symlink() and path.stat().st_size == 0: return None
    data = bounded(path, REGION_LIMIT); require(len(data) >= 8192, "Truncated actual native region header")
    offset = 4 * ((x % 32) + 32 * (z % 32)); entry = int.from_bytes(data[offset:offset + 4], "big")
    if entry == 0: return None
    start, sectors = (entry >> 8) * 4096, entry & 255
    require(start >= 8192 and sectors > 0 and start + sectors * 4096 <= len(data), "Invalid native region allocation")
    size = int.from_bytes(data[start:start + 4], "big"); compression = data[start + 4]
    require(1 < size <= sectors * 4096 - 4 and compression in (1, 2, 3), "Invalid or external native region payload")
    payload = data[start + 5:start + 4 + size]
    return Nbt(payload if compression == 3 else inflate(payload, 31 if compression == 1 else 15)).root()


def native_uuid(value: object) -> str:
    require(type(value) is list and len(value) == 4 and all(type(v) is int and -(2**31) <= v < 2**31 for v in value), "Malformed native UUID array")
    return str(uuid.UUID(bytes=b"".join((v & 0xFFFFFFFF).to_bytes(4, "big") for v in value)))


def native_finances(city: dict) -> dict:
    result = {key: city[key] for key in ("initialCapital", "externalInflow", "externalOutflow", "publicFunds")}
    result["people"] = {p["id"]: p["gold"] for p in city["civilians"]}
    result["companies"] = {b["facility"]: {k: b[k] for k in ("cash", "totalSales", "totalWages")} for b in city["businesses"]}
    for key in ("development", "housingDevelopment", "housing"):
        if key in city: result[key] = city[key]["contributions" if key == "housing" else "escrow"]
    return result


def verify_native(case: Path, row: dict, prior: bool) -> dict:
    root = case / ("checkpoint-native-files" if prior else "native-world"); base = row["baseline"]
    require(all(row.get(key) == actual for key, actual in OWNER_FILES.items()), "Only exact original native SavedData owners qualify")
    witness = nbt(case / (row["stage"] + ".nbt"))
    require(witness.get("run") == row["run"] and witness.get("stage") == row["stage"] and witness.get("saved_time") == row["saved_time"]
            and witness.get("seed") == 606 and json.loads(witness["baseline_json"]) == base, "Actual compressed witness does not match the receipt")
    for relative, checksum in row["owner_sha256"].items():
        path = root / relative; require(path.resolve().is_relative_to(root.resolve()) and digest(path) == checksum, "Actual native owner bytes changed: " + relative)
    level = nbt(root / "level.dat"); require(level.get("Data", {}).get("Time") == row["saved_time"], "Native level clock is not the stopped clock")
    require("data/chunks.dat" in row["owner_sha256"], "Original native forced-ticket file is missing")
    forced = nbt(root / "data/chunks.dat")["data"]["Forced"]
    require(type(forced) is list and len(forced) == len(set(forced)) and sorted(forced) == sorted(witness["all_forced_chunks"]),
            "Actual native forced-ticket owner differs from the stopped witness")
    def chunk_key(x, z):
        value = (x & 0xFFFFFFFF) | ((z & 0xFFFFFFFF) << 32)
        return value if value < 2**63 else value - 2**64
    required_chunks = {chunk_key(x, z) for x, z in row["chunks"]}
    require(set(witness["chunks"]) == required_chunks and required_chunks <= set(forced), "Original saved source/drop tickets changed")
    services = nbt(root / row["society_file"])["data"]["huntersgates_society_services"]
    require(services == witness["services"] and nbt(root / row["infrastructure_file"])["data"] == witness["infrastructure"], "Actual original native owner differs from the stopped witness")
    city = json.loads(services["citylife"]); people = [p for p in city["civilians"] if p["id"] == base["worker"]]; jobs = [j for j in city["repairs"] if j["id"] == base["job"]]
    require(len(people) == len(jobs) == 1, "Native Society lost/duplicated the original person/job")
    person, job = people[0], jobs[0]; require(person["health"] == 0 and person["routine"] == "DECEASED" and not person.get("trip"), "Actual saved person is not deceased")
    require(person.get("workCargoDeath") == (proof(base) if prior else None), "Actual native confirmation has wrong custody")
    require(job["cursor"] == job["restored"] == 0 and job["supportIndex"] == 2 and job["paidAhead"] == [], "Actual original native repair was advanced")
    require(job.get("repairWorker") == (base["worker"] if prior else None), "Saved original worker reservation changed")
    expected = {"supplier": base["supplier"], "carrier": base["worker"], "item": base["item"], "cursor": 2} if prior else None
    require(job.get("repairCargo") == expected and native_finances(city) == base["finances"], "Actual cargo/account envelope disagrees with observed recovery")
    actual_records = [{"position": [r["position"][k] for k in ("x", "y", "z")], "block": r["block"], "properties": r["properties"]} for r in job["blocks"]]
    require(actual_records == base["records"], "Actual saved repair record order changed")
    source = row["source_barrel_position"]
    require(source == [witness[k] for k in ("source_x", "source_y", "source_z")], "Witness source position changed")
    cx, cz = source[0] // 16, source[2] // 16
    name = f"region/r.{cx // 32}.{cz // 32}.mca"; require(name in row["owner_sha256"], "Source region is not bound")
    chunk = region_chunk(root / name, cx, cz); require(chunk is not None and chunk.get("xPos") == cx and chunk.get("zPos") == cz, "Wrong actual source chunk")
    barrels = [b for b in chunk.get("block_entities", []) if [b.get(k) for k in ("x", "y", "z")] == source]
    require(len(barrels) == 1 and type(barrels[0].get("keepPacked")) is int and barrels[0]["keepPacked"] == 0,
            "Actual loaded source barrel lacks the original native chunk serialization marker")
    # LevelChunk.getBlockEntityNbtForSaving adds this one marker after the
    # original block entity's saveWithFullMetadata; no gameplay field is ignored.
    native_barrel = {k: v for k, v in barrels[0].items() if k != "keepPacked"}
    require(native_barrel == witness["source_barrel"] and native_barrel.get("id") == "minecraft:barrel" and not native_barrel.get("Items"),
            "Actual native source barrel was reconstructed or replenished")
    observer = witness["observer"]; player = nbt(root / ("playerdata/" + row["observer"] + ".dat"))
    require(native_uuid(observer["id"]) == native_uuid(player["UUID"]) == row["observer"] and player["playerGameType"] == observer["mode"] == 1
            and player["Pos"] == [observer[k] for k in ("x", "y", "z")], "Actual original observer playerdata identity/mode/pose changed")
    require(not any(i.get("id") == base["item"] for i in player.get("Inventory", [])), "Observer collected the finite recovery input")
    all_entities = []
    for x, z in row["chunks"]:
        name = f"entities/r.{x // 32}.{z // 32}.mca"
        if name not in row["owner_sha256"]:
            require(not (root / name).exists(), "Unbound native entity file"); continue
        chunk = region_chunk(root / name, x, z)
        if chunk is not None:
            require(chunk.get("Position") == [x, z], "Wrong native entity chunk"); all_entities.extend(chunk.get("Entities", []))
    require(all(native_uuid(e["UUID"]) != base["worker"] for e in all_entities if "UUID" in e), "A deceased civilian body was saved/hydrated")
    material = [e for e in all_entities if e.get("id") == "minecraft:item" and e.get("Item", {}).get("id") == base["item"]]
    require(len(material) == (0 if prior else 1), "Actual saved native entity region does not contain the exact finite item count")
    if material:
        entity = material[0]; expected_item = row["stopped_state"]["native_items"][0]
        require(native_uuid(entity["UUID"]) == expected_item["uuid"] and entity["Item"].get("count") == 1 and not entity["Item"].get("components")
                and entity.get("Pos") == expected_item["position"], "Native saved item is not the exact observed original publication")
    return {"native_owner_files": len(row["owner_sha256"]), "native_source_barrel": True,
            "native_saved_body_absent": True, "native_saved_items": len(material), "native_playerdata": True}


def verify_run(path: Path, source: str | None = None) -> dict:
    host = json.loads(bounded(path)); require(host.get("status") == "passed", "Host did not complete both normal native processes")
    if source is not None: require(host.get("source") == source, "Wrong frozen source")
    root = path.parent; case = root / "native-case"; checkpoint = json.loads(bounded(case / "checkpoint-result.json")); resume = json.loads(bounded(case / "resume-result.json"))
    require((case / "native-world").resolve() == Path(checkpoint.get("world", "")).resolve(), "Receipt is not bound to this actual native world")
    require(bounded(case / "confirmed-cargo-restart-run.marker").decode("ascii").strip() == host.get("run"), "Original host marker changed")
    manifest = verify_manifest(root / "prepared-source.json"); require(manifest["sha256"] == host.get("prepared_manifest_sha256"), "Prepared source/classes manifest changed")
    require(host.get("observer_properties") == OBSERVER_PROPERTIES, "Wrong independent observer selection")
    prepared = json.loads(bounded(root / "prepared-source.json", 16 * 1024 * 1024))["launch"]
    for key, filename in (("vm_file", "launch-vm-args.txt"), ("program_file", "launch-program-args.txt")):
        candidates = [v for k, v in prepared["argument_files_sha256"].items() if Path(k).name == Path(prepared[key]).name]
        require(len(candidates) == 1 and digest(root / filename) == candidates[0], "Copied canonical launch arguments changed")
    classpath = os.pathsep.join(prepared["classpath"])
    expected_cp = '-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n'
    require(bounded(root / "launch-classpath-args.txt").decode() == expected_cp, "Actual launch classpath differs from the prepared native profile")
    for row in (checkpoint, resume): require(digest(case / (row["stage"] + ".nbt")) == row.get("witness_sha256"), "Stopped witness bytes changed")
    result = verify_pair(checkpoint, resume, host)
    result["checkpoint"] = verify_native(case, checkpoint, True); result["resume"] = verify_native(case, resume, False)
    result["prepared"] = manifest
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__); parser.add_argument("host", type=Path); parser.add_argument("--source")
    args = parser.parse_args(); print(json.dumps(verify_run(args.host, args.source), indent=2))


if __name__ == "__main__": main()
