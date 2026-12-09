"""Run one real Food retirement cut and reopen the untouched original world.

Prepare the existing preserve-baseline normal dedicated launch from addon/:
gradlew -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true
-PcityProviderPreview=false prepareWorkshopRestartRun prepareWorkshopRestartEnvironment

This host never rebuilds between processes, replaces an owner, restores a
copied entity file, or reconstructs the native fixture on resume.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import os
from pathlib import Path
import shutil
import subprocess
import time
import uuid

from run_workshop_restart import atomic_json, committed_source
from run_city_food_restart import validate_template
from verify_food_livestock_restart import (CUT, FOOD, PROFILE, ROOT, SCOPE, WITNESSES,
    bounded, checkpoint_hashes, digest, original_file, read_json, require,
    verify_food, verify_old_native_body, verify_pair, verify_prepared, verify_run, verify_scheduler_only, verify_xml)


def capture_files(case: Path, expected: dict, snapshot: str | None = None) -> dict:
    result = {}
    for relative, checksum in expected.items():
        source = original_file(case / "native-world", relative)
        actual = digest(source)
        require(actual == checksum, "Original native bytes changed before capture: " + relative)
        if snapshot is not None:
            target = case / snapshot / relative; target.parent.mkdir(parents=True, exist_ok=True)
            require(not target.exists(), "Prior original evidence must not be overwritten")
            shutil.copyfile(source, target)
            require(digest(target) == actual, "Original checkpoint copy changed")
        result[relative] = actual
    return result


def recheck_prepared(path: Path, checksum: str, source: str) -> None:
    require(committed_source(source) == (source, "exact_committed"), "Source changed during the process pair")
    require(verify_prepared(path, ROOT)["sha256"] == checksum, "Source, classes, dependencies or launch inputs changed")


def launch(java: Path, vm: Path, program: Path, config: dict, classpath: Path,
           case: Path, run: str, stage: str, source: str, timeout: int, heap: int) -> dict:
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=256m",
               "@" + str(classpath), "@" + str(vm), *config["jvm_provider_arguments"],
               "-Dhuntersgates.workshopRestart=false", "-Dhuntersgates.experimentalNativeWorkshops=false",
               "-Dhuntersgates.cityFoodRestart=false", "-Dhuntersgates.cityFoodLocalPilot=false",
               "-Dhuntersgates.foodLivestockRestart=true",
               "-Dhuntersgates.foodLivestockRestartStage=" + stage,
               "-Dhuntersgates.foodLivestockRestartCut=" + CUT,
               "-Dhuntersgates.foodLivestockRestartRun=" + run,
               "-Dhuntersgates.roadHandlingSource=" + source,
               config["main_class"], "@" + str(program)]
    environment = os.environ.copy(); environment["MOD_CLASSES"] = config["mod_classes"]
    # The prepared canonical argv owns this disposable process's JVM options.
    # Never retain inherited option values: they may contain private transport
    # configuration, and launcher injection would escape the argv witness.
    removed_options = [key for key in ("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS")
                       if environment.pop(key, None)]
    began = time.monotonic(); started = datetime.now(timezone.utc).isoformat()
    log = case / (stage + "-console.log")
    with log.open("xb") as output:
        process = subprocess.Popen(command, cwd=case, env=environment, stdin=subprocess.DEVNULL,
                                   stdout=output, stderr=subprocess.STDOUT)
        timed_out = False
        try:
            code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            timed_out = True; process.kill(); code = process.wait(timeout=30)
        except BaseException:
            process.terminate()
            try: process.wait(timeout=15)
            except subprocess.TimeoutExpired: process.kill(); process.wait(timeout=15)
            raise
    return {stage + "_pid": process.pid, stage + "_exit": code, stage + "_timed_out": timed_out,
            stage + "_wall_seconds": round(time.monotonic() - began, 3), stage + "_host_started": started,
            stage + "_host_finished": datetime.now(timezone.utc).isoformat(), stage + "_command": command,
            stage + "_log_sha256": digest(log),
            stage + "_jvm_environment_policy": "canonical_argv_without_inherited_java_options",
            stage + "_removed_java_option_names": removed_options}


def retain_output(root: Path, output: Path) -> None:
    require(not output.exists(), "Retained evidence directory must be new")
    output.mkdir(parents=True)
    for entry in root.iterdir():
        if entry.is_file(): shutil.copyfile(entry, output / entry.name)
        elif entry.name == CUT:
            target = output / CUT; target.mkdir()
            for item in entry.iterdir():
                if item.is_file() and item.suffix in (".json", ".nbt", ".dat", ".xml", ".log", ".marker"):
                    shutil.copyfile(item, target / item.name)
                elif item.name in ("interrupted-native-files", "final-native-files"):
                    shutil.copytree(item, target / item.name)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, help="Exact clean committed execution source")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--timeout", type=int, default=600)
    parser.add_argument("--heap-mib", type=int, default=2048)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    require(60 <= args.timeout <= 600 and 1024 <= args.heap_mib <= 4096, "Bounded process deadline and heap required")
    source, mode = committed_source(args.source)
    prepared = ROOT / "addon/build/workshop-restart"; manifest_path = prepared / "prepared-source.json"
    identity = verify_prepared(manifest_path, ROOT)
    config = read_json(manifest_path, 16 * 1024 * 1024)["launch"]
    vm, program = Path(config["vm_file"]), Path(config["program_file"])
    vm_text, program_text = bounded(vm).decode(), bounded(program).decode()
    require("-Dneoforge.enableGameTest=true" in vm_text and "-Dhuntersgates.workshopRestart=true" in vm_text
            and "neoforge.gameTestServer" not in vm_text and "forgeserverdev" in program_text,
            "Only the original normal dedicated launch can reopen level.dat")
    template = prepared / "template"; validate_template(template)
    if args.java: java = args.java.resolve()
    elif os.environ.get("JAVA_HOME"): java = Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    else:
        located = shutil.which("java"); require(located is not None, "Java 21 executable is missing"); java = Path(located)
    require(java.is_file(), "Java executable is missing")
    run_root = prepared / "food-livestock-runs" / str(uuid.uuid4())
    output = args.output.resolve() if args.output else None
    if output:
        require(not output.exists() and not output.is_relative_to(prepared.resolve()) and not run_root.is_relative_to(output),
                "Evidence output must be separate from prepared inputs and original live worlds")
    run_root.mkdir(parents=True, exist_ok=False)
    for original, name in ((manifest_path, "prepared-source.json"), (vm, "launch-vm-args.txt"), (program, "launch-program-args.txt")):
        shutil.copyfile(original, run_root / name)
    canonical = os.pathsep.join(config["classpath"])
    require("\n" not in canonical and "\r" not in canonical, "Invalid canonical classpath")
    classpath = run_root / "launch-classpath-args.txt"
    classpath.write_text('-cp\n"' + canonical.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8")
    host = {"schema": 1, "status": "running", "source": source, "source_mode": mode,
            "runtime_profile": PROFILE, "scope": SCOPE, "cut": CUT,
            "prepared_manifest_sha256": identity["sha256"], "timeout_seconds": args.timeout,
            "heap_mib": args.heap_mib, "java": str(java), "started": datetime.now(timezone.utc).isoformat(),
            "launch_files_sha256": {name: digest(run_root / name) for name in
                                    ("launch-vm-args.txt", "launch-program-args.txt", "launch-classpath-args.txt")}}
    report = run_root / "host-result.json"; atomic_json(report, host)
    failure = None
    try:
        recheck_prepared(manifest_path, identity["sha256"], source)
        case = run_root / CUT; shutil.copytree(template, case, symlinks=False)
        run = str(uuid.uuid4()); (case / "food-livestock-restart-run.marker").write_text(run + "\n", encoding="ascii")
        row = {"run": run, "fault_prepared_manifest_sha256": identity["sha256"]}; host["case"] = row
        atomic_json(report, host)
        print("Launching original paid livestock job and Food-only retirement cut: " + str(case), flush=True)
        row.update(launch(java, vm, program, config, classpath, case, run, "fault", source, args.timeout, args.heap_mib))
        atomic_json(report, host)
        require(row["fault_exit"] == 73 and not row["fault_timed_out"], "Native process did not reach its declared retirement cut")
        fault = read_json(case / "livestock-fault-result.json")
        require(fault.get("status") == "cut_ready" and fault.get("passed") is False and fault.get("run") == run
                and fault.get("source_sha") == source and fault.get("stage") == "fault", "Wrong original cut receipt")
        row["fault_report_sha256"] = digest(case / "livestock-fault-result.json")
        row["witness_hashes"] = {name: digest(case / name) for name in WITNESSES}
        hashes = checkpoint_hashes(fault.get("cut_hashes"), fault)
        row["before_resume_hashes"] = capture_files(case, hashes, "interrupted-native-files")
        # Qualify actual owner/old-entity bytes before allowing process two.
        before_ledger = verify_food(case / "livestock-before-food.dat", fault, before=True)
        cut_ledger = verify_food(original_file(case / "native-world", FOOD), fault)
        verify_scheduler_only(before_ledger, cut_ledger, retry=False)
        verify_old_native_body(case / "native-world", fault)
        recheck_prepared(manifest_path, identity["sha256"], source)
        require(capture_files(case, hashes) == row["before_resume_hashes"], "Original world changed before reopening")
        require(all(digest(case / name) == checksum for name, checksum in row["witness_hashes"].items())
                and digest(case / "livestock-fault-result.json") == row["fault_report_sha256"], "Original cut witness changed")
        row["resume_prepared_manifest_sha256"] = identity["sha256"]; atomic_json(report, host)
        print("Reopening the untouched original world in a distinct normal dedicated JVM", flush=True)
        row.update(launch(java, vm, program, config, classpath, case, run, "resume", source, args.timeout, args.heap_mib))
        atomic_json(report, host)
        require(row["resume_exit"] == 0 and not row["resume_timed_out"], "Native resume did not finish normally")
        resume = read_json(case / "livestock-resume-result.json")
        stopped = read_json(case / "livestock-resume-stopped.json")
        row["resume_report_sha256"] = digest(case / "livestock-resume-result.json")
        row["stopped_report_sha256"] = digest(case / "livestock-resume-stopped.json")
        row["after_resume_hashes"] = capture_files(case, checkpoint_hashes(stopped.get("stopped_hashes"), resume), "final-native-files")
        row["xml_sha256"] = verify_xml(case / "gametest-results.xml")
        row["verified"] = verify_pair(fault, resume, row, source)
        recheck_prepared(manifest_path, identity["sha256"], source)
        row["status"] = "passed"; host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat()
        atomic_json(report, host)
        result = verify_run(report, source); atomic_json(run_root / "qualification.json", result)
        print("Verified actual stale-cow rejection, 23 original disk-loaded founders and zero repeated job output", flush=True)
    except BaseException as error:
        failure = error; host["status"] = "failed"; host["failure"] = str(error)
        host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report, host)
    finally:
        if output: retain_output(run_root, output)
        print("Original livestock restart report: " + str(report), flush=True)
    if failure is not None: raise failure


if __name__ == "__main__":
    main()
