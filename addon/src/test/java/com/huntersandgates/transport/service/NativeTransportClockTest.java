package com.huntersandgates.transport.service;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeTransportClockTest {
    private static final UUID OWNER=UUID.fromString("f5183437-038a-465e-8cae-967f5e77e319");
    private static long nanos(long millis){return millis*1_000_000;}
    private static long elapsed(NativeTransportClock clock,long wallMillis){return clock.elapsed(nanos(wallMillis)).orElseThrow();}

    @Test void absentClockPreservesNativeBehaviorAndFirstSampleDoesNotReplayTheEpoch(){
        var clock=new NativeTransportClock();assertTrue(clock.elapsed(nanos(1_000)).isEmpty());
        assertTrue(clock.observe(OWNER,1_796_196_276_648L,nanos(1_000)));
        assertEquals(0,elapsed(clock,1_000));assertEquals(20,elapsed(clock,1_020));assertEquals(30,elapsed(clock,1_050));
    }
    @Test void theObservedTwentyThreeSecondServerStallAllowsOnlyOneNativeQuantum(){
        var clock=new NativeTransportClock();clock.observe(OWNER,10_000,nanos(0));assertEquals(0,elapsed(clock,0));
        long advanced=0;for(int wall=1;wall<=23_606;wall++)advanced+=elapsed(clock,wall);
        assertEquals(50,advanced);assertEquals(10_050,clock.snapshot().renderedMillis());
        assertEquals(0,elapsed(clock,120_000));
        clock.observe(OWNER,10_050,nanos(120_000));assertEquals(0,elapsed(clock,120_000));
        assertEquals(50,elapsed(clock,120_050));
    }
    @Test void repeatedOrOlderPacketsCannotRefreshThePredictionAllowance(){
        var clock=new NativeTransportClock();clock.observe(OWNER,10_000,nanos(0));elapsed(clock,0);elapsed(clock,50);
        for(int wall=1_000;wall<=24_000;wall+=1_000){
            assertFalse(clock.observe(OWNER,10_000,nanos(wall)));assertFalse(clock.observe(OWNER,9_950,nanos(wall)));
            assertEquals(0,elapsed(clock,wall));
        }
    }
    @Test void blockedFramesConsumeOnlyActualNativeProgressOnceAndNeverRunBackwards(){
        var clock=new NativeTransportClock();clock.observe(OWNER,10_000,nanos(0));elapsed(clock,0);
        for(int tick=1;tick<=160;tick++)assertTrue(clock.observe(OWNER,10_000+tick*50,nanos(tick*50)));
        assertEquals(8_000,elapsed(clock,8_000));assertEquals(50,elapsed(clock,16_000));assertEquals(0,elapsed(clock,16_001));
        clock.observe(OWNER,18_050,nanos(16_002));assertEquals(0,elapsed(clock,16_002));
        assertEquals(0,elapsed(clock,16_001));assertEquals(25,elapsed(clock,16_027));
    }
    @Test void sessionChangesRequireExplicitWorldOrConnectionReset(){
        var clock=new NativeTransportClock();var other=UUID.fromString("922f38f1-6654-4944-8298-315d9ff1ca6c");
        clock.observe(OWNER,10_000,nanos(0));elapsed(clock,0);
        assertFalse(clock.observe(other,500_000,nanos(50)));assertEquals(50,elapsed(clock,50));
        clock.reset();assertTrue(clock.elapsed(nanos(100)).isEmpty());assertNull(clock.snapshot().session());
        assertTrue(clock.observe(other,100,nanos(100)));assertEquals(0,elapsed(clock,100));
        assertFalse(clock.observe(OWNER,10_100,nanos(150)));assertEquals(50,elapsed(clock,150));
    }
    @Test void invalidNativeTimesCannotAcquireOrOverflowTheClock(){
        var clock=new NativeTransportClock();assertFalse(clock.observe(null,0,0));assertFalse(clock.observe(OWNER,-1,0));
        assertFalse(clock.observe(OWNER,Long.MAX_VALUE,0));assertTrue(clock.elapsed(0).isEmpty());
        assertTrue(clock.observe(OWNER,Long.MAX_VALUE-50,0));assertEquals(0,elapsed(clock,0));
        assertEquals(50,elapsed(clock,50));assertEquals(Long.MAX_VALUE,clock.snapshot().renderedMillis());
    }
    @Test void receivedVehicleSnapshotsDoNotReplayElapsedTimeAlreadyInTheirPosition(){
        var existing=new NativeTransportClock.VehicleCursor(10_000);
        var intermediate=new NativeTransportClock.VehicleCursor(13_000);
        var replacement=new NativeTransportClock.VehicleCursor(18_000);
        // Eight seconds of frame debt belongs only to a vehicle last sampled eight seconds ago.
        assertEquals(8_000,existing.elapsed(18_000,8_000));
        assertEquals(5_000,intermediate.elapsed(18_000,8_000));
        assertEquals(0,replacement.elapsed(18_000,8_000));
        for(var cursor:new NativeTransportClock.VehicleCursor[]{existing,intermediate,replacement}){
            assertEquals(25,cursor.elapsed(18_025,25));assertEquals(0,cursor.elapsed(18_025,25));
        }
    }
    @Test void vehicleStateAheadOfTheLastClockWaitsForThatClockAndUnstampedStateUsesNativeBehavior(){
        var ahead=new NativeTransportClock.VehicleCursor(10_050);
        assertEquals(0,ahead.elapsed(10_000,50));assertEquals(0,ahead.elapsed(10_050,50));assertEquals(20,ahead.elapsed(10_070,20));
        assertEquals(17,new NativeTransportClock.VehicleCursor(-1).elapsed(10_000,17));
    }
    @Test void acquiringClockOwnershipDoesNotReplayTimeConsumedByUpstreamPrediction(){
        var cursor=new NativeTransportClock.VehicleCursor(10_000);
        assertEquals(100,cursor.elapsed(-1,100));assertEquals(50,cursor.elapsed(10_150,150));
        assertEquals(0,cursor.elapsed(10_150,50));assertEquals(50,cursor.elapsed(10_200,50));
    }
}
