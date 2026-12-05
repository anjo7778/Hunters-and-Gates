#!/usr/bin/env python3
"""Independently decode original owner/region files for prospective local porter XP.

This is separate from the unchanged four-process mining no-XP verifier. Native
fixture saves/factory reopens do not establish a JVM restart or a natural
24,000-tick Society scheduling interval.
"""
from __future__ import annotations

import argparse
from collections import Counter
import copy
import hashlib
import json
from pathlib import Path
import uuid
import zlib

from verify_npc_mining_restart import (
    MARKER, SERVICES, NativeNbt, identity_rows, integer, inventory, marker, native_economy, native_id, nbt, progress,
    reported_id, safe_file, unique, verify_transforms,
)
from verify_offline_calendar_restart import bounded, digest, require, sha

RULE = "native-local-porter-v1"
RECEIPT_FIELDS = (
    "hunter", "body", "guild", "gate", "claim_tick", "session_cycle", "last_mine_tick",
    "collected_tick", "cycle", "previous_work_cycle", "policy_revision", "rank", "crystal",
    "offered", "delivered", "stored_before", "stored_after", "storage_before", "storage_after",
    "reserve", "session_crystals", "treasury",
)
INT_FIELDS = {"rank", "offered", "delivered", "stored_before", "stored_after", "storage_before", "storage_after", "reserve", "session_crystals"}
TEXT_FIELDS = {"rule", "event", "hunter", "body", "guild", "gate", "crystal"}
POLICY_FIELDS = {"schema", "revision", "npc_growth", "monster_growth", "factions", "supernatural_combat",
                 "npc_partial_authority", "npc_complete_authority", "npc_logistics"}
POLICY_OPTIONAL = {"npc_systems", "npc_talents", "npc_divine_evolution", "player_physical", "npc_scouting"}


def live_region(raw: bytes, region_x: int, region_z: int, *, entities: bool = False) -> dict:
    """Decode every allocated chunk of an original flushed, still-open region.

    Pinned RegionFile.write writes the actual compressed buffer and its header;
    flush only forces the channel. Padding the last sector belongs to close.
    No bytes are supplied to complete a missing header, payload, zlib stream or
    NBT value. Unallocated bytes may contain an older native chunk allocation.
    The separate stopped-JVM mining reader retains its stricter closed shape.
    """
    require(type(raw) is bytes and 8192 <= len(raw) <= 64 * 1024 * 1024,
            "Missing or oversized original live region header")
    capacity = (len(raw) + 4095) // 4096
    used = {0, 1}
    chunks = {}
    expanded = 0
    for index in range(1024):
        location = int.from_bytes(raw[index * 4:index * 4 + 4], "big")
        if location == 0:
            continue
        offset, sectors = location >> 8, location & 255
        start = offset * 4096
        require(offset >= 2 and sectors > 0 and offset + sectors <= capacity
                and start + 5 <= len(raw), "Missing or escaped original live chunk allocation")
        allocation = set(range(offset, offset + sectors))
        require(not allocation & used, "Overlapping original live chunk allocations")
        used.update(allocation)
        size = int.from_bytes(raw[start:start + 4], "big")
        require(1 < size <= sectors * 4096 - 4 and start + 4 + size <= len(raw)
                and sectors == (size + 4 + 4095) // 4096,
                "Truncated or inconsistent original live chunk payload")
        mode, payload = raw[start + 4], raw[start + 5:start + 4 + size]
        require(mode in (1, 2, 3), "Unsupported or external original live chunk compression")
        if mode in (1, 2):
            decoder = zlib.decompressobj(31 if mode == 1 else 15)
            try:
                payload = decoder.decompress(payload, 16 * 1024 * 1024 + 1)
            except zlib.error as invalid:
                raise ValueError("Invalid original live chunk compression") from invalid
            require(len(payload) <= 16 * 1024 * 1024 and decoder.eof
                    and not decoder.unused_data and not decoder.unconsumed_tail,
                    "Oversized, trailing or incomplete original live chunk compression")
        else:
            require(len(payload) <= 16 * 1024 * 1024, "Oversized original live uncompressed chunk")
        expanded += len(payload)
        require(expanded <= 64 * 1024 * 1024, "Original live region expansion exceeds its reader budget")
        reader = NativeNbt(payload, compressed=False)
        chunk = reader.root()
        x, z = region_x * 32 + index % 32, region_z * 32 + index // 32
        if entities:
            require(reader.types.get(("Position",)) == 11 and chunk.get("Position") == (x, z)
                    and reader.types.get(("Entities",)) == 9 and type(chunk.get("Entities")) is list,
                    "Original live entity chunk disagrees with its region slot")
            for row, entity in enumerate(chunk["Entities"]):
                require(reader.types.get(("Entities", str(row))) == 10 and type(entity) is dict
                        and reader.types.get(("Entities", str(row), "UUID")) == 11,
                        "Wrong original live entity compound or UUID NBT type")
        else:
            require(reader.types.get(("xPos",)) == 3 and reader.types.get(("zPos",)) == 3
                    and type(chunk.get("xPos")) is int and type(chunk.get("zPos")) is int
                    and (chunk["xPos"], chunk["zPos"]) == (x, z),
                    "Original live terrain chunk disagrees with its region slot")
        chunks[(x, z)] = chunk
    return chunks


