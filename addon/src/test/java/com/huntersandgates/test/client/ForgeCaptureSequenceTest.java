package com.huntersandgates.test.client;

import static com.huntersandgates.test.client.ForgeCaptureSequence.CaptureResult.*;
import static com.huntersandgates.test.client.ForgeCaptureSequence.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ForgeCaptureSequenceTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);
    private static final class Payload implements AutoCloseable {
        int closes;
        final boolean fail;
        Payload() { this(false); }
        Payload(boolean fail) { this.fail = fail; }
        @Override public void close() {
            closes++;
            if (fail) throw new IllegalStateException("test payload close");
        }
    }

    @Test void missedImpactRetiresAAndOnlyCompleteBBecomesAvailable() {
        try (var sequence = new ForgeCaptureSequence<Payload>()) {
            var abandoned = new Payload();
            sequence.observe(A, 1, 10);
            assertEquals(STAGED, sequence.capture(RAISED, A, 1, 10, abandoned));
            assertEquals(IMPACT, sequence.expectedPhase());
            assertTrue(sequence.completed().isEmpty());
            assertTrue(sequence.observe(A, 5, 12));
            assertEquals(1, abandoned.closes);
            assertEquals(RAISED, sequence.expectedPhase());
            assertNull(sequence.strike());
            assertTrue(sequence.retiredStrikes().contains(A));
            assertFalse(sequence.observe(A, 1, 13));
            assertNull(sequence.strike(), "A retired strike cannot restart from an older age");

            var raised = new Payload(); var impact = new Payload(); var recovery = new Payload();
            sequence.observe(B, 0, 14);
            assertEquals(STAGED, sequence.capture(RAISED, B, 0, 14, raised));
            sequence.observe(B, 4, 18);
            assertEquals(STAGED, sequence.capture(IMPACT, B, 4, 18, impact));
            assertTrue(sequence.completed().isEmpty());
            sequence.observe(B, 9, 23);
            assertEquals(COMPLETE, sequence.capture(RECOVERY, B, 9, 23, recovery));
            var complete = sequence.completed();
            assertEquals(List.of(RAISED, IMPACT, RECOVERY), complete.stream().map(ForgeCaptureSequence.Capture::phase).toList());
            assertTrue(complete.stream().allMatch(value -> value.strike().equals(B)));
            assertEquals(List.of(14L, 18L, 23L), complete.stream().map(ForgeCaptureSequence.Capture::worldFrame).toList());
            assertEquals(List.of(raised, impact, recovery), complete.stream().map(ForgeCaptureSequence.Capture::payload).toList());
            assertThrows(UnsupportedOperationException.class, () -> complete.clear());
            assertNull(sequence.expectedPhase());
            assertEquals(0, raised.closes + impact.closes + recovery.closes);
            assertFalse(sequence.observe(new UUID(0, 3), 0, 24));
            assertEquals(complete, sequence.completed(), "Completion remains staged until caller publication and close");
            sequence.close(); sequence.close();
            assertEquals(1, raised.closes); assertEquals(1, impact.closes); assertEquals(1, recovery.closes);
            assertEquals(1, abandoned.closes);
        }
    }

    @Test void noDrawAndEarlyAgeDoNotExpirePartialCandidateButLaterStrikeDoes() {
        try (var sequence = new ForgeCaptureSequence<Payload>()) {
            var raised = new Payload();
            sequence.observe(A, 2, 1);
            assertEquals(STAGED, sequence.capture(RAISED, A, 2, 1, raised));
            assertFalse(sequence.observe(null, Integer.MAX_VALUE, Long.MAX_VALUE));
            assertFalse(sequence.observe(A, 3, 2));
            assertEquals(A, sequence.strike()); assertEquals(IMPACT, sequence.expectedPhase());
            assertEquals(0, raised.closes);
            assertTrue(sequence.observe(B, 0, 3));
            assertEquals(1, raised.closes); assertEquals(B, sequence.strike());
            assertEquals(RAISED, sequence.expectedPhase());
            assertFalse(sequence.observe(A, 4, 4));
            assertEquals(B, sequence.strike(), "An old retired draw cannot retire the new candidate");
        }
    }

    @Test void mixedIdentitiesOutOfOrderPhasesAndDuplicateFramesCannotEnterTheSet() {
        try (var sequence = new ForgeCaptureSequence<Payload>()) {
            var callerOwned = new Payload();
            sequence.observe(A, 0, 10);
            assertEquals(REJECTED, sequence.capture(IMPACT, A, 4, 10, callerOwned));
            assertEquals(REJECTED, sequence.capture(RAISED, B, 0, 10, callerOwned));
            assertEquals(REJECTED, sequence.capture(RAISED, A, 0, 11, callerOwned));
            assertEquals(0, callerOwned.closes, "Rejected fresh payload remains caller-owned");
            var raised = new Payload();
            assertEquals(STAGED, sequence.capture(RAISED, A, 0, 10, raised));
            assertEquals(REJECTED, sequence.capture(IMPACT, A, 4, 10, callerOwned));
            sequence.observe(A, 4, 12);
            assertEquals(REJECTED, sequence.capture(RECOVERY, A, 7, 12, callerOwned));
            assertEquals(REJECTED, sequence.capture(IMPACT, B, 4, 12, callerOwned));
            assertEquals(REJECTED, sequence.capture(IMPACT, A, 4, 9, callerOwned));
            assertEquals(1, sequence.stagedCount()); assertTrue(sequence.completed().isEmpty());
            assertTrue(sequence.rejections().stream().anyMatch(row -> row.reason().equals("nonincreasing_frame")));
            assertEquals(STAGED, sequence.capture(IMPACT, A, 4, 12, new Payload()));
            sequence.observe(A, 7, 15);
            assertEquals(COMPLETE, sequence.capture(RECOVERY, A, 7, 15, new Payload()));
            assertEquals(REJECTED, sequence.capture(RECOVERY, A, 8, 16, callerOwned));
            assertEquals(3, sequence.stagedCount());
            callerOwned.close(); assertEquals(1, callerOwned.closes);
        }
    }

    @Test void exactPhaseWindowsCannotAdmitAgeThreeFiveSixOrTen() {
        assertTrue(RAISED.accepts(0)); assertTrue(RAISED.accepts(2));
        assertFalse(RAISED.accepts(-1)); assertFalse(RAISED.accepts(3));
        assertTrue(IMPACT.accepts(4)); assertFalse(IMPACT.accepts(3)); assertFalse(IMPACT.accepts(5));
        assertTrue(RECOVERY.accepts(7)); assertTrue(RECOVERY.accepts(9));
        assertFalse(RECOVERY.accepts(6)); assertFalse(RECOVERY.accepts(10));
        try (var sequence = new ForgeCaptureSequence<Payload>()) {
            var first = new Payload(); var second = new Payload();
            sequence.observe(A, 0, 1); sequence.capture(RAISED, A, 0, 1, first);
            sequence.observe(A, 4, 2); sequence.capture(IMPACT, A, 4, 2, second);
            assertFalse(sequence.observe(A, 6, 3));
            assertEquals(RECOVERY, sequence.expectedPhase());
            assertTrue(sequence.observe(A, 10, 4));
            assertTrue(sequence.completed().isEmpty());
            assertEquals(1, first.closes); assertEquals(1, second.closes);
        }
    }

    @Test void aLaterRetiredDrawCannotAuthorizeACaptureFromAnEarlierWorldFrame() {
        try (var sequence = new ForgeCaptureSequence<Payload>()) {
            sequence.observe(A, 0, 1); sequence.capture(RAISED, A, 0, 1, new Payload());
            sequence.observe(A, 5, 2);
            sequence.observe(B, 0, 3); sequence.capture(RAISED, B, 0, 3, new Payload());
            assertFalse(sequence.observe(A, 4, 8));
            assertFalse(sequence.observe(B, 4, 5));
            var rejected = new Payload();
            assertEquals(REJECTED, sequence.capture(IMPACT, B, 4, 5, rejected));
            rejected.close();
            assertEquals(B, sequence.strike()); assertEquals(1, sequence.stagedCount());
            sequence.observe(B, 4, 9);
            assertEquals(STAGED, sequence.capture(IMPACT, B, 4, 9, new Payload()));
        }
    }

    @Test void actualObservedStrikeAndRejectionStorageStayBoundedWithoutReopeningOldIds() {
        try (var sequence = new ForgeCaptureSequence<Payload>()) {
            var released = new ArrayList<Payload>();
            long frame = 1;
            for (int i = 1; i <= ForgeCaptureSequence.MAX_STRIKES; i++) {
                UUID id = new UUID(0, i); var payload = new Payload(); released.add(payload);
                sequence.observe(id, 0, frame);
                assertEquals(STAGED, sequence.capture(RAISED, id, 0, frame++, payload));
                sequence.observe(id, 5, frame++);
                assertEquals(0, sequence.stagedCount());
            }
            for (int i = 31; i < 300; i++) sequence.observe(new UUID(0, i), 0, frame++);
            sequence.observe(A, 0, frame);
            assertEquals(30, sequence.retiredStrikes().size());
            assertEquals(30, sequence.rejections().size());
            assertTrue(sequence.rejectionCount() > sequence.rejections().size());
            assertNull(sequence.strike()); assertTrue(sequence.completed().isEmpty());
            assertTrue(released.stream().allMatch(payload -> payload.closes == 1));
        }
    }

    @Test void partialTimeoutCleanupAttemptsEveryOwnedPayloadOnceEvenIfOneCloseFails() {
        var sequence = new ForgeCaptureSequence<Payload>();
        var first = new Payload(true); var second = new Payload();
        sequence.observe(A, 0, 1); sequence.capture(RAISED, A, 0, 1, first);
        sequence.observe(A, 4, 2); sequence.capture(IMPACT, A, 4, 2, second);
        assertThrows(IllegalStateException.class, sequence::close);
        assertDoesNotThrow(sequence::close);
        assertEquals(1, first.closes); assertEquals(1, second.closes);
        assertEquals(0, sequence.stagedCount()); assertTrue(sequence.completed().isEmpty());
        assertNull(sequence.expectedPhase());
    }
}
