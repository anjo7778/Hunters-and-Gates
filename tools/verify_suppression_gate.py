#!/usr/bin/env python3
"""Read original Ashglass instance, player, policy and live-body observations.

The enclosing runner must bind the exact source, compiled classes and pinned
providers. These files prove an original factory reopen, not a cold restart.
Native damage/lease/input observations supplement, rather than replace, the
actual saved owner and player files. No fixture_expected field authorizes proof.
"""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
import uuid
import xml.etree.ElementTree as ET

from verify_artifact_history import Node, decode_nbt, exact_json, identifier, integer
from verify_npc_mining_restart import safe_file
from verify_offline_calendar_restart import bounded, digest, require, sha

DUNGEON = "huntersgates:ashglass_vault_v1"
DIMENSION = "sololeveling:dungeon_dimension_d"
STRUCTURE = "huntersgates:gates/ashglass_vault_v1"
POLICY = "data/huntersgates_suppression_gates.dat"
INSTANCES = "data/sololeveling_dungeon_instances.dat"
PHASES = {
    "clear": ("before-adoption", "adopted", "entered", "suppressed", "reopened", "completed-still-inside", "returned", "fresh-fire-restored"),
    "escape": ("before-adoption", "adopted", "entered", "suppressed", "reopened", "paused-in-room", "npc-suppressed", "npc-restored", "escaped", "fresh-fire-restored"),
    "boundary": ("before-adoption", "before-delayed-pause", "paused-during-native-queue", "delayed-native-refusal"),
}
NATIVE_CASES = {
    "originalashglasscombatawardsxpandrestoresfireafternativereturn",
    "originalashglassescapeandfilereopenkeepsuppressionuntilactualexit",
    "unadoptedforeignanddelayedashglassadmissioncannotspendorcreatearecord",
}
XP = {"slrdungeons:kobold_warrior": 26, "slrdungeons:kobold_spearman": 30,
      "slrdungeons:kobold_shaman": 34, "slrdungeons:kargan_the_red_fang": 320}
NATIVE_RULES = {"slrLevelSpread": 3, "slrBossLevelBonus": 10, "slrHunterXpPercent": 100}
FIRE = {"Flame Weaving", "Ignition Orb", "Inferno Lance", "Flashfire", "Cremation", "Furnace Dominion", "Heavenfall"}
NATIVE_RUNESTONES = {
    "sololeveling:runestone_flame_weaving": ("Flame Weaving", "slr_runestone_skill_flame_weaving", "net.solocraft.item.FireMageRunestoneItem"),
    "sololeveling:runestone_static_needle": ("Static Needle", "slr_runestone_skill_static_needle", "net.solocraft.item.StormMageRunestoneItem"),
}


def real(value, minimum=0, maximum=1e308):
    require(type(value) in (int, float) and math.isfinite(value) and minimum <= value <= maximum,
            "Invalid finite native number")
    return value


def native_double(node: Node, low=0):
    node.kind(6)
    require(type(node.value) is float, "Native double has the wrong type")
    return real(node.value, low)


def optional_flag(node: Node, key: str):
    return key in node.value and node.child(key).number(1, 0, 1) == 1


def native_rules(world: Node):
    rules = world.child("GameRules", 10)
    require(all(rules.child(key).text(16) == str(expected) for key, expected in NATIVE_RULES.items()),
            "The original native spread, boss bonus or XP tuning differs from the disclosed prerequisite")
    return dict(NATIVE_RULES)


def native_body_values(entity: str, identity: str, rules: dict):
    """Pinned SL Dungeons join owner; never infer native body values from result.json."""
    require(entity in XP and rules == NATIVE_RULES, "Unknown native reward type or original tuning")
    low_bits = uuid.UUID(identifier(identity)).int & ((1 << 64) - 1)
    signed_low = low_bits if low_bits < (1 << 63) else low_bits - (1 << 64)
    boss = entity == "slrdungeons:kargan_the_red_fang"
    spread = rules["slrLevelSpread"]
    level = 22 + rules["slrBossLevelBonus"] if boss else max(10, min(30, 22 + signed_low % (2 * spread + 1) - spread))
    # Native D-rank perClear is10/4; Math.round is floor(x+0.5) for these positive, bounded inputs.
    reward = max(0, math.floor(XP[entity] * ((rules["slrHunterXpPercent"] / 100.0) / (10.0 / 4.0)) + 0.5))
    return level, reward


