"""Run native commissioning cuts, recovered paid travel and strict reopen.

This host only launches the existing Gradle-owned profiles. It never creates a
gameplay receipt, edits a native owner or reuses a failed disposable world.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import signal
import subprocess
import time
import uuid

from verify_native_parking_transport import ROOT, digest, exact_source, proof_directory, read, require, verify_files
import verify_native_parking_transport as parking
import verify_native_parking_commission as commissioning
import native_parking_profiles as profiles
import packaged_parking_runtime as packaged

PROCESSES = tuple(zip(profiles.PHASES, profiles.TASKS[profiles.LOOSE]))


def now() -> str:
    return datetime.now(timezone.utc).isoformat()


def write(path: Path, data: dict) -> None:
    temporary = path.with_suffix(path.suffix + ".tmp")
    temporary.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    temporary.replace(path)


def checkpoint_launch(directory: Path, source: str, phase: str) -> str:
    """Observe exact original files before launch; never change a world file."""
    require(phase in commissioning.LAUNCH_FILES, "Unknown commissioning checkpoint launch")
    prior_phase = "prepared" if phase == "economics" else "economics"
    commissioning.verify_files(directory, source, through=prior_phase, live_boundary=True)
    start = read(directory/commissioning.FILES["start"])
    prior = read(directory/commissioning.FILES[prior_phase])
    receipt = {"schema": 1, "status": "verified", "phase": phase, "source": source,
               "run_id": start["run_id"], "world_relative": "world", "manifest": start["manifest"], "actor": start["actor"],
               "predecessor_sha256": digest(directory/commissioning.FILES[prior_phase]),
               "captured_utc": now(), "host_process_id": os.getpid()}
    receipt.update({field: prior[field] for field in ("level_sha256", "player_sha256", "society_sha256", "infrastructure_sha256")})
    path = directory/commissioning.LAUNCH_FILES[phase]
    require(not any(parent.is_symlink() for parent in (path, *path.parents)), "Pre-launch evidence cannot follow links")
    with path.open("x", encoding="utf-8") as output:
        output.write(json.dumps(receipt, indent=2) + "\n")
        output.flush(); os.fsync(output.fileno())
    commissioning.verify_launch(directory, source, phase, live_boundary=True)
    return digest(path)


def checkpoint_reopen_launch(directory: Path, source: str, *, runtime_profile: str = profiles.LOOSE) -> str:
    manifest, fresh, stopped = parking.stopped_checkpoint(directory, source, live_boundary=True, runtime_profile=runtime_profile)
    receipt = {"schema": 1, "status": "verified", "phase": "reopen", "source": source,
               "run_id": manifest["run_id"], "world_relative": "world", "manifest": fresh["infrastructure"]["fingerprint"],
               "actor": fresh["custody"]["saved"]["actor"], "predecessor_sha256": digest(directory/"city-parking-fresh-stopped.json"),
               "captured_utc": now(), "host_process_id": os.getpid(), "level_sha256": stopped["level_file_sha256"],
               "owners_sha256": stopped["owners_sha256"]}
    path = directory/parking.REOPEN_LAUNCH
    require(not any(parent.is_symlink() for parent in (path, *path.parents)), "Ordinary reopen launch evidence cannot follow links")
    with path.open("x", encoding="utf-8") as output:
        output.write(json.dumps(receipt, indent=2) + "\n")
        output.flush(); os.fsync(output.fileno())
    parking.verify_reopen_launch(directory, source, live_boundary=True, runtime_profile=runtime_profile)
    return digest(path)


def launch(command: list[str], environment: dict, log: Path, timeout: int) -> dict:
    began = time.monotonic()
    row = {"command": command, "started_utc": now(), "timed_out": False}
    options = {"creationflags": subprocess.CREATE_NEW_PROCESS_GROUP} if os.name == "nt" else {"start_new_session": True}
    with log.open("x", encoding="utf-8") as output:
        process = subprocess.Popen(command, cwd=ROOT / "addon", env=environment, stdout=output, stderr=subprocess.STDOUT, **options)
        row["gradle_process_id"] = process.pid
        try:
            process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            row["timed_out"] = True
            if os.name == "nt":
                subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"], check=False, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            else:
                os.killpg(process.pid, signal.SIGTERM)
                try: process.wait(timeout=10)
                except subprocess.TimeoutExpired: os.killpg(process.pid, signal.SIGKILL)
            process.wait()
    row.update(exit_code=process.returncode, wall_seconds=round(time.monotonic()-began, 3), finished_utc=now(), log_sha256=digest(log))
    return row


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--run-label", default="paid-" + uuid.uuid4().hex[:12])
    parser.add_argument("--gradle", type=Path, default=ROOT / "addon" / ("gradlew.bat" if os.name == "nt" else "gradlew"))
    parser.add_argument("--runtime-profile", choices=tuple(profiles.TASKS), default=profiles.LOOSE)
    args = parser.parse_args()
    source_tree = exact_source(args.source)
    profile = profiles.selected(args.runtime_profile)
    directory = proof_directory(ROOT / "addon/build" / (profiles.DIRECTORIES[profile] + "-" + args.run_label), profile)
    require(not directory.exists(), "Preserve every previous paid proof directory; choose a new run label")
    require(args.gradle.is_file() and not args.gradle.is_symlink(), "Use the actual pinned Gradle launcher")
    directory.mkdir(parents=True)
    host = {"schema": 1, "status": "running", "source": args.source, "source_tree": source_tree,
            "started_utc": now(), "run_label": args.run_label, "runtime_profile": profile, "processes": [],
            "scope": "Four actual dedicated processes: PREPARED cut, durable economic cut, recovered paid travel and normal stopped-world reopen"}
    report = directory / "city-parking-host.json"; write(report, host)
    environment = dict(os.environ); environment["GITHUB_SHA"] = args.source
    common = [str(args.gradle.resolve()), "--no-daemon", "--console=plain", "--max-workers=2",
              "-PfullPackRuntime=true", "-PcityRuntime=true", "-PtransportRuntime=true", profiles.FLAGS[profile],
              "-PcityPreviewRun=" + args.run_label]
    try:
        for phase, task in zip(profiles.PHASES, profiles.TASKS[profile]):
            require(exact_source(args.source) == source_tree, "Current source tree changed between native paid processes")
            launch_hash = None
            if phase in ("economics", "fresh"):
                launch_hash = checkpoint_launch(directory, args.source, "economics" if phase == "economics" else "recovered")
            elif phase == "reopen":
                launch_hash = checkpoint_reopen_launch(directory, args.source, runtime_profile=profile)
            print(f"{phase}: launching exact native paid parking profile; retaining the original world", flush=True)
            row = {"phase": phase, **launch(common + [task], environment, directory / ("host-" + phase + ".log"), 1200)}
            if launch_hash is not None: row["launch_receipt_sha256"] = launch_hash
            host["processes"].append(row); write(report, host)
            if phase in commissioning.CUT_CODES:
                native_file = directory/commissioning.FILES[phase]
                native = read(native_file)
                commissioning.verify_cut_log(directory/("host-"+phase+".log"), phase, native, digest(native_file),
                                             row["exit_code"], row["timed_out"])
                commissioning.verify_files(directory, args.source, through=phase, live_boundary=True)
                require(not (directory/"city-parking-fresh-stopped.json").exists(),
                        "An actual abrupt commissioning cut must not run normal ServerStopped hooks")
                row["native_receipt_sha256"] = digest(native_file)
            else:
                require(row["exit_code"] == 0 and not row["timed_out"], phase + " Gradle/native process did not finish successfully")
                native = read(directory / ("city-parking-" + phase + ".json"))
                stopped = read(directory / ("city-parking-" + phase + "-stopped.json"))
                require(native.get("status") == stopped.get("status") == "passed", phase + " actual native run/stop did not pass")
                row["stopped_report_sha256"] = digest(directory / ("city-parking-" + phase + "-stopped.json"))
            row["native_process_id"] = native.get("process_id"); row["native_session"] = native.get("session")
            row["run_id"] = native.get("run_id")
            write(report, host)
            if profile == profiles.PACKAGED:
                packaged.verify_completed_prefix(directory, read(directory / "city-parking-source.json"), phase)
        host["status"] = "verifying"; write(report, host)
        result = verify_files(directory, args.source, require_host_passed=False, runtime_profile=profile)
        write(directory / "city-parking-verified.json", result)
        require(result["status"] == "passed", "; ".join(result["errors"]))
        host["status"] = "passed"
    except BaseException as failure:
        host["status"] = "failed"; host["failure"] = str(failure)
        raise
    finally:
        host["finished_utc"] = now(); write(report, host)
        print("Original native parking evidence: " + str(directory), flush=True)


if __name__ == "__main__":
    main()
