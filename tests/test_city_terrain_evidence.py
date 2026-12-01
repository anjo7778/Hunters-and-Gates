"""Negative protocol tests for independent-world city evidence.

All reports, chunk hashes and framebuffer PNGs built here are synthetic attack
fixtures. No test treats those fixtures as genuine Minecraft generation proof.
Late rejection cases exercise the preceding gates without a synthetic pass test.
"""
from copy import deepcopy
import hashlib
import json
import math
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import city_terrain_evidence as terrain
import verify_city_terrain_audit as audit
from test_city_evidence import framebuffer_png
from test_city_physical_evidence import synthetic_physical_output

SOURCE = "a" * 40
SEED = 3


def pipeline_hash(pipeline):
    """Test encoder for the public ordered registry checkpoint format."""
    text = "public-feature-inputs-v1\n"
    text += "".join("biome:" + identity + "\n" for identity in pipeline["possible_biomes"])
    for step, identities in enumerate(pipeline["placed_features_by_step_and_index"]):
        for index, identity in enumerate(identities):
            text += f"{step}:{index}:{identity}\n"
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def synthetic_pipeline():
    pipeline = {"source": audit.FEATURE_SOURCE, "possible_biomes": ["minecraft:plains", "minecraft:forest"],
                "placed_features_by_step_and_index": [[], ["minecraft:ore_dirt", "minecraft:ore_gravel"],
                                                       ["minecraft:patch_grass_plain"]]}
    pipeline["sha256"] = pipeline_hash(pipeline)
    return pipeline


def synthetic_generation_policy(facts):
    """Independent fixture encoder; synthetic input is never native generation proof."""
    admitted = {(decision["country_id"], decision["city_id"]) for decision in facts["decisions"]
                if decision["outcome"] in {"READY", "RELOCATED"}}
    remaining = [site for site in facts["sites"] if (site["country_id"], site["city_id"]) in admitted]
    groups = []
    while remaining:
        group = [remaining.pop()]
        while True:
            connected = []
            for candidate in remaining:
                left, top, right, bottom = candidate["chunk_bounds"]
                if any(left <= member["chunk_bounds"][2] + 11 and right >= member["chunk_bounds"][0] - 11
                       and top <= member["chunk_bounds"][3] + 11 and bottom >= member["chunk_bounds"][1] - 11
                       for member in group):
                    connected.append(candidate)
            if not connected:
                break
            group.extend(connected)
            remaining = [site for site in remaining if site not in connected]
        groups.append(group)
    identities = []
    for group in groups:
        core = {(x, z) for site in group
                for z in range(site["chunk_bounds"][1], site["chunk_bounds"][3] + 1)
                for x in range(site["chunk_bounds"][0], site["chunk_bounds"][2] + 1)}
        text = "canonical_native_city_v1\n" + facts["geometry_fingerprint"] + "\n" + facts["fingerprint"] + "\n"
        text += "".join(f"{x},{z}\n" for x, z in sorted(core, key=lambda coordinate: (coordinate[1], coordinate[0])))
        identities.append(hashlib.sha256(text.encode()).hexdigest())
    text = "canonical_native_city_v1\n" + "".join(identity + "\n" for identity in sorted(identities))
    return {"schema": 3, "policy": "canonical_native_city_v1", "fingerprint": hashlib.sha256(text.encode()).hexdigest()}


