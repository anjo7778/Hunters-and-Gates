#!/usr/bin/env python3
"""Independently verify the disclosed finite native essence-growth fixture.

This decoder is deliberately restricted to its one original young Undead colony,
one genuinely projected and returned individual, and three actual solar days.
It does not treat generated JSON, an XP substring, or a successful codec roundtrip
as proof of original finite resource consumption. It claims no mana capacity.
"""
from __future__ import annotations

import argparse
import gzip
import hashlib
import io
import json
from pathlib import Path
import re
import shutil
import struct
import uuid
import xml.etree.ElementTree as ET

from verify_god_acquisition import assert_clean_source, bounded_bytes, require
from verify_offline_calendar_restart import NbtReader

ROOT = Path(__file__).resolve().parents[1]
TEST = "huntersgates:monster_essence_native_days"
WORLD = "gametest-monster-essence"
PROFILE = "pack-no-cities-no-transport-society-no-tacz"
FILES = ("initial", "day-1", "day-2", "day-3", "final")
HOME = (8, 8)
EXTRA_SOURCES = ("addon/build.gradle", "addon/gradle.properties", "addon/dependencies.lock.json", "pack.lock.json",
                 "tools/verify_monster_essence.py", "tests/test_monster_essence_evidence.py",
                 "tools/verify_god_acquisition.py", "tools/verify_offline_calendar_restart.py",
                 "docs/expansions/infinite-evolution/MONSTER_ESSENCE_GROWTH.md")


def integer(value, minimum=0, maximum=(1 << 63) - 1):
    require(type(value) is int and minimum <= value <= maximum, "Invalid native integer")
    return value


def identity(value):
    require(type(value) is str and str(uuid.UUID(value)) == value and uuid.UUID(value).int != 0, "Invalid native identity")
    return value


def exact(value, keys):
    require(type(value) is dict and set(value) == set(keys), "Unknown or missing native evidence fields")


def strict_json(raw):
    def object_pairs(pairs):
        result = {}
        for key, value in pairs:
            require(key not in result, "Duplicate native evidence field: " + key)
            result[key] = value
        return result
    def invalid_constant(value): raise ValueError("Non-finite native JSON value: " + value)
    return json.loads(raw, object_pairs_hook=object_pairs, parse_constant=invalid_constant)


def name_uuid(text):
    return str(uuid.UUID(bytes=hashlib.md5(text.encode("ascii")).digest(), version=3))


