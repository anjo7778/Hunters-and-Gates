#!/usr/bin/env python3
"""Run five bounded ordinary dedicated JVMs against one original disposable audit world.

Prepare with :prepareOfflineCalendarRestartEnvironment in the full pack profile.
The host retains real NBT and level.dat bytes. It does not reconstruct journals,
call production lifecycle hooks, use GameTestServer, or reinterpret failures.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import shutil
import subprocess
import time
import uuid

from verify_offline_calendar_restart import (CORRUPT, ROOT, STAGES, bounded, digest,
                                             require, verify_manifest, verify_run)

SOURCE_PATHS = ("addon/src", "addon/build.gradle", "addon/gradle.properties", "addon/dependencies.lock.json",
                "tools", "tests", ".github/workflows", "pack.lock.json", "manifest.json", "overrides")


def committed_source(expected: str | None) -> tuple[str, str]:
    source = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    if expected is None:
        return source, "working_tree_diagnostic"
    require(source == expected and len(expected) == 40, "Requested exact source differs from checkout")
    diff = subprocess.run(["git", "diff", "--quiet", "HEAD", "--", *SOURCE_PATHS], cwd=ROOT)
    untracked = subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard", "--", *SOURCE_PATHS], cwd=ROOT, text=True)
    require(diff.returncode == 0 and not untracked.strip(), "Hosted qualification requires clean committed source and acceptance inputs")
    return source, "exact_committed"


def atomic_json(path: Path, value: dict) -> None:
    temp = path.with_name(path.name + ".tmp")
    with temp.open("w", encoding="utf-8", newline="\n") as stream:
        json.dump(value, stream, indent=2); stream.write("\n"); stream.flush(); os.fsync(stream.fileno())
    temp.replace(path)


def launch(java: Path, config: dict, arguments: Path, case: Path, run: str, stage: str, timeout: int, heap: int) -> dict:
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=256m",
               "@" + str(arguments), "@" + config["vm_file"], *config["jvm_provider_arguments"],
               "-Dhuntersgates.offlineCalendarRestartStage=" + stage, "-Dhuntersgates.offlineCalendarRestartRun=" + run,
               config["main_class"], "@" + config["program_file"]]
    environment = os.environ.copy(); environment["MOD_CLASSES"] = config["mod_classes"]
    began = time.monotonic()
    with (case / (stage + "-console.log")).open("wb") as output:
        process = subprocess.Popen(command, cwd=case, env=environment, stdin=subprocess.DEVNULL,
                                   stdout=output, stderr=subprocess.STDOUT)
        timed_out = False
        try:
            code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            timed_out = True; process.kill(); code = process.wait(timeout=30)
    return {"stage": stage, "pid": process.pid, "exit": code, "timed_out": timed_out,
            "wall_seconds": round(time.monotonic() - began, 3)}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", help="Require exact clean committed source; omit only for a labeled local diagnostic")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--timeout", type=int, default=240, help="Bound per native JVM, including startup")
    parser.add_argument("--heap-mib", type=int, default=2048)
    parser.add_argument("--output", type=Path, help="New artifact directory for original reports and snapshots")
    args = parser.parse_args()
    require(60 <= args.timeout <= 600 and 1024 <= args.heap_mib <= 4096, "Bounded native process time/heap required")
    source, source_mode = committed_source(args.source)
    prepared = ROOT / "addon/build/offline-calendar-restart"
    manifest_path = prepared / "prepared-source.json"
    manifest = verify_manifest(manifest_path, ROOT)
    data = json.loads(bounded(manifest_path, 16 * 1024 * 1024)); config = data["launch"]
    vm = bounded(Path(config["vm_file"]), 8 * 1024 * 1024).decode("utf-8")
    program = bounded(Path(config["program_file"]), 8 * 1024 * 1024).decode("utf-8")
    require("-Dhuntersgates.offlineCalendarRestart=true" in vm and "neoforge.gameTestServer" not in vm
            and "forgeserverdev" in program, "Ordinary dedicated production lifecycle and explicit test-only opt-in required")
    template = prepared / "template"
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh launch template required")
    properties = (template / "server.properties").read_text(encoding="utf-8")
    require(all(value in properties for value in ("server-ip=127.0.0.1\n", "server-port=0\n", "level-name=native-world\n", "level-seed=606\n")),
            "Only the isolated local native world is permitted")
    if args.java:
        java = args.java.resolve()
    elif os.environ.get("JAVA_HOME"):
        java = Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    else:
        selected = shutil.which("java"); require(selected is not None, "A Java 21 executable is required"); java = Path(selected)
    require(java.is_file(), "Selected Java executable is absent")
    run = str(uuid.uuid4())
    run_root = prepared / ("run-" + run); run_root.mkdir()
    case = run_root / "case"; shutil.copytree(template, case, symlinks=False)
    (case / "offline-calendar-run.marker").write_text(run + "\n", encoding="ascii")
    shutil.copyfile(manifest_path, run_root / "prepared-source.json")
    arguments = run_root / "classpath.args"
    # Java argument-file quoting is independent of shell quoting; launch never uses a shell.
    cp = os.pathsep.join(config["classpath"])
    arguments.write_text('-cp\n"' + cp.replace("\\", "\\\\").replace('"', '\\"') + '"\n', encoding="utf-8")
    report_path = run_root / "host-report.json"
    host = {"schema": 1, "status": "running", "source": source, "source_mode": source_mode, "run": run,
            "prepared_manifest_sha256": manifest["sha256"], "started": datetime.now(timezone.utc).isoformat(), "processes": []}
    atomic_json(report_path, host)
    failure = None
    try:
        for stage in STAGES:
            verify_manifest(manifest_path, ROOT)
            require(digest(manifest_path) == host["prepared_manifest_sha256"], "Prepared source changed during native sequence")
            if args.source:
                committed_source(args.source)
            world = case / "native-world"
            audit = world / "data/huntersgates_offline_calendar_audit.nbt"
            if stage != "capture":
                require(world.is_dir() and audit.is_file(), "Actual original native world/audit was not retained")
                shutil.copyfile(world / "level.dat", case / ("host-before-" + stage + "-level.dat"))
            if stage == "blocked":
                # Deliberately corrupt only this disposable checkpoint after its prior closed-world receipt is retained.
                with audit.open("wb") as stream:
                    stream.write(CORRUPT); stream.flush(); os.fsync(stream.fileno())
            print(stage + ": launching the ordinary dedicated server against the original native world", flush=True)
            row = launch(java, config, arguments, case, run, stage, args.timeout, args.heap_mib)
            host["processes"].append(row); atomic_json(report_path, host)
            require(not row["timed_out"] and row["exit"] == (86 if stage == "seal-crash" else 0), "Native process failed or did not reach its barrier: " + stage)
            native = json.loads(bounded(case / (stage + "-result.json")))
            require(native.get("run") == run and native.get("stage") == stage and native.get("pid") == row["pid"]
                    and native.get("status") == ("interrupted_after_verified_seal" if stage == "seal-crash" else "passed"),
                    "Native process did not produce the original expected observation: " + stage)
            checksum = native["ready_sha256"] if stage == "seal-crash" else native["after_stop_sha256"]
            require(digest(audit) == checksum, "Actual native audit differs from its process checkpoint")
        host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report_path, host)
        verdict = verify_run(report_path, args.source, "Windows" if os.name == "nt" else "Linux")
        atomic_json(run_root / "qualification.json", verdict)
    except BaseException as error:
        failure = error; host["status"] = "failed"; host["failure"] = str(error)
        host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report_path, host)
    finally:
        if args.output:
            target = args.output.resolve()
            require(not target.exists(), "Artifact directory must be new; previous evidence cannot be overwritten")
            target.mkdir(parents=True)
            for file in run_root.iterdir():
                if file.is_file():
                    shutil.copyfile(file, target / file.name)
            (target / "case").mkdir()
            for file in case.iterdir():
                if file.is_file() and file.name.endswith((".json", ".nbt", ".dat", ".log", ".marker")):
                    shutil.copyfile(file, target / "case" / file.name)
        print("Native audit restart report: " + str(report_path), flush=True)
    if failure is not None:
        raise failure


if __name__ == "__main__":
    main()
