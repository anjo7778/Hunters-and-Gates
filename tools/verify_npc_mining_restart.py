#!/usr/bin/env python3
"""Independently read original native mining files from four ordinary dedicated JVMs.

This verifies saved operations, treasury movement, real interval boundaries,
original inventory and chest custody, and cold terminal controls. It does not
infer a natural Society-cycle cadence or an XP producer from porter work.
"""
from __future__ import annotations

import argparse
from collections import Counter
import gzip
import hashlib
import io
import json
import math
from pathlib import Path
import struct
import uuid
import zipfile
import zlib

from verify_offline_calendar_restart import ROOT, bounded, digest, require, sha, verify_manifest

STAGES = ("capture", "resume", "cold-roster", "cold-missing")
MARKER = "huntersgates_npc_mining"
SERVICES = "huntersgates_society_services"
BODY_SHA = "c22d021446b22d8c56cf8a59d28f22a480f7709c403bef2d636ae17de49f1c56"
AFTER_SHA = "f61c655fc1889005ac0fb15bce1dc8dbe6126a376ca56e30447f0f2867143e3e"
CALLS_SHA = "86e9965f6f5fb09947c2293d488bd9ed92de13585f9f8061ce18fab3ac3178ad"
BILLING_BODY_SHA = "8cae81c2d95e208249427d08fd60866765c9f4d8895cdc407d1d413f006fd496"
BILLING_AFTER_SHA = "aa07c4656e75915e183e47532f0b11638a460777a3b3be5bb578267f11d1907e"
BILLING_CALLS_SHA = "b36f58b68ecd571978b8e9055d14048b9a98d847e4d136b0ca481c6dd70dce64"
CRYSTAL = "sololeveling:mana_crystal_e"


def integer(value, minimum: int = 0, maximum: int = (1 << 63) - 1) -> int:
    require(type(value) is int and minimum <= value <= maximum, "Invalid bounded native integer")
    return value


def native_economy(rank: int) -> dict:
    """Pinned SLHS-1.0.11 EconomyBalance literals and positive Math.round rules.

    Reserve/base-yield support original ranks1..9; crystal value/item clamp at6.
    The fixture has exactly four original miners, so min(.72,.34+4*.055)=.56.
    Integer ratios avoid Python's different tie-to-even round convention.
    """
    rank = integer(rank, 1, 9)
    reserve = (0, 32, 48, 72, 110, 160, 240, 300, 380, 480)[rank]
    value = (0, 10, 20, 60, 180, 320, 640)[min(rank, 6)]
    base_yield = (0, 1, 1, 2, 2, 3, 4, 5, 6, 8)[rank]

    def rounded(numerator: int, denominator: int = 1) -> int:
        return (2 * numerator + denominator) // (2 * denominator)

    claim = max(100, rounded(reserve * value, 5))
    quantum = 10 if claim < 1_000 else 100 if claim < 10_000 else 500
    claim = max(quantum, rounded(claim, quantum) * quantum)
    operation = rounded(value * base_yield * 56, 100)
    quantum = 5 if operation < 100 else 10 if operation < 1_000 else 50
    operation = max(5, max(quantum, rounded(operation, quantum) * quantum))
    return {"reserve": reserve, "base_yield": base_yield, "claim_cost": claim, "operating_cost": operation,
            "crystal": "sololeveling:mana_crystal_" + ("e", "d", "c", "b", "a", "s")[min(rank, 6) - 1]}


def verify_transforms(report: dict) -> None:
    proof = report.get("transform", {})
    require(set(proof) == {"method", "before_sha256", "after_sha256", "original_calls_sha256", "patched_comparisons"}
            and proof["before_sha256"] == BODY_SHA and proof["after_sha256"] == AFTER_SHA
            and proof["original_calls_sha256"] == CALLS_SHA and type(proof["patched_comparisons"]) is int
            and proof["patched_comparisons"] == 1 and type(proof["method"]) is str and proof["method"],
            "Actual native transformed extraction evidence differs from the reviewed pinned body")
    billing = report.get("billing_transform", {})
    require(set(billing) == {"method", "before_sha256", "after_sha256", "original_calls_sha256", "guarded_defaults"}
            and billing["method"] == "persistentOperation" and billing["before_sha256"] == BILLING_BODY_SHA
            and billing["after_sha256"] == BILLING_AFTER_SHA and billing["original_calls_sha256"] == BILLING_CALLS_SHA
            and type(billing["guarded_defaults"]) is int and billing["guarded_defaults"] == 1,
            "Actual native transformed default-billing evidence differs from the reviewed pinned lookup")