def live_region_entities(raw: bytes, region_x: int, region_z: int) -> list[dict]:
    result = []
    for chunk in live_region(raw, region_x, region_z, entities=True).values():
        result.extend(chunk["Entities"])
        require(len(result) <= 100_000, "Original live entity region exceeds its bounded reader")
    ids = [native_id(entity["UUID"]) for entity in result]
    require(len(ids) == len(set(ids)), "Duplicated original physical UUID in the live entity region")
    return result


def validate_policy(policy: dict, kinds: dict | None = None) -> None:
    require(type(policy) is dict and POLICY_FIELDS <= set(policy) <= POLICY_FIELDS | POLICY_OPTIONAL,
            "Unknown or missing adopted local learning policy fields")
    require(type(policy["schema"]) is int and policy["schema"] in (7, 8), "Unreviewed local policy schema")
    require(("npc_scouting" in policy) == (policy["schema"] == 8),
            "Survey adoption must retain its exact known policy schema")
    integer(policy["revision"], 1)
    for key in set(policy) - {"schema", "revision"}:
        integer(policy[key], 0, 1)
    require(policy["npc_growth"] == 1, "The actual original NPC growth option is not enabled")
    if kinds is not None:
        for key in policy:
            require(kinds.get(("data", key)) == (3 if key == "schema" else 4 if key == "revision" else 1),
                    "Wrong original policy NBT type: " + key)


def strict_json(raw: bytes | str) -> dict:
    def object_pairs(rows):
        result = {}
        for key, value in rows:
            require(key not in result, "Duplicate original JSON owner field")
            result[key] = value
        return result
    value = json.loads(raw, object_pairs_hook=object_pairs)
    require(type(value) is dict, "Expected original object owner")
    return value


def receipt_event(receipt: dict) -> str:
    text = "huntersgates:" + RULE + ":" + ":".join(str(receipt[key]) for key in RECEIPT_FIELDS)
    return str(uuid.UUID(bytes=hashlib.md5(text.encode("utf-8")).digest(), version=3))


