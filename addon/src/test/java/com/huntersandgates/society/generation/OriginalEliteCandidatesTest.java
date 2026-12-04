package com.huntersandgates.society.generation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import static com.huntersandgates.society.generation.OriginalEliteCandidates.Rank;

class OriginalEliteCandidatesTest {
    @Test void provisionalRankDistributionIsBoundedAndExplicit() {
        var counts = new EnumMap<Rank, Integer>(Rank.class);
        int ordinary = 0;
        for (int i = 0; i < 1_000_000; i++) {
            var rank = OriginalEliteCandidates.rankForBucket(i);
            if (rank == null) ordinary++;
            else counts.merge(rank, 1, Integer::sum);
        }
        assertEquals(990_000, ordinary);
        assertEquals(Map.of(Rank.S, 8000, Rank.SS, 1500, Rank.SSS, 400, Rank.EX, 90, Rank.X, 10), counts);
        assertThrows(IllegalArgumentException.class, () -> OriginalEliteCandidates.rankForBucket(-1));
        assertThrows(IllegalArgumentException.class, () -> OriginalEliteCandidates.rankForBucket(1_000_000));
    }

    @Test void sameSeedAndInputSetReproduceCandidatesWithinPopulationBudget() {
        var a = original(316, null, Era.DEVELOPING, Population.MASSIVE);
        var b = original(317, null, Era.DEVELOPING, Population.MASSIVE);
        var origins = List.of("Korea", "Japan", "United States", "France");
        var candidates = OriginalEliteCandidates.plan(a, origins, List.of());
        assertEquals(529, candidates.size());
        assertEquals(candidates.size(), candidates.stream().map(OriginalEliteCandidates.Candidate::name).distinct().count());
        assertEquals(candidates.size(), candidates.stream().map(OriginalEliteCandidates.Candidate::foundingSlot).distinct().count());
        assertTrue(candidates.stream().allMatch(c -> c.foundingSlot() >= 0 && c.foundingSlot() < a.population().target()
                && origins.contains(c.nativeOrigin())));
        var reversed = new ArrayList<>(origins);
        Collections.reverse(reversed);
        assertEquals(candidates, OriginalEliteCandidates.plan(a, reversed, List.of()));
        assertNotEquals(candidates, OriginalEliteCandidates.plan(b, origins, List.of()));
    }

    @Test void reservedNamesAffectOnlyNamesNotOriginOrRank() {
        var a = original(316, null, Era.DEVELOPING, Population.NORMAL);
        var origins = List.of("Korea", "Japan");
        var before = OriginalEliteCandidates.plan(a, origins, List.of());
        assertFalse(before.isEmpty());
        String reserved = before.getFirst().name();
        var after = OriginalEliteCandidates.plan(a, origins, List.of(" " + reserved.toUpperCase(Locale.ROOT) + " "));
        assertEquals(before.size(), after.size());
        assertTrue(after.stream().noneMatch(c -> c.name().equalsIgnoreCase(reserved)));
        for (int i = 0; i < before.size(); i++) {
            assertEquals(before.get(i).foundingSlot(), after.get(i).foundingSlot());
            assertEquals(before.get(i).proposedRank(), after.get(i).proposedRank());
            assertEquals(before.get(i).nativeOrigin(), after.get(i).nativeOrigin());
        }
        assertThrows(IllegalArgumentException.class, () -> OriginalEliteCandidates.plan(legacy(316), origins, List.of()));
        assertThrows(IllegalArgumentException.class, () -> OriginalEliteCandidates.plan(a, List.of(), List.of()));
    }
}
