"""Compare actual full-height modern construction from two independent fresh saves.

Every target chunk, explicit request, frozen plan and decoded creation capture is
required. The legacy city-only audit and native-noise calibration cannot satisfy
this gate. Differences are retained and cause a failure, never a waived pass.
"""
from __future__ import annotations
import argparse
import json
import os
from pathlib import Path
import re

from verify_city_smoke import _capture, _invalid_constant, _read_file, _unique_object, digest, integer, mapping, require
from verify_modern_smoke import identities

ROOT = Path(__file__).resolve().parents[1]
HASH_SCOPE = "all block registry IDs in complete build-height 16x16 chunks, ordered y/z/x; mutable state properties excluded"
FEATURE_POLICY = "canonical_native_modern_features_v1"
LIGHT_POLICY = "native_uninitialized_features_light_v1"
TERRAIN_POLICY = "original_native_carvers_v1"


def coordinates(value, label):
    require(type(value) is list and 96 <= len(value) <= 384, label + " is missing or unbounded.")
    result = []
    for pair in value:
        require(type(pair) is list and len(pair) == 2 and all(type(v) is int and -2048 <= v <= 2048 for v in pair), "Invalid modern target coordinate.")
        result.append(tuple(pair))
    require(len(set(result)) == len(result), "Modern targets are duplicated.")
    return result


