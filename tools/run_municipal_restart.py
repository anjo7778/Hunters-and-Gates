"""Run three ordinary 20-TPS dedicated JVMs on one finite municipal utility world.

Prepare compile/launch inputs with prepareMunicipalRestartEnvironment using the
pinned Society component profile. Each normal stopped world is reopened directly;
no fixture constructor, resource hydration or clock advancement runs after load.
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
from verify_municipal_restart import (ROOT, STAGES, OBSERVER_PROPERTIES, bounded, digest,
                                   require, verify_chain, verify_manifest, verify_run)


def launch(java: Path, vm: Path, program: Path, config: dict, classpath: Path,
           case: Path, run: str, stage: str, timeout: int, heap: int) -> dict:
    command = [str(java), f"-Xmx{heap}m", "-Xms256m", "-XX:ActiveProcessorCount=4", "-XX:MaxDirectMemorySize=256m",
               "@" + str(classpath), "@" + str(vm), *config["jvm_provider_arguments"], *OBSERVER_PROPERTIES,
               "-Dhuntersgates.municipalRestartStage=" + stage, "-Dhuntersgates.municipalRestartRun=" + run,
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


def retain_checkpoint(case: Path, stage: str, expected: dict) -> dict:
    world = case / "native-world"; result = {}
    require(stage in STAGES[:2] and type(expected) is dict and 5 <= len(expected) <= 1024, "Bounded native checkpoint owner set required")
    for relative, checksum in expected.items():
        source = world / relative
        require(type(relative) is str and not Path(relative).is_absolute() and ".." not in Path(relative).parts
                and source.resolve().is_relative_to(world.resolve()) and digest(source) == checksum,
                "Actual native file changed before reopen: " + str(relative))
        target = case / (stage + "-native-files") / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        require(not target.exists(), "A retained stopped native file cannot be replaced")
        shutil.copyfile(source, target)
        require(digest(target) == checksum, "Failed to preserve exact native stopped bytes")
        result[relative] = checksum
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, help="Exact clean committed source throughout all three native JVMs")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--burning-timeout", type=int, default=300)
    parser.add_argument("--exhausted-timeout", type=int, default=300)
    parser.add_argument("--reopen-timeout", type=int, default=300)
    parser.add_argument("--heap-mib", type=int, default=2048)
    parser.add_argument("--runs-root", type=Path, default=ROOT / "addon/build/municipal-restart/runs",
                        help="Absolute directory for fresh UUID runs; native preparation and source verification remain unchanged")
    args = parser.parse_args()
    require(180 <= args.burning_timeout <= 600 and 180 <= args.exhausted_timeout <= 600
            and 180 <= args.reopen_timeout <= 600 and 1024 <= args.heap_mib <= 4096,
            "Bounded process deadlines must retain the ordinary native clock and finite native fuel and water allowance")
    source = committed_source(args.source)
    prepared = ROOT / "addon/build/municipal-restart"; manifest_path = prepared / "prepared-source.json"
    manifest = verify_manifest(manifest_path, ROOT); data = json.loads(bounded(manifest_path, 16 * 1024 * 1024)); config = data["launch"]
    vm = Path(config["vm_file"]); program = Path(config["program_file"])
    vm_text = bounded(vm).decode(); program_text = bounded(program).decode()
    require("-Dneoforge.enableGameTest=true" in vm_text and "-Dhuntersgates.municipalRestart=true" in vm_text
            and "neoforge.gameTestServer" not in vm_text and "forgeserverdev" in program_text,
            "Only the unchanged canonical ordinary dedicated preparation may be reused")
    template = prepared / "template"
    require(template.is_dir() and not template.is_symlink() and not (template / "native-world").exists(), "Fresh launch template required")
    properties = bounded(template / "server.properties").decode()
    require(all(line + "\n" in properties for line in ("server-ip=127.0.0.1", "server-port=0", "level-name=native-world", "level-seed=707")),
            "Only an isolated local disposable world may run")
    java = args.java.resolve() if args.java else Path(os.environ["JAVA_HOME"]) / "bin/java" if os.environ.get("JAVA_HOME") else Path(shutil.which("java") or "")
    require(java.is_file(), "Java 21 executable is missing")
    require(args.runs_root.is_absolute(), "Native runs root must be absolute")
    root = args.runs_root.resolve() / str(uuid.uuid4()); root.mkdir(parents=True, exist_ok=False)
    shutil.copyfile(manifest_path, root / "prepared-source.json"); shutil.copyfile(vm, root / "launch-vm-args.txt"); shutil.copyfile(program, root / "launch-program-args.txt")
    classpath = os.pathsep.join(config["classpath"])
    require("\n" not in classpath and "\r" not in classpath, "Invalid native classpath newline")
    cp = root / "launch-classpath-args.txt"
    cp.write_text('-cp\n"' + classpath.replace('\\', '\\\\').replace('"', '\\"') + '"\n', encoding="utf-8")
    case = root / "native-case"; shutil.copytree(template, case, symlinks=False)
    run = str(uuid.uuid4()); (case / "municipal-restart-run.marker").write_text(run + "\n", encoding="ascii")
    host = {"schema": 1, "status": "running", "run": run, "source": source, "source_mode": "exact_committed",
            "prepared_manifest_sha256": manifest["sha256"], "observer_properties": OBSERVER_PROPERTIES,
            "started": datetime.now(timezone.utc).isoformat(), "java": str(java), "native_stage_tick_budget": 2000,
            "scope": "Authored v5 utility plant; finite native furnace, vessels, filters and saved municipal owners across three ordinary JVMs"}
    report = root / "host-result.json"; atomic_json(report, host)
    receipts = []; deadlines = (args.burning_timeout, args.exhausted_timeout, args.reopen_timeout)
    try:
        for index, (stage, timeout) in enumerate(zip(STAGES, deadlines)):
            require(committed_source(args.source) == source, "Exact committed source changed between native phases")
            verify_manifest(manifest_path, ROOT)
            require(digest(manifest_path) == host["prepared_manifest_sha256"], "Prepared native source/classes changed")
            print(stage + ": " + ("waiting on actual native partial burn, finite water treatment and saved custody" if index == 0
                                  else "reopening the same stopped native world; no fixture or gameplay hydration"), flush=True)
            host.update(launch(java, vm, program, config, cp, case, run, stage, timeout, args.heap_mib)); atomic_json(report, host)
            require(host[stage + "_exit"] == 0 and host[stage + "_timed_out"] is False, "Native phase failed before normal saved stop: " + stage)
            receipt = json.loads(bounded(case / (stage + "-result.json")))
            require(receipt.get("stage") == stage and receipt.get("run") == run and receipt.get("native_stop_returned") is True
                    and receipt.get("status") == ("passed" if index == 2 else stage + "_saved"), "Missing complete native stop receipt")
            require(digest(case / (stage + ".nbt")) == receipt.get("witness_sha256"), "Native checkpoint witness changed")
            receipts.append(receipt)
            if index < 2:
                host["before_" + STAGES[index + 1] + "_owner_sha256"] = retain_checkpoint(case, stage, receipt["owner_sha256"]); atomic_json(report, host)
        host["verified"] = verify_chain(*receipts, host)
        require(committed_source(args.source) == source, "Source changed during native recovery"); verify_manifest(manifest_path, ROOT)
        require(digest(manifest_path) == host["prepared_manifest_sha256"], "Prepared manifest changed during native recovery")
        host["status"] = "passed"; host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report, host)
        atomic_json(root / "qualification.json", verify_run(report, args.source))
    except BaseException as error:
        host["status"] = "failed"; host["failure"] = str(error); host["finished"] = datetime.now(timezone.utc).isoformat(); atomic_json(report, host)
        raise
    finally:
        print("Original three-process native world, saved owners, witnesses and logs retained: " + str(report), flush=True)


if __name__ == "__main__": main()
