package com.huntersandgates.integration;

import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeState;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Explicit conversions for existing clock domains. No clock owns more than
 * its native source, and this class neither advances time nor stores a new
 * calendar. In particular, a Living Time solar-rate edit must not rescale a
 * ticket, cooldown, paid-work deadline, or native Society source receipt.
 */
public final class WorldClockDomains {
    public static final int TICKS_PER_SECOND = 20;
    public static final int SOLAR_UNITS_PER_DAY = 24_000;
    public static final int SOLAR_UNITS_PER_ROUTINE_PART = 6_000;
    public static final int LEGACY_ROUTINE_POLL_TICKS = 6_000;
    public static final int LEGACY_COUNTRY_CYCLE_TICKS = 24_000;
    public static final int LEGACY_ECOLOGY_DAY_TICKS = 24_000;

    private WorldClockDomains() {}

    /** Native saved game time, independent of the sun and of wall-clock absence. */
    public record Elapsed(long ticks) {
        /** Existing TransportService.clock() unit and defensive clamp. */
        public long transportSeconds() { return Math.max(0, ticks / TICKS_PER_SECOND); }

        /** Preserve the meaning of persisted CityLifeState.lastRoutineSlot. */
        public long routinePollSlot() { return ticks / LEGACY_ROUTINE_POLL_TICKS; }

        /** Existing no-Society fallback only, not a civil date. */
        public long legacyCountryCycle() { return ticks / LEGACY_COUNTRY_CYCLE_TICKS; }
    }

    /** Existing native solar dial. Living Time already projects its rate here. */
    public record Solar(long dayTime) {
        public int unit() { return Math.floorMod(dayTime, SOLAR_UNITS_PER_DAY); }
        public int routinePart() { return unit() / SOLAR_UNITS_PER_ROUTINE_PART; }

        /** A display projection only: solar zero is 06:00; no historical date is inferred. */
        public int civilMinute() {
            return ((unit() + 6_000) % SOLAR_UNITS_PER_DAY) * 60 / 1_000;
        }
    }

    /** A projection of the existing Living Time owner, never another calendar. */
    public record Calendar(UUID epoch, long settingsRevision, CalendarPosition position) {
        public Calendar {
            Objects.requireNonNull(epoch);
            Objects.requireNonNull(position);
            if (settingsRevision < 0) throw new IllegalArgumentException("Negative clock settings revision");
        }
    }

    /** Migrated ecology counter. Its historic numeric dates are not civil dates. */
    public record Ecology(long day) {
        public Ecology {
            if (day < 0) throw new IllegalArgumentException("Negative ecology day");
        }
    }

    /**
     * Independent samples from the existing owners. A paused, disabled or
     * quarantined calendar has no schedulable calendar sample. A healthy
     * paused calendar retains its frozen ecology day for actual casualties;
     * missing/corrupt ecology authority never falls back to a faster clock.
     */
    public record LivingSample(RoutineSample routines, Optional<Calendar> calendar, Optional<Ecology> ecology) {
        public LivingSample {
            Objects.requireNonNull(routines);
            Objects.requireNonNull(calendar);
            Objects.requireNonNull(ecology);
        }
    }

    /** An empty owner means confirmed absence, not an unreadable saved checkpoint. */
    public static LivingSample livingTime(Elapsed elapsed, Solar solar, Optional<LivingTimeState> owner) {
        Objects.requireNonNull(owner);
        var routines = new RoutineSample(elapsed, solar);
        if (owner.isEmpty()) return new LivingSample(routines, Optional.empty(),
                elapsed.ticks() < 0 ? Optional.empty() : Optional.of(new Ecology(elapsed.ticks() / LEGACY_ECOLOGY_DAY_TICKS)));
        var state = owner.get();
        Optional<Calendar> calendar = state.settings().enabled() && state.pauseReason() == LivingTimeState.PauseReason.NONE
                && state.lastGameTime() == elapsed.ticks() && state.lastDayTime() == solar.dayTime()
                ? Optional.of(new Calendar(state.epoch(), state.settingsRevision(), state.position())) : Optional.empty();
        Optional<Ecology> ecology;
        try { ecology = Optional.of(new Ecology(state.ecology().day(elapsed.ticks(), state.position().civilDay()))); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException invalid) { ecology = Optional.empty(); }
        return new LivingSample(routines, calendar, ecology);
    }

    public static LivingSample unavailableLivingTime(Elapsed elapsed, Solar solar) {
        return new LivingSample(new RoutineSample(elapsed, solar), Optional.empty(), Optional.empty());
    }

    /** Existing scheduler polls by elapsed time but chooses routines by solar phase. */
    public record RoutineSample(Elapsed elapsed, Solar solar) {
        public RoutineSample {
            java.util.Objects.requireNonNull(elapsed);
            java.util.Objects.requireNonNull(solar);
        }
        public long pollSlot() { return elapsed.routinePollSlot(); }
        public int dayPart() { return solar.routinePart(); }
    }

    public static RoutineSample routines(long gameTime, long dayTime) {
        return new RoutineSample(new Elapsed(gameTime), new Solar(dayTime));
    }

    /** Only legacy service consumers that already clamp the native cycle use this. */
    public static long serviceCycle(long nativeSocietyCycle) {
        return Math.max(0, nativeSocietyCycle);
    }
}
