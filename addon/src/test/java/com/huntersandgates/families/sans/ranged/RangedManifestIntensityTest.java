package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class RangedManifestIntensityTest {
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
