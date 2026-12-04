"""Verify real rendered recognition controls, a new-process reopen, and scoped timings."""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import math
import os
from pathlib import Path
import re
from uuid import UUID

from compatibility import scrub
from verify_native_gui_text import _decode_png

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/recognition-client-world"
EVIDENCE = CLIENT / "recognition-evidence"
SCOPE = "public Hunter recognition integrated-client acceptance"
INPUT = "actual native-screen mouse clicks and client command packets in a disposable integrated world"
WORLD = "hunters-gates-recognition-smoke"
GREETING = "message.huntersgates.recognition.raids"
PERFORMANCE_SCOPE = ("Warm-cache real integrated-server recognition dispatch; concealed canonical observers exercise full rejected pages. "
                     "Fixture setup/anchoring and read-only spatial/cursor audits are excluded. Timings include host scheduling/GC effects "
                     "and establish neither frame rate nor arbitrary-world capacity.")
PROVENANCE = ("Fresh disposable survival owner; native Fighter awakening and Association registration; 25 distinct calls to "
              "RankerCareerManager.recordGateClear publish the public Veteran Hunter achievement. A supported elevated pad and "
              "stationary canonical native Hunter bodies isolate the encounter. These callbacks are a test fixture, not a Gate-combat "
              "playthrough. No recognition method, owner authority, clock or cooldown is replaced.")
JSON_LIMIT = 1024 * 1024
PNG_LIMIT = 4_000_000
DIAGNOSTIC_LIMIT = 256 * 1024
CAPTURES = {
    "initial": ("recognition_policy_off", "recognition_policy_on", "recognition_greeting"),
    "reopen": ("recognition_policy_reopened",),
}
CHECKS = {
    "initial": (
        "actual singleplayer owner joined", "native society ready",
        "prepare disposable recognition site", "recognition site entity sections ready",
        "prepare native public achievement and canonical witness",
        "command enable changes actual owner policy", "command disable changes actual owner policy",
        "recognition_policy_off screenshot saved", "GUI first enable changes actual owner policy",
        "recognition_policy_on screenshot saved", "GUI disable changes actual owner policy",
        "GUI second enable changes actual owner policy", "bounded recognition measurements complete",
        "automatic translated greeting delivered to connected client",
        "one automatic greeting preserves rewards and records memory", "recognition_greeting screenshot saved",
        "capture native state before actual process shutdown", "save and disconnect actual recognition world",
        "integrated server fully stopped", "save cross-process checkpoint after native world shutdown",
    ),
    "reopen": (
        "second process title screen ready", "open exact saved world in second process",
        "saved singleplayer owner rejoins", "restored native society ready",
        "saved witness canonical body loaded",
        "verify persisted recognition in newly loaded native state", "observe live reopened world without replay",
        "persisted observer cooldown prevents duplicate recognition", "reopened client receives no duplicate greeting",
        "send actual status command after process restart", "restored status feedback received",
        "status command preserves restored policy", "recognition_policy_reopened screenshot saved",
        "clean disposable recognition fixture after persistence verification",
        "save and disconnect actual recognition world", "integrated server fully stopped",
    ),
}
IDENTITIES = ("player_id", "observer_profile_id")
REWARDS = ("native_clears", "civic_clears", "wallet", "xp", "rank", "learned_skills")
PERSISTED = (*IDENTITIES, "enabled", "policy_revision", "global_tick", "observer_tick", "memory_count", *REWARDS)


def require(value, message):
    if not value:
        raise ValueError(message)


def finite(value):
    return type(value) in (int, float) and math.isfinite(value)


def integer(value, minimum=0):
    # Gson's JSON-safe checkpoint maps decode whole numbers as doubles on reopen.
    return finite(value) and value >= minimum and value <= 2**63 - 1 and value == int(value)


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate recognition evidence key: " + key)
        result[key] = value
    return result


def reject_constant(value):
    raise ValueError("Nonfinite recognition evidence constant: " + value)


def load_json(path, limit=JSON_LIMIT):
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= limit,
            "Missing, linked or oversized recognition report: " + path.name)
    with path.open("rb") as stream:
        raw = stream.read(limit + 1)
    require(len(raw) <= limit, "Recognition report exceeded its read bound")
    result = json.loads(raw.decode("utf-8"), object_pairs_hook=unique_object, parse_constant=reject_constant)
    require(type(result) is dict, "Recognition report must be an object: " + path.name)
    return result, raw


