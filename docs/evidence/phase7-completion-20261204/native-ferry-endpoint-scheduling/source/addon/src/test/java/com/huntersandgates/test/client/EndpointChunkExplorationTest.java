package com.huntersandgates.test.client;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class EndpointChunkExplorationTest {
    private static final class Request implements AutoCloseable {
        final int lane, key;
        boolean ready;
        int closes;
        Exception closeFailure;
        Request(int lane, int key) { this.lane = lane; this.key = key; }
        @Override public void close() throws Exception {
            closes++;
            if (closeFailure != null) throw closeFailure;
        }
    }

    private static final class NativeAdapter implements EndpointChunkExploration.Adapter<Integer, Request> {
        final List<Request> requests = new ArrayList<>();
        final List<Integer> validated = new ArrayList<>();
        final RuntimeException failure = new IllegalStateException("native test failure");
        Integer startFailure, readyFailure, validationFailure;
        Consumer<Request> beforeReturn = request -> {};
        @Override public Request request(int lane, Integer key) {
            if (key.equals(startFailure)) throw failure;
            assertTrue(requests.stream().noneMatch(request -> request.lane == lane && request.closes == 0));
            assertTrue(requests.stream().filter(request -> request.closes == 0).count() < 2);
            var request = new Request(lane, key); requests.add(request);
            beforeReturn.accept(request);
            return request;
        }
        @Override public boolean ready(Request request) {
            if (Integer.valueOf(request.key).equals(readyFailure)) throw failure;
            return request.ready;
        }
        @Override public void validate(Integer key, Request request) {
            assertEquals(key.intValue(), request.key);
            assertTrue(request.ready, "Validation cannot manufacture native completion");
            if (key.equals(validationFailure)) throw failure;
            validated.add(key);
        }
        Request live(int lane) {
            return requests.stream().filter(request -> request.lane == lane && request.closes == 0).findFirst().orElseThrow();
        }
    }

    private static List<Integer> keys(int start, int count) {
        return IntStream.range(start, start + count).boxed().toList();
    }

    @Test void slowOriginCannotHoldBackItsEightDestinationChunksAndAllTwentyFourAreRequired() {
        var adapter = new NativeAdapter();
        try (var queue = new EndpointChunkExploration<>(List.of(keys(0, 16), keys(100, 8)), 1024, adapter)) {
            assertEquals(24, queue.total());
            assertFalse(queue.poll());
            var slow = adapter.live(0);
            assertEquals(List.of(0, 100), queue.pending().stream().map(EndpointChunkExploration.Pending::key).toList());
            for (int key = 100; key < 108; key++) {
                var fast = adapter.live(1); assertEquals(key, fast.key); fast.ready = true;
                assertFalse(queue.poll(), "A completed destination cannot substitute for the unfinished origin");
                assertSame(slow, adapter.live(0)); assertEquals(0, slow.closes);
            }
            assertEquals(keys(100, 8), adapter.validated);
            assertEquals(8, queue.completed()); assertEquals(9, queue.started());
            assertEquals(List.of(15, 0), queue.queuedCounts());
            assertFalse(queue.poll());
            for (int key = 0; key < 16; key++) {
                var next = adapter.live(0); assertEquals(key, next.key); next.ready = true;
                assertEquals(key == 15, queue.poll());
            }
            assertEquals(24, queue.started()); assertEquals(24, queue.completed());
            assertEquals(2, queue.peakInFlight());
            assertEquals(List.of(0, 0), queue.queuedCounts()); assertTrue(queue.pending().isEmpty());
            assertEquals(keys(0, 16), adapter.requests.stream().filter(request -> request.lane == 0).map(request -> request.key).toList());
            assertEquals(keys(100, 8), adapter.requests.stream().filter(request -> request.lane == 1).map(request -> request.key).toList());
            assertTrue(adapter.requests.stream().allMatch(request -> request.closes == 1));
            assertTrue(queue.poll(), "Repeated completion must not create more requests");
        }
        assertTrue(adapter.requests.stream().allMatch(request -> request.closes == 1));
    }

    @Test void immutableFootprintsDeduplicateTheStableUnionWithoutChangingPerEndpointOrder() {
        var first = new ArrayList<>(List.of(1, 2, 2, 3));
        var second = new ArrayList<>(List.of(3, 4, 1, 5, 5));
        var adapter = new NativeAdapter();
        try (var queue = new EndpointChunkExploration<>(List.of(first, second), 5, adapter)) {
            first.clear(); second.clear();
            assertEquals(5, queue.total()); assertEquals(List.of(3, 2), queue.queuedCounts());
            assertThrows(UnsupportedOperationException.class, () -> queue.queuedCounts().clear());
            assertFalse(queue.poll());
            assertThrows(UnsupportedOperationException.class, () -> queue.pending().clear());
            for (int round = 0; round < 3; round++) {
                for (var pending : queue.pending()) pending.request().ready = true;
                assertEquals(round == 2, queue.poll());
            }
            assertEquals(List.of(1, 4, 2, 5, 3), adapter.requests.stream().map(request -> request.key).toList());
            assertEquals(5, queue.completed()); assertEquals(5, queue.started());
        }
    }

    @Test void budgetAndTwoEndpointShapeAreCheckedBeforeAnyNativeRequest() {
        var adapter = new NativeAdapter();
        assertThrows(IllegalArgumentException.class, () -> new EndpointChunkExploration<>(List.of(keys(0, 16), keys(100, 8)), 23, adapter));
        assertThrows(IllegalArgumentException.class, () -> new EndpointChunkExploration<>(List.of(List.of(1)), 10, adapter));
        assertThrows(IllegalArgumentException.class, () -> new EndpointChunkExploration<>(List.of(List.of(1), List.of(2), List.of(3)), 10, adapter));
        assertThrows(IllegalArgumentException.class, () -> new EndpointChunkExploration<>(List.of(List.of(1), List.of(2)), -1, adapter));
        assertTrue(adapter.requests.isEmpty());
        try (var empty = new EndpointChunkExploration<Integer, Request>(List.of(List.of(), List.of()), 0, adapter)) {
            assertTrue(empty.poll()); assertEquals(0, empty.total()); assertEquals(0, empty.peakInFlight());
        }
    }

    @Test void startReadinessAndExactCompletionFailuresCloseEveryAlreadyOwnedRequest() {
        for (String phase : List.of("start", "ready", "validate")) {
            var adapter = new NativeAdapter();
            var queue = new EndpointChunkExploration<>(List.of(List.of(1, 2), List.of(3, 4)), 4, adapter);
            if (phase.equals("start")) {
                adapter.startFailure = 3;
            } else {
                assertFalse(queue.poll());
                if (phase.equals("ready")) adapter.readyFailure = 1;
                else { adapter.validationFailure = 1; adapter.live(0).ready = true; }
            }
            assertSame(adapter.failure, assertThrows(IllegalStateException.class, queue::poll));
            assertTrue(queue.pending().isEmpty()); assertEquals(List.of(0, 0), queue.queuedCounts());
            assertEquals(0, queue.completed());
            assertTrue(adapter.requests.stream().allMatch(request -> request.closes == 1));
            assertDoesNotThrow(queue::close);
            assertThrows(IllegalStateException.class, queue::poll);
            assertTrue(adapter.requests.stream().allMatch(request -> request.closes == 1));
        }
    }

    @Test void aCloseFailureAfterValidationStillReleasesTheOtherLaneAndCannotReportSuccess() {
        var adapter = new NativeAdapter();
        var queue = new EndpointChunkExploration<>(List.of(List.of(1), List.of(2)), 2, adapter);
        assertFalse(queue.poll());
        var first = adapter.live(0); var second = adapter.live(1);
        first.ready = true; second.ready = true;
        first.closeFailure = new IOException("native ticket release failure");
        var failure = assertThrows(IllegalStateException.class, queue::poll);
        assertSame(first.closeFailure, failure.getCause());
        assertEquals(1, queue.completed(), "Only the validated request is counted before cleanup failed");
        assertEquals(1, first.closes); assertEquals(1, second.closes);
        assertTrue(queue.pending().isEmpty()); assertDoesNotThrow(queue::close);
        assertThrows(IllegalStateException.class, queue::poll);
    }

    @Test void abandonmentBeforeAdmissionAndFromAnotherThreadDoesNotRunNativeWorkOrPass() throws Exception {
        var unused = new NativeAdapter();
        var early = new EndpointChunkExploration<>(List.of(List.of(1), List.of(2)), 2, unused);
        early.requestAbandon(); assertFalse(early.poll()); assertFalse(early.poll());
        assertTrue(unused.requests.isEmpty()); assertEquals(0, early.completed());
        var adapter = new NativeAdapter();
        var queue = new EndpointChunkExploration<>(List.of(List.of(1), List.of(2)), 2, adapter);
        assertFalse(queue.poll());
        var signal = new Thread(queue::requestAbandon); signal.start(); signal.join();
        assertTrue(adapter.requests.stream().allMatch(request -> request.closes == 0), "Signal alone must not call native cleanup from another thread");
        adapter.requests.forEach(request -> request.ready = true);
        assertFalse(queue.poll()); assertFalse(queue.poll());
        assertEquals(0, queue.completed()); assertTrue(queue.pending().isEmpty());
        assertTrue(adapter.requests.stream().allMatch(request -> request.closes == 1));
        assertDoesNotThrow(queue::close);
    }

    @Test void abandonmentDuringAStartClosesItsReturnedPayloadAndDoesNotAdmitThePeer() {
        var adapter = new NativeAdapter();
        var holder = new AtomicReference<EndpointChunkExploration<Integer, Request>>();
        var queue = new EndpointChunkExploration<>(List.of(List.of(1), List.of(2)), 2, adapter);
        holder.set(queue); adapter.beforeReturn = request -> holder.get().requestAbandon();
        assertFalse(queue.poll()); assertEquals(1, queue.started()); assertEquals(0, queue.completed());
        assertEquals(1, adapter.requests.size()); assertEquals(1, adapter.requests.getFirst().closes);
        assertTrue(queue.pending().isEmpty()); assertDoesNotThrow(queue::close);
        assertFalse(queue.poll());
    }

    @Test void cleanupAttemptsBothClosesOnceEvenWhenBothThrowAndKeepsTheOriginalFailure() {
        var adapter = new NativeAdapter();
        var queue = new EndpointChunkExploration<>(List.of(List.of(1), List.of(2)), 2, adapter);
        assertFalse(queue.poll());
        var first = adapter.live(0); var second = adapter.live(1);
        first.closeFailure = new IOException("first release"); second.closeFailure = new IOException("second release");
        adapter.readyFailure = 1;
        var failure = assertThrows(IllegalStateException.class, queue::poll);
        assertSame(adapter.failure, failure);
        assertEquals(1, failure.getSuppressed().length);
        var cleanup = failure.getSuppressed()[0];
        assertSame(first.closeFailure, cleanup.getCause());
        assertArrayEquals(new Throwable[]{second.closeFailure}, first.closeFailure.getSuppressed());
        assertEquals(1, first.closes); assertEquals(1, second.closes);
        assertDoesNotThrow(queue::close); assertTrue(queue.pending().isEmpty());
    }

    @Test void twoLanesCannotAliasTheSameOwnedPayload() {
        var request = new Request(0, 1);
        var adapter = new EndpointChunkExploration.Adapter<Integer, Request>() {
            public Request request(int lane, Integer key) { return request; }
            public boolean ready(Request value) { return false; }
            public void validate(Integer key, Request value) { fail("Aliased requests cannot complete"); }
        };
        var queue = new EndpointChunkExploration<>(List.of(List.of(1), List.of(2)), 2, adapter);
        assertThrows(IllegalStateException.class, queue::poll);
        assertEquals(1, request.closes); assertDoesNotThrow(queue::close);
        assertTrue(queue.pending().isEmpty());
    }
}
