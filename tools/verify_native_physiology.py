#!/usr/bin/env python3
"""Independent original-file proof of prospective condition, not age mortality.

The original NPC ages/power and the supported fast calendar are disclosed setup.
Three actual native intervals, owner policy changes, original power rounding and
factory reload are required. JVM restart, historical aging and immortality are
not inferred. Object-identity/HP event observations are bound by the native case;
saved age, wear, power, clock, resources and body HP are independently decoded.
"""
from __future__ import annotations

import argparse
from fractions import Fraction
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import xml.etree.ElementTree as ET

from verify_local_logistics_growth import live_region, live_region_entities, strict_json
from verify_npc_mining_restart import SERVICES, integer, native_id, nbt, reported_id, safe_file, unique
from verify_offline_calendar_restart import bounded, digest, require, sha

CASE = "nativesocietyphysiologygametests.realelapsedconditionconsumespauseandreopensitsexactoriginalowner"
PHASES = ("adopted", "first-paused", "disabled-elapsed", "resumed", "second-paused", "file-reopened",
          "same-tick-replay", "before-physical", "original-injury")
PHASE_MAP = {"DAYLIGHT": (0, 12000), "SUNSET": (12000, 1000), "NIGHT": (13000, 10000), "SUNRISE": (23000, 1000)}
INTRINSIC = ("hunterId", "rank", "hunterClass", "canonical", "level", "xp", "potential", "awakeningPower",
             "powerCeiling", "equipmentPowerBonus", "trainingSessions", "raids", "wins", "marketGold",
             "combatFatigue", "injuryDaysRemaining", "totalInjuries")
RECORD_KEYS = {"schema", "hunter", "adoption", "civil_adoption", "adopted_years", "observed_years", "wear_years",
               "checkpoint", "adopted_cycle", "observed_cycle", "availability", "continuous"}
LEGACY_GROWTH_KEYS = {"schema", "hunter_id", "awakening", "current", "unlocked", "potential", "registered", "training",
                      "base_awakening_power", "base_power_ceiling", "native_mastery_potential", "training_sessions", "raids", "wins",
                      "last_evaluation_cycle", "sequence", "curve"}


def legacy_growth(native: dict, hunter: str, cycle: int) -> dict | None:
    """Existing bounded native-rank metadata is distinct from optional continued evolution."""
    if "huntersgates_growth" not in native: return None
    value = native["huntersgates_growth"]
    require(type(value) is dict and set(value) == LEGACY_GROWTH_KEYS and type(value["schema"]) is int and value["schema"] == 1
            and value["hunter_id"] == hunter, "Unknown, foreign or continued growth appeared during physiology")
    require(all(value[k] == "X" for k in ("awakening", "current", "unlocked", "potential", "registered")),
            "The original bounded rank baseline differs from the disclosed native awakening")
    for key in ("training", "training_sessions", "raids", "wins", "sequence"): integer(value[key], 0, 0)
    require(integer(value["base_awakening_power"]) == native["awakeningPower"]
            and integer(value["base_power_ceiling"]) == native["powerCeiling"]
            and integer(value["native_mastery_potential"], 1, 100) == native["potential"], "Original legacy power bases changed")
    integer(value["last_evaluation_cycle"], 0, cycle)
    require(value["curve"] == {"id": "native-society-v1", "max_award": 100000,
            "thresholds": {"E": 80, "D": 160, "C": 320, "B": 640, "A": 1280, "S": 2560, "SS": 5120, "SSS": 10240, "EX": 20480}},
            "Original bounded growth rules changed during physiology")
    return value


def fraction(row: object) -> Fraction:
    require(type(row) is dict and set(row) == {"numerator", "denominator"}, "Malformed exact physiology fraction")
    values = []
    for key, bits in (("numerator", 512), ("denominator", 320)):
        text = row[key]
        require(type(text) is str and re.fullmatch(r"0|[1-9][0-9]{0,154}", text, re.ASCII), "Noncanonical physiology integer")
        value = int(text)
        require(value.bit_length() <= bits and (key != "denominator" or value > 0), "Physiology fraction width/denominator differs")
        values.append(value)
    require(math.gcd(*values) == 1, "Physiology fraction is not reduced")
    return Fraction(*values)


