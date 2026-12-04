package com.huntersandgates.test.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/** Test-only scheduling of the exact unique union of two endpoint footprints.
 * Each endpoint owns at most one request, and a slow endpoint never prevents
 * observing or releasing its ready peer. This class does not wait, cancel a
 * future, request route chunks, or own a clock or acceptance deadline.
 *
 * All methods run on the owning thread except requestAbandon(), which only
 * publishes a volatile signal for the next owner-thread poll/cleanup. */
public final class EndpointChunkExploration<K, R extends AutoCloseable> implements AutoCloseable {
    public interface Adapter<K, R> {
        /** Return a fresh owned request. If starting throws before returning,
         * the adapter must release resources acquired by that failed start. */
        R request(int lane, K key);
        boolean ready(R request);
        /** Throw unless this exact native request completed the required key/status. */
        void validate(K key, R request);
    }

    public record Pending<K, R>(int lane, K key, R request) {}

    private final Adapter<K, R> adapter;
    private final List<ArrayDeque<K>> queues = new ArrayList<>(2);
    private final List<Pending<K, R>> slots = new ArrayList<>(2);
    private final int total;
    private int started, completed, peakInFlight;
    private volatile boolean abandonRequested;
    private boolean closed, polling;

    public EndpointChunkExploration(List<? extends List<K>> endpoints, int maxRequests, Adapter<K, R> adapter) {
        this.adapter = Objects.requireNonNull(adapter, "adapter");
        Objects.requireNonNull(endpoints, "endpoints");
        if (endpoints.size() != 2 || maxRequests < 0)
            throw new IllegalArgumentException("Exactly two endpoint queues and a nonnegative request budget are required");
        var unique = new LinkedHashSet<K>();
        for (var endpoint : endpoints) {
            var queue = new ArrayDeque<K>();
            for (K key : Objects.requireNonNull(endpoint, "endpoint")) {
                Objects.requireNonNull(key, "endpoint key");
                if (unique.add(key)) {
                    if (unique.size() > maxRequests)
                        throw new IllegalArgumentException("Unique endpoint footprint exceeds the request budget");
                    queue.add(key);
                }
            }
            queues.add(queue); slots.add(null);
        }
        total = unique.size();
    }

    public int total() { return total; }
    /** Number of start attempts, including a start that threw. */
    public int started() { return started; }
    public int completed() { return completed; }
    public int peakInFlight() { return peakInFlight; }
    public List<Integer> queuedCounts() { return List.of(queues.get(0).size(), queues.get(1).size()); }
    public List<Pending<K, R>> pending() {
        var result = new ArrayList<Pending<K, R>>(2);
        for (var slot : slots) if (slot != null) result.add(slot);
        return List.copyOf(result);
    }

    /** This signal never performs native work on the caller's thread. */
    public void requestAbandon() { abandonRequested = true; }

    /** Reap each ready lane independently, then admit at most one request per
     * free lane. A request returned during abandonment still becomes owned and
     * is closed. Abandonment returns false; failures propagate after cleanup. */
    public boolean poll() {
        if (stopForAbandonment()) return false;
        requireOpen();
        if (polling) throw new IllegalStateException("Endpoint exploration cannot poll recursively");
        polling = true;
        try {
            for (int lane = 0; lane < 2; lane++) {
                var slot = slots.get(lane);
                if (slot == null) continue;
                boolean ready = adapter.ready(slot.request());
                if (stopForAbandonment()) return false;
                requireOpen();
                if (!ready) continue;
                adapter.validate(slot.key(), slot.request());
                if (stopForAbandonment()) return false;
                requireOpen();
                // Detach before closing so exceptions cannot close a payload twice.
                slots.set(lane, null); completed++;
                closeOne(slot.request());
            }
            for (int lane = 0; lane < 2; lane++) {
                if (stopForAbandonment()) return false;
                requireOpen();
                if (slots.get(lane) != null || queues.get(lane).isEmpty()) continue;
                K key = queues.get(lane).remove();
                started++;
                R request = Objects.requireNonNull(adapter.request(lane, key), "native endpoint request");
                if (slots.stream().anyMatch(slot -> slot != null && slot.request() == request))
                    throw new IllegalStateException("Endpoint lanes cannot share an owned request object");
                slots.set(lane, new Pending<>(lane, key, request));
                peakInFlight = Math.max(peakInFlight, pending().size());
                if (stopForAbandonment()) return false;
                requireOpen();
            }
            if (stopForAbandonment()) return false;
            return completed == total;
        } catch (RuntimeException | Error failure) {
            try { close(); }
            catch (RuntimeException | Error cleanup) {
                if (cleanup != failure) failure.addSuppressed(cleanup);
            }
            throw failure;
        } finally {
            polling = false;
        }
    }

    private boolean stopForAbandonment() {
        if (!abandonRequested) return false;
        close();
        return true;
    }

    private void requireOpen() {
        if (closed) throw new IllegalStateException("Endpoint exploration is closed");
    }

    private static void closeOne(AutoCloseable request) {
        try { request.close(); }
        catch (Exception failure) { throw unchecked(failure); }
    }

    private static RuntimeException unchecked(Throwable failure) {
        if (failure instanceof Error error) throw error;
        if (failure instanceof RuntimeException runtime) return runtime;
        return new IllegalStateException("Cannot close owned endpoint request", failure);
    }

    /** Remove every ownership reference before attempting all closes. Each
     * accepted payload gets one close attempt, even if another close throws. */
    @Override public void close() {
        closed = true;
        var releasing = pending();
        for (int lane = 0; lane < 2; lane++) {
            slots.set(lane, null); queues.get(lane).clear();
        }
        Throwable failure = null;
        for (var slot : releasing) {
            try { slot.request().close(); }
            catch (Throwable cause) {
                if (failure == null) failure = cause;
                else if (failure != cause) failure.addSuppressed(cause);
            }
        }
        if (failure != null) throw unchecked(failure);
    }
}
