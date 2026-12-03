"""Validate and compare two city-disabled normal-world diagnostic captures.

Exit zero means the two native capture reports satisfy this diagnostic protocol.
It does not mean their blocks match, and never accepts or replaces the city audit.
"""
from collections import defaultdict
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath, PureWindowsPath
import re
import sys

from city_terrain_evidence import digest, integer, mapping, require
from verify_city_smoke import _read_file, _unique_object, _invalid_constant
from verify_city_terrain_audit import HASH_SCOPE, validate_feature_pipeline

ROOT = Path(__file__).resolve().parents[1]
SCOPE = "City-disabled normal dedicated-world control; completed means evidence captured, not cross-world equality"
HEIGHT_SCOPE = "98 manifest chunk centers, paired native OCEAN_FLOOR_WG/WORLD_SURFACE_WG first-free heights; no chunk requests"
COLD_LIMIT = "FULL chunk-load events and spawn distance; dependency FEATURES stages are not separately instrumented"
GENERATOR = "net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator"
BLOCK = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")
TARGET_KEYS = {"city_id", "chunk_x", "chunk_z"}
MANIFEST = ([{"city_id": 5, "chunk_x": x, "chunk_z": z} for z in range(-165, -158) for x in range(-1, 6)]
            + [{"city_id": 7, "chunk_x": x, "chunk_z": z} for z in range(-10, -3) for x in range(-172, -165)])


def _key(target):
    return f"{target['chunk_x']},{target['chunk_z']}"


def _targets(value, expected, name):
    require(type(value) is list and len(value) == 98, name + " must contain exactly 98 targets.")
    for item in value:
        require(type(item) is dict and set(item) == TARGET_KEYS
                and all(type(item[key]) is int for key in TARGET_KEYS), name + " has malformed target coordinates.")
    require(value == expected, name + " does not match the exact seed 3 manifest/order.")


def base_height_fingerprint(samples):
    canonical = "manifest-center-base-heights-v1\n" + "".join(
        f"{sample['x']}:{sample['z']}:{sample['ocean_floor_height']}:{sample['surface_height']}\n" for sample in samples)
    return hashlib.sha256(canonical.encode("utf-8")).hexdigest()


def _base_heights(value):
    result = mapping(value, "Native base-height diagnostics")
    require(set(result) == {"scope", "sha256", "samples", "sampled_coordinates", "base_height_calls", "elapsed_nanos"},
            "Native base-height diagnostic fields changed.")
    require(result["scope"] == HEIGHT_SCOPE, "Native base-height scope changed.")
    integer(result["sampled_coordinates"], 98, 98, "Base-height coordinate count")
    integer(result["base_height_calls"], 196, 196, "Native base-height call count")
    integer(result["elapsed_nanos"], 0, (1 << 63) - 1, "Base-height diagnostic elapsed time")
    samples = result["samples"]
    require(type(samples) is list and len(samples) == 98, "Base-height diagnostics lack the complete manifest centers.")
    for target, sample in zip(MANIFEST, samples):
        require(type(sample) is dict and set(sample) == {"x", "z", "ocean_floor_height", "surface_height"},
                "Malformed native height sample.")
        require(type(sample["x"]) is int and sample["x"] == target["chunk_x"] * 16 + 8
                and type(sample["z"]) is int and sample["z"] == target["chunk_z"] * 16 + 8,
                "Native height sample is not the canonical manifest center.")
        floor = integer(sample["ocean_floor_height"], -64, 320, "Native first-free ocean-floor height")
        integer(sample["surface_height"], floor, 320, "Native first-free surface height")
    digest(result["sha256"], "Native height fingerprint")
    require(result["sha256"] == base_height_fingerprint(samples), "Native height fingerprint does not match its actual recorded samples.")
    return result


