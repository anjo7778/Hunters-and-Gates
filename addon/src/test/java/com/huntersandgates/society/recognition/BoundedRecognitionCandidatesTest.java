package com.huntersandgates.society.recognition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class BoundedRecognitionCandidatesTest {
    private static UUID id(long value) { return new UUID(0, value); }

    private static List<UUID> ids(int first, int last) {
        return IntStream.rangeClosed(first, last).mapToObj(BoundedRecognitionCandidatesTest::id).toList();
    }

    private static List<UUID> page(List<UUID> traversal, UUID previous, int capacity) {
        var selector = new BoundedRecognitionCandidates<UUID>(previous, capacity);
        for (UUID candidate : traversal) selector.offer(candidate, candidate);
        return selector.candidates().stream().map(BoundedRecognitionCandidates.Candidate::id).toList();
    }

    @Test void repeatedPagesCoverAStaticCrowdBeforeAnyRepeatAndContinueThroughWrap() {
        for (int capacity : List.of(1, 16)) {
            for (int population : List.of(1, 7, 16, 17, 47)) {
                List<UUID> ordered = ids(1, population);
                var traversal = new ArrayList<>(ordered);
                Collections.reverse(traversal);
                UUID previous = null;
                int visited = 0;
                while (visited < population * 3) {
                    List<UUID> selected = page(traversal, previous, capacity);
                    assertEquals(Math.min(capacity, population), selected.size());
                    for (UUID candidate : selected) {
                        assertEquals(ordered.get(visited % population), candidate,
                                "Every stationary candidate must be reached before the circular order repeats");
                        visited++;
                    }
                    previous = selected.getLast();
                }
            }
        }
    }

    @Test void traversalOrderDoesNotChangeTheSelectedPageOrWrapOrder() {
        var traversal = new ArrayList<>(ids(1, 37));
        List<UUID> afterSeventeen = ids(18, 33);
        var afterThirtyOne = new ArrayList<>(ids(32, 37));
        afterThirtyOne.addAll(ids(1, 10));
        for (int seed = 0; seed < 20; seed++) {
            Collections.shuffle(traversal, new Random(seed));
            assertEquals(ids(1, 16), page(traversal, null, 16));
            assertEquals(afterSeventeen, page(traversal, id(17), 16));
            assertEquals(afterThirtyOne, page(traversal, id(31), 16));
            assertEquals(ids(1, 16), page(traversal, id(100), 16));
        }
    }

    @Test void deletedCursorAndNewCandidatesNeedNoRestart() {
        var traversal = new ArrayList<>(IntStream.rangeClosed(1, 40).mapToObj(i -> id(i * 10L)).toList());
        List<UUID> first = page(traversal, null, 16);
        UUID previous = first.getLast();
        assertEquals(id(160), previous);
        traversal.remove(previous);
        traversal.addAll(List.of(id(5), id(165), id(175)));
        Collections.shuffle(traversal, new Random(23));
        var expected = new ArrayList<>(List.of(id(165), id(170), id(175)));
        IntStream.rangeClosed(18, 30).mapToObj(i -> id(i * 10L)).forEach(expected::add);
        assertEquals(expected, page(traversal, previous, 16));
        assertEquals(List.of(id(5)), page(traversal, id(400), 1));
    }

    @Test void advancingToTheLastAttemptedCandidateDoesNotSkipAnUnattemptedTail() {
        List<UUID> traversal = ids(1, 37);
        List<UUID> first = page(traversal, null, 16);
        UUID successfulThirdAttempt = first.get(2);
        assertEquals(ids(4, 19), page(traversal, successfulThirdAttempt, 16));
    }

    @Test void duplicateIdsConsumeOneSlotAndPreserveTheFirstRetainedReference() {
        var selector = new BoundedRecognitionCandidates<Object>(id(20), 16);
        Object first = new Object(), duplicate = new Object();
        selector.offer(id(21), first);
        selector.offer(new UUID(0, 21), duplicate);
        for (int i = 37; i >= 1; i--) {
            selector.offer(id(i), new Object());
            selector.offer(new UUID(0, i), new Object());
        }
        assertEquals(16, selector.size());
        assertEquals(ids(21, 36), selector.candidates().stream().map(BoundedRecognitionCandidates.Candidate::id).toList());
        assertSame(first, selector.candidates().getFirst().value());
    }

    @Test void largeStreamRetainsOnlyTheConfiguredNumberOfCandidates() {
        for (int capacity : List.of(1, 16)) {
            var selector = new BoundedRecognitionCandidates<UUID>(null, capacity);
            for (int i = 100_000; i >= 1; i--) {
                UUID candidate = id(i);
                selector.offer(candidate, candidate);
                assertTrue(selector.size() <= capacity);
            }
            assertEquals(ids(1, capacity), selector.candidates().stream().map(BoundedRecognitionCandidates.Candidate::id).toList());
        }
    }

    @Test void uuidNaturalOrderHandlesSignedExtremesWithoutArithmeticOverflow() {
        UUID smallest = new UUID(Long.MIN_VALUE, Long.MIN_VALUE);
        UUID cursor = new UUID(Long.MIN_VALUE, Long.MAX_VALUE);
        UUID middleLow = new UUID(0, Long.MIN_VALUE);
        UUID middleHigh = new UUID(0, Long.MAX_VALUE);
        UUID largestLow = new UUID(Long.MAX_VALUE, Long.MIN_VALUE);
        UUID largest = new UUID(Long.MAX_VALUE, Long.MAX_VALUE);
        List<UUID> traversal = List.of(largest, middleHigh, cursor, smallest, largestLow, middleLow);
        assertEquals(List.of(middleLow, middleHigh, largestLow, largest, smallest, cursor), page(traversal, cursor, 16));
        assertEquals(List.of(smallest), page(traversal, largest, 1));
    }

    @Test void emptyInputAndImmutableSnapshotsDoNotCreateOrRetainUnexpectedCandidates() {
        var selector = new BoundedRecognitionCandidates<UUID>(id(7), 1);
        assertEquals(0, selector.size());
        assertTrue(selector.candidates().isEmpty());
        selector.offer(id(20), id(20));
        List<BoundedRecognitionCandidates.Candidate<UUID>> snapshot = selector.candidates();
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        selector.offer(id(10), id(10));
        assertEquals(id(20), snapshot.getFirst().id());
        assertEquals(id(10), selector.candidates().getFirst().id());
    }

    @Test void invalidCapacityOrNullCandidateIsRejectedWithoutChangingThePage() {
        for (int capacity : List.of(Integer.MIN_VALUE, -1, 0, 17, Integer.MAX_VALUE))
            assertThrows(IllegalArgumentException.class, () -> new BoundedRecognitionCandidates<UUID>(null, capacity));
        var selector = new BoundedRecognitionCandidates<UUID>(null, 16);
        selector.offer(id(1), id(1));
        assertThrows(NullPointerException.class, () -> selector.offer(null, id(2)));
        assertThrows(NullPointerException.class, () -> selector.offer(id(2), null));
        assertEquals(List.of(new BoundedRecognitionCandidates.Candidate<>(id(1), id(1))), selector.candidates());
    }
}
