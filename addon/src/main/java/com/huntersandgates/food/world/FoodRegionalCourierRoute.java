package com.huntersandgates.food.world;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Read-only resumption of the original district and bounded terminal walks.
 * A saved cargo leg is not evidence of a reloaded native body's position. */
public final class FoodRegionalCourierRoute {
    public enum Goal { TRANSFER, TERMINAL, DOCK }
    public enum Path { DISTRICT, LOCAL, BLOCKED }
    public record Step(Path path, BlockPos target, boolean finalDestination) {
        public Step { if (target != null) target = target.immutable(); }
    }
    private static final Step BLOCKED = new Step(Path.BLOCKED, null, false);
    private static final int LOCAL_LIMIT = FoodWorldActors.MAX_CITY_WALK;
    private static final double LOCAL_ARRIVAL = FoodWorldActors.CITY_ARRIVAL_RADIUS;
    private FoodRegionalCourierRoute() {}

    public static Step next(FoodDistrictPlan plan, String sourceBusiness, BlockPos terminal, Vec3 actual, Goal goal) {
        if (plan == null || sourceBusiness == null) return BLOCKED;
        var source = plan.sites().stream().filter(s -> s.id().equals(sourceBusiness)).findFirst().orElse(null);
        if (source == null) return BLOCKED;
        return next(plan.origin(), plan.sites().stream().map(FoodDistrictPlan.Site::floorOrigin).toList(),
                source.loadingDock(), terminal, actual, goal);
    }

    // The native caller supplies these coordinates only from its existing
    // FoodDistrictPlan. Keeping the decision separate permits ordinary
    // owner tests without bootstrapping blocks or a native entity manager.
    static Step next(BlockPos origin, List<BlockPos> floors, BlockPos dock, BlockPos terminal, Vec3 actual, Goal goal) {
        if (origin == null || floors == null || dock == null || terminal == null || actual == null || goal == null
                || !Double.isFinite(actual.x) || !Double.isFinite(actual.y) || !Double.isFinite(actual.z)
                || floors.stream().noneMatch(f -> f.offset(12, 1, -2).equals(dock))) return BLOCKED;
        var transfer = new BlockPos(origin.getX() - 2, dock.getY(), dock.getZ());
        if (transfer.distSqr(terminal) > LOCAL_LIMIT * LOCAL_LIMIT) return BLOCKED;
        boolean district = contains(origin, floors, actual);
        if (goal == Goal.TERMINAL && withinLocal(actual, terminal)) return new Step(Path.LOCAL, terminal, true);
        if (goal == Goal.TERMINAL && near(actual, transfer)) return legJoin(actual, transfer, terminal);
        if (district) return new Step(Path.DISTRICT, goal == Goal.DOCK ? dock : transfer, goal != Goal.TERMINAL);
        if (withinLocal(actual, transfer)) {
            if (goal == Goal.DOCK && near(actual, transfer)) return districtJoin(floors, actual);
            return new Step(Path.LOCAL, transfer, goal == Goal.TRANSFER);
        }
        if (withinLocal(actual, terminal)) return near(actual, terminal) ? legJoin(actual, terminal, transfer)
                : new Step(Path.LOCAL, terminal, false);
        // An older native save may still contain the same employee on its
        // previous local delivery. Only its exact original dock may join
        // that outlying body back to this district, with the unchanged local
        // distance and native path guards. As it approaches, the ordinary
        // transfer/terminal legs above remain usable; no boundary can strand
        // it between two individually bounded steps.
        if (!withinLocal(actual, dock)) return BLOCKED;
        return goal != Goal.DOCK && near(actual, dock) ? districtJoin(floors, actual) : new Step(Path.LOCAL, dock, goal == Goal.DOCK);
    }

    /** Preserve the original district/HOME radius even if the older body
     * reaches its dock through the local retry rather than a district leg. */
    public static double arrivalRadius(Goal goal, Step step) {
        return step.path() == Path.DISTRICT || goal == Goal.DOCK && step.finalDestination() ? 1.3 : LOCAL_ARRIVAL;
    }

    private static boolean near(Vec3 actual, BlockPos point) {
        return actual.distanceToSqr(Vec3.atBottomCenterOf(point)) <= LOCAL_ARRIVAL * LOCAL_ARRIVAL;
    }

    /** At an exact 24-block terminal span, a body's ordinary arrival radius
     * can still leave it beyond the next endpoint's local limit. A bounded
     * point inside that same admitted leg makes the entire arrival ball fit
     * the next limit. It is not a new terminal or handoff. Native loadedness,
     * walkability and pathfinding must still admit the selected point. */
    private static Step legJoin(Vec3 actual, BlockPos from, BlockPos to) {
        int count = Math.max(1, (int)Math.ceil(Math.sqrt(from.distSqr(to))));
        for (int i = 1; i < count; i++) {
            double fraction = (double)i / count;
            var point = new BlockPos((int)Math.round(from.getX() + (to.getX() - from.getX()) * fraction),
                    (int)Math.round(from.getY() + (to.getY() - from.getY()) * fraction),
                    (int)Math.round(from.getZ() + (to.getZ() - from.getZ()) * fraction));
            if (Math.sqrt(point.distSqr(to)) + LOCAL_ARRIVAL <= LOCAL_LIMIT && withinLocal(actual, point) && !near(actual, point))
                return new Step(Path.LOCAL, point, false);
        }
        return BLOCKED;
    }

    /** A body on a lower approach step can be near a transfer without yet
     * standing on the original district floor. Use one of the plan's actual
     * front-lane waypoints beyond the current arrival radius. Never extend
     * long district navigation to that outlying body or credit an arrival. */
    private static Step districtJoin(List<BlockPos> floors, Vec3 actual) {
        BlockPos closest = null; double distance = Double.POSITIVE_INFINITY;
        for (var floor : floors) for (int x : new int[]{8, 12}) {
            var point = floor.offset(x, 1, -2);
            double candidate = actual.distanceToSqr(Vec3.atBottomCenterOf(point));
            if (candidate > LOCAL_ARRIVAL * LOCAL_ARRIVAL && candidate <= LOCAL_LIMIT * LOCAL_LIMIT && candidate < distance) {
                closest = point; distance = candidate;
            }
        }
        return closest == null ? BLOCKED : new Step(Path.LOCAL, closest, false);
    }

    private static boolean withinLocal(Vec3 actual, BlockPos target) {
        return actual.distanceToSqr(Vec3.atBottomCenterOf(target)) <= LOCAL_LIMIT * LOCAL_LIMIT;
    }

    /** Only the original buildings and front/left lanes admit a long district
     * retry. Nearby foreign ground and roofs cannot extend the local radius. */
    private static boolean contains(BlockPos origin, List<BlockPos> floors, Vec3 actual) {
        var at = BlockPos.containing(actual);
        if (at.getY() < origin.getY() + 1 || at.getY() > origin.getY() + 2) return false;
        for (var floor : floors) {
            int x = at.getX() - floor.getX(), z = at.getZ() - floor.getZ();
            if (x >= 0 && x < FoodDistrictPlan.SITE_SIZE && z >= 0 && z < FoodDistrictPlan.SITE_SIZE) return true;
            if (x >= -3 && x < FoodDistrictPlan.SITE_SPACING - 3 && z >= -5 && z < 0) return true;
            if (floor.getZ() > origin.getZ() && x >= -3 && x < 0 && z >= -FoodDistrictPlan.SITE_SPACING && z < -3) return true;
        }
        return false;
    }
}