def uuid(value):
    require(type(value) is str and len(value) == 36, "Missing canonical native UUID")
    parsed = UUID(value)
    require(str(parsed) == value and parsed.int != 0, "Invalid canonical native UUID")
    return parsed


def uuid_order(value):
    parsed = uuid(value).int
    def signed(half):
        return half if half < 2**63 else half - 2**64
    return signed(parsed >> 64), signed(parsed & (2**64 - 1))


def verify_performance(performance):
    require(type(performance) is dict and type(performance.get("schema")) is int and performance["schema"] == 1
            and performance.get("status") == "pass" and performance.get("error") is None
            and performance.get("scope") == PERFORMANCE_SCOPE, "Missing scoped actual dispatcher measurements")
    require(performance.get("scan_interval_ticks") == 20
            and performance.get("limits_ms") == {"p95": 50.0, "max": 250.0}, "Timing interval or budgets changed")
    require(all(performance.get(key) is False for key in
                ("attempt_counter_instrumented", "clock_mutated", "cursor_mutated_by_probe")),
            "Timing must disclose uninstrumented attempts and preserve the real clock/cursor")
    cases = performance.get("cases")
    require(type(cases) is dict and set(cases) == {"16", "128"}, "Both fixed live crowds must be measured")
    summaries = {}
    for size in (16, 128):
        row = cases[str(size)]
        expected = {"crowd_size": size, "warmup_passes": 8, "measured_passes": 32,
                    "cursor_pages_verified": 40, "selector_max_retained": 16,
                    "measured_unique_candidates": size, "measured_full_rotations": 32 * 16 // size,
                    "remaining_fixture_bodies": 0}
        require(type(row) is dict and all(integer(row.get(key)) and row[key] == value for key, value in expected.items()),
                "Incomplete bounded workload or crowd cleanup: " + str(size))
        require(all(row.get(key) is True for key in ("zero_recognition_memories", "global_cooldown_unchanged",
                    "canonical_bodies_continuous", "setup_and_audit_excluded", "timing_limits_passed")),
                "Timing needs unchanged checkpoints and continuously loaded canonical bodies")
        require(integer(row.get("global_checkpoint"), -1)
                and all(integer(row.get(key), 1) for key in ("heap_before_bytes", "heap_after_bytes")),
                "Missing real checkpoint or heap observations")
        require(integer(row.get("continuous_tick_observations"), 781)
                and integer(row.get("minimum_live_fixture_bodies")) and row["minimum_live_fixture_bodies"] == size,
                "Crowd must remain continuously alive on every natural tick between dispatches")
        identities = row.get("fixture_entity_ids")
        require(type(identities) is list and len(identities) == size and len(set(identities)) == size,
                "Crowd must contain the exact distinct native bodies")
        require(identities == sorted(identities, key=uuid_order), "Crowd UUIDs must use actual Java UUID ordering")
        samples = row.get("samples")
        require(type(samples) is list and len(samples) == 32, "Need 32 actual dispatcher samples per crowd")
        visits, elapsed, previous_tick, previous_cursor = Counter(), [], None, None
        for sample in samples:
            require(type(sample) is dict and integer(sample.get("game_tick"), 1)
                    and sample["game_tick"] % 20 == 0 and integer(sample.get("elapsed_ns")),
                    "Invalid natural scan tick or elapsed nanoseconds")
            require(sample.get("spatial_candidates") == size and sample.get("selector_retained") == 16,
                    "Timing sample did not traverse its fixed crowd and retain a full bounded page")
            before, after = sample.get("cursor_before"), sample.get("cursor_after")
            require(type(before) is str and (before == "" or str(uuid(before)) == before), "Invalid prior cursor")
            uuid(after)
            if previous_tick is not None:
                require(sample["game_tick"] - previous_tick == 20 and before == previous_cursor,
                        "Measured scans skipped time or reset the production cursor")
            ordered = identities if before == "" else sorted(identities, key=lambda item: (uuid_order(item) <= uuid_order(before), uuid_order(item)))
            page = ordered[:16]
            require(after == page[-1], "Production cursor did not finish the independently computed circular page")
            visits.update(page)
            elapsed.append(sample["elapsed_ns"] / 1_000_000.0)
            previous_tick, previous_cursor = sample["game_tick"], after
        require(set(visits) == set(identities) and set(visits.values()) == {32 * 16 // size},
                "Measured crowd identities did not receive equal full rotations")
        first, last = row.get("first_game_tick"), row.get("last_game_tick")
        require(integer(first, 1) and first % 20 == 0 and last == first + 39 * 20
                and samples[0]["game_tick"] == first + 8 * 20 and samples[-1]["game_tick"] == last,
                "Warmup and measured passes must share consecutive actual server boundaries")
        ordered = sorted(elapsed)
        calculated = {"samples": 32, "mean": sum(elapsed) / 32,
                      **{name: ordered[math.ceil(32 * quantile) - 1]
                         for name, quantile in (("p50", .5), ("p95", .95), ("p99", .99))}, "max": ordered[-1]}
        metric = row.get("dispatcher_ms")
        require(type(metric) is dict and set(metric) == set(calculated) and metric.get("samples") == 32,
                "Missing actual dispatcher timing statistics")
        require(all(finite(metric[key]) and math.isclose(metric[key], value, rel_tol=1e-9, abs_tol=1e-6)
                    for key, value in calculated.items()), "Timing statistics differ from actual nanosecond samples")
        require(calculated["p95"] <= 50.0 and calculated["max"] <= 250.0, "Scoped dispatcher timing budget exceeded")
        summaries[str(size)] = calculated
    return summaries


def verify_server(initial, reopened, checkpoint):
    require(all(type(row) is dict for row in (initial, reopened, checkpoint)), "Missing native server/checkpoint receipts")
    identity = {key: initial.get(key) for key in IDENTITIES}
    for value in identity.values():
        uuid(value)
    require(identity["player_id"] != identity["observer_profile_id"], "Witness must be a distinct native Hunter")
    for row in (initial, reopened, checkpoint):
        require(all(row.get(key) == value for key, value in identity.items()), "Native player or witness identity changed")
        require(integer(row.get("country")) and 0 <= row["country"] < 64 and row["country"] == initial["country"], "Saved country changed")
    initial_body, reopened_body = initial.get("observer_entity_id"), reopened.get("observer_entity_id")
    uuid(initial_body)
    uuid(reopened_body)
    require(all(row.get("initial_body_id") == initial_body for row in (initial, reopened, checkpoint))
            and checkpoint.get("observer_entity_id") == initial_body
            and reopened.get("reopened_body_id") == reopened_body
            and reopened.get("body_identity_preserved") is (initial_body == reopened_body)
            and reopened.get("current_canonical_verified") is True,
            "Native body reuse or rematerialization must follow the saved profile's actual canonical pointer")
    for row in (initial, reopened):
        require(row.get("fixture_provenance") == PROVENANCE and row.get("native_clear_callbacks") == 25,
                "Native achievement setup must disclose its actual test callbacks")
    require(checkpoint.get("schema") == 1 and checkpoint.get("observer_name") == "Recognition acceptance witness",
            "Invalid native handoff fixture")
    baseline = initial.get("baseline")
    require(type(baseline) is dict and baseline == reopened.get("baseline") == checkpoint.get("baseline"), "Reward baseline changed across processes")
    require(baseline.get("native_clears") == 25 and baseline.get("civic_clears") == 25,
            "The fresh fixture must derive public history from exactly 25 native callbacks")
    require(integer(baseline.get("wallet")) and finite(baseline.get("xp")) and baseline["xp"] >= 0
            and type(baseline.get("rank")) is str and 0 < len(baseline["rank"]) <= 16
            and type(baseline.get("learned_skills")) is list and len(baseline["learned_skills"]) <= 1024
            and all(type(skill) is str and len(skill) <= 256 for skill in baseline["learned_skills"]), "Malformed native reward baseline")
    saved = initial.get("saved")
    require(type(saved) is dict and saved == reopened.get("saved") == checkpoint.get("saved"), "Saved native checkpoint changed")
    snapshots = [("prepared", initial.get("prepared")), ("recognized", initial.get("recognized")),
                 ("saved", saved), ("reopened", reopened.get("reopened")), ("no_replay", reopened.get("no_replay"))]
    for name, row in snapshots:
        require(type(row) is dict and all(row.get(key) == value for key, value in identity.items()), "Snapshot identity missing: " + name)
        require(row.get("observer_entity_id") == (reopened_body if name in ("reopened", "no_replay") else initial_body),
                "Snapshot body differs from its process's actual canonical witness: " + name)
        require(row.get("can_edit") is True and row.get("observer_present") is True,
                "Snapshot needs actual owner authority and canonical physical witness: " + name)
        require(all(row.get(key) == baseline[key] for key in REWARDS), "Recognition changed counters, money, XP, rank or learned skills")
        require(all(integer(row.get(key)) for key in ("policy_revision", "game_tick", "memory_count"))
                and finite(row.get("observer_distance")) and row["observer_distance"] >= 0,
                "Invalid measured native snapshot: " + name)
        if name == "prepared":
            require(row.get("enabled") is False and row.get("observer_concealed") is True and row["observer_distance"] > 8
                    and row["memory_count"] == 0 and row.get("global_tick") == -1 and row.get("observer_tick") == -1,
                    "Initial owner policy or concealed remote witness was not clean")
        else:
            require(row.get("enabled") is True and row.get("observer_concealed") is False and row["observer_distance"] <= 8
                    and row["memory_count"] == 1 and integer(row.get("global_tick"))
                    and row["global_tick"] == row.get("observer_tick") <= row["game_tick"],
                    "Real encounter needs exactly one private memory and committed cooldowns: " + name)
    for name in ("reopened", "no_replay"):
        require(all(reopened[name].get(key) == saved.get(key) for key in PERSISTED), "Persisted state changed: " + name)
    require(reopened["reopened"]["game_tick"] >= saved["game_tick"]
            and reopened["no_replay"]["game_tick"] - reopened["reopened"]["game_tick"] >= 60
            and reopened["no_replay"]["game_tick"] - saved["observer_tick"] < 12000,
            "No-replay proof must observe 60 real server ticks within the saved observer cooldown")
    memory = initial.get("recognition_memory")
    require(type(memory) is dict and memory == reopened.get("recognition_memory") == checkpoint.get("recognition_memory")
            and integer(memory.get("cycle")) and memory.get("kind") == "PUBLIC_RECOGNITION"
            and memory.get("other") == identity["player_id"] and memory.get("public_record") is False
            and type(memory.get("text")) is str and 0 < len(memory["text"]) <= 180, "Private native memory did not persist exactly")
    controls = initial.get("controls")
    require(type(controls) is list and len(controls) == 5 and reopened.get("controls") == [], "Owner controls must perform five initial transitions only")
    previous = initial["prepared"]["policy_revision"]
    for control, enabled in zip(controls, (True, False, True, False, True)):
        require(type(control) is dict and control.get("enabled") is enabled and control.get("previous_revision") == previous
                and control.get("revision") == previous + 1 and integer(control.get("game_tick")), "Owner command/GUI transition lacks its exact revision")
        previous += 1
    require(saved["policy_revision"] == previous, "Saved revision must follow the five actual controls")
    required = {
        "initial": ("actual_owner", "native_registration", "native_clear_callbacks", "canonical_observer", "exactly_one_private_memory", "no_rewards", "saved_checkpoint"),
        "reopen": ("actual_owner", "persisted_setting", "persisted_revision", "persisted_cooldowns", "persisted_memory", "persisted_counters_rewards", "persisted_native_identity", "no_rewards", "cooldown_no_replay"),
    }
    for stage, row in (("initial", initial), ("reopen", reopened)):
        checks = row.get("checks")
        require(type(checks) is dict and all(checks.get(key) is True for key in required[stage]), "Incomplete native acceptance checks: " + stage)
    require(reopened.get("owned_entities_removed") is True and reopened.get("position_restored") is True,
            "Reopened native fixture did not complete cleanup")
    return {**identity, "initial_body_id": initial_body, "reopened_body_id": reopened_body,
            "body_identity_preserved": initial_body == reopened_body, "current_canonical_verified": True}


def verify_captures(evidence, stage, report):
    captures = report.get("screenshots")
    require(type(captures) is dict and set(captures) == set(CAPTURES[stage]), "Missing or unexpected rendered captures: " + stage)
    last_render = last_world = 0
    hashes = []
    for name in CAPTURES[stage]:
        row = captures[name]
        require(type(row) is dict and row.get("filename") == name + ".png", "Unexpected recognition capture path")
        path = evidence / (name + ".png")
        require(path.is_file() and not path.is_symlink() and 1000 <= path.stat().st_size <= PNG_LIMIT,
                "Missing, linked or unbounded recognition PNG: " + name)
        with path.open("rb") as stream:
            data = stream.read(PNG_LIMIT + 1)
        require(len(data) <= PNG_LIMIT and hashlib.sha256(data).hexdigest() == row.get("sha256"), "Recognition PNG hash mismatch: " + name)
        width, height, channels, pixels = _decode_png(data)
        colors = {bytes(pixels[y][x * channels:(x + 1) * channels]) for y in range(0, height, 9) for x in range(0, width, 9)}
        require((width, height) == (row.get("width"), row.get("height")) and len(colors) > 32
                and len(colors) == row.get("sampled_colors"), "Blank or mismatched rendered recognition pixels: " + name)
        render, world = row.get("render_frame"), row.get("world_frame")
        require(integer(render, 1) and integer(world, 1) and last_render < render <= report["rendered_frames"]
                and last_world <= world <= report["world_frames"], "Capture lacks ordered actual rendered/world frames: " + name)
        last_render, last_world = render, world
        hashes.append(row["sha256"])
        if name == "recognition_greeting":
            text = row.get("resolved_text")
            require(row.get("rendered_chat") is True and row.get("translation_key") == GREETING
                    and type(text) is str and 0 < len(text) <= 512 and "message.huntersgates." not in text
                    and "Your Gate clear record is impressive." in text, "Actual delivered greeting was not resolved and rendered")
        else:
            enabled = name != "recognition_policy_off"
            lines = row.get("policy_lines")
            require(row.get("page") == "SETTINGS" and row.get("recognition_enabled") is enabled
                    and row.get("owner_control_visible") is True and row.get("gui_scale") == 2
                    and row.get("policy_row") == "Public Hunter recognition"
                    and type(lines) is list and 0 < len(lines) <= 16 and all(type(line) is str and len(line) <= 512 for line in lines)
                    and ("Nearby greetings: On" if enabled else "Nearby greetings: Off") in lines
                    and ("Nearby greetings: Off" if enabled else "Nearby greetings: On") not in lines,
                    "Rendered policy lacks its actual authoritative row/control: " + name)
    if stage == "initial":
        require(len(set(hashes)) == 3, "Off/on policy and greeting must be different actual framebuffers")
    return len(captures)


def verify(evidence=EVIDENCE, expected=None, *, run_id=None, run_attempt=None, outcomes=None):
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "")
    require(type(expected) is str and re.fullmatch(r"[0-9a-f]{40}", expected), "Exact source commit is required")
    evidence = Path(evidence).resolve()
    reports = {stage: load_json(evidence / (stage + ".json"))[0] for stage in CAPTURES}
    initial, reopened = reports["initial"], reports["reopen"]
    for stage, report in reports.items():
        require(type(report.get("schema")) is int and report["schema"] == 1 and report.get("status") == "passed"
                and report.get("source_commit") == expected and report.get("scope") == SCOPE
                and report.get("stage") == stage and report.get("error") is None and report.get("input") == INPUT,
                "Rendered stage did not pass for this exact source/scope: " + stage)
        require(integer(report.get("process_id"), 1) and report.get("world_folder") == WORLD
                and all(integer(report.get(key), 1) for key in ("world_frames", "rendered_frames")), "Missing real process/world/frame identity")
        require(all(type(report.get(key)) is str and re.fullmatch(r"[1-9][0-9]{0,19}", report[key]) for key in ("run_id", "run_attempt")),
                "Rendered evidence requires exact workflow run/attempt identity")
        checks = report.get("checks")
        require(type(checks) is list and len(checks) <= 128 and all(type(check) is str and 0 < len(check) <= 256 for check in checks)
                and len(checks) == len(set(checks)) and set(CHECKS[stage]).issubset(checks), "Incomplete actual client interaction checks: " + stage)
        indices = [checks.index(check) for check in CHECKS[stage]]
        require(indices == sorted(indices), "Client interaction checkpoints are out of order")
        require(report.get("commands") == (["enable", "disable"] if stage == "initial" else ["status"]), "Actual command sequence differs")
    require(initial["run_id"] == reopened["run_id"] and initial["run_attempt"] == reopened["run_attempt"], "Stages came from different workflow attempts")
    require((run_id is None or initial["run_id"] == str(run_id))
            and (run_attempt is None or initial["run_attempt"] == str(run_attempt)), "Stale rendered workflow receipt")
    require(initial["process_id"] != reopened["process_id"] and initial.get("first_process_id") == 0
            and reopened.get("first_process_id") == initial["process_id"], "A genuine second client JVM is required")
    checkpoint, raw = load_json(evidence / "checkpoint.json", 131072)
    digest = hashlib.sha256(raw).hexdigest()
    require(initial.get("checkpoint_sha256") == reopened.get("checkpoint_sha256") == digest
            and checkpoint.get("schema") == 1 and checkpoint.get("source_commit") == expected
            and checkpoint.get("world_folder") == WORLD and checkpoint.get("process_id") == initial["process_id"],
            "Stages do not share the exact saved-world checkpoint")
    identity = verify_server(initial.get("server"), reopened.get("server"), checkpoint.get("server"))
    require(reopened.get("performance") == {}, "Reopen must not claim another crowd measurement")
    timings = verify_performance(initial.get("performance"))
    captures = sum(verify_captures(evidence, stage, report) for stage, report in reports.items())
    if outcomes is not None:
        require(outcomes == {"initial": "success", "reopen": "success"}, "Both actual client launches must exit successfully")
    return {"schema": 1, "status": "passed", "source_commit": expected, "run_id": initial["run_id"],
            "run_attempt": initial["run_attempt"], "scope": SCOPE, "process_ids": [initial["process_id"], reopened["process_id"]],
            "world_folder": WORLD, "native_identity": identity, "checkpoint_sha256": digest, "screenshots": captures,
            "reopened_without_replay": True, "performance_scope": PERFORMANCE_SCOPE, "dispatcher_ms": timings}


