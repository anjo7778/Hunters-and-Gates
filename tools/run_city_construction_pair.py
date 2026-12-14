"""Run matched fresh native construction benchmarks, then reopen the original saved world.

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
import stat
from collections import deque
from concurrent.futures import ThreadPoolExecutor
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


# Limit Python snapshot metadata and per-profile independent copies. Never evict
# a user's files or trim a scientific control to fit a smaller run.
MAX_CACHE_ENTRIES = 262144
MAX_CACHE_BYTES = 8 * 1024**3


def manifest_hash(value):
    encoded = json.dumps(value, sort_keys=True, separators=(",", ":"), allow_nan=False)
    return hashlib.sha256(encoded.encode("ascii")).hexdigest()


def cache_binding(source, native_sha, plan, files):
    """Only a cache from this exact experiment can populate its paired fresh world."""
    preset = ROOT / "addon/src/cityConstructionTest/resources/data/huntersgates/worldgen/world_preset/city_full_native_trial.json"
    lock = ROOT / "addon/modern-city-dependencies.lock.json"
    dependency, = (entry for entry in json.loads(lock.read_bytes())["mods"] if entry["modId"] == "tellus")
    installed = ROOT / "addon/.runtime-libs" / dependency["filename"]
    if not re.fullmatch(r"Tellus-neoforge-[0-9.\-]+\.jar", dependency["filename"]) or digest(installed) != dependency["sha256"]:
        raise ValueError("Tellus does not match the approved dependency")
    delegate = json.loads(preset.read_bytes())["dimensions"]["minecraft:overworld"]["generator"]["terrain_delegate"]
    settings = delegate["settings"]
    if delegate["type"] != "tellus:earth" or settings["world_scale"] != 30 or delegate["biome_source"]["settings"] != settings:
        raise ValueError("Inconsistent native terrain and biome settings")
    # The seed is also checked in the effective server properties on every launch.
    inputs = dict(source=source, cityworld=native_sha, plan=plan, projection="mercator",
                  scale=settings["world_scale"], seed=9, preset_sha256=digest(preset), lock_sha256=digest(lock),
                  tellus=dependency["sha256"], tellus_version=dependency["version"],
                  catalogue_sha256=digest(ROOT/"addon/src/main/resources/data/huntersgates/geography/natural-earth-50m.json"),
                  dataset_sha256=manifest_hash(files))
    return dict(inputs=inputs, identity=manifest_hash(inputs), files=len(files),
                bytes=sum(item["bytes"] for item in files.values()))


def verify_cache_inputs(cache, binding, source, native_sha, plan):
    snapshot = cache_snapshot(cache)
    if not snapshot or cache_binding(source, native_sha, plan, snapshot) != binding:
        raise ValueError("Cached dataset or generation settings changed after the cold run")
    return snapshot


def effective_benchmark_world(properties):
    keys = {"level-seed": "9", "level-type": "huntersgates:city_full_native_trial"}
    seen = {}
    for line in properties.read_text(encoding="utf-8").splitlines():
        key, sep, value = line.partition("=")
        if sep and key.strip() in keys:
            if key.strip() in seen:
                raise ValueError("Ambiguous server generation input")
            seen[key.strip()] = value.strip().replace("\\:", ":")
    if seen != keys:
        raise ValueError("Unexpected native benchmark world type or seed")


def cache_snapshot(cache):
    """Hash each original file, using cached directory-entry attributes instead of repeated path stats."""
    cache=Path(cache)
    if any(parent.is_symlink() or (hasattr(parent,"is_junction") and parent.is_junction()) for parent in (cache,*cache.parents)):
        raise ValueError("Benchmark cannot use a shared/junction dataset cache")
    files={}
    if not cache.exists():return files
    pending_directories=[cache];pending_hashes=deque()
    total_entries=total_bytes=0
    def hashed(item,size):
        return item.relative_to(cache).as_posix(),{"bytes":size,"sha256":digest(item)}
    def finish_one():
        key,value=pending_hashes.popleft().result();files[key]=value
    with ThreadPoolExecutor(max_workers=4,thread_name_prefix="city-cache-verify") as workers:
        while pending_directories:
            directory=pending_directories.pop()
            children=[]
            with os.scandir(directory) as entries:
                for item in entries:
                    total_entries+=1
                    if total_entries>MAX_CACHE_ENTRIES or len(Path(item.path).relative_to(cache).parts)>32:
                        raise ValueError("Dataset cache exceeds the benchmark inventory limit")
                    children.append(item)
            for entry in children:
                observed=entry.stat(follow_symlinks=False)
                if stat.S_ISLNK(observed.st_mode) or getattr(observed,"st_file_attributes",0)&getattr(stat,"FILE_ATTRIBUTE_REPARSE_POINT",0):
                    raise ValueError("Dataset cache contains a redirected path")
                item=Path(entry.path)
                if stat.S_ISDIR(observed.st_mode):pending_directories.append(item)
                elif stat.S_ISREG(observed.st_mode):
                    total_bytes+=observed.st_size
                    if total_bytes>MAX_CACHE_BYTES:
                        raise ValueError("Dataset cache exceeds the independent copy budget")
                    pending_hashes.append(workers.submit(hashed,item,observed.st_size))
                    if len(pending_hashes)>=16:finish_one()
                else:raise ValueError("Dataset cache contains a nonregular entry")
        while pending_hashes:finish_one()
    return {key:files[key] for key in sorted(files)}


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
    started = time.monotonic()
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
    return time.monotonic() - started


def copy_verified_cache(source, target):
    """Independent byte copies only: never link a mutable native cache into another trial."""
    source=Path(source).absolute();target=Path(target).absolute()
    if source.is_relative_to(target) or target.is_relative_to(source):
        raise ValueError("Dataset copy must use independent sibling roots")
    if any(parent.is_symlink() or (hasattr(parent,"is_junction") and parent.is_junction()) for parent in (target,*target.parents)):
        raise ValueError("Dataset destination contains a redirected path")
    before=cache_snapshot(source)
    if not before or target.exists():
        raise ValueError("Need an actual original cache and a new independent destination")
    if shutil.disk_usage(target.anchor).free < sum(item["bytes"] for item in before.values())+2*1024**3:
        raise RuntimeError("Dataset copy not started: insufficient disk headroom")
    target.mkdir(parents=True)
    parents=sorted({Path(relative).parent for relative in before},key=lambda path:(len(path.parts),path.as_posix()))
    for relative in parents:(target/relative).mkdir(parents=True,exist_ok=True)
    # Exact independent copies remain byte/hash-verified below. Bound both active I/O and queued work.
    pending=deque()
    with ThreadPoolExecutor(max_workers=4,thread_name_prefix="city-cache-copy") as workers:
        for relative in before:
            pending.append(workers.submit(shutil.copy2,source/relative,target/relative))
            if len(pending)>=16:pending.popleft().result()
        while pending:pending.popleft().result()
    copied=cache_snapshot(target)
    if before!=copied or before!=cache_snapshot(source):
        raise ValueError("Native geographic cache changed during independent verified copying")
    return copied


def matched_results(cold, warm):
    """Compare two *fresh* physical worlds, not fresh construction with a cheaper saved-world reopen."""
    for result in (cold,warm):
        startup_observation(result)
        if result.get("mode")!="fresh" or result.get("traffic_mode") or result.get("traffic_corners"):
            raise ValueError("Matched startup requires identical fresh construction profiles")
    for field in ("source","native_version","checks","provider_configuration_hash"):
        if not cold.get(field) or cold[field]!=warm.get(field):
            raise ValueError("Cold/warm physical output or effective input mismatch: "+field)
    if not re.fullmatch(r"[0-9a-f]{64}",cold["provider_configuration_hash"]):
        raise ValueError("Missing actual native settings/geometry binding")


def available_memory():
    if os.name=="nt":
        import ctypes
        class Status(ctypes.Structure):
            _fields_=[("length",ctypes.c_ulong),("load",ctypes.c_ulong)]+[(name,ctypes.c_ulonglong) for name in
                ("total_physical","available_physical","total_page","available_page","total_virtual","available_virtual","reserved")]
        status=Status();status.length=ctypes.sizeof(status)
        if not ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(status)):
            raise OSError("Cannot observe actual available physical memory")
        return status.available_physical
    fields=Path("/proc/meminfo").read_text(encoding="ascii").splitlines()
    return int(next(line.split()[1] for line in fields if line.startswith("MemAvailable:")))*1024


PLANS = {"national": (1, 5), "control": (8, 32)}


def startup_phases(path, source, mode, *, require_complete=True):
    """Read only the bounded phase markers. Overlapping worker CPU/query times are not wall time."""
    rows = []
    if mode not in ("cold", "warm", "reopen"):
        raise ValueError("Unknown startup mode")
    expected = "before_level_load"
    marker = "HG_GEO_PROFILE "
    with path.open(encoding="utf-8", errors="replace") as stream:
        for line in stream:
            if marker not in line:
                continue
            if len(line) > 16384 or len(rows) >= 48:
                raise ValueError("Excessive startup profiling output")
            row = json.loads(line.partition(marker)[2])
            if (row.get("source") != source or row.get("mode") != ("reopen" if mode == "reopen" else "fresh")
                    or type(row.get("sequence")) is not int or row["sequence"] != len(rows)+1
                    or row.get("phase") != expected or row.get("phase_limit_reached", False) is not False
                    or not re.fullmatch(r"[a-z_]{1,48}", row.get("next", ""))
                    or expected in ("server_started", "stopped_before_start")):
                raise ValueError("Wrong source, mode or sequence in native timing log")
            fields = ("wall_ns", "heap_used_bytes", "queries", "query_failures", "query_sum_ns",
                      "query_peak_ns", "repeat_xz", "unclassified_xz", "known_xz_cumulative",
                      "city_cache_hits", "city_cache_misses", "road_cache_hits", "road_cache_misses",
                      "PAIRED_COLUMN", "BRIDGE_HEIGHT", "WATER_COLUMN")
            if (any(type(row.get(k)) is not int or row[k] < 0 for k in fields)
                    or type(row.get("process_cpu_ns")) is not int or row["process_cpu_ns"] < -1
                    or row["query_failures"] > row["queries"]
                    or row["query_peak_ns"] > row["query_sum_ns"]
                    or row["queries"] != row["PAIRED_COLUMN"] + row["BRIDGE_HEIGHT"] + row["WATER_COLUMN"]):
                raise ValueError("Invalid native timing or terrain query counters")
            rows.append(row)
            expected = row["next"]
    names = [r["phase"] for r in rows]
    # Reopening published owners must not be counted as a second fresh survey.
    required = ("restore_sites",) if mode == "reopen" else ("country_generation", "city_admission", "road_network", "infrastructure_setup")
    observed = tuple(name for name in names if name in required)
    if require_complete and (expected != "server_started" or observed != required
                             or (mode == "reopen" and ("country_generation" in names or "city_admission" in names))
                             or (mode != "reopen" and "restore_sites" in names)):
        raise ValueError("Missing complete mode-specific native startup phases")
    return rows


def io_observation(result, phases):
    """Use only complete native recordings. I/O calls can overlap on multiple threads."""
    io = result.get("geographic_io")
    if (not isinstance(io, dict) or io.get("complete") is not True
            or type(io.get("unrecorded_ticks")) is not int or io["unrecorded_ticks"] != 0):
        raise ValueError("Missing or incomplete geographic I/O trace")
    expected = [phase["phase"] for phase in phases]+["physical_construction"]
    rows = io.get("phases")
    if "faults" in io or "recorded_boundaries" in io:
        if (io.get("faults") != [] or type(io.get("recorded_boundaries")) is not int
                or io["recorded_boundaries"] != len(expected)):
            raise ValueError("Recorder faults or lost startup boundaries")
    if not isinstance(rows, list) or len(rows) != len(expected):
        raise ValueError("I/O boundaries differ from the recorded startup")
    keys = {"dataset_reads","dataset_writes","dataset_read_bytes","dataset_write_bytes",
            "dataset_read_sum_ns","dataset_write_sum_ns","tellus_requests_started",
            "tellus_requests_finished","tellus_reported_bytes"}
    for i, (row, name) in enumerate(zip(rows, expected), 1):
        if (not isinstance(row, dict) or type(row.get("sequence")) is not int or row["sequence"] != i
                or row.get("phase") != name or not isinstance(row.get("io"), dict)
                or set(row["io"]) != keys or any(type(n) is not int or n < 0 for n in row["io"].values())):
            raise ValueError("Invalid dataset counters or phase order")
        for op in ("read", "write"):
            if not row["io"][f"dataset_{op}s"] and (row["io"][f"dataset_{op}_bytes"] or row["io"][f"dataset_{op}_sum_ns"]):
                raise ValueError("Dataset work without observed operations")
    ticks = io.get("server_tick_pre_to_probe_post_ns")
    if (not isinstance(ticks, list) or not 1 <= len(ticks) <= 32768
            or any(type(t) is not int or t <= 0 for t in ticks)):
        raise ValueError("Missing actual construction tick observations")
    timing = sorted(ticks)
    return {"io_scope": "JFR dataset file events including EOF, Tellus reporter callbacks only",
            "phases": rows, "tick_scope": "construction server tick pre to probe post, excluding sleep",
            "count": len(ticks), "p50_ns": timing[(len(ticks)-1)//2],
            "p95_ns": timing[(95*len(ticks)-1)//100], "peak_ns": timing[-1]}


def measured_geography(result, plan):
    """Count plans separately from admitted terrain and physical construction."""
    countries, sites = PLANS[plan]
    if result.get("schema") != 4 or result.get("geographic_candidate") is not True:
        raise ValueError("Expected the actual hybrid construction profile")
    checks = {record["name"]: record for record in result["checks"]}
    active = checks["existing_owners_and_final_native_grades_active"]
    geography = checks["validated_offline_geographic_country_and_city_footprints"]
    if (len(geography["countries"]) != countries or active["city_sites"] != sites
            or geography["world_scale"] != 30 or geography["projection"] != "mercator"):
        raise ValueError("Country plan, scale or projection differs from the requested benchmark")
    return {"countries": countries, "planned_sites": sites, "terrain_admitted": active["admitted"],
            "world_scale": geography["world_scale"], "projection": geography["projection"]}


def run(source, jar, expected_sha, run_name, output, plan="national"):
    if plan not in PLANS:
        raise ValueError("Unknown geographic benchmark plan")
    if not re.fullmatch(r"[0-9a-f]{40}", source) or not re.fullmatch(r"[a-z0-9][a-z0-9-]{0,54}", run_name):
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
    bases={mode:ROOT/"addon/build"/("city-provider-native-"+run_name+"-"+mode) for mode in ("cold","warm")}
    if any(base.exists() for base in bases.values()):
        raise ValueError("Require fresh native directories; never replace a previous world/cache")
    output.mkdir(parents=True)
    receipt = {"schema": 2, "status": "running", "source": source,
               "country_plan": plan, "native_jar_sha256": expected_sha, "run": run_name, "modes": [],
               "scope": "Matched fresh physical construction worlds: empty dataset cache versus independent verified copy; then actual cold-world new-process save/reopen",
               "os_cache_flushed": False, "fixture_limits_changed": False}
    env = dict(os.environ, GITHUB_SHA=source, PYTHONUTF8="1")
    common = [str(ROOT / "addon" / ("gradlew.bat" if os.name == "nt" else "gradlew")),
              "--no-daemon", "--no-parallel", "--max-workers=2", "-PcityProviderPreview=true",
              "-PcityConstruction=true", "-PcityConstructionProof=true", "-PcityGeographicCandidate=true",
              "-PcityGeographicPlan=" + plan, "-PcityGeographicProjection=mercator",
              "-PcityTerrainJar=" + str(jar), "-PcityTerrainSha256=" + expected_sha,
              "-PfullPackRuntime=true", "-PtransportRuntime=true"]
    results={}
    try:
        for mode in ("cold","warm","reopen"):
            base=bases["warm" if mode=="warm" else "cold"]
            stage=output/mode;stage.mkdir()
            observation={"mode":mode,"status":"failed"};receipt["modes"].append(observation)
            if mode=="warm":
                verify_cache_inputs(bases["cold"]/"tellus/cache", receipt["frozen_cache"], source, expected_sha, plan)
                observation["independent_cache_copy"]=copy_verified_cache(bases["cold"]/"tellus/cache",base/"tellus/cache")
            before=(cache_snapshot(base/"tellus/cache") if mode=="cold" else
                    verify_cache_inputs(base/"tellus/cache",receipt["frozen_cache"],source,expected_sha,plan))
            if mode=="cold" and before:
                raise ValueError("Dataset-cold launch already has cache files")
            if mode!="cold" and not before:
                raise ValueError("Warm/reopen launch has no actual native geographic cache")
            preflight={"available_physical_bytes":available_memory(),"available_disk_bytes":shutil.disk_usage(ROOT).free,
                       "required_physical_bytes":int(6.5*1024**3),"required_disk_bytes":2*1024**3}
            observation["preflight"]=preflight
            if preflight["available_physical_bytes"]<preflight["required_physical_bytes"] or preflight["available_disk_bytes"]<preflight["required_disk_bytes"]:
                raise RuntimeError("Native trial not launched: required memory/disk preflight failed")
            command=common+["-PcityPreviewRun="+run_name+("-warm" if mode=="warm" else "-cold")]
            if mode=="reopen":command+=["-PcityConstructionReopen=true"]
            command+=[":runCityProviderNative"]
            observation.update(command=command,cache_before=before)
            started=time.monotonic()
            try:
                observation["process_wall_seconds"]=checked_process(command,stage/"gradle.log",env)
                result_path=base/("city-construction-reopen-result.json" if mode=="reopen" else "city-construction-native-result.json")
                verify=[sys.executable,str(ROOT/"tools/verify_city_construction_native.py"),str(result_path),"--world",str(base/"world"),"--source",source]
                if mode=="reopen":verify+=["--reopen","--original",str(output/"cold/city-construction-native-result.json")]
                with (stage/"independent-verifier.log").open("w",encoding="utf-8") as log:
                    subprocess.run(verify,cwd=ROOT,env=env,stdout=log,stderr=subprocess.STDOUT,check=True)
                result=json.loads(result_path.read_text(encoding="utf-8"));results[mode]=result
                observation["geography"]=measured_geography(result, plan)
                observation["startup"]=startup_observation(result)
                observation["phases"]=startup_phases(base/"logs/latest.log",source,mode)
                observation["io"]=io_observation(result, observation["phases"])
                effective_benchmark_world(base/"server.properties")
                observation["cache_after"]=cache_snapshot(base/"tellus/cache")
                if mode=="cold":
                    receipt["frozen_cache"]=cache_binding(source,expected_sha,plan,observation["cache_after"])
                if mode=="warm":matched_results(results["cold"],result)
                observation["status"]="passed"
            finally:
                observation["stage_wall_seconds"]=time.monotonic()-started
                # Collect bounded diagnostics even if construction fails. Never
                # let missing diagnostics mask the original verifier failure.
                if observation["status"]=="failed":
                    # Preserve separate observed values when an independent gate
                    # rejects a result. This path cannot mark a stage passed.
                    raw = base/("city-construction-reopen-result.json" if mode=="reopen" else "city-construction-native-result.json")
                    if raw.is_file() and raw.stat().st_size <= 8*1024**2:
                        try:
                            data = json.loads(raw.read_text(encoding="utf-8"))
                            if data.get("source")==source and data.get("mode")==("reopen" if mode=="reopen" else "fresh"):
                                observation["unqualified_observation"]=dict(startup=data.get("startup_observation"),
                                    geography=measured_geography(data,plan),io_complete=data.get("geographic_io",{}).get("complete"))
                        except (OSError, ValueError, TypeError, KeyError, AttributeError) as error:
                            observation["diagnostic_error"]=str(error)[:256]
                    try:
                        observation["partial_phases"]=startup_phases(base/"logs/latest.log",source,mode,require_complete=False)
                    except (OSError, ValueError, TypeError, AttributeError) as error:
                        observation["phase_error"]=str(error)[:256]
                    try:
                        observation["cache_after_failure"]=cache_snapshot(base/"tellus/cache")
                    except (OSError, ValueError) as error:
                        observation["cache_error"]=str(error)[:256]
                for item in base.glob("*result.json"):shutil.copy2(item,stage/item.name)
                for item in base.glob("native-geographic-shaping-*-diagnostic.json"):
                    if item.stat().st_size <= 512*1024:shutil.copy2(item,stage/item.name)
                coast = base/"native-geographic-coastal-planning-diagnostic.json"
                if mode != "reopen" and coast.is_file() and coast.stat().st_size <= 2*1024**2:
                    shutil.copy2(coast,stage/coast.name)
                for relative in ("world/level.dat","world/data","logs","crash-reports"):
                    item=base/relative;target=stage/relative
                    if item.is_dir():shutil.copytree(item,target)
                    elif item.is_file():
                        target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(item,target)
        receipt["matched_fresh_results"]=True
        receipt["status"]="passed"
    except BaseException as error:
        receipt["status"]="failed";receipt["error"]=str(error)
        raise
    finally:
        receipt["files"]={p.relative_to(output).as_posix():digest(p) for p in sorted(output.rglob("*")) if p.is_file()}
        (output/"receipt.json").write_text(json.dumps(receipt,indent=2)+"\n",encoding="utf-8")
    return receipt


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--sha256", required=True)
    parser.add_argument("--run", required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--plan", choices=tuple(PLANS), default="national")
    args = parser.parse_args()
    run(args.source, args.jar, args.sha256, args.run, args.output, args.plan)


if __name__ == "__main__":
    main()
