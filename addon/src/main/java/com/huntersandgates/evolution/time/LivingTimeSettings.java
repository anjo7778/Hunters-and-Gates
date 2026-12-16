package com.huntersandgates.evolution.time;

import java.util.List;
import java.util.Locale;

/** Schema 1 retains independent phase minutes. Schema 2 stores a single total in real minutes.
 * The solar dial and its exact fraction remain the only time source. */
public record LivingTimeSettings(boolean enabled, int daylightMinutes, int nightMinutes,
                                 int sunriseMinutes, int sunsetMinutes, int uniformMinutes) {
    public static final int MIN_PHASE_MINUTES = 1;
    public static final int MAX_PHASE_MINUTES = 10_080;
    public static final long TICKS_PER_MINUTE = 1_200L;
    public static final int NEW_WORLD_MINUTES = 180;
    public static final List<Integer> PRESETS = List.of(60,90,120,180,240,360,720,1440);

    public LivingTimeSettings(boolean enabled,int daylight,int night,int sunrise,int sunset) {
        this(enabled,daylight,night,sunrise,sunset,0);
    }
    public LivingTimeSettings {
        if (uniformMinutes!=0) {
            if(uniformMinutes<1 || uniformMinutes>MAX_PHASE_MINUTES || daylightMinutes!=0 || nightMinutes!=0
                    || sunriseMinutes!=0 || sunsetMinutes!=0)throw new IllegalArgumentException("Invalid uniform solar duration");
        } else for (int minutes : new int[]{daylightMinutes, nightMinutes, sunriseMinutes, sunsetMinutes}) {
            if (minutes < MIN_PHASE_MINUTES || minutes > MAX_PHASE_MINUTES)
                throw new IllegalArgumentException("Each phase must be between 1 and 10080 whole minutes");
        }
    }
    public static LivingTimeSettings uniform(boolean enabled,int minutes) {
        return new LivingTimeSettings(enabled,0,0,0,0,minutes);
    }
    public boolean uniform(){return uniformMinutes!=0;}

    /** Retain unconfigured old worlds and stored manual settings exactly as before. */
    public static LivingTimeSettings defaults() { return new LivingTimeSettings(false, 60, 35, 5, 5); }

    public LivingTimeSettings withEnabled(boolean value) {
        return new LivingTimeSettings(value, daylightMinutes, nightMinutes, sunriseMinutes, sunsetMinutes,uniformMinutes);
    }
    public long durationTicks(CalendarPhase phase) {
        // Native phase widths are multiples of 1000. Keep fractional minutes exact, including 7m30s at 180m/day.
        if(uniform())return cycleTicks()*phase.span()/CalendarPosition.SOLAR_UNITS_PER_DAY;
        return TICKS_PER_MINUTE * switch (phase) {
            case DAYLIGHT -> daylightMinutes;
            case SUNSET -> sunsetMinutes;
            case NIGHT -> nightMinutes;
            case SUNRISE -> sunriseMinutes;
        };
    }
    public long cycleTicks() {
        return TICKS_PER_MINUTE * (uniform()?uniformMinutes:(long) daylightMinutes+nightMinutes+sunriseMinutes+sunsetMinutes);
    }
    /** Local civil display bands do not alter the engine's four solar phase boundaries. */
    public String period(CalendarPosition point) {
        if(!uniform())return point.phase().name().toLowerCase(Locale.ROOT);
        int hour=point.civilMinute()/60;
        return hour<5?"late night":hour<7?"sunrise":hour<12?"morning":hour<18?"afternoon":hour<20?"sunset":"evening";
    }
}
