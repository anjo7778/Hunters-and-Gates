package com.huntersandgates.society.generation;

import java.util.HashSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import static com.huntersandgates.society.generation.OriginalEliteCandidates.Rank;

class FoundingEliteIdentityTest {
    @Test void allPlanningSlotsHaveDistinctStableIdsAndValidPowerBands() {
        var a = original(316, null, Era.DEVELOPING, Population.MASSIVE);
        var b = original(317, null, Era.DEVELOPING, Population.MASSIVE);
        var ids = new HashSet<UUID>();
        int[] lows = {1, 13_000, 34_000, 90_000, 240_000};
        long[] highs = {13_000, 34_000, 90_000, 240_000, Long.MAX_VALUE};
        for (int slot = 0; slot < a.population().target(); slot++) {
            var id = FoundingEliteIdentity.id(a, slot);
            assertTrue(ids.add(id));
            assertEquals(id, FoundingEliteIdentity.id(a, slot));
            assertNotEquals(id, FoundingEliteIdentity.id(b, slot));
            for (var rank : Rank.values()) {
                var baseline = FoundingEliteIdentity.baseline(a, slot, rank, 4000, 6500);
                assertTrue(baseline.innate() >= lows[rank.ordinal()] && baseline.innate() < highs[rank.ordinal()]);
                assertEquals(2500, baseline.ceiling() - baseline.innate());
            }
        }
    }

    @Test void invalidBaselineSlotAndOverflowAreRejectedWithoutClampingDownExistingStrength() {
        var a = original(316, null, Era.DEVELOPING, Population.NORMAL);
        assertThrows(IllegalArgumentException.class, () -> FoundingEliteIdentity.id(legacy(316), 0));
        assertThrows(IllegalArgumentException.class, () -> FoundingEliteIdentity.id(a, 3000));
        assertThrows(IllegalArgumentException.class, () -> FoundingEliteIdentity.baseline(a, 0, Rank.S, 13000, 15000));
        assertThrows(IllegalArgumentException.class, () -> FoundingEliteIdentity.baseline(a, 0, Rank.X, 0, 1));
        assertThrows(ArithmeticException.class, () -> FoundingEliteIdentity.baseline(a, 0, Rank.X, 4000, Long.MAX_VALUE));
        assertEquals(new FoundingEliteIdentity.PowerBaseline(4000, 6500),
                FoundingEliteIdentity.baseline(a, 0, Rank.S, 4000, 6500));
    }
}
