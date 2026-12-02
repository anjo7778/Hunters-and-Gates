"""Verify two actual fresh worlds under opposite bounded regional discovery orders.

The shared terrain validator independently checks the frozen survey and geometry.
The established city verifier supplies bounded PNG and strict JSON parsing.
This gate cannot establish arbitrary scheduler order, transport, or human approval.
"""
from pathlib import Path
import argparse
from datetime import datetime
import hashlib
import json
import math
import os
import re

from city_terrain_evidence import digest, integer, mapping, require, validate_terrain
from city_physical_evidence import validate_physical_output

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/city-audit-world"
EVIDENCE = CLIENT / "city-audit-evidence"
PROFILE = "huntersgates_modern_v1"
CONFIG = {"country_count": 1, "country_size": 8192, "regional_cities": 8}
HASH_SCOPE = "all block registry IDs in the complete build-height 16x16 chunk, ordered y/z/x; mutable state properties excluded"
ACTUAL_SOURCE = "native NoiseBasedChunkGenerator base heights through CityTerrainSampler; no target chunk generation"
SELECTION = "lowest two naturally admitted regional IDs from the full nine-site survey; no production reroll or admission override"
ORDER_SCOPE = "two fresh normal worlds with opposite regional discovery and FULL request orders; not every internal scheduler order"
FEATURE_SOURCE = "Public FeatureSorter reconstruction from the actual generator's possibleBiomes and getBiomeGenerationSettings; no private supplier access"
GENERATION_POLICY = "canonical_native_city_v1"
BLOCK = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")


def generation_policy_fingerprint(facts):
    """Reconstruct bounded native generation domains from already validated admission.

    This encoder does not consume reported domains or trust a supplied Java hash.
    Each writer apron reaches one chunk; its activation apron reaches ten. Sites
    interact when their protected rectangles are within eleven chunks on both axes.
    """
    admitted = {(decision["country_id"], decision["city_id"]) for decision in facts["decisions"]
                if decision["outcome"] in {"READY", "RELOCATED"}}
    sites = sorted((site for site in facts["sites"] if (site["country_id"], site["city_id"]) in admitted),
                   key=lambda site: (site["country_id"], site["city_id"]))
    require(len(sites) <= 288, "Generation policy exceeds the bounded city domain count.")
    envelopes = ((0, 2048), (1, 2048), (9, 8192), (10, 12288))
    for site in sites:
        min_x, min_z, max_x, max_z = site["chunk_bounds"]
        for radius, maximum in envelopes:
            width, depth = max_x - min_x + 1 + 2 * radius, max_z - min_z + 1 + 2 * radius
            require(1 <= width <= maximum and 1 <= depth <= maximum and width * depth <= maximum,
                    "Generation policy site exceeds its bounded dependency area.")
    parents = list(range(len(sites)))

    def root(index):
        while parents[index] != index:
            parents[index] = parents[parents[index]]
            index = parents[index]
        return index

    for i, first in enumerate(sites):
        a = first["chunk_bounds"]
        for j in range(i + 1, len(sites)):
            b = sites[j]["chunk_bounds"]
            if a[0] <= b[2] + 11 and b[0] <= a[2] + 11 and a[1] <= b[3] + 11 and b[1] <= a[3] + 11:
                parents[root(j)] = root(i)
    groups = {}
    for index, site in enumerate(sites):
        groups.setdefault(root(index), []).append(site)
    identities = []
    for group in groups.values():
        core = None
        for radius, maximum in envelopes:
            coordinates = set()
            for site in group:
                min_x, min_z, max_x, max_z = site["chunk_bounds"]
                for z in range(min_z - radius, max_z + radius + 1):
                    for x in range(min_x - radius, max_x + radius + 1):
                        coordinates.add((x, z))
                        require(len(coordinates) <= maximum, "Generation policy connected cities exceed their dependency budget.")
            if radius == 0:
                core = coordinates
        canonical = GENERATION_POLICY + "\n" + facts["geometry_fingerprint"] + "\n" + facts["fingerprint"] + "\n"
        canonical += "".join(f"{x},{z}\n" for x, z in sorted(core, key=lambda coordinate: (coordinate[1], coordinate[0])))
        identities.append(hashlib.sha256(canonical.encode("utf-8")).hexdigest())
    canonical = GENERATION_POLICY + "\n" + "".join(identity + "\n" for identity in sorted(identities))
    return hashlib.sha256(canonical.encode("utf-8")).hexdigest()