def validate_receipt(receipt: dict, kinds: dict | None = None, path: tuple = ()) -> None:
    require(type(receipt) is dict and set(receipt) == set(RECEIPT_FIELDS) | {"rule", "event"}, "Missing or unknown local source fields")
    require(receipt["rule"] == RULE, "Unreviewed local learning rule")
    for key in ("hunter", "body", "guild", "gate", "event"):
        reported_id(receipt[key])
    for key in set(RECEIPT_FIELDS) - TEXT_FIELDS:
        integer(receipt[key], -1 if key in ("session_cycle", "previous_work_cycle") else 0,
                (1 << 31) - 1 if key in INT_FIELDS else (1 << 63) - 1)
    if kinds is not None:
        for key in receipt:
            require(kinds.get((*path, key)) == (8 if key in TEXT_FIELDS else 3 if key in INT_FIELDS else 4),
                    "Wrong original local source NBT type: " + key)
    require(1 <= receipt["rank"] <= 6 and receipt["crystal"] == native_economy(receipt["rank"])["crystal"],
            "Original rank/crystal mismatch or exceptional-rank clamping")
    require(receipt["policy_revision"] > 0 and receipt["claim_tick"] <= receipt["last_mine_tick"] <= receipt["collected_tick"]
            and -1 <= receipt["session_cycle"] <= receipt["cycle"]
            and -1 <= receipt["previous_work_cycle"] < receipt["cycle"], "Contradictory native source checkpoints")
    require(1 <= receipt["delivered"] <= receipt["offered"] <= 64 and receipt["offered"] <= receipt["stored_before"]
            and receipt["stored_before"] - receipt["stored_after"] == receipt["delivered"]
            and receipt["storage_after"] - receipt["storage_before"] == receipt["delivered"], "Original local custody is not conserved")
    require(receipt_event(receipt) == receipt["event"], "Changed local source identity")


def progression(evolution: dict) -> tuple[int, int, int]:
    require(type(evolution) is dict and type(evolution.get("schema")) is int and 1 <= evolution["schema"] <= 4
            and evolution.get("curve") == "native-quadratic-continuation-v1", "Unreviewed original progression owner")
    def decimal(key: str) -> int:
        text = evolution.get(key)
        require(type(text) is str and 1 <= len(text) <= 4096 and text.isascii() and text.isdecimal()
                and (text == "0" or not text.startswith("0")), "Noncanonical bounded original XP decimal")
        return int(text)
    level, xp = decimal("level"), decimal("xp")
    fraction = integer(evolution.get("fractional_xp"), 0, 999)
    require(level >= 1 and xp < 100 + 35 * level + 2 * level * level, "Original native progression is not normalized")
    return level, xp, fraction


def awarded(evolution: dict, delivered: int, enabled: bool) -> tuple[int, int, int]:
    level, xp, fraction = progression(evolution)
    efficiency = integer(evolution.get("efficiency_permille"), 1, 10_000)
    if enabled:
        whole, fraction = divmod(min(7, integer(delivered, 1, 64)) * efficiency + fraction, 1000)
        xp += whole
        cost = 100 + 35 * level + 2 * level * level
        if xp >= cost:
            xp -= cost
            level += 1
        require(xp < 100 + 35 * level + 2 * level * level, "A bounded local award exceeded the original native curve")
    return level, xp, fraction


def validate_award(before: dict, after: dict, receipt: dict, enabled: bool) -> None:
    validate_receipt(receipt)
    require(progression(after) == awarded(before, receipt["delivered"], enabled), "Canonical XP/fraction differs from the one native-curve award")
    expected = copy.deepcopy(before)
    level, xp, fraction = awarded(before, receipt["delivered"], enabled)
    expected.update(schema=4, level=str(level), xp=str(xp), fractional_xp=fraction, local_logistics=receipt)
    require(after == expected, "Local work changed unrelated progression, talent, medical, or baseline fields")
    previous = before.get("local_logistics")
    if previous is not None:
        validate_receipt(previous)
        require(receipt["cycle"] > previous["cycle"] and receipt["previous_work_cycle"] >= previous["cycle"]
                and receipt["collected_tick"] >= previous["collected_tick"] and receipt["event"] != previous["event"],
                "A previous or disabled local event was replayed")


