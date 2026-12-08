package com.huntersandgates.test;

import com.huntersandgates.power.PowerCombat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Read-only, bounded positioning guidance for the controlled Monarch trial
 * fixture. These waypoints grant no native movement intent or trial outcome.
 */
public final class MonarchTrialPositioning {
    private static final double EPSILON = 1.0e-6;
    private static final double MAX_ROUTE_DISTANCE = 64;
    private static final double MAX_STEP_DISTANCE = 4;
    private static final double SUPPORT_SAMPLE_DISTANCE = .25;
    private static final int MAX_WAYPOINTS = 256;

    private MonarchTrialPositioning() {}

    /**
     * Plan on the participant's current floor through already-loaded original
     * room columns. The caller must recheck its actual hostile pair at the
     * returned endpoint: the existing pathfinder may stop near the requested
     * goal. No actor is moved and no chunk is requested by this helper.
     */
    public static Optional<List<Vec3>> route(ServerLevel level, LivingEntity participant,
            LivingEntity npc, Vec3 goal, Predicate<BlockPos> inRoom,
            Predicate<BlockPos> inRoomColumn) {
        if (!actorReady(level, participant) || !actorReady(level, npc)
                || inRoom == null || inRoomColumn == null || !finite(goal)) return Optional.empty();
        Vec3 start = participant.position();
        if (!finite(start) || start.distanceToSqr(goal) > MAX_ROUTE_DISTANCE * MAX_ROUTE_DISTANCE
                || Math.abs(start.y - goal.y) > EPSILON) return Optional.empty();

        if (safeSegment(level, participant, start, goal, inRoom, MAX_ROUTE_DISTANCE)
                && safeSegment(level, npc, start, goal, inRoom, MAX_ROUTE_DISTANCE)) {
            int steps = Math.max(1, (int) Math.ceil(start.distanceTo(goal) / MAX_STEP_DISTANCE));
            var points = new ArrayList<Vec3>(steps);
            for (int step = 1; step <= steps; step++) points.add(start.lerp(goal, step / (double) steps));
            return Optional.of(List.copyOf(points));
        }

        // BoardingApproachPath probes below the current floor while finding
        // support. The spatial column predicate deliberately ignores height;
        // every returned foot point is checked against exact room bounds below.
        Predicate<BlockPos> loadedColumns = position -> level.hasChunkAt(position)
                && inRoomColumn.test(position);
        double width = Math.max(width(participant), width(npc));
        double height = Math.max(height(participant), height(npc));
        var planned = BoardingApproachPath.findFlat(level, loadedColumns, start, goal, width, height,
                state -> true);
        if (planned.isEmpty() || planned.get().isEmpty()
                || planned.get().size() > MAX_WAYPOINTS) return Optional.empty();

        var points = new ArrayList<Vec3>();
        Vec3 previous = start;
        for (Vec3 next : planned.get()) {
            if (!finite(next) || next.distanceToSqr(start) > MAX_ROUTE_DISTANCE * MAX_ROUTE_DISTANCE
                    || Math.abs(next.y - start.y) > EPSILON
                    || !safeStep(level, participant, previous, next, inRoom)
                    || !safeStep(level, npc, previous, next, inRoom)) return Optional.empty();
            // The first centered node is checked from the actual participant
            // position, including a non-centered initial alignment.
            if (previous.distanceToSqr(next) > EPSILON * EPSILON) points.add(next);
            previous = next;
        }
        if (points.isEmpty()) points.add(previous);
        return Optional.of(List.copyOf(points));
    }

    /** Revalidate one actual, flat, supported step before the fixture moves. */
    public static boolean safeStep(ServerLevel level, LivingEntity actor, Vec3 from, Vec3 to,
            Predicate<BlockPos> inRoom) {
        return safeSegment(level, actor, from, to, inRoom, MAX_STEP_DISTANCE);
    }

    private static boolean safeSegment(ServerLevel level, LivingEntity actor, Vec3 from, Vec3 to,
            Predicate<BlockPos> inRoom, double maximumDistance) {
        if (!actorReady(level, actor) || inRoom == null || !finite(from) || !finite(to)
                || Math.abs(from.y - to.y) > EPSILON) return false;
        double distance = from.distanceTo(to);
        if (!Double.isFinite(distance) || distance > maximumDistance + EPSILON) return false;
        var delta = to.subtract(from);
        var swept = actor.getBoundingBox().move(from.subtract(actor.position())).expandTowards(delta);
        if (!PowerCombat.isLoadedAndUnobstructed(level, actor, swept)
                || level.containsAnyLiquid(swept)) return false;

        Predicate<BlockPos> loaded = level::hasChunkAt;
        int samples = Math.max(1, (int) Math.ceil(distance / SUPPORT_SAMPLE_DISTANCE));
        for (int sample = 0; sample <= samples; sample++) {
            Vec3 feet = from.lerp(to, sample / (double) samples);
            if (!inRoom.test(BlockPos.containing(feet))
                    || !BoardingApproachPath.supported(level, loaded, feet, width(actor), height(actor)))
                return false;
        }
        return true;
    }

    private static boolean actorReady(ServerLevel level, LivingEntity actor) {
        if (level == null || actor == null || actor.level() != level || actor.isRemoved()
                || !actor.isAlive() || !finite(actor.position())) return false;
        double width = width(actor), height = height(actor);
        return Double.isFinite(width) && Double.isFinite(height)
                && width > 0 && width <= 2 && height > 0 && height <= 4;
    }

    private static double width(LivingEntity actor) {
        var box = actor.getBoundingBox();
        return Math.max(box.getXsize(), box.getZsize());
    }

    private static double height(LivingEntity actor) { return actor.getBoundingBox().getYsize(); }

    private static boolean finite(Vec3 point) {
        return point != null && Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
    }
}