def solar(position: dict) -> tuple[Fraction, Fraction]:
    require(type(position) is dict and set(position) == {"solar_day", "phase", "numerator", "denominator"}, "Malformed original solar position")
    day = integer(position["solar_day"])
    require(position["phase"] in PHASE_MAP, "Unknown original solar phase")
    part = fraction({key: position[key] for key in ("numerator", "denominator")})
    require(part < 1 and part.numerator.bit_length() <= 256 and part.denominator.bit_length() <= 256, "Unnormalized original solar fraction")
    start, span = PHASE_MAP[position["phase"]]
    return Fraction(day) + (start + span * part) / 24000, Fraction(day * 4 + list(PHASE_MAP).index(position["phase"])) + part


def validate_record(value: dict, policy: dict, civil: dict, person: dict, cycle: int) -> Fraction:
    require(type(value) is dict and set(value) == RECORD_KEYS and type(value["schema"]) is int and value["schema"] == 1,
            "Unknown or missing physiology record fields")
    for key in ("hunter", "adoption", "civil_adoption"):
        reported_id(value[key])
    require(value["hunter"] == person["id"] and value["adoption"] == policy["adoption"]
            and value["civil_adoption"] == policy["civil_adoption"] == civil["adoption"], "Foreign physiology owner/adoption")
    require(person.get("canonical") is False, "Canonical biography gained ordinary physiology")
    adopted, observed, wear = [fraction(value[key]) for key in ("adopted_years", "observed_years", "wear_years")]
    require(observed >= adopted and 0 <= wear <= min(Fraction(50), max(Fraction(0), observed - max(Fraction(60), adopted))),
            "Saved wear exceeds actual prospective chronology")
    integer(value["adopted_cycle"], policy["adopted_cycle"], cycle)
    integer(value["observed_cycle"], value["adopted_cycle"], cycle)
    require(value["availability"] in {"PRESENT", "DEAD", "MISSING", "INELIGIBLE"}
            and type(value["continuous"]) is bool
            and (not value["continuous"] or value["availability"] == "PRESENT"), "Invalid original availability checkpoint")
    point = value["checkpoint"]
    require(type(point) is dict and set(point) == {"epoch", "settings_revision", "settings", "game_time", "native_cycle"},
            "Duplicate solar owner or unknown compact physiology checkpoint")
    reported_id(point["epoch"])
    integer(point["settings_revision"])
    integer(point["native_cycle"], policy["adopted_at"]["native_cycle"], value["observed_cycle"])
    integer(point["game_time"], policy["adopted_at"]["game_time"], civil["greatest_game_time"])
    require(point["epoch"] == civil["checkpoint"]["epoch"] and point["settings_revision"] == civil["checkpoint"]["settings_revision"]
            and point["settings"] == civil["checkpoint"]["settings"], "Native acceptance changed its admitted clock settings")
    ages = [a for a in civil["ages"] if a["id"] == person["id"]]
    require(len(ages) == 1 and ages[0]["known"] is True and ages[0]["legacy_capped"] is False and "frozen_at" not in ages[0],
            "Unknown, capped, deceased or duplicated civil identity")
    age = ages[0]
    actual_age = fraction(age["initial_years"]) + (fraction(civil["accepted_days"]) - fraction(age["start_days"]) - fraction(age["dead_days"])) / 365
    require(observed <= actual_age, "Physiology age is ahead of its original civil owner")
    return wear


def float32_bits(value) -> bytes:
    require(type(value) in (int,float) and math.isfinite(value), "Missing or nonfinite original Float observation")
    try:
        bits = struct.pack(">f", value)
    except (OverflowError, struct.error) as failure:
        raise ValueError("Original Float observation exceeds IEEE32") from failure
    require(math.isfinite(struct.unpack(">f", bits)[0]), "Original Float observation exceeds finite IEEE32")
    return bits


def same_native_float(observed, native) -> bool:
    bits = float32_bits(native)
    require(struct.unpack(">f", bits)[0] == native, "The saved native Float is not an exact IEEE32 value")
    return float32_bits(observed) == bits


