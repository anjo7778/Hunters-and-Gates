package com.huntersandgates.test;

import java.util.List;

/** Fixture input policy only. Geometry comes from the original rendered MTR
 * boarding call and the actual loaded quay collision shapes. This class does
 * not simulate movement, grant a ride, or change native collision rules. */
public final class FerryBoardingPolicy {
    public static final double ENTRY_INSET = .05;
    public static final double MIN_SUPPORT_DEPTH = .20;
    public static final long MAX_POSE_AGE_TICKS = 1;
    private FerryBoardingPolicy() {}

    public record Point(double x, double y, double z) {
        public Point {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))
                throw new IllegalArgumentException("Non-finite boarding point");
        }
        public Point add(Point other) { return new Point(x + other.x, y + other.y, z + other.z); }
        public Point subtract(Point other) { return new Point(x - other.x, y - other.y, z - other.z); }
        public Point scale(double amount) { return new Point(x * amount, y * amount, z * amount); }
        public double dot(Point other) { return x * other.x + y * other.y + z * other.z; }
        public double distanceSquared(Point other) { var delta = subtract(other); return delta.dot(delta); }
    }
    public record Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        public Box {
            new Point(minX, minY, minZ); new Point(maxX, maxY, maxZ);
            if (minX > maxX || minY > maxY || minZ > maxZ) throw new IllegalArgumentException("Inverted boarding box");
        }
        /** Pinned MTR boxContains: exact horizontal bounds, native .75 step allowance. */
        public boolean containsNative(Point local) {
            return local.x >= minX && local.x <= maxX && local.z >= minZ && local.z <= maxZ
                    && local.y >= minY - .75 && local.y <= maxY + .75;
        }
    }
    public record Frame(Point origin, Point xAxis, Point yAxis, Point zAxis) {
        public Frame {
            for (Point axis : List.of(xAxis, yAxis, zAxis))
                if (Math.abs(axis.dot(axis) - 1) > 1e-5) throw new IllegalArgumentException("Non-unit rendered axis");
            if (Math.abs(xAxis.dot(yAxis)) > 1e-5 || Math.abs(xAxis.dot(zAxis)) > 1e-5
                    || Math.abs(yAxis.dot(zAxis)) > 1e-5) throw new IllegalArgumentException("Non-orthogonal rendered frame");
        }
        public Point world(Point local) { return origin.add(xAxis.scale(local.x)).add(yAxis.scale(local.y)).add(zAxis.scale(local.z)); }
        public Point local(Point world) {
            Point delta = world.subtract(origin);
            return new Point(delta.dot(xAxis), delta.dot(yAxis), delta.dot(zAxis));
        }
    }
    public record Target(Point feet, double supportDepth, Box doorway, Frame frame) {}
    public enum Reason { ACTUAL_RIDER, WAIT_OPEN_DOOR, WAIT_CROUCH, WAIT_SUPPORTED_FOOTING, INSIDE_NATIVE_DOOR, APPROACH_NATIVE_DOOR }
    public record Decision(boolean forward, boolean crouch, Reason reason) {}

    /** Choose the supported side of the original thin doorway, slightly inside
     * its edge. The center can leave too little foot overlap with the quay. */
    public static Target target(Box doorway, Frame frame, List<Box> supports, double halfWidth, Point player) {
        if (!Double.isFinite(halfWidth) || halfWidth <= 0 || supports.size() > 128) return null;
        double inset = Math.min(ENTRY_INSET, (doorway.maxX - doorway.minX) / 4);
        if (inset <= 0 || doorway.maxZ <= doorway.minZ) return null;
        Target best = null;
        for (double x : new double[]{doorway.minX + inset, doorway.maxX - inset}) {
            Point rendered = frame.world(new Point(x, doorway.minY, (doorway.minZ + doorway.maxZ) / 2));
            for (Box support : supports) {
                // Actual support sets foot height. It must still lie in the
                // original native step allowance; no synthetic jump is used.
                Point feet = new Point(rendered.x, support.maxY, rendered.z);
                if (!doorway.containsNative(frame.local(feet))) continue;
                double depth = supportDepth(feet, List.of(support), halfWidth);
                if (depth + 1e-9 < MIN_SUPPORT_DEPTH) continue;
                if (best == null || depth > best.supportDepth + 1e-9
                        || Math.abs(depth - best.supportDepth) <= 1e-9
                        && feet.distanceSquared(player) < best.feet.distanceSquared(player))
                    best = new Target(feet, depth, doorway, frame);
            }
        }
        return best;
    }

    /** Positive overlap with an actual solid foot support. The score is the
     * smaller horizontal overlap, so a sliver along either axis is rejected. */
    public static double supportDepth(Point feet, List<Box> supports, double halfWidth) {
        if (!Double.isFinite(halfWidth) || halfWidth <= 0) return 0;
        double best = 0;
        for (Box support : supports) {
            if (Math.abs(feet.y - support.maxY) > 1e-5) continue;
            double x = Math.min(feet.x + halfWidth, support.maxX) - Math.max(feet.x - halfWidth, support.minX);
            double z = Math.min(feet.z + halfWidth, support.maxZ) - Math.max(feet.z - halfWidth, support.minZ);
            best = Math.max(best, Math.min(x, z));
        }
        return best;
    }

    public static Decision decide(boolean actualRider, long expectedVehicle, long observedVehicle,
            long nowTick, long observedTick, boolean open, boolean actualCrouch, boolean onGround,
            Point feet, Target target, List<Box> supports, double halfWidth) {
        // Native client boarding wins immediately, even while the ordinary
        // server acknowledgement is still pending. Never hold native dismount.
        if (actualRider) return new Decision(false, false, Reason.ACTUAL_RIDER);
        if (expectedVehicle == 0 || expectedVehicle != observedVehicle || !open || target == null
                || nowTick < observedTick || nowTick - observedTick > MAX_POSE_AGE_TICKS)
            return new Decision(false, true, Reason.WAIT_OPEN_DOOR);
        if (!actualCrouch) return new Decision(false, true, Reason.WAIT_CROUCH);
        if (!onGround || supportDepth(feet, supports, halfWidth) <= 0)
            return new Decision(false, true, Reason.WAIT_SUPPORTED_FOOTING);
        // Stop chasing the point as soon as the real foot position overlaps
        // the exact observed native door. MTR alone decides whether to mount.
        if (target.doorway.containsNative(target.frame.local(feet)))
            return new Decision(false, true, Reason.INSIDE_NATIVE_DOOR);
        return new Decision(true, true, Reason.APPROACH_NATIVE_DOOR);
    }
}
