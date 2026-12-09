#!/usr/bin/env python3
"""Read-only rejection diagnostics for the retained regional-10 world.

This is not a native preflight or qualification. It reads only chunk coordinates
declared by the failed report, reconstructs the original geometry, and records
definite saved obstructions. No JVM, chunk generation, world writes, or network.
"""

import argparse
import collections
import gzip
import hashlib
import io
import json
import struct
import zlib
from pathlib import Path


SOURCE_XS = (2580, 2583, 2584, 2587)
FLOORS = tuple((i % 4 * 23, i // 4 * 23) for i in range(19))
NATURE_TYPES = {"NatureLot", "VanillaNatureLot"}
DIRECTIONS = ((-1, 0), (1, 0), (0, -1), (0, 1))
# Conservative, explicitly identified blockers. Other saved states are reported
# separately; this script does not reimplement arbitrary BlockState properties.
SOLIDS = {
    "grass_block", "dirt", "stone", "bricks", "smooth_stone", "water", "lava",
    "glass", "glass_pane", "glowstone", "dark_prismarine", "bookshelf",
    "chiseled_bookshelf", "smooth_quartz", "copper_grate", "exposed_copper_grate",
}
SOLID_SUFFIXES = ("_log", "_leaves", "_fence", "_planks", "_wall", "_slab", "_stairs", "_wool")
AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def nbt_decode(raw):
    stream = io.BytesIO(raw)

    def number(fmt):
        return struct.unpack(">" + fmt, stream.read(struct.calcsize(fmt)))[0]

    def string():
        return stream.read(number("H")).replace(b"\xc0\x80", b"\0").decode("utf-8", "surrogatepass")

    def value(tag):
        if tag in (1, 2, 3, 4, 5, 6):
            return number({1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[tag])
        if tag == 7:
            return stream.read(number("i"))
        if tag == 8:
            return string()
        if tag == 9:
            kind, count = number("B"), number("i")
            return [value(kind) for _ in range(count)]
        if tag == 10:
            result = {}
            while (kind := number("B")):
                name = string()
                result[name] = value(kind)
            return result
        if tag in (11, 12):
            count = number("i")
            return struct.unpack(">" + ("i" if tag == 11 else "q") * count,
                                 stream.read(count * (4 if tag == 11 else 8)))
        raise ValueError("Unsupported NBT tag: " + str(tag))

    assert number("B") == 10
    string()
    return value(10)


class SavedBlocks:
    def __init__(self, world, declared):
        self.world, self.declared = world, declared
        self.cache, self.regions = {}, set()

    def chunk(self, cx, cz):
        if (cx, cz) not in self.declared:
            return None
        if (cx, cz) in self.cache:
            return self.cache[cx, cz]
        path = self.world / "region" / f"r.{cx // 32}.{cz // 32}.mca"
        self.regions.add(path)
        with path.open("rb") as stream:
            stream.seek(((cx & 31) + (cz & 31) * 32) * 4)
            offset = int.from_bytes(stream.read(4)[:3], "big")
            assert offset, ("Declared chunk missing from saved region", cx, cz)
            stream.seek(offset * 4096)
            count = int.from_bytes(stream.read(4), "big")
            kind, raw = stream.read(1)[0], stream.read(count - 1)
        assert kind in (1, 2, 3), ("Unsupported Anvil compression", kind)
        raw = gzip.decompress(raw) if kind == 1 else zlib.decompress(raw) if kind == 2 else raw
        chunk = nbt_decode(raw)
        assert chunk["Status"] == "minecraft:full", (cx, cz, chunk["Status"])
        assert (chunk["xPos"], chunk["zPos"]) == (cx, cz)
        sections = {section["Y"]: section["block_states"] for section in chunk["sections"]
                    if "block_states" in section}
        self.cache[cx, cz] = sections
        return sections

    def block(self, point):
        x, y, z = point
        chunk = self.chunk(x // 16, z // 16)
        if chunk is None:
            return None
        section = chunk.get(y // 16)
        if section is None:
            return "minecraft:air"
        palette, slot = section["palette"], 0
        if len(palette) > 1:
            bits = max(4, (len(palette) - 1).bit_length())
            per_long = 64 // bits
            index = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15)
            slot = ((section["data"][index // per_long] & ((1 << 64) - 1))
                    >> ((index % per_long) * bits)) & ((1 << bits) - 1)
        return palette[slot]["Name"]


def original_columns():
    columns = set()
    for bx, bz in FLOORS:
        columns.update((bx + x, bz + z) for x in range(17) for z in range(17))
        columns.update((bx + x, bz + z) for x in range(-3, 20) for z in range(-5, 0))
        if bz:
            columns.update((bx + x, bz + z) for x in range(-3, 0) for z in range(-23, -3))
    return columns


def preflight_points(columns):
    points = {(x, 0, z) for x, z in columns}
    for index, (bx, bz) in enumerate(FLOORS):
        points.update((bx + x, y, bz + z) for x in range(17) for z in range(17) for y in range(1, 6))
        if index in (0, 1, 6):  # FARM, GREENHOUSE, AGRICULTURAL_CENTER below-floor supports.
            points.update((bx + 8, -1, bz + z) for z in range(7, 13))
            points.update((bx + x, -1, bz + 3) for x in (5, 11))
        if index == 3:  # FISHERY basin and supporting rim.
            points.update((bx + x, y, bz + z) for x in range(2, 15) for z in range(7, 13) for y in (-2, -1))
            points.update((bx + x, -1, bz + z) for x in range(1, 16) for z in range(6, 14)
                          if x in (1, 15) or z in (6, 13))
    return points


def squared(a, b):
    return sum((x - y) ** 2 for x, y in zip(a, b))


def select_transfer(origin, terminal):
    ox, oy, oz = origin
    dock = ox + 35, oy + 1, oz + 21  # Unchanged warehouse site index 5.
    legacy = ox - 2, dock[1], dock[2]
    if squared(legacy, terminal) <= 576:
        return legacy
    candidates = set()
    for bx, bz in FLOORS:
        if bz == 0:
            candidates.add((max(ox + bx - (2 if bx == 0 else 3), min(terminal[0], ox + bx + 19)), oy + 1, oz - 2))
        if not any(z == bz and x > bx for x, z in FLOORS):
            candidates.add((ox + bx + 19, oy + 1, oz + bz - 2))
        if bx == 0:
            candidates.add((ox - 2, oy + 1, oz + bz - 2))
    legal = [p for p in candidates if squared(p, terminal) <= 576]
    return min(legal, key=lambda p: (squared(p, terminal), p[0], p[2])) if legal else None


def district_route(origin, current, destination):
    ox, oy, oz = origin
    floors = [(ox + x, oy, oz + z) for x, z in FLOORS]

    def entrance(f):
        return f[0] + 8, f[1] + 1, f[2] - 1

    def contains(f, p):
        return f[0] <= p[0] < f[0] + 17 and f[1] <= p[1] < f[1] + 6 and f[2] <= p[2] < f[2] + 17

    def site(p):
        return next((f for f in floors if contains(f, p)), min(floors, key=lambda f: squared(entrance(f), p)))

    source, target = site(current), site(destination)
    if source == target and contains(source, current):
        return [destination]
    corners = [entrance(source), (source[0] + 8, oy + 1, source[2] - 2), (ox - 2, oy + 1, source[2] - 2),
               (ox - 2, oy + 1, target[2] - 2), (target[0] + 8, oy + 1, target[2] - 2), entrance(target), destination]
    result, previous = [], current
    for corner in corners:
        legs = max(1, (max(abs(corner[0] - previous[0]), abs(corner[2] - previous[2])) + 9) // 10)
        for i in range(1, legs + 1):
            # Java integer division truncates toward zero, including negative legs.
            point = (previous[0] + int((corner[0] - previous[0]) * i / legs), corner[1],
                     previous[2] + int((corner[2] - previous[2]) * i / legs))
            if not result or result[-1] != point:
                result.append(point)
        previous = corner
    return result


def rectangle(result, x1, z1, x2, z2):
    result.update((x, z) for x in range(x1 // 16, x2 // 16 + 1) for z in range(z1 // 16, z2 // 16 + 1))


def coverage(origin, source, columns):
    ox, oy, oz = origin
    transfer = select_transfer(origin, source)
    assert transfer is not None
    dock = ox + 35, oy + 1, oz + 21
    walks = [[dock] + district_route(origin, dock, transfer) + [transfer],
             [transfer] + district_route(origin, transfer, dock) + [dock],
             [transfer, source], [(2656, 75, -495), (2639, 76, -506)]]
    required = {((ox + x) // 16, (oz + z) // 16) for x, z in columns}
    for walk in walks:
        for x, _, z in walk:
            rectangle(required, x - 8, z - 8, x + 8, z + 8)
        for a, b in zip(walk, walk[1:]):
            rectangle(required, min(a[0], b[0]) - 40, min(a[2], b[2]) - 40,
                      max(a[0], b[0]) + 40, max(a[2], b[2]) + 40)
    guard_required = len(required)
    for a, b in [((source[0], -520), (2679, -520)), ((2679, -520), (2679, -492))]:
        rectangle(required, min(a[0], b[0]) - 7, min(a[1], b[1]) - 7,
                  max(a[0], b[0]) + 7, max(a[1], b[1]) + 7)
    return required, guard_required, transfer, walks


def metadata_score(origin, columns, known):
    ox, _, oz = origin
    counts = collections.Counter(known.get(((ox + x) // 16, (oz + z) // 16), "unknown") for x, z in columns)
    unknown = counts.pop("unknown", 0)
    nature = sum(counts.pop(kind, 0) for kind in NATURE_TYPES)
    return {"known_occupied_columns": sum(counts.values()), "unknown_columns": unknown,
            "known_nature_columns": nature, "known_occupied_types": dict(sorted(counts.items()))}


def definite_blocker(name):
    return name is not None and name.startswith("minecraft:") and (name[10:] in SOLIDS or name.endswith(SOLID_SUFFIXES))


def survey_summary(metadata, columns):
    cut = metadata["cached_city_survey_query_cut"]
    observations = {tuple(q["chunk"]): q for q in metadata["original_lot_metadata_observations"] if q["shared_query"] <= cut}
    maps = []
    for row in metadata["cached_city_survey"]["map_observations"]:
        if not row["survey_cells"]:
            continue
        ox, oz = row["map_origin"]
        missing = [(x, z) for x in range(10) for z in range(10) if (ox + x, oz + z) not in observations]
        maps.append({"site_rank": row["site_rank"], "map_origin": [ox, oz], "observed_cells": 100 - len(missing),
                     "unread_offsets": missing})
    neighbors = []
    for parking in ((358, 238), (358, 239)):
        neighbors.append({"parking": parking, "neighbors": [
            {"chunk": [parking[0] + dx, parking[1] + dz],
             "native_type": observations.get((parking[0] + dx, parking[1] + dz), {}).get("native_type", "unknown"),
             "road": observations.get((parking[0] + dx, parking[1] + dz), {}).get("road", False)}
            for dx, dz in DIRECTIONS]})
    known = {cp: q["native_type"] for cp, q in observations.items() if q["known"]}
    row_scores = []
    # Metadata-only comparisons use the same representative parking cell as
    # chooseSurveyCity; physical service coordinates are not invented here.
    sites = {r["rank"]: r["site"] for r in metadata["ranked_cached_accepted_sites"]}
    for inventory in metadata["cached_city_survey_inventory"]:
        rank = inventory["site_rank"]
        for px, pz in inventory["road_fronting_parking"]:
            for dx, dz in DIRECTIONS:
                if not observations.get((px + dx, pz + dz), {}).get("road", False):
                    continue
                x = px * 16 + (1 if dx < 0 else 14 if dx > 0 else 7)
                z = pz * 16 + (1 if dz < 0 else 14 if dz > 0 else 7)
                for family, origin in [("legacy_east", (x + 22, sites[rank]["level"] + 2, z - 21)),
                                       ("south", (x - 35, sites[rank]["level"] + 2, z + 22))] + [
                        (f"west_row_{r}", (x - (65 if r == 4 else 88) - 20, sites[rank]["level"] + 2, z + 2 - r * 23))
                        for r in range(5)]:
                    row_scores.append({"site_rank": rank, "source_parking": [px, pz], "family": family,
                                       "representative_source": [x, z], "origin": origin, **metadata_score(origin, columns, known)})
    return {"query_cut": cut, "inventory": metadata["cached_city_survey_inventory"],
            "native_hypotheses": metadata["cached_city_survey_hypotheses"], "eligible_map_coverage": maps,
            "rank5_parking_neighbors": neighbors, "alternative_orientation_metadata_only": row_scores,
            "conclusion": "No different already observed city has two distinct road-fronting ParkingLot endpoints. Unknown cells do not supply them."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, default=Path(__file__).resolve().parent.parent / "regional-food-fresh.json")
    parser.add_argument("--world", required=True, type=Path)
    args = parser.parse_args()
    report = json.loads(args.report.read_text())
    observations, metadata = report["observations"], report["observations"]["metadata_scene_selection"]
    declared = {tuple(cp) for cp in report["chunks"]}
    first = observations["scene_admission_attempts"][0]
    # The report's retained_chunks_before is the 45 explicitly loaded probe
    # chunks; three adjacent storefront queries were additionally charged
    # before admitting any full plan. They are the next entries in its native
    # append-only declaration. Do not omit those physical queries from unions.
    assert first["retained_chunks_before"] == 45
    probes = {tuple(cp) for cp in first["declared_chunks"][:45]} | {(163, -35), (165, -35), (168, -35)}
    assert probes == {tuple(cp) for cp in first["declared_chunks"][:48]}
    assert len(probes) == 48 and len(declared) == 134
    assert report["status"] == "failed" and report["stage"] == 1 and not report["deliveries"]
    columns = original_columns()
    points = preflight_points(columns)
    assert len(columns) == metadata["complete_normal_footprint_columns"] == 8486
    assert len(points) == 36163
    blocks = SavedBlocks(args.world, declared)
    known = {tuple(q["chunk"]): q["native_type"] for q in metadata["original_lot_metadata_observations"] if q["known"]}
    candidates, crosschecks = [], []
    hypotheses = [(f"west_row_{row}", (sx - (65 if row == 4 else 88) - 20, y, -509 - row * 23), (sx, 75, -511))
                  for row in range(5) for sx in SOURCE_XS for y in (76, 77)]
    hypotheses += [("south", (sx - 35, y, -489), (sx, 75, -511)) for sx in SOURCE_XS for y in (76, 77)]
    for family, origin, source in hypotheses:
        physical_known, types, witnesses = 0, collections.Counter(), []
        for relative in sorted(points):
            point = tuple(a + b for a, b in zip(origin, relative))
            name = blocks.block(point)
            if name is None:
                continue
            physical_known += 1
            if name not in AIR:
                types[name] += 1
            if definite_blocker(name) and len(witnesses) < 3:
                witnesses.append({"position": point, "block": name, "declared_chunk": [point[0] // 16, point[2] // 16]})
        required, guard_count, transfer, walks = coverage(origin, source, columns)
        row = {"family": family, "origin": origin, "source": source, "transfer": transfer,
               "external_walk_squared": squared(transfer, source), **metadata_score(origin, columns, known),
               "physical_known_points": physical_known, "physical_unknown_points": len(points) - physical_known,
               "definite_blocker_points": sum(count for name, count in types.items() if definite_blocker(name)),
               "saved_non_air_types": dict(sorted(types.items())), "witnesses": witnesses,
               "guard_chunks": guard_count, "fresh_chunk_union": len(required | probes),
               "union_after_failed_regional10": len(required | declared)}
        assert witnesses, ("This diagnostic cannot reject hypothesis without a definite witness", origin)
        candidates.append(row)
        # Cross-check the Python route math and chunk union against original
        # native receipts for the already evaluated warehouse and south rows.
        if family in ("west_row_1", "south"):
            native = next(c for c in observations["measured_scene_cases"]
                          if tuple(c["origin"]) == origin and c["source_service"]["x"] == source[0]
                          and c["destination_service"]["x"] == 2656 and c["destination_service"]["z"] == -495
                          and c["doorway"] == [2639, 76, -506])
            assert json.loads(json.dumps(walks)) == native["coverage"]["declared_walks"]
            assert guard_count == native["coverage"]["required_chunks"]
            assert len(required | probes) == native["retained_probe_and_case_union"]
            crosschecks.append({"origin": origin, "matched_declared_walks_and_chunk_counts": True})
    result = {"scope": "Saved-world rejection evidence only; no native acceptance, entity checks, or new physical queries",
              "source": report["source"], "report_sha256": digest(args.report),
              "report_status": report["status"], "declared_chunks": len(declared), "initial_probe_chunks": len(probes),
              "horizontal_columns": len(columns), "preflight_coordinate_points": len(points),
              "original_preflight_rejections": [{**r, "saved_block": blocks.block(tuple(r["obstruction"]))}
                                                for r in report["full_district_preflight_rejections"]],
              "native_geometry_crosschecks": crosschecks, "candidates": candidates,
              "survey": survey_summary(metadata, columns),
              "read_chunks": sorted(blocks.cache),
              "region_sha256": {p.name: digest(p) for p in sorted(blocks.regions)}}
    print(json.dumps(result, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
