#!/usr/bin/env python3
"""Independently verify original NBT and five real dedicated-process audit observations."""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import gzip
import hashlib
import io
import json
import math
from pathlib import Path
import re
import struct
import uuid

ROOT = Path(__file__).resolve().parents[1]
STAGES = ("capture", "seal-crash", "resume", "disable", "blocked")
PROFILE = "pack-no-cities-no-transport-society-no-tacz"
CORRUPT = b"HuntersGates deliberate corrupt audit fixture v1\n"
# The full profile's provider filenames are abbreviated. Qualify their pinned
# identities and bytes, never a descriptive filename substring or companion mod.
NATIVE_PROVIDERS = {
    "SLHS-1.0.11.jar": "f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd",
    "SLR1.3.3.jar": "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb",
}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def bounded(path: Path, limit: int = 2 * 1024 * 1024) -> bytes:
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= limit,
            "Missing, linked, empty or oversized original evidence: " + str(path))
    return path.read_bytes()


def digest(path: Path) -> str:
    require(path.is_file() and not path.is_symlink(), "Missing or linked input: " + str(path))
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def sha(value: object) -> str:
    require(type(value) is str and re.fullmatch(r"[0-9a-f]{64}", value) is not None, "Invalid SHA-256")
    return value


def identifier(value: object) -> str:
    require(type(value) is str and str(uuid.UUID(value)) == value, "Noncanonical UUID")
    return value


def instant(value: object) -> int:
    require(type(value) is str, "Missing instant")
    match = re.fullmatch(r"(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)(?:\.(\d{1,9}))?Z", value)
    require(match is not None, "Invalid UTC instant")
    whole = datetime.strptime(match[1], "%Y-%m-%dT%H:%M:%S").replace(tzinfo=timezone.utc)
    return int(whole.timestamp()) * 1_000_000_000 + int((match[2] or "").ljust(9, "0"))


class NbtReader:
    """Small independent, bounded decoder for this audit's original primitive/compound NBT."""

    def __init__(self, raw: bytes, *, level: bool = False):
        self.level = level
        limit = 16 * 1024 * 1024 if level else 64 * 1024
        with gzip.GzipFile(fileobj=io.BytesIO(raw)) as stream:
            self.data = stream.read(limit + 1)
        require(len(self.data) <= limit, "Oversized decompressed native NBT")
        self.position = 0
        self.types: dict[tuple[str, ...], int] = {}

    def read(self, size: int) -> bytes:
        require(size >= 0 and self.position + size <= len(self.data), "Truncated audit NBT")
        value = self.data[self.position:self.position + size]
        self.position += size
        return value

    def number(self, code: str) -> int:
        return struct.unpack(">" + code, self.read(struct.calcsize(code)))[0]

    def string(self) -> str:
        size = self.number("H")
        require(size <= (65535 if self.level else 1024), "Oversized native NBT string")
        return self.read(size).decode("utf-8")

    def value(self, kind: int, path: tuple[str, ...]):
        require(len(path) <= (64 if self.level else 8), "Native NBT nesting exceeded")
        self.types[path] = kind
        if kind in (1, 3, 4):
            return self.number({1: "b", 3: "i", 4: "q"}[kind])
        if kind == 8:
            return self.string()
        if self.level:
            if kind in (2, 5, 6):
                return self.number({2: "h", 5: "f", 6: "d"}[kind])
            if kind in (7, 11, 12):
                size = self.number("i")
                require(0 <= size <= 1_000_000, "Native NBT array bounds exceeded")
                code = {7: "b", 11: "i", 12: "q"}[kind]
                return tuple(self.number(code) for _ in range(size))
            if kind == 9:
                child, size = self.number("B"), self.number("i")
                require(0 <= size <= 100_000, "Native NBT list bounds exceeded")
                return [self.value(child, (*path, str(index))) for index in range(size)]
        require(kind == 10, "Unexpected audit NBT type")
        result = {}
        while True:
            child = self.number("B")
            if child == 0:
                return result
            name = self.string()
            require(name not in result and len(result) < (10_000 if self.level else 32), "Duplicate or excessive native NBT fields")
            result[name] = self.value(child, (*path, name))

    def root(self) -> dict:
        require(self.number("B") == 10 and self.string() == "", "Named compound audit NBT required")
        result = self.value(10, ())
        require(self.position == len(self.data), "Trailing audit NBT bytes")
        return result