def native_victim(body: Node, identity: str, instance_id: str, gate_id: str, rules: dict):
    entity = body.child("id").text(160)
    level, reward = native_body_values(entity, identity, rules)
    data = body.child("NeoForgeData", 10)
    require(body.child("UUID").identity() == identity and real(body.child("Health", 5).value, 1e-30) > 0
            and ("NoAI" not in body.value or body.child("NoAI").number(1, 0, 1) == 0)
            and data.child("slr_dungeon_instance").text(36) == instance_id
            and data.child("dungeon_tag").text(36) == gate_id
            and data.child("slr_dungeon_level").number(3) == level
            and native_double(data.child("Level")) == level
            and data.child("slr_dungeon_base_xp").number(3) == reward and reward > 0,
            "Native encounter body lost its AI, original identity or exact UUID/config-derived level/reward")
    require(all(data.child(key).number(1, 0, 1) == 1 for key in (
        "slrdungeons_level_spread", "slrdungeons_boss_level_raised", "slrdungeons_xp_scaled"))
            and data.child("slrdungeons_tier").text(16) == ("boss" if entity.endswith("kargan_the_red_fang") else "normal")
            and data.child("slr_dungeon_role").text(16) == ("boss" if entity.endswith("kargan_the_red_fang") else "normal")
            and data.child("slrdungeons_dungeon").text(32) == "kobold_fortress"
            and data.child("slr_procedural_mob_rank").text(8) == "D",
            "Original pinned dungeon join scaling and native role provenance are missing")
    return entity


def position(node: Node):
    node.kind(9)
    require(type(node.value) is list and len(node.value) == 3, "Invalid native physical position")
    return tuple(native_double(Node(value, node.types, (*node.path, str(i))), -30_000_001)
                 for i, value in enumerate(node.value))


def block(node: Node):
    node.kind(11)
    require(type(node.value) is tuple and len(node.value) == 3
            and all(type(value) is int and abs(value) <= 30_000_000 for value in node.value),
            "Original block position must retain its three-int native array")
    return node.value


def bounds(node: Node):
    node.keys({"Min", "Max"})
    low, high = block(node.child("Min")), block(node.child("Max"))
    require(all(a <= b for a, b in zip(low, high)), "Original bounds are inverted")
    return low, high


def inside(point, room):
    return all(a <= p < b + 1 for p, a, b in zip(point, room[0], room[1]))


def identities(node: Node, limit: int):
    rows = node.rows(limit)
    result = []
    for row in rows:
        row.keys({"Id"}); value = row.child("Id").identity()
        require(value not in result, "Duplicated native owner identity")
        result.append(value)
    return frozenset(result)


def policy(node: Node, seed: int):
    node.keys({"schema", "world_seed", "revision", "enabled"})
    require(node.child("schema").number(3) == 1 and node.child("world_seed").number(4, -(1 << 63)) == seed,
            "Foreign or unsupported native suppression policy")
    return {"revision": node.child("revision").number(low=1), "enabled": node.child("enabled").number(1, 0, 1) == 1}


def room(node: Node):
    node.keys({"RoomId", "Structure", "Rotation", "Bounds"})
    require(node.child("RoomId").text(160) and node.child("Structure").text(160) == STRUCTURE
            and node.child("Rotation").text(32) == "NONE", "Different original room identity or rotation")
    value = bounds(node.child("Bounds"))
    require(tuple(b - a + 1 for a, b in zip(*value)) == (21, 8, 23)
            and -2048 <= value[0][1] <= value[1][1] <= 2047, "Changed authored original room geometry")
    return value