def verify_readiness(report: dict, fixture: dict) -> None:
    """A bounded test-only native load request is not evidence that owners loaded."""
    stage = report.get("stage")
    require(stage in STAGES[1:], "Only a cold process requests the saved operation region")
    boot = integer(report.get("boot_time")); final = integer(report.get("verified_time"), boot)
    loading = report.get("chunk_loading")
    require(type(loading) is dict and set(loading) == {"gate", "dimension", "requested_tick", "chunk_x", "chunk_z", "api", "chunks"},
            "Missing exact bounded native chunk-loading prerequisite")
    operation = fixture["captured_operation"]
    x = integer(operation.get("x"), -30_000_000, 30_000_000) >> 4
    z = integer(operation.get("z"), -30_000_000, 30_000_000) >> 4
    requested = integer(loading["requested_tick"], boot, final)
    require(loading["gate"] == native_id(fixture["gate"]) and loading["dimension"] == "minecraft:overworld"
            and type(loading["chunk_x"]) is int and type(loading["chunk_z"]) is int
            and (loading["chunk_x"], loading["chunk_z"]) == (x, z)
            and loading["api"] == "ServerLevel.setChunkForced/getChunk", "Native load request targets another owner or region")
    chunks = loading["chunks"]
    require(type(chunks) is list and len(chunks) == 9, "The fixture must request exactly the original 3x3 region")
    for row, (cx, cz) in zip(chunks, ((cx, cz) for cx in range(x - 1, x + 2) for cz in range(z - 1, z + 2))):
        require(type(row) is dict and set(row) == {"x", "z", "forced_before", "forced_after"}
                and type(row["x"]) is int and type(row["z"]) is int and (row["x"], row["z"]) == (cx, cz)
                and type(row["forced_before"]) is bool and row["forced_after"] is True,
                "Missing, duplicate, foreign or unretained original fixture chunk ticket")
    ready = report.get("readiness")
    require(type(ready) is list and 2 <= len(ready) <= 16, "Missing bounded original startup readiness observations")
    require(ready[0].get("game_time") == boot and ready[0].get("fixture_chunk_request") is False,
            "The original cold observation must precede the fixture loading request")
    previous = boot; applied = False; loaded = False; loaded_gate = False
    for row in ready:
        require(type(row) is dict, "Invalid native readiness observation")
        now = integer(row.get("game_time"), previous, final); previous = now
        for key in ("fixture_chunk_request", "owners_ready", "entities_loaded", "position_ticking", "gate_present",
                    "original_ownership_query_preserved", "billing_null", "porter_present"):
            require(type(row.get(key)) is bool, "Wrong readiness flag type: " + key)
        require(row["billing_null"] and row["original_ownership_query_preserved"] is row["gate_present"],
                "An actual original ownership query assigned a biller or did not preserve the pending native operation")
        if row["fixture_chunk_request"]:
            require(now >= requested, "Native load was attributed before the recorded request")
            applied = True
        else:
            require(not applied and now <= requested, "Native request ordering was reversed")
        actual_ready = row["owners_ready"] and row["entities_loaded"] and row["position_ticking"]
        if not actual_ready:
            require(row["last_mine_tick"] == fixture["claim_tick"] and row["reserve"] == fixture["initial_reserve"]
                    and row["stored"] == 0 and row["balance"] == fixture["paid_balance"], "Pending native owners mutated mining work")
        if actual_ready and applied:
            loaded = True; loaded_gate |= row["gate_present"]
        if stage == "cold-missing":
            require(not row["gate_present"], "The canceled original gate appeared in the loaded missing-gate control")
    require(loaded, "The request alone cannot prove actual native entity-loaded and ticking readiness")
    require(stage == "cold-missing" or loaded_gate, "The actual saved gate never reappeared in its ready original chunk")


def safe_file(root: Path, relative: str) -> Path:
    require(type(relative) is str and relative and "\\" not in relative, "Invalid evidence path")
    path = root / relative
    require(not Path(relative).is_absolute() and ".." not in Path(relative).parts
            and path.is_file() and not path.is_symlink() and path.resolve().is_relative_to(root.resolve()),
            "Original evidence escaped its retained directory: " + relative)
    return path


