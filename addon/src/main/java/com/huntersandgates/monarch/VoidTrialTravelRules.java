package com.huntersandgates.monarch;

/** Geometry only: a qualifying move still needs its original native target, lease and paid trial receipt. */
public final class VoidTrialTravelRules {
    private VoidTrialTravelRules() {}

    /** Candidate must be in the bounded local search and beyond native teleport's range+2 minimum. */
    public static boolean pursuitCandidate(double distanceSquared, double range) {
        if (!Double.isFinite(distanceSquared) || !Double.isFinite(range) || range < 4 || range > 64)
            return false;
        double minimum = range + 2;
        return distanceSquared > minimum * minimum && distanceSquared <= 16 * 16;
    }

    /** A different enemy is not useful merely because its identity satisfies the trial. */
    public static boolean keepPursuitTarget(boolean matchesRelation, double distanceSquared, double range) {
        return matchesRelation && pursuitCandidate(distanceSquared, range);
    }

    public static boolean qualifies(double movedSquared, double startDistanceSquared,
                                     double endDistanceSquared, double range) {
        if (!Double.isFinite(movedSquared) || !Double.isFinite(startDistanceSquared)
                || !Double.isFinite(endDistanceSquared) || !Double.isFinite(range)
                || range < 4 || range > 64 || startDistanceSquared < 0 || endDistanceSquared < 0)
            return false;
        return movedSquared >= 16 && movedSquared <= range * range + 1.0e-6
                && endDistanceSquared < startDistanceSquared;
    }
}
