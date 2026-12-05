#!/usr/bin/env python3
"""Verify the actual integrated client, original native wait files and exact calendar/tick evidence."""
from __future__ import annotations

import argparse
from fractions import Fraction
import json
import math
from pathlib import Path
import struct
import subprocess

from fetch_addon_dependencies import dependencies
from verify_offline_calendar_restart import NbtReader, PROFILE, bounded, digest, identifier, require, sha

ROOT = Path(__file__).resolve().parents[1]
PHASES = ("DAYLIGHT", "SUNSET", "NIGHT", "SUNRISE")
START = (0, 12000, 13000, 23000)
SPAN = (12000, 1000, 10000, 1000)
DURATION = (72000, 6000, 42000, 6000)
LABELS = ("completed", "cancelled", "movement", "shutdown")
EXPECTED = {"completed": ("COMPLETED", {"TARGET_REACHED"}), "cancelled": ("CANCELLED", {"OWNER_CANCELLED"}),
            "movement": ("INTERRUPTED", {"UNSAFE_WORLD"}),
            "shutdown": ("INTERRUPTED", {"OWNER_UNAVAILABLE", "SERVER_STOPPED", "SERVER_RESTART"})}


def point(value: dict) -> tuple[int, int, Fraction]:
    require(type(value) is dict and type(value.get("solar_day")) is int and value["solar_day"] >= 0,
            "Invalid original calendar day")
    phase = PHASES.index(value["phase"])
    numerator, denominator = int(value["numerator"]), int(value["denominator"])
    require(str(numerator) == value["numerator"] and str(denominator) == value["denominator"]
            and 0 <= numerator < denominator and denominator.bit_length() <= 256, "Invalid calendar fraction")
    fraction = Fraction(numerator, denominator)
    require(fraction.numerator == numerator and fraction.denominator == denominator, "Noncanonical calendar fraction")
    return value["solar_day"], phase, fraction


def advance(value: dict, ticks: int) -> tuple[int, int, Fraction]:
    day, phase, fraction = point(value)
    remaining = Fraction(ticks)
    for _ in range(12):
        until = (1 - fraction) * DURATION[phase]
        if remaining < until:
            return day, phase, fraction + remaining / DURATION[phase]
        remaining -= until
        phase = (phase + 1) % 4
        if phase == 0:
            day += 1
        fraction = Fraction(0)
    raise ValueError("Unexpected integrated wait calendar range")


def receipt(value: dict, label: str) -> None:
    require(value.get("label") == label, "Wrong native wait label")
    for field in ("id", "owner", "epoch"):
        identifier(value.get(field))
    expected, reasons = EXPECTED[label]
    require(value.get("status") == expected and value.get("reason") in reasons, "Wrong native wait outcome")
    reached, requested, start = value.get("reached_ticks"), value.get("requested_ticks"), value.get("started_game_time")
    require(all(type(number) is int for number in (reached, requested, start)) and start >= 0,
            "Invalid actual wait timeline")
    require(requested == (1200 if label == "completed" else 126000), "Wrong connected wait request")
    require(reached == requested if label == "completed" else 20 <= reached < requested, "Unproved native completion/interruption")
    ticks = value.get("native_ticks")
    require(type(ticks) is list and len(ticks) == reached and all(type(tick) is int for tick in ticks)
            and ticks == list(range(start + 1, start + reached + 1)), "Native ticks skipped, duplicated or invented")
    player_ticks, absent_ticks = value.get("ordinary_player_ticks"), value.get("absent_owner_terminal_ticks")
    require(type(player_ticks) is int and type(absent_ticks) is int
            and absent_ticks in ((0, 1) if label == "shutdown" else (0,)) and player_ticks + absent_ticks == reached
            and value.get("native_tick_rate") == 20,
            "Native elapsed simulation or player ticks changed")
    positions = [value.get("start_player_position"), value.get("last_player_position")]
    require(all(type(position) is list and len(position) == 3 and all(type(n) in (int, float) and math.isfinite(n) for n in position)
                for position in positions), "Missing actual native player positions")
    if label == "movement":
        require(sum((a - b) ** 2 for a, b in zip(*positions)) > 0.0625, "An unrelated blocker cannot prove native movement interruption")
    generations = value.get("sprint_generations")
    require(type(generations) is list and generations and all(type(g) is int and g > 0 for g in generations)
            and all(a < b for a, b in zip(generations, generations[1:])), "Missing original sprint ownership transitions")
    if label == "completed":
        require(len(generations) >= 60, "Completed wait did not use bounded native sprint bursts")
    require(advance(value["start_position"], reached) == point(value["last_position"]),
            "Calendar changed independently of observed native ticks")