def encounter(node: Node, original_room):
    required = {"Key", "Pool", "Boss", "LevelOverride", "MinSpawnLevel", "MaxSpawnLevel", "SequenceKey",
                "SequenceOrder", "DelayTicks", "Activated", "Completed", "TriggerBounds", "Markers", "TrackedMobs"}
    node.keys(required, {"ScheduledGameTime"})
    boss = node.child("Boss").number(1, 0, 1) == 1
    expected_pool = "slrdungeons:kobold_fortress_boss" if boss else "slrdungeons:kobold_fortress_normal"
    require(node.child("Pool").text(160) == expected_pool and node.child("LevelOverride").number(1, 0, 1) == 0,
            "Original encounter reward pool or level rule changed")
    node.child("MinSpawnLevel").number(3, 1, 1_000_000)
    node.child("MaxSpawnLevel").number(3, 1, 1_000_000)
    order = node.child("SequenceOrder").number(3, 0, 1)
    require(order == int(boss) and node.child("DelayTicks").number(3, 0, 1200) == (20 if boss else 0),
            "Original two-wave sequence or delay changed")
    key, sequence = node.child("Key").text(160), node.child("SequenceKey").text(160)
    require(key and sequence, "Missing original encounter identity")
    activated, completed = node.child("Activated").number(1, 0, 1) == 1, node.child("Completed").number(1, 0, 1) == 1
    require(not completed or activated, "Unactivated original wave cannot be completed")
    markers = node.child("Markers").rows(3)
    require(len(markers) == (1 if boss else 2), "Changed original bounded spawn marker count")
    seen = set()
    for marker in markers:
        marker.keys({"Id", "Role", "Position"})
        identity = marker.child("Id").text(160); point = block(marker.child("Position"))
        require(identity and identity not in seen and inside(point, original_room), "Duplicated or escaped native encounter marker")
        seen.add(identity)
        require(marker.child("Role").text(160) == ("boss" if boss else "normal"), "Unsupported original spawn role")
    tracked = identities(node.child("TrackedMobs"), 3)
    require(len(tracked) <= len(markers) and (not completed or not tracked), "Native completed wave retained a live victim")
    return {"key": key, "sequence": sequence, "order": order, "boss": boss, "activated": activated,
            "completed": completed, "tracked": tracked, "markers": seen}


def instance(node: Node):
    required = {"Id", "DungeonId", "Dimension", "Seed", "EffectiveLevel", "CreatedGameTime", "Completed",
                "ReturnPortalDeferred", "ReturnPortalSuppressed", "Participants", "PlayerStart", "Exit",
                "Rooms", "Connections", "OccupiedVolumes", "Encounters"}
    node.keys(required)
    require(node.child("DungeonId").text(160) == DUNGEON and node.child("Dimension").text(160) == DIMENSION
            and node.child("EffectiveLevel").number(3) == 22, "Wrong original native suppression Instance")
    rooms = node.child("Rooms").rows(1); require(len(rooms) == 1, "Ashglass must retain one original room")
    area = room(rooms[0]); origin = area[0]
    require(block(node.child("PlayerStart")) == tuple(a + b for a, b in zip(origin, (10, 1, 3)))
            and block(node.child("Exit")) == tuple(a + b for a, b in zip(origin, (10, 1, 2))),
            "Original entry/return marker no longer belongs to authored geometry")
    require(node.child("ReturnPortalDeferred").number(1, 0, 1) == 1
            and node.child("ReturnPortalSuppressed").number(1, 0, 1) == 0,
            "Original combat entry must retain its deferred, unsuppressed native completion return")
    occupied = node.child("OccupiedVolumes").rows(1)
    shell = (tuple(value - 1 for value in area[0]), tuple(value + 1 for value in area[1]))
    require(len(occupied) == 1 and bounds(occupied[0]) == shell,
            "Original generator's one-block external shell no longer matches its native occupied volume")
    require(not node.child("Connections").rows(1), "Single-room Ashglass acquired a different layout")
    encounters = [encounter(value, area) for value in node.child("Encounters").rows(2)]
    require(len(encounters) == 2 and {value["order"] for value in encounters} == {0, 1}
            and len({value["key"] for value in encounters}) == 2 and len({value["sequence"] for value in encounters}) == 1,
            "Original bounded encounter sequence is missing or duplicated")
    completed = node.child("Completed").number(1, 0, 1) == 1
    require(not completed or all(value["completed"] for value in encounters), "Original instance completed before both actual waves")
    return {"id": node.child("Id").identity(), "seed": node.child("Seed").number(4, -(1 << 63)),
            "created": node.child("CreatedGameTime").number(), "completed": completed, "room": area, "shell": shell,
            "participants": identities(node.child("Participants"), 64), "encounters": encounters, "node": node}


