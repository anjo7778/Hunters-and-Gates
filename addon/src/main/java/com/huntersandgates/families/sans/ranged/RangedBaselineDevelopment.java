package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.PowerMastery;
import java.util.Objects;

/** Ordinary earned native family mastery only. The legacy TRANSCENDENT name
 * cannot certify the redesigned Beyond the Sovereign trial, Partial/Complete
 * Authority or Divine Qualification. Those need their separate actual earned
 * checkpoint owner. Character level is deliberately not an input. */
public final class RangedBaselineDevelopment {
    private RangedBaselineDevelopment() {}
    public static RangedDevelopmentLimits fromMastery(PowerMastery actualEarnedMastery){
        return switch(Objects.requireNonNull(actualEarnedMastery)){
            case BEGINNER -> RangedDevelopmentLimits.BEGINNER;
            case INTERMEDIATE -> RangedDevelopmentLimits.INTERMEDIATE;
            case ADVANCED -> RangedDevelopmentLimits.ADVANCED;
            case EXPERT -> RangedDevelopmentLimits.MASTER;
            case MASTER,TRANSCENDENT -> RangedDevelopmentLimits.MONARCH;
        };
    }
}
