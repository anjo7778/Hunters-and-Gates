package com.huntersandgates.test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;

/** Fixture input policy only. Geometry comes from the original rendered MTR
 * boarding call and the actual loaded quay collision shapes. This class does
 * not simulate movement, grant a ride, or change native collision rules. */
public final class FerryBoardingPolicy {
    public static final double ENTRY_INSET = .05;
    public static final double MIN_SUPPORT_DEPTH = .20;
    private FerryBoardingPolicy() {}

    /** An original RenderVehicles.render inventory. Client ticks do not advance
     * its epoch; only the original renderer supplies a new pose observation. */
    public record RenderPass<T>(long epoch, boolean complete, List<T> readings) {
        public RenderPass { readings = List.copyOf(readings); }
    }

    /** Bounded observation only. Starting a native pass invalidates all previous
     * cars, including those omitted by culling or itinerary/resource changes.
     * Nothing from an unfinished pass is available to the input controller. */
    public static final class RenderPassInventory<K,T> {
        private final int maximum;
        private final Map<K,T> pending = new LinkedHashMap<>();
        private List<T> published = List.of();
        private long epoch;
        private boolean collecting, complete;
        public RenderPassInventory(int maximum) {
            if (maximum < 1) throw new IllegalArgumentException("Invalid rendered inventory bound");
            this.maximum = maximum;
        }
        public long begin() {
            if (collecting) throw fail("Previous native render pass did not complete");
            if (epoch == Long.MAX_VALUE) throw fail("Native render epoch exhausted");
            invalidate(); collecting = true;
            return ++epoch;
        }
        public long epoch() { return epoch; }
        public void record(long capturedEpoch, K key, T reading) {
            if (!collecting || capturedEpoch != epoch)
                throw fail("Original boarding call is outside its native render pass");
            if (key == null || reading == null) throw fail("Missing original rendered reading");
            if (!pending.containsKey(key) && pending.size() == maximum)
                throw fail("Bounded rendered car inventory exceeded");
            pending.put(key, reading);
        }
        public void finish(long completedEpoch) {
            if (!collecting || completedEpoch != epoch)
                throw fail("Native render completion does not match its pass");
            published = List.copyOf(pending.values()); pending.clear();
            collecting = false; complete = true;
        }
        public void invalidate() {
            pending.clear(); published = List.of(); collecting = false; complete = false;
        }
        public RenderPass<T> snapshot() { return new RenderPass<>(epoch, complete, published); }
        private IllegalStateException fail(String message) {
            invalidate(); return new IllegalStateException(message);
        }
    }

    public record Point(double x, double y, double z) {
        public Point {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))
                throw new IllegalArgumentException("Non-finite boarding point: " + x + "," + y + "," + z);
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
    /** One independently sampled native direction. Native float-table rotations
     * need not have unit axes, and the opposite direction need not be its inverse. */
    public record Affine(Point inputOrigin, Point outputOrigin, Point xAxis, Point yAxis, Point zAxis) {
        public Affine {
            Objects.requireNonNull(inputOrigin); Objects.requireNonNull(outputOrigin);
            double determinant = xAxis.x * (yAxis.y * zAxis.z - yAxis.z * zAxis.y)
                    - yAxis.x * (xAxis.y * zAxis.z - xAxis.z * zAxis.y)
                    + zAxis.x * (xAxis.y * yAxis.z - xAxis.z * yAxis.y);
            if (!Double.isFinite(determinant) || determinant == 0)
                throw new IllegalArgumentException("Degenerate rendered affine map: determinant=" + determinant);
        }
        public static Affine sample(Point at, UnaryOperator<Point> nativeTransform) {
            Point origin = nativeTransform.apply(at);
            return new Affine(at, origin,
                    nativeTransform.apply(at.add(new Point(1,0,0))).subtract(origin),
                    nativeTransform.apply(at.add(new Point(0,1,0))).subtract(origin),
                    nativeTransform.apply(at.add(new Point(0,0,1))).subtract(origin));
        }
        public Point apply(Point input) {
            Point delta = input.subtract(inputOrigin);
            return outputOrigin.add(xAxis.scale(delta.x)).add(yAxis.scale(delta.y)).add(zAxis.scale(delta.z));
        }
        /** Sampling translated points and recombining their axes has double
         * roundoff. This bound checks the observer only; it never pads a door,
         * support shape or the native containment predicate. */
        public double roundoffAllowance(Point input, Point expected) {
            Point delta = input.subtract(inputOrigin);
            double scale = Math.max(1, Math.max(maxAbs(input), Math.max(maxAbs(inputOrigin),
                    Math.max(maxAbs(outputOrigin), maxAbs(expected)))));
            double amplification = 1 + Math.abs(delta.x) * Math.max(1, maxAbs(xAxis))
                    + Math.abs(delta.y) * Math.max(1, maxAbs(yAxis))
                    + Math.abs(delta.z) * Math.max(1, maxAbs(zAxis));
            double allowance = 64 * Math.ulp(scale) * amplification;
            if (!Double.isFinite(allowance)) throw new IllegalArgumentException("Non-finite affine roundoff bound");
            return allowance;
        }
    }
    public record Frame(Affine forwards, Affine backwards) {
        public Frame { Objects.requireNonNull(forwards); Objects.requireNonNull(backwards); }
        public static Frame capture(Point nativeWorldOrigin, UnaryOperator<Point> forwards,
                UnaryOperator<Point> backwards) {
            return new Frame(Affine.sample(new Point(0,0,0), forwards),
                    Affine.sample(nativeWorldOrigin, backwards));
        }
        public Point origin() { return forwards.outputOrigin; }
        public Point xAxis() { return forwards.xAxis; }
        public Point yAxis() { return forwards.yAxis; }
        public Point zAxis() { return forwards.zAxis; }
        public Point world(Point local) { return forwards.apply(local); }
        public Point local(Point world) { return backwards.apply(world); }
        public TupleCheck checkLocal(Point world, Point originalLocal) {
            Point derived = local(world);
            return new TupleCheck(derived, maxAbs(derived.subtract(originalLocal)),
                    backwards.roundoffAllowance(world, originalLocal));
        }
    }
    public record TupleCheck(Point derived, double maxError, double allowance) {
        public boolean matches() { return Double.isFinite(maxError) && Double.isFinite(allowance)
                && maxError >= 0 && allowance >= 0 && maxError <= allowance; }
    }
    private static double maxAbs(Point point) {
        return Math.max(Math.abs(point.x), Math.max(Math.abs(point.y), Math.abs(point.z)));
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
            long currentPass, long observedPass, boolean completedPass, boolean open, boolean actualCrouch, boolean onGround,
            Point feet, Target target, List<Box> supports, double halfWidth) {
        // Native client boarding wins immediately, even while the ordinary
        // server acknowledgement is still pending. Never hold native dismount.
        if (actualRider) return new Decision(false, false, Reason.ACTUAL_RIDER);
        if (expectedVehicle == 0 || expectedVehicle != observedVehicle || !open || target == null
                || !completedPass || currentPass <= 0 || observedPass != currentPass)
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
