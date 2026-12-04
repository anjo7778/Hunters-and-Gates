package com.huntersandgates.society.generation;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;

class FoundingIndependentRosterTest {
    @Test void boundedOriginalSlotsAndCursorSurviveInterruption() {
        var plan = original(316, null, Era.DEVELOPING, Population.LARGE);
        var all = FoundingIndependentRoster.plan(plan, 10000, List.of());
        var reserved = List.of(all.names().getFirst().toUpperCase(Locale.ROOT), all.names().get(1));
        var roster = FoundingIndependentRoster.plan(plan, 9998, reserved);
        assertEquals(9998, new HashSet<>(roster.names()).size());
        assertFalse(roster.names().contains(all.names().getFirst()));
        assertFalse(roster.names().contains(all.names().get(1)));
        assertEquals(roster, FoundingIndependentRoster.decode(roster.encode()));
        var progress = new FoundingIndependentRoster.Progress(roster, 0);
        for (int i = 0; i < roster.names().size(); i++) {
            assertEquals(roster.names().get(i), progress.nextName());
            progress = progress.commit(i);
            if (i == 4999) progress = new FoundingIndependentRoster.Progress(
                    FoundingIndependentRoster.decode(roster.encode()), progress.cursor());
        }
        assertEquals(0, progress.remaining());
        var finalProgress = progress;
        assertThrows(IllegalStateException.class, () -> finalProgress.commit(9997));
        assertThrows(IllegalStateException.class, finalProgress::nextName);
        assertFalse(roster.matches(original(317, null, Era.DEVELOPING, Population.LARGE)));
    }

    @Test void rankProposalAndInvalidManifestContracts() {
        var plan = original(0, 151L, Era.DEVELOPING, Population.SMALL);
        var roster = FoundingIndependentRoster.plan(plan, 8, List.of());
        assertEquals(OriginalEliteCandidates.Rank.SS, roster.eliteRank(plan, 4));
        byte[] bytes = roster.encode();
        for (int i = 0; i < bytes.length; i++) {
            byte[] cut = Arrays.copyOf(bytes, i);
            assertThrows(IllegalArgumentException.class, () -> FoundingIndependentRoster.decode(cut));
        }
        assertThrows(IllegalArgumentException.class, () -> FoundingIndependentRoster.plan(plan, 1001, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new FoundingIndependentRoster.Progress(roster, 9));
        assertThrows(IllegalArgumentException.class, () -> new FoundingIndependentRoster(1, 151, List.of("Twin", "twin")));
    }
}
