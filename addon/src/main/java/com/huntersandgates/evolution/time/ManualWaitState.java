package com.huntersandgates.evolution.time;

import java.util.Objects;
import java.util.UUID;

/** A bounded request to run real native ticks. No wall-clock catch-up or synthetic outcomes. */
public record ManualWaitState(long worldSeed, UUID id, UUID owner, UUID calendarEpoch, long settingsRevision,
                              long startedGameTime, int requestedTicks, int reachedTicks, Status status, Reason reason,
                              ManualWaitActivity activity) {
    public static final int MAX_MINUTES = 105;
    public static final int MAX_TICKS = MAX_MINUTES * 1_200;
    public enum Status { RUNNING, COMPLETED, CANCELLED, INTERRUPTED }
    public enum Reason { NONE, TARGET_REACHED, OWNER_CANCELLED, SERVER_RESTART, OWNER_UNAVAILABLE,
        CLOCK_CHANGED, NATIVE_TIME_CHANGED, SPRINT_OWNERSHIP_CHANGED, UNSAFE_WORLD, SERVER_STOPPED,
        NATIVE_MORNING_WAKE, NATIVE_FOOD_RECOVERED, TIME_LIMIT_REACHED, ACTIVITY_CHANGED, RECOVERY_RESOURCES_CHANGED }
    /** The original WAIT constructor and schema remain canonical. */
    public ManualWaitState(long worldSeed, UUID id, UUID owner, UUID calendarEpoch, long settingsRevision,
                           long startedGameTime, int requestedTicks, int reachedTicks, Status status, Reason reason) {
        this(worldSeed, id, owner, calendarEpoch, settingsRevision, startedGameTime, requestedTicks, reachedTicks,
                status, reason, ManualWaitActivity.waiting());
    }
    public ManualWaitState {
        Objects.requireNonNull(id); Objects.requireNonNull(owner); Objects.requireNonNull(calendarEpoch);
        Objects.requireNonNull(status); Objects.requireNonNull(reason); Objects.requireNonNull(activity);
        if (settingsRevision < 0 || startedGameTime < 0 || requestedTicks < 1 || requestedTicks > MAX_TICKS
                || reachedTicks < 0 || reachedTicks > requestedTicks)
            throw new IllegalArgumentException("Invalid bounded native wait");
        Math.addExact(startedGameTime, requestedTicks);
        boolean nativeWake = reason == Reason.NATIVE_MORNING_WAKE && activity.kind() == ManualWaitActivity.Kind.SLEEP && reachedTicks > 0;
        boolean nativeRecovery = reason == Reason.NATIVE_FOOD_RECOVERED && activity.kind() == ManualWaitActivity.Kind.REST
                && activity.nativeFoodHealing() > 0 && reachedTicks > 0;
        boolean tickTarget = reason == Reason.TARGET_REACHED && reachedTicks == requestedTicks
                && activity.kind() != ManualWaitActivity.Kind.REST;
        if (status == Status.RUNNING && (reason != Reason.NONE || reachedTicks == requestedTicks)
                || status == Status.COMPLETED && !(tickTarget || nativeWake || nativeRecovery)
                || status == Status.CANCELLED && reason != Reason.OWNER_CANCELLED
                || status == Status.INTERRUPTED && (success(reason) || reason == Reason.NONE || reason == Reason.OWNER_CANCELLED)
                || reason == Reason.TIME_LIMIT_REACHED && (activity.kind() != ManualWaitActivity.Kind.REST || reachedTicks != requestedTicks)
                || reason == Reason.RECOVERY_RESOURCES_CHANGED && activity.kind() != ManualWaitActivity.Kind.REST
                || activity.nativeFoodHealing() > 0 && reachedTicks == 0
                || activity.kind() == ManualWaitActivity.Kind.WAIT && reason.ordinal() > Reason.SERVER_STOPPED.ordinal())
            throw new IllegalArgumentException("Inconsistent native wait result");
    }
    public static ManualWaitState start(long seed, UUID id, UUID owner, UUID epoch, long revision, long gameTime, int ticks) {
        return new ManualWaitState(seed, id, owner, epoch, revision, gameTime, ticks, 0, Status.RUNNING, Reason.NONE);
    }
    public static ManualWaitState start(long seed, UUID id, UUID owner, UUID epoch, long revision, long gameTime, int ticks,
                                        ManualWaitActivity activity) {
        if (activity.nativeFoodHealing() != 0) throw new IllegalArgumentException("A new request cannot inherit recovery");
        return new ManualWaitState(seed, id, owner, epoch, revision, gameTime, ticks, 0, Status.RUNNING, Reason.NONE, activity);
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
        boolean limitedRest = reached == requestedTicks && activity.kind() == ManualWaitActivity.Kind.REST;
        return new ManualWaitState(worldSeed, id, owner, calendarEpoch, settingsRevision, startedGameTime,
                requestedTicks, reached, limitedRest ? Status.INTERRUPTED : reached == requestedTicks ? Status.COMPLETED : Status.RUNNING,
                limitedRest ? Reason.TIME_LIMIT_REACHED : reached == requestedTicks ? Reason.TARGET_REACHED : Reason.NONE, activity);
    }
    /** Only the controller's observed native activity cause may finish before the finite tick bound. */
    public ManualWaitState completeNativeActivity(long actualGameTime, Reason cause) {
        if (cause != Reason.NATIVE_MORNING_WAKE && cause != Reason.NATIVE_FOOD_RECOVERED)
            throw new IllegalArgumentException("Missing original native activity completion");
        return observeActivity(actualGameTime, 0, cause);
    }
    /** Atomic observation binds native healing and a terminal cause to the same one real elapsed tick. */
    public ManualWaitState observeActivity(long actualGameTime, float nativeFoodIncrease, Reason cause) {
        if (!running()) return this;
        if (!Float.isFinite(nativeFoodIncrease) || nativeFoodIncrease < 0
                || cause == Reason.TARGET_REACHED || cause == Reason.TIME_LIMIT_REACHED)
            throw new IllegalArgumentException("Unsupported native activity observation");
        var observed = observe(actualGameTime);
        if (observed.reason() == Reason.NATIVE_TIME_CHANGED) return observed;
        if ((nativeFoodIncrease > 0 || success(cause)) && actualGameTime != lastGameTime() + 1)
            throw new IllegalArgumentException("Native activity outcomes require a new observed tick");
        var nextActivity = nativeFoodIncrease > 0 ? activity.healed(nativeFoodIncrease) : activity;
        Status nextStatus = cause == Reason.NONE ? observed.status() : success(cause) ? Status.COMPLETED
                : cause == Reason.OWNER_CANCELLED ? Status.CANCELLED : Status.INTERRUPTED;
        return new ManualWaitState(worldSeed, id, owner, calendarEpoch, settingsRevision, startedGameTime,
                requestedTicks, observed.reachedTicks(), nextStatus, cause == Reason.NONE ? observed.reason() : cause, nextActivity);
    }
    public ManualWaitState cancel() { return finish(Status.CANCELLED, Reason.OWNER_CANCELLED); }
    /** Retain the real in-flight tick even when a guard closes the request at that checkpoint. */
    public ManualWaitState stopAfterObservation(long actualGameTime, Reason reason) {
        if (!running()) return this;
        ManualWaitState observed = observe(actualGameTime);
        if (observed.reason() == Reason.NATIVE_TIME_CHANGED) return observed;
        if (reason == Reason.NONE || success(reason))
            throw new IllegalArgumentException("Missing native wait stop reason");
        return new ManualWaitState(worldSeed, id, owner, calendarEpoch, settingsRevision, startedGameTime,
                requestedTicks, observed.reachedTicks(), reason == Reason.OWNER_CANCELLED ? Status.CANCELLED : Status.INTERRUPTED, reason, activity);
    }
    public ManualWaitState interrupt(Reason reason) {
        if (reason == Reason.NONE || success(reason) || reason == Reason.OWNER_CANCELLED)
            throw new IllegalArgumentException("Missing native wait interruption reason");
        return finish(Status.INTERRUPTED, reason);
    }
    private ManualWaitState finish(Status next, Reason cause) {
        return running() ? new ManualWaitState(worldSeed, id, owner, calendarEpoch, settingsRevision, startedGameTime,
                requestedTicks, reachedTicks, next, cause, activity) : this;
    }
    private static boolean success(Reason cause) {
        return cause == Reason.TARGET_REACHED || cause == Reason.NATIVE_MORNING_WAKE || cause == Reason.NATIVE_FOOD_RECOVERED;
    }
}