def _runtime(value):
    require(type(value) is list and 5 <= len(value) <= 512, "Missing bounded native runtime identities.")
    result = {}
    for mod in value:
        require(type(mod) is dict and set(mod) == {"id", "version"}
                and type(mod["id"]) is str and re.fullmatch(r"[a-z][a-z0-9_]{0,127}", mod["id"])
                and type(mod["version"]) is str and 0 < len(mod["version"]) <= 256,
                "Malformed native runtime identity.")
        require(mod["id"] not in result, "Duplicate native runtime identity.")
        result[mod["id"]] = mod["version"]
    require(list(result) == sorted(result), "Native runtime identities must retain the fixture's canonical order.")
    require(result.get("minecraft") == "1.21.1" and result.get("neoforge") == "21.1.259"
            and result.get("lostcities") == "1.21-8.4.8" and "huntersgates" in result and "huntersgates_test" in result,
            "Control does not identify the pinned normal-server runtime.")
    return result


def validate_report(value, direction, expected_source):
    report = mapping(value, "Dedicated control report")
    require(type(expected_source) is str and bool(expected_source.strip()) and expected_source != "not_provided",
            "An explicit expected source identity is required.")
    integer(report.get("schema"), 1, 1, "Control report schema")
    require(report.get("status") == "completed" and report.get("errors") == []
            and report.get("phase") == "awaiting_normal_server_stop", "Control did not finish and stop successfully.")
    require(report.get("scope") == SCOPE and report.get("source_identity") == expected_source
            and report.get("direction") == direction, "Control source, direction, or diagnostic scope changed.")
    integer(report.get("seed"), 3, 3, "Requested control seed")
    integer(report.get("actual_level_seed"), 3, 3, "Actual normal-world seed")
    require(report.get("minecraft") == "1.21.1" and report.get("dimension") == "minecraft:overworld"
            and report.get("generator_class") == GENERATOR and report.get("hash_scope") == HASH_SCOPE,
            "Control is not the specified normal Overworld/full-height block-ID capture.")
    integer(report.get("min_y"), -64, -64, "Normal-world minimum build height")
    integer(report.get("max_y"), 319, 319, "Normal-world maximum build height")
    require(report.get("native_profile") == "" and report.get("city_disabled_verified") is True
            and report.get("native_city_information_requested") is False, "Control did not keep physical city generation disabled.")
    world_path = report.get("world_path")
    # This is a recorded path, never a local filesystem lookup. Evidence from
    # Linux CI must remain verifiable on Windows and conversely. Host Path
    # treats an absolute POSIX save as drive-relative on Windows.
    paths = (PurePosixPath(world_path), PureWindowsPath(world_path)) if type(world_path) is str else ()
    require(type(world_path) is str and len(world_path) <= 4096 and "\0" not in world_path
            and any(path.is_absolute() and path.name == "city-order-control-" + direction for path in paths),
            "Control did not use the expected disposable save path.")
    _runtime(report.get("runtime_mods"))
    lifecycle = mapping(report.get("lifecycle"), "Normal server lifecycle")
    for flag in ("fresh_at_level_load", "fresh_path_sentinel_created", "ordinary_server_started", "server_stopped", "level_data_saved"):
        require(lifecycle.get(flag) is True, "Missing genuine fresh/save/stop lifecycle checkpoint: " + flag)
    integer(lifecycle.get("saved_region_files"), 1, 4096, "Saved normal-world region files")
    cold = mapping(report.get("cold_check"), "Cold normal-world target check")
    require(cold.get("verified") is True and cold.get("no_players") is True and cold.get("limit") == COLD_LIMIT,
            "Control cold/no-player proof is missing or changes its scope.")
    for name in ("full_targets_before_requests", "full_load_events_before_requests"):
        integer(cold.get(name), 0, 0, "Cold check " + name)
    integer(cold.get("required_distance_chunks"), 64, 64, "Required spawn distance")
    integer(cold.get("minimum_spawn_distance_chunks"), 64, 4_000_000, "Actual spawn distance")
    for name in ("explicit_full_requests", "completed_full_requests", "scanned_chunks", "peak_retained_tickets"):
        integer(report.get(name), 98, 98, "Exact control budget " + name)
    for name in ("retained_tickets", "repeated_full_loads"):
        integer(report.get(name), 0, 0, "Final control cleanup " + name)
    _targets(report.get("manifest"), MANIFEST, "Manifest")
    _targets(report.get("request_order"), MANIFEST if direction == "forward" else list(reversed(MANIFEST)), "FULL request order")
    _targets(report.get("scan_order"), MANIFEST, "Canonical getChunkNow scan order")
    targets = {_key(target): target for target in MANIFEST}
    observations = report.get("full_load_observations")
    require(type(observations) is list and len(observations) == 98, "Incomplete actual FULL load observations.")
    observed, site_order = set(), []
    for index, observation in enumerate(observations, 1):
        require(type(observation) is dict and set(observation) == {"chunk_x", "chunk_z", "sequence", "new_chunk"}
                and type(observation["chunk_x"]) is int and type(observation["chunk_z"]) is int,
                "Malformed actual FULL load observation.")
        integer(observation["sequence"], index, index, "Actual FULL load sequence")
        key = _key(observation)
        require(key in targets and key not in observed and observation["new_chunk"] is True,
                "FULL observations contain an old, repeated, or unexpected target.")
        observed.add(key)
        site = targets[key]["city_id"]
        if site not in site_order:
            site_order.append(site)
    require(site_order == ([5, 7] if direction == "forward" else [7, 5]), "Actual regional FULL order did not reverse.")
    chunks = mapping(report.get("chunks"), "Complete generated chunk snapshots")
    require(set(chunks) == set(targets), "Chunk snapshots do not cover the exact 98 targets.")
    hashes = set()
    for key, target in targets.items():
        chunk = mapping(chunks[key], "Actual generated chunk " + key)
        require(set(chunk) == {"chunk_x", "chunk_z", "min_y", "max_y", "sha256", "block_counts"}
                and type(chunk["chunk_x"]) is int and chunk["chunk_x"] == target["chunk_x"]
                and type(chunk["chunk_z"]) is int and chunk["chunk_z"] == target["chunk_z"], "Chunk identity or schema changed.")
        integer(chunk["min_y"], -64, -64, "Chunk minimum build height")
        integer(chunk["max_y"], 319, 319, "Chunk maximum build height")
        digest(chunk["sha256"], "Full-height block hash")
        require(chunk["sha256"] not in hashes, "Distinct coordinate-prefixed chunks reused one block hash.")
        hashes.add(chunk["sha256"])
        counts = mapping(chunk["block_counts"], "Full-height registry-ID counts")
        require(0 < len(counts) <= 4096, "Missing actual block counts.")
        for block, count in counts.items():
            require(type(block) is str and len(block) <= 256 and BLOCK.fullmatch(block) is not None, "Invalid block registry ID.")
            integer(count, 1, 98_304, "Actual block count")
        require(sum(counts.values()) == 98_304, "Block counts do not cover every block in the full build height.")
    _base_heights(report.get("base_height_samples"))
    pipeline = validate_feature_pipeline(report.get("feature_pipeline"))
    digest(report.get("feature_pipeline_sha256_at_finish"), "Feature pipeline finish fingerprint")
    require(report["feature_pipeline_sha256_at_finish"] == pipeline["sha256"], "Feature inputs changed during the native control.")
    return report