def validate_operation_state(op: dict, report: dict, claim: dict, phase: str, cycle: int,
                             types: dict | None = None, path: tuple = ()) -> dict:
    """Original active admission and its explicit stop have different native fields."""
    require(phase in {"baseline", "extracted", "delivered", "replayed"}, "Unknown native operation phase")
    require(native_id(op["gateId"]) == claim["gate"] and native_id(op["guildId"]) == report["guild"]
            and native_id(op["teamId"]) == report["team"] and op["claimedAtTick"] == claim["claim_tick"],
            "A different paid operation or original team supplied the phase")
    permission = op.get(MARKER)
    require(type(permission) is dict and type(permission.get("crew")) is list and len(permission["crew"]) == 4,
            "Missing bounded original NPC mining admission")
    require(native_id(permission["guild_owner"]) == report["guild_owner"]
            and [native_id(member) for member in permission["crew"]] == report["crew"],
            "The original mining owner or admitted crew changed")
    expected = dict(session=permission["id"], gate=op["gateId"], guild=op["guildId"],
                    guild_owner=permission["guild_owner"], team=op["teamId"],
                    crew=[{"id": member} for member in permission["crew"]], claim_tick=claim["claim_tick"],
                    initial_cycle=permission["start_cycle"], admission=permission)
    terminal = phase == "replayed"
    marker(permission, expected, end="POLICY_CHANGED" if terminal else "NONE", types=types, path=(*path, MARKER))
    require(0 <= integer(permission["start_cycle"]) <= integer(cycle), "Native mining admission uses a future cycle")
    if terminal:
        require(op["active"] == 0 and op["startCycle"] == -1 and op["crew"] == []
                and op["stored"] == op["sessionCrystals"] == op["sessionAccidents"] == 0,
                "Stopped native operation retained or resumed a work session")
        require("billingPlayerId" not in op or native_id(op["billingPlayerId"]) == report["guild_owner"],
                "A stopped operation acquired a foreign or observer billing identity")
    else:
        require("billingPlayerId" not in op and op["active"] == 1
                and op["startCycle"] == permission["start_cycle"] and identity_rows(op["crew"]) == report["crew"],
                "Actual production or delivery became billed, inactive or rebound")
    if types is not None:
        expected_types = {"gateId": 11, "guildId": 11, "teamId": 11, "claimedAtTick": 4,
                          "active": 1, "startCycle": 4, "crew": 9, "stored": 3,
                          "reserve": 3, "gateRank": 3, "sessionCrystals": 3,
                          "sessionAccidents": 3, "lastMineTick": 4}
        if "billingPlayerId" in op:
            expected_types["billingPlayerId"] = 11
        require(all(types.get((*path, key)) == kind for key, kind in expected_types.items()),
                "Wrong original operation primitive type")
    return permission


def validate_terminal_transition(delivered: dict, replay: dict, delivered_tick: int) -> None:
    expected = dict(delivered[MARKER], end="POLICY_CHANGED")
    require(replay[MARKER] == expected and replay["lastMineTick"] == delivered_tick,
            "File reopen rebound the original admission or advanced the stopped mining clock")
    require(replay["reserve"] == delivered["reserve"] and replay["stored"] == delivered["stored"] == 0,
            "The terminal replay observation changed actual delivered cargo or finite reserve")


