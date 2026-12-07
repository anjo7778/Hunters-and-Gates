"""Verify the actual two-expedition Void Authority journey and its original native save receipts.

The starting mastery, physical Fragment and entrant equipment are explicit prerequisites.
This gate proves native progression/discovery integration, not difficulty, default rarity,
the other eight identities' journeys, or a full server restart.
"""
from __future__ import annotations

import argparse
from collections import Counter
from dataclasses import dataclass
import gzip
import hashlib
import io
import json
import math
from pathlib import Path
import re
import shutil
import struct
import uuid
import xml.etree.ElementTree as ET

try:
    from tools import verify_god_acquisition as shared
except ModuleNotFoundError:
    import verify_god_acquisition as shared

ROOT = Path(__file__).resolve().parents[1]
TEST = "huntersgates:monarch_void_native_authority_expeditions"
WORLD = "gametest-monarch-authority-expedition"
SCOPE = "native_monarch_authority_expeditions"
DIMENSION = "sololeveling:dungeon_dimension_s"
DUNGEON = "slrdungeons:the_absolute_being"
EVIDENCE = "monarch-authority-expedition-evidence.json"
MANIFEST = "monarch-authority-expedition-source.json"
CHECKPOINTS = ("attuned-player.dat", "partial-player.dat", "complete-player.dat", "world-policy.dat", "gate-deposits.dat")
FILE_LIMIT = 8 * 1024 * 1024
NBT_LIMIT = 64 * 1024 * 1024
MANA = "authority_paid_mana/"
EVASION = "dimensional_manipulation_2"
DOMAIN = "monarch_void_domain"
MONARCHS = ("shadow", "destruction", "judgment", "frost", "evolution", "plague", "iron_body", "creation", "void")
EXTRA_SOURCES = (
    "addon/gradle.properties",
    "addon/src/main/java/com/huntersandgates/policy/AuthorityLedger.java",
    "addon/src/main/java/com/huntersandgates/policy/AuthorityLedgerCodec.java",
    "addon/src/main/java/com/huntersandgates/policy/PowerPolicySavedData.java",
    "addon/src/main/java/com/huntersandgates/policy/PowerPolicyServer.java",
    "addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityProof.java",
    "addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityTrials.java",
    "addon/src/main/java/com/huntersandgates/equipment/NativeAuthorityFragmentDiscovery.java",
    "addon/src/main/java/com/huntersandgates/monarch/AuthorityFragmentCustody.java",
    "addon/src/main/java/com/huntersandgates/monarch/AuthorityFragmentRules.java",
    "addon/src/main/java/com/huntersandgates/equipment/AuthorityFragmentItem.java",
    "addon/src/main/java/com/huntersandgates/equipment/GateDepositLedger.java",
    "addon/src/main/java/com/huntersandgates/power/NativeCastCommits.java",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyMonarchVoidExpeditionGameTests.java",
    "addon/src/gameTest/java/com/huntersandgates/test/TestHunters.java",
    "addon/src/gameTest/java/com/huntersandgates/test/equipment/AuthorityFragmentFixture.java",
)
require = shared.require
integer = shared.integer
identity = shared.exact_uuid


def document(raw: bytes) -> dict:
    def unique(pairs):
        result = {}
        for name, value in pairs:
            require(name not in result, "Duplicate JSON receipt field: " + name)
            result[name] = value
        return result
    value = json.loads(raw, object_pairs_hook=unique,
                       parse_constant=lambda value: (_ for _ in ()).throw(ValueError("Nonfinite JSON receipt: " + value)))
    require(type(value) is dict, "A native receipt must be an object")
    return value


def derived(text: str) -> str:
    return str(uuid.UUID(bytes=hashlib.md5(text.encode("utf-8")).digest(), version=3))


def native_monarch(seed: int, instance: str) -> str:
    mask = (1 << 64) - 1
    def mix(value):
        value &= mask
        value = ((value ^ (value >> 30)) * 0xbf58476d1ce4e5b9) & mask
        value = ((value ^ (value >> 27)) * 0x94d049bb133111eb) & mask
        return value ^ (value >> 31)
    value = uuid.UUID(instance).int
    return MONARCHS[mix(seed ^ 0x1ed7ba32798fb623 ^ mix(value >> 64) ^ mix(value & mask)) % len(MONARCHS)]


def verify_report(path: Path) -> dict:
    raw = shared.bounded_bytes(path)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected native XML declarations")
    root = ET.fromstring(raw)
    cases = list(root.iter("testcase"))
    require(len(cases) == 1, "The expedition gate requires exactly one actual native test")
    case = cases[0]
    require(case.get("name") == TEST and case.get("classname") == "huntersgates:empty"
            and case.get("status", "run") in {"run", "pass", "passed"}, "Wrong or unexecuted native expedition test")
    require(not any(list(root.iter(name)) for name in ("failure", "error", "skipped", "disabled")),
            "Failed, skipped or disabled expedition evidence is not acceptance")
    for suite in root.iter("testsuite"):
        require(all(suite.get(name, "0") == "0" for name in ("failures", "errors", "skipped", "disabled")),
                "The native expedition suite records a failure or skip")
    return {"test": TEST, "expected": 1, "passed": 1, "xml_sha256": hashlib.sha256(raw).hexdigest()}


