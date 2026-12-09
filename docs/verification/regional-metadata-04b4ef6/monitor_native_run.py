"""Run an unchanged original Gradle native profile while retaining resource observations.

This local diagnostic wrapper changes no native heap, source, gate or deadline.
It retains the 512MiB Gradle daemon launch cap used by the preceding native
attempts, overriding the repository's 2GiB Gradle default. It records memory
observations, not a cause for a later signal exit.
"""
import argparse
import datetime
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import threading
import time


def utc():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()


def memory_sample():
    started = time.monotonic()
    result = {"utc": utc(), "processes": [], "cgroup_memory": {}}
    for entry in Path("/proc/meminfo").read_text().splitlines():
        if entry.startswith(("MemTotal:", "MemAvailable:", "SwapTotal:", "SwapFree:")):
            key, value = entry.split(":", 1)
            result[key] = value.strip()
    # Each exec activity has its own process namespace. Include all visible
    # Java processes, including a Gradle daemon that reparents itself. Never
    # retain command lines, environment, credentials or arbitrary file data.
    for directory in Path("/proc").iterdir():
        if not directory.name.isdigit():
            continue
        try:
            if directory.joinpath("comm").read_text().strip() != "java":
                continue
            fields = dict(line.split(":", 1) for line in directory.joinpath("status").read_text().splitlines() if ":" in line)
            command = directory.joinpath("cmdline").read_bytes()
            role = "gradle-daemon" if b"org.gradle.launcher.daemon.bootstrap.GradleDaemon" in command else "gradle-client" if b"org.gradle.launcher.GradleMain" in command else "native-devlaunch" if b"net.neoforged.devlaunch.Main" in command else "gradle-worker" if b"GradleWorkerMain" in command else "other-java"
            result["processes"].append({"pid": int(directory.name), "role": role,
                    **{key: fields.get(key, "").strip() for key in ("PPid", "NSpid", "VmRSS", "VmHWM", "VmSize", "Threads")}})
        except (OSError, ValueError):
            pass  # Original process may have exited between proc reads.
    for name in ("memory.max", "memory.current", "memory.peak", "memory.events"):
        path = Path("/sys/fs/cgroup") / name
        try:
            result["cgroup_memory"][name] = path.read_text()
        except OSError:
            result["cgroup_memory"][name] = None
    result["sampling_millis"] = (time.monotonic() - started) * 1000
    return result


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True, type=Path)
    parser.add_argument("--source", required=True)
    parser.add_argument("--run", required=True)
    parser.add_argument("--task", required=True)
    parser.add_argument("--evidence", required=True, type=Path)
    parser.add_argument("--metadata-only", action="store_true",
                        help="Explicit diagnostic stop after original regional metadata discovery; never native acceptance")
    args = parser.parse_args()
    repo = args.repo.resolve()
    source = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=repo, text=True).strip()
    if source != args.source or subprocess.check_output(["git", "status", "--porcelain"], cwd=repo, text=True).strip():
        raise SystemExit("Native diagnostic requires the exact clean source")
    runtime = Path(__file__).resolve().parent
    args.evidence.parent.mkdir(parents=True, exist_ok=True)
    log = Path(str(args.evidence) + ".log")
    samples = Path(str(args.evidence) + "-memory.jsonl")
    manifest = Path(str(args.evidence) + "-launch.json")
    if any(path.exists() for path in (log, samples, manifest)):
        raise SystemExit("Preserve previous native diagnostic evidence")
    command = ["python3", str(runtime / "run_regional_gradle.py"), "-I", str(runtime / "declared-artifacts.init.gradle"),
               "-Dorg.gradle.jvmargs=-Xmx512m", "-PcityPreviewRun=" + args.run, args.task]
    if args.metadata_only:
        if args.task not in ("runCityRegionalFoodNative", ":runCityRegionalFoodNative"):
            raise SystemExit("Metadata-only diagnostics require the original fresh regional task")
        command.insert(-1, "-PcityRegionalMetadataOnly=true")
    environment = os.environ.copy()
    environment["GITHUB_SHA"] = source
    record = {"source": source, "clean": True, "cwd": str(repo / "addon"), "command": command,
              "run": args.run, "started_utc": utc(), "log": str(log), "memory_samples": str(samples),
              "resource_policy": "Original native profile heap and deadlines unchanged; Gradle daemon capped at512MiB (repository default2GiB), matching the preceding native launch commands; one-second resource observations",
              "sampler_pid": os.getpid(), "pid_namespace": os.readlink("/proc/self/ns/pid"),
              "measurement_limits": "PIDs and /proc memory are those visible in the launch tool namespace. RSS can include shared pages. One-second observations and VmHWM can miss the final interval before a kill. MemAvailable is not a process limit; no signal cause is inferred.",
              "launch_input_sha256": {path.name: hashlib.sha256(path.read_bytes()).hexdigest() for path in
                    (Path(__file__), runtime / "run_regional_gradle.py", runtime / "declared-artifacts.init.gradle")}}
    if args.metadata_only:
        record.update(metadata_only=True, acceptance_qualified=False,
                      diagnostic_scope="Original bounded metadata discovery only; launcher exit zero is only process completion")
    stopped = threading.Event()
    started = time.monotonic()
    with log.open("x") as output, samples.open("x") as observations:
        initial = memory_sample()
        baseline_pids = {row["pid"] for row in initial["processes"]}
        initial["stage"] = "before_launch"
        observations.write(json.dumps(initial) + "\n")
        observations.flush()
        process = subprocess.Popen(command, cwd=repo / "addon", env=environment, stdout=output, stderr=subprocess.STDOUT)
        record["launcher_pid"] = process.pid
        manifest.write_text(json.dumps(record, indent=2) + "\n")

        def sample():
            while not stopped.wait(1):
                try:
                    snapshot = memory_sample()
                    snapshot["stage"] = "launcher_running"
                    for row in snapshot["processes"]:
                        # Gradle daemonization can reparent a process before
                        # the first sample. Never invent missing ancestry.
                        row["present_before_launch"] = row["pid"] in baseline_pids
                        row["direct_launcher_child"] = row["PPid"] == str(process.pid)
                        row["ancestry_scope"] = "visible Java process; PPid/NSpid retained, daemon reparenting possible"
                except Exception as failure:
                    snapshot = {"utc": utc(), "sampling_failure": repr(failure)}
                observations.write(json.dumps(snapshot) + "\n")
                observations.flush()

        monitor = threading.Thread(target=sample, daemon=True)
        monitor.start()
        print("Started original native profile at " + source, flush=True)
        result = process.wait()
        stopped.set()
        monitor.join()
        final = memory_sample()
        final["stage"] = "after_launcher_exit"
        observations.write(json.dumps(final) + "\n")
    record.update(exit_code=result, elapsed_seconds=time.monotonic()-started, finished_utc=utc())
    record["termination"] = {"launcher_returncode": result,
            "launcher_signal_number": -result if result < 0 else None,
            "native_exit_values_reported_by_gradle": sorted({int(value) for value in
                    re.findall(r"Process 'command '[^'\n]*java'' finished with non-zero exit value (\d+)", log.read_text(errors="replace"))}),
            "scope": "Native exit values are attributed to the original Gradle log, not obtained by waiting on its grandchildren; 137 alone is not an OOM finding."}
    manifest.write_text(json.dumps(record, indent=2) + "\n")
    print("Original native launcher exit " + str(result), flush=True)
    return result


if __name__ == "__main__":
    raise SystemExit(main())
