package com.huntersandgates.evolution.time;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/**
 * Durable cursor and prepared owner images for one already admitted interval.
 * The cursor advances only after every original owner verifies its durable
 * after-image. Planning does not expose a future calendar or award anything.
 */
public record OfflineCalendarBatch(OfflineCalendarJournal journal, List<String> requiredOwners, long revision,
        long committedNativeTicks, Disposition disposition, String reason, Intent intent,
        Map<String, String> committedOwnerDigests) {
    public static final int MAX_OWNERS = 16;
    public static final int MAX_WORK_PER_UPDATE = 32;
    public enum Disposition { RUNNING, PAUSED, BLOCKED, CANCELLED, COMPLETED }

    /** Legacy initial/prepared records remain readable; committed legacy cursors require proof before continuation. */
    public OfflineCalendarBatch(OfflineCalendarJournal journal, List<String> requiredOwners, long revision,
            long committedNativeTicks, Disposition disposition, String reason, Intent intent) {
        this(journal, requiredOwners, revision, committedNativeTicks, disposition, reason, intent, Map.of());
    }

    public record OwnerImage(String owner, CompoundTag before, CompoundTag after,
            boolean ready, boolean installed) {
        public OwnerImage {
            if (owner == null || !owner.matches("[a-z][a-z0-9_]{0,47}"))
                throw new IllegalArgumentException("Invalid offline owner identity");
            before = Objects.requireNonNull(before).copy();
            after = Objects.requireNonNull(after).copy();
            if (installed && !ready) throw new IllegalArgumentException("Unprepared offline owner");
        }
        @Override public CompoundTag before() { return before.copy(); }
        @Override public CompoundTag after() { return after.copy(); }
    }

    public record Intent(long fromTicks, long throughTicks, boolean applying, List<OwnerImage> owners) {
        public Intent {
            owners = List.copyOf(owners);
            if (fromTicks < 0 || throughTicks <= fromTicks || owners.isEmpty() || owners.size() > MAX_OWNERS
                    || !owners.stream().map(OwnerImage::owner).toList().equals(
                            owners.stream().map(OwnerImage::owner).distinct().sorted().toList()))
                throw new IllegalArgumentException("Invalid offline batch range or owner order");
            boolean gap = false;
            for (var owner : owners) {
                if (applying && !owner.ready() || !applying && owner.installed())
                    throw new IllegalArgumentException("Invalid offline installation phase");
                if (!owner.installed()) gap = true;
                else if (gap) throw new IllegalArgumentException("Offline owner acknowledgements are out of order");
            }
        }
        public UUID id(UUID operation) {
            return UUID.nameUUIDFromBytes(("huntersgates:offline-batch:v1:" + operation + ":" + fromTicks + ":" + throughTicks)
                    .getBytes(StandardCharsets.UTF_8));
        }
    }

    public OfflineCalendarBatch {
        Objects.requireNonNull(journal); Objects.requireNonNull(disposition); Objects.requireNonNull(reason);
        requiredOwners = List.copyOf(requiredOwners);
        committedOwnerDigests = Map.copyOf(committedOwnerDigests);
        if (requiredOwners.isEmpty() || requiredOwners.size() > MAX_OWNERS
                || requiredOwners.stream().anyMatch(id -> !id.matches("[a-z][a-z0-9_]{0,47}"))
                || !requiredOwners.equals(requiredOwners.stream().distinct().sorted().toList()))
            throw new IllegalArgumentException("Invalid required offline owner set");
        if (!committedOwnerDigests.isEmpty() && (committedNativeTicks == 0
                || !requiredOwners.equals(committedOwnerDigests.keySet().stream().sorted().toList())
                || committedOwnerDigests.values().stream().anyMatch(value -> !value.matches("[a-f0-9]{64}"))))
            throw new IllegalArgumentException("Invalid committed offline owner fingerprints");
        if (!journal.pending() || revision < 0 || committedNativeTicks < 0
                || committedNativeTicks > journal.proposal().admittedNativeTicks() || reason.length() > 256)
            throw new IllegalArgumentException("Invalid offline work cursor");
        if (intent != null && (intent.fromTicks() != committedNativeTicks
                || intent.throughTicks() > journal.proposal().admittedNativeTicks()
                || !requiredOwners.equals(intent.owners().stream().map(OwnerImage::owner).toList())))
            throw new IllegalArgumentException("Offline intent does not follow its committed cursor");
        if (disposition == Disposition.COMPLETED
                ? intent != null || committedNativeTicks != journal.proposal().admittedNativeTicks()
                : committedNativeTicks == journal.proposal().admittedNativeTicks())
            throw new IllegalArgumentException("Offline completion and cursor disagree");
        if (disposition == Disposition.CANCELLED && intent != null
                || disposition == Disposition.PAUSED && intent != null && intent.applying()
                || (disposition == Disposition.PAUSED || disposition == Disposition.BLOCKED) && reason.isBlank())
            throw new IllegalArgumentException("Invalid offline interruption receipt");
    }

    public static OfflineCalendarBatch start(OfflineCalendarJournal admitted, List<String> owners) {
        return new OfflineCalendarBatch(admitted, owners, 0, 0, Disposition.RUNNING, "", null);
    }
    public UUID operationId() { return journal.departure().operationId(); }
    public CalendarPosition committedPosition() {
        return journal.departure().position().advance(committedNativeTicks, journal.departure().settings());
    }
    public long remainingNativeTicks() { return journal.proposal().admittedNativeTicks() - committedNativeTicks; }

    OfflineCalendarBatch next(long cursor, Disposition status, String notice, Intent pending) {
        return next(cursor, status, notice, pending, committedOwnerDigests);
    }

    OfflineCalendarBatch next(long cursor, Disposition status, String notice, Intent pending, Map<String, String> digests) {
        return new OfflineCalendarBatch(journal, requiredOwners, Math.addExact(revision, 1), cursor, status, notice, pending, digests);
    }

    public OfflineCalendarBatch pause() {
        if (disposition == Disposition.COMPLETED || disposition == Disposition.CANCELLED) return this;
        if (intent != null && intent.applying())
            throw new IllegalStateException("Reconcile the prepared owner transaction before pausing");
        return next(committedNativeTicks, Disposition.PAUSED, "Paused by owner", intent);
    }

    public OfflineCalendarBatch resume() {
        if (disposition == Disposition.RUNNING) return this;
        if (disposition != Disposition.PAUSED && disposition != Disposition.BLOCKED)
            throw new IllegalStateException("This offline receipt cannot be resumed");
        return next(committedNativeTicks, Disposition.RUNNING, "", intent);
    }

    /** Discard only uncommitted planning. A partly installed transaction must be reconciled first. */
    public OfflineCalendarBatch cancel() {
        if (disposition == Disposition.COMPLETED || disposition == Disposition.CANCELLED) return this;
        if (intent != null && intent.applying())
            throw new IllegalStateException("Reconcile the prepared owner transaction before cancelling");
        return next(committedNativeTicks, Disposition.CANCELLED, "Cancelled after the last committed batch", null);
    }
}
