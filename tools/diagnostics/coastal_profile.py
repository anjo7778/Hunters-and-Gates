"""Observe the existing coastal gate without changing its source, clock or bounds.

Only the three diagnostic additions may differ from the reviewed production tree.
The fixture retains the actual checkout's GITHUB_SHA. This is a sampled diagnostic
run, not an alternative acceptance gate. Raw worlds, accounts, JVM environment
events, and unfiltered recordings are never included in the upload directory.
"""
from __future__ import annotations

from contextlib import contextmanager
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import signal
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = Path(os.environ.get("HG_PROFILE_OUTPUT", ROOT / "test-results/coastal-profile")).resolve()
PRIVATE = OUTPUT.with_name(OUTPUT.name + "-private")
GAME = ROOT / "addon/build/modern-test-world"
REFERENCE = "e7145eadc212f66037f95d459cfdb7bb1977ca48"
BASE = "cbc7e88d04fb9da365f45b61521d43b827b648c3"
BASE_TREE = "6d4d6778e8c62e9ff651b6644859b2283e372bbd"
ADDITIONS = {
    ".github/workflows/coastal-profile.yml",
    "tools/diagnostics/coastal_profile.py",
    "tools/diagnostics/coastal_profile.gradle",
}
EVENTS = {
    "jdk.ExecutionSample", "jdk.NativeMethodSample", "jdk.ObjectAllocationSample",
    "jdk.ThreadAllocationStatistics", "jdk.JavaMonitorEnter", "jdk.GCHeapSummary",
    "jdk.GarbageCollection", "jdk.GCPhasePause", "jdk.CPULoad", "jdk.ThreadCPULoad",
    "jdk.DataLoss",
}
# These registered native events can have an enabled-by-default annotation even
# when absent from the JDK profile. None is needed for this CPU/allocation sample.
NATIVE_EVENTS = {
    "minecraft.ChunkGeneration", "minecraft.ChunkRegionRead", "minecraft.ChunkRegionWrite",
    "minecraft.LoadWorld", "minecraft.NetworkSummary", "minecraft.PacketReceived",
    "minecraft.PacketSent", "minecraft.ServerTickTime",
}
TARGET = "explore only coastal_ferry endpoint footprints"
DUMP_SECONDS = (60, 140, 210)
STARTUP_DUMP_SECONDS = (30, 75)
MAX_RECORDING_BYTES = 80 * 1024 * 1024  # The 64 MiB rolling limit plus a native chunk.

sys.path.insert(0, str(ROOT / "tools"))
from compatibility import scrub  # noqa: E402


def now():
    return datetime.now(timezone.utc).isoformat()


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def write_json(path, value):
    temporary = path.with_suffix(".tmp")
    temporary.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")
    temporary.replace(path)


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)


def jdk_tool(name, *args, timeout=30):
    executable = Path(os.environ["JAVA_HOME"]) / "bin" / name
    return subprocess.run(
        [str(executable), "-J-Xms16m", "-J-Xmx128m", "-J-XX:ActiveProcessorCount=1", *args],
        text=True, capture_output=True, timeout=timeout,
    )


def clean_text(text):
    return re.sub(r"(?i)((?:--)?(?:access[_-]?token|refresh[_-]?token)[\s,=:]+)[^\s,]+",
                  r"\1[REDACTED]", scrub(text))


def source_proof():
    actual = git("rev-parse", "HEAD").decode().strip()
    if os.environ.get("GITHUB_SHA") != actual:
        raise ValueError("GITHUB_SHA must identify the actual diagnostic checkout; do not stamp the old reference SHA.")
    if git("rev-parse", BASE + "^{tree}").decode().strip() != BASE_TREE:
        raise ValueError("The PR base no longer has the exact e7145/CBC production tree.")
    if git("status", "--porcelain", "--untracked-files=no").strip():
        raise ValueError("Tracked source files have local modifications.")

    def entries(revision):
        return {entry.split(b"\t", 1)[1].decode(): entry
                for entry in git("ls-tree", "-r", "-z", revision).split(b"\0") if entry}

    original, current = entries(BASE), entries("HEAD")
    added = set(current) - set(original)
    if added != ADDITIONS or {key: value for key, value in current.items() if key not in ADDITIONS} != original:
        raise ValueError("Only the three new diagnostic files may differ; production, fixtures and existing workflows must match exactly.")
    manifest = b"\0".join(original[key] for key in sorted(original)) + b"\0"
    important = ("addon/src/main", "addon/src/clientTest", "addon/src/modernClientTest", "addon/src/gameTest", "addon/build.gradle",
                 "addon/gradle.properties", "pack.lock.json", "overrides", ".github/workflows/modern-world.yml")
    source_ids = {}
    for path in important:
        entry = git("ls-tree", "-z", "HEAD", "--", path).split(b"\0", 1)[0]
        source_ids[path] = entry.split(b"\t", 1)[0].split()[-1].decode() if entry else None
    return {
        "diagnostic_checkout_commit": actual,
        "diagnostic_pr_head_commit": os.environ.get("HG_PROFILE_HEAD"),
        "production_reference_commit": REFERENCE,
        "equivalent_base_commit": BASE,
        "production_reference_tree": BASE_TREE,
        "unchanged_original_files": len(original),
        "unchanged_original_manifest_sha256": hashlib.sha256(manifest).hexdigest(),
        "original_source_git_ids": source_ids,
        "absent_reference_paths": [path for path, identity in source_ids.items() if identity is None],
        "diagnostic_additions": {path: digest(ROOT / path) for path in sorted(ADDITIONS)},
        "fixture_source_commit": actual,
        "github_run_id": os.environ.get("GITHUB_RUN_ID"),
        "github_run_attempt": os.environ.get("GITHUB_RUN_ATTEMPT"),
    }


