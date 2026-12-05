package com.huntersandgates.transport.vehicle;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Loaded-only road geometry shared by native road engines. */
public final class RoadVehicleClearance {
    private RoadVehicleClearance() {}
    public static boolean clear(ServerLevel level, Vec3 point, double width, double height) {
        if (point == null || !Double.isFinite(point.x + point.y + point.z + width + height)
                || width <= 0 || width > 12 || height <= 0 || height > 7) return false;
        int minX = Math.floorDiv((int) Math.floor(point.x - width / 2), 16);
        int maxX = Math.floorDiv((int) Math.floor(point.x + width / 2), 16);
        int minZ = Math.floorDiv((int) Math.floor(point.z - width / 2), 16);
        int maxZ = Math.floorDiv((int) Math.floor(point.z + width / 2), 16);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++)
            if (!level.hasChunk(x, z)) return false;
        return level.noCollision(new AABB(point.x - width / 2, point.y + 0.1, point.z - width / 2,
                point.x + width / 2, point.y + height, point.z + width / 2));
    }

    /** A graded road has a different support height in each footprint column.
     * Validate those actual completed columns before checking entity clearance;
     * one horizontal box would mistake the next half-step for an obstacle. */
    public static boolean clearRoad(ServerLevel level, com.huntersandgates.transport.roads.RoadConstructionPlan plan,
                                    Vec3 point, double width, double height) {
        if (plan == null || !Double.isFinite(point.x + point.y + point.z + width + height)
                || width <= 0 || width > 12 || height <= 0 || height > 7) return false;
        double half = width / 2, low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        int minX = (int)Math.floor(point.x - half), maxX = (int)Math.floor(point.x + half - 1e-7);
        int minZ = (int)Math.floor(point.z - half), maxZ = (int)Math.floor(point.z + half - 1e-7);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            var column = plan.surface(x, z).orElse(null);
            var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (column == null || column.shoulder() || chunk == null
                    || !chunk.hasData(com.huntersandgates.transport.roads.RoadConstructionServer.CHUNK_PROOF)
                    || !plan.fingerprint().equals(chunk.getData(com.huntersandgates.transport.roads.RoadConstructionServer.CHUNK_PROOF))
                    || !com.huntersandgates.transport.roads.RoadConstruction.traversableColumn(chunk, x, z, column)) return false;
            low = Math.min(low, column.surfaceY()); high = Math.max(high, column.surfaceY());
        }
        // A support-height discontinuity is not a traversable native half-step.
        if (high - low > 1 || Math.abs(point.y - low) > 1 || Math.abs(point.y - high) > 1) return false;
        var envelope = new AABB(point.x - half, low + .1, point.z - half,
                point.x + half, high + height, point.z + half);
        return level.getEntityCollisions(null, envelope).isEmpty();
    }

}
