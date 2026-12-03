package com.huntersandgates.families.sans;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SansJudgmentFallAllowanceTest {
    private static final UUID TARGET=new UUID(0,1),FIRST=new UUID(0,2),SECOND=new UUID(0,3);
    private static final String DIMENSION="minecraft:overworld";
    private static SansJudgmentFallAllowance allowance(float existing) {
        return new SansJudgmentFallAllowance(TARGET,DIMENSION,existing);
    }
    @Test void removesOnlyHeightActuallyAddedAndConsumesExactlyOnce() {
        var a=allowance(0);assertTrue(a.record(FIRST,2.5,10));assertTrue(a.record(FIRST,1.25,11));
        assertEquals(5,a.consume(TARGET,DIMENSION,20,8.75f));
        assertEquals(8.75f,a.consume(TARGET,DIMENSION,21,8.75f));
    }
    @Test void higherLandingPreservesTheFallAlreadyUnderway() {
        var a=allowance(10);a.record(FIRST,8,10);
        assertEquals(10,a.consume(TARGET,DIMENSION,20,10.5f));
        var b=allowance(10);b.record(FIRST,8,10);
        assertEquals(15,b.consume(TARGET,DIMENSION,20,23));
    }
    @Test void anotherModsReducedDistanceIsNeverIncreased() {
        var a=allowance(10);a.record(FIRST,8,10);
        assertEquals(3,a.consume(TARGET,DIMENSION,20,3));
    }
    @Test void creditsAreExactTargetAndDimensionAndSourcesExpireIndependently() {
        var a=allowance(0);a.record(FIRST,8,0);a.record(SECOND,4,10);
        assertEquals(14,a.consume(new UUID(0,99),DIMENSION,40,14));
        assertEquals(14,a.consume(TARGET,"minecraft:the_nether",40,14));
        assertEquals(10,a.consume(TARGET,DIMENSION,80,14));
    }
    @Test void cancellationNeedsNoLiveSourceAndGraceIsFinite() {
        var a=allowance(0);a.record(FIRST,8,10);
        assertEquals(0,a.consume(TARGET,DIMENSION,89,8));
        var b=allowance(0);b.record(FIRST,8,10);
        assertEquals(8,b.consume(TARGET,DIMENSION,90,8));
    }
    @Test void capDoesNotTurnRepeatedRecordsIntoUnlimitedImmunity() {
        var a=allowance(0);
        for(int tick=0;tick<3;tick++)assertTrue(a.record(FIRST,12,tick));
        assertFalse(a.record(FIRST,12,70));
        assertEquals(14,a.consume(TARGET,DIMENSION,81,50));
        var b=allowance(0);
        for(int tick=0;tick<3;tick++)b.record(FIRST,12,tick);
        assertFalse(b.record(FIRST,12,70));assertEquals(50,b.consume(TARGET,DIMENSION,82,50));
    }
    @Test void smallLandingWithoutAFallEventRetiresTheCreditBeforeAnotherFall() {
        var a=allowance(0);a.record(FIRST,1,10);
        assertTrue(a.observe(TARGET,DIMENSION,10,0,true,false),"Same-tick onGround can describe the lift's old location");
        assertFalse(a.observe(TARGET,DIMENSION,11,0,true,false));
        assertEquals(8,a.consume(TARGET,DIMENSION,12,8));
    }
    @Test void nativeFallResetAndDepartureRetireAnAirborneInterval() {
        var a=allowance(2);a.record(FIRST,8,10);
        assertTrue(a.observe(TARGET,DIMENSION,11,4,false,false));
        assertFalse(a.observe(TARGET,DIMENSION,12,0,false,false));
        assertEquals(10,a.consume(TARGET,DIMENSION,13,10));
        var b=allowance(0);b.record(FIRST,8,10);
        assertFalse(b.observe(TARGET,DIMENSION,11,0,false,true));
        var c=allowance(0);c.record(FIRST,8,10);
        assertFalse(c.observe(TARGET,"minecraft:the_nether",11,0,false,false));
    }
    @Test void invalidOrUnperformedMovementCannotFundAnAllowance() {
        var a=allowance(0);
        for(double rise:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY,12.01})assertFalse(a.record(FIRST,rise,10));
        assertFalse(a.record(null,8,10));assertEquals(20,a.consume(TARGET,DIMENSION,11,20));
        a.record(FIRST,8,10);assertFalse(a.record(FIRST,8,9));
        assertEquals(20,a.consume(TARGET,DIMENSION,9,20));
    }
}
