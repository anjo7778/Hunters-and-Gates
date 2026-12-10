"""Prepare and verify a disposable two-process CityWorld road component proof.

The original generated world and evidence are retained. This is separate from
paid transport, provider-independent gameplay and rendered release acceptance.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import subprocess
import uuid

ROOT = Path(__file__).resolve().parents[1]
SHA = re.compile(r"[a-f0-9]{40}")
DIGEST = re.compile(r"[a-f0-9]{64}")
COMMON = {"cold_query_no_chunk_load", "live_pavement_and_headroom_denial",
          "exact_surface_change_denial", "wrong_provider_denied",
          "native_markings_allowed_sidewalks_denied", "native_shifted_road_elevation"}
REQUIRED = {
    "fresh": COMMON | {"admitted_cityworld_overworld", "native_route_discovered",
                       "native_vehicle_continuous_motion"},
    "reopen": COMMON | {"same_saved_binding", "distinct_process_reopened",
                        "exact_saved_route_restored"},
}


def digest(path: Path) -> str:
    if not path.is_file() or path.is_symlink():
        raise ValueError(f"Missing or linked evidence/input: {path}")
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def read(path: Path) -> dict:
    if not path.is_file() or path.is_symlink() or path.stat().st_size > 4 * 1024 * 1024:
        raise ValueError(f"Missing, linked or unbounded evidence: {path}")
    value = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(value, dict):
        raise ValueError(f"Evidence must be an object: {path}")
    return value


def git(*args: str) -> str:
    return subprocess.check_output(["git", "-C", str(ROOT), *args], text=True).strip()


def source_manifest(source: str) -> dict:
    if not SHA.fullmatch(source) or git("rev-parse", "HEAD") != source:
        raise ValueError("GITHUB_SHA must be the exact current full checkout commit")
    if git("status", "--porcelain", "--untracked-files=normal"):
        raise ValueError("Native acceptance requires a clean committed source tree")
    compiled = {}
    for kind in ("classes/java", "resources"):
        for name in ("main", "cityProvider-metadata", "cityRoadTest"):
            directory = ROOT / "addon/build" / kind / name
            files = sorted(p for p in directory.rglob("*") if p.is_file()) if directory.is_dir() else []
            if not files:
                raise ValueError(f"Missing actual compiled source-set output: {directory}")
            for path in files:
                compiled[path.relative_to(ROOT).as_posix()] = digest(path)
    pins = read(ROOT / "addon/modern-city-dependencies.lock.json")["mods"]
    runtime = {}
    for pin in pins:
        path = ROOT / "addon/.runtime-libs" / pin["filename"]
        actual = digest(path)
        if actual != pin["sha256"] or path.stat().st_size != pin["size"]:
            raise ValueError(f"Changed original native runtime: {pin['filename']}")
        runtime[pin["filename"]] = actual
    return {"schema": 1, "source_commit": source, "source_tree": git("rev-parse", "HEAD^{tree}"),
            "runtime_profile": "full-pack-cityworld-roads-automobility", "compiled_sha256": compiled,
            "provider_sha256": runtime}


def prepare(directory: Path, source: str, phase: str) -> None:
    root = (ROOT / "addon/build").resolve()
    resolved = directory.resolve()
    if not resolved.is_relative_to(root) or not re.fullmatch(r"city-road-native(?:-[a-z0-9_-]{1,48})?", resolved.name):
        raise ValueError("Native proof must use its isolated addon/build/city-road-native directory")
    if any(p.is_symlink() for p in [directory, *directory.parents] if p != root.parent):
        raise ValueError("Native proof cannot follow linked directories")
    manifest = source_manifest(source)
    if phase == "fresh":
        if any((directory / name).exists() for name in ("world", "city-road-native.marker", "city-road-source.json",
                                                        "city-road-fresh.json", "city-road-reopen.json")):
            raise ValueError("Preserve the previous native world/evidence and choose a new cityPreviewRun")
        directory.mkdir(parents=True, exist_ok=True)
        run_id = str(uuid.uuid4())
        manifest["run_id"] = run_id
        (directory / "city-road-native.marker").write_text(run_id + "\n", encoding="utf-8")
        (directory / "city-road-source.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
        # Preserve the original pinned full-pack configuration in this new fixture.
        for name, expected in read(ROOT / "pack.lock.json")["overrides"].items():
            relative = Path(name)
            if not name.startswith("overrides/") or ".." in relative.parts or digest(ROOT / name) != expected:
                raise ValueError(f"Invalid original pack override: {name}")
            target = directory / relative.relative_to("overrides")
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes((ROOT / name).read_bytes())
        (directory / "eula.txt").write_text("eula=true\n", encoding="utf-8")
        (directory / "server.properties").write_text(
            "server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nenable-query=false\nenable-rcon=false\n"
            "level-seed=9\nlevel-type=huntersgates_city_road_test:native_roads\n"
            "view-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n", encoding="utf-8")
    else:
        saved = read(directory / "city-road-source.json")
        manifest["run_id"] = saved["run_id"]
        if manifest != saved:
            raise ValueError("The actual source, compiled classes or runtime changed between native processes")
        fresh, stopped = read(directory / "city-road-fresh.json"), read(directory / "city-road-fresh-stopped.json")
        if any(value.get("status") != "passed" or value.get("source") != source or value.get("run_id") != saved["run_id"]
               for value in (fresh, stopped)):
            raise ValueError("Reopen requires this exact fresh process to pass and save/stop normally")
        if (directory / "city-road-reopen.json").exists() or (directory / "city-road-reopen-stopped.json").exists():
            raise ValueError("Preserve the original reopen evidence; it cannot be replaced by a rerun")
        if not (directory / "world/level.dat").is_file():
            raise ValueError("The native process did not save an actual world")


def finite(value) -> bool:
    return type(value) in (int, float) and math.isfinite(value)


def validate(manifest: dict, fresh: dict, fresh_stop: dict, reopen: dict, reopen_stop: dict, source: str) -> list[str]:
    errors = []
    if not SHA.fullmatch(source):
        errors.append("Expected source must be a full commit")
    if (manifest.get("schema") != 1 or manifest.get("source_commit") != source
            or manifest.get("runtime_profile") != "full-pack-cityworld-roads-automobility"
            or not SHA.fullmatch(str(manifest.get("source_tree", "")))):
        errors.append("Wrong native source manifest")
    for field in ("compiled_sha256", "provider_sha256"):
        inventory = manifest.get(field)
        if not isinstance(inventory, dict) or not inventory or any(not DIGEST.fullmatch(str(v)) for v in inventory.values()):
            errors.append(f"Missing exact native input inventory: {field}")
    try:
        uuid.UUID(manifest["run_id"])
    except (ValueError, KeyError, TypeError, AttributeError):
        errors.append("Invalid disposable world identity")
    for phase, record, stop in (("fresh", fresh, fresh_stop), ("reopen", reopen, reopen_stop)):
        for label, value in (("run", record), ("stop", stop)):
            if (value.get("schema") != 1 or value.get("status") != "passed" or "error" in value
                    or value.get("phase") != phase or value.get("source") != source or value.get("run_id") != manifest.get("run_id")):
                errors.append(f"{phase} {label} did not pass for the exact source/world")
        for field in ("process_id", "session"):
            if record.get(field) != stop.get(field):
                errors.append(f"{phase} stop belongs to another process: {field}")
        if type(record.get("process_id")) is not int or record["process_id"] <= 0:
            errors.append(f"{phase} has no native process identity")
        try:
            uuid.UUID(record["session"])
        except (ValueError, KeyError, TypeError, AttributeError):
            errors.append(f"{phase} has no native session identity")
        checks = record.get("checks", [])
        if (not isinstance(checks, list) or any(not isinstance(c, str) for c in checks)
                or len(checks) != len(REQUIRED[phase]) or set(checks) != REQUIRED[phase]):
            errors.append(f"{phase} lacks the complete unchanged native checks")
        for field in ("binding_file_sha256", "level_file_sha256"):
            if not DIGEST.fullmatch(str(stop.get(field, ""))):
                errors.append(f"{phase} did not retain its actual saved checkpoint: {field}")
    if fresh.get("process_id") == reopen.get("process_id") or fresh.get("session") == reopen.get("session"):
        errors.append("Reopen must use a distinct native process and session")
    binding = fresh.get("binding", {})
    if not isinstance(binding, dict):
        binding = {}
    if (binding != reopen.get("binding") or binding.get("provider") != "huntersgates:cityworld"
            or binding.get("dimension") != "minecraft:overworld" or binding.get("seed") != 9
            or not DIGEST.fullmatch(str(binding.get("configuration", "")))):
        errors.append("The actual saved Overworld provider identity changed or is absent")
    if fresh_stop.get("binding_file_sha256") != reopen_stop.get("binding_file_sha256"):
        errors.append("Saved provider checkpoint bytes changed across native restart")
    controls = fresh.get("surface_controls", {})
    if not isinstance(controls, dict):
        controls = {}
    if controls != reopen.get("surface_controls"):
        errors.append("Original generated marking/sidewalk observations changed across native restart")
    denied = {"NO_PAVEMENT", "UNSUPPORTED", "OBSTRUCTED"}
    for field, block in (("marking", "minecraft:quartz_block"), ("sidewalk", "minecraft:stone_slab")):
        observed = controls.get(field, {})
        if not isinstance(observed, dict):
            observed = {}
        position = observed.get("position", [])
        valid_position = isinstance(position, list) and len(position) == 3 and all(type(value) is int for value in position)
        if observed.get("block") != block or not valid_position:
            errors.append(f"Missing original generated material control: {field}")
        if field == "marking":
            if (observed.get("bound_reason") != "CLEAR" or observed.get("unbound_reason") not in denied
                    or type(observed.get("surface16")) is not int
                    or not valid_position
                    or observed.get("surface16") != (position[1] + 1) * 16):
                errors.append("Original native marking was not physically allowed only under its provider")
        elif observed.get("bound_reason") not in denied:
            errors.append("Original native sidewalk was not denied as road pavement")
    chunks = fresh.get("loaded_chunks", [])
    if (not isinstance(chunks, list) or not 1 <= len(chunks) <= 49 or chunks != reopen.get("loaded_chunks")
            or any(not isinstance(c, list) or len(c) != 2 or any(type(n) is not int for n in c) for c in chunks)):
        errors.append("The native fixture chunk bound or identity changed")
    elevation = fresh.get("native_elevation", {})
    if not isinstance(elevation, dict):
        elevation = {}
    if elevation != reopen.get("native_elevation"):
        errors.append("Original native base, site shift, provider hint or physical surface changed across restart")
    level_fields = ("native_base_level", "native_context_level", "site_level", "provider_street_level")
    valid_levels = all(type(elevation.get(field)) is int and -64 <= elevation[field] <= 319 for field in level_fields)
    if (not valid_levels or type(elevation.get("native_shift")) is not int or elevation["native_shift"] == 0
            or elevation["site_level"] - elevation["native_context_level"] != elevation["native_shift"]
            or elevation["native_base_level"] + elevation["native_shift"] != elevation["provider_street_level"]):
        errors.append("Provider road hint lacks the actual nonzero native terrain-site translation")
    position = elevation.get("position", [])
    site_center = elevation.get("site_center", [])
    valid_position = isinstance(position, list) and len(position) == 3 and all(type(value) is int for value in position)
    valid_site = (isinstance(site_center, list) and len(site_center) == 2
                  and all(type(value) is int for value in site_center)
                  and type(elevation.get("site_reach")) is int and elevation["site_reach"] >= 0)
    if (not valid_position or not valid_site or not isinstance(chunks, list)
            or [position[0] // 16, position[2] // 16] not in chunks
            or ((position[0] // 16 * 16 + 8 - site_center[0]) ** 2
                + (position[2] // 16 * 16 + 8 - site_center[1]) ** 2 > (elevation["site_reach"] + 12) ** 2)):
        errors.append("Native elevation lacks its original loaded road column and influencing cached site")
    if (elevation.get("block") != "roads:asphalt" or elevation.get("bound_reason") != "CLEAR"
            or type(elevation.get("layers")) is not int or not 1 <= elevation["layers"] <= 16
            or type(elevation.get("surface16")) is not int or not -1024 <= elevation["surface16"] <= 5120
            or not valid_position or not valid_levels
            or abs(position[1] - elevation["provider_street_level"]) > 4
            or elevation["surface16"] != position[1] * 16 + elevation["layers"]):
        errors.append("Native elevation lacks an independently measured original physical road surface")
    route = fresh.get("route", {})
    if not isinstance(route, dict):
        route = {}
    if route != reopen.get("route"):
        errors.append("Exact original path references and measured heights did not survive native restart")
    distance = route.get("distance", 0)
    if type(distance) is not int or not 48 <= distance <= 512:
        errors.append("Native route distance is outside its physical proof bound")
        distance = 0
    if not re.fullmatch(r"native-[a-f0-9]{64}", str(route.get("fingerprint", ""))) or not DIGEST.fullmatch(str(route.get("provider", ""))):
        errors.append("Native path lacks its exact provider/surface identity")
    refs = route.get("references", [])
    samples = route.get("samples", [])
    if not isinstance(refs, list) or not 5 <= len(refs) <= 512 or any(not isinstance(v, str) or len(v) > 160 for v in refs):
        errors.append("Missing bounded original route references")
    if (not isinstance(samples, list) or len(samples) != 15
            or any(not isinstance(s, dict) or any(not finite(s.get(k)) for k in ("x", "y", "z", "distance", "lane")) for s in samples)):
        errors.append("Missing complete measured native lane samples")
    movement = fresh.get("movement", {})
    if not isinstance(movement, dict):
        movement = {}
    if (type(movement.get("ticks")) is not int or not 0 < movement["ticks"] < 1750
            or not finite(movement.get("travelled")) or movement["travelled"] < distance - 14
            or not finite(movement.get("progress")) or movement["progress"] < distance - 12
            or not finite(movement.get("maximum_step")) or not 0 <= movement["maximum_step"] < 2
            or not finite(movement.get("final_speed")) or abs(movement["final_speed"]) >= .02
            or type(movement.get("parked_ticks")) is not int or movement["parked_ticks"] < 20):
        errors.append("Actual continuous native wheel traversal and braking did not complete")
    try:
        uuid.UUID(movement["vehicle_uuid"])
    except (ValueError, KeyError, TypeError, AttributeError):
        errors.append("No original native vehicle identity")
    return errors


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--prepare", choices=("fresh", "reopen"))
    args = parser.parse_args()
    if args.prepare:
        prepare(args.directory, args.expected_source, args.prepare)
        print(f"Prepared isolated native street {args.prepare} process for {args.expected_source}")
        return
    manifest = read(args.directory / "city-road-source.json")
    reports = [read(args.directory / f"city-road-{name}.json")
               for name in ("fresh", "fresh-stopped", "reopen", "reopen-stopped")]
    errors = validate(manifest, *reports, args.expected_source)
    result = {"schema": 1, "status": "blocked" if errors else "passed", "source": args.expected_source,
              "run_id": manifest.get("run_id"), "errors": errors,
              "scope": "native provider-bound road component; paid service and rendered acceptance remain separate"}
    print(json.dumps(result, indent=2))
    if errors:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
