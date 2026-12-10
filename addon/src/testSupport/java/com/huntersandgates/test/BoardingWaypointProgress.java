package com.huntersandgates.test;

/** Input guidance only: consume a supported stair waypoint after landing at
 * its height, rather than skipping a half-block step while still below it. */
public final class BoardingWaypointProgress {
    private BoardingWaypointProgress() {}
    public static boolean reached(double horizontalDistanceSquared,double verticalDifference,boolean onGround){
        return onGround&&horizontalDistanceSquared>=0&&horizontalDistanceSquared<.16
                &&Math.abs(verticalDifference)<.02;
    }
}
