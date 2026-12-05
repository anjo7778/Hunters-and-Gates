#!/usr/bin/env python3
"""Independently verify original native finite-ecology and recovery evidence.

This verifier decodes original compressed NBT, interval arithmetic, terminal
proofs, native calendar projections, and the disclosed one-colony binary
ecology fixture. JSON success flags or rewritten checksums cannot substitute
for those original persisted facts.
"""
from __future__ import annotations

import argparse
from copy import deepcopy
from fractions import Fraction
import hashlib
import json
from pathlib import Path
import re
import struct
import uuid

from verify_offline_calendar_restart import (NbtReader, bounded, digest, identifier, instant,
                                             require, sha, verify_manifest)

STAGES = ("capture", "install-crash", "resume", "reopen", "disable")
EXITS = {"capture": 0, "install-crash": 88, "resume": 89, "reopen": 0, "disable": 0}
STATUSES = {stage: "passed" for stage in STAGES}
STATUSES.update({"install-crash": "interrupted_after_native_install", "resume": "interrupted_after_completed_recovery"})
OWNERS = ("level", "gameplay", "batch", "clock", "monster", "growth", "society")
DOMAINS = ["calendar", "monster_ecology"]
SETTINGS = {"enabled": 1, "daylight": 60, "night": 35, "sunrise": 5, "sunset": 5}
DIFFICULTY_MODES = ("STATIC", "NATURAL", "DYNAMIC", "NATURAL_DYNAMIC", "CATACLYSMIC_V1")
PARTICIPANT_FILES = {"huntersgates_living_time.dat", "huntersgates_monster_society.dat",
                     "huntersgates_offline_calendar_gameplay.nbt", "huntersgates_offline_calendar_batch.nbt",
                     "huntersgates_offline_calendar_audit.nbt"}


def read_nbt(path: Path) -> tuple[dict, dict]:
    reader = NbtReader(bounded(path, 32 * 1024 * 1024), level=True)
    root = reader.root()
    return root, reader.types


def fbits(value: float) -> int:
    return struct.unpack(">i", struct.pack(">f", value))[0]


