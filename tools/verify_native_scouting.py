#!/usr/bin/env python3
"""Read original native work, XP and entity files for local Gate surveys.

The component has controlled original actor/office/portal prerequisites and
explicit calls to the original nextSimulationCycle. It proves neither elapsed
daily scheduling nor autonomous regional discovery nor a JVM restart.
"""
from __future__ import annotations

import argparse
import copy
import hashlib
import json
from pathlib import Path
import re
import uuid

from verify_local_logistics_growth import live_region, live_region_entities, strict_json
from verify_npc_mining_restart import SERVICES, integer, native_id, nbt, reported_id, safe_file, unique
from verify_offline_calendar_restart import bounded, digest, require, sha

RULE = "native-gate-survey-v1"
FIELDS = ("hunter", "body", "gate", "cycle", "previous_work_cycle", "work_days_before",
          "work_days_after", "observed_tick", "policy_revision", "country", "threat")
LONGS = {"cycle", "previous_work_cycle", "observed_tick", "policy_revision"}
INTS = {"work_days_before", "work_days_after", "country", "threat"}
PHASES = ("baseline", "inspected-a", "same-cycle-replay", "revisited-a", "inspected-b",
          "revisited-a-again", "paused-c", "resumed-c", "inspected-d", "file-reopened",
          "replayed-after-reopen", "revoked-office")
WORK = {"inspected-a": 0, "revisited-a": 0, "inspected-b": 1, "revisited-a-again": 0,
        "paused-c": 2, "resumed-c": 2, "inspected-d": 3, "replayed-after-reopen": 3}


def identity(value: object) -> str:
    require(type(value) is str and len(value) == 36, "Malformed survey UUID width")
    require(str(uuid.UUID(value)) == value, "Noncanonical survey UUID")
    return value


def event(receipt: dict) -> str:
    text = "huntersgates:" + RULE + ":" + ":".join(str(receipt[key]) for key in FIELDS)
    return str(uuid.UUID(bytes=hashlib.md5(text.encode()).digest(), version=3))


def validate_surveys(value: dict, kinds: dict | None = None, path: tuple = ()) -> None:
    require(type(value) is dict and set(value) == {"schema", "rule", "hunter", "gates", "latest"},
            "Unknown or missing original survey fields")
    require(type(value["schema"]) is int and value["schema"] == 1 and value["rule"] == RULE,
            "Unreviewed original survey schema or rule")
    hunter = identity(value["hunter"])
    gates = value["gates"]
    require(type(gates) is list and 1 <= len(gates) <= 256, "Invalid bounded Gate identity list")
    require(len({identity(gate) for gate in gates}) == len(gates), "Duplicate retained original Gate")
    receipt = value["latest"]
    require(type(receipt) is dict and set(receipt) == set(FIELDS) | {"event"}, "Malformed original survey receipt")
    for key in ("hunter", "body", "gate", "event"):
        identity(receipt[key])
    require(receipt["hunter"] == hunter and receipt["gate"] in gates,
            "Survey owner or latest Gate disagrees with retained identities")
    integer(receipt["cycle"])
    integer(receipt["previous_work_cycle"], -1)
    require(receipt["previous_work_cycle"] < receipt["cycle"], "Survey did not follow an available original work cycle")
    integer(receipt["work_days_before"], 0, 2**31 - 1)
    integer(receipt["work_days_after"], 1, 2**31 - 1)
    require(receipt["work_days_after"] == min(2**31 - 1, receipt["work_days_before"] + 1)
            and len(gates) <= receipt["work_days_after"], "Original work completion does not support these surveys")
    integer(receipt["observed_tick"])
    integer(receipt["policy_revision"], 1)
    integer(receipt["country"], 0, 31)
    integer(receipt["threat"], 1, 9)
    require(receipt["event"] == event(receipt), "Original survey event identity differs")
    if kinds is not None:
        for key, kind in {"schema": 3, "rule": 8, "hunter": 8, "gates": 9, "latest": 10}.items():
            require(kinds.get(path + (key,)) == kind, "Wrong original survey NBT type")
        for index in range(len(gates)):
            require(kinds.get(path + ("gates", str(index))) == 8, "Wrong retained Gate NBT type")
        for key in receipt:
            kind = 4 if key in LONGS else 3 if key in INTS else 8
            require(kinds.get(path + ("latest", key)) == kind, "Wrong original survey receipt NBT type")


