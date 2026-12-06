package com.huntersandgates.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class NativeWeaponRollEvidenceTest {
    private static final UUID ACTOR = new UUID(71, 0);
    // At tick0, skill "x" hashes to120, so this original tuple gives seed0.
    private static final UUID TARGET = new UUID(120, 93);
    private static final double SEED_ZERO_FIRST_DOUBLE = 0.730967787376657;

    private static NativeWeaponRollEvidence one(boolean returnedHit, double accuracy) {
        var evidence = new NativeWeaponRollEvidence();
        evidence.record(0, ACTOR, TARGET, "x", accuracy, returnedHit, 2);
        return evidence;
    }

    private static NativeWeaponRollEvidence.Assessment assess(NativeWeaponRollEvidence evidence) {
        return evidence.snapshot().assess(ACTOR, TARGET, 0, 2);
    }

    @Test void zeroAttemptsCannotQualifyAsLegitimateMisses() {
        var result = assess(new NativeWeaponRollEvidence());
        assertEquals(NativeWeaponRollEvidence.Verdict.NO_ATTEMPTS, result.verdict());
        assertFalse(result.valid());
        assertFalse(result.damageErrors(0).isEmpty());
    }

    @Test void completeOriginalFalseReturnsQualifyAsMissesWithoutDamage() {
        var evidence = one(false, 0.5);
        // A second original call may occur on the same tick. No independence
        // or probability claim is inferred from two equal false returns.
        evidence.record(0, ACTOR, TARGET, "x", 0.5, false, 2);
        var result = assess(evidence);
        assertEquals(NativeWeaponRollEvidence.Verdict.MISSES_ONLY, result.verdict());
        assertTrue(result.valid());
        assertEquals(2, evidence.snapshot().attempts());
        assertEquals(0, evidence.snapshot().hits());
        assertTrue(result.damageErrors(0).isEmpty());
        assertFalse(result.damageErrors(1).isEmpty());
    }

    @Test void originalTrueReturnRequiresSeparateAcceptedNativeDamage() {
        var result = assess(one(true, 0.8));
        assertEquals(NativeWeaponRollEvidence.Verdict.HIT_OBSERVED, result.verdict());
        assertTrue(result.valid());
        assertFalse(result.damageErrors(0).isEmpty());
        assertFalse(result.damageErrors(-1).isEmpty());
        assertTrue(result.damageErrors(1).isEmpty());
    }

    @Test void inconsistentReturnCannotBeReclassifiedAsAnOrdinaryMissOrHit() {
        for (var evidence : List.of(one(false, 0.8), one(true, 0.5))) {
            var result = assess(evidence);
            assertEquals(NativeWeaponRollEvidence.Verdict.INVALID, result.verdict());
            assertTrue(result.errors().contains("native_return_mismatch"));
            assertFalse(result.damageErrors(0).isEmpty());
            assertFalse(result.damageErrors(1).isEmpty());
        }
    }

    @Test void missingRowsAndContradictoryCountersFailClosed() {
        var row = one(false, 0.5).snapshot().rows().getFirst();
        for (var snapshot : List.of(
                new NativeWeaponRollEvidence.Snapshot(1, 0, 0, 0, List.of(), ""),
                new NativeWeaponRollEvidence.Snapshot(1, 1, 0, 0, List.of(row), ""),
                new NativeWeaponRollEvidence.Snapshot(-1, 0, 0, 0, List.of(), ""),
                new NativeWeaponRollEvidence.Snapshot(1, 0, 0, 1, List.of(row), ""))) {
            assertEquals(NativeWeaponRollEvidence.Verdict.INVALID,
                    snapshot.assess(ACTOR, TARGET, 0, 2).verdict());
        }
    }

    @Test void observerFaultPermanentlyInvalidatesEveryLaterSnapshot() {
        var evidence = one(false, 0.5);
        assertTrue(assess(evidence).valid());
        evidence.fault("original_callback_unavailable");
        assertFalse(assess(evidence).valid());
        evidence.record(0, ACTOR, TARGET, "x", 0.5, false, 2);
        assertFalse(assess(evidence).valid());
        assertEquals(1, evidence.snapshot().faults());
        assertEquals("original_callback_unavailable", evidence.snapshot().firstFault());
    }

    @Test void boundedRetentionNeverTurnsOmittedCallsIntoCompleteMissEvidence() {
        var evidence = new NativeWeaponRollEvidence();
        for (int i = 0; i <= NativeWeaponRollEvidence.MAX_ROWS; i++)
            evidence.record(0, ACTOR, TARGET, "x", 0.5, false, 2);
        var snapshot = evidence.snapshot();
        assertEquals(129, snapshot.attempts());
        assertEquals(128, snapshot.rows().size());
        assertEquals(1, snapshot.omitted());
        var result = snapshot.assess(ACTOR, TARGET, 0, 2);
        assertFalse(result.valid());
        assertTrue(result.errors().contains("omitted_rows"));
    }

    @Test void exactWindowAndOriginalNondecreasingOrderAreRequired() {
        var evidence = one(false, 0.5);
        evidence.record(1, ACTOR, TARGET, "x", 0.5, false, 2);
        var snapshot = evidence.snapshot();
        assertTrue(snapshot.assess(ACTOR, TARGET, 0, 2).valid());
        assertFalse(snapshot.assess(ACTOR, TARGET, 1, 2).valid());
        assertFalse(snapshot.assess(ACTOR, TARGET, 0, 1).valid());
        assertFalse(snapshot.assess(ACTOR, TARGET, -1, 2).valid());
        assertFalse(snapshot.assess(ACTOR, TARGET, 2, 2).valid());
        assertFalse(snapshot.assess(ACTOR, TARGET, 3, 2).valid());
        var reversed = new NativeWeaponRollEvidence();
        reversed.record(1, ACTOR, TARGET, "x", 0.5, false, 2);
        reversed.record(0, ACTOR, TARGET, "x", 0.5, false, 2);
        assertTrue(assess(reversed).errors().contains("row_order"));
    }

    @Test void evidenceCannotBeReusedForAnotherActorOrTarget() {
        var snapshot = one(false, 0.5).snapshot();
        assertFalse(snapshot.assess(new UUID(1, 2), TARGET, 0, 2).valid());
        assertFalse(snapshot.assess(ACTOR, new UUID(3, 4), 0, 2).valid());
        assertFalse(snapshot.assess(null, TARGET, 0, 2).valid());
        assertFalse(snapshot.assess(ACTOR, null, 0, 2).valid());
        var missingIdentity = new NativeWeaponRollEvidence();
        missingIdentity.record(0, null, TARGET, "x", 0.5, false, 2);
        assertFalse(assess(missingIdentity).valid());
    }

    @Test void nonfiniteOrOutOfDomainInputsAndUnavailableSkillsCannotQualify() {
        for (double accuracy : new double[]{Double.NaN, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, -0.1, 0, 1, 1.1})
            assertFalse(assess(one(false, accuracy)).valid());
        for (double distance : new double[]{Double.NaN, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, -0.1}) {
            var evidence = new NativeWeaponRollEvidence();
            evidence.record(0, ACTOR, TARGET, "x", 0.5, false, distance);
            assertFalse(assess(evidence).valid());
        }
        for (String skill : new String[]{null, "", " \t", "x".repeat(65), "é".repeat(33)}) {
            var evidence = new NativeWeaponRollEvidence();
            evidence.record(0, ACTOR, TARGET, skill, 0.5, false, 2);
            assertFalse(assess(evidence).valid());
        }
    }

    @Test void snapshotsAndAssessmentErrorsAreImmutableCopies() {
        var evidence = one(false, 0.5);
        var before = evidence.snapshot();
        assertThrows(UnsupportedOperationException.class, () -> before.rows().clear());
        evidence.record(1, ACTOR, TARGET, "x", 0.5, false, 2);
        assertEquals(1, before.attempts());
        assertEquals(1, before.rows().size());
        assertEquals(2, evidence.snapshot().rows().size());
        var sourceRows = new ArrayList<>(before.rows());
        var copy = new NativeWeaponRollEvidence.Snapshot(1, 0, 0, 0, sourceRows, "");
        sourceRows.clear();
        assertEquals(1, copy.rows().size());
        var invalid = before.assess(ACTOR, TARGET, 1, 2);
        assertThrows(UnsupportedOperationException.class, () -> invalid.errors().clear());
    }

    @Test void oracleUsesOriginalUuidHalvesInclusiveThresholdAndJavaLongWrapping() {
        // These fixed tuples all produce the known java.util.Random(0) first
        // draw. The exact threshold and its immediate predecessor distinguish
        // the native <= comparison without copying the oracle into this test.
        var actor = new UUID(55, 9);
        for (var tuple : List.of(
                new NativeWeaponRollEvidence.Row(7, actor, new UUID(168, 77), "x", 0, false, 0),
                new NativeWeaponRollEvidence.Row(Long.MAX_VALUE - 2, actor,
                        new UUID(Long.MAX_VALUE - 45, 77), "x", 0, false, 0),
                new NativeWeaponRollEvidence.Row(0, ACTOR, new UUID(955, 93), "λ", 0, false, 0))) {
            for (boolean hit : List.of(true, false)) {
                var evidence = new NativeWeaponRollEvidence();
                double accuracy = hit ? SEED_ZERO_FIRST_DOUBLE : Math.nextDown(SEED_ZERO_FIRST_DOUBLE);
                evidence.record(tuple.tick(), tuple.actor(), tuple.target(), tuple.skill(), accuracy, hit, 0);
                var result = evidence.snapshot().assess(tuple.actor(), tuple.target(), tuple.tick(), tuple.tick() + 1);
                assertTrue(result.valid(), result.errors().toString());
                assertEquals(hit ? NativeWeaponRollEvidence.Verdict.HIT_OBSERVED
                        : NativeWeaponRollEvidence.Verdict.MISSES_ONLY, result.verdict());
            }
        }
    }
}
