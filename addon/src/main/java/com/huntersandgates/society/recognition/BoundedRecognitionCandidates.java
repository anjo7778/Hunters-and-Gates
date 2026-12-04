package com.huntersandgates.society.recognition;

import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Selects one bounded page from a streamed spatial query, in circular UUID order.
 * The query must offer every spatial candidate; this bounds retained candidates,
 * not the number of entities visited by that query.
 */
public final class BoundedRecognitionCandidates<T> {
    public static final int MAX_CAPACITY = 16;

    public record Candidate<T>(UUID id, T value) {
        public Candidate {
            Objects.requireNonNull(id);
            Objects.requireNonNull(value);
        }
    }

    private final UUID previousAttempted;
    private final int capacity;
    private final NavigableMap<UUID, T> retained;

    /**
     * A null previous key starts at the smallest UUID. Otherwise UUIDs greater
     * than the key come first, followed by UUIDs less than or equal to it. The
     * previous key does not need to remain present in the spatial query.
     */
    public BoundedRecognitionCandidates(UUID previousAttempted, int capacity) {
        if (capacity < 1 || capacity > MAX_CAPACITY)
            throw new IllegalArgumentException("Candidate capacity must be between 1 and " + MAX_CAPACITY);
        this.previousAttempted = previousAttempted;
        this.capacity = capacity;
        retained = new TreeMap<>(this::compare);
    }

    /**
     * Keeps only the earliest distinct UUIDs in this page. Duplicate UUIDs use
     * the first retained reference and never consume another slot. Selection
     * and ordering of UUIDs are independent of the query's traversal order.
     */
    public void offer(UUID id, T value) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(value);
        if (retained.containsKey(id)) return;
        if (retained.size() == capacity) {
            if (compare(id, retained.lastKey()) >= 0) return;
            retained.pollLastEntry();
        }
        retained.put(id, value);
    }

    public int size() { return retained.size(); }

    /** Returns an immutable snapshot in attempt order. */
    public List<Candidate<T>> candidates() {
        return retained.entrySet().stream().map(entry -> new Candidate<>(entry.getKey(), entry.getValue())).toList();
    }

    private int compare(UUID first, UUID second) {
        if (previousAttempted != null) {
            boolean firstAfter = first.compareTo(previousAttempted) > 0;
            boolean secondAfter = second.compareTo(previousAttempted) > 0;
            if (firstAfter != secondAfter) return firstAfter ? -1 : 1;
        }
        return first.compareTo(second);
    }
}
