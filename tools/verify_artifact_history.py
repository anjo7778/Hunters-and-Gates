#!/usr/bin/env python3
"""Independently read prospective Aegis history and original normal-save custody.

The component mode qualifies controlled native transactions and original factory
reopens. The optional acquisition mode additionally requires the unchanged fresh
native NPC acquisition verifier. Neither mode promises cross-file crash atomicity.
"""
from __future__ import annotations

import argparse
import copy
from dataclasses import dataclass
import hashlib
import json
import math
from pathlib import Path
import struct
import uuid
import zlib

from verify_npc_mining_restart import NativeNbt, native_id, safe_file
from verify_offline_calendar_restart import bounded, digest, require, sha

UNIQUE = "huntersgates_unique_aegis"
COUNTRY = "huntersgates_countries"
SERVICES = "huntersgates_society_services"
CHRONICLE = "huntersgates_world_chronicle"
ITEM = "huntersgates:eternal_aegis"
CORE = "huntersgates:aegis_core"
KINDS = {"CORE_RECOVERED", "RESTORED", "PLAYER_HANDOFF", "ESCROW_DEPOSITED", "ESCROW_WITHDRAWN", "AUCTION_SETTLED", "ESTATE_SETTLED"}
GAPS = {"PAUSED", "RESUMED", "CAPACITY", "SOURCE_UNAVAILABLE", "CLOCK_CHANGED", "CURRENT_OWNER_CHANGED", "UNCONFIRMED_NATIVE_CHANGE", "ARCHIVE_UNAVAILABLE", "ARCHIVE_CONFLICT"}
LONG_MAX = (1 << 63) - 1


def exact_json(raw: bytes) -> dict:
    def pairs(rows):
        result = {}
        for key, value in rows:
            require(key not in result, "Duplicate original JSON field")
            result[key] = value
        return result
    value = json.loads(raw.decode("utf-8"), object_pairs_hook=pairs,
                       parse_constant=lambda _: (_ for _ in ()).throw(ValueError("Nonfinite JSON")))
    require(type(value) is dict, "Original JSON root must be an object")
    return value


def integer(value, low=0, high=LONG_MAX):
    require(type(value) is int and low <= value <= high, "Invalid bounded original integer")
    return value


def identifier(value):
    require(type(value) is str and str(uuid.UUID(value)) == value, "Noncanonical original UUID")
    return value


@dataclass(frozen=True)
class Node:
    value: object
    types: dict
    path: tuple = ()

    def kind(self, expected):
        require(self.types.get(self.path) == expected, "Wrong original NBT type: " + "/".join(self.path))
        return self

    def keys(self, required, optional=()):
        self.kind(10)
        require(type(self.value) is dict and set(required) <= set(self.value)
                and set(self.value) <= set(required) | set(optional), "Wrong original field set: " + "/".join(self.path))
        return self

    def child(self, key, kind=None):
        require(type(self.value) is dict and key in self.value, "Missing original field: " + str(key))
        result = Node(self.value[key], self.types, (*self.path, key))
        return result.kind(kind) if kind is not None else result

    def rows(self, maximum):
        self.kind(9)
        require(type(self.value) is list and len(self.value) <= maximum, "Original list exceeds bound")
        return [Node(value, self.types, (*self.path, str(index))).kind(10) for index, value in enumerate(self.value)]

    def number(self, kind=4, low=0, high=LONG_MAX):
        self.kind(kind)
        return integer(self.value, low, high)

    def text(self, maximum=160):
        self.kind(8)
        require(type(self.value) is str and len(self.value) <= maximum, "Invalid original bounded text")
        return self.value

    def identity(self):
        self.kind(11)
        return native_id(self.value)


def decode_nbt(raw):
    reader = NativeNbt(raw)
    value = reader.root()
    return Node(value, reader.types).kind(10)


def named(text):
    return str(uuid.UUID(bytes=hashlib.md5(text.encode("utf-8")).digest(), version=3))


def country_region(seed, country):
    integer(country, 0, 31)
    return named(f"huntersgates:history:country:v1:{seed}:{country}")


def actor(node, *, custody=False):
    node.keys({"kind", "id"})
    kind = node.child("kind").text(16)
    require(kind in ({"PLAYER", "HUNTER", "GUILD", "CIVILIAN"} if custody else {"PLAYER", "HUNTER"}), "Unknown original actor kind")
    return {"kind": kind, "id": node.child("id").identity()}


def mark(node):
    node.keys({"identity", "owner", "token", "revision", "ready_at"})
    result = {key: node.child(key).identity() for key in ("identity", "owner", "token")}
    result.update({key: node.child(key).number() for key in ("revision", "ready_at")})
    require(result["identity"] != result["token"], "Claim token cannot be its lineage")
    return result


def baseline(node):
    stage = node.child("stage").text(16)
    require(stage in {"EMPTY", "CORE", "RELIC"}, "Unknown adoption baseline")
    if stage == "EMPTY":
        node.keys({"stage"})
        return {"stage": stage}
    node.keys({"stage", "identity", "owner", "token", "revision", "ready_at"}, {"instance"})
    result = {"stage": stage, **{key: node.child(key).identity() for key in ("identity", "owner", "token")}}
    result.update({key: node.child(key).number(low=-1 if stage == "CORE" else 0) for key in ("revision", "ready_at")})
    result["instance"] = node.child("instance").identity() if "instance" in node.value else None
    require(result["identity"] != result["token"], "Baseline identity/token collision")
    require(stage != "CORE" or result["instance"] is not None and result["revision"] == result["ready_at"] == -1,
            "A core baseline cannot invent a restored claim")
    return result


