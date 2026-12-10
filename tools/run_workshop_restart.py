"""Launch bounded normal dedicated JVM pairs against the same native world at six real save barriers.

Preparation, from addon/: gradlew -PfullPackRuntime=true -PcityRuntime=true
-PtransportRuntime=true prepareWorkshopRestartRun prepareWorkshopRestartEnvironment

This driver never runs Gradle, edits a production world, reconstructs a fixture
on resume, or converts partial evidence into full qualification.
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

from verify_workshop_restart import (CUTS, ROOT, bounded, digest, require, verify_manifest,
                                     verify_pair, verify_run, verify_xml)

SOURCE_PATHS = ("addon/src", "addon/build.gradle", "addon/gradle.properties", "addon/dependencies.lock.json", "tools", "tests",
                ".github/workflows", "pack.lock.json", "manifest.json", "overrides")


def committed_source(expected: str | None) -> tuple[str, str]:
    source = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    if expected is None:
        return source, "working_tree_diagnostic"
    require(source == expected and len(expected) == 40, "Requested exact source is not the current checkout")
    changed = subprocess.run(["git", "diff", "--quiet", "HEAD", "--", *SOURCE_PATHS], cwd=ROOT)
    untracked = subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard", "--", *SOURCE_PATHS],
                                        cwd=ROOT, text=True)
    require(changed.returncode == 0 and not untracked.strip(), "Hosted qualification requires clean committed source and acceptance inputs")
    return source, "exact_committed"


def atomic_json(path: Path, value: dict) -> None:
    temporary = path.with_name(path.name + ".tmp")
    with temporary.open("w", encoding="utf-8", newline="\n") as destination:
        json.dump(value, destination, indent=2)
        destination.write("\n"); destination.flush(); os.fsync(destination.fileno())
    temporary.replace(path)


def local_file(root: Path, relative: str) -> Path:
    path = (root / relative).resolve()
    require(path.is_relative_to(root.resolve()) and path.is_file() and not (root / relative).is_symlink(),
            "Evidence must remain in its original disposable native world: " + relative)
    return path


def record_native_files(case: Path, expected: dict, snapshot: str | None = None) -> dict[str, str]:
    world = case / "native-world"
    result = {}
    for relative, checksum in expected.items():
        path = local_file(world, relative)
        actual = digest(path)
        if snapshot is not None:
            require(actual == checksum, "Actual native file changed before recovery: " + relative)
            target = case / snapshot / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            # Exact original bytes, not a new serializer or reconstruction.
            shutil.copyfile(path, target)
            require(digest(target) == actual, "Could not retain original native checkpoint bytes")
        result[relative] = actual
    return result


def launch(java: Path, vm: Path, program: Path, launch_config: dict, classpath_file: Path,
           case: Path, run: str, cut: str, stage: str, timeout: int, heap: int) -> dict:
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=4", "-XX:MaxDirectMemorySize=256m",
               "@" + str(classpath_file), "@" + str(vm), *launch_config["jvm_provider_arguments"],
               # Pause before any native startup callback. The fixture clears
               # this explicit opt-out only after verifying the original owners.
               "-Dhuntersgates.experimentalNativeWorkshops=false",
               "-Dhuntersgates.workshopRestartStage=" + stage,
               "-Dhuntersgates.workshopRestartCut=" + cut, "-Dhuntersgates.workshopRestartRun=" + run,
               launch_config["main_class"], "@" + str(program)]
    environment = os.environ.copy()
    environment["MOD_CLASSES"] = launch_config["mod_classes"]
    began = time.monotonic()
    with (case / (stage + "-console.log")).open("wb") as output:
        process = subprocess.Popen(command, cwd=case, env=environment, stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT)
        timed_out = False
        try:
            result = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            timed_out = True
            process.kill()
            result = process.wait(timeout=30)
    return {stage + "_pid": process.pid, stage + "_exit": result, stage + "_timed_out": timed_out,
            stage + "_wall_seconds": round(time.monotonic() - began, 3)}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", help="Require this clean exact committed source; omit only for a labeled local diagnostic")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--cut", choices=CUTS, action="append", help="Local single-boundary diagnosis; partial runs cannot pass the six-cut gate")
    parser.add_argument("--timeout", type=int, default=240)
    parser.add_argument("--heap-mib", type=int, default=2048)
    parser.add_argument("--output", type=Path, help="Copy complete original reports/checkpoint bytes to this new artifact directory")
    args = parser.parse_args()
    require(60 <= args.timeout <= 600 and 1024 <= args.heap_mib <= 4096, "Bounded per-process deadline and heap required")
    cuts = list(args.cut or CUTS)
    require(len(cuts) == len(set(cuts)), "A cut may not be repeated or substituted for another")
    source, source_mode = committed_source(args.source)
    prepared = ROOT / "addon/build/workshop-restart"
    manifest_path = prepared / "prepared-source.json"
    manifest = verify_manifest(manifest_path, ROOT)
    prepared_data = json.loads(bounded(manifest_path, 16 * 1024 * 1024))
    launch_config = prepared_data["launch"]
    vm = Path(launch_config["vm_file"])
    program = Path(launch_config["program_file"])
    vm_text = bounded(vm, 8 * 1024 * 1024).decode("utf-8")
    program_text = bounded(program).decode("utf-8")
    require("-Dneoforge.enableGameTest=true" in vm_text and "-Dhuntersgates.workshopRestart=true" in vm_text,
            "Normal-server GameTest ticking and explicit test-only restart opt-in are required")
    require("neoforge.gameTestServer" not in vm_text and "forgeserverdev" in program_text,
            "GameTestServer cannot prove reuse of native level.dat")
    template = prepared / "template"
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh launch template required")
    properties = (template / "server.properties").read_text(encoding="utf-8")
    require("level-name=native-world\n" in properties and "server-ip=127.0.0.1\n" in properties
            and "server-port=0\n" in properties, "Only the isolated local native world is permitted")
    if args.java:
        java = args.java.resolve()
    elif os.environ.get("JAVA_HOME"):
        java = Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    else:
        located = shutil.which("java"); require(located is not None, "Java 21 executable is unavailable")
        java = Path(located)
    require(java.is_file(), "Java executable is missing")
    run_root = prepared / "runs" / str(uuid.uuid4())
    run_root.mkdir(parents=True, exist_ok=False)
    shutil.copyfile(manifest_path, run_root / "prepared-source.json")
    shutil.copyfile(vm, run_root / "launch-vm-args.txt")
    shutil.copyfile(program, run_root / "launch-program-args.txt")
    # Java argument files avoid Windows command-line limits. Quote the exact
    # Gradle run classpath, rather than discovering jars or inventing mod roots.
    classpath = os.pathsep.join(launch_config["classpath"])
    require("\n" not in classpath and "\r" not in classpath, "Invalid newline in Gradle classpath")
    classpath_file = run_root / "launch-classpath-args.txt"
    classpath_file.write_text('-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8", newline='\n')
    host = {"schema": 1, "status": "running", "source": source, "source_mode": source_mode,
            "prepared_manifest_sha256": manifest["sha256"], "selected_cuts": cuts,
            "started": datetime.now(timezone.utc).isoformat(), "cases": [], "java": str(java),
            "scope": "Actual native normal-server process recovery; controlled initial paid input fixture"}
    report_path = run_root / "host-result.json"
    atomic_json(report_path, host)
    failure: BaseException | None = None
    try:
        for cut in cuts:
            # Recheck exact source/classes before every pair. No old process,
            # stale classes or changed donor JAR may enter a later boundary.
            verify_manifest(manifest_path, ROOT)
            require(digest(manifest_path) == host["prepared_manifest_sha256"], "Prepared source changed during the matrix")
            case = run_root / cut
            shutil.copytree(template, case, symlinks=False)
            run = str(uuid.uuid4())
            (case / "workshop-restart-run.marker").write_text(run + "\n", encoding="ascii")
            row = {"cut": cut, "run": run}; host["cases"].append(row)
            print(f"{cut}: launching original native fixture and abrupt barrier", flush=True)
            row.update(launch(java, vm, program, launch_config, classpath_file, case, run, cut, "fault", args.timeout, args.heap_mib))
            atomic_json(report_path, host)
            require(row["fault_exit"] == 73 and not row["fault_timed_out"], "Native fault did not reach its exact barrier: " + cut)
            fault = json.loads(bounded(case / "fault-result.json"))
            require(fault.get("status") == "interrupted_at_verified_barrier" and fault.get("run") == run, "Wrong native fault receipt")
            require(digest(case / "fault.nbt") == fault.get("fault_nbt_sha256"), "Fault custody receipt changed")
            row["before_resume_owner_sha256"] = record_native_files(case, fault["fault_owner_sha256"], "interrupted-native-files")
            # No preparation task or setup function is called again. The same
            # directory, level.dat, regions, entities, playerdata and owners remain.
            print(f"{cut}: reopening the same saved native world in a new JVM", flush=True)
            row.update(launch(java, vm, program, launch_config, classpath_file, case, run, cut, "resume", args.timeout, args.heap_mib))
            atomic_json(report_path, host)
            require(row["resume_exit"] == 0 and not row["resume_timed_out"], "Native resume did not complete: " + cut)
            resume = json.loads(bounded(case / "resume-result.json"))
            row["after_resume_owner_sha256"] = record_native_files(case, fault["fault_owner_sha256"])
            row["xml_sha256"] = verify_xml(case / "gametest-results.xml")
            row["verified"] = verify_pair(fault, resume, row, "Windows" if os.name == "nt" else "Linux")
            require(digest(case / "result.nbt") == resume.get("result_nbt_sha256"), "Final original custody receipt changed")
            row["status"] = "passed"
            atomic_json(report_path, host)
            print(f"{cut}: {resume['outcome']}; original files, custody and replay guard verified", flush=True)
        host["status"] = "passed" if tuple(cuts) == CUTS else "diagnostic_partial"
        host["finished"] = datetime.now(timezone.utc).isoformat()
        atomic_json(report_path, host)
        if host["status"] == "passed":
            verified = verify_run(report_path, args.source, "Windows" if os.name == "nt" else "Linux")
            atomic_json(run_root / "qualification.json", verified)
    except BaseException as error:
        failure = error; host["status"] = "failed"; host["failure"] = str(error)
        host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report_path, host)
    finally:
        # Retain source, logs, XML, native custody observations and exact original
        # interrupted owner/region bytes. Live worlds remain in their own build
        # directory for diagnosis; no unrelated checkout or cache is removed.
        if args.output:
            target = args.output.resolve()
            require(not target.exists(), "Artifact output must be a new directory; prior evidence is never overwritten")
            target.mkdir(parents=True)
            for item in run_root.iterdir():
                if item.is_file(): shutil.copyfile(item, target / item.name)
                elif item.name in CUTS:
                    destination = target / item.name; destination.mkdir()
                    for original in item.iterdir():
                        if original.is_file() and (original.name.endswith((".json", ".nbt", ".xml", ".log", ".marker"))):
                            shutil.copyfile(original, destination / original.name)
                        elif original.name == "interrupted-native-files": shutil.copytree(original, destination / original.name)
        print("Native restart report: " + str(report_path), flush=True)
    if failure is not None:
        raise failure


if __name__ == "__main__":
    main()