@dataclass(frozen=True)
class Nbt:
    kind: int
    value: object


class NbtReader:
    """Small bounded read-only Java NBT decoder; type distinctions and duplicate keys are preserved/rejected."""
    def __init__(self, raw: bytes):
        self.stream = io.BytesIO(raw)
        self.nodes = 0

    def take(self, count):
        require(0 <= count <= NBT_LIMIT, "Invalid native NBT length")
        value = self.stream.read(count)
        require(len(value) == count, "Truncated native NBT")
        return value

    def number(self, code):
        return struct.unpack(">" + code, self.take(struct.calcsize(">" + code)))[0]

    def string(self):
        # DataInput's modified UTF-8 can encode NUL and Java surrogate code units.
        return self.take(self.number("H")).replace(b"\xc0\x80", b"\x00").decode("utf-8", "surrogatepass")

    def read(self, kind, depth=0):
        self.nodes += 1
        require(depth <= 64 and self.nodes <= 1_000_000, "Native NBT structure exceeds its finite budget")
        if kind in range(1, 7):
            value = self.number({1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[kind])
        elif kind in (7, 11, 12):
            count = self.number("i")
            require(0 <= count <= 1_000_000, "Invalid native NBT array length")
            value = self.take(count) if kind == 7 else tuple(self.number("i" if kind == 11 else "q") for _ in range(count))
        elif kind == 8:
            value = self.string()
        elif kind == 9:
            child, count = self.number("B"), self.number("i")
            require(0 <= count <= 200_000 and 0 <= child <= 12 and (child != 0 or count == 0), "Invalid native NBT list")
            value = tuple(self.read(child, depth + 1) for _ in range(count))
        elif kind == 10:
            value = {}
            while (child := self.number("B")) != 0:
                require(1 <= child <= 12, "Invalid native NBT tag type")
                name = self.string()
                require(name not in value, "Duplicate native NBT field: " + name)
                value[name] = self.read(child, depth + 1)
        else:
            raise ValueError("Invalid native NBT tag type")
        return Nbt(kind, value)


def read_nbt(raw: bytes) -> dict:
    require(raw.startswith(b"\x1f\x8b"), "Native checkpoint must retain its original compressed NBT")
    with gzip.GzipFile(fileobj=io.BytesIO(raw)) as compressed:
        unpacked = compressed.read(NBT_LIMIT + 1)
    require(len(unpacked) <= NBT_LIMIT, "Native compressed NBT exceeds its expansion limit")
    reader = NbtReader(unpacked)
    require(reader.number("B") == 10, "Native checkpoint root must be a compound")
    reader.string()
    root = reader.read(10).value
    require(not reader.stream.read(1), "Trailing bytes in native checkpoint")
    return root


def field(row: dict, name: str, kind: int):
    value = row.get(name)
    require(isinstance(value, Nbt) and value.kind == kind, "Missing or mistyped native field: " + name)
    return value.value


def rows(row: dict, name: str) -> list[dict]:
    value = field(row, name, 9)
    require(all(item.kind == 10 for item in value), "Native record list must contain compounds: " + name)
    return [item.value for item in value]


def uid(row: dict, name: str) -> str:
    words = field(row, name, 11)
    require(len(words) == 4, "Native UUID requires exactly four original words: " + name)
    value = str(uuid.UUID(bytes=struct.pack(">4i", *words)))
    return identity(value, name)


def records(values: list[dict], name: str) -> dict[str, dict]:
    result = {}
    for row in values:
        key = uid(row, name)
        require(key not in result, "Duplicate native record identity: " + name)
        result[key] = row
    return result


def fact(row: dict) -> dict:
    require(set(row) >= {"event", "objective", "encounter", "tick"}
            and set(row) <= {"event", "objective", "encounter", "tick", "target", "native_cast"}, "Unexpected native trial fact fields")
    return {"event": uid(row, "event"), "objective": field(row, "objective", 8), "encounter": uid(row, "encounter"),
            "target": uid(row, "target") if "target" in row else None,
            "native_cast": uid(row, "native_cast") if "native_cast" in row else None, "tick": field(row, "tick", 4)}


def canonical_fact(row: dict) -> dict:
    require(type(row) is dict and set(row) >= {"event", "objective", "encounter", "tick"}
            and set(row) <= {"event", "objective", "encounter", "tick", "target", "native_cast"}, "Unexpected observed trial fact fields")
    identity(row.get("event"), "fact event"); identity(row.get("encounter"), "fact encounter")
    for name in ("target", "native_cast"):
        if row.get(name) is not None:
            identity(row[name], "fact " + name)
    integer(row, "tick", 0, 2**63 - 1)
    require(type(row.get("objective")) is str and 1 <= len(row["objective"]) <= 160, "Invalid actual objective")
    return {name: row.get(name) for name in ("event", "objective", "encounter", "target", "native_cast", "tick")}


def custody(row: dict, owner: str):
    require(set(row) == {"kind", "owner", "container"} and field(row, "kind", 8) == "PLAYER_INVENTORY"
            and uid(row, "owner") == owner and uid(row, "container") == owner, "Native Fragment custody changed holder or inventory")


def transaction(row: dict, fragment: str, kind: str, owner: str, revision: int, attempt: str | None = None):
    require(field(row, "kind", 8) == kind and field(row, "status", 8) == "COMMITTED"
            and uid(row, "fragment") == fragment and field(row, "expected_revision", 4) == revision,
            "Fragment transaction is not the original committed operation")
    identity(uid(row, "native_receipt"), "native transaction receipt")
    require(0 <= field(row, "started_at", 4) <= field(row, "ended_at", 4), "Native transaction chronology is invalid")
    side = "from" if kind == "CONSUME" else "to"
    custody(field(row, side, 10), owner)
    require(("to" if side == "from" else "from") not in row, "Issuance/consumption acquired an unrelated custody side")
    require((uid(row, "attempt") if "attempt" in row else None) == attempt, "Native consumption belongs to a different attunement")


def player_fragments(player: dict, owner: str) -> dict[str, dict]:
    require(uid(player, "UUID") == owner, "Native player checkpoint belongs to another body")
    result = {}
    slots = set()
    for stack in rows(player, "Inventory"):
        slot = field(stack, "Slot", 1)
        require(slot not in slots, "Native inventory duplicates a physical slot")
        slots.add(slot)
        if field(stack, "id", 8) != "huntersgates:authority_fragment":
            continue
        require(field(stack, "count", 3) == 1, "Original Fragment became a stack or duplicate")
        mark = field(field(field(stack, "components", 10), "minecraft:custom_data", 10), "huntersgates:authority_fragment", 10)
        require(set(mark) == {"schema", "fragment", "event", "monarch", "revision", "transaction", "receipt"}
                and field(mark, "schema", 3) == 1, "Malformed native Fragment item mark")
        key = uid(mark, "fragment")
        require(key not in result, "Original Fragment appears in multiple native inventory slots")
        result[key] = mark
    return result


def native_marker(player: dict, tx: dict, role: str, revision: int):
    markers = field(field(player, "NeoForgeData", 10), "huntersgates:authority_custody", 10)
    require(1 <= len(markers) <= 32, "Invalid native player transaction marker count")
    txid = uid(tx, "id")
    marker = field(markers, txid, 10)
    require(set(marker) == {"schema", "transaction", "fragment", "receipt", "revision", "role"}
            and field(marker, "schema", 3) == 1 and uid(marker, "transaction") == txid
            and uid(marker, "fragment") == uid(tx, "fragment") and uid(marker, "receipt") == uid(tx, "native_receipt")
            and field(marker, "revision", 4) == revision and field(marker, "role", 8) == role,
            "Native inventory operation does not match the world journal's committed receipt")


def verify_stage(row: dict, holder: str, payments: dict[str, dict], all_events: set[str]) -> dict:
    require(type(row) is dict and row.get("stage") in {"PARTIAL", "COMPLETE"}, "Missing actual expedition stage")
    stage = row["stage"]
    for name in ("attempt", "instance", "gate", "boss"):
        identity(row.get(name), "stage " + name)
    require(len({row[name] for name in ("attempt", "instance", "gate", "boss")}) == 4, "Native stage identities were aliased")
    require(row.get("dimension") == DIMENSION and row.get("dungeon") == DUNGEON,
            "The trial did not use the original exceptional native dungeon")
    for name in ("encounter", "marker"):
        require(type(row.get(name)) is str and re.fullmatch(r"[a-zA-Z0-9_.:/-]{1,160}", row[name]) is not None,
                "Missing original native encounter provenance: " + name)
    integer(row, "seed", -(2**63), 2**63 - 1)
    start = integer(row, "started_at", 0, 2**63 - 1)
    end = integer(row, "ended_at", start + 1, start + 18_000)
    native_start = integer(row, "native_started_at", 0, 2**63 - 1)
    require(integer(row, "native_ticks", 1, 18_000) == end - start, "Observed expedition duration changed")
    health = shared.positive(row, "boss_original_health")
    require(health > 20 and shared.positive(row, "boss_original_max_health") == health
            and row.get("boss_ai_and_health_unmodified") is True, "The original boss was weakened or not observed at full health")
    attacks = integer(row, "native_player_attacks", 1, 400)
    integer(row, "native_hits", 1, attacks)
    shared.positive(row, "native_melee_damage")
    integer(row, "native_deaths", 1, 1); integer(row, "native_drops", 1, 1)
    require(integer(row, "native_solo_power", 1, 2**63 - 1) >= integer(row, "native_solo_requirement", 1, 2**63 - 1),
            "Native solo admission did not meet its original power requirement")
    require(type(row.get("facts")) is list and 6 <= len(row["facts"]) <= 128, "Missing or oversized actual expedition facts")
    facts = [canonical_fact(item) for item in row["facts"]]
    by_event, by_objective = {}, {}
    for value in facts:
        require(value["event"] not in by_event and value["event"] not in all_events, "A native fact event was reused")
        require(value["encounter"] == row["instance"] and start <= value["tick"] <= end, "Fact escaped its original instance or attempt")
        by_event[value["event"]] = value
        by_objective.setdefault(value["objective"], []).append(value)
        all_events.add(value["event"])
    prefix = "authority_void_" + stage.lower() + "/"
    def one(name):
        values = by_objective.get(prefix + name, [])
        require(len(values) == 1, "Missing or repeated authored native objective: " + name)
        return values[0]
    header, terminal = one("expedition_v1"), one("exceptional_defeat_v1")
    owner = holder.split(":", 1)[1]
    require(header == {"event": row["attempt"], "objective": prefix + "expedition_v1", "encounter": row["instance"],
                       "target": owner, "native_cast": None, "tick": start}, "Native admission header is not the original holder/attempt")
    require(terminal == {"event": derived("authority_terminal:" + holder + ":" + row["instance"]),
                         "objective": prefix + "exceptional_defeat_v1", "encounter": row["instance"],
                         "target": row["boss"], "native_cast": None, "tick": end}, "Terminal fact is not the original authenticated boss outcome")
    goals = [("spatial_evasion", EVASION, 2400), ("boundary_contains", DOMAIN, 240)] if stage == "PARTIAL" else [
        ("first_spatial_evasion", EVASION, 2400), ("first_boundary", DOMAIN, 240),
        ("second_spatial_evasion", EVASION, 1200), ("second_boundary", DOMAIN, 600)]
    selected, used_payments = [], set()
    for index, (name, ability, gap) in enumerate(goals):
        value = one(name)
        previous = start if index == 0 else selected[-1]["tick"]
        require(previous <= value["tick"] <= previous + gap and value["target"] is not None and value["target"] != owner,
                "Ordered native goal lost its target or continuous authored deadline: " + name)
        selected.append(value)
        used_payments.add(verify_payment(value, ability, by_event, payments, holder, row, start, end, native_start))
    require(selected[0]["target"] == selected[1]["target"], "Boundary pressure did not follow evasion against the same original threat")
    if stage == "COMPLETE":
        require(selected[2]["target"] != selected[0]["target"] and selected[3]["target"] == selected[2]["target"]
                and selected[2]["native_cast"] != selected[0]["native_cast"]
                and selected[3]["native_cast"] != selected[1]["native_cast"], "Complete reused the first target or a previous paid source")
    continuation = []
    for objective, values in by_objective.items():
        match = re.fullmatch(re.escape(prefix) + r"continuation_([1-9]|[12][0-9]|30)/(dimensional_manipulation_2|monarch_void_domain)", objective)
        if match:
            require(len(values) == 1, "Duplicate original continuous-combat observation")
            continuation.append((int(match[1]), match[2], values[0]))
    activity = selected[-1]["tick"]
    for expected, (number, ability, value) in enumerate(sorted(continuation), 1):
        require(number == expected and activity + 600 <= value["tick"] <= activity + 2400
                and value["target"] not in {None, owner}, "Continuous combat has an idle gap, repeated sequence or missing native target")
        activity = value["tick"]
        used_payments.add(verify_payment(value, ability, by_event, payments, holder, row, start, end, native_start))
    require(activity <= end <= activity + 2400, "The actual boss defeat followed an expired/idle expedition")
    expected_events = {header["event"], terminal["event"], *(item["event"] for item in selected),
                       *(item[2]["event"] for item in continuation), *(derived("authority_payment:" + cast) for cast in used_payments)}
    require(set(by_event) == expected_events, "Unexpected, unused or synthetic later-stage proof facts")
    return {**row, "facts": facts}


def verify_payment(value, ability, facts, payments, holder, stage, start, end, native_start):
    cast = identity(value.get("native_cast"), "actual goal cast")
    require(cast in payments, "Native objective lacks its original observed cast payment")
    payment = payments[cast]
    require(payment["ability"] == ability and payment["expedition"] == (1 if stage["stage"] == "PARTIAL" else 2)
            and payment["holder"] == holder and start < payment["world_tick"] <= value["tick"] <= end
            and payment["native_tick"] > native_start, "Native payment is borrowed, from another stage, or predates admission")
    event = derived("authority_payment:" + cast)
    require(facts.get(event) == {"event": event, "objective": MANA + ability, "encounter": stage["instance"],
                                "target": holder.split(":", 1)[1], "native_cast": cast, "tick": payment["world_tick"]},
            "Saved native payment fact does not match its actual commit receipt")
    if ability == EVASION:
        require(payment["actual_movement"] >= 4, "Spatial evasion did not produce its required actual native movement")
    return cast


def verify_evidence(row: dict) -> dict:
    require(type(row.get("schema")) is int and row["schema"] == 1 and row.get("result") == "pass"
            and row.get("scope") == SCOPE and row.get("test") == TEST and row.get("world_directory") == WORLD
            and row.get("monarch") == "void", "Wrong native expedition evidence identity")
    identity(row.get("run"), "fresh run")
    holder = row.get("holder")
    require(type(holder) is str and holder.startswith("PLAYER:"), "Expedition requires its original typed player holder")
    identity(holder.split(":", 1)[1], "native player")
    for name in ("starting_fragment", "original_attunement", "original_consumption"):
        identity(row.get(name), name)
    require(row.get("prerequisites") == {"earned_transcendent_system_job_change": "explicit_fixture",
            "starting_fragment": "explicit_fixture_native_physical_issue", "native_divine_blade": "explicit_fixture",
            "entrant_stats": "explicit_fixture_3000", "entrant_invulnerability": True, "navigation": "explicit_player_only",
            "difficulty_acceptance": False, "default_rarity_acceptance": False}, "Missing honest entrant and rarity prerequisite disclosure")
    for name in ("starting_fragment_consumed_once", "native_instances_distinct", "native_time_unmodified",
                 "boss_health_ai_protection_unmodified", "world_owner_disk_readback", "native_deposit_disk_readback"):
        require(row.get(name) is True, "Missing actual original native observation: " + name)
    require(row.get("trial_facts_synthetic") is False and row.get("full_server_restart") is False,
            "A synthetic trial or unperformed server restart cannot be reported as this journey")
    integer(row, "navigation_moves", 1, 100_000); integer(row, "bounded_pose_searches", 1, 24_000)
    require(type(row.get("actual_paid_casts")) is list and 6 <= len(row["actual_paid_casts"]) <= 256,
            "Missing bounded actual paid native casts")
    payments = {}
    for payment in row["actual_paid_casts"]:
        require(type(payment) is dict, "Malformed native payment")
        cast = identity(payment.get("native_cast"), "paid cast")
        require(cast not in payments and payment.get("ability") in {EVASION, DOMAIN}
                and payment.get("holder") == holder and payment.get("dimension") == DIMENSION
                and payment.get("payment_kind") == "PLAYER_MANA" and payment.get("borrowed") is False,
                "Duplicate, foreign, free or borrowed native payment")
        integer(payment, "expedition", 1, 2); integer(payment, "native_tick", 1, 2**63 - 1); integer(payment, "world_tick", 1, 2**63 - 1)
        before, paid = shared.positive(payment, "mana_before"), shared.positive(payment, "paid")
        after, moved = payment.get("mana_after"), payment.get("actual_movement")
        require(type(after) in (int, float) and math.isfinite(after) and 0 <= after < before
                and math.isclose(before - after, paid, rel_tol=1e-5, abs_tol=1e-5)
                and type(moved) in (int, float) and math.isfinite(moved) and 0 <= moved <= 20,
                "Actual native mana debit or movement does not match the cast receipt")
        payments[cast] = payment
    require(type(row.get("stages")) is list and [stage.get("stage") for stage in row["stages"]] == ["PARTIAL", "COMPLETE"],
            "The journey must complete Partial then Complete exactly once")
    events = set()
    stages = [verify_stage(stage, holder, payments, events) for stage in row["stages"]]
    require(stages[0]["ended_at"] < stages[1]["started_at"], "Complete did not start after the actual Partial return")
    for name in ("attempt", "instance", "gate", "boss"):
        require(stages[0][name] != stages[1][name], "Later expedition reused the previous native " + name)
    require(type(row.get("actual_native_discoveries")) is list and len(row["actual_native_discoveries"]) == 2,
            "Two original boss deaths must produce their independent configured discovery receipts")
    seen = {row["starting_fragment"]}
    for stage, discovery in zip(stages, row["actual_native_discoveries"], strict=True):
        require(type(discovery) is dict and discovery.get("instance") == stage["instance"]
                and discovery.get("monarch") == native_monarch(stage["seed"], stage["instance"])
                and discovery.get("default_rarity_test") is False, "Discovery did not retain its actual original seed/instance outcome")
        integer(discovery, "configured_chance_per_million", 1_000_000, 1_000_000)
        for name in ("fragment", "native_transaction", "native_receipt"):
            identity(discovery.get(name), "discovered " + name)
        require(discovery["fragment"] not in seen, "Discovery duplicated the starting or earlier physical Fragment")
        seen.add(discovery["fragment"])
    return {**row, "stages": stages}


def verify_native_saves(row: dict, saves: dict[str, dict]):
    owner = row["holder"].split(":", 1)[1]
    authority = field(field(saves["world-policy.dat"], "data", 10), "authority_v1", 10)
    require(field(authority, "schema", 3) == 1 and field(authority, "revision", 4) > 0, "Unsupported original Authority save")
    require(field(field(authority, "settings", 10), "discovery_per_million", 3) == 1_000_000,
            "Actual saved discovery configuration differs from disclosed configured hook test")
    fragments, transactions = records(rows(authority, "fragments"), "id"), records(rows(authority, "transactions"), "id")
    attempts = records(rows(authority, "attempts"), "id")
    require(len(fragments) == 3 and len(transactions) == 4 and len(attempts) == 3 and len(rows(authority, "discoveries")) == 3,
            "Fresh native journey contains missing, duplicate or unrelated Authority operations")
    progress = rows(authority, "progress")
    require(len(progress) == 1, "Fresh native Authority journey has an unrelated progression owner")
    progress = progress[0]
    require(field(progress, "holder", 8) == row["holder"] and field(progress, "monarch", 8) == "void"
            and uid(progress, "fragment") == row["starting_fragment"] and uid(progress, "attunement") == row["original_attunement"]
            and uid(progress, "partial") == row["stages"][0]["attempt"] and uid(progress, "complete") == row["stages"][1]["attempt"],
            "Saved stages do not share one original holder, attunement and consumed Fragment")
    fragment = fragments.get(row["starting_fragment"])
    require(fragment is not None and field(fragment, "monarch", 8) == "void" and field(fragment, "issued", 1) == 1
            and field(fragment, "consumed", 1) == 1 and field(fragment, "revision", 4) == 2 and "reservation" not in fragment,
            "The starting physical Fragment was not consumed exactly once")
    custody(field(fragment, "custody", 10), owner)
    require(field(field(fragment, "provenance", 10), "source", 8) == "fixture_fragment_custody", "Starting synthetic discovery was misrepresented as natural")
    consumed = transactions.get(row["original_consumption"])
    require(consumed is not None, "Original physical consumption transaction is missing")
    transaction(consumed, row["starting_fragment"], "CONSUME", owner, 1, row["original_attunement"])
    start_issues = [tx for tx in transactions.values() if uid(tx, "fragment") == row["starting_fragment"] and field(tx, "kind", 8) == "ISSUE"]
    require(len(start_issues) == 1, "Starting original Fragment was issued more than once")
    transaction(start_issues[0], row["starting_fragment"], "ISSUE", owner, 0)
    attuned = attempts.get(row["original_attunement"])
    require(attuned is not None, "Original native attunement attempt is missing")
    require(field(start_issues[0], "started_at", 4) == field(field(fragment, "provenance", 10), "tick", 4)
            and field(start_issues[0], "ended_at", 4) <= field(attuned, "started_at", 4)
            <= field(consumed, "started_at", 4) <= field(consumed, "ended_at", 4) <= field(attuned, "ended_at", 4),
            "Original provenance, issuance, consumption and attunement completion are out of order")
    require(len({uid(tx, "native_receipt") for tx in transactions.values()}) == len(transactions),
            "A native custody receipt was reused by another transaction")
    all_saved_events = set()
    for ident, attempt in attempts.items():
        require(field(attempt, "holder", 8) == row["holder"] and field(attempt, "monarch", 8) == "void"
                and uid(attempt, "fragment") == row["starting_fragment"] and field(attempt, "status", 8) == "COMPLETED"
                and uid(attempt, "consumed_by") == row["original_consumption"], "Saved attempt is not the original completed, consumed chain")
        saved_facts = [fact(item) for item in rows(attempt, "facts")]
        qualifiers = [uid(item, "event") for item in rows(attempt, "qualifying")]
        require(len({item["event"] for item in saved_facts}) == len(saved_facts)
                and len(set(qualifiers)) == len(qualifiers) and set(qualifiers) == {item["event"] for item in saved_facts},
                "Completed native attempt does not freeze all and only its actual proof facts")
        events = {item["event"] for item in saved_facts}
        require(not all_saved_events.intersection(events), "A native proof event was reused across attunement and later trials")
        all_saved_events.update(events)
        if ident == row["original_attunement"]:
            require(field(attempt, "stage", 8) == "ATTUNED" and len(saved_facts) == 1,
                    "Starting Fragment consumption was substituted for a later trial")
            first = saved_facts[0]
            require(first["objective"] == "authority_void_attuned_original_v1"
                    and first["encounter"] == derived("authority_attunement:" + ident)
                    and first["target"] == row["starting_fragment"] and first["native_cast"] is None
                    and field(attempt, "started_at", 4) <= first["tick"] <= field(attempt, "ended_at", 4)
                    and first["tick"] <= field(consumed, "started_at", 4)
                    and field(attempt, "ended_at", 4) < row["stages"][0]["started_at"], "Original attunement proof is not bound to physical consumption")
        else:
            observed = next((stage for stage in row["stages"] if stage["attempt"] == ident), None)
            require(observed is not None and field(attempt, "stage", 8) == observed["stage"]
                    and field(attempt, "started_at", 4) == observed["started_at"] and field(attempt, "ended_at", 4) == observed["ended_at"]
                    and sorted(saved_facts, key=lambda f: f["event"]) == sorted(observed["facts"], key=lambda f: f["event"]),
                    "Original native saved trial disagrees with its actual observed outcomes/payments")
    require(not player_fragments(saves["attuned-player.dat"], owner), "Attunement retained a consumed or undiscovered physical Fragment")
    native_marker(saves["attuned-player.dat"], consumed, "CONSUMED", 2)
    discoveries = {}
    for item in rows(authority, "discoveries"):
        event = uid(field(item, "provenance", 10), "event")
        require(event not in discoveries, "Duplicate original native discovery event")
        discoveries[event] = item
    original_discovery = discoveries.get(uid(field(fragment, "provenance", 10), "event"))
    require(original_discovery is not None and field(original_discovery, "provenance", 10) == field(fragment, "provenance", 10)
            and uid(original_discovery, "fragment") == row["starting_fragment"]
            and uid(original_discovery, "transaction") == uid(start_issues[0], "id"),
            "Starting discovery is not bound to the original physical Fragment and its actual issuance")
    expected_physical = set()
    for index, (stage, observed) in enumerate(zip(row["stages"], row["actual_native_discoveries"], strict=True)):
        event = derived("huntersgates:authority_exceptional_boss_v1/" + stage["instance"])
        discovery = discoveries.get(event)
        require(discovery is not None and uid(discovery, "fragment") == observed["fragment"]
                and uid(discovery, "transaction") == observed["native_transaction"], "Actual original exceptional discovery is absent from native save")
        provenance = field(discovery, "provenance", 10)
        require(field(provenance, "source", 8) == "native_absolute_being_boss_v1"
                and uid(provenance, "encounter") == stage["instance"] and field(provenance, "dimension", 8) == DIMENSION
                and field(provenance, "tick", 4) == stage["ended_at"], "Discovery was not the same original native terminal encounter")
        item = fragments.get(observed["fragment"])
        require(item is not None and field(item, "provenance", 10) == provenance and field(item, "monarch", 8) == observed["monarch"]
                and field(item, "issued", 1) == 1 and field(item, "consumed", 1) == 0 and field(item, "revision", 4) == 1
                and "reservation" not in item, "Actual native discovery was replaced, consumed or left unresolved")
        custody(field(item, "custody", 10), owner)
        tx = transactions.get(observed["native_transaction"])
        require(tx is not None, "Original discovery issuance transaction is absent")
        transaction(tx, observed["fragment"], "ISSUE", owner, 0)
        require(uid(tx, "native_receipt") == observed["native_receipt"]
                and field(tx, "started_at", 4) == field(provenance, "tick", 4)
                and field(tx, "ended_at", 4) == stage["ended_at"],
                "Original native discovery receipt was replaced or detached from its same-callback issuance")
        player = saves["partial-player.dat" if index == 0 else "complete-player.dat"]
        physical = player_fragments(player, owner)
        expected_physical.add(observed["fragment"])
        require(set(physical) == expected_physical, "Native player inventory duplicated, lost or invented an original Fragment")
        mark = physical[observed["fragment"]]
        require(uid(mark, "event") == event and field(mark, "monarch", 8) == observed["monarch"]
                and field(mark, "revision", 4) == 1 and uid(mark, "transaction") == observed["native_transaction"]
                and uid(mark, "receipt") == observed["native_receipt"], "Physical original Fragment and world custody disagree")
        native_marker(player, tx, "ISSUED", 1)
    # Confirm the earlier original retained all its actual components at the later checkpoint.
    earlier = player_fragments(saves["partial-player.dat"], owner)
    later = player_fragments(saves["complete-player.dat"], owner)
    require(all(later[key] == mark for key, mark in earlier.items()), "Second discovery replaced the first original's native item components")
    deposits = field(saves["gate-deposits.dat"], "data", 10)
    require(field(deposits, "schema", 3) == 3, "Missing current native deposit continuity schema")
    receipts = records(rows(deposits, "receipts"), "instance")
    require(set(receipts) == {stage["instance"] for stage in row["stages"]}, "Native deposit owner does not retain exactly both original instances")
    for receipt in receipts.values():
        require(field(receipt, "dimension", 8) == DIMENSION and field(receipt, "threat", 3) == 9 and field(receipt, "blocks", 3) == 20,
                "Trial instance lacks its original exceptional native allocation")
        cells = rows(receipt, "confirmed_cells")
        require(len(cells) == 20 and len({tuple(field(cell, axis, 3) for axis in ("x", "y", "z")) for cell in cells}) == 20,
                "Original native deposit allocation is missing or duplicates physical placement witnesses")
        require(Counter(field(cell, "metal", 8) for cell in cells) == {"ASTRALITE": 12, "VOIDSTEEL": 6, "PRIMORDIUM": 2}
                and all(abs(field(cell, "x", 3)) <= 30_000_000 and abs(field(cell, "z", 3)) <= 30_000_000
                        and -2048 <= field(cell, "y", 3) <= 2047 for cell in cells),
                "Native deposit witnesses do not retain the original exceptional quotas or world bounds")


def verify_manifest(directory: Path, run: str, source_root: Path | None, *, manifest_name: str = MANIFEST,
                    additional_sources: tuple[str, ...] = (), additional_test_classes: tuple[str, ...] = ()) -> dict:
    # Reject duplicate JSON keys before the shared full hash/path verifier reads it.
    sources = EXTRA_SOURCES + additional_sources
    manifest = document(shared.bounded_bytes(directory / manifest_name, FILE_LIMIT))
    result = shared.verify_source_manifest(directory / manifest_name, run, source_root, additional_sources=sources)
    compiled = manifest["compiled_files"]
    test_prefix = "addon/build/classes/java/gameTest-" + result["runtime_profile"] + "/com/huntersandgates/test/"
    required = {test_prefix + "NativeSocietyMonarchVoidExpeditionGameTests.class",
                test_prefix + "NativeSocietyMonarchVoidExpeditionGameTests$Fixture.class"}
    required.update(test_prefix + name for name in additional_test_classes)
    for relative in sources:
        if relative.startswith("addon/src/main/java/") and relative.endswith(".java"):
            required.add(relative.replace("addon/src/main/java/", "addon/build/classes/java/main/")[:-5] + ".class")
    require(required.issubset(compiled), "Actual Authority runtime and expedition class hashes are absent")
    if source_root is not None:
        # A manifest cannot hide a later added/removed class from the actual selected classpath.
        actual = set()
        for base in ("addon/build/classes/java/main", "addon/build/classes/java/gameTest-" + result["runtime_profile"]):
            actual.update(path.relative_to(source_root).as_posix() for path in (source_root / base).rglob("*.class") if path.is_file())
        require(set(compiled) == actual, "Compiled class inventory changed after fresh-world preparation")
        expected_sources = {"addon/build.gradle", "addon/gradle.properties", "addon/dependencies.lock.json", "pack.lock.json"}
        for source_dir in ("main", "gameTest", "testSupport", "nativeTestSupport"):
            for source in (source_root / "addon/src" / source_dir / "java").rglob("*.java"):
                if source_dir != "main":
                    name = source.name
                    if name.endswith("GameTests.java") and name.startswith(("Food", "Credits", "LegacyCurrency")):
                        continue
                    if "-no-cities-" in result["runtime_profile"] and name.startswith("LostCities") and name.endswith("GameTests.java"):
                        continue
                    if "-no-transport-" in result["runtime_profile"] and name.startswith("NativeTransport") and name.endswith("GameTests.java"):
                        continue
                    if name == "NativeSocietyWorkshopCityGameTests.java" and not (
                            source_root / "addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructureServer.java").is_file():
                        continue
                expected_sources.add(source.relative_to(source_root).as_posix())
        for source_dir in ("main", "gameTest"):
            expected_sources.update(source.relative_to(source_root).as_posix() for source in
                                    (source_root / "addon/src" / source_dir / "resources").rglob("*") if source.is_file())
        require(set(manifest["source_files"]) == expected_sources, "Selected source/resource inventory changed or was omitted after preparation")
    return result


def verify_run(directory: Path, source_root: Path | None = None) -> tuple[dict, dict[str, Path]]:
    require(directory.name == WORLD and directory.is_dir() and not directory.is_symlink(), "Use the isolated always-fresh native expedition directory")
    report = verify_report(directory / "gametest-results.xml")
    raw = shared.bounded_bytes(directory / EVIDENCE)
    row = verify_evidence(document(raw))
    marker = shared.bounded_bytes(directory / "fresh-world.marker", 128).decode("utf-8").strip()
    require(marker == row["run"], "Native expedition evidence belongs to a different fresh world")
    manifest = verify_manifest(directory, marker, source_root)
    metadata = row.get("native_checkpoints")
    require(type(metadata) is dict and set(metadata) == set(CHECKPOINTS), "Missing exact native save checkpoints")
    files = {"native.xml": directory / "gametest-results.xml", "evidence.json": directory / EVIDENCE,
             "source-manifest.json": directory / MANIFEST, "fresh-world.marker": directory / "fresh-world.marker"}
    saves = {}
    for name in CHECKPOINTS:
        value = metadata[name]
        require(type(value) is dict and set(value) == {"native_path", "bytes", "sha256", "nbt_accounted_bytes"}, "Malformed native checkpoint metadata")
        original = "world/playerdata/" + row["holder"].split(":", 1)[1] + ".dat" if name.endswith("-player.dat") else (
            "world/data/huntersgates_world_powers.dat" if name == "world-policy.dat" else "world/data/huntersgates_gate_deposits.dat")
        require(value.get("native_path") == original, "Checkpoint was not copied from its actual native save owner")
        data = shared.bounded_bytes(directory / name, FILE_LIMIT)
        require(integer(value, "bytes", 1, FILE_LIMIT) == len(data)
                and value.get("sha256") == hashlib.sha256(data).hexdigest(), "Original native checkpoint bytes were replaced: " + name)
        integer(value, "nbt_accounted_bytes", 1, NBT_LIMIT)
        saves[name] = read_nbt(data)
        files["native-data/" + name] = directory / name
    verify_native_saves(row, saves)
    return {**report, **manifest, "schema": 1, "scope": SCOPE, "status": "pass", "fresh_world_run": marker,
            "evidence_sha256": hashlib.sha256(raw).hexdigest(), "earned_stages": ["PARTIAL", "COMPLETE"],
            "actual_native_instances": 2, "actual_native_discoveries": 2, "configured_discovery_per_million": 1_000_000,
            "original_fragment_consumptions": 1, "actual_paid_casts": len(row["actual_paid_casts"]),
            "native_checkpoint_semantics_verified": True, "difficulty_acceptance": False,
            "default_rarity_acceptance": False, "full_server_restart": False}, files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run-dir", type=Path, default=ROOT / "addon/build" / WORLD)
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    actual = shared.assert_clean_source(ROOT, args.source)
    result, files = verify_run(args.run_dir, ROOT)
    result.update(source_commit=actual, committed_source_clean=True)
    for name, source in files.items():
        target = args.output / name
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, target)
    (args.output / "result.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
