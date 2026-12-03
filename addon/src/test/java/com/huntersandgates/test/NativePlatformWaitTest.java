package com.huntersandgates.test;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.test.NativePlatformWait.Decision.*;

class NativePlatformWaitTest {
    private static final NativePlatformWait.Point WAIT = new NativePlatformWait.Point(-772.5, 85, -430.5);
    private static final NativePlatformWait.Footing LEVEL_PLATFORM = (x, y, z) -> y == 84;

    @Test void correctsTheObservedEarlyDriftBeforeThePassengerLeavesThePlatform() {
        // Original e7145 CI samples 24, 25 and 43. These are decision inputs,
        // not a replacement native-motion or boarding acceptance fixture.
        var slight = new NativePlatformWait.Point(-772.3920677673766, 85, -430.3216198895908);
        var drift = new NativePlatformWait.Point(-772.3589906941601, 85, -430.2347663232833);
        var fallen = new NativePlatformWait.Point(-768.8869091319206, 83, -431.5400146969993);
        assertEquals(WAITING, NativePlatformWait.decide(slight, WAIT, true, LEVEL_PLATFORM));
        assertEquals(RETURNING, NativePlatformWait.decide(drift, WAIT, true, LEVEL_PLATFORM));
        assertEquals(DIFFERENT_HEIGHT, NativePlatformWait.decide(fallen, WAIT, true, LEVEL_PLATFORM));
    }

    @Test void releasesOrdinaryMovementOnArrivalAndDuringAirborneDisplacement() {
        assertFalse(NativePlatformWait.decide(WAIT, WAIT, true, LEVEL_PLATFORM).forward());
        var drift = new NativePlatformWait.Point(-771.5, 85, -430.5);
        assertTrue(NativePlatformWait.decide(drift, WAIT, true, LEVEL_PLATFORM).forward());
        assertEquals(AIRBORNE, NativePlatformWait.decide(drift, WAIT, false, LEVEL_PLATFORM));
        assertFalse(NativePlatformWait.decide(drift, WAIT, false, LEVEL_PLATFORM).forward());
    }

    @Test void rejectsMissingOrUnloadedFootingBetweenTwoValidEndpoints() {
        var start = new NativePlatformWait.Point(3.5, 85, .5);
        var goal = new NativePlatformWait.Point(.5, 85, .5);
        assertEquals(RETURNING, NativePlatformWait.decide(start, goal, true, LEVEL_PLATFORM));
        assertEquals(UNSAFE_FOOTING, NativePlatformWait.decide(start, goal, true,
                (x, y, z) -> y == 84 && x != 2));
        assertEquals(UNSAFE_FOOTING, NativePlatformWait.decide(goal, goal, true, (x, y, z) -> false));
    }

    @Test void checksTheWholePlayerWidthOnDiagonalReturnsAndNegativeCoordinates() {
        var start = new NativePlatformWait.Point(.6, 85, .6);
        var goal = new NativePlatformWait.Point(1.5, 85, 1.5);
        assertEquals(UNSAFE_FOOTING, NativePlatformWait.decide(start, goal, true,
                (x, y, z) -> y == 84 && x == z));
        assertEquals(RETURNING, NativePlatformWait.decide(new NativePlatformWait.Point(-772, 85, -430.5), WAIT, true,
                (x, y, z) -> y == 84 && x >= -773 && x <= -772 && z == -431));
    }

    @Test void boundsWorldReadsAndNeverTurnsALongOrInvalidReturnIntoInput() {
        var calls = new AtomicInteger();
        NativePlatformWait.Footing floor = (x, y, z) -> { calls.incrementAndGet(); return y == 84; };
        assertEquals(TOO_FAR, NativePlatformWait.decide(new NativePlatformWait.Point(-767.5, 85, -430.5), WAIT, true, floor));
        assertEquals(INVALID_POSITION, NativePlatformWait.decide(new NativePlatformWait.Point(Double.NaN, 85, 0), WAIT, true, floor));
        assertEquals(INVALID_POSITION, NativePlatformWait.decide(new NativePlatformWait.Point(Integer.MAX_VALUE, 85, 0), WAIT, true, floor));
        assertEquals(0, calls.get());
        assertEquals(RETURNING, NativePlatformWait.decide(new NativePlatformWait.Point(-768.5, 85, -430.5), WAIT, true, floor));
        assertTrue(calls.get() <= 36, "The four-block return must inspect at most a six-by-six footprint");
    }
}
