package com.huntersandgates.evolution.time;

/** Explicit solar-dial mapping; civil midnight is within NIGHT at solar unit 18000. */
public enum CalendarPhase {
    DAYLIGHT(0, 12_000), SUNSET(12_000, 13_000), NIGHT(13_000, 23_000), SUNRISE(23_000, 24_000);

    private final int start, end;
    CalendarPhase(int start, int end) { this.start = start; this.end = end; }
    public int start() { return start; }
    public int span() { return end - start; }
    public CalendarPhase next() { return values()[(ordinal() + 1) % values().length]; }

    public static CalendarPhase at(int solarUnit) {
        if (solarUnit < 0 || solarUnit >= 24_000) throw new IllegalArgumentException("Solar position outside one day");
        for (var phase : values()) if (solarUnit < phase.end) return phase;
        throw new IllegalStateException("No solar phase");
    }
}
