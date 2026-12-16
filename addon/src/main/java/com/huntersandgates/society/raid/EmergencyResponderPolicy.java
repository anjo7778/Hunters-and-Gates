package com.huntersandgates.society.raid;

import com.huntersandgates.transport.service.TransportState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** Prefer reviewed, ready responders without inventing candidates or excluding unknown native contracts. */
public final class EmergencyResponderPolicy {
    public static final int MAX_CANDIDATES = 512;
    public enum Readiness { UNKNOWN, READY, HIGH_RISK, UNAVAILABLE, BLOCKED }
    public record Candidate(UUID guild, Readiness readiness) {
        public Candidate { Objects.requireNonNull(guild); Objects.requireNonNull(readiness); }
    }
    private EmergencyResponderPolicy() {}

    /** A missing answer from the native deployment and incident owners cannot establish availability. */
    public enum Reservation { FREE, HELD, UNKNOWN }

    /** The proposal must be an independent snapshot of exactly one full team. */
    static boolean exactRoster(Collection<UUID> current, List<UUID> proposed, Function<UUID, Reservation> reservations) {
        if (current == null || proposed == null || proposed == current || reservations == null
                || proposed.isEmpty() || proposed.size() > 50 || current.size() != proposed.size()) return false;
        var remaining = new HashSet<>(current);
        if (remaining.size() != current.size()) return false;
        for (var id : proposed) if (id == null || !remaining.remove(id)) return false;
        for (var id : proposed) if (reservations.apply(id) != Reservation.FREE) return false;
        return true;
    }

    static Set<UUID> travelling(TransportState transport) {
        var occupied = new HashSet<UUID>();
        for (var trip : transport.trips()) {
            if (!trip.terminal() && trip.actor().kind() == TransportState.ActorKind.HUNTER)
                occupied.add(trip.actor().id());
        }
        return Set.copyOf(occupied);
    }

    /**
     * Input is the native chooser's already-lawful candidate list. Preserve order,
     * unknowns, and the original fallback when no reviewed ready responder exists.
     * BLOCKED is a confirmed capacity conflict, never a fallback. A tactical rest
     * recommendation alone remains a preference when no other responder is ready.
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
            if (candidate.readiness() == Readiness.BLOCKED) continue;
            if (!ready || candidate.readiness() == Readiness.READY || candidate.readiness() == Readiness.UNKNOWN)
                result.add(candidate.guild());
        }
        return List.copyOf(result);
    }
}
