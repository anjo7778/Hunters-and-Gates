"""Verify the bounded, fixed-seed native city run and its saved/reopened samples.

This is an evidence gate, not a claim of human visual approval, vehicle clearance,
intercity roads, multiple seeds, or reversed chunk generation order. PNG pixels
are decoded here; block measurements come from the server's bounded FULL scans.

This contract requires the saved terrain policy and the calibrated seed 9 world.
Historical pre-terrain evidence (including seed 4781901) must be checked with the
verifier at its own source revision; it cannot establish a current terrain pass.
"""
from pathlib import Path
import argparse
from datetime import datetime
import hashlib
import json
import math
import os
import re
import struct
import zlib

from verify_client_smoke import collect as collect_client_diagnostics
from city_terrain_evidence import validate_terrain
from verify_city_terrain_audit import validate_generation_policy
from city_physical_evidence import validate_physical_output
from road_topology_evidence import validate_road_topology

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/city-test-world"
EVIDENCE = CLIENT / "city-evidence"
PROFILE = "huntersgates_modern_v1"
LOST_CITIES_VERSION = "1.21-8.4.8"
SEED = 9
MAX_CHUNK_REQUESTS = 104
HASH_SCOPE = "all block registry IDs in the recorded 16x16 chunk/Y slab, ordered y/z/x; mutable state properties excluded"
ORDER_LIMIT = "one world plus same-world save/rejoin; capital can generate during native spawn preparation"
CHUNK_SCOPE = "only fixture FULL requests; ordinary spawn preparation and client render-distance loading are separate"
FINGERPRINT = "4c0b3523ae6a5aafe7f40e99a6b1535a9f965b7b4523e00ef56e521822de1db3"
TERRAIN_FINGERPRINT = "9e428a6f3e0199449da306f50a9cd7ad3df4bd93951079869c675303b6284556"
# Fixed regression fixture, independent of the Java generator and submitted JSON.
GEOMETRY = {
    "capital": {"country_id": 0, "city_id": 0, "center_x": -95, "center_z": 89,
                "radius": 96, "capital": True, "chunk_bounds": [-11, 0, -1, 10]},
    "regional": {"country_id": 0, "city_id": 1, "center_x": -357, "center_z": -327,
                 "radius": 64, "capital": False, "chunk_bounds": [-26, -24, -20, -18]},
}
SCREENSHOTS = ("cities_creation", "capital_skyline", "regional_skyline", "roads_status", "city_rejoined")
REQUIRED_CHECKS = (
    "open actual normal world creation",
    "set fixed normal-noise seed and disposable observation rules",
    "edit country and regional-site counts",
    "enable physical cities through real toggle",
    "apply country and physical-city choices",
    "cities_creation screenshot saved",
    "create actual configured world",
    "actual singleplayer world joined",
    "verify active country plan and native profile",
    "capital actual building and street blocks verified",
    "capital city chunks and observer synchronized",
    "capital_skyline screenshot saved",
    "regional actual building and street blocks verified",
    "regional city chunks and observer synchronized",
    "regional_skyline screenshot saved",
    "outside footprint denies native city generation",
    "verify every actual city foundation and adjoining terrain column",
    "checkpoint actual generated blocks before save",
    "inspect automatic road topology with real permission-zero commands",
    "actual road status and planned route feedback received",
    "roads_status screenshot saved",
    "save and close actual city world",
    "city server fully closed",
    "reopen exact saved city world",
    "saved city world joined",
    "rejoin preserves native profile and country geometry",
    "rejoin preserves automatic road graph and planned route",
    "rejoin preserves all generated block hashes",
    "rejoined city chunks and observer synchronized",
    "city_rejoined screenshot saved",
    "city evidence complete",
    "clean city client shutdown",
    "final city server fully closed",
)
SHA256 = re.compile(r"[0-9a-f]{64}\Z")
BLOCK_ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, low, high, context):
    require(type(value) is int and low <= value <= high, context + " must be a bounded integer.")
    return value