def progress(value: dict) -> tuple[int, int, int]:
    require(type(value) is dict and type(value.get("schema")) is int and 1 <= value["schema"] <= 5
            and value.get("curve") == "native-quadratic-continuation-v1", "Unreviewed native progression owner")
    def decimal(key: str) -> int:
        text = value.get(key)
        require(type(text) is str and re.fullmatch(r"0|[1-9][0-9]{0,4095}", text, re.ASCII),
                "Noncanonical bounded native progression decimal")
        return int(text)
    level, xp = decimal("level"), decimal("xp")
    fraction = integer(value.get("fractional_xp"), 0, 999)
    require(level >= 1 and xp < 100 + 35 * level + 2 * level * level, "Unnormalized original native progression")
    return level, xp, fraction


def award(before: dict, learn: bool) -> tuple[int, int, int]:
    level, xp, fraction = progress(before)
    efficiency = integer(before.get("efficiency_permille"), 1, 10_000)
    if learn:
        whole, fraction = divmod(4 * efficiency + fraction, 1000)
        xp += whole
        while xp >= 100 + 35 * level + 2 * level * level:
            xp -= 100 + 35 * level + 2 * level * level
            level += 1
    return level, xp, fraction


def policy(value: dict, kinds: dict) -> None:
    required = {"schema", "revision", "npc_growth", "monster_growth", "factions", "supernatural_combat",
                "npc_partial_authority", "npc_complete_authority", "npc_scouting"}
    optional = {"npc_systems", "npc_talents", "npc_divine_evolution", "player_physical", "npc_logistics"}
    require(type(value) is dict and required <= set(value) <= required | optional,
            "Unknown or missing adopted survey policy fields")
    require(type(value["schema"]) is int and value["schema"] == 8 and value["npc_growth"] == 1,
            "The adopted original survey/growth policy is unavailable")
    integer(value["revision"], 1)
    for key in value:
        if key not in {"schema", "revision"}:
            integer(value[key], 0, 1)
        require(kinds.get(("data", key)) == (3 if key == "schema" else 4 if key == "revision" else 1),
                "Wrong original survey policy NBT type")


