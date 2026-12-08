"""Run one controlled city-food checkpoint and reopen its original world in a new JVM.

Prepare from addon/: gradlew -PfullPackRuntime=true -PcityRuntime=true
-PtransportRuntime=true prepareWorkshopRestartRun prepareWorkshopRestartEnvironment

The inherited runtime remains the exact preserve-baseline profile. This host
does not run Gradle, rebuild a resume fixture, or qualify interrupted-save or
power-loss recovery. Omit --source only for an explicitly local diagnostic.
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
from verify_city_food_restart import (CHECKPOINT, CUT, PROFILE, ROOT, SCOPE, bounded,
                                      checkpoint_hashes, digest, original_file, owner_paths,
                                      read_json, require, source_marker, verify_pair,
                                      verify_prepared, verify_run, verify_xml)


def capture_files(case: Path, expected: dict, snapshot: str | None = None) -> dict:
    result = {}
    for relative, checksum in expected.items():
        path = original_file(case / "native-world", relative)
        actual = digest(path)
        require(actual == checksum, "Original native file changed before capture: " + relative)
        if snapshot is not None:
            target = case / snapshot / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            require(not target.exists(), "Prior original checkpoint evidence may not be overwritten")
            shutil.copyfile(path, target)
            require(digest(target) == actual, "Could not retain exact original native checkpoint bytes")
        result[relative] = actual
    return result


def launch(java: Path, vm: Path, program: Path, config: dict, classpath_file: Path,
           case: Path, run: str, stage: str, native_source: str, timeout: int, heap: int) -> dict:
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=2", "-XX:MaxDirectMemorySize=256m",
               "@" + str(classpath_file), "@" + str(vm), *config["jvm_provider_arguments"],
               # The prepared ordinary dedicated launch opts into workshop
               # tests. Override it AFTER @vm so no other fixture can run.
               "-Dhuntersgates.workshopRestart=false", "-Dhuntersgates.experimentalNativeWorkshops=false",
               "-Dhuntersgates.cityFoodRestart=true", "-Dhuntersgates.cityFoodLocalPilot=true",
               "-Dhuntersgates.cityFoodRestartStage=" + stage, "-Dhuntersgates.cityFoodRestartCut=" + CUT,
               "-Dhuntersgates.cityFoodRestartRun=" + run, "-Dhuntersgates.roadHandlingSource=" + native_source,
               config["main_class"], "@" + str(program)]
    environment = os.environ.copy(); environment["MOD_CLASSES"] = config["mod_classes"]
    began = time.monotonic(); started = datetime.now(timezone.utc).isoformat()
    log = case / (stage + "-console.log")
    with log.open("xb") as output:
        process = subprocess.Popen(command, cwd=case, env=environment, stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT)
        timed_out = False
        try:
            code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            timed_out = True; process.kill(); code = process.wait(timeout=30)
    return {stage + "_pid": process.pid, stage + "_exit": code, stage + "_timed_out": timed_out,
            stage + "_wall_seconds": round(time.monotonic() - began, 3), stage + "_host_started": started,
            stage + "_host_finished": datetime.now(timezone.utc).isoformat(), stage + "_command": command,
            stage + "_log_sha256": digest(log)}


def validate_template(template: Path) -> None:
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh prepared native template required")
    properties = {}
    for line in bounded(template / "server.properties", 64 * 1024).decode("utf-8").splitlines():
        if line and not line.startswith("#"):
            key, value = line.split("=", 1)
            require(key not in properties, "Ambiguous prepared native server property")
            properties[key] = value
    for key, expected in {"level-name": "native-world", "server-ip": "127.0.0.1", "server-port": "0",
                          "online-mode": "false", "enable-query": "false", "enable-rcon": "false",
                          "level-seed": "606", "level-type": "minecraft:flat", "generate-structures": "false",
                          "spawn-animals": "true"}.items():
        require(properties.get(key) == expected, "Wrong disposable native template property: " + key)
    require(bounded(template / "eula.txt", 1024) == b"eula=true\n", "Prepared test-only EULA marker required")
    require(not any(path.is_symlink() for path in template.rglob("*")), "Prepared template must contain only original regular inputs")


def recheck_prepared(manifest_path: Path, checksum: str, source: str, mode: str, expected_source: str | None) -> None:
    require(committed_source(expected_source) == (source, mode), "Source context changed during the native pair")
    require(verify_prepared(manifest_path, ROOT)["sha256"] == checksum, "Prepared source, compiled classes or launch inputs changed between native processes")


def retain_output(run_root: Path, output: Path) -> None:
    require(not output.exists(), "Artifact output must be new; earlier evidence is never overwritten")
    output.mkdir(parents=True)
    for item in run_root.iterdir():
        if item.is_file(): shutil.copyfile(item, output / item.name)
        elif item.name == CUT:
            target = output / CUT; target.mkdir()
            for artifact in item.iterdir():
                if artifact.is_file() and artifact.name.endswith((".json", ".nbt", ".xml", ".log", ".marker")):
                    shutil.copyfile(artifact, target / artifact.name)
                elif artifact.name in ("interrupted-native-files", "final-native-files"):
                    shutil.copytree(artifact, target / artifact.name)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", help="Require this clean exact committed source; omit only for a labeled local diagnostic")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--timeout", type=int, default=240)
    parser.add_argument("--heap-mib", type=int, default=1536)
    parser.add_argument("--output", type=Path, help="Copy retained original evidence into this new artifact directory")
    args = parser.parse_args()
    require(60 <= args.timeout <= 600 and 1024 <= args.heap_mib <= 4096, "Bounded per-process deadline and heap required")
    source, mode = committed_source(args.source)
    prepared = ROOT / "addon/build/workshop-restart"; manifest_path = prepared / "prepared-source.json"
    prepared_identity = verify_prepared(manifest_path, ROOT)
    prepared_data = read_json(manifest_path, 16 * 1024 * 1024); config = prepared_data["launch"]
    vm, program = Path(config["vm_file"]), Path(config["program_file"])
    vm_text = bounded(vm).decode("utf-8"); program_text = bounded(program).decode("utf-8")
    require("-Dneoforge.enableGameTest=true" in vm_text and "-Dhuntersgates.workshopRestart=true" in vm_text
            and "neoforge.gameTestServer" not in vm_text and "forgeserverdev" in program_text,
            "Only the prepared normal dedicated-server launch can reopen the actual level.dat")
    template = prepared / "template"; validate_template(template)
    if args.java: java = args.java.resolve()
    elif os.environ.get("JAVA_HOME"):
        java = Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    else:
        located = shutil.which("java"); require(located is not None, "Java 21 executable is unavailable"); java = Path(located)
    require(java.is_file(), "Java executable is missing")
    run_root = prepared / "city-food-runs" / str(uuid.uuid4())
    output = args.output.resolve() if args.output else None
    if output:
        require(not output.exists() and not output.is_relative_to(prepared.resolve()) and not run_root.is_relative_to(output),
                "Artifact output must be a new directory separate from prepared and live native worlds")
    run_root.mkdir(parents=True, exist_ok=False)
    shutil.copyfile(manifest_path, run_root / "prepared-source.json")
    shutil.copyfile(vm, run_root / "launch-vm-args.txt"); shutil.copyfile(program, run_root / "launch-program-args.txt")
    classpath = os.pathsep.join(config["classpath"])
    require("\n" not in classpath and "\r" not in classpath, "Invalid newline in canonical Gradle classpath")
    classpath_file = run_root / "launch-classpath-args.txt"
    classpath_file.write_text('-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8")
    host = {"schema": 1, "status": "running", "source": source, "source_mode": mode,
            "runtime_profile": PROFILE, "scope": SCOPE, "checkpoint_kind": CHECKPOINT,
            "prepared_manifest_sha256": prepared_identity["sha256"], "selected_cuts": [CUT],
            "timeout_seconds": args.timeout, "heap_mib": args.heap_mib, "java": str(java),
            "started": datetime.now(timezone.utc).isoformat(), "cases": [],
            "launch_files_sha256": {name: digest(run_root / name) for name in
                                    ("launch-vm-args.txt", "launch-program-args.txt", "launch-classpath-args.txt")}}
    native_source = source_marker(host, args.source)
    report_path = run_root / "host-result.json"; atomic_json(report_path, host)
    failure = None
    try:
        recheck_prepared(manifest_path, host["prepared_manifest_sha256"], source, mode, args.source)
        case = run_root / CUT; shutil.copytree(template, case, symlinks=False)
        run = str(uuid.uuid4()); (case / "city-food-restart-run.marker").write_text(run + "\n", encoding="ascii")
        row = {"cut": CUT, "run": run, "fault_prepared_manifest_sha256": host["prepared_manifest_sha256"]}
        host["cases"].append(row); atomic_json(report_path, host)
        print(CUT + ": launching original scene and verified full checkpoint before abrupt exit", flush=True)
        row.update(launch(java, vm, program, config, classpath_file, case, run, "fault", native_source, args.timeout, args.heap_mib))
        atomic_json(report_path, host)
        require(row["fault_exit"] == 73 and not row["fault_timed_out"], "Native fault did not reach the exact verified checkpoint")
        fault = read_json(case / "fault-result.json")
        require(fault.get("status") == "interrupted_at_verified_barrier" and fault.get("run") == run
                and fault.get("cut") == CUT and fault.get("stage") == "fault" and fault.get("source_sha") == native_source,
                "Wrong original native fault receipt")
        require(digest(case / "fault.nbt") == fault.get("fault_nbt_sha256"), "Original fault custody NBT changed")
        row["fault_report_sha256"] = digest(case / "fault-result.json")
        row["fixture_nbt_sha256"] = digest(case / "fixture.nbt")
        files = checkpoint_hashes(fault.get("fault_owner_sha256"), owner_paths(fault))
        row["before_resume_owner_sha256"] = capture_files(case, files, "interrupted-native-files")
        # Recheck exact source/classes/dependencies immediately before process 2.
        # No preparation, fixture construction, cleanup or world copy is run.
        recheck_prepared(manifest_path, host["prepared_manifest_sha256"], source, mode, args.source)
        require(capture_files(case, files) == row["before_resume_owner_sha256"], "Original world changed before resume")
        require(digest(case / "fault-result.json") == row["fault_report_sha256"]
                and digest(case / "fault.nbt") == fault["fault_nbt_sha256"]
                and digest(case / "fixture.nbt") == row["fixture_nbt_sha256"], "Original fixture/custody receipt changed before resume")
        row["resume_prepared_manifest_sha256"] = host["prepared_manifest_sha256"]; atomic_json(report_path, host)
        print(CUT + ": reopening the same original world and driver in a new normal dedicated JVM", flush=True)
        row.update(launch(java, vm, program, config, classpath_file, case, run, "resume", native_source, args.timeout, args.heap_mib))
        atomic_json(report_path, host)
        require(row["resume_exit"] == 0 and not row["resume_timed_out"], "Native resume did not complete its required case")
        resume = read_json(case / "resume-result.json")
        row["resume_report_sha256"] = digest(case / "resume-result.json")
        final_files = {relative: digest(original_file(case / "native-world", relative)) for relative in files}
        row["after_resume_owner_sha256"] = capture_files(case, final_files, "final-native-files")
        row["xml_sha256"] = verify_xml(case / "gametest-results.xml")
        observed_os = "Windows" if os.name == "nt" else "Linux"
        row["verified"] = verify_pair(fault, resume, row, native_source, observed_os)
        recheck_prepared(manifest_path, host["prepared_manifest_sha256"], source, mode, args.source)
        row["status"] = "passed"; host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat()
        atomic_json(report_path, host)
        verified = verify_run(report_path, args.source, observed_os)
        atomic_json(run_root / "qualification.json", verified)
        print(CUT + ": original ACK, actual return, second paid delivery and replay guard verified", flush=True)
    except BaseException as error:
        failure = error; host["status"] = "failed"; host["failure"] = str(error)
        host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report_path, host)
    finally:
        if output: retain_output(run_root, output)
        print("City-food restart report: " + str(report_path), flush=True)
    if failure is not None: raise failure


if __name__ == "__main__":
    main()