def player(node: Node, actor: str):
    require(node.child("UUID").identity() == actor, "Original player file belongs to another identity")
    state = node.child("neoforge:attachments", 10).child("sololeveling:player_variables", 10)
    values = {key: native_double(state.child(key)) for key in ("MP", "golds", "Xp", "Level")}
    require(values["golds"].is_integer() and values["Level"].is_integer() and values["Level"] >= 6, "Invalid original scalar owner")
    values["dungeoning"] = state.child("dungeoning").number(1, 0, 1) == 1
    values["boss"] = state.child("BossKilled").number(1, 0, 1) == 1
    # Exact original HunterSkills.normalise: comma list, trim, then leading-dot trim.
    learned = set()
    for value in state.child("Plist").text(65_536).split(","):
        value = value.strip()
        while value.startswith("."): value = value[1:].strip()
        if value: learned.add(value)
    require({"Hunter Cinder Lance", "Flame Weaving", "Static Needle"} <= learned, "Native learned prerequisites disappeared")
    persisted = node.child("NeoForgeData", 10).child("PlayerPersisted", 10)
    for _, key, _ in NATIVE_RUNESTONES.values():
        require(persisted.child(key).number(1, 0, 1) == 1,
                "Original cross-specialization learning lacks its native runestone provenance")
    selected = node.child("SelectedItemSlot").number(3, 0, 8)
    held = [row for row in node.child("Inventory").rows(100) if row.child("Slot").number(1, -128, 127) == selected]
    require(len(held) == 1 and held[0].child("id").text(160) == "minecraft:netherite_sword"
            and held[0].child("count").number(3, 1, 1) == 1, "Original equipped weapon identity changed")
    require(all(row.child("id").text(160) not in NATIVE_RUNESTONES for row in node.child("Inventory").rows(100)),
            "A disclosed consumed native runestone remains in the saved inventory")
    values.update(position=position(node.child("Pos")), dimension=node.child("Dimension").text(160), learned=learned,
                  data=node.child("NeoForgeData", 10))
    return values


def read_phase(directory: Path, row: dict, report: dict):
    phase = row.get("phase"); require(phase in PHASES[report["case"]], "Unknown native snapshot phase")
    files = row.get("files"); require(type(files) is dict and 2 <= len(files) <= 7, "Unbounded original phase file inventory")
    actor = identifier(report["actor"]); player_path = f"playerdata/{actor}.dat"
    allowed = {"level.dat", INSTANCES, POLICY, player_path, "gate.nbt", "npc-body.nbt", "npc-profile.nbt"}
    require({"level.dat", player_path} <= files.keys() <= allowed, "Missing or foreign original file")
    decoded = {}
    for relative, expected in files.items():
        path = safe_file(directory / phase, relative)
        require(digest(path) == sha(expected), "Original snapshot SHA-256 mismatch")
        decoded[relative] = decode_nbt(bounded(path, 16 * 1024 * 1024))
    world = decoded["level.dat"].child("Data", 10)
    rules = native_rules(world)
    now = world.child("Time").number()
    require(now == integer(row.get("tick")), "Observed native tick differs from the original level file")
    seed = world.child("WorldGenSettings", 10).child("seed").number(4, -(1 << 63))
    require(seed == integer(report["world_seed"], -(1 << 63)), "Different original world seed")
    roster, matching = set(), None
    if INSTANCES in decoded:
        owner = decoded[INSTANCES].child("data", 10)
        owner.keys({"SchemaVersion", "Instances"})
        require(owner.child("SchemaVersion").number(3) == 5, "Different native Instance schema")
        for record in owner.child("Instances").rows(256):
            identity = record.child("Id").identity(); require(identity not in roster, "Duplicated native Instance ID")
            roster.add(identity)
            if identity == report.get("instance"): matching = instance(record)
    person = player(decoded[player_path], actor)
    require(person["dimension"] == row.get("actual_dimension") and person["MP"] == real(row.get("mana"))
            and person["golds"] == real(row.get("gold")) and person["Xp"] == real(row.get("xp"))
            and person["Level"] == real(row.get("level")) and row.get("instance_present") is (matching is not None),
            "Original player/instance owner differs from the native observation")
    adopted = policy(decoded[POLICY].child("data"), seed) if POLICY in decoded else None
    gate = None
    if "gate.nbt" in decoded:
        body = decoded["gate.nbt"]
        require(body.child("UUID").identity() == report["gate"], "Original entrance body identity changed")
        gate = body.child("NeoForgeData", 10)
        require(gate.child("slr_datapack_gate_dungeon").text(160) == DUNGEON, "Actual manual binding points at another dungeon")
        if matching is not None:
            require(gate.child("slr_datapack_gate_instance").text(36) == matching["id"]
                    and optional_flag(gate, "slr_datapack_gate_generated"), "Native entrance lost its exact generated Instance binding")
    return {"now": now, "roster": roster, "instance": matching, "player": person, "policy": adopted, "files": decoded, "gate": gate, "rules": rules}


