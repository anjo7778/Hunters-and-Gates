package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

/** Immutable admission/receipt rules only. Does not advance any game clock or award outcomes. */
public record OfflineIntervalJournal(UUID world, long accountedThroughMillis, Departure departure, Claim claim) {
    public static final long MILLIS_PER_TICK = 50;
    public static final int MAX_BATCH_TICKS = 1_200;

    public record Stamp(UUID epoch, long revision, long gameTime, LivingTimeSettings settings) {
        public Stamp {
            Objects.requireNonNull(epoch); Objects.requireNonNull(settings);
            if (revision < 0 || gameTime < 0) throw new IllegalArgumentException("Invalid clock stamp");
        }
    }
    public record Departure(UUID id, long closedAtMillis, Stamp clock, OfflineProgressionPolicy policy) {
        public Departure {
            Objects.requireNonNull(id); Objects.requireNonNull(clock); Objects.requireNonNull(policy);
            if (closedAtMillis < 0 || policy.mode() != OfflineProgressionPolicy.Mode.DISABLED && !clock.settings().enabled()
                    || policy.maximumCalendarDays() != null && Math.abs((long) policy.maximumCalendarDays().scale()) > 12)
                throw new IllegalArgumentException("Invalid departure or disabled calendar");
        }
    }
    public enum Status { PENDING, COMPLETED, CANCELLED }
    public record Claim(Departure source, long openedAtMillis, long admittedTicks, long committedTicks, Status status) {
        public Claim {
            Objects.requireNonNull(source); Objects.requireNonNull(status);
            if (openedAtMillis < source.closedAtMillis() || admittedTicks != admission(source, openedAtMillis)
                    || committedTicks < 0 || committedTicks > admittedTicks
                    || (status == Status.COMPLETED) != (committedTicks == admittedTicks))
                throw new IllegalArgumentException("Invalid offline claim");
        }
        public long excludedMillis() { return openedAtMillis - source.closedAtMillis() - admittedTicks * MILLIS_PER_TICK; }
        public long remainingTicks() { return admittedTicks - committedTicks; }
        public long abandonedTicks() { return status == Status.CANCELLED ? remainingTicks() : 0; }
    }
    /** This is a receipt cursor, not proof that a native transaction really occurred. */
    public record Commit(UUID claimId, UUID epoch, long revision, long fromTick, long toTick) {}

    public OfflineIntervalJournal {
        Objects.requireNonNull(world);
        if (accountedThroughMillis < 0
                || departure != null && (departure.closedAtMillis() != accountedThroughMillis
                    || claim != null && (claim.status() == Status.PENDING || claim.source().id().equals(departure.id())))
                || claim != null && (claim.openedAtMillis() > accountedThroughMillis
                    || departure == null && claim.openedAtMillis() != accountedThroughMillis))
            throw new IllegalArgumentException("Inconsistent offline journal");
    }
    public static OfflineIntervalJournal create(UUID world, long nowMillis) {
        return new OfflineIntervalJournal(world, nowMillis, null, null);
    }
    /** Caller records a clean, persisted departure; an unresolved claim blocks a second interval. */
    public OfflineIntervalJournal close(Departure next) {
        Objects.requireNonNull(next);
        if (departure != null) {
            if (departure.equals(next)) return this;
            throw new IllegalStateException("An existing departure is unresolved");
        }
        if (next.closedAtMillis() < accountedThroughMillis || claim != null && claim.status() == Status.PENDING)
            throw new IllegalStateException("Offline interval overlaps or prior work is unresolved");
        return new OfflineIntervalJournal(world, next.closedAtMillis(), next, claim);
    }
    /** Reopening repeatedly cannot recalculate or increase an already admitted interval. */
    public OfflineIntervalJournal open(long nowMillis) {
        if (nowMillis < accountedThroughMillis) throw new IllegalArgumentException("Wall clock moved backwards");
        if (departure == null) return this;
        long ticks = admission(departure, nowMillis);
        var next = new Claim(departure, nowMillis, ticks, 0, ticks == 0 ? Status.COMPLETED : Status.PENDING);
        return new OfflineIntervalJournal(world, nowMillis, null, next);
    }
    /** Exact rational day-equivalent cap, rounded down to a whole native tick. */
    public static long admission(Departure source, long nowMillis) {
        if (nowMillis < source.closedAtMillis()) throw new IllegalArgumentException("Negative stopped interval");
        if (source.policy().mode() == OfflineProgressionPolicy.Mode.DISABLED) return 0;
        long available = (nowMillis - source.closedAtMillis()) / MILLIS_PER_TICK;
        // Compare before converting to long, even for an enormous valid cap.
        BigDecimal limit = source.policy().maximumCalendarDays()
                .multiply(BigDecimal.valueOf(source.clock().settings().cycleTicks()));
        long capped = limit.min(BigDecimal.valueOf(available)).setScale(0, RoundingMode.FLOOR).longValueExact();
        return Math.min(capped, Long.MAX_VALUE - source.clock().gameTime());
    }
    /** A future owning transaction adapter may record ONLY its already committed contiguous batch. */
    public OfflineIntervalJournal observeCommitted(Commit receipt) {
        Objects.requireNonNull(receipt);
        if (departure != null || claim == null || !claim.source().id().equals(receipt.claimId())
                || !claim.source().clock().epoch().equals(receipt.epoch()) || claim.source().clock().revision() != receipt.revision()
                || receipt.fromTick() < 0 || receipt.toTick() <= receipt.fromTick()
                || receipt.toTick() > claim.admittedTicks() || receipt.toTick() - receipt.fromTick() > MAX_BATCH_TICKS)
            throw new IllegalArgumentException("Foreign or invalid offline commit receipt");
        if (receipt.toTick() <= claim.committedTicks()) return this;
        if (claim.status() != Status.PENDING || receipt.fromTick() != claim.committedTicks())
            throw new IllegalStateException("Offline receipt skips or overlaps the committed cursor");
        long reached = receipt.toTick();
        var next = new Claim(claim.source(), claim.openedAtMillis(), claim.admittedTicks(), reached,
                reached == claim.admittedTicks() ? Status.COMPLETED : Status.PENDING);
        return new OfflineIntervalJournal(world, accountedThroughMillis, null, next);
    }
    public OfflineIntervalJournal cancel(UUID id) {
        if (departure != null || claim == null || !claim.source().id().equals(id))
            throw new IllegalArgumentException("Unknown offline claim");
        if (claim.status() != Status.PENDING) return this;
        var next = new Claim(claim.source(), claim.openedAtMillis(), claim.admittedTicks(), claim.committedTicks(), Status.CANCELLED);
        return new OfflineIntervalJournal(world, accountedThroughMillis, null, next);
    }
}