def native_hostile_source(entity: dict, identity: str) -> None:
    require(type(entity) is dict and native_id(entity["UUID"]) == reported_id(identity)
            and entity["id"] == "minecraft:zombie" and type(entity["Health"]) in (int,float)
            and math.isfinite(entity["Health"]) and entity["Health"] > 0 and entity["NoAI"] == 1,
            "Missing exact original controlled hostile source")
    native = entity.get("NeoForgeData", {})
    require(type(native) is dict and not native.get("hs_managed_presence") and not native.get("hs_raid_helper")
            and "hs_profile_id" not in native, "The hostile source is a copied or managed Society peer")


def read_phase(directory: Path, report: dict, name: str) -> dict:
    row = report["phases"][name]
    require(type(row) is dict and set(row) == {"game_time", "native_cycle", "native_files", "older_condition", "younger_condition", "life_sha256"},
            "Malformed original physiology phase")
    files = row["native_files"]
    required = {"level.dat", "data/hunter_society.dat", "data/huntersgates_living_time.dat"}
    require(type(files) is dict and required <= set(files) and len(files) <= 11, "Missing or excessive native physiology files")
    root = directory / name
    for relative, expected in files.items():
        sha(expected)
        require(digest(safe_file(root, relative)) == expected, "Original physiology file hash differs: " + relative)
    world = nbt(safe_file(root, "level.dat"))[0]["Data"]
    society, kinds = nbt(safe_file(root, "data/hunter_society.dat")); society = society["data"]
    clock = nbt(safe_file(root, "data/huntersgates_living_time.dat"))[0]["data"]
    require(world["Time"] == integer(row["game_time"]) == clock["last_game_time"]
            and society["simulationCycle"] == integer(row["native_cycle"])
            and kinds.get(("data", "simulationCycle")) == 4, "Original saved native time/cycle differs")
    require(clock["schema"] == 1 and clock["pause_reason"] == "NONE" and clock["settings"] == {
        "enabled": 1, "daylight_minutes": 1, "night_minutes": 1, "sunrise_minutes": 1, "sunset_minutes": 1},
        "The supported original calendar must keep running through physiology pause")
    raw = society[SERVICES]["life"]
    require(type(raw) is bytes and len(raw) <= 32 * 1024 * 1024 and hashlib.sha256(raw).hexdigest() == row["life_sha256"],
            "Missing or different bounded original life domain")
    life = strict_json(raw)
    require(life["schema"] == 6 and type(life["people"]) is list and len(life["people"]) <= 16384, "Wrong adopted Life owner")
    policy, civil = life["physiology"], life["civilAging"]
    require(type(policy) is dict and set(policy) == {"schema", "adoption", "civil_adoption", "adopted_at", "adopted_cycle", "enabled"}
            and type(policy["schema"]) is int and policy["schema"] == 1 and type(policy["enabled"]) is bool,
            "Unknown or missing independent physiology policy")
    reported_id(policy["adoption"]); reported_id(policy["civil_adoption"])
    require(civil["enabled"] is True and civil["continuous"] is True and civil["exhausted"] is False
            and civil["checkpoint"]["game_time"] == row["game_time"]
            and civil["checkpoint"]["position"] == clock["position"]
            and civil["checkpoint"]["epoch"] == clock["epoch"], "Original civil observer did not consume the actual committed clock")
    selected = {}
    for label in ("older", "younger"):
        hunter = report[label]; people = [p for p in life["people"] if p["id"] == hunter]
        require(len(people) == 1 and "physiology" in people[0], "Missing or duplicated original physiology biography")
        person = people[0]; wear = validate_record(person["physiology"], policy, civil, person, society["simulationCycle"])
        native = unique(society["hunters"], "hunterId", hunter)
        require(native["canonical"] == 0 and native["rank"] == "S" and native["hunterClass"] == "Fighter"
                and native["level"] == 100 and native["awakeningPower"] == 900000 and native["powerCeiling"] == 1200000,
                "Controlled native representation changed")
        legacy_growth(native, hunter, society["simulationCycle"])
        selected[label] = {"person": person, "record": person["physiology"], "wear": wear, "native": native}
    entities = {}
    entity_files = [f for f in files if f.startswith("entities/")]
    require(set(files) == required | set(entity_files) | {f.replace("entities/", "region/", 1) for f in entity_files}, "Unexpected native file or missing terrain owner")
    require(bool(entity_files) == (name in PHASES[-2:]), "Missing or premature physical evidence")
    for relative in entity_files:
        match = re.fullmatch(r"entities/r\.(-?[0-9]+)\.(-?[0-9]+)\.mca", relative)
        require(match is not None, "Malformed original entity region name")
        rx, rz = map(int, match.groups())
        live_region(bounded(safe_file(root, relative.replace("entities/", "region/", 1)), 64 * 1024 * 1024), rx, rz)
        for entity in live_region_entities(bounded(safe_file(root, relative), 64 * 1024 * 1024), rx, rz):
            identity = native_id(entity["UUID"])
            if identity in report["bodies"].values():
                require(identity not in entities, "Duplicate original physical body")
                entities[identity] = entity
    if entity_files:
        for label in ("older", "younger"):
            body = entities.get(report["bodies"][label]); native = selected[label]["native"]
            require(body is not None and body["id"] == "sololeveling:hunter" and body["Health"] > 0
                    and body["NeoForgeData"]["hs_profile_id"] == report[label]
                    and body["NeoForgeData"]["hs_managed_presence"] == 1
                    and native_id(native["presenceEntityId"]) == report["bodies"][label], "Physical evidence belongs to another original actor")
            selected[label]["body"] = body
        hostile = entities.get(report["bodies"]["hostile"])
        native_hostile_source(hostile, report["bodies"]["hostile"])
        selected["hostile"] = {"body": hostile}
    return {"row": row, "life": life, "policy": policy, "civil": civil, "clock": clock, **selected}


