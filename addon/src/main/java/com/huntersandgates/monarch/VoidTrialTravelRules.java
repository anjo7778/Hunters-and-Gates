package com.huntersandgates.monarch;

/** Geometry only: a qualifying move still needs its original native target, lease and paid trial receipt. */
public final class VoidTrialTravelRules {
    private VoidTrialTravelRules() {}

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