def observation(node):
    node.keys({"kind", "identity", "from", "to", "originals", "paid", "cycle", "tick", "country"}, {"before", "after", "instance"})
    kind = node.child("kind").text(32)
    require(kind in KINDS, "Unknown completed artifact operation")
    row = {"kind": kind, "identity": node.child("identity").identity(), "from": actor(node.child("from")), "to": actor(node.child("to")),
           "before": mark(node.child("before")) if "before" in node.value else None,
           "after": mark(node.child("after")) if "after" in node.value else None,
           "instance": node.child("instance").identity() if "instance" in node.value else None,
           "paid": node.child("paid").number(high=1_000_000_000_000), "cycle": node.child("cycle").number(),
           "tick": node.child("tick").number(), "country": node.child("country").number(3, 0, 31)}
    originals = []
    for value in node.child("originals").rows(2):
        value.keys({"id"}); originals.append(value.child("id").identity())
    row["originals"] = originals
    require(len(set(originals)) == len(originals) and row["identity"] not in originals
            and row["identity"] not in {row["from"]["id"], row["to"]["id"]}
            and not set(originals) & {row["from"]["id"], row["to"]["id"]}
            and (row["from"]["id"] != row["to"]["id"] or row["from"] == row["to"]), "Ambiguous native source identities")
    same = row["from"] == row["to"]
    if kind == "CORE_RECOVERED":
        require(same and row["from"]["kind"] == "HUNTER" and row["before"] is row["after"] is None
                and len(originals) == 1 and row["instance"] is not None and row["paid"] == 0, "Invalid completed core recovery roles")
    elif kind == "RESTORED":
        after = row["after"]
        require(same and row["before"] is None and after is not None and after["revision"] == after["ready_at"] == 0
                and after["identity"] == row["identity"] and after["owner"] == row["to"]["id"]
                and row["instance"] is not None and row["paid"] == 0
                and len(originals) == (0 if row["to"]["kind"] == "PLAYER" else 2), "Invalid completed restoration roles")
    else:
        before, after = row["before"], row["after"]
        require(before is not None and after is not None and before["identity"] == after["identity"] == row["identity"]
                and before["owner"] == row["from"]["id"] and after["owner"] == row["to"]["id"]
                and before["revision"] < LONG_MAX and after["revision"] == before["revision"] + 1
                and before["token"] != after["token"] and before["ready_at"] == after["ready_at"], "Invalid original custody token transition")
        if kind == "PLAYER_HANDOFF":
            require(not same and row["from"]["kind"] == row["to"]["kind"] == "PLAYER" and not originals and row["paid"] == 0, "Invalid mutual handoff roles")
        elif kind in {"ESCROW_DEPOSITED", "ESCROW_WITHDRAWN"}:
            require(same and row["from"]["kind"] == "PLAYER" and len(originals) == 1 and row["paid"] == 0, "Invalid physical escrow roles")
        elif kind == "AUCTION_SETTLED":
            require(not same and len(originals) == 2 and row["paid"] > 0, "Unfunded or ambiguous auction observation")
        else:
            require(not same and row["from"]["kind"] == row["to"]["kind"] == "HUNTER" and len(originals) == 2 and row["paid"] == 0,
                    "Invalid original estate observation")
    return row


def canonical_mark(value):
    return "none" if value is None else ":".join(str(value[key]) for key in ("identity", "owner", "token", "revision", "ready_at"))


def event_id(adoption, sequence, row):
    values = [adoption, sequence, row["kind"], row["identity"], row["from"]["kind"], row["from"]["id"], row["to"]["kind"], row["to"]["id"],
              canonical_mark(row["before"]), canonical_mark(row["after"]), "[" + ", ".join(row["originals"]) + "]", row["paid"],
              row["instance"] or "null", row["cycle"], row["tick"], row["country"]]
    return named("huntersgates:aegis-history:v1:" + ":".join(map(str, values)))


