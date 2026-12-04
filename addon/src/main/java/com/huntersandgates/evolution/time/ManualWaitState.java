package com.huntersandgates.evolution.time;

import java.util.Objects;
import java.util.UUID;

/** A bounded request to run real native ticks. No wall-clock catch-up or synthetic outcomes. */
public record ManualWaitState(long worldSeed, UUID id, UUID owner, UUID calendarEpoch, long settingsRevision,
                              long startedGameTime, int requestedTicks, int reachedTicks, Status status, Reason reason) {
    public static final int MAX_MINUTES = 105;
    public static final int MAX_TICKS = MAX_MINUTES * 1_200;
    public enum Status { RUNNING, COMPLETED, CANCELLED, INTERRUPTED }
    public enum Reason { NONE, TARGET_REACHED, OWNER_CANCELLED, SERVER_RESTART, OWNER_UNAVAILABLE,
        CLOCK_CHANGED, NATIVE_TIME_CHANGED, SPRINT_OWNERSHIP_CHANGED, UNSAFE_WORLD, SERVER_STOPPED }
    public ManualWaitState {
        Objects.requireNonNull(id); Objects.requireNonNull(owner); Objects.requireNonNull(calendarEpoch);
        Objects.requireNonNull(status); Objects.requireNonNull(reason);
        if (settingsRevision < 0 || startedGameTime < 0 || requestedTicks < 1 || requestedTicks > MAX_TICKS
                || reachedTicks < 0 || reachedTicks > requestedTicks)
            throw new IllegalArgumentException("Invalid bounded native wait");
        Math.addExact(startedGameTime, requestedTicks);
        if (status == Status.RUNNING && (reason != Reason.NONE || reachedTicks == requestedTicks)
                || status == Status.COMPLETED && (reason != Reason.TARGET_REACHED || reachedTicks != requestedTicks)
                || status == Status.CANCELLED && reason != Reason.OWNER_CANCELLED
                || status == Status.INTERRUPTED && (reason == Reason.NONE || reason == Reason.TARGET_REACHED || reason == Reason.OWNER_CANCELLED))
            throw new IllegalArgumentException("Inconsistent native wait result");
    }
    public static ManualWaitState start(long seed, UUID id, UUID owner, UUID epoch, long revision, long gameTime, int ticks) {
        return new ManualWaitState(seed, id, owner, epoch, revision, gameTime, ticks, 0, Status.RUNNING, Reason.NONE);
    }
    public long lastGameTime() { return startedGameTime + reachedTicks; }
    public long targetGameTime() { return startedGameTime + requestedTicks; }
    public boolean running() { return status == Status.RUNNING; }
    public int remainingTicks() { return requestedTicks - reachedTicks; }

    /** A replayed observation is a no-op; a gap never earns guessed progress. */
    public ManualWaitState observe(long actualGameTime) {
        if (!running() || actualGameTime == lastGameTime()) return this;
        if (actualGameTime != lastGameTime() + 1) return interrupt(Reason.NATIVE_TIME_CHANGED);
        int reached = reachedTicks + 1;
        return new ManualWaitState(worldSeed, id, owner, calendarEpoch, settingsRevision, startedGameTime,
                requestedTicks, reached, reached == requestedTicks ? Status.COMPLETED : Status.RUNNING,
                reached == requestedTicks ? Reason.TARGET_REACHED : Reason.NONE);
    }
    public ManualWaitState cancel() { return finish(Status.CANCELLED, Reason.OWNER_CANCELLED); }
    /** Retain the real in-flight tick even when a guard closes the request at that checkpoint. */
    public ManualWaitState stopAfterObservation(long actualGameTime, Reason reason) {
        if (!running()) return this;
        ManualWaitState observed = observe(actualGameTime);
        if (observed.reason() == Reason.NATIVE_TIME_CHANGED) return observed;
        if (reason == Reason.NONE || reason == Reason.TARGET_REACHED)
            throw new IllegalArgumentException("Missing native wait stop reason");
        return new ManualWaitState(worldSeed, id, owner, calendarEpoch, settingsRevision, startedGameTime,
                requestedTicks, observed.reachedTicks(), reason == Reason.OWNER_CANCELLED ? Status.CANCELLED : Status.INTERRUPTED, reason);
    }
    public ManualWaitState interrupt(Reason reason) {
        if (reason == Reason.NONE || reason == Reason.TARGET_REACHED || reason == Reason.OWNER_CANCELLED)
            throw new IllegalArgumentException("Missing native wait interruption reason");
        return finish(Status.INTERRUPTED, reason);
    }
    private ManualWaitState finish(Status next, Reason cause) {
        return running() ? new ManualWaitState(worldSeed, id, owner, calendarEpoch, settingsRevision, startedGameTime,
                requestedTicks, reachedTicks, next, cause) : this;
    }
}
