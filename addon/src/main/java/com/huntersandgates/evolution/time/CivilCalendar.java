package com.huntersandgates.evolution.time;

import java.time.DayOfWeek;
import java.time.Month;
import java.util.Objects;

/**
 * Read-only version-1 civil display calendar. Year 1, January 1 is Monday;
 * years have exactly 365 days. No historical, ecological or transaction
 * counter is converted or modified by this projection.
 */
public record CivilCalendar(long year, Month month, int dayOfMonth, DayOfWeek weekday) {
    public static final int VERSION = 1;
    public static final int DAYS_PER_YEAR = 365;

    public CivilCalendar {
        Objects.requireNonNull(month);
        Objects.requireNonNull(weekday);
        if (year < 1 || dayOfMonth < 1 || dayOfMonth > month.length(false))
            throw new IllegalArgumentException("Invalid civil date");
    }

    public static CivilCalendar fromCivilDay(long zeroBasedDay) {
        if (zeroBasedDay < 0) throw new IllegalArgumentException("Negative civil day");
        long year = zeroBasedDay / DAYS_PER_YEAR + 1;
        int remaining = (int) (zeroBasedDay % DAYS_PER_YEAR);
        Month month = Month.JANUARY;
        while (remaining >= month.length(false)) {
            remaining -= month.length(false);
            month = month.plus(1);
        }
        return new CivilCalendar(year, month, remaining + 1,
                DayOfWeek.of((int) (zeroBasedDay % 7) + 1));
    }

    /** A display-only seasonal reference, not a local weather or biome policy. */
    public enum Season { WINTER, SPRING, SUMMER, AUTUMN }

    public Season northernReferenceSeason() {
        return switch (month) {
            case DECEMBER, JANUARY, FEBRUARY -> Season.WINTER;
            case MARCH, APRIL, MAY -> Season.SPRING;
            case JUNE, JULY, AUGUST -> Season.SUMMER;
            case SEPTEMBER, OCTOBER, NOVEMBER -> Season.AUTUMN;
        };
    }
}