def read_history(node, actual, cycle, tick):
    node.keys({"schema", "adoption", "seed", "history_start", "adopted_cycle", "adopted_tick", "adoption_baseline", "baseline", "revision", "enabled", "policy_cycle", "policy_tick", "receipts", "gaps"}, {"lineage"})
    require(node.child("schema").number(3) == 1, "Unknown optional artifact history schema")
    state = {"adoption": node.child("adoption").identity(), "seed": node.child("seed").number(low=-(1 << 63)),
             "adoption_baseline": baseline(node.child("adoption_baseline")), "baseline": baseline(node.child("baseline")),
             "enabled": node.child("enabled").number(1, 0, 1) == 1,
             "lineage": node.child("lineage").identity() if "lineage" in node.value else None}
    state.update({key: node.child(key).number() for key in ("history_start", "adopted_cycle", "adopted_tick", "revision", "policy_cycle", "policy_tick")})
    require(state["history_start"] <= state["adopted_cycle"] <= state["policy_cycle"] <= cycle
            and state["adopted_tick"] <= state["policy_tick"] <= tick and state["revision"] >= 1
            and state["enabled"] == (state["revision"] % 2 == 1), "Artifact adoption/policy clock or phase is invalid")
    if state["revision"] == 1:
        require(state["baseline"] == state["adoption_baseline"] and state["adopted_cycle"] == state["policy_cycle"]
                and state["adopted_tick"] == state["policy_tick"], "Unchanged policy fabricated another baseline")
    receipts = []
    previous_after = None
    previous_clock = (state["adopted_cycle"], state["adopted_tick"])
    for index, entry in enumerate(node.child("receipts").rows(256)):
        entry.keys({"sequence", "event", "observation"})
        require(entry.child("sequence").number(3, 0, 255) == index, "Noncanonical retained sequence")
        row = observation(entry.child("observation"))
        event = entry.child("event").identity()
        require(event == event_id(state["adoption"], index, row), "Artifact deterministic original source identity differs")
        require(row["identity"] == state["lineage"] == actual.get("identity") and row["instance"] == actual.get("instance")
                and previous_clock[0] <= row["cycle"] <= cycle and previous_clock[1] <= row["tick"] <= tick,
                "Receipt has foreign lineage/provenance or unobserved time")
        if previous_after:
            require(row["before"] is not None and row["before"]["revision"] >= previous_after["revision"]
                    and (row["before"]["revision"] != previous_after["revision"] or row["before"] == previous_after), "Discontinuous original claim was relabeled as exact custody")
        if row["after"]:
            require(actual["stage"] == "RELIC" and row["after"]["revision"] <= actual["revision"]
                    and (row["after"]["revision"] < actual["revision"] or all(row["after"][k] == actual[k] for k in row["after"])),
                    "Completed history contradicts its current original claim")
            previous_after = row["after"]
        previous_clock = row["cycle"], row["tick"]
        receipts.append({"sequence": index, "event": event, "observation": row})
    require(len({row["event"] for row in receipts}) == len(receipts)
            and sum(row["observation"]["kind"] == "CORE_RECOVERED" for row in receipts) <= 1, "Repeated original source")
    state["receipts"] = receipts
    gaps = []
    for row in node.child("gaps").rows(len(GAPS)):
        row.keys({"kind", "cycle", "tick"})
        kind = row.child("kind").text(40)
        require(kind in GAPS and kind not in {old["kind"] for old in gaps}, "Unknown/repeated gap fact")
        gaps.append({"kind": kind, "cycle": row.child("cycle").number(high=cycle), "tick": row.child("tick").number(high=tick)})
    state["gaps"] = gaps
    gap_kinds = {row["kind"] for row in gaps}
    require(state["revision"] < 2 or "PAUSED" in gap_kinds, "Missing explicit paused gap")
    require(state["revision"] < 3 or "RESUMED" in gap_kinds, "Missing explicit resumed gap")
    if not state["enabled"] and receipts:
        require(previous_clock[0] <= state["policy_cycle"] and previous_clock[1] <= state["policy_tick"], "Paused time produced a completion")
    for boundary in (state["adoption_baseline"], state["baseline"]):
        if boundary["stage"] == "EMPTY":
            continue
        require(boundary["identity"] == state["lineage"] == actual.get("identity") and boundary["instance"] == actual.get("instance"), "Adoption baseline changed original lineage")
        if boundary["stage"] == "RELIC":
            require(actual["stage"] == "RELIC" and boundary["revision"] <= actual["revision"]
                    and (boundary["revision"] < actual["revision"] or all(boundary[k] == actual[k] for k in ("owner", "token", "ready_at"))), "Current original claim precedes/contradicts an adopted baseline")
    return state


class Binary:
    def __init__(self, raw): self.raw, self.at = raw, 0
    def take(self, count):
        require(0 <= count <= len(self.raw) - self.at, "Truncated original Chronicle")
        result = self.raw[self.at:self.at + count]; self.at += count
        return result
    def number(self, code): return struct.unpack(">" + code, self.take(struct.calcsize(code)))[0]
    def identity(self): return str(uuid.UUID(bytes=self.take(16)))
    def text(self):
        count = self.number("H"); require(count <= 64, "Unbounded Chronicle enum")
        return self.take(count).decode("ascii")
    def links(self):
        count = integer(self.number("B"), 0, 8)
        result = [self.identity() for _ in range(count)]
        require(len(result) == len(set(result)), "Duplicate original Chronicle link")
        return result
    def event(self):
        return {"id": self.identity(), "cycle": integer(self.number("q")), "region": self.identity(), "kind": self.text(),
                "origin": self.text(), "visibility": self.text(), "subjects": self.links(), "causes": self.links()}
    def records(self, maximum):
        count = integer(self.number("i"), 0, maximum); result = []
        for offset in range(0, count, 1024):
            mode, raw_size, stored_size, checksum = self.number("B"), self.number("i"), self.number("i"), self.number("I")
            integer(raw_size, 1, 512 * 1024); integer(stored_size, 1, 512 * 1024)
            require(mode == 0 and raw_size == stored_size or mode == 1 and stored_size < raw_size, "Invalid native Chronicle block framing")
            stored = self.take(stored_size)
            if mode == 0: raw = stored
            else:
                decoder = zlib.decompressobj(-15); raw = decoder.decompress(stored, raw_size + 1)
                require(len(raw) == raw_size and decoder.eof and not decoder.unused_data and not decoder.unconsumed_tail, "Invalid bounded native Chronicle expansion")
            require(zlib.crc32(raw) == checksum, "Original Chronicle checksum differs")
            block = Binary(raw)
            result.extend(block.event() for _ in range(min(1024, count - offset)))
            require(block.at == len(raw), "Trailing original Chronicle block records")
        return result


