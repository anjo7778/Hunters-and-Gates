#!/usr/bin/env python3
"""Run real paid native mining across ordinary dedicated JVMs, then cold denial controls.

Prepare with :prepareOfflineCalendarRestartEnvironment. The positive pair opens
the same native-world path. Subsequent negative controls restore byte-exact
copies of that original departure. No host code serializes or changes NBT.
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
import time
import uuid
import zipfile

from run_offline_calendar_restart import atomic_json, committed_source
from verify_npc_mining_restart import (ROOT, STAGES, bounded, digest, nbt, require, safe_file,
                                       verify_mining_manifest, verify_run, verify_saved_owners)


def launch(java: Path, config: dict, arguments: Path, runtime: Path, run: str,
           stage: str, timeout: int, heap: int) -> dict:
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=192m",
               "@" + str(arguments), "@" + config["vm_file"], *config["jvm_provider_arguments"],
               "-Dhuntersgates.offlineCalendarRestart=false", "-Dhuntersgates.offlineCalendarGameplayRestart=false",
               "-Dhuntersgates.npcMiningRestart=true", "-Dhuntersgates.npcMiningStage=" + stage,
               "-Dhuntersgates.npcMiningRun=" + run, config["main_class"], "@" + config["program_file"]]
    environment = os.environ.copy(); environment["MOD_CLASSES"] = config["mod_classes"]
    began = time.monotonic()
    with (runtime / (stage + "-console.log")).open("wb") as output:
        process = subprocess.Popen(command, cwd=runtime, env=environment, stdin=subprocess.DEVNULL,
                                   stdout=output, stderr=subprocess.STDOUT)
        timed_out = False
        try:
            code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            timed_out = True; process.kill(); code = process.wait(timeout=30)
    return {"stage": stage, "pid": process.pid, "exit": code, "timed_out": timed_out,
            "wall_seconds": round(time.monotonic() - began, 3)}


def retain_originals(runtime: Path, destination: Path, stage: str) -> dict:
    destination.mkdir(exist_ok=False)
    for source in runtime.iterdir():
        if source.is_file() and not source.is_symlink() and (source.name.startswith(stage + "-")
                or source.name in ("fixture.nbt", "npc-mining-run.marker", "npc-mining-startup-failure.json")):
            shutil.copyfile(source, destination / source.name)
    report = json.loads(bounded(destination / (stage + "-result.json")))
    saved = destination / "native-final"; saved.mkdir()
    for relative, expected in report["native_files"].items():
        source = safe_file(runtime / "native-world", relative)
        require(digest(source) == expected, "Native original file changed after normal process shutdown: " + relative)
        copy = saved / relative; copy.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(source, copy)
        require(digest(copy) == expected, "Retained original native bytes differ")
    verify_saved_owners(destination, nbt(destination / "fixture.nbt")[0], report,
                        nbt(destination / (stage + "-verified.nbt"))[0])
    return report


def archive_world(world: Path, archive: Path) -> dict:
    """Lossless complete original world, with independent readback before cleanup."""
    require(world.is_dir() and not world.is_symlink() and not archive.exists(), "Only a new complete disposable-world archive is allowed")
    entries = {}
    with zipfile.ZipFile(archive, "x", compression=zipfile.ZIP_DEFLATED, compresslevel=3) as output:
        for path in sorted(world.rglob("*")):
            require(not path.is_symlink(), "A native test world cannot contain symlink authority")
            if path.is_file():
                relative = path.relative_to(world).as_posix(); entries[relative] = digest(path); output.write(path, relative)
    with zipfile.ZipFile(archive) as original:
        require(original.testzip() is None and set(original.namelist()) == set(entries), "Incomplete original native world archive")
        for relative, expected in entries.items():
            require(hashlib.sha256(original.read(relative)).hexdigest() == expected, "Archived original world failed exact readback")
    return {"path": archive.name, "sha256": digest(archive), "files": entries}


def restore_original_capture(world: Path, archive: Path, manifest: dict) -> None:
    require(not world.exists() and digest(archive) == manifest["sha256"], "Capture restore requires an absent disposable world and unchanged original archive")
    world.mkdir()
    with zipfile.ZipFile(archive) as source:
        require(set(source.namelist()) == set(manifest["files"]), "Capture archive inventory changed")
        for name, checksum in manifest["files"].items():
            require(not Path(name).is_absolute() and ".." not in Path(name).parts and "\\" not in name,
                    "Original capture archive path escaped its world")
            raw = source.read(name); require(hashlib.sha256(raw).hexdigest() == checksum, "Original capture bytes changed")
            destination = world / name; destination.parent.mkdir(parents=True, exist_ok=True); destination.write_bytes(raw)


def retain_failure(runtime: Path, destination: Path, stage: str) -> None:
    destination.mkdir(exist_ok=True)
    for source in runtime.iterdir():
        if source.is_file() and not source.is_symlink() and (source.name.startswith(stage + "-")
                or source.name in ("fixture.nbt", "npc-mining-run.marker", "npc-mining-startup-failure.json")):
            shutil.copyfile(source, destination / source.name)
    log = runtime / "logs/latest.log"
    if log.is_file():
        shutil.copyfile(log, destination / "native-latest.log")
    # The failed mutable native world is retained intact. Never remove it or
    # rewrite an incomplete result into a passed four-process qualification.


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", help="Require exact clean committed inputs; omission labels a local diagnostic")
    parser.add_argument("--java", type=Path); parser.add_argument("--timeout", type=int, default=600)
    parser.add_argument("--heap-mib", type=int, default=1536)
    parser.add_argument("--output", type=Path, help="New directory retaining complete original archives, native files and process evidence")
    args = parser.parse_args()
    require(120 <= args.timeout <= 900 and 1024 <= args.heap_mib <= 4096, "Bounded native process deadline and heap required")
    source, source_mode = committed_source(args.source)
    prepared = ROOT / "addon/build/offline-calendar-restart"; manifest_path = prepared / "prepared-source.json"
    verified = verify_mining_manifest(manifest_path, ROOT)
    config = json.loads(bounded(manifest_path, 16 * 1024 * 1024))["launch"]
    vm = bounded(Path(config["vm_file"]), 8 * 1024 * 1024).decode("utf-8")
    program = bounded(Path(config["program_file"]), 8 * 1024 * 1024).decode("utf-8")
    require("-Dhuntersgates.offlineCalendarRestart=true" in vm and "neoforge.gameTestServer" not in vm
            and "forgeserverdev" in program, "Ordinary pinned dedicated native launcher required")
    template = prepared / "template"
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh disposable launch template required")
    properties = (template / "server.properties").read_text(encoding="utf-8")
    require(all(value in properties for value in ("server-ip=127.0.0.1\n", "server-port=0\n", "level-name=native-world\n", "level-seed=606\n")),
            "Only the host's isolated local original world is in scope")
    if args.java:
        java = args.java.resolve()
    elif os.environ.get("JAVA_HOME"):
        java = Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    else:
        executable = shutil.which("java"); require(executable is not None, "Java 21 is required"); java = Path(executable)
    require(java.is_file(), "Selected Java executable is absent")
    run = str(uuid.uuid4()); output = args.output.resolve() if args.output else prepared / ("npc-mining-" + run)
    output.mkdir(parents=True, exist_ok=False); runtime = output / "runtime"; shutil.copytree(template, runtime, symlinks=False)
    (runtime / "npc-mining-run.marker").write_text(run + "\n", encoding="ascii")
    shutil.copyfile(manifest_path, output / "prepared-source.json")
    arguments = output / "classpath.args"; classpath = os.pathsep.join(config["classpath"])
    require("\n" not in classpath and "\r" not in classpath, "Invalid Gradle classpath")
    arguments.write_text('-cp\n"' + classpath.replace("\\", "\\\\").replace('"', '\\"') + '"\n', encoding="utf-8")
    host = {"schema": 1, "status": "running", "run": run, "source": source, "source_mode": source_mode,
            "prepared_manifest_sha256": verified["sha256"], "started": datetime.now(timezone.utc).isoformat(),
            "timeout_seconds": args.timeout, "heap_mib": args.heap_mib, "processes": [], "world_archives": {}}
    report_path = output / "host-report.json"; atomic_json(report_path, host)
    stage = "capture"
    try:
        for stage in STAGES:
            verify_mining_manifest(manifest_path, ROOT)
            require(digest(manifest_path) == host["prepared_manifest_sha256"], "Exact source or launcher drifted between native JVMs")
            if args.source:
                committed_source(args.source)
            world = runtime / "native-world"
            if stage.startswith("cold-"):
                restore_original_capture(world, output / "capture-world.zip", host["world_archives"]["capture"])
            original_before = {}
            if stage != "capture":
                for relative, checksum in host["capture_native_files"].items():
                    actual = digest(safe_file(world, relative)); require(actual == checksum, "Next JVM does not begin with the original capture bytes")
                    original_before[relative] = actual
            print(stage + ": observing the original native mining owners in a fresh dedicated process", flush=True)
            process = launch(java, config, arguments, runtime, run, stage, args.timeout, args.heap_mib)
            process["native_before"] = original_before; host["processes"].append(process); atomic_json(report_path, host)
            require(process["exit"] == 0 and not process["timed_out"], "Native mining process did not finish normally: " + stage)
            report = retain_originals(runtime, output / stage, stage)
            require(report["run"] == run and report["stage"] == stage and report["pid"] == process["pid"]
                    and report["status"] == "success" and report["normal_native_shutdown"] is True, "Missing actual native completion verdict")
            archive = archive_world(world, output / (stage + "-world.zip")); host["world_archives"][stage] = archive
            if stage == "capture":
                host["capture_native_files"] = report["native_files"]
                # The positive resume opens this very same native world path.
                # Its full immutable capture archive supplies only later negatives.
            else:
                # All original bytes have passed archive readback, and all
                # observed native owners have passed the independent decoder.
                # Keep only one uncompressed disposable world on disk.
                shutil.rmtree(world)
            atomic_json(report_path, host)
        host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report_path, host)
        result = verify_run(report_path, args.source); atomic_json(output / "qualification.json", result)
    except BaseException as error:
        retain_failure(runtime, output / stage, stage)
        host["status"] = "failed"; host["failure"] = str(error); host["finished"] = datetime.now(timezone.utc).isoformat()
        atomic_json(report_path, host); raise
    finally:
        print("Original native mining report: " + str(report_path), flush=True)


if __name__ == "__main__":
    main()
