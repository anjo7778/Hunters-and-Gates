"""Reproduce a read-only population08 diagnosis; never qualify native premises."""
import argparse
from collections import deque
import gzip
import hashlib
import itertools
import json
from pathlib import Path
import sys
import tempfile
import zlib

REPO = Path(__file__).resolve().parents[4]
PREVIOUS = Path(__file__).resolve().parent.parent
REPORT = REPO / "docs/verification/native-population-730680b/population-fresh.json"
INSPECTED_SOURCE = "2167d0fbed5a3687189a2fd63a94b5bfc09d42c5"
REPORT_SHA256 = "a537417cbba6835395e1916d15e67ca349d89445b61dc0929912916408a7cfc9"
COPY_MANIFEST_SHA256 = "4fbd7dc4d55f810940cb07e9ec87ec3c821d8170c6d08f138a2c0aae5a79035b"
ORIGINAL_SOURCE_MANIFEST_SHA256 = "3d811c94c9beb094b93cf608286993b08174625914cf1b49f05e2c1b0b9651f5"
SOURCE_SHA256 = {
    "addon/src/cityStorefrontTest/java/com/huntersandgates/test/city/NativePopulationMetadata.java": "e89e1dda73a70599edb31dc3564146280b162f4a5bed2eb36f317815ee7193c5",
    "addon/src/cityStorefrontTest/java/com/huntersandgates/test/city/NativePopulationProof.java": "099452ba017d3a9f4380a32ab2c8f6f12d56013d195450044ac931a61893e62c",
    "addon/src/main/java/com/huntersandgates/city/infrastructure/NativeStorefrontEndpoint.java": "1e7a5e1b1eea17ea33018651494526d6da3767bd660b20e30af8c03119af23f7",
    "addon/src/main/java/com/huntersandgates/city/infrastructure/NativeStorefrontObservation.java": "22cb00f8404b03e2460986a3414145443705b973e328a1a1ced8298a38ff6599",
    "addon/src/main/java/com/huntersandgates/city/infrastructure/NativeStorefrontRegistration.java": "3f7085ffbb747b543f82ef5845a9d4eae85dc1614690aa74cf27229b7941448d",
}
sys.dont_write_bytecode = True
sys.path.insert(0, str(REPO / "tools"))
from verify_native_parking_commission import read_nbt, tag


def sha(data):
    return hashlib.sha256(data).hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError(message)