def synthetic_survey():
    countries, decisions = [], []
    originals = terrain.original_countries(SEED, audit.CONFIG)
    for country in originals:
        bounds = dict(zip(("minX", "minZ", "maxX", "maxZ"), country["bounds"]))
        cities = []
        for site in country["cities"]:
            x, z, radius = site["center_x"], site["center_z"], site["radius"]
            cities.append({"id": site["city_id"], "name": "synthetic", "x": x, "z": z,
                           "radius": radius, "capital": site["capital"]})
            samples = [{"x": x + dx * radius, "z": z + dz * radius,
                        "ocean_floor_height": 72, "surface_height": 72}
                       for dz in (-1, 0, 1) for dx in (-1, 0, 1)]
            decisions.append({"country_id": country["country_id"], "city_id": site["city_id"],
                              "origin_x": x, "origin_z": z, "selected_x": x, "selected_z": z,
                              "radius": radius, "candidate_index": 0, "sampled_coordinates": 9,
                              "outcome": "READY", "reason": "SUITABLE", "samples": samples})
        countries.append({"id": country["country_id"], "name": "synthetic", "government": "synthetic",
                          "association": "synthetic", "bounds": bounds, "cities": cities,
                          "policy": {"border": "OPEN", "migrationAllowed": True, "internationalAid": True}})
    # Artificial flat heights deliberately differ from real calibration. These
    # data exist only to construct coherent malformed reports for rejection.
    return {"seed": SEED, "countries": countries, "decisions": decisions,
            "fingerprint": terrain.terrain_fingerprint(SEED, decisions), "sampled_coordinates": 81,
            "actual_source": audit.ACTUAL_SOURCE,
            "sampler_diagnostics": {"sample_requests": 81, "sampled_coordinates": 81,
                                    "base_height_calls": 162, "elapsed_nanos": 12345}}


def synthetic_chunk(target, building=False):
    counts = {"minecraft:air": 98304 - 4160, "minecraft:white_concrete": 4096, "minecraft:glass": 64} if building else {
        "minecraft:air": 98304 - 256, "minecraft:smooth_stone": 256}
    above = {"minecraft:air": 24576 - 4160, "minecraft:white_concrete": 4096, "minecraft:glass": 64} if building else {
        "minecraft:air": 24576}
    key = f"{target['chunk_x']},{target['chunk_z']}"
    return {**target, "min_y": -64, "max_y": 319, "block_count": 98304,
            "sha256": hashlib.sha256(("SYNTHETIC NEGATIVE FIXTURE " + key).encode()).hexdigest(),
            "hash_scope": audit.HASH_SCOPE, "block_counts": counts, "native_city": True,
            "native_building": "synthetic_building" if building else None, "ground_y": 71,
            "floors": 4 if building else 0, "ruin_level": -1, "explosions": 0,
            "above_ground_block_counts": above, "above_ground_manufactured": 4160 if building else 0,
            "above_ground_glass": 64 if building else 0, "above_ground_height_span": 24 if building else 0,
            "above_ground_min_y": 72, "above_ground_max_y": 167,
            "paved_columns": 0 if building else 256, "clear_paved_columns": 0 if building else 256,
            "through_paved_lines": 0 if building else 32, "clearance_blocks": 3,
            "surface_height_min": 71, "surface_height_max": 95 if building else 71,
            "wet_surface_columns": 0}