def collect(client=CLIENT, evidence=EVIDENCE, stage="initial"):
    require(stage in CAPTURES, "Diagnostics require an exact client stage")
    client, evidence = Path(client), Path(evidence)
    evidence.mkdir(parents=True, exist_ok=True)
    result = {"schema": 1, "stage": stage, "byte_limit_per_file": DIAGNOSTIC_LIMIT, "file_limit": 2, "files": [], "errors": []}
    candidates = [("latest.log", client / "logs/latest.log", True)]
    try:
        crash = max((path for path in (client / "crash-reports").glob("*.txt") if path.is_file()),
                    key=lambda path: (path.stat().st_mtime_ns, path.name), default=None)
        if crash is not None:
            candidates.append(("crash.txt", crash, False))
    except OSError as error:
        result["errors"].append(scrub(str(error))[:2000])
    for name, path, tail in candidates[:2]:
        try:
            if not path.is_file() or path.is_symlink():
                continue
            with path.open("rb") as stream:
                size = os.fstat(stream.fileno()).st_size
                if tail:
                    stream.seek(max(0, size - DIAGNOSTIC_LIMIT))
                data = stream.read(DIAGNOSTIC_LIMIT)
            text = scrub(data.decode("utf-8", errors="replace"))
            text = re.sub(r"(?i)((?:--)?(?:access[_-]?token|refresh[_-]?token)(?:[\s,=:]+))[^\s,]+", r"\1[REDACTED]", text)
            encoded = text.encode("utf-8")
            retained = encoded[:DIAGNOSTIC_LIMIT].decode("utf-8", errors="ignore").encode("utf-8")
            target = evidence / ("diagnostic-" + stage + "-" + name)
            target.write_bytes(retained)
            result["files"].append({"artifact": target.name, "source": str(path.relative_to(client)),
                                    "portion": "tail" if tail else "head", "source_bytes": size,
                                    "read_bytes": len(data), "retained_bytes": len(retained),
                                    "truncated": size > len(data) or len(encoded) > len(retained)})
        except OSError as error:
            result["errors"].append(scrub(str(error))[:2000])
    (evidence / ("diagnostics-" + stage + ".json")).write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=EVIDENCE)
    parser.add_argument("--expected-source", default=None)
    parser.add_argument("--collect-only", action="store_true")
    parser.add_argument("--stage", choices=tuple(CAPTURES), default="initial")
    args = parser.parse_args()
    if args.collect_only:
        print(json.dumps(collect(args.evidence.parent, args.evidence, args.stage), indent=2))
        return 0
    try:
        result = verify(args.evidence, args.expected_source, run_id=os.environ.get("GITHUB_RUN_ID"),
                        run_attempt=os.environ.get("GITHUB_RUN_ATTEMPT"), outcomes={
                            stage: os.environ.get("HG_RECOGNITION_" + stage.upper() + "_OUTCOME", "") for stage in CAPTURES})
    except Exception as error:
        result = {"schema": 1, "status": "failed", "source_commit": args.expected_source or os.environ.get("GITHUB_SHA", ""),
                  "scope": SCOPE, "error": scrub(str(error))[:2000]}
    args.evidence.mkdir(parents=True, exist_ok=True)
    (args.evidence / "verification.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))
    return 0 if result["status"] == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
