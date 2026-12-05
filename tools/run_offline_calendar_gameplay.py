#!/usr/bin/env python3
"""Run five original dedicated JVMs through finite ecology progression and process recovery.

Uses the already pinned ordinary-server launcher prepared by
:prepareOfflineCalendarRestartEnvironment. Each JVM opens the same disposable
world; only the capture fixture establishes its declared historical precondition.
No host process changes wall-clock observations, journal receipts, or rewards.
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

from run_offline_calendar_restart import atomic_json, committed_source
from verify_offline_calendar_restart import ROOT, bounded, digest, require
from verify_offline_calendar_gameplay import EXITS, STAGES, STATUSES, PARTICIPANT_FILES, verify_gameplay_manifest, verify_run


def launch(java: Path, config: dict, arguments: Path, case: Path, run: str, stage: str,
           timeout: int, heap: int, monster_mode: str) -> dict:
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=256m",
               "@" + str(arguments), "@" + config["vm_file"], *config["jvm_provider_arguments"],
               "-Dhuntersgates.offlineCalendarRestart=false", "-Dhuntersgates.offlineCalendarGameplayRestart=true",
               "-Dhuntersgates.offlineCalendarGameplayStage=" + stage, "-Dhuntersgates.offlineCalendarGameplayRun=" + run,
               "-Dhuntersgates.offlineCalendarGameplayMonsterMode=" + monster_mode,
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
    parser.add_argument("--source", help="Require exact clean committed inputs; omission labels a local diagnostic")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--timeout", type=int, default=300, help="Per-JVM native startup/work bound")
    parser.add_argument("--heap-mib", type=int, default=2048)
    parser.add_argument("--monster-mode", choices=("NATURAL_DYNAMIC", "CATACLYSMIC_V1"), default="NATURAL_DYNAMIC",
                        help="Actually adopt this explicit native profile in the capture process and require it in every retained receipt")
    parser.add_argument("--output", type=Path, help="New output directory retaining original evidence")
    args = parser.parse_args()
    require(60 <= args.timeout <= 600 and 1024 <= args.heap_mib <= 4096, "Bounded native process time and heap required")
    source, source_mode = committed_source(args.source)
    prepared = ROOT / "addon/build/offline-calendar-restart"
    manifest_path = prepared / "prepared-source.json"
    manifest = verify_gameplay_manifest(manifest_path, ROOT)
    config = json.loads(bounded(manifest_path, 16 * 1024 * 1024))["launch"]
    vm = bounded(Path(config["vm_file"]), 8 * 1024 * 1024).decode("utf-8")
    program = bounded(Path(config["program_file"]), 8 * 1024 * 1024).decode("utf-8")
    require("-Dhuntersgates.offlineCalendarRestart=true" in vm and "neoforge.gameTestServer" not in vm
            and "forgeserverdev" in program, "Original ordinary dedicated native launcher required")
    template = prepared / "template"
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh disposable launch template required")
    properties = (template / "server.properties").read_text(encoding="utf-8")
    require(all(value in properties for value in ("server-ip=127.0.0.1\n", "server-port=0\n", "level-name=native-world\n", "level-seed=606\n")),
            "Only the host's local isolated original world is allowed")
    if args.java:
        java = args.java.resolve()
    elif os.environ.get("JAVA_HOME"):
        java = Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    else:
        selected = shutil.which("java"); require(selected is not None, "Java 21 is required"); java = Path(selected)
    require(java.is_file(), "Selected Java executable is absent")
    run = str(uuid.uuid4()); run_root = prepared / ("gameplay-" + run); run_root.mkdir()
    case = run_root / "case"; shutil.copytree(template, case, symlinks=False)
    (case / "offline-gameplay-run.marker").write_text(run + "\n", encoding="ascii")
    shutil.copyfile(manifest_path, run_root / "prepared-source.json")
    arguments = run_root / "classpath.args"
    cp = os.pathsep.join(config["classpath"])
    arguments.write_text('-cp\n"' + cp.replace("\\", "\\\\").replace('"', '\\"') + '"\n', encoding="utf-8")
    report_path = run_root / "host-report.json"
    host = {"schema": 1, "status": "running", "source": source, "source_mode": source_mode, "run": run,
            "prepared_manifest_sha256": manifest["sha256"], "started": datetime.now(timezone.utc).isoformat(),
            "timeout_seconds": args.timeout, "processes": []}
    atomic_json(report_path, host); failure = None
    try:
        for stage in STAGES:
            verify_gameplay_manifest(manifest_path, ROOT)
            require(digest(manifest_path) == host["prepared_manifest_sha256"], "Exact prepared inputs changed during qualification")
            if args.source:
                committed_source(args.source)
            world = case / "native-world"
            if stage != "capture":
                require(world.is_dir() and (world / "level.dat").is_file(), "Original native world disappeared between JVMs")
                shutil.copyfile(world / "level.dat", case / ("host-before-" + stage + "-level.dat"))
            print(stage + ": reopening the original native world for finite ecology recovery", flush=True)
            row = launch(java, config, arguments, case, run, stage, args.timeout, args.heap_mib, args.monster_mode)
            host["processes"].append(row); atomic_json(report_path, host)
            require(not row["timed_out"] and row["exit"] == EXITS[stage], "Original native process missed its required barrier: " + stage)
            native = json.loads(bounded(case / (stage + "-result.json")))
            require(native.get("run") == run and native.get("stage") == stage and native.get("pid") == row["pid"]
                    and native.get("status") == STATUSES[stage], "Missing original native process verdict: " + stage)
            moment = "cut" if stage == "install-crash" else "ready" if stage == "resume" else "final_save"
            paths = {"level": world / "level.dat", "gameplay": world / "data/huntersgates_offline_calendar_gameplay.nbt",
                     "batch": world / "data/huntersgates_offline_calendar_batch.nbt", "clock": world / "data/huntersgates_living_time.dat",
                     "monster": world / "data/huntersgates_monster_society.dat", "growth": world / "data/huntersgates_evolution_policy.dat",
                     "society": world / "data/hunter_society.dat"}
            for key, path in paths.items():
                expected = native[moment][key]
                require((not path.exists()) if expected is None else digest(path) == expected,
                        "Actual original native owner differs from its process verdict: " + stage + "/" + key)
            protected = native["protected_" + moment]
            actual_protected = {path.name: digest(path) for path in sorted((world / "data").iterdir())
                                if path.name not in PARTICIPANT_FILES and path.name.endswith((".dat", ".dat_old", ".nbt"))}
            players = world / "playerdata"
            require(protected["files"] == actual_protected and protected["player_directory"] == players.exists()
                    and (not players.exists() or players.is_dir() and not players.is_symlink() and not any(players.iterdir())),
                    "Actual original protected-owner inventory differs from the retained process evidence")
        host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report_path, host)
        verdict = verify_run(report_path, args.source, "Windows" if os.name == "nt" else "Linux", args.monster_mode)
        atomic_json(run_root / "qualification.json", verdict)
    except BaseException as error:
        failure = error; host["status"] = "failed"; host["failure"] = str(error)
        host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report_path, host)
    finally:
        if args.output:
            target = args.output.resolve(); require(not target.exists(), "Original evidence directory must be new")
            target.mkdir(parents=True); (target / "case").mkdir()
            for file in run_root.iterdir():
                if file.is_file(): shutil.copyfile(file, target / file.name)
            for file in case.iterdir():
                if file.is_file() and file.name.endswith((".json", ".nbt", ".dat", ".log", ".marker")):
                    shutil.copyfile(file, target / "case" / file.name)
        print("Native gameplay restart report: " + str(report_path), flush=True)
    if failure is not None: raise failure


if __name__ == "__main__":
    main()
