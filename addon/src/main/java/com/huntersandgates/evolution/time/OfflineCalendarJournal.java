package com.huntersandgates.evolution.time;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Interval accounting and verified terminal consumption. A pending interval
 * blocks later admission until the actual durable batch completes or cancels.
 * Terminal accounting preserves the committed prefix and every excluded tail;
 * this record does not itself apply gameplay or credit an owner.
 */
public record OfflineCalendarJournal(long worldSeed, UUID journalId, long sequence,
        Instant priorSealedThrough, OfflineCalendarAdmission.Departure departure,
        Instant firstReturn, Status status, OfflineCalendarResolution resolution) {
    public enum Status { EMPTY, STOPPED, PENDING, EXCLUDED, REJECTED_CLOCK, REJECTED_RANGE, DISCARDED, APPLIED, CANCELLED }

    /** Existing audit and admission records retain their exact version-one shape. */
    public OfflineCalendarJournal(long worldSeed, UUID journalId, long sequence,
            Instant priorSealedThrough, OfflineCalendarAdmission.Departure departure,
            Instant firstReturn, Status status) {
        this(worldSeed, journalId, sequence, priorSealedThrough, departure, firstReturn, status, null);
    }

    public OfflineCalendarJournal {
        Objects.requireNonNull(journalId);
        Objects.requireNonNull(status);
        boolean resolved = status == Status.APPLIED || status == Status.CANCELLED;
        if (resolved != (resolution != null)) throw new IllegalArgumentException("Missing or unexpected offline resolution");
        if (status == Status.EMPTY) {
            if (sequence != 0 || priorSealedThrough != null || departure != null || firstReturn != null)
                throw new IllegalArgumentException("Inconsistent empty offline journal");
        } else {
            if (departure == null) throw new IllegalArgumentException("Missing offline departure");
            if (sequence < 1 || (sequence == 1) != (priorSealedThrough == null)
                    || !operationId(journalId, sequence).equals(departure.operationId())
                    || priorSealedThrough != null && departure.stoppedAt().isBefore(priorSealedThrough))
                throw new IllegalArgumentException("Invalid offline interval identity or overlapping departure");
            if (status == Status.STOPPED) {
                if (firstReturn != null) throw new IllegalArgumentException("Stopped interval already has a return");
            } else {
                if (firstReturn == null) throw new IllegalArgumentException("Missing offline first return");
                Status classified = classify(departure, firstReturn);
                if (status != classified && !((status == Status.DISCARDED || resolved) && classified == Status.PENDING))
                    throw new IllegalArgumentException("Offline return does not match recorded disposition");
                if (resolved) {
                    var admitted = new OfflineCalendarJournal(worldSeed, journalId, sequence, priorSealedThrough,
                            departure, firstReturn, Status.PENDING);
                    var terminal = resolution.batch(admitted);
                    if ((status == Status.APPLIED) != (terminal.disposition() == OfflineCalendarBatch.Disposition.COMPLETED))
                        throw new IllegalArgumentException("Offline resolution and journal disposition disagree");
                }
            }
        }
    }

    public static OfflineCalendarJournal empty(long seed, UUID journalId) {
        return new OfflineCalendarJournal(seed, journalId, 0, null, null, null, Status.EMPTY);
    }

    public boolean pending() { return status == Status.PENDING; }

    /** Includes excluded time. A rollback cannot move this watermark backward. */
    public Instant sealedThrough() {
        if (firstReturn == null) return priorSealedThrough;
        return firstReturn.isBefore(departure.stoppedAt()) ? departure.stoppedAt() : firstReturn;
    }

    /** The caller must supply a genuine stop, not a player logout or an invented activity. */
    public OfflineCalendarJournal begin(Instant stoppedAt, UUID epoch, long revision,
            CalendarPosition point, LivingTimeSettings settings, OfflineProgressionPolicy policy) {
        if (status == Status.STOPPED || pending())
            throw new IllegalStateException("Resolve the original interval before admitting another");
        Objects.requireNonNull(stoppedAt);
        Instant boundary = sealedThrough();
        if (boundary != null && stoppedAt.isBefore(boundary))
            throw new IllegalArgumentException("Offline departure overlaps a consumed interval");
        long nextSequence = Math.addExact(sequence, 1);
        var next = new OfflineCalendarAdmission.Departure(operationId(journalId, nextSequence),
                stoppedAt, epoch, revision, point, settings, policy);
        return new OfflineCalendarJournal(worldSeed, journalId, nextSequence, boundary, next, null, Status.STOPPED);
    }

    /** A repeated return observation resumes the first receipt, never its excluded tail. */
    public OfflineCalendarJournal observe(UUID operation, Instant observedAt) {
        requireOperation(operation);
        Objects.requireNonNull(observedAt);
        if (status != Status.STOPPED) return this;
        return new OfflineCalendarJournal(worldSeed, journalId, sequence, priorSealedThrough,
                departure, observedAt, classify(departure, observedAt));
    }

    /** Explicitly drop all admitted work; never report an abandonment as completed. */
    public OfflineCalendarJournal discard(UUID operation) {
        requireOperation(operation);
        if (status == Status.DISCARDED) return this;
        if (!pending()) throw new IllegalStateException("No admitted offline work to discard");
        return new OfflineCalendarJournal(worldSeed, journalId, sequence, priorSealedThrough,
                departure, firstReturn, Status.DISCARDED);
    }

    /**
     * Consume only the exact terminal batch. The persistence owner additionally
     * re-reads that batch from its durable path before committing this receipt.
     * Retrying a completed terminal seal is harmless; another proof is rejected.
     */
    public OfflineCalendarJournal resolve(OfflineCalendarBatch terminal) {
        Objects.requireNonNull(terminal);
        var proof = OfflineCalendarResolution.from(terminal);
        var admitted = resolution == null ? this : new OfflineCalendarJournal(worldSeed, journalId, sequence,
                priorSealedThrough, departure, firstReturn, Status.PENDING);
        if (!admitted.pending() || !terminal.journal().equals(admitted))
            throw new IllegalArgumentException("Offline terminal proof belongs to another admission");
        if (resolution != null) {
            if (!resolution.equals(proof)) throw new IllegalStateException("Offline terminal proof changed after consumption");
            return this;
        }
        var disposition = terminal.disposition() == OfflineCalendarBatch.Disposition.COMPLETED ? Status.APPLIED : Status.CANCELLED;
        return new OfflineCalendarJournal(worldSeed, journalId, sequence, priorSealedThrough,
                departure, firstReturn, disposition, proof);
    }

    /** Original accounting remains available after terminal consumption. */
    public OfflineCalendarAdmission.Proposal proposal() {
        if (status != Status.PENDING && status != Status.EXCLUDED && status != Status.DISCARDED
                && status != Status.APPLIED && status != Status.CANCELLED) return null;
        return OfflineCalendarAdmission.propose(departure, firstReturn);
    }

    private void requireOperation(UUID operation) {
        if (departure == null || !departure.operationId().equals(operation))
            throw new IllegalArgumentException("Stale or unknown offline operation");
    }

    private static UUID operationId(UUID journal, long sequence) {
        return UUID.nameUUIDFromBytes(("huntersgates:offline:v1:" + journal + ":" + sequence)
                .getBytes(StandardCharsets.UTF_8));
    }

    private static Status classify(OfflineCalendarAdmission.Departure departure, Instant observedAt) {
        if (observedAt.isBefore(departure.stoppedAt())) return Status.REJECTED_CLOCK;
        try {
            return OfflineCalendarAdmission.propose(departure, observedAt).hasAdmittedTime()
                    ? Status.PENDING : Status.EXCLUDED;
        } catch (IllegalArgumentException | ArithmeticException | IllegalStateException invalid) {
            return Status.REJECTED_RANGE;
        }
    }
}
