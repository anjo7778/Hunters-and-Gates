package com.huntersandgates.society;

import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;
import static org.junit.jupiter.api.Assertions.*;

final class NativeBoundedGrowthTest {
    private static final UUID ID = UUID.fromString("ae3def6b-5139-47e7-baf8-4cf415351212");

    private static NativeGrowthState legacy(NpcGrowthProfile growth) {
        var original = NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 0, 0, 0, 10);
        return new NativeGrowthState(ID, growth, original.curve(), 100, 1_000, 64,
                10, 5, 2, 10, 15);
    }

    private static NativeGrowthState bounded(NpcGrowthProfile growth) {
        return legacy(growth).adoptBounded(10, 5, 2);
    }

    private static NativeGrowthState sequence(NativeGrowthState value, long sequence) {
        return new NativeGrowthState(value.hunterId(), value.growth(), value.curve(),
                value.baseAwakeningPower(), value.basePowerCeiling(), value.nativeMasteryPotential(),
                value.trainingSessions(), value.raids(), value.wins(), value.lastEvaluationCycle(),
                sequence, value.boundedProgress());
    }

    @Test void explicitAdoptionPreservesAllEarnedStateAndConsumesOnlyExistingHistory() {
        var old = legacy(new NpcGrowthProfile(E, C, A, X, D, 47));
        var adopted = old.adoptBounded(20, 9, 4);
        assertFalse(old.bounded());
        assertEquals(NativeGrowthState.LEGACY_RULES, old.curve().id());
        assertTrue(adopted.bounded());
        assertEquals(NativeGrowthState.BOUNDED_RULES, adopted.curve().id());
        assertEquals(old.growth(), adopted.growth());
        assertEquals(old.curve().thresholds(), adopted.curve().thresholds());
        assertEquals(old.curve().maxTrainingAward(), adopted.curve().maxTrainingAward());
        assertEquals(old.baseAwakeningPower(), adopted.baseAwakeningPower());
        assertEquals(old.basePowerCeiling(), adopted.basePowerCeiling());
        assertEquals(old.nativeMasteryPotential(), adopted.nativeMasteryPotential());
        assertEquals(old.projectedAwakeningPower(), adopted.projectedAwakeningPower());
        assertEquals(old.projectedPowerCeiling(), adopted.projectedPowerCeiling());
        assertEquals(old.lastEvaluationCycle(), adopted.lastEvaluationCycle());
        assertEquals(29, adopted.sequence());
        assertEquals(C, adopted.boundedProgress().rawGrowthTarget());
        assertSame(adopted, adopted.adoptBounded(20, 9, 4));
        assertSame(adopted, adopted.observeBounded(20, 9, 4, 6, true, true, null));
    }

    @Test void ordinaryOutcomesKeepRawPowerFixedEvenWithLargeUnlockedPotentialAndBacklog() {
        var initial = bounded(new NpcGrowthProfile(E, C, A, X, D, 47));
        var current = initial;
        for (int pass = 0; pass < 180; pass++) {
            long before = current.sequence();
            current = current.observeBounded(10_010, 1_005, 602, 9, true, false, null);
            assertTrue(current.sequence() - before <= 64, "One pass has a bounded outcome budget");
        }
        assertEquals(10_010, current.trainingSessions());
        assertEquals(1_005, current.raids());
        assertEquals(602, current.wins());
        assertEquals(initial.growth(), current.growth());
        assertEquals(initial.projectedAwakeningPower(), current.projectedAwakeningPower());
        assertEquals(initial.nativeMasteryPotential(), current.nativeMasteryPotential());
        assertEquals(0, current.boundedProgress().monarch().level());
        assertSame(current, current.observeBounded(10_010, 1_005, 602, 9, true, true, null));
    }

    @Test void delayedFirstLegacyBindingPreservesItsCeilingWithoutAuthorizingRoutineRawGrowth() {
        var adopted = NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 0, 0, 0, 10)
                .adoptBounded(0, 0, 0);
        var migrated = adopted.inheritInitialPotential(A);
        assertEquals(A, migrated.growth().potentialCeiling());
        assertEquals(D, migrated.growth().unlockedCeiling());
        assertEquals(E, migrated.boundedProgress().rawGrowthTarget());
        assertEquals(adopted.projectedAwakeningPower(), migrated.projectedAwakeningPower());
        var trained = migrated.observeBounded(40, 0, 0, 0, true, false, null);
        assertEquals(E, trained.growth().currentRank());
        assertEquals(0, trained.growth().trainingProgress());
        assertSame(trained, trained.inheritInitialPotential(X));
    }

    @Test void trainingCannotRollExceptionalRawGrowthAndClockChangesGrantNoStrength() {
        var initial = bounded(NpcGrowthProfile.awaken(D, D, X));
        var trained = initial;
        for (int pass = 0; pass < 200; pass++)
            trained = trained.observeBounded(10_010, 5, 2, 9, true, true, null);
        assertEquals(initial.growth(), trained.growth());
        assertEquals(D, trained.boundedProgress().rawGrowthTarget());
        var reassessed = trained.reassess(Long.MAX_VALUE);
        assertEquals(trained.sequence(), reassessed.sequence());
        assertEquals(trained.projectedAwakeningPower(), reassessed.projectedAwakeningPower());
        assertSame(reassessed, reassessed.observeBounded(10_010, 5, 2, 9, true, true, null));
    }

    @Test void exceptionalWinningRaidAuthorizesOnlyOneBandWhichLaterActivityMustEarn() {
        var initial = bounded(NpcGrowthProfile.awaken(D, X, X));
        NativeGrowthState witness = null;
        NativeGrowthState unlocked = null;
        for (long seq = 15; seq < 20_000; seq++) {
            var fixture = sequence(initial, seq);
            var result = fixture.observeBounded(10, 6, 3, 2, true, true, null);
            if (result.boundedProgress().rawGrowthTarget() == C) { witness = fixture; unlocked = result; break; }
        }
        assertNotNull(witness, "Exercise a real deterministic eligible exceptional event");
        assertEquals(D, unlocked.growth().currentRank());
        assertEquals(X, unlocked.growth().unlockedCeiling());
        assertEquals(witness.projectedAwakeningPower(), unlocked.projectedAwakeningPower());
        assertEquals(D, witness.observeBounded(10, 6, 3, 1, true, true, null)
                .boundedProgress().rawGrowthTarget(), "An easier raid cannot trigger the breakthrough");
        assertEquals(D, witness.observeBounded(10, 6, 2, 6, true, true, null)
                .boundedProgress().rawGrowthTarget(), "A completed loss is not a winning trial");
        assertEquals(D, witness.observeBounded(10, 7, 3, 6, true, true, null)
                .boundedProgress().rawGrowthTarget(), "Unknown mixed history cannot borrow latest difficulty");
        var disabled = witness.observeBounded(10, 6, 3, 2, true, false, null);
        assertEquals(D, disabled.boundedProgress().rawGrowthTarget());
        assertSame(disabled, disabled.observeBounded(10, 6, 3, 2, true, true, null));

        var earned = unlocked.observeBounded(50, 6, 3, 2, true, false, null);
        assertEquals(C, earned.growth().currentRank());
        assertEquals(D, earned.growth().registeredRank());
        assertEquals(0, earned.growth().trainingProgress());
        assertEquals(C, earned.boundedProgress().rawGrowthTarget());
        var moreTraining = earned.observeBounded(1_000, 6, 3, 9, true, true, null);
        assertEquals(earned.growth(), moreTraining.growth(), "Old unlocked bands are not routine rank permission");
        assertEquals(C, earned.reassess(17).growth().registeredRank());
    }

    @Test void monarchIdentityCheckpointsPreviousActivityThenEarnsIndependentUncappedLevels() {
        var initial = bounded(NpcGrowthProfile.awaken(C, C, C));
        var activated = initial.observeBounded(50, 15, 12, 6, true, false, "shadow");
        assertEquals(1, activated.boundedProgress().monarch().level());
        assertEquals(0, activated.boundedProgress().monarch().progress());
        assertEquals(65, activated.sequence());
        assertSame(activated, activated.observeBounded(50, 15, 12, 6, true, false, "shadow"));
        var earned = activated.observeBounded(75, 15, 12, 6, true, false, "shadow");
        assertEquals(2, earned.boundedProgress().monarch().level());
        assertEquals(0, earned.boundedProgress().monarch().progress());
        assertEquals(initial.growth(), earned.growth());
        assertEquals(initial.nativeMasteryPotential(), earned.nativeMasteryPotential());
        assertTrue(earned.projectedAwakeningPower("shadow") > earned.projectedAwakeningPower());
        assertEquals(earned.projectedAwakeningPower(), earned.projectedAwakeningPower("destruction"));
        assertEquals(earned.projectedAwakeningPower(), earned.projectedAwakeningPower(null));
        var repeated = earned.observeBounded(75, 15, 12, 6, true, false, "shadow");
        assertSame(earned, repeated);
    }

    @Test void missingOrChangedMonarchProofSuspendsAndConsumesOutcomesWithoutRerolling() {
        var initial = bounded(NpcGrowthProfile.awaken(C, C, X))
                .observeBounded(10, 5, 2, 6, true, false, "shadow");
        var missing = initial.observeBounded(100, 50, 20, 6, true, true, null);
        assertEquals(initial.boundedProgress(), missing.boundedProgress());
        assertEquals(100, missing.trainingSessions());
        assertSame(missing, missing.observeBounded(100, 50, 20, 6, true, true, "shadow"));
        var other = missing.observeBounded(101, 51, 21, 6, true, true, "destruction");
        assertEquals("shadow", other.boundedProgress().monarch().identity());
        assertEquals(initial.boundedProgress(), other.boundedProgress());
        assertSame(other, other.observeBounded(101, 51, 21, 6, true, true, "shadow"));
    }

    @Test void earnedMonarchActivityCanExceedNativeMasteryOneHundredWithoutChangingHumanPotential() {
        var initial = bounded(NpcGrowthProfile.awaken(C, C, C))
                .observeBounded(10, 5, 2, 6, true, false, "shadow");
        var progressed = initial;
        for (int pass = 0; pass < 400; pass++)
            progressed = progressed.observeBounded(25_010, 5, 2, 6, true, false, "shadow");
        assertEquals(25_010, progressed.trainingSessions());
        assertEquals(1_001, progressed.boundedProgress().monarch().level());
        assertEquals(0, progressed.boundedProgress().monarch().progress());
        assertEquals(initial.growth(), progressed.growth());
        assertEquals(C, progressed.growth().potentialCeiling());
        assertEquals(64, progressed.nativeMasteryPotential());
        assertEquals(2_100, progressed.projectedAwakeningPower("shadow"));
        assertEquals(100, progressed.projectedAwakeningPower());
        assertSame(progressed, progressed.observeBounded(25_010, 5, 2, 6, true, false, "shadow"));
    }

    @Test void policyPauseAndReenableNeverRestoreLegacyGrowthOrReplayBacklog() {
        var initial = bounded(NpcGrowthProfile.awaken(E, X, X));
        var paused = initial.observeBounded(1_010, 105, 52, 6, false, true, null);
        assertEquals(initial.growth(), paused.growth());
        assertEquals(1_115, paused.sequence());
        assertSame(paused, paused.adoptBounded(1_010, 105, 52));
        assertSame(paused, paused.observeBounded(1_010, 105, 52, 6, true, true, null));
        var resumed = paused.observe(1_011, 105, 52, 6, true, false);
        assertEquals(initial.growth(), resumed.growth(), "Even compatibility calls retain saved v2 semantics");
        assertEquals(NativeGrowthState.BOUNDED_RULES, resumed.curve().id());
    }

    @Test void regressionIsNotAResetAndInvalidDeltasFailBeforeMutatingState() {
        var old = legacy(NpcGrowthProfile.awaken(E, D, X));
        assertSame(old, old.adoptBounded(9, 5, 2));
        assertThrows(IllegalArgumentException.class, () -> old.adoptBounded(10, 5, 3));
        var current = old.adoptBounded(10, 5, 2);
        assertSame(current, current.observeBounded(9, 5, 2, 6, true, true, "shadow"));
        assertThrows(IllegalArgumentException.class, () -> current.observeBounded(10, 5, 3, 6, true, true, null));
        assertThrows(IllegalArgumentException.class, () -> current.observeBounded(10, 6, 3, 10, true, true, null));
    }

    @Test void sequenceAndMonarchArithmeticSaturateAndProjectionNeverWraps() {
        var original = bounded(NpcGrowthProfile.awaken(X, X, X))
                .observeBounded(10, 5, 2, 9, true, false, "shadow");
        var nearEnd = sequence(original, Long.MAX_VALUE - 1);
        var end = nearEnd.observeBounded(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE - 3,
                9, true, false, "shadow");
        assertEquals(Long.MAX_VALUE, end.sequence());
        assertEquals(Long.MAX_VALUE, end.trainingSessions());
        assertEquals(Long.MAX_VALUE, end.raids());
        assertEquals(24, end.boundedProgress().monarch().progress(), "Only one remaining sequenced outcome earns credit");
        var monarch = new NpcMonarchProgress("shadow", Long.MAX_VALUE - 1, 99).earn(24);
        assertEquals(Long.MAX_VALUE, monarch.level());
        assertEquals(0, monarch.progress());
        assertSame(monarch, monarch.earn(Long.MAX_VALUE));
        assertEquals(Long.MAX_VALUE, monarch.project(100));
        assertEquals(100, NpcMonarchProgress.NONE.project(100));
        assertEquals(102, new NpcMonarchProgress("shadow", 2, 0).project(100));
        assertEquals(2, new NpcMonarchProgress("shadow", 51, 0).project(1));
        assertTrue(new NpcMonarchProgress("shadow", 2, 0).project(Long.MAX_VALUE) > 0);
    }
}