def synthetic_world(label, survey):
    facts = terrain.validate_terrain(survey, SEED, audit.CONFIG)
    pipeline = synthetic_pipeline()
    manifest = []
    for city_id in (1, 2):
        site = next(site for site in facts["sites"] if site["city_id"] == city_id)
        cx, cz = site["center_x"] // 16, site["center_z"] // 16
        manifest.extend({"country_id": 0, "city_id": city_id, "chunk_x": x, "chunk_z": z}
                        for z in range(cz - 3, cz + 4) for x in range(cx - 3, cx + 4))
    chunks = {f"{target['chunk_x']},{target['chunk_z']}": synthetic_chunk(target, index % 49 == 0)
              for index, target in enumerate(manifest)}
    ordered = manifest if label == "forward" else list(reversed(manifest))
    events = [{**target, "sequence": index, "kind": "city"} for index, target in enumerate(ordered, 1)]
    readbacks = {}
    for index, target in enumerate(manifest, 1):
        key = f"{target['chunk_x']},{target['chunk_z']}"
        sample = chunks[key]
        readback = {**target, "read_index": index, "stage": "complete",
                    "previous_world_class": "net.minecraft.server.level.WorldGenRegion" if index == 1 else "net.minecraft.server.level.ServerLevel",
                    "previous_world_matches_level": True, "reacquired_information_same": True, "reacquired_provider_same": True,
                    "before_read_world_class": "net.minecraft.server.level.ServerLevel", "before_read_is_actual_level": True,
                    "after_read_world_class": "net.minecraft.server.level.ServerLevel", "after_read_is_actual_level": True,
                    "after_metadata_world_class": "net.minecraft.server.level.ServerLevel", "after_metadata_is_actual_level": True,
                    "native_city": sample["native_city"], "native_building": sample["native_building"],
                    "native_ground_y": sample["ground_y"], "native_floors": sample["floors"],
                    "native_ruin_level": sample["ruin_level"], "native_explosions": sample["explosions"], "recorded_event_kind": "city"}
        if index == 1:
            # Context diagnostics may differ across worlds; only the actual
            # target metadata and physical snapshots are equality evidence.
            readback["previous_region_center"] = [ordered[-1]["chunk_x"], ordered[-1]["chunk_z"]]
        readbacks[key] = readback
    keys = list(chunks)
    representatives = {f"regional_{ordinal}": {"country_id": 0, "city_id": ordinal,
                        "building": keys[(ordinal - 1) * 49], "street": keys[(ordinal - 1) * 49 + 1]}
                       for ordinal in (1, 2)}
    return {"label": label, "folder": f"hunters-gates-city-audit-{SEED}-{label}-synthetic",
            "seed": SEED, "actual_level_seed": SEED, "fresh_save_path": True, "profile": audit.PROFILE,
            "feature_pipeline": pipeline, "feature_pipeline_at_finish": deepcopy(pipeline),
            "feature_pipeline_sha256_at_finish": pipeline["sha256"],
            "geometry_fingerprint": facts["geometry_fingerprint"], "survey": deepcopy(survey),
            "generation_policy": synthetic_generation_policy(facts),
            "physical_city_output": synthetic_physical_output(facts, selected_site_ids=[1, 2], observed_full_results=98, native_samples=chunks),
            "saved_geometry": facts["sites"], "selected_site_ids": [1, 2], "manifest": manifest,
            "request_order": [[target["chunk_x"], target["chunk_z"]] for target in ordered],
            "explicit_full_requests": 98, "scanned_chunks": 98, "retained_tickets": 0,
            "peak_retained_tickets": 98, "scans_complete": True,
            "cold_check": {"verified": True, "native_events_before_requests": 0, "full_targets_before_requests": 0,
                           "no_full_target_chunks": True, "minimum_player_distance_chunks": 150,
                           "minimum_spawn_distance_chunks": 150, "required_distance_chunks": 64},
            "lifecycle": {"provider_matches_level": True, "provider_fresh": True,
                          "previous_world_plan_removed": label == "reverse", "own_plan_removed_after_close": True},
            "native_observations": {"unique_chunks": 98, "duplicates": 0,
                                    "first_site_order": [1, 2] if label == "forward" else [2, 1], "events": events},
            "chunks": chunks, "metadata_readback": readbacks, "representatives": representatives}