def rounded_power(core: int, wear: Fraction, injury: float = 1.0) -> int:
    factor = max(.75, 1.0 - float(wear) / 200.0)
    return max(1, math.floor(core * (injury * factor) + .5))


def transitions(states: dict, report: dict) -> dict:
    base = states["adopted"]; interval = integer(report["interval_ticks"], 1200, 1200)
    times = [states[name]["row"]["game_time"] for name in PHASES]
    require([times[i + 1] - times[i] for i in range(len(times) - 1)] == [interval, interval, 0, interval, 0, 0, 40, 0],
            "Missing exact real native elapsed intervals or same-tick replay")
    for label, initial in (("older", 60), ("younger", 40)):
        record = base[label]["record"]
        require(fraction(record["adopted_years"]) == fraction(record["observed_years"]) == initial
                and fraction(record["wear_years"]) == 0, "Known initial ages must be disclosed without retrospective wear")
    start = fraction(base["civil"]["accepted_days"]); first = fraction(states["first-paused"]["civil"]["accepted_days"])
    resumed = fraction(states["resumed"]["civil"]["accepted_days"])
    last = fraction(states["second-paused"]["civil"]["accepted_days"])
    require(start < first < resumed < last, "Paused civil time did not really elapse")
    expected = (first - start) / 365; final = expected + (last - resumed) / 365
    core = integer(base["older"]["native"]["power"], 500000)
    original = base["older"]["native"]
    # Independent pinned native mastery calculation, not a helper-reported nominal power.
    mastery = .9 + math.sqrt((min(100, max(1, original["level"])) - 1) / 99) * (.12 + min(100, max(1, original["potential"])) / 1000)
    unconditioned = min(max(1, math.floor(original["awakeningPower"] * mastery + .5)) + max(0, original["equipmentPowerBonus"]),
                        max(original["awakeningPower"], original["powerCeiling"]))
    require(core == unconditioned and rounded_power(core, expected) < core, "Actual elapsed physiology has no representable original power change")
    for index, name in enumerate(PHASES):
        s = states[name]; wear = Fraction(0) if index == 0 else expected if index < 4 else final
        injury = .84 if name == "original-injury" else 1.0
        require(s["older"]["wear"] == wear and s["younger"]["wear"] == 0, "Pause/resume or younger control fabricated/omitted wear")
        require(s["policy"]["enabled"] == (name in {"adopted", "resumed"})
                and {k: v for k, v in s["policy"].items() if k != "enabled"} == {k: v for k, v in base["policy"].items() if k != "enabled"},
                "Independent option or adoption identity differs")
        require(s["civil"]["adoption"] == base["civil"]["adoption"]
                and s["clock"]["epoch"] == base["clock"]["epoch"]
                and s["clock"]["settings_revision"] == base["clock"]["settings_revision"], "Native chronology was replaced during the measurement")
        require(s["older"]["native"]["power"] == rounded_power(core, wear, injury), "Original power did not settle native rounding exactly once")
        require(math.isclose(s["row"]["older_condition"], injury * (1 - float(wear) / 200), rel_tol=0, abs_tol=1e-12)
                and s["row"]["younger_condition"] == 1.0, "Actual original condition observation differs")
        for label in ("older", "younger"):
            keys = INTRINSIC if name != "original-injury" or label == "younger" else tuple(k for k in INTRINSIC if k not in {"injuryDaysRemaining", "totalInjuries"})
            require({k: s[label]["native"][k] for k in keys} == {k: base[label]["native"][k] for k in keys},
                    "Physiology changed original identity, XP, resources or injury inputs")
            old = legacy_growth(base[label]["native"], report[label], base["row"]["native_cycle"])
            new = legacy_growth(s[label]["native"], report[label], s["row"]["native_cycle"])
            require((old is None and new is None) or old is not None and new is not None
                    and {k: v for k, v in old.items() if k != "last_evaluation_cycle"} == {k: v for k, v in new.items() if k != "last_evaluation_cycle"}
                    and new["last_evaluation_cycle"] >= old["last_evaluation_cycle"], "The established original rank record was replaced or rewound")
        days, elapsed_phases = solar(s["clock"]["position"]); base_days, base_phases = solar(base["clock"]["position"])
        require(elapsed_phases - base_phases == Fraction(s["row"]["game_time"] - base["row"]["game_time"], 1200)
                and fraction(s["civil"]["accepted_days"]) - start == days - base_days,
                "Saved solar/civil progress is not explained by actual native elapsed ticks")
    for before, after in (("second-paused", "file-reopened"), ("file-reopened", "same-tick-replay")):
        require(states[before]["life"] == states[after]["life"], "Original file reopening or repeated read changed Life")
        for label in ("older", "younger"):
            require(states[before][label]["native"] == states[after][label]["native"], "Native factory/read changed the complete original profile")
    return {"first_wear": str(expected), "final_wear": str(final), "original_power": core,
            "first_power": rounded_power(core, expected), "final_power_before_injury": rounded_power(core, final)}


