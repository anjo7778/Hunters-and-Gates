package com.huntersandgates.evolution.time;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Exact, reconstructable proof of the terminal durable batch and its interval accounting. */
public record OfflineCalendarResolution(OfflineCalendarBatch.Disposition disposition, long batchRevision,
        List<String> requiredOwners, long committedNativeTicks, long cancelledNativeTicks,
        long excludedNativeTicks, long excludedSubTickNanos, String reason, Map<String, String> committedOwnerDigests) {
    public OfflineCalendarResolution {
        Objects.requireNonNull(disposition); Objects.requireNonNull(reason);
        requiredOwners = List.copyOf(requiredOwners);
        committedOwnerDigests = Map.copyOf(committedOwnerDigests);
        if (disposition != OfflineCalendarBatch.Disposition.COMPLETED && disposition != OfflineCalendarBatch.Disposition.CANCELLED
                || batchRevision < 0 || committedNativeTicks < 0 || cancelledNativeTicks < 0
                || excludedNativeTicks < 0 || excludedSubTickNanos < 0 || excludedSubTickNanos >= 50_000_000L
                || reason.length() > 256 || requiredOwners.isEmpty() || requiredOwners.size() > OfflineCalendarBatch.MAX_OWNERS
                || requiredOwners.stream().anyMatch(id -> !id.matches("[a-z][a-z0-9_]{0,47}"))
                || !requiredOwners.equals(requiredOwners.stream().distinct().sorted().toList()))
            throw new IllegalArgumentException("Invalid offline terminal receipt");
        if ((disposition == OfflineCalendarBatch.Disposition.COMPLETED) != (cancelledNativeTicks == 0))
            throw new IllegalArgumentException("Offline terminal disposition does not match its cancelled tail");
        if (committedNativeTicks == 0 ? !committedOwnerDigests.isEmpty()
                : !requiredOwners.equals(committedOwnerDigests.keySet().stream().sorted().toList())
                    || committedOwnerDigests.values().stream().anyMatch(value -> !value.matches("[a-f0-9]{64}")))
            throw new IllegalArgumentException("Offline terminal receipt lacks its exact committed owner fingerprints");
    }

    public static OfflineCalendarResolution from(OfflineCalendarBatch terminal) {
        Objects.requireNonNull(terminal);
        if (terminal.intent() != null) throw new IllegalArgumentException("Unsettled offline intent cannot be consumed");
        var proposal = terminal.journal().proposal();
        var result = new OfflineCalendarResolution(terminal.disposition(), terminal.revision(), terminal.requiredOwners(),
                terminal.committedNativeTicks(), terminal.remainingNativeTicks(), proposal.excludedNativeTicks(),
                proposal.excludedSubTickNanos(), terminal.reason(), terminal.committedOwnerDigests());
        if (!result.batch(terminal.journal()).equals(terminal)) throw new IllegalArgumentException("Offline terminal proof differs");
        return result;
    }

    /** Reconstructs the whole terminal record; no approximate counters or hashes substitute for it. */
    public OfflineCalendarBatch batch(OfflineCalendarJournal admitted) {
        Objects.requireNonNull(admitted);
        if (!admitted.pending()) throw new IllegalArgumentException("Offline terminal proof requires its original admission");
        var proposal = admitted.proposal();
        if (Math.addExact(committedNativeTicks, cancelledNativeTicks) != proposal.admittedNativeTicks()
                || excludedNativeTicks != proposal.excludedNativeTicks() || excludedSubTickNanos != proposal.excludedSubTickNanos())
            throw new IllegalArgumentException("Offline terminal proof does not conserve the observed interval");
        return new OfflineCalendarBatch(admitted, requiredOwners, batchRevision, committedNativeTicks, disposition, reason, null, committedOwnerDigests);
    }
}
