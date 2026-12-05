"""Independent native sleep/recovery evidence checks; synthetic controls are never runtime acceptance."""
from __future__ import annotations

from fractions import Fraction
import math
from pathlib import Path
import struct
import uuid

from verify_calendar_client import DURATION, SPAN, START, advance, point
from verify_offline_calendar_restart import NbtReader, bounded, digest, identifier, require, sha

LABELS = ("sleep_morning", "sleep_manual", "sleep_bed_loss", "rest_completed", "rest_damage", "rest_resources", "rest_replaced", "rest_shutdown")
EXPECTED = {
    "sleep_morning": ("SLEEP", "COMPLETED", {"NATIVE_MORNING_WAKE"}),
    "sleep_manual": ("SLEEP", "INTERRUPTED", {"UNSAFE_WORLD"}),
    "sleep_bed_loss": ("SLEEP", "INTERRUPTED", {"UNSAFE_WORLD"}),
    "rest_completed": ("REST", "COMPLETED", {"NATIVE_FOOD_RECOVERED"}),
    "rest_damage": ("REST", "INTERRUPTED", {"UNSAFE_WORLD"}),
    "rest_resources": ("REST", "INTERRUPTED", {"RECOVERY_RESOURCES_CHANGED"}),
    "rest_replaced": ("REST", "INTERRUPTED", {"SPRINT_OWNERSHIP_CHANGED"}),
    "rest_shutdown": ("REST", "INTERRUPTED", {"OWNER_UNAVAILABLE", "SERVER_STOPPED", "SERVER_RESTART"}),
}
BASE = {"schema", "seed", "id", "owner", "epoch", "settings_revision", "started_game_time", "requested_ticks", "reached_ticks", "status", "reason", "activity"}
ACTOR_FIELDS = {"health", "maximum_health", "food", "saturation", "exhaustion", "sleeping", "sleep_counter", "bed", "game_time"}


def finite(value, low: float = 0, high: float = float("inf")) -> bool:
    return type(value) in (int, float) and math.isfinite(value) and low <= value <= high


def actor(value: dict) -> None:
    require(type(value) is dict and set(value) == ACTOR_FIELDS, "Missing native activity actor observation")
    require(finite(value["maximum_health"], 0.01) and finite(value["health"], 0, value["maximum_health"])
            and type(value["food"]) is int and 0 <= value["food"] <= 20
            and finite(value["saturation"], 0, 20) and finite(value["exhaustion"], 0, 40)
            and type(value["sleeping"]) is bool and type(value["sleep_counter"]) is int and 0 <= value["sleep_counter"] <= 110
            and type(value["bed"]) is int and -(1 << 63) <= value["bed"] < 1 << 63
            and type(value["game_time"]) is int and value["game_time"] >= 0, "Invalid observed native health, food or bed")


