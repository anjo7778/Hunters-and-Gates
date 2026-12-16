package com.huntersandgates.society.raid;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;
import static org.junit.jupiter.api.Assertions.*;

class IndependentPartyPowerTest {
    // Rank-one requirement pinned by NativeSocietyEncounterGameTests. The stop is a reported observation only.
    private static final long REQUIRED = 1100;
    private static final long OBSERVED_STOP = 792;

    private static Member fighter(int id, int power) {
        return new Member(new UUID(13, id), Role.FIGHTER, power, 0, true);
    }

    @Test void observedShortProposalCanPassRiskReviewWithoutReachingGatePower() {
        // Only the total was reported. This split and the spare candidate are controlled fixtures.
        var first = fighter(1, 464);
        var second = fighter(2, 464);
        var proposed = List.of(first, second);
        long power = proposed.stream().mapToLong(Member::nativePower).sum();
        assertEquals(928, power);
        assertTrue(power >= OBSERVED_STOP);
        assertEquals(172, REQUIRED - power);
        assertEquals(Risk.HIGH, assess(proposed, REQUIRED, Context.UNKNOWN).risk());
        assertTrue(TacticalRaidReadiness.approveSelected(proposed, REQUIRED));
        var full = List.of(first, second, fighter(3, 172));
        assertEquals(REQUIRED, full.stream().mapToLong(Member::nativePower).sum());
        assertTrue(TacticalRaidReadiness.approveSelected(full, REQUIRED));
        assertEquals(2, proposed.size());
    }

    @Test void equalNativeTotalsCanHaveDifferentTacticalOutcomes() {
        var healers = List.of(new Member(new UUID(13, 1), Role.HEALER, 464, 0, true),
                new Member(new UUID(13, 2), Role.HEALER, 464, 0, true));
        assertEquals(928, healers.stream().mapToLong(Member::nativePower).sum());
        assertEquals(Risk.CRITICAL, assess(healers, REQUIRED, Context.UNKNOWN).risk());
        assertFalse(TacticalRaidReadiness.approveSelected(healers, REQUIRED));
        assertTrue(TacticalRaidReadiness.approveSelected(List.of(fighter(1, 464), fighter(2, 464)), REQUIRED));
    }

    @Test void freshControlHasEnoughPowerButAvailabilityAndFatigueStillMatter() {
        var first = fighter(1, 551);
        var second = fighter(2, 551);
        assertEquals(1102, first.nativePower() + second.nativePower());
        assertTrue(TacticalRaidReadiness.approveSelected(List.of(first, second), REQUIRED));
        assertFalse(TacticalRaidReadiness.approveSelected(List.of(first,
                new Member(second.id(), Role.FIGHTER, 551, 0, false)), REQUIRED));
        assertFalse(TacticalRaidReadiness.approveSelected(List.of(
                new Member(first.id(), Role.FIGHTER, 551, 94, true),
                new Member(second.id(), Role.FIGHTER, 551, 94, true)), REQUIRED));
        assertFalse(TacticalRaidReadiness.approveSelected(List.of(), REQUIRED));
    }
}