def original_files(directory: Path, summary: dict) -> tuple[dict, dict, dict]:
    names = {"level.dat", "huntersgates_manual_wait.dat", "huntersgates_living_time.dat"}
    require(set(summary) == names, "Missing original native wait/calendar files")
    decoded = {}
    for name in names:
        path = directory / name
        raw = bounded(path, 16 * 1024 * 1024)
        require(len(raw) == summary[name]["bytes"] and digest(path) == sha(summary[name]["sha256"]), "Changed original native file")
        decoded[name] = NbtReader(raw, level=True).root()
    wait = decoded["huntersgates_manual_wait.dat"]["data"]
    clock = decoded["huntersgates_living_time.dat"]["data"]
    level = decoded["level.dat"]["Data"]
    require(wait["schema"] == 1 and clock["schema"] == 1 and wait["seed"] == clock["world_seed"] == 4781901,
            "Wrong actual saved owners/schema")
    require(clock["settings"] == {"enabled": 1, "daylight_minutes": 60, "night_minutes": 35,
                                  "sunrise_minutes": 5, "sunset_minutes": 5} and clock["pause_reason"] == "NONE",
            "Selected original 105-minute clock was changed or paused")
    day, phase, fraction = point(clock["position"])
    native = day * 24000 + START[phase] + int(fraction * SPAN[phase])
    require(level["Time"] == clock["last_game_time"] and level["DayTime"] == clock["last_day_time"] == native,
            "Original solar metadata and clock checkpoint diverged")
    f32 = lambda value: struct.unpack(">f", struct.pack(">f", value))[0]
    native_fraction = min(f32(float(fraction * SPAN[phase] % 1)), struct.unpack(">f", bytes.fromhex("3f7fffff"))[0])
    require(level["neoDayTimeFraction"] == native_fraction and level["neoDayTimePerTick"] == f32(SPAN[phase] / DURATION[phase]),
            "Original fractional solar metadata diverged")
    require(wait["epoch"] == clock["epoch"] and wait["settings_revision"] == clock["settings_revision"],
            "Original receipt belongs to another clock")
    return wait, clock, level


def native_provider_pins(repository: Path) -> dict[str, str]:
    """Use the original combined locks and this full-pack profile's exact filter."""
    lock = json.loads((repository / "pack.lock.json").read_text())
    return {mod["filename"]: sha(mod["sha256"]) for mod in dependencies(repository, lock)
            if mod.get("runtimeGroup") not in ("cities", "transport")}


def native_provider_roster(mods: list[dict], pins: dict[str, str]) -> None:
    require(type(mods) is list and len(mods) == len(pins) >= 11
            and all(type(mod) is dict and set(mod) == {"name", "sha256"} for mod in mods)
            and len({mod["name"] for mod in mods}) == len(mods)
            and {mod["name"] for mod in mods} == set(pins), "Missing, extra or duplicate original native providers")
    for mod in mods:
        require(pins[mod["name"]] == sha(mod["sha256"]), "Native provider differs from its original combined dependency pin")


def visible_text(lines: list[str], name: str) -> None:
    require(type(lines) is list and lines and len(lines) <= 100 and all(type(line) is str and len(line) <= 512 for line in lines),
            "Missing original renderer's visible native chat components")
    # The original chat renderer returns newest visual line first and indents
    # wrapped continuations. Normalize only whitespace in those actual lines.
    rendered = " ".join(" ".join(reversed(lines)).split())
    require(("Native wait completed: 1200/1200" if name == "wait_completed" else "365-day calendar, no leap day") in rendered,
            "Requested calendar/receipt text was not in the actual visible chat window")


