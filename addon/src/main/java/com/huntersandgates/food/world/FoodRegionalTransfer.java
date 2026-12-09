package com.huntersandgates.food.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/** Canonical access to an existing district's outer service lanes. Geometry
 * alone does not establish loadedness, walkability or a completed journey. */
public final class FoodRegionalTransfer {
    private FoodRegionalTransfer() {}

    public static Optional<BlockPos> select(FoodDistrictPlan plan, BlockPos sourceDock, BlockPos terminal) {
        if (plan == null) return Optional.empty();
        return select(plan.origin(), plan.sites().stream().map(FoodDistrictPlan.Site::floorOrigin).toList(), sourceDock, terminal);
    }

    /** Coordinates come only from the original plan. This form keeps target
     * selection testable without creating a native block/entity owner. */
    static Optional<BlockPos> select(BlockPos origin, List<BlockPos> floors, BlockPos dock, BlockPos terminal) {
        if (origin == null || floors == null || floors.isEmpty() || floors.size() > FoodDistrictPlan.MAX_SITES
                || dock == null || terminal == null || floors.stream().anyMatch(f -> f == null || f.getY() != origin.getY())
                || floors.stream().noneMatch(f -> f.offset(12, 1, -2).equals(dock))) return Optional.empty();

        // Every existing successful enrollment used this exact point. Keep
        // it even if another lane is closer, and even if its terrain is now
        // blocked: damage must hold the saved route, never silently move it.
        var legacy = new BlockPos(origin.getX() - 2, dock.getY(), dock.getZ());
        if (within(legacy, terminal)) return Optional.of(legacy);

        var candidates = new ArrayList<BlockPos>();
        for (var floor : floors) {
            // The north edge consists of the original front lanes, including
            // their existing joins. Do not interpolate across missing sites.
            if (floor.getZ() == origin.getZ()) candidates.add(new BlockPos(
                    Math.clamp(terminal.getX(), floor.getX() - (floor.getX() == origin.getX() ? 2 : 3),
                            floor.getX() + FoodDistrictPlan.SITE_SPACING - 4),
                    dock.getY(), floor.getZ() - 2));

            // The east edge has no invented vertical lane: only the existing
            // rightmost front-lane end of each row may become a transfer.
            if (floors.stream().noneMatch(other -> other.getZ() == floor.getZ() && other.getX() > floor.getX()))
                candidates.add(floor.offset(FoodDistrictPlan.SITE_SPACING - 4, 1, -2));

            // Use an actual row-front waypoint on the west spine. A point
            // halfway between rows could make the existing entrance-based
            // district router cut diagonally through the preceding building.
            if (floor.getX() == origin.getX()) candidates.add(floor.offset(-2, 1, -2));
        }
        return candidates.stream().distinct().filter(p -> within(p, terminal))
                .min(Comparator.comparingDouble((BlockPos p) -> p.distSqr(terminal))
                        .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
    }

    private static boolean within(BlockPos transfer, BlockPos terminal) {
        return transfer.distSqr(terminal) <= FoodWorldActors.MAX_CITY_WALK * FoodWorldActors.MAX_CITY_WALK;
    }
}