class NativeNbt:
    """Strict bounded original NBT, retaining exact numeric/array types.

    Native Society uses byte arrays for JSON domains. Keep those as bytes rather
    than expanding every saved byte into a Python integer object.
    """
    def __init__(self, raw: bytes, *, compressed: bool = True):
        limit = 64 * 1024 * 1024
        if compressed:
            with gzip.GzipFile(fileobj=io.BytesIO(raw)) as source:
                raw = source.read(limit + 1)
        require(len(raw) <= limit, "Oversized original native NBT")
        self.data, self.position, self.types = raw, 0, {}

    def take(self, size: int) -> bytes:
        require(size >= 0 and self.position + size <= len(self.data), "Truncated original native NBT")
        result = self.data[self.position:self.position + size]
        self.position += size
        return result

    def number(self, code: str):
        return struct.unpack(">" + code, self.take(struct.calcsize(code)))[0]

    def text(self) -> str:
        # DataOutput.writeUTF uses modified UTF-8 for NUL and surrogate pairs.
        raw = self.take(self.number("H")).replace(b"\xc0\x80", b"\x00")
        value = raw.decode("utf-8", "surrogatepass")
        return value.encode("utf-16", "surrogatepass").decode("utf-16")

    def value(self, kind: int, path: tuple):
        require(len(path) <= 64, "Original native NBT nesting exceeded")
        self.types[path] = kind
        if kind in (1, 2, 3, 4, 5, 6):
            return self.number({1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[kind])
        if kind == 8:
            return self.text()
        if kind in (7, 11, 12):
            count = self.number("i")
            require(0 <= count <= (32 * 1024 * 1024 if kind == 7 else 1_000_000), "Native array bound exceeded")
            if kind == 7:
                return self.take(count)
            return tuple(self.number("i" if kind == 11 else "q") for _ in range(count))
        if kind == 9:
            child, count = self.number("B"), self.number("i")
            require(0 <= count <= 100_000 and (child in range(1, 13) or child == 0 and count == 0), "Invalid native list")
            return [self.value(child, (*path, str(i))) for i in range(count)]
        require(kind == 10, "Unknown original native NBT type")
        result = {}
        while True:
            child = self.number("B")
            if child == 0:
                return result
            key = self.text()
            require(key not in result and len(result) < 10_000, "Duplicate or excessive original native fields")
            result[key] = self.value(child, (*path, key))

    def root(self) -> dict:
        require(self.number("B") == 10 and self.text() == "", "Expected original unnamed compound root")
        result = self.value(10, ())
        require(self.position == len(self.data), "Trailing bytes after original native owner")
        return result


def nbt(path: Path) -> tuple[dict, dict]:
    reader = NativeNbt(bounded(path, 64 * 1024 * 1024))
    return reader.root(), reader.types


def native_id(value) -> str:
    require(type(value) is tuple and len(value) == 4 and all(type(x) is int and -(1 << 31) <= x < 1 << 31 for x in value),
            "Original native UUID must be exactly four signed integers")
    return str(uuid.UUID(bytes=b"".join(struct.pack(">i", x) for x in value)))


def reported_id(value) -> str:
    require(type(value) is str and str(uuid.UUID(value)) == value, "Expected a canonical observed UUID")
    return value


def identity_rows(rows) -> list[str]:
    require(type(rows) is list and 1 <= len(rows) <= 64 and all(type(row) is dict and set(row) == {"id"} for row in rows),
            "Bounded original identity list required")
    result = [native_id(row["id"]) for row in rows]
    require(len(result) == len(set(result)), "Duplicate native identity")
    return result


def unique(rows, key: str, identity: str) -> dict:
    require(type(rows) is list and len(rows) <= 100_000, "Missing bounded original native record list")
    found = [row for row in rows if type(row) is dict and key in row and native_id(row[key]) == identity]
    require(len(found) == 1, "Expected exactly one current original native owner: " + key + "/" + identity)
    return found[0]


def marker(value: dict, fixture: dict, *, end: str, types: dict | None = None, path: tuple = ()) -> dict:
    keys = {"schema", "id", "gate", "guild", "guild_owner", "team", "crew", "claim_tick", "admitted_tick", "start_cycle", "policy_revision", "end"}
    require(type(value) is dict and set(value) == keys and type(value["schema"]) is int and value["schema"] == 1,
            "Missing, malformed or future optional mining admission")
    require(value["end"] in {"NONE", "NATIVE_COMPLETION", "POLICY_CHANGED", "IDENTITY_CHANGED", "UNAVAILABLE", "RIGHTS_CHANGED", "CLOCK_CHANGED"},
            "Unknown native admission terminal reason")
    for key in ("id", "gate", "guild", "guild_owner", "team"):
        original = "session" if key == "id" else key
        require(native_id(value[key]) == native_id(fixture[original]), "Admission belongs to a different original " + key)
        if types is not None:
            require(types.get((*path, key)) == 11, "Wrong UUID wire type")
    crew = [native_id(member) for member in value["crew"]]
    require(crew == identity_rows(fixture["crew"]) and len(crew) == len(set(crew)) == 4, "Changed or duplicated original admitted team")
    require(integer(value["claim_tick"]) == integer(value["admitted_tick"]) == fixture["claim_tick"]
            and integer(value["start_cycle"]) == fixture["initial_cycle"] and integer(value["policy_revision"], 1) == fixture["admission"]["policy_revision"]
            and value["end"] == end, "Changed original admission checkpoint or terminal state")
    if types is not None:
        for key in ("claim_tick", "admitted_tick", "start_cycle", "policy_revision"):
            require(types.get((*path, key)) == 4, "Wrong mining checkpoint numeric type")
        require(types.get((*path, "schema")) == 3 and types.get((*path, "end")) == 8
                and types.get((*path, "crew")) == 9 and all(types.get((*path, "crew", str(i))) == 11 for i in range(4)),
                "Wrong native admission field type")
    return value


def progress(profiles: list[dict], actor_ids: list[str]) -> dict:
    result = {}
    for identity in actor_ids:
        profile = unique(profiles, "hunterId", identity)
        growth = profile.get("huntersgates_growth")
        require(type(growth) is dict and type(growth.get("schema")) is int, "Missing original adopted growth owner")
        row = {"level": profile["level"], "xp": profile["xp"], "rank": profile["rank"],
               "training": profile["trainingSessions"], "raids": profile["raids"], "wins": profile["wins"],
               "growth_training": growth["training"]}
        if "evolution" in growth:
            row["evolution"] = growth["evolution"]
        result[identity] = row
    return result


def inventory(container: dict, crystal: str = CRYSTAL) -> Counter:
    rows = container.get("Items", [])
    require(type(rows) is list and len(rows) <= 256, "Original inventory bound exceeded")
    slots = set(); result = Counter()
    for row in rows:
        require(type(row) is dict and type(row.get("Slot")) is int, "Missing original inventory slot")
        slot = row["Slot"] & 255
        require(slot not in slots, "Duplicated original item slot"); slots.add(slot)
        require(type(row.get("id")) is str and row["id"] in ("minecraft:stone", crystal)
                and integer(row.get("count"), 1, 64) > 0 and not row.get("components"), "Unexpected created or substituted inventory input")
        result[row["id"]] += row["count"]
    return result


def verify_fixture(fixture: dict) -> None:
    require(fixture.get("schema") == 1 and fixture.get("seed") == 606, "Wrong original capture fixture")
    uuid.UUID(fixture["run"])
    ids = [native_id(fixture[key]) for key in ("guild", "guild_owner", "gate", "team", "session", "porter", "porter_body")]
    require(len(ids) == len(set(ids)), "Aliased original fixture identities")
    crew, actors = identity_rows(fixture["crew"]), identity_rows(fixture["actors"])
    require(len(crew) == 4 and set(actors) == set(crew) | {native_id(fixture["porter"])} and len(actors) == 5,
            "Original crew and separate porter identities required")
    economy = native_economy(fixture["gate_rank"])
    require(fixture["initial_reserve"] == economy["reserve"] and fixture["claim_cost"] == economy["claim_cost"]
            and fixture["operating_cost"] == economy["operating_cost"]
            and fixture["paid_balance"] == 1_000_000 - economy["claim_cost"],
            "Fixture changed the pinned original rank's reserve, registration or operating payment")
    require(integer(fixture["captured_time"]) - integer(fixture["claim_tick"]) >= 3_000
            and fixture["captured_time"] - fixture["claim_tick"] < 6_000, "Capture did not observe the real partial interval")
    integer(fixture["stone_slots"], 1, 256)
    require(fixture["initial_porter_work"] == 0, "Porter prerequisite already contains a work receipt")
    require(fixture["claim_tick"] < integer(fixture["porter_dematerialized_tick"]) <= fixture["captured_time"],
            "Capture did not retain its actual headless native dematerialization observation")
    profile = fixture["porter_profile_admitted"]
    original_porter_profile(profile, fixture)
    require(native_id(profile["presenceEntityId"]) == native_id(fixture["porter_body"]),
            "Initial physical prerequisite was not bound to the original porter profile")
    saved_porter_anchor(profile, fixture)
    initial = fixture["porter_initial_presence"]
    require(initial["game_time"] == fixture["claim_tick"] and initial["porter_profile"] == profile,
            "The initial native physical presence witness was not captured immediately with its original claim")
    verify_headless_porter(initial, fixture, initial=True)
    marker(fixture["admission"], fixture, end="NONE")
    require(fixture["claim_operation"][MARKER] == fixture["admission"], "Admission was not bound to the actual paid original claim")


def verify_snapshot(snapshot: dict, fixture: dict, run: str, stage: str, name: str) -> None:
    require(snapshot.get("schema") == 1 and snapshot.get("run") == run and snapshot.get("stage") == stage
            and snapshot.get("name") == name, "Snapshot belongs to another native process")
    op = snapshot["operation"]
    require(native_id(op["gateId"]) == native_id(fixture["gate"]) and native_id(op["guildId"]) == native_id(fixture["guild"])
            and "billingPlayerId" not in op and op["claimedAtTick"] == fixture["claim_tick"] and op["gateRank"] == fixture["gate_rank"],
            "Original operation identity, null biller or paid claim changed")
    require(native_id(snapshot["guild"]["id"]) == native_id(fixture["guild"])
            and native_id(snapshot["guild"]["ownerUUID"]) == native_id(fixture["guild_owner"])
            and native_id(snapshot["guild_profile"]["slrGuildId"]) == native_id(fixture["guild"]), "Snapshot uses another native financial owner")
    require(snapshot["balance"] == snapshot["guild_profile"]["treasury"], "The original NPC treasury, not a parallel account, pays")
    require(snapshot["progress"] == fixture["baseline_progress"], "Native mining or porter work fabricated earned progress")
    original_porter_profile(snapshot["porter_profile"], fixture)
    if stage == "capture" and name == "admitted":
        present = snapshot.get("original_porter_body_present")
        require(type(present) is int and present in (0, 1)
                and (snapshot["game_time"] < fixture["porter_dematerialized_tick"]) == (present == 1),
                "The stable-progress observation disagrees with the separately observed native dematerialization boundary")
        verify_headless_porter(snapshot, fixture, initial=present == 1)
    elif stage != "resume" or name not in ("rematerialized", "delivered", "verified"):
        verify_headless_porter(snapshot, fixture)


def original_porter_profile(profile: dict, fixture: dict) -> None:
    require(type(profile) is dict and native_id(profile["hunterId"]) == native_id(fixture["porter"])
            and native_id(profile["slrGuildId"]) == native_id(fixture["guild"])
            and profile["status"] == "ACTIVE" and profile["presenceAnchored"] == 1
            and profile["presenceAmbient"] == 0,
            "Original active porter profile, native guild or nonambient anchor was replaced")


def saved_porter_anchor(profile: dict, fixture: dict) -> None:
    anchor = fixture["porter_anchor"]
    require(type(anchor) is dict and set(anchor) == {"x", "y", "z"}
            and all(type(anchor[key]) is float and math.isfinite(anchor[key])
                    and profile["presence" + key.upper()] == anchor[key] for key in anchor),
            "Headless native load changed the exact saved original porter anchor")


def current_porter_body(profile: dict, body: dict, fixture: dict, expected: str) -> None:
    require(type(body) is dict and body.get("id") == "sololeveling:hunter"
            and native_id(body["UUID"]) == expected == native_id(profile["presenceEntityId"])
            and type(body.get("Health")) in (int, float) and math.isfinite(body["Health"]) and body["Health"] > 0,
            "The original physical porter body is absent, substituted, dead or detached from its native profile")
    tags = body.get("NeoForgeData")
    require(type(tags) is dict and tags.get("hs_managed_presence") == 1
            and tags.get("hs_profile_id") == native_id(fixture["porter"])
            and tags.get("hs_guild_id") == native_id(fixture["guild"]),
            "The physical native Hunter does not carry the exact original managed profile/guild identity")


def verify_headless_porter(snapshot: dict, fixture: dict, *, initial: bool = False) -> None:
    profile = snapshot["porter_profile"]; original_porter_profile(profile, fixture); saved_porter_anchor(profile, fixture)
    require(snapshot.get("connected_players") == [] and snapshot.get("observer_connection_registered") == 0,
            "A connected observer was introduced before the separate post-extraction consumer control")
    require(snapshot.get("original_porter_body_present") == int(initial),
            "The original discarded physical body unexpectedly survived or reappeared")
    if initial:
        current_porter_body(profile, snapshot["porter_body_entity"], fixture, native_id(fixture["porter_body"]))
    else:
        require("presenceEntityId" not in profile and "porter_body_entity" not in snapshot,
                "Headless native state must retain only its original anchor, with no dangling or recreated body")


def verify_connected_porter(snapshot: dict, fixture: dict, report: dict) -> None:
    profile = snapshot["porter_profile"]; original_porter_profile(profile, fixture)
    observer = reported_id(report["porter_observer"]); body = reported_id(report["porter_rematerialized_body"])
    original = {native_id(fixture[key]) for key in ("porter_body", "guild_owner", "gate", "guild")}
    original.update(identity_rows(fixture["actors"]))
    require(observer not in original and body not in original and observer != body,
            "Consumer observer or rematerialized body aliases an original owner or its discarded predecessor")
    require(identity_rows(snapshot["connected_players"]) == [observer]
            and snapshot.get("observer_connection_registered") == 1 and snapshot.get("original_porter_body_present") == 0,
            "Physical collection requires the exact separate connected observer and no resurrected predecessor")
    current_porter_body(profile, snapshot["porter_body_entity"], fixture, body)


def verify_flow(fixture: dict, captured: dict, entry: dict, extracted: dict, delivered: dict, final: dict, report: dict) -> dict:
    economy = native_economy(fixture["gate_rank"])
    reserve, cost, crystal = economy["reserve"], economy["operating_cost"], economy["crystal"]
    before, output, last = captured["operation"], extracted["operation"], final["operation"]
    for row in (captured, entry, extracted): verify_headless_porter(row, fixture)
    for row in (delivered, final): verify_connected_porter(row, fixture, report)
    require(extracted["game_time"] < integer(report["porter_observer_joined_tick"])
            < integer(report["porter_rematerialized_tick"]) <= delivered["game_time"],
            "The real nearby observer and new native body must appear only after actual headless paid extraction")
    require(before == fixture["captured_operation"] == entry["operation"] and before["active"] == 1
            and before["stored"] == before["sessionCrystals"] == 0 and before["reserve"] == reserve
            and before["lastMineTick"] == fixture["claim_tick"], "The same partially completed original operation was not reopened")
    for row in (captured, entry):
        marker(row["operation"][MARKER], fixture, end="NONE")
        require(row["balance"] == fixture["paid_balance"] and inventory(row["guild"]["storage"], crystal) == Counter({"minecraft:stone": 64 * fixture["stone_slots"]}),
                "Pre-extraction original cargo, funds or capacity were seeded or altered")
    count = integer(before["reserve"] - output["reserve"], 1, min(64, reserve))
    for row in (extracted, delivered, final):
        end = row["operation"][MARKER]["end"]
        require(end in ("NONE", "NATIVE_COMPLETION"), "Positive paid work did not retain original admission or native completion")
        marker(row["operation"][MARKER], fixture, end=end)
    require(extracted["game_time"] - fixture["claim_tick"] >= 6_000 and extracted["game_time"] - fixture["claim_tick"] < 6_400
            and output["lastMineTick"] == fixture["claim_tick"] + 6_000 and output["stored"] == count,
            "Real original 6,000-tick finite overflow was not observed")
    require(inventory(extracted["guild"]["storage"], crystal) == inventory(captured["guild"]["storage"], crystal), "Extraction bypassed the actually full original inventory")
    require(captured["balance"] - extracted["balance"] == cost
            and extracted["guild_profile"]["totalOperatingExpenses"] - captured["guild_profile"]["totalOperatingExpenses"] == cost
            and extracted["guild_profile"]["miningCrystals"] - captured["guild_profile"]["miningCrystals"] == count,
            "Original payment or native material accounting differs from finite output")
    for identity in identity_rows(fixture["crew"]):
        require(extracted["profiles"][identity]["crystalsMined"] - fixture["captured_crew"][identity]["crystalsMined"] == max(1, count // 4),
                "Native crew material counters changed from their original rule")
    expected = Counter({"minecraft:stone": 64 * (fixture["stone_slots"] - 1), crystal: count})
    for row in (delivered, final):
        require(row["operation"]["stored"] == 0 and row["operation"]["reserve"] == reserve - count
                and row["operation"]["lastMineTick"] == fixture["claim_tick"] + 6_000
                and row["balance"] == captured["balance"] - cost and inventory(row["guild"]["storage"], crystal) == expected
                and inventory(row["chest"], crystal) == Counter({"minecraft:stone": 64}) and row["porter_work"] == 1,
                "Actual porter collection, finite crystal custody or original stone custody was duplicated or lost")
    require(final["game_time"] - delivered["game_time"] >= 40 and final["game_time"] - fixture["claim_tick"] < 12_000,
            "No bounded unchanged replay interval before the next due payment")
    require(report["porter_control_cycle_after"] == report["porter_control_cycle_before"] + 1
            and report["porter_control_cycle_before"] == extracted["cycle"]
            and report["porter_control_cycle_after"] == delivered["cycle"] == final["cycle"]
            and "24,000" in report.get("porter_cycle_disclosure", ""), "The separate consumer cycle prerequisite was omitted or relabeled as elapsed time")
    return {"actual_native_ticks": extracted["game_time"] - fixture["claim_tick"], "operating_payment": cost,
            "native_gate_rank": fixture["gate_rank"], "native_crystal_item": crystal,
            "produced_crystals": count, "collected_crystals": count, "original_porter_work_days": 1,
            "delivery_xp_claimed": False, "natural_society_cycle_cadence_qualified": False}


def block_position(packed: int) -> tuple[int, int, int]:
    value = packed & ((1 << 64) - 1)
    x, y, z = value >> 38, value & 4095, (value >> 12) & ((1 << 26) - 1)
    return x - (1 << 26) if x >= 1 << 25 else x, y - 4096 if y >= 2048 else y, z - (1 << 26) if z >= 1 << 25 else z


def region_chunk(path: Path, x: int, z: int) -> dict:
    raw = bounded(path, 64 * 1024 * 1024)
    return original_chunk(raw, x, z)


def original_chunk(raw: bytes, x: int, z: int) -> dict:
    require(len(raw) >= 8192 and len(raw) % 4096 == 0, "Malformed original native region")
    index = ((x & 31) + (z & 31) * 32) * 4
    offset, sectors = int.from_bytes(raw[index:index + 3], "big"), raw[index + 3]
    require(offset >= 2 and sectors > 0 and (offset + sectors) * 4096 <= len(raw), "Missing or escaped original saved chunk")
    start = offset * 4096; size = int.from_bytes(raw[start:start + 4], "big")
    require(1 < size <= sectors * 4096 - 4 and start + 4 + size <= len(raw), "Invalid native chunk payload bound")
    mode, payload = raw[start + 4], raw[start + 5:start + 4 + size]
    if mode in (1, 2):
        decoder = zlib.decompressobj(31 if mode == 1 else 15)
        payload = decoder.decompress(payload, 16 * 1024 * 1024 + 1)
        require(len(payload) <= 16 * 1024 * 1024 and decoder.eof and not decoder.unused_data and not decoder.unconsumed_tail,
                "Oversized or incomplete original chunk compression")
    else:
        require(mode == 3 and len(payload) <= 16 * 1024 * 1024, "Unsupported or external native chunk payload")
    return NativeNbt(payload, compressed=False).root()


def region_entities(path: Path, region_x: int, region_z: int) -> list[dict]:
    raw = bounded(path, 64 * 1024 * 1024)
    require(len(raw) >= 8192 and len(raw) % 4096 == 0, "Malformed original native entity region")
    entities = []
    for index in range(1024):
        if raw[index * 4:index * 4 + 4] == b"\0\0\0\0": continue
        x, z = region_x * 32 + index % 32, region_z * 32 + index // 32
        chunk = original_chunk(raw, x, z)
        require(chunk.get("Position") == (x, z) and type(chunk.get("Entities")) is list,
                "Original entity chunk position or entity collection does not match its native region slot")
        entities.extend(chunk["Entities"])
        require(len(entities) <= 100_000, "Original retained native entity region exceeds its bounded reader")
    ids = [native_id(entity["UUID"]) for entity in entities]
    require(len(ids) == len(set(ids)), "Duplicated original physical UUID in the retained native entity region")
    return entities


def verify_porter_file_presence(fixture: dict, report: dict, snapshot: dict, profile: dict, entities: list[dict]) -> None:
    original_porter_profile(profile, fixture)
    for key in ("hunterId", "slrGuildId", "status", "presenceAnchored", "presenceAmbient", "presenceEntityId",
                "presenceX", "presenceY", "presenceZ", "presenceLastSeenTick"):
        require(profile.get(key) == snapshot["porter_profile"].get(key),
                "Original final native porter owner differs from its last live observation: " + key)
    ids = [native_id(entity["UUID"]) for entity in entities]
    require(len(ids) == len(set(ids)) and native_id(fixture["porter_body"]) not in ids,
            "The original headless-discarded porter body reappeared or a physical UUID was duplicated")
    bodies = [entity for entity in entities
              if entity.get("NeoForgeData", {}).get("hs_profile_id") == native_id(fixture["porter"])]
    if report["stage"] == "resume":
        verify_connected_porter(snapshot, fixture, report)
        require(len(bodies) == 1, "The native rematerialized porter is missing or has a second body for its original profile")
        current_porter_body(profile, bodies[0], fixture, reported_id(report["porter_rematerialized_body"]))
    else:
        verify_headless_porter(snapshot, fixture)
        require(not bodies and "presenceEntityId" not in profile,
                "Original headless saved state must contain only the same anchored profile and no physical porter body")


def verify_saved_owners(case: Path, fixture: dict, report: dict, snapshot: dict) -> None:
    original = case / "native-final"
    files = report.get("native_files")
    require(type(files) is dict and len(files) == (7 if report["stage"] == "resume" else 6) and "level.dat" in files
            and "data/hunter_society.dat" in files and "data/solocraft_guilds.dat" in files
            and len([x for x in files if x.startswith("data/")]) == 3, "Incomplete original native owner inventory")
    for relative, expected in files.items():
        sha(expected); require(digest(safe_file(original, relative)) == expected, "Original native file does not match its shutdown observation: " + relative)
    level = nbt(original / "level.dat")[0]["Data"]
    require(level["Time"] == report["final_native_time"] and level["Time"] >= snapshot["game_time"], "Original final level.dat time was not saved")
    require(level["WorldGenSettings"]["seed"] == fixture["seed"], "The original saved world seed changed")
    society, kinds = nbt(original / "data/hunter_society.dat"); society = society["data"]
    guilds = nbt(original / "data/solocraft_guilds.dat")[0]["data"]
    op = unique(society["gateMiningOperations"], "gateId", native_id(fixture["gate"]))
    guild = unique(guilds["guilds"], "id", native_id(fixture["guild"]))
    profile = unique(society["guilds"], "slrGuildId", native_id(fixture["guild"]))
    require(op == snapshot["operation"], "Actual final native operation differs from the asserted original operation")
    marker_path = ("data", "gateMiningOperations", str(society["gateMiningOperations"].index(op)), MARKER)
    marker(op[MARKER], fixture, end=snapshot["operation"][MARKER]["end"], types=kinds, path=marker_path)
    require(native_id(guild["ownerUUID"]) == native_id(fixture["guild_owner"]) and guild["xp"] == snapshot["guild"]["xp"]
            and guild["totalClears"] == snapshot["guild"]["totalClears"] and guild["storage"] == snapshot["guild"]["storage"],
            "Original final guild identity, XP or actual saved inventory differs")
    team = unique(guild["teams"], "id", native_id(fixture["team"]))
    require(team["members"] == identity_rows(fixture["crew"]), "Final native team lost or replaced an original crew identity")
    for key in ("treasury", "totalOperatingExpenses", "miningCrystals"):
        require(profile[key] == snapshot["guild_profile"][key], "Actual original Society treasury/material owner differs: " + key)
    require(progress(society["hunters"], identity_rows(fixture["actors"])) == fixture["baseline_progress"],
            "Original saved Hunter growth differs from the no-XP acceptance boundary")
    services = society[SERVICES]
    require(services["schema"] == 4 and services["npc_mining"] == {"schema": 1, "revision": fixture["admission"]["policy_revision"], "enabled": 1},
            "Original services did not persist this exact prospective mining policy")
    require(type(services["life"]) is bytes and len(services["life"]) <= 32 * 1024 * 1024, "Original Life owner is not its native byte-array domain")
    life = json.loads(services["life"].decode("utf-8")); people = [p for p in life["people"] if p["id"] == native_id(fixture["porter"])]
    require(len(people) == 1 and people[0]["career"] == "PORTER" and people[0]["workDays"] == snapshot["porter_work"],
            "Original saved Life owner does not own the asserted porter work checkpoint")
    x, y, z = block_position(fixture["chest"]); chunk_x, chunk_z = x >> 4, z >> 4
    relative = f"region/r.{chunk_x >> 5}.{chunk_z >> 5}.mca"
    require(relative in files, "The actual saved chest region was not retained")
    chunk = region_chunk(original / relative, chunk_x, chunk_z)
    chests = [p for p in chunk["block_entities"] if (p.get("x"), p.get("y"), p.get("z")) == (x, y, z)]
    require(len(chests) == 1 and chests[0]["id"] == "minecraft:chest"
            and inventory(chests[0], native_economy(fixture["gate_rank"])["crystal"])
            == inventory(snapshot["chest"], native_economy(fixture["gate_rank"])["crystal"]), "Original region-file chest custody differs from the observed capacity input")
    ex, ez = op["x"] >> 4, op["z"] >> 4
    entity_relative = f"entities/r.{ex >> 5}.{ez >> 5}.mca"
    require(entity_relative in files, "Original saved physical actors were not retained")
    entities = region_entities(original / entity_relative, ex >> 5, ez >> 5)
    ids = [native_id(e["UUID"]) for e in entities]
    expected_gate = 0 if report["stage"] == "cold-missing" else 1
    require(ids.count(native_id(fixture["gate"])) == expected_gate, "Original saved gate presence differs from the disclosed process control")
    porter_profile = unique(society["hunters"], "hunterId", native_id(fixture["porter"]))
    verify_porter_file_presence(fixture, report, snapshot, porter_profile, entities)
    if report["stage"] == "resume":
        observer_id = reported_id(report["porter_observer"]); relative = "playerdata/" + observer_id + ".dat"
        require(relative in files, "The actual connected observer's original player save was not retained")
        observer = nbt(original / relative)[0]
        require(native_id(observer["UUID"]) == observer_id and observer["playerGameType"] == 0
                and observer["Dimension"] == "minecraft:overworld" and observer["Health"] > 0
                and len(observer["Pos"]) == 3 and sum((a - b) ** 2 for a, b in zip(observer["Pos"], (op["x"] + .5, op["y"], op["z"] + .5))) < 16 * 16,
                "The original saved observer is not the exact living local survival player used for native rematerialization")


def verify_mining_manifest(path: Path, repository: Path | None = None) -> dict:
    verified = verify_manifest(path, repository)
    raw = json.loads(bounded(path, 16 * 1024 * 1024))
    for name in ("NativeNpcMiningAdmission.java", "NativeNpcMiningStorage.java", "NativeNpcMiningBytecode.java",
                 "NpcMiningRestartServer.java", "NativeSocietyNpcMiningGameTests.java", "run_npc_mining_restart.py",
                 "TestHunters.java", "verify_npc_mining_restart.py", "test_npc_mining_restart_evidence.py"):
        require(any(p.endswith("/" + name) for p in raw["source_files"]), "Missing mining source binding: " + name)
    for name in ("NpcMiningRestartServer.class", "NativeSocietyNpcMiningGameTests.class", "TestHunters.class"):
        require(any(p.endswith("/" + name) for p in raw["compiled_files"]), "Uncompiled native mining fixture: " + name)
    require(any(p.endswith("/society/compat/NativeNpcMiningBytecode.class") for p in raw["compiled_files"])
            and not any(p.endswith("/society/mixin/NativeNpcMiningBytecode.class") for p in raw["compiled_files"]),
            "The ordinary helper must be compiled outside the reserved mixin package without stale classes")
    return verified


def verify_archive(root: Path, stage: str, manifest: dict, native_files: dict) -> None:
    require(type(manifest) is dict and set(manifest) == {"path", "sha256", "files"}
            and manifest["path"] == stage + "-world.zip" and type(manifest["files"]) is dict
            and 6 <= len(manifest["files"]) <= 20_000, "Incomplete original full-world archive manifest")
    archive = safe_file(root, manifest["path"])
    require(digest(archive) == manifest["sha256"], "Original full-world archive changed")
    with zipfile.ZipFile(archive) as saved:
        require(len(saved.infolist()) == len(manifest["files"]) and set(saved.namelist()) == set(manifest["files"]),
                "Duplicate or missing files in original world archive")
        for item in saved.infolist():
            name = item.filename
            require(not Path(name).is_absolute() and ".." not in Path(name).parts and "\\" not in name
                    and not item.is_dir() and item.file_size <= 64 * 1024 * 1024,
                    "Unsafe or oversized original native archive member")
            with saved.open(item) as stream:
                require(hashlib.file_digest(stream, "sha256").hexdigest() == manifest["files"][name],
                        "Original native world failed independent archive readback")
    require(all(manifest["files"].get(name) == checksum for name, checksum in native_files.items()),
            "The native owner files did not come from this complete original world archive")


def verify_run(path: Path, source: str | None = None) -> dict:
    root = path.parent; host = json.loads(bounded(path)); run = host.get("run"); uuid.UUID(run)
    require(host.get("schema") == 1 and host.get("status") == "passed" and type(host.get("processes")) is list
            and [p.get("stage") for p in host["processes"]] == list(STAGES), "All four original dedicated process stages are required")
    if source is not None:
        require(host.get("source") == source and host.get("source_mode") == "exact_committed", "Exact committed source was not qualified")
    manifest = verify_mining_manifest(root / "prepared-source.json")
    require(manifest["sha256"] == host["prepared_manifest_sha256"], "Host prepared source binding changed")
    processes = host["processes"]; pids = [integer(p.get("pid"), 1) for p in processes]
    require(len(set(pids)) == 4 and all(p.get("exit") == 0 and p.get("timed_out") is False for p in processes),
            "A process was reused, timed out, or failed normal native exit")
    fixture, _ = nbt(root / "capture/fixture.nbt"); verify_fixture(fixture)
    require(fixture["run"] == run, "Captured fixture belongs to another host run")
    fixture_hash = digest(root / "capture/fixture.nbt")
    reports, snapshots = {}, {}
    expected_snapshots = {"capture": {"admitted", "verified"}, "resume": {"entry", "extracted", "rematerialized", "delivered", "verified"},
                          "cold-roster": {"entry", "terminal-before-retry", "verified"}, "cold-missing": {"entry", "verified"}}
    for process in processes:
        stage = process["stage"]; case = root / stage
        report = json.loads(bounded(case / (stage + "-result.json")))
        reports[stage] = report
        require(report.get("schema") == 1 and report.get("status") == "success" and report.get("run") == run
                and report.get("stage") == stage and report.get("pid") == process["pid"]
                and report.get("normal_native_shutdown") is True and report.get("native_seed") == 606,
                "Missing original asserted and normally saved native process result: " + stage)
        require(digest(case / "fixture.nbt") == fixture_hash == report["fixture_sha256"], "Fixture identity was rebuilt between processes")
        verify_transforms(report)
        observed = report.get("snapshots")
        require(type(observed) is dict and set(observed) == {stage + "-" + n + ".nbt" for n in expected_snapshots[stage]}, "Missing or substituted original native observations")
        snapshots[stage] = {}
        for name in expected_snapshots[stage]:
            filename = stage + "-" + name + ".nbt"; original = safe_file(case, filename)
            require(digest(original) == observed[filename], "Native observation bytes changed")
            value = nbt(original)[0]; verify_snapshot(value, fixture, run, stage, name); snapshots[stage][name] = value
        if stage == "capture":
            require(report.get("porter_dematerialized_tick") == fixture["porter_dematerialized_tick"]
                    and fixture["porter_initial_presence"]["game_time"] < fixture["porter_dematerialized_tick"]
                    <= snapshots[stage]["verified"]["game_time"],
                    "The actual headless body-to-anchor transition was not observed between original capture snapshots")
        elif stage == "resume":
            for name in ("rematerialized", "delivered", "verified"):
                verify_connected_porter(snapshots[stage][name], fixture, report)
            require(snapshots[stage]["rematerialized"]["game_time"] == report["porter_rematerialized_tick"]
                    and snapshots[stage]["extracted"]["game_time"] < report["porter_observer_joined_tick"]
                    < report["porter_rematerialized_tick"] <= snapshots[stage]["delivered"]["game_time"]
                    and snapshots[stage]["rematerialized"]["operation"] == snapshots[stage]["extracted"]["operation"]
                    and snapshots[stage]["rematerialized"]["guild"]["storage"] == snapshots[stage]["extracted"]["guild"]["storage"]
                    and snapshots[stage]["rematerialized"]["balance"] == snapshots[stage]["extracted"]["balance"]
                    and snapshots[stage]["rematerialized"]["porter_work"] == 0,
                    "Native rematerialization changed work or custody before the separate original consumer prerequisite")
        verify_saved_owners(case, fixture, report, snapshots[stage]["verified"])
        verify_archive(root, stage, host["world_archives"][stage], report["native_files"])
        if stage != "capture":
            require(report.get("fresh_jvm_registry_empty") is True and host["capture_native_files"] == process.get("native_before"),
                    "Continuation did not start from the exact original capture bytes in a genuinely fresh JVM")
            for relative, expected in host["capture_native_files"].items():
                require(digest(safe_file(root / "capture/native-final", relative)) == expected, "Original saved departure changed")
            require(report["boot_time"] == reports["capture"]["final_native_time"]
                    and report["boot_time"] - fixture["claim_tick"] < 6_000, "Normal level.dat startup failed to preserve the original partial mining interval")
            verify_readiness(report, fixture)
    flow = verify_flow(fixture, snapshots["capture"]["verified"], snapshots["resume"]["entry"], snapshots["resume"]["extracted"],
                       snapshots["resume"]["delivered"], snapshots["resume"]["verified"], reports["resume"])
    for stage, end in (("cold-roster", "IDENTITY_CHANGED"), ("cold-missing", "RIGHTS_CHANGED")):
        row = snapshots[stage]["verified"]; report = reports[stage]
        require(snapshots[stage]["entry"]["operation"] == fixture["captured_operation"], "Negative fixture did not begin with the original saved operation")
        marker(row["operation"][MARKER], fixture, end=end)
        require(row["operation"]["reserve"] == fixture["initial_reserve"] and row["operation"]["stored"] == row["operation"]["sessionCrystals"] == 0
                and row["balance"] == fixture["paid_balance"] and row["porter_work"] == 0
                and inventory(row["guild"]["storage"], native_economy(fixture["gate_rank"])["crystal"]) == Counter({"minecraft:stone": 64 * fixture["stone_slots"]})
                and inventory(row["chest"], native_economy(fixture["gate_rank"])["crystal"]) == Counter() and integer(report["unchanged_replay_ticks"], 40) >= 40,
                "Rejected original admission produced resources, XP, custody or a work checkpoint")
        if stage == "cold-roster":
            require(report.get("restored_original_team") is True and row["operation"]["lastMineTick"] == fixture["claim_tick"]
                    and row["profiles"] == snapshots[stage]["entry"]["profiles"], "A restored rejected team released or credited original crew")
        else:
            require(report.get("omitted_gate") == native_id(fixture["gate"]) and row["operation"]["active"] == 0
                    and report["boot_time"] <= row["operation"]["lastMineTick"] <= row["game_time"], "Loaded missing-gate closure did not retain its real native stop boundary")
    return {"schema": 1, "status": "passed", "source": host["source"], "source_mode": host["source_mode"], "run": run,
            "pids": pids, "prepared_manifest_sha256": manifest["sha256"], "native_operation": native_id(fixture["gate"]),
            "admission": native_id(fixture["session"]), "original_guild": native_id(fixture["guild"]), **flow,
            "cold_roster_revival_denied": True, "loaded_missing_gate_denied": True, "original_files_independently_decoded": True}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path); parser.add_argument("--source"); parser.add_argument("--output", type=Path)
    args = parser.parse_args(); result = verify_run(args.report, args.source)
    text = json.dumps(result, indent=2) + "\n"
    if args.output:
        require(not args.output.exists(), "Do not overwrite retained verification evidence"); args.output.write_text(text, encoding="utf-8")
    print(text, end="")


if __name__ == "__main__":
    main()
