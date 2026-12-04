package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;
import static org.junit.jupiter.api.Assertions.*;

final class NativeEvolutionStateTest {
    private static final UUID ID = UUID.fromString("7fd59db2-041b-43f3-913b-897d08ff570c");

    private static NativeGrowthState legacy() {
        return NativeGrowthState.enroll(ID, E, 100, 200, 50, 10, 4, 2, 0)
                .inheritInitialPotential(E);
    }

    private static NativeGrowthState migrated() {
        return legacy().enableEvolution(100, 23, 105, 10, 4, 2);
    }

    @Test void migrationPreservesActualXpStrengthAndPrivateLegacyHistory() {
        var old = legacy();
        var next = migrated();
        assertEquals(old.growth(), next.growth());
        assertEquals(E, next.growth().potentialCeiling());
        assertEquals(old.curve(), next.curve());
        assertEquals(old.hunterId(), next.hunterId());
        assertEquals(old.projectedAwakeningPower(), next.projectedAwakeningPower());
        assertEquals(BigInteger.valueOf(23), next.evolution().progress().xp());
        assertEquals(1_050, next.evolution().efficiencyPermille());
        assertSame(next, next.enableEvolution(1, 0, 1, 10, 4, 2));
        assertSame(next, next.inheritInitialPotential(X));
    }

    @Test void FormerPotentialCeilingDoesNotLimitEarnedNativeActivity() {
        var start = migrated();
        var next = start.awardEvolution(10_000_000, 11, 4, 2, true);
        assertTrue(next.evolution().progress().level().compareTo(BigInteger.valueOf(100)) > 0);
        assertTrue(next.projectedAwakeningPower() > start.projectedAwakeningPower());
        assertEquals(start.growth(), next.growth(), "Legacy rank history is retained, not converted into God rank");
        assertEquals(start.nativeMasteryPotential(), next.nativeMasteryPotential());
    }

    @Test void DuplicateAndRegressedActivityCannotReplayNativeXp() {
        var initial = migrated();
        assertSame(initial, initial.awardEvolution(Long.MAX_VALUE, 10, 4, 2, true));
        var first = initial.awardEvolution(30_000, 11, 4, 2, true);
        assertSame(first, first.awardEvolution(Long.MAX_VALUE, 11, 4, 2, true));
        assertSame(first, first.awardEvolution(Long.MAX_VALUE, 10, 4, 2, true));
        assertThrows(IllegalArgumentException.class, () -> first.awardEvolution(1, 12, 4, 3, true));
        assertEquals(first, first.observe(11, 4, 2, 9, true));
    }

    @Test void DisablingConsumesOutcomesButPreservesEarnedStateAndStrength() {
        var earned = migrated().awardEvolution(100_000, 11, 4, 2, true);
        var disabled = earned.awardEvolution(Long.MAX_VALUE, 20, 8, 6, false);
        assertEquals(earned.evolution(), disabled.evolution());
        assertEquals(earned.projectedAwakeningPower(), disabled.projectedAwakeningPower());
        assertSame(disabled, disabled.awardEvolution(Long.MAX_VALUE, 20, 8, 6, true));
        assertNotEquals(disabled.evolution(), disabled.awardEvolution(1_000, 21, 8, 6, true).evolution());
    }

    @Test void ReconciliationCannotInventMissingXpOrElapsedTimeGrowth() {
        var initial = migrated();
        var caughtUp = initial.observe(100, 50, 20, 9, true);
        assertEquals(initial.evolution(), caughtUp.evolution());
        assertSame(caughtUp, caughtUp.awardEvolution(Long.MAX_VALUE, 100, 50, 20, true));
        assertEquals(initial.evolution(), caughtUp.reassess(Long.MAX_VALUE).evolution());
    }

    @Test void ExactPowerRemainsRepresentableWhenNativeLongCarrierSaturates() {
        var large = new NativeEvolutionState(new EvolutionProgress(BigInteger.TEN.pow(100), BigInteger.ZERO, 0),
                1_000, 100, 100, 200, 105);
        assertTrue(large.exactAwakeningPower().compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0);
        assertEquals(Long.MAX_VALUE, large.projectedAwakeningPower());
        assertEquals(BigInteger.TEN.pow(100), large.award(100).progress().level());
        assertEquals(BigInteger.valueOf(100), large.award(100).progress().xp());
    }
}
