package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class RangedManifestIntensityTest {
    @Test void discountRoundsAgainstTheBenefitAndNeverEliminatesPayment(){
        for(int price:new int[]{1,2,3,4,11,12,13,80,384,Integer.MAX_VALUE}){
            for(int tier=0;tier<=3;tier++){
                int actual=RangedManifestIntensity.dodgePrice(price,tier);
                assertEquals(((12L-tier)*price+11)/12,actual);
                assertTrue(actual>0&&actual<=price);
            }
        }
        assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.dodgePrice(0,1));
    }
    @Test void soulReductionReplacesBasicResistanceAndAlwaysLeavesExposure(){
        double[] expected={.90,.75,.50,.25};
        for(int i=0;i<expected.length;i++)assertEquals(expected[i],RangedManifestIntensity.soulReceived(i));
        for(int invalid:new int[]{-1,4})assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.soulReceived(invalid));
    }
    @Test void gravityAndDodgeRejectUnfundedTiers(){
        for(int tier:new int[]{-1,4,Integer.MAX_VALUE}){
            assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.outputFactor(tier));
            assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.dodgePrice(80,tier));
        }
        for(int tier=0;tier<=3;tier++)assertEquals(1+tier/6.0,RangedManifestIntensity.outputFactor(tier));
    }
    @Test void chargesNeverSkipTheTelegraph(){
        int[] standard={8,8,7,6},titan={24,22,20,18};
        for(int tier=0;tier<=3;tier++){
            assertEquals(standard[tier],RangedManifestIntensity.chargeTicks(8,tier));
            assertEquals(titan[tier],RangedManifestIntensity.chargeTicks(24,tier));
            assertEquals(1,RangedManifestIntensity.chargeTicks(1,tier));
        }
        assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.chargeTicks(8,4));
        assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.chargeTicks(0,3));
    }
    @Test void capacityUsesWholeEarnedPointsAndOnePaidTier(){
        for(int base:new int[]{1,2,3,4,8,12,16,32,48,64,96,128,256}){
            for(int tier=0;tier<=3;tier++)assertEquals((6+tier)*base/6,RangedManifestIntensity.capacity(base,tier));
        }
        assertEquals(384,RangedManifestIntensity.capacity(256,3));
        assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.capacity(8,4));
        assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.capacity(0,3));
    }
    @Test void strongerIntervalsNeverGrantImmunity(){
        double previous=1;
        for(int tier=0;tier<=3;tier++){
            double fraction=RangedManifestIntensity.receivedFraction(tier);
            assertTrue(fraction>0&&fraction<previous);
            assertEquals(.9-.05*tier,fraction,1e-12);
            previous=fraction;
        }
    }
    @Test void invalidIntensityDoesNotGrantAnyBenefit(){
        for(int value:new int[]{Integer.MIN_VALUE,-1,4,Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class,()->RangedManifestIntensity.receivedFraction(value));
    }
}