class EcologyReader:
    """Consume the complete schema-14 binary payload, with every unrelated owner bounded and checked."""
    def __init__(self, data):
        require(type(data) is bytes and 0 < len(data) <= 65_536, "Oversized or absent original fixture ecology")
        self.data, self.at = data, 0

    def take(self, size):
        require(0 <= size <= len(self.data) - self.at, "Truncated original ecology")
        result = self.data[self.at:self.at + size]; self.at += size
        return result

    def number(self, code): return struct.unpack(">" + code, self.take(struct.calcsize(code)))[0]
    def int(self): return self.number("i")
    def long(self): return self.number("q")
    def flag(self):
        value = self.number("B"); require(value in (0, 1), "Invalid original boolean marker")
        return bool(value)
    def text(self):
        size = self.number("H"); require(size <= 256, "Oversized original fixture string")
        return self.take(size).decode("ascii")
    def uuid(self): return str(uuid.UUID(bytes=self.take(16)))
    def region(self): return self.int(), self.int()
    def count(self, maximum=1): return integer(self.int(), 0, maximum)
    def absent(self, owner): require(self.count() == 0, "Unexpected unrelated native owner: " + owner)

    def parse(self, row, ordinal):
        seed, initial = row["world_seed"], row["initial_day"]
        day = initial + ordinal
        stock, xp, sessions = (23, 21, 21, 19)[ordinal], (0, 45, 75, 120)[ordinal], (0, 1, 1, 2)[ordinal]
        revision = (1, 1, 2, 3)[ordinal]
        require(self.int() == 14 and self.long() == seed and self.long() == day and not self.flag(),
                "Original native schema/seed/complete-day cursor differs")
        require(self.count() == 1 and self.region() == HOME and self.text() == "UNDEAD" and self.uuid() == row["colony"],
                "The native resource owner is not the original disclosed colony")
        require(self.long() == initial and self.long() == day, "Original colony chronology changed")
        require([self.int() for _ in range(4)] == [1, 6, 2, 0], "Resource rewards invented or consumed a native population")
        require(self.int() == stock and self.int() == (512 if ordinal == 0 else 500) and self.int() == ordinal,
                "Original finite gathering, feeding, development and paid stock differ")
        require(self.uuid() == row["colony"] and self.int() == 0 and self.long() == 0 and self.long() == 0
                and self.long() == -1 and not self.flag() and self.number("B") == 0,
                "The young original colony acquired an invented faction conflict or exceptional identity")
        for owner in ("expeditions", "raids", "diplomacy"): self.absent(owner)
        require(self.long() == 1, "Exactly one original guard projection serial is required")
        self.absent("active physical leases")
        sightings = self.count()
        if sightings:
            require(self.region() == HOME and self.text() == "UNDEAD" and self.uuid() == row["individual"] and self.long() == 1,
                    "Native sighting belongs to another original body")
            x, z = self.int(), self.int()
            require((x // 256, z // 256) == HOME and [self.long() for _ in range(3)] == [initial] * 3
                    and self.long() == 1 and self.long() == 0 and self.text() == "RETURNED",
                    "A genuine surviving return was replaced with death or unrelated sighting history")
        require(self.count() == 1 and self.region() == HOME and self.uuid() == row["individual"]
                and self.text() == "DEFENDER" and self.long() == 1 and self.number("f") == 1.0 and self.long() == initial,
                "Original returned individual identity, caste or preserved full health changed")
        require(self.count() == (ordinal > 0), "Original strategic assessment count changed")
        if ordinal:
            require(self.region() == HOME and self.text() == "SUSTAIN" and not self.flag()
                    and self.long() == initial + 1 and self.long() == day and self.int() == 0 and self.long() == 0,
                    "The actual original daily strategy is inconsistent")
        self.absent("settlements")
        require(self.count() == 1 and self.region() == HOME and self.text() == "BLIGHTED" and self.int() == 90 and self.long() == initial,
                "The actual original Sculk survey was replaced with an abstract habitat label")
        for owner in ("diaspora", "recruitment", "physical settlement damage"): self.absent(owner)
        evaluated = self.long()
        require(-1 <= evaluated <= day, "Original disaster owner clock is outside the saved complete day")
        for owner in ("incidents", "incident links", "witnessed territories", "objectives"): self.absent(owner)
        require(self.count() == 1 and self.uuid() == row["individual"] and self.region() == HOME and not self.flag(),
                "Canonical native growth belongs to another individual or exceptional generation")
        require(self.text() == "1" and self.text() == str(xp) and self.int() == 0 and self.long() == day
                and self.long() == 0 and self.long() == ordinal and self.long() == 0,
                "Original canonical XP/practice/replay fields disagree with the actual finite paid days")
        self.absent("tactical adaptation")
        require(not self.flag(), "This isolated paid essence proof did not adopt a different world difficulty")
        require(self.text() == "essence_v1" and self.long() == revision and self.flag() is (ordinal != 2)
                and self.long() == initial and self.long() == initial + revision - 1,
                "Original prospective essence policy or disabled-day boundary changed")
        require(self.count() == (sessions > 0), "Never-paid identities acquired a fabricated receipt")
        if sessions:
            require(self.uuid() == row["individual"] and self.region() == HOME and self.long() == initial + 1
                    and self.long() == day and self.long() == sessions and self.long() == sessions * 2,
                    "Original essence receipt replayed, banked disabled work or lost its exact resource owner")
        require(self.at == len(self.data), "Trailing original ecology bytes or unsupported future fields")
        return dict(day=day, stock=stock, population=9, xp=xp, practices=ordinal, essence_sessions=sessions,
                    essence_spent=sessions * 2, policy_revision=revision, enabled=ordinal != 2, sightings=sightings)


def read_native(path, row, ordinal):
    raw = bounded_bytes(path, 65_536)
    with gzip.GzipFile(fileobj=io.BytesIO(raw)) as stream:
        require(len(stream.read(66_561)) <= 66_560, "Oversized decompressed fixture ecology")
    decoder = NbtReader(raw, level=True)
    root = decoder.root(); exact(root, ("data", "DataVersion")); exact(root["data"], ("schema", "state"))
    require(decoder.types.get(("DataVersion",)) == 3 and integer(root["DataVersion"], 1) > 0
            and decoder.types.get(("data", "schema")) == 3 and root["data"]["schema"] == 1
            and decoder.types.get(("data", "state")) == 7, "Original native envelope/tag types were coerced or changed")
    raw = root["data"]["state"]
    require(type(raw) is tuple and 0 < len(raw) <= 65_536, "Expected original bounded byte-array payload")
    payload = bytes(value & 255 for value in raw)
    return EcologyReader(payload).parse(row, ordinal), payload


def verify_evidence(row):
    exact(row, {"schema", "test", "status", "fresh_world_run", "world_seed", "colony", "individual", "original_body", "home",
                "controlled_owner_debug_colony", "controlled_sculk_survey_platform", "controlled_creative_observer", "native_projection",
                "native_return", "solar_cycle_native_ticks", "initial_day", "measured_from_tick", "final_tick", "native_keepalive_replies",
                "phases", "native_file_reopens", "same_day_replay_ticks", "mana_capacity_claimed", "essence_profile", "essence_cost", "essence_raw_xp"})
    require(type(row["schema"]) is int and row["schema"] == 1 and row["status"] == "pass" and row["test"] == TEST,
            "Wrong actual native essence proof identity")
    identity(row["fresh_world_run"]); seed = integer(row["world_seed"], -(1 << 63)); initial = integer(row["initial_day"])
    expected_colony = name_uuid("hg-ecology-1:" + str(seed) + ":8:8:UNDEAD")
    expected_individual = name_uuid("hg-presence-1:" + expected_colony + ":1")
    require(row["home"] == list(HOME) and identity(row["colony"]) == expected_colony
            and identity(row["individual"]) == expected_individual == identity(row["original_body"]),
            "The measured identity was not the actual original seeded colony and first native guard")
    for key in ("controlled_owner_debug_colony", "controlled_sculk_survey_platform", "controlled_creative_observer", "native_projection", "native_return"):
        require(row[key] is True, "Missing disclosed native prerequisite/outcome: " + key)
    require(row["mana_capacity_claimed"] is False and row["essence_profile"] == "essence_v1"
            and integer(row["essence_cost"]) == 2 and integer(row["essence_raw_xp"]) == 15
            and integer(row["solar_cycle_native_ticks"]) == 4800 and integer(row["native_file_reopens"]) == 5,
            "The authored finite profile or actual reopen scope was changed")
    previous = integer(row["measured_from_tick"]); final = integer(row["final_tick"], previous + 1)
    require(final - previous <= 18_000, "Native measured route exceeded its finite original tick bound")
    phases = row["phases"]; require(type(phases) is list and len(phases) == 3, "Exactly three actual selected solar days are required")
    for ordinal, phase in enumerate(phases, 1):
        exact(phase, {"day", "tick", "elapsed_since_boundary", "enabled", "stock", "population", "canonical_earned_xp",
                      "practices", "essence_sessions", "essence_spent", "observed_day"})
        tick = integer(phase["tick"], previous + 1, final)
        elapsed = integer(phase["elapsed_since_boundary"], 1, 4802)
        require(tick - previous == elapsed and (ordinal == 1 or elapsed >= 4798), "The actual native solar boundary skipped elapsed gameplay ticks")
        sessions = 1 if ordinal < 3 else 2
        require(integer(phase["day"]) == initial + ordinal == integer(phase["observed_day"])
                and phase["enabled"] is (ordinal != 2) and integer(phase["stock"]) == (19 if ordinal == 3 else 21)
                and integer(phase["population"]) == 9 and phase["canonical_earned_xp"] == str((45, 75, 120)[ordinal - 1])
                and integer(phase["practices"]) == ordinal and integer(phase["essence_sessions"]) == sessions
                and integer(phase["essence_spent"]) == sessions * 2, "Claimed daily costs, XP or disabled observation do not conserve the original profile")
        previous = tick
    require(integer(row["same_day_replay_ticks"], 20, 200) == final - previous, "Missing actual same-day post-reopen replay observation")
    keepalives = row["native_keepalive_replies"]
    require(type(keepalives) is list and len(keepalives) <= 32 and len(set(keepalives)) == len(keepalives), "Native keepalive responses are duplicated or unbounded")
    for value in keepalives: integer(value, -(1 << 63))
    return row


def source_manifest(path, run, repository=None):
    raw = bounded_bytes(path, 16 * 1024 * 1024); manifest = strict_json(raw)
    exact(manifest, {"schema", "fresh_world_run", "runtime_profile", "source_files", "compiled_files"})
    require(manifest.get("schema") == 1 and type(manifest.get("schema")) is int and manifest.get("fresh_world_run") == run
            and manifest.get("runtime_profile") == PROFILE, "Wrong actual native source/runtime identity")
    for name in ("source_files", "compiled_files"):
        files = manifest.get(name); require(type(files) is dict and 1 <= len(files) <= 20_000, "Missing bounded source/class hashes")
        for relative, digest in files.items():
            require(type(relative) is str and not Path(relative).is_absolute() and ".." not in Path(relative).parts
                    and "\\" not in relative and ":" not in relative and type(digest) is str and re.fullmatch(r"[a-f0-9]{64}", digest),
                    "Unsafe native source/class path or hash")
            if name == "source_files": require(relative.startswith("addon/src/") or relative in EXTRA_SOURCES, "Unexpected source manifest input")
            else: require(relative.endswith(".class") and (relative.startswith("addon/build/classes/java/main/")
                         or relative.startswith("addon/build/classes/java/gameTest-" + PROFILE + "/")), "Compiled native profile mismatch")
            if repository is not None:
                file = repository / relative
                require(file.is_file() and not file.is_symlink() and file.resolve().is_relative_to(repository.resolve())
                        and hashlib.sha256(bounded_bytes(file, 32 * 1024 * 1024)).hexdigest() == digest,
                        "Source/class changed after actual compilation: " + relative)
    sources, classes = manifest["source_files"], manifest["compiled_files"]
    require(set(EXTRA_SOURCES).issubset(sources), "Missing exact native proof sources")
    for name in ("MonsterEssenceGrowth", "MonsterEvolution", "MonsterSocietyState", "MonsterSocietySavedData", "MonsterSocietyServer", "MonsterGuardRuntime"):
        require("addon/src/main/java/com/huntersandgates/monster/" + name + ".java" in sources
                and "addon/build/classes/java/main/com/huntersandgates/monster/" + name + ".class" in classes,
                "Missing actual native resource/progression owner: " + name)
    require("addon/src/gameTest/java/com/huntersandgates/test/NativeMonsterEssenceGameTests.java" in sources
            and "addon/build/classes/java/gameTest-" + PROFILE + "/com/huntersandgates/test/NativeMonsterEssenceGameTests.class" in classes,
            "Missing actual native producer fixture")
    return dict(source_manifest_sha256=hashlib.sha256(raw).hexdigest(), source_files=len(sources), compiled_files=len(classes),
                runtime_profile=PROFILE, workspace_bytes_verified=repository is not None)


def verify_report(path):
    xml = bounded_bytes(path)
    require(b"<!DOCTYPE" not in xml.upper() and b"<!ENTITY" not in xml.upper(), "Unexpected native XML entity declaration")
    document = ET.fromstring(xml); cases = list(document.iter("testcase"))
    require(len(cases) == 1 and cases[0].get("name") == TEST and cases[0].get("classname") == "huntersgates:empty"
            and cases[0].get("status", "run") in {"run", "pass", "passed"}
            and not any(list(document.iter(tag)) for tag in ("failure", "error", "skipped")),
            "The exact native producer case did not pass")
    for suite in document.iter("testsuite"):
        for field in ("errors", "failures", "skipped", "disabled"):
            require(suite.get(field, "0") == "0", "The native producer suite records " + field)


def verify_run(directory, repository=None):
    require(directory.is_dir() and not directory.is_symlink() and directory.name == WORLD, "Use the dedicated disposable native proof directory")
    verify_report(directory / "gametest-results.xml")
    row = verify_evidence(strict_json(bounded_bytes(directory / "monster-essence-evidence.json")))
    marker = bounded_bytes(directory / "fresh-world.marker", 128).decode().strip()
    require(identity(marker) == row["fresh_world_run"], "Evidence belongs to another freshly prepared original world")
    source = source_manifest(directory / "monster-essence-source.json", marker, repository)
    decoder = NbtReader(bounded_bytes(directory / "world/level.dat", 16 * 1024 * 1024), level=True)
    original_world = decoder.root()
    require(decoder.types.get(("Data", "WorldGenSettings", "seed")) == 4
            and original_world.get("Data", {}).get("WorldGenSettings", {}).get("seed") == row["world_seed"],
            "Original level and resource owners belong to different native worlds")
    files = {"native.xml": directory / "gametest-results.xml", "evidence.json": directory / "monster-essence-evidence.json",
             "fresh-world.marker": directory / "fresh-world.marker", "source-manifest.json": directory / "monster-essence-source.json",
             "native-data/level.dat": directory / "world/level.dat"}
    decoded, payloads = {}, {}
    for name, ordinal in zip(FILES, (0, 1, 2, 3, 3)):
        path = directory / ("monster-essence-" + name + ".dat")
        decoded[name], payloads[name] = read_native(path, row, ordinal); files["native-data/" + name + ".dat"] = path
    require(payloads["day-3"] == payloads["final"], "Actual native reopen/replay altered the original complete owner")
    require(len({value["sightings"] for value in decoded.values()}) == 1, "The returned original body acquired retrospective sighting history")
    hashes = {name: hashlib.sha256(bounded_bytes(path, 32 * 1024 * 1024)).hexdigest() for name, path in files.items()}
    return dict(schema=1, status="pass", scope="native_monster_essence_growth", expected=1, passed=1, actual_native_file_reopen=True,
                process_restart_claimed=False, mana_capacity_claimed=False, controlled_debug_colony_disclosed=True,
                fresh_world_run=marker, original_artifact_sha256=hashes, original_owners=decoded, **source), files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run-dir", type=Path, default=ROOT / "addon/build" / WORLD)
    parser.add_argument("--source", required=True); parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args(); commit = assert_clean_source(ROOT, args.source)
    result, files = verify_run(args.run_dir, ROOT)
    for name, path in files.items():
        target = args.output / name; target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(path, target)
    result.update(source_commit=commit, committed_source_clean=True)
    (args.output / "result.json").write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result, indent=2))


if __name__ == "__main__": main()