def validate_generation_policy(value, facts):
    policy = mapping(value, "Generation policy")
    require(set(policy) == {"schema", "policy", "fingerprint"}
            and type(policy.get("schema")) is int and policy["schema"] == 3
            and policy.get("policy") == GENERATION_POLICY,
            "Generation policy must identify the exact schema-3 coordinated native mode.")
    require(digest(policy.get("fingerprint"), "Generation policy fingerprint") == generation_policy_fingerprint(facts),
            "Generation policy fingerprint differs from independently reconstructed admitted city domains.")
    return policy


def validate_feature_pipeline(value):
    """Validate public registry inputs in their observed order; never sort them."""
    pipeline = mapping(value, "Public feature pipeline")
    require(set(pipeline) == {"source", "possible_biomes", "placed_features_by_step_and_index", "sha256"}
            and pipeline.get("source") == FEATURE_SOURCE, "Public feature pipeline source or fields changed.")
    biomes = pipeline["possible_biomes"]
    steps = pipeline["placed_features_by_step_and_index"]
    require(type(biomes) is list and 1 <= len(biomes) <= 1024, "Public feature pipeline biome list is empty or unbounded.")
    require(type(steps) is list and 1 <= len(steps) <= 32
            and all(type(step) is list and len(step) <= 4096 for step in steps)
            and 1 <= sum(len(step) for step in steps) <= 16384,
            "Public feature pipeline step/index lists are empty or unbounded.")
    for ids in [biomes, *steps]:
        require(all(type(identity) is str and len(identity) <= 256 and BLOCK.fullmatch(identity) is not None for identity in ids),
                "Public feature pipeline contains an invalid registry ID.")
        require(len(ids) == len(set(ids)), "Public feature pipeline repeats a biome or a placed feature within one step.")
    canonical = ["public-feature-inputs-v1"]
    canonical.extend("biome:" + identity for identity in biomes)
    canonical.extend(f"{step}:{index}:{identity}" for step, ids in enumerate(steps) for index, identity in enumerate(ids))
    calculated = hashlib.sha256(("\n".join(canonical) + "\n").encode("utf-8")).hexdigest()
    require(digest(pipeline["sha256"], "Public feature pipeline hash") == calculated,
            "Public feature pipeline hash does not match its exact ordered registry IDs.")
    return pipeline


def _counts(value, volume, name):
    counts = mapping(value, name)
    require(0 < len(counts) <= 4096, name + " lacks actual block counts.")
    for block, count in counts.items():
        require(type(block) is str and BLOCK.fullmatch(block) is not None, name + " has an invalid block ID.")
        integer(count, 1, volume, name + "." + block)
    require(sum(counts.values()) == volume, name + " does not cover the exact measured volume.")
    return counts


def _paving(block):
    return (block.endswith(("_concrete", "_terracotta")) or "smooth_stone" in block or "smooth_quartz" in block
            or block in {"minecraft:bricks", "minecraft:stone_bricks", "minecraft:quartz_block"})


def _manufactured(block):
    return _paving(block) or any(part in block for part in ("glass", "_planks", "iron_bars", "_stairs", "_bricks", "quartz")) or block == "minecraft:bricks"


