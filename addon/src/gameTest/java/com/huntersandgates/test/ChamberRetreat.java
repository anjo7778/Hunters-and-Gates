package com.huntersandgates.test;

import java.util.List;

/** Test player only. Rank directions in the known 32x32 trial room.
 * The native movement and collision checks still own every submitted step. */
final class ChamberRetreat {
    record Point(double x, double z) {
        Point along(Point direction, double distance) {
            return new Point(x + direction.x * distance, z + direction.z * distance);
        }
        double clearance() {
            return Math.min(Math.min(x, 32 - x), Math.min(z, 32 - z)) - 1.3;
        }
        // Forward distance to the first chamber boundary, capped at a
        // short planning horizon. This ranks headings, never moves a body.
        double runway(Point heading) {
            return Math.min(9, Math.min(boundary(x, heading.x), boundary(z, heading.z)));
        }
        private static double boundary(double position, double direction) {
            if (Math.abs(direction) < 1e-9) return Double.POSITIVE_INFINITY;
            return (direction > 0 ? 30.7 - position : position - 1.3) / Math.abs(direction);
        }
        double cornerDistance() {
            return Math.hypot(Math.min(x,32-x),Math.min(z,32-z));
        }
        double nearestSquared(List<Point> bodies) {
            double nearest = Double.POSITIVE_INFINITY;
            for (Point body : bodies) {
                double dx = x - body.x, dz = z - body.z;
                nearest = Math.min(nearest, dx * dx + dz * dz);
            }
            return nearest;
        }
    }

    /** A wall can stop the player short of four blocks even with both
     * hostiles centered and stationary. Observe consecutive real ticks,
     * never extrapolate a hit or use the sample as a targeting permission. */
    static final class BreathOpening {
        private Object first, second;
        private Point priorNear, priorFar;
        private int at, steady;

        boolean ready(int age, Object a, Object b, Point near, Point far) {
            double nearSq = near.x * near.x + near.z * near.z;
            double farSq = far.x * far.x + far.z * far.z;
            boolean continuous = age == at + 1 && a == first && b == second
                    && stationary(near, priorNear) && stationary(far, priorFar);
            first = a;
            second = b;
            at = age;
            priorNear = near;
            priorFar = far;
            steady = continuous ? Math.min(4, steady + 1) : 0;
            if (!Double.isFinite(nearSq + farSq) || a == null || b == null || a == b) return false;
            if (nearSq >= 16 && farSq >= 16) return true;
            return steady >= 4 && nearSq >= 4 && farSq >= 4
                    && near.x * far.x + near.z * far.z >= .9 * Math.sqrt(nearSq * farSq);
        }
        private static boolean stationary(Point now, Point before) {
            return before != null && Math.hypot(now.x - before.x, now.z - before.z) <= .02;
        }
    }

    static final double STEP = .24;
    private static final double LOOKAHEAD = 4;
    private static final Point[] HEADINGS = new Point[16];
    static {
        for (int i = 0; i < HEADINGS.length; i++) {
            double angle = i * Math.PI * 2 / HEADINGS.length;
            HEADINGS[i] = new Point(Math.cos(angle), Math.sin(angle));
        }
    }

    /** Open space after a swing, then let the original native reach
     * and sight decisions determine whether another approach is needed. */
    static boolean breakContact(int ticksSinceAttack, double distanceSquared) {
        if (ticksSinceAttack < 0 || !Double.isFinite(distanceSquared) || distanceSquared < 0) return false;
        double radius = ticksSinceAttack < 15 ? 4.5 : 2.8;
        return distanceSquared < radius * radius;
    }

    static Point steer(Point origin, List<Point> originals) {
        if (originals.isEmpty() || originals.size() > 8 || origin.clearance() < 0
                || origin.clearance() > LOOKAHEAD * 2) return null;
        double current = origin.nearestSquared(originals);
        double best = Double.NEGATIVE_INFINITY;
        Point chosen = null;
        for (Point direction : HEADINGS) {
            Point step = origin.along(direction, STEP);
            double closest = step.nearestSquared(originals);
            if (step.clearance() < 0 || !(closest > current + 1e-7)) continue;
            // A straight retreat can be legal this tick and still lead into a
            // corner. Prefer room to turn while that option is still open.
            Point projected = origin.along(direction, LOOKAHEAD);
            double score = Math.sqrt(projected.nearestSquared(originals))
                    + Math.min(LOOKAHEAD, projected.clearance()) * 1.4
                    + origin.runway(direction) * 1.6
                    // Two long lanes can be equally safe now, yet only
                    // one of them leaves space to turn past a second wall.
                    + Math.min(12,projected.cornerDistance());
            if (score > best) {
                best = score;
                chosen = direction;
            }
        }
        return chosen;
    }
}
