package com.huntersandgates.society;

import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;
import static org.junit.jupiter.api.Assertions.*;

final class NativeGrowthStateTest {
    private static final UUID ID = UUID.fromString("ae3def6b-5139-47e7-baf8-4cf415351212");

    @Test void initialLegacyPotentialIsPreservedButCannotLowerNativeStartingStrength() {
        var initial = NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 0, 0, 0, 10);
        var inherited = initial.inheritInitialPotential(A);
        assertEquals(A, inherited.growth().potentialCeiling());
        assertEquals(D, inherited.growth().unlockedCeiling());
        assertEquals(initial.baseAwakeningPower(), inherited.baseAwakeningPower());
        var strong = NativeGrowthState.enroll(ID, S, 4000, 8000, 64, 0, 0, 0, 10)
                .inheritInitialPotential(D);
        assertEquals(S, strong.growth().potentialCeiling());
        assertEquals(S, strong.growth().currentRank());
    }

    @Test void earnedGrowthRemainsAuthoritativeOverLegacyEntityPotential() {
        var earned = state(NpcGrowthProfile.awaken(E, D, X)).observe(1, 0, 0, 0, true);
        assertSame(earned, earned.inheritInitialPotential(E));
        assertEquals(X, earned.growth().potentialCeiling());
        assertEquals(4, earned.growth().trainingProgress());
    }

    private static NativeGrowthState state(NpcGrowthProfile growth) {
        var enrolled = NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 0, 0, 0, 10);
        return new NativeGrowthState(ID, growth, enrolled.curve(), 100, 1_000, 64, 0, 0, 0, 10, 0);
    }

    private static NativeGrowthState restored(NativeGrowthState s) {
        return new NativeGrowthState(s.hunterId(), s.growth(), s.curve(), s.baseAwakeningPower(),
                s.basePowerCeiling(), s.nativeMasteryPotential(), s.trainingSessions(), s.raids(),
                s.wins(), s.lastEvaluationCycle(), s.sequence());
    }

    @Test void enrollmentIsDeterministicAndCheckpointsExistingNativeHistory() {
        var first = NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 1_000, 20, 7, 50);
        var same = NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 1_000, 20, 7, 50);
        assertEquals(first, same);
        var otherNativeStats = NativeGrowthState.enroll(ID, E, 1, 9, 100, 0, 0, 0, 0);
        assertEquals(first.growth().potentialCeiling(), otherNativeStats.growth().potentialCeiling());
        assertSame(first, first.observe(1_000, 20, 7, 9, true));
        assertEquals(0, first.sequence());
        assertEquals(0, first.growth().trainingProgress());
        assertEquals(X, NativeGrowthState.enroll(ID, X, 100, 1_000, 64, 0, 0, 0, 0)
                .growth().potentialCeiling());
    }

    @Test void completedTrainingIsConsumedOnceAcrossRestoreAndEvaluationIsDelayed() {
        var first = state(NpcGrowthProfile.awaken(E, D, X));
        var partial = first.observe(10, 0, 0, 0, true);
        assertEquals(40, partial.growth().trainingProgress());
        assertEquals(10, partial.sequence());
        var restored = restored(partial);
        assertSame(restored, restored.observe(10, 0, 0, 0, true));
        var advanced = restored.observe(20, 0, 0, 0, true);
        assertEquals(D, advanced.growth().currentRank());
        assertEquals(E, advanced.growth().registeredRank());
        assertEquals(0, advanced.growth().trainingProgress());
        assertEquals(100, advanced.baseAwakeningPower());
        assertEquals(1_000, advanced.basePowerCeiling());
        assertEquals(64, advanced.nativeMasteryPotential());
        assertEquals(200, advanced.projectedAwakeningPower());
        assertEquals(2_000, advanced.projectedPowerCeiling());
        assertSame(advanced, advanced.reassess(16));
        var assessed = advanced.reassess(17);
        assertEquals(D, assessed.growth().registeredRank());
        assertEquals(17, assessed.lastEvaluationCycle());
        assertEquals(advanced.sequence(), assessed.sequence());
        assertSame(assessed, assessed.reassess(10));
        assertSame(assessed, assessed.observe(20, 0, 0, 0, true));
    }

    @Test void boundedBacklogPairsWinsWithRaidsThenConsumesLossesAndTraining() {
        var first = state(NpcGrowthProfile.awaken(E, X, X));
        var batch = first.observe(2, 65, 3, 1, true);
        assertEquals(64, batch.raids());
        assertEquals(3, batch.wins());
        assertEquals(0, batch.trainingSessions());
        assertEquals(64, batch.sequence());
        var complete = restored(batch).observe(2, 65, 3, 1, true);
        assertEquals(65, complete.raids());
        assertEquals(3, complete.wins());
        assertEquals(2, complete.trainingSessions());
        assertEquals(67, complete.sequence());
        // 3 wins * 24 + 62 losses * 16 + 2 training * 4 = 1072;
        // E->D->C->B costs 80 + 160 + 320 = 560.
        assertEquals(B, complete.growth().currentRank());
        assertEquals(512, complete.growth().trainingProgress());
        assertSame(complete, complete.observe(2, 65, 3, 1, true));
    }

    @Test void regressionDoesNotRewindCheckpointsAndImpossibleDeltaIsRejected() {
        var first = NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 10, 4, 2, 0);
        assertSame(first, first.observe(9, 4, 2, 1, true));
        assertSame(first, first.observe(10, 3, 2, 1, true));
        assertSame(first, first.observe(10, 4, 1, 1, true));
        assertThrows(IllegalArgumentException.class, () -> first.observe(11, 4, 3, 1, true));
        assertThrows(IllegalArgumentException.class, () -> first.observe(11, 5, 6, 1, true));
        assertThrows(IllegalArgumentException.class, () -> first.observe(-1, 4, 2, 1, false));
        assertThrows(IllegalArgumentException.class, () -> first.observe(10, 4, 2, 10, true));
        assertEquals(10, first.trainingSessions());
        assertEquals(0, first.sequence());
    }

    @Test void disabledGrowthDiscardsTheWholeBacklogAndNeverAwardsForElapsedTime() {
        var first = state(NpcGrowthProfile.awaken(E, X, X));
        var disabled = first.observe(1_000, 100, 50, 9, false);
        assertEquals(first.growth(), disabled.growth());
        assertEquals(1_000, disabled.trainingSessions());
        assertEquals(100, disabled.raids());
        assertEquals(50, disabled.wins());
        assertEquals(1_100, disabled.sequence());
        assertSame(disabled, disabled.observe(1_000, 100, 50, 9, true));
        var resumed = disabled.observe(1_001, 100, 50, 0, true);
        assertEquals(E, resumed.growth().currentRank());
        assertEquals(4, resumed.growth().trainingProgress());
        assertEquals(resumed.growth(), resumed.reassess(Long.MAX_VALUE).growth());
        assertEquals(1_101, resumed.reassess(Long.MAX_VALUE).sequence());
    }

    @Test void lowProfileRoutineAssessmentDefersOnlyThePublicRankForBoundedTime() {
        var stronger = state(new NpcGrowthProfile(E, SS, SS, X, D, 0));
        assertSame(stronger, stronger.routineReassess(17,true));
        assertSame(stronger, stronger.routineReassess(37,true));
        assertEquals(D,stronger.growth().registeredRank());
        assertEquals(SS,stronger.growth().currentRank());
        assertEquals(stronger.projectedAwakeningPower(),stronger.routineReassess(38,true).projectedAwakeningPower());
        assertEquals(SS,stronger.routineReassess(38,true).growth().registeredRank());
        assertEquals(SS,stronger.routineReassess(17,false).growth().registeredRank());
        assertEquals(SS,stronger.reassess(17).growth().registeredRank());
        assertSame(stronger,stronger.routineReassess(9,true));
        assertThrows(IllegalArgumentException.class,()->stronger.routineReassess(-1,true));
        assertEquals(17,state(NpcGrowthProfile.awaken(E,D,X)).routineReassess(17,true).lastEvaluationCycle());
    }

    @Test void absolutePotentialAndHumanMaximumCannotBeExceeded() {
        var atCap = state(NpcGrowthProfile.awaken(C, C, C));
        for (int i = 1; i <= 100; i++) atCap = atCap.observe(i, i, i, 9, true);
        assertEquals(C, atCap.growth().currentRank());
        assertEquals(C, atCap.growth().potentialCeiling());
        assertEquals(0, atCap.growth().trainingProgress());
        var maximum = state(NpcGrowthProfile.awaken(X, X, X)).observe(20, 20, 20, 9, true);
        assertEquals(X, maximum.growth().currentRank());
        assertEquals("S", maximum.nativeRegisteredRank());
        var extended = state(new NpcGrowthProfile(E, SS, SS, X, S, 0));
        assertEquals(6_400, extended.projectedAwakeningPower());
        assertEquals(64_000, extended.projectedPowerCeiling());
        assertEquals("S", extended.reassess(17).nativeRegisteredRank());
        assertEquals(SS, extended.reassess(17).growth().registeredRank());
    }

    @Test void reawakeningOnlyUnlocksCapacityAndRaidEligibilityMatters() {
        var locked = state(NpcGrowthProfile.awaken(D, D, X));
        boolean sawTrainingAwakening = false;
        boolean sawRaidAwakening = false;
        // Search independent deterministic event fixtures rather than gambling
        // on one random event or copying the implementation's hash in the test.
        for (int sequence = 0; sequence < 20_000 && (!sawTrainingAwakening || !sawRaidAwakening); sequence++) {
            var fixture = new NativeGrowthState(ID, locked.growth(), locked.curve(), 100,
                    1_000, 64, sequence, sequence, 0, 10, sequence);
            if (!sawTrainingAwakening) {
                var trained = fixture.observe(sequence + 1L, sequence, 0, 0, true);
                if (trained.growth().unlockedCeiling() != D) {
                    assertEquals(C, trained.growth().unlockedCeiling());
                    assertEquals(D, trained.growth().currentRank());
                    assertEquals(0, trained.growth().trainingProgress());
                    assertEquals(X, trained.growth().potentialCeiling());
                    assertEquals(fixture.projectedAwakeningPower(), trained.projectedAwakeningPower());
                    assertEquals(trained, restored(fixture).observe(sequence + 1L, sequence, 0, 0, true));
                    sawTrainingAwakening = true;
                }
            }
            if (!sawRaidAwakening) {
                var raided = fixture.observe(sequence, sequence + 1L, 0, 2, true);
                if (raided.growth().unlockedCeiling() != D) {
                    assertEquals(C, raided.growth().unlockedCeiling());
                    assertEquals(D, raided.growth().currentRank());
                    assertEquals(0, raided.growth().trainingProgress());
                    assertEquals(D, fixture.observe(sequence, sequence + 1L, 0, 1, true)
                            .growth().unlockedCeiling());
                    sawRaidAwakening = true;
                }
            }
        }
        assertTrue(sawTrainingAwakening, "At least one eligible training fixture awakens");
        assertTrue(sawRaidAwakening, "At least one eligible raid fixture awakens");
    }

    @Test void disablingExceptionalAwakeningsPreservesTrainingAndConsumesLockedOutcomes() {
        var initial = state(NpcGrowthProfile.awaken(E, D, X));
        var trained = initial.observe(20, 0, 0, 0, true, false);
        assertEquals(D, trained.growth().currentRank());
        assertEquals(D, trained.growth().unlockedCeiling());
        assertEquals(X, trained.growth().potentialCeiling());
        assertEquals(E, trained.growth().registeredRank());
        assertEquals(D, trained.reassess(17).growth().registeredRank());

        // Find a genuine deterministic event that would unlock another rank
        // in the old default policy, and show the explicit permission blocks it.
        boolean found = false;
        for (long seq = 20; seq < 20_000; seq++) {
            var fixture = new NativeGrowthState(ID, trained.growth(), trained.curve(), 100,
                    1_000, 64, seq, 0, 0, 10, seq);
            var allowed = fixture.observe(seq + 1, 0, 0, 0, true, true);
            if (allowed.growth().unlockedCeiling() == D) continue;
            var blocked = fixture.observe(seq + 1, 0, 0, 0, true, false);
            assertEquals(fixture.growth(), blocked.growth());
            assertEquals(seq + 1, blocked.sequence());
            assertEquals(seq + 1, blocked.trainingSessions());
            assertEquals(blocked, restored(blocked).observe(seq + 1, 0, 0, 0, true, true));
            assertEquals(C, allowed.growth().unlockedCeiling());
            assertEquals(D, allowed.growth().currentRank());
            found = true;
            break;
        }
        assertTrue(found, "An eligible deterministic reawakening event must be exercised");
    }

    @Test void explicitDisabledGrowthCannotUnlockCapacityEvenWhenAwakeningAllowed() {
        var initial = state(NpcGrowthProfile.awaken(D, D, X));
        var disabled = initial.observe(10_000, 100, 70, 9, false, true);
        assertEquals(initial.growth(), disabled.growth());
        assertEquals(10_100, disabled.sequence());
        assertSame(disabled, disabled.observe(10_000, 100, 70, 9, true, true));
    }

    @Test void sequenceAndProjectedPowerSaturateWithoutWrappingOrReplaying() {
        var original = state(NpcGrowthProfile.awaken(E, X, X));
        var nearEnd = new NativeGrowthState(ID, original.growth(), original.curve(), 100,
                1_000, 64, 0, 0, 0, 10, Long.MAX_VALUE - 1);
        var exhausted = nearEnd.observe(3, 0, 0, 0, true);
        assertEquals(Long.MAX_VALUE, exhausted.sequence());
        assertEquals(3, exhausted.trainingSessions());
        assertEquals(4, exhausted.growth().trainingProgress());
        var noMore = exhausted.observe(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE, 9, true);
        assertEquals(Long.MAX_VALUE, noMore.sequence());
        assertEquals(Long.MAX_VALUE, noMore.raids());
        assertEquals(Long.MAX_VALUE, noMore.trainingSessions());
        assertEquals(exhausted.growth(), noMore.growth());
        assertSame(noMore, noMore.observe(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE, 9, true));
        var discarded = original.observe(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE, 9, false);
        assertEquals(Long.MAX_VALUE, discarded.sequence());
        assertEquals(original.growth(), discarded.growth());
        var huge = new NativeGrowthState(ID, new NpcGrowthProfile(E, X, X, X, E, 0),
                original.curve(), Long.MAX_VALUE / 2 + 1, Long.MAX_VALUE, 64, 0, 0, 0, 0, 0);
        assertEquals(Long.MAX_VALUE, huge.projectedAwakeningPower());
        assertEquals(Long.MAX_VALUE, huge.projectedPowerCeiling());
    }

    @Test void latestGateDifficultyCannotAwakenEarlierRaidsInABoundedBacklog() {
        var locked = state(NpcGrowthProfile.awaken(D, D, X));
        NativeGrowthState eligible = null;
        // Find a sequence whose 65th raid can awaken. Its latest gate is
        // unknown for the first 64 outcomes, regardless of their hash results.
        for (int sequence = 0; sequence < 20_000; sequence++) {
            var lastOnly = new NativeGrowthState(ID, locked.growth(), locked.curve(),
                    100, 1_000, 64, sequence, 64, 0, 10, sequence + 64L);
            if (lastOnly.observe(sequence, 65, 0, 2, true).growth().unlockedCeiling() == C) {
                eligible = new NativeGrowthState(ID, locked.growth(), locked.curve(),
                        100, 1_000, 64, sequence, 0, 0, 10, sequence);
                break;
            }
        }
        assertNotNull(eligible, "A deterministic latest-raid awakening fixture exists");
        var firstBatch = eligible.observe(eligible.trainingSessions(), 65, 0, 2, true);
        assertEquals(64, firstBatch.raids());
        assertEquals(D, firstBatch.growth().unlockedCeiling());
        assertEquals(0, firstBatch.growth().trainingProgress());
        var finalRaid = restored(firstBatch).observe(firstBatch.trainingSessions(), 65, 0, 2, true);
        assertEquals(C, finalRaid.growth().unlockedCeiling());
        assertEquals(D, finalRaid.growth().currentRank());
        assertEquals(0, finalRaid.growth().trainingProgress());
        assertSame(finalRaid, finalRaid.observe(finalRaid.trainingSessions(), 65, 0, 2, true));
    }

    @Test void invalidBaselinesAndSavedCurveProgressFailClosed() {
        var original = state(NpcGrowthProfile.awaken(E, D, X));
        assertThrows(IllegalArgumentException.class,
                () -> NativeGrowthState.enroll(ID, E, 0, 1_000, 64, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> NativeGrowthState.enroll(ID, E, 100, 99, 64, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> NativeGrowthState.enroll(ID, E, 100, 1_000, 101, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 0, 0, 1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> NativeGrowthState.enroll(ID, E, 100, 1_000, 64, 0, 0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> new NativeGrowthState(ID,
                new NpcGrowthProfile(E, E, D, X, E, 80), original.curve(),
                100, 1_000, 64, 0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> original.reassess(-1));
    }
}