def validate(report, source, seed, direction):
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source) is not None, "Exact expected source commit is required.")
    require(report.get("schema") == 1 and report.get("status") == "passed" and report.get("error") is None
            and report.get("source_commit") == source, "Modern order run is incomplete, failed or from another source.")
    require(report.get("screen") == "net.minecraft.client.gui.screens.TitleScreen" and report.get("current_step") == "startup", "Order fixture did not complete normal shutdown.")
    checks = report.get("checks")
    require(type(checks) is list and len(checks) <= 200 and all(type(v) is str for v in checks), "Modern order checks are unbounded.")
    for key in ("verify cold modern generation targets", "finish actual modern construction order evidence",
                "generation-order server stopped normally", "verify generation-order saved world and released plans", "creation screenshot captured"):
        require(checks.count(key) == 1, "Required modern order lifecycle check is missing or duplicated: " + key)
    world = mapping(report.get("world"), "Modern order world")
    require(world.get("seed") == seed and world.get("countries") == 2 and world.get("country_size") == 1024
            and world.get("regional_sites_per_country") == 1 and world.get("rail_omissions") == [], "Order fixture world or native geometry differs from its declared scope.")
    frozen = identities(world.get("identities"), "World identities")
    order = mapping(report.get("generation_order"), "Actual modern generation order")
    require(order.get("schema") == 1 and order.get("direction") == direction and order.get("seed") == seed, "Generation order direction/seed is inconsistent.")
    require(order.get("fresh_at_level_load") is True and order.get("cold_verified") is True and order.get("server_stopped") is True,
            "Modern order lacks a cold, fresh, independently closed world.")
    require(type(order.get("world_folder")) is str and order["world_folder"].endswith(f"-order-{seed}-{direction}"), "Unexpected independent modern save identity.")
    require(identities(order.get("identities"), "Order identities") == frozen, "Frozen physical plans changed during generation.")
    for key in ("minimum_spawn_distance_chunks", "minimum_player_distance_chunks"):
        integer(order.get(key), 16, 4096, key)
    manifest = coordinates(order.get("manifest"), "Modern manifest")
    require(manifest == sorted(manifest), "The canonical cold manifest is not sorted.")
    requests = coordinates(order.get("request_order"), "Actual FULL requests")
    require(requests == (manifest if direction == "forward" else list(reversed(manifest))), "Actual generation did not follow the declared opposite request order.")
    require(order.get("explicit_full_requests") == len(manifest) and order.get("retained_tickets") == 0, "Modern exploration repeated targets or leaked retention tickets.")
    require(order.get("native_release_settled") is True,
            "Modern target ticket release did not settle through ordinary native ticks.")
    unloaded = order.get("native_unloaded_manifest")
    retained = order.get("native_retained_manifest")
    require(type(unloaded) is list and type(retained) is list
            and len(unloaded) + len(retained) == len(manifest),
            "Native unloaded/retained target coverage is incomplete.")
    def position(value, label):
        require(type(value) is list and len(value) == 2
                and all(type(v) is int and -4096 <= v <= 4096 for v in value), label + " is invalid.")
        return tuple(value)
    unloaded_positions = [position(p, "Native unloaded target") for p in unloaded]
    retained_positions = []
    # Pinned 1.21.1: FULL level 33 plus its original dependency radius 11.
    integer(order.get("native_max_loaded_ticket_level"), 44, 44, "Pinned native ticket propagation policy")
    for item in retained:
        item = mapping(item, "Original native retained target")
        target = position(item.get("chunk"), "Native retained target")
        origin = position(item.get("ticket_source"), "Original native ticket source")
        owner = item.get("ticket_type")
        require(type(owner) is str and re.fullmatch(r"[A-Za-z0-9_:./-]{1,160}", owner) is not None
                and owner not in {"huntersgates_modern_order", "unknown"},
                "Fixture retention or its expiring native request cannot count as another native owner.")
        level = integer(item.get("ticket_level"), 0, 44, "Original native ticket level")
        require(level + max(abs(target[0] - origin[0]), abs(target[1] - origin[1])) <= 44,
                "Native ticket does not cover the claimed retained target.")
        retained_positions.append(target)
    require(len(set(unloaded_positions + retained_positions)) == len(manifest)
            and set(unloaded_positions + retained_positions) == set(manifest),
            "Native release coverage contains a missing, duplicated or foreign target.")
    pending = order.get("native_unknown_request_manifest")
    require(type(pending) is list and len(pending) <= len(manifest), "Native pending request observation is missing or unbounded.")
    pending_positions = [position(p, "Native pending request target") for p in pending]
    require(len(set(pending_positions)) == len(pending_positions) and set(pending_positions) <= set(manifest)
            and set(pending_positions).isdisjoint(unloaded_positions),
            "An old unload witness cannot cover a fresh unresolved native request.")
    integer(order.get("native_manifest_unload_events"), len(unloaded), len(manifest), "Original native manifest unload events")
    integer(order.get("native_full_chunks_after_release"), 0, len(retained), "Remaining FULL targets held by native owners")
    integer(order.get("native_unload_wait_ticks"), 1, 2**63 - 1, "Actual native ticks after manifest ticket release")
    integer(order.get("native_chunk_holders_before_release"), len(manifest), 1_000_000, "Visible native holders before release")
    integer(order.get("native_chunk_holders_after_release"), 0, 1_000_000, "Visible native holders after manifest unload")
    require(order.get("hash_scope") == HASH_SCOPE, "Full-height block comparison scope changed.")
    require(order.get("feature_order_policy") == FEATURE_POLICY, "Modern native FEATURES ordering policy is absent or changed.")
    require(order.get("outer_terrain_policy") == TERRAIN_POLICY, "Original native outer terrain policy is absent or changed.")
    require(order.get("feature_light_policy") == LIGHT_POLICY, "Native FEATURES light policy is absent or changed.")
    features = mapping(order.get("feature_order"), "Observed native FEATURES ordering")
    require(features.get("policy") == FEATURE_POLICY and features.get("failed") is False,
            "The native ordering session failed or used another policy.")
    completed = integer(features.get("completed_features"), 1, 1_000_000, "Completed original native FEATURES operations")
    integer(features.get("admitted_features"), completed, 1_000_000, "Admitted native FEATURES operations")
    integer(features.get("native_decorators"), completed, 1_000_000, "Actual native decorators")
    integer(features.get("observed_block_reads"), 1, 100_000_000_000, "Checked native mutable block reads")
    integer(features.get("observed_block_writes"), 1, 100_000_000_000, "Checked original native block writes")
    integer(features.get("maximum_mutable_read_radius"), 0, 1, "Native CARVERS read radius")
    captures = integer(features.get("original_terrain_captures"), completed, 1_000_000, "Original native CARVERS captures")
    integer(features.get("captured_terrain_sections"), captures * 24, captures * 24, "Actual original Overworld sections")
    entities = integer(features.get("captured_terrain_block_entities"), 0, captures * 4096, "Preserved original block entities")
    entity_bytes = integer(features.get("captured_block_entity_nbt_bytes"), int(entities > 0),
                           captures * 2 * 1024 * 1024 if entities else 0, "Original block-entity NBT estimate")
    largest = integer(features.get("largest_attachment_nbt_bytes"), 1, 8 * 1024 * 1024, "Largest actual terrain attachment estimate")
    attachment_bytes = integer(features.get("captured_attachment_nbt_bytes"), max(captures, largest),
                               captures * largest, "Aggregate captured attachment estimate")
    require(attachment_bytes >= entity_bytes, "Original terrain size excludes its preserved block-entity data.")
    capture_nanos = integer(features.get("snapshot_capture_nanos"), 1, 2**63 - 1, "Actual native snapshot capture duration")
    largest_capture = integer(features.get("largest_snapshot_capture_nanos"), 1, capture_nanos, "Largest actual snapshot capture duration")
    require(capture_nanos <= captures * largest_capture, "Native snapshot timing exceeds its measured per-capture maximum.")
    integer(features.get("loaded_terrain_views"), 0, 10_000_000, "Restored native terrain views")
    integer(features.get("immutable_outer_reads"), 0, 100_000_000_000, "Observed immutable outer terrain reads")
    integer(features.get("maximum_outer_read_radius"), 0, 8, "Original terrain read apron")
    integer(features.get("high_held_features"), 1, 16_384, "Bounded simultaneous native features")
    integer(features.get("high_held_tickets"), 1, 65_536, "Pooled native generation retention")
    lighting = mapping(features.get("lighting"), "Observed native FEATURES light inputs")
    require(lighting.get("policy") == LIGHT_POLICY and lighting.get("active_sessions") == 1
            and lighting.get("stopped") is False and lighting.get("allocated_light_sections") == 0
            and lighting.get("native_empty_sky_value") == 15 and lighting.get("native_empty_block_value") == 0,
            "Native FEATURES did not retain its uninitialized Overworld light inputs.")
    integer(lighting.get("completed_native_scopes"), completed, 1_000_000, "Native decorators with scoped light inputs")
    integer(lighting.get("observed_native_light_reads"), 1, 100_000_000_000, "Actual native feature light reads")
    integer(lighting.get("maximum_light_read_radius"), 0, 8, "Native feature light read apron")
    integer(lighting.get("active_scopes"), 0, 16_384, "Native active feature light scopes")
    released = mapping(order.get("released_feature_order"), "Closed native ordering session")
    require(released.get("policy") == FEATURE_POLICY and released.get("active_sessions") == 0
            and released.get("held_features") == 0 and released.get("held_tickets") == 0,
            "Native modern ordering retained a closed world, operation or ticket.")
    released_light = mapping(released.get("lighting"), "Closed native FEATURES lighting session")
    require(released_light.get("policy") == LIGHT_POLICY and released_light.get("active_sessions") == 0
            and released_light.get("active_scopes") == 0, "Native feature lighting retained a closed world or scope.")
    chunks = mapping(order.get("chunks"), "Generated modern chunks")
    require(set(chunks) == {f"{x},{z}" for x, z in manifest}, "Modern full-height scan coverage is incomplete.")
    for (x, z) in manifest:
        scan = mapping(chunks[f"{x},{z}"], "Actual modern chunk")
        require(scan.get("chunk") == [x, z] and scan.get("min_y") == -64 and scan.get("max_y") == 319, "Actual modern chunk bounds are inconsistent.")
        digest(scan.get("sha256"), "Full-height block hash")
        palette = mapping(scan.get("block_counts"), "Actual native block counts")
        require(1 <= len(palette) <= 1024 and all(re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", key) for key in palette), "Native block palette is invalid.")
        require(sum(integer(value, 1, 98_304, "Native block count") for value in palette.values()) == 98_304,
                "Modern scan does not cover every block at every build height.")
        require(type(scan.get("infrastructure_reserved")) is bool, "Missing infrastructure scope for actual target.")
        if scan["infrastructure_reserved"]:
            require(scan.get("infrastructure_proof") == frozen["facilities"], "Actual infrastructure chunk lacks its production generation receipt.")
        for key, identity in (("construction_proof", "construction"), ("rail_proof", "rail")):
            require(scan.get(key) in ("", frozen[identity]), "Actual construction proof belongs to another plan.")
    facilities = order.get("facilities")
    require(type(facilities) is list and 2 <= len(facilities) <= 40, "Modern order facility coverage is missing.")
    require({f.get("country") for f in facilities} == {0, 1} and {"AIRPORT", "RAIL_STATION"} <= {f.get("kind") for f in facilities}, "Modern order lacks physical infrastructure in both countries.")
    require(all(f.get("complete") is True for f in facilities) and len({f.get("id") for f in facilities}) == len(facilities), "Actual modern facility construction is incomplete or duplicated.")
    cost = mapping(order.get("planning_cost"), "Observed native planning cost")
    for prefix, maximum in (("native_city", 100), ("road", 4096)):
        count = integer(cost.get(prefix + "_sample_coordinates"), 1, maximum, prefix + " sampled coordinates")
        require(cost.get(prefix + "_base_height_calls") == count * 2, "Native planning repeated or exceeded paired height queries.")
        integer(cost.get(prefix + "_sample_nanos"), 1, 240_000_000_000, prefix + " planning elapsed time")
    integer(cost.get("facilities_planned"), len(facilities), 200, "All planned facilities")
    integer(cost.get("road_vertices"), 1, 131072, "Road vertices")
    durations = order.get("full_request_nanos")
    require(type(durations) is list and len(durations) == len(manifest), "Actual generation costs are missing.")
    for elapsed in durations: integer(elapsed, 1, 240_000_000_000, "Actual FULL request cost")
    integer(order.get("elapsed_nanos"), sum(durations), 2_700_000_000_000, "Whole native generation elapsed time")
    return order


def read(evidence, source, seed, direction):
    evidence = Path(evidence)
    report = json.loads(_read_file(evidence / "result.json", 64, 4_000_000), object_pairs_hook=_unique_object, parse_constant=_invalid_constant)
    order = validate(mapping(report, "Modern order report"), source, seed, direction)
    screenshot = _capture(evidence, mapping(report.get("screenshots"), "Creation captures").get("creation"), "creation")
    require(screenshot.get("view") == "CountryScreen" and screenshot["width"] >= 960 and screenshot["height"] >= 540, "Missing actual modern world creation UI.")
    return order


def compare(forward, reverse):
    require(forward["world_folder"] != reverse["world_folder"] and forward["seed"] == reverse["seed"], "Order worlds must be distinct fresh saves for the same seed.")
    require(forward["manifest"] == reverse["manifest"] and forward["identities"] == reverse["identities"]
            and forward["facilities"] == reverse["facilities"], "Independent native plans or target manifests differ.")
    differences = []
    for key, value in forward["chunks"].items():
        other = reverse["chunks"][key]
        if value != other:
            differences.append({"chunk": key, "forward_sha256": value["sha256"], "reverse_sha256": other["sha256"],
                                "changed_fields": [field for field in value if value[field] != other.get(field)]})
    return {"status": "failed" if differences else "passed", "seed": forward["seed"], "identities": forward["identities"],
            "independent_worlds": [forward["world_folder"], reverse["world_folder"]], "compared_chunks": len(forward["manifest"]),
            "full_height_blocks_per_world": 98_304 * len(forward["manifest"]), "differences": differences,
            "costs": {"forward": forward["planning_cost"], "reverse": reverse["planning_cost"]},
            "native_feature_ordering": {"forward": forward["feature_order"], "reverse": reverse["feature_order"]},
            "slowest_full_request_millis": {"forward": max(forward["full_request_nanos"]) / 1_000_000,
                                             "reverse": max(reverse["full_request_nanos"]) / 1_000_000}}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--forward", type=Path)
    parser.add_argument("--reverse", type=Path)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    parser.add_argument("--expected-seed", type=int, default=24)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    forward = args.forward or ROOT / f"addon/build/modern-order-{args.expected_seed}-forward/modern-evidence"
    reverse = args.reverse or ROOT / f"addon/build/modern-order-{args.expected_seed}-reverse/modern-evidence"
    result = compare(read(forward, args.expected_source, args.expected_seed, "forward"), read(reverse, args.expected_source, args.expected_seed, "reverse"))
    result["source_commit"] = args.expected_source
    text = json.dumps(result, indent=2) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True); args.output.write_text(text, encoding="utf-8")
    print(text, end="")
    require(result["status"] == "passed", "Actual modern block content differs between independent generation orders.")


if __name__ == "__main__":
    main()
