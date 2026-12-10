"""Run two ordinary dedicated JVMs on one genuinely saved declared residence.

Prepare the existing pinned ordinary dedicated profile first:
  gradlew prepareDevelopmentRestartRun prepareDevelopmentRestartEnvironment
This host performs no Gradle work. It disables the four earlier observers and
selects only residenceRestart after canonical ModDev arguments. Fresh runtime
setup declares one initial night; resume and this host never edit the clock.
Both phases request normal stop with the original cohort still asleep. Native
shutdown owns their release and retirement. No retry, fixture hydration or
native-file cleanup occurs here.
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
from run_development_restart import atomic_json, committed_source
from verify_residence_restart import (ROOT, STAGES, OBSERVER_PROPERTIES, PHASE_TICKS, STABLE_TICKS,
    bounded, digest, hashes, require, verify_manifest, verify_pair, verify_run)


def launch(java: Path, vm: Path, program: Path, config: dict, classpath: Path,
           case: Path, run: str, stage: str, timeout: int, heap: int) -> dict:
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=4", "-XX:MaxDirectMemorySize=256m",
               "@" + str(classpath), "@" + str(vm), *config["jvm_provider_arguments"], *OBSERVER_PROPERTIES,
               "-Dhuntersgates.residenceRestartStage=" + stage, "-Dhuntersgates.residenceRestartRun=" + run,
               config["main_class"], "@" + str(program)]
    environment = os.environ.copy(); environment["MOD_CLASSES"] = config["mod_classes"]
    began = time.monotonic()
    with (case / (stage + "-console.log")).open("xb") as output:
        process = subprocess.Popen(command, cwd=case, env=environment, stdin=subprocess.DEVNULL,
                                   stdout=output, stderr=subprocess.STDOUT)
        timed_out = False
        try: code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            timed_out = True; process.kill(); code = process.wait(timeout=30)
    return {stage + "_pid": process.pid, stage + "_exit": code, stage + "_timed_out": timed_out,
            stage + "_wall_seconds": round(time.monotonic() - began, 3)}


def retain_checkpoint(case: Path, expected: dict) -> dict:
    world = case / "native-world"; result = {}; hashes(expected, 5)
    require(len(expected) <= 256, "Bounded original native stopped owner set required")
    for relative, checksum in expected.items():
        source = world / relative
        require(source.resolve().is_relative_to(world.resolve()) and digest(source) == checksum,
                "Actual native file changed before reopen: " + relative)
        target = case / "checkpoint-native-files" / relative
        target.parent.mkdir(parents=True, exist_ok=True); require(not target.exists(), "Stopped native evidence cannot be replaced")
        shutil.copyfile(source, target); require(digest(target) == checksum, "Failed to preserve actual stopped bytes")
        result[relative] = checksum
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, help="Exact clean committed source throughout both native JVMs")
    parser.add_argument("--java", type=Path); parser.add_argument("--checkpoint-timeout", type=int, default=300)
    parser.add_argument("--resume-timeout", type=int, default=300); parser.add_argument("--heap-mib", type=int, default=1024)
    args = parser.parse_args()
    require(120 <= args.checkpoint_timeout <= 600 and 120 <= args.resume_timeout <= 600 and 768 <= args.heap_mib <= 2048,
            "Bounded wall deadlines/resource settings cannot change the fixed native 240-tick phase limits")
    source = committed_source(args.source); prepared = ROOT / "addon/build/development-restart"
    manifest_path = prepared / "prepared-source.json"; manifest = verify_manifest(manifest_path, ROOT)
    config = json.loads(bounded(manifest_path, 16 * 1024 * 1024))["launch"]
    vm, program = Path(config["vm_file"]), Path(config["program_file"])
    vm_text, program_text = bounded(vm).decode(), bounded(program).decode()
    require("-Dneoforge.enableGameTest=true" in vm_text and "-Dhuntersgates.developmentRestart=true" in vm_text
            and "neoforge.gameTestServer" not in vm_text and "forgeserverdev" in program_text,
            "Only unchanged canonical ordinary dedicated-server preparation may be reused")
    template = prepared / "template"
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh isolated launch template required")
    properties = bounded(template / "server.properties").decode()
    require(all(line + "\n" in properties for line in ("server-ip=127.0.0.1", "server-port=0", "level-name=native-world", "level-seed=606")),
            "Only the explicitly isolated native fixture world may run")
    java = args.java.resolve() if args.java else Path(os.environ["JAVA_HOME"]) / "bin/java" if os.environ.get("JAVA_HOME") else Path(shutil.which("java") or "")
    require(java.is_file(), "Java 21 executable is missing")
    root = ROOT / "addon/build/residence-restart/runs" / str(uuid.uuid4()); root.mkdir(parents=True, exist_ok=False)
    shutil.copyfile(manifest_path, root / "prepared-source.json"); shutil.copyfile(vm, root / "launch-vm-args.txt"); shutil.copyfile(program, root / "launch-program-args.txt")
    classpath = os.pathsep.join(config["classpath"]); require("\n" not in classpath and "\r" not in classpath, "Invalid native classpath newline")
    cp = root / "launch-classpath-args.txt"; cp.write_text('-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8", newline='\n')
    case = root / "native-case"; shutil.copytree(template, case, symlinks=False)
    run = str(uuid.uuid4()); (case / "residence-restart-run.marker").write_text(run + "\n", encoding="ascii")
    host = {"schema": 1, "status": "running", "run": run, "source": source, "source_mode": "exact_committed",
            "prepared_manifest_sha256": manifest["sha256"], "observer_properties": OBSERVER_PROPERTIES,
            "started": datetime.now(timezone.utc).isoformat(), "java": str(java), "phase_tick_limit": PHASE_TICKS, "stable_tick_limit": STABLE_TICKS,
            "scope": "Original v6 households, beds and containers; automatic native shutdown of sleepers and new-JVM ordinary view publication"}
    report = root / "host-result.json"; atomic_json(report, host); receipts = []
    try:
        for stage, timeout in zip(STAGES, (args.checkpoint_timeout, args.resume_timeout)):
            require(committed_source(args.source) == source, "Frozen committed source changed between phases")
            verify_manifest(manifest_path, ROOT); require(digest(manifest_path) == host["prepared_manifest_sha256"], "Prepared source/classes changed")
            print(stage + ": " + ("fresh declared residence; ordinary native household views and occupied beds" if stage == "checkpoint"
                                   else "same native saved world; observe original native households without fixture, item, body or clock reconstruction"), flush=True)
            host.update(launch(java, vm, program, config, cp, case, run, stage, timeout, args.heap_mib)); atomic_json(report, host)
            require(host[stage + "_exit"] == 0 and host[stage + "_timed_out"] is False, "Native phase failed before normal stop: " + stage)
            receipt = json.loads(bounded(case / (stage + "-result.json")))
            require(receipt.get("stage") == stage and receipt.get("run") == run and receipt.get("native_stop_returned") is True
                    and receipt.get("status") == ("checkpoint_saved" if stage == "checkpoint" else "passed"), "Missing actual successful native stop receipt")
            require(digest(case / (stage + ".nbt")) == receipt.get("witness_sha256"), "Native witness changed")
            receipts.append(receipt)
            if stage == "checkpoint":
                host["before_resume_owner_sha256"] = retain_checkpoint(case, receipt["owner_sha256"]); atomic_json(report, host)
        host["verified"] = verify_pair(*receipts, host)
        require(committed_source(args.source) == source, "Source changed during recovery"); verify_manifest(manifest_path, ROOT)
        require(digest(manifest_path) == host["prepared_manifest_sha256"], "Compiled profile changed during recovery")
        host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report, host)
        atomic_json(root / "qualification.json", verify_run(report, args.source))
    except BaseException as error:
        host["status"] = "failed"; host["failure"] = str(error); host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report, host)
        raise
    finally:
        print("Both original JVM logs, stopped native owners and same-world evidence retained: " + str(report), flush=True)


if __name__ == "__main__": main()