def verify_observations(states: dict, report: dict, proof: dict) -> None:
    """Cross-check bounded live observations against independently decoded native owners."""
    checks = report["adoption_checks"]
    require(type(checks) is list and len(checks) == 2, "Both actual adoption conjunctions must be observed")
    for check, label in zip(checks, ("older", "younger")):
        require(check == {"hunter": report[label], "same_native_profile": True, "changed_native_fields": [], "zero_wear": True,
                "original_condition": True, "same_legacy_growth": True, "continued_evolution_absent": True, "growth_quarantine_absent": True,
                "growth_schema": 1 if "huntersgates_growth" in states["adopted"][label]["native"] else -1},
                "Actual adoption changed the original profile/rank baseline or supplied continued evolution")
    reopen = report["owner_reopen"]
    require(reopen == {"factory": "HunterSocietySavedData.FACTORY", "source_phase": "second-paused", "distinct_owner": True,
                      "distinct_profile": True, "same_hunter": report["older"], "stale_condition": 1.0,
                      "current_condition": states["file-reopened"]["row"]["older_condition"], "stale_unchanged": True},
            "Missing actual current-owner replacement or stale read-only refusal")
    rounding = report["native_rounding"]
    require(type(rounding) is list and len(rounding) == 4, "Missing bounded original counterfactual observations")
    for row, phase in zip(rounding, ("first-paused", "resumed", "second-paused", "file-reopened")):
        require(type(row) is dict and set(row) == {"tick", "unconditioned_power", "wear_numerator", "wear_denominator", "factor",
                                                 "rounded_without_wear", "rounded_with_wear", "actual_power"}, "Malformed original rounding observation")
        wear = fraction({"numerator": row["wear_numerator"], "denominator": row["wear_denominator"]})
        require(row["tick"] == states[phase]["row"]["game_time"] and wear == states[phase]["older"]["wear"]
                and row["unconditioned_power"] == proof["original_power"] == row["rounded_without_wear"]
                and row["rounded_with_wear"] == row["actual_power"] == rounded_power(proof["original_power"], wear)
                and row["factor"] == 1 - float(wear) / 200, "Observed rounding differs from original decoded inputs")
    damage, injury = report["damage"], report["injury"]
    source = report["damage_source_prerequisites"]
    require(type(source) is dict and set(source) == {"id","type","tick","exact_registry","native_hostile","native_may_target","native_society_source","position","scope"}
            and source["id"] == report["bodies"]["hostile"] and source["type"] == "minecraft:zombie"
            and source["tick"] == states["before-physical"]["row"]["game_time"]
            and source["exact_registry"] is True and source["native_hostile"] is True and source["native_may_target"] is True
            and source["native_society_source"] is False and source["scope"] == "controlled_single_original_hurt_input_not_autonomous_attack",
            "The actual native source lacks original hostility or exact registry admission")
    for phase in PHASES[-2:]:
        hostile = states[phase]["hostile"]["body"]; native_hostile_source(hostile, source["id"])
        require(hostile["Pos"] == source["position"], "The native source position differs from its actual original input")
    before, after = states["before-physical"]["older"]["body"], states["original-injury"]["older"]["body"]
    require(damage["requested"] == 1.0 and damage["accepted"] is True and damage["observation_overflow"] is False
            and same_native_float(damage["before_hp"], before["Health"]) and same_native_float(damage["after_hp"], after["Health"])
            and 0 < after["Health"] < before["Health"], "Actual native damage or original saved HP loss is missing")
    require(len(damage["observations"]) == 1, "Actual damage event must be unique")
    event = damage["observations"][0]
    require(event["target"] == report["bodies"]["older"] and event["attacker"] == report["bodies"]["hostile"]
            and event["source"] == "minecraft:mob_attack" and event["damage"] > 0
            and same_native_float(event["health"], after["Health"]) and event["tick"] == states["original-injury"]["row"]["game_time"],
            "Native damage observation borrowed a source, time or body")
    final = states["original-injury"]["older"]["native"]; prior = states["before-physical"]["older"]["native"]
    require(injury["api"] == "HunterStateManager.injure" and injury["days"] == 2 and injury["severity"] == "MINOR"
            and injury["native_base_condition"] == .84 and same_native_float(injury["before_hp"], after["Health"]) and same_native_float(injury["after_hp"], after["Health"])
            and final["status"] == "INJURED" and final["operationalState"] == "RECOVERING" and final["injuryDaysRemaining"] == 2
            and final["totalInjuries"] == injury["total_after"] == injury["total_before"] + 1
            and injury["total_before"] == prior["totalInjuries"] and prior["injuryDaysRemaining"] == 0,
            "Original injury, HP and prospective wear owners were not kept separate")