def prepare():
    proof = source_proof()
    if OUTPUT.exists() or PRIVATE.exists():
        raise ValueError("Preserve the prior diagnostic artifacts before starting another run.")
    OUTPUT.mkdir(parents=True)
    PRIVATE.mkdir(parents=True)
    write_json(OUTPUT / "source.json", proof)
    support = jdk_tool("jfr", "help", "scrub")
    (OUTPUT / "jfr-scrub-help.txt").write_text(support.stdout + support.stderr, encoding="utf-8")
    if support.returncode or "--include-events" not in support.stdout:
        raise ValueError("This JDK lacks the required event-filter command; stop before any recording is taken.")
    config = Path(os.environ["JAVA_HOME"]) / "lib/jfr/profile.jfc"
    tree = ET.parse(config)
    tree.getroot().set("label", "Coastal bounded CPU allocation and GC diagnostic")
    tree.getroot().set("description", "Allowlisted diagnostic events; no environment, system properties, network or file events.")
    found = set()
    for event in tree.getroot().findall("event"):
        name = event.get("name")
        found.add(name)
        for setting in event.findall("setting"):
            setting.attrib.pop("control", None)
        enabled = event.find("setting[@name='enabled']")
        if enabled is None:
            enabled = ET.SubElement(event, "setting", name="enabled")
        enabled.text = "true" if name in EVENTS else "false"
        if name in {"jdk.ExecutionSample", "jdk.NativeMethodSample"}:
            event.find("setting[@name='period']").text = "20 ms"
        if name == "jdk.ObjectAllocationSample":
            event.find("setting[@name='throttle']").text = "100/s"
    if not EVENTS.issubset(found):
        raise ValueError("The selected JDK lacks a required sampler event.")
    for name in sorted(NATIVE_EVENTS - found):
        event = ET.SubElement(tree.getroot(), "event", name=name)
        ET.SubElement(event, "setting", name="enabled").text = "false"
    for control in tree.getroot().findall("control"):
        tree.getroot().remove(control)
    sampler = OUTPUT / "coastal-sampler.jfc"
    tree.write(sampler, encoding="utf-8", xml_declaration=True)
    proof.update(sampler_sha256=digest(sampler), sampler_base_sha256=digest(config), enabled_events=sorted(EVENTS))
    write_json(OUTPUT / "source.json", proof)
    print(json.dumps({"prepared": True, **proof}, indent=2))


def game_pid():
    matches = []
    for entry in Path("/proc").iterdir():
        if entry.name.isdigit():
            try:
                if (entry / "exe").resolve().name == "java" and (entry / "cwd").resolve() == GAME.resolve():
                    matches.append(int(entry.name))
            except (OSError, RuntimeError):
                pass
    return matches[0] if len(matches) == 1 else None


def memory(pid):
    sample = {"recorded_at": now()}
    for name, path, fields in (
        ("game", Path("/proc", str(pid), "status"), {"VmRSS", "VmHWM", "RssAnon", "RssFile", "RssShmem", "Threads"}),
        ("system", Path("/proc/meminfo"), {"MemAvailable", "MemFree", "Shmem"}),
    ):
        try:
            sample[name] = {key: value.strip() for line in path.read_text().splitlines()
                            if ":" in line for key, value in [line.split(":", 1)] if key in fields}
        except OSError:
            sample[name] = {"unavailable": True}
    return sample