def chronicle(raw):
    require(type(raw) is bytes and 1 <= len(raw) <= 18 * 1024 * 1024, "Missing/big original Chronicle")
    reader = Binary(raw)
    require(reader.number("i") == 0x48474348 and reader.number("i") == 5 and reader.number("i") == 1, "Unsupported original Chronicle framing/generation")
    result = {"seed": reader.number("q"), "start": integer(reader.number("q")), "era": reader.text(), "migrated": integer(reader.number("B"), 0, 1)}
    require(result["era"] in {"FIRST_AWAKENING", "DEVELOPING", "ESTABLISHED", "VETERAN"}, "Unknown original initial era")
    result["regions"] = [reader.identity() for _ in range(integer(reader.number("i"), 1, 64))]
    require(len(result["regions"]) == len(set(result["regions"])), "Duplicate original region")
    result["events"], result["pending"] = reader.records(32768), reader.records(1024)
    result["gap"] = integer(reader.number("q"))
    if result["gap"]: result["first_gap"] = reader.identity(), integer(reader.number("q"))
    result["country_floor"] = integer(reader.number("q"), -1)
    require(reader.at == len(raw), "Trailing original Chronicle envelope")
    all_events = result["events"] + result["pending"]
    require(len(all_events) == len({row["id"] for row in all_events}) and all(row["region"] in result["regions"] for row in all_events), "Duplicate or foreign archived source")
    return result


def projected(state, receipt):
    row = receipt["observation"]
    subjects = [row["identity"], row["from"]["id"]]
    if row["from"] != row["to"]: subjects.append(row["to"]["id"])
    subjects.extend(row["originals"])
    return {"id": receipt["event"], "cycle": row["cycle"], "region": country_region(state["seed"], row["country"]),
            "kind": "ARTIFACT_" + row["kind"], "origin": "COMMITTED", "visibility": "PRIVATE", "subjects": subjects, "causes": []}


def validate_archive(state, archive, *, complete=False):
    require(archive["seed"] == state["seed"] and archive["start"] == state["history_start"], "Original source and archive binding differs")
    expected = {row["event"]: projected(state, row) for row in state["receipts"]}
    require(all(event["region"] in archive["regions"] for event in expected.values()), "Retained source names an unavailable original country region")
    archived = {row["id"]: row for row in archive["events"] if row["kind"].startswith("ARTIFACT_")}
    pending = {row["id"]: row for row in archive["pending"] if row["kind"].startswith("ARTIFACT_")}
    require(all(key in expected and value == expected[key] for key, value in (archived | pending).items()), "Archive fabricated, disclosed, changed or duplicated an original private source")
    if complete: require(archived == expected and not pending, "Not all exact retained source receipts reached original archived history")


def read_item(node):
    node.kind(10)
    if not node.value: return None
    item = node.child("id").text()
    count = node.child("count").number(3, 1, 99)
    result = {"id": item, "count": count, "raw": node.value}
    if item in {ITEM, CORE}:
        token = node.child("components", 10).child("minecraft:custom_data", 10).child(item, 10)
        token.keys({"identity", "token", "revision"} if item == ITEM else {"identity", "token"})
        result.update({key: token.child(key).identity() for key in ("identity", "token")})
        if item == ITEM: result["revision"] = token.child("revision").number()
        require(count == 1 and result["identity"] != result["token"], "A unique original is not stackable or self-authenticating")
    return result


