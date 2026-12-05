#!/usr/bin/env python3
"""Read original paid Fire practice, terminal native source and later lesson.

This program does not create a bout or amend an owner. Synthetic controls are
reader/model checks, not native acceptance. Reference identity remains an actual
source-bound in-process observation; serialized equality proves values only.
"""
from __future__ import annotations

import argparse
import copy
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import uuid
import xml.etree.ElementTree as ET

from verify_native_mana_integrity import (
    NativeProof, View, current_inventory, hash_map, native_value_equal, relative_file, strict_json,
)
from verify_offline_calendar_restart import bounded, digest, require, sha

CASES = {
    "EARNED": "originalReciprocalPaidFirePracticeImprovesLaterPaidArcaneLessonAndReopens",
    "PAUSED": "pausedOriginalPracticeIsConsumedWithoutBankingOrTerminalReplay",
    "OWNER": "actuallyObservedReplacedOwnerCannotReviveButFreshNativeMatchCanLearn",
}
PROFILE = "pack-no-cities-no-transport-society-no-tacz"
CATALOGUE = "addon/src/main/resources/data/huntersgates/powers/catalog.json"
PROVIDERS = {
    "addon/.runtime-libs/SLR1.3.3.jar": "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb",
    "addon/.runtime-libs/SLHS-1.0.11.jar": "f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd",
}
RULE = "native-fire-sparring-v1"
TECHNIQUES = ("fire_1", "fire_2")
DISCIPLINES = ("PHYSICAL", "WEAPON_TECHNIQUE", "ARCANE", "HEALING")
HUMAN_RANKS = ("E", "D", "C", "B", "A", "S", "SS", "SSS", "EX", "X")
NATIVE_THRESHOLDS = {rank: 80 << index for index, rank in enumerate(HUMAN_RANKS[:-1])}
LONG_MAX = (1 << 63) - 1
MASK = (1 << 64) - 1
SALTS = (0x7d26b41f9a086c13, 0x51abf62d0e38c749, 0x2e618f5ac93740bd, 0x6c3a290d8157e4fb)
RECEIPT_FIELDS = {"rule", "event", "discipline", "hunter", "opponent", "body", "opponent_body", "session",
                  "opponent_session", "tournament", "match", "cycle", "started_tick", "completed_tick", "outcome",
                  "evolution_revision", "catalogue_sha256", "uses", "opponent_uses"}
USE_FIELDS = {"cast", "ability", "paid_tick", "hit_tick", "fatigue", "power_revision", "health_before", "health_after"}
GROWTH_FIELDS = {"schema", "hunter_id", "awakening", "current", "unlocked", "potential", "registered", "training",
                 "base_awakening_power", "base_power_ceiling", "native_mastery_potential", "training_sessions", "raids",
                 "wins", "last_evaluation_cycle", "sequence", "curve", "evolution"}
EVOLUTION_FIELDS = {"schema", "curve", "level", "xp", "fractional_xp", "efficiency_permille", "initial_native_level",
                    "initial_awakening_power", "initial_power_ceiling", "initial_combat_power"}


class OriginalOwners(NativeProof):
    """Untouched SavedData also carries larger native service JSON byte arrays.

    Keep the existing whole-document gzip/decompressed/depth bounds. Byte arrays
    are exact raw bytes, never millions of boxed signed numbers or decoded JSON
    for an unrelated owner. Integer/long arrays retain the generic parser bounds.
    """
    def value(self, kind: int, path: tuple):
        if kind != 7:
            return super().value(kind, path)
        require(len(path) <= 64, "Original SavedData nesting exceeded")
        self.types[path] = kind
        size = self.number("i")
        require(0 <= size <= 16 * 1024 * 1024 and size <= len(self.data) - self.position,
                "Original SavedData byte array bounds exceeded")
        return self.read(size)


def identifier(value: str) -> str:
    require(type(value) is str and len(value) == 36 and str(uuid.UUID(value)) == value, "Noncanonical original UUID")
    return value


def identity_text(view: View) -> str:
    return identifier(view.text(36))


def named(value: str) -> str:
    return str(uuid.UUID(bytes=hashlib.md5(value.encode("utf-8")).digest(), version=3))


def fbits(value: float) -> int:
    return struct.unpack(">i", struct.pack(">f", value))[0]


def same_float(actual: float, expected: float, label: str) -> None:
    require(fbits(actual) == fbits(expected), label + ": original float bits differ")


def initial_rates(hunter: str) -> dict:
    value = uuid.UUID(identifier(hunter)).int
    def mix(word):
        word = ((word ^ (word >> 30)) * 0xbf58476d1ce4e5b9) & MASK
        word = ((word ^ (word >> 27)) * 0x94d049bb133111eb) & MASK
        return (word ^ (word >> 31)) & MASK
    low = mix(value & MASK)
    rotated = ((low << 23) | (low >> 41)) & MASK
    return {name: 850 + 10 * (mix(mix(value >> 64) ^ rotated ^ salt) % 31)
            for name, salt in zip(DISCIPLINES, SALTS)}