def run(command):
    proof = source_proof()
    recorded = json.loads((OUTPUT / "source.json").read_text())
    if proof["diagnostic_checkout_commit"] != recorded["diagnostic_checkout_commit"]:
        raise ValueError("The checkout changed after diagnostic preparation.")
    if not command:
        raise ValueError("Pass the unchanged coastal command after --.")
    receipt = OUTPUT / "profiler-receipt.json"
    if receipt.exists():
        raise ValueError("Do not overwrite an existing profiler receipt.")
    began = time.monotonic()
    state = {
        **proof, "started_at": now(), "scope": "External sampled diagnostic; not canonical acceptance",
        "command": command, "heap_mib": 4096, "fixture_step_limit_ms": 240000,
        "fixture_total_limit_ms": 2700000, "process_limit_minutes": 35,
        "recording_maxsize_bytes": 64 * 1024 * 1024, "recording_maxage_seconds": 480,
        "jcmd_timeout_seconds": 15, "planned_endpoint_dump_seconds": DUMP_SECONDS,
        "planned_startup_dump_seconds": STARTUP_DUMP_SECONDS,
        "game_cpu_cap_added": False, "steps": [], "dumps": [], "memory_samples": [],
    }

    def publish():
        write_json(receipt, state)

    @contextmanager
    def owned_process(stream):
        process = subprocess.Popen(command, cwd=ROOT / "addon", stdout=stream,
                                   stderr=subprocess.STDOUT, start_new_session=True)
        try:
            yield process
        except BaseException as error:
            state["observer_error"] = type(error).__name__ + ": " + clean_text(str(error))
            raise
        finally:
            if process.poll() is None:
                state["observer_stopped_owned_process_group"] = True
                try:
                    os.killpg(process.pid, signal.SIGTERM)
                except ProcessLookupError:
                    pass
                try:
                    process.wait(timeout=30)
                except subprocess.TimeoutExpired:
                    os.killpg(process.pid, signal.SIGKILL)
                    process.wait(timeout=5)
            state.update(exit_code=process.returncode, finished_at=now(), elapsed_seconds=time.monotonic() - began)
            publish()

    def dump(label, pid, phase_started):
        path = PRIVATE / (label + ".jfr")
        record = {"label": label, "requested_at": now(), "elapsed_seconds": time.monotonic() - began,
                  "phase_elapsed_seconds": time.monotonic() - phase_started, "pid": pid}
        try:
            result = jdk_tool("jcmd", str(pid), "JFR.dump", "name=phase7coastal", "filename=" + str(path), timeout=15)
            record.update(exit_code=result.returncode, stdout=clean_text(result.stdout[-4096:]), stderr=clean_text(result.stderr[-4096:]))
        except (subprocess.TimeoutExpired, OSError) as error:
            record["error"] = type(error).__name__
        if path.is_file():
            record.update(bytes=path.stat().st_size, raw_sha256=digest(path))
        state["dumps"].append(record)
        publish()
        print("COASTAL_PROFILE_DUMP " + json.dumps(record), flush=True)

    pid = None
    game_started = target_started = None
    target_done = False
    completed = set()
    offset = 0
    buffer = ""
    sampled = next_heartbeat = 0
    log = PRIVATE / "console.log"
    publish()
    with log.open("w", encoding="utf-8") as stream, owned_process(stream) as process:
        state["launcher_pid"] = process.pid
        while True:
            if pid is None:
                pid = game_pid()
                if pid is not None:
                    game_started = time.monotonic()
                    state["game_pid"] = pid
            elapsed = time.monotonic() - began
            if pid is not None and elapsed >= sampled and len(state["memory_samples"]) < 430:
                sample = memory(pid)
                sample["elapsed_seconds"] = elapsed
                state["memory_samples"].append(sample)
                sampled = elapsed + 5
            with log.open(encoding="utf-8", errors="replace") as reader:
                reader.seek(offset)
                buffer += reader.read(1024 * 1024)
                offset = reader.tell()
            lines = buffer.split("\n")
            buffer = lines.pop()[-1024 * 1024:]
            for line in lines:
                if "Modern verification: " not in line:
                    continue
                name = line.split("Modern verification: ", 1)[1].strip()
                if len(state["steps"]) < 1000:
                    state["steps"].append({"name": clean_text(name[:512]), "observed_at": now(), "elapsed_seconds": elapsed})
                print("COASTAL_PROFILE_STEP " + clean_text(name[:512]), flush=True)
                if name == TARGET and target_started is None:
                    target_started = time.monotonic()
                elif name != TARGET and target_started is not None and not target_done:
                    target_done = True
                    if pid is not None:
                        dump("endpoint-completed", pid, target_started)
            if process.poll() is not None:
                break
            if pid is not None:
                phase_started = target_started if target_started is not None else game_started
                phase = "endpoint" if target_started is not None else "startup"
                slots = DUMP_SECONDS if target_started is not None else STARTUP_DUMP_SECONDS
                if not target_done:
                    for seconds in slots:
                        label = phase + "-at-" + str(seconds) + "s"
                        if label not in completed and time.monotonic() - phase_started >= seconds:
                            completed.add(label)
                            dump(label, pid, phase_started)
            if elapsed >= next_heartbeat:
                print("COASTAL_PROFILE_PROGRESS " + json.dumps({"elapsed_seconds": elapsed, "game_pid": pid,
                      "step": state["steps"][-1:] or None, "memory": state["memory_samples"][-1:] or None}), flush=True)
                next_heartbeat = elapsed + 60
            publish()
            time.sleep(0.5)
        state.update(exit_code=process.returncode, finished_at=now(), elapsed_seconds=time.monotonic() - began)
    publish()
    print("COASTAL_PROFILE_FINISHED " + json.dumps({key: state[key] for key in ("exit_code", "elapsed_seconds")}), flush=True)
    # A successful observer must never convert a native failure into success.
    return process.returncode if process.returncode >= 0 else 128 - process.returncode


