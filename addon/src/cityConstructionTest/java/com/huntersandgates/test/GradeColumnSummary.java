package com.huntersandgates.test;

import java.util.LinkedHashMap;
import java.util.Map;

/** Reads the exact immutable observations already made by NativeGeographicGradeProof. */
final class GradeColumnSummary {
    private GradeColumnSummary() {}

    static Map<String,Object> describe(String phase, int chunkX, int chunkZ, int minY, boolean present,
                                       String status, int[] mapped, int[] physical) {
        if (mapped.length != 256 || physical.length != 256) throw new IllegalArgumentException("Missing column");
        int sentinel = minY - 1;
        int missingMap = 0, missingTerrain = 0, bothEmpty = 0, disagree = 0, first = -1;
        for (int i = 0; i < 256; i++) {
            if (mapped[i] == sentinel && physical[i] == sentinel) bothEmpty++;
            else if (mapped[i] == sentinel) missingMap++;
            else if (physical[i] == sentinel) missingTerrain++;
            else if (mapped[i] != physical[i]) disagree++;
            else continue;
            if (first == -1) first = i;
        }
        var row = new LinkedHashMap<String,Object>();
        row.put("phase", phase);
        row.put("chunk_x", chunkX);
        row.put("chunk_z", chunkZ);
        row.put("status", status);
        row.put("empty_y", sentinel);
        row.put("ocean_floor_wg_present_before_read", present);
        row.put("empty_map_populated_column", missingMap);
        row.put("populated_map_empty_column", missingTerrain);
        row.put("both_empty", bothEmpty);
        row.put("different_nonempty_tops", disagree);
        row.put("matching_nonempty_tops", 256 - missingMap - missingTerrain - bothEmpty - disagree);
        if (first >= 0) {
            row.put("first_column", Map.of("index", first, "x", chunkX * 16 + first % 16,
                    "z", chunkZ * 16 + first / 16, "map", mapped[first], "physical", physical[first]));
        }
        return row;
    }
}
