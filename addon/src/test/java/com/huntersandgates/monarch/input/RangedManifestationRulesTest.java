package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedManifestationRules;
import com.huntersandgates.progression.RangedJudgmentBudget;
import com.huntersandgates.progression.UncappedProgressionRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedManifestationRulesTest {
    private static java.util.Optional<RangedJudgmentBudget.WorkPlan> low(double intelligence,double mana,double reserve){
        return RangedJudgmentBudget.quoteWorkload(new RangedJudgmentBudget.Snapshot(intelligence,mana,reserve,1,0,0),
                RangedManifestationRules.WORK_WEIGHT,intelligence*RangedManifestationRules.LOW_OUTPUT,1,UncappedProgressionRules.Band.NOMINAL);
    }
    @Test void inflatingOnlyTheReservoirCannotInflateTheSameLowWorkPrice(){
        for(double intelligence:new double[]{0,1,100,10_000,1_000_000}){
            var ordinary=low(intelligence,1e9,100).orElseThrow();
            var inflated=low(intelligence,1e12,100).orElseThrow();
            assertEquals(ordinary.nativeManaCost(),inflated.nativeManaCost());
            assertEquals(intelligence*.15,ordinary.outputRawIntelligence());
            assertTrue(ordinary.nativeManaCost()>0);
        }
    }
    @Test void actualPermittedOutputChangesPriceAndCannotSpendTheProtectedReserve(){
        var lower=low(100,1e6,100).orElseThrow();
        var stronger=low(100_000,1e6,100).orElseThrow();
        assertTrue(stronger.nativeManaCost()>lower.nativeManaCost());
        assertTrue(low(100,100+lower.nativeManaCost(),100).isPresent());
        assertTrue(low(100,99+lower.nativeManaCost(),100).isEmpty());
        var futureRegen=new RangedJudgmentBudget.Snapshot(100,100,100,1,0,1e9);
        assertTrue(RangedJudgmentBudget.quoteWorkload(futureRegen,1,15,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
    }
    @Test void unrepresentableNativeDebitsNeverBecomeFreeOutput(){
        assertTrue(low(0,1e30,0).isEmpty());
        assertTrue(low(100,0,0).isEmpty());
    }
    @Test void eachPaidIntervalEndsBeforeAnotherNativePaymentCanContribute(){
        var window=new RangedManifestationRules.PaidWindow(100);
        assertFalse(window.active(99));assertTrue(window.active(100));assertTrue(window.active(119));
        assertFalse(window.active(120));assertFalse(window.beginPayment(119));
        assertTrue(window.beginPayment(120));assertFalse(window.active(120));
        assertFalse(window.beginPayment(120));assertTrue(window.confirmPayment(120));
        assertFalse(window.confirmPayment(120));assertTrue(window.active(139));assertFalse(window.active(140));
    }
    @Test void aMissedIntervalCannotBePaidLaterToClaimContinuousOutput(){
        var window=new RangedManifestationRules.PaidWindow(100);
        assertFalse(window.active(121));assertFalse(window.beginPayment(121));assertFalse(window.confirmPayment(121));
        assertEquals(100,window.paidTick());
    }
    @Test void retirementInvalidatesTheSameWindowAndAnyPendingPayment(){
        var window=new RangedManifestationRules.PaidWindow(100);
        assertTrue(window.beginPayment(120));window.end();
        assertFalse(window.confirmPayment(120));assertFalse(window.active(120));assertFalse(window.beginPayment(140));
        assertThrows(IllegalArgumentException.class,()->new RangedManifestationRules.PaidWindow(-1));
        assertThrows(IllegalArgumentException.class,()->new RangedManifestationRules.PaidWindow(Integer.MAX_VALUE));
    }
    @Test void lowContributionIsFiniteCappedAndDoesNotIncludeAnotherDamageRoll(){
        assertEquals(115,RangedManifestationRules.enhancedDamage(100),1e-9);
        assertEquals(1.15,RangedManifestationRules.enhancedDamage(1),1e-9);
        assertEquals(Float.MAX_VALUE,RangedManifestationRules.enhancedDamage(Float.MAX_VALUE));
        for(double invalid:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY,Double.MAX_VALUE})
            assertThrows(IllegalArgumentException.class,()->RangedManifestationRules.enhancedDamage(invalid));
    }
    @Test void actualPaidIntensityBoundsDodgeReductionAtTwentyFivePercent(){
        assertEquals(370,RangedManifestationRules.dodgeCost(400,RangedManifestationRules.Intensity.LOW));
        assertEquals(340,RangedManifestationRules.dodgeCost(400,RangedManifestationRules.Intensity.MEDIUM));
        assertEquals(300,RangedManifestationRules.dodgeCost(400,RangedManifestationRules.Intensity.FULL));
        assertEquals(400,RangedManifestationRules.dodgeCost(400,null));
        assertEquals(93,RangedManifestationRules.dodgeCost(100,RangedManifestationRules.Intensity.LOW));
    }
    @Test void roundingAndPositiveFloorCannotTurnTinyOrLargeNativeDodgesFree(){
        for(var intensity:RangedManifestationRules.Intensity.values())for(int original:new int[]{1,2,3,4,19,20,101,Integer.MAX_VALUE}){
            int actual=RangedManifestationRules.dodgeCost(original,intensity);
            assertTrue(actual>=1&&actual<=original);
            assertTrue(actual>=original*.75);
        }
        assertEquals(1,RangedManifestationRules.dodgeCost(1,RangedManifestationRules.Intensity.FULL));
        assertEquals(2,RangedManifestationRules.dodgeCost(2,RangedManifestationRules.Intensity.FULL));
        assertEquals(1_610_612_736,RangedManifestationRules.dodgeCost(Integer.MAX_VALUE,RangedManifestationRules.Intensity.FULL));
        assertThrows(IllegalArgumentException.class,()->RangedManifestationRules.dodgeCost(0,RangedManifestationRules.Intensity.FULL));
        assertThrows(IllegalArgumentException.class,()->RangedManifestationRules.dodgeCost(-1,RangedManifestationRules.Intensity.FULL));
    }
    @Test void standardAndTitanKeepDistinctExplicitChargeFloors(){
        assertEquals(7,RangedManifestationRules.gasterCharge(8,false,RangedManifestationRules.Intensity.LOW));
        assertEquals(6,RangedManifestationRules.gasterCharge(8,false,RangedManifestationRules.Intensity.MEDIUM));
        assertEquals(4,RangedManifestationRules.gasterCharge(8,false,RangedManifestationRules.Intensity.FULL));
        assertEquals(21,RangedManifestationRules.gasterCharge(24,true,RangedManifestationRules.Intensity.LOW));
        assertEquals(17,RangedManifestationRules.gasterCharge(24,true,RangedManifestationRules.Intensity.MEDIUM));
        assertEquals(12,RangedManifestationRules.gasterCharge(24,true,RangedManifestationRules.Intensity.FULL));
        assertEquals(8,RangedManifestationRules.gasterCharge(8,false,null));
        assertEquals(24,RangedManifestationRules.gasterCharge(24,true,null));
        for(var intensity:RangedManifestationRules.Intensity.values()){
            assertEquals(4,RangedManifestationRules.gasterCharge(4,false,intensity));
            assertEquals(12,RangedManifestationRules.gasterCharge(12,true,intensity));
        }
        assertThrows(IllegalArgumentException.class,()->RangedManifestationRules.gasterCharge(3,false,RangedManifestationRules.Intensity.FULL));
        assertThrows(IllegalArgumentException.class,()->RangedManifestationRules.gasterCharge(11,true,RangedManifestationRules.Intensity.FULL));
        assertThrows(IllegalArgumentException.class,()->RangedManifestationRules.gasterCharge(241,true,RangedManifestationRules.Intensity.FULL));
    }
}
