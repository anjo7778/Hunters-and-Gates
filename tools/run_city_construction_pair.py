"""Run original native construction/reopen gates and record dataset-cold/cache-warm startup.

No user world, shared Tellus cache, clock, fixture bound or independent reader is modified.
The benchmark includes real JVM startup; it does not claim a cold OS filesystem cache.
"""
from __future__ import annotations
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[1]


def digest(path):
    value = hashlib.sha256()
    with Path(path).open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(block)
    return value.hexdigest()


def cache_snapshot(cache):
    """Hash original public dataset bytes without copying, changing or priming them."""
    cache = Path(cache)
    if any(parent.is_symlink() or (hasattr(parent, "is_junction") and parent.is_junction())
           for parent in (cache, *cache.parents)):
        raise ValueError("Benchmark cannot use a shared/junction dataset cache")
    files = {}
    if cache.exists():
        for item in sorted(cache.rglob("*")):
            if item.is_symlink() or (hasattr(item, "is_junction") and item.is_junction()):
                raise ValueError("Dataset cache contains a redirected path")
            if item.is_file():
                files[item.relative_to(cache).as_posix()] = {"bytes": item.stat().st_size, "sha256": digest(item)}
    return files


def startup_observation(result):
    observed = result.get("startup_observation", {})
    for field, minimum in (("jvm_uptime_at_server_started_ms", 1),
                           ("level_load_to_server_started_ms", 0),
                           ("loaded_chunks_at_server_started", 0)):
        value = observed.get(field)
        if type(value) is not int or not minimum <= value <= 1_800_000:
            raise ValueError("Missing/invalid actual native startup observation: " + field)
    if observed["level_load_to_server_started_ms"] > observed["jvm_uptime_at_server_started_ms"]:
        raise ValueError("Level-load duration cannot exceed actual JVM uptime")
    if result.get("native_stop_completed") is not True or result.get("status") != "passed":
        raise ValueError("Startup measurements require the full original native gate and shutdown")
    return observed


def checked_process(command, log, env):
    """Bound this owned process tree; retain complete failed stdout, never kill other tests."""
    with log.open("w", encoding="utf-8") as output:
        process = subprocess.Popen(command, cwd=ROOT / "addon", env=env, stdout=output,
                                   stderr=subprocess.STDOUT, start_new_session=os.name != "nt")
        try:
            code = process.wait(timeout=1800)
        except BaseException:
            if process.poll() is None:
                if os.name == "nt":
                    subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"], capture_output=True)
                else:
                    os.killpg(process.pid, signal.SIGKILL)
                process.wait()
            raise
    if code:
        raise RuntimeError("Native Gradle process failed (" + str(code) + "); see " + str(log))


def run(source, jar, expected_sha, run_name, output):
    if not re.fullmatch(r"[0-9a-f]{40}", source) or not re.fullmatch(r"[a-z0-9][a-z0-9-]{0,70}", run_name):
        raise ValueError("Require full source SHA and bounded unique run name")
    actual = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    if actual != source:
        raise ValueError("Requested source is not this checkout")
    if subprocess.check_output(["git", "status", "--porcelain", "--untracked-files=no"], cwd=ROOT, text=True).strip():
        raise ValueError("Freeze tracked source before native acceptance")
    jar = Path(jar).resolve()
    if digest(jar) != expected_sha:
        raise ValueError("Native generator differs from the explicit rebuilt input")
    output = Path(output).resolve()
    if not output.is_relative_to((ROOT / "work").resolve()) or output.exists():
        raise ValueError("Require a fresh evidence directory under work; preserve earlier attempts")
    base = ROOT / "addon/build" / ("city-provider-native-" + run_name)
    if base.exists():
        raise ValueError("Require a fresh native directory; never replace a previous world/cache")
    output.mkdir(parents=True)
    receipt = {"schema": 1, "status": "running", "source": source,
               "native_jar_sha256": expected_sha, "run": run_name, "modes": [],
               "scope": "Dataset-cold fresh construction and cache-warm same-world new-process reopen; not OS-cold or a matched-world speedup comparison",
               "os_cache_flushed": False, "fixture_limits_changed": False}
    env = dict(os.environ, GITHUB_SHA=source, PYTHONUTF8="1")
    common = [str(ROOT / "addon" / ("gradlew.bat" if os.name == "nt" else "gradlew")),
              "--no-daemon", "--no-parallel", "--max-workers=2", "-PcityProviderPreview=true",
              "-PcityConstruction=true", "-PcityConstructionProof=true", "-PcityTerrainJar=" + str(jar),
              "-PcityTerrainSha256=" + expected_sha, "-PfullPackRuntime=true", "-PtransportRuntime=true",
              "-PcityPreviewRun=" + run_name]
    try:
        for reopen in (False, True):
            mode = "reopen" if reopen else "fresh"
            stage = output / mode
            stage.mkdir()
            observation = {"mode": mode, "status": "failed"}
            receipt["modes"].append(observation)
            cache_before = cache_snapshot(base / "tellus/cache")
            if not reopen and cache_before:
                raise ValueError("Dataset-cold launch already has cache files")
            if reopen and not cache_before:
                raise ValueError("Warm launch has no actual native dataset cache")
            command = common + (["-PcityConstructionReopen=true"] if reopen else []) + [":runCityProviderNative"]
            observation.update(command=command, cache_before=cache_before)
            started = time.monotonic()
            try:
                checked_process(command, stage / "gradle.log", env)
                result_path = base / ("city-construction-reopen-result.json" if reopen else "city-construction-native-result.json")
                verify = [sys.executable, str(ROOT / "tools/verify_city_construction_native.py"), str(result_path),
                          "--world", str(base / "world"), "--source", source]
                if reopen:
                    verify += ["--reopen", "--original", str(output / "fresh/city-construction-native-result.json")]
                with (stage / "independent-verifier.log").open("w", encoding="utf-8") as log:
                    subprocess.run(verify, cwd=ROOT, env=env, stdout=log, stderr=subprocess.STDOUT, check=True)
                result = json.loads(result_path.read_text(encoding="utf-8"))
                observation["startup"] = startup_observation(result)
                observation["cache_after"] = cache_snapshot(base / "tellus/cache")
                observation["status"] = "passed"
            finally:
                observation["process_wall_seconds"] = time.monotonic() - started
                for item in base.glob("*result.json"):
                    shutil.copy2(item, stage / item.name)
                for relative in ("world/level.dat", "world/data", "logs", "crash-reports"):
                    item = base / relative
                    target = stage / relative
                    if item.is_dir():
                        shutil.copytree(item, target)
                    elif item.is_file():
                        target.parent.mkdir(parents=True, exist_ok=True)
                        shutil.copy2(item, target)
        receipt["status"] = "passed"
    except BaseException as error:
        receipt["status"] = "failed"
        receipt["error"] = str(error)
        raise
    finally:
        receipt["files"] = {p.relative_to(output).as_posix(): digest(p) for p in sorted(output.rglob("*")) if p.is_file()}
        (output / "receipt.json").write_text(json.dumps(receipt, indent=2) + "\n", encoding="utf-8")
    return receipt


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--sha256", required=True)
    parser.add_argument("--run", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    run(args.source, args.jar, args.sha256, args.run, args.output)


if __name__ == "__main__":
    main()
