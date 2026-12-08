"""Launch one bounded normal-server create/reopen pair in one fresh disposable world.

Reuse prepareWorkshopRestartRun/prepareWorkshopRestartEnvironment, with the
workshop scenario disabled. No Gradle invocation, player world, production
hook, or reconstruction occurs between the JVMs. Retain only relevant raw
owner files, small NBT snapshots and original reports/logs, not whole worlds.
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

from run_workshop_restart import atomic_json, committed_source
from verify_regional_locker_reopen import PROFILE, REGION, ROOT, SCOPE, STAGES, TIMEOUT, bounded, digest, require, verify_prepared, verify_run


def launch(java, config, classpath, case, stage, host, heap):
    command = [str(java), "@" + str(classpath), "@" + config["vm_file"], *config["jvm_provider_arguments"],
               f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=256m", "-XX:+PerfDisableSharedMem",
               "-Dhuntersgates.experimentalNativeWorkshops=false", "-Dhuntersgates.workshopRestart=false",
               "-Dhuntersgates.monsterSaveMigration=false", "-Dhuntersgates.regionalLockerReopen=true",
               "-Dhuntersgates.regionalLockerReopenStage=" + stage, "-Dhuntersgates.regionalLockerReopenRun=" + host["run"],
               "-Dhuntersgates.regionalLockerReopenSource=" + host["source"],
               "-Dhuntersgates.regionalLockerReopenManifest=" + host["prepared_manifest_sha256"],
               config["main_class"], "@" + config["program_file"]]
    environment = os.environ.copy(); environment["MOD_CLASSES"] = config["mod_classes"]
    row = {"stage": stage, "timed_out": False, "launched_utc": datetime.now(timezone.utc).isoformat()}
    host["processes"].append(row); began = time.monotonic(); logfile = case / (stage + "-console.log")
    with logfile.open("wb") as log:
        process = subprocess.Popen(command, cwd=case, env=environment, stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT)
        row["pid"] = process.pid
        try:
            row["exit_code"] = process.wait(timeout=TIMEOUT)
        except subprocess.TimeoutExpired:
            row["timed_out"] = True; process.kill(); row["exit_code"] = process.wait(timeout=30)
        except BaseException:
            if process.poll() is None: process.kill()
            row["exit_code"] = process.wait(timeout=30)
            raise
        finally:
            row["wall_seconds"] = round(time.monotonic() - began, 3)
    row["log_sha256"] = digest(logfile)
    contents = bounded(logfile, 32 * 1024 * 1024)
    row["normal_shutdown"] = b"All dimensions are saved" in contents and b"Stopping server" in contents
    require(row["exit_code"] == 0 and not row["timed_out"] and row["normal_shutdown"], "Native stage did not exit through clean saving: " + stage)
    row["report_sha256"] = digest(case / (stage + "-result.json"))


def owner_hashes(world):
    return {relative: digest(world / relative) for relative in ("level.dat", REGION)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True); parser.add_argument("--java", type=Path, required=True)
    parser.add_argument("--heap-mib", type=int, default=2048)
    parser.add_argument("--output", type=Path, required=True, help="New compact evidence directory; the live disposable world is retained separately")
    args = parser.parse_args()
    require(1024 <= args.heap_mib <= 4096, "Bounded native heap required")
    source, source_mode = committed_source(args.source)
    prepared = ROOT / "addon/build/workshop-restart"; manifest_path = prepared / "prepared-source.json"
    manifest = verify_prepared(manifest_path, ROOT); config = json.loads(bounded(manifest_path, 16 * 1024 * 1024))["launch"]
    vm, program = Path(config["vm_file"]), Path(config["program_file"])
    require("-Dneoforge.enableGameTest=true" in bounded(vm).decode()
            and "neoforge.gameTestServer" not in bounded(vm).decode() and "forgeserverdev" in bounded(program).decode(),
            "Only the prepared normal dedicated launcher may reopen native level.dat")
    template = prepared / "template"; properties = bounded(template / "server.properties").decode()
    require(not (template / "native-world").exists() and all(line in properties for line in
            ("level-name=native-world\n", "server-ip=127.0.0.1\n", "server-port=0\n", "level-type=minecraft:flat\n", "level-seed=606\n")),
            "Fresh isolated native launch template required")
    java = args.java.resolve(); require(java.is_file(), "Java 21 executable is required")
    run = str(uuid.uuid4()); root = ROOT / "addon/build/regional-locker-reopen/runs" / run
    output = args.output.resolve()
    require(not output.exists() and not output.is_relative_to(root), "Evidence must use a new separate output directory")
    root.mkdir(parents=True, exist_ok=False); case = root / "case"; shutil.copytree(template, case, symlinks=False)
    (case / "regional-locker-run.marker").write_text(run + "\n", encoding="ascii")
    for src, name in ((manifest_path, "prepared-source.json"), (vm, "launch-vm-args.txt"), (program, "launch-program-args.txt")):
        shutil.copyfile(src, root / name)
    classpath = root / "launch-classpath-args.txt"; paths = os.pathsep.join(config["classpath"])
    require("\n" not in paths and "\r" not in paths, "Invalid canonical Gradle classpath")
    classpath.write_text('-cp\n"' + paths.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8")
    host = {"schema": 1, "status": "running", "source": source, "source_mode": source_mode, "run": run,
            "runtime_profile": PROFILE, "timeout_seconds": TIMEOUT, "prepared_manifest_sha256": manifest["sha256"],
            "world": str((case / "native-world").resolve()), "processes": [], "scope": SCOPE}
    report = root / "host-result.json"; atomic_json(report, host); failure = None
    try:
        print("create: one original barrel, one checkpoint callback failure, successful retry, normal stop", flush=True)
        launch(java, config, classpath, case, "create", host, args.heap_mib)
        host["after_create_owner_sha256"] = owner_hashes(case / "native-world")
        for relative, checksum in host["after_create_owner_sha256"].items():
            retained = case / "before-reopen" / relative; retained.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(case / "native-world" / relative, retained)
            require(digest(retained) == checksum, "Original stopped file copy changed bytes")
        created = json.loads(bounded(case / "create-result.json"))
        atomic_json(case / "reopen-input.json", {"run": run, "source": source, "prepared_manifest_sha256": manifest["sha256"],
                    "level_sha256": host["after_create_owner_sha256"]["level.dat"],
                    "region_sha256": host["after_create_owner_sha256"][REGION],
                    "expected_sha256": created["expected_sha256"], "create_report_sha256": digest(case / "create-result.json")})
        committed_source(source)
        require(verify_prepared(manifest_path, ROOT)["sha256"] == manifest["sha256"], "Source/classes/runtime changed between JVMs")
        host["before_reopen_owner_sha256"] = owner_hashes(case / "native-world")
        require(host["before_reopen_owner_sha256"] == host["after_create_owner_sha256"], "Original native files changed before reopen")
        atomic_json(report, host)
        print("reopen: same native world, original chunk read before loading, no fixture reconstruction", flush=True)
        launch(java, config, classpath, case, "reopen", host, args.heap_mib)
        host["status"] = "passed"; atomic_json(report, host)
        qualification = verify_run(report, source, "Windows" if os.name == "nt" else "Linux")
        atomic_json(root / "qualification.json", qualification)
    except BaseException as error:
        failure = error; host["status"] = "failed"; host["failure"] = str(error); atomic_json(report, host)
    finally:
        # The one original live world stays in its run directory. Only the
        # relevant stopped level/region bytes and small stage evidence are copied.
        output.mkdir(parents=True, exist_ok=False); retained_case = output / "case"; retained_case.mkdir()
        for entry in root.iterdir():
            if entry.is_file(): shutil.copyfile(entry, output / entry.name)
        for entry in case.iterdir():
            if entry.is_file() and (entry.suffix in {".json", ".nbt", ".log", ".marker"} or entry.name == "server.properties"):
                shutil.copyfile(entry, retained_case / entry.name)
            elif entry.name == "before-reopen" and entry.is_dir():
                shutil.copytree(entry, retained_case / entry.name, symlinks=False)
        print("Native locker component evidence: " + str(output / "host-result.json"), flush=True)
    if failure is not None: raise failure


if __name__ == "__main__":
    main()