def read_phase(directory, name, row, *, quarantined=False):
    require(type(row) is dict and set(row) == {"native_cycle", "native_tick", "files", "players"}, "Missing original snapshot inventory")
    cycle, tick = integer(row["native_cycle"]), integer(row["native_tick"])
    players = row["players"]
    require(type(players) is list and 1 <= len(players) <= 4 and len(players) == len(set(players)), "Invalid actual player save roster")
    for player in players: identifier(player)
    expected_files = {f"data/{key}.dat" for key in ("hunter_society", UNIQUE, COUNTRY)} | {f"playerdata/{player}.dat" for player in players}
    require(type(row["files"]) is dict and set(row["files"]) == expected_files, "Unexpected or omitted native source file")
    files = {}
    for relative, expected in row["files"].items():
        path = safe_file(directory, name + "/" + relative)
        require(digest(path) == sha(expected), "Original normal-save bytes differ from their observed checkpoint")
        files[relative] = decode_nbt(bounded(path, 32 * 1024 * 1024))
    society = files["data/hunter_society.dat"].child("data", 10)
    require(society.child("simulationCycle").number() == cycle, "Original Society cycle differs from observation")
    unique = files[f"data/{UNIQUE}.dat"].child("data", 10)
    unique.keys({"schema", "issued", "history"}, {"claim", "discovery"})
    require(unique.child("schema").number(3) == 3, "Actual explicitly adopted original ledger must retain schema3")
    issued = unique.child("issued").number(1, 0, 1) == 1
    require(issued == ("claim" in unique.value), "Original issued/claim ownership mismatch")
    claim = mark(unique.child("claim")) if issued else None
    discovery = None
    if "discovery" in unique.value:
        n = unique.child("discovery"); n.keys({"identity", "finder", "token", "instance", "encounter", "marker"})
        discovery = {k: n.child(k).identity() for k in ("identity", "finder", "token", "instance")}
        discovery.update({k: n.child(k).text() for k in ("encounter", "marker")})
        require(discovery["identity"] != discovery["token"] and (claim is None or claim["identity"] == discovery["identity"] and claim["token"] != discovery["token"]), "Original core lineage contradicts its claim")
    actual = {"stage": "RELIC", **claim, "instance": discovery["instance"] if discovery else None} if claim else (
        {"stage": "CORE", "identity": discovery["identity"], "owner": discovery["finder"], "token": discovery["token"], "revision": -1, "ready_at": -1, "instance": discovery["instance"]} if discovery else {"stage": "EMPTY"})
    history = None if quarantined else read_history(unique.child("history"), actual, cycle, tick)
    if quarantined: require(unique.child("history", 10).child("schema").number(3) == (1 << 31) - 1, "The disclosed future-schema control differs")
    archive = chronicle(society.child(CHRONICLE, 7).value)
    country = files[f"data/{COUNTRY}.dat"].child("data", 10)
    require(country.child("schema").number(3) == 1, "Unknown original country file")
    geography = exact_json(country.child("state_json", 7).value)
    require(geography["seed"] == archive["seed"] and 1 <= geography["config"]["countryCount"] <= 32,
            "Original country and Chronicle seed differ")
    if history: validate_archive(history, archive)
    native_actors = {}
    for key, identity_key, kind in (("hunters", "hunterId", "HUNTER"), ("players", "playerId", "PLAYER")):
        for profile in society.child(key).rows(100_000):
            identity = profile.child(identity_key).identity()
            require(identity not in native_actors, "Duplicated or conflicting original actor identity")
            native_actors[identity] = kind
    if history:
        for receipt in history["receipts"]:
            source = receipt["observation"]
            require(all(native_actors.get(source[side]["id"]) == source[side]["kind"] for side in ("from", "to")),
                    "A completed history actor has no matching original native identity owner")
            require(source["country"] < geography["config"]["countryCount"], "Receipt fabricated an ungenerated country")
            if source["kind"] == "CORE_RECOVERED":
                require(discovery is not None and source["from"]["id"] == discovery["finder"], "Recovered history finder differs from original discovery")
    services = society.child(SERVICES, 10)
    commerce = services.child("commerce", 10)
    lots, payments, physical, cores = {}, {}, [], []
    for lot in commerce.child("lots").rows(4096):
        identity = lot.child("id").identity(); require(identity not in lots, "Duplicate actual lot identity")
        saved = dict(lot.value); saved["id"], saved["owner"] = identity, actor(lot.child("owner"), custody=True)
        saved["status"] = lot.child("status").text(32)
        saved["item"] = read_item(lot.child("stack", 10))
        saved["bid"] = lot.child("bid").number(); saved["bidder"] = actor(lot.child("bidder"), custody=True) if "bidder" in lot.value else None
        if saved["item"] and saved["item"]["id"] == ITEM:
            require(lot.child("unique_aegis").number(1, 1, 1) == 1, "Unique physical lot lost its native custody flag")
            lot.child("unique_last_paid").number(); physical.append((saved["owner"]["id"], saved["item"], "lot", identity))
        elif saved["item"] and saved["item"]["id"] == CORE: cores.append((saved["owner"]["id"], saved["item"], identity))
        lots[identity] = saved
    for payment in commerce.child("payments").rows(4096):
        identity = payment.child("id").identity(); require(identity not in payments, "Duplicate original payment")
        payments[identity] = {"owner": actor(payment.child("owner"), custody=True), "amount": payment.child("amount").number(low=1, high=1_000_000_000_000)}
    wallets, inventories = {}, {}
    for player in players:
        root = files[f"playerdata/{player}.dat"]
        require(root.child("UUID").identity() == player, "Original player file identity differs")
        wallet = root.child("neoforge:attachments", 10).child("sololeveling:player_variables", 10).child("golds", 6).value
        require(type(wallet) is float and math.isfinite(wallet) and wallet >= 0 and wallet.is_integer(), "Native wallet has invalid exact gold")
        wallets[player] = int(wallet); inventories[player] = []
        for entry in root.child("Inventory").rows(100):
            item = read_item(entry)
            if item:
                inventories[player].append(item)
                if item["id"] == ITEM: physical.append((player, item, "player", player))
                elif item["id"] == CORE: cores.append((player, item, player))
    if claim:
        require(len(physical) == 1 and not cores, "Missing/duplicated restored physical original or unconsumed core")
        owner, item, _, _ = physical[0]
        require(owner == claim["owner"] and all(item[k] == claim[k] for k in ("identity", "token", "revision")), "Physical item, current custodian and original claim disagree")
    else:
        require(not physical and (not discovery and not cores or discovery and len(cores) == 1), "Unissued lineage has a fabricated or missing physical original")
        if discovery:
            require(cores[0][0] == discovery["finder"] and all(cores[0][1][k] == discovery[k] for k in ("identity", "token")), "Recovered original core has wrong finder or token")
    # Decode and validate the complete original file, but do not retain seven
    # whole native populations while comparing a handful of custody sources.
    life = exact_json(services.child("life", 7).value)
    relevant = set(players)
    if history:
        for receipt in history['receipts']:
            relevant.update(receipt['observation'][side]['id'] for side in ('from', 'to'))
    if claim: relevant.add(claim['owner'])
    if discovery: relevant.add(discovery['finder'])
    for child in life.get('families', {}).get('dependents', []):
        relevant.update(child[key] for key in ('id', 'firstParent', 'secondParent'))
    compact_society = {'simulationCycle': cycle, 'hunters': [p for p in society.value['hunters'] if native_id(p['hunterId']) in relevant]}
    life['people'] = [p for p in life.get('people', []) if p['id'] in relevant]
    return {"cycle": cycle, "tick": tick, "society": compact_society, "history": history, "raw_history": unique.child("history").value,
            "archive": archive, "claim": claim, "discovery": discovery, "lots": lots, "payments": payments, "physical": physical,
            "cores": cores, "wallets": wallets, "inventories": inventories, "countries": {'seed': geography['seed'], 'config': geography['config']},
            "life": life, "files": row["files"]}