def read_phase(directory: Path, report: dict, name: str) -> dict:
    row = report["phases"][name]
    require(type(row) is dict and set(row) == {"game_time", "cycle", "native_files"}, "Malformed native phase observation")
    files = row["native_files"]
    required = {"level.dat", "data/hunter_society.dat", "data/huntersgates_evolution_policy.dat"}
    require(type(files) is dict and required < set(files) and len(files) <= 21, "Missing or excessive native file owners")
    for relative, expected in files.items():
        sha(expected)
        require(digest(safe_file(directory / name, relative)) == expected, "Original native file hash differs: " + relative)
    root = directory / name
    world = nbt(safe_file(root, "level.dat"))[0]["Data"]
    require(world["Time"] == integer(row["game_time"]), "Original saved time differs from observed work time")
    society, kinds = nbt(safe_file(root, "data/hunter_society.dat")); society = society["data"]
    require(society["simulationCycle"] == integer(row["cycle"]), "Original native work cycle differs")
    options, option_kinds = nbt(safe_file(root, "data/huntersgates_evolution_policy.dat")); options = options["data"]
    policy(options, option_kinds)
    person = unique(society["hunters"], "hunterId", report["hunter"])
    require(person["status"] == "ACTIVE" and person["presenceAnchored"] == 1
            and person["presenceAmbient"] == 0 and native_id(person["presenceEntityId"]) == report["body"],
            "Original native profile or current body identity changed")
    for key in ("trainingSessions", "raids", "wins"):
        require(person[key] == 0, "Survey qualification fabricated a training or raid outcome")
    domains = {}
    for key in ("life", "civic"):
        raw = society[SERVICES][key]
        require(type(raw) is bytes and len(raw) <= 32 * 1024 * 1024, "Missing bounded original service bytes")
        domains[key] = strict_json(raw)
    workers = [p for p in domains["life"]["people"] if p.get("id") == report["hunter"]]
    registrations = [p for p in domains["civic"]["people"] if p.get("id") == report["hunter"]]
    require(len(workers) == len(registrations) == 1, "Missing or duplicated original worker/registration")
    worker, registration = workers[0], registrations[0]
    require(worker["career"] == "ASSOCIATION" and worker["active"] and not worker["dead"]
            and not registration["player"] and not registration["concealed"]
            and registration["status"] == "ACTIVE" and registration["country"] == 0,
            "Original native office identity is not an active local inspector")
    offices = [o for o in domains["civic"]["offices"] if report["hunter"] in o["staff"]]
    require(not offices if name == "revoked-office" else len(offices) == 1
            and offices[0]["department"] == "GATES" and offices[0]["country"] == 0,
            "Actual original office assignment differs from the observation")
    require(domains["civic"]["news"] == [], "Private surveys invented public news")
    entities = []
    entity_files = [f for f in files if f.startswith("entities/")]
    require(set(files) == required | set(entity_files) | {f.replace("entities/", "region/", 1) for f in entity_files},
            "Unexpected file or missing physical terrain owner")
    for relative in entity_files:
        match = re.fullmatch(r"entities/r\.(-?[0-9]+)\.(-?[0-9]+)\.mca", relative)
        require(match is not None, "Malformed original region filename")
        x, z = map(int, match.groups())
        live_region(bounded(safe_file(root, relative.replace("entities/", "region/", 1)), 64 * 1024 * 1024), x, z)
        entities.extend(live_region_entities(bounded(safe_file(root, relative), 64 * 1024 * 1024), x, z))
    body = [e for e in entities if native_id(e["UUID"]) == report["body"]]
    require(len(body) == 1 and body[0]["id"] == "sololeveling:hunter" and body[0]["Health"] > 0
            and body[0].get("NeoForgeData", {}).get("hs_profile_id") == report["hunter"]
            and body[0]["NeoForgeData"].get("hs_managed_presence") == 1,
            "Original saved physical body does not own this inspector")
    gates = []
    for gate_id in report["gates"]:
        found = [e for e in entities if native_id(e["UUID"]) == gate_id]
        require(len(found) == 1, "Missing original portal factory identity")
        fixture_gate_threat(found[0])
        gates.append(found[0])
    growth = person["huntersgates_growth"]; evolution = growth["evolution"]
    level, xp, _ = progress(evolution)
    require(person["level"] == level and person["xp"] == xp, "A separate XP owner replaced original native progression")
    if "scouting" in evolution:
        require(evolution["schema"] == 5, "Survey history appeared in an unversioned continuation")
        path = ("data", "hunters", str(society["hunters"].index(person)), "huntersgates_growth", "evolution", "scouting")
        validate_surveys(evolution["scouting"], kinds, path)
        require(evolution["scouting"]["hunter"] == report["hunter"], "Foreign profile owns the saved source")
    return dict(row=row, profile=person, life=worker, policy=options, growth=growth,
                evolution=evolution, body=body[0], gates=gates)


def fixture_gate_threat(gate: dict) -> int:
    # The pinned GuildGateHelper.gateRank maps this ordinary factory to C (3).
    # Native metadata can override that mapping, so this controlled-fixture
    # reader admits only the original unmodified, empty native portal tags.
    require(gate.get("id") == "sololeveling:portal_1" and gate.get("NeoForgeData") == {},
            "Original C-rank portal factory or native rank metadata changed")
    return 3