def efficiency(base: int, initial: int, earned: int) -> int:
    require(type(base) is int and 1 <= base <= 10_000 and type(initial) is int and 850 <= initial <= 1150
            and type(earned) is int and 0 <= earned <= LONG_MAX, "Invalid existing efficiency owner input")
    return max(1, min(10_000, base * (initial + min(10_000_000, earned)) // 1000))


def training_xp(pupil: str, teacher: str, cycle: int) -> int:
    """Original trainingXp(1, Random(msb(pupil)^lsb(teacher)^cycle)); no exported expected input."""
    require(type(cycle) is int and 0 <= cycle <= LONG_MAX, "Invalid original lesson cycle")
    seed = (uuid.UUID(identifier(pupil)).int >> 64) ^ (uuid.UUID(identifier(teacher)).int & MASK) ^ cycle
    state = (seed ^ 0x5deece66d) & ((1 << 48) - 1)
    for _ in range(32):
        state = (state * 0x5deece66d + 0xb) & ((1 << 48) - 1)
        bits = state >> 17
        value = bits % 21
        if bits - value + 20 < (1 << 31):
            return 28 + value
    raise ValueError("Unexpected original Random rejection bound")


def source_event(row: dict) -> str:
    keys = ("hunter", "opponent", "body", "opponent_body", "session", "opponent_session", "tournament", "match",
            "cycle", "started_tick", "completed_tick", "outcome")
    parts = ["huntersgates", RULE, *(str(row[k]) for k in keys), row.get("winner") or "tie",
             str(row["evolution_revision"]), row["catalogue_sha256"]]
    for use in row["uses"] + row["opponent_uses"]:
        parts.extend(str(use[k]) for k in ("cast", "ability", "paid_tick", "hit_tick", "fatigue", "power_revision"))
        parts.extend((str(fbits(use["health_before"])), str(fbits(use["health_after"]))))
    return named(":".join(parts))


def receipt(view: View) -> dict:
    view.fields(RECEIPT_FIELDS | ({"winner"} if "winner" in view.value else set()))
    row = {k: identity_text(view.child(k)) for k in ("event", "hunter", "opponent", "body", "opponent_body", "session",
                                                   "opponent_session", "tournament", "match")}
    require(view.child("rule").text(64) == RULE and view.child("discipline").text(16) == "ARCANE", "Foreign sparring rule")
    for key in ("cycle", "started_tick", "completed_tick", "evolution_revision"):
        row[key] = view.child(key).tick()
    row["catalogue_sha256"] = sha(view.child("catalogue_sha256").text(64))
    row["outcome"] = view.child("outcome").text(32)
    row["winner"] = identity_text(view.child("winner")) if "winner" in view.value else None
    require(row["hunter"] != row["opponent"] and row["body"] != row["opponent_body"]
            and row["session"] != row["opponent_session"] and row["evolution_revision"] >= 1,
            "A completed source requires distinct original owners and sessions")
    require(40 <= row["completed_tick"] - row["started_tick"] <= 72_000
            and row["outcome"] in {"KNOCKOUT", "SURRENDER", "RING_OUT", "TIMEOUT"}
            and (row["winner"] in (row["hunter"], row["opponent"])
                 or row["winner"] is None and row["outcome"] == "TIMEOUT"), "Invalid original terminal duration/outcome")
    casts = []
    for key in ("uses", "opponent_uses"):
        result = []
        for technique, use in zip(TECHNIQUES, view.child(key).rows(2, 2)):
            use.fields(USE_FIELDS)
            item = {"cast": identity_text(use.child("cast")), "ability": use.child("ability").text(32),
                    "fatigue": use.child("fatigue").integer(1, 100)}
            item.update({k: use.child(k).tick() for k in ("paid_tick", "hit_tick", "power_revision")})
            item.update({k: use.child(k).number(5, low=1) for k in ("health_before", "health_after")})
            require(item["ability"] == technique and row["started_tick"] <= item["paid_tick"] <= item["hit_tick"] <= row["completed_tick"]
                    and item["hit_tick"] - item["paid_tick"] <= 1200 and item["health_before"] - item["health_after"] >= 1,
                    "Missing distinct useful nonlethal paid Fire technique")
            casts.append(item["cast"]); result.append(item)
        row[key] = result
    require(len(set(casts)) == 4, "Reused original paid invocation")
    require(source_event(row) == row["event"], "Original terminal source identity mismatch")
    return row


def growth(profile: View) -> View:
    hunter = profile.child("hunterId").identity()
    value = profile.child("huntersgates_growth"); value.fields(GROWTH_FIELDS)
    require(value.child("schema").integer(2, 2) == 2 and identity_text(value.child("hunter_id")) == hunter,
            "Missing same original adopted growth owner")
    for key in ("training", "base_awakening_power", "base_power_ceiling", "training_sessions", "raids", "wins", "sequence"):
        value.child(key).tick()
    value.child("last_evaluation_cycle").integer(0, LONG_MAX, 4)
    for key in ("awakening", "current", "unlocked", "potential", "registered"):
        require(value.child(key).text(4) in HUMAN_RANKS, "Unknown original human rank")
    value.child("native_mastery_potential").integer(0, 100)
    curve = value.child("curve"); curve.fields({"id", "max_award", "thresholds"})
    require(curve.child("id").text(40) == "native-society-v1", "Changed original native curve")
    require(curve.child("max_award").tick() == 100_000, "Changed original native maximum award")
    thresholds = curve.child("thresholds"); thresholds.fields(set(NATIVE_THRESHOLDS))
    for rank, expected in NATIVE_THRESHOLDS.items():
        require(thresholds.child(rank).tick() == expected, "Changed original native rank threshold")
    evolution = value.child("evolution")
    schema = evolution.child("schema").integer(1, 3)
    require(schema in (1, 3), "Controlled practice has an unrelated continued producer")
    evolution.fields(EVOLUTION_FIELDS | ({"talents"} if schema == 3 else set()))
    require(evolution.child("curve").text(64) == "native-quadratic-continuation-v1", "Changed continued curve")
    for key in ("level", "xp"):
        text = evolution.child(key).text(65)
        require(re.fullmatch(r"0|[1-9][0-9]{0,64}", text) is not None, "Noncanonical continued amount")
    require(int(evolution.value["level"]) >= 1, "Invalid canonical level")
    evolution.child("fractional_xp").integer(0, 999); evolution.child("efficiency_permille").integer(1, 10_000)
    evolution.child("initial_native_level").integer(1, 100)
    for key in ("initial_awakening_power", "initial_power_ceiling", "initial_combat_power"): evolution.child(key).tick()
    return value


def talent(profile: View, earned: int, *, lesson: bool = False) -> tuple[dict, View]:
    hunter = profile.child("hunterId").identity()
    value = growth(profile).child("evolution").child("talents")
    value.fields({"schema", "rule", "hunter", "disciplines", "last_sparring"} | ({"last_lesson"} if lesson else set()))
    require(value.child("schema").integer(2, 2) == 2 and value.child("rule").text(64) == "native-discipline-learning-v1"
            and identity_text(value.child("hunter")) == hunter, "Wrong durable discipline owner")
    entries = value.child("disciplines"); entries.fields(set(DISCIPLINES)); initial = initial_rates(hunter)
    for name in DISCIPLINES:
        entry = entries.child(name); entry.fields({"initial_permille", "earned_permille"})
        require(entry.child("initial_permille").integer(850, 1150) == initial[name]
                and entry.child("earned_permille").tick() == (earned if name == "ARCANE" else 0), "Unexpected learned discipline/rate")
    source = receipt(value.child("last_sparring"))
    require(source["hunter"] == hunter, "Foreign persisted practice source")
    return source, value


def without_talents(value: dict) -> dict:
    result = copy.deepcopy(value)
    result["evolution"].pop("talents", None); result["evolution"]["schema"] = 1
    return result


def body(view: View, identity: str | None = None) -> tuple[str, float, View]:
    actual = view.child("UUID").identity()
    require(identity is None or actual == identity, "Native physical identity changed")
    return actual, view.child("Health").number(5, low=0), view.child("NeoForgeData")


def payment(row: View, invocation: View, catalogue: dict, catalogue_sha: str, bodies: dict) -> dict:
    row.fields({"cast", "actor", "session", "ability", "holder", "kind", "paid", "tick", "revision", "catalogue_sha256",
                "borrowed", "round", "native_body_after", "native_profile_after"})
    result = {k: row.child(k).identity() for k in ("cast", "actor", "session")}
    result.update({k: row.child(k).tick() for k in ("tick", "revision")})
    result["ability"] = row.child("ability").text(128); result["paid"] = row.child("paid").integer(1, 100)
    result["round"] = row.child("round").integer(0, 1)
    require(result["actor"] in bodies and result["ability"] in catalogue
            and row.child("holder").text(80) == "NATIVE_HUNTER:" + bodies[result["actor"]]
            and row.child("kind").text(32) == "MANAGED_FATIGUE" and not row.child("borrowed").flag()
            and row.child("catalogue_sha256").text(64) == catalogue_sha, "Foreign/unpaid original invocation")
    invocation.fields({"ability", "game_time", "round", "body_before", "profile_before", "exact_native_owner", "cast",
                       "returned", "body_after", "profile_after"})
    require(invocation.child("cast").identity() == result["cast"] and invocation.child("returned").flag()
            and invocation.child("exact_native_owner").flag() and invocation.child("ability").text(128) == result["ability"]
            and invocation.child("round").integer(0, 1) == result["round"]
            and invocation.child("game_time").tick() == result["tick"], "Paid receipt not bound to actual original invocation")
    before, after = invocation.child("profile_before"), invocation.child("profile_after")
    hunter = before.child("hunterId").identity()
    require(hunter == after.child("hunterId").identity() == bodies[result["actor"]], "Cast original owner changed")
    _, _, prior = body(invocation.child("body_before"), result["actor"])
    _, _, final = body(invocation.child("body_after"), result["actor"])
    rank = before.child("rank").text(4); require(rank in {"E", "D", "C", "B", "A", "S"}, "Unknown native paid rank")
    rank_index = ("E", "D", "C", "B", "A", "S").index(rank)
    mastery = max(1, min(100, before.child("level").integer(1, 100)))
    definition = catalogue[result["ability"]]
    band = definition.get("cost"); costs = {"NOMINAL": 4, "LOW": 8, "MEDIUM": 16, "HIGH": 28, "APEX": 44}
    require(band in costs, "Unknown native fatigue quote band")
    quoted = max(2, math.ceil(costs[band] * (1.20 - .08 * rank_index) * (1 - .001 * (mastery - 1))))
    delay = max(20, math.ceil((110, 90, 75, 60, 45, 30)[rank_index] * (1 - (mastery - 1) / 800.0)))
    cooldown = max(50, definition["cooldown_ticks"])
    fatigue = prior.child("hs_ai_fatigue").integer(0, 100)
    require(result["paid"] == quoted and fatigue + quoted <= 100
            and final.child("hs_ai_fatigue").integer(0, 100) == fatigue + quoted
            and after.child("combatFatigue").integer(0, 100) == fatigue + quoted, "Original native fatigue quote/debit differs")
    require(final.child("hs_ai_global_ready").tick() == max(prior.child("hs_ai_global_ready").tick(), result["tick"] + delay),
            "Original global action delay changed")
    require(after.child("combatSkillsUsed").tick() == min(LONG_MAX, before.child("combatSkillsUsed").tick() + 1)
            and after.child("combatMajorSkillsUsed").tick() == min(LONG_MAX, before.child("combatMajorSkillsUsed").tick() + int(band in ("HIGH", "APEX"))),
            "Original native skill use counters changed")
    powers = after.child("huntersgates_powers")
    require(identity_text(powers.child("hunter_id")) == hunter and powers.child("global_ready_at").tick() == result["tick"] + delay
            and powers.child("ready_at").child(result["ability"]).tick() == result["tick"] + cooldown, "Original private ability deadline differs")
    require(native_value_equal(row.child("native_profile_after").value, after.value)
            and native_value_equal(row.child("native_body_after").value, invocation.child("body_after").value),
            "Receipt snapshots do not match their synchronous native owner")
    return result


def useful_hit(view: View, use: dict, paid: dict, actor: str, target: str, catalogue: dict) -> dict:
    view.fields({"game_time", "actor", "target", "ability", "operator", "input", "cast", "target_before", "actual_hp_writes", "returned", "target_after"})
    require(view.child("returned").flag() and view.child("cast").identity() == use["cast"] == paid["cast"]
            and view.child("actor").identity() == actor == paid["actor"] and view.child("target").identity() == target
            and view.child("ability").text(32) == use["ability"] == paid["ability"]
            and view.child("game_time").tick() == use["hit_tick"] and paid["tick"] == use["paid_tick"]
            and paid["paid"] == use["fatigue"] and paid["revision"] == use["power_revision"], "Useful hit lacks its exact paid invocation")
    operator = "PROJECTILE" if use["ability"] == "fire_1" else "DOMAIN"
    require(view.child("operator").text(32) == operator
            and any(o.get("type", "").upper() == operator for o in catalogue[use["ability"]]["operators"]), "Wrong authored useful operator")
    view.child("input").number(5, low=math.nextafter(0.0, 1.0))
    write, = view.child("actual_hp_writes").rows(1, 1)
    write.fields({"before", "after", "source_actor", "game_time"})
    require(write.child("source_actor").identity() == actor and write.child("game_time").tick() == use["hit_tick"], "Foreign HP write")
    before = write.child("before").number(5, low=1); after = write.child("after").number(5, low=1)
    same_float(before, use["health_before"], "Native HP before"); same_float(after, use["health_after"], "Native HP after")
    require(before - after >= 1, "No useful actual native health loss")
    _, hp_before, _ = body(view.child("target_before"), target)
    _, hp_after, _ = body(view.child("target_after"), target)
    same_float(hp_before, before, "Original target before"); same_float(hp_after, after, "Original target after")
    return {"cast": use["cast"], "ability": use["ability"], "tick": use["hit_tick"], "actual_hp_loss": before - after}


def tournament(raw: str) -> dict:
    require(type(raw) is str and 0 < len(raw.encode("utf-8")) <= 32 * 1024 * 1024, "Unbounded original tournament")
    value = strict_json(raw.encode("utf-8"))
    require(type(value) is dict and type(value.get("schema")) is int and value["schema"] in (1, 2)
            and value.get("enabled") is True and type(value.get("events")) is list and len(value["events"]) <= 256,
            "Invalid original tournament owner")
    require(len({identifier(e["id"]) for e in value["events"]}) == len(value["events"]), "Duplicate original event")
    return value


def admitted(view: View, owners: set[str], bodies: dict) -> dict:
    view.fields({"event", "match", "started_tick", "observed_tick", "cycle", "round", "first", "second", "first_body", "second_body",
                 "evolution_revision", "growth", "talents", "tournament"})
    row = {k: view.child(k).identity() for k in ("event", "match", "first", "second", "first_body", "second_body")}
    row.update({k: view.child(k).tick() for k in ("started_tick", "observed_tick", "cycle", "evolution_revision")})
    row["round"] = view.child("round").integer(0, 1)
    require({row["first"], row["second"]} == owners and bodies[row["first_body"]] == row["first"] and bodies[row["second_body"]] == row["second"]
            and row["started_tick"] == row["observed_tick"] and view.child("growth").flag() and view.child("talents").flag(), "Wrong original opted-in bout admission")
    saved = tournament(view.child("tournament").text(32 * 1024 * 1024))
    event, = [e for e in saved["events"] if e["id"] == row["event"]]
    match, = [m for m in event["matches"] if m["id"] == row["match"]]
    require(event["rules"]["kind"] == "TRAINING" and event["rules"]["format"] == "INDIVIDUAL"
            and event["status"] == "RUNNING" and match["outcome"] is None
            and {match["first"], match["second"]} == owners and event["startedTick"] <= row["started_tick"], "Non-original or resolved admission")
    row["rules"] = event["rules"]; row["arena"] = event["arena"]
    return row


def terminal_observation(view: View, admission: dict, owners: set[str]) -> dict:
    """Read the successful original resolve call, before its learned receipt is issued."""
    view.fields({"event", "match", "resolved_tick", "observed_tick", "cycle", "tournament"})
    row = {key: view.child(key).identity() for key in ("event", "match")}
    row.update({key: view.child(key).tick() for key in ("resolved_tick", "observed_tick", "cycle")})
    require(row["event"] == admission["event"] and row["match"] == admission["match"]
            and row["resolved_tick"] == row["observed_tick"]
            and 40 <= row["resolved_tick"] - admission["started_tick"] <= 72_000
            and row["cycle"] >= admission["cycle"], "Wrong original terminal identity, clock or cycle")
    saved = tournament(view.child("tournament").text(32 * 1024 * 1024))
    events = [event for event in saved["events"] if event["id"] == row["event"]]
    require(len(events) == 1, "Missing exact original resolved event")
    event = events[0]
    require(type(event.get("matches")) is list and 1 <= len(event["matches"]) <= 31,
            "Missing bounded original terminal matches")
    matches = [match for match in event["matches"] if match.get("id") == row["match"]]
    require(len(matches) == 1, "Missing exact original resolved match")
    match = matches[0]
    require(set(match) == {"id", "round", "slot", "first", "second", "winner", "outcome", "resolvedTick", "contested"}
            and type(match["resolvedTick"]) is int and match["resolvedTick"] == row["resolved_tick"]
            and type(match["round"]) is int and 0 <= match["round"] <= 4
            and type(match["slot"]) is int and 0 <= match["slot"] < 16
            and {match["first"], match["second"]} == owners and match["contested"] is True
            and match["outcome"] in {"KNOCKOUT", "SURRENDER", "RING_OUT", "TIMEOUT"}
            and (match["winner"] in owners or match["winner"] is None and match["outcome"] == "TIMEOUT")
            and event["status"] == "FINISHED" and event["rules"] == admission["rules"]
            and event["arena"] == admission["arena"] and type(event["closedTick"]) is int
            and event["closedTick"] == row["resolved_tick"], "Missing exact original contested terminal match")
    row["original_match"] = match
    return row


def bind_terminal_source(source: dict, admission: dict, terminal: dict) -> None:
    match = terminal["original_match"]
    require({source["hunter"], source["opponent"]} == {admission["first"], admission["second"]}
            and source["tournament"] == admission["event"] == terminal["event"]
            and source["match"] == admission["match"] == terminal["match"]
            and source["started_tick"] == admission["started_tick"]
            and source["cycle"] == terminal["cycle"] >= admission["cycle"]
            and source["evolution_revision"] == admission["evolution_revision"]
            and source["completed_tick"] == terminal["resolved_tick"] == match["resolvedTick"]
            and source["outcome"] == match["outcome"] and source["winner"] == match["winner"],
            "Persisted source differs from the actual original admission/terminal owner")


def check_lesson(view: View, before_source: dict) -> dict:
    view.fields({"cycle", "game_time", "pupil_before", "teacher_before", "pupil_after", "teacher_after"})
    cycle, tick = view.child("cycle").tick(), view.child("game_time").tick()
    p0, p1, t0, t1 = (view.child(k) for k in ("pupil_before", "pupil_after", "teacher_before", "teacher_after"))
    pupil, teacher = p0.child("hunterId").identity(), t0.child("hunterId").identity()
    require(pupil == p1.child("hunterId").identity() != teacher == t1.child("hunterId").identity(), "Foreign original lesson owner")
    source0, talents0 = talent(p0, 1); source1, talents1 = talent(p1, 2, lesson=True)
    require(source0 == source1 == before_source and tick >= source0["completed_tick"] + 400, "Missing previous practice or original recovery duration")
    old, new = growth(p0), growth(p1); e0, e1 = old.child("evolution"), new.child("evolution")
    base = e0.child("efficiency_permille").integer(1, 10_000)
    initial = initial_rates(pupil)["ARCANE"]; actual_rate = efficiency(base, initial, 1); old_rate = efficiency(base, initial, 0)
    raw = training_xp(pupil, teacher, cycle)
    require(actual_rate > old_rate, "Controlled lesson has no representable prior-practice benefit")
    earned, fraction = divmod(raw * actual_rate + e0.child("fractional_xp").integer(0, 999), 1000)
    level, xp = int(e0.value["level"]), int(e0.value["xp"])
    require(xp + earned < 2 * level * level + 35 * level + 100, "Controlled lesson unexpectedly crosses an unqualified level boundary")
    require(e1.value["level"] == e0.value["level"] and int(e1.value["xp"]) == xp + earned and e1.child("fractional_xp").integer(0, 999) == fraction,
            "Original canonical fractional award does not use the previously earned ARCANE rate")
    require((earned, fraction) != divmod(raw * old_rate + e0.value["fractional_xp"], 1000), "No actual prospective lesson benefit")
    fee = 5 + max(1, min(100, t0.child("level").integer(1, 100)))
    require(p0.child("marketGold").tick() - p1.child("marketGold").tick() == fee
            and t1.child("marketGold").tick() - t0.child("marketGold").tick() == fee
            and p1.child("combatFatigue").integer(0, 100) - p0.child("combatFatigue").integer(0, 75) == 8
            and t1.child("combatFatigue").integer(0, 100) - t0.child("combatFatigue").integer(0, 85) == 2, "Original paid lesson resources differ")
    count = p0.child("trainingSessions").tick() + 1
    require(p1.child("trainingSessions").tick() == new.child("training_sessions").tick() == count, "Original training completion changed")
    lesson = talents1.child("last_lesson")
    lesson.fields({"rule", "event", "hunter", "teacher", "discipline", "cycle", "training_sessions", "tuition", "raw_xp"})
    require(lesson.child("rule").text(64) == "native-paid-discipline-lesson-v1" and lesson.child("discipline").text(16) == "ARCANE"
            and identity_text(lesson.child("hunter")) == pupil and identity_text(lesson.child("teacher")) == teacher
            and lesson.child("cycle").tick() == cycle and lesson.child("training_sessions").tick() == count
            and lesson.child("tuition").tick() == fee and lesson.child("raw_xp").tick() == raw
            and identity_text(lesson.child("event")) == named(f"huntersgates:native-paid-discipline-lesson-v1:{pupil}:{teacher}:ARCANE:{cycle}:{count}"),
            "Wrong original paid lesson receipt")
    return {"pupil": pupil, "teacher": teacher, "cycle": cycle, "tick": tick, "tuition": fee, "original_raw_xp": raw,
            "previous_efficiency_permille": actual_rate, "without_practice_permille": old_rate,
            "actual_awarded_xp": earned, "actual_fractional_xp": fraction}


def verify_proof(data: dict, types: dict, catalogue: dict, catalogue_sha: str) -> dict:
    root = View(data, types)
    journey = root.child("journey").text(16); require(journey in CASES, "Unknown actual native journey")
    root.fields({"schema", "journey", "catalogue_sha256", "initial_first", "initial_second", "initial_teacher", "completed",
                 "payments", "casts", "hits", "phases", "inputs", "admissions", "terminal_resolutions", "terminal_retry", "native_reopened_first",
                 "native_reopened_second", "native_reopened_teacher", "reopened_tournament"} | ({"lesson"} if journey == "EARNED" else set()))
    require(root.child("schema").integer(1, 1) == 1 and root.child("completed").flag()
            and root.child("catalogue_sha256").text(64) == catalogue_sha, "Incomplete/foreign original practice proof")
    initial = [root.child("initial_" + n) for n in ("first", "second", "teacher")]
    owners = [p.child("hunterId").identity() for p in initial]
    require(len(set(owners)) == 3, "Controlled original owners overlap")
    for p, level, gold in zip(initial, (35, 35, 40), (500, 500, 100)):
        g = growth(p); e = g.child("evolution")
        require(p.child("level").integer(1, 100) == level and p.child("marketGold").tick() == gold
                and p.child("potential").integer(1, 100) == 100 and p.child("combatFatigue").integer(0, 100) == 0
                and p.child("trainingSessions").tick() == 0 and e.value["schema"] == 1
                and e.value["level"] == str(level) and e.value["xp"] == "0" and e.value["fractional_xp"] == 0
                and e.value["efficiency_permille"] == 1250, "Disclosed original prerequisites changed or already contain learning")
    phases = root.child("phases").rows(4, 12); names = [p.child("phase").text(40) for p in phases]
    expected = ["registration-0", "started-0"]
    if journey == "OWNER": expected += ["owner-retired", "registration-1", "started-1"]
    if journey == "PAUSED": expected += ["paused", "restored-option"]
    expected += ["terminal"] + (["lesson"] if journey == "EARNED" else []) + ["reopened"]
    require(names == expected, "Missing/reordered/duplicate original native phases")
    times = [p.child("game_time").tick() for p in phases]; require(times == sorted(times), "Original phase clock moved backward")
    by_phase = dict(zip(names, phases)); first_phase = phases[0]
    bodies = {body(first_phase.child("first_body"))[0]: owners[0], body(first_phase.child("second_body"))[0]: owners[1]}
    require(len(bodies) == 2, "Both contestants require distinct physical bodies")
    for phase in phases:
        phase.fields({"phase", "game_time", "cycle", "tournament", "first", "second", "teacher", "first_body", "second_body",
                      "evolution_revision", "talents", "growth"})
        phase.child("cycle").tick(); phase.child("evolution_revision").tick()
        require(phase.child("growth").flag(), "Unrelated native growth option disabled during acceptance")
        for name, owner in zip(("first", "second", "teacher"), owners):
            require(phase.child(name).child("hunterId").identity() == owner, "Phase original profile changed")
        for name in ("first", "second"):
            require(bodies[body(phase.child(name + "_body"))[0]] == phase.child(name).child("hunterId").identity(), "Phase presence changed")
        tournament(phase.child("tournament").text(32 * 1024 * 1024))
    admissions = [admitted(row, set(owners[:2]), bodies) for row in root.child("admissions").rows(1, 2)]
    require([a["round"] for a in admissions] == ([0, 1] if journey == "OWNER" else [0]), "Incorrect number of real original admissions")
    for admission in admissions:
        require(admission["started_tick"] <= by_phase["started-" + str(admission["round"])].child("game_time").tick() <= admission["started_tick"] + 1,
                "Sampled fixture phase does not observe the actual original begin callback")
    successful = admissions[-1]
    resolution, = root.child("terminal_resolutions").rows(1, 1)
    resolved = terminal_observation(resolution, successful, set(owners[:2]))
    if journey == "PAUSED":
        paused, restored = by_phase["paused"], by_phase["restored-option"]
        require(not paused.child("talents").flag() and restored.child("talents").flag()
                and restored.child("game_time").tick() > paused.child("game_time").tick()
                and restored.child("evolution_revision").tick() > paused.child("evolution_revision").tick() > successful["evolution_revision"],
                "No actually observed disabled interval before policy restoration")
    else:
        require(all(p.child("talents").flag() for p in phases), "Unexpected disabled talent option")
    invocations = {}
    for row in root.child("casts").rows(4, 128):
        if "cast" not in row.value: continue  # Failed native requests have no paid authority.
        key = row.child("cast").identity(); require(key not in invocations, "Duplicate native cast observation")
        invocations[key] = row
    payments = {}
    for row in root.child("payments").rows(4, 128):
        key = row.child("cast").identity(); require(key in invocations and key not in payments, "Missing/reused actual paid invocation")
        payments[key] = payment(row, invocations[key], catalogue, catalogue_sha, bodies)
    require(set(invocations) == set(payments), "Actual paid invocation lacks one receipt")
    hits = root.child("hits").rows(4, 512)
    terminal = by_phase["terminal"]
    saved = tournament(terminal.child("tournament").text(32 * 1024 * 1024))
    event, = [e for e in saved["events"] if e["id"] == successful["event"]]
    match, = [m for m in event["matches"] if m["id"] == successful["match"]]
    require(event["status"] == "FINISHED" and event["rules"] == successful["rules"] and event["arena"] == successful["arena"]
            and match == resolved["original_match"] and terminal.child("game_time").tick() >= resolved["resolved_tick"]
            and terminal.child("cycle").tick() >= resolved["cycle"], "Later native phase differs from the actual original terminal match")
    sources, useful = [], []
    for index, name in enumerate(("first", "second")):
        p = terminal.child(name); source, _ = talent(p, 0 if journey == "PAUSED" else 1)
        require(source["hunter"] == owners[index] and source["opponent"] == owners[1 - index]
                and bodies[source["body"]] == source["hunter"] and bodies[source["opponent_body"]] == source["opponent"]
                and source["catalogue_sha256"] == catalogue_sha, "Persisted source has a different original participant or catalogue")
        bind_terminal_source(source, successful, resolved)
        require(native_value_equal(without_talents(growth(p).value), growth(initial[index]).value), "Sparring changes original XP/counters/sequence")
        for use in source["uses"]:
            candidates = [h for h in hits if h.value.get("cast") is not None and h.child("cast").identity() == use["cast"]
                          and h.value.get("game_time") == use["hit_tick"] and h.value.get("returned") == 1
                          and len(h.value.get("actual_hp_writes", [])) == 1
                          and h.value["actual_hp_writes"][0].get("before") == use["health_before"]
                          and h.value["actual_hp_writes"][0].get("after") == use["health_after"]]
            require(len(candidates) == 1 and use["cast"] in payments, "No unique actual paid HP write for persisted useful technique")
            paid = payments[use["cast"]]
            require(paid["round"] == successful["round"] and paid["session"] == source["session"], "Old/foreign session lent practice payment")
            useful.append(useful_hit(candidates[0], use, paid, source["body"], source["opponent_body"], catalogue))
        sources.append(source)
    require(sources[0]["uses"] == sources[1]["opponent_uses"] and sources[1]["uses"] == sources[0]["opponent_uses"]
            and sources[0]["session"] == sources[1]["opponent_session"] and sources[1]["session"] == sources[0]["opponent_session"],
            "The two original terminal receipts disagree on reciprocal participation")
    replay = root.child("terminal_retry")
    replay.fields({"game_time", "returned", "original_message", "tournament_before", "tournament_after", "first_before", "second_before", "first_after", "second_after"})
    require(not replay.child("returned").flag() and replay.child("game_time").tick() >= sources[0]["completed_tick"]
            and replay.child("tournament_before").text(32 * 1024 * 1024) == replay.child("tournament_after").text(32 * 1024 * 1024)
            == terminal.child("tournament").text(32 * 1024 * 1024), "Original terminal retry changed tournament owner")
    replay.child("original_message").text(1024)
    for name in ("first", "second"):
        require(native_value_equal(replay.child(name + "_before").value, replay.child(name + "_after").value)
                and native_value_equal(replay.child(name + "_after").value, growth(terminal.child(name)).value), "Terminal retry replayed original learning")
    inputs = root.child("inputs").rows(0, 2)
    require(all(r.child("kind").text(64) in {"observed_native_profile_replacement", "controlled_original_ring_out"} for r in inputs),
            "Unknown actual fixture input")
    owner_controls = [r for r in inputs if r.child("kind").text(64) == "observed_native_profile_replacement"]
    require(len(owner_controls) == int(journey == "OWNER"), "Wrong actual owner invalidation controls")
    if owner_controls:
        row, = owner_controls
        row.fields({"kind", "game_time", "actor", "before", "replacement", "after", "current_replacement", "different_instance", "nested_returned", "nested_input", "restored"})
        require(row.child("actor").identity() in bodies and row.child("current_replacement").flag() and row.child("different_instance").flag()
                and row.child("restored").flag() and not row.child("nested_returned").flag()
                and row.child("nested_input").number(5) == 0 and native_value_equal(row.child("before").value, row.child("after").value)
                and row.child("replacement").child("hunterId").identity() == row.child("before").child("hunterId").identity(),
                "Missing actual A-to-B-to-A owner observation")
        require(admissions[0]["started_tick"] <= row.child("game_time").tick() < successful["started_tick"], "Replaced owner observation is not in the earlier match")
        retired = by_phase["owner-retired"]
        for i, name in enumerate(("first", "second")):
            require(native_value_equal(growth(retired.child(name)).value, growth(initial[i]).value), "Invalidated/cancelled practice banked a source")
        old = tournament(retired.child("tournament").text(32 * 1024 * 1024))
        cancelled, = [e for e in old["events"] if e["id"] == admissions[0]["event"]]
        require(cancelled["status"] == "CANCELLED" and admissions[0]["event"] != successful["event"], "Fresh control reused an old original event")
    for row in inputs:
        if row.child("kind").text(64) != "controlled_original_ring_out": continue
        row.fields({"kind", "game_time", "body_before", "request_x", "request_y", "request_z", "body_after"})
        who, _, _ = body(row.child("body_before")); body(row.child("body_after"), who)
        require(who in bodies and row.child("request_y").number() == 0 and successful["started_tick"] + 40 <= row.child("game_time").tick() <= sources[0]["completed_tick"],
                "Undisclosed vertical or premature terminal control")
        before = row.child("body_before").child("Pos").rows(3, 3); after = row.child("body_after").child("Pos").rows(3, 3)
        for axis, a, b in zip(("x", "y", "z"), before, after):
            require(abs((a.number() + row.child("request_" + axis).number()) - b.number()) < 1e-8, "Original collision movement refused its declared endpoint")
        arena = successful["arena"]
        require(abs(after[0].number() - (arena["x"] + .5)) > arena["radius"] + .5
                or abs(after[2].number() - (arena["z"] + .5)) > arena["radius"] + .5, "Declared terminal input stayed inside original ring")
    lesson = check_lesson(root.child("lesson"), sources[0]) if journey == "EARNED" else None
    reopened = by_phase["reopened"]
    require(reopened.child("game_time").tick() >= sources[0]["completed_tick"] + successful["rules"]["recoveryTicks"], "Original medical release was skipped")
    for name in ("first", "second", "teacher"):
        disk = root.child("native_reopened_" + name); expected_profile = reopened.child(name)
        require(disk.child("hunterId").identity() == expected_profile.child("hunterId").identity()
                and native_value_equal(growth(disk).value, growth(expected_profile).value), "Original factory reopen lost canonical growth/source")
        for field in ("trainingSessions", "marketGold", "combatFatigue"):
            require(disk.child(field).value == expected_profile.child(field).value, "Original factory reopen changed paid resources")
    require(root.child("reopened_tournament").text(32 * 1024 * 1024) == reopened.child("tournament").text(32 * 1024 * 1024), "Original tournament factory reopen changed terminal state")
    return {"journey": journey, "hunters": owners[:2], "instructor": owners[2], "admissions": admissions, "original_terminal": resolved,
            "paid_events": sorted(payments), "useful_paid_hp_writes": useful, "terminal_sources": sources,
            "lesson": lesson, "paused_consumed": journey == "PAUSED", "owner_invalidity_then_fresh": journey == "OWNER"}


def original_files(directory: Path, proof: View) -> dict:
    folder = directory / "original-owner"
    require(folder.is_dir() and not folder.is_symlink(), "Missing untouched original SavedData files")
    files = {}
    for name in ("hunter_society.dat", "huntersgates_tournaments.dat"):
        path = relative_file(folder, name); raw = bounded(path, 16 * 1024 * 1024)
        parser = OriginalOwners(raw); value = View(parser.root(), parser.types).child("data")
        files[name] = {"sha256": hashlib.sha256(raw).hexdigest(), "bytes": len(raw)}
        if name.startswith("hunter_society"):
            profiles = value.child("hunters").rows(0, 30_000)
            for part in ("first", "second", "teacher"):
                reopened = proof.child("native_reopened_" + part); hunter = reopened.child("hunterId").identity()
                matches = [p for p in profiles if p.child("hunterId").identity() == hunter]
                require(len(matches) == 1 and native_value_equal(growth(matches[0]).value, growth(reopened).value), "Actual original file differs from its reopened growth/source")
                for field in ("trainingSessions", "marketGold", "combatFatigue"):
                    require(matches[0].child(field).value == reopened.child(field).value, "Actual original file changed native payment state")
        else:
            value.fields({"schema", "state_json"}); value.child("schema").integer(1, 1); encoded = value.child("state_json")
            encoded.kind(7)
            require(bytes(encoded.value).decode("utf-8") == proof.child("reopened_tournament").text(32 * 1024 * 1024), "Actual original tournament file differs from reopened terminal JSON")
    return files


def required_sources() -> set[str]:
    core = ("society/NativeSparringReceipt", "society/NativeSparringCodec", "society/NativeDisciplineTalents", "society/NativeDisciplineCodec",
            "society/NativeGrowthState", "society/NativeGrowthCodec", "society/NpcGrowthProfile", "society/NpcGrowthLedger",
            "society/NativeEvolutionState", "society/NativeSocietyGrowthBridge", "society/SocietyServicesStorage",
            "society/NativeSocietyPowerBridge", "society/NativePowerCodec", "society/NativePowerState", "society/life/LifeService",
            "society/life/NativeLessonEvidence", "society/NativePaidLessonReceipt", "tournament/NativeSparringEvidence", "tournament/TournamentService",
            "tournament/TournamentState", "tournament/TournamentCodec", "tournament/TournamentSavedData", "tournament/TournamentArena",
            "tournament/TournamentSocietyBridge", "society/mixin/NativeSparringHitMixin", "society/mixin/NativeSparringDamageMixin",
            "platform/PowerTargets", "platform/PowerEngine", "power/NativeCastCommits", "platform/PowerCatalog")
    tests = ("NativeSocietySparringGameTests", "NativeSocietyTournamentGameTests", "NativeSocietyLifeGameTests", "PvpBatchFixture",
             "mixin/NativeSparringHitObservationMixin", "mixin/NativeSparringHealthObservationMixin", "mixin/NativeSparringCastObservationMixin",
             "mixin/NativeSparringBoutObservationMixin")
    return {"addon/src/main/java/com/huntersandgates/" + n + ".java" for n in core} | {
        "addon/src/gameTest/java/com/huntersandgates/test/" + n + ".java" for n in tests} | {
        CATALOGUE, "addon/src/main/resources/huntersgates.society.mixins.json",
        "addon/src/gameTest/resources/huntersgates.game_test.sparring.mixins.json", "addon/src/gameTest/resources/META-INF/neoforge.mods.toml",
        "addon/build.gradle", "tools/verify_native_sparring.py", "tools/verify_native_mana_integrity.py", "tools/verify_offline_calendar_restart.py",
        "tools/capture_infinite_evolution_checkpoint.py", "tests/test_native_sparring_evidence.py"}


def native_providers(data: dict, repository: Path) -> dict:
    """Always bind the two real owners; retain a complete local inventory check when supplied."""
    pinned = {name: digest(relative_file(repository, name)) for name in PROVIDERS}
    require(pinned == PROVIDERS, "Original pinned native providers changed")
    jars = None
    if "all_local_native_jars" in data:
        jars = hash_map(data["all_local_native_jars"], "native providers")
        actual = {p.relative_to(repository).as_posix(): digest(relative_file(repository, p.relative_to(repository).as_posix()))
                  for p in sorted((repository / "addon/.runtime-libs").glob("*.jar"))}
        require(actual == jars and all(jars.get(name) == checksum for name, checksum in PROVIDERS.items()),
                "Original native provider inventory changed after capture")
    return {"pinned_native_provider_sha256": pinned, "native_jar_inventory_count": len(jars) if jars is not None else None}


def source_bindings(manifest: Path, repository: Path, expected: str, snapshot: Path | None = None) -> dict:
    raw = bounded(manifest, 16 * 1024 * 1024)
    require(hashlib.sha256(raw).hexdigest() == sha(expected), "Original pre-native source manifest changed")
    data = strict_json(raw)
    require(type(data.get("schema")) is int and data.get("schema") == 1 and data.get("source_mode") in {"working_tree_diagnostic", "published_commit"}
            and re.fullmatch(r"[0-9a-f]{40}", data.get("head", "")) is not None, "Unknown original source binding")
    require(("files" in data) != ("source_files" in data), "Ambiguous source mapping")
    sources = hash_map(data.get("files", data.get("source_files")), "original source")
    required = required_sources(); require(required <= sources.keys(), "Missing original producer/reader source binding")
    repository = repository.resolve(); bound = {}
    for name in sorted(required):
        root = snapshot if snapshot is not None and (snapshot / name).exists() else repository
        require(digest(relative_file(root, name)) == sources[name], "Bound original producer changed: " + name)
        bound[name] = sources[name]
    class_roots = ["addon/build/classes/java/main", "addon/build/classes/java/gameTest-" + PROFILE]
    resource_roots = ["addon/build/resources/main", "addon/build/resources/gameTest"]
    require(data.get("runtime_profile") == PROFILE and data.get("class_roots") == class_roots and data.get("resource_roots") == resource_roots,
            "Wrong original actual runtime outputs")
    classes = hash_map(data.get("compiled_files"), "compiled inputs"); resources = hash_map(data.get("processed_resources"), "processed resources")
    required_classes = {class_roots[0] + "/com/huntersandgates/" + c + ".class" for c in
                        ("tournament/NativeSparringEvidence", "society/NativeSparringReceipt", "society/mixin/NativeSparringHitMixin", "society/mixin/NativeSparringDamageMixin")}
    required_classes |= {class_roots[1] + "/com/huntersandgates/test/" + c + ".class" for c in
                         ("NativeSocietySparringGameTests", "mixin/NativeSparringHitObservationMixin", "mixin/NativeSparringHealthObservationMixin",
                          "mixin/NativeSparringCastObservationMixin", "mixin/NativeSparringBoutObservationMixin")}
    require(required_classes <= classes.keys(), "Missing actual compiled source/observation candidates")
    require(current_inventory(repository, class_roots, classes=True) == classes
            and current_inventory(repository, resource_roots, classes=False) == resources, "Original compiled/resource inputs changed")
    for name in (CATALOGUE, "addon/src/main/resources/huntersgates.society.mixins.json", "addon/src/gameTest/resources/huntersgates.game_test.sparring.mixins.json"):
        compiled = name.replace("addon/src/", "addon/build/").replace("/resources/", "/resources/")
        compiled = compiled.replace("addon/build/main/resources/", "addon/build/resources/main/").replace("addon/build/gameTest/resources/", "addon/build/resources/gameTest/")
        require(resources.get(compiled) == sources[name], "Runtime substituted an authored resource")
    providers = native_providers(data, repository)
    if data["source_mode"] == "published_commit":
        from capture_infinite_evolution_checkpoint import source_state
        require(source_state(repository, data["head"]) == sources, "Published source claim does not match clean HEAD")
    return {"manifest_sha256": expected, "mode": data["source_mode"], "head": data["head"], "required_original_sources": bound,
            "compiled_inputs": len(classes), "processed_resources": len(resources), "all_current_inputs_unchanged": True, **providers}


def native_xml(path: Path, journeys: tuple[str, ...]) -> dict:
    raw = bounded(path, 8 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unsafe original XML")
    cases = {}
    for row in ET.fromstring(raw).iter("testcase"):
        name = row.get("name", "").lower()
        for journey in journeys:
            wanted = CASES[journey].lower()
            if name == wanted or name.endswith("." + wanted):
                require(journey not in cases and not any(row.find(k) is not None for k in ("failure", "error", "skipped")), "Required original native case failed/skipped/duplicated")
                seconds = float(row.get("time", "nan")); require(math.isfinite(seconds) and seconds > 0, "Missing native elapsed duration")
                cases[journey] = {"name": row.get("name"), "seconds": seconds}
    require(set(cases) == set(journeys), "Missing actual native sparring cases")
    return {"sha256": hashlib.sha256(raw).hexdigest(), "cases": cases}


def verify(directory: Path, source_manifest: Path, expected_source: str, repository: Path, xml: Path,
           journeys: tuple[str, ...] = tuple(CASES), snapshot: Path | None = None) -> dict:
    require(1 <= len(journeys) <= 3 and len(set(journeys)) == len(journeys) and set(journeys) <= CASES.keys(), "Unknown/duplicate requested journeys")
    source = source_bindings(source_manifest, repository, expected_source, snapshot)
    catalogue_path = snapshot / CATALOGUE if snapshot is not None and (snapshot / CATALOGUE).exists() else repository / CATALOGUE
    raw_catalogue = bounded(catalogue_path, 4 * 1024 * 1024); catalogue_sha = hashlib.sha256(raw_catalogue).hexdigest()
    catalogue = {r["id"]: r for r in strict_json(raw_catalogue)["abilities"]}
    require(all(k in catalogue for k in TECHNIQUES), "Missing original Fire definitions")
    require(directory.is_dir() and not directory.is_symlink(), "Missing original proof directory")
    folders = sorted(directory.iterdir()); require(len(folders) == len(journeys), "Exactly the requested original journey directories are required")
    results = []
    for folder in folders:
        require(folder.is_dir() and not folder.is_symlink(), "Foreign/linked original journey directory")
        path = relative_file(folder, "proof.nbt"); raw = bounded(path, 8 * 1024 * 1024); parser = NativeProof(raw); value = parser.root()
        result = verify_proof(value, parser.types, catalogue, catalogue_sha)
        result.update(proof_sha256=hashlib.sha256(raw).hexdigest(), directory=folder.name, bytes=len(raw),
                      original_files=original_files(folder, View(value, parser.types)))
        results.append(result)
    require({r["journey"] for r in results} == set(journeys) and len({h for r in results for h in r["hunters"]}) == 2 * len(journeys), "Reused/missing original native journey owners")
    events = [p for r in results for p in r["paid_events"]]
    require(len(events) == len(set(events)), "Paid source was reused between original journeys")
    return {"schema": 1, "result": "PASS", "complete_three_case_acceptance": set(journeys) == set(CASES),
            "source": source, "native_xml": native_xml(xml, journeys), "catalogue_sha256": catalogue_sha, "observations": results,
            "reader_sha256": digest(Path(__file__)), "limits": [
                "Initial family, level, continued adoption, mentor and funds are disclosed prerequisites, not newly earned acquisition.",
                "A collision-checked native ring-out input bounds termination; no movement/pathfinding learning is claimed.",
                "Java object/holder/session identity is an in-process source-bound observation. Serialized NBT establishes values only.",
                "Actual HP writes authenticate useful outcomes; this reader does not reconstruct every installed damage listener.",
                "The original file factories reopen ordinary saved owners in one JVM; cross-file crash atomicity and second-JVM recovery are not claimed.",
                "Only Fire ARCANE practice and its subsequent original lesson consumer are qualified, not research, other disciplines, variants or breakthroughs.",
            ]}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--proof-dir", required=True, type=Path); parser.add_argument("--source-manifest", required=True, type=Path)
    parser.add_argument("--expected-source-sha256", required=True); parser.add_argument("--repository", required=True, type=Path)
    parser.add_argument("--xml", required=True, type=Path); parser.add_argument("--journeys", nargs="+", choices=tuple(CASES), default=tuple(CASES))
    parser.add_argument("--source-snapshot", type=Path); parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = verify(args.proof_dir, args.source_manifest, args.expected_source_sha256, args.repository, args.xml, tuple(args.journeys), args.source_snapshot)
    output = json.dumps(result, indent=2, sort_keys=True, allow_nan=False) + "\n"
    if args.output: args.output.parent.mkdir(parents=True, exist_ok=True); args.output.write_text(output)
    print(output, end=""); return 0


if __name__ == "__main__":
    raise SystemExit(main())
