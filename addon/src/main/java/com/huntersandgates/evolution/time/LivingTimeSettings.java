package com.huntersandgates.evolution.time;

/** Per-world solar-clock policy. Native elapsed gameplay time is never rescaled. */
public record LivingTimeSettings(boolean enabled, int daylightMinutes, int nightMinutes,
                                 int sunriseMinutes, int sunsetMinutes) {
    public static final int MIN_PHASE_MINUTES = 1;
    public static final int MAX_PHASE_MINUTES = 10_080;
    public static final long TICKS_PER_MINUTE = 1_200L;

    public LivingTimeSettings {
        for (int minutes : new int[]{daylightMinutes, nightMinutes, sunriseMinutes, sunsetMinutes}) {
            if (minutes < MIN_PHASE_MINUTES || minutes > MAX_PHASE_MINUTES)
                throw new IllegalArgumentException("Each phase must be between 1 and 10080 whole minutes");
        }
    }

    /** Selected durations, deliberately inactive in new and existing runtime saves. */
    public static LivingTimeSettings defaults() { return new LivingTimeSettings(false, 60, 35, 5, 5); }

    public LivingTimeSettings withEnabled(boolean value) {
        return new LivingTimeSettings(value, daylightMinutes, nightMinutes, sunriseMinutes, sunsetMinutes);
    }

    public long durationTicks(CalendarPhase phase) {
        return TICKS_PER_MINUTE * switch (phase) {
            case DAYLIGHT -> daylightMinutes;
            case SUNSET -> sunsetMinutes;
            case NIGHT -> nightMinutes;
            case SUNRISE -> sunriseMinutes;
        };
    }

    public long cycleTicks() {
        return TICKS_PER_MINUTE * ((long) daylightMinutes + nightMinutes + sunriseMinutes + sunsetMinutes);
    }
}
