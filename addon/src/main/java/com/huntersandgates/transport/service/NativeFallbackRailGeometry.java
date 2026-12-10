package com.huntersandgates.transport.service;

import java.util.function.Supplier;

/**
 * One immutable native RailMath per PathData, scoped to its client fallback
 * construction. The native Rail is still constructed on every miss and keeps
 * its own mutable signals/reservations. No native lookup or cooldown is cached.
 */
public final class NativeFallbackRailGeometry {
    private static final ThreadLocal<NativeFallbackRailGeometry> CURRENT = new ThreadLocal<>();
    private Key key;
    private Object geometry;

    /** Exact inputs to the pinned native RailMath constructor, after Rail has
     * normalized its endpoint order. Finite double equality retains signed zero. */
    public record Key(long x1, long y1, long z1, int angle1,
                      long x2, long y2, long z2, int angle2, int shape,
                      double verticalRadius, int tiltPoints,
                      double tiltAngle1, double tiltDistance1a, double tiltAngle1a,
                      double tiltAngle1b, double tiltDistance1b, double tiltMiddle,
                      double tiltDistance2b, double tiltAngle2b, double tiltAngle2a,
                      double tiltDistance2a, double tiltAngle2) {
        private boolean finite() {
            return Double.isFinite(verticalRadius) && Double.isFinite(tiltAngle1)
                    && Double.isFinite(tiltDistance1a) && Double.isFinite(tiltAngle1a)
                    && Double.isFinite(tiltAngle1b) && Double.isFinite(tiltDistance1b)
                    && Double.isFinite(tiltMiddle) && Double.isFinite(tiltDistance2b)
                    && Double.isFinite(tiltAngle2b) && Double.isFinite(tiltAngle2a)
                    && Double.isFinite(tiltDistance2a) && Double.isFinite(tiltAngle2);
        }
    }

    /** The scope never outlives the original synchronous fallback invocation. */
    public <T> T construct(Supplier<T> original) {
        var previous = CURRENT.get();
        CURRENT.set(this);
        try { return original.get(); }
        finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    public static boolean active() { return CURRENT.get() != null; }

    /** Only the exact constructor wrapper supplies/receives native RailMath.
     * Other constructors, failures and nonfinite inputs retain their original path. */
    public static Object geometry(Key key, Supplier<?> original) {
        var current = CURRENT.get();
        return current == null || key == null || !key.finite()
                ? original.get() : current.reuse(key, original);
    }

    private synchronized Object reuse(Key next, Supplier<?> original) {
        if (geometry != null && next.equals(key)) return geometry;
        Object created = original.get();
        // Never retain a failed/absent construction, or more than one geometry.
        if (created != null) { key = next; geometry = created; }
        return created;
    }
}
