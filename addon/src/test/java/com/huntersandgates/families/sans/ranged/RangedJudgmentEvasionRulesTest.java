package com.huntersandgates.families.sans.ranged;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedJudgmentEvasionRulesTest {
    private static final Vec3 FROM=new Vec3(0,1,-8),TO=new Vec3(0,1,8);
    private static final AABB BEFORE=new AABB(-.3,0,-.3,.3,1.8,.3),SAFE=BEFORE.move(2.5,0,0);
    @Test void actualPaidArrivalAndLaterBodyBothHaveToMissTheOriginalTrajectory(){
        assertTrue(RangedJudgmentEvasionRules.actualMiss(FROM,TO,1.2,BEFORE,SAFE,SAFE.move(.2,0,0)));
        assertFalse(RangedJudgmentEvasionRules.actualMiss(FROM,TO,1.2,BEFORE,BEFORE,SAFE));
        assertFalse(RangedJudgmentEvasionRules.actualMiss(FROM,TO,1.2,BEFORE,SAFE,BEFORE));
        assertFalse(RangedJudgmentEvasionRules.actualMiss(FROM,TO,1.2,SAFE,SAFE,SAFE));
    }
    @Test void terrainBeforeTheOriginalBodyCannotTurnANeverDangerousRayIntoEvidence(){
        assertFalse(RangedJudgmentEvasionRules.actualMiss(FROM,new Vec3(0,1,-3),1.2,BEFORE,SAFE,SAFE));
        assertFalse(RangedJudgmentEvasionRules.actualMiss(FROM,new Vec3(0,1,129),1.2,BEFORE,SAFE,SAFE));
        for(double width:new double[]{0,-1,4.01,Double.NaN})assertFalse(RangedJudgmentEvasionRules.actualMiss(FROM,TO,width,BEFORE,SAFE,SAFE));
    }
    @Test void aRealLaterNativeTickIsRequiredWithinTheOriginalShortForecast(){
        assertTrue(RangedJudgmentEvasionRules.firingWindow(10,10));assertTrue(RangedJudgmentEvasionRules.firingWindow(10,14));
        assertFalse(RangedJudgmentEvasionRules.firingWindow(10,9));assertFalse(RangedJudgmentEvasionRules.firingWindow(10,15));
        assertFalse(RangedJudgmentEvasionRules.firingWindow(-1,0));
        assertFalse(RangedJudgmentEvasionRules.verificationWindow(14,14));
        assertTrue(RangedJudgmentEvasionRules.verificationWindow(14,15));assertTrue(RangedJudgmentEvasionRules.verificationWindow(14,16));
        assertFalse(RangedJudgmentEvasionRules.verificationWindow(14,17));
        assertFalse(RangedJudgmentEvasionRules.firingWindow(1,Integer.MAX_VALUE));
    }
    @Test void positiveHealthOrAbsorptionLossCannotBeHiddenByTheOtherReservoir(){
        assertTrue(RangedJudgmentEvasionRules.noLoss(20,4,20,4));
        assertFalse(RangedJudgmentEvasionRules.noLoss(20,4,19,5));
        assertFalse(RangedJudgmentEvasionRules.noLoss(20,4,21,3));
        for(float value:new float[]{Float.NaN,Float.POSITIVE_INFINITY,-1}){
            assertFalse(RangedJudgmentEvasionRules.noLoss(20,0,value,0));
            assertFalse(RangedJudgmentEvasionRules.noLoss(20,0,20,value));
        }
        assertFalse(RangedJudgmentEvasionRules.noLoss(0,0,20,0));
    }
}
