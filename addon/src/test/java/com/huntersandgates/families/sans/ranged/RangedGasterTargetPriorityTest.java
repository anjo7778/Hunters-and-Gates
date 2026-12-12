package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class RangedGasterTargetPriorityTest {
    @Test void finishUsesTheLargestUsefulKillableRemainder(){
        assertEquals(1,RangedGasterPlanning.usefulTarget(new double[]{1,12,100},18));
    }
    @Test void durableCrowdReceivesConcentratedPressureOnItsWoundedBody(){
        assertEquals(1,RangedGasterPlanning.usefulTarget(new double[]{100,55,90},18));
    }
    @Test void alreadyCoveredTargetDoesNotStealAnotherUsefulShot(){
        assertEquals(1,RangedGasterPlanning.usefulTarget(new double[]{0,7,0},18));
    }
    @Test void stableObservationOrderBreaksEqualPriorities(){
        assertEquals(0,RangedGasterPlanning.usefulTarget(new double[]{55,55},18));
        assertEquals(0,RangedGasterPlanning.usefulTarget(new double[]{7,7},18));
    }
    @Test void successiveOriginalShotsSubtractTheirCommittedForecast(){
        double[] remaining={25,5,26};int[] selected=new int[4];
        for(int i=0;i<4;i++){selected[i]=RangedGasterPlanning.usefulTarget(remaining,18);remaining[selected[i]]=Math.max(0,remaining[selected[i]]-18);}
        assertArrayEquals(new int[]{1,0,0,2},selected);
        assertArrayEquals(new double[]{0,0,8},remaining);
    }
    @Test void soleExplicitFocusAndExactCoveredCountsNeverInventAnotherBody(){
        assertEquals(0,RangedGasterPlanning.usefulTarget(new double[]{100},18));
        assertEquals(0,RangedGasterPlanning.usefulTarget(new double[]{0},18));
    }
    @Test void invalidOrUnboundedObservationsCannotSelectATarget(){
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1})
            assertThrows(IllegalArgumentException.class,()->RangedGasterPlanning.usefulTarget(new double[]{invalid},18));
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,0,-1})
            assertThrows(IllegalArgumentException.class,()->RangedGasterPlanning.usefulTarget(new double[]{10},invalid));
        assertThrows(IllegalArgumentException.class,()->RangedGasterPlanning.usefulTarget(new double[0],18));
        assertThrows(IllegalArgumentException.class,()->RangedGasterPlanning.usefulTarget(new double[RangedCombatObservation.MAX_TARGETS+1],18));
    }
}
