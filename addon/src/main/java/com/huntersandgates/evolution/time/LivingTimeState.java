package com.huntersandgates.evolution.time;

import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Durable per-world clock state. No elapsed wall time, XP, history event, or
 * economic outcome is produced here. External timeline changes pause ownership.
 */
public record LivingTimeState(long worldSeed, UUID epoch, long settingsRevision,
                              LivingTimeSettings settings, CalendarPosition position,
                              long lastGameTime, long lastDayTime, PauseReason pauseReason,
                              EcologyDayAnchor ecology, NativeTimeBaseline nativeBaseline) {
    public enum PauseReason {
        NONE, EXTERNAL_TIME_CHANGE, GAME_TIME_DISCONTINUITY, DAYLIGHT_RULE_CHANGED_DURING_TICK,
        NUMERIC_LIMIT, SAVE_TIME_MISMATCH, EXTERNAL_CLOCK_SPEED_CHANGE;
    }

    public record TickResult(LivingTimeState state, OptionalLong dayTimeToSet) {
        public TickResult { Objects.requireNonNull(state); Objects.requireNonNull(dayTimeToSet); }
    }

    public LivingTimeState {
        Objects.requireNonNull(epoch, "epoch"); Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(position, "position"); Objects.requireNonNull(pauseReason, "pauseReason");
        Objects.requireNonNull(ecology, "ecology");
        Objects.requireNonNull(nativeBaseline, "nativeBaseline");
        if (settingsRevision < 0 || lastGameTime < 0 || lastDayTime < 0)
            throw new IllegalArgumentException("Invalid saved clock anchors");
        if (settings.enabled() && pauseReason == PauseReason.NONE && lastDayTime != position.nativeDayTime())
            throw new IllegalArgumentException("Live calendar and native projection disagree");
        if (ecology.calendarDriven() != settings.enabled())
            throw new IllegalArgumentException("Ecology anchor and calendar policy disagree");
        ecology.day(lastGameTime, position.civilDay());
    }

    public static LivingTimeState create(long seed, long gameTime, long dayTime, UUID epoch) {
        CalendarPosition position = CalendarPosition.fromNativeDayTime(dayTime);
        return new LivingTimeState(seed, epoch, 0, LivingTimeSettings.defaults(),
                position, gameTime, dayTime, PauseReason.NONE, EcologyDayAnchor.legacy(gameTime, position.civilDay()), NativeTimeBaseline.vanilla());
    }

    public LivingTimeState configure(long expectedRevision, LivingTimeSettings next,
                                      long nativeGameTime, long nativeDayTime, UUID activationEpoch) {
        return configure(expectedRevision, next, nativeGameTime, nativeDayTime, activationEpoch, NativeTimeBaseline.vanilla());
    }

    public LivingTimeState configure(long expectedRevision, LivingTimeSettings next,
                                      long nativeGameTime, long nativeDayTime, UUID activationEpoch,
                                      NativeTimeBaseline currentNativeClock) {
        Objects.requireNonNull(next, "next");
        Objects.requireNonNull(currentNativeClock, "currentNativeClock");
        if (expectedRevision != settingsRevision) throw new IllegalStateException("Clock settings changed; reload before applying");
        if (nativeGameTime < 0 || nativeDayTime < 0) throw new IllegalArgumentException("Invalid native time");
        if (next.equals(settings)) return this;
        if (next.enabled() && settings.enabled() && pauseReason != PauseReason.NONE)
            throw new IllegalStateException("Clock is paused: disable, inspect the native time, then explicitly enable to start a new epoch");
        if (next.enabled() && settings.enabled()
                && (nativeGameTime != lastGameTime || nativeDayTime != lastDayTime))
            throw new IllegalStateException("Native time changed; wait for the next clock observation before editing");
        boolean starting = next.enabled() && !settings.enabled();
        CalendarPosition nextPosition = starting ? CalendarPosition.fromNativeTime(nativeDayTime, currentNativeClock.fraction()) : position;
        UUID nextEpoch = starting ? Objects.requireNonNull(activationEpoch, "activationEpoch") : epoch;
        if (starting && nextEpoch.equals(epoch)) throw new IllegalArgumentException("A new activation requires a new calendar epoch");
        EcologyDayAnchor nextEcology = next.enabled() == settings.enabled() ? ecology
                : ecology.switchMode(next.enabled(), nativeGameTime, position.civilDay(), nextPosition.civilDay());
        return new LivingTimeState(worldSeed, nextEpoch, Math.addExact(settingsRevision, 1), next,
                nextPosition, nativeGameTime, nativeDayTime, PauseReason.NONE, nextEcology,
                starting ? currentNativeClock : nativeBaseline);
    }

    public LivingTimeState pause(PauseReason reason) {
        if (reason == PauseReason.NONE) throw new IllegalArgumentException("Missing pause reason");
        return new LivingTimeState(worldSeed, epoch, settingsRevision, settings, position,
                lastGameTime, lastDayTime, reason, ecology, nativeBaseline);
    }

    /** One observed native tick, never a request to replay absent time. */
    public TickResult tick(long beforeGameTime, long beforeDayTime, boolean beforeDaylightCycle,
                           long afterGameTime, long afterDayTime, boolean afterDaylightCycle) {
        return tick(beforeGameTime, beforeDayTime, beforeDaylightCycle, afterGameTime, afterDayTime, afterDaylightCycle, 1);
    }

    /** Native increment is observed from NeoForge's rate/fraction before the tick, not inferred after a time jump. */
    public TickResult tick(long beforeGameTime, long beforeDayTime, boolean beforeDaylightCycle,
                           long afterGameTime, long afterDayTime, boolean afterDaylightCycle, long nativeDayIncrement) {
        if (!settings.enabled() || pauseReason != PauseReason.NONE) return unchanged();
        if (nativeDayIncrement < 0 || nativeDayIncrement > 10_000) return stopped(PauseReason.NUMERIC_LIMIT);
        if (beforeGameTime != lastGameTime) return stopped(PauseReason.GAME_TIME_DISCONTINUITY);
        if (beforeDayTime != lastDayTime) return stopped(PauseReason.EXTERNAL_TIME_CHANGE);
        if (beforeDaylightCycle != afterDaylightCycle) return stopped(PauseReason.DAYLIGHT_RULE_CHANGED_DURING_TICK);
        if (afterGameTime == beforeGameTime && afterDayTime == beforeDayTime) return unchanged();
        if (beforeGameTime == Long.MAX_VALUE || afterGameTime != beforeGameTime + 1)
            return stopped(PauseReason.GAME_TIME_DISCONTINUITY);
        long expectedDay;
        try { expectedDay = Math.addExact(beforeDayTime, beforeDaylightCycle ? nativeDayIncrement : 0); }
        catch (ArithmeticException invalid) { return stopped(PauseReason.NUMERIC_LIMIT); }
        if (afterDayTime != expectedDay) return stopped(PauseReason.EXTERNAL_TIME_CHANGE);
        try {
            CalendarPosition next = beforeDaylightCycle ? position.advance(1, settings) : position;
            long projection = next.nativeDayTime();
            var state = new LivingTimeState(worldSeed, epoch, settingsRevision, settings, next,
                    afterGameTime, projection, PauseReason.NONE, ecology, nativeBaseline);
            return new TickResult(state, beforeDaylightCycle ? OptionalLong.of(projection) : OptionalLong.empty());
        } catch (ArithmeticException | IllegalArgumentException | IllegalStateException invalid) { return stopped(PauseReason.NUMERIC_LIMIT); }
    }

    private TickResult unchanged() { return new TickResult(this, OptionalLong.empty()); }
    private TickResult stopped(PauseReason reason) { return new TickResult(pause(reason), OptionalLong.empty()); }
}
