"""Read retained metadata only; never run Minecraft or infer physical clearance.

The offline nomination arithmetic follows CityWorld 96353dc's GPL-3 Bukkit
SimplexNoiseGenerator, ShapeProvider and Mall sources. Its predicted nominee
coordinates are an explanation of the retained calls, not new native queries.
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "tools"))
from verify_native_parking_commission import read_nbt, tag


class JavaRandom:
    def __init__(self, seed):
        self.seed = (seed ^ 0x5DEECE66D) & ((1 << 48) - 1)

    def next(self, bits):
        self.seed = (self.seed * 0x5DEECE66D + 0xB) & ((1 << 48) - 1)
        return self.seed >> (48 - bits)

    def next_double(self):
        return ((self.next(26) << 27) + self.next(27)) / float(1 << 53)

    def next_int(self, bound):
        if bound & -bound == bound:
            return (bound * self.next(31)) >> 31
        while True:
            bits = self.next(31); value = bits % bound
            if bits - value + bound - 1 < 1 << 31:
                return value


class OriginalSimplex3:
    GRAD = ((1, 1, 0), (-1, 1, 0), (1, -1, 0), (-1, -1, 0),
            (1, 0, 1), (-1, 0, 1), (1, 0, -1), (-1, 0, -1),
            (0, 1, 1), (0, -1, 1), (0, 1, -1), (0, -1, -1))

    def __init__(self, seed):
        random = JavaRandom(seed)
        self.offsets = tuple(random.next_double() * 256 for _ in range(3))
        self.perm = [random.next_int(256) for _ in range(256)] + [0] * 256
        for i in range(256):
            pos = random.next_int(256 - i) + i
            self.perm[i], self.perm[pos] = self.perm[pos], self.perm[i]
            self.perm[i + 256] = self.perm[i]

    def noise(self, x, y, z):
        x += self.offsets[0]; y += self.offsets[1]; z += self.offsets[2]
        s = (x + y + z) * (1.0 / 3.0)
        floor = lambda n: int(n) if n >= 0 else int(n) - 1
        i, j, k = floor(x + s), floor(y + s), floor(z + s)
        t = (i + j + k) * (1.0 / 6.0)
        x0, y0, z0 = x - (i - t), y - (j - t), z - (k - t)
        if x0 >= y0:
            first, second = (((1, 0, 0), (1, 1, 0)) if y0 >= z0 else
                             ((1, 0, 0), (1, 0, 1)) if x0 >= z0 else ((0, 0, 1), (1, 0, 1)))
        else:
            first, second = (((0, 0, 1), (0, 1, 1)) if y0 < z0 else
                             ((0, 1, 0), (0, 1, 1)) if x0 < z0 else ((0, 1, 0), (1, 1, 0)))
        p = self.perm; ii, jj, kk = i & 255, j & 255, k & 255
        contributions = []
        for step, corner in enumerate(((0, 0, 0), first, second, (1, 1, 1))):
            dx, dy, dz = corner
            a = x0 - dx + step * (1.0 / 6.0)
            b = y0 - dy + step * (1.0 / 6.0)
            c = z0 - dz + step * (1.0 / 6.0)
            g = self.GRAD[p[ii + dx + p[jj + dy + p[kk + dz]]] % 12]
            weight = 0.6 - a * a - b * b - c * c
            if weight < 0:
                contributions.append(0.0)
            else:
                weight *= weight
                contributions.append(weight * weight * (g[0] * a + g[1] * b + g[2] * c))
        return 32.0 * (contributions[0] + contributions[1] + contributions[2] + contributions[3])


def main():
    read = lambda path: json.loads(path.read_text())
    current = read(HERE / "regional-food-metadata.json")
    previous = read(HERE.parent / "regional-metadata-873b462/regional-food-metadata.json")
    stop = read(HERE / "regional-food-metadata-stopped.json")
    assert hashlib.sha256((HERE / "regional-food-metadata.json").read_bytes()).hexdigest() == stop["report_sha256"]
    assert all(current[key] == stop[key] for key in ("source", "run_id", "session", "process_id"))
    for row in (current, stop):
        assert row["metadata_only"] is True and row["diagnostic_only"] is True
        assert all(row[key] is False for key in ("passed", "acceptance_eligible", "acceptance_qualified"))
    assert current["physical_approval"] is False and stop["normal_stop_observed"] is True
    assert current["chunks"] == current["physical_query_chunks"] == current["deliveries"] == []
    assert all(current[key] == 0 for key in ("stage", "physical_chunk_query_observations", "physical_scene_cases", "parking_observations"))
    current = current["observations"]["metadata_scene_selection"]
    previous = previous["observations"]["metadata_scene_selection"]
    assert current["additional_metadata_queries"] == (current["cached_site_reads"] + current["original_lot_metadata_queries"]
                                                      + current["original_mall_nomination_reads"])
    assert current["additional_metadata_queries"] <= 1024 and current["metadata_elapsed_ms"] <= 120000
    current_lots = {tuple(row["chunk"]): row for row in current["original_lot_metadata_observations"]}
    old_lots = {tuple(row["chunk"]): row for row in previous["original_lot_metadata_observations"]}
    without_order = lambda row: {key: value for key, value in row.items() if key not in ("query", "shared_query")}
    same_lots = all(without_order(current_lots[cell]) == without_order(old_lots[cell]) for cell in current_lots.keys() & old_lots.keys())
    copied = {}
    for name, checksum in {**stop["owners_sha256"], "level.dat": stop["level_sha256"]}.items():
        assert hashlib.sha256((HERE / "stopped-native-files" / name).read_bytes()).hexdigest() == checksum
        copied[name] = checksum
    level = tag(read_nbt(HERE / "stopped-native-files/level.dat"), "Data", 10)
    settings = tag(level, "WorldGenSettings", 10)
    seed = tag(settings, "seed", 4); assert seed == 9
    generator = tag(tag(tag(settings, "dimensions", 10), "minecraft:overworld", 10), "generator", 10)
    observed_generator = {key: tag(generator, key, 8) for key in ("type", "style", "settings", "terrain")}
    settings_resource = read(HERE / "runtime-inputs/native_regional_food.json")
    assert observed_generator["style"] == "modern"
    assert settings_resource.get("features", {}).get("includeBuildings", True) is True
    assert settings_resource.get("shops", {}).get("malls", True) is True
    simplex = OriginalSimplex3(seed + 2)
    nominations = []
    for row in current["cached_city_survey"]["map_observations"]:
        if "original_mall_eligible" not in row:
            continue
        mx, mz = row["map_origin"]; rx, rz = (mx // 10) // 4, (mz // 10) // 4
        noise = simplex.noise((rx * 40 + 3) * (1.0 / 384.0), (rz * 40 + 7) * (1.0 / 384.0), 0)
        random = JavaRandom(int(noise * float((1 << 63) - 1)))
        nominee = [(rx * 4 + random.next_int(4)) * 10, (rz * 4 + random.next_int(4)) * 10]
        prediction = nominee == row["map_origin"]
        assert prediction is row["original_mall_eligible"]
        nominations.append({**row, "offline_predicted_nominee_map_origin": nominee,
                            "offline_prediction_matches_original_call": True})
    result = {
        "diagnostic_only": True, "acceptance_qualified": False, "physical_approval": False,
        "source": stop["source"], "previous_source": "873b462c92112775f69389ed7e5d1cd66af5e5b1",
        "report_stop_identity_and_hash_match": True, "original_stopped_bytes_checked": copied,
        "observed_original_generator": observed_generator,
        "settings_defaults_source": "CityWorld 96353dc CityWorldSettingsData: features.includeBuildings=true; shops.malls=true",
        "nomination_explanation_scope": "Offline arithmetic follows pinned original sources; only original_mall_eligible fields are native observations; no new lot/terrain query",
        "mall_nomination_observations": nominations,
        "query_counts": {key: current[key] for key in ("additional_metadata_queries", "cached_site_reads", "original_lot_metadata_queries",
                                                       "original_mall_nomination_reads", "cached_city_survey_query_cut", "metadata_elapsed_ms")},
        "all_common_lot_metadata_unchanged": same_lots,
        "new_lot_cells": sorted(current_lots.keys() - old_lots.keys()),
        "previously_observed_cells_not_resampled": sorted(old_lots.keys() - current_lots.keys()),
        "same_ranked_cached_sites": current["ranked_cached_accepted_sites"] == previous["ranked_cached_accepted_sites"],
        "same_survey_hypotheses": current["cached_city_survey_hypotheses"] == previous["cached_city_survey_hypotheses"],
        "same_final_candidates": current["candidates"] == previous["candidates"],
        "same_parking_and_store_inventory": all(all(row[key] == old[key] for key in ("parking", "stores", "road_fronting_parking"))
                                               for row, old in zip(current["cached_city_survey_inventory"], previous["cached_city_survey_inventory"])),
        "selected_cached_site_rank": current["selected_cached_site_rank"],
        "observed_lot_counts_by_site": [{"site_rank": row["site_rank"], "previous": old["known_lots"], "current": row["known_lots"]}
                                        for row, old in zip(current["cached_city_survey_inventory"], previous["cached_city_survey_inventory"])],
    }
    print(json.dumps(result, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