def read_checkpoint(path: Path) -> dict:
    decoder = NbtReader(bounded(path, 64 * 1024))
    root = decoder.root()
    require(set(root) == {"schema", "capturing", "journal"} and root["schema"] == 1
            and root["capturing"] in (0, 1), "Wrong audit envelope")
    journal = root["journal"]
    require(journal.get("schema") == 1 and journal.get("seed") == 606, "Wrong audit native world/schema")
    identifier(journal.get("journal"))
    status = journal.get("status")
    require(status in ("EMPTY", "STOPPED", "EXCLUDED"), "Unsupported native receipt status")
    fixed = {"schema", "seed", "journal", "sequence", "status"}
    sequence = journal.get("sequence")
    require(type(sequence) is int and sequence >= 0, "Invalid journal sequence")
    if status == "EMPTY":
        require(sequence == 0 and set(journal) == fixed, "Empty journal fabricated a stopped interval")
    else:
        require(sequence in (1, 2), "Unexpected native interval sequence")
        required = fixed | {"departure"} | ({"prior_through"} if sequence == 2 else set())
        if status == "EXCLUDED":
            required |= {"first_return", "proposal"}
        require(set(journal) == required, "Unknown or absent native journal fields")
        stop = journal["departure"]
        require(set(stop) == {"operation", "stopped_at", "revision", "position", "settings", "mode"}
                and stop["revision"] == 0 and stop["mode"] == "DISABLED", "Default-clock audit adopted gameplay or an epoch")
        raw = hashlib.md5(("huntersgates:offline:v1:" + journal["journal"] + ":" + str(sequence)).encode("utf-8")).digest()
        expected_operation = str(uuid.UUID(bytes=raw, version=3))
        require(stop["operation"] == expected_operation, "Native operation does not belong to its journal and sequence")
        require(stop["settings"] == {"enabled": 0, "daylight": 60, "night": 35, "sunrise": 5, "sunset": 5},
                "The selected durations or default disabled clock changed")
        position = stop["position"]
        require(set(position) == {"day", "phase", "numerator", "denominator"}
                and position["day"] >= 0 and position["phase"] in ("DAYLIGHT", "SUNSET", "NIGHT", "SUNRISE")
                and re.fullmatch(r"0|[1-9][0-9]*", position["numerator"]) is not None
                and re.fullmatch(r"[1-9][0-9]*", position["denominator"]) is not None
                and len(position["numerator"]) <= 78 and len(position["denominator"]) <= 78
                and 0 <= int(position["numerator"]) < int(position["denominator"])
                and math.gcd(int(position["numerator"]), int(position["denominator"])) == 1, "Invalid original calendar position")
        departure_ns = instant(stop["stopped_at"])
        if sequence == 2:
            require(instant(journal["prior_through"]) <= departure_ns, "Second departure overlaps the first consumed interval")
        if status == "EXCLUDED":
            gap = instant(journal["first_return"]) - departure_ns
            require(gap >= 50_000_000, "A real positive absence was not observed")
            ticks, remainder = divmod(gap, 50_000_000)
            require(journal["proposal"] == {"observed_ticks": ticks, "admitted_ticks": 0, "excluded_ticks": ticks,
                                            "excluded_subtick_ns": remainder, "end": position},
                    "Actual absent nanoseconds were replayed, admitted, lost, or advanced the calendar")
    # The file format distinguishes long counters from integer policies and byte switches.
    expected_types = {("schema",): 3, ("capturing",): 1, ("journal",): 10,
                      ("journal", "schema"): 3, ("journal", "seed"): 4, ("journal", "sequence"): 4}
    for key, kind in expected_types.items():
        require(decoder.types.get(key) == kind, "Wrong native audit numeric type: " + "/".join(key))
    # Validate every nested primitive type independently, including booleans
    # and long proposal counters that Python's ordinary numeric equality conflates.
    def types(value, path=()):
        if type(value) is dict:
            require(decoder.types.get(path) == 10, "Expected native audit compound")
            for key, child in value.items():
                types(child, (*path, key))
        elif type(value) is str:
            require(decoder.types.get(path) == 8, "Expected native audit string")
        else:
            name = path[-1]
            expected = 1 if name in ("capturing", "enabled") else 3 if name in ("schema", "daylight", "night", "sunrise", "sunset") else 4
            require(type(value) is int and decoder.types.get(path) == expected, "Wrong native audit primitive type: " + "/".join(path))
    types(root)
    return root


