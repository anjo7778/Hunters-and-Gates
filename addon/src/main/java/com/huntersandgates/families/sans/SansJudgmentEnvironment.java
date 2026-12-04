package com.huntersandgates.families.sans;

import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerCombat.LoadedClearance;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Read-only Final Judgment throw planning. A plan never grants movement, control or damage.
 * The caller must still admit native resistance and revalidate every physical movement. */
public final class SansJudgmentEnvironment {
    public static final double PLANE_TOLERANCE = .05;
    private static final double CONTACT_CLEARANCE = .02;
    private static final int CONTACT_STEPS = 16;

    public record Plan(Vec3 start, Vec3 destination, Vec3 direction, boolean surfaceHit, AABB destinationBody) {
        public Vec3 delta() { return destination.subtract(start); }
    }

    private SansJudgmentEnvironment() {}

    /** Delayed casts retain the same paid source and owner-to-body range. */
    public static Optional<Plan> plan(FamilyExecution execution, LivingEntity target,
            SansJudgmentTimeline.Plane plane, SansJudgmentTimeline.Direction direction) {
        if (execution == null || !execution.paidSource() || target == null
                || target.level() != execution.level()) return Optional.empty();
        return inspect(execution.level(), target, plane, direction).filter(plan ->
                execution.actor().position().distanceToSqr(plan.start()) <= execution.limits().range() * execution.limits().range()
                        && execution.actor().position().distanceToSqr(plan.destination()) <= execution.limits().range() * execution.limits().range());
    }

    /** Actual native geometry only; exposed separately so terrain fixtures need no synthetic paid lease.
     * Expanding the whole body conservatively covers diagonal travel, matching the movement executor.
     * Unknown terrain anywhere in the twelve-block search, including shape-neighbor reads, aborts. */
    public static Optional<Plan> inspect(ServerLevel level, LivingEntity target,
            SansJudgmentTimeline.Plane plane, SansJudgmentTimeline.Direction direction) {
        if (level == null || target == null || target.level() != level || !target.isAlive() || target.isRemoved()
                || target.isPassenger() || target.isVehicle() || plane == null || direction == null)
            return Optional.empty();
        Vec3 start = target.position();
        if (!Double.isFinite(start.lengthSqr())) return Optional.empty();
        var point = new SansJudgmentTimeline.Point(start.x, start.y, start.z);
        var projected = plane.project(point);
        if (start.distanceToSqr(new Vec3(projected.x(), projected.y(), projected.z())) > PLANE_TOLERANCE * PLANE_TOLERANCE)
            return Optional.empty(); // Do not drag a voluntarily displaced victim back onto the plane.
        var axis = plane.direction(direction);
        Vec3 travel = new Vec3(axis.x(), axis.y(), axis.z());
        AABB body = target.getBoundingBox();
        if (body.getXsize() > 8 || body.getYsize() > 16 || body.getZsize() > 8
                || PowerCombat.loadedClearance(level, target, body) != LoadedClearance.CLEAR)
            return Optional.empty();
        double maximum = SansJudgmentTimeline.SURFACE_RANGE;
        LoadedClearance search = clearance(level, target, body, travel, maximum);
        if (search == LoadedClearance.UNAVAILABLE) return Optional.empty();
        boolean surface = search == LoadedClearance.BLOCKED;
        double distance;
        if (!surface) {
            distance = SansJudgmentTimeline.FLOATING_RANGE;
        } else {
            double clear = 0, blocked = maximum;
            for (int i = 0; i < CONTACT_STEPS; i++) {
                double middle = (clear + blocked) / 2;
                LoadedClearance probe = clearance(level, target, body, travel, middle);
                if (probe == LoadedClearance.UNAVAILABLE) return Optional.empty();
                if (probe == LoadedClearance.CLEAR) clear = middle;
                else blocked = middle;
            }
            distance = Math.max(0, clear - CONTACT_CLEARANCE);
        }
        if (clearance(level, target, body, travel, distance) != LoadedClearance.CLEAR) return Optional.empty();
        Vec3 delta = travel.scale(distance);
        return Optional.of(new Plan(start, start.add(delta), travel, surface, body.move(delta)));
    }

    private static LoadedClearance clearance(ServerLevel level, LivingEntity target, AABB body, Vec3 direction, double distance) {
        return PowerCombat.loadedClearance(level, target, body.expandTowards(direction.scale(distance)));
    }
}