def event_counts(path):
    summary = jdk_tool("jfr", "summary", str(path))
    if summary.returncode:
        raise ValueError("JFR summary failed: " + clean_text(summary.stderr[-2048:]))
    counts = {match[1]: int(match[2]) for match in re.finditer(r"^\s*([\w.$]+)\s+(\d+)\s+\d+\s*$", summary.stdout, re.M)}
    if not counts:
        raise ValueError("JFR summary contained no event counts.")
    unexpected = {name: count for name, count in counts.items()
                  if count and name not in EVENTS | {"jdk.CheckPoint", "jdk.Metadata"}}
    if unexpected:
        raise ValueError("Non-allowlisted recorded event types: " + json.dumps(unexpected))
    return {name: count for name, count in counts.items() if count}


def finish():
    OUTPUT.mkdir(parents=True, exist_ok=True)
    result = {"finished_at": now(), "scope": "Bounded raw allowlisted sample records; not an acceptance result", "recordings": []}
    for source in sorted(PRIVATE.glob("*.jfr"))[:7]:
        record = {"name": source.name, "raw_bytes": source.stat().st_size, "raw_sha256": digest(source)}
        target = OUTPUT / source.name
        try:
            if not 0 < source.stat().st_size <= MAX_RECORDING_BYTES:
                raise ValueError("Empty or oversized recording; retained only in the private temporary directory.")
            filtered = jdk_tool("jfr", "scrub", "--include-events", ",".join(sorted(EVENTS)), str(source), str(target), timeout=60)
            if filtered.returncode:
                # A CLI failure must not discard an already-safe bounded profile.
                # Check event names/counts without printing any event payload.
                record["filter_error"] = clean_text(filtered.stderr[-2048:])
                event_counts(source)
                shutil.copyfile(source, target)
                record["retention"] = "raw recording independently verified to contain only allowlisted events"
            else:
                record["retention"] = "raw sample records filtered by the JDK event allowlist"
            record.update(event_counts=event_counts(target), bytes=target.stat().st_size, sha256=digest(target))
        except (ValueError, OSError, subprocess.TimeoutExpired) as error:
            record["error"] = clean_text(str(error))
            target.unlink(missing_ok=True)
        result["recordings"].append(record)
    for source, name, limit in (
        (PRIVATE / "console.log", "console-tail.log", 1024 * 1024),
        (GAME / "modern-gc.log", "modern-gc.log", 4 * 1024 * 1024),
        (GAME / "modern-gc.log.0", "modern-gc.log.0", 4 * 1024 * 1024),
    ):
        if source.is_file():
            with source.open("rb") as stream:
                stream.seek(max(0, source.stat().st_size - limit))
                text = stream.read(limit).decode("utf-8", errors="replace")
            (OUTPUT / name).write_text(clean_text(text), encoding="utf-8")
    result["files"] = {path.name: {"bytes": path.stat().st_size, "sha256": digest(path)}
                       for path in sorted(OUTPUT.iterdir()) if path.is_file() and path.name != "artifact-receipt.json"}
    result["usable_sample_recordings"] = sum(
        any(record.get("event_counts", {}).get(name, 0) for name in ("jdk.ExecutionSample", "jdk.NativeMethodSample"))
        for record in result["recordings"]
    )
    write_json(OUTPUT / "artifact-receipt.json", result)
    print(json.dumps(result, indent=2))
    return 0 if result["usable_sample_recordings"] else 2


def main():
    if len(sys.argv) < 2 or sys.argv[1] not in {"prepare", "run", "finish"}:
        raise SystemExit("Usage: coastal_profile.py prepare | run -- <existing command> | finish")
    mode = sys.argv[1]
    if mode == "prepare":
        prepare()
    elif mode == "finish":
        return finish()
    else:
        command = sys.argv[2:]
        if command[:1] == ["--"]:
            command.pop(0)
        return run(command)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