def expect(state, kinds, *, complete=True):
    require(state["history"] is not None and [r["observation"]["kind"] for r in state["history"]["receipts"]] == kinds,
            "Completed native source sequence differs")
    validate_archive(state["history"], state["archive"], complete=complete)


def equal_receipts(before, after):
    require(before["history"]["receipts"] == after["history"]["receipts"], "Pause/reopen duplicated or changed completed history")


def assert_reopen(before, after):
    equal_receipts(before, after)
    require(before["claim"] == after["claim"] and before["lots"] == after["lots"] and before["payments"] == after["payments"]
            and before["wallets"] == after["wallets"] and before["physical"] == after["physical"], "Original file reopening replayed or changed custody/payment")


def auction(row, funded, settled):
    require(row["kind"] == "AUCTION_SETTLED", "Expected exact funded settlement")
    lot_id, payment_id = row["originals"]
    require(lot_id in funded["lots"] and lot_id in settled["lots"] and payment_id not in funded["payments"]
            and payment_id in settled["payments"], "No exact new original payable at completion")
    before, after = funded["lots"][lot_id], settled["lots"][lot_id]
    require(before["owner"] == row["from"] and before["bidder"] == row["to"] and before["bid"] == row["paid"] > 0
            and after["owner"] == row["to"] and after["bidder"] is None and after["bid"] == 0
            and after["unique_last_paid"] == row["paid"] and after["status"] in {"STORED", "IN_TRANSIT"}
            and settled["payments"][payment_id] == {"owner": row["from"], "amount": row["paid"]}, "History disagrees with actual bid, custody, seller payment or original freight status")
    require(all(before["item"][k] == row["before"][k] for k in ("identity", "token", "revision"))
            and all(after["item"][k] == row["after"][k] for k in ("identity", "token", "revision")), "Original paid sale did not rotate that exact physical token")


CASE_PHASES = {
    "paid-custody": ["adopted", "restored", "handed-over", "escrow", "funded", "settled", "claimed", "reopened"],
    "paused-and-quarantined": ["adopted-after-restoration", "paused-handoff", "resumed-handoff", "quarantined-handoff"],
    "capacity-and-guards": ["full", "overflow", "reopened"],
    "single-heir-estate": ["parent-owned", "heir-owned", "reopened"],
}