def read_phase(case: Path, report: dict, name: str) -> dict:
    row = report["phases"][name]
    require(type(row) is dict and set(row) == {"game_time", "cycle", "gate", "native_files", "observer", "body"}, "Unknown native phase shape")
    directory = case / name
    files = row["native_files"]
    require(type(files) is dict and len(files) == (7 if row["observer"] else 6), "Incomplete native file inventory")
    for relative, expected in files.items():
        sha(expected)
        require(digest(safe_file(directory, relative)) == expected, "Native original file hash mismatch: " + relative)
    required = {"level.dat", "data/hunter_society.dat", "data/solocraft_guilds.dat", "data/huntersgates_evolution_policy.dat"}
    require(required <= set(files), "Missing original time, Society, guild or adopted policy owner")
    world = nbt(safe_file(directory, "level.dat"))[0]["Data"]
    require(world["Time"] == row["game_time"], "Actual saved native clock differs from the phase observation")
    society, kinds = nbt(safe_file(directory, "data/hunter_society.dat")); society = society["data"]
    guilds = nbt(safe_file(directory, "data/solocraft_guilds.dat"))[0]["data"]
    policy, policy_kinds = nbt(safe_file(directory, "data/huntersgates_evolution_policy.dat")); policy = policy["data"]
    validate_policy(policy, policy_kinds)
    op = unique(society["gateMiningOperations"], "gateId", reported_id(row["gate"]))
    guild = unique(guilds["guilds"], "id", report["guild"])
    account = unique(society["guilds"], "slrGuildId", report["guild"])
    porter = unique(society["hunters"], "hunterId", report["porter"])
    require(native_id(guild["ownerUUID"]) == report["guild_owner"] and native_id(op["guildId"]) == report["guild"]
            and native_id(porter["slrGuildId"]) == report["guild"],
            "Native financial, operation or porter identity changed")
    _, batch, phase = name.split("-")
    operation_path = ("data", "gateMiningOperations", str(society["gateMiningOperations"].index(op)))
    validate_operation_state(op, report, report[f"batch_{batch}"], phase, row["cycle"], kinds, operation_path)
    require(society["simulationCycle"] == row["cycle"] and porter["status"] == "ACTIVE"
            and porter["presenceAnchored"] == 1 and porter["presenceAmbient"] == 0, "Original native clock or anchored active porter changed")
    team = unique(guild["teams"], "id", report["team"])
    require(team["members"] == report["crew"], "The original four-member team was replaced")
    raw_life = society[SERVICES]["life"]
    require(type(raw_life) is bytes and len(raw_life) <= 32 * 1024 * 1024, "Missing bounded original Life bytes")
    life = strict_json(raw_life)
    people = [p for p in life["people"] if p.get("id") == report["porter"]]
    require(len(people) == 1 and people[0]["career"] == "PORTER" and people[0]["active"] and not people[0]["dead"],
            "The original Life owner does not authorize this porter")
    x, y, z = report["chest"]; cx, cz = x >> 4, z >> 4
    region = f"r.{cx >> 5}.{cz >> 5}.mca"
    require(f"region/{region}" in files and f"entities/{region}" in files, "Missing actual chest or physical entity region")
    terrain = live_region(bounded(safe_file(directory, f"region/{region}"), 64 * 1024 * 1024), cx >> 5, cz >> 5)
    require((cx, cz) in terrain, "The original live region omits the physical capacity chunk")
    chunk = terrain[(cx, cz)]
    chests = [b for b in chunk["block_entities"] if (b.get("x"), b.get("y"), b.get("z")) == (x, y, z)]
    require(len(chests) == 1 and chests[0].get("id") == "minecraft:chest", "Original physical capacity chest missing or duplicated")
    entities = live_region_entities(bounded(safe_file(directory, f"entities/{region}"), 64 * 1024 * 1024), cx >> 5, cz >> 5)
    gates = [e for e in entities if native_id(e["UUID"]) == row["gate"]]
    require(len(gates) == 1, "The original physical gate is missing or duplicated")
    bodies = [e for e in entities if e.get("NeoForgeData", {}).get("hs_profile_id") == report["porter"]]
    if row["body"] is None:
        require("presenceEntityId" not in porter and not bodies, "A missing-body report hid original physical custody")
    else:
        body_id = reported_id(row["body"])
        require(native_id(porter["presenceEntityId"]) == body_id and len(bodies) == 1
                and native_id(bodies[0]["UUID"]) == body_id and bodies[0].get("id") == "sololeveling:hunter"
                and bodies[0].get("Health", 0) > 0 and bodies[0]["NeoForgeData"].get("hs_managed_presence") == 1
                and bodies[0]["NeoForgeData"].get("hs_guild_id") == report["guild"], "Original current physical porter identity differs")
    if row["observer"] is not None:
        observer = reported_id(row["observer"])
        require(observer not in set(report["actors"]) | {report["guild_owner"]}, "A worker or NPC owner was used as the observer")
        relative = f"playerdata/{observer}.dat"
        require(relative in files and native_id(nbt(safe_file(directory, relative))[0]["UUID"]) == observer, "Original connected player file is missing")
    growth = porter["huntersgates_growth"]; evolution = growth["evolution"]
    receipt = evolution.get("local_logistics")
    if receipt is not None:
        path = ("data", "hunters", str(society["hunters"].index(porter)), "huntersgates_growth", "evolution", "local_logistics")
        validate_receipt(receipt, kinds, path)
        require(receipt["hunter"] == report["porter"], "Foreign Hunter owns the saved local source")
    return {"row": row, "society": society, "guild": guild, "account": account, "op": op, "porter": porter,
            "life": people[0], "growth": growth, "evolution": evolution, "policy": policy, "chest": chests[0]}


