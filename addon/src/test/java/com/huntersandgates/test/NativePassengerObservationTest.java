package com.huntersandgates.test;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativePassengerObservationTest {
    @Test void delayedPacketDoesNotReplaceLastCoherentTimeOrAddTravel(){
        // Actual c656 replay: old server pose at 3370 lagged the real rider by
        // about 44m; its catch-up at 3371 was 51m in one apparent sample tick.
        long previousTick=3323;double previousX=-1155.740;
        double travel=0;
        if(NativePassengerObservation.assess(44.171,Math.abs(-1253.732-previousX),3370-previousTick)==NativePassengerObservation.Decision.ACCEPT){
            travel+=Math.abs(-1253.732-previousX);previousX=-1253.732;previousTick=3370;
        }
        assertEquals(3323,previousTick);assertEquals(0,travel);
        assertTrue(NativePassengerObservation.coherent(5.162));
        double distance=Math.abs(-1303.123-previousX);
        assertEquals(NativePassengerObservation.Decision.ACCEPT,NativePassengerObservation.assess(5.162,distance,3371-previousTick));
        // Updating the time/position from that delayed packet reproduces the
        // original failure. No threshold is increased to accept it.
        assertTrue(Math.abs(-1303.123-(-1253.732))>8+12*(3371-3370));
    }
    @Test void actualCoherentOneTickTeleportStillFailsOriginalSpeedBound(){
        assertTrue(NativePassengerObservation.coherent(0));
        assertEquals(NativePassengerObservation.Decision.UNEXPLAINED_JUMP,NativePassengerObservation.assess(0,51.05463769146769,1));
    }
    @Test void aPermanentlyLaggingBodyCannotEarnAnyCheckpoint(){
        int accepted=0;
        for(int i=0;i<4800;i++)if(NativePassengerObservation.assess(44.171,51,i)==NativePassengerObservation.Decision.ACCEPT)accepted++;
        assertEquals(0,accepted);
    }
    @Test void invalidAndBoundaryPoseErrorsAreFailClosed(){
        assertTrue(NativePassengerObservation.coherent(8));
        assertFalse(NativePassengerObservation.coherent(Math.nextUp(8d)));
        assertFalse(NativePassengerObservation.coherent(-1));
        assertFalse(NativePassengerObservation.coherent(Double.NaN));
        assertFalse(NativePassengerObservation.coherent(Double.POSITIVE_INFINITY));
        assertEquals(NativePassengerObservation.Decision.INVALID,NativePassengerObservation.assess(0,Double.NaN,1));
        assertEquals(NativePassengerObservation.Decision.INVALID,NativePassengerObservation.assess(0,1,-1));
        assertEquals(NativePassengerObservation.Decision.INVALID,NativePassengerObservation.assess(Double.NaN,1,1));
    }
    @Test void actualDelayedServerViewCannotRunContinuityOrEarnProgress(){
        // 8736588: client remained by the original plane while this queued
        // server position was 79.425m behind. It is not an accepted sample.
        assertEquals(NativePassengerObservation.Decision.DEFER_DELAYED_POSITION,
                NativePassengerObservation.assess(79.425,97,54,79.425,62));
    }
    @Test void coherentOutOfBodyRecordStillFailsTheOriginalSixtyTwoMetreGuard(){
        assertEquals(NativePassengerObservation.Decision.OUTSIDE_NATIVE_BODY,
                NativePassengerObservation.assess(0,1,1,79.425,62));
        assertEquals(NativePassengerObservation.Decision.ACCEPT,
                NativePassengerObservation.assess(0,1,1,62,62));
        assertEquals(NativePassengerObservation.Decision.OUTSIDE_NATIVE_BODY,
                NativePassengerObservation.assess(0,1,1,Math.nextUp(62d),62));
    }

    @Test void repeatedPollCannotAdvanceTheSameNativeTickOrHideANextTickJump(){
        assertEquals(NativePassengerObservation.Decision.DEFER_SAME_NATIVE_TICK,
                NativePassengerObservation.assess(3,15,0,5,62));
        assertEquals(NativePassengerObservation.Decision.UNEXPLAINED_JUMP,
                NativePassengerObservation.assess(3,51,1,5,62));
    }

    @Test void recordedReturnTrainPairCannotCountAsCoherentProgress(){
        // 0b6d3561 at tick 34236: the server position moved only 0.249905m
        // since tick 34200 while the native head was 61.940922m away. The
        // retained native bogies/rider reconstruct about 50m of pose error.
        // This is a deferral-only replay; no subsequent recovery was retained.
        double headDistance=Math.sqrt(3836.677772412934);
        assertTrue(headDistance>55);
        assertEquals(NativePassengerObservation.Decision.DEFER_DELAYED_POSITION,
                NativePassengerObservation.assess(50,0.2499052633356404,36,headDistance,55));
    }

    @Test void railCoherenceCannotBypassTheOriginalHeadOrJumpLimits(){
        assertEquals(NativePassengerObservation.Decision.ACCEPT,
                NativePassengerObservation.assess(8,20,1,55,55));
        assertEquals(NativePassengerObservation.Decision.OUTSIDE_NATIVE_BODY,
                NativePassengerObservation.assess(0,1,1,Math.nextUp(55d),55));
        // A same-tick read cannot defer a coherent out-of-body failure.
        assertEquals(NativePassengerObservation.Decision.OUTSIDE_NATIVE_BODY,
                NativePassengerObservation.assess(0,0,0,Math.nextUp(55d),55));
        assertEquals(NativePassengerObservation.Decision.UNEXPLAINED_JUMP,
                NativePassengerObservation.assess(0,Math.nextUp(20d),1,5,55));
        assertEquals(NativePassengerObservation.Decision.INVALID,
                NativePassengerObservation.assess(Double.NaN,1,1,5,55));
    }

    @Test void persistentRailLagAndSameTickReadsEarnNoProgress(){
        int accepted=0;
        for(int tick=1;tick<=4800;tick++)
            if(NativePassengerObservation.assess(50,1,tick,62,55)==NativePassengerObservation.Decision.ACCEPT)accepted++;
        assertEquals(0,accepted);
        assertEquals(NativePassengerObservation.Decision.DEFER_SAME_NATIVE_TICK,
                NativePassengerObservation.assess(0,0,0,12,55));
        // Synthetic control only: a later coherent packet is assessed against
        // the retained original time, with no accepted sample at the delay.
        assertEquals(NativePassengerObservation.Decision.ACCEPT,
                NativePassengerObservation.assess(0,50,37,12,55));
    }

}
