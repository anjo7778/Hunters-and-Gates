package com.huntersandgates.monarch;

/** Geometry only: a qualifying move still needs its original native target, lease and paid trial receipt. */
public final class VoidTrialTravelRules {
    private VoidTrialTravelRules() {}
    /** A native flank is an offensive approach only when its original
     * destination genuinely closes distance. Sideways and retreating lanes
     * cannot authorize an advancing teleport. */
    public static boolean approachingFlank(boolean personal,boolean awaitingEvasion,String intent,
                                           double currentDistanceSquared,double destinationDistanceSquared){
        return personal&&awaitingEvasion&&"FLANK".equals(intent)
                &&Double.isFinite(currentDistanceSquared)&&Double.isFinite(destinationDistanceSquared)
                &&currentDistanceSquared>0&&destinationDistanceSquared>=0
                &&destinationDistanceSquared+1.0e-6<currentDistanceSquared;
    }

    /** Candidate must be in the bounded local search and beyond native teleport's range+2 minimum. */
    public static boolean pursuitCandidate(double distanceSquared, double range) {
        return pursuitCandidate(distanceSquared,range,false);
    }
    /** Personal trials need a genuine four-block approach, not necessarily the full range. */
    public static boolean pursuitCandidate(double distanceSquared,double range,boolean personal){
        if (!Double.isFinite(distanceSquared) || !Double.isFinite(range) || range < 4 || range > 64)
            return false;
        double minimum = (personal?4:range) + 2;
        return distanceSquared > minimum * minimum && distanceSquared <= 16 * 16;
    }

    /** A different enemy is not useful merely because its identity satisfies the trial. */
    public static boolean keepPursuitTarget(boolean matchesRelation, double distanceSquared, double range) {
        return matchesRelation && pursuitCandidate(distanceSquared, range);
    }
    public static boolean keepPursuitTarget(boolean matchesRelation,double distanceSquared,double range,boolean personal){
        return matchesRelation&&pursuitCandidate(distanceSquared,range,personal);
    }
    /** Keep two blocks before the native target and retain the original maximum range. */
    public static double personalReach(double range,double distance){
        if(!Double.isFinite(range)||range<4||range>64||!Double.isFinite(distance)||distance<=6)return 0;
        return Math.min(range,distance-2);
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