def verify_case(directory: Path) -> dict:
    report = strict_json(bounded(directory / "result.json", 512 * 1024))
    require(type(report.get("schema")) is int and report["schema"] == 1 and report.get("status") == "passed"
            and list(report["phases"]) == list(PHASES), "Native physiology component did not complete its exact phases")
    require(reported_id(report["older"]) != reported_id(report["younger"]), "Two distinct original biographies required")
    require(type(report["bodies"]) is dict and set(report["bodies"]) == {"older", "younger", "hostile"}
            and len({reported_id(value) for value in report["bodies"].values()}) == 3,
            "Two distinct original measured bodies and one distinct hostile source required")
    states = {name: read_phase(directory, report, name) for name in PHASES}; proof = transitions(states, report)
    verify_observations(states, report, proof)
    return {"older": report["older"], "younger": report["younger"], "original_phases": len(PHASES), **proof,
            "native_elapsed_ticks": 3 * report["interval_ticks"], "factory_reload": True, "process_restart_claimed": False,
            "lifespan_or_immortality_claimed": False, "result_sha256": digest(directory / "result.json")}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__); parser.add_argument("evidence", type=Path)
    parser.add_argument("--xml", required=True, type=Path); parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args(); xml = ET.fromstring(bounded(args.xml, 8 * 1024 * 1024))
    cases = [case for case in xml.iter("testcase") if case.get("name", "").lower().endswith(CASE)]
    require(len(cases) == 1 and not any(c.tag in {"error", "failure", "skipped"} for c in cases[0]), "The actual native physiology case must pass once")
    result = {"schema": 1, "native_case": cases[0].get("name"), "xml_sha256": digest(args.xml), "passed": [verify_case(args.evidence)]}
    args.output.write_text(json.dumps(result, indent=2) + "\n"); print(json.dumps(result))


if __name__ == "__main__":
    main()