def verify_manifest(path: Path, repository: Path | None = None) -> dict:
    raw = bounded(path, 16 * 1024 * 1024)
    row = json.loads(raw)
    require(row.get("schema") == 1 and row.get("runtime_profile") == PROFILE, "Wrong compiled audit restart profile")
    sources, compiled = row.get("source_files"), row.get("compiled_files")
    require(type(sources) is dict and type(compiled) is dict and sources and compiled, "Missing exact source/compiled manifest")
    for suffix in ("OfflineCalendarRestartServer.java", "OfflineCalendarAuditServer.java", "OfflineCalendarAuditStore.java",
                   "OfflineCalendarJournal.java", "OfflineCalendarJournalSavedData.java", "EvolutionClockEvents.java",
                   "run_offline_calendar_restart.py", "verify_offline_calendar_restart.py"):
        require(any(key.endswith("/" + suffix) for key in sources), "Missing prepared source: " + suffix)
    require(any(key.endswith("/OfflineCalendarRestartServer.class") for key in compiled), "Native observer was not compiled")
    launch = row.get("launch", {})
    require(launch.get("main_class") == "net.neoforged.devlaunch.Main", "Normal ModDev dedicated launcher required")
    classpath = launch.get("classpath")
    providers = launch.get("jvm_provider_arguments")
    require(type(classpath) is list and len(classpath) >= 10 and all(type(p) is str for p in classpath)
            and type(providers) is list and all(type(p) is str for p in providers), "Incomplete ModDev launch inputs")
    folders = [p.removeprefix("-Dfml.modFolders=") for p in providers if p.startswith("-Dfml.modFolders=")]
    require(len(folders) == 1 and folders[0] == launch.get("mod_classes")
            and "huntersgates%%" in folders[0] and "huntersgates_test%%" in folders[0], "Wrong production/test mod authority")
    argument_files = launch.get("argument_files_sha256")
    require(type(argument_files) is dict and len(argument_files) == 2, "Exact generated argument files required")
    mods = row.get("runtime_mods")
    require(type(mods) is list and len(mods) >= 4 and len({m.get("name") for m in mods}) == len(mods), "Missing unique pinned native providers")
    providers_by_name = {mod["name"]: mod for mod in mods}
    for name, checksum in NATIVE_PROVIDERS.items():
        require(providers_by_name.get(name, {}).get("sha256") == checksum,
                "Exact pinned native provider required: " + name)
    for relative, checksum in {**sources, **compiled, **argument_files}.items():
        require(type(relative) is str and not Path(relative).is_absolute() and ".." not in Path(relative).parts, "Unsafe prepared manifest path")
        sha(checksum)
        if repository is not None:
            absolute = (repository / relative).resolve()
            require(absolute.is_relative_to(repository.resolve()) and digest(absolute) == checksum,
                    "Source/compiled launch input changed after preparation: " + relative)
    for mod in mods:
        sha(mod.get("sha256"))
        if repository is not None:
            native = repository / "addon/.runtime-libs" / mod["name"]
            require(digest(native) == mod["sha256"] and str(native) in classpath, "Pinned native provider missing or changed")
    return {"sha256": hashlib.sha256(raw).hexdigest(), "source_files": len(sources), "compiled_files": len(compiled), "native_jars": len(mods)}