def mapping(value, context):
    require(type(value) is dict, context + " must be an object.")
    return value


def digest(value, context):
    require(type(value) is str and SHA256.fullmatch(value) is not None and value != "0" * 64,
            context + " must be a nonempty SHA-256 digest.")
    return value


def finite_vector(value, length, context):
    require(type(value) is list and len(value) == length
            and all(type(v) in (int, float) and math.isfinite(v) for v in value),
            context + " must contain finite coordinates.")
    return value


def _read_file(path, minimum, maximum):
    require(not path.is_symlink() and path.is_file(), "Missing regular evidence file: " + path.name)
    require(minimum <= path.stat().st_size <= maximum, "Invalid evidence file size: " + path.name)
    with path.open("rb") as stream:
        data = stream.read(maximum + 1)
    require(minimum <= len(data) <= maximum, "Invalid evidence file size: " + path.name)
    return data


def _unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON evidence field: " + key)
        result[key] = value
    return result


def _invalid_constant(value):
    raise ValueError("Non-finite JSON evidence value: " + value)


def _paeth(left, up, upper_left):
    prediction = left + up - upper_left
    distances = (abs(prediction - left), abs(prediction - up), abs(prediction - upper_left))
    return (left, up, upper_left)[distances.index(min(distances))]


def png_measurements(data, *, dashboard=False):
    """Decode bounded PNGs; independently measure creation-screen contrast when requested."""
    require(data[:8] == b"\x89PNG\r\n\x1a\n", "Invalid PNG signature.")
    offset, dimensions, compressed, ended = 8, None, bytearray(), False
    idat_seen, idat_ended = False, False
    while offset < len(data):
        require(offset + 12 <= len(data), "Truncated PNG chunk.")
        length = struct.unpack_from(">I", data, offset)[0]
        kind = data[offset + 4:offset + 8]
        end = offset + 12 + length
        require(end <= len(data), "Truncated PNG data.")
        payload = data[offset + 8:end - 4]
        crc = struct.unpack_from(">I", data, end - 4)[0]
        require(zlib.crc32(kind + payload) & 0xffffffff == crc, "PNG CRC does not match its pixels.")
        if dimensions is None:
            require(kind == b"IHDR" and length == 13, "PNG must begin with a valid IHDR.")
            width, height, bits, color, compression, filtering, interlace = struct.unpack(">IIBBBBB", payload)
            require(640 <= width <= 4096 and 360 <= height <= 2160 and width * height <= 8_847_360,
                    "PNG framebuffer dimensions are outside the capture bounds.")
            require(bits == 8 and color in (2, 6) and (compression, filtering, interlace) == (0, 0, 0),
                    "Unsupported PNG framebuffer encoding.")
            dimensions = (width, height, 3 if color == 2 else 4)
        elif kind == b"IHDR":
            raise ValueError("Duplicate PNG IHDR.")
        elif kind == b"IDAT":
            require(not idat_ended, "Nonconsecutive PNG image chunks.")
            idat_seen = True
            compressed.extend(payload)
        elif kind == b"IEND":
            require(length == 0 and idat_seen and end == len(data), "Invalid PNG ending or trailing data.")
            ended = True
            break
        else:
            require(kind[0] & 32 != 0 or kind == b"PLTE", "Unknown critical PNG chunk.")
            if idat_seen:
                idat_ended = True
        offset = end
    require(ended and dimensions is not None, "Incomplete PNG framebuffer.")
    width, height, channels = dimensions
    stride = width * channels
    expected = height * (stride + 1)
    try:
        inflater = zlib.decompressobj()
        pixels = inflater.decompress(compressed, expected + 1)
    except zlib.error as error:
        raise ValueError("Invalid compressed PNG pixels.") from error
    require(len(pixels) == expected and inflater.eof and not inflater.unused_data and not inflater.unconsumed_tail,
            "PNG pixel data does not match its bounded dimensions.")
    previous, colors = bytearray(stride), set()
    sampled_rows = structured_rows = 0
    minimum, maximum, palette = [255] * 48, [0] * 48, set()
    for y in range(height):
        start = y * (stride + 1)
        mode = pixels[start]
        require(0 <= mode <= 4, "Unknown PNG row filter.")
        row = bytearray(pixels[start + 1:start + 1 + stride])
        if mode:
            for index in range(stride):
                left = row[index - channels] if index >= channels else 0
                up = previous[index]
                upper_left = previous[index - channels] if index >= channels else 0
                predictor = left if mode == 1 else up if mode == 2 else (left + up) // 2 if mode == 3 else _paeth(left, up, upper_left)
                row[index] = (row[index] + predictor) & 255
        if y % 11 == 0:
            sampled_rows += 1
            previous_sample, horizontal_edge = None, False
            for x in range(0, width, 11):
                sample = bytes(row[x * channels:(x + 1) * channels])
                colors.add(sample)
                if previous_sample is not None:
                    horizontal_edge |= any(abs(sample[c] - previous_sample[c]) >= 16 for c in range(3))
                previous_sample = sample
            structured_rows += horizontal_edge
        if dashboard and y % 2 == 0:
            for x in range(0, width, 2):
                r, g, b = row[x * channels:x * channels + 3]
                if len(palette) < 5:
                    palette.add((r, g, b))
                luma = (299 * r + 587 * g + 114 * b) // 1000
                cell = (y * 6 // height) * 8 + x * 8 // width
                minimum[cell] = min(minimum[cell], luma)
                maximum[cell] = max(maximum[cell], luma)
        previous = row
    if dashboard:
        cells = [i for i in range(48) if maximum[i] - minimum[i] >= 48]
        require(len(palette) >= 5 and len(cells) >= 6
                and len({i // 8 for i in cells}) >= 2 and len({i % 8 for i in cells}) >= 2,
                "Blank PNG dashboard lacks distributed actual pixel contrast.")
    else:
        require(len(colors) > 32, "Blank PNG framebuffer lacks actual sampled colors.")
        require(structured_rows >= max(2, (sampled_rows + 11) // 12),
                "PNG framebuffer contains only fog or lacks distributed horizontal scene structure.")
    return width, height, len(colors)


def _paving(block):
    return (block.endswith(("_concrete", "_terracotta")) or "smooth_stone" in block
            or "smooth_quartz" in block or block in {"minecraft:bricks", "minecraft:stone_bricks", "minecraft:quartz_block"})


def _manufactured(block):
    return (_paving(block) or any(part in block for part in ("glass", "_planks", "iron_bars", "_stairs", "_bricks", "quartz"))
            or block == "minecraft:bricks")


def _inside(sample, geometry):
    x, z = sample["chunk_x"] * 16, sample["chunk_z"] * 16
    cx, cz, radius = (geometry[field] for field in ("center_x", "center_z", "radius"))
    return (-512 <= x <= x + 15 < 512 and -512 <= z <= z + 15 < 512
            and cx - radius <= x <= x + 15 <= cx + radius
            and cz - radius <= z <= z + 15 <= cz + radius)


def _sample(value, kind, context):
    sample = mapping(value, context)
    for field in ("chunk_x", "chunk_z"):
        integer(sample.get(field), -1_875_000, 1_874_999, context + "." + field)
    min_y = integer(sample.get("min_y"), -64, 319, context + ".min_y")
    max_y = integer(sample.get("max_y"), min_y, min(319, min_y + 127), context + ".max_y")
    ground = integer(sample.get("ground_y"), -64, 319, context + ".ground_y")
    floors = integer(sample.get("floors"), 0, 64, context + ".floors")
    integer(sample.get("ruin_level"), -1, 319, context + ".ruin_level")
    integer(sample.get("explosions"), 0, 4096, context + ".explosions")
    volume = 256 * (max_y - min_y + 1)
    require(integer(sample.get("block_count"), 256, 32768, context + ".block_count") == volume,
            context + " block count does not cover the full chunk slab.")
    counts = mapping(sample.get("block_counts"), context + ".block_counts")
    require(0 < len(counts) <= 4096, context + " lacks actual block measurements.")
    for block, count in counts.items():
        require(BLOCK_ID.fullmatch(block) is not None, context + " has an invalid block registry ID.")
        integer(count, 1, volume, context + ".block_counts[" + block + "]")
    require(sum(counts.values()) == volume, context + " block counts do not cover the exact scanned volume.")
    manufactured = integer(sample.get("manufactured_blocks"), 0, volume, context + ".manufactured_blocks")
    glass = integer(sample.get("glass_blocks"), 0, volume, context + ".glass_blocks")
    require(manufactured == sum(count for block, count in counts.items() if _manufactured(block))
            and glass == sum(count for block, count in counts.items() if "glass" in block),
            context + " manufactured/glass counters disagree with actual block counts.")
    span = integer(sample.get("height_span"), 0, max_y - min_y + 1, context + ".height_span")
    require((span > 0) == (manufactured > 0), context + " manufactured height span is inconsistent.")
    paved = integer(sample.get("paved_columns"), 0, 256, context + ".paved_columns")
    clear = integer(sample.get("clear_paved_columns"), 0, paved, context + ".clear_paved_columns")
    lines = integer(sample.get("through_paved_lines"), 0, 32, context + ".through_paved_lines")
    # N full rows/columns require at least 16*N-floor(N*N/4) distinct cells.
    require(clear >= 16 * lines - (lines * lines // 4), context + " has impossible clear paved line counts.")
    require(type(sample.get("clearance_blocks")) is int and sample["clearance_blocks"] == 3,
            context + " must measure three air blocks over each clear paved column.")
    digest(sample.get("sha256"), context + ".sha256")
    require(sample.get("hash_scope") == HASH_SCOPE, context + " has an unsupported block hash scope.")
    if kind == "outside":
        require(sample.get("native_city") is False and sample.get("native_building") is None
                and type(sample.get("city_factor")) in (int, float) and sample["city_factor"] == 0,
                "Outside footprint must deny native city and building generation.")
        require(min_y == max(-64, ground - 2) and max_y == min(319, ground + 32),
                "Outside footprint sample must cover the recorded terrain slab.")
    else:
        require(sample.get("native_city") is True and sample["ruin_level"] == -1 and sample["explosions"] == 0,
                context + " must be a generated native city without native ruins or explosions.")
        if kind == "building":
            require(type(sample.get("native_building")) is str and 0 < len(sample["native_building"]) <= 256
                    and manufactured >= 128 and glass >= 8 and span >= 8,
                    context + " lacks a native building with manufactured blocks, glass, and vertical extent.")
            require(min_y == ground + 1 and max_y == min(319, ground + min(96, max(24, floors * 6 + 12))),
                    context + " must scan actual building geometry above ground.")
        else:
            require(sample.get("native_building") is None and paved >= 128 and clear >= 96 and lines >= 1,
                    context + " lacks a paved street with continuous clear columns.")
            require(min_y == ground - 2 and max_y == ground + 10,
                    context + " street hash must include its three-block clearance.")
            paving_blocks = sum(count for block, count in counts.items() if _paving(block))
            air_blocks = sum(counts.get(block, 0) for block in ("minecraft:air", "minecraft:cave_air", "minecraft:void_air"))
            require(paving_blocks >= paved and air_blocks >= clear * 3,
                    context + " lacks enough physical paving and air for the reported street columns.")
    return sample


def _capture(evidence, value, name):
    capture = mapping(value, name)
    require(capture.get("filename") == name + ".png", "Unexpected screenshot path in city evidence.")
    modern_creation = name == "creation"
    if modern_creation:
        require(capture.get("view") == "CountryScreen" and capture.get("screen") == "huntersgates_countries"
                and capture.get("page") == "CREATION" and capture.get("creation") is True
                and capture.get("physical_cities") is True and capture.get("result_status") == "draft_applied"
                and type(capture.get("world_frame")) is int and capture["world_frame"] == 0,
                "Modern creation screenshot must show the actual applied native CountryScreen before world rendering.")
    data = _read_file(evidence / capture["filename"], 1000, 4_000_000)
    require(hashlib.sha256(data).hexdigest() == digest(capture.get("sha256"), name + ".sha256"),
            "City screenshot does not match its recorded hash.")
    # The modern, ferry and order gates share this authenticated creation frame.
    # A dashboard flag on a world, terminal or vehicle capture cannot opt it in.
    width, height, colors = png_measurements(data, dashboard=modern_creation
            or name in {"cities_creation", "forward_creation", "reverse_creation"})
    require(type(capture.get("width")) is int and type(capture.get("height")) is int
            and (capture["width"], capture["height"]) == (width, height)
            and type(capture.get("sampled_colors")) is int and capture["sampled_colors"] == colors,
            "City screenshot dimensions or sampled colors disagree with decoded PNG pixels.")
    return capture



def _terrain(value, geometry_fingerprint):
    """Bind independently checked saved decisions to the calibrated rendered sites."""
    terrain = mapping(value, "City terrain")
    require(type(terrain.get("policy_version")) is int and terrain["policy_version"] == 1,
            "City terrain must identify the saved policy version.")
    require(type(terrain.get("seed")) is int and terrain["seed"] == SEED,
            "City terrain seed must match the actual fixed-seed world.")
    digest(terrain.get("fingerprint"), "City terrain fingerprint")
    integer(terrain.get("sampled_coordinates"), 0, 50, "City terrain measured coordinate count")
    facts = validate_terrain(terrain, expected_seed=SEED,
                             expected_config={"country_count": 1, "country_size": 1024, "regional_cities": 1})
    decisions = {(decision["country_id"], decision["city_id"]): decision for decision in facts["decisions"]}
    require(set(decisions) == {(0, 0), (0, 1)}
            and all(decision["outcome"] in ("READY", "RELOCATED") for decision in decisions.values()),
            "Both rendered city sites must be admitted by their independently checked saved terrain decisions.")
    for geometry in GEOMETRY.values():
        decision = decisions[(geometry["country_id"], geometry["city_id"])]
        require((decision["selected_x"], decision["selected_z"], decision["radius"])
                == (geometry["center_x"], geometry["center_z"], geometry["radius"]),
                "Rendered city geometry must match the saved terrain placement.")
    require(facts["geometry_fingerprint"] == geometry_fingerprint == FINGERPRINT,
            "City terrain country geometry does not match the rendered plan fingerprint.")
    require(facts["fingerprint"] == TERRAIN_FINGERPRINT,
            "City terrain decisions differ from the pinned seed 9 calibration.")
    require(facts["sampled_coordinates"] == terrain["sampled_coordinates"] == 33,
            "City terrain must account for 24 capital and 9 regional coordinate pairs.")
    diagnostics = mapping(terrain.get("sampler_diagnostics"), "City terrain sampler diagnostics")
    for field, expected in {"sampleRequests": 33, "sampledCoordinates": 33, "baseHeightCalls": 66}.items():
        require(type(diagnostics.get(field)) is int and diagnostics[field] == expected,
                "City terrain sampler diagnostics do not account for the actual bounded height queries.")
    integer(diagnostics.get("elapsedNanos"), 0, 1_080_000_000_000, "City terrain sampler elapsedNanos")
    return facts


def collect(client=CLIENT, evidence=EVIDENCE):
    """Use the shared bounded/scrubbed log collector with the isolated city paths."""
    collect_client_diagnostics(client, evidence)


def verify(evidence=EVIDENCE, expected=None):
    evidence = Path(evidence)
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    # Full 256-column original/final terrain and foundation planes are retained
    # for both fixed city footprints, not just the five screenshot samples.
    result = mapping(json.loads(_read_file(evidence / "result.json", 2, 16_000_000),
                                object_pairs_hook=_unique_object, parse_constant=_invalid_constant), "City report")
    require(type(result.get("schema")) is int and result["schema"] == 1
            and result.get("status") == "passed" and result.get("source_commit") == expected
            and "error" not in result and "current_step" not in result,
            "Rendered city run did not pass for the current source commit.")
    require(result.get("lostcities_version") == LOST_CITIES_VERSION, "City runtime is not the pinned Lost Cities version.")
    require(result.get("human_visual_acceptance") == "not_claimed"
            and result.get("generation_order_comparison") == "not_run" and result.get("generation_order_limit") == ORDER_LIMIT
            and result.get("vehicle_driveability") == "not_tested" and result.get("intercity_connectivity") == "not_tested",
            "City evidence must preserve its fixed-seed, generation-order, visual, and road limitations.")
    require(result.get("input") == "synthetic real native-screen clicks and field edits; actual integrated-server world creation and reopening"
            and result.get("fixture") == "one fixed-seed normal-noise survival world; spectator observer and no-random-tick/daylight/weather rules are test-only; no geometry is placed or replaced by the fixture",
            "City evidence must identify the actual fixed-seed native world fixture.")
    try:
        stamp = datetime.fromisoformat(result.get("recorded_at", "").replace("Z", "+00:00"))
        require(stamp.tzinfo is not None, "City evidence timestamp must include its timezone.")
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing valid city evidence timestamp.") from error
    world = mapping(result.get("world"), "World")
    for key, value in {"seed": SEED, "country_count": 1, "country_size": 1024, "regional_cities": 1}.items():
        require(type(world.get(key)) is int and world[key] == value, "City world fixture changed: " + key)
    folder = world.get("folder")
    require(world.get("preset") == "minecraft:normal" and type(folder) is str and 0 < len(folder) <= 128
            and folder not in (".", "..") and not any(c in folder for c in "/\\\x00")
            and all(ord(c) >= 32 for c in folder), "City evidence must identify its actual normal world folder.")
    frames = integer(result.get("world_frames"), 90, 1_000_000, "world_frames")
    require(type(result.get("explicit_chunk_request_limit")) is int and result["explicit_chunk_request_limit"] == MAX_CHUNK_REQUESTS
            and result.get("chunk_request_scope") == CHUNK_SCOPE, "City chunk request bound or scope changed.")
    requests = integer(result.get("explicit_chunk_requests"), 10, MAX_CHUNK_REQUESTS, "explicit_chunk_requests")
    checks = result.get("checks")
    require(type(checks) is list and len(checks) <= 500 and all(type(check) is str for check in checks)
            and set(REQUIRED_CHECKS).issubset(checks), "Missing required city creation, geometry, save/rejoin, or shutdown behavior check.")
    indices = [checks.index(check) for check in REQUIRED_CHECKS]
    require(indices == sorted(indices), "City behavior checkpoints are not in actual creation/save/rejoin order.")
    cities = mapping(result.get("cities"), "Cities")
    require(cities.get("profile") == PROFILE and digest(cities.get("plan_fingerprint"), "City plan") == FINGERPRINT,
            "City profile or fixed-seed country geometry fingerprint changed.")
    terrain = _terrain(cities.get("terrain"), cities["plan_fingerprint"])
    road = validate_road_topology(result.get("road_topology"), terrain)
    generation = mapping(cities.get("generation_policy"), "Saved city generation policy")
    require(set(generation) == {"schema", "policy", "fingerprint", "rejoin_unchanged", "retained_structure_domains"},
            "Saved city generation policy has missing or unexpected evidence fields.")
    validate_generation_policy({key: generation[key] for key in ("schema", "policy", "fingerprint")}, terrain)
    require(generation.get("rejoin_unchanged") is True
            and type(generation.get("retained_structure_domains")) is int and generation["retained_structure_domains"] == 2,
            "Save/rejoin must preserve both complete city structure domains and the exact generation policy before city reads.")
    sites = mapping(cities.get("sites"), "City sites")
    require(set(sites) == set(GEOMETRY), "Exactly one capital and one regional site must be verified.")
    samples, candidate_requests = {}, 0
    for name, expected_geometry in GEOMETRY.items():
        site = mapping(sites[name], name)
        geometry = mapping(site.get("geometry"), name + ".geometry")
        for field in ("country_id", "city_id", "center_x", "center_z", "radius"):
            integer(geometry.get(field), -2**31, 2**31 - 1, name + ".geometry." + field)
        require(type(geometry.get("capital")) is bool and type(geometry.get("chunk_bounds")) is list
                and len(geometry["chunk_bounds"]) == 4 and all(type(v) is int for v in geometry["chunk_bounds"])
                and geometry == expected_geometry, name + " stable identity or approved whole-chunk footprint changed.")
        site_requests = integer(site.get("candidate_requests"), 2, 49, name + ".candidate_requests")
        integer(site.get("native_noncity_candidates"), 0, site_requests - 2, name + ".native_noncity_candidates")
        # Skipped native non-city candidates still consume a FULL request. Two
        # distinct requests must remain for the actual building and street.
        candidate_requests += site_requests
        for kind in ("building", "street"):
            sample = _sample(site.get(kind), kind, name + "." + kind)
            require(_inside(sample, geometry), name + " actual block sample is not wholly inside its approved city and country.")
            require(abs(sample["chunk_x"] - geometry["center_x"] // 16) <= 3
                    and abs(sample["chunk_z"] - geometry["center_z"] // 16) <= 3,
                    name + " actual block sample escaped the bounded candidate search.")
            samples[name + "_" + kind] = sample
        require((site["building"]["chunk_x"], site["building"]["chunk_z"])
                != (site["street"]["chunk_x"], site["street"]["chunk_z"]),
                name + " building and street must be distinct actual chunks.")
    require(requests == candidate_requests + 6, "City request accounting must include outside and all five rejoin FULL requests.")
    physical = validate_physical_output(cities.get("physical_city_output"), terrain,
        reopened_keys={f"{sample['chunk_x']},{sample['chunk_z']}" for sample in samples.values()})
    require(physical["observed_existing_full_results"] == candidate_requests,
            "Physical support capture must reuse exactly the existing city candidate FULL results.")
    for sample in samples.values():
        constructed = physical["protected_chunks"][f"{sample['chunk_x']},{sample['chunk_z']}"]
        require(constructed["native_city"] == sample["native_city"]
                and constructed["native_building"] == (sample["native_building"] is not None)
                and constructed["foundation"]["ground_y"] == sample["ground_y"],
                "Physical construction support contradicts the actual saved city sample.")
    outside = _sample(cities.get("outside"), "outside", "outside")
    require(not any(_inside(outside, geometry) for geometry in GEOMETRY.values()), "Outside probe is inside an approved city footprint.")
    require((outside["chunk_x"], outside["chunk_z"]) == (3, 14), "Outside probe escaped the bounded fixed-seed fixture.")
    samples["outside"] = outside
    rejoin = mapping(cities.get("rejoin"), "City rejoin")
    require(all(rejoin.get(flag) is True for flag in ("profile_unchanged", "geometry_unchanged", "hashes_unchanged"))
            and rejoin.get("profile") == cities["profile"] and rejoin.get("plan_fingerprint") == cities["plan_fingerprint"]
            and rejoin.get("world_folder") == folder, "Actual save/rejoin must preserve the same world, native profile, and city geometry.")
    require(rejoin.get("terrain_unchanged") is True and rejoin.get("terrain_resampled") is False
            and rejoin.get("terrain_fingerprint") == terrain["fingerprint"],
            "Actual save/rejoin must preserve the saved terrain decisions without resampling or relocating sites.")
    hashes = mapping(rejoin.get("hashes"), "City rejoin hashes")
    require(set(hashes) == set(samples) and all(hashes[key] == sample["sha256"] for key, sample in samples.items()),
            "Actual save/rejoin must preserve all five generated block hashes.")
    captures = mapping(result.get("screenshots"), "City screenshots")
    require(set(captures) == set(SCREENSHOTS), "Missing actual city creation, skyline, or rejoin screenshot.")
    previous_frame = -1
    for name in SCREENSHOTS:
        capture = _capture(evidence, captures[name], name)
        frame = integer(capture.get("world_frame"), 0, frames, name + ".world_frame")
        require(frame > previous_frame, "City captures must follow actual creation, capital, regional, and rejoin frames.")
        previous_frame = frame
        if name == "cities_creation":
            require(frame == 0 and capture.get("screen") == "huntersgates_countries"
                    and capture.get("page") == "CREATION" and capture.get("creation") is True
                    and capture.get("physical_cities") is True and capture.get("result_status") == "draft_applied"
                    and capture.get("viewpoint") == "actual applied CountryScreen",
                    "City creation screenshot must show the actual applied native CountryScreen and enabled city choice.")
            continue
        site_name = "regional" if name in ("regional_skyline", "roads_status") else "capital"
        geometry, site = GEOMETRY[site_name], sites[site_name]
        require(frame >= 30 and capture.get("site") == site_name and capture.get("camera_type") == "FIRST_PERSON"
                and type(capture.get("country_id")) is int and capture["country_id"] == geometry["country_id"]
                and type(capture.get("city_id")) is int and capture["city_id"] == geometry["city_id"]
                and capture.get("plan_fingerprint") == FINGERPRINT
                and capture.get("viewpoint") == "test-only spectator observing unmodified generated city",
                "City skyline must identify the actual observed city and unmodified generated scene.")
        if name == "roads_status":
            require(capture.get("road_graph_fingerprint") == road["fingerprint"]
                    and type(capture.get("road_command_count")) is int and capture["road_command_count"] == 2
                    and capture.get("road_feedback_received") is True,
                    "Road status screenshot must retain the actual saved graph and received production command feedback.")
        for kind in ("building", "street"):
            reference = mapping(capture.get(kind + "_sample"), name + "." + kind + "_sample")
            require(all(type(reference.get(key)) is int for key in ("chunk_x", "chunk_z"))
                    and reference == {key: site[kind][key] for key in ("chunk_x", "chunk_z", "sha256")},
                    "City screenshot is not tied to its actual measured building and street chunks.")
        position = finite_vector(capture.get("observer_position"), 3, name + ".observer_position")
        aim = finite_vector(capture.get("observer_aim"), 2, name + ".observer_aim")
        expected_position = (geometry["center_x"] - geometry["radius"] * .6,
                             site["building"]["ground_y"] + max(64, min(100, site["building"]["floors"] * 6 + 20)),
                             geometry["center_z"] + geometry["radius"] * .9)
        dx, dz = geometry["center_x"] - position[0], geometry["center_z"] - position[2]
        expected_aim = (math.degrees(math.atan2(-dx, dz)),
                        -math.degrees(math.atan2(site["building"]["ground_y"] + 20 - position[1], math.hypot(dx, dz))))
        require(all(abs(actual - desired) < .001 for actual, desired in zip(position, expected_position))
                and all(abs(actual - desired) < .001 for actual, desired in zip(aim, expected_aim)),
                "City observer must actually face the recorded generated site.")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--collect-only", action="store_true", help="Retain bounded scrubbed city diagnostics without accepting a run.")
    parser.add_argument("--evidence", type=Path, default=EVIDENCE, help="Evidence directory, including a downloaded CI artifact.")
    parser.add_argument("--expected-source", default=None, help="Expected source commit; defaults to GITHUB_SHA, or local outside CI.")
    args = parser.parse_args()
    collect(CLIENT, args.evidence)
    if not args.collect_only:
        result = verify(args.evidence, args.expected_source)
        print(f"Verified fixed-seed native capital/regional cities, frozen terrain decisions, screenshots, outside denial and save/rejoin ({result['explicit_chunk_requests']}/104 fixture FULL requests); generation-order comparison: not_run.")


if __name__ == "__main__":
    main()
