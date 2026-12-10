"""Reject incomplete, contradictory, stale or visually empty city evidence.

Fixtures below are synthetic verifier inputs, never actual rendered-city proof.
"""
from collections import Counter
from contextlib import redirect_stdout
from copy import deepcopy
import hashlib
import io
import json
import math
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_city_smoke as city
from verify_city_terrain_audit import generation_policy_fingerprint
from test_city_physical_evidence import synthetic_physical_output
from road_topology_evidence import graph_fingerprint, shortest_route, NATIVE_STREET_FINGERPRINT


def png_chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)


def framebuffer_png(channels=3, filtered=False, blank=False, flat=None):
    width, height = 640, 360
    previous = bytes(width * channels)
    encoded, sampled = [], set()
    for y in range(height):
        row = bytearray()
        for x in range(width):
            pixel = ((x * 17 + y * 31) % 256, (x * 5 + y * 11) % 256, (x * 3 + y * 7) % 256)
            if flat:
                palette = ((10, 20, 30), (30, 45, 60), (50, 80, 100), (170, 200, 220), (240, 240, 240))
                pixel = palette[(x // 8 + y // 8) % 5] if flat == "distributed" or (x < 60 and y < 40) else palette[0]
            if flat == "fog":
                # A real-looking sky/fog gradient has more than32 sampled colors,
                # including variation in both axes, but no local geometry edges.
                pixel = (min(255, 120 + y // 3 + x // 32), min(255, 130 + y // 3 + x // 32), min(255, 140 + y // 3 + x // 32))
            if blank:
                pixel = (10, 20, 30)
            if channels == 4:
                pixel += (255,)
            row.extend(pixel)
            if y % 11 == 0 and x % 11 == 0:
                sampled.add(pixel)
        mode = y % 5 if filtered else 0
        filtered_row = bytearray(row)
        for index in range(len(row)) if mode else ():
            left = row[index - channels] if index >= channels else 0
            above = previous[index]
            upper_left = previous[index - channels] if index >= channels else 0
            if mode == 1:
                prediction = left
            elif mode == 2:
                prediction = above
            elif mode == 3:
                prediction = (left + above) // 2
            else:
                value = left + above - upper_left
                a, b, c = abs(value - left), abs(value - above), abs(value - upper_left)
                prediction = left if a <= b and a <= c else above if b <= c else upper_left
            filtered_row[index] = (row[index] - prediction) % 256
        encoded.append(bytes([mode]) + filtered_row)
        previous = row
    header = struct.pack(">IIBBBBB", width, height, 8, 2 if channels == 3 else 6, 0, 0, 0)
    # A valid ancillary chunk keeps even the deliberately blank PNG over1KB.
    data = (b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", header)
            + png_chunk(b"tEXt", b"Comment\0" + b"synthetic verifier fixture; " * 60)
            + png_chunk(b"IDAT", zlib.compress(b"".join(encoded))) + png_chunk(b"IEND", b""))
    return data, len(sampled)


def block_sample(kind, x, z):
    ground, floors = 64, 4 if kind == "building" else 0
    minimum, maximum = (65, 100) if kind == "building" else (62, 74) if kind == "street" else (62, 96)
    blocks = []
    for y in range(minimum, maximum + 1):
        for bz in range(16):
            for bx in range(16):
                if kind == "building" and (bx in (0, 15) or bz in (0, 15)):
                    block = "minecraft:glass" if y % 3 == 0 and (bx + bz) % 3 else "minecraft:white_concrete"
                elif kind == "street" and y == ground:
                    block = "minecraft:smooth_stone"
                elif kind == "outside" and y <= ground:
                    block = "minecraft:stone"
                else:
                    block = "minecraft:air"
                blocks.append(block)
    counts = dict(Counter(blocks))
    manufactured = sum(count for block, count in counts.items() if block not in ("minecraft:air", "minecraft:stone"))
    digest = hashlib.sha256((f"{x}:{z}:{minimum}:{maximum}\n" + "\n".join(blocks) + "\n").encode()).hexdigest()
    result = {
        "chunk_x": x, "chunk_z": z, "min_y": minimum, "max_y": maximum, "ground_y": ground,
        "native_city": kind != "outside", "native_building": "building1" if kind == "building" else None,
        "floors": floors, "ruin_level": -1, "explosions": 0,
        "block_counts": counts, "block_count": len(blocks), "manufactured_blocks": manufactured,
        "glass_blocks": counts.get("minecraft:glass", 0),
        "height_span": maximum - minimum + 1 if kind == "building" else 1 if kind == "street" else 0,
        "paved_columns": 256 if kind == "street" else 60 if kind == "building" else 0,
        "clear_paved_columns": 256 if kind == "street" else 0,
        "through_paved_lines": 32 if kind == "street" else 0, "clearance_blocks": 3,
        "sha256": digest,
        "hash_scope": "all block registry IDs in the recorded 16x16 chunk/Y slab, ordered y/z/x; mutable state properties excluded",
    }
    if kind == "outside":
        result["city_factor"] = 0
        result["scope"] = "one generated chunk outside every admitted city footprint; independent non-city structures are allowed"
    return result



def terrain_fingerprint(decisions, seed=9):
    """Independent test encoder for the frozen policy-v1 checkpoint format."""
    canonical = f"huntersgates:city-terrain:1\nsampled_native_grade_v1\n{seed}\n{len(decisions)}\n"
    fields = ("countryId", "cityId", "originX", "originZ", "selectedX", "selectedZ", "radius",
              "candidateIndex", "sampledCoordinates", "outcome", "reason")
    for decision in sorted(decisions, key=lambda item: (item["countryId"], item["cityId"])):
        canonical += ":".join(str(decision[field]) for field in fields) + f":{len(decision['samples'])}\n"
        for sample in sorted(decision["samples"], key=lambda item: (item["z"], item["x"])):
            canonical += ":".join(str(sample[field]) for field in ("x", "z", "oceanFloorHeight", "surfaceHeight")) + "\n"
    return hashlib.sha256(canonical.encode()).hexdigest()


def terrain_fixture():
    # Calibrated geometry and the 18 retained dry height pairs for seed 9 are
    # embedded in an otherwise synthetic verifier report, never a runtime pass.
    specifications = (
        (0, 1, -7, -95, 89, 96, 7, 24, "RELOCATED", (66, 68, 71, 66, 70, 67, 71, 74, 70)),
        (1, -357, -327, -357, -327, 64, 0, 9, "READY", (64, 72, 75, 68, 72, 71, 70, 69, 76)),
    )
    decisions = []
    for city_id, ox, oz, x, z, radius, candidate, count, outcome, heights in specifications:
        samples = []
        for index, (dz, dx) in enumerate((dz, dx) for dz in (-1, 0, 1) for dx in (-1, 0, 1)):
            samples.append({"x": x + dx * radius, "z": z + dz * radius,
                            "oceanFloorHeight": heights[index], "surfaceHeight": heights[index]})
        decisions.append({"countryId": 0, "cityId": city_id, "originX": ox, "originZ": oz,
                          "selectedX": x, "selectedZ": z, "radius": radius, "candidateIndex": candidate,
                          "sampledCoordinates": count, "outcome": outcome, "reason": "SUITABLE", "samples": samples})
    countries = [{"id": 0, "name": "Keldara", "government": "Civic Assembly", "association": "Keldara Hunter Association",
                  "bounds": {"minX": -512, "minZ": -512, "maxX": 512, "maxZ": 512},
                  "cities": [{"id": 0, "name": "Keldara City", "x": -95, "z": 89, "radius": 96, "capital": True},
                             {"id": 1, "name": "Keldara Northport", "x": -357, "z": -327, "radius": 64, "capital": False}],
                  "policy": {"border": "OPEN", "migrationAllowed": True, "internationalAid": True}}]
    return {"policy_version": 1, "seed": 9, "fingerprint": terrain_fingerprint(decisions), "decisions": decisions,
            "countries": countries, "sampled_coordinates": 33,
            "sampler_diagnostics": {"sampleRequests": 33, "sampledCoordinates": 33, "baseHeightCalls": 66, "elapsedNanos": 123456}}


def refresh_terrain_hash(report):
    terrain = report["cities"]["terrain"]
    terrain["fingerprint"] = terrain_fingerprint(terrain["decisions"], terrain["seed"])
    report["cities"]["rejoin"]["terrain_fingerprint"] = terrain["fingerprint"]


def road_fixture(terrain):
    """A synthetic graph input for the verifier, never a native road generation claim."""
    graph = {"policy": 1, "seed": 9, "geometryFingerprint": terrain["geometry_fingerprint"],
             "terrainFingerprint": terrain["fingerprint"], "anchors": [], "nodes": [], "edges": []}
    for site in terrain["sites"]:
        country, city = site["country_id"], site["city_id"]
        x, z = site["center_x"] // 16 * 16 + 8, site["center_z"] // 16 * 16 + 8
        west, north, east, south = site["chunk_bounds"]
        coordinates = {"junction": (x, z), "north": (x, north * 16), "east": (east * 16 + 15, z),
                       "south": (x, south * 16 + 15), "west": (west * 16, z)}
        anchors = {role: {"point": {"x": point[0], "z": point[1]}, "nativeStreetCandidate": False}
                   for role, point in coordinates.items()}
        graph["anchors"].append({"site": {"countryId": country, "cityId": city}, "anchors": anchors})
        admission = next(row["outcome"] for row in terrain["decisions"] if row["city_id"] == city)
        for role, anchor in anchors.items():
            graph["nodes"].append({"id": f"city/{country}/{city}/{role}",
                "kind": "CITY_JUNCTION" if role == "junction" else "CITY_ENTRANCE", "countryId": country, "cityId": city,
                "point": anchor["point"], "admission": admission, "nativeStreetCandidate": False})
        for role in ("north", "east", "south", "west"):
            graph["edges"].append({"id": "edge/" + hashlib.sha256(f"synthetic/{country}/{city}/{role}".encode()).hexdigest(),
                "kind": "LOCAL", "from": f"city/{country}/{city}/junction", "to": f"city/{country}/{city}/{role}",
                "waypoints": [anchors["junction"]["point"], anchors[role]["point"]], "alternative": False, "state": "UNSURVEYED"})
    first = graph["anchors"][0]["anchors"]["north"]["point"]
    last = graph["anchors"][1]["anchors"]["south"]["point"]
    graph["edges"].append({"id": "edge/" + hashlib.sha256(b"synthetic/national").hexdigest(), "kind": "NATIONAL",
        "from": "city/0/0/north", "to": "city/0/1/south", "waypoints": [first, {"x": last["x"], "z": first["z"]}, last],
        "alternative": False, "state": "UNSURVEYED"})
    graph["nodes"].sort(key=lambda row: row["id"])
    graph["edges"].sort(key=lambda row: row["id"])
    graph["fingerprint"] = graph_fingerprint(graph)
    route = shortest_route(graph, "city/0/0/junction", "city/0/1/junction")
    saved = {"schema": 1, "origin": "NEW_CITY_WORLD", "native_street_fingerprint": NATIVE_STREET_FINGERPRINT, "graph": graph}
    return {"schema": 1, "scope": "planned_graph_only", "physical_connectivity": "not_tested", "vehicle_driveability": "not_tested",
        "initial": saved, "reopened": deepcopy(saved), "initial_route": route, "reopened_route": deepcopy(route),
        "initial_publication": {"before_spawn": True, "new_city_world": True, "created_during_load": True, "anchor_samples": 90},
        "reopen_publication": {"before_spawn": True, "new_city_world": True, "created_during_load": False, "anchor_samples": 0},
        "from": {"countryId": 0, "cityId": 0}, "to": {"countryId": 0, "cityId": 1},
        "new_runtime_objects": True, "checkpoint_unchanged": True, "load_events": 2, "operational_route_available": False,
        "command_permission_level": 0, "command_count": 2,
        "commands": ["hunterroads status", "hunterroads route 0 0 0 1"], "command_results": [1, 1], "read_only_commands": True,
        "status_feedback_received": True, "route_feedback_received": True, "pending_construction_feedback_received": True,
        "save_rejoin_verified": True,
        "received_feedback": [f"Road plan {graph['fingerprint'][:12]}: 2 city sites; 2 approved for buildings.",
            "Connections are planned. Road construction and vehicle travel are pending.",
            f"Planned route 0:0 -> 0:1: {route['distanceBlocks']} blocks, {len(route['edgeIds'])} sections.",
            "Terrain surveys, road construction and vehicle travel are pending."]}


def report_fixture(image_data, colors):
    fingerprint = "4c0b3523ae6a5aafe7f40e99a6b1535a9f965b7b4523e00ef56e521822de1db3"
    sites = {
        "capital": {
            "geometry": {"country_id": 0, "city_id": 0, "center_x": -95, "center_z": 89,
                         "radius": 96, "capital": True, "chunk_bounds": [-11, 0, -1, 10]},
            "candidate_requests": 7, "native_noncity_candidates": 0, "building": block_sample("building", -6, 5), "street": block_sample("street", -5, 5),
        },
        "regional": {
            "geometry": {"country_id": 0, "city_id": 1, "center_x": -357, "center_z": -327,
                         "radius": 64, "capital": False, "chunk_bounds": [-26, -24, -20, -18]},
            "candidate_requests": 7, "native_noncity_candidates": 0, "building": block_sample("building", -23, -21), "street": block_sample("street", -22, -21),
        },
    }
    terrain = terrain_fixture()
    roads = road_fixture(city.validate_terrain(terrain, 9,
        {"country_count": 1, "country_size": 1024, "regional_cities": 1}))
    physical = synthetic_physical_output(city.validate_terrain(terrain, 9,
        {"country_count": 1, "country_size": 1024, "regional_cities": 1}),
        reopened_keys={f"{site[kind]['chunk_x']},{site[kind]['chunk_z']}"
                       for site in sites.values() for kind in ("building", "street")},
        native_samples={f"{site[kind]['chunk_x']},{site[kind]['chunk_z']}": site[kind]
                        for site in sites.values() for kind in ("building", "street")},
        observed_full_results=sum(site["candidate_requests"] for site in sites.values()))
    outside = block_sample("outside", 3, 14)
    hashes = {f"{name}_{kind}": site[kind]["sha256"] for name, site in sites.items() for kind in ("building", "street")}
    hashes["outside"] = outside["sha256"]
    result = {
        "schema": 1, "status": "passed", "source_commit": "abc123", "recorded_at": "2026-12-01T00:00:00Z",
        "input": "synthetic real native-screen clicks and field edits; actual integrated-server world creation and reopening",
        "fixture": "one fixed-seed normal-noise survival world; spectator observer and no-random-tick/daylight/weather rules are test-only; no geometry is placed or replaced by the fixture",
        "human_visual_acceptance": "not_claimed", "generation_order_comparison": "not_run",
        "generation_order_limit": "one world plus same-world save/rejoin; capital can generate during native spawn preparation",
        "vehicle_driveability": "not_tested", "intercity_connectivity": "not_tested",
        "road_topology": roads,
        "lostcities_version": "1.21-8.4.8",
        "world": {"seed": 9, "preset": "minecraft:normal", "folder": "hunters-gates-city-smoke",
                  "country_count": 1, "country_size": 1024, "regional_cities": 1},
        "world_frames": 400, "explicit_chunk_requests": 20, "explicit_chunk_request_limit": 104,
        "chunk_request_scope": "only fixture FULL requests; ordinary spawn preparation and client render-distance loading are separate",
        "cities": {"profile": "huntersgates_modern_v1", "plan_fingerprint": fingerprint, "sites": sites, "outside": outside, "terrain": terrain,
                   "physical_city_output": physical,
                   "generation_policy": {"schema": 3, "policy": "canonical_native_city_v1",
                       "fingerprint": generation_policy_fingerprint(city.validate_terrain(terrain, 9,
                           {"country_count": 1, "country_size": 1024, "regional_cities": 1})),
                       "rejoin_unchanged": True, "retained_structure_domains": 2},
                   "rejoin": {"profile_unchanged": True, "geometry_unchanged": True, "hashes_unchanged": True,
                              "profile": "huntersgates_modern_v1", "plan_fingerprint": fingerprint,
                              "world_folder": "hunters-gates-city-smoke", "hashes": hashes,
                              "terrain_unchanged": True, "terrain_fingerprint": terrain["fingerprint"], "terrain_resampled": False}},
        "checks": [
            "open actual normal world creation", "set fixed normal-noise seed and disposable observation rules",
            "edit country and regional-site counts", "enable physical cities through real toggle",
            "apply country and physical-city choices", "cities_creation screenshot saved",
            "create actual configured world", "actual singleplayer world joined", "verify active country plan and native profile",
            "capital actual building and street blocks verified", "capital city chunks and observer synchronized", "capital_skyline screenshot saved",
            "regional actual building and street blocks verified", "regional city chunks and observer synchronized", "regional_skyline screenshot saved",
            "outside footprint denies native city generation", "verify every actual city foundation and adjoining terrain column",
            "checkpoint actual generated blocks before save",
            "inspect automatic road topology with real permission-zero commands", "actual road status and planned route feedback received",
            "roads_status screenshot saved",
            "save and close actual city world", "city server fully closed", "reopen exact saved city world", "saved city world joined",
            "rejoin preserves native profile and country geometry", "rejoin preserves automatic road graph and planned route",
            "rejoin preserves all generated block hashes",
            "rejoined city chunks and observer synchronized", "city_rejoined screenshot saved", "city evidence complete",
            "clean city client shutdown", "final city server fully closed",
        ],
        "screenshots": {},
    }
    for name, frame in (("cities_creation", 0), ("capital_skyline", 100), ("regional_skyline", 200), ("roads_status", 250), ("city_rejoined", 350)):
        capture = {"filename": name + ".png", "width": 640, "height": 360, "sampled_colors": colors,
                   "world_frame": frame, "sha256": hashlib.sha256(image_data).hexdigest()}
        if name == "cities_creation":
            capture.update({"viewpoint": "actual applied CountryScreen", "screen": "huntersgates_countries", "page": "CREATION",
                            "creation": True, "physical_cities": True, "result_status": "draft_applied"})
        else:
            site_name = "regional" if name in ("regional_skyline", "roads_status") else "capital"
            site, geometry = sites[site_name], sites[site_name]["geometry"]
            x, z = geometry["center_x"] - geometry["radius"] * .6, geometry["center_z"] + geometry["radius"] * .9
            y = 128
            dx, dz = geometry["center_x"] - x, geometry["center_z"] - z
            yaw = math.degrees(math.atan2(-dx, dz))
            pitch = -math.degrees(math.atan2(84 - y, math.hypot(dx, dz)))
            capture.update({"viewpoint": "test-only spectator observing unmodified generated city", "site": site_name,
                            "camera_type": "FIRST_PERSON", "country_id": 0, "city_id": 0 if site_name == "capital" else 1,
                            "plan_fingerprint": fingerprint, "observer_position": [x, y, z], "observer_aim": [yaw, pitch]})
            for kind in ("building", "street"):
                capture[kind + "_sample"] = {key: site[kind][key] for key in ("chunk_x", "chunk_z", "sha256")}
            if name == "roads_status":
                capture.update({"road_graph_fingerprint": roads["initial"]["graph"]["fingerprint"],
                                "road_command_count": 2, "road_feedback_received": True})
        result["screenshots"][name] = capture
    return result


class CityEvidenceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.png, cls.colors = framebuffer_png()
        cls.fixture = report_fixture(cls.png, cls.colors)

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.evidence = self.root / "city-evidence"
        self.evidence.mkdir()
        self.result = deepcopy(self.fixture)
        for name in self.result["screenshots"]:
            (self.evidence / (name + ".png")).write_bytes(self.png)
        self.save()

    def save(self):
        (self.evidence / "result.json").write_text(json.dumps(self.result), encoding="utf-8")

    def reject(self, mutation, message=""):
        original = deepcopy(self.result)
        try:
            mutation(self.result)
            self.save()
            with self.assertRaisesRegex(ValueError, message):
                city.verify(self.evidence, "abc123")
        finally:
            self.result = original
            self.save()

    def replace_image(self, data, name="capital_skyline"):
        (self.evidence / (name + ".png")).write_bytes(data)
        self.result["screenshots"][name]["sha256"] = hashlib.sha256(data).hexdigest()
        self.save()

    def test_complete_synthetic_evidence_passes_for_exact_source_only(self):
        self.assertEqual(city.verify(self.evidence, "abc123")["status"], "passed")
        with self.assertRaisesRegex(ValueError, "current source"):
            city.verify(self.evidence, "different")
        # Replace the consulted mapping rather than clearing/restoring the
        # process environment. On Windows, restoring an empty Git config value
        # through putenv deletes it and breaks unrelated later subprocesses.
        with patch.object(city.os, "environ", {**city.os.environ, "GITHUB_SHA": "different"}):
            with self.assertRaisesRegex(ValueError, "current source"):
                city.verify(self.evidence)

    def test_road_graph_is_required_and_cannot_claim_physical_travel(self):
        self.reject(lambda report: report.pop("road_topology"), "Road topology")
        for key, value in (("schema", True), ("schema", 2), ("scope", "driveable"),
                           ("physical_connectivity", "passed"), ("vehicle_driveability", "passed"),
                           ("operational_route_available", True), ("future_claim", "built")):
            with self.subTest(key=key):
                self.reject(lambda report: report["road_topology"].__setitem__(key, value))

    def test_road_publication_and_real_reopen_cannot_be_replaced_by_lazy_replanning(self):
        for publication, key, value in (("initial_publication", "before_spawn", False),
                ("initial_publication", "created_during_load", False), ("initial_publication", "anchor_samples", 91),
                ("reopen_publication", "created_during_load", True), ("reopen_publication", "anchor_samples", 90),
                ("reopen_publication", "anchor_samples", False)):
            with self.subTest(publication=publication, key=key):
                self.reject(lambda report: report["road_topology"][publication].__setitem__(key, value))
        for key in ("new_runtime_objects", "checkpoint_unchanged", "save_rejoin_verified"):
            self.reject(lambda report: report["road_topology"].__setitem__(key, False))
        self.reject(lambda report: report["road_topology"].__setitem__("load_events", 1))
        self.reject(lambda report: report["road_topology"]["reopened"]["graph"]["edges"].pop(), "save/reopen")

    def test_road_native_policy_and_actual_city_admission_are_bound(self):
        for key, value in (("origin", "EXISTING_WORLD_PLAN_ONLY"), ("schema", True), ("native_street_fingerprint", "a" * 64)):
            self.reject(lambda report: report["road_topology"]["initial"].__setitem__(key, value))
        for key, value in (("seed", 3), ("geometryFingerprint", "f" * 64), ("terrainFingerprint", "f" * 64),
                           ("fingerprint", "f" * 64)):
            self.reject(lambda report: report["road_topology"]["initial"]["graph"].__setitem__(key, value))
        self.reject(lambda report: report["road_topology"]["initial"]["graph"]["nodes"][0].__setitem__("admission", "UNSUITABLE"), "admission")
        self.reject(lambda report: report["road_topology"]["initial"]["graph"]["anchors"][0]["anchors"]["north"]["point"].__setitem__("z", 1), "boundary")
        self.reject(lambda report: report["road_topology"]["initial"]["graph"]["anchors"][0]["anchors"]["junction"].__setitem__("nativeStreetCandidate", 1), "boolean")

    def test_road_path_and_connected_topology_are_recomputed(self):
        def disconnect_with_consistent_hash(report):
            road = report["road_topology"]
            graph = road["initial"]["graph"]
            nodes = {node["id"]: node for node in graph["nodes"]}
            edge = next(row for row in graph["edges"] if row["kind"] == "NATIONAL")
            edge["to"] = "city/0/0/west"
            start, end = nodes[edge["from"]]["point"], nodes[edge["to"]]["point"]
            edge["waypoints"] = [start, {"x": end["x"], "z": start["z"]}, end]
            graph["fingerprint"] = graph_fingerprint(graph)
            road["reopened"] = deepcopy(road["initial"])
        self.reject(disconnect_with_consistent_hash, "disconnected")
        self.reject(lambda report: report["road_topology"]["initial_route"].__setitem__("distanceBlocks", 1), "actual|exact graph path")
        self.reject(lambda report: report["road_topology"]["initial_route"]["edgeIds"].reverse(), "exact graph path")
        for key, value in (("state", "BUILT"), ("from", {}), ("to", "city/0/8/junction"), ("alternative", 1)):
            self.reject(lambda report: report["road_topology"]["initial"]["graph"]["edges"][0].__setitem__(key, value))

    def test_road_commands_require_received_permission_zero_feedback_and_capture(self):
        for key, value in (("command_permission_level", 4), ("command_permission_level", False), ("command_count", 1),
                           ("command_results", [True, True]), ("read_only_commands", False), ("status_feedback_received", False),
                           ("route_feedback_received", False), ("pending_construction_feedback_received", False),
                           ("received_feedback", ["Roads ready to drive."])):
            self.reject(lambda report: report["road_topology"].__setitem__(key, value))
        self.reject(lambda report: report["screenshots"].pop("roads_status"), "screenshot")
        for key, value in (("road_graph_fingerprint", "f" * 64), ("road_command_count", True), ("road_feedback_received", False)):
            self.reject(lambda report: report["screenshots"]["roads_status"].__setitem__(key, value), "Road status screenshot")

    def test_physical_support_must_match_the_existing_city_sample(self):
        sample = self.result["cities"]["sites"]["capital"]["building"]
        key = f"{sample['chunk_x']},{sample['chunk_z']}"
        self.reject(lambda report: report["cities"]["physical_city_output"]["chunks"][key]["foundation"].__setitem__(
            "ground_y", sample["ground_y"] + 1), "Physical construction support contradicts")
        self.reject(lambda report: report["cities"]["physical_city_output"].__setitem__(
            "observed_existing_full_results", 15), "exactly the existing city candidate")

    def test_cli_can_verify_downloaded_artifact_without_claiming_order_proof(self):
        output = io.StringIO()
        with patch.object(sys, "argv", ["verify_city_smoke.py", "--evidence", str(self.evidence), "--expected-source", "abc123"]), \
                patch.object(city, "collect") as collect, redirect_stdout(output):
            city.main()
        collect.assert_called_once_with(city.CLIENT, self.evidence)
        self.assertIn("generation-order comparison: not_run", output.getvalue())
        with patch.object(sys, "argv", ["verify_city_smoke.py", "--collect-only", "--evidence", str(self.evidence)]), \
                patch.object(city, "collect") as collect, patch.object(city, "verify") as verify:
            city.main()
        collect.assert_called_once_with(city.CLIENT, self.evidence)
        verify.assert_not_called()

    def test_saved_terrain_policy_and_calibrated_decisions_are_required(self):
        self.assertEqual(self.result["cities"]["terrain"]["fingerprint"],
                         "9e428a6f3e0199449da306f50a9cd7ad3df4bd93951079869c675303b6284556")
        self.reject(lambda report: report["cities"].pop("terrain"), "terrain")

        for key, value in (("policy_version", True), ("policy_version", 2), ("seed", 10), ("seed", 9.0),
                           ("sampled_coordinates", 32), ("sampled_coordinates", True), ("fingerprint", "a" * 64)):
            with self.subTest(key=key, value=value):
                self.reject(lambda report: report["cities"]["terrain"].__setitem__(key, value))
        def suitable_but_uncalibrated(report):
            sample = report["cities"]["terrain"]["decisions"][0]["samples"][0]
            sample.update({"oceanFloorHeight": 67, "surfaceHeight": 67})
            refresh_terrain_hash(report)
        self.reject(suitable_but_uncalibrated, "calibration")

    def test_rejoin_requires_the_exact_new_policy_and_complete_retained_structure_domains(self):
        self.reject(lambda report: report["cities"].pop("generation_policy"), "generation policy")
        for key, value in (("schema", 2), ("policy", "unknown"), ("fingerprint", "f" * 64),
                           ("rejoin_unchanged", False), ("retained_structure_domains", 1),
                           ("retained_structure_domains", True)):
            with self.subTest(field=key, value=value):
                self.reject(lambda report: report["cities"]["generation_policy"].__setitem__(key, value))

    def test_terrain_thresholds_are_recomputed_even_when_claims_and_hashes_agree(self):
        bad_heights = (
            ("wet", [(65, 66)] + [(65, 65)] * 8),
            ("relief", [(64, 64), (77, 77)] + [(65, 65)] * 7),
            ("fill", [(63, 63)] * 9),
            ("cut", [(105, 105)] * 9),
            ("native_levels", [(74, 74), (83, 83)] + [(75, 75)] * 7),
        )
        for label, heights in bad_heights:
            def mutate(report):
                decision = report["cities"]["terrain"]["decisions"][0]
                # Keep RELOCATED/SUITABLE and recompute the claimed SHA, so
                # actual heights must invalidate the metadata-only claim.
                for sample, (floor, surface) in zip(decision["samples"], heights):
                    sample.update({"oceanFloorHeight": floor, "surfaceHeight": surface})
                refresh_terrain_hash(report)
            with self.subTest(reason=label):
                self.reject(mutate)

    def test_terrain_sample_lattice_and_original_seed_geometry_are_independent_checks(self):
        def missing_sample(report):
            report["cities"]["terrain"]["decisions"][0]["samples"].pop()
            refresh_terrain_hash(report)
        def duplicate_sample(report):
            samples = report["cities"]["terrain"]["decisions"][0]["samples"]
            samples[0] = deepcopy(samples[1])
            refresh_terrain_hash(report)
        def off_lattice(report):
            report["cities"]["terrain"]["decisions"][0]["samples"][0]["x"] += 1
            refresh_terrain_hash(report)
        def wrong_original(report):
            report["cities"]["terrain"]["decisions"][0]["originX"] += 16
            refresh_terrain_hash(report)
        for mutate in (missing_sample, duplicate_sample, off_lattice, wrong_original):
            with self.subTest(mutation=mutate.__name__):
                self.reject(mutate)
        self.reject(lambda report: report["cities"]["terrain"]["countries"][0]["bounds"].__setitem__("maxX", 1024))
        self.reject(lambda report: report["cities"]["terrain"]["countries"][0]["cities"][0].__setitem__("x", -79))

    def test_terrain_sample_accounting_cannot_be_refunded_or_replaced_by_claimed_counters(self):
        def omitted_candidate_samples(report):
            terrain = report["cities"]["terrain"]
            terrain["decisions"][0]["sampledCoordinates"] = 23
            terrain["sampled_coordinates"] = 32
            terrain["sampler_diagnostics"].update({"sampleRequests": 32, "sampledCoordinates": 32, "baseHeightCalls": 64})
            refresh_terrain_hash(report)
        self.reject(omitted_candidate_samples)
        for key, value in (("sampleRequests", 32), ("sampledCoordinates", 32), ("baseHeightCalls", 64),
                           ("baseHeightCalls", True), ("elapsedNanos", -1), ("elapsedNanos", 0.5)):
            with self.subTest(key=key, value=value):
                self.reject(lambda report: report["cities"]["terrain"]["sampler_diagnostics"].__setitem__(key, value))
        self.reject(lambda report: report["cities"]["terrain"].pop("sampler_diagnostics"))

    def test_physically_rendered_samples_cannot_replace_saved_site_admission(self):
        def reject_regional(report):
            terrain = report["cities"]["terrain"]
            regional = terrain["decisions"][1]
            regional.update({"candidateIndex": -1, "sampledCoordinates": 25,
                             "outcome": "UNSUITABLE", "reason": "NO_SUITABLE_CANDIDATE"})
            regional["samples"][0].update({"oceanFloorHeight": 63, "surfaceHeight": 64})
            terrain["sampled_coordinates"] = 49
            terrain["sampler_diagnostics"].update({"sampleRequests": 49, "sampledCoordinates": 49, "baseHeightCalls": 98})
            refresh_terrain_hash(report)
        self.reject(reject_regional, "Both rendered city sites")

    def test_actual_rejoin_requires_matching_terrain_fingerprint_and_no_resurvey(self):
        for key, value in (("terrain_unchanged", False), ("terrain_unchanged", 1),
                           ("terrain_resampled", True), ("terrain_resampled", 0), ("terrain_fingerprint", "c" * 64)):
            with self.subTest(key=key, value=value):
                self.reject(lambda report: report["cities"]["rejoin"].__setitem__(key, value), "saved terrain decisions")
        self.reject(lambda report: report["cities"]["rejoin"].pop("terrain_resampled"), "saved terrain decisions")

    def test_historical_preterrain_contract_requires_its_own_matching_verifier(self):
        self.result["source_commit"] = "historical-source"
        self.result["cities"].pop("terrain")
        for key in ("terrain_unchanged", "terrain_resampled", "terrain_fingerprint"):
            self.result["cities"]["rejoin"].pop(key)
        self.save()
        with self.assertRaisesRegex(ValueError, "current source"):
            city.verify(self.evidence, "current-source")
        with self.assertRaisesRegex(ValueError, "terrain"):
            city.verify(self.evidence, "historical-source")

    def test_failed_running_wrong_schema_or_current_step_cannot_pass(self):
        for key, value in (("status", "running"), ("status", "failed"), ("status", "not_run"),
                           ("schema", True), ("schema", 2), ("error", "runtime error"), ("current_step", "save world")):
            with self.subTest(key=key, value=value):
                self.reject(lambda report: report.__setitem__(key, value), "current source")

    def test_pinned_runtime_normal_world_and_country_configuration_are_required(self):
        self.reject(lambda report: report.__setitem__("lostcities_version", "1.21-8.4.9"), "pinned")
        for key, value in (("seed", 42), ("seed", 9.0), ("country_count", True),
                           ("country_size", 2048), ("regional_cities", 2), ("preset", "minecraft:flat"),
                           ("folder", "../another-world")):
            with self.subTest(key=key):
                self.reject(lambda report: report["world"].__setitem__(key, value), "world")

    def test_unperformed_checks_cannot_be_promoted_to_success_claims(self):
        for key, value in (("generation_order_comparison", "passed"), ("generation_order_limit", "multiple seeds proved"),
                           ("human_visual_acceptance", "passed"), ("vehicle_driveability", "passed"),
                           ("intercity_connectivity", "passed"), ("fixture", "multi-seed proof"), ("input", "catalog metadata")):
            with self.subTest(key=key):
                self.reject(lambda report: report.__setitem__(key, value), "limitations|fixture")

    def test_missing_or_reordered_apply_geometry_and_save_rejoin_checks_fail(self):
        for missing in ("apply country and physical-city choices", "capital actual building and street blocks verified",
                        "regional actual building and street blocks verified", "outside footprint denies native city generation",
                        "reopen exact saved city world", "rejoin preserves all generated block hashes", "final city server fully closed"):
            with self.subTest(missing=missing):
                self.reject(lambda report: report["checks"].remove(missing), "behavior check")
        self.reject(lambda report: report["checks"].reverse(), "order")

    def test_explicit_chunk_work_is_bounded_and_all_rejoin_requests_are_counted(self):
        for key, value in (("explicit_chunk_requests", 105), ("explicit_chunk_requests", 19),
                           ("explicit_chunk_requests", True), ("explicit_chunk_request_limit", 200),
                           ("chunk_request_scope", "all server chunks")):
            with self.subTest(key=key, value=value):
                self.reject(lambda report: report.__setitem__(key, value), "request|bound")
        self.reject(lambda report: report["cities"]["sites"]["capital"].__setitem__("candidate_requests", 50), "candidate")

    def test_native_noncity_candidates_preserve_two_real_samples_and_counted_full_requests(self):
        # Five skipped candidates plus a real building and street consume all
        # seven site requests; skips neither replace samples nor refund work.
        self.result["cities"]["sites"]["capital"]["native_noncity_candidates"] = 5
        self.save()
        self.assertEqual(city.verify(self.evidence, "abc123")["explicit_chunk_requests"], 20)
        for value in (-1, 6, True, 1.5):
            with self.subTest(value=value):
                self.reject(lambda report: report["cities"]["sites"]["capital"].__setitem__("native_noncity_candidates", value),
                            "native_noncity_candidates")
        self.reject(lambda report: report["cities"]["sites"]["capital"].pop("native_noncity_candidates"),
                    "native_noncity_candidates")
        self.reject(lambda report: report.__setitem__("explicit_chunk_requests", 15), "request accounting")
        self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__("native_city", False),
                    "generated native city")

    def test_exact_stable_country_city_geometry_and_plan_fingerprint_are_required(self):
        for key, value in (("country_id", True), ("city_id", 1), ("center_x", 17), ("radius", 100),
                           ("capital", 1), ("chunk_bounds", [-5, -6, 6, 5])):
            with self.subTest(key=key):
                self.reject(lambda report: report["cities"]["sites"]["capital"]["geometry"].__setitem__(key, value), "geometry|footprint")
        self.reject(lambda report: report["cities"].__setitem__("plan_fingerprint", "a" * 64), "fingerprint")
        self.reject(lambda report: report["cities"]["sites"].pop("regional"), "regional")

    def test_block_measurements_cover_the_entire_exact_slab_with_strict_counts(self):
        for key, value in (("block_count", 256), ("block_count", True), ("min_y", 64),
                           ("max_y", 320), ("floors", -1), ("height_span", 100)):
            with self.subTest(key=key):
                self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__(key, value), "capital")
        for block, value in (("minecraft:air", -1), ("minecraft:air", 1.5), ("minecraft:air", True), ("not a block", 1)):
            with self.subTest(block=block, value=value):
                self.reject(lambda report: report["cities"]["sites"]["capital"]["building"]["block_counts"].__setitem__(block, value), "block")
        self.reject(lambda report: report["cities"]["sites"]["capital"]["building"]["block_counts"].pop("minecraft:glass"), "volume")

    def test_native_building_metadata_alone_cannot_pass_without_physical_blocks(self):
        def terrain_only(report):
            sample = report["cities"]["sites"]["capital"]["building"]
            sample.update({"block_counts": {"minecraft:stone": sample["block_count"]}, "manufactured_blocks": 0,
                           "glass_blocks": 0, "height_span": 0})
        self.reject(terrain_only, "manufactured blocks")
        for key, value in (("native_city", False), ("native_building", None), ("ruin_level", 80), ("explosions", 1), ("height_span", 7)):
            with self.subTest(key=key):
                self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__(key, value), "native|vertical")

    def test_manufactured_and_glass_totals_are_recomputed_from_block_ids(self):
        for key, value in (("manufactured_blocks", 128), ("glass_blocks", 8)):
            with self.subTest(key=key):
                self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__(key, value), "counters")
        def no_glass(report):
            sample = report["cities"]["sites"]["regional"]["building"]
            count = sample["block_counts"].pop("minecraft:glass")
            sample["block_counts"]["minecraft:white_concrete"] += count
            sample["glass_blocks"] = 0
        self.reject(no_glass, "glass")

    def test_street_requires_paving_same_column_clearance_and_a_through_line(self):
        for key, value in (("paved_columns", 127), ("clear_paved_columns", 95), ("through_paved_lines", 0),
                           ("clearance_blocks", 2), ("clearance_blocks", True), ("native_building", "building1")):
            with self.subTest(key=key):
                self.reject(lambda report: report["cities"]["sites"]["regional"]["street"].__setitem__(key, value), "street")
        def disjoint_or_impossible(report):
            sample = report["cities"]["sites"]["capital"]["street"]
            sample.update({"paved_columns": 128, "clear_paved_columns": 129})
        self.reject(disjoint_or_impossible, "clear_paved_columns")
        def insufficient_cells_for_lines(report):
            report["cities"]["sites"]["capital"]["street"].update({"paved_columns": 256, "clear_paved_columns": 200, "through_paved_lines": 32})
        self.reject(insufficient_cells_for_lines, "impossible")

    def test_street_counters_cannot_claim_paving_or_air_missing_from_block_scan(self):
        def no_paving(report):
            sample = report["cities"]["sites"]["capital"]["street"]
            sample.update({"block_counts": {"minecraft:air": sample["block_count"]}, "manufactured_blocks": 0, "height_span": 0})
        self.reject(no_paving, "physical paving")
        def no_air(report):
            sample = report["cities"]["sites"]["capital"]["street"]
            sample["block_counts"] = {"minecraft:smooth_stone": sample["block_count"]}
            sample["manufactured_blocks"] = sample["block_count"]
        self.reject(no_air, "physical paving and air")
        def hash_omits_third_clearance_block(report):
            sample = report["cities"]["sites"]["capital"]["street"]
            sample["max_y"] -= 1
            sample["block_count"] -= 256
            sample["block_counts"]["minecraft:air"] -= 256
        self.reject(hash_omits_third_clearance_block, "three-block clearance")

    def test_whole_chunk_containment_and_candidate_search_reject_partial_negative_edges(self):
        # Regional chunk-19 spans -304..-289 and crosses the square's right edge at-293.
        self.reject(lambda report: report["cities"]["sites"]["regional"]["building"].__setitem__("chunk_x", -19), "wholly inside")
        # Capital chunk-12 starts at-192, one block beyond the left edge at-191.
        self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__("chunk_x", -12), "wholly inside")
        self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__("chunk_x", -1), "candidate search")
        self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__("chunk_x", -2**31), "bounded integer")

    def test_building_and_street_must_be_distinct_actual_chunks(self):
        def same_chunk(report):
            site = report["cities"]["sites"]["capital"]
            site["street"].update({key: site["building"][key] for key in ("chunk_x", "chunk_z")})
        self.reject(same_chunk, "distinct")

    def test_outside_sample_is_an_actual_denial_outside_all_footprints(self):
        for key, value in (("native_city", True), ("native_building", "building1"), ("city_factor", 1), ("city_factor", False)):
            with self.subTest(key=key):
                self.reject(lambda report: report["cities"]["outside"].__setitem__(key, value), "Outside")
        self.reject(lambda report: report["cities"]["outside"].update({"chunk_x": -6, "chunk_z": 5}), "inside an approved")
        self.reject(lambda report: report["cities"]["outside"].__setitem__("chunk_x", 10000), "bounded fixed-seed")

    def test_save_rejoin_requires_same_world_profile_geometry_and_all_five_hashes(self):
        for key, value in (("profile_unchanged", 1), ("geometry_unchanged", False), ("hashes_unchanged", False),
                           ("world_folder", "different-world"), ("profile", "default"), ("plan_fingerprint", "b" * 64)):
            with self.subTest(key=key):
                self.reject(lambda report: report["cities"]["rejoin"].__setitem__(key, value), "save/rejoin")
        self.reject(lambda report: report["cities"]["rejoin"]["hashes"].pop("outside"), "all five")
        self.reject(lambda report: report["cities"]["rejoin"]["hashes"].__setitem__("regional_street", "c" * 64), "all five")
        self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__("hash_scope", "native metadata only"), "hash scope")
        self.reject(lambda report: report["cities"]["sites"]["capital"]["building"].__setitem__("sha256", "0" * 64), "SHA-256")

    def test_creation_capture_must_show_the_actual_applied_toggle(self):
        for key, value in (("screen", "mockup"), ("page", "OVERVIEW"), ("creation", 1),
                           ("physical_cities", False), ("result_status", "loaded"), ("world_frame", 1)):
            with self.subTest(key=key):
                self.reject(lambda report: report["screenshots"]["cities_creation"].__setitem__(key, value), "creation screenshot")

    def test_skyline_frames_reference_the_same_sites_chunks_and_hashes(self):
        for key, value in (("city_id", True), ("country_id", 1), ("site", "regional"), ("camera_type", "THIRD_PERSON_BACK"),
                           ("plan_fingerprint", "a" * 64), ("world_frame", 0)):
            with self.subTest(key=key):
                self.reject(lambda report: report["screenshots"]["capital_skyline"].__setitem__(key, value), "skyline|captures")
        self.reject(lambda report: report["screenshots"]["capital_skyline"]["building_sample"].__setitem__("sha256", "b" * 64), "measured")
        self.reject(lambda report: report["screenshots"]["city_rejoined"]["street_sample"].__setitem__("chunk_x", 0), "measured")

    def test_observer_coordinates_are_finite_and_actually_face_the_recorded_city(self):
        self.reject(lambda report: report["screenshots"]["capital_skyline"].__setitem__("observer_position", [0, 128, 0]), "observer")
        self.reject(lambda report: report["screenshots"]["capital_skyline"].__setitem__("observer_aim", [0, 0]), "observer")
        self.reject(lambda report: report["screenshots"]["capital_skyline"].__setitem__("observer_position", [True, 128, 0]), "finite")
        self.reject(lambda report: report["screenshots"]["capital_skyline"].__setitem__("observer_aim", [float("nan"), 0]), "Non-finite")

    def test_missing_capture_and_unexpected_path_are_rejected(self):
        self.reject(lambda report: report["screenshots"].pop("regional_skyline"), "screenshot")
        self.reject(lambda report: report["screenshots"]["capital_skyline"].__setitem__("filename", "../outside.png"), "path")

    def test_symlink_capture_is_rejected(self):
        image = self.evidence / "capital_skyline.png"
        image.unlink()
        target = self.root / "outside.png"
        target.write_bytes(self.png)
        try:
            image.symlink_to(target)
        except OSError as error:
            if getattr(error, "winerror", None) == 1314:
                self.skipTest("Windows does not grant this process symbolic-link creation privilege.")
            raise
        with self.assertRaisesRegex(ValueError, "regular evidence"):
            city.verify(self.evidence, "abc123")

    def test_screenshot_hash_dimensions_and_real_colors_must_match(self):
        self.reject(lambda report: report["screenshots"]["capital_skyline"].__setitem__("sha256", "a" * 64), "hash")
        for key, value in (("width", 641), ("height", 360.0), ("sampled_colors", 33), ("sampled_colors", True)):
            with self.subTest(key=key):
                self.reject(lambda report: report["screenshots"]["capital_skyline"].__setitem__(key, value), "decoded PNG")
        blank, count = framebuffer_png(blank=True)
        self.assertEqual(count, 1)
        self.replace_image(blank)
        with self.assertRaisesRegex(ValueError, "Blank PNG"):
            city.verify(self.evidence, "abc123")

    def test_multicolor_fog_is_not_a_rendered_world_scene(self):
        for channels, filtered in ((3, False), (4, True)):
            with self.subTest(channels=channels, filtered=filtered):
                fog, count = framebuffer_png(channels=channels, filtered=filtered, flat="fog")
                self.assertGreater(count, 32)
                with self.assertRaisesRegex(ValueError, "fog|horizontal scene structure"):
                    city.png_measurements(fog)

    def test_creation_dashboard_requires_real_distributed_contrast_only_for_creation(self):
        flat, count = framebuffer_png(flat="distributed")
        self.assertEqual(count, 5)
        self.assertEqual(city.png_measurements(flat, dashboard=True), (640, 360, count))
        with self.assertRaisesRegex(ValueError, "Blank PNG"):
            city.png_measurements(flat)
        self.replace_image(flat, "cities_creation")
        self.result["screenshots"]["cities_creation"]["sampled_colors"] = count
        self.save()
        self.assertEqual(city.verify(self.evidence, "abc123")["status"], "passed")
        self.replace_image(flat, "capital_skyline")
        self.result["screenshots"]["capital_skyline"]["sampled_colors"] = count
        self.save()
        with self.assertRaisesRegex(ValueError, "Blank PNG"):
            city.verify(self.evidence, "abc123")

    def test_creation_dashboard_rejects_blank_and_localized_contrast(self):
        for data in (framebuffer_png(blank=True)[0], framebuffer_png(flat="localized")[0]):
            with self.assertRaisesRegex(ValueError, "distributed actual pixel contrast"):
                city.png_measurements(data, dashboard=True)

    def test_actual_png_pixels_not_header_or_claimed_color_metadata_are_required(self):
        self.replace_image(self.png[:-12])
        with self.assertRaisesRegex(ValueError, "Incomplete PNG"):
            city.verify(self.evidence, "abc123")
        corrupt = bytearray(self.png)
        corrupt[corrupt.index(b"IDAT") + 8] ^= 1
        self.replace_image(corrupt)
        with self.assertRaisesRegex(ValueError, "CRC"):
            city.verify(self.evidence, "abc123")
        self.replace_image(self.png + b"trailing bytes")
        with self.assertRaisesRegex(ValueError, "trailing data"):
            city.verify(self.evidence, "abc123")

    def test_png_decompression_and_dimensions_are_bounded(self):
        signature = b"\x89PNG\r\n\x1a\n"
        huge_header = struct.pack(">IIBBBBB", 2**31, 360, 8, 2, 0, 0, 0)
        huge = signature + png_chunk(b"IHDR", huge_header) + png_chunk(b"IDAT", zlib.compress(b"")) + png_chunk(b"IEND", b"")
        with self.assertRaisesRegex(ValueError, "dimensions"):
            city.png_measurements(huge)
        header = struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0)
        expanded = bytes(360 * (640 * 3 + 1) + 10)
        overflow = signature + png_chunk(b"IHDR", header) + png_chunk(b"IDAT", zlib.compress(expanded)) + png_chunk(b"IEND", b"")
        with self.assertRaisesRegex(ValueError, "bounded dimensions"):
            city.png_measurements(overflow)
        invalid_filter = bytearray(360 * (640 * 3 + 1))
        invalid_filter[0] = 5
        invalid = signature + png_chunk(b"IHDR", header) + png_chunk(b"IDAT", zlib.compress(invalid_filter)) + png_chunk(b"IEND", b"")
        with self.assertRaisesRegex(ValueError, "row filter"):
            city.png_measurements(invalid)

    def test_png_decoder_handles_actual_rgb_rgba_and_all_standard_row_filters(self):
        self.assertEqual(city.png_measurements(self.png), (640, 360, self.colors))
        for channels in (3, 4):
            with self.subTest(channels=channels):
                filtered, colors = framebuffer_png(channels=channels, filtered=True)
                self.assertEqual(city.png_measurements(filtered), (640, 360, colors))

    def test_duplicate_json_fields_nonfinite_values_and_oversized_reports_are_rejected(self):
        path = self.evidence / "result.json"
        text = path.read_text().replace('"schema": 1', '"schema": 1, "schema": 1', 1)
        path.write_text(text)
        with self.assertRaisesRegex(ValueError, "Duplicate JSON"):
            city.verify(self.evidence, "abc123")
        path.write_text(" " * 16_000_001)
        with self.assertRaisesRegex(ValueError, "file size"):
            city.verify(self.evidence, "abc123")
        self.save()
        self.reject(lambda report: report.__setitem__("world_frames", float("inf")), "Non-finite")

    def test_city_diagnostics_are_parameterized_bounded_and_scrubbed(self):
        logs = self.root / "logs"
        logs.mkdir()
        (logs / "latest.log").write_text("old line\n" * 50000 + "access_token=secret-value --accessToken, game-token admin@example.com 127.0.0.1\n")
        crashes = self.root / "crash-reports"
        crashes.mkdir()
        for index in range(5):
            (crashes / f"crash-{index}.txt").write_text("refresh_token=refresh-secret user@example.com\n")
        (self.root / "accounts.json").write_text("never copy accounts")
        saves = self.root / "saves"
        saves.mkdir()
        (saves / "private-world.dat").write_text("never copy worlds")
        city.collect(self.root, self.evidence)
        diagnostic = self.evidence / "diagnostic-latest.log.txt"
        text = diagnostic.read_text()
        self.assertLessEqual(diagnostic.stat().st_size, 270000)
        for private in ("secret-value", "game-token", "admin@example.com", "127.0.0.1"):
            self.assertNotIn(private, text)
        retained = list(self.evidence.glob("diagnostic-crash-*.txt.txt"))
        self.assertEqual(len(retained), 3)
        self.assertTrue(all("refresh-secret" not in path.read_text() for path in retained))
        self.assertFalse((self.evidence / "accounts.json").exists())
        self.assertFalse((self.evidence / "saves").exists())


if __name__ == "__main__":
    unittest.main()