def compare(forward, reverse, expected_source):
    forward = validate_report(forward, "forward", expected_source)
    reverse = validate_report(reverse, "reverse", expected_source)
    require(forward["runtime_mods"] == reverse["runtime_mods"], "The two controls used different native mod runtimes.")
    require(forward["world_path"] != reverse["world_path"], "The controls reused one save path.")
    hash_differences, count_differences, chunk_deltas = [], [], {}
    block_differences = defaultdict(lambda: {"changed_chunks": 0, "net_reverse_minus_forward": 0, "sum_absolute_chunk_delta": 0})
    for target in MANIFEST:
        key = _key(target)
        first, second = forward["chunks"][key], reverse["chunks"][key]
        require(first["sha256"] != second["sha256"] or first["block_counts"] == second["block_counts"],
                "Identical full-height hashes claim incompatible block counts at " + key)
        if first["sha256"] != second["sha256"]:
            hash_differences.append(key)
        if first["block_counts"] != second["block_counts"]:
            count_differences.append(key)
            differences = {}
            for block in sorted(set(first["block_counts"]) | set(second["block_counts"])):
                delta = second["block_counts"].get(block, 0) - first["block_counts"].get(block, 0)
                if delta:
                    differences[block] = delta
                    entry = block_differences[block]
                    entry["changed_chunks"] += 1
                    entry["net_reverse_minus_forward"] += delta
                    entry["sum_absolute_chunk_delta"] += abs(delta)
            chunk_deltas[key] = differences
    same_heights = forward["base_height_samples"]["samples"] == reverse["base_height_samples"]["samples"]
    same_pipeline = forward["feature_pipeline"] == reverse["feature_pipeline"]
    return {"schema": 1, "status": "diagnostic_completed", "source_identity": expected_source, "seed": 3,
            "city_audit_acceptance": False,
            "scope": "City-disabled normal-world control only; does not pass or replace the strict city-world audit.",
            "captures_validated": True, "normal_worlds_distinct": True, "same_runtime": True,
            "matched_manifest_chunks": 98, "explicit_full_requests": 196, "hash_scope": HASH_SCOPE,
            "request_order_reversed": True, "base_height_samples_equal": same_heights,
            "base_height_fingerprints": {name: report["base_height_samples"]["sha256"] for name, report in (("forward", forward), ("reverse", reverse))},
            "feature_pipeline_equal": same_pipeline,
            "feature_pipeline_fingerprints": {name: report["feature_pipeline"]["sha256"] for name, report in (("forward", forward), ("reverse", reverse))},
            "base_height_and_feature_inputs_equal": same_heights and same_pipeline,
            "all_block_hashes_equal": not hash_differences, "all_block_counts_equal": not count_differences,
            "differing_hash_chunks": hash_differences, "differing_count_chunks": count_differences,
            "hash_mismatches_with_equal_counts": [key for key in hash_differences if key not in count_differences],
            "different_block_ids": sorted(block_differences), "block_differences": dict(sorted(block_differences.items())),
            "chunk_count_deltas_reverse_minus_forward": chunk_deltas}