def _chunk(value, target):
    sample = mapping(value, "Generated full-height chunk")
    require(all(type(sample.get(key)) is int and sample[key] == target[key] for key in target), "Generated chunk coordinates/identity changed.")
    require(type(sample.get("min_y")) is int and sample["min_y"] == -64
            and type(sample.get("max_y")) is int and sample["max_y"] == 319
            and type(sample.get("block_count")) is int and sample["block_count"] == 98_304,
            "Normal-world proof must hash its full build height.")
    digest(sample.get("sha256"), "Full-height block hash")
    require(sample.get("hash_scope") == HASH_SCOPE, "Full-height hash scope changed.")
    counts = _counts(sample.get("block_counts"), 98_304, "Full-height counts")
    require(type(sample.get("native_city")) is bool, "Native city flag must be a boolean.")
    building = sample.get("native_building")
    require(building is None or type(building) is str and 0 < len(building) <= 256, "Invalid native building identity.")
    require(sample["native_city"] or building is None, "A native non-city cannot identify a generated city building.")
    ground = integer(sample.get("ground_y"), 71, 119, "Native grade")
    require((ground - 71) % 6 == 0, "Native grade is not a pinned city level.")
    integer(sample.get("floors"), 0, 64, "Native floors")
    integer(sample.get("ruin_level"), -1, 319, "Native ruin level")
    integer(sample.get("explosions"), 0, 4096, "Native explosion count")
    if sample["native_city"]:
        require(sample["ruin_level"] == -1 and sample["explosions"] == 0, "Modern native city has decay.")
    require(type(sample.get("above_ground_min_y")) is int and sample["above_ground_min_y"] == ground + 1
            and type(sample.get("above_ground_max_y")) is int and sample["above_ground_max_y"] == min(319, ground + 96),
            "Above-ground physical scan bounds changed.")
    above = _counts(sample.get("above_ground_block_counts"), 256 * (min(319, ground + 96) - ground), "Above-ground counts")
    require(all(count <= counts.get(block, 0) for block, count in above.items()), "Above-ground counts exceed the full chunk counts.")
    manufactured = integer(sample.get("above_ground_manufactured"), 0, 24576, "Above-ground manufactured blocks")
    glass = integer(sample.get("above_ground_glass"), 0, 24576, "Above-ground glass blocks")
    require(manufactured == sum(count for block, count in above.items() if _manufactured(block))
            and glass == sum(count for block, count in above.items() if "glass" in block), "Manufactured/glass counters disagree with actual above-ground counts.")
    span = integer(sample.get("above_ground_height_span"), 0, 96, "Above-ground manufactured span")
    require((span > 0) == (manufactured > 0), "Manufactured vertical span is inconsistent.")
    paved = integer(sample.get("paved_columns"), 0, 256, "Paved columns")
    clear = integer(sample.get("clear_paved_columns"), 0, paved, "Clear paved columns")
    lines = integer(sample.get("through_paved_lines"), 0, 32, "Clear through lines")
    require(clear >= 16 * lines - lines * lines // 4, "Impossible number of complete paved lines.")
    require(type(sample.get("clearance_blocks")) is int and sample["clearance_blocks"] == 3, "Street clearance must include three air blocks.")
    require(sum(count for block, count in counts.items() if _paving(block)) >= paved
            and sum(counts.get(block, 0) for block in ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")) >= 3 * clear,
            "Full-height scan lacks physical pavement/air for its column claims.")
    low = integer(sample.get("surface_height_min"), -65, 319, "Actual surface minimum")
    integer(sample.get("surface_height_max"), low, 319, "Actual surface maximum")
    integer(sample.get("wet_surface_columns"), 0, 256, "Actual wet surface columns")
    return sample


def _building(sample):
    return (sample["native_city"] and sample["native_building"] is not None
            and sample["above_ground_manufactured"] >= 128 and sample["above_ground_glass"] >= 8
            and sample["above_ground_height_span"] >= 8)


def _street(sample):
    return (sample["native_city"] and sample["native_building"] is None and sample["paved_columns"] >= 128
            and sample["clear_paved_columns"] >= 96 and sample["through_paved_lines"] >= 1)


def _metadata_readback(value, target, index, sample, event_kind):
    readback = mapping(value, "Native metadata readback")
    require(all(type(readback.get(key)) is int and readback[key] == value for key, value in target.items())
            and type(readback.get("read_index")) is int and readback["read_index"] == index,
            "Native metadata readback changed its target identity or canonical scan index.")
    require(readback.get("stage") == "complete" and "error" not in readback,
            "Native metadata readback did not complete without an extraction error.")
    server = "net.minecraft.server.level.ServerLevel"
    region = "net.minecraft.server.level.WorldGenRegion"
    previous = readback.get("previous_world_class")
    require(type(previous) is str and previous in {server, region}, "Native metadata readback has an unknown previous world context.")
    if previous == region:
        center = readback.get("previous_region_center")
        require(type(center) is list and len(center) == 2, "Native metadata readback lacks its previous generation-region center.")
        for coordinate in center:
            integer(coordinate, -1_875_000, 1_875_000, "Native metadata readback previous region coordinate")
    else:
        require("previous_region_center" not in readback, "Native metadata readback invents a region center for ServerLevel.")
    for field in ("previous_world_matches_level", "reacquired_information_same", "reacquired_provider_same",
                  "before_read_is_actual_level", "after_read_is_actual_level", "after_metadata_is_actual_level"):
        require(readback.get(field) is True, "Native metadata readback did not preserve the actual level/information/provider identity: " + field)
    for field in ("before_read_world_class", "after_read_world_class", "after_metadata_world_class"):
        require(readback.get(field) == server, "Native metadata readback used a generation region instead of the actual ServerLevel: " + field)
    require(type(readback.get("native_city")) is bool and readback["native_city"] == sample["native_city"]
            and "native_building" in readback
            and readback.get("native_building") == sample.get("native_building")
            and readback.get("recorded_event_kind") == event_kind,
            "Native metadata readback contradicts its recorded generation event or final chunk metadata.")
    for recorded, actual in (("native_ground_y", "ground_y"), ("native_floors", "floors"),
                             ("native_ruin_level", "ruin_level"), ("native_explosions", "explosions")):
        require(type(readback.get(recorded)) is int and readback[recorded] == sample[actual],
                "Native metadata readback differs from the complete extracted chunk metadata: " + recorded)


def _world(value, label, seed):
    world = mapping(value, label + " world")
    require(world.get("label") == label and type(world.get("seed")) is int and world["seed"] == seed
            and world.get("fresh_save_path") is True and world.get("profile") == PROFILE, "Wrong fresh-world identity, seed or native profile.")
    require(integer(world.get("actual_level_seed"), -(1 << 63), (1 << 63) - 1, "Actual ServerLevel seed") == seed,
            "Actual ServerLevel seed differs from the explicit requested seed.")
    pipeline = validate_feature_pipeline(world.get("feature_pipeline"))
    finished_pipeline = validate_feature_pipeline(world.get("feature_pipeline_at_finish"))
    require(digest(world.get("feature_pipeline_sha256_at_finish"), "Finished public feature pipeline hash") == finished_pipeline["sha256"],
            "Finished public feature pipeline hash differs from its complete recorded inputs.")
    require(pipeline == finished_pipeline, "Public feature pipeline changed within the actual world.")
    folder = world.get("folder")
    require(type(folder) is str and folder.startswith(f"hunters-gates-city-audit-{seed}-{label}")
            and 0 < len(folder) <= 160 and not any(c in folder for c in "/\\\x00") and all(ord(c) >= 32 for c in folder),
            "Invalid independent fresh-world folder.")
    terrain = mapping(world.get("survey"), "Actual terrain survey")
    require(terrain.get("actual_source") == ACTUAL_SOURCE, "Terrain audit must identify the actual native base-height sampler.")
    facts = validate_terrain(terrain, seed, CONFIG)
    saved = world.get("saved_geometry")
    require(type(saved) is list and len(saved) == len(facts["sites"])
            and all(type(site) is dict
                    and all(type(site.get(key)) is int for key in ("country_id", "city_id", "center_x", "center_z", "radius"))
                    and type(site.get("capital")) is bool and type(site.get("chunk_bounds")) is list
                    and all(type(value) is int for value in site["chunk_bounds"]) for site in saved),
            "Saved city geometry must use exact integer coordinates and boolean capital flags.")
    require(digest(world.get("geometry_fingerprint"), "Saved geometry fingerprint") == facts["geometry_fingerprint"]
            and world.get("saved_geometry") == facts["sites"], "Saved city geometry differs from independently reconstructed survey geometry.")
    validate_generation_policy(world.get("generation_policy"), facts)
    admitted = [decision["city_id"] for decision in facts["decisions"]
                if decision["country_id"] == 0 and decision["city_id"] > 0 and decision["outcome"] in {"READY", "RELOCATED"}]
    require(len(admitted) >= 2 and world.get("selected_site_ids") == admitted[:2]
            and all(type(city_id) is int for city_id in world["selected_site_ids"]),
            "Audit must select the lowest two naturally admitted regional IDs without rerolling.")
    selected = admitted[:2]
    geometry = {site["city_id"]: site for site in facts["sites"]}
    manifest = []
    for city_id in selected:
        site = geometry[city_id]
        cx, cz = site["center_x"] // 16, site["center_z"] // 16
        for z in range(cz - 3, cz + 4):
            for x in range(cx - 3, cx + 4):
                bounds = site["chunk_bounds"]
                require(bounds[0] <= x <= bounds[2] and bounds[1] <= z <= bounds[3], "Manifest would escape an admitted footprint.")
                manifest.append({"country_id": 0, "city_id": city_id, "chunk_x": x, "chunk_z": z})
    require(world.get("manifest") == manifest and len(manifest) == 98
            and all(type(value) is int for target in world["manifest"] for value in target.values()),
            "Audit must use the exact same fixed 98-coordinate manifest.")
    requests = [[target["chunk_x"], target["chunk_z"]] for target in manifest]
    if label == "reverse":
        requests.reverse()
    require(world.get("request_order") == requests and all(type(v) is int for pair in world["request_order"] for v in pair),
            "Actual FULL request order is not the prescribed forward/reverse sequence.")
    for key, expected in (("explicit_full_requests", 98), ("scanned_chunks", 98), ("retained_tickets", 0), ("peak_retained_tickets", 98)):
        require(type(world.get(key)) is int and world[key] == expected, "Full request/scan/ticket accounting changed: " + key)
    require(world.get("scans_complete") is True, "Actual full-height scans did not finish.")
    cold = mapping(world.get("cold_check"), "Cold target proof")
    require(cold.get("verified") is True and cold.get("no_full_target_chunks") is True
            and type(cold.get("required_distance_chunks")) is int and cold["required_distance_chunks"] == 64,
            "Target coldness was not verified without generation.")
    for key in ("native_events_before_requests", "full_targets_before_requests"):
        require(type(cold.get(key)) is int and cold[key] == 0, "A target was already generated before ordered discovery.")
    for key in ("minimum_player_distance_chunks", "minimum_spawn_distance_chunks"):
        integer(cold.get(key), 64, 125000, "Cold target " + key)
    lifecycle = mapping(world.get("lifecycle"), "Native lifecycle proof")
    require(lifecycle.get("provider_matches_level") is True and lifecycle.get("provider_fresh") is True
            and lifecycle.get("own_plan_removed_after_close") is True
            and lifecycle.get("previous_world_plan_removed") is (label == "reverse"),
            "Native providers, stopped plans or fresh-world isolation were not verified.")
    observations = mapping(world.get("native_observations"), "Actual native generation observations")
    require(type(observations.get("unique_chunks")) is int and observations["unique_chunks"] == 98
            and type(observations.get("duplicates")) is int and observations["duplicates"] == 0, "Native event set is incomplete or duplicated.")
    events = observations.get("events")
    require(type(events) is list and len(events) == 98, "Missing actual native generation events.")
    target_map = {f'{target["chunk_x"]},{target["chunk_z"]}': target for target in manifest}
    kinds, actual_site_order = {}, []
    for index, event in enumerate(events, 1):
        event = mapping(event, "Native generation event")
        require(type(event.get("sequence")) is int and event["sequence"] == index, "Native event sequence is missing or reordered.")
        for field in ("country_id", "city_id", "chunk_x", "chunk_z"):
            integer(event.get(field), -125000, 125000, "Native event " + field)
        key = f'{event["chunk_x"]},{event["chunk_z"]}'
        require(key in target_map and key not in kinds
                and all(event[field] == target_map[key][field] for field in target_map[key])
                and event.get("kind") in {"city", "outside"}, "Native event does not identify exactly one watched chunk.")
        kinds[key] = event["kind"]
        if event["city_id"] not in actual_site_order:
            actual_site_order.append(event["city_id"])
    expected_order = selected if label == "forward" else list(reversed(selected))
    require(actual_site_order == expected_order and observations.get("first_site_order") == expected_order
            and all(type(value) is int for value in observations["first_site_order"]),
            "Actual native regional discovery order was not reversed.")
    chunks = mapping(world.get("chunks"), "Actual generated chunks")
    require(set(chunks) == set(target_map), "Actual full-height chunk samples do not cover the exact manifest.")
    readbacks = mapping(world.get("metadata_readback"), "Native metadata readback")
    require(set(readbacks) == set(target_map), "Native metadata readback must cover exactly the 98 target coordinates.")
    for index, (key, target) in enumerate(target_map.items(), 1):
        sample = _chunk(chunks[key], target)
        require(kinds[key] == ("city" if sample["native_city"] else "outside"), "Native event kind contradicts actual final chunk metadata.")
        _metadata_readback(readbacks[key], target, index, sample, kinds[key])
    examples = mapping(world.get("representatives"), "Physical regional examples")
    require(set(examples) == {"regional_1", "regional_2"}, "Both selected regional sites need physical examples.")
    for ordinal, city_id in enumerate(selected, 1):
        keys = [key for key, target in target_map.items() if target["city_id"] == city_id]
        buildings = [key for key in keys if _building(chunks[key])]
        streets = [key for key in keys if _street(chunks[key])]
        require(buildings and streets, "An admitted regional site lacks actual building/glass and clear paved street geometry.")
        example = mapping(examples[f"regional_{ordinal}"], "Representative physical geometry")
        require(type(example.get("country_id")) is int and type(example.get("city_id")) is int
                and example == {"country_id": 0, "city_id": city_id, "building": buildings[0], "street": streets[0]},
                "Physical examples are not the canonical first qualifying chunks in the fixed manifest.")
    physical = validate_physical_output(world.get("physical_city_output"), facts, selected_site_ids=selected)
    require(physical["observed_existing_full_results"] == 98,
            "Physical support capture must reuse exactly the existing 98 ordered FULL results.")
    for key, sample in chunks.items():
        constructed = physical["protected_chunks"][key]
        require(constructed["native_city"] == sample["native_city"]
                and constructed["native_building"] == (sample["native_building"] is not None)
                and (not sample["native_city"] or constructed["foundation"]["ground_y"] == sample["ground_y"]),
                "Physical construction support contradicts its actual full-height native sample.")
    return facts


def _required_checks():
    checks = []
    for label in ("forward", "reverse"):
        checks.extend(label + " " + suffix for suffix in (
            "open actual normal world creation", "configure actual fresh normal-noise world",
            "set one large country and eight regional sites", "enable physical cities through actual toggle",
            "Apply country and city creation choices"))
        checks.extend((label + "_creation screenshot saved", label + " create actual independent world",
                       label + " actual singleplayer joined", label + " verify fresh lifecycle and cold regional targets"))
        checks.extend(f"{label} ordered FULL request {index} of 98" for index in range(1, 99))
        checks.extend(f"{label} retained full-height scan {index} of 98" for index in range(1, 99))
        checks.append(label + " verify exact native generation set and physical cities")
        if label == "reverse":
            checks.append("compare both independent world generation orders")
        for ordinal in (1, 2):
            checks.extend((f"{label} position completed regional {ordinal} observer",
                           f"{label} regional {ordinal} scene synchronized", f"{label}_regional_{ordinal} screenshot saved"))
        checks.extend(label + " " + suffix for suffix in (
            "release all fixture retention tickets", "save and close the actual world",
            "integrated server completely stopped", "verify old production plan removed"))
    return checks + ["terrain order evidence complete"]


def _captures(evidence, result, worlds, facts):
    from verify_city_smoke import _capture, finite_vector
    captures = mapping(result.get("screenshots"), "Terrain audit screenshots")
    names = [label + suffix for label in ("forward", "reverse") for suffix in ("_creation", "_regional_1", "_regional_2")]
    require(set(captures) == set(names), "Missing actual creation/regional screenshots for an independent world.")
    previous = -1
    for name in names:
        capture = _capture(evidence, captures[name], name)
        label = name.split("_", 1)[0]
        index = 0 if label == "forward" else 1
        world, terrain = worlds[index], facts[index]
        require(capture.get("world_label") == label and capture.get("world_folder") == world["folder"]
                and type(capture.get("seed")) is int and capture["seed"] == result["seed"], "Screenshot belongs to another world or seed.")
        frame = integer(capture.get("world_frame"), 0, result["world_frames"], "Screenshot world frame")
        require(frame >= previous if name.endswith("_creation") else frame > previous, "Screenshots do not follow actual world creation and observation order.")
        previous = frame
        if name.endswith("_creation"):
            require((label != "forward" or frame == 0) and capture.get("screen") == "huntersgates_countries"
                    and capture.get("page") == "CREATION" and capture.get("creation") is True
                    and capture.get("physical_cities") is True and capture.get("result_status") == "draft_applied"
                    and capture.get("configuration") == CONFIG
                    and all(type(capture["configuration"].get(key)) is int for key in CONFIG)
                    and capture.get("viewpoint") == "actual applied country creation screen",
                    "Creation PNG does not identify the actual applied native country/city choices.")
            continue
        ordinal = int(name.rsplit("_", 1)[1])
        city_id = world["selected_site_ids"][ordinal - 1]
        geometry = next(site for site in terrain["sites"] if site["country_id"] == 0 and site["city_id"] == city_id)
        example = world["representatives"][f"regional_{ordinal}"]
        building = world["chunks"][example["building"]]
        require(type(capture.get("country_id")) is int and capture["country_id"] == 0
                and type(capture.get("city_id")) is int and capture["city_id"] == city_id
                and capture.get("geometry_fingerprint") == terrain["geometry_fingerprint"]
                and capture.get("survey_fingerprint") == terrain["fingerprint"]
                and capture.get("camera_type") == "FIRST_PERSON" and capture.get("hud_hidden") is True
                and capture.get("viewpoint") == "test-only spectator after the complete ordered generation and full-height scan phase",
                "Regional screenshot is not tied to its completed actual city scan.")
        for kind in ("building", "street"):
            sample = world["chunks"][example[kind]]
            reference = mapping(capture.get(kind + "_sample"), "Screenshot sample")
            require(reference == {key: sample[key] for key in ("chunk_x", "chunk_z", "sha256")}
                    and all(type(reference.get(key)) is int for key in ("chunk_x", "chunk_z")), "Screenshot sample hash/coordinates changed.")
        position = finite_vector(capture.get("observer_position"), 3, "Actual observer position")
        aim = finite_vector(capture.get("observer_aim"), 2, "Actual observer aim")
        expected = [geometry["center_x"] - geometry["radius"] * .6,
                    building["ground_y"] + max(64, min(100, building["floors"] * 6 + 20)),
                    geometry["center_z"] + geometry["radius"] * .9]
        dx, dz = geometry["center_x"] - position[0], geometry["center_z"] - position[2]
        expected_aim = [math.degrees(math.atan2(-dx, dz)),
                        -math.degrees(math.atan2(building["ground_y"] + 20 - position[1], math.hypot(dx, dz)))]
        require(all(abs(a - b) < .001 for a, b in zip(position, expected))
                and all(abs(a - b) < .001 for a, b in zip(aim, expected_aim)), "Observer does not face its actual recorded city.")


def verify(evidence=EVIDENCE, expected_source=None, expected_seed=None):
    from verify_city_smoke import _read_file, _unique_object, _invalid_constant
    evidence = Path(evidence)
    expected_source = expected_source if expected_source is not None else os.environ.get("GITHUB_SHA")
    require(type(expected_source) is str and bool(expected_source), "An explicit source commit or GITHUB_SHA is required.")
    integer(expected_seed, -(1 << 63), (1 << 63) - 1, "Explicit expected seed")
    result = mapping(json.loads(_read_file(evidence / "result.json", 2, 24_000_000),
                                object_pairs_hook=_unique_object, parse_constant=_invalid_constant), "Terrain audit report")
    require(type(result.get("schema")) is int and result["schema"] == 1 and result.get("status") == "passed"
            and result.get("source_commit") == expected_source and "error" not in result and "current_step" not in result,
            "Terrain audit did not pass for the exact expected source.")
    require(type(result.get("seed")) is int and result["seed"] == expected_seed and result.get("preset") == "minecraft:normal"
            and result.get("configuration") == CONFIG
            and all(type(result["configuration"].get(key)) is int for key in CONFIG), "Terrain audit world configuration or explicit seed changed.")
    require(result.get("lostcities_version") == "1.21-8.4.8" and result.get("hash_scope") == HASH_SCOPE, "Wrong optional runtime or actual block hash scope.")
    require(result.get("site_selection") == SELECTION
            and result.get("generation_order_comparison") == "reversed_regional_discovery_and_full_requests"
            and result.get("generation_order_limit") == "not every internal scheduler order; native dependency chunks and spawn/client loading are separate from explicit request counts"
            and result.get("human_visual_acceptance") == "not_claimed" and result.get("transport_acceptance") == "not_tested"
            and result.get("terrain_limit") == "admission survey plus actual sampled blocks; no matched city-disabled control, complete foundation/shoreline acceptance or outside-rim smoothing proof",
            "Terrain audit must preserve its bounded proof and terrain/transport limitations.")
    require(result.get("fixture") == "two independent fresh normal-noise worlds; actual creation/Apply; spectator stays at spawn until ordered generation and all comparison scans finish; no fixture block writes"
            and result.get("input") == "synthetic real native-screen clicks/edits and test-only spectator positioning", "Wrong native audit fixture.")
    try:
        timestamp = datetime.fromisoformat(result.get("recorded_at", "").replace("Z", "+00:00"))
        require(timestamp.tzinfo is not None, "Terrain audit timestamp needs a timezone.")
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing valid terrain audit timestamp.") from error
    for key, value in (("explicit_full_request_limit", 196), ("explicit_full_requests", 196), ("retained_ticket_limit_per_world", 98)):
        require(type(result.get(key)) is int and result[key] == value, "Two-world request/ticket bound changed: " + key)
    integer(result.get("world_frames"), 120, 1_000_000, "Actual rendered world frames")
    checks = result.get("checks")
    required = _required_checks()
    require(type(checks) is list and len(checks) <= 1000 and all(type(item) is str for item in checks)
            and all(checks.count(item) == 1 for item in required), "Missing or duplicated actual creation/generation/scan/shutdown checkpoints.")
    indices = [checks.index(item) for item in required]
    require(indices == sorted(indices), "Native audit checks are not in actual generation/scan order.")
    worlds = result.get("worlds")
    require(type(worlds) is list and len(worlds) == 2, "Exactly two fresh worlds are required.")
    facts = [_world(world, label, expected_seed) for world, label in zip(worlds, ("forward", "reverse"))]
    first, second = worlds
    require(first["folder"] != second["folder"], "Two order runs reused one saved world.")
    require(first["generation_policy"] == second["generation_policy"], "Independent worlds used different native generation policies.")
    require(first["feature_pipeline"] == second["feature_pipeline"]
            and first["feature_pipeline_at_finish"] == second["feature_pipeline_at_finish"]
            and first["feature_pipeline_sha256_at_finish"] == second["feature_pipeline_sha256_at_finish"],
            "Independent worlds used different ordered public feature pipeline inputs.")
    require(first["manifest"] == second["manifest"] and first["request_order"] == list(reversed(second["request_order"])),
            "Independent worlds did not compare the same manifest under opposite requests.")
    require(first["chunks"] == second["chunks"] and first["representatives"] == second["representatives"],
            "Actual full-height block hashes/counts/native metadata or representative chunks differ across generation orders.")
    for field in ("seed", "fingerprint", "geometry_fingerprint", "countries", "sites", "decisions", "sampled_coordinates", "query_coordinates"):
        require(facts[0][field] == facts[1][field], "Independent actual terrain surveys differ: " + field)
    for field in ("sample_requests", "sampled_coordinates", "base_height_calls"):
        require(facts[0]["sampler_diagnostics"][field] == facts[1]["sampler_diagnostics"][field], "Independent native sampler work differs.")
    surveys = []
    for world in worlds:
        survey = dict(world["survey"])
        survey["sampler_diagnostics"] = {key: value for key, value in survey["sampler_diagnostics"].items()
                                         if key not in {"elapsed_nanos", "elapsedNanos"}}
        surveys.append(survey)
    require(surveys[0] == surveys[1], "Independent saved survey records differ beyond diagnostic elapsed time.")
    comparison = mapping(result.get("comparison"), "Independent order comparison")
    for field in ("worlds_distinct", "profile_equal", "geometry_equal", "survey_equal", "manifest_equal",
                  "request_order_reversed", "native_site_order_reversed", "native_event_sets_complete",
                  "all_block_hashes_equal", "all_native_metadata_equal", "all_block_counts_equal", "representatives_equal",
                  "feature_pipeline_equal", "generation_policy_equal"):
        require(comparison.get(field) is True, "Missing independently verified comparison: " + field)
    require(comparison.get("scope") == ORDER_SCOPE and type(comparison.get("matched_chunks")) is int and comparison["matched_chunks"] == 98
            and type(comparison.get("explicit_full_requests")) is int and comparison["explicit_full_requests"] == 196,
            "Independent order comparison scope or sample count changed.")
    _captures(evidence, result, worlds, facts)
    return result


def collect(client=CLIENT, evidence=EVIDENCE):
    from verify_client_smoke import collect as collect_diagnostics
    collect_diagnostics(client, evidence)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=EVIDENCE)
    parser.add_argument("--expected-source", default=None)
    parser.add_argument("--expected-seed", type=int, required=True)
    parser.add_argument("--collect-only", action="store_true")
    args = parser.parse_args()
    collect(CLIENT, args.evidence)
    if not args.collect_only:
        result = verify(args.evidence, args.expected_source, args.expected_seed)
        print(f"Verified seed {result['seed']}: two fresh normal worlds, reversed regional discovery, 98 matching full-height chunks, 196 explicit FULL requests and six actual screenshots.")


if __name__ == "__main__":
    main()
