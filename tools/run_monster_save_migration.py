"""Run three bounded normal Minecraft JVMs for legacy ecology disk migration.

Use the existing prepared workshop launcher, without invoking its six-cut
scenario. All files are new disposable fixtures. The original stopped world
and its verified backup are never opened by the migration/reopen processes.
This driver does not run Gradle, change a player world, or publish a release.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
import uuid

import world_backup
from run_workshop_restart import atomic_json, committed_source
from verify_monster_save_migration import (CASES, GOLDENS, GOLDEN_DIRECTORY, PROFILE, ROOT, SCOPE, TIMEOUT,
                                          alias, bounded, canonical_sha, digest, owner_path, require,
                                          verify_prepared, verify_run)


def snapshot(root, name, world, *, source=True):
    record = world_backup.describe(world, source=source)
    atomic_json(root / "inventories" / (name + ".json"), record)
    return record


def retain_owners(root, case, stage):
    report = json.loads(bounded(case / (stage + "-result.json")))
    target = root / "owner-files" / stage
    target.mkdir(parents=True, exist_ok=False)
    require(set(report.get("owners", {})) == set(CASES), "Native process omitted an original owner")
    for name in CASES:
        original = case / "native-world" / owner_path(name)
        require(digest(original) == report["owners"][name]["file_sha256"], "Native owner changed after actual process shutdown")
        destination = target / (alias(name) + ".dat")
        shutil.copyfile(original, destination)
        require(digest(destination) == digest(original), "Original NBT evidence copy changed bytes")
    return report


def phase_input(case, stage, source, run, previous):
    atomic_json(case / (stage + "-input.json"), {"stage": stage, "source": source, "run": run,
                "owner_sha256": {name: row["file_sha256"] for name, row in previous["owners"].items()}})


def launch(java, vm, program, config, classpath, root, case, stage, host, heap):
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=4", "-XX:MaxDirectMemorySize=256m",
               "@" + str(classpath), "@" + str(vm), *config["jvm_provider_arguments"],
               "-Dhuntersgates.experimentalNativeWorkshops=false", "-Dhuntersgates.workshopRestart=false",
               "-Dhuntersgates.monsterSaveMigration=true", "-Dhuntersgates.monsterSaveMigrationStage=" + stage,
               "-Dhuntersgates.monsterSaveMigrationRun=" + host["run"],
               "-Dhuntersgates.monsterSaveMigrationSource=" + host["source"], config["main_class"], "@" + str(program)]
    environment = os.environ.copy(); environment["MOD_CLASSES"] = config["mod_classes"]
    began = time.monotonic()
    row = {"stage": stage, "timed_out": False}; host["processes"].append(row)
    logfile = case / (stage + "-console.log")
    with logfile.open("wb") as log:
        process = subprocess.Popen(command, cwd=case, env=environment, stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT)
        row["pid"] = process.pid
        try:
            if stage == "seed":
                ready_path = case / "seed-ready.json"
                while not ready_path.exists():
                    require(process.poll() is None, "Native seed failed before its real session-lock barrier")
                    if time.monotonic() - began >= TIMEOUT:
                        raise subprocess.TimeoutExpired(command, TIMEOUT)
                    time.sleep(0.1)
                ready = json.loads(bounded(ready_path))
                require(ready.get("pid") == process.pid and ready.get("run") == host["run"]
                        and ready.get("source") == host["source"] and ready.get("status") == "holding_actual_minecraft_lock",
                        "Wrong actual native lock barrier")
                require(process.poll() is None, "Minecraft must still hold the actual native world lock")
                refused = root / "must-not-create-live-backup"
                with (root / "live-backup-stdout.log").open("wb") as stdout, (root / "live-backup-stderr.log").open("wb") as stderr:
                    backup_process = subprocess.Popen([sys.executable, "-B", str(ROOT / "tools/world_backup.py"), "create",
                            str(case / "native-world"), str(refused)], stdout=stdout, stderr=stderr)
                    try:
                        backup_code = backup_process.wait(timeout=max(0.1, min(30, TIMEOUT - (time.monotonic() - began))))
                    except BaseException:
                        backup_process.kill(); backup_process.wait(timeout=30); raise
                alive = process.poll() is None
                refusal = (root / "live-backup-stderr.log").read_bytes()
                host["live_backup"] = {"minecraft_pid": process.pid, "backup_pid": backup_process.pid,
                        "process_alive_before": True, "process_alive_after": alive, "exit_code": backup_code,
                        "destination_absent": not refused.exists(), "world": str((case / "native-world").resolve()),
                        "stderr_sha256": hashlib.sha256(refusal).hexdigest()}
                require(alive and backup_code == 1 and not refused.exists()
                        and b"World session lock unavailable; close Minecraft and retry" in refusal,
                        "Backup did not refuse the actual running Minecraft process lock")
                release = case / "stop-after-lock-check.marker"
                temporary = release.with_suffix(".tmp"); temporary.write_text(host["run"] + "\n", encoding="ascii")
                temporary.replace(release)
            remaining = TIMEOUT - (time.monotonic() - began)
            if remaining <= 0: raise subprocess.TimeoutExpired(command, TIMEOUT)
            row["exit_code"] = process.wait(timeout=remaining)
        except subprocess.TimeoutExpired:
            row["timed_out"] = True
            process.kill(); row["exit_code"] = process.wait(timeout=30)
            raise
        except BaseException:
            if process.poll() is None: process.kill()
            row["exit_code"] = process.wait(timeout=30)
            raise
        finally:
            row["wall_seconds"] = round(time.monotonic() - began, 3)
    row["log_sha256"] = digest(logfile)
    require(row["exit_code"] == 0 and not row["timed_out"], "Native migration process failed: " + stage)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, help="Exact clean committed source; incomplete diagnostics cannot qualify")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--heap-mib", type=int, default=2048)
    parser.add_argument("--output", type=Path, required=True, help="New retained artifact directory, including original fixture worlds")
    args = parser.parse_args()
    require(1024 <= args.heap_mib <= 4096, "Bounded native heap required")
    output = args.output.resolve(); require(not output.exists(), "Prior evidence must not be overwritten")
    source, source_mode = committed_source(args.source)
    prepared = ROOT / "addon/build/workshop-restart"
    manifest_path = prepared / "prepared-source.json"
    manifest = verify_prepared(manifest_path, ROOT)
    config = json.loads(bounded(manifest_path, 16 * 1024 * 1024))["launch"]
    vm, program = Path(config["vm_file"]), Path(config["program_file"])
    vm_text, program_text = bounded(vm, 8 * 1024 * 1024).decode(), bounded(program).decode()
    require("-Dneoforge.enableGameTest=true" in vm_text and "-Dhuntersgates.workshopRestart=true" in vm_text
            and "neoforge.gameTestServer" not in vm_text and "forgeserverdev" in program_text,
            "Reuse the original normal-server launcher; GameTestServer cannot prove native level.dat reopen")
    template = prepared / "template"
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh disposable launch template required")
    properties = (template / "server.properties").read_text(encoding="utf-8")
    require(all(line in properties for line in ("level-name=native-world\n", "server-ip=127.0.0.1\n", "server-port=0\n",
                "level-type=minecraft:flat\n")) and properties.count("level-seed=606\n") == 1, "Only the original isolated native fixture template is allowed")
    java = args.java.resolve() if args.java else (Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
            if os.environ.get("JAVA_HOME") else Path(shutil.which("java") or "missing-java"))
    require(java.is_file(), "Java 21 executable is missing")
    run = str(uuid.uuid4())
    root = ROOT / "addon/build/monster-save-migration/runs" / run
    require(not output.is_relative_to(root), "Evidence output must be outside the live disposable run")
    root.mkdir(parents=True, exist_ok=False); (root / "inventories").mkdir()
    shutil.copyfile(manifest_path, root / "prepared-source.json")
    shutil.copyfile(vm, root / "launch-vm-args.txt"); shutil.copyfile(program, root / "launch-program-args.txt")
    classpath = os.pathsep.join(config["classpath"])
    require("\n" not in classpath and "\r" not in classpath, "Invalid Gradle classpath")
    classpath_file = root / "launch-classpath-args.txt"
    classpath_file.write_text('-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8")
    original, working = root / "original", root / "working-copy"
    for case in (original, working):
        shutil.copytree(template, case, symlinks=False)
        (case / "server.properties").write_text(properties.replace("level-seed=606\n", "level-seed=107\n"), encoding="utf-8", newline="\n")
        (case / "monster-migration-run.marker").write_text(run + "\n", encoding="ascii")
        (case / "golden-inputs").mkdir()
        for name, (checksum, size, *_rest) in GOLDENS.items():
            source_file = ROOT / GOLDEN_DIRECTORY / (name + ".bin")
            require(source_file.stat().st_size == size and digest(source_file) == checksum, "Original historical fixture changed")
            shutil.copyfile(source_file, case / "golden-inputs" / source_file.name)
    host = {"schema": 1, "status": "running", "source": source, "source_mode": source_mode, "run": run,
            "runtime_profile": PROFILE, "timeout_seconds": TIMEOUT, "prepared_manifest_sha256": manifest["sha256"],
            "started": datetime.now(timezone.utc).isoformat(), "java": str(java), "processes": [], "scope": SCOPE}
    report_path = root / "host-result.json"
    atomic_json(report_path, host)
    failure = None
    try:
        print("seed: authentic old payloads in a new native fixture world; actual live backup refusal", flush=True)
        launch(java, vm, program, config, classpath_file, root, original, "seed", host, args.heap_mib)
        seed = retain_owners(root, original, "seed")
        stopped = snapshot(root, "original-stopped", original / "native-world")
        world_backup.create(original / "native-world", root / "verified-backup")
        require(world_backup.verify(root / "verified-backup") == stopped, "Stopped-world backup does not match the exact original")
        backup = snapshot(root, "backup-created", root / "verified-backup/world", source=False)
        shutil.copytree(root / "verified-backup/world", working / "native-world", symlinks=False)
        copied = snapshot(root, "copy-before-migrate", working / "native-world")
        require(stopped == backup == copied, "Migration must begin from an exact verified copy")
        host["copy_was_byte_identical"] = True
        host["original_inventory_sha256"] = canonical_sha(stopped)
        previous = seed
        for stage in ("migrate", "reopen"):
            committed_source(source)
            require(verify_prepared(manifest_path, ROOT)["sha256"] == host["prepared_manifest_sha256"],
                    "Source, compiled classes, runtime or original launcher changed between native processes")
            if stage == "reopen":
                before = snapshot(root, "copy-before-reopen", working / "native-world")
                require(before == after, "Migrated world changed before separate-process reopen")
            phase_input(working, stage, source, run, previous)
            print(stage + ": opening only the verified copy through native SavedData", flush=True)
            launch(java, vm, program, config, classpath_file, root, working, stage, host, args.heap_mib)
            previous = retain_owners(root, working, stage)
            after = snapshot(root, "copy-after-" + stage, working / "native-world")
            require(snapshot(root, "original-after-" + stage, original / "native-world") == stopped,
                    "Migration or reopen changed the stopped original world")
            atomic_json(report_path, host)
        require(snapshot(root, "backup-after-reopen", root / "verified-backup/world", source=False) == stopped
                and world_backup.verify(root / "verified-backup") == stopped, "Verified backup was altered")
        host["original_world_unchanged"] = True; host["backup_unchanged"] = True
        host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat()
        atomic_json(report_path, host)
        qualification = verify_run(report_path, source, "Windows" if os.name == "nt" else "Linux")
        atomic_json(root / "qualification.json", qualification)
    except BaseException as error:
        failure = error; host["status"] = "failed"; host["failure"] = str(error)
        host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report_path, host)
    finally:
        # Retain complete disposable worlds so the independent verifier can
        # rehash original/backup/current files rather than trust a boolean.
        # No runtime JARs, Gradle caches or real player saves enter this copy.
        shutil.copytree(root, output, symlinks=False)
        print("Native legacy-save evidence: " + str(output / "host-result.json"), flush=True)
    if failure is not None: raise failure


if __name__ == "__main__":
    main()
