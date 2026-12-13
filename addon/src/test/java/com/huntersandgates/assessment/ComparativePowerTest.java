package com.huntersandgates.assessment;

import static com.huntersandgates.assessment.ComparativePower.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class ComparativePowerTest {
    @Test void allTenProvisionalBandsAreContiguousAndOpenEnded() {
        long[] starts = {1, 200, 500, 1_000, 2_500, 5_000, 13_000, 34_000, 90_000, 240_000};
        var order = Band.values();
        assertEquals(1, VERSION);
        assertEquals(starts.length, order.length);
        for (int i = 0; i < order.length; i++) {
            long start = starts[i];
            long end = i + 1 == order.length ? Long.MAX_VALUE : starts[i + 1] - 1;
            assertEquals(start, order[i].minimum());
            assertEquals(Set.of(order[i]), of(start).possibleBands());
            assertEquals(Set.of(order[i]), of(end).possibleBands());
            assertEquals(Set.of(order[i]), between(start, end).possibleBands());
            assertEquals(EnumSet.range(order[i], Band.X), atLeast(start).possibleBands());
            if (i > 0) assertEquals(Set.of(order[i-1], order[i]), between(start-1, start).possibleBands());
        }
    }

    @Test void zeroAndNoncombatAreDifferentFromMissingInvalidOrUnmeasurable() {
        assertEquals(State.ZERO, of(0).state());
        assertTrue(of(0).includesZero());
        assertEquals(0, of(0).maximum().orElseThrow());
        assertEquals(State.UNKNOWN, unknown().state());
        assertEquals(State.NONCOMBAT, noncombat().state());
        assertEquals(State.UNMEASURABLE, unmeasurable().state());
        for (var absent : Set.of(noncombat(), unknown(), unmeasurable(), of(-1))) {
            assertTrue(absent.possibleBands().isEmpty());
            assertTrue(absent.minimum().isEmpty());
            assertTrue(absent.maximum().isEmpty());
            assertFalse(absent.includesZero());
        }
        assertTrue(of(0).possibleBands().isEmpty());
        assertTrue(between(0, 200).includesZero());
        assertEquals(Set.of(Band.E, Band.D), between(0, 200).possibleBands());
        for (var bad : new ComparativePower[]{of(Long.MIN_VALUE), of(-1), atLeast(0),
                between(-1, 10), between(20, 10), between(Long.MAX_VALUE, 0)})
            assertEquals(State.INVALID, bad.state());
    }

    @Test void inclusiveIntervalsAndOverRangeNeverInventAReading() {
        var uncertainty = between(80_000, 260_000);
        assertEquals(State.INTERVAL, uncertainty.state());
        assertEquals(Set.of(Band.SSS, Band.EX, Band.X), uncertainty.possibleBands());
        assertThrows(UnsupportedOperationException.class, () -> uncertainty.possibleBands().clear());
        var floor = atLeast(80_000);
        assertEquals(State.LOWER_BOUND, floor.state());
        assertEquals(80_000, floor.minimum().orElseThrow());
        assertTrue(floor.maximum().isEmpty());
        assertEquals(uncertainty.possibleBands(), floor.possibleBands());
        assertEquals(Long.MAX_VALUE, of(Long.MAX_VALUE).maximum().orElseThrow());
        assertTrue(atLeast(Long.MAX_VALUE).maximum().isEmpty());
        assertEquals(EnumSet.allOf(Band.class), between(0, Long.MAX_VALUE).possibleBands());
    }

    @Test void lossyFloatingReadingsAreRejectedWithoutTruncationOrNarrowing() {
        for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
                Double.MAX_VALUE, Double.MIN_VALUE, -1, 199.99, 0x1.0p53, (double) Long.MAX_VALUE})
            assertEquals(State.INVALID, fromDouble(invalid).state());
        assertEquals(State.ZERO, fromDouble(-0.0).state());
        assertEquals(9_007_199_254_740_991L, fromDouble(Math.nextDown(0x1.0p53)).minimum().orElseThrow());
        assertEquals(Set.of(Band.D), fromDouble(200.0).possibleBands());
    }

    @Test void distinctIronBodyAdmissionOutcomesOccupyTheSameBand() {
        // Original native run 465311fbf / 16643566292. Ordinary S before and
        // after investment, then the player's separately denied God check.
        for (long personal : new long[]{40_910, 42_140, 42_140}) {
            assertEquals(Set.of(Band.SSS), of(personal).possibleBands());
            assertEquals(personal, of(personal).minimum().orElseThrow());
        }
    }
}