class SavedBlocks:
    """Decode immutable original palettes, constrained to the declared scene."""

    def __init__(self, world, scene, expected_regions):
        self.world, self.scene = world, scene
        self.cache, self.chunks, self.regions = {}, {}, {}
        for relative, expected in expected_regions.items():
            with (world / relative).open("rb") as stream:
                actual = hashlib.file_digest(stream, "sha256").hexdigest()
            require(actual == expected, f"Original region changed: {relative}")
            self.regions[relative] = actual

    def block(self, x, y, z):
        cx, cz = x // 16, z // 16
        require((cx, cz) in self.scene, f"Outside original scene: {cx},{cz}")
        if (cx, cz) not in self.cache:
            path = self.world / "region" / f"r.{cx // 32}.{cz // 32}.mca"
            require(str(path.relative_to(self.world)) in self.regions, "Unbound region")
            with path.open("rb") as stream:
                stream.seek(((cx & 31) + (cz & 31) * 32) * 4)
                offset = int.from_bytes(stream.read(4)[:3], "big")
                require(offset > 0, f"Missing original chunk {cx},{cz}")
                stream.seek(offset * 4096)
                size = int.from_bytes(stream.read(4), "big")
                kind = stream.read(1)[0]
                payload = stream.read(size - 1)
            require(kind in {1, 2, 3}, f"Unsupported compression {kind}")
            raw = gzip.decompress(payload) if kind == 1 else zlib.decompress(payload) if kind == 2 else payload
            with tempfile.NamedTemporaryFile(suffix=".nbt") as temporary:
                temporary.write(gzip.compress(raw))
                temporary.flush()
                nbt = read_nbt(Path(temporary.name))
            require((tag(nbt, "xPos", 3), tag(nbt, "zPos", 3)) == (cx, cz), "Wrong saved chunk")
            self.cache[cx, cz] = {
                section.value["Y"].value: tag(section.value, "block_states", 10)
                for section in tag(nbt, "sections", 9) if "block_states" in section.value
            }
            self.chunks[f"{cx},{cz}"] = sha(raw)
        section = self.cache[cx, cz].get(y // 16)
        if section is None:
            return {"Name": "minecraft:air"}
        palette, slot = tag(section, "palette", 9), 0
        if len(palette) > 1:
            bits = max(4, (len(palette) - 1).bit_length())
            per = 64 // bits
            index = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15)
            slot = (tag(section, "data", 12)[index // per] >> ((index % per) * bits)) & ((1 << bits) - 1)
        return {
            key: value.value if value.kind != 10 else {k: v.value for k, v in value.value.items()}
            for key, value in palette[slot].value.items()
        }


def home_reachability(blocks, home, doors):
    """Necessary-condition superset, not Java observer or navigation emulation."""
    cx, cz = home
    y = doors[0][1]
    require(all(d[1] == y and d[0] == cx * 16 + 14 for d in doors), "Unexpected east-wall doors")
    clear, beds = set(), {}
    air = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
    for x in range(cx * 16, cx * 16 + 16):
        for z in range(cz * 16, cz * 16 + 16):
            foot, head = blocks.block(x, y, z), blocks.block(x, y + 1, z)
            require(all(s["Name"].startswith("minecraft:") for s in (foot, head)), "Unknown modded air semantics")
            if foot["Name"] in air and head["Name"] in air:
                clear.add((x, z))
            if foot["Name"].endswith("_bed"):
                beds[x, z] = foot
    rows = []
    for door in doors:
        x, _, z = door
        start = (x - 1, z)
        require(start in clear, "Inside is not a two-high clear column")
        reached, pending = {start}, deque([start])
        while pending:
            px, pz = pending.popleft()
            for neighbor in ((px - 1, pz), (px + 1, pz), (px, pz - 1), (px, pz + 1)):
                if neighbor in clear and neighbor not in reached:
                    reached.add(neighbor)
                    pending.append(neighbor)
        adjacent = sorted((bx, bz) for bx, bz in beds if any(abs(bx - rx) + abs(bz - rz) == 1 for rx, rz in reached))
        samples = [(x, y - 1, z), (x, y, z), (x, y + 1, z), (x, y + 2, z)]
        samples += [(x, sy, z + dz) for dz in (-1, 1) for sy in range(y, y + 3)]
        rows.append({
            "door": door, "outward": "EAST", "inside": [start[0], y, start[1]],
            "reached_clear_columns": [[rx, y, rz] for rx, rz in sorted(reached)],
            "reached_count": len(reached),
            "adjacent_saved_bed_cells": [[bx, y, bz] for bx, bz in adjacent],
            "frame_samples": [{"position": list(p), "state": blocks.block(*p)} for p in samples],
            "approach_columns": [{"x": sx, "z": z, "states": [{"y": sy, "state": blocks.block(sx, sy, z)}
                for sy in range(y - 1, y + 9)]} for sx in (x - 1, x + 1, x + 2)],
        })
    return {
        "scope": "Four-neighbor same-floor two-high-air superset; necessary negative test only",
        "not_native_admission_or_native_pathfinding": True,
        "ignored_native_constraints": ["floor support", "roof", "road metadata", "connector rules", "permissions", "scan order", "column budget"],
        "interior_doors_are_not_air": True,
        "saved_bed_cells": [{"position": [x, y, z], "state": state} for (x, z), state in sorted(beds.items())],
        "doors": rows,
    }


def inspect(world):
    previous_hashes = {}
    for line in (PREVIOUS / "SHA256SUMS").read_text().splitlines():
        expected, relative = line.split(maxsplit=1)
        actual = sha((PREVIOUS / relative).read_bytes())
        require(actual == expected, f"Prior retained evidence changed: {relative}")
        previous_hashes[relative] = actual
    require(sha(REPORT.read_bytes()) == REPORT_SHA256, "Wrong original failed report")
    report = json.loads(REPORT.read_text())
    previous = json.loads((PREVIOUS / "saved-trio-doors.json").read_text())
    require(previous["report_sha256"] == REPORT_SHA256, "Different prior report")
    x1, z1, x2, z2 = report["metadata_bounds"]["declared_rectangle"]
    scene = {tuple(c) for c in report["chunks"]}
    require(scene == set(itertools.product(range(x1, x2 + 1), range(z1, z2 + 1))) and len(scene) == 143, "Changed original scene")
    blocks = SavedBlocks(world, scene, previous["original_region_sha256"])
    lots = report["native_metadata"]
    homes = [l for l in lots if l["type"] == "HouseLot" and not l["schematic"]]
    civics = [l for l in lots if l["type"] == "GovernmentBuildingLot" and l["interior"] in {"City hall", "Courthouse"} and not l["schematic"]]
    stores = [l for l in lots if l["type"] == "StoreBuildingLot" and not l["schematic"]]
    minimum = lambda a, b: sum(max(0, 16 * abs(x - y) - 15) ** 2 for x, y in zip(a, b))
    distance = lambda a, b: sum((x - y) ** 2 for x, y in zip(a, b))
    triples = []
    for h, c, s in itertools.product(homes, civics, stores):
        hp, cp, sp = h["chunk"], c["chunk"], s["chunk"]
        if hp == cp or hp == sp or minimum(hp, cp) > 96 ** 2 or minimum(hp, sp) > 96 ** 2:
            continue
        xs, zs = zip(hp, cp, sp)
        rectangle = [min(xs) - 3, min(zs) - 3, max(xs) + 3, max(zs) + 3]
        area = (rectangle[2] - rectangle[0] + 1) * (rectangle[3] - rectangle[1] + 1)
        if area <= 196:
            triples.append({"home": hp, "civic": cp, "store": sp,
                "score": distance(hp, cp) + distance(hp, sp), "rectangle": rectangle,
                "scene_chunks": area, "within_143_chunk_count": area <= 143,
                "rectangle_contained_in_original_scene": x1 <= rectangle[0] and z1 <= rectangle[1] and x2 >= rectangle[2] and z2 >= rectangle[3]})
    triples.sort(key=lambda row: row["score"])
    lot_sets = lambda rows: {role: sorted({tuple(row[role]) for row in rows}) for role in ("home", "civic", "store")}
    participants = lot_sets(triples)
    within_count = [row for row in triples if row["within_143_chunk_count"]]
    contained = [row for row in triples if row["rectangle_contained_in_original_scene"]]
    require(len(triples) == 66 and sum(r["within_143_chunk_count"] for r in triples) == 16, "Joint candidate inventory changed")
    require(len(contained) == 3, "Scene-contained candidate inventory changed")
    require(all(x1 < x < x2 and z1 < z < z2 for group in participants.values() for x, z in group), "New participant outside original scene")
    home = report["metadata_bounds"]["home_chunk"]
    original_door = next(r["position"] for r in report["observed_native_doors"] if r["kind"] == "HOUSE")
    later = sorted({tuple(r["home_door"]) for r in previous["distance_feasible_trios"] if r["home"] == home and r["home_door"] != original_door})
    require(later == [(1230, 65, -805)], "Alternative home doors changed")
    reachability = home_reachability(blocks, home, [original_door, *map(list, later)])
    require([r["reached_count"] for r in reachability["doors"]] == [4, 19], "Saved clear-column sets changed")
    require(reachability["doors"][0]["adjacent_saved_bed_cells"] and not reachability["doors"][1]["adjacent_saved_bed_cells"], "Saved furniture reachability changed")

    source_directory = Path(__file__).resolve().parent / "original-source"
    copy_manifest_bytes = (source_directory / "manifest.json").read_bytes()
    require(sha(copy_manifest_bytes) == COPY_MANIFEST_SHA256, "Retained source provenance changed")
    copy_manifest = json.loads(copy_manifest_bytes)
    revisions = [report["source"], INSPECTED_SOURCE]
    require(copy_manifest["source_revisions"] == revisions, "Different source revisions")
    source_manifest_path = REPO / "docs/verification/native-population-730680b/population-source.json.gz"
    source_manifest_bytes = source_manifest_path.read_bytes()
    require(sha(source_manifest_bytes) == ORIGINAL_SOURCE_MANIFEST_SHA256, "Original source manifest changed")
    original_manifest = json.loads(gzip.decompress(source_manifest_bytes))
    require(original_manifest["source"] == report["source"], "Wrong original source manifest")
    require({row["path"] for row in copy_manifest["files"]} == set(SOURCE_SHA256), "Different retained source set")
    source_hashes, source_text = {revision: {} for revision in revisions}, {}
    for row in copy_manifest["files"]:
        path = row["path"]
        require(row["revisions"] == revisions and row["retained"] == Path(path).name + ".gz", "Wrong source provenance")
        compressed = (source_directory / row["retained"]).read_bytes()
        require(sha(compressed) == row["retained_sha256"], "Changed compressed source")
        content = gzip.decompress(compressed)
        require(sha(content) == row["sha256"] == SOURCE_SHA256[path] == original_manifest["sources"][path], "Exact original source differs")
        require(len(content) == row["bytes"], "Different source size")
        require(hashlib.sha1(b"blob " + str(len(content)).encode() + b"\0" + content).hexdigest() == row["git_blob_sha1"], "Different original source blob")
        for revision in revisions:
            source_hashes[revision][path] = sha(content)
        source_text[path] = content.decode()
    metadata_source = source_text["addon/src/cityStorefrontTest/java/com/huntersandgates/test/city/NativePopulationMetadata.java"]
    require("if(localCluster.test(List.copyOf(found.values())))break;" in metadata_source, "Selection policy changed")
    require('lot.lotClass().equals("StoreBuildingLot")&&lot.isShop()' in metadata_source, "Original store filter changed")
    upstream_directory = REPO / "docs/verification/regional-native-metadata-survey-20261209"
    manifest = json.loads((upstream_directory / "source-manifest.json").read_text())
    upstream_hashes, upstream_text = {}, {}
    for path in ("api/CityWorldAPI.java", "Plugins/ShapeProvider_Vanilla.java", "api/LotInfo.java"):
        item = manifest["original_sources"][path]
        content = gzip.decompress((upstream_directory / item["retained"]).read_bytes())
        require(sha(content) == item["sha256"], f"Original upstream source changed: {path}")
        upstream_hashes[path] = {"sha256": item["sha256"], "retained": str((upstream_directory / item["retained"]).relative_to(REPO))}
        upstream_text[path] = content.decode()
    api = upstream_text["api/CityWorldAPI.java"]
    for clause in ("for (int r = 0; r <= maxRings; r++)", "if (hits.size() >= limit && filledRing < 0)",
                   "if (filledRing >= 0 && r >= filledRing + 1)", "if (System.nanoTime() > deadline)"):
        require(clause in api, "Original search termination changed")
    trace = report["metadata_search"]
    stages = lambda stage: [row for row in trace if row["stage"] == stage]
    complete, = stages("bounded_search_complete")
    query, = stages("original_local_lot_query")
    positive = [row for row in stages("municipal_forecast") if row["municipal"]]
    require(len(positive) == complete["forecast_candidates"] == 1, "Other forecast candidate exists")
    require(positive[0]["map_origin"] == [70, -50], "Different municipal map")
    require(len(stages("site_forecast_count")) == complete["accepted_cached_sites"] == 8, "Cached site inventory changed")
    require(query["returned"] == complete["retained_lots"] == len(lots) == 70, "Query inventory changed")
    require(query["returned"] < 512 and complete["local_elapsed_ms"] < query["remaining_budget_ms"] <= 90000, "Cannot infer radius exhaustion")
    native_roadless = [row["chunk"] for row in report["civic_selection"]["candidates"] if row["outcome"] == "native_road_missing"]
    raw_trios = previous["distance_feasible_trios"]
    later_home_trios = [row for row in raw_trios if row["home"] == home and row["home_door"] != original_door]
    original_policy_trios = [row for row in raw_trios if row["home"] != home or row["home_door"] == original_door]
    surviving = [row for row in original_policy_trios if row["civic"] not in native_roadless]
    require(len(raw_trios) == 12 and len(later_home_trios) == 11 and len(original_policy_trios) == 1 and not surviving, "Distance hypotheses changed")
    require(all(previous["original_chunk_nbt_sha256"][chunk] == digest for chunk, digest in blocks.chunks.items()
                if chunk in previous["original_chunk_nbt_sha256"]), "Original chunk bytes changed")
    return {
        "schema": 1,
        "scope": "Read-only original metadata and saved-block diagnostic; no new native process, endpoint choice or qualification",
        "native_acceptance_qualified": False,
        "original_failed_source": report["source"], "inspected_source": INSPECTED_SOURCE,
        "original_result": report["status"], "original_failure": report["failure"],
        "inputs": {"report": str(REPORT.relative_to(REPO)), "report_sha256": REPORT_SHA256,
            "prior_evidence": str(PREVIOUS.relative_to(REPO)), "prior_evidence_sha256": previous_hashes,
            "source_sha256_by_revision": source_hashes,
            "source_copy_manifest": str((source_directory / "manifest.json").relative_to(REPO)),
            "source_copy_manifest_sha256": COPY_MANIFEST_SHA256,
            "original_source_manifest": str(source_manifest_path.relative_to(REPO)),
            "original_source_manifest_sha256": ORIGINAL_SOURCE_MANIFEST_SHA256,
            "upstream_revision": manifest["revision"], "retained_upstream_sources": upstream_hashes},
        "bounds": {"actual_door_distance": 96, "original_scene_rectangle": [x1, z1, x2, z2],
            "original_scene_chunks": len(scene), "original_metadata_result_limit": 512,
            "original_local_budget_ms": 90000, "original_local_radius": query["radius"],
            "original_discovery_radius": stages("original_nearest_city")[0]["radius"],
            "source_scene_cap_for_enumeration_only": 196},
        "joint_metadata": {
            "method": "Original complete home/civic/store Cartesian product; inclusive-footprint 96 bound, three-chunk margin, area <=196, stable minimum score",
            "eligible_counts": {"home": len(homes), "civic": len(civics), "store": len(stores)},
            "shop_filter_basis": "Original metadata query already required isShop for StoreBuildingLot; retained report omits that redundant boolean",
            "triple_count": len(triples), "triple_count_with_scene_size_at_most_143": len(within_count),
            "triple_count_with_rectangle_contained_in_original_scene": len(contained),
            "participating_lots_with_scene_size_at_most_143": lot_sets(within_count),
            "participating_lots_with_rectangle_contained_in_original_scene": lot_sets(contained),
            "participating_lots": participants, "all_participants_strictly_inside_original_rectangle": True,
            "triples_in_original_score_order": triples},
        "saved_door_hypotheses": {
            "prior_distance_only_trios": len(raw_trios), "use_later_current_home_door": len(later_home_trios),
            "remaining_trios_preserving_original_home_door": original_policy_trios,
            "native_roadless_civic_lots": native_roadless,
            "survivors_after_original_door_and_known_civic_road_rejections": surviving,
            "alternative_store": {"chunk": [80, -46], "saved_door": [1281, 66, -727],
                "original_home_distance_squared": distance(original_door, [1281, 66, -727]),
                "later_home_distance_squared": distance(later[0], [1281, 66, -727]),
                "full_native_admission": "unqualified", "west_neighbor_chunk": [79, -46],
                "west_neighbor_native_road_role": "not present in retained original LotInfo evidence; saved appearance cannot establish road authority"}},
        "home_clear_column_reachability": reachability,
        "metadata_exhaustion": {
            "accepted_site_forecasts": stages("site_forecast_count"), "positive_forecasts": positive,
            "actual_planned_context": stages("original_planned_context"), "original_query": query,
            "original_search_completion": complete,
            "outer_success_break_exists": True, "remaining_positive_forecast_candidates": 0,
            "inference": "Original searchLots has radius-loop exhaustion, quota-plus-one-ring, or deadline exits. Its 70 results are below 512 and the entire local phase is shorter than this query's remaining budget, supporting radius exhaustion. Removing the outer success break would not visit another forecast candidate in this trace.",
            "limits": "Scoped to this original cached-site inventory and query radius; not a claim about every city, new world search, or physical admission"},
        "original_chunk_nbt_sha256": blocks.chunks, "original_region_sha256": blocks.regions,
        "conclusion": "No justified population source change or blind retry for this scene. Keep original 96-block, scene, metadata, physical-owner, doorway, furniture and road guards.",
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--world", type=Path, required=True, help="Original stopped population08 world (read only)")
    destination = parser.add_mutually_exclusive_group(required=True)
    destination.add_argument("--output", type=Path)
    destination.add_argument("--check", type=Path)
    args = parser.parse_args()
    encoded = json.dumps(inspect(args.world), indent=2, sort_keys=True) + "\n"
    if args.check:
        require(args.check.read_text() == encoded, "Retained diagnostic differs from recomputation")
        print("Verified exact diagnostic, original evidence hashes, saved regions and retained source identities without Git")
    else:
        args.output.write_text(encoded)
        print(f"Wrote unqualified read-only diagnostic: {args.output}")