def verify_case(directory):
    report_path = safe_file(directory, "result.json")
    report = exact_json(bounded(report_path, 2 * 1024 * 1024))
    name = report.get("case")
    require(report.get("schema") == 1 and report.get("status") == "pass" and report.get("scope") == "controlled_original_custody_component"
            and name in CASE_PHASES and list(report.get("phases", {})) == CASE_PHASES[name], "Incomplete controlled original custody case")
    states = {phase: read_phase(directory, phase, row, quarantined=phase == "quarantined-handoff") for phase, row in report["phases"].items()}
    require(all(a["cycle"] <= b["cycle"] and a["tick"] <= b["tick"] for a, b in zip(states.values(), list(states.values())[1:])), "Observed native snapshots go backwards")
    if name == "paid-custody":
        a, r, h, e, f, s, c, reopened = [states[p] for p in CASE_PHASES[name]]
        require(a["claim"] is None and a["history"]["receipts"] == [] and a["history"]["adoption_baseline"] == {"stage": "EMPTY"}, "Initial observation is not a fresh empty baseline")
        final_kinds = ["RESTORED", "PLAYER_HANDOFF", "ESCROW_DEPOSITED", "AUCTION_SETTLED", "ESCROW_WITHDRAWN"]
        for phase, count in ((r, 1), (h, 2), (e, 3), (f, 3), (s, 4)):
            expect(phase, final_kinds[:count], complete=False)
        expect(c, final_kinds); expect(reopened, final_kinds); assert_reopen(c, reopened)
        sale = s["history"]["receipts"][-1]["observation"]; auction(sale, f, s)
        buyer, seller, amount = sale["to"]["id"], sale["from"]["id"], sale["paid"]
        require(f["wallets"][buyer] == e["wallets"][buyer] - amount and f["wallets"][seller] == e["wallets"][seller]
                and s["wallets"] == f["wallets"] and c["wallets"][buyer] == f["wallets"][buyer]
                and c["wallets"][seller] == f["wallets"][seller] + amount and not c["payments"], "Actual native wallet debit/payable/collection is not conserved")
        withdrawal = c["history"]["receipts"][-1]["observation"]
        require(withdrawal["originals"] == [sale["originals"][0]] and c["lots"][withdrawal["originals"][0]]["status"] == "CLAIMED"
                and c["lots"][withdrawal["originals"][0]]["item"] is None and c["physical"][0][2] == "player", "History inferred delivery before terminal lot/inventory readback")
    elif name == "paused-and-quarantined":
        a, p, r, q = [states[p] for p in CASE_PHASES[name]]
        require(a["history"]["adoption_baseline"]["stage"] == "RELIC" and not a["history"]["receipts"]
                and not p["history"]["enabled"] and not p["history"]["receipts"] and p["claim"]["revision"] == a["claim"]["revision"] + 1,
                "Paused action was lost natively or banked for history")
        expect(r, ["PLAYER_HANDOFF"])
        observed = r["history"]["receipts"][0]["observation"]
        require(observed["before"] == p["claim"] and observed["after"] == r["claim"] and r["history"]["revision"] == 3
                and {x["kind"] for x in r["history"]["gaps"]} == {"PAUSED", "RESUMED"}, "Resume fabricated prior restoration/paused custody")
        raw = copy.deepcopy(r["raw_history"]); raw["schema"] = (1 << 31) - 1
        require(q["raw_history"] == raw and q["claim"]["revision"] == r["claim"]["revision"] + 1
                and q["claim"]["owner"] != r["claim"]["owner"] and q["archive"] == r["archive"], "Malformed optional history changed or blocked original custody")
    elif name == "capacity-and-guards":
        full, overflow, reopened = [states[p] for p in CASE_PHASES[name]]
        rows = full["history"]["receipts"]
        require(len(rows) == 256 and rows[0]["observation"]["kind"] == "RESTORED"
                and all(row["observation"]["kind"] == "PLAYER_HANDOFF" for row in rows[1:]), "Bounded history contains unconfirmed/refused sources")
        validate_archive(full["history"], full["archive"], complete=True); equal_receipts(full, overflow); assert_reopen(overflow, reopened)
        require(overflow["claim"]["revision"] == full["claim"]["revision"] + 1
                and sum(g["kind"] == "CAPACITY" for g in overflow["history"]["gaps"]) == 1
                and any(g["kind"] == "CURRENT_OWNER_CHANGED" for g in full["history"]["gaps"]), "Capacity/lifetime refusal replaced native work or omitted an explicit gap")
        validate_archive(reopened["history"], reopened["archive"], complete=True)
    else:
        parent, heir, reopened = [states[p] for p in CASE_PHASES[name]]
        require(report.get("controlled_legacy_household") is True and report.get("frozen_legacy_cycles_per_year") == 8, "Estate prerequisite must disclose controlled original legacy adulthood")
        expect(heir, ["RESTORED", "ESCROW_DEPOSITED", "AUCTION_SETTLED", "ESTATE_SETTLED"]); assert_reopen(heir, reopened)
        event = heir["history"]["receipts"][-1]["observation"]
        old, new, coparent = event["from"]["id"], event["to"]["id"], event["originals"][1]
        child = [c for c in heir["life"]["families"]["dependents"] if c["id"] == new]
        require(len(child) == 1 and child[0]["hunterRegistered"] is True and {child[0]["firstParent"], child[0]["secondParent"]} == {old, coparent}, "Estate event does not bind the original exact registered dependent/parents")
        by_id = {native_id(p["hunterId"]): p for p in heir["society"]["hunters"]}
        require(old in by_id and coparent in by_id and new in by_id and by_id[old]["status"] == by_id[coparent]["status"] == "DEAD", "Estate omitted original deceased parent owners")
        before = {native_id(p["hunterId"]): p for p in parent["society"]["hunters"]}[new]
        require(all(before[k] == by_id[new][k] for k in ("level", "xp", "marketGold", "powerCeiling"))
                and parent["claim"]["owner"] == old and heir["claim"]["owner"] == new and event["before"] == parent["claim"] and event["after"] == heir["claim"], "History granted progress or substituted the original estate token")
        memories = [p for p in heir["life"]["people"] if p["id"] == new][0]["memories"]
        require(any(m["kind"] == "INHERITANCE" and m.get("other") == old and m["cycle"] == event["cycle"] and m["publicRecord"] is False for m in memories), "No exact private original family settlement memory")
    return {"case": name, "result_sha256": digest(report_path), "phases": len(states), "original_files": sum(len(s["files"]) for s in states.values()),
            "completed_receipts": len(next(reversed(states.values()))["history"]["receipts"]) if next(reversed(states.values()))["history"] else None,
            "scope": "controlled original transactions and file reopen; not earned acquisition or crash recovery"}


