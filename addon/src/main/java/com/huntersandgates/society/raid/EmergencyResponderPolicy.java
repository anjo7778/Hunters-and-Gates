package com.huntersandgates.society.raid;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Prefer reviewed, ready responders without inventing candidates or excluding unknown native contracts. */
public final class EmergencyResponderPolicy {
    public static final int MAX_CANDIDATES = 512;
    public enum Readiness { UNKNOWN, READY, HIGH_RISK, UNAVAILABLE }
    public record Candidate(UUID guild, Readiness readiness) {
        public Candidate { Objects.requireNonNull(guild); Objects.requireNonNull(readiness); }
    }
    private EmergencyResponderPolicy() {}

    /**
     * Input is the native chooser's already-lawful candidate list. Preserve order,
     * unknowns, and the original fallback when no reviewed ready responder exists.
     * Do not treat an emergency as an ordinary optional expedition.
     */
    public static List<UUID> prefer(List<Candidate> lawful) {
        Objects.requireNonNull(lawful);
        if (lawful.size() > MAX_CANDIDATES) throw new IllegalArgumentException("Emergency candidate limit exceeded");
        var ids = new HashSet<UUID>();
        boolean ready = false;
        for (var candidate : lawful) {
            if (candidate == null || !ids.add(candidate.guild())) throw new IllegalArgumentException("Duplicate emergency candidate");
            ready |= candidate.readiness() == Readiness.READY;
        }
        var result = new ArrayList<UUID>();
        for (var candidate : lawful) {
            if (!ready || candidate.readiness() == Readiness.READY || candidate.readiness() == Readiness.UNKNOWN)
                result.add(candidate.guild());
        }
        return List.copyOf(result);
    }
}
