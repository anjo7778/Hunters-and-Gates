package com.huntersandgates.integration;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class WorldClockDomainsTest {
    @Test void legacyElapsedConversionsRetainEverySavedBoundary() {
        for (long tick : new long[]{-24_001, -20, -1, 0, 19, 20, 5_999, 6_000,
                23_999, 24_000, 126_000, Long.MAX_VALUE}) {
            var elapsed = new WorldClockDomains.Elapsed(tick);
            assertEquals(Math.max(0, tick / 20), elapsed.transportSeconds());
            assertEquals(tick / 6_000, elapsed.routinePollSlot());
            assertEquals(tick / 24_000, elapsed.legacyCountryCycle());
        }
    }

    @Test void solarChangeDoesNotChangeElapsedDeadlinesOrPollSlot() {
        var before = WorldClockDomains.routines(126_000, 0);
        var after = WorldClockDomains.routines(126_000, 18_000);
        assertEquals(6_300, before.elapsed().transportSeconds());
        assertEquals(before.elapsed(), after.elapsed());
        assertEquals(before.pollSlot(), after.pollSlot());
        assertEquals(0, before.dayPart());
        assertEquals(3, after.dayPart());
        assertEquals(360, before.solar().civilMinute());
        assertEquals(0, after.solar().civilMinute());
    }

    @Test void slowerOrFrozenSunDoesNotFreezeElapsedTransport() {
        var start = WorldClockDomains.routines(0, 5_999);
        var slow = WorldClockDomains.routines(6_000, 5_999);
        var next = WorldClockDomains.routines(6_001, 6_000);
        assertEquals(start.dayPart(), slow.dayPart());
        assertEquals(300, slow.elapsed().transportSeconds());
        assertEquals(start.pollSlot() + 1, slow.pollSlot());
        assertEquals(slow.pollSlot(), next.pollSlot());
        assertEquals(1, next.dayPart());
    }

    @Test void solarProjectionUsesFloorModuloAndMidnightNotSunrise() {
        for (long time : new long[]{Long.MIN_VALUE, -24_001, -1, 0, 5_999, 6_000,
                12_000, 17_999, 18_000, 23_999, 24_000, Long.MAX_VALUE}) {
            var solar = new WorldClockDomains.Solar(time);
            assertEquals((int)Math.floorMod(time, 24_000) / 6_000, solar.routinePart());
            assertTrue(solar.civilMinute() >= 0 && solar.civilMinute() < 1440);
        }
        assertEquals(1439, new WorldClockDomains.Solar(17_999).civilMinute());
        assertEquals(0, new WorldClockDomains.Solar(18_000).civilMinute());
        assertEquals(360, new WorldClockDomains.Solar(24_000).civilMinute());
    }

    @Test void societyChronologyIsNotDerivedFromEitherWorldClock() {
        assertEquals(0, WorldClockDomains.serviceCycle(-1));
        assertEquals(73, WorldClockDomains.serviceCycle(73));
        assertEquals(Long.MAX_VALUE, WorldClockDomains.serviceCycle(Long.MAX_VALUE));
        var clocks = WorldClockDomains.routines(126_000, 24_000);
        assertNotEquals(73, clocks.elapsed().legacyCountryCycle());
        assertNotEquals(73, clocks.elapsed().transportSeconds());
    }
}
