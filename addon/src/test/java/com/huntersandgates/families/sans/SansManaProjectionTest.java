package com.huntersandgates.families.sans;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SansManaProjectionTest {
    @Test void nativeWardenIntelligenceBasisIncludesTheReplicatedStage() {
        double nativeMaximum=1000+100*100;
        assertEquals(12100.000000000002,nativeMaximum*(1+SansManaProjection.bonus(.10)));
    }

    @Test void laterStagesUseTheirOwnManaBonusRatherThanTheHealthAmount() {
        assertEquals(13200,11000*(1+SansManaProjection.bonus(.20)));
        assertEquals(13750,11000*(1+SansManaProjection.bonus(.30)));
    }

    @Test void removedOrUnknownStageDoesNotRetainThePreviousBonus() {
        assertEquals(.10, SansManaProjection.bonus(.10));
        for(double amount:new double[]{0,-.10,.15,.25,.40,1,Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY})
            assertEquals(0, SansManaProjection.bonus(amount),"Unrecognized native stage amount: "+amount);
    }

    @Test void nearbyAmountsCannotImpersonateAnExactNativeStage() {
        for(double amount:new double[]{.10,.20,.30}){
            assertEquals(0, SansManaProjection.bonus(Math.nextDown(amount)));
            assertEquals(0, SansManaProjection.bonus(Math.nextUp(amount)));
        }
    }
}
