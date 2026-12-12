package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.UncappedProgressionRules;

/** Numerical protection for two currently priced escape maneuvers. This is
 * neither a payment nor a promise that a safe route or native admission exists. */
final class RangedEmergencyReserve {
    private RangedEmergencyReserve(){}
    static double required(double requested,int nativeBaseline,int earnedQuickRange,int movementMultiplier){
        if(!Double.isFinite(requested)||requested<0||nativeBaseline<1||earnedQuickRange<1||earnedQuickRange>32
                ||movementMultiplier<1||movementMultiplier>3)throw new IllegalArgumentException("Actual bounded evasion inputs required");
        // The existing evasion search tries at most eight blocks. Ground
        // Shortcut has the largest footprint; airborne STEP adds only one.
        int footprint=2*(int)Math.ceil(Math.min(8,earnedQuickRange)/1.25);
        int weighted=Math.multiplyExact(footprint,movementMultiplier);
        // Exactly the same fixed-output NOMINAL workload curve as paid
        // emergencyMotion. Fixed output zero makes Intelligence irrelevant.
        int actual=UncappedProgressionRules.quote(UncappedProgressionRules.Band.NOMINAL,0,0,weighted).orElseThrow();
        return Math.max(requested,2.0*Math.max(nativeBaseline,actual));
    }
}
