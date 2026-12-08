package com.huntersandgates.monarch;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class VoidTrialTravelRulesTest {
    @Test void realAdvanceHonorsTheExactMinimumAndExistingRange() {
        assertTrue(VoidTrialTravelRules.qualifies(16,225,121,10));
        assertTrue(VoidTrialTravelRules.qualifies(100,225,25,10));
        assertTrue(VoidTrialTravelRules.qualifies(100.0000005,225,25,10));
        assertFalse(VoidTrialTravelRules.qualifies(Math.nextDown(16.0),225,121,10));
        assertFalse(VoidTrialTravelRules.qualifies(100.000002,225,25,10));
        for(int range=4;range<=64;range++){
            assertTrue(VoidTrialTravelRules.qualifies(range*range,5000,100,range));
            assertFalse(VoidTrialTravelRules.qualifies(range*range+.01,5000,100,range));
        }
    }
    @Test void idleOrNonAdvancingMovementNeverQualifies() {
        assertFalse(VoidTrialTravelRules.qualifies(25,225,225,10));
        assertFalse(VoidTrialTravelRules.qualifies(25,225,250,10));
        assertFalse(VoidTrialTravelRules.qualifies(0,225,25,10));
    }
    @Test void malformedGeometryAndRangeFailClosed() {
        assertFalse(VoidTrialTravelRules.qualifies(-1,225,25,10));
        assertFalse(VoidTrialTravelRules.qualifies(25,-1,25,10));
        assertFalse(VoidTrialTravelRules.qualifies(25,225,-1,10));
        assertFalse(VoidTrialTravelRules.qualifies(25,225,25,3.99));
        assertFalse(VoidTrialTravelRules.qualifies(25,225,25,64.01));
        for(double bad:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY}){
            assertFalse(VoidTrialTravelRules.qualifies(bad,225,25,10));
            assertFalse(VoidTrialTravelRules.qualifies(25,bad,25,10));
            assertFalse(VoidTrialTravelRules.qualifies(25,225,bad,10));
            assertFalse(VoidTrialTravelRules.qualifies(25,225,25,bad));
        }
    }
}