def verify_acquisition(directory, source_root):
    import verify_npc_aegis_acquisition as original
    route, _ = original.verify_run(directory, source_root)
    manifest = exact_json(bounded(directory / 'npc-aegis-acquisition-source.json', 8 * 1024 * 1024))
    acceptance = {'tools/verify_artifact_history.py', 'tools/test_verify_artifact_history.py', 'tools/verify_npc_aegis_acquisition.py',
                  'tools/verify_god_acquisition.py', 'tools/verify_npc_mining_restart.py', 'tools/verify_offline_calendar_restart.py',
                  'docs/ARTIFACT_CUSTODY_HISTORY.md'}
    require(manifest.get('artifact_history_enabled') is True and type(manifest.get('artifact_history_sources')) is dict
            and set(manifest['artifact_history_sources']) == acceptance, 'Original prepared source manifest did not enable and bind this history route/reader')
    for relative, expected in manifest['artifact_history_sources'].items():
        sha(expected)
        if source_root is not None:
            require(digest(safe_file(source_root, relative)) == expected, 'History acceptance source changed after actual preparation')
    required = {'addon/src/main/java/com/huntersandgates/' + name for name in
                ('equipment/UniqueAegisHistory.java', 'equipment/NativeAegisHistory.java', 'equipment/UniqueAegisLedger.java',
                 'history/ArtifactChronicleSource.java', 'history/NativeChronicleRuntime.java', 'history/WorldChronicle.java')}
    required.add('addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyArtifactHistoryGameTests.java')
    require(required <= set(manifest['source_files']), 'Actual original history source files were not bound before launch')
    profile = route['runtime_profile']
    require('addon/build/classes/java/gameTest-' + profile + '/com/huntersandgates/test/NativeSocietyArtifactHistoryGameTests.class' in manifest['compiled_files']
            and 'addon/build/classes/java/main/com/huntersandgates/equipment/NativeAegisHistory.class' in manifest['compiled_files'],
            'Actual compiled history observer/checkpoint classes are absent')
    path = safe_file(directory, "artifact-history-evidence/acquired/result.json")
    report = exact_json(bounded(path, 2 * 1024 * 1024))
    phases = ["adopted", "core-recovered", "restored", "funded", "auction-settled", "withdrawn", "archived"]
    require(report.get("schema") == 1 and report.get("status") == "pass" and report.get("scope") == "original_earned_npc_aegis_history"
            and report.get("fresh_world_run") == route["fresh_world_run"] and list(report.get("phases", {})) == phases
            and report.get("scheduled_archive_observed") is True, "Incomplete original native acquisition history proof")
    states = {name: read_phase(path.parent, name, row) for name, row in report["phases"].items()}
    a, core, restored, funded, settled, withdrawn, archived = [states[name] for name in phases]
    require(a["claim"] is None and a["discovery"] is None and not a["history"]["receipts"], "Fresh native route adopted after discovery")
    kinds = ["CORE_RECOVERED", "RESTORED", "AUCTION_SETTLED", "ESCROW_WITHDRAWN"]
    for phase, count in ((core, 1), (restored, 2), (funded, 2), (settled, 3), (withdrawn, 4)):
        expect(phase, kinds[:count], complete=False)
    expect(archived, kinds); equal_receipts(withdrawn, archived)
    evidence = exact_json(bounded(directory / "npc-aegis-acquisition-evidence.json", 2 * 1024 * 1024))
    first, second, sale, take = [r["observation"] for r in archived["history"]["receipts"]]
    require(first["from"]["id"] == evidence["npc_profile"] and first["instance"] == evidence["instance"]
            and first["originals"][0] == evidence["original_core_drop"] and second["from"] == first["from"]
            and second["originals"][0] == first["originals"][0] and second["after"] == restored["claim"], "Private history is not the unchanged native death/drop/first-owner route")
    auction(sale, funded, settled)
    require(take["from"]["id"] == evidence["native_player_participant"] and take["originals"] == [sale["originals"][0]]
            and sale["originals"][0] == second["originals"][1] and withdrawn["physical"][0][2] == "player"
            and archived["claim"] == withdrawn["claim"] and archived["tick"] >= withdrawn["tick"], "Original resale/withdrawal did not preserve one exact lineage")
    buyer, seller, amount = sale['to']['id'], sale['from']['id'], sale['paid']
    funded_profile = next(p for p in funded['society']['hunters'] if native_id(p['hunterId']) == seller)
    settled_profile = next(p for p in settled['society']['hunters'] if native_id(p['hunterId']) == seller)
    collected_profile = next(p for p in withdrawn['society']['hunters'] if native_id(p['hunterId']) == seller)
    require(settled_profile['marketGold'] == funded_profile['marketGold']
            and collected_profile['marketGold'] == settled_profile['marketGold'] + amount
            and sale['originals'][1] not in withdrawn['payments'] and withdrawn['wallets'][buyer] == funded['wallets'][buyer],
            'The actual original NPC payable was not delivered exactly once without another buyer debit')
    return {"scope": "fresh native earned NPC acquisition plus private final custody history", "result_sha256": digest(path),
            "original_acquisition": route, "phases": len(states), "private_receipts": 4, "scheduled_original_import": True}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--components", type=Path)
    parser.add_argument("--acquisition", type=Path)
    parser.add_argument("--source-root", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    require(args.components is not None or args.acquisition is not None, "Supply actual component and/or fresh acquisition originals")
    result = {"schema": 1, "status": "pass", "crash_atomicity_claimed": False}
    if args.components: result["components"] = [verify_case(args.components / name) for name in CASE_PHASES]
    if args.acquisition: result["acquisition"] = verify_acquisition(args.acquisition, args.source_root)
    args.output.write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result))


if __name__ == "__main__": main()