def transition(before: dict, after: dict, gate_id: str, enabled: bool) -> None:
    source = after["evolution"]["scouting"]; receipt = source["latest"]
    retained = before["evolution"].get("scouting")
    gates = list(retained["gates"]) if retained else []
    fresh = gate_id not in gates
    if fresh:
        gates.append(gate_id)
    require(source["gates"] == gates and receipt["gate"] == gate_id
            and receipt["body"] == native_id(after["body"]["UUID"])
            and receipt["country"] == 0 and receipt["threat"] == 3,
            "Actual native source disagrees with current physical inspector/Gate")
    require(receipt["cycle"] == after["row"]["cycle"]
            and receipt["previous_work_cycle"] == before["life"]["lastWorkCycle"]
            and receipt["work_days_before"] == before["life"]["workDays"]
            and receipt["work_days_after"] == after["life"]["workDays"]
            and receipt["observed_tick"] == after["row"]["game_time"]
            and receipt["policy_revision"] == after["policy"]["revision"]
            and after["life"]["lastWorkCycle"] == receipt["cycle"],
            "Original professional work, policy and source do not describe one completion")
    if retained:
        old = retained["latest"]
        require(receipt["cycle"] > old["cycle"] and receipt["previous_work_cycle"] >= old["cycle"]
                and receipt["observed_tick"] >= old["observed_tick"]
                and receipt["policy_revision"] >= old["policy_revision"], "Prior original work was replayed")
    gate = next(g for g in after["gates"] if native_id(g["UUID"]) == gate_id)
    require(sum((float(a) - float(b)) ** 2 for a, b in zip(gate["Pos"], after["body"]["Pos"])) <= 16**2,
            "Original saved Gate is outside the actual inspector's local range")
    expected = copy.deepcopy(before["evolution"])
    level, xp, fraction = award(expected, fresh and enabled)
    expected.update(schema=5, level=str(level), xp=str(xp), fractional_xp=fraction, scouting=source)
    require(after["evolution"] == expected, "Survey award changed original XP/fraction or unrelated continuation")
    old_growth = copy.deepcopy(before["growth"]); old_growth["evolution"] = after["evolution"]
    require(after["growth"] == old_growth, "Survey changed unrelated native growth counters")


def verify_case(directory: Path) -> dict:
    report = strict_json(bounded(directory / "result.json", 256 * 1024))
    require(report["schema"] == 1 and report["status"] == "passed"
            and report["kind"] == "original-native-file-snapshots", "Native survey component did not pass")
    for field in ("natural_society_cycle_cadence_qualified", "process_restart_claimed", "first_world_discovery_claimed"):
        require(report[field] is False, "Unsupported native timing/discovery/restart claim")
    identity(report["hunter"]); identity(report["body"])
    require(type(report["gates"]) is list and len(report["gates"]) == len(set(map(identity, report["gates"]))) == 4,
            "Missing four actual distinct controlled portal identities")
    require(list(report["phases"]) == list(PHASES), "Missing or reordered original native snapshots")
    states = {name: read_phase(directory, report, name) for name in PHASES}
    base = states["baseline"]
    require("scouting" not in base["evolution"] and progress(base["evolution"]) == (1, 0, 0)
            and base["life"]["workDays"] == 0 and base["policy"]["npc_scouting"] == 1,
            "Survey baseline contains assigned historical credit")
    before = base
    for name in PHASES[1:]:
        after = states[name]
        expected_enabled = name != "paused-c"
        require(after["policy"]["npc_scouting"] == int(expected_enabled), "Actual native pause/adoption differs")
        require(after["row"]["game_time"] >= before["row"]["game_time"], "Original native time regressed")
        if name in WORK:
            expected_cycle = before["row"]["cycle"] + (0 if name == "inspected-a" else 1)
            require(after["row"]["cycle"] == expected_cycle, "Disclosed native cycle opportunity differs")
            transition(before, after, report["gates"][WORK[name]], expected_enabled)
        else:
            expected_cycle = before["row"]["cycle"] + (1 if name == "revoked-office" else 0)
            require(after["row"]["cycle"] == expected_cycle,
                    "Read/reload/revocation changed the original disclosed cycle boundary")
            require(after["growth"] == before["growth"] and after["life"]["workDays"] == before["life"]["workDays"]
                    and after["life"]["lastWorkCycle"] == before["life"]["lastWorkCycle"],
                    "Read/reload/revocation replay changed original work or growth")
        for current, original in zip(after["gates"], base["gates"]):
            require(current.get("NeoForgeData", {}) == original.get("NeoForgeData", {}),
                    "A survey mutated original Gate permission/custody metadata")
        before = after
    return {"hunter": report["hunter"], "original_phases": len(states), "distinct_gates": 4,
            "completed_work": before["life"]["workDays"], "final_native_progress": progress(before["evolution"]),
            "factory_reload": True, "process_restart_claimed": False, "natural_day_cadence_claimed": False,
            "result_sha256": digest(directory / "result.json")}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("evidence", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    reports = sorted(args.evidence.glob("*/result.json"))
    require(len(reports) == 1, "Expected one complete native local-scouting component")
    result = {"schema": 1, "passed": [verify_case(reports[0].parent)]}
    args.output.write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result))


if __name__ == "__main__":
    main()