def verify_paid(row: dict, actor: str):
    require(type(row) is dict and row.get("actor") == actor and row.get("ability") == "fire_1", "Foreign native cast receipt")
    identifier(row.get("event")); identifier(row.get("session")); identifier(row.get("body"))
    paid = integer(row.get("paid"), 1, (1 << 31) - 1)
    require(real(row.get("mana_before")) - real(row.get("mana_after")) == paid
            and integer(row.get("cooldown"), 1, 1200) > 0 and integer(row.get("tick")) >= 0,
            "Original Fire payment/cooldown conservation failed")


def verify_runestone_prerequisites(rows, first_snapshot_tick: int):
    """Pinned original item-use consumption and persisted provenance precede ordinary initialization."""
    require(type(rows) is list and len(rows) == 2, "Missing original native consumable prerequisites")
    seen = set()
    for row in rows:
        require(type(row) is dict and row.get("item") in NATIVE_RUNESTONES and row["item"] not in seen,
                "Foreign or duplicated native runestone prerequisite")
        seen.add(row["item"])
        skill, key, item_class = NATIVE_RUNESTONES[row["item"]]
        require(row.get("skill") == skill and row.get("provenance_key") == key
                and row.get("native_item_class") == item_class and row.get("hand") == "OFF_HAND"
                and row.get("native_use_result") == "CONSUME" and row.get("fixture_item_endowment") is True
                and row.get("creative") is False and row.get("offhand_empty") is True
                and row.get("learned_after") is True and row.get("native_provenance") is True,
                "Native item use or its disclosed prerequisite provenance is missing")
        require(integer(row.get("count_before"), 1, 1) == 1 and integer(row.get("count_after"), 0, 0) == 0
                and integer(row.get("remaining_item_count"), 0, 0) == 0
                and integer(row.get("tick"), 0, first_snapshot_tick) <= first_snapshot_tick - 80,
                "Native runestone was not consumed before the real initialization interval")