def verify_run(path: Path, expected_source: str | None = None, required_os: str | None = None) -> dict:
    root = path.resolve().parent
    host = json.loads(bounded(path))
    require(host.get("schema") == 1 and host.get("status") == "passed", "Incomplete native audit process sequence")
    require(re.fullmatch(r"[0-9a-f]{40}", str(host.get("source", ""))) is not None, "Missing source commit")
    require(host.get("source_mode") in ("exact_committed", "working_tree_diagnostic"), "Missing source classification")
    if expected_source is not None:
        require(host["source_mode"] == "exact_committed" and host["source"] == expected_source,
                "Only the exact clean committed source can qualify hosted verification")
    manifest = verify_manifest(root / "prepared-source.json")
    require(host.get("prepared_manifest_sha256") == manifest["sha256"], "Host/prepared source disagreement")
    runs = host.get("processes")
    require(type(runs) is list and [x.get("stage") for x in runs] == list(STAGES), "Every native process must execute once in order")
    case = root / "case"
    require(case.is_dir() and not case.is_symlink(), "Original native evidence directory required")
    reports, checkpoints = {}, {}
    identities = set()
    journal_id = None
    for host_row in runs:
        stage = host_row["stage"]
        report = json.loads(bounded(case / (stage + "-result.json")))
        reports[stage] = report
        require(report.get("schema") == 1 and report.get("stage") == stage and report.get("run") == host.get("run"), "Wrong native stage/run")
        identifier(report["run"])
        require(type(report.get("pid")) is int and report["pid"] > 0 and report["pid"] == host_row.get("pid"), "Host/native process identity mismatch")
        started = instant(report.get("process_started"))
        require((report["pid"], started) not in identities, "Reused process cannot prove recovery")
        identities.add((report["pid"], started))
        require(instant(report.get("observation_started")) >= started and instant(report.get("finished")) >= started, "Invalid process observation order")
        require(host_row.get("timed_out") is False and host_row.get("exit") == (86 if stage == "seal-crash" else 0), "Incomplete native process or wrong abrupt barrier")
        require(report.get("status") == ("interrupted_after_verified_seal" if stage == "seal-crash" else "passed"), "Native stage did not pass its original assertions")
        require(report.get("stopping_observed") is (stage != "seal-crash"), "Abrupt/clean process classifications were substituted")
        if required_os is not None:
            require(required_os.lower() in report.get("os", "").lower(), "Wrong operating-system evidence")
        require(report.get("seed") == 606 and report.get("provider") and report.get("file_store"), "Missing original native world/provider")
        require(report.get("world") == reports["capture"].get("world"), "Native processes used different world directories")
        for field in ("os", "java", "provider", "file_store"):
            require(report.get(field) == reports["capture"].get(field), "Runtime changed between native processes")
        if stage != "blocked":
            require(report.get("startup_world") == report.get("startup_world_after")
                    and report["startup_world"].get("players") == 0, "Offline startup or commands advanced gameplay or used a player login")
            require(report.get("unauthorized_rejected") is True and report.get("repeated_status_unchanged") is True,
                    "Authority/status native assertions did not execute")
        else:
            require(report.get("blocked") is True, "Malformed bytes were adopted or reset")
        for moment, field in (("before-start", "before_start_sha256"), ("ready", "ready_sha256"),
                              ("after-stopping", "after_stopping_sha256"), ("after-stop", "after_stop_sha256")):
            checksum = report.get(field)
            file = case / (stage + "-" + moment + ".nbt")
            absent = stage == "capture" and moment == "before-start" or stage == "seal-crash" and moment.startswith("after-")
            if absent:
                require(checksum is None and not file.exists(), "Unexpected receipt at an unobserved native lifecycle point")
                continue
            require(digest(file) == sha(checksum), "Retained original NBT differs from native observation")
            if stage == "blocked":
                require(bounded(file) == CORRUPT, "Corrupt original checkpoint bytes were changed")
                continue
            value = read_checkpoint(file)
            checkpoints[stage, moment] = value
            identity = value["journal"]["journal"]
            if journal_id is None:
                journal_id = identity
            require(identity == journal_id, "Native audit identity was replaced during process recovery")
        if stage != "seal-crash":
            require(report["after_stopping_sha256"] == report["after_stop_sha256"], "Ordinary world save overwrote the audit checkpoint")
    get = lambda stage, moment: checkpoints[stage, moment]
    empty = get("capture", "ready")
    first_stop = get("capture", "after-stop")
    sealed = get("seal-crash", "ready")
    second_stop = get("resume", "after-stop")
    disabled = get("disable", "after-stop")
    require(empty["capturing"] == 1 and empty["journal"]["status"] == "EMPTY", "Capture backfilled absence")
    require(first_stop["capturing"] == 1 and first_stop["journal"]["sequence"] == 1 and first_stop["journal"]["status"] == "STOPPED", "First clean stop missing")
    require(get("seal-crash", "before-start") == first_stop, "Clean departure was not reopened")
    require(sealed["capturing"] == 1 and sealed["journal"]["status"] == "EXCLUDED"
            and sealed["journal"]["departure"] == first_stop["journal"]["departure"], "First return recomputed its departure")
    require(get("resume", "before-start") == sealed and get("resume", "ready") == sealed
            and reports["resume"]["before_start_sha256"] == reports["seal-crash"]["ready_sha256"]
            and reports["resume"]["ready_sha256"] == reports["seal-crash"]["ready_sha256"], "Unclean restart replayed or replaced the first return")
    require(second_stop["journal"]["status"] == "STOPPED" and second_stop["journal"]["sequence"] == 2
            and second_stop["journal"]["prior_through"] == sealed["journal"]["first_return"]
            and second_stop["journal"]["departure"]["operation"] != first_stop["journal"]["departure"]["operation"], "Second actual clean stop lacks a distinct non-overlapping identity")
    require(get("disable", "before-start") == second_stop and disabled["capturing"] == 0
            and disabled["journal"]["status"] == "EXCLUDED" and disabled["journal"]["sequence"] == 2
            and disabled["journal"]["departure"] == second_stop["journal"]["departure"]
            and reports["disable"]["ready_sha256"] == reports["disable"]["after_stop_sha256"], "Disabled capture did not retain its receipt without a new departure")
    for stage, observed in (("capture", first_stop["journal"]["departure"]["stopped_at"]),
                            ("seal-crash", sealed["journal"]["first_return"]),
                            ("resume", second_stop["journal"]["departure"]["stopped_at"]),
                            ("disable", disabled["journal"]["first_return"])):
        require(instant(reports[stage]["observation_started"]) <= instant(observed) <= instant(reports[stage]["finished"]),
                "Native journal boundary was not observed within its actual process lifecycle")
    for prior, next_stage in (("capture", "seal-crash"), ("seal-crash", "resume"), ("resume", "disable"), ("disable", "blocked")):
        field = "loaded_level_sha256" if prior == "seal-crash" else "saved_level_sha256"
        require(sha(reports[prior].get(field)) == sha(reports[next_stage].get("original_level_sha256")),
                "Reopen did not use the actual previous process's native level.dat")
    for next_stage in STAGES[1:]:
        original_file = case / ("host-before-" + next_stage + "-level.dat")
        loaded_file = case / (next_stage + "-loaded-level.dat")
        report = reports[next_stage]
        require(digest(original_file) == report["original_level_sha256"]
                and digest(loaded_file) == report["loaded_level_sha256"],
                "Host original native level.dat snapshot missing or changed")
        original = NbtReader(bounded(original_file, 16 * 1024 * 1024), level=True).root()
        loaded = NbtReader(bounded(loaded_file, 16 * 1024 * 1024), level=True).root()
        previous = original["Data"].pop("LastPlayed")
        next_played = loaded["Data"].pop("LastPlayed")
        require(type(previous) is int and type(next_played) is int and 0 < previous <= next_played
                and report.get("original_last_played") == previous and report.get("loaded_last_played") == next_played
                and original == loaded and report.get("native_level_unchanged") is True,
                "Native world data changed at startup beyond its permitted LastPlayed timestamp")
        require(report["startup_world"]["game_time"] == original["Data"]["Time"]
                and report["startup_world"]["day_time"] == original["Data"]["DayTime"],
                "Actual restarted native clocks differ from original level.dat")
    return {"schema": 1, "status": "passed", "source": host["source"], "source_mode": host["source_mode"],
            "scope": "Native dedicated audit lifecycle only; no offline gameplay, power-loss or rendered acceptance",
            "processes": len(runs), "native_clean_stops": 4, "abrupt_verified_seals": 1,
            "operating_system": reports["capture"]["os"], "journal": journal_id, "manifest": manifest}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    parser.add_argument("--source")
    parser.add_argument("--os", dest="required_os")
    args = parser.parse_args()
    print(json.dumps(verify_run(args.report, args.source, args.required_os), indent=2))


if __name__ == "__main__":
    main()
