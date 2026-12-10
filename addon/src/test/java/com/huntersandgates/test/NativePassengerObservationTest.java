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

    @Test void railCatchUpCannotUseDelayedPacketTimeOrRelaxTheOriginalJumpBound(){
        // Actual661 rail failure:33.318m over2 reported server ticks. A synthetic
        // delayed-pose error controls whether the old sample may earn credit.
        double jump=33.31799171842993;long acceptedTick=38501;double travel=0;
        var delayed=NativePassengerObservation.assess(30,0,38521-acceptedTick,30,55);
        if(delayed==NativePassengerObservation.Decision.ACCEPT){acceptedTick=38521;travel+=0;}
        assertEquals(NativePassengerObservation.Decision.DEFER_DELAYED_POSITION,delayed);
        assertEquals(38501,acceptedTick);assertEquals(0,travel);
        assertEquals(NativePassengerObservation.Decision.ACCEPT,
                NativePassengerObservation.assess(0,jump,38523-acceptedTick,13,55));
        assertEquals(NativePassengerObservation.Decision.UNEXPLAINED_JUMP,
                NativePassengerObservation.assess(0,jump,2,13,55));
        assertEquals(NativePassengerObservation.Decision.OUTSIDE_NATIVE_BODY,
                NativePassengerObservation.assess(0,1,1,Math.nextUp(55d),55));
    }

}
