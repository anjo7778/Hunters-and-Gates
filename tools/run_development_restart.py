"""Run one unchanged-clock dedicated checkpoint/reopen pair for unfinished construction.

Prepare with the pinned full city/transport profile:
  gradlew prepareDevelopmentRestartRun prepareDevelopmentRestartEnvironment
The fresh phase can take twenty minutes at ordinary 20 TPS because the original
fixture waits for the next genuine 24000-tick native cycle. No clock is edited.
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
from verify_development_restart import ROOT, bounded, digest, require, verify_manifest, verify_pair, verify_growth_pair, verify_run

SOURCE_PATHS = ("addon/src", "addon/build.gradle", "addon/gradle.properties", "addon/dependencies.lock.json", "tools", "tests",
                ".github/workflows", "pack.lock.json", "manifest.json", "overrides")


def committed_source(expected: str) -> str:
    source = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    require(source == expected and len(expected) == 40, "Requested exact source is not current")
    changed = subprocess.run(["git", "diff", "--quiet", "HEAD", "--", *SOURCE_PATHS], cwd=ROOT)
    untracked = subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard", "--", *SOURCE_PATHS], cwd=ROOT, text=True)
    require(changed.returncode == 0 and not untracked.strip(), "Committed source and acceptance inputs must stay clean throughout both JVMs")
    return source


def atomic_json(path: Path, data: dict) -> None:
    temporary = path.with_name(path.name + ".tmp")
    with temporary.open("w", encoding="utf-8", newline="\n") as output:
        json.dump(data, output, indent=2); output.write("\n"); output.flush(); os.fsync(output.fileno())
    temporary.replace(path)


def launch(java: Path, vm: Path, program: Path, config: dict, classpath: Path,
           case: Path, run: str, stage: str, timeout: int, heap: int, scenario: str = "original") -> dict:
    require(scenario in ("original", "growth"), "Unknown native restart scenario")
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=4", "-XX:MaxDirectMemorySize=256m",
               "@" + str(classpath), "@" + str(vm), *config["jvm_provider_arguments"],
               "-Dhuntersgates.developmentRestartStage=" + stage, "-Dhuntersgates.developmentRestartRun=" + run,
               "-Dhuntersgates.developmentRestartScenario=" + scenario,
               config["main_class"], "@" + str(program)]
    environment = os.environ.copy(); environment["MOD_CLASSES"] = config["mod_classes"]
    began = time.monotonic()
    with (case / (stage + "-console.log")).open("wb") as output:
        process = subprocess.Popen(command, cwd=case, env=environment, stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT)
        timed_out = False
        try: code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            timed_out = True; process.kill(); code = process.wait(timeout=30)
    return {stage + "_pid": process.pid, stage + "_exit": code, stage + "_timed_out": timed_out,
            stage + "_wall_seconds": round(time.monotonic() - began, 3)}


def retain_checkpoint(case: Path, expected: dict) -> dict:
    world = case / "native-world"; result = {}
    for relative, checksum in expected.items():
        source = world / relative
        require(source.resolve().is_relative_to(world.resolve()) and digest(source) == checksum, "Native file changed before reopen: " + relative)
        target = case / "checkpoint-native-files" / relative; target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, target)
        require(digest(target) == checksum, "Failed to preserve original stopped bytes")
        result[relative] = checksum
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, help="Exact clean source commit, required for both native JVMs")
    parser.add_argument("--scenario", choices=("original", "growth"), default="original",
                        help="Original shop by default; growth explicitly selects the automatically reserved annex")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--checkpoint-timeout", type=int, default=1800)
    parser.add_argument("--resume-timeout", type=int, default=300)
    parser.add_argument("--heap-mib", type=int, default=2048)
    args = parser.parse_args()
    require(1200 <= args.checkpoint_timeout <= 2400 and 180 <= args.resume_timeout <= 600 and 1024 <= args.heap_mib <= 4096,
            "Bounded process deadlines must retain the original 20-TPS native cycle")
    source = committed_source(args.source)
    prepared = ROOT / "addon/build/development-restart"
    manifest_path = prepared / "prepared-source.json"
    manifest = verify_manifest(manifest_path, ROOT)
    data = json.loads(bounded(manifest_path, 16 * 1024 * 1024)); config = data["launch"]
    vm = Path(config["vm_file"]); program = Path(config["program_file"])
    vm_text = bounded(vm).decode(); program_text = bounded(program).decode()
    require("-Dneoforge.enableGameTest=true" in vm_text and "-Dhuntersgates.developmentRestart=true" in vm_text
            and "neoforge.gameTestServer" not in vm_text and "forgeserverdev" in program_text,
            "Only ordinary dedicated Main with the explicit component observer may run")
    template = prepared / "template"
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh reusable launch template required")
    properties = (template / "server.properties").read_text()
    require(all(line + "\n" in properties for line in ("server-ip=127.0.0.1", "server-port=0", "level-name=native-world", "level-seed=606")),
            "Only isolated local disposable world input is permitted")
    java = args.java.resolve() if args.java else Path(os.environ["JAVA_HOME"]) / "bin/java" if os.environ.get("JAVA_HOME") else Path(shutil.which("java") or "")
    require(java.is_file(), "Java 21 executable missing")
    root = prepared / "runs" / str(uuid.uuid4()); root.mkdir(parents=True, exist_ok=False)
    shutil.copyfile(manifest_path, root / "prepared-source.json"); shutil.copyfile(vm, root / "launch-vm-args.txt"); shutil.copyfile(program, root / "launch-program-args.txt")
    classpath = os.pathsep.join(config["classpath"])
    require("\n" not in classpath and "\r" not in classpath, "Invalid classpath newline")
    cp = root / "launch-classpath-args.txt"
    cp.write_text('-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8")
    case = root / "native-case"; shutil.copytree(template, case, symlinks=False)
    run = str(uuid.uuid4()); (case / "development-restart-run.marker").write_text(run + "\n", encoding="ascii")
    host = {"schema": 1, "status": "running", "run": run, "scenario": args.scenario,
            "source": source, "source_mode": "exact_committed",
            "prepared_manifest_sha256": manifest["sha256"], "started": datetime.now(timezone.utc).isoformat(), "java": str(java),
            "scope": ("Controlled automatically reserved unfinished annex, normal dedicated save/reopen and saved 33-item cargo consumption"
                      if args.scenario == "growth" else
                      "Controlled unfinished-shop component, normal dedicated save/reopen and saved 17-item cargo consumption")}
    report = root / "host-result.json"; atomic_json(report, host)
    try:
        print("checkpoint: waiting on the original native cycle and " +
              ("automatic annex reservation, first pickup and paid step" if args.scenario == "growth" else "second actual supplier pickup"), flush=True)
        host.update(launch(java, vm, program, config, cp, case, run, "checkpoint", args.checkpoint_timeout, args.heap_mib, args.scenario)); atomic_json(report, host)
        require(host["checkpoint_exit"] == 0 and host["checkpoint_timed_out"] is False, "Fresh native phase failed before normal saved checkpoint")
        checkpoint = json.loads(bounded(case / "checkpoint-result.json"))
        require(checkpoint.get("status") == "checkpoint_saved" and checkpoint.get("run") == run
                and checkpoint.get("native_stop_returned") is True, "No complete native checkpoint receipt")
        require(digest(case / "checkpoint.nbt") == checkpoint.get("checkpoint_nbt_sha256"), "Checkpoint witness changed before reopen")
        host["before_resume_owner_sha256"] = retain_checkpoint(case, checkpoint["owner_sha256"]); atomic_json(report, host)
        require(committed_source(args.source) == source, "Source changed between native processes")
        verify_manifest(manifest_path, ROOT)
        require(digest(manifest_path) == host["prepared_manifest_sha256"], "Prepared classes or source changed between processes")
        print("resume: reopening the exact stopped world; no fixture constructor or state hydration", flush=True)
        host.update(launch(java, vm, program, config, cp, case, run, "resume", args.resume_timeout, args.heap_mib, args.scenario)); atomic_json(report, host)
        require(host["resume_exit"] == 0 and host["resume_timed_out"] is False, "Native recovery failed")
        resume = json.loads(bounded(case / "resume-result.json"))
        pair_reader = verify_growth_pair if args.scenario == "growth" else verify_pair
        host["verified"] = pair_reader(checkpoint, resume, host)
        require(committed_source(args.source) == source, "Source changed during recovery"); verify_manifest(manifest_path, ROOT)
        host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report, host)
        atomic_json(root / "qualification.json", verify_run(report, args.source))
    except BaseException as error:
        host["status"] = "failed"; host["failure"] = str(error); host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report, host)
        raise
    finally:
        print("Original native world, logs and report retained: " + str(report), flush=True)


if __name__ == "__main__":
    main()