def check_batch(report: dict, batch: int, states: dict) -> dict:
    before, extracted, delivered, replay = (states[f"batch-{batch}-{phase}"] for phase in ("baseline", "extracted", "delivered", "replayed"))
    claim = report[f"batch_{batch}"]; economy = native_economy(integer(claim["rank"], 1, 6)); crystal = economy["crystal"]
    require(claim["balance_before_claim"] - claim["balance_after_claim"] == economy["claim_cost"], "Original paid claim price differs")
    for state in (before, extracted, delivered, replay):
        op = state["op"]
        require(native_id(op["gateId"]) == claim["gate"] and op["claimedAtTick"] == claim["claim_tick"] and op["gateRank"] == claim["rank"],
                "A different operation, paid claim or rank supplied the local source")
    initial, output, settled = before["op"], extracted["op"], delivered["op"]
    require(initial[MARKER] == output[MARKER] == settled[MARKER], "Original paid admission changed before delivery")
    validate_terminal_transition(settled, replay["op"], delivered["row"]["game_time"])
    require(initial["active"] == 1 and initial["reserve"] == economy["reserve"] and initial["stored"] == initial["sessionCrystals"] == 0
            and initial["lastMineTick"] == claim["claim_tick"] and before["account"]["treasury"] == claim["balance_after_claim"],
            "Original baseline already contains output or an altered mining clock")
    count = integer(initial["reserve"] - output["reserve"], 1, 64)
    require(extracted["row"]["game_time"] - claim["claim_tick"] >= 6000
            and extracted["row"]["game_time"] - claim["claim_tick"] < 6400
            and output["lastMineTick"] == claim["claim_tick"] + 6000 and output["stored"] == count and output["sessionCrystals"] == count,
            "No genuine original 6000-tick finite extraction was observed")
    require(before["account"]["treasury"] - extracted["account"]["treasury"] == economy["operating_cost"]
            and extracted["account"]["totalOperatingExpenses"] - before["account"]["totalOperatingExpenses"] == economy["operating_cost"]
            and extracted["account"]["miningCrystals"] - before["account"]["miningCrystals"] == count, "Original finite payment/material accounting differs")
    for actor in report["crew"]:
        a=unique(before["society"]["hunters"], "hunterId", actor); b=unique(extracted["society"]["hunters"], "hunterId", actor)
        require(b["crystalsMined"]-a["crystalsMined"] == max(1,count//4), "Original crew output accounting was substituted")
    original_inventory = inventory(before["guild"]["storage"], crystal)
    require(original_inventory.get(crystal, 0) == 0 and original_inventory.get("minecraft:stone", 0) >= 64
            and original_inventory == inventory(extracted["guild"]["storage"], crystal), "Actual full original capacity was not conserved through extraction")
    require(before["evolution"] == extracted["evolution"] and before["life"]["lastWorkCycle"] == extracted["life"]["lastWorkCycle"]
            and extracted["row"]["observer"] is None and extracted["row"]["body"] is None,
            "Extraction, idle presence or a historical work counter awarded local learning")
    receipt = delivered["evolution"].get("local_logistics"); validate_receipt(receipt)
    enabled = report["mode"] == "earned" or batch == 2
    require(delivered["policy"]["npc_logistics"] == int(enabled) and receipt["policy_revision"] == delivered["policy"]["revision"],
            "The source did not freeze the actual explicitly adopted local policy")
    require(receipt["hunter"] == report["porter"] and receipt["guild"] == report["guild"] and receipt["gate"] == claim["gate"]
            and receipt["body"] == delivered["row"]["body"] and delivered["row"]["observer"] is not None
            and receipt["claim_tick"] == claim["claim_tick"] and receipt["last_mine_tick"] == output["lastMineTick"]
            and extracted["row"]["game_time"] <= receipt["collected_tick"] <= delivered["row"]["game_time"]
            and receipt["rank"] == claim["rank"] and receipt["crystal"] == crystal and receipt["delivered"] == count,
            "Original physical actor/operation/outcome does not match its learning source")
    require(receipt["stored_before"] == output["stored"] and receipt["stored_after"] == settled["stored"] == 0
            and receipt["storage_before"] == 0 and receipt["storage_after"] == count and receipt["reserve"] == output["reserve"]
            and receipt["session_crystals"] == output["sessionCrystals"] and receipt["treasury"] == extracted["account"]["treasury"],
            "The receipt did not bind exact original custody and unchanged extraction/funds")
    require(receipt["previous_work_cycle"] == extracted["life"]["lastWorkCycle"] and receipt["cycle"] == delivered["life"]["lastWorkCycle"]
            and delivered["life"]["workDays"] == extracted["life"]["workDays"] + 1 == claim["initial_work"] + 1,
            "The original Life owner did not commit exactly this new professional work")
    disclosure = report[f"batch_{batch}_consumer_cycle"]
    require(disclosure["after"] == disclosure["before"] + 1 == receipt["cycle"], "Missing precise original consumer-cycle prerequisite")
    validate_award(extracted["evolution"], delivered["evolution"], receipt, enabled)
    expected_growth = copy.deepcopy(extracted["growth"]); expected_growth["evolution"] = delivered["evolution"]
    require(delivered["growth"] == expected_growth, "A local award invented native training/raid/rank progress")
    level, xp, _ = progression(delivered["evolution"])
    require(delivered["porter"]["level"] == min(100, level) and delivered["porter"]["xp"] == (0 if level >= 100 else xp),
            "Original primitive XP is a second balance or wrong compatibility carrier")
    for state in (delivered, replay):
        expected = original_inventory.copy(); expected["minecraft:stone"] -= 64; expected[crystal] += count
        require(inventory(state["guild"]["storage"], crystal) == +expected
                and state["op"]["stored"] == 0 and state["op"]["reserve"] == output["reserve"]
                and all(state["account"][key] == extracted["account"][key]
                        for key in ("treasury", "totalOperatingExpenses", "miningCrystals")),
                "Local collection changed or duplicated actual output/cost")
        chest = inventory(state["chest"], crystal)
        expected_prior = 0 if batch == 1 else report["batch_1_count"]
        require(chest == Counter({"minecraft:stone": 64, crystal: expected_prior}), "Original stone/prior-output chest custody differs")
        for actor in report["crew"]:
            require(progress(state["society"]["hunters"], [actor]) == progress(extracted["society"]["hunters"], [actor]), "Porter learning paid another actor")
    require(replay["growth"] == delivered["growth"] and replay["life"]["lastWorkCycle"] == receipt["cycle"]
            and replay["life"]["workDays"] == delivered["life"]["workDays"]
            and replay["row"]["game_time"] - delivered["row"]["game_time"] >= 40
            and replay["row"]["game_time"] < claim["claim_tick"] + 12000, "Native file/repeat observation replayed work or missed the bound")
    if not enabled:
        require(replay["policy"]["npc_logistics"] == 1, "Paused replay denial was not observed after re-enabling")
    report[f"batch_{batch}_count"] = count
    return {"batch": batch, "gate": claim["gate"], "crystals": count, "paid_operating_cost": economy["operating_cost"],
            "earned": enabled, "source": receipt["event"], "exact_progress": list(progression(replay["evolution"])),
            "terminal_session": native_id(replay["op"][MARKER]["id"]),
            "terminal_billing_identity": native_id(replay["op"]["billingPlayerId"]) if "billingPlayerId" in replay["op"] else None}


def verify_case(directory: Path) -> dict:
    report_file = safe_file(directory, "result.json")
    report = strict_json(bounded(report_file, 2 * 1024 * 1024))
    require(report.get("schema") == 1 and report.get("status") == "passed" and report.get("mode") in ("earned", "paused")
            and report.get("kind") == "original-native-file-snapshots" and report.get("natural_society_cycle_cadence_qualified") is False
            and report.get("process_restart_claimed") is False, "No completed scoped native local-learning result")
    for key in ("guild", "guild_owner", "team", "porter"):
        reported_id(report.get(key))
    require(type(report.get("crew")) is list and len(report["crew"]) == len(set(report["crew"])) == 4
            and type(report.get("actors")) is list and len(report["actors"]) == len(set(report["actors"])) == 5
            and set(report["actors"]) == set(report["crew"]) | {report["porter"]}, "Missing original actor roster")
    for actor in report["actors"]: reported_id(actor)
    require(type(report.get("chest")) is list and len(report["chest"]) == 3, "Missing original physical capacity anchor")
    for coordinate in report["chest"]: integer(coordinate, -30_000_000, 30_000_000)
    verify_transforms(report)
    batches = 2 if report["mode"] == "paused" else 1
    names = [f"batch-{n}-{phase}" for n in range(1, batches + 1) for phase in ("baseline", "extracted", "delivered", "replayed")]
    require(report.get("completed_batches") == batches and list(report.get("phases", {})) == names, "Incomplete or reordered real paid local batches")
    require(report.get("initial_treasury") == report["batch_1"]["balance_before_claim"] == 1_000_000, "Unreviewed initial native funds")
    states = {name: read_phase(directory, report, name) for name in names}
    results = [check_batch(report, n, states) for n in range(1, batches + 1)]
    if batches == 2:
        first = states["batch-1-replayed"]; second = states["batch-2-baseline"]
        require(report["batch_2"]["gate"] != report["batch_1"]["gate"]
                and report["batch_2"]["balance_before_claim"] == first["account"]["treasury"]
                and second["growth"] == first["growth"], "A new paid objective did not preserve consumed paused work")
        crystal = native_economy(report["batch_1"]["rank"])["crystal"]
        require(report["batch_2"]["rank"] == report["batch_1"]["rank"]
                and inventory(second["chest"], crystal) == Counter({crystal: results[0]["crystals"]}),
                "The first paid output was fabricated or lost before the later genuine batch")
    return {"mode": report["mode"], "result_sha256": digest(report_file), "pid": integer(report["pid"], 1), "batches": results,
            "original_native_files_decoded": True, "process_restart_claimed": False, "natural_society_cycle_cadence_qualified": False}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--earned", type=Path, required=True)
    parser.add_argument("--paused", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    results = [verify_case(args.earned), verify_case(args.paused)]
    require([r["mode"] for r in results] == ["earned", "paused"], "Both independent required native modes must be supplied explicitly")
    output = {"schema": 1, "status": "passed", "scope": "prospective original local porter learning", "cases": results}
    args.output.write_text(json.dumps(output, indent=2) + "\n")
    print(json.dumps(output))


if __name__ == "__main__":
    main()
