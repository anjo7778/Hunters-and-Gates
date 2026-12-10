package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedDevelopmentLimitsTest {
    @Test void standardTitanAndUltimateUseTheSameRemainingPoints(){
        var stage=RangedDevelopmentLimits.PARTIAL_AUTHORITY;
        assertTrue(stage.fitsBlasters(3,0,3));
        assertFalse(stage.fitsBlasters(4,0,3));
        assertFalse(stage.fitsBlasters(12,1,0));
        assertFalse(stage.fitsBlasters(0,Integer.MAX_VALUE,Integer.MAX_VALUE));
        assertFalse(stage.fitsBlasters(-1,1,0));
    }
    @Test void boneScaleConsumesItsActualWeightedWorkload(){
        var stage=RangedDevelopmentLimits.TRANSCENDENT;
        assertTrue(stage.fitsBones(248,0,0,1));
        assertFalse(stage.fitsBones(249,0,0,1));
        assertFalse(stage.fitsBones(0,Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE));
        assertFalse(stage.fitsBones(0,0,0,0));
    }
    @Test void unknownPersistedStageIsNeverUpgradedAndRecoveryHasNoZeroTickMode(){
        assertTrue(RangedDevelopmentLimits.byId("future_divine_plus").isEmpty());
        for(var stage:RangedDevelopmentLimits.values())assertTrue(stage.dodgeRecoveryTicks>=1);
        assertEquals(48,RangedDevelopmentLimits.DIVINE.blasterPoints);
        assertEquals(256,RangedDevelopmentLimits.DIVINE.bonePoints);
    }
}
