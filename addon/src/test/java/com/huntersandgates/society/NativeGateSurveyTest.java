package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeGateSurveyTest {
    static UUID id(long value) { return new UUID(0x175abL, value); }
    static NativeGrowthState legacy() {
        return NativeGrowthState.enroll(id(1), NpcGrowthProfile.HumanRank.E, 100, 200, 50, 0, 0, 0, 0);
    }
    static NativeGrowthState adopted() { return legacy().enableEvolution(1, 0, 100, 0, 0, 0); }
    static NativeGateSurveyReceipt receipt(long gate, long cycle, int before, long revision) {
        return new NativeGateSurveyReceipt(id(1), id(2), id(gate), cycle, cycle - 1,
                before, (int) Math.min(Integer.MAX_VALUE, (long) before + 1), cycle * 1000, revision, 0, 3);
    }

    @Test void aSurveyDoesNotMigrateAnUnadoptedActor() {
        var original = legacy();
        assertSame(original, original.surveyedGate(receipt(10, 1, 0, 1), true));
        assertNull(original.evolution());
    }

    @Test void firstCurrentAssessmentUsesTheSameExactXpAndNativeEfficiency() {
        var old = adopted(); var next = old.surveyedGate(receipt(10, 1, 0, 1), true);
        assertEquals(old.evolution().progress().award(4, 1050), next.evolution().progress());
        assertEquals(BigInteger.valueOf(4), next.evolution().progress().xp());
        assertEquals(200, next.evolution().progress().fractionalXp());
        assertEquals(old.hunterId(), next.hunterId()); assertEquals(old.growth(), next.growth());
        assertEquals(old.trainingSessions(), next.trainingSessions()); assertEquals(old.raids(), next.raids());
        assertEquals(old.wins(), next.wins()); assertEquals(old.sequence(), next.sequence());
    }

    @Test void repeatedGateWorkConsumesNewCyclesWithoutAnotherReward() {
        var first = adopted().surveyedGate(receipt(10, 1, 0, 1), true);
        var repeat = first.surveyedGate(receipt(10, 2, 1, 1), true);
        assertEquals(first.evolution().progress(), repeat.evolution().progress());
        assertEquals(2, repeat.evolution().scouting().latest().cycle());
        assertEquals(List.of(id(10)), repeat.evolution().scouting().gates());
    }

    @Test void alternatingGatesCannotReplayAnOlderAssessment() {
        var first = adopted().surveyedGate(receipt(10, 1, 0, 1), true);
        var second = first.surveyedGate(receipt(11, 2, 1, 1), true);
        var repeat = second.surveyedGate(receipt(10, 3, 2, 1), true);
        assertEquals(second.evolution().progress(), repeat.evolution().progress());
        assertEquals(List.of(id(10), id(11)), repeat.evolution().scouting().gates());
    }

    @Test void pausedObservationsCannotBeBankedAcrossReenabling() {
        var old = adopted(); var paused = old.surveyedGate(receipt(10, 1, 0, 2), false);
        assertEquals(old.evolution().progress(), paused.evolution().progress());
        var repeated = paused.surveyedGate(receipt(10, 2, 1, 3), true);
        assertEquals(old.evolution().progress(), repeated.evolution().progress());
        var fresh = repeated.surveyedGate(receipt(11, 3, 2, 3), true);
        assertEquals(old.evolution().progress().award(4, 1050), fresh.evolution().progress());
    }

    @Test void staleCyclePriorWorkAndDuplicateCapabilityAreTerminal() {
        var proof = receipt(10, 5, 4, 3); var state = adopted().surveyedGate(proof, true);
        assertSame(state, state.surveyedGate(proof, true));
        assertSame(state, state.surveyedGate(receipt(11, 4, 4, 3), true));
        var staleWork = new NativeGateSurveyReceipt(id(1), id(2), id(11), 6, 4, 5, 6, 6000, 3, 0, 3);
        assertSame(state, state.surveyedGate(staleWork, true));
    }

    @Test void regressedNativeTickCounterOrPolicyCannotReplaceTheSource() {
        var state = adopted().surveyedGate(receipt(10, 5, 4, 3), true);
        for (var source : List.of(
                new NativeGateSurveyReceipt(id(1), id(2), id(11), 6, 5, 5, 6, 4999, 3, 0, 3),
                new NativeGateSurveyReceipt(id(1), id(2), id(11), 6, 5, 4, 5, 6000, 3, 0, 3),
                new NativeGateSurveyReceipt(id(1), id(2), id(11), 6, 5, 5, 6, 6000, 2, 0, 3)))
            assertSame(state, state.surveyedGate(source, true));
    }

    @Test void saturatedNativeWorkCountStillUsesTheAdvancingOriginalCycle() {
        var first = adopted().surveyedGate(receipt(10, 1, Integer.MAX_VALUE, 1), true);
        var second = first.surveyedGate(receipt(11, 2, Integer.MAX_VALUE, 1), true);
        assertEquals(first.evolution().progress().award(4, 1050), second.evolution().progress());
        assertEquals(Integer.MAX_VALUE, second.evolution().scouting().latest().workDaysAfter());
        assertEquals(2, second.evolution().scouting().latest().cycle());
    }

    @Test void retainedIdentityCapacityNeverEvictsOrBlocksOtherEarnedGrowth() {
        var state = adopted();
        for (int i = 1; i <= NativeGateSurveys.CAPACITY; i++) state = state.surveyedGate(receipt(100 + i, i, i - 1, 1), false);
        assertTrue(state.evolution().scouting().full()); var full = state;
        assertSame(full, full.surveyedGate(receipt(900, 257, 256, 1), true));
        var repeat = full.surveyedGate(receipt(101, 257, 256, 1), true);
        assertEquals(full.evolution().progress(), repeat.evolution().progress());
        assertEquals(full.evolution().scouting().gates(), repeat.evolution().scouting().gates());
        var trained = repeat.awardEvolution(28, 1, 0, 0, true);
        assertEquals(repeat.evolution().progress().award(28, 1050), trained.evolution().progress());
        assertEquals(repeat.evolution().scouting(), trained.evolution().scouting());
    }

    @Test void assessedThreatDoesNotMultiplyTheSurveyReward() {
        var source = receipt(10, 1, 0, 1);
        var low = new NativeGateSurveyReceipt(id(1), id(2), id(10), 1, 0, 0, 1, 1000, 1, 0, 1);
        var high = new NativeGateSurveyReceipt(id(1), id(2), id(10), 1, 0, 0, 1, 1000, 1, 0, 9);
        assertEquals(adopted().surveyedGate(low, true).evolution().progress(), adopted().surveyedGate(high, true).evolution().progress());
        assertNotEquals(low.event(), high.event()); assertNotEquals(source.event(), low.event());
    }

    @Test void foreignIdentityCannotBorrowTheOriginalGrowthOwner() {
        var foreign = new NativeGateSurveyReceipt(id(99), id(2), id(10), 1, 0, 0, 1, 1000, 1, 0, 3);
        assertThrows(IllegalArgumentException.class, () -> adopted().surveyedGate(foreign, true));
        assertThrows(IllegalArgumentException.class, () -> new NativeGateSurveys(id(1), List.of(id(10)), foreign));
    }

    @Test void retainedIdentitiesAreImmutableAndCannotExceedActualWork() {
        var source = receipt(10, 1, 0, 1); var state = NativeGateSurveys.first(source);
        assertThrows(UnsupportedOperationException.class, () -> state.gates().clear());
        assertThrows(IllegalArgumentException.class, () -> new NativeGateSurveys(id(1), List.of(id(10), id(10)), source));
        assertThrows(IllegalArgumentException.class, () -> new NativeGateSurveys(id(1), List.of(id(10), id(11)), source));
        assertThrows(IllegalArgumentException.class, () -> new NativeGateSurveys(id(1), List.of(id(11)), source));
    }
}