def native_digest(root: dict, types: dict, prefix: tuple = ()) -> str:
    """Independent encoder for the pinned native canonical CompoundTag digest.

    The native helper inserts sorted keys into Java's default HashMap before
    NbtIo writes it. Reproduce its actual bucket order, rather than incorrectly
    treating its encoded order as lexical. This fixture refuses tree buckets;
    all qualified original keys use ordinary bounded buckets.
    """
    def units(value: str) -> list[int]:
        raw = value.encode("utf-16-be", "surrogatepass")
        return [int.from_bytes(raw[i:i + 2], "big") for i in range(0, len(raw), 2)]

    def utf(value: str) -> bytes:
        encoded = bytearray()
        for unit in units(value):
            if 0 < unit < 128: encoded.append(unit)
            elif unit < 2048: encoded.extend((0xC0 | unit >> 6, 0x80 | unit & 63))
            else: encoded.extend((0xE0 | unit >> 12, 0x80 | unit >> 6 & 63, 0x80 | unit & 63))
        require(len(encoded) <= 65535, "Oversized native digest string")
        return struct.pack(">H", len(encoded)) + encoded

    def spread(value: str) -> int:
        code = 0
        for unit in units(value): code = (31 * code + unit) & 0xFFFFFFFF
        return code ^ (code >> 16)

    def order(value: dict) -> list[str]:
        require(len(value) <= 1024 and all(type(key) is str for key in value), "Unsupported native digest compound")
        inserted, capacity, buckets = [], 16, {}
        for key in sorted(value, key=units):
            inserted.append(key); bucket = buckets.setdefault(spread(key) & (capacity - 1), []); bucket.append(key)
            if len(bucket) > 8:
                require(capacity < 64, "Native fixture digest does not support tree buckets")
                capacity *= 2
            if len(inserted) > capacity * 3 // 4: capacity *= 2
            buckets = {}
            for prior in inserted: buckets.setdefault(spread(prior) & (capacity - 1), []).append(prior)
        require(all(len(bucket) <= 8 for bucket in buckets.values()), "Ambiguous native digest bucket order")
        return [key for index in sorted(buckets) for key in buckets[index]]

    def payload(value, path: tuple, kind: int) -> bytes:
        require(types.get(path) == kind and len(path) <= 64, "Original native digest tag type is missing")
        if kind in (1, 2, 3, 4, 5, 6):
            return struct.pack(">" + {1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[kind], value)
        if kind == 8: return utf(value)
        if kind in (7, 11, 12):
            require(type(value) is tuple and len(value) <= 1_000_000, "Invalid native digest array")
            code = {7: "b", 11: "i", 12: "q"}[kind]
            return struct.pack(">i", len(value)) + b"".join(struct.pack(">" + code, item) for item in value)
        if kind == 9:
            require(type(value) is list and len(value) <= 100_000, "Invalid native digest list")
            child = types[(*path, "0")] if value else 0
            return struct.pack(">Bi", child, len(value)) + b"".join(payload(item, (*path, str(i)), child) for i, item in enumerate(value))
        require(kind == 10 and type(value) is dict, "Invalid native digest compound")
        result = bytearray()
        for key in order(value):
            child_path = (*path, key); child = types[child_path]
            result.extend(bytes((child,)) + utf(key) + payload(value[key], child_path, child))
        result.append(0); return bytes(result)

    encoded = b"\x0a\x00\x00" + payload(root, prefix, 10)
    require(len(encoded) <= 1024 * 1024, "Native fixture digest exceeds its disclosed bound")
    return hashlib.sha256(encoded).hexdigest()


def proof_digest(root: dict, *, longs: set[str] = frozenset()) -> str:
    types = {}
    def visit(value, path=()):
        if type(value) is dict:
            types[path] = 10
            for key, item in value.items(): visit(item, (*path, key))
        elif type(value) is list:
            types[path] = 9
            for i, item in enumerate(value): visit(item, (*path, str(i)))
        elif type(value) is str: types[path] = 8
        elif type(value) is bool: types[path] = 1
        elif type(value) is int: types[path] = 4 if len(path) == 1 and path[0] in longs else 3
        else: raise ValueError("Unsupported native protection proof field")
    visit(root); return native_digest(root, types)


def solar_digest(level: dict) -> str:
    data = level["Data"]
    root = {"schema": 1, "world_seed": 606, "game_time": data["Time"], "day_time": data["DayTime"],
            "fraction": data["neoDayTimeFraction"], "rate": data["neoDayTimePerTick"]}
    types = {(): 10, ("schema",): 3, ("world_seed",): 4, ("game_time",): 4,
             ("day_time",): 4, ("fraction",): 5, ("rate",): 5}
    return native_digest(root, types)


def protection_fingerprint(level: dict, types: dict, inventory: dict) -> str:
    require(set(inventory) == {"player_directory", "files"} and type(inventory["player_directory"]) is bool
            and type(inventory["files"]) is dict and len(inventory["files"]) <= 32,
            "Original bounded protected-file inventory is missing")
    require("Player" not in level["Data"], "The disclosed ordinary dedicated fixture cannot invent an integrated player")
    invariant = deepcopy(level)
    for field in ("DayTime", "neoDayTimeFraction", "neoDayTimePerTick", "LastPlayed"):
        require(field in invariant["Data"], "Original protected native metadata field is missing")
        del invariant["Data"][field]
    players = {"schema": 1, "player_directory": inventory["player_directory"],
               "files": [{"name": "level.dat", "sha256": native_digest(invariant, types)}]}
    files = []
    for name, checksum in sorted(inventory["files"].items()):
        require(name not in PARTICIPANT_FILES and re.fullmatch(r"[a-z0-9_]+\.(?:dat(?:_old)?|nbt)", name) is not None,
                "Original protected-file inventory contains an invalid or selected owner")
        files.append({"name": name, "sha256": sha(checksum)})
    return proof_digest({"schema": 1, "seed": 606, "players": proof_digest(players), "files": files, "incidents": []}, longs={"seed"})


def position(tag: dict, *, clock: bool = False) -> Fraction:
    day = "solar_day" if clock else "day"
    require(set(tag) == {day, "phase", "numerator", "denominator"} and tag[day] == 0 and tag["phase"] == "NIGHT",
            "This native fixture must retain its original solar day and night phase")
    for key in ("numerator", "denominator"):
        require(type(tag[key]) is str and re.fullmatch(r"0|[1-9][0-9]*", tag[key]) is not None
                and len(tag[key]) <= 78, "Invalid original calendar fraction")
    n, d = int(tag["numerator"]), int(tag["denominator"])
    require(0 <= n < d and Fraction(n, d).numerator == n and Fraction(n, d).denominator == d,
            "Noncanonical calendar position")
    return 13_000 + Fraction(n, d) * 10_000


def compare_without_last_played(left: dict, right: dict) -> None:
    a, b = deepcopy(left), deepcopy(right)
    prior = a["Data"].pop("LastPlayed"); later = b["Data"].pop("LastPlayed")
    require(type(prior) is int and type(later) is int and 0 < prior <= later and a == b,
            "Native startup changed original metadata beyond its LastPlayed timestamp")


def compare_non_solar(left: dict, right: dict) -> None:
    a, b = deepcopy(left), deepcopy(right)
    for key in ("DayTime", "neoDayTimePerTick", "neoDayTimeFraction"):
        require(key in a["Data"] and key in b["Data"], "Missing native solar field")
        del a["Data"][key]; del b["Data"][key]
    require(a == b, "Offline recovery changed unrelated original world metadata")


def native_clock(root: dict, level: dict | None = None) -> dict:
    require(set(root) == {"data", "DataVersion"} and type(root["DataVersion"]) is int, "Wrong original clock SavedData envelope")
    data = root["data"]
    require(set(data) == {"schema", "world_seed", "epoch", "settings_revision", "settings", "position",
                          "last_game_time", "last_day_time", "pause_reason", "ecology", "native_baseline"}
            and data["schema"] == 1 and data["world_seed"] == 606 and data["settings_revision"] == 1
            and data["pause_reason"] == "NONE", "Invalid original enabled Living Time record")
    identifier(data["epoch"])
    require(data["settings"] == {"enabled": 1, "daylight_minutes": 60, "night_minutes": 35,
                                 "sunrise_minutes": 5, "sunset_minutes": 5}, "Selected clock durations were changed")
    point = position(data["position"], clock=True)
    require(data["last_game_time"] >= 63 * 24_000 and data["last_day_time"] == int(point)
            and data["ecology"]["day"] == 63 and data["ecology"]["civil_day"] == 0
            and data["ecology"]["calendar_driven"] == 1
            and data["ecology"]["game_time"] == data["last_game_time"], "Native clock and ecology anchor diverged")
    if level is not None:
        native = level["Data"]
        require(native["Time"] == data["last_game_time"] and native["DayTime"] == int(point)
                and fbits(native["neoDayTimePerTick"]) == fbits(10_000 / 42_000)
                and fbits(native["neoDayTimeFraction"]) == fbits(float(point - int(point))),
                "Native level date/fraction/rate do not match the exact original clock position")
    return data


def prepared_owner_images(images: list, before: dict, after: dict) -> None:
    """Tie the durable prepared transaction to the original owners at its crash seam."""
    def native_time(level: dict) -> dict:
        data = level["Data"]
        return {"schema": 1, "world_seed": 606, "game_time": data["Time"], "day_time": data["DayTime"],
                "fraction": data["neoDayTimeFraction"], "rate": data["neoDayTimePerTick"]}

    require(len(images) == 3 and len({image["id"] for image in images}) == 3,
            "Prepared transaction must retain exactly its three original owners")
    for image in images:
        identity = image["id"]
        if identity == "calendar_native":
            original, installed = native_time(before["level"]), native_time(after["level"])
        elif identity == "calendar_saved":
            original, installed = before["clock"]["data"], after["clock"]["data"]
        else:
            require(re.fullmatch(r"monster_ecology_[0-9a-f]{32}", identity) is not None,
                    "Prepared transaction replaced an original native owner")
            original, installed = before["monster"]["data"], after["monster"]["data"]
        require(image["before"] == original and image["after"] == installed,
                "Prepared owner image does not match the original durable owner at the interruption seam")


def monster_difficulty(value: dict, completed_day: int) -> dict:
    require(type(value) is dict and set(value) == {"revision", "mode", "selected_after_day"}
            and type(value["revision"]) is int and 1 <= value["revision"] <= 2**63 - 1
            and type(value["mode"]) is str and value["mode"] in DIFFICULTY_MODES
            and type(value["selected_after_day"]) is int and 0 <= value["selected_after_day"] <= completed_day,
            "Invalid or future adopted monster difficulty")
    return dict(value)


def require_monster_mode(ecology: dict, selected: str) -> None:
    require(selected in DIFFICULTY_MODES and "difficulty" in ecology,
            "Native acceptance requires an actually adopted monster policy")
    require(monster_difficulty(ecology["difficulty"], ecology["completed_day"])["mode"] == selected,
            "The original native ecology did not retain the required selected mode")


class NativeEcologyReader:
    """Bounded independent reader for the disclosed original schema-11/13 fixture.

    This is intentionally not a general-world decoder. It accepts the one native
    mature colony and its bounded original expedition/campaign records, rejects
    physical leases and crises, and reads the exact final growth fields by their
    serialized offsets rather than searching for an XP string.
    """
    def __init__(self, data: bytes):
        require(0 < len(data) < 64 * 1024, "Native fixture ecology exceeds its disclosed bound")
        self.data, self.at = data, 0

    def read(self, size: int) -> bytes:
        require(0 <= size <= len(self.data) - self.at, "Truncated original native ecology")
        value = self.data[self.at:self.at + size]; self.at += size; return value

    def number(self, code: str):
        return struct.unpack(">" + code, self.read(struct.calcsize(code)))[0]

    def integer(self) -> int: return self.number("i")
    def long(self) -> int: return self.number("q")
    def flag(self) -> int:
        value = self.number("B"); require(value in (0, 1), "Invalid native boolean"); return value
    def text(self) -> str:
        size = self.number("H"); require(size <= 256, "Oversized native fixture string")
        return self.read(size).decode("ascii")
    def identity(self) -> str: return str(uuid.UUID(bytes=self.read(16)))
    def region(self) -> tuple[int, int]: return self.integer(), self.integer()
    def count(self, maximum: int = 4) -> int:
        size = self.integer(); require(0 <= size <= maximum, "Unexpected native fixture archive capacity"); return size

    def parse(self, *, allow_pending: bool = False) -> dict:
        schema = self.integer()
        require(schema in (11, 13) and self.long() == 606, "Original native schema/seed differs")
        day, pending = self.long(), self.flag()
        require(day in (63, 64) and (not pending or allow_pending and day == 63),
                "One complete original colony day is required")
        if pending: require(self.region() == (400, 400), "Foreign native planning cursor")
        require(self.count() == 1, "One original fixture colony is required")
        home = self.region(); require(home == (400, 400) and self.text() == "UNDEAD", "Wrong historical native colony")
        colony = self.identity(); founded, latest = self.long(), self.long()
        leaders, workers, guards, young = (self.integer() for _ in range(4))
        stock, habitat, development = self.integer(), self.integer(), self.integer()
        require(founded == 0 and latest == day + pending and leaders == 1 and min(workers, guards, young, stock, habitat, development) >= 0,
                "Invalid original native population/resource chronology")
        require(self.identity() == colony, "Native colony faction identity changed")
        self.integer(); self.long(); self.long(); self.long()
        require(self.flag() == 0 and self.number("B") == 1, "Unexpected rival or extra elite in historical fixture")
        individual = self.identity()
        require(self.text() == "DEATH_WARDEN" and self.long() == 56 and self.long() == -1, "Original earned native champion changed")
        # Existing bounded missions and original raid archive.
        for _ in range(2):
            for _ in range(self.count()):
                self.region(); self.region(); self.identity(); self.text(); self.text(); self.long(); self.long()
                self.text(); self.long(); self.long(); self.text(); self.read(3)
        require(self.count() == 0, "The one-colony fixture cannot invent diplomacy")
        require(self.long() == 1 and self.count() == 0 and self.count() == 0, "Native physical leases or sightings were fabricated")
        require(self.count() == 1 and self.region() == home and self.identity() == individual
                and self.text() == "EXCEPTIONAL" and self.long() == 1 and self.number("f") == 1.0,
                "Original settled champion identity/vitals changed")
        self.long()
        for _ in range(self.count()):
            self.region(); self.text()
            if self.flag(): self.region()
            self.long(); self.long(); self.integer(); self.long()
        for _ in range(self.count()):
            self.region(); self.identity(); self.integer(); self.long(); self.integer(); self.integer(); self.long()
        for _ in range(self.count()):
            self.region(); self.text(); self.integer(); self.long()
        require(self.count() == 0, "Historical fixture cannot acquire unobserved diaspora")
        for _ in range(self.count()):
            self.region(); self.integer(); self.long(); self.long()
        require(self.count() == 0, "Fixture settlement cannot invent physical fractional damage")
        require(-1 <= self.long() <= latest and self.count() == 0 and self.count() == 0 and self.count() == 0,
                "No native gate crisis, link, or witnessed territory is created by this fixture")
        require(self.count() == 0, "Offline practice cannot fabricate a native objective or kill receipt")
        require(self.count() == 1 and self.identity() == individual and self.region() == home and self.flag() == 1,
                "Canonical growth belongs to the original champion")
        level, xp = self.text(), self.text(); fraction = self.integer()
        observed, objective, practices, victories = self.long(), self.long(), self.long(), self.long()
        difficulty = None
        if schema == 13:
            require(self.count() == 0, "This original undead fixture cannot invent route adaptation")
            difficulty = monster_difficulty({"revision": self.long(), "mode": self.text(),
                                            "selected_after_day": self.long()}, day)
        require(self.at == len(self.data) and level == "1" and xp in ("0", "30") and fraction == 0
                and observed == latest and objective == 0 and practices in (0, 1) and victories == 0,
                "Native progression fields are inconsistent or trailing bytes were injected")
        paid_practice = latest == 64 and (difficulty is None or difficulty["selected_after_day"] == 64
                                         or difficulty["mode"] in ("NATURAL", "NATURAL_DYNAMIC", "CATACLYSMIC_V1"))
        require((xp, practices) == (("30", 1) if paid_practice else ("0", 0)),
                "Actual native XP/practice does not match its one committed ecological day and adopted policy")
        result = {"completed_day": day, "population": leaders + workers + guards + young, "stock": stock,
                "individual": individual, "level": level, "xp": xp, "practices": practices,
                "victories": victories, "objective_sequence": objective, "physical_leases": 0, "pending": bool(pending)}
        if difficulty is not None: result["difficulty"] = difficulty
        return result


def ecology_planning_wrapper(root: dict, types: dict | None = None) -> dict:
    """Decode the one-colony fixture's actual bounded v1/v2 intermediate plan.

    Ready after-images remain the original native owner. An unfinished plan
    instead carries this exact request, its paid work prefix and native cursor.
    """
    common = {"version", "mode", "ecologySelected", "baseEcologyDay", "targetEcologyDay",
              "growthEnabled", "totalWorkUnits", "nativeOwner"}
    policy = {"difficultyRevision", "difficultyMode", "difficultyAfterDay"}
    require(type(root) is dict and type(root.get("version")) is int and root["version"] in (1, 2)
            and set(root) == (common if root["version"] == 1 else common | policy),
            "Unknown or widened native ecology planning wrapper")
    require(root["mode"] == "LIMITED" and type(root["ecologySelected"]) is int and root["ecologySelected"] == 1
            and type(root["growthEnabled"]) is int and root["growthEnabled"] == 1,
            "Unselected or invalid native ecology planning policy")
    for field in ("baseEcologyDay", "targetEcologyDay", "totalWorkUnits"):
        require(type(root[field]) is int and 0 <= root[field] <= 2**63 - 1, "Invalid native ecology work counter")
    base, target, work = root["baseEcologyDay"], root["targetEcologyDay"], root["totalWorkUnits"]
    require(63 <= base <= target <= 64 and work <= 2, "Planning request exceeds the disclosed native fixture")
    owner = root["nativeOwner"]
    require(type(owner) is dict and set(owner) == {"schema", "state"} and type(owner["schema"]) is int
            and owner["schema"] == 1 and type(owner["state"]) is tuple and 0 < len(owner["state"]) < 64 * 1024
            and all(type(value) is int and -128 <= value <= 127 for value in owner["state"]),
            "Planning wrapper lost the bounded original native owner")
    ecology = NativeEcologyReader(bytes(value & 255 for value in owner["state"])).parse(allow_pending=True)
    require(base <= ecology["completed_day"] <= target
            and (not ecology["pending"] or ecology["completed_day"] < target)
            and work == 2 * (ecology["completed_day"] - base) + int(ecology["pending"]),
            "Native planning cursor differs from its exact paid work prefix")
    difficulty = None
    if root["version"] == 2:
        difficulty = monster_difficulty({"revision": root["difficultyRevision"], "mode": root["difficultyMode"],
                                        "selected_after_day": root["difficultyAfterDay"]}, base)
    require(ecology.get("difficulty") == difficulty, "Planning wrapper changed the native adopted policy")
    if types is not None:
        expected = {(): 10, ("version",): 3, ("mode",): 8, ("ecologySelected",): 1, ("growthEnabled",): 1,
                    ("baseEcologyDay",): 4, ("targetEcologyDay",): 4, ("totalWorkUnits",): 4,
                    ("nativeOwner",): 10, ("nativeOwner", "schema"): 3, ("nativeOwner", "state"): 7}
        if difficulty is not None: expected.update({("difficultyRevision",): 4, ("difficultyMode",): 8, ("difficultyAfterDay",): 4})
        require(types == expected, "Native ecology wrapper changed an original NBT field type")
    return ecology


def native_ecology(root: dict) -> tuple[dict, str]:
    require(set(root) == {"data", "DataVersion"} and set(root["data"]) == {"schema", "state"}
            and root["data"]["schema"] == 1 and type(root["data"]["state"]) is tuple,
            "Original native ecology SavedData envelope is missing")
    raw = bytes(value & 255 for value in root["data"]["state"])
    return NativeEcologyReader(raw).parse(), hashlib.sha256(raw).hexdigest()


def gameplay(root: dict, types: dict | None = None) -> dict:
    require(set(root) in ({"schema", "revision", "configuration_revision", "configuration", "journal"},
                          {"schema", "revision", "configuration_revision", "configuration", "journal", "departure"})
            and root["schema"] == 1 and 0 <= root["configuration_revision"] <= root["revision"], "Wrong native gameplay envelope")
    config = root["configuration"]
    require(config in ({"mode": "LIMITED", "cap": "0.001", "domains": DOMAINS},
                       {"mode": "DISABLED", "domains": []}), "Explicit selected finite gameplay configuration changed")
    journal = root["journal"]; identifier(journal.get("journal"))
    sequence, status = journal.get("sequence"), journal.get("status")
    require(journal.get("seed") == 606 and status in ("EMPTY", "STOPPED", "PENDING", "APPLIED"), "Unexpected gameplay receipt or world")
    fixed = {"schema", "seed", "journal", "sequence", "status"}
    if status == "EMPTY":
        require(journal["schema"] == 1 and sequence == 0 and set(journal) == fixed and "departure" not in root,
                "Enabling must not fabricate an old stopped interval")
        return journal
    require(sequence in (1, 2) and "departure" in root, "Unexpected genuine operation sequence")
    fields = fixed | {"departure"} | ({"prior_through"} if sequence == 2 else set())
    if status in ("PENDING", "APPLIED"): fields |= {"first_return", "proposal"}
    if status == "APPLIED": fields |= {"resolution"}
    require(set(journal) == fields and journal["schema"] == (2 if status == "APPLIED" else 1), "Wrong original journal schema/fields")
    frozen = root["departure"]
    require(set(frozen) == {"configuration_revision", "domains", "monster_growth", "growth_revision", "ecology_day",
                           "native_game_time", "ecology_sha256", "living_time_sha256", "native_solar_sha256", "protection_sha256"}
            and frozen["domains"] == DOMAINS and frozen["monster_growth"] == 1 and frozen["growth_revision"] == 1
            and frozen["ecology_day"] == (63 if sequence == 1 else 64)
            and frozen["configuration_revision"] == 0 and frozen["native_game_time"] >= 63 * 24_000,
            "Frozen native configuration, ecology anchor, or original source clock changed")
    for field in ("ecology_sha256", "living_time_sha256", "native_solar_sha256", "protection_sha256"): sha(frozen[field])
    stop = journal["departure"]
    require(set(stop) == {"operation", "stopped_at", "epoch", "revision", "position", "settings", "mode", "cap"}
            and stop["revision"] == 1 and stop["settings"] == SETTINGS and stop["mode"] == "LIMITED"
            and stop["cap"] == "0.001", "Original explicit cap, epoch, or clock settings were changed")
    identifier(stop["epoch"]); identifier(stop["operation"])
    operation = uuid.UUID(bytes=hashlib.md5(("huntersgates:offline:v1:" + journal["journal"] + ":" + str(sequence)).encode()).digest(), version=3)
    require(stop["operation"] == str(operation), "Offline operation identity does not belong to the original monotonic journal")
    departed = position(stop["position"])
    require(departed == Fraction(17_999) + (sequence - 1) * Fraction(500, 21), "Wrong original calendar departure boundary")
    departure_ns = instant(stop["stopped_at"])
    if sequence == 2: require(instant(journal["prior_through"]) <= departure_ns, "A new genuine stop overlaps an already consumed absence")
    if status in ("PENDING", "APPLIED"):
        ticks, remainder = divmod(instant(journal["first_return"]) - departure_ns, 50_000_000)
        proposal = journal["proposal"]
        require(ticks > 100 and set(proposal) == {"observed_ticks", "admitted_ticks", "excluded_ticks", "excluded_subtick_ns", "end"}
                and proposal["observed_ticks"] == ticks and proposal["admitted_ticks"] == 100
                and proposal["excluded_ticks"] == ticks - 100 and proposal["excluded_subtick_ns"] == remainder
                and position(proposal["end"]) == departed + Fraction(500, 21),
                "Original wall interval was resampled, over-admitted, lost, or incorrectly projected")
        if status == "APPLIED":
            terminal = journal["resolution"]
            require(set(terminal) == {"disposition", "batch_revision", "committed_ticks", "cancelled_ticks", "excluded_ticks",
                                      "excluded_subtick_ns", "reason", "required_owners", "committed_owner_sha256"}
                    and terminal["disposition"] == "COMPLETED" and terminal["committed_ticks"] == 100
                    and terminal["cancelled_ticks"] == 0 and terminal["excluded_ticks"] == ticks - 100
                    and terminal["excluded_subtick_ns"] == remainder and terminal["reason"] == "",
                    "Terminal proof lost committed work, cancelled tail, or original excluded absence")
            owners = terminal["required_owners"]
            require(type(owners) is list and len(owners) == 3 and owners == sorted(set(owners))
                    and set(terminal["committed_owner_sha256"]) == set(owners), "Terminal proof omits an original native owner")
            for checksum in terminal["committed_owner_sha256"].values(): sha(checksum)
    if types is not None:
        for field in ("revision", "configuration_revision"):
            require(types.get((field,)) == 4, "Native configuration revision must remain a long")
        for field in ("seed", "sequence"):
            require(types.get(("journal", field)) == 4, "Native journal counters must remain longs")
        require(types.get(("departure", "monster_growth")) == 1 and types.get(("departure", "native_game_time")) == 4,
                "Frozen native policy field types changed")
    return journal


def terminal_batch(root: dict, journal: dict) -> None:
    require(set(root) == {"schema", "admission", "required_owners", "revision", "committed_ticks", "disposition", "reason", "committed_owner_sha256"}
            and root["schema"] == 2, "Original durable completed batch must retain its exact terminal form")
    admission = deepcopy(journal); admission["schema"] = 1; admission["status"] = "PENDING"; terminal = admission.pop("resolution")
    require(root["admission"] == admission and root["required_owners"] == terminal["required_owners"]
            and root["revision"] == terminal["batch_revision"] and root["committed_ticks"] == terminal["committed_ticks"]
            and root["disposition"] == terminal["disposition"] and root["reason"] == terminal["reason"]
            and root["committed_owner_sha256"] == terminal["committed_owner_sha256"],
            "Original terminal batch does not exactly prove its consumed journal")


def operation_owner_names(journal: dict, frozen: dict, difficulty: dict | None = None) -> list[str]:
    """Recompute the pinned original ecology adapter's operation/policy binding.

    The original native ecology file is shared across operations, but its batch
    adapter ID freezes the complete admitted journal and policy. A second real
    departure must therefore get a different adapter ID. Reusing the first
    operation's roster would erase that protection instead of proving identity.
    """
    stop = journal["departure"]; point = stop["position"]; settings = stop["settings"]
    require(journal["status"] in ("PENDING", "APPLIED") and frozen["domains"] == DOMAINS
            and frozen["monster_growth"] in (0, 1), "Missing admitted native ecology binding")
    position_text = (f"CalendarPosition[solarDay={point['day']}, phase={point['phase']}, "
                     f"numerator={point['numerator']}, denominator={point['denominator']}]")
    settings_text = (f"LivingTimeSettings[enabled={'true' if settings['enabled'] else 'false'}, "
                     f"daylightMinutes={settings['daylight']}, nightMinutes={settings['night']}, "
                     f"sunriseMinutes={settings['sunrise']}, sunsetMinutes={settings['sunset']}]")
    policy_text = f"OfflineProgressionPolicy[mode={stop['mode']}, maximumCalendarDays={stop['cap']}]"
    departure_text = (f"Departure[operationId={stop['operation']}, stoppedAt={stop['stopped_at']}, "
                      f"clockEpoch={stop['epoch']}, settingsRevision={stop['revision']}, "
                      f"position={position_text}, settings={settings_text}, policy={policy_text}]")
    admitted_text = (f"OfflineCalendarJournal[worldSeed={journal['seed']}, journalId={journal['journal']}, "
                     f"sequence={journal['sequence']}, priorSealedThrough={journal.get('prior_through', 'null')}, "
                     f"departure={departure_text}, firstReturn={journal['first_return']}, status=PENDING]")
    if difficulty is not None: difficulty = monster_difficulty(difficulty, frozen["ecology_day"])
    version = 1 if difficulty is None else 2
    binding = (f"ecology-owner-v{version}\n1\n{admitted_text}\n{frozen['ecology_day']}\ntrue\n"
               f"{'true' if frozen['monster_growth'] else 'false'}")
    if difficulty is not None:
        binding += f"\n{difficulty['revision']}\n{difficulty['mode']}\n{difficulty['selected_after_day']}"
    ecology = "monster_ecology_" + hashlib.sha256(binding.encode("utf-8")).hexdigest()[:32]
    return ["calendar_native", "calendar_saved", ecology]


def require_operation_owners(owners: list[str], journal: dict, frozen: dict, difficulty: dict | None = None) -> None:
    require(owners == operation_owner_names(journal, frozen, difficulty),
            "Native owner roster does not bind this exact admitted operation, ecology day, growth and adopted difficulty")


def bound_departure(current: dict, original: dict, society: dict, departed_society: dict) -> None:
    require(current["journal"]["departure"] == original["journal"]["departure"]
            and current["departure"] == original["departure"],
            "Recovery replaced its own genuine departure or one of its four frozen owner fingerprints")
    require(society == departed_society,
            "Offline recovery changed the native Society owner from this operation's genuine departure")


def verify_gameplay_manifest(path: Path, repository: Path | None = None) -> dict:
    result = verify_manifest(path, repository); row = json.loads(bounded(path, 16 * 1024 * 1024))
    for suffix in ("OfflineCalendarGameplayRestartServer.java", "OfflineCalendarGameplayFixture.java", "OfflineCalendarServer.java",
                   "OfflineCalendarGameplayStore.java", "OfflineCalendarNativeMonsterOwner.java", "OfflineCalendarWorldProtection.java",
                   "OfflineCalendarGameplayObservationMixin.java", "OfflineCalendarOwnerInstallObservationMixin.java",
                   "OfflineCalendarTerminalObservationMixin.java", "huntersgates.game_test.offline_calendar.mixins.json",
                   "run_offline_calendar_gameplay.py", "verify_offline_calendar_gameplay.py", "test_offline_calendar_gameplay_evidence.py"):
        require(any(key.endswith("/" + suffix) for key in row["source_files"]), "Missing exact gameplay acceptance source: " + suffix)
    require(any(key.endswith("/OfflineCalendarGameplayRestartServer.class") for key in row["compiled_files"]),
            "Actual gameplay observer did not compile")
    return result


def verify_run(path: Path, expected_source: str | None = None, required_os: str | None = None,
               required_monster_mode: str | None = None) -> dict:
    root = path.resolve().parent; case = root / "case"; host = json.loads(bounded(path))
    require(host.get("schema") == 1 and host.get("status") == "passed"
            and re.fullmatch(r"[0-9a-f]{40}", str(host.get("source", ""))) is not None
            and host.get("source_mode") in ("exact_committed", "working_tree_diagnostic"), "Incomplete native gameplay sequence")
    if expected_source is not None:
        require(host["source_mode"] == "exact_committed" and host["source"] == expected_source, "Wrong exact committed gameplay source")
    manifest = verify_gameplay_manifest(root / "prepared-source.json")
    require(host["prepared_manifest_sha256"] == manifest["sha256"], "Host source manifest changed")
    run = identifier(host.get("run")); require((case / "offline-gameplay-run.marker").read_text().strip() == run, "Wrong original native run marker")
    rows = host.get("processes")
    require(type(rows) is list and [row.get("stage") for row in rows] == list(STAGES)
            and len({row.get("pid") for row in rows}) == 5, "Five distinct original JVMs must execute in order")
    reports, snapshots, typed, parsed, inventories, protections = {}, {}, {}, {}, {}, {}
    for row in rows:
        stage = row["stage"]; require(row.get("exit") == EXITS[stage] and row.get("timed_out") is False
                                    and 0 < row.get("wall_seconds", 0) <= 630, "Native process did not reach its required actual barrier")
        report = json.loads(bounded(case / (stage + "-result.json"))); reports[stage] = report
        require(report.get("stage") == stage and report.get("run") == run and report.get("pid") == row["pid"]
                and report.get("status") == STATUSES[stage] and report.get("seed") == 606
                and report.get("pre_level_barrier") is True, "Native gameplay observation identity or result changed")
        require(report.get("os") in ("Linux", "Windows 11", "Windows Server 2022", "Windows Server 2025", "Windows 10")
                and (required_os is None or report["os"].startswith(required_os)), "Actual native OS did not qualify the requested platform")
        require(instant(report["process_started"]) <= instant(report["observation_started"]) <= instant(report["finished"]),
                "Invalid original process chronology")
        if stage != "capture":
            previous = reports[STAGES[STAGES.index(stage) - 1]]
            require(report.get("world") == reports["capture"].get("world")
                    and report["os"] == reports["capture"]["os"]
                    and instant(previous["finished"]) <= instant(report["process_started"]),
                    "Original native world, platform, or consecutive JVM chronology changed")
        bounded(case / (stage + "-console.log"), 32 * 1024 * 1024)
        moments = ("before", "cut") if stage == "install-crash" else ("before", "ready")
        if stage in ("resume", "disable"): moments += ("terminal",)
        if stage == "disable": moments += ("disabled",)
        if stage in ("capture", "reopen", "disable"): moments += ("final_save",)
        for moment in moments:
            claims = report.get(moment); require(type(claims) is dict and set(claims) == set(OWNERS), "Missing original native owner snapshot set")
            for owner, checksum in claims.items():
                file = case / (stage + "-" + moment.replace("_", "-") + "-" + owner + (".dat" if owner == "level" else ".nbt"))
                key = stage, moment, owner
                if checksum is None:
                    require(not file.exists(), "A claimed-absent native snapshot has bytes"); snapshots[key] = None; continue
                require(digest(file) == sha(checksum), "Original native snapshot changed: " + file.name)
                # Native Society is substantial. Every retained file still gets
                # its own byte check; identical verified bytes share a detached
                # decode instead of allocating the same native records again.
                if checksum not in parsed: parsed[checksum] = read_nbt(file)
                snapshots[key], typed[key] = parsed[checksum]
            inventory = report.get("protected_" + moment)
            require(type(inventory) is dict and set(inventory) == {"player_directory", "files"}
                    and type(inventory["player_directory"]) is bool and type(inventory["files"]) is dict
                    and len(inventory["files"]) <= 32, "Missing bounded original native protection inventory")
            expected_files, total_bytes = set(), 0
            for name, checksum in inventory["files"].items():
                require(name not in PARTICIPANT_FILES and re.fullmatch(r"[a-z0-9_]+\.(?:dat(?:_old)?|nbt)", name) is not None,
                        "Invalid protected native owner name")
                file = case / (stage + "-" + moment.replace("_", "-") + "-protected-" + name + ".nbt")
                require(digest(file) == sha(checksum), "Original protected native owner changed: " + file.name)
                total_bytes += file.stat().st_size; expected_files.add(file)
            require(total_bytes <= 16 * 1024 * 1024
                    and set(case.glob(stage + "-" + moment.replace("_", "-") + "-protected-*.nbt")) == expected_files,
                    "Original protected native evidence is missing, extra, or exceeds its disclosed bound")
            for owner, name in (("society", "hunter_society.dat"), ("growth", "huntersgates_evolution_policy.dat")):
                require(inventory["files"].get(name) == claims[owner], "Protected inventory differs from its original owner snapshot")
            inventories[stage, moment] = inventory
            protections[stage, moment] = protection_fingerprint(snapshots[stage, moment, "level"], typed[stage, moment, "level"], inventory)
        stopped = stage in ("capture", "reopen", "disable")
        require(report.get("stopping_observed") is stopped and report.get("final_save_observed") is stopped,
                "Abrupt process was relabeled as a verified clean shutdown")
        if stage != "capture":
            original, _ = read_nbt(case / ("host-before-" + stage + "-level.dat"))
            compare_without_last_played(original, snapshots[stage, "before", "level"])
            require(report.get("native_reload_preserved") is True, "Original ordinary native reload was not observed")

    def snap(stage: str, moment: str, owner: str): return snapshots[stage, moment, owner]
    def journal(stage: str, moment: str): return gameplay(snap(stage, moment, "gameplay"), typed[stage, moment, "gameplay"])
    def owner_digests(stage: str, moment: str, owner_names: list[str]) -> dict:
        monster = [name for name in owner_names if re.fullmatch(r"monster_ecology_[0-9a-f]{32}", name)]
        require(len(monster) == 1 and set(owner_names) == {"calendar_native", "calendar_saved", monster[0]},
                "Committed fingerprints must belong to the three original native owners")
        return {"calendar_native": solar_digest(snap(stage, moment, "level")),
                "calendar_saved": native_digest(snap(stage, moment, "clock")["data"], typed[stage, moment, "clock"], ("data",)),
                monster[0]: native_digest(snap(stage, moment, "monster")["data"], typed[stage, moment, "monster"], ("data",))}
    def frozen_images(stage: str, moment: str) -> None:
        frozen = snap(stage, moment, "gameplay")["departure"]
        require(frozen["ecology_sha256"] == native_digest(snap(stage, moment, "monster")["data"], typed[stage, moment, "monster"], ("data",))
                and frozen["living_time_sha256"] == native_digest(snap(stage, moment, "clock")["data"], typed[stage, moment, "clock"], ("data",))
                and frozen["native_solar_sha256"] == solar_digest(snap(stage, moment, "level"))
                and frozen["protection_sha256"] == protections[stage, moment],
                "A frozen departure fingerprint does not match its independently encoded original native files")

    capture = reports["capture"]
    require(snap("capture", "before", "gameplay") is None and snap("capture", "ready", "gameplay") is None
            and snap("capture", "before", "clock") is None and capture.get("explicit_cap_days") == "0.001"
            and capture.get("native_society_initialized") is True and 1 <= capture.get("native_initialization_ticks", 0) <= 400,
            "Untouched defaults, explicit selection, and genuine native initialization are required")
    first = journal("capture", "final_save"); require(first["status"] == "STOPPED" and first["sequence"] == 1, "First actual clean stop did not record departure one")
    frozen_images("capture", "final_save")
    initial_clock = native_clock(snap("capture", "final_save", "clock"), snap("capture", "final_save", "level"))
    before_ecology, before_digest = native_ecology(snap("capture", "final_save", "monster"))
    require(capture["fixture_ecology"] == before_ecology and before_ecology["xp"] == "0", "Initial controlled native ecology was misrepresented")
    if required_monster_mode is not None: require_monster_mode(before_ecology, required_monster_mode)
    difficulty = before_ecology.get("difficulty")
    original_society = snap("capture", "final_save", "society")
    require(original_society is not None, "Original native Society protection checkpoint is absent")

    # Persisted native owners pass from one actual process to the next. The
    # launcher can only alter level.dat's native LastPlayed timestamp.
    prior_stage, prior_moment = "capture", "final_save"
    for stage in STAGES[1:]:
        for owner in OWNERS:
            if owner != "level":
                require(snap(prior_stage, prior_moment, owner) == snap(stage, "before", owner),
                        "A native owner was recreated or changed between actual JVMs: " + owner)
        prior_stage = stage
        prior_moment = "cut" if stage == "install-crash" else "ready" if stage == "resume" else "final_save"

    cut = journal("install-crash", "cut"); cut_batch = snap("install-crash", "cut", "batch")
    require_operation_owners(cut_batch["required_owners"], cut, snap("install-crash", "cut", "gameplay")["departure"], difficulty)
    require(cut["status"] == "PENDING" and cut["sequence"] == 1 and cut["departure"] == first["departure"]
            and cut_batch["admission"] == cut and cut_batch["committed_ticks"] == 0
            and cut_batch["disposition"] == "RUNNING" and cut_batch["intent"]["applying"] == 1
            and cut_batch["intent"]["from"] == 0 and cut_batch["intent"]["through"] == 100,
            "Real owner interruption did not leave its original prepared intent before cursor acknowledgement")
    images = cut_batch["intent"]["owners"]
    require(len(images) == 3 and [i["id"] for i in images] == cut_batch["required_owners"]
            and all(i["ready"] == 1 for i in images)
            and [i["installed"] for i in images] in ([1, 0, 0], [1, 1, 0]),
            "The actual partial acknowledgement prefix is missing")
    cut_clock = native_clock(snap("install-crash", "cut", "clock"), snap("install-crash", "cut", "level"))
    require(position(cut_clock["position"], clock=True) == position(cut["proposal"]["end"]),
            "Durably installed native clock differs from its exact admitted endpoint")
    prepared_owner_images(images,
        {owner: snap("install-crash", "before", owner) for owner in ("level", "clock", "monster")},
        {owner: snap("install-crash", "cut", owner) for owner in ("level", "clock", "monster")})
    cut_ecology, cut_digest = native_ecology(snap("install-crash", "cut", "monster"))
    require(cut_ecology["xp"] == "30" and cut_ecology["practices"] == 1, "Original owner effects were not durably installed before the crash")
    require(cut_ecology.get("difficulty") == difficulty, "Offline installation changed the originally selected monster policy")
    bound_departure(snap("install-crash", "cut", "gameplay"), snap("capture", "final_save", "gameplay"),
                    snap("install-crash", "cut", "society"), original_society)
    require(protections["install-crash", "before"] == protections["install-crash", "cut"] == protections["capture", "final_save"]
            and inventories["install-crash", "before"] == inventories["install-crash", "cut"] == inventories["capture", "final_save"],
            "Interruption changed an original protected dependency outside the prepared owner transaction")
    compare_non_solar(snap("install-crash", "before", "level"), snap("install-crash", "cut", "level"))

    applied = {}
    for stage in ("resume", "reopen", "disable"):
        report = reports[stage]; current = journal(stage, "ready"); applied[stage] = current
        require_operation_owners(current["resolution"]["required_owners"], current,
                                 snap(stage, "ready", "gameplay")["departure"], difficulty)
        require(current["status"] == "APPLIED" and current["sequence"] == (2 if stage == "disable" else 1)
                and report["sequence"] == current["sequence"]
                and report["operation"] == current["departure"]["operation"]
                and report["first_return"] == current["first_return"] and report["admitted_ticks"] == 100
                and report["committed_ticks"] == 100 and report["owner_count"] == 3
                and report.get("terminal_batch_retired") is True and snap(stage, "ready", "batch") is None,
                "Original terminal operation was not applied and consumed exactly once")
        clock = native_clock(snap(stage, "ready", "clock"), snap(stage, "ready", "level"))
        require(position(clock["position"], clock=True) == position(current["proposal"]["end"])
                and clock["last_game_time"] == initial_clock["last_game_time"] and clock["epoch"] == initial_clock["epoch"],
                "Offline replay changed elapsed gameplay time or established another clock epoch")
        actual_ecology, actual_digest = native_ecology(snap(stage, "ready", "monster"))
        require(actual_ecology == cut_ecology and actual_digest == cut_digest and report["ecology_before"] == before_ecology
                and report["ecology_after"] == actual_ecology and report["original_native_state_sha256"] == before_digest
                and report["actual_native_state_sha256"] == actual_digest and report["expected_native_state_sha256"] == actual_digest
                and report["paid_supplies"] == 1 and report["awarded_practice_xp"] == 30
                and report["native_kernel_visits"] == 2 and report.get("live_owner_coherence") is True
                and report.get("calendar_only_elapsed_time") is True and report.get("unauthorized_rejected") is True,
                "Actual native identity, finite supply practice, cache coherence, or replay protection is inconsistent")
        departure_stage = "reopen" if stage == "disable" else "capture"
        bound_departure(snap(stage, "ready", "gameplay"), snap(departure_stage, "final_save", "gameplay"),
                        snap(stage, "ready", "society"), snap(departure_stage, "final_save", "society"))
        require(protections[stage, "before"] == protections[stage, "ready"] == protections[departure_stage, "final_save"]
                and inventories[stage, "before"] == inventories[stage, "ready"] == inventories[departure_stage, "final_save"],
                "Offline recovery changed a dependency from this operation's independently verified protected departure")
        require(current["resolution"]["committed_owner_sha256"] == owner_digests(stage, "ready", current["resolution"]["required_owners"]),
                "Committed terminal owner digests differ from the independently encoded original native after-images")
        require(snap(stage, "ready", "society") == snap(stage, "before", "society"),
                "Ecology-only offline work changed a protected native Society or campaign owner inside recovery")
        compare_non_solar(snap(stage, "before", "level"), snap(stage, "ready", "level"))
        require(report.get("unrelated_metadata_preserved") is True, "Metadata preservation was not observed")
        if stage != "reopen":
            terminal_batch(snap(stage, "terminal", "batch"), current)
            require(snap(stage, "terminal", "gameplay") == snap(stage, "ready", "gameplay"), "Terminal retirement rewrote its sealed receipt")

    require(applied["resume"]["first_return"] == cut["first_return"] and applied["resume"]["proposal"] == cut["proposal"],
            "Crash recovery resampled the original first-return interval")
    require(reports["reopen"]["before"] == reports["reopen"]["ready"] and applied["reopen"] == applied["resume"],
            "A completed reopen rewrote or repeated original work")
    second = journal("reopen", "final_save")
    frozen_images("reopen", "final_save")
    require(second["status"] == "STOPPED" and second["sequence"] == 2 and second["journal"] == first["journal"]
            and second["departure"]["operation"] != first["departure"]["operation"]
            and second["prior_through"] == cut["first_return"] and applied["disable"]["departure"] == second["departure"],
            "A genuine later shutdown did not create the distinct correctly bounded second operation")
    disabled = snap("disable", "disabled", "gameplay")
    require(disabled["configuration"] == {"mode": "DISABLED", "domains": []}
            and gameplay(disabled) == applied["disable"] and disabled == snap("disable", "final_save", "gameplay"),
            "Disabling changed the completed receipt or captured another stopped interval")
    result = {"schema": 1, "status": "passed", "source": host["source"], "source_mode": host["source_mode"], "run": run,
            "processes": 5, "native_interruption_barriers": 2, "distinct_operations": 2,
            "explicit_cap_days": "0.001", "admitted_ticks_each": 100, "ecology_days_applied": 1,
            "original_practice_xp": 30, "original_supplies_paid": 1,
            "os": reports["capture"]["os"], "file_store": reports["capture"]["file_store"],
            "scope": "Ordinary dedicated finite ecology/calendar startup recovery, native save/reopen and process interruption; no power-loss claim",
            "manifest": manifest}
    if difficulty is not None: result["monster_difficulty"] = difficulty
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__); parser.add_argument("report", type=Path)
    parser.add_argument("--source"); parser.add_argument("--os", choices=("Linux", "Windows"))
    parser.add_argument("--required-monster-mode", choices=DIFFICULTY_MODES)
    args = parser.parse_args(); print(json.dumps(verify_run(args.report, args.source, args.os, args.required_monster_mode), indent=2))


if __name__ == "__main__": main()