def verify_case(directory: Path):
    report_path = safe_file(directory, "result.json"); report = exact_json(bounded(report_path, 1024 * 1024))
    kind = report.get("case"); require(kind in PHASES and report.get("schema") == 1 and report.get("native_assertions_passed") is True,
            "Original native Ashglass case did not complete")
    actor, gate = identifier(report.get("actor")), identifier(report.get("gate"))
    require(report.get("dungeon") == DUNGEON and report.get("destination") == DIMENSION and actor != gate,
            "Wrong native authored Gate identity")
    initial = report.get("initial_instances"); require(type(initial) is list and len(initial) <= 256, "Missing original preexisting instance inventory")
    original_count = len(initial); initial = {identifier(value) for value in initial}
    require(len(initial) == original_count, "Duplicate original preexisting native ID")
    phase_rows = report.get("phases"); require(type(phase_rows) is list and tuple(row.get("phase") for row in phase_rows) == PHASES[kind],
            "Incomplete or duplicate original phase sequence")
    states = {row["phase"]: read_phase(directory, row, report) for row in phase_rows}
    before = states["before-adoption"]
    verify_runestone_prerequisites(report.get("runestone_prerequisites"), before["now"])
    require(before["policy"] is None and before["roster"] == initial and before["instance"] is None
            and before["player"]["dimension"] == "minecraft:overworld" and not before["player"]["dungeoning"],
            "Unadopted inspection created an owner or dungeon arrival")
    require(all(a["now"] <= b["now"] for a, b in zip(list(states.values()), list(states.values())[1:])), "Native time regressed")
    require(integer(report.get("elapsed_native_ticks"), 80, 16_000) > 0 and report.get("entry_action") == "solo" and report.get("entry_fee") == 0,
            "Controlled qualified character did not use the actual free native admission")
    controls = report.get("controls"); payments = report.get("payments"); victims = report.get("victims")
    require(type(controls) is list and len(controls) <= 16 and type(payments) is list and type(victims) is list, "Unbounded native observations")
    for row in controls:
        require(type(row) is dict, "Malformed native control")
        if row.get("mode") == "player-cast-refusal":
            require(real(row.get("mana_before")) == real(row.get("mana_after")) and row.get("receipts") == 0
                    and integer(row.get("cooldown_before"), 0, 100) == integer(row.get("cooldown_after"), 0, 100),
                    "Suppressed native input consumed a resource or receipt")
    if kind == "boundary":
        require(not victims and not payments and report.get("attacks") == 0 and "instance" not in report
                and report.get("complete_native_return") is False, "Refused admission fabricated native play")
        refusals = [row for row in controls if row.get("mode") == "entry-refusal"]
        owner_refusals = [row for row in controls if row.get("mode") == "owner-command-refusal"]
        require(len(owner_refusals) == 1 and identifier(owner_refusals[0].get("actor")) != actor
                and owner_refusals[0].get("canonical") is True and owner_refusals[0].get("branch_allowed") is False
                and owner_refusals[0].get("native_hidden_branch_denial") is True and owner_refusals[0].get("cursor") == 12
                and "returned" not in owner_refusals[0], "The distinct canonical visitor did not receive the actual hidden-branch command denial")
        require(len(refusals) == 5 and {row.get("reason") for row in refusals} == {"absent", "foreign-world", "unknown-policy", "unreadable-file", "paused"},
                "Missing actual default/foreign/unknown/unreadable/paused admission control")
        for row in refusals:
            require(real(row.get("gold_before")) == real(row.get("gold_after")) == before["player"]["golds"]
                    and row.get("instances_before") == row.get("instances_after") == len(initial), "Rejected native entry changed payment or instance owner")
        for name, expected_schema in (("foreign", 1), ("unknown", 2)):
            path = safe_file(directory, name + "-policy-control.nbt")
            require(digest(path) == sha(report.get(name + "_policy_sha256")), "Changed original policy control bytes")
            raw = decode_nbt(bounded(path, 1024))
            require(raw.child("schema").number(3) == expected_schema
                    and raw.child("world_seed").number(4, -(1 << 63)) == (report["world_seed"] ^ 1)
                    and raw.child("enabled").number(1) == 1, "Invalid foreign/future native policy prerequisite")
            if name == "unknown": require(raw.child("future").text(16) == "retain", "Unknown optional bytes disappeared")
        path = safe_file(directory, "unreadable-policy-control.bin")
        require(digest(path) == sha(report.get("unreadable_policy_sha256")) and bounded(path, 16) == bytes((1, 2, 3, 4)), "Unrecognized original policy file was replaced")
        for phase, state in states.items():
            require(state["roster"] == initial and state["instance"] is None and state["player"]["dimension"] == "minecraft:overworld"
                    and state["player"]["golds"] == before["player"]["golds"]
                    and (state["player"]["Xp"], state["player"]["Level"]) == (before["player"]["Xp"], before["player"]["Level"]),
                    "Delayed native denial generated an instance, fee or reward")
        require(states["before-delayed-pause"]["policy"] == {"revision": 3, "enabled": True}
                and states["paused-during-native-queue"]["policy"] == states["delayed-native-refusal"]["policy"] == {"revision": 4, "enabled": False}
                and not states["delayed-native-refusal"]["player"]["dungeoning"], "Wrong native queued pause/reset lifecycle")
        queued, denied = states["paused-during-native-queue"], states["delayed-native-refusal"]
        require(queued["gate"] is not None and optional_flag(queued["gate"], "slr_datapack_gate_generating")
                and queued["player"]["data"].child("hs_active_gate").identity() == gate
                and denied["gate"] is not None and not optional_flag(denied["gate"], "slr_datapack_gate_generating")
                and not optional_flag(denied["gate"], "slr_datapack_gate_generated")
                and "hs_active_gate" not in denied["player"]["data"].value,
                "The actual queued native session did not reset after the prospective denial")
    else:
        identity = identifier(report.get("instance")); require(identity not in initial, "New Gate reused another native instance")
        require(states["adopted"]["policy"] == {"revision": 1, "enabled": True}, "Explicit first adoption is missing")
        entry = states["entered"]["instance"]; require(entry is not None and not entry["completed"] and entry["participants"] == {actor}, "Missing real original arrival")
        require(states["suppressed"]["files"][INSTANCES].value == states["reopened"]["files"][INSTANCES].value,
                "Actual file-factory reopen changed the original instance owner")
        for phase in ("entered", "suppressed", "reopened", "completed-still-inside" if kind == "clear" else "paused-in-room"):
            state = states[phase]; native = state["instance"]; person = state["player"]
            require(native is not None and native["id"] == identity and native["room"] == entry["room"]
                    and native["seed"] == entry["seed"] and native["created"] == entry["created"]
                    and native["participants"] == {actor} and state["roster"] == initial | {identity}
                    and person["dimension"] == DIMENSION and person["dungeoning"] and inside(person["position"], entry["room"])
                    and person["data"].child("slr_dungeon_instance").text(36) == identity
                    and person["data"].child("hs_active_gate").identity() == gate and state["gate"] is not None,
                    "Suppression was not bound to the actual current native room/participant")
        require(states["entered"]["player"]["golds"] == states["adopted"]["player"]["golds"] == before["player"]["golds"],
                "Real free native entry was replaced with an invented debit")
        require(states["entered"]["player"]["MP"] == states["suppressed"]["player"]["MP"] == states["reopened"]["player"]["MP"],
                "Suppressed casts or immediate reopen changed native mana")
        refused = [row for row in controls if row.get("mode") == "player-cast-refusal"]
        require(len(refused) == 2, "Missing initial and completed/paused room refusal")
        returned = states["returned" if kind == "clear" else "escaped"]
        require(returned["player"]["dimension"] == "minecraft:overworld" and not returned["player"]["dungeoning"]
                and "hs_active_gate" not in returned["player"]["data"].value
                and returned["player"]["data"].value.get("slr_dungeon_instance", "") == "", "Original native return did not clear its actual player session")
        require(returned["player"]["learned"] == before["player"]["learned"] == states["fresh-fire-restored"]["player"]["learned"],
                "Room return changed permanent native learning")
        if kind == "clear":
            completed = states["completed-still-inside"]
            require(completed["instance"]["completed"] and all(row["completed"] for row in completed["instance"]["encounters"])
                    and (completed["player"]["Xp"] > before["player"]["Xp"] or completed["player"]["Level"] > before["player"]["Level"])
                    and returned["instance"] is None and returned["roster"] == initial
                    and report.get("complete_native_return") is True and integer(report.get("attacks"), 3, 1000) >= 3,
                    "Actual native clear, original XP and completed-empty cleanup are not established")
            identifier(report.get("return_portal")); require(len(victims) == 3, "Exactly two native guards and one native boss must die")
            ids, bosses = set(), 0
            for victim in victims:
                native_id = identifier(victim.get("id")); require(native_id not in ids, "Duplicate native death witness"); ids.add(native_id)
                require(victim.get("file") == f"body-{native_id}.nbt" and victim.get("native_activation") is True
                        and victim.get("uncancelled_death") is True and real(victim.get("damage"), 1e-30) > 0, "Missing original activation/positive wound/death")
                path = safe_file(directory, victim["file"]); require(digest(path) == sha(victim.get("sha256")), "Changed original live native victim")
                body = decode_nbt(bounded(path, 1024 * 1024))
                entity = native_victim(body, native_id, identity, gate, completed["rules"])
                bosses += entity == "slrdungeons:kargan_the_red_fang"
            require(bosses == 1 and len(payments) == 1, "Missing actual boss or extra Fire payment during suppression")
        else:
            require(not victims and report.get("attacks") == 0 and report.get("complete_native_return") is False
                    and returned["instance"] is not None and not returned["instance"]["completed"]
                    and not returned["instance"]["participants"] and len(payments) == 2,
                    "Original emergency escape fabricated completion, pruning, damage or a refund")
            for state in states.values():
                require(state["player"]["Xp"] == before["player"]["Xp"] and state["player"]["Level"] == before["player"]["Level"], "Escape granted original XP")
            require(all(states[p]["policy"] == {"revision": 2, "enabled": False} for p in PHASES[kind][5:]),
                    "Policy pause retroactively removed or reenabled the existing room")
            latches = [row for row in controls if row.get("mode") == "retained-source-denial"]
            require(len(latches) == 1 and latches[0].get("same_session") is True and latches[0].get("root_revived") is False
                    and latches[0].get("copy_revived") is False and latches[0].get("source") == payments[0].get("body")
                    and latches[0].get("session") == payments[0].get("session"), "Retained paid source was revived or tested in a different session")
            native_before, native_after = states["npc-suppressed"], states["npc-restored"]
            bp, ap = native_before["files"]["npc-profile.nbt"], native_after["files"]["npc-profile.nbt"]
            bb, ab = native_before["files"]["npc-body.nbt"], native_after["files"]["npc-body.nbt"]
            roof_modes = {"native-roof-prerequisite", "native-roof-restored", "native-roof-mage", "native-roof-target"}
            roof_rows = [row for row in controls if row.get("mode") in roof_modes]
            require(len(roof_rows) == 4 and {row["mode"] for row in roof_rows} == roof_modes,
                    "Missing exact native external-shell placement observations")
            roof_bodies = {row["mode"]: identifier(row.get("body")) for row in roof_rows}
            require(roof_bodies["native-roof-prerequisite"] == roof_bodies["native-roof-restored"] == actor
                    and roof_bodies["native-roof-mage"] == bb.child("UUID").identity()
                    and roof_bodies["native-roof-target"] not in {actor, bb.child("UUID").identity()},
                    "Native roof prerequisite changed the observed actor or original NPC body")
            for row in roof_rows:
                require(integer(row.get("room_max_y"), -2048, 2047) == entry["room"][1][1]
                        and integer(row.get("shell_max_y"), -2047, 2048) == entry["shell"][1][1]
                        and real(row.get("feet_y"), -2046, 2049) == entry["shell"][1][1] + 1
                        and row.get("collision_free") is True and row.get("native_bedrock_support") is True
                        and row.get("feet_block") == row.get("head_block") == "minecraft:air" and row.get("occupancy") == "",
                        "Native roof observation is inside the original shell or lacks actual collision-free support")
            require(bp.child("hunterId").identity() == ap.child("hunterId").identity()
                    and bp.child("presenceEntityId").identity() == ap.child("presenceEntityId").identity() == bb.child("UUID").identity() == ab.child("UUID").identity()
                    and bp.child("combatSkillsUsed").number() == 0 < ap.child("combatSkillsUsed").number()
                    and bp.child("combatFatigue").number(3) == 0 < ap.child("combatFatigue").number(3, 0, 100)
                    and inside(position(bb.child("Pos")), entry["room"]) and not inside(position(ab.child("Pos")), entry["room"])
                    and position(ab.child("Pos"))[1] == native_after["player"]["position"][1] == entry["shell"][1][1] + 1
                    and ab.child("NeoForgeData", 10).child("hs_ai_last_skill").text(160) in FIRE,
                    "Actual same native NPC did not preserve denied costs and then pay its original tactical owner outside the room")
        require(payments[-1].get("phase") == "after-native-return", "Fresh restored payment did not follow original return")
        require(len({row.get("event") for row in payments}) == len(payments), "Reused native paid cast receipt")
        for paid in payments: verify_paid(paid, actor)
        require(states["fresh-fire-restored"]["player"]["MP"] == payments[-1]["mana_after"], "Final original MP file differs from actual restored payment")
    return {"case": kind, "phases": len(states), "original_files": sum(len(state["files"]) for state in states.values()),
            "native_kills": len(victims), "native_paid_fire_casts": len(payments), "result_sha256": digest(report_path),
            "cold_restart_claimed": False, "universal_spell_or_sustained_effect_suppression_claimed": False}


def verify_xml(path: Path):
    root = ET.fromstring(bounded(path, 16 * 1024 * 1024)); found = set()
    for test in root.iter("testcase"):
        name = test.attrib.get("name", "").lower().removeprefix("huntersgates:")
        if name not in NATIVE_CASES: continue
        require(name not in found and not list(test), "Duplicated, failed or skipped native suppression case")
        found.add(name)
    require(found == NATIVE_CASES, "Missing original native suppression cases")
    return digest(path)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, required=True); parser.add_argument("--native-xml", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True); args = parser.parse_args()
    result = {"schema": 1, "status": "passed", "native_xml_sha256": verify_xml(args.native_xml),
              "scope": "prospective authored Fire/Storm room admission, original combat rewards, native return/escape and file-factory reopen",
              "source_binding": "The enclosing native runner must independently bind frozen source/classes and pinned providers.",
              "cases": [verify_case(args.evidence / name) for name in PHASES]}
    args.output.write_text(json.dumps(result, indent=2) + "\n"); print(json.dumps(result))


if __name__ == "__main__": main()