def activity_receipt(value: dict, label: str) -> None:
    kind, status, reasons = EXPECTED[label]
    require(value.get("label") == label and value.get("activity") == kind
            and value.get("status") == status and value.get("reason") in reasons, "Wrong native activity outcome")
    for field in ("id", "owner", "epoch"):
        identifier(value.get(field))
    require(type(value.get("settings_revision")) is int and value["settings_revision"] >= 0, "Invalid native clock revision")
    reached, requested, start = value.get("reached_ticks"), value.get("requested_ticks"), value.get("started_game_time")
    require(all(type(n) is int for n in (reached, requested, start)) and start >= 0
            and 1 <= reached < requested <= 126000 and start + requested < 1 << 63, "Unproved native activity prefix or bound")
    if kind == "REST":
        require(requested == (1200 if label == "rest_completed" else 126000), "Changed original recovery request")
    else:
        _, phase, fraction = point(value["start_position"])
        until = (1 - fraction) * DURATION[phase]
        phase = (phase + 1) % 4
        while phase != 0:
            until += DURATION[phase]; phase = (phase + 1) % 4
        require(requested == (until.numerator + until.denominator - 1) // until.denominator,
                "Sleep bound differs from original selected daylight boundary")
    ticks = value.get("native_ticks")
    require(type(ticks) is list and len(ticks) == reached and all(type(n) is int for n in ticks)
            and ticks == list(range(start + 1, start + reached + 1)), "Native activity ticks skipped, duplicated or invented")
    ordinary, absent = value.get("ordinary_player_ticks"), value.get("absent_owner_terminal_ticks")
    require(type(ordinary) is int and type(absent) is int and absent in ((0, 1) if label == "rest_shutdown" else (0,))
            and ordinary + absent == reached and value.get("native_tick_rate") == 20, "Original activity player ticks changed")
    generations = value.get("sprint_generations")
    require(type(generations) is list and generations and all(type(g) is int and g > 0 for g in generations)
            and all(a < b for a, b in zip(generations, generations[1:]))
            and len(generations) >= max(1, (reached - 1) // 20), "Activity lost bounded native sprint ownership")
    require(advance(value["start_position"], reached) == point(value["last_position"]), "Activity jumped or paused original solar time")
    first, last = value.get("initial_actor"), value.get("terminal_actor")
    actor(first); actor(last); actor(value.get("saved_actor"))
    require(first["game_time"] == start and last["game_time"] == start + reached - absent
            and first["maximum_health"] == last["maximum_health"], "Native actor clock or health capacity changed")
    sleeping = value.get("native_sleeping_ticks")
    require(type(sleeping) is int and 0 <= sleeping <= ordinary
            and finite(value.get("observed_health_increase")), "Invalid native activity observations")
    if kind == "SLEEP":
        require(first["sleeping"] and not last["sleeping"] and first["bed"] == value.get("bed")
                and value.get("health_target") == value.get("native_food_healing") == 0
                and sleeping >= (100 if label == "sleep_morning" else 20), "Actual native sleep or exact wake cause is unproved")
        if label == "sleep_morning":
            require(last["sleep_counter"] >= 100, "Original morning wake counter was not observed")
    else:
        require(not first["sleeping"] and not last["sleeping"] and sleeping == 0 and value.get("bed") == 0
                and first["health"] < value.get("health_target") == first["maximum_health"]
                and first["food"] >= 18 and finite(value.get("native_food_healing"))
                and value["native_food_healing"] == value["observed_health_increase"], "Recovery credited unobserved or unrelated health")
        if label == "rest_completed":
            require(last["health"] == value["health_target"] and value["native_food_healing"] > 0
                    and abs(last["health"] - first["health"] - value["native_food_healing"]) < 0.0001,
                    "Rest did not reach full health through actual observed native food healing")
            energy = lambda state: 4 * (state["food"] + state["saturation"]) - state["exhaustion"]
            require(energy(first) - energy(last) + 0.0001 >= 6 * value["native_food_healing"], "Original food costs were bypassed")
        elif label == "rest_resources":
            require(last["food"] < 18 and last["health"] < last["maximum_health"], "Unrelated interruption cannot prove lost food resources")
        elif label == "rest_damage":
            control = value.get("damage_control")
            require(type(control) is dict and set(control) == {"id", "game_time", "observed_reached_ticks", "before_health", "after_damage", "after_heal"}
                    and control["id"] == value["id"] and type(control["game_time"]) is int
                    and type(control["observed_reached_ticks"]) is int and 20 <= control["observed_reached_ticks"] < requested
                    and reached == control["observed_reached_ticks"] + 1
                    and control["game_time"] in (start + control["observed_reached_ticks"], start + control["observed_reached_ticks"] + 1)
                    and finite(control["before_health"], 0.01, first["maximum_health"])
                    and finite(control["after_damage"], 0.001, control["before_health"])
                    and control["after_damage"] < control["before_health"] == control["after_heal"],
                    "Rest interruption lacks actual native damage bound to its exact observed prefix and net-zero later heal")


def native_files(directory: Path, summary: dict) -> tuple[dict, dict]:
    names = {"level.dat", "huntersgates_manual_wait.dat", "huntersgates_living_time.dat"}
    require(type(summary) is dict and set(summary) == names, "Missing original activity/calendar files")
    decoded = {}
    for name in names:
        path = directory / name; raw = bounded(path, 16 * 1024 * 1024)
        require(set(summary[name]) == {"sha256", "bytes"} and len(raw) == summary[name]["bytes"]
                and digest(path) == sha(summary[name]["sha256"]), "Changed original activity file")
        decoded[name] = NbtReader(raw, level=True).root()
    wait = decoded["huntersgates_manual_wait.dat"]["data"]
    clock = decoded["huntersgates_living_time.dat"]["data"]
    level = decoded["level.dat"]["Data"]
    require(wait["schema"] == 2 and clock["schema"] == 1 and wait["seed"] == clock["world_seed"] == 4781901,
            "Wrong original native activity owner/schema")
    fields = {"bed"} if wait.get("activity") == "SLEEP" else {"health_target", "native_food_healing"}
    require(wait.get("activity") in ("SLEEP", "REST") and set(wait) == BASE | fields, "Noncanonical original activity receipt")
    require(clock["settings"] == {"enabled": 1, "daylight_minutes": 60, "night_minutes": 35, "sunrise_minutes": 5, "sunset_minutes": 5}
            and clock["pause_reason"] == "NONE", "Native activity changed the selected clock")
    day, phase, fraction = point(clock["position"])
    native = day * 24000 + START[phase] + int(fraction * SPAN[phase])
    f32 = lambda n: struct.unpack(">f", struct.pack(">f", n))[0]
    native_fraction = min(f32(float(fraction * SPAN[phase] % 1)), struct.unpack(">f", bytes.fromhex("3f7fffff"))[0])
    require(level["Time"] == clock["last_game_time"] and level["DayTime"] == clock["last_day_time"] == native
            and level["neoDayTimeFraction"] == native_fraction and level["neoDayTimePerTick"] == f32(SPAN[phase] / DURATION[phase]),
            "Original solar metadata diverged during sleep or recovery")
    require(wait["epoch"] == clock["epoch"] and wait["settings_revision"] == clock["settings_revision"]
            and clock["last_game_time"] >= wait["started_game_time"] + wait["reached_ticks"], "Wrong persisted activity clock")
    return wait, clock


def player_file(directory: Path, summary: dict, state: dict, owner: str, filename: str) -> None:
    require(type(summary) is dict and set(summary) == {"filename", "sha256", "bytes"} and summary["filename"] == filename,
            "Wrong original native player evidence")
    path = directory / filename; raw = bounded(path, 8 * 1024 * 1024)
    require(len(raw) == summary["bytes"] and digest(path) == sha(summary["sha256"]), "Original native player file changed")
    saved = NbtReader(raw, level=True).root()
    ids = saved.get("UUID")
    require(type(ids) is tuple and len(ids) == 4 and str(uuid.UUID(int=sum((n & 0xFFFFFFFF) << (96 - i * 32) for i, n in enumerate(ids)))) == owner,
            "Native actor file belongs to another player")
    for observed, native in (("health", "Health"), ("food", "foodLevel"), ("saturation", "foodSaturationLevel"),
                             ("exhaustion", "foodExhaustionLevel"), ("sleep_counter", "SleepTimer")):
        require(saved.get(native) == state[observed], "Native actor observation differs from original saved field: " + native)
    sleeping = all(key in saved for key in ("SleepingX", "SleepingY", "SleepingZ"))
    require(sleeping == state["sleeping"], "Original sleeping posture differs from observation")
    if sleeping:
        packed = ((saved["SleepingX"] & 0x3FFFFFF) << 38) | ((saved["SleepingZ"] & 0x3FFFFFF) << 12) | (saved["SleepingY"] & 0xFFF)
        if packed >= 1 << 63:
            packed -= 1 << 64
        require(packed == state["bed"], "Original saved bed identity changed")


def framebuffer(evidence: Path, name: str, shot: dict, required_text: str) -> None:
    require(shot.get("filename") == name + ".png" and shot.get("screen") == "native_chat", "Wrong native activity framebuffer")
    path = evidence / shot["filename"]; raw = bounded(path, 16 * 1024 * 1024)
    require(raw.startswith(b"\x89PNG\r\n\x1a\n") and digest(path) == sha(shot["sha256"]), "Changed activity framebuffer")
    width, height = struct.unpack(">II", raw[16:24])
    require(width == shot["width"] >= 640 and height == shot["height"] >= 360 and shot["sampled_colors"] > 32, "Insufficient native activity framebuffer")
    lines = shot.get("visible_chat_lines")
    require(type(lines) is list and 0 < len(lines) <= 100 and all(type(line) is str and len(line) <= 512 for line in lines),
            "Missing actual visible activity components")
    rendered = " ".join(" ".join(reversed(lines)).split())
    require(required_text in rendered, "Native activity receipt absent from actual rendered chat")


def verify_rest(evidence: Path, result: dict) -> dict:
    values = result.get("rest_evidence")
    require(type(values) is dict and set(values) == {*LABELS, "rest_rejoined_files"}, "Missing actual native sleep/recovery scenarios")
    identities = {value["id"] for label, value in result["receipt_evidence"].items() if label != "rejoined_files"}
    for label in LABELS:
        value = values[label]; activity_receipt(value, label)
        require(value["owner"] == result["player"] and value["id"] not in identities, "Wrong or reused native activity identity")
        identities.add(value["id"])
        saved, _ = native_files(evidence / label, value["original_files"])
        for key in BASE - {"schema", "seed"} | ({"bed"} if value["activity"] == "SLEEP" else {"health_target", "native_food_healing"}):
            require(saved[key] == value[key], "Native activity self-report differs from original receipt: " + key)
        player_file(evidence / label, value["initial_actor_file"], value["initial_actor"], value["owner"], "initial_player.dat")
        player_file(evidence / label, value["terminal_actor_file"], value["saved_actor"], value["owner"], "terminal_player.dat")
    require(len({values[label]["epoch"] for label in LABELS[:3]}) == 3, "Controlled pre-admission night setup reused an active clock epoch")
    require(all(values[label]["epoch"] == values["sleep_bed_loss"]["epoch"] for label in LABELS[3:]), "Recovery activities replaced the established clock")
    old, _ = native_files(evidence / "rest_shutdown", values["rest_shutdown"]["original_files"])
    reopened, _ = native_files(evidence / "rest_rejoined", values["rest_rejoined_files"])
    require(old == reopened, "Native recovery replayed after original save/reopen")
    observation = result.get("rest_observation", {})
    require(type(observation.get("before_game_time")) is int and type(observation.get("after_game_time")) is int
            and observation["after_game_time"] > observation["before_game_time"], "No actual native gameplay after recovery rejoin")
    reports = observation.get("native_sprint_reports")
    require(type(reports) is list and len(reports) == 2 and [report.get("window") for report in reports] == ["replacement", "ordinary"]
            and all(set(report) == {"window", "key", "text"} and report["key"] == "commands.tick.sprint.report"
                    and type(report["text"]) is str and 0 < len(report["text"]) <= 2048 for report in reports),
            "Automatic burst feedback escaped or ordinary administrative feedback was suppressed")
    shots = result.get("rest_screenshots", {})
    require(set(shots) == {"sleep_native_morning", "rest_native_food", "rest_rejoined"}, "Missing actual native activity screenshots")
    for name, text in (("sleep_native_morning", "native_morning_wake"), ("rest_native_food", "native_food_recovered"),
                       ("rest_rejoined", "Native rest interrupted")):
        framebuffer(evidence, name, shots[name], text)
    return {"native_activity_requests": len(LABELS), "native_activity_screenshots": len(shots),
            "actual_food_healing": values["rest_completed"]["native_food_healing"], "automatic_sprint_reports": 0,
            "ordinary_admin_reports": len(reports)}
