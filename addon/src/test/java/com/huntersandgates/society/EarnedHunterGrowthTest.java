package com.huntersandgates.society;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;
import static org.junit.jupiter.api.Assertions.*;

final class EarnedHunterGrowthTest {
    // Native v1 deterministic fixture. No ceiling override, injected growth or altered curve.
    private static NativeGrowthState ordinary() {
        var hunter = NativeGrowthState.enroll(new UUID(44, 147), E, 100, 1000, 64, 0, 0, 0, 10);
        assertEquals(C, hunter.growth().potentialCeiling());
        assertEquals(D, hunter.growth().unlockedCeiling());
        return hunter;
    }

    private static NativeGrowthState reload(NativeGrowthState hunter) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(NativeGrowthCodec.write(hunter), new DataOutputStream(bytes));
        var tag = NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        var restored = NativeGrowthCodec.read(tag);
        assertEquals(hunter, restored);
        return restored;
    }

    private static NativeGrowthState beforeSecondBreakthrough() throws IOException {
        var hunter = ordinary().adoptBounded(0, 0, 0);
        hunter = reload(hunter.observeBounded(0, 65, 65, 2, true, true, null));
        hunter = reload(hunter.observeBounded(0, 65, 65, 2, true, true, null));
        hunter = hunter.observeBounded(20, 65, 65, 2, true, true, null);
        assertEquals(D, hunter.growth().currentRank());
        hunter = hunter.observeBounded(88, 65, 65, 2, true, true, null);
        hunter = hunter.observeBounded(88, 65, 65, 2, true, true, null);
        assertEquals(153, hunter.sequence());
        return hunter;
    }

    @Test void interruptedTrainingAtTheCeilingCannotPayForALaterBreakthrough() throws IOException {
        // Forty of these earlier lessons are still queued when a new victory arrives.
        var prior = beforeSecondBreakthrough();
        var pending = reload(prior.observeBounded(192, 65, 65, 2, true, true, null));
        assertEquals(217, pending.sequence());
        assertEquals(152, pending.trainingSessions());
        assertEquals(D, pending.growth().unlockedCeiling());
        var opened = reload(pending.observeBounded(192, 66, 66, 2, true, true, null));
        assertEquals(C, opened.growth().unlockedCeiling());
        assertEquals(C, opened.boundedProgress().rawGrowthTarget());
        assertEquals(D, opened.growth().currentRank());
        assertEquals(0, opened.growth().trainingProgress());
        assertEquals(258, opened.sequence());
        assertEquals(pending.projectedPowerCeiling(), opened.projectedPowerCeiling());
        assertEquals(pending.growth().potentialCeiling(), opened.growth().potentialCeiling());
        assertEquals(E, opened.growth().registeredRank());
        assertSame(opened, opened.observeBounded(192, 66, 66, 9, true, true, null));
        var partial = reload(opened.observeBounded(231, 66, 66, 2, true, true, null));
        assertEquals(156, partial.growth().trainingProgress());
        var earned = reload(partial.observeBounded(232, 66, 66, 2, true, true, null));
        assertEquals(C, earned.growth().currentRank());
        assertEquals(64, earned.nativeMasteryPotential());
        assertEquals(E, earned.growth().registeredRank());
        assertEquals(C, earned.reassess(17).growth().registeredRank());
        assertSame(earned, earned.observeBounded(232, 66, 66, 9, true, true, null));
    }

    @Test void earlierTrainingSpansMultiplePassesButNotTheFirstNewLesson() throws IOException {
        var pending = reload(beforeSecondBreakthrough().observeBounded(300, 65, 65, 2, true, true, null));
        assertSame(pending, pending.observeBounded(299, 66, 66, 2, true, true, null));
        var opened = reload(pending.observeBounded(300, 66, 66, 2, true, true, null));
        assertEquals(281, opened.sequence());
        assertEquals(C, opened.growth().unlockedCeiling());
        assertEquals(D, opened.growth().currentRank());
        assertEquals(0, opened.growth().trainingProgress());
        assertEquals(300, opened.boundedProgress().closedTrainingThrough());
        var next = reload(opened.observeBounded(301, 66, 66, 2, true, true, null));
        assertEquals(345, next.sequence());
        var drained = reload(next.observeBounded(301, 66, 66, 2, true, true, null));
        assertEquals(367, drained.sequence());
        assertEquals(4, drained.growth().trainingProgress());
        assertEquals(0, drained.boundedProgress().closedTrainingThrough());
        assertSame(drained, drained.observeBounded(301, 66, 66, 2, true, true, null));
    }

    @Test void aNewDeferredRaidKeepsBothEvidenceLimitsAcrossRestart() throws IOException {
        var pending = reload(beforeSecondBreakthrough().observeBounded(300, 65, 65, 2, true, true, null));
        var queued = reload(pending.observeBounded(300, 130, 130, 1, true, true, null));
        assertEquals(130, queued.boundedProgress().deferredRaid());
        assertEquals(1, queued.boundedProgress().deferredGateRank());
        assertEquals(300, queued.boundedProgress().closedTrainingThrough());
        assertSame(queued, queued.observeBounded(299, 130, 130, 9, true, true, null));
        var next = reload(queued.observeBounded(300, 130, 130, 9, true, true, null));
        assertEquals(0, next.boundedProgress().deferredRaid());
        assertEquals(300, next.boundedProgress().closedTrainingThrough());
        assertEquals(D, next.growth().unlockedCeiling());
        assertEquals(0, next.growth().trainingProgress());
    }

    @Test void closedTrainingDoesNotSurviveDiscardOrCrossIntoMonarchProgress() throws IOException {
        var pending = reload(beforeSecondBreakthrough().observeBounded(Long.MAX_VALUE, 65, 65, 2, true, true, null));
        assertEquals(Long.MAX_VALUE, pending.boundedProgress().closedTrainingThrough());
        var paused = reload(pending.observeBounded(Long.MAX_VALUE, 65, 65, 2, false, false, null));
        assertEquals(Long.MAX_VALUE, paused.sequence());
        assertEquals(0, paused.boundedProgress().closedTrainingThrough());
        assertEquals(pending.growth(), paused.growth());
        var bound = reload(pending.observeBounded(Long.MAX_VALUE, 65, 65, 2, true, true, "shadow"));
        assertEquals(0, bound.boundedProgress().closedTrainingThrough());
        assertEquals(0, bound.boundedProgress().monarch().progress());
        assertEquals(pending.growth(), bound.growth());
    }

    @Test void legacyTrainingTagsRemainReadableAndInvalidRangesFailClosed() throws IOException {
        var old = beforeSecondBreakthrough();
        var tag = NativeGrowthCodec.write(old);
        var progress = tag.getCompound("bounded_progression");
        assertFalse(progress.contains("closed_training_through"));
        assertEquals(old, NativeGrowthCodec.read(tag));
        progress.putLong("closed_training_through", old.trainingSessions());
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
        progress.putLong("closed_training_through", 0);
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
        progress.putString("closed_training_through", "999");
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
    }

    @Test void earnedCapacityStillRequiresTrainingAndSeparateReassessment() throws IOException {
        var pending = reload(ordinary().observe(0, 65, 65, 2, true));
        assertEquals(64, pending.raids());
        assertEquals(D, pending.growth().currentRank());
        assertEquals(D, pending.growth().unlockedCeiling());
        var opened = reload(pending.observe(0, 65, 65, 2, true));
        assertEquals(C, opened.growth().unlockedCeiling());
        assertEquals(D, opened.growth().currentRank());
        assertEquals(0, opened.growth().trainingProgress());
        assertEquals(pending.projectedAwakeningPower(), opened.projectedAwakeningPower());
        assertSame(opened, opened.observe(0, 65, 65, 9, true));
        var partial = reload(opened.observe(39, 65, 65, 2, true));
        assertEquals(156, partial.growth().trainingProgress());
        assertSame(partial, partial.observe(39, 65, 65, 2, true));
        var earned = reload(partial.observe(40, 65, 65, 2, true));
        assertEquals(C, earned.growth().currentRank());
        assertEquals(400, earned.projectedAwakeningPower());
        assertEquals(105, earned.sequence());
        assertEquals("E", earned.nativeRegisteredRank());
        assertEquals(E, earned.growth().publicStatus().registeredRank());
        assertSame(earned, earned.routineReassess(17, true));
        assertSame(earned, earned.observe(40, 65, 65, 2, true));
        var assessed = reload(earned.reassess(17));
        assertEquals("C", assessed.nativeRegisteredRank());
        assertEquals(earned.projectedPowerCeiling(), assessed.projectedPowerCeiling());
        assertEquals(earned.sequence(), assessed.sequence());
        assertSame(assessed, assessed.observe(39, 64, 64, 2, true));
    }

    @Test void unknownAndUnderRankedGatesCannotBeUpgradedByReplay() throws IOException {
        for (int rank : new int[]{0, 1}) {
            var pending = ordinary().observe(0, 65, 65, rank, true);
            var consumed = reload(pending.observe(0, 65, 65, rank, true));
            assertEquals(D, consumed.growth().unlockedCeiling());
            assertSame(consumed, consumed.observe(0, 65, 65, 2, true));
        }
    }

    @Test void missingGateEvidenceAtTheBatchBoundaryCannotBeReplacedOnRetry() throws IOException {
        for (int rank : new int[]{0, 1}) {
            var pending = reload(ordinary().observe(1, 65, 65, rank, true));
            var retry = pending.observe(1, 65, 65, 2, true);
            assertEquals(D, retry.growth().unlockedCeiling());
            assertEquals(65, pending.raids());
            assertEquals(0, pending.trainingSessions());
            assertEquals(1, retry.trainingSessions());
            assertEquals(66, retry.sequence());
            assertEquals(0, retry.growth().trainingProgress());
        }
    }

    @Test void disabledBreakthroughCannotBeBankedBehindTheBatchLimit() throws IOException {
        var blocked = reload(ordinary().observe(0, 65, 65, 2, true, false));
        var replay = blocked.observe(0, 65, 65, 2, true, true);
        assertEquals(D, replay.growth().unlockedCeiling());
        assertSame(blocked, replay);
        assertEquals(65, blocked.sequence());
        assertEquals(65, blocked.wins());
        assertEquals(D, blocked.growth().currentRank());
        assertEquals("E", blocked.nativeRegisteredRank());
    }

    @Test void noEffectTailIsCheckpointedWithSaturatingCounters() throws IOException {
        var earned = ordinary().observe(0, 65, 65, 2, true);
        earned = earned.observe(0, 65, 65, 2, true);
        var full = reload(earned.observe(Long.MAX_VALUE, 65, 65, 2, true, false));
        assertEquals(C, full.growth().currentRank());
        assertEquals(Long.MAX_VALUE, full.trainingSessions());
        assertEquals(Long.MAX_VALUE, full.sequence());
        assertSame(full, full.observe(Long.MAX_VALUE, 65, 65, 2, true, true));
    }

    @Test void boundedStillAllowsLegitimateDeferredWin() throws IOException {
        var pending = reload(ordinary().adoptBounded(0,0,0).observeBounded(0,65,65,2,true,true,null));
        var result = pending.observeBounded(0,65,65,2,true,true,null);
        assertEquals(D, result.boundedProgress().rawGrowthTarget());
        assertEquals(E, result.growth().currentRank());
        assertEquals(65, result.sequence());
    }
    @Test void boundedNoChangingPermissionOnTheSameSnapshot() throws IOException {
        var denied = reload(ordinary().adoptBounded(0,0,0).observeBounded(0,65,65,2,true,false,null));
        var result = denied.observeBounded(0,65,65,2,true,true,null);
        assertEquals(E, result.boundedProgress().rawGrowthTarget());
    }
    @Test void boundedNoChangingUnknownRankOnTheSameSnapshot() throws IOException {
        var denied = reload(ordinary().adoptBounded(0,0,0).observeBounded(0,65,65,0,true,true,null));
        var result = denied.observeBounded(0,65,65,2,true,true,null);
        assertEquals(E, result.boundedProgress().rawGrowthTarget());
    }

    @Test void boundedDeferredDenialSurvivesReassessmentAndDoesNotBlockANewWin() throws IOException {
        var first = reload(ordinary().adoptBounded(0, 0, 0).observeBounded(0, 65, 65, 2, true, false, null));
        assertEquals(64, first.sequence());
        assertEquals(64, first.raids());
        assertEquals(64, first.wins());
        var denied = reload(first.reassess(17)).observe(0, 65, 65, 2, true, true);
        assertEquals(65, denied.sequence());
        assertEquals(E, denied.boundedProgress().rawGrowthTarget());
        assertSame(denied, denied.observeBounded(0, 65, 65, 9, true, true, null));

        // Same natural fixture, later qualifying win at sequence 218. No injected sequence or bands.
        var next = reload(denied.observeBounded(0, 218, 218, 2, true, true, null));
        assertEquals(129, next.sequence());
        assertSame(next, next.observeBounded(0, 130, 130, 9, true, true, null));
        next = reload(next.observeBounded(0, 218, 218, 2, true, true, null));
        assertEquals(193, next.sequence());
        var unlocked = reload(next.observeBounded(0, 218, 218, 2, true, true, null));
        assertEquals(D, unlocked.boundedProgress().rawGrowthTarget());
        assertEquals(E, unlocked.growth().currentRank());
        assertEquals(218, unlocked.sequence());
        var earned = reload(unlocked.observeBounded(20, 218, 218, 2, true, false, null));
        assertEquals(D, earned.growth().currentRank());
        assertEquals("E", earned.nativeRegisteredRank());
        assertEquals(238, earned.sequence());
        assertSame(earned, earned.observeBounded(20, 218, 218, 2, true, true, null));
    }

    @Test void boundedDeferredRankCannotGrowAsTheHunterEarnsAnAuthorizedBand() throws IOException {
        var pending = reload(ordinary().adoptBounded(0, 0, 0).observeBounded(0, 65, 65, 2, true, true, null));
        var opened = pending.observeBounded(0, 65, 65, 2, true, true, null);
        var earned = reload(opened.observeBounded(0, 218, 218, 1, true, true, null));
        assertEquals(D, earned.growth().currentRank());
        assertEquals(129, earned.sequence());
        earned = reload(earned.observeBounded(0, 218, 218, 2, true, true, null));
        var blocked = reload(earned.observeBounded(0, 218, 218, 2, true, true, null));
        assertEquals(218, blocked.sequence());
        assertEquals(D, blocked.boundedProgress().rawGrowthTarget());
        assertEquals(D, blocked.growth().currentRank());
        assertEquals(E, blocked.growth().registeredRank());
        assertEquals(0, blocked.growth().trainingProgress());
    }

    @Test void boundedNewerSnapshotCannotBeTruncatedOrReuseMixedEvidence() throws IOException {
        var first = reload(ordinary().adoptBounded(0, 0, 0).observeBounded(0, 66, 65, 2, true, true, null));
        assertSame(first, first.observeBounded(0, 65, 65, 2, true, true, null));
        var mixed = reload(first.observeBounded(0, 66, 65, 2, true, true, null));
        assertEquals(E, mixed.boundedProgress().rawGrowthTarget());
        assertEquals(66, mixed.sequence());
        assertEquals(65, mixed.wins());
    }

    @Test void boundedDeferredEvidenceDoesNotSurviveDiscardOrPayAMonarch() throws IOException {
        var pending = reload(ordinary().adoptBounded(0, 0, 0).observeBounded(0, 65, 65, 2, true, true, null));
        var paused = reload(pending.observeBounded(0, 65, 65, 2, false, true, null));
        assertEquals(65, paused.sequence());
        assertEquals(0, paused.boundedProgress().deferredRaid());
        assertSame(paused, paused.observeBounded(0, 65, 65, 2, true, true, null));
        var bound = reload(pending.observeBounded(0, 65, 65, 2, true, true, "shadow"));
        assertEquals(E, bound.boundedProgress().rawGrowthTarget());
        assertEquals(0, bound.boundedProgress().deferredRaid());
        assertEquals(0, bound.boundedProgress().monarch().progress());
        var unverified = reload(bound.observeBounded(0, 66, 66, 2, true, true, null));
        assertEquals(0, unverified.boundedProgress().monarch().progress());
        assertSame(unverified, unverified.observeBounded(0, 66, 66, 2, true, true, "shadow"));
        var earned = unverified.observeBounded(0, 67, 67, 2, true, true, "shadow");
        assertEquals(24, earned.boundedProgress().monarch().progress());
    }

    @Test void boundedEvidenceIsOptionalForOldProfilesAndStrictWhenPresent() throws IOException {
        var old = reload(ordinary().adoptBounded(0, 0, 0));
        var oldTag = NativeGrowthCodec.write(old);
        assertEquals(2, oldTag.getInt("schema"));
        assertFalse(oldTag.getCompound("bounded_progression").contains("deferred_raid"));
        assertEquals(1, NativeGrowthCodec.write(ordinary()).getInt("schema"));
        var pending = reload(old.observeBounded(0, Long.MAX_VALUE, Long.MAX_VALUE, 0, true, true, null));
        assertEquals(64, pending.sequence());
        assertEquals(Long.MAX_VALUE, pending.boundedProgress().deferredRaid());
        var tag = NativeGrowthCodec.write(pending);
        var evidence = tag.getCompound("bounded_progression");
        evidence.remove("deferred_gate_rank");
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
        evidence.putInt("deferred_gate_rank", 10);
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
        evidence.putInt("deferred_gate_rank", 0);
        evidence.putLong("deferred_raid", 64);
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
        evidence.remove("deferred_raid");
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
        var paused = reload(pending.observeBounded(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE, 2, false, true, null));
        assertEquals(Long.MAX_VALUE, paused.sequence());
        assertEquals(0, paused.boundedProgress().deferredRaid());
    }
}
