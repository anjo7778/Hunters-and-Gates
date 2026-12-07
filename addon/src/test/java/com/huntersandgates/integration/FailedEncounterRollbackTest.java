package com.huntersandgates.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class FailedEncounterRollbackTest {
    private static final UUID BODY = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID INSTANCE = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final String ENCOUNTER = "r9:lair_adds:lair_adds_wave";

    // Deliberately equal objects prove that entity/level/encounter equality
    // cannot substitute for the exact native object identity.
    private static final class EqualObject {
        @Override public boolean equals(Object value) { return value instanceof EqualObject; }
        @Override public int hashCode() { return 1; }
    }

    private static final class Facts {
        final Object originalBody = new EqualObject(), originalLevel = new EqualObject(), originalEncounter = new EqualObject();
        Object body = originalBody, loaded = originalBody, level = originalLevel, encounter = originalEncounter;
        UUID bodyId = BODY;
        String instanceId = INSTANCE.toString(), encounterKey = ENCOUNTER;
        int markers = 1;
        boolean serverThread = true, alive = true, removed, dimension = true, tagged = true, pending = true;
        boolean ability, instanceCompleted, activated = true, completed, tracked;
        FailedEncounterRollback.Origin origin() {
            return new FailedEncounterRollback.Origin(originalBody, BODY, originalLevel, originalEncounter,
                    INSTANCE, ENCOUNTER);
        }
        FailedEncounterRollback.Observation read() {
            return new FailedEncounterRollback.Observation(body, bodyId, loaded, level, encounter,
                    instanceId, encounterKey, markers, serverThread, alive, removed, dimension, tagged, pending,
                    ability, instanceCompleted, activated, completed, tracked);
        }
        boolean permits() { return FailedEncounterRollback.permits(originalBody, true); }
        void invoke(Runnable original) { FailedEncounterRollback.invoke(origin(), this::read, original); }
    }

    @Test void onlyTheOriginalConsumerIntervalPermitsItsExactObject() {
        Facts f = new Facts();
        AtomicInteger calls = new AtomicInteger();
        assertFalse(f.permits());
        f.invoke(() -> { calls.incrementAndGet(); assertTrue(f.permits()); });
        assertEquals(1, calls.get());
        assertFalse(f.permits());
    }

    @Test void wrongObjectOrRemovalReasonCannotReadOrUseTheWitness() {
        Facts f = new Facts();
        AtomicInteger reads = new AtomicInteger();
        FailedEncounterRollback.invoke(f.origin(), () -> { reads.incrementAndGet(); return f.read(); }, () -> {
            assertEquals(f.originalBody, new EqualObject());
            assertFalse(FailedEncounterRollback.permits(new EqualObject(), true));
            assertFalse(FailedEncounterRollback.permits(f.originalBody, false));
            assertFalse(FailedEncounterRollback.permits(null, true));
            assertEquals(0, reads.get());
            assertTrue(f.permits());
            assertEquals(1, reads.get());
        });
    }

    @Test void missingCopiedOrChangedNativeIdentityPreservesTheOriginalConsumer() {
        List<Consumer<Facts>> invalid = List.of(
                f -> f.body = new EqualObject(), f -> f.loaded = new EqualObject(),
                f -> f.loaded = null, f -> f.level = new EqualObject(), f -> f.encounter = new EqualObject(),
                f -> f.encounter = null, f -> f.bodyId = UUID.randomUUID(), f -> f.bodyId = null,
                f -> f.dimension = false);
        for (int i = 0; i < invalid.size(); i++) {
            Facts f = new Facts(); invalid.get(i).accept(f);
            AtomicInteger calls = new AtomicInteger();
            f.invoke(() -> { calls.incrementAndGet(); assertFalse(f.permits()); });
            assertEquals(1, calls.get(), "Original native consumer lost for identity exclusion " + i);
            assertFalse(f.permits());
        }
    }

    @Test void absentForeignOrAmbiguousRuntimeMetadataCannotAuthorizeRollback() {
        List<Consumer<Facts>> invalid = List.of(
                f -> f.tagged = false, f -> f.pending = false, f -> f.ability = true,
                f -> f.instanceId = "", f -> f.instanceId = UUID.randomUUID().toString(),
                f -> f.instanceId = null, f -> f.encounterKey = "another:encounter",
                f -> f.encounterKey = null, f -> f.markers = 0, f -> f.markers = 2);
        for (int i = 0; i < invalid.size(); i++) {
            Facts f = new Facts(); invalid.get(i).accept(f);
            AtomicInteger calls = new AtomicInteger();
            f.invoke(() -> { calls.incrementAndGet(); assertFalse(f.permits()); });
            assertEquals(1, calls.get(), "Original native consumer lost for metadata exclusion " + i);
        }
    }

    @Test void committedTrackedCompletedOrUnavailableBodiesRemainExcluded() {
        List<Consumer<Facts>> invalid = List.of(
                f -> f.pending = false, f -> f.tracked = true, f -> f.instanceCompleted = true,
                f -> f.activated = false, f -> f.completed = true, f -> f.alive = false,
                f -> f.removed = true, f -> f.serverThread = false);
        for (Consumer<Facts> change : invalid) {
            Facts f = new Facts(); change.accept(f);
            f.invoke(() -> assertFalse(f.permits()));
        }
    }

    @Test void factsAreRecheckedWhenRemovalRunsRatherThanCachedAtEntry() {
        Facts f = new Facts();
        f.invoke(() -> {
            assertTrue(f.permits());
            f.pending = false; assertFalse(f.permits());
            f.pending = true; f.tracked = true; assertFalse(f.permits());
            f.tracked = false; f.ability = true; assertFalse(f.permits());
        });
    }

    @Test void nestedOriginalConsumersHaveSeparateExactObjectsAndRestoreTheOuterScope() {
        Facts outer = new Facts(), inner = new Facts();
        outer.invoke(() -> {
            assertTrue(outer.permits());
            inner.invoke(() -> { assertTrue(inner.permits()); assertFalse(outer.permits()); });
            assertTrue(outer.permits()); assertFalse(inner.permits());
        });
        assertFalse(outer.permits()); assertFalse(inner.permits());
    }

    @Test void ineligibleNestedConsumerCannotBorrowTheOuterPermit() {
        Facts outer = new Facts(), inner = new Facts(); inner.pending = false;
        AtomicInteger calls = new AtomicInteger();
        outer.invoke(() -> {
            inner.invoke(() -> {
                calls.incrementAndGet(); assertFalse(inner.permits()); assertFalse(outer.permits());
            });
            assertTrue(outer.permits());
        });
        assertEquals(1, calls.get());
    }

    @Test void nativeConsumerExceptionsPropagateOnceAndClearTheirWitness() {
        Facts f = new Facts(); RuntimeException failure = new RuntimeException("native consumer");
        AtomicInteger calls = new AtomicInteger();
        assertSame(failure, assertThrows(RuntimeException.class, () -> f.invoke(() -> {
            calls.incrementAndGet(); assertTrue(f.permits()); throw failure;
        })));
        assertEquals(1, calls.get()); assertFalse(f.permits());
    }

    @Test void nestedExceptionRestoresThePreviousWitnessWithoutLeakingTheFailedOne() {
        Facts outer = new Facts(), inner = new Facts(); Error failure = new AssertionError("native removal");
        outer.invoke(() -> {
            assertSame(failure, assertThrows(Error.class, () -> inner.invoke(() -> {
                assertFalse(outer.permits()); assertTrue(inner.permits()); throw failure;
            })));
            assertTrue(outer.permits()); assertFalse(inner.permits());
        });
        assertFalse(outer.permits()); assertFalse(inner.permits());
    }

    @Test void observationFailureAlsoClearsTheConsumerScope() {
        Facts f = new Facts(); RuntimeException failure = new RuntimeException("original observation");
        AtomicInteger calls = new AtomicInteger();
        assertSame(failure, assertThrows(RuntimeException.class, () ->
                FailedEncounterRollback.invoke(f.origin(), () -> { throw failure; }, () -> {
                    calls.incrementAndGet(); f.permits();
                })));
        assertEquals(1, calls.get()); assertFalse(f.permits());
    }

    @Test void witnessDoesNotCrossThreads() throws InterruptedException {
        Facts f = new Facts(); AtomicBoolean observed = new AtomicBoolean(true);
        f.invoke(() -> {
            Thread other = new Thread(() -> observed.set(f.permits()));
            other.start();
            try { other.join(5_000); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new AssertionError(error); }
            assertFalse(other.isAlive()); assertFalse(observed.get()); assertTrue(f.permits());
        });
        assertFalse(f.permits());
    }

    @Test void incompleteOriginsOrMissingObservationStillCallTheNativeConsumer() {
        Facts f = new Facts(); AtomicInteger calls = new AtomicInteger();
        FailedEncounterRollback.invoke(null, f::read, () -> { calls.incrementAndGet(); assertFalse(f.permits()); });
        FailedEncounterRollback.invoke(f.origin(), () -> null,
                () -> { calls.incrementAndGet(); assertFalse(f.permits()); });
        FailedEncounterRollback.invoke(f.origin(), null,
                () -> { calls.incrementAndGet(); assertFalse(f.permits()); });
        assertEquals(3, calls.get()); assertFalse(f.permits());
    }
}
