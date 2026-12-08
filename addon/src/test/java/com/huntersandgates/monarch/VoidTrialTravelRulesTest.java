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
    @Test void alternatePursuitHonorsNativeMinimumAndBoundedLocalSearch() {
        assertFalse(VoidTrialTravelRules.pursuitCandidate(144,10));
        assertTrue(VoidTrialTravelRules.pursuitCandidate(Math.nextUp(144.0),10));
        assertTrue(VoidTrialTravelRules.pursuitCandidate(256,10));
        assertFalse(VoidTrialTravelRules.pursuitCandidate(Math.nextUp(256.0),10));
        assertFalse(VoidTrialTravelRules.pursuitCandidate(256,14));
        assertFalse(VoidTrialTravelRules.pursuitCandidate(250,64));
        assertFalse(VoidTrialTravelRules.pursuitCandidate(-1,10));
        assertFalse(VoidTrialTravelRules.pursuitCandidate(225,3.99));
        for(double bad:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY}){
            assertFalse(VoidTrialTravelRules.pursuitCandidate(bad,10));
            assertFalse(VoidTrialTravelRules.pursuitCandidate(225,bad));
        }
        for(int range=4;range<14;range++){
            double bound=(range+2)*(range+2);
            assertFalse(VoidTrialTravelRules.pursuitCandidate(bound,range));
            assertTrue(VoidTrialTravelRules.pursuitCandidate(Math.nextUp(bound),range));
        }
    }

    @Test void retainOnlyACompatibleEnemyAtViablePursuitDistance() {
        assertTrue(VoidTrialTravelRules.keepPursuitTarget(true,225,10));
        assertFalse(VoidTrialTravelRules.keepPursuitTarget(false,225,10));
        assertFalse(VoidTrialTravelRules.keepPursuitTarget(true,4,10));
        assertFalse(VoidTrialTravelRules.keepPursuitTarget(true,144,10));
        assertTrue(VoidTrialTravelRules.keepPursuitTarget(true,Math.nextUp(144.0),10));
        assertTrue(VoidTrialTravelRules.keepPursuitTarget(true,256,10));
        assertFalse(VoidTrialTravelRules.keepPursuitTarget(true,Math.nextUp(256.0),10));
        for(int range=4;range<14;range++){
            double edge=(range+2)*(range+2);
            assertFalse(VoidTrialTravelRules.keepPursuitTarget(true,edge,range));
            assertTrue(VoidTrialTravelRules.keepPursuitTarget(true,Math.nextUp(edge),range));
            assertFalse(VoidTrialTravelRules.keepPursuitTarget(false,Math.nextUp(edge),range));
            assertTrue(VoidTrialTravelRules.keepPursuitTarget(true,256,range));
        }
        for(double bad:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,-1}){
            assertFalse(VoidTrialTravelRules.keepPursuitTarget(true,bad,10));
            assertFalse(VoidTrialTravelRules.keepPursuitTarget(true,225,bad));
        }
        for(double range:new double[]{3.99,14,64,64.01})
            assertFalse(VoidTrialTravelRules.keepPursuitTarget(true,256,range));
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
