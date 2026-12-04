package com.huntersandgates.integration;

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
