package com.huntersandgates.test;

import java.util.ArrayList;
import java.util.List;

/**
 * Bounded support-column candidates for the test fixture's ordinary movement.
 * This proposes coordinates only; callers retain native support and full-sweep
 * checks before admitting a waypoint or moving the original player.
 */
public final class NpcGroundColumns {
    private static final double EPSILON = 1.0e-6;
    // The unchanged player mover does not move below .001 m. Keep an existing
    // geometry-epsilon margin so a proposed alignment cannot stall at that boundary.
    private static final double MIN_HORIZONTAL = .001 + EPSILON;
    private static final double MAX_HORIZONTAL = Math.sqrt(2) + EPSILON;

    private NpcGroundColumns() {}

    public record Column(double x, double z) {}

    public static List<Column> neighbors(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) return List.of();
        double centerX = Math.floor(x) + .5;
        double centerZ = Math.floor(z) + .5;
        var result = new ArrayList<Column>(9);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                double nextX = centerX + dx;
                double nextZ = centerZ + dz;
                // Fail closed if floating-point precision cannot represent a center.
                if (nextX - Math.floor(nextX) != .5 || nextZ - Math.floor(nextZ) != .5) continue;
                double distance = Math.hypot(nextX - x, nextZ - z);
                if (!Double.isFinite(distance) || distance < MIN_HORIZONTAL
                        || distance > MAX_HORIZONTAL) continue;
                result.add(new Column(nextX, nextZ));
            }
        }
        return List.copyOf(result);
    }
}