def synthetic_report(png, colors):
    survey = synthetic_survey()
    worlds = [synthetic_world(label, survey) for label in ("forward", "reverse")]
    result = {"schema": 1, "status": "passed", "source_commit": SOURCE, "seed": SEED,
              "recorded_at": "2026-12-01T00:00:00Z", "preset": "minecraft:normal",
              "configuration": deepcopy(audit.CONFIG), "lostcities_version": "1.21-8.4.8",
              "fixture": "two independent fresh normal-noise worlds; actual creation/Apply; spectator stays at spawn until ordered generation and all comparison scans finish; no fixture block writes",
              "input": "synthetic real native-screen clicks/edits and test-only spectator positioning",
              "generation_order_comparison": "reversed_regional_discovery_and_full_requests",
              "site_selection": audit.SELECTION, "hash_scope": audit.HASH_SCOPE,
              "generation_order_limit": "not every internal scheduler order; native dependency chunks and spawn/client loading are separate from explicit request counts",
              "human_visual_acceptance": "not_claimed", "transport_acceptance": "not_tested",
              "terrain_limit": "admission survey plus actual sampled blocks; no matched city-disabled control, complete foundation/shoreline acceptance or outside-rim smoothing proof",
              "world_frames": 500, "explicit_full_request_limit": 196,
              "retained_ticket_limit_per_world": 98, "explicit_full_requests": 196, "worlds": worlds,
              "comparison": {"scope": audit.ORDER_SCOPE, "matched_chunks": 98, "explicit_full_requests": 196},
              "checks": audit._required_checks(), "screenshots": {}}
    result["comparison"].update(dict.fromkeys(("worlds_distinct", "profile_equal", "geometry_equal", "survey_equal",
        "manifest_equal", "request_order_reversed", "native_site_order_reversed", "native_event_sets_complete",
        "all_block_hashes_equal", "all_native_metadata_equal", "all_block_counts_equal", "representatives_equal",
        "feature_pipeline_equal", "generation_policy_equal"), True))
    for index, world in enumerate(worlds):
        label = world["label"]
        for ordinal, suffix in enumerate(("creation", "regional_1", "regional_2")):
            name = label + "_" + suffix
            capture = {"filename": name + ".png", "width": 640, "height": 360, "sampled_colors": colors,
                       "world_frame": index * 250 + ordinal * 100, "sha256": hashlib.sha256(png).hexdigest(),
                       "world_label": label, "world_folder": world["folder"], "seed": SEED}
            if ordinal == 0:
                capture.update({"screen": "huntersgates_countries", "page": "CREATION", "creation": True,
                                "physical_cities": True, "result_status": "draft_applied",
                                "configuration": deepcopy(audit.CONFIG), "viewpoint": "actual applied country creation screen"})
            else:
                site = next(site for site in world["saved_geometry"] if site["city_id"] == ordinal)
                reference = world["representatives"][suffix]
                building = world["chunks"][reference["building"]]
                position = [site["center_x"] - site["radius"] * .6, building["ground_y"] + 64,
                            site["center_z"] + site["radius"] * .9]
                dx, dz = site["center_x"] - position[0], site["center_z"] - position[2]
                aim = [math.degrees(math.atan2(-dx, dz)),
                       -math.degrees(math.atan2(building["ground_y"] + 20 - position[1], math.hypot(dx, dz)))]
                capture.update({"country_id": 0, "city_id": ordinal, "geometry_fingerprint": world["geometry_fingerprint"],
                                "survey_fingerprint": survey["fingerprint"], "camera_type": "FIRST_PERSON", "hud_hidden": True,
                                "observer_position": position, "observer_aim": aim,
                                "viewpoint": "test-only spectator after the complete ordered generation and full-height scan phase"})
                for kind in ("building", "street"):
                    capture[kind + "_sample"] = {key: world["chunks"][reference[kind]][key] for key in ("chunk_x", "chunk_z", "sha256")}
            result["screenshots"][name] = capture
    return result


class GenerationPolicyFingerprintTests(unittest.TestCase):
    """Pure serialization/geometry checks, never synthetic acceptance of a world."""

    @staticmethod
    def facts(bounds, outcomes=None):
        outcomes = outcomes or ["READY"] * len(bounds)
        return {"geometry_fingerprint": "a" * 64, "fingerprint": "b" * 64,
                "sites": [{"country_id": 0, "city_id": index, "chunk_bounds": box}
                          for index, box in enumerate(bounds)],
                "decisions": [{"country_id": 0, "city_id": index, "outcome": outcome}
                              for index, outcome in enumerate(outcomes)]}

    @staticmethod
    def expected(groups):
        identities = []
        for core in groups:
            text = "canonical_native_city_v1\n" + "a" * 64 + "\n" + "b" * 64 + "\n"
            text += "".join(f"{x},{z}\n" for x, z in sorted(core, key=lambda coordinate: (coordinate[1], coordinate[0])))
            identities.append(hashlib.sha256(text.encode()).hexdigest())
        text = "canonical_native_city_v1\n" + "".join(identity + "\n" for identity in sorted(identities))
        return hashlib.sha256(text.encode()).hexdigest()

    def test_eleven_chunk_interactions_merge_transitively_with_signed_z_x_serialization(self):
        facts = self.facts([[-6, -4, -5, -3], [6, -4, 7, -3], [18, -4, 19, -3]])
        core = {(x, z) for x in (-6, -5, 6, 7, 18, 19) for z in (-4, -3)}
        expected = self.expected([core])
        self.assertEqual(audit.generation_policy_fingerprint(facts), expected)
        facts["sites"].reverse()
        facts["decisions"].reverse()
        self.assertEqual(audit.generation_policy_fingerprint(facts), expected)

    def test_twelve_chunk_gap_stays_separate_despite_overlapping_activation_aprons(self):
        facts = self.facts([[0, 0, 1, 1], [13, 0, 14, 1]])
        groups = [{(x, z) for x in (0, 1) for z in (0, 1)}, {(x, z) for x in (13, 14) for z in (0, 1)}]
        self.assertEqual(audit.generation_policy_fingerprint(facts), self.expected(groups))
        self.assertNotEqual(audit.generation_policy_fingerprint(facts), self.expected([set.union(*groups)]))

    def test_only_admitted_cores_are_hashed_and_world_survey_identity_is_bound(self):
        facts = self.facts([[0, 0, 1, 1], [12, 0, 13, 1], [24, 0, 25, 1]], ["READY", "UNSUITABLE", "RELOCATED"])
        groups = [{(x, z) for x in (0, 1) for z in (0, 1)}, {(x, z) for x in (24, 25) for z in (0, 1)}]
        baseline = audit.generation_policy_fingerprint(facts)
        self.assertEqual(baseline, self.expected(groups))
        facts["fingerprint"] = "c" * 64
        self.assertNotEqual(audit.generation_policy_fingerprint(facts), baseline)
        facts["fingerprint"] = "b" * 64
        facts["geometry_fingerprint"] = "d" * 64
        self.assertNotEqual(audit.generation_policy_fingerprint(facts), baseline)
        self.assertEqual(audit.generation_policy_fingerprint(self.facts([], [])), self.expected([]))

    def test_oversized_dependency_areas_fail_before_expansion(self):
        with self.assertRaisesRegex(ValueError, "bounded dependency area"):
            audit.generation_policy_fingerprint(self.facts([[0, 0, 2_000_000, 2_000_000]]))
        with self.assertRaisesRegex(ValueError, "dependency budget"):
            audit.generation_policy_fingerprint(self.facts([[12 * index, 0, 12 * index + 1, 1] for index in range(48)]))


class CityTerrainEvidenceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.png, cls.colors = framebuffer_png()
        cls.fixture = synthetic_report(cls.png, cls.colors)

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.evidence = Path(self.temp.name)
        self.report = deepcopy(self.fixture)
        for name in self.report["screenshots"]:
            (self.evidence / (name + ".png")).write_bytes(self.png)

    def save(self):
        (self.evidence / "result.json").write_text(json.dumps(self.report), encoding="utf-8")

    def reject(self, message):
        self.save()
        with self.assertRaisesRegex(ValueError, message):
            audit.verify(self.evidence, SOURCE, SEED)

    def first_chunk(self, world=0, street=False):
        run = self.report["worlds"][world]
        key = run["representatives"]["regional_1"]["street" if street else "building"]
        return run["chunks"][key]

    def test_rejects_source_mismatch(self):
        self.report["source_commit"] = "b" * 40
        self.reject("exact expected source")

    def test_rejects_seed_mismatch(self):
        self.report["seed"] = 19
        self.reject("explicit seed")

    def test_physical_support_must_match_its_full_height_native_sample(self):
        key = self.report["worlds"][0]["representatives"]["regional_1"]["building"]
        self.report["worlds"][0]["physical_city_output"]["chunks"][key]["foundation"]["ground_y"] += 6
        self.reject("Physical construction support contradicts")

    def test_physical_capture_cannot_change_existing_full_request_accounting(self):
        for count, message in ((97, "exactly the existing 98 ordered"), (99, "bounded integer")):
            with self.subTest(count=count):
                self.report["worlds"][0]["physical_city_output"]["observed_existing_full_results"] = count
                self.reject(message)

    def test_requires_actual_runtime_level_seed(self):
        for value in (None, True, 19):
            with self.subTest(actual_seed=value):
                self.report["worlds"][0]["actual_level_seed"] = value
                self.reject("Actual ServerLevel seed")

    def test_rejects_missing_legacy_or_unrecognized_generation_policy(self):
        original = deepcopy(self.report)
        invalid = (None, {}, {"schema": 2}, {"schema": True}, {"schema": 3.0},
                   {"policy": "native_partial_metadata"}, {"unexpected": "future field"})
        for changed in invalid:
            with self.subTest(changed=changed):
                self.report = deepcopy(original)
                if changed is None:
                    del self.report["worlds"][0]["generation_policy"]
                elif not changed:
                    self.report["worlds"][0]["generation_policy"] = {}
                else:
                    self.report["worlds"][0]["generation_policy"].update(changed)
                self.reject("Generation policy")

    def test_rejects_detached_or_missing_generation_domain_fingerprint(self):
        original = deepcopy(self.report)
        for changed in (None, "f" * 64, True):
            with self.subTest(changed=changed):
                self.report = deepcopy(original)
                policy = self.report["worlds"][1]["generation_policy"]
                if changed is None:
                    del policy["fingerprint"]
                else:
                    policy["fingerprint"] = changed
                self.reject("Generation policy")

    def test_requires_generation_policy_comparison_checkpoint(self):
        for changed in (None, False, 1):
            with self.subTest(changed=changed):
                self.report["comparison"]["generation_policy_equal"] = changed
                self.reject("generation_policy_equal")

    def test_rejects_changed_feature_order_with_stale_digest(self):
        self.report["worlds"][0]["feature_pipeline"]["placed_features_by_step_and_index"][1].reverse()
        self.reject("exact ordered registry IDs")

    def test_rejects_different_valid_pipeline_between_worlds(self):
        world = self.report["worlds"][1]
        pipeline = world["feature_pipeline"]
        pipeline["possible_biomes"].reverse()
        pipeline["sha256"] = pipeline_hash(pipeline)
        world["feature_pipeline_at_finish"] = deepcopy(pipeline)
        world["feature_pipeline_sha256_at_finish"] = pipeline["sha256"]
        self.reject("different ordered public feature pipeline inputs")

    def test_rejects_finish_raw_change_even_when_hash_is_unchanged(self):
        world = self.report["worlds"][0]
        finished = world["feature_pipeline_at_finish"]
        # The native format does not encode trailing empty steps. Comparing only
        # its digest would therefore miss this real raw-input change.
        finished["placed_features_by_step_and_index"].append([])
        self.assertEqual(pipeline_hash(finished), world["feature_pipeline"]["sha256"])
        self.reject("changed within the actual world")

    def test_rejects_missing_or_detached_finish_pipeline_evidence(self):
        original = deepcopy(self.report)
        for field, value in (("feature_pipeline_at_finish", None), ("feature_pipeline_sha256_at_finish", "f" * 64)):
            with self.subTest(field=field):
                self.report = deepcopy(original)
                self.report["worlds"][0][field] = value
                self.reject("[Pp]ublic feature pipeline")
        self.report = deepcopy(original)
        self.report["comparison"]["feature_pipeline_equal"] = False
        self.reject("feature_pipeline_equal")

    def test_rejects_unbounded_duplicate_or_injected_registry_inputs(self):
        original = deepcopy(self.report)
        invalid = (
            ("possible_biomes", ["minecraft:plains\nbiome:minecraft:forest"]),
            ("possible_biomes", ["minecraft:plains"] * 1025),
            ("possible_biomes", ["minecraft:plains", "minecraft:plains"]),
            ("placed_features_by_step_and_index", [["minecraft:ore_dirt", "minecraft:ore_dirt"]]),
            ("placed_features_by_step_and_index", [["minecraft:ore_dirt"]] * 33),
            ("placed_features_by_step_and_index", [["minecraft:ore_dirt"] * 4097]),
        )
        for field, value in invalid:
            with self.subTest(field=field, entries=len(value)):
                self.report = deepcopy(original)
                self.report["worlds"][0]["feature_pipeline"][field] = value
                self.reject("Public feature pipeline")

    def test_rejects_missing_apply_checkpoint(self):
        self.report["checks"].remove("reverse Apply country and city creation choices")
        self.reject("checkpoints")

    def test_rejects_early_scan(self):
        checks = self.report["checks"]
        checks.remove("forward retained full-height scan 1 of 98")
        checks.insert(10, "forward retained full-height scan 1 of 98")
        self.reject("actual generation/scan order")

    def test_rejects_duplicate_json_key(self):
        self.save()
        path = self.evidence / "result.json"
        path.write_text(path.read_text().replace('"schema": 1', '"schema": 1, "schema": 1', 1))
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            audit.verify(self.evidence, SOURCE, SEED)

    def test_rejects_shortened_manifest(self):
        self.report["worlds"][0]["manifest"].pop()
        self.reject("98-coordinate manifest")

    def test_rejects_boolean_coordinate(self):
        self.report["worlds"][0]["manifest"][0]["country_id"] = False
        self.reject("98-coordinate manifest")

    def test_rejects_nonreversed_requests(self):
        self.report["worlds"][1]["request_order"] = deepcopy(self.report["worlds"][0]["request_order"])
        self.reject("forward/reverse sequence")

    def test_rejects_cherry_picked_site_ids(self):
        self.report["worlds"][0]["selected_site_ids"] = [2, 3]
        self.reject("lowest two naturally admitted")

    def test_rejects_preexisting_target(self):
        self.report["worlds"][0]["cold_check"]["full_targets_before_requests"] = 1
        self.reject("already generated")

    def test_rejects_early_native_event(self):
        self.report["worlds"][0]["cold_check"]["native_events_before_requests"] = 1
        self.reject("already generated")

    def test_rejects_nearby_observer(self):
        self.report["worlds"][0]["cold_check"]["minimum_player_distance_chunks"] = 63
        self.reject("Cold target")

    def test_rejects_reused_native_provider(self):
        self.report["worlds"][1]["lifecycle"]["provider_fresh"] = False
        self.reject("fresh-world isolation")

    def test_rejects_surviving_old_plan(self):
        self.report["worlds"][1]["lifecycle"]["previous_world_plan_removed"] = False
        self.reject("stopped plans")

    def test_rejects_unreleased_tickets(self):
        self.report["worlds"][0]["retained_tickets"] = 1
        self.reject("ticket accounting")

    def test_rejects_exceeded_request_budget(self):
        self.report["explicit_full_requests"] = 197
        self.reject("request/ticket bound")

    def test_rejects_missing_native_event(self):
        self.report["worlds"][0]["native_observations"]["events"].pop()
        self.reject("actual native generation events")

    def test_rejects_duplicate_native_event(self):
        events = self.report["worlds"][0]["native_observations"]["events"]
        events[1] = {**events[0], "sequence": 2}
        self.reject("exactly one watched chunk")

    def test_rejects_false_native_kind(self):
        self.report["worlds"][0]["native_observations"]["events"][0]["kind"] = "outside"
        self.reject("contradicts actual final")

    def test_rejects_false_native_discovery_order(self):
        self.report["worlds"][1]["native_observations"]["first_site_order"] = [1, 2]
        self.reject("regional discovery order")

    def test_rejects_missing_or_extra_metadata_readback(self):
        original = deepcopy(self.report)
        for extra in (False, True):
            with self.subTest(extra=extra):
                self.report = deepcopy(original)
                reads = self.report["worlds"][0]["metadata_readback"]
                if extra:
                    reads["0,0"] = deepcopy(next(iter(reads.values())))
                else:
                    reads.pop(next(iter(reads)))
                self.reject("exactly the 98 target coordinates")

    def test_rejects_unrebound_or_replaced_metadata_context(self):
        original = deepcopy(self.report)
        guards = ("previous_world_matches_level", "reacquired_information_same", "reacquired_provider_same",
                  "before_read_is_actual_level", "after_read_is_actual_level", "after_metadata_is_actual_level")
        classes = ("before_read_world_class", "after_read_world_class", "after_metadata_world_class")
        for field, value in [(field, False) for field in guards] + [(field, "net.minecraft.server.level.WorldGenRegion") for field in classes]:
            with self.subTest(field=field):
                self.report = deepcopy(original)
                next(iter(self.report["worlds"][0]["metadata_readback"].values()))[field] = value
                self.reject("Native metadata readback")

    def test_rejects_partial_or_failed_metadata_extraction(self):
        original = deepcopy(self.report)
        for field, value in (("stage", "extract_metadata"), ("error", "synthetic extraction failure"),
                             ("native_city", None), ("native_ground_y", None)):
            with self.subTest(field=field):
                self.report = deepcopy(original)
                next(iter(self.report["worlds"][0]["metadata_readback"].values()))[field] = value
                self.reject("Native metadata readback")

    def test_rejects_missing_explicit_null_street_metadata(self):
        street = next(read for read in self.report["worlds"][0]["metadata_readback"].values() if read["native_building"] is None)
        del street["native_building"]
        self.reject("Native metadata readback")

    def test_rejects_forged_metadata_readback_identity_and_region(self):
        original = deepcopy(self.report)
        for field, value in (("read_index", 2), ("country_id", True), ("chunk_x", 125000),
                             ("previous_world_class", "other.World"), ("previous_region_center", [0, 1875001]),
                             ("previous_region_center", [False, 0])):
            with self.subTest(field=field, value=value):
                self.report = deepcopy(original)
                next(iter(self.report["worlds"][0]["metadata_readback"].values()))[field] = value
                self.reject("Native metadata readback")

    def test_rejects_metadata_readback_disconnected_from_events_or_samples(self):
        original = deepcopy(self.report)
        for field, value in (("native_city", False), ("native_building", "forged_building"), ("native_floors", 3),
                             ("native_ground_y", 77), ("native_ruin_level", 0), ("native_explosions", 1),
                             ("recorded_event_kind", "outside")):
            with self.subTest(field=field):
                self.report = deepcopy(original)
                next(iter(self.report["worlds"][0]["metadata_readback"].values()))[field] = value
                self.reject("Native metadata readback")

    def test_rejects_partial_height_hash(self):
        self.first_chunk()["min_y"] = 0
        self.reject("full build height")

    def test_rejects_buried_glass_as_building_proof(self):
        sample = self.first_chunk()
        sample["above_ground_block_counts"]["minecraft:air"] += sample["above_ground_block_counts"].pop("minecraft:glass")
        sample["above_ground_glass"] = 0
        sample["above_ground_manufactured"] -= 64
        self.reject("lacks actual building/glass")

    def test_rejects_blocked_streets(self):
        for sample in self.report["worlds"][0]["chunks"].values():
            if sample["city_id"] == 1 and sample["native_building"] is None:
                sample["clear_paved_columns"] = 0
                sample["through_paved_lines"] = 0
        self.reject("clear paved street geometry")

    def test_rejects_changed_full_height_hash(self):
        self.first_chunk(1)["sha256"] = "f" * 64
        self.reject("differ across generation orders")

    def test_rejects_changed_actual_surface_metadata(self):
        self.first_chunk(1)["wet_surface_columns"] = 1
        self.reject("differ across generation orders")

    def test_rejects_changed_saved_survey_names(self):
        self.report["worlds"][1]["survey"]["countries"][0]["name"] = "other synthetic"
        self.reject("beyond diagnostic elapsed time")

    def test_rejects_admitted_wet_terrain_with_updated_hash(self):
        survey = self.report["worlds"][0]["survey"]
        survey["decisions"][1]["samples"][0]["surface_height"] = 73
        survey["fingerprint"] = terrain.terrain_fingerprint(SEED, survey["decisions"])
        self.reject("fixed native-grade policy")

    def test_rejects_native_sampler_budget_forgery(self):
        self.report["worlds"][0]["survey"]["sampler_diagnostics"]["base_height_calls"] += 2
        self.reject("coordinate budget")

    def test_rejects_missing_creation_png(self):
        (self.evidence / "forward_creation.png").unlink()
        self.save()
        with self.assertRaises((ValueError, FileNotFoundError)):
            audit.verify(self.evidence, SOURCE, SEED)

    def test_rejects_corrupt_png_despite_matching_file_hash(self):
        name = "forward_creation"
        data = bytearray(self.png)
        data[29] ^= 1
        (self.evidence / (name + ".png")).write_bytes(data)
        self.report["screenshots"][name]["sha256"] = hashlib.sha256(data).hexdigest()
        self.reject("CRC")

    def test_rejects_false_creation_toggle(self):
        self.report["screenshots"]["forward_creation"]["physical_cities"] = False
        self.reject("actual applied native")

    def test_rejects_wrong_screenshot_city(self):
        self.report["screenshots"]["forward_regional_1"]["city_id"] = 2
        self.reject("completed actual city scan")

    def test_rejects_wrong_screenshot_sample_hash(self):
        self.report["screenshots"]["forward_regional_1"]["building_sample"]["sha256"] = "f" * 64
        self.reject("sample hash/coordinates")

    def test_rejects_camera_facing_elsewhere(self):
        self.report["screenshots"]["forward_regional_1"]["observer_aim"][0] += 90
        self.reject("face its actual recorded city")


if __name__ == "__main__":
    unittest.main()
