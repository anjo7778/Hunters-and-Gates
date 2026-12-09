package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeMonarchStateTest {
    private static final UUID OWNER = UUID.fromString("b31a9ef1-a762-4549-8415-82863f99540d");

    @Test void enrollmentAndRepeatedHistoryCannotCompleteANewCandidateTrial() {
        var state = NativeMonarchState.candidate(OWNER, "frost", 1000, 500, 400);
        assertEquals(0, state.trainingEarned()); assertEquals(0, state.winsEarned());
        assertSame(state, state.observe(1000, 500, 400));
        assertThrows(IllegalStateException.class, state::ascend);
        assertThrows(IllegalArgumentException.class, () -> state.observe(999, 500, 400));
        assertThrows(IllegalArgumentException.class, () -> state.observe(1001, 501, 502));
    }

    @Test void realIndependentActivityCompletesOnlyCandidacyUntilAClaimCommits() {
        var state = NativeMonarchState.candidate(OWNER, "judgment", 30, 20, 10);
        var partial = state.observe(42, 24, 14);
        assertEquals(NativeMonarchState.Stage.CANDIDATE, partial.stage());
        assertEquals(4, partial.raidsEarned());
        var complete = partial.observe(42, 26, 15);
        assertEquals(NativeMonarchState.Stage.TRIAL_COMPLETE, complete.stage());
        assertSame(complete, complete.observe(42, 26, 15));
        assertEquals(OWNER, complete.hunterId());
        assertEquals("judgment", complete.monarchId());
        assertEquals(NativeMonarchState.Stage.SOVEREIGN, complete.ascend().stage());
    }

    @Test void trainingOrRetrospectiveWinsAloneNeverSubstituteForRaids() {
        var state = NativeMonarchState.candidate(OWNER, "frost", 0, 100, 0);
        var delayed = state.observe(1000, 100, 50);
        assertEquals(0, delayed.winsEarned());
        assertEquals(0, delayed.raidsEarned());
        assertEquals(NativeMonarchState.Stage.CANDIDATE, delayed.stage());
        assertEquals(1, delayed.observe(1000, 101, 51).winsEarned());
    }

    @Test void largeNativeCountersRemainBoundedWithoutOverflowOrFreeSovereignty() {
        var state = NativeMonarchState.candidate(OWNER, "creation", 0, 0, 0)
                .observe(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE);
        assertEquals(12, state.trainingEarned()); assertEquals(6, state.raidsEarned()); assertEquals(5, state.winsEarned());
        assertEquals(NativeMonarchState.Stage.TRIAL_COMPLETE, state.stage());
        assertSame(state, state.observe(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE));
    }

    @Test void rarityIsStableAndExtremesAreExact() {
        for (int i = 0; i < 100; i++) {
            UUID actor = new UUID(1, i);
            assertFalse(NativeMonarchState.selected(42, actor, 0));
            assertTrue(NativeMonarchState.selected(42, actor, 1_000_000));
            assertEquals(NativeMonarchState.selected(42, actor, 1000), NativeMonarchState.selected(42, actor, 1000));
        }
        assertThrows(IllegalArgumentException.class, () -> NativeMonarchState.selected(42, OWNER, -1));
    }

    @Test void malformedOrUnearnedSovereignRecordsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> NativeMonarchState.candidate(new UUID(0, 0), "frost", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> NativeMonarchState.candidate(OWNER, "../frost", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState(OWNER, "frost", NativeMonarchState.Stage.SOVEREIGN,
                12, 6, 5, 0, 0, 0, 1));
    }

    @Test void pausedActivityIsConsumedWithoutReplayingItWhenProgressionResumes() {
        var candidate = NativeMonarchState.candidate(OWNER, "frost", 0, 0, 0).observe(2, 1, 1);
        var paused = candidate.checkpoint(500, 400, 300);
        assertEquals(candidate.trainingEarned(), paused.trainingEarned());
        assertEquals(candidate.winsEarned(), paused.winsEarned());
        assertSame(paused, paused.observe(500, 400, 300));
        var resumed = paused.observe(501, 401, 301);
        assertEquals(3, resumed.trainingEarned()); assertEquals(2, resumed.raidsEarned()); assertEquals(2, resumed.winsEarned());
        assertEquals(NativeMonarchState.Stage.CANDIDATE, resumed.stage());
    }

    @Test void earnedRetainersRemainBoundedAndDistinctAcrossCareerAndPausedHistory() {
        var state = NativeMonarchState.candidate(OWNER, "shadow", 0, 0, 0);
        var first = new NativeMonarchState.Retainer(new UUID(2, 1), "minecraft:husk", "Shadow Guard", NativeMonarchState.RetainerKind.GUARD, 10);
        state = state.withRetainer(first);
        assertSame(state, state.withRetainer(first));
        assertEquals(NativeMonarchState.Stage.CANDIDATE, state.stage());
        for (int i = 2; i <= NativeMonarchState.MAX_RETAINERS; i++)
            state = state.withRetainer(new NativeMonarchState.Retainer(new UUID(2, i), "minecraft:skeleton", "Shadow Archer " + i,
                    NativeMonarchState.RetainerKind.ARCHER, 10 + i));
        var full = state;
        assertSame(full, full.withRetainer(new NativeMonarchState.Retainer(new UUID(2, 99), "minecraft:husk", "Extra Guard",
                NativeMonarchState.RetainerKind.GUARD, 20)));
        var completed = full.observe(12, 6, 5).ascend().checkpoint(100, 50, 40);
        assertEquals(full.retainers(), completed.retainers());
        assertEquals(NativeMonarchState.Stage.SOVEREIGN, completed.stage());
        assertThrows(UnsupportedOperationException.class, () -> completed.retainers().clear());
    }

    @Test void waypointsAreBoundedImmutableOwnedLocationsAndNeverSupplyAscension() {
        var candidate = NativeMonarchState.candidate(OWNER, "void", 0, 0, 0);
        var first = new NativeMonarchState.Waypoint(0, "minecraft:overworld", 1.5, 64, -2.5, 42);
        assertThrows(IllegalStateException.class, () -> candidate.withWaypoints(List.of(first)));
        var sovereign = candidate.observe(12, 6, 5).ascend();
        var supplied = new ArrayList<>(List.of(first));
        var marked = sovereign.withWaypoints(supplied); supplied.clear();
        assertEquals(List.of(first), marked.waypoints());
        assertEquals(List.of(first), marked.checkpoint(20, 8, 6).waypoints());
        assertSame(marked, marked.withWaypoints(List.of(first)));
        assertThrows(IllegalArgumentException.class, () -> sovereign.withWaypoints(List.of(first, first)));
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState.Waypoint(4, "minecraft:overworld", 0, 64, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState.Waypoint(0, "minecraft:overworld", Double.NaN, 64, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState.Waypoint(0, "bad dimension", 0, 64, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState.Waypoint(0, "minecraft:overworld", 0, Double.POSITIVE_INFINITY, 0, 1));
    }

    @Test void foreignArmyAndRouteRecordsCannotBeAttachedToAnotherIdentity() {
        var guard = new NativeMonarchState.Retainer(new UUID(3, 1), "minecraft:husk", "Shadow Guard", NativeMonarchState.RetainerKind.GUARD, 1);
        var waypoint = new NativeMonarchState.Waypoint(0, "minecraft:overworld", 0, 64, 0, 1);
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState(OWNER, "frost", NativeMonarchState.Stage.CANDIDATE,
                0, 0, 0, 0, 0, 0, 0, List.of(guard), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState(OWNER, "iron_body", NativeMonarchState.Stage.SOVEREIGN,
                12, 6, 5, 12, 6, 5, 1, List.of(), List.of(waypoint)));
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState(OWNER, "shadow", NativeMonarchState.Stage.CANDIDATE,
                0, 0, 0, 0, 0, 0, 0, List.of(guard, guard), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new NativeMonarchState.Retainer(new UUID(3, 2), "minecraft:husk", "bad\nname",
                NativeMonarchState.RetainerKind.GUARD, 1));
        assertTrue(new NativeMonarchState(OWNER, "frost", NativeMonarchState.Stage.SOVEREIGN,
                12, 6, 5, 12, 6, 5, 1).retainers().isEmpty());
    }
}