def read_report(path):
    return json.loads(_read_file(Path(path), 2, 4_000_000), object_pairs_hook=_unique_object, parse_constant=_invalid_constant)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for direction in ("forward", "reverse"):
        parser.add_argument("--" + direction, type=Path,
                            default=ROOT / "addon/build" / ("city-order-control-" + direction) / "city-order-control-evidence/result.json")
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    try:
        result = compare(read_report(args.forward), read_report(args.reverse), args.expected_source)
        exit_code = 0
    except (OSError, ValueError, TypeError, KeyError) as error:
        result = {"schema": 1, "status": "invalid_diagnostic", "city_audit_acceptance": False, "error": str(error)}
        exit_code = 1
    encoded = json.dumps(result, indent=2, sort_keys=True) + "\n"
    if args.output is not None:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(encoded, encoding="utf-8")
    if args.output is not None and exit_code == 0:
        print(json.dumps({"status": result["status"], "source_identity": args.expected_source,
                          "city_audit_acceptance": False,
                          "differing_hash_chunks": len(result["differing_hash_chunks"]),
                          "differing_count_chunks": len(result["differing_count_chunks"]),
                          "different_block_ids": len(result["different_block_ids"]),
                          "base_height_samples_equal": result["base_height_samples_equal"],
                          "feature_pipeline_equal": result["feature_pipeline_equal"],
                          "output": str(args.output)}, sort_keys=True))
    else:
        print(encoded, end="", file=sys.stdout if exit_code == 0 else sys.stderr)
    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