def verify(evidence: Path, source: str | None) -> dict:
    result = json.loads(bounded(evidence / "result.json", 16 * 1024 * 1024))
    require(result.get("schema") == 1 and result.get("status") == "passed", "Actual integrated client did not pass")
    if source is not None:
        require(len(source) == 40 and result.get("source_commit") == source, "Evidence is for another source")
        require(subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip() == source,
                "Checkout is not exact requested source")
        paths = ("addon", "tools", "tests", ".github/workflows", "pack.lock.json", "manifest.json", "overrides", "powers", "asset-library")
        clean = subprocess.run(["git", "diff", "--quiet", "HEAD", "--", *paths], cwd=ROOT)
        untracked = subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard", "--", *paths], cwd=ROOT, text=True)
        require(clean.returncode == 0 and not untracked.strip(), "Qualification inputs differ from the committed source")
    manifest = json.loads(bounded(evidence / "source-manifest.json", 4 * 1024 * 1024))
    require(manifest.get("schema") == 1 and manifest.get("runtime_profile") == PROFILE, "Wrong native runtime profile")
    identifier(manifest.get("fresh_run"))
    for group in ("source_files", "compiled_files"):
        require(type(manifest.get(group)) is dict and len(manifest[group]) > 100, "Incomplete native source/classes manifest")
        for relative, expected in manifest[group].items():
            path = (ROOT / relative).resolve()
            require(path.is_relative_to(ROOT) and digest(path) == sha(expected), "Changed source/compiled native input: " + relative)
    pins = native_provider_pins(ROOT)
    native_provider_roster(manifest.get("native_mods"), pins)
    for mod in manifest["native_mods"]:
        require(pins[mod["name"]] == digest(ROOT / "addon/.runtime-libs" / mod["name"]),
                "Original native dependency bytes differ")
    values = result.get("receipt_evidence", {})
    require(set(values) == {*LABELS, "rejoined_files"}, "Missing integrated native scenarios")
    identities = set()
    epoch = None
    for label in LABELS:
        value = values[label]; receipt(value, label)
        require(value["id"] not in identities and value["owner"] == result["player"], "Wrong/reused native wait identity")
        identities.add(value["id"])
        epoch = epoch or value["epoch"]
        require(value["epoch"] == epoch, "Calendar epoch changed across original rejoin")
        wait, clock, _ = original_files(evidence / label, value["original_files"])
        for key in ("id", "owner", "epoch", "settings_revision", "started_game_time", "requested_ticks", "reached_ticks", "status", "reason"):
            require(wait[key] == value[key], "Self-report differs from original native receipt: " + key)
        require(clock["last_game_time"] >= wait["started_game_time"] + wait["reached_ticks"], "Saved elapsed clock precedes receipt")
    persisted, _, _ = original_files(evidence / "shutdown", values["shutdown"]["original_files"])
    reopened, _, _ = original_files(evidence / "rejoined", values["rejoined_files"])
    require(persisted == reopened, "Interrupted original wait replayed after rejoin")
    observation = result.get("rejoin_observation", {})
    require(type(observation.get("before_game_time")) is int and type(observation.get("after_game_time")) is int
            and observation["after_game_time"] > observation["before_game_time"], "No actual elapsed native play after rejoin")
    shots = result.get("screenshots", {})
    require(set(shots) == {"calendar_before_wait", "wait_completed", "calendar_rejoined"}, "Missing actual rendered stages")
    for name, shot in shots.items():
        require(shot.get("filename") == name + ".png" and shot.get("screen") == "native_chat", "Wrong framebuffer source")
        path = evidence / shot["filename"]; raw = bounded(path, 16 * 1024 * 1024)
        require(raw.startswith(b"\x89PNG\r\n\x1a\n") and digest(path) == sha(shot["sha256"]), "Changed or invalid framebuffer")
        width, height = struct.unpack(">II", raw[16:24])
        require(width == shot["width"] >= 640 and height == shot["height"] >= 360 and shot["sampled_colors"] > 32,
                "Insufficient rendered framebuffer")
        visible_text(shot.get("visible_chat_lines"), name)
    from verify_native_rest_client import verify_rest
    rest = verify_rest(evidence, result)
    return {"status": "passed", "source": result["source_commit"], "native_requests": len(LABELS),
            "completed_actual_ticks": values["completed"]["reached_ticks"], "screenshots": len(shots), **rest}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source")
    parser.add_argument("--evidence", type=Path, default=ROOT / "addon/build/calendar-client-world/calendar-client-evidence")
    args = parser.parse_args()
    print(json.dumps(verify(args.evidence, args.source), indent=2))


if __name__ == "__main__":
    main()
